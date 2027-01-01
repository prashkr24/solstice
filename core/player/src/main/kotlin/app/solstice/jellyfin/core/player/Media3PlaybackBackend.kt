package app.solstice.jellyfin.core.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.RenderersFactory
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.MediaExtensionStatus
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.network.di.AuthOkHttpClient
import app.solstice.jellyfin.core.network.http.SolsticeClientConfig
import com.suyashbelekar.exoplayerhdrutils.exoplayer.source.HdrCompatMediaSourceFactory
import com.suyashbelekar.exoplayerhdrutils.video.transformers.DoviStrategy
import com.suyashbelekar.exoplayerhdrutils.video.transformers.Hdr10PlusStrategy
import com.suyashbelekar.exoplayerhdrutils.video.transformers.TransformStrategy
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.kt.withAssMkvSupport
import io.github.peerless2012.ass.media.kt.withAssSupport
import io.github.peerless2012.ass.media.parser.AssSubtitleParserFactory
import okhttp3.OkHttpClient
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Full Media3 1.11.2 [ExoPlayer] playback backend for Solstice:
 * - Uses `@AuthOkHttpClient OkHttpClient` via [OkHttpDataSource.Factory] wrapped in
 *   [DefaultDataSource.Factory] for HLS, DASH, RTSP, and Progressive streams.
 * - Hardware + software codec fallback honoring [MediaExtensionStatus] (`FALLBACK` / `PREFERRED` / `DISABLED`).
 * - Audio attributes (`USAGE_MEDIA` / `CONTENT_TYPE_MOVIE`), automatic audio focus, and noisy-headset pause.
 * - Optional `ass-media` (`libass`) renderer & MKV extractor integration when [AssPlaybackMode.LIBASS] is active.
 * - Optional `exoplayerhdrutils` bitstream transforms (Dolby Vision Profile 7 -> 8.1 & HDR10+ discard).
 * - Live Media3 `GlEffect` pipeline for rotation, brightness, contrast, saturation, hue, RGB, and blur.
 */
@Singleton
@UnstableApi
class Media3PlaybackBackend @Inject constructor(
    @ApplicationContext private val context: Context,
    @AuthOkHttpClient private val authOkHttpClient: OkHttpClient,
    private val clientConfig: SolsticeClientConfig,
    private val subtitleStyleMapper: SubtitleStyleMapper,
    private val statsCollector: PlaybackStatsCollector,
) : PlaybackBackend {

    override val engineType: PlaybackEngineType = PlaybackEngineType.EXO_PLAYER
    override val backendLabel: String = "Media3 ExoPlayer 1.11.2"
    override val isAvailable: Boolean = true

    private var exoPlayer: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var currentAssHandler: AssHandler? = null
    private var listener: PlaybackBackendListener? = null
    private var activeRequest: BackendPlaybackRequest? = null
    private var currentSubtitleDelayMs: Long = 0L
    private var activeBackendNote: String? = null

    override val activePlayer: Player?
        get() = exoPlayer

    internal val assHandler: AssHandler?
        get() = currentAssHandler

    private val analyticsListener = statsCollector.createAnalyticsListener()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            emitStateSnapshot()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            emitStateSnapshot()
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            val fps = exoPlayer?.videoFormat?.frameRate?.takeIf { it > 0f }
            listener?.onVideoSizeChanged(videoSize.width, videoSize.height, fps)
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioIdx = findSelectedStreamIndex(tracks, C.TRACK_TYPE_AUDIO)
            val subIdx = findSelectedStreamIndex(tracks, C.TRACK_TYPE_TEXT)
            listener?.onTracksChanged(audioIdx, subIdx)
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "ExoPlayer playback error (code=%d)", error.errorCode)
            listener?.onPlaybackError(
                message = error.localizedMessage ?: "Playback error (${error.errorCodeName})",
                cause = error,
                isFatal = true,
            )
        }
    }

    override fun setListener(listener: PlaybackBackendListener?) {
        this.listener = listener
    }

    /**
     * Optional note displayed inside Stats for Nerds when Media3 is acting as a fallback backend
     * (e.g. when MPV was requested without a bundled `libmpv` AAR).
     */
    fun setBackendNote(note: String?) {
        activeBackendNote = note
    }

    override fun prepare(request: BackendPlaybackRequest) {
        activeRequest = request
        statsCollector.reset()

        val player = rebuildPlayerForRequest(request)
        val mediaSource = buildMediaSource(request)

        applyTrackSelectorConfig(request)
        if (!request.videoFilter.isIdentity) {
            applyVideoEffectsInternal(player, request.videoFilter)
        }

        val startPos = request.startPositionMs.coerceAtLeast(0L)
        player.setMediaSource(mediaSource, startPos)
        player.prepare()
        player.playWhenReady = true
    }

    override fun play() {
        exoPlayer?.play()
    }

    override fun pause() {
        exoPlayer?.pause()
    }

    override fun stop() {
        exoPlayer?.stop()
        exoPlayer?.clearMediaItems()
    }

    override fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        exoPlayer?.setPlaybackParameters(PlaybackParameters(clamped))
    }

    override fun selectAudioTrack(streamIndex: Int?, language: String?) {
        val player = exoPlayer ?: return
        val tracks = player.currentTracks
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO)

        if (streamIndex != null) {
            val matched = findTrackGroupForStream(
                tracks = tracks,
                trackType = C.TRACK_TYPE_AUDIO,
                jellyfinStreamIndex = streamIndex,
                language = language,
                relativePosition = activeRequest?.streamChoice?.mediaSource?.audioStreams
                    ?.indexOfFirst { it.index == streamIndex }
                    ?.takeIf { it >= 0 },
            )
            if (matched != null) {
                builder.addOverride(TrackSelectionOverride(matched.first.mediaTrackGroup, matched.second))
            } else if (!language.isNullOrBlank()) {
                builder.setPreferredAudioLanguage(language)
            }
        } else if (!language.isNullOrBlank()) {
            builder.setPreferredAudioLanguage(language)
        }

        player.trackSelectionParameters = builder.build()
    }

    override fun selectSubtitleTrack(streamIndex: Int?, enabled: Boolean, language: String?) {
        val player = exoPlayer ?: return
        val tracks = player.currentTracks
        val builder = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)

        if (!enabled || streamIndex == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            player.trackSelectionParameters = builder.build()
            return
        }

        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        val matched = findTrackGroupForStream(
            tracks = tracks,
            trackType = C.TRACK_TYPE_TEXT,
            jellyfinStreamIndex = streamIndex,
            language = language,
            relativePosition = activeRequest?.streamChoice?.mediaSource?.subtitleStreams
                ?.indexOfFirst { it.index == streamIndex }
                ?.takeIf { it >= 0 },
        )
        if (matched != null) {
            builder.addOverride(TrackSelectionOverride(matched.first.mediaTrackGroup, matched.second))
        } else if (!language.isNullOrBlank()) {
            builder.setPreferredTextLanguage(language)
        }
        player.trackSelectionParameters = builder.build()
    }

    override fun setSubtitleDelayMs(delayMs: Long) {
        currentSubtitleDelayMs = delayMs
        // Sync live offset into libass AssHandler video-time clock when libass is active
        currentAssHandler?.let { handler ->
            runCatching {
                val basePos = exoPlayer?.currentPosition ?: 0L
                handler.videoTime = (basePos - delayMs).coerceAtLeast(0L)
            }
        }
    }

    override fun setVideoFilter(filter: VideoFilterConfig) {
        val player = exoPlayer ?: return
        applyVideoEffectsInternal(player, filter)
    }

    override fun applySubtitleStyle(style: SubtitleStyleConfig, isHdrContent: Boolean) {
        // Media3 SubtitleView styling is applied via bindSubtitleView(...) from the surface layer.
    }

    override fun bindSubtitleView(subtitleView: SubtitleView, style: SubtitleStyleConfig) {
        subtitleStyleMapper.applyToSubtitleViewWithAss(
            subtitleView = subtitleView,
            config = style,
            assHandler = currentAssHandler,
        )
    }

    override fun getCurrentPositionMs(): Long =
        exoPlayer?.currentPosition?.takeIf { it >= 0L } ?: 0L

    override fun getDurationMs(): Long =
        exoPlayer?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L

    override fun getBufferedPositionMs(): Long =
        exoPlayer?.bufferedPosition?.takeIf { it >= 0L } ?: 0L

    override fun isPlaying(): Boolean = exoPlayer?.isPlaying == true

    override fun collectLiveStats(
        streamChoice: StreamChoice?,
        displayModeSummary: String?,
    ): PlaybackStats {
        val player = exoPlayer ?: return PlaybackStats(
            engineType = engineType,
            videoDecoderName = activeBackendNote,
            displayModeSummary = displayModeSummary,
        )
        return statsCollector.collectFromExoPlayer(
            player = player,
            streamChoice = streamChoice,
            engineType = engineType,
            displayModeSummary = displayModeSummary,
            backendNote = activeBackendNote,
        )
    }

    override fun release() {
        releasePlayerInternal()
        activeRequest = null
        activeBackendNote = null
    }

    private fun rebuildPlayerForRequest(request: BackendPlaybackRequest): ExoPlayer {
        releasePlayerInternal()

        val prefs = request.preferences
        val overrides = prefs.exoPlayerOverrides
        val experimental = request.experimental

        val selector = DefaultTrackSelector(context)
        trackSelector = selector

        val extensionMode = when (overrides.ffmpegExtension) {
            MediaExtensionStatus.FALLBACK -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
            MediaExtensionStatus.PREFERRED -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            MediaExtensionStatus.DISABLED -> DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF
        }

        val baseRenderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(extensionMode)

        val assHandler = subtitleStyleMapper.createAssHandlerIfEnabled(overrides.assPlaybackMode)
        currentAssHandler = assHandler

        val finalRenderersFactory: RenderersFactory = if (assHandler != null) {
            runCatching {
                baseRenderersFactory.withAssSupport(assHandler)
            }.getOrDefault(baseRenderersFactory)
        } else {
            baseRenderersFactory
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
            )
            .build()

        val player = ExoPlayer.Builder(context, finalRenderersFactory)
            .setTrackSelector(selector)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        if (assHandler != null) {
            runCatching {
                assHandler.init(player)
            }.onFailure { err ->
                Timber.w(err, "AssHandler.init failed; continuing with standard text track output")
                currentAssHandler = null
            }
        }

        player.addListener(playerListener)
        player.addAnalyticsListener(analyticsListener)
        exoPlayer = player
        return player
    }

    private fun buildMediaSource(request: BackendPlaybackRequest): MediaSource {
        val okHttpFactory = OkHttpDataSource.Factory(authOkHttpClient)
            .setUserAgent(clientConfig.userAgent)
            .apply {
                if (request.headers.isNotEmpty()) {
                    setDefaultRequestProperties(request.headers)
                }
            }
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)

        val baseExtractors = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)

        val assHandler = currentAssHandler
        val extractorsFactory = if (assHandler != null) {
            runCatching {
                baseExtractors.withAssMkvSupport(
                    AssSubtitleParserFactory(assHandler),
                    assHandler,
                )
            }.getOrDefault(baseExtractors)
        } else {
            baseExtractors
        }

        // DefaultMediaSourceFactory seamlessly dispatches HLS, DASH, RTSP, and Progressive sources
        val defaultFactory: MediaSource.Factory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)

        // Wrap with exoplayerhdrutils bitstream transformer when experimental HDR filters are enabled
        val mediaSourceFactory = wrapWithHdrCompatIfNeeded(defaultFactory, request.experimental)

        val streamChoice = request.streamChoice
        val subtitleConfigs = streamChoice.externalSubtitles.map { ext ->
            Media3Item.SubtitleConfiguration.Builder(Uri.parse(ext.url))
                .setId(ext.streamIndex.toString())
                .setMimeType(normalizeSubtitleMimeType(ext.mimeType))
                .setLanguage(ext.language)
                .setLabel(ext.label)
                .setSelectionFlags(
                    buildSelectionFlags(
                        isDefault = ext.isDefault || ext.streamIndex == streamChoice.subtitleStreamIndex,
                        isForced = ext.isForced,
                    ),
                )
                .build()
        }

        val mediaMetadata = MediaMetadata.Builder()
            .setTitle(request.item.name)
            .setSubtitle(request.item.seriesName ?: request.item.tagline)
            .setArtworkUri(request.item.primaryImageUrl?.let { Uri.parse(it) })
            .build()

        val media3Item = Media3Item.Builder()
            .setMediaId(request.item.id)
            .setUri(Uri.parse(streamChoice.streamUrl))
            .apply {
                inferMediaMimeType(streamChoice)?.let { setMimeType(it) }
            }
            .setSubtitleConfigurations(subtitleConfigs)
            .setMediaMetadata(mediaMetadata)
            .build()

        return mediaSourceFactory.createMediaSource(media3Item)
    }

    private fun wrapWithHdrCompatIfNeeded(
        delegate: MediaSource.Factory,
        experimental: ExperimentalPreferences,
    ): MediaSource.Factory {
        if (!experimental.enabled) return delegate
        val convertP7 = experimental.convertDolbyVisionProfile7
        val maskHdr10Plus = experimental.preferDolbyVisionOverHdr10Plus
        if (!convertP7 && !maskHdr10Plus) return delegate

        return runCatching {
            val doviStrategy = if (convertP7) DoviStrategy.CONVERT_TO_P8 else DoviStrategy.KEEP
            val hdr10PlusStrategy = if (maskHdr10Plus) Hdr10PlusStrategy.DISCARD else Hdr10PlusStrategy.KEEP
            val strategy = TransformStrategy(
                doviP7Fel = doviStrategy,
                doviP7Mel = doviStrategy,
                doviHdr10Plus = hdr10PlusStrategy,
            )
            HdrCompatMediaSourceFactory(delegate, strategy)
        }.onFailure { err ->
            Timber.w(err, "HdrCompatMediaSourceFactory unavailable; using standard MediaSourceFactory")
        }.getOrDefault(delegate)
    }

    private fun applyTrackSelectorConfig(request: BackendPlaybackRequest) {
        val selector = trackSelector ?: return
        val prefs = request.preferences
        val experimental = request.experimental
        val builder = selector.buildUponParameters()
            .setTunnelingEnabled(experimental.enabled && experimental.videoTunnelingEnabled)

        if (experimental.enabled && experimental.disableAudioOffload) {
            builder.setAudioOffloadPreferences(
                TrackSelectionParameters.AudioOffloadPreferences.Builder()
                    .setAudioOffloadMode(
                        TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
                    )
                    .build(),
            )
        }

        if (prefs.exoPlayerOverrides.downmixStereo) {
            builder.setMaxAudioChannelCount(2)
        }

        if (request.streamChoice.subtitleStreamIndex == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        }

        selector.setParameters(builder)
    }

    private fun applyVideoEffectsInternal(player: ExoPlayer, filter: VideoFilterConfig) {
        val effects = buildVideoEffects(filter)
        runCatching {
            player.setVideoEffects(effects)
        }.onFailure { err ->
            Timber.w(err, "Unable to apply Media3 GlEffects for current surface")
        }
    }

    internal fun buildVideoEffects(filter: VideoFilterConfig): List<Effect> {
        if (filter.isIdentity) return emptyList()
        return buildList {
            val rotation = ((filter.rotationDegrees % 360) + 360) % 360
            if (rotation != 0) {
                add(
                    ScaleAndRotateTransformation.Builder()
                        .setRotationDegrees(rotation.toFloat())
                        .build(),
                )
            }
            if (filter.brightness != 0f) {
                add(Brightness(filter.brightness.coerceIn(-1f, 1f)))
            }
            if (filter.contrast != 1f) {
                // Media3 Contrast expects [-1f, 1f] where 0f is identity; Solstice stores [0f..2f] with 1f identity
                val media3Contrast = (filter.contrast - 1f).coerceIn(-1f, 1f)
                add(Contrast(media3Contrast))
            }
            if (filter.saturation != 1f || filter.hueDegrees != 0f) {
                val satDelta = ((filter.saturation - 1f) * 100f).coerceIn(-100f, 100f)
                val hueDelta = filter.hueDegrees.coerceIn(-180f, 180f)
                add(
                    HslAdjustment.Builder()
                        .adjustHue(hueDelta)
                        .adjustSaturation(satDelta)
                        .build(),
                )
            }
            if (filter.redScale != 1f || filter.greenScale != 1f || filter.blueScale != 1f) {
                add(
                    RgbAdjustment.Builder()
                        .setRedScale(filter.redScale.coerceAtLeast(0f))
                        .setGreenScale(filter.greenScale.coerceAtLeast(0f))
                        .setBlueScale(filter.blueScale.coerceAtLeast(0f))
                        .build(),
                )
            }
            if (filter.gaussianBlurRadius > 0f) {
                add(GaussianBlur(filter.gaussianBlurRadius.coerceIn(0.1f, 25f)))
            }
        }
    }

    private fun findTrackGroupForStream(
        tracks: Tracks,
        trackType: Int,
        jellyfinStreamIndex: Int,
        language: String?,
        relativePosition: Int?,
    ): Pair<Tracks.Group, Int>? {
        val groups = tracks.groups.filter { it.type == trackType }
        if (groups.isEmpty()) return null

        // 1. Exact ID match (external subtitles or Jellyfin-tagged track IDs)
        val idStr = jellyfinStreamIndex.toString()
        for (group in groups) {
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                if (format.id == idStr) return group to i
            }
        }

        // 2. Relative track order match (container streams match Jellyfin's stream order)
        if (relativePosition != null) {
            var flatIdx = 0
            for (group in groups) {
                for (i in 0 until group.length) {
                    if (flatIdx == relativePosition) return group to i
                    flatIdx++
                }
            }
        }

        // 3. Language fallback match
        if (!language.isNullOrBlank()) {
            for (group in groups) {
                for (i in 0 until group.length) {
                    val format = group.getTrackFormat(i)
                    if (StreamChoiceResolver.languagesMatch(format.language, language)) {
                        return group to i
                    }
                }
            }
        }

        return null
    }

    private fun findSelectedStreamIndex(tracks: Tracks, trackType: Int): Int? {
        for (group in tracks.groups) {
            if (group.type != trackType || !group.isSelected) continue
            for (i in 0 until group.length) {
                if (group.isTrackSelected(i)) {
                    return group.getTrackFormat(i).id?.toIntOrNull()
                }
            }
        }
        return null
    }

    private fun emitStateSnapshot() {
        val player = exoPlayer ?: return
        val state = player.playbackState
        listener?.onPlaybackStateChanged(
            isPlaying = player.isPlaying,
            isBuffering = state == Player.STATE_BUFFERING,
            isEnded = state == Player.STATE_ENDED,
        )
    }

    private fun inferMediaMimeType(streamChoice: StreamChoice): String? {
        streamChoice.mimeType?.takeIf { it.isNotBlank() }?.let { return it }
        val urlLower = streamChoice.streamUrl.lowercase()
        return when {
            urlLower.contains(".m3u8") -> MimeTypes.APPLICATION_M3U8
            urlLower.contains(".mpd") -> MimeTypes.APPLICATION_MPD
            urlLower.startsWith("rtsp://") -> MimeTypes.APPLICATION_RTSP
            else -> null
        }
    }

    private fun normalizeSubtitleMimeType(raw: String): String = when (raw.lowercase()) {
        "srt", "subrip", "application/x-subrip" -> MimeTypes.APPLICATION_SUBRIP
        "vtt", "webvtt", "text/vtt" -> MimeTypes.TEXT_VTT
        "ass", "ssa", "text/x-ssa" -> MimeTypes.TEXT_SSA
        "ttml", "dfxp", "application/ttml+xml" -> MimeTypes.APPLICATION_TTML
        "pgs", "pgssub" -> MimeTypes.APPLICATION_PGS
        else -> raw
    }

    private fun buildSelectionFlags(isDefault: Boolean, isForced: Boolean): Int {
        var flags = 0
        if (isDefault) flags = flags or C.SELECTION_FLAG_DEFAULT
        if (isForced) flags = flags or C.SELECTION_FLAG_FORCED
        return flags
    }

    private fun releasePlayerInternal() {
        exoPlayer?.let { player ->
            player.removeListener(playerListener)
            player.removeAnalyticsListener(analyticsListener)
            runCatching { player.release() }
        }
        exoPlayer = null
        trackSelector = null
        currentAssHandler?.let { handler ->
            runCatching { handler.release() }
        }
        currentAssHandler = null
    }

    companion object {
        private const val MIN_BUFFER_MS = 15_000
        private const val MAX_BUFFER_MS = 60_000
        private const val BUFFER_FOR_PLAYBACK_MS = 2_500
        private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 5_000
    }
}
