package app.solstice.jellyfin.system

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.BaseColumns
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.tvprovider.media.tv.Channel
import androidx.tvprovider.media.tv.ChannelLogoUtils
import androidx.tvprovider.media.tv.PreviewProgram
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.solstice.jellyfin.BuildConfig
import app.solstice.jellyfin.R
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.getOrNull
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules periodic and on-demand Android TV Home Screen **Watch Next** & **Preview Channel**
 * sync jobs. Strictly guarded behind [PackageManager.FEATURE_LEANBACK] so Android Phone and
 * Tablet devices never touch TV Provider APIs (Domain 12).
 */
@Singleton
class WatchNextScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun isAndroidTv(): Boolean = isLeanbackTvDevice(context)

    fun schedulePeriodicSync() {
        if (!isAndroidTv()) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WatchNextWorker>(
            repeatInterval = SYNC_INTERVAL_HOURS,
            repeatIntervalTimeUnit = TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .build()

        runCatching {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }.onFailure { Timber.w(it, "Failed to schedule periodic WatchNextWorker") }
    }

    fun triggerImmediateSync() {
        if (!isAndroidTv()) return
        val request = OneTimeWorkRequestBuilder<WatchNextWorker>().build()
        runCatching {
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }.onFailure { Timber.w(it, "Failed to enqueue immediate WatchNextWorker") }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "solstice_watch_next_periodic"
        private const val IMMEDIATE_WORK_NAME = "solstice_watch_next_immediate"
        private const val SYNC_INTERVAL_HOURS = 1L

        fun isLeanbackTvDevice(context: Context): Boolean =
            BuildConfig.IS_TV_FLAVOR &&
                context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
}

/**
 * Wholphin-parity Android TV launcher sync worker (`androidx.tvprovider`):
 * 1. Publishes combined Continue Watching + Next Up into Android TV **Watch Next**
 *    (`TvContractCompat.WatchNextPrograms`), honoring user-dismissed entries (`!isBrowsable`)
 *    and classifying >= 2 min progress as `WATCH_NEXT_TYPE_CONTINUE` else `WATCH_NEXT_TYPE_NEXT`.
 * 2. Publishes a `"Recently Added"` Android TV **Preview Channel** (`TvContractCompat.Channels` +
 *    `TvContractCompat.PreviewPrograms`).
 * 3. Routes all artwork through [SolsticeImageProvider] so private LAN/HTTPS Jellyfin artwork
 *    loads reliably in the Android TV Launcher process (Edge Case #18).
 */
@HiltWorker
class WatchNextWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val homeRepository: HomeRepository,
    private val settingsRepository: SettingsRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (!WatchNextScheduler.isLeanbackTvDevice(applicationContext)) {
            return Result.success()
        }

        val prefs = runCatching { settingsRepository.preferences.first() }.getOrNull()
        if (prefs != null && !prefs.system.watchNextSyncEnabled) {
            Timber.d("WatchNext sync disabled in SystemPreferences; skipping")
            return Result.success()
        }

        val feed = homeRepository.refreshHome().getOrNull()
            ?: runCatching { homeRepository.observeHomeFeed().first() }.getOrNull()
            ?: return Result.success()

        val watchNextItems = feed.rows
            .filter { row ->
                row.spec.type == HomeRowType.CONTINUE_WATCHING_COMBINED ||
                    row.spec.type == HomeRowType.CONTINUE_WATCHING ||
                    row.spec.type == HomeRowType.NEXT_UP
            }
            .flatMap { it.items }
            .distinctBy { it.id }
            .take(MAX_WATCH_NEXT_ITEMS)

        val recentlyAddedItems = feed.rows
            .filter { row ->
                row.spec.type == HomeRowType.RECENTLY_ADDED ||
                    row.spec.type == HomeRowType.RECENTLY_RELEASED
            }
            .flatMap { it.items }
            .ifEmpty { feed.heroItems }
            .distinctBy { it.id }
            .take(MAX_PREVIEW_PROGRAMS)

        runCatching { syncWatchNextPrograms(watchNextItems) }
            .onFailure { Timber.w(it, "Watch Next sync failed") }

        runCatching { syncRecentlyAddedChannel(recentlyAddedItems) }
            .onFailure { Timber.w(it, "Preview Channel sync failed") }

        return Result.success()
    }

    @SuppressLint("RestrictedApi")
    private fun syncWatchNextPrograms(items: List<MediaItem>) {
        val resolver = applicationContext.contentResolver
        val existingByProviderId = mutableMapOf<String, ExistingProgramRow>()

        val projection = arrayOf(
            BaseColumns._ID,
            TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID,
            TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE,
        )

        resolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(BaseColumns._ID)
            val providerIdIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_INTERNAL_PROVIDER_ID)
            val browsableIdx = cursor.getColumnIndex(TvContractCompat.WatchNextPrograms.COLUMN_BROWSABLE)

            while (cursor.moveToNext()) {
                val rowId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                val providerId = if (providerIdIdx >= 0) cursor.getString(providerIdIdx) else null
                val browsable = if (browsableIdx >= 0) cursor.getInt(browsableIdx) == 1 else true
                if (!providerId.isNullOrBlank()) {
                    existingByProviderId[providerId] = ExistingProgramRow(rowId, providerId, browsable)
                }
            }
        }

        val activeIds = mutableSetOf<String>()
        val nowMs = System.currentTimeMillis()

        items.forEachIndexed { index, item ->
            activeIds += item.id
            val existing = existingByProviderId[item.id]

            // Wholphin parity: honor Android TV user dismissal (!isBrowsable) — never force back!
            if (existing != null && !existing.isBrowsable) {
                return@forEachIndexed
            }

            val program = buildWatchNextProgram(item = item, engagementTimeMs = nowMs - (index * 1_000L))
            if (existing != null) {
                resolver.update(
                    TvContractCompat.buildWatchNextProgramUri(existing.rowId),
                    program.toContentValues(),
                    null,
                    null,
                )
            } else {
                resolver.insert(
                    TvContractCompat.WatchNextPrograms.CONTENT_URI,
                    program.toContentValues(),
                )
            }
        }

        // Prune stale browsable entries that are no longer in Continue Watching / Next Up
        existingByProviderId.values
            .filter { it.isBrowsable && it.internalProviderId !in activeIds }
            .forEach { stale ->
                resolver.delete(
                    TvContractCompat.buildWatchNextProgramUri(stale.rowId),
                    null,
                    null,
                )
            }
    }

    @SuppressLint("RestrictedApi")
    private fun buildWatchNextProgram(
        item: MediaItem,
        engagementTimeMs: Long,
    ): WatchNextProgram {
        val positionMs = item.userData.playbackPositionMs
        val watchNextType = if (positionMs >= CONTINUE_THRESHOLD_MS) {
            TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE
        } else {
            TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_NEXT
        }

        val artworkUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl
        val proxiedArtUri = SolsticeImageProvider.buildProxyUri(applicationContext, artworkUrl)
            ?: artworkUrl?.let { Uri.parse(it) }
        val playIntentUri = DeepLinkParser.buildItemPlayUri(
            itemId = item.id,
            positionMs = positionMs.takeIf { it > 0L },
            serverId = item.serverId,
        )

        val builder = WatchNextProgram.Builder()
            .setType(item.type.toTvProgramType())
            .setWatchNextType(watchNextType)
            .setLastEngagementTimeUtcMillis(item.userData.lastPlayedEpochMs ?: engagementTimeMs)
            .setInternalProviderId(item.id)
            .setContentId(item.id)
            .setTitle(item.seriesName ?: item.name)
            .setDescription(item.overview)
            .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_16_9)
            .setIntentUri(playIntentUri)

        if (item.type == MediaType.EPISODE) {
            builder.setEpisodeTitle(item.name)
            item.seasonNumber?.let { builder.setSeasonNumber(it) }
            item.episodeNumber?.let { builder.setEpisodeNumber(it) }
            item.seriesId?.let { builder.setSeriesId(it) }
        }

        proxiedArtUri?.let { builder.setPosterArtUri(it) }
        item.runTimeMs?.takeIf { it > 0L }?.let { runtimeMs ->
            builder.setDurationMillis(runtimeMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        if (positionMs > 0L) {
            builder.setLastPlaybackPositionMillis(positionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        item.productionYear?.let { builder.setReleaseDate(it.toString()) }

        return builder.build()
    }

    @SuppressLint("RestrictedApi")
    private fun syncRecentlyAddedChannel(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val channelId = findOrCreateRecentlyAddedChannel() ?: return
        val resolver = applicationContext.contentResolver

        // Clear and repopulate preview programs for deterministic order
        resolver.delete(
            TvContractCompat.buildPreviewProgramsUriForChannel(channelId),
            null,
            null,
        )

        val total = items.size
        items.forEachIndexed { index, item ->
            val artworkUrl = item.primaryImageUrl ?: item.thumbImageUrl ?: item.backdropImageUrl
            val proxiedArtUri = SolsticeImageProvider.buildProxyUri(applicationContext, artworkUrl)
                ?: artworkUrl?.let { Uri.parse(it) }
            val isLandscapeArt = item.primaryImageUrl == null && artworkUrl != null

            val detailUri = DeepLinkParser.buildItemDetailUri(
                itemId = item.id,
                mediaType = item.type,
                serverId = item.serverId,
            )

            val builder = PreviewProgram.Builder()
                .setChannelId(channelId)
                .setWeight(total - index)
                .setType(item.type.toTvProgramType())
                .setInternalProviderId(item.id)
                .setContentId(item.id)
                .setTitle(item.seriesName ?: item.name)
                .setDescription(item.overview)
                .setPosterArtAspectRatio(
                    if (isLandscapeArt) {
                        TvContractCompat.PreviewPrograms.ASPECT_RATIO_16_9
                    } else {
                        TvContractCompat.PreviewPrograms.ASPECT_RATIO_2_3
                    },
                )
                .setIntentUri(detailUri)

            if (item.type == MediaType.EPISODE) {
                builder.setEpisodeTitle(item.name)
                item.seasonNumber?.let { builder.setSeasonNumber(it) }
                item.episodeNumber?.let { builder.setEpisodeNumber(it) }
            }
            proxiedArtUri?.let { builder.setPosterArtUri(it) }
            item.productionYear?.let { builder.setReleaseDate(it.toString()) }
            item.runTimeMs?.takeIf { it > 0L }?.let { runtimeMs ->
                builder.setDurationMillis(runtimeMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            }

            resolver.insert(
                TvContractCompat.PreviewPrograms.CONTENT_URI,
                builder.build().toContentValues(),
            )
        }
    }

    @SuppressLint("RestrictedApi")
    private fun findOrCreateRecentlyAddedChannel(): Long? {
        val resolver = applicationContext.contentResolver
        val projection = arrayOf(
            BaseColumns._ID,
            TvContractCompat.Channels.COLUMN_INTERNAL_PROVIDER_ID,
        )

        resolver.query(
            TvContractCompat.Channels.CONTENT_URI,
            projection,
            null,
            null,
            null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndex(BaseColumns._ID)
            val providerIdIdx = cursor.getColumnIndex(TvContractCompat.Channels.COLUMN_INTERNAL_PROVIDER_ID)
            while (cursor.moveToNext()) {
                val id = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                val key = if (providerIdIdx >= 0) cursor.getString(providerIdIdx) else null
                if (key == CHANNEL_RECENTLY_ADDED_ID) {
                    return id
                }
            }
        }

        val channel = Channel.Builder()
            .setType(TvContractCompat.Channels.TYPE_PREVIEW)
            .setDisplayName(CHANNEL_RECENTLY_ADDED_TITLE)
            .setDescription("Fresh movies, shows, and episodes in Solstice")
            .setInternalProviderId(CHANNEL_RECENTLY_ADDED_ID)
            .setAppLinkIntentUri(DeepLinkParser.buildHomeUri())
            .build()

        val insertedUri = resolver.insert(
            TvContractCompat.Channels.CONTENT_URI,
            channel.toContentValues(),
        ) ?: return null

        val channelId = ContentUris.parseId(insertedUri)
        renderBrandLogoBitmap()?.let { logo ->
            try {
                ChannelLogoUtils.storeChannelLogo(applicationContext, channelId, logo)
            } finally {
                logo.recycle()
            }
        }
        TvContractCompat.requestChannelBrowsable(applicationContext, channelId)
        return channelId
    }

    private fun renderBrandLogoBitmap(): Bitmap? {
        val drawable = ContextCompat.getDrawable(applicationContext, R.drawable.ic_launcher_foreground)
            ?: return null
        val sizePx = 160
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF0A0B0F.toInt())
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bitmap
    }

    private fun MediaType.toTvProgramType(): Int =
        when (this) {
            MediaType.MOVIE -> TvContractCompat.PreviewPrograms.TYPE_MOVIE
            MediaType.SERIES, MediaType.SEASON -> TvContractCompat.PreviewPrograms.TYPE_TV_SERIES
            MediaType.EPISODE -> TvContractCompat.PreviewPrograms.TYPE_TV_EPISODE
            else -> TvContractCompat.PreviewPrograms.TYPE_CLIP
        }

    private data class ExistingProgramRow(
        val rowId: Long,
        val internalProviderId: String,
        val isBrowsable: Boolean,
    )

    companion object {
        private const val CONTINUE_THRESHOLD_MS = 2L * 60L * 1_000L // 2 minutes (Wholphin parity)
        private const val MAX_WATCH_NEXT_ITEMS = 20
        private const val MAX_PREVIEW_PROGRAMS = 25
        private const val CHANNEL_RECENTLY_ADDED_ID = "solstice_recently_added"
        private const val CHANNEL_RECENTLY_ADDED_TITLE = "Solstice · Recently Added"
    }
}
