package app.solstice.jellyfin.core.designsystem.components

import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.WatchedBadgeEntity
import java.util.Locale

/**
 * Formats a runtime in milliseconds as concise cinema copy (`2h 14m` or `45m`).
 */
fun formatSolsticeRuntime(runTimeMs: Long?): String? {
    if (runTimeMs == null || runTimeMs <= 0L) return null
    val totalMinutes = (runTimeMs / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val mins = totalMinutes % 60L
    return when {
        hours > 0L && mins > 0L -> "${hours}h ${mins}m"
        hours > 0L -> "${hours}h"
        else -> "${mins}m"
    }
}

/**
 * Formats remaining playback time for Continue Watching cards (e.g., `34m left`).
 */
fun formatRemainingRuntime(item: MediaItem): String? {
    val total = item.runTimeMs ?: return null
    val pos = item.userData.playbackPositionMs
    if (total <= 0L || pos <= 0L) return null
    val remaining = (total - pos).coerceAtLeast(60_000L)
    val formatted = formatSolsticeRuntime(remaining) ?: return null
    return "$formatted left"
}

/**
 * Formats standard episode code (`S02 · E05`).
 */
fun formatEpisodeCode(item: MediaItem): String? {
    val season = item.seasonNumber
    val episode = item.episodeNumber
    return when {
        season != null && episode != null -> "S%02d · E%02d".format(Locale.US, season, episode)
        episode != null -> "E%02d".format(Locale.US, episode)
        else -> null
    }
}

/**
 * Maps a [MediaItem] + user's [CardBadgeConfig] directly into [SolsticeCardBadges]
 * for consistent Wholphin-parity badge visibility across Home, Library, Search, and Details.
 */
fun MediaItem.toSolsticeCardBadges(
    config: CardBadgeConfig = CardBadgeConfig(),
): SolsticeCardBadges {
    val entity = when (type) {
        MediaType.MOVIE -> WatchedBadgeEntity.MOVIE
        MediaType.EPISODE -> WatchedBadgeEntity.EPISODE
        MediaType.SEASON -> WatchedBadgeEntity.TV_SEASON
        MediaType.SERIES -> WatchedBadgeEntity.TV_SHOW
        MediaType.BOX_SET -> WatchedBadgeEntity.COLLECTION
        MediaType.PLAYLIST -> WatchedBadgeEntity.PLAYLIST
        else -> WatchedBadgeEntity.OTHER
    }

    val showWatched = entity in config.watchedIndicatorTypes && userData.played
    val showProgress = entity in config.watchedProgressTypes && progressFraction > 0.01f && !userData.played
    val ratingText = if (config.showCommunityRating) {
        communityRating?.let { String.format(Locale.US, "%.1f", it) }
    } else {
        null
    }

    val qualityTag = if (config.showTechBadges) {
        when {
            is4k && isDolbyVision -> "4K DV"
            is4k && isHdr -> "4K HDR"
            is4k -> "4K"
            isDolbyVision -> "DV"
            isHdr -> "HDR"
            config.showVersionsBadge && versionCount > 1 -> "${versionCount}x"
            else -> null
        }
    } else {
        null
    }

    return SolsticeCardBadges(
        rating = ratingText,
        isWatched = showWatched,
        unplayedCount = if (config.showUnwatchedCount) userData.unplayedItemCount else null,
        isFavorite = config.showFavoriteIndicator && userData.isFavorite,
        qualityTag = qualityTag,
        progress = if (showProgress) progressFraction else null,
    )
}

/**
 * Builds a concise secondary caption (`2024 · Movie · 2h 46m` or `S02 · E05 · 48m`).
 */
fun MediaItem.toSolsticeCardSubtitle(): String {
    val parts = buildList {
        if (type == MediaType.EPISODE) {
            seriesName?.let(::add)
            formatEpisodeCode(this@toSolsticeCardSubtitle)?.let(::add)
        } else {
            productionYear?.toString()?.let(::add)
            when (type) {
                MediaType.MOVIE -> add("Movie")
                MediaType.SERIES -> add("Series")
                MediaType.BOX_SET -> add("Collection")
                MediaType.PLAYLIST -> add("Playlist")
                MediaType.MUSIC_ALBUM -> albumArtist?.let(::add) ?: add("Album")
                MediaType.AUDIO -> artists.firstOrNull()?.let(::add)
                else -> Unit
            }
            formatSolsticeRuntime(runTimeMs)?.let(::add)
        }
    }
    return parts.joinToString(" · ")
}

/**
 * Projects a Jellyfin [MediaItem] into a [SolsticeHeroItem] for [SolsticeHeroStage].
 */
fun MediaItem.toSolsticeHeroItem(
    eyebrow: String = if (userData.hasResumePosition) "CONTINUE WATCHING" else "SPOTLIGHT",
    showLogo: Boolean = true,
): SolsticeHeroItem {
    val techBadges = buildList {
        if (is4k) add("4K")
        if (isDolbyVision) add("DV") else if (isHdr) add("HDR")
        officialRating?.takeIf { it.isNotBlank() }?.let(::add)
    }

    return SolsticeHeroItem(
        id = id,
        title = if (type == MediaType.EPISODE && !seriesName.isNullOrBlank()) seriesName!! else name,
        eyebrow = eyebrow,
        backdropUrl = backdropImageUrl ?: thumbImageUrl ?: primaryImageUrl,
        thumbnailUrl = thumbImageUrl ?: backdropImageUrl ?: primaryImageUrl,
        logoUrl = if (showLogo) logoImageUrl else null,
        rating = communityRating?.let { String.format(Locale.US, "%.1f", it) },
        year = productionYear?.toString(),
        runtime = formatSolsticeRuntime(runTimeMs),
        genres = genres,
        techBadges = techBadges,
        overview = overview ?: tagline,
        isFavorite = userData.isFavorite,
        resumeProgress = if (userData.hasResumePosition && !userData.played) progressFraction else null,
        primaryActionLabel = if (userData.hasResumePosition && !userData.played) {
            formatRemainingRuntime(this)?.let { "Resume ($it)" } ?: "Resume"
        } else {
            "Watch now"
        },
    )
}
