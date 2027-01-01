package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.SubtitleSelectionMode
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Scope tier for Wholphin's 3-tier track selection hierarchy (ITEM -> SEASON -> SERIES).
 */
enum class TrackPreferenceScope {
    ITEM,
    SEASON,
    SERIES,
}

/**
 * Fingerprint of a previously chosen track used to perform weighted cross-episode
 * fuzzy matching across Season and Series scopes even when stream indices shift between releases.
 */
data class SavedTrackPreference(
    val scope: TrackPreferenceScope,
    val targetId: String,
    val mediaSourceId: String? = null,
    val audioStreamIndex: Int? = null,
    val subtitleStreamIndex: Int? = null,
    val subtitlesEnabled: Boolean = true,
    val subtitleDelayMs: Long = 0L,
    val audioLanguage: String? = null,
    val audioChannels: Int? = null,
    val audioTitle: String? = null,
    val audioRelativeIndex: Int? = null,
    val subtitleLanguage: String? = null,
    val subtitleForced: Boolean = false,
    val subtitleSdh: Boolean = false,
    val subtitleExternal: Boolean = false,
    val subtitleSignsSongs: Boolean = false,
    val subtitleDefault: Boolean = false,
    val subtitleTitle: String? = null,
    val subtitleRelativeIndex: Int? = null,
)

/**
 * Storage contract for 3-tier track selection history (`ITEM`, `SEASON`, `SERIES`).
 */
interface TrackPreferenceStore {
    suspend fun get(scope: TrackPreferenceScope, targetId: String): SavedTrackPreference?
    suspend fun save(preference: SavedTrackPreference)
    suspend fun clear(scope: TrackPreferenceScope, targetId: String)
}

/**
 * Default thread-safe in-memory store for 3-tier track preferences; can be backed or
 * pre-seeded from Room / `PlaybackRepository` via [SolsticePlaybackController].
 */
@Singleton
class InMemoryTrackPreferenceStore @Inject constructor() : TrackPreferenceStore {
    private val map = ConcurrentHashMap<Pair<TrackPreferenceScope, String>, SavedTrackPreference>()

    override suspend fun get(scope: TrackPreferenceScope, targetId: String): SavedTrackPreference? =
        map[scope to targetId]

    override suspend fun save(preference: SavedTrackPreference) {
        map[preference.scope to preference.targetId] = preference
    }

    override suspend fun clear(scope: TrackPreferenceScope, targetId: String) {
        map.remove(scope to targetId)
    }
}

/**
 * Wholphin-parity 3-tier stream/audio/subtitle resolver:
 * 1. **Tier 1 (`ITEM`)**: Exact saved per-item `mediaSourceId`, `audioStreamIndex`, `subtitleStreamIndex`.
 * 2. **Tier 2 (`SEASON` -> `SERIES`)**: Weighted fuzzy matching on language, forced, anime
 *    Signs & Songs detection (Edge Case #12), SDH, external, default, audio channels, relative index, and title.
 * 3. **Tier 3 (`USER_PROFILE` -> `SERVER_DEFAULT`)**: Local [UserProfileLanguageOverrides] ->
 *    Jellyfin [UserAccount] server defaults -> server default stream indices.
 */
@Singleton
class StreamChoiceResolver @Inject constructor(
    private val store: TrackPreferenceStore,
) {
    /**
     * Resolves the optimal [PlaybackTrackSelection] for [item] given optional explicit overrides
     * and the current user's language preferences.
     */
    suspend fun resolve(
        item: MediaItem,
        userAccount: UserAccount? = null,
        explicitMediaSourceId: String? = null,
        explicitAudioIndex: Int? = null,
        explicitSubtitleIndex: Int? = null,
        explicitSubtitlesDisabled: Boolean = false,
        savedItemSelection: PlaybackTrackSelection? = null,
    ): PlaybackTrackSelection {
        val itemPref = store.get(TrackPreferenceScope.ITEM, item.id)
        val seasonPref = item.seasonId?.let { store.get(TrackPreferenceScope.SEASON, it) }
        val seriesPref = item.seriesId?.let { store.get(TrackPreferenceScope.SERIES, it) }

        val selectedSource = selectMediaSource(
            sources = item.mediaSources,
            explicitSourceId = explicitMediaSourceId,
            savedSourceId = savedItemSelection?.mediaSourceId ?: itemPref?.mediaSourceId,
        )

        if (selectedSource == null) {
            return PlaybackTrackSelection(
                mediaSourceId = explicitMediaSourceId ?: savedItemSelection?.mediaSourceId ?: itemPref?.mediaSourceId,
                audioStreamIndex = explicitAudioIndex ?: savedItemSelection?.audioStreamIndex ?: itemPref?.audioStreamIndex,
                subtitleStreamIndex = if (explicitSubtitlesDisabled) {
                    null
                } else {
                    explicitSubtitleIndex ?: savedItemSelection?.subtitleStreamIndex ?: itemPref?.subtitleStreamIndex
                },
                subtitlesEnabled = !explicitSubtitlesDisabled && (savedItemSelection?.subtitlesEnabled ?: itemPref?.subtitlesEnabled ?: true),
                subtitleDelayMs = savedItemSelection?.subtitleDelayMs ?: itemPref?.subtitleDelayMs ?: 0L,
            )
        }

        val audioStreams = selectedSource.audioStreams
        val subtitleStreams = selectedSource.subtitleStreams

        // --- Resolve Audio Track ---
        val (resolvedAudioIndex, audioSource) = resolveAudio(
            source = selectedSource,
            audioStreams = audioStreams,
            explicitAudioIndex = explicitAudioIndex,
            savedItemSelection = savedItemSelection,
            itemPref = itemPref,
            seasonPref = seasonPref,
            seriesPref = seriesPref,
            userAccount = userAccount,
        )
        val selectedAudioStream = audioStreams.firstOrNull { it.index == resolvedAudioIndex }

        // --- Resolve Subtitle Track ---
        val (resolvedSubIndex, subsEnabled, subSource) = resolveSubtitle(
            source = selectedSource,
            subtitleStreams = subtitleStreams,
            selectedAudioStream = selectedAudioStream,
            explicitSubtitleIndex = explicitSubtitleIndex,
            explicitSubtitlesDisabled = explicitSubtitlesDisabled,
            savedItemSelection = savedItemSelection,
            itemPref = itemPref,
            seasonPref = seasonPref,
            seriesPref = seriesPref,
            userAccount = userAccount,
        )

        val delayMs = savedItemSelection?.subtitleDelayMs
            ?: itemPref?.subtitleDelayMs
            ?: 0L

        return PlaybackTrackSelection(
            mediaSourceId = selectedSource.id,
            audioStreamIndex = resolvedAudioIndex,
            subtitleStreamIndex = if (subsEnabled) resolvedSubIndex else null,
            subtitlesEnabled = subsEnabled && resolvedSubIndex != null,
            subtitleDelayMs = delayMs,
            audioSelectionSource = audioSource,
            subtitleSelectionSource = subSource,
        )
    }

    /**
     * Records a user's manual track selection across ITEM, SEASON (if present), and SERIES (if present)
     * tiers so subsequent episodes automatically inherit matching tracks via fuzzy scoring.
     */
    suspend fun recordManualSelection(
        item: MediaItem,
        source: MediaSourceInfo,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        subtitlesEnabled: Boolean,
        subtitleDelayMs: Long = 0L,
    ) {
        val audioStreams = source.audioStreams
        val subtitleStreams = source.subtitleStreams
        val chosenAudio = audioStreamIndex?.let { idx -> audioStreams.firstOrNull { it.index == idx } }
        val chosenSub = if (subtitlesEnabled) {
            subtitleStreamIndex?.let { idx -> subtitleStreams.firstOrNull { it.index == idx } }
        } else {
            null
        }

        val audioRelIndex = chosenAudio?.let { audioStreams.indexOf(it).takeIf { i -> i >= 0 } }
        val subRelIndex = chosenSub?.let { subtitleStreams.indexOf(it).takeIf { i -> i >= 0 } }

        fun buildPref(scope: TrackPreferenceScope, targetId: String) = SavedTrackPreference(
            scope = scope,
            targetId = targetId,
            mediaSourceId = if (scope == TrackPreferenceScope.ITEM) source.id else null,
            audioStreamIndex = if (scope == TrackPreferenceScope.ITEM) chosenAudio?.index else null,
            subtitleStreamIndex = if (scope == TrackPreferenceScope.ITEM) chosenSub?.index else null,
            subtitlesEnabled = subtitlesEnabled,
            subtitleDelayMs = if (scope == TrackPreferenceScope.ITEM) subtitleDelayMs else 0L,
            audioLanguage = normalizeLanguage(chosenAudio?.language),
            audioChannels = chosenAudio?.channels,
            audioTitle = chosenAudio?.title ?: chosenAudio?.displayTitle,
            audioRelativeIndex = audioRelIndex,
            subtitleLanguage = normalizeLanguage(chosenSub?.language),
            subtitleForced = chosenSub?.isForced == true,
            subtitleSdh = chosenSub?.isHearingImpaired == true,
            subtitleExternal = chosenSub?.isExternal == true,
            subtitleSignsSongs = chosenSub != null && isSignsAndSongsTrack(chosenSub),
            subtitleDefault = chosenSub?.isDefault == true,
            subtitleTitle = chosenSub?.title ?: chosenSub?.displayTitle,
            subtitleRelativeIndex = subRelIndex,
        )

        store.save(buildPref(TrackPreferenceScope.ITEM, item.id))
        item.seasonId?.let { seasonId ->
            store.save(buildPref(TrackPreferenceScope.SEASON, seasonId))
        }
        item.seriesId?.let { seriesId ->
            store.save(buildPref(TrackPreferenceScope.SERIES, seriesId))
        }
    }

    /**
     * Selects the requested [MediaSourceInfo], or falls back to the highest-resolution source
     * (with bitrate as tie-breaker), matching Wholphin's multi-version default policy.
     */
    fun selectMediaSource(
        sources: List<MediaSourceInfo>,
        explicitSourceId: String? = null,
        savedSourceId: String? = null,
    ): MediaSourceInfo? {
        if (sources.isEmpty()) return null
        if (!explicitSourceId.isNullOrBlank()) {
            sources.firstOrNull { it.id == explicitSourceId }?.let { return it }
        }
        if (!savedSourceId.isNullOrBlank()) {
            sources.firstOrNull { it.id == savedSourceId }?.let { return it }
        }
        return sources.maxWithOrNull(
            compareBy<MediaSourceInfo>(
                { (it.videoStream?.width ?: 0).toLong() * (it.videoStream?.height ?: 0).toLong() },
                { it.bitRateBps ?: 0 },
            ),
        )
    }

    /**
     * Edge Case #6: After downloading a remote subtitle, Jellyfin may insert the new subtitle stream
     * at an index `<= currentAudioStreamIndex`, shifting subsequent audio stream indices by `+1`.
     * Returns the compensated audio stream index validated against [updatedSource].
     */
    fun compensateAudioIndexAfterSubtitleDownload(
        currentAudioStreamIndex: Int?,
        newSubtitleStreamIndex: Int?,
        updatedSource: MediaSourceInfo?,
    ): Int? {
        if (currentAudioStreamIndex == null || newSubtitleStreamIndex == null) {
            return currentAudioStreamIndex
        }
        val candidate = if (newSubtitleStreamIndex <= currentAudioStreamIndex) {
            currentAudioStreamIndex + 1
        } else {
            currentAudioStreamIndex
        }
        if (updatedSource == null) return candidate
        val audioIndices = updatedSource.audioStreams.map { it.index }.toSet()
        return when {
            candidate in audioIndices -> candidate
            currentAudioStreamIndex in audioIndices -> currentAudioStreamIndex
            else -> updatedSource.defaultAudioStreamIndex ?: updatedSource.audioStreams.firstOrNull()?.index
        }
    }

    private fun resolveAudio(
        source: MediaSourceInfo,
        audioStreams: List<MediaStreamInfo>,
        explicitAudioIndex: Int?,
        savedItemSelection: PlaybackTrackSelection?,
        itemPref: SavedTrackPreference?,
        seasonPref: SavedTrackPreference?,
        seriesPref: SavedTrackPreference?,
        userAccount: UserAccount?,
    ): Pair<Int?, TrackSelectionSource> {
        if (audioStreams.isEmpty()) return null to TrackSelectionSource.SERVER_DEFAULT

        // Explicit caller selection
        if (explicitAudioIndex != null && audioStreams.any { it.index == explicitAudioIndex }) {
            return explicitAudioIndex to TrackSelectionSource.USER_MANUAL
        }

        // Tier 1: Saved ITEM choice (repository-provided or store)
        val savedItemAudio = savedItemSelection?.audioStreamIndex ?: itemPref?.audioStreamIndex
        if (savedItemAudio != null && audioStreams.any { it.index == savedItemAudio }) {
            return savedItemAudio to TrackSelectionSource.ITEM_SAVED
        }

        // Tier 2A: Saved SEASON fuzzy match
        seasonPref?.let { pref ->
            matchAudioByFingerprint(audioStreams, pref)?.let {
                return it.index to TrackSelectionSource.SERIES_RULE
            }
        }

        // Tier 2B: Saved SERIES fuzzy match
        seriesPref?.let { pref ->
            matchAudioByFingerprint(audioStreams, pref)?.let {
                return it.index to TrackSelectionSource.SERIES_RULE
            }
        }

        // Tier 3: User Profile Language Override -> Server Profile Audio Language
        val preferredLang = resolvePreferredAudioLanguage(userAccount)
        if (preferredLang != null) {
            val matching = audioStreams.filter { languagesMatch(it.language, preferredLang) }
            if (matching.isNotEmpty()) {
                val best = matching.maxWithOrNull(
                    compareBy<MediaStreamInfo>(
                        { if (it.isDefault) 1 else 0 },
                        { it.channels ?: 0 },
                        { -(it.index) },
                    ),
                )
                if (best != null) {
                    return best.index to TrackSelectionSource.USER_PROFILE
                }
            }
        }

        // Fallback: Server default audio stream -> default flag -> first audio stream
        val serverDefault = source.defaultAudioStreamIndex
            ?.takeIf { idx -> audioStreams.any { it.index == idx } }
            ?: audioStreams.firstOrNull { it.isDefault }?.index
            ?: audioStreams.first().index
        return serverDefault to TrackSelectionSource.SERVER_DEFAULT
    }

    private fun resolveSubtitle(
        source: MediaSourceInfo,
        subtitleStreams: List<MediaStreamInfo>,
        selectedAudioStream: MediaStreamInfo?,
        explicitSubtitleIndex: Int?,
        explicitSubtitlesDisabled: Boolean,
        savedItemSelection: PlaybackTrackSelection?,
        itemPref: SavedTrackPreference?,
        seasonPref: SavedTrackPreference?,
        seriesPref: SavedTrackPreference?,
        userAccount: UserAccount?,
    ): Triple<Int?, Boolean, TrackSelectionSource> {
        if (explicitSubtitlesDisabled) {
            return Triple(null, false, TrackSelectionSource.USER_MANUAL)
        }
        if (explicitSubtitleIndex != null) {
            return if (subtitleStreams.any { it.index == explicitSubtitleIndex }) {
                Triple(explicitSubtitleIndex, true, TrackSelectionSource.USER_MANUAL)
            } else {
                Triple(null, false, TrackSelectionSource.USER_MANUAL)
            }
        }

        // Tier 1: Saved ITEM choice
        if (savedItemSelection != null && savedItemSelection.subtitleSelectionSource == TrackSelectionSource.ITEM_SAVED) {
            if (!savedItemSelection.subtitlesEnabled) {
                return Triple(null, false, TrackSelectionSource.ITEM_SAVED)
            }
            val savedIdx = savedItemSelection.subtitleStreamIndex
            if (savedIdx != null && subtitleStreams.any { it.index == savedIdx }) {
                return Triple(savedIdx, true, TrackSelectionSource.ITEM_SAVED)
            }
        }
        if (itemPref != null) {
            if (!itemPref.subtitlesEnabled) {
                return Triple(null, false, TrackSelectionSource.ITEM_SAVED)
            }
            val idx = itemPref.subtitleStreamIndex
            if (idx != null && subtitleStreams.any { it.index == idx }) {
                return Triple(idx, true, TrackSelectionSource.ITEM_SAVED)
            }
        }

        if (subtitleStreams.isEmpty()) {
            return Triple(null, false, TrackSelectionSource.SERVER_DEFAULT)
        }

        // Tier 2A: Saved SEASON preference
        if (seasonPref != null) {
            if (!seasonPref.subtitlesEnabled) {
                return Triple(null, false, TrackSelectionSource.SERIES_RULE)
            }
            matchSubtitleByFingerprint(subtitleStreams, seasonPref)?.let {
                return Triple(it.index, true, TrackSelectionSource.SERIES_RULE)
            }
        }

        // Tier 2B: Saved SERIES preference
        if (seriesPref != null) {
            if (!seriesPref.subtitlesEnabled) {
                return Triple(null, false, TrackSelectionSource.SERIES_RULE)
            }
            matchSubtitleByFingerprint(subtitleStreams, seriesPref)?.let {
                return Triple(it.index, true, TrackSelectionSource.SERIES_RULE)
            }
        }

        // Tier 3: User Profile Override / Server Subtitle Mode
        val effectiveMode = resolveEffectiveSubtitleMode(userAccount)
        val preferredSubLang = resolvePreferredSubtitleLanguage(userAccount)
        val preferredAudioLang = resolvePreferredAudioLanguage(userAccount) ?: preferredSubLang

        return when (effectiveMode) {
            SubtitleSelectionMode.NONE -> {
                Triple(null, false, TrackSelectionSource.USER_PROFILE)
            }

            SubtitleSelectionMode.ONLY_FORCED -> {
                val forced = pickPreferredSubtitle(
                    streams = subtitleStreams.filter { it.isForced },
                    preferredLanguage = preferredSubLang,
                    preferFullDialogue = false,
                )
                Triple(forced?.index, forced != null, TrackSelectionSource.USER_PROFILE)
            }

            SubtitleSelectionMode.SMART -> {
                val audioMatchesPreferred = preferredAudioLang != null &&
                    languagesMatch(selectedAudioStream?.language, preferredAudioLang)
                if (!audioMatchesPreferred) {
                    val fullDialogue = pickPreferredSubtitle(
                        streams = subtitleStreams,
                        preferredLanguage = preferredSubLang,
                        preferFullDialogue = true,
                    )
                    Triple(fullDialogue?.index, fullDialogue != null, TrackSelectionSource.USER_PROFILE)
                } else {
                    val forced = pickPreferredSubtitle(
                        streams = subtitleStreams.filter { it.isForced },
                        preferredLanguage = preferredSubLang,
                        preferFullDialogue = false,
                    )
                    Triple(forced?.index, forced != null, TrackSelectionSource.USER_PROFILE)
                }
            }

            SubtitleSelectionMode.ALWAYS -> {
                val preferred = pickPreferredSubtitle(
                    streams = subtitleStreams,
                    preferredLanguage = preferredSubLang,
                    preferFullDialogue = true,
                ) ?: subtitleStreams.firstOrNull { it.isDefault } ?: subtitleStreams.first()
                Triple(preferred.index, true, TrackSelectionSource.USER_PROFILE)
            }

            SubtitleSelectionMode.DEFAULT,
            SubtitleSelectionMode.USE_USER_PROFILE,
            -> {
                val serverIdx = source.defaultSubtitleStreamIndex
                    ?.takeIf { idx -> subtitleStreams.any { it.index == idx } }
                if (serverIdx != null) {
                    Triple(serverIdx, true, TrackSelectionSource.SERVER_DEFAULT)
                } else {
                    val defaultOrForced = subtitleStreams.firstOrNull {
                        it.isDefault && (preferredSubLang == null || languagesMatch(it.language, preferredSubLang))
                    } ?: subtitleStreams.firstOrNull {
                        it.isForced && (preferredSubLang == null || languagesMatch(it.language, preferredSubLang))
                    }
                    Triple(defaultOrForced?.index, defaultOrForced != null, TrackSelectionSource.SERVER_DEFAULT)
                }
            }
        }
    }

    private fun matchAudioByFingerprint(
        streams: List<MediaStreamInfo>,
        pref: SavedTrackPreference,
    ): MediaStreamInfo? {
        if (pref.audioLanguage == null && pref.audioTitle == null && pref.audioChannels == null) {
            return null
        }
        var best: MediaStreamInfo? = null
        var bestScore = 0
        streams.forEachIndexed { relIdx, stream ->
            var score = 0
            if (pref.audioLanguage != null) {
                if (languagesMatch(stream.language, pref.audioLanguage)) {
                    score += 100
                } else {
                    return@forEachIndexed // Hard requirement when saved language exists
                }
            }
            if (pref.audioChannels != null && stream.channels == pref.audioChannels) score += 20
            if (!pref.audioTitle.isNullOrBlank() &&
                titlesSimilar(stream.title ?: stream.displayTitle, pref.audioTitle)
            ) {
                score += 30
            }
            if (pref.audioRelativeIndex != null && relIdx == pref.audioRelativeIndex) score += 10
            if (stream.isDefault) score += 5
            if (score > bestScore) {
                bestScore = score
                best = stream
            }
        }
        return best
    }

    private fun matchSubtitleByFingerprint(
        streams: List<MediaStreamInfo>,
        pref: SavedTrackPreference,
    ): MediaStreamInfo? {
        if (pref.subtitleLanguage == null && pref.subtitleTitle == null) return null
        var best: MediaStreamInfo? = null
        var bestScore = 0
        streams.forEachIndexed { relIdx, stream ->
            var score = 0
            if (pref.subtitleLanguage != null) {
                if (languagesMatch(stream.language, pref.subtitleLanguage)) {
                    score += 100
                } else {
                    return@forEachIndexed
                }
            }
            val signsAndSongs = isSignsAndSongsTrack(stream)
            if (signsAndSongs == pref.subtitleSignsSongs) score += 45 else score -= 25
            if (stream.isForced == pref.subtitleForced) score += 35 else score -= 15
            if (stream.isHearingImpaired == pref.subtitleSdh) score += 20
            if (stream.isExternal == pref.subtitleExternal) score += 12
            if (stream.isDefault == pref.subtitleDefault) score += 8
            if (pref.subtitleRelativeIndex != null && relIdx == pref.subtitleRelativeIndex) score += 10
            if (!pref.subtitleTitle.isNullOrBlank() &&
                titlesSimilar(stream.title ?: stream.displayTitle, pref.subtitleTitle)
            ) {
                score += 30
            }
            if (score > bestScore) {
                bestScore = score
                best = stream
            }
        }
        return best
    }

    private fun pickPreferredSubtitle(
        streams: List<MediaStreamInfo>,
        preferredLanguage: String?,
        preferFullDialogue: Boolean,
    ): MediaStreamInfo? {
        if (streams.isEmpty()) return null
        val candidates = if (preferredLanguage != null) {
            streams.filter { languagesMatch(it.language, preferredLanguage) }
        } else {
            streams
        }
        if (candidates.isEmpty()) return null

        return candidates.maxWithOrNull(
            compareBy<MediaStreamInfo>(
                {
                    if (preferFullDialogue) {
                        if (!it.isForced && !isSignsAndSongsTrack(it)) 2 else if (!it.isForced) 1 else 0
                    } else {
                        if (it.isForced) 1 else 0
                    }
                },
                { if (!it.isHearingImpaired) 1 else 0 },
                { if (it.isDefault) 1 else 0 },
                { if (!it.isExternal) 1 else 0 },
                { -(it.index) },
            ),
        )
    }

    private fun resolvePreferredAudioLanguage(userAccount: UserAccount?): String? {
        val overrides: UserProfileLanguageOverrides? = userAccount?.languageOverrides
        return normalizeLanguage(overrides?.preferredAudioLanguage)
            ?: normalizeLanguage(userAccount?.serverAudioLanguage)
    }

    private fun resolvePreferredSubtitleLanguage(userAccount: UserAccount?): String? {
        val overrides: UserProfileLanguageOverrides? = userAccount?.languageOverrides
        return normalizeLanguage(overrides?.preferredSubtitleLanguage)
            ?: normalizeLanguage(userAccount?.serverSubtitleLanguage)
    }

    private fun resolveEffectiveSubtitleMode(userAccount: UserAccount?): SubtitleSelectionMode {
        val override = userAccount?.languageOverrides?.subtitleMode
        if (override != null && override != SubtitleSelectionMode.USE_USER_PROFILE) {
            return override
        }
        return userAccount?.serverSubtitleMode ?: SubtitleSelectionMode.DEFAULT
    }

    private fun titlesSimilar(a: String?, b: String?): Boolean {
        val normA = a?.trim()?.lowercase().orEmpty()
        val normB = b?.trim()?.lowercase().orEmpty()
        if (normA.isEmpty() || normB.isEmpty()) return false
        return normA == normB || normA.contains(normB) || normB.contains(normA)
    }

    companion object {
        private val SIGNS_SONGS_REGEX = Regex(
            pattern = """\b(signs?|songs?|lyrics?|s\s*&\s*s|typeset(ting)?|karaoke)\b""",
            option = RegexOption.IGNORE_CASE,
        )

        private val ISO_LANGUAGE_ALIASES: Map<String, String> = mapOf(
            "en" to "eng", "eng" to "eng",
            "ja" to "jpn", "jpn" to "jpn", "jp" to "jpn",
            "es" to "spa", "spa" to "spa",
            "fr" to "fra", "fre" to "fra", "fra" to "fra",
            "de" to "deu", "ger" to "deu", "deu" to "deu",
            "it" to "ita", "ita" to "ita",
            "pt" to "por", "por" to "por",
            "ru" to "rus", "rus" to "rus",
            "ko" to "kor", "kor" to "kor",
            "zh" to "zho", "chi" to "zho", "zho" to "zho",
            "hi" to "hin", "hin" to "hin",
            "ar" to "ara", "ara" to "ara",
            "nl" to "nld", "dut" to "nld", "nld" to "nld",
            "pl" to "pol", "pol" to "pol",
            "sv" to "swe", "swe" to "swe",
            "tr" to "tur", "tur" to "tur",
        )

        /**
         * Edge Case #12: Anime "Signs & Songs" subtitle heuristic so full dialogue tracks
         * aren't mistakenly swapped with signs-only tracks across episodes.
         */
        fun isSignsAndSongsTrack(stream: MediaStreamInfo): Boolean {
            val combined = "${stream.title.orEmpty()} ${stream.displayTitle.orEmpty()}"
            return SIGNS_SONGS_REGEX.containsMatchIn(combined)
        }

        fun normalizeLanguage(raw: String?): String? {
            val cleaned = raw?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_')
                ?.takeIf { it.isNotEmpty() && it != "und" && it != "any" }
                ?: return null
            return ISO_LANGUAGE_ALIASES[cleaned] ?: cleaned
        }

        fun languagesMatch(a: String?, b: String?): Boolean {
            val normA = normalizeLanguage(a) ?: return false
            val normB = normalizeLanguage(b) ?: return false
            return normA == normB
        }
    }
}
