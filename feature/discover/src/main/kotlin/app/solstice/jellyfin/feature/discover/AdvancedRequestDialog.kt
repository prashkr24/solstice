package app.solstice.jellyfin.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Text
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
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import java.util.Locale

/**
 * Advanced Seerr Request Dialog / Sheet supporting HD vs 4K selection, TV Season multi-select,
 * Radarr / Sonarr Server picker, Quality Profile picker, and Root Folder picker (w/ free space).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdvancedRequestDialog(
    details: SeerrMediaDetails,
    arrServers: List<SeerrArrServer>,
    initialIs4k: Boolean,
    isSubmitting: Boolean,
    onSubmit: (SeerrRequestPayload) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val isTvShow = details.item.mediaType == SeerrMediaType.TV

    var is4k by remember(initialIs4k) { mutableStateOf(initialIs4k && details.canRequest4k) }
    var selectedSeasons by remember(details) {
        val defaultSeasons = details.seasons
            .filter { it.seasonNumber > 0 }
            .map { it.seasonNumber }
            .toSet()
        mutableStateOf(defaultSeasons)
    }

    val matchingServers = remember(arrServers, is4k) {
        val filtered = arrServers.filter { it.is4k == is4k }
        filtered.ifEmpty { arrServers }
    }

    var selectedServerId by remember(matchingServers) {
        mutableStateOf(
            matchingServers.firstOrNull { it.isDefault }?.id ?: matchingServers.firstOrNull()?.id,
        )
    }
    val activeServer = matchingServers.firstOrNull { it.id == selectedServerId } ?: matchingServers.firstOrNull()

    var selectedProfileId by remember(activeServer) {
        mutableStateOf(activeServer?.qualityProfiles?.firstOrNull()?.id)
    }
    var selectedRootFolder by remember(activeServer) {
        mutableStateOf(activeServer?.rootFolders?.firstOrNull()?.path)
    }

    val submitFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { submitFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(SolsticeTheme.spacing.dialogRadius)
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 560.dp)
                .heightIn(max = 620.dp)
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(colorScheme.surface, shape)
                .border(1.dp, extended.glassBorder, shape)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProjectorBeamEyebrow(text = if (is4k) "4K ADVANCED REQUEST" else "ADVANCED REQUEST")
            Text(
                text = details.item.title,
                style = SolsticeTheme.typography.headlineSmall,
                color = colorScheme.onBackground,
            )

            // HD vs 4K Quality Tier
            if (details.canRequest4k) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quality Tier",
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.solsticeFocusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SolsticeFilterChip(
                            label = "Standard HD",
                            selected = !is4k,
                            leadingIcon = if (!is4k) Icons.Rounded.Check else null,
                            onClick = { is4k = false },
                        )
                        SolsticeFilterChip(
                            label = "4K Ultra HD",
                            selected = is4k,
                            leadingIcon = if (is4k) Icons.Rounded.Check else null,
                            onClick = { is4k = true },
                        )
                    }
                }
            }

            // TV Season Multi-Select
            if (isTvShow && details.seasons.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Select Seasons (${selectedSeasons.size}/${details.seasons.size})",
                            style = SolsticeTheme.typography.titleSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                        SolsticeFilterChip(
                            label = if (selectedSeasons.size == details.seasons.size) "Clear All" else "All Seasons",
                            selected = selectedSeasons.size == details.seasons.size,
                            onClick = {
                                selectedSeasons = if (selectedSeasons.size == details.seasons.size) {
                                    emptySet()
                                } else {
                                    details.seasons.map { it.seasonNumber }.toSet()
                                }
                            },
                        )
                    }
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        details.seasons.forEach { season ->
                            val isSelected = season.seasonNumber in selectedSeasons
                            val label = if (season.seasonNumber == 0) {
                                "Specials"
                            } else {
                                "S%02d (%d ep)".format(Locale.US, season.seasonNumber, season.episodeCount)
                            }
                            SolsticeFilterChip(
                                label = label,
                                selected = isSelected,
                                leadingIcon = if (isSelected) Icons.Rounded.Check else null,
                                onClick = {
                                    selectedSeasons = if (isSelected) {
                                        selectedSeasons - season.seasonNumber
                                    } else {
                                        selectedSeasons + season.seasonNumber
                                    }
                                },
                            )
                        }
                    }
                }
            }

            // Radarr / Sonarr Server Picker
            if (matchingServers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isTvShow) "Sonarr Server" else "Radarr Server",
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        matchingServers.forEach { server ->
                            val selected = server.id == activeServer?.id
                            SolsticeFilterChip(
                                label = if (server.is4k) "${server.name} (4K)" else server.name,
                                selected = selected,
                                leadingIcon = if (selected) Icons.Rounded.Check else null,
                                onClick = { selectedServerId = server.id },
                            )
                        }
                    }
                }
            }

            // Quality Profile Picker
            val profiles = activeServer?.qualityProfiles.orEmpty()
            if (profiles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quality Profile",
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        profiles.forEach { profile ->
                            val selected = profile.id == selectedProfileId
                            SolsticeFilterChip(
                                label = profile.name,
                                selected = selected,
                                leadingIcon = if (selected) Icons.Rounded.Check else null,
                                onClick = { selectedProfileId = profile.id },
                            )
                        }
                    }
                }
            }

            // Root Folder Picker
            val folders = activeServer?.rootFolders.orEmpty()
            if (folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Root Folder",
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        folders.forEach { folder ->
                            val selected = folder.path == selectedRootFolder
                            val freeSpaceText = folder.freeSpaceBytes?.let { bytes ->
                                val gb = bytes / (1024.0 * 1024.0 * 1024.0)
                                " (${String.format(Locale.US, "%.0f GB free", gb)})"
                            }.orEmpty()
                            SolsticeFilterChip(
                                label = "${folder.path}$freeSpaceText",
                                selected = selected,
                                leadingIcon = if (selected) Icons.Rounded.Check else null,
                                onClick = { selectedRootFolder = folder.path },
                            )
                        }
                    }
                }
            }

            // Action Buttons
            val canSubmit = !isSubmitting && (!isTvShow || details.seasons.isEmpty() || selectedSeasons.isNotEmpty())
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(fallback = submitFocus),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(text = "Cancel", onClick = onDismiss)
                SolsticePrimaryPillButton(
                    text = if (is4k) "Submit 4K Request" else "Submit Request",
                    icon = Icons.Rounded.Download,
                    enabled = canSubmit,
                    onClick = {
                        onSubmit(
                            SeerrRequestPayload(
                                tmdbId = details.item.tmdbId,
                                mediaType = details.item.mediaType,
                                is4k = is4k,
                                seasons = if (isTvShow) selectedSeasons.sorted() else emptyList(),
                                serverId = activeServer?.id,
                                profileId = selectedProfileId,
                                rootFolder = selectedRootFolder,
                            ),
                        )
                    },
                    modifier = Modifier.focusRequester(submitFocus),
                )
            }
        }
    }
}
