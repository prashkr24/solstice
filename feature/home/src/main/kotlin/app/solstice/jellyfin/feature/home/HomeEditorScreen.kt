package app.solstice.jellyfin.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.RemovedNextUpEntry

@Composable
fun HomeEditorRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeEditorViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeEditorScreen(
        state = uiState,
        onBack = onBack,
        onMoveRow = viewModel::moveRow,
        onToggleRowEnabled = viewModel::toggleRowEnabled,
        onCycleAspect = viewModel::cycleRowAspectRatio,
        onToggleTitles = viewModel::toggleRowTitles,
        onDeleteRow = viewModel::deleteRow,
        onAddRow = viewModel::addRow,
        onSelectSyncSource = viewModel::selectSyncSource,
        onApplyPreset = viewModel::applyPreset,
        onSave = viewModel::saveChanges,
        onRestoreNextUp = viewModel::restoreToNextUp,
        onDismissBanner = viewModel::clearMessage,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeEditorScreen(
    state: HomeEditorUiState,
    onBack: () -> Unit,
    onMoveRow: (index: Int, delta: Int) -> Unit,
    onToggleRowEnabled: (String) -> Unit,
    onCycleAspect: (String) -> Unit,
    onToggleTitles: (String) -> Unit,
    onDeleteRow: (String) -> Unit,
    onAddRow: (HomeRowType, String, LibraryInfo?) -> Unit,
    onSelectSyncSource: (HomeSyncSource) -> Unit,
    onApplyPreset: (String) -> Unit,
    onSave: () -> Unit,
    onRestoreNextUp: (String) -> Unit,
    onDismissBanner: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showAddRowDialog by rememberSaveable { mutableStateOf(false) }

    SolsticeAmbientCanvas(
        modifier = modifier,
        glowColor = colorScheme.primary,
        glowAlpha = 0.14f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    } else {
                        Modifier
                    },
                )
                .padding(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = layoutInfo.verticalSafePadding,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SolsticeGlassPillButton(
                        text = "Back",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        onClick = onBack,
                        height = 42.dp,
                    )
                    Column {
                        ProjectorBeamEyebrow(text = "HOME CUSTOMIZATION")
                        Text(
                            text = "Home Page Editor",
                            style = SolsticeTheme.typography.headlineMedium,
                            color = colorScheme.onBackground,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SolsticeGlassPillButton(
                        text = "Add Row",
                        icon = Icons.Rounded.Add,
                        onClick = { showAddRowDialog = true },
                        height = 42.dp,
                    )
                    SolsticePrimaryPillButton(
                        text = if (state.isSaving) "Saving..." else "Save",
                        icon = Icons.Rounded.Save,
                        enabled = !state.isSaving && state.hasUnsavedChanges,
                        onClick = onSave,
                        height = 42.dp,
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                SolsticeErrorBanner(
                    message = state.errorMessage,
                    onRetry = onDismissBanner,
                )
            } else if (!state.statusMessage.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = state.statusMessage,
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onPrimaryContainer,
                    )
                }
            }

            // Tab Switcher
            Row(
                modifier = Modifier.solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeFilterChip(
                    label = "Home Rows (${state.rows.size})",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                )
                SolsticeFilterChip(
                    label = "Removed Next Up (${state.removedNextUp.size})",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                )
            }

            if (selectedTab == 0) {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Sync Source & Presets Card
                    item(key = "sync_and_presets") {
                        val cardShape = RoundedCornerShape(18.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(colorScheme.surface)
                                .border(1.dp, extended.glassBorder, cardShape)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Sync Source",
                                style = SolsticeTheme.typography.titleMedium,
                                color = colorScheme.onBackground,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                HomeSyncSource.entries.forEach { source ->
                                    SolsticeFilterChip(
                                        label = source.displayLabel(),
                                        selected = state.syncSource == source,
                                        onClick = { onSelectSyncSource(source) },
                                    )
                                }
                            }

                            Text(
                                text = "Quick Presets",
                                style = SolsticeTheme.typography.titleMedium,
                                color = colorScheme.onBackground,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                listOf(
                                    "afterlight" to "Cinematic Afterlight",
                                    "classic" to "Classic Jellyfin",
                                    "livetv" to "TV & Live Focus",
                                    "minimal" to "Minimalist",
                                ).forEach { (presetId, label) ->
                                    SolsticeGlassPillButton(
                                        text = label,
                                        onClick = { onApplyPreset(presetId) },
                                        height = 38.dp,
                                    )
                                }
                            }
                        }
                    }

                    // Ordered Home Rows
                    itemsIndexed(state.rows, key = { _, r -> r.id }) { index, row ->
                        HomeEditorRowCard(
                            row = row,
                            canMoveUp = index > 0,
                            canMoveDown = index < state.rows.lastIndex,
                            onMoveUp = { onMoveRow(index, -1) },
                            onMoveDown = { onMoveRow(index, 1) },
                            onToggleEnabled = { onToggleRowEnabled(row.id) },
                            onCycleAspect = { onCycleAspect(row.id) },
                            onToggleTitles = { onToggleTitles(row.id) },
                            onDelete = { onDeleteRow(row.id) },
                        )
                    }
                }
            } else {
                if (state.removedNextUp.isEmpty()) {
                    SolsticeEmptyState(
                        title = "No hidden shows",
                        message = "Series you hide via 'Remove from Next Up' appear here so you can restore them anytime.",
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(state.removedNextUp, key = { _, e -> e.seriesId }) { _, entry ->
                            RemovedNextUpCard(
                                entry = entry,
                                onRestore = { onRestoreNextUp(entry.seriesId) },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddRowDialog) {
        AddHomeRowDialog(
            libraries = state.libraries,
            onAdd = { type, title, lib ->
                onAddRow(type, title, lib)
                showAddRowDialog = false
            },
            onDismiss = { showAddRowDialog = false },
        )
    }
}

@Composable
private fun HomeEditorRowCard(
    row: HomeRowSpec,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onToggleEnabled: () -> Unit,
    onCycleAspect: () -> Unit,
    onToggleTitles: () -> Unit,
    onDelete: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    val aspectText = when (row.viewOptions.aspectRatio) {
        ImageAspectRatio.POSTER_2_3 -> "2:3"
        ImageAspectRatio.WIDE_16_9 -> "16:9"
        ImageAspectRatio.SQUARE_1_1 -> "1:1"
        ImageAspectRatio.STANDARD_4_3 -> "4:3"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (row.enabled) colorScheme.surface else colorScheme.surfaceContainerLow.copy(alpha = 0.65f),
                shape,
            )
            .border(1.dp, extended.glassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .solsticeFocusGroup(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = row.title,
                    style = SolsticeTheme.typography.titleMedium,
                    color = if (row.enabled) colorScheme.onBackground else colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                SolsticeTechBadge(text = row.type.displayLabel())
                SolsticeTechBadge(text = aspectText, accentColor = colorScheme.secondary)
            }
            Text(
                text = if (row.viewOptions.showTitles) "Titles shown" else "Artwork only",
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }

        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.KeyboardArrowUp,
            contentDescription = "Move up",
            enabled = canMoveUp,
            onClick = onMoveUp,
            size = 40.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Move down",
            enabled = canMoveDown,
            onClick = onMoveDown,
            size = 40.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.AspectRatio,
            contentDescription = "Cycle card ratio",
            onClick = onCycleAspect,
            size = 40.dp,
        )
        SolsticeGlassPillButton(
            text = if (row.viewOptions.showTitles) "Titles" else "Art Only",
            active = row.viewOptions.showTitles,
            onClick = onToggleTitles,
            height = 38.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = if (row.enabled) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            contentDescription = if (row.enabled) "Hide row" else "Show row",
            active = row.enabled,
            onClick = onToggleEnabled,
            size = 40.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.DeleteOutline,
            contentDescription = "Delete row",
            onClick = onDelete,
            size = 40.dp,
        )
    }
}

@Composable
private fun RemovedNextUpCard(
    entry: RemovedNextUpEntry,
    onRestore: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surface, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = entry.seriesName,
            style = SolsticeTheme.typography.titleMedium,
            color = colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        SolsticePrimaryPillButton(
            text = "Restore",
            icon = Icons.Rounded.Restore,
            onClick = onRestore,
            height = 40.dp,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHomeRowDialog(
    libraries: List<LibraryInfo>,
    onAdd: (HomeRowType, String, LibraryInfo?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    var selectedType by remember { mutableStateOf(HomeRowType.SUGGESTIONS) }
    var selectedLib by remember { mutableStateOf<LibraryInfo?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(22.dp)
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 600.dp)
                .fillMaxWidth(0.92f)
                .clip(shape)
                .background(colorScheme.surface)
                .border(1.dp, extended.glassBorder, shape)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Add Home Shelf",
                style = SolsticeTheme.typography.headlineMedium,
                color = colorScheme.onBackground,
            )

            Text(
                text = "Select shelf type (all 15 Jellyfin / Wholphin row kinds):",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HomeRowType.entries.forEach { type ->
                    SolsticeFilterChip(
                        label = type.displayLabel(),
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                    )
                }
            }

            if (
                libraries.isNotEmpty() &&
                (selectedType == HomeRowType.BY_PARENT || selectedType == HomeRowType.RECENTLY_ADDED)
            ) {
                Text(
                    text = "Target Library (optional):",
                    style = SolsticeTheme.typography.titleSmall,
                    color = colorScheme.onBackground,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    libraries.forEach { lib ->
                        SolsticeFilterChip(
                            label = lib.name,
                            selected = selectedLib?.id == lib.id,
                            onClick = { selectedLib = if (selectedLib?.id == lib.id) null else lib },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(
                    text = "Cancel",
                    onClick = onDismiss,
                    height = 42.dp,
                )
                SolsticePrimaryPillButton(
                    text = "Add Shelf",
                    icon = Icons.Rounded.Add,
                    onClick = {
                        val title = selectedLib?.let { "${selectedType.displayLabel()} · ${it.name}" }
                            ?: selectedType.displayLabel()
                        onAdd(selectedType, title, selectedLib)
                    },
                    height = 42.dp,
                )
            }
        }
    }
}
