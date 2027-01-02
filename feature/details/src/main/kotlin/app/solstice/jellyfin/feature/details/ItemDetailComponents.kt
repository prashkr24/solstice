package app.solstice.jellyfin.feature.details

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.ExtraType
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.TrailerInfo
import app.solstice.jellyfin.core.model.VideoRangeType
import java.util.Locale

internal fun formatTimestampMs(positionMs: Long): String {
    val totalSec = (positionMs / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

internal fun extraTypeLabel(extraType: ExtraType?): String =
    when (extraType) {
        ExtraType.TRAILER -> "Trailer"
        ExtraType.BEHIND_THE_SCENES -> "Behind the Scenes"
        ExtraType.DELETED_SCENE -> "Deleted Scene"
        ExtraType.INTERVIEW -> "Interview"
        ExtraType.SCENE -> "Scene"
        ExtraType.SAMPLE -> "Sample"
        ExtraType.FEATURETTE -> "Featurette"
        ExtraType.SHORT -> "Short"
        ExtraType.CLIP -> "Clip"
        else -> "Extra"
    }

internal fun buildDetailTechBadges(
    item: MediaItem,
    source: MediaSourceInfo?,
): List<String> = buildList {
    val video = source?.videoStream
    val width = video?.width ?: 0
    val height = video?.height ?: 0
    when {
        width >= 3800 || height >= 2100 || item.is4k -> add("4K")
        width >= 1900 || height >= 1060 -> add("1080p")
        width >= 1260 || height >= 700 -> add("720p")
    }
    when (video?.videoRangeType) {
        VideoRangeType.DOVI,
        VideoRangeType.DOVI_WITH_HDR10,
        VideoRangeType.DOVI_WITH_HLG,
        VideoRangeType.DOVI_WITH_SDR,
        VideoRangeType.DOVI_WITH_EL,
        VideoRangeType.DOVI_WITH_HDR10_PLUS,
        VideoRangeType.DOVI_WITH_EL_HDR10_PLUS -> add("Dolby Vision")
        VideoRangeType.HDR10_PLUS -> add("HDR10+")
        VideoRangeType.HDR10 -> add("HDR10")
        VideoRangeType.HLG -> add("HLG")
        else -> if (item.isDolbyVision) add("Dolby Vision") else if (item.isHdr) add("HDR")
    }
    video?.codec?.uppercase(Locale.US)?.let { codec ->
        when {
            codec.contains("HEVC") || codec.contains("H265") -> add("HEVC")
            codec.contains("AV1") -> add("AV1")
            codec.contains("H264") || codec.contains("AVC") -> add("H.264")
            else -> add(codec)
        }
    }
    val audio = source?.audioStreams?.firstOrNull()
    val audioTitle = (audio?.displayTitle ?: audio?.profile ?: audio?.codec).orEmpty()
    when {
        audioTitle.contains("Atmos", ignoreCase = true) -> add("Dolby Atmos")
        audio?.codec.equals("truehd", true) -> add("TrueHD")
        audio?.codec.equals("dts", true) -> add("DTS")
        audio?.codec.equals("eac3", true) -> add("DD+")
        audio?.codec.equals("ac3", true) -> add("DD 5.1")
    }
    audio?.channelLayout?.takeIf { it.isNotBlank() }?.let { layout ->
        if (none { it.contains(layout, ignoreCase = true) }) add(layout)
    }
    if (item.mediaSources.size > 1) {
        add("${item.mediaSources.size} Versions")
    }
}

internal fun MediaStreamInfo.shortTrackLabel(fallbackPrefix: String): String {
    displayTitle?.takeIf { it.isNotBlank() }?.let { return it }
    val parts = buildList {
        language?.uppercase(Locale.US)?.let(::add)
        codec?.uppercase(Locale.US)?.let(::add)
        channelLayout?.let(::add)
        if (isForced) add("Forced")
        if (isHearingImpaired) add("SDH")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ") ?: "$fallbackPrefix #$index"
}

/**
 * Launches a remote trailer URL cleanly, preferring `vnd.youtube://` (SmartTube / YouTube TV)
 * for YouTube URLs and gracefully falling back to a standard `ACTION_VIEW` chooser.
 */
internal fun launchRemoteTrailer(
    context: Context,
    url: String,
    preferredComponent: String = "",
) {
    val youtubeId = extractYouTubeVideoId(url)
    val candidates = buildList {
        if (preferredComponent.isNotBlank()) {
            ComponentName.unflattenFromString(preferredComponent)?.let { cn ->
                add(
                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        component = cn
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
            }
        }
        if (youtubeId != null) {
            add(
                Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$youtubeId")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
        }
        add(
            Intent.createChooser(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                "Open Trailer",
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    for (intent in candidates) {
        val launched = runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
}

internal fun extractYouTubeVideoId(url: String): String? {
    val patterns = listOf(
        Regex("(?:youtube\\.com/watch\\?.*v=)([A-Za-z0-9_-]{11})"),
        Regex("(?:youtu\\.be/)([A-Za-z0-9_-]{11})"),
        Regex("(?:youtube\\.com/embed/)([A-Za-z0-9_-]{11})"),
    )
    for (regex in patterns) {
        regex.find(url)?.groupValues?.getOrNull(1)?.let { return it }
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailsAdaptiveModal(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    content: @Composable (firstFocus: FocusRequester) -> Unit,
) {
    if (!visible) return
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val firstFocus = remember { FocusRequester() }

    if (layoutInfo.isTv) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            LaunchedEffect(Unit) {
                runCatching { firstFocus.requestFocus() }
            }
            val shape = RoundedCornerShape(SolsticeTheme.spacing.dialogRadius)
            Column(
                modifier = Modifier
                    .widthIn(min = 440.dp, max = 640.dp)
                    .heightIn(max = 560.dp)
                    .clip(shape)
                    .background(colorScheme.surface, shape)
                    .border(1.dp, extended.glassBorder, shape)
                    .padding(24.dp)
                    .solsticeFocusGroup(fallback = firstFocus),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = SolsticeTheme.typography.titleLarge,
                            color = colorScheme.onBackground,
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = SolsticeTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        size = 40.dp,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                content(firstFocus)
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = colorScheme.surface,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            ) {
                Text(
                    text = title,
                    style = SolsticeTheme.typography.titleLarge,
                    color = colorScheme.onBackground,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                content(firstFocus)
            }
        }
    }
}

@Composable
internal fun MediaSourcePickerModal(
    visible: Boolean,
    sources: List<MediaSourceInfo>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    DetailsAdaptiveModal(
        visible = visible,
        title = "Select Version",
        subtitle = "Persisted for this title",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sources.forEachIndexed { idx, source ->
                val active = source.id == selectedId
                val detail = listOfNotNull(
                    source.container?.uppercase(Locale.US),
                    source.videoStream?.let { v -> "${v.width ?: "?"}×${v.height ?: "?"} ${v.codec?.uppercase(Locale.US).orEmpty()}".trim() },
                    source.bitRateBps?.let { "${it / 1_000_000} Mbps" },
                ).joinToString(" · ")
                SolsticeGlassPillButton(
                    text = if (detail.isNotBlank()) "${source.name} ($detail)" else source.name,
                    icon = if (active) Icons.Rounded.Check else Icons.Rounded.Hd,
                    active = active,
                    onClick = {
                        onSelect(source.id)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier),
                )
            }
        }
    }
}

@Composable
internal fun AudioTrackPickerModal(
    visible: Boolean,
    streams: List<MediaStreamInfo>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    DetailsAdaptiveModal(
        visible = visible,
        title = "Audio Track",
        subtitle = "Pre-playback selection saved automatically",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            streams.forEachIndexed { idx, stream ->
                val active = stream.index == selectedIndex
                SolsticeGlassPillButton(
                    text = stream.shortTrackLabel("Audio"),
                    icon = if (active) Icons.Rounded.Check else Icons.Rounded.Audiotrack,
                    active = active,
                    onClick = {
                        onSelect(stream.index)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier),
                )
            }
        }
    }
}

@Composable
internal fun SubtitleTrackPickerModal(
    visible: Boolean,
    streams: List<MediaStreamInfo>,
    selectedIndex: Int?,
    onSelect: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    DetailsAdaptiveModal(
        visible = visible,
        title = "Subtitle Track",
        subtitle = "Pre-playback selection saved automatically",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SolsticeGlassPillButton(
                text = "Off (No Subtitles)",
                icon = if (selectedIndex == null) Icons.Rounded.Check else Icons.Rounded.SubtitlesOff,
                active = selectedIndex == null,
                onClick = {
                    onSelect(null)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(firstFocus),
            )
            streams.forEach { stream ->
                val active = stream.index == selectedIndex
                SolsticeGlassPillButton(
                    text = stream.shortTrackLabel("Subtitle"),
                    icon = if (active) Icons.Rounded.Check else Icons.Rounded.Subtitles,
                    active = active,
                    onClick = {
                        onSelect(stream.index)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun TrailerPickerModal(
    visible: Boolean,
    trailers: List<TrailerInfo>,
    onSelectTrailer: (TrailerInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    DetailsAdaptiveModal(
        visible = visible,
        title = "Trailers",
        subtitle = "Choose a local or remote trailer",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            trailers.forEachIndexed { idx, trailer ->
                val suffix = if (trailer.isLocal) " (Local)" else " (External)"
                SolsticeGlassPillButton(
                    text = "${trailer.name}$suffix",
                    icon = if (trailer.isLocal) Icons.Rounded.Movie else Icons.Rounded.PlayCircle,
                    onClick = {
                        onSelectTrailer(trailer)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier),
                )
            }
        }
    }
}

@Composable
internal fun MediaInfoModal(
    visible: Boolean,
    item: MediaItem?,
    source: MediaSourceInfo?,
    onDismiss: () -> Unit,
) {
    if (item == null) return
    DetailsAdaptiveModal(
        visible = visible,
        title = "Media Information",
        subtitle = item.name,
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            InfoLine("Container", source?.container?.uppercase(Locale.US) ?: "Unknown")
            source?.sizeBytes?.let { bytes ->
                InfoLine("File Size", String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0)))
            }
            source?.bitRateBps?.let { bps ->
                InfoLine("Bitrate", String.format(Locale.US, "%.1f Mbps", bps / 1_000_000.0))
            }
            source?.videoStream?.let { v ->
                InfoLine(
                    "Video",
                    listOfNotNull(
                        v.codec?.uppercase(Locale.US),
                        v.profile,
                        v.width?.let { w -> "${w}×${v.height}" },
                        v.averageFrameRate?.let { String.format(Locale.US, "%.2f fps", it) },
                        v.videoRangeType.name,
                    ).joinToString(" · "),
                )
            }
            source?.audioStreams?.forEachIndexed { idx, a ->
                InfoLine("Audio ${idx + 1}", a.shortTrackLabel("Audio"))
            }
            source?.subtitleStreams?.take(8)?.forEachIndexed { idx, s ->
                InfoLine("Subtitle ${idx + 1}", s.shortTrackLabel("Subtitle"))
            }
            (source?.path ?: item.path)?.let { path ->
                InfoLine("Path", path)
            }
            Spacer(modifier = Modifier.height(6.dp))
            SolsticePrimaryPillButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.End)
                    .focusRequester(firstFocus),
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(Locale.US),
            style = SolsticeTheme.typography.labelSmall,
            color = SolsticeTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = SolsticeTheme.typography.bodyMedium,
            color = SolsticeTheme.colorScheme.onSurface,
        )
    }
}

@Composable
internal fun DetailsAddToPlaylistModal(
    visible: Boolean,
    itemTitle: String,
    playlists: List<MediaItem>,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember(visible) { mutableStateOf("") }
    DetailsAdaptiveModal(
        visible = visible,
        title = "Add to Playlist",
        subtitle = itemTitle,
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("New playlist name...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SolsticeTheme.colorScheme.primary,
                        unfocusedBorderColor = SolsticeTheme.extended.glassBorder,
                        focusedTextColor = SolsticeTheme.colorScheme.onBackground,
                        unfocusedTextColor = SolsticeTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstFocus),
                )
                SolsticePrimaryPillButton(
                    text = "Create",
                    icon = Icons.Rounded.Add,
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onCreatePlaylist(newName.trim())
                        onDismiss()
                    },
                )
            }
            playlists.forEach { playlist ->
                SolsticeGlassPillButton(
                    text = playlist.name,
                    icon = Icons.Rounded.PlaylistAdd,
                    onClick = {
                        onSelectPlaylist(playlist.id)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun DeleteConfirmationModal(
    visible: Boolean,
    itemTitle: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DetailsAdaptiveModal(
        visible = visible,
        title = "Delete from Server?",
        subtitle = "This permanently deletes \"$itemTitle\" from your Jellyfin server.",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            SolsticeGlassPillButton(
                text = "Cancel",
                onClick = onDismiss,
                modifier = Modifier.focusRequester(firstFocus),
            )
            SolsticePrimaryPillButton(
                text = "Delete Permanently",
                icon = Icons.Rounded.DeleteForever,
                onClick = {
                    onDismiss()
                    onConfirm()
                },
            )
        }
    }
}
