package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ProgramCategory {
    MOVIE,
    SPORTS,
    NEWS,
    KIDS,
    SERIES,
    LIVE,
    PREMIERE,
    REPEAT,
    OTHER,
}

@Serializable
data class TvProgram(
    val id: String,
    val channelId: String,
    val channelNumber: String? = null,
    val channelName: String? = null,
    val title: String,
    val episodeTitle: String? = null,
    val overview: String? = null,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val imageUrl: String? = null,
    val primaryCategory: ProgramCategory = ProgramCategory.OTHER,
    val categories: List<ProgramCategory> = emptyList(),
    val isLive: Boolean = false,
    val isPremiere: Boolean = false,
    val isRepeat: Boolean = false,
    val isSeries: Boolean = false,
    val isMovie: Boolean = false,
    val isNews: Boolean = false,
    val isSports: Boolean = false,
    val isKids: Boolean = false,
    val timerId: String? = null,
    val seriesTimerId: String? = null,
    val officialRating: String? = null,
    val productionYear: Int? = null,
    val isPlaceholderGap: Boolean = false,
) {
    val isRecordingScheduled: Boolean
        get() = timerId != null || seriesTimerId != null

    val durationMs: Long
        get() = (endEpochMs - startEpochMs).coerceAtLeast(0L)

    fun progressAt(nowEpochMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return ((nowEpochMs - startEpochMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }
}

@Serializable
data class TvChannel(
    val id: String,
    val number: String? = null,
    val name: String,
    val logoUrl: String? = null,
    val currentProgram: TvProgram? = null,
    val nextProgram: TvProgram? = null,
    val isFavorite: Boolean = false,
    val lastWatchedEpochMs: Long? = null,
    val channelType: String = "TV",
)

@Serializable
data class EpgGridData(
    val channels: List<TvChannel> = emptyList(),
    val programsByChannelId: Map<String, List<TvProgram>> = emptyMap(),
    val windowStartEpochMs: Long = 0L,
    val windowEndEpochMs: Long = 0L,
    val totalChannelCount: Int = channels.size,
)

@Serializable
data class EpgPreferences(
    val showHeader: Boolean = true,
    val favoriteChannelsFirst: Boolean = true,
    val sortByRecentlyWatched: Boolean = false,
    val colorCodePrograms: Boolean = true,
    val instantTune: Boolean = false,
    val showChannelNumbers: Boolean = true,
    val defaultPrePaddingSeconds: Int = 60,
    val defaultPostPaddingSeconds: Int = 120,
)

@Serializable
data class RecordingTimer(
    val id: String,
    val programId: String? = null,
    val channelId: String,
    val channelName: String? = null,
    val name: String,
    val overview: String? = null,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val prePaddingSeconds: Int = 0,
    val postPaddingSeconds: Int = 0,
    val status: String = "New",
    val seriesTimerId: String? = null,
    val imageUrl: String? = null,
    val isInProgress: Boolean = false,
)

@Serializable
data class SeriesTimer(
    val id: String,
    val name: String,
    val channelId: String? = null,
    val channelName: String? = null,
    val recordAnyTime: Boolean = false,
    val recordAnyChannel: Boolean = false,
    val recordNewOnly: Boolean = true,
    val keepUpTo: Int = 0,
    val prePaddingSeconds: Int = 0,
    val postPaddingSeconds: Int = 0,
    val days: List<String> = emptyList(),
    val imageUrl: String? = null,
)

@Serializable
data class RecordingItem(
    val id: String,
    val name: String,
    val episodeTitle: String? = null,
    val channelName: String? = null,
    val startEpochMs: Long? = null,
    val runTimeTicks: Long? = null,
    val overview: String? = null,
    val imageUrl: String? = null,
    val seriesId: String? = null,
    val status: String? = null,
    val isActiveRecording: Boolean = false,
    val filePath: String? = null,
    val canDelete: Boolean = false,
)
