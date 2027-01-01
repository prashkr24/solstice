package app.solstice.jellyfin.feature.livetv

import app.solstice.jellyfin.core.model.EpgPreferences
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.LiveTvTab
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import kotlin.math.max
import kotlin.math.min

/**
 * Filter & display flags for the Live TV guide and channel views.
 */
data class LiveTvFilterState(
    val favoritesOnly: Boolean = false,
    val hdOnly: Boolean = false,
    val selectedCategory: ProgramCategory? = null,
    val showIndicators: Boolean = true,
) {
    val activeCount: Int
        get() = listOf(
            favoritesOnly,
            hdOnly,
            selectedCategory != null,
        ).count { it }
}

/**
 * Focused or selected program entry paired with its parent channel for instant inspection
 * in the top/bottom guide banner or program action sheet.
 */
data class SelectedProgramContext(
    val program: TvProgram,
    val channel: TvChannel,
)

/**
 * Complete UI state for `:feature:livetv` shared across 10-foot Android TV and Phone/Tablet.
 */
data class LiveTvUiState(
    val activeTab: LiveTvTab = LiveTvTab.GUIDE,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isLoadingMoreChannels: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,

    // Clock & 48-hour EPG timeline window
    val nowEpochMs: Long = System.currentTimeMillis(),
    val windowStartEpochMs: Long = alignToHalfHourFloor(System.currentTimeMillis()),
    val windowEndEpochMs: Long = alignToHalfHourFloor(System.currentTimeMillis()) + EPG_WINDOW_DURATION_MS,
    val timelineScrollTargetEpochMs: Long = alignToHalfHourFloor(System.currentTimeMillis()),
    val timelineScrollRevision: Int = 0,

    // Raw & paginated domain data
    val channels: List<TvChannel> = emptyList(),
    val totalChannelCount: Int = 0,
    val hasMoreChannels: Boolean = false,
    val programsByChannelId: Map<String, List<TvProgram>> = emptyMap(),
    val onNowPrograms: List<TvProgram> = emptyList(),
    val scheduledTimers: List<RecordingTimer> = emptyList(),
    val seriesTimers: List<SeriesTimer> = emptyList(),
    val recordings: List<RecordingItem> = emptyList(),
    val recordingFolders: List<LibraryInfo> = emptyList(),
    val selectedRecordingFolderId: String? = null,

    // Preferences & filters
    val epgPreferences: EpgPreferences = EpgPreferences(),
    val filters: LiveTvFilterState = LiveTvFilterState(),
    val enableMediaManagement: Boolean = false,

    // Focus, detail banner & action sheets
    val focusedProgram: SelectedProgramContext? = null,
    val activeProgramSheet: SelectedProgramContext? = null,
    val pendingDeleteRecording: RecordingItem? = null,
    val showGuideOptionsSheet: Boolean = false,
    val showCategorySheet: Boolean = false,
    val busyActionIds: Set<String> = emptySet(),
) {
    /**
     * Channels ordered per user preferences (favorites first, recently watched) and filtered
     * by active chips (`Favorites`, `HD`, `Category`).
     */
    val visibleChannels: List<TvChannel>
        get() {
            val filtered = channels.filter { channel ->
                if (filters.favoritesOnly && !channel.isFavorite) return@filter false
                if (filters.hdOnly && !channel.isLikelyHd()) return@filter false
                val category = filters.selectedCategory
                if (category != null) {
                    val channelPrograms = programsByChannelId[channel.id].orEmpty()
                    val matchesNow = channel.currentProgram?.matchesCategory(category) == true
                    val matchesGrid = channelPrograms.any { it.matchesCategory(category) }
                    if (!matchesNow && !matchesGrid) return@filter false
                }
                true
            }
            return filtered.sortedWith(
                compareByDescending<TvChannel> {
                    if (epgPreferences.favoriteChannelsFirst) it.isFavorite else false
                }.thenByDescending {
                    if (epgPreferences.sortByRecentlyWatched) it.lastWatchedEpochMs ?: Long.MIN_VALUE else 0L
                }.thenBy {
                    it.number?.toDoubleOrNull() ?: Double.MAX_VALUE
                }.thenBy {
                    it.name.lowercase()
                },
            )
        }

    /**
     * On-Now programs filtered consistently by active filter chips.
     */
    val visibleOnNowPrograms: List<TvProgram>
        get() {
            val channelById = channels.associateBy { it.id }
            return onNowPrograms.filter { program ->
                val ch = channelById[program.channelId]
                if (filters.favoritesOnly && ch?.isFavorite != true) return@filter false
                if (filters.hdOnly && ch?.isLikelyHd() != true) return@filter false
                val category = filters.selectedCategory
                if (category != null && !program.matchesCategory(category)) return@filter false
                true
            }
        }

    val activeRecordingsCount: Int
        get() = scheduledTimers.count { it.isInProgress } + recordings.count { it.isActiveRecording }

    companion object {
        const val EPG_WINDOW_HOURS: Int = 48
        const val EPG_WINDOW_DURATION_MS: Long = EPG_WINDOW_HOURS * 60L * 60L * 1000L
        const val HALF_HOUR_MS: Long = 30L * 60L * 1000L
        const val INITIAL_CHANNEL_PAGE_SIZE: Int = 25
        const val ROLLING_CHANNEL_PAGE_SIZE: Int = 100
    }
}

/**
 * Floors an epoch millisecond timestamp to its 30-minute boundary so time ruler columns stay exact.
 */
fun alignToHalfHourFloor(epochMs: Long): Long {
    val halfHour = LiveTvUiState.HALF_HOUR_MS
    return (epochMs / halfHour) * halfHour
}

/**
 * Heuristic for HD channel filtering when channel metadata encodes `HD`, `UHD`, `4K`, or `1080`.
 */
fun TvChannel.isLikelyHd(): Boolean {
    val upperName = name.uppercase()
    val upperType = channelType.uppercase()
    return upperName.contains("HD") ||
        upperName.contains("4K") ||
        upperName.contains("UHD") ||
        upperName.contains("1080") ||
        upperType.contains("HD")
}

/**
 * Returns true if this [TvProgram] belongs to [category] via its primary category, categories list, or flags.
 */
fun TvProgram.matchesCategory(category: ProgramCategory): Boolean {
    if (isPlaceholderGap) return false
    if (primaryCategory == category || category in categories) return true
    return when (category) {
        ProgramCategory.MOVIE -> isMovie
        ProgramCategory.SPORTS -> isSports
        ProgramCategory.NEWS -> isNews
        ProgramCategory.KIDS -> isKids
        ProgramCategory.SERIES -> isSeries
        ProgramCategory.LIVE -> isLive
        ProgramCategory.PREMIERE -> isPremiere
        ProgramCategory.REPEAT -> isRepeat
        ProgramCategory.OTHER -> primaryCategory == ProgramCategory.OTHER
    }
}

/**
 * Resolves the highest-signal [ProgramCategory] for color-coding EPG program blocks.
 */
fun TvProgram.effectiveCategory(): ProgramCategory = when {
    isPlaceholderGap -> ProgramCategory.OTHER
    primaryCategory != ProgramCategory.OTHER -> primaryCategory
    isLive -> ProgramCategory.LIVE
    isSports -> ProgramCategory.SPORTS
    isMovie -> ProgramCategory.MOVIE
    isNews -> ProgramCategory.NEWS
    isKids -> ProgramCategory.KIDS
    isPremiere -> ProgramCategory.PREMIERE
    isSeries -> ProgramCategory.SERIES
    isRepeat -> ProgramCategory.REPEAT
    else -> categories.firstOrNull() ?: ProgramCategory.OTHER
}

/**
 * Clips programs to `[windowStartEpochMs, windowEndEpochMs]` and fills every schedule gap
 * with `"No guide data"` placeholder slots so every channel row spans the exact 48-hour width
 * with zero visual alignment drift.
 */
fun normalizeAndFillEpgGaps(
    channel: TvChannel,
    rawPrograms: List<TvProgram>,
    windowStartEpochMs: Long,
    windowEndEpochMs: Long,
): List<TvProgram> {
    if (windowEndEpochMs <= windowStartEpochMs) return emptyList()

    val sorted = rawPrograms
        .filter { it.endEpochMs > windowStartEpochMs && it.startEpochMs < windowEndEpochMs }
        .sortedBy { it.startEpochMs }

    val result = mutableListOf<TvProgram>()
    var cursor = windowStartEpochMs
    var gapIndex = 0

    for (program in sorted) {
        val clippedStart = max(program.startEpochMs, cursor)
        val clippedEnd = min(program.endEpochMs, windowEndEpochMs)
        if (clippedEnd <= clippedStart) continue

        if (clippedStart > cursor) {
            result += createGapPlaceholders(
                channel = channel,
                gapStartMs = cursor,
                gapEndMs = clippedStart,
                startIndex = gapIndex,
            ).also { gapIndex += it.size }
        }

        result += program.copy(
            channelNumber = program.channelNumber ?: channel.number,
            channelName = program.channelName ?: channel.name,
            startEpochMs = clippedStart,
            endEpochMs = clippedEnd,
        )
        cursor = clippedEnd
    }

    if (cursor < windowEndEpochMs) {
        result += createGapPlaceholders(
            channel = channel,
            gapStartMs = cursor,
            gapEndMs = windowEndEpochMs,
            startIndex = gapIndex,
        )
    }

    return result
}

/**
 * Splits long missing-data spans into manageable 2-hour placeholder blocks so TV D-pad
 * horizontal navigation never jumps across 24 hours in a single keypress.
 */
private fun createGapPlaceholders(
    channel: TvChannel,
    gapStartMs: Long,
    gapEndMs: Long,
    startIndex: Int,
): List<TvProgram> {
    val maxBlockMs = 2L * 60L * 60L * 1000L
    val blocks = mutableListOf<TvProgram>()
    var cursor = gapStartMs
    var idx = startIndex
    while (cursor < gapEndMs) {
        val nextEnd = min(cursor + maxBlockMs, gapEndMs)
        blocks += TvProgram(
            id = "gap_${channel.id}_${cursor}_$idx",
            channelId = channel.id,
            channelNumber = channel.number,
            channelName = channel.name,
            title = "No guide data",
            startEpochMs = cursor,
            endEpochMs = nextEnd,
            primaryCategory = ProgramCategory.OTHER,
            isPlaceholderGap = true,
        )
        cursor = nextEnd
        idx++
    }
    return blocks
}

fun ProgramCategory.displayLabel(): String = when (this) {
    ProgramCategory.MOVIE -> "Movies"
    ProgramCategory.SPORTS -> "Sports"
    ProgramCategory.NEWS -> "News"
    ProgramCategory.KIDS -> "Kids"
    ProgramCategory.SERIES -> "Series"
    ProgramCategory.LIVE -> "Live"
    ProgramCategory.PREMIERE -> "Premiere"
    ProgramCategory.REPEAT -> "Repeat"
    ProgramCategory.OTHER -> "General"
}
