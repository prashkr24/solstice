package app.solstice.jellyfin.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlaylistAdd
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
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibraryFilterOptions
import app.solstice.jellyfin.core.model.LibraryLayoutMode
import app.solstice.jellyfin.core.model.LibrarySortField
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.PlayedFilter
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.VideoQualityFilter

/**
 * Adaptive Modal wrapper: Focus-trapped Obsidian Dialog on TV, Material 3 ModalBottomSheet on Phone/Tablet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SolsticeAdaptiveModal(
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
                    .widthIn(min = 480.dp, max = 680.dp)
                    .heightIn(max = 580.dp)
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
                Spacer(modifier = Modifier.height(16.dp))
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
                    .heightIn(max = 620.dp)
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

/**
 * Complete 9-facet Wholphin Library Filter Modal/Sheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryFilterModal(
    visible: Boolean,
    currentFilter: LibraryFilter,
    options: LibraryFilterOptions,
    onApply: (LibraryFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(currentFilter, visible) { mutableStateOf(currentFilter) }

    SolsticeAdaptiveModal(
        visible = visible,
        title = "Filter Library",
        subtitle = if (draft.activeFilterCount > 0) "${draft.activeFilterCount} active facets" else "Refine across 9 facets",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // 1. Played State
                FilterSectionTitle("Watch Status")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PlayedFilter.entries.forEachIndexed { idx, pf ->
                        SolsticeFilterChip(
                            label = when (pf) {
                                PlayedFilter.ALL -> "All"
                                PlayedFilter.UNPLAYED -> "Unwatched"
                                PlayedFilter.PLAYED -> "Watched"
                            },
                            selected = draft.playedFilter == pf,
                            onClick = { draft = draft.copy(playedFilter = pf) },
                            modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier,
                        )
                    }
                    // 2. Favorites
                    SolsticeFilterChip(
                        label = "Favorites Only",
                        selected = draft.favoritesOnly,
                        onClick = { draft = draft.copy(favoritesOnly = !draft.favoritesOnly) },
                    )
                }

                // 3. Video Quality
                FilterSectionTitle("Video Quality & Format")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VideoQualityFilter.entries.forEach { vq ->
                        val selected = vq in draft.videoTypes
                        SolsticeFilterChip(
                            label = when (vq) {
                                VideoQualityFilter.UHD_4K -> "4K UHD"
                                VideoQualityFilter.HD -> "HD 1080p"
                                VideoQualityFilter.SD -> "SD"
                                VideoQualityFilter.THREE_D -> "3D"
                                VideoQualityFilter.BLURAY -> "Blu-ray"
                                VideoQualityFilter.DVD -> "DVD"
                            },
                            selected = selected,
                            onClick = {
                                draft = draft.copy(
                                    videoTypes = if (selected) draft.videoTypes - vq else draft.videoTypes + vq,
                                )
                            },
                        )
                    }
                }

                // 4. Community Rating
                FilterSectionTitle("Minimum Community Rating")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(null to "Any", 6.0f to "6.0+", 7.0f to "7.0+", 8.0f to "8.0+", 9.0f to "9.0+").forEach { (rating, label) ->
                        SolsticeFilterChip(
                            label = label,
                            selected = draft.minCommunityRating == rating,
                            onClick = { draft = draft.copy(minCommunityRating = rating) },
                        )
                    }
                }

                // 5. Genres
                val genrePool = options.genres.ifEmpty {
                    listOf("Action", "Sci-Fi", "Drama", "Comedy", "Thriller", "Animation", "Documentary", "Horror")
                }
                FilterSectionTitle("Genres")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    genrePool.take(24).forEach { genre ->
                        val selected = genre in draft.genres
                        SolsticeFilterChip(
                            label = genre,
                            selected = selected,
                            onClick = {
                                draft = draft.copy(
                                    genres = if (selected) draft.genres - genre else draft.genres + genre,
                                )
                            },
                        )
                    }
                }

                // 6. Official Content Ratings
                val ratingPool = options.officialRatings.ifEmpty {
                    listOf("G", "PG", "PG-13", "R", "TV-G", "TV-PG", "TV-14", "TV-MA")
                }
                FilterSectionTitle("Official Rating")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ratingPool.take(16).forEach { rating ->
                        val selected = rating in draft.officialRatings
                        SolsticeFilterChip(
                            label = rating,
                            selected = selected,
                            onClick = {
                                draft = draft.copy(
                                    officialRatings = if (selected) draft.officialRatings - rating else draft.officialRatings + rating,
                                )
                            },
                        )
                    }
                }

                // 7. Decades
                val decadePool = options.decades.ifEmpty { listOf(2020, 2010, 2000, 1990, 1980, 1970) }
                FilterSectionTitle("Decades")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    decadePool.forEach { decade ->
                        val selected = decade in draft.decades
                        SolsticeFilterChip(
                            label = "${decade}s",
                            selected = selected,
                            onClick = {
                                draft = draft.copy(
                                    decades = if (selected) draft.decades - decade else draft.decades + decade,
                                )
                            },
                        )
                    }
                }

                // 8. Years
                if (options.years.isNotEmpty()) {
                    FilterSectionTitle("Release Years")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        options.years.take(18).forEach { year ->
                            val selected = year in draft.years
                            SolsticeFilterChip(
                                label = year.toString(),
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        years = if (selected) draft.years - year else draft.years + year,
                                    )
                                },
                            )
                        }
                    }
                }

                // 9. Studios
                if (options.studios.isNotEmpty()) {
                    FilterSectionTitle("Studios & Networks")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        options.studios.take(20).forEach { studio ->
                            val selected = studio in draft.studios
                            SolsticeFilterChip(
                                label = studio,
                                selected = selected,
                                onClick = {
                                    draft = draft.copy(
                                        studios = if (selected) draft.studios - studio else draft.studios + studio,
                                    )
                                },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(
                    text = "Reset",
                    onClick = { draft = LibraryFilter() },
                )
                SolsticePrimaryPillButton(
                    text = "Apply Filters",
                    icon = Icons.Rounded.Check,
                    onClick = {
                        onApply(draft)
                        onDismiss()
                    },
                )
            }
        }
    }
}

/**
 * All 16 Wholphin sort modes + Ascending/Descending selector.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibrarySortModal(
    visible: Boolean,
    currentSort: LibrarySortOption,
    onSelect: (LibrarySortOption) -> Unit,
    onDismiss: () -> Unit,
) {
    SolsticeAdaptiveModal(
        visible = visible,
        title = "Sort By",
        subtitle = "16 sort modes with ascending & descending control",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SolsticeFilterChip(
                    label = "Ascending",
                    leadingIcon = Icons.Rounded.ArrowUpward,
                    selected = currentSort.direction == SortDirection.ASCENDING,
                    onClick = { onSelect(currentSort.copy(direction = SortDirection.ASCENDING)) },
                    modifier = Modifier.focusRequester(firstFocus),
                )
                SolsticeFilterChip(
                    label = "Descending",
                    leadingIcon = Icons.Rounded.ArrowDownward,
                    selected = currentSort.direction == SortDirection.DESCENDING,
                    onClick = { onSelect(currentSort.copy(direction = SortDirection.DESCENDING)) },
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibrarySortField.entries.forEach { field ->
                    SolsticeFilterChip(
                        label = LibraryViewModel.sortLabel(field),
                        selected = currentSort.field == field,
                        onClick = {
                            onSelect(currentSort.copy(field = field))
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}

/**
 * Per-Library ViewOptions Modal (Layout Mode, Columns, Aspect Ratio, Titles, Separate Types).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LibraryViewOptionsModal(
    visible: Boolean,
    options: LibraryViewOptions,
    showSeparateTypesToggle: Boolean = false,
    onUpdate: (LibraryViewOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    SolsticeAdaptiveModal(
        visible = visible,
        title = "View Options",
        subtitle = "Saved per library",
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FilterSectionTitle("Layout Style")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LibraryLayoutMode.entries.forEachIndexed { idx, mode ->
                    SolsticeFilterChip(
                        label = when (mode) {
                            LibraryLayoutMode.GRID -> "Poster Grid"
                            LibraryLayoutMode.LIST -> "Detail List"
                            LibraryLayoutMode.DENSE_LIST -> "Compact List"
                        },
                        selected = options.layoutMode == mode,
                        onClick = { onUpdate(options.copy(layoutMode = mode)) },
                        modifier = if (idx == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
            }

            if (options.layoutMode == LibraryLayoutMode.GRID) {
                FilterSectionTitle("Grid Density (TV / Wide Columns)")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(4, 5, 6, 7).forEach { cols ->
                        SolsticeFilterChip(
                            label = "$cols Columns",
                            selected = options.columns == cols,
                            onClick = { onUpdate(options.copy(columns = cols)) },
                        )
                    }
                }

                FilterSectionTitle("Card Aspect Ratio")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ImageAspectRatio.entries.forEach { ratio ->
                        SolsticeFilterChip(
                            label = when (ratio) {
                                ImageAspectRatio.POSTER_2_3 -> "Poster 2:3"
                                ImageAspectRatio.WIDE_16_9 -> "Widescreen 16:9"
                                ImageAspectRatio.SQUARE_1_1 -> "Square 1:1"
                                ImageAspectRatio.STANDARD_4_3 -> "Classic 4:3"
                            },
                            selected = options.aspectRatio == ratio,
                            onClick = { onUpdate(options.copy(aspectRatio = ratio)) },
                        )
                    }
                }
            }

            FilterSectionTitle("Display Toggles")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeFilterChip(
                    label = "Show Titles",
                    selected = options.showTitles,
                    onClick = { onUpdate(options.copy(showTitles = !options.showTitles)) },
                )
                SolsticeFilterChip(
                    label = "Ambient Backdrop",
                    selected = options.showBackdrop,
                    onClick = { onUpdate(options.copy(showBackdrop = !options.showBackdrop)) },
                )
                if (showSeparateTypesToggle) {
                    SolsticeFilterChip(
                        label = "Group by Type (Movies / Shows)",
                        selected = options.separateCollectionTypes,
                        onClick = { onUpdate(options.copy(separateCollectionTypes = !options.separateCollectionTypes)) },
                    )
                }
            }
        }
    }
}

/**
 * Add an item to an existing playlist OR create a brand-new playlist inline.
 */
@Composable
internal fun AddToPlaylistModal(
    visible: Boolean,
    item: MediaItem?,
    playlists: List<MediaItem>,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    if (item == null) return
    var newPlaylistName by remember(visible) { mutableStateOf("") }
    val colorScheme = SolsticeTheme.colorScheme

    SolsticeAdaptiveModal(
        visible = visible,
        title = "Add to Playlist",
        subtitle = item.name,
        onDismiss = onDismiss,
    ) { firstFocus ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("New playlist name...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colorScheme.primary,
                        unfocusedBorderColor = SolsticeTheme.extended.glassBorder,
                        focusedTextColor = colorScheme.onBackground,
                        unfocusedTextColor = colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(firstFocus),
                )
                SolsticePrimaryPillButton(
                    text = "Create",
                    icon = Icons.Rounded.Add,
                    enabled = newPlaylistName.isNotBlank(),
                    onClick = {
                        onCreatePlaylist(newPlaylistName.trim())
                        onDismiss()
                    },
                )
            }

            if (playlists.isNotEmpty()) {
                FilterSectionTitle("Existing Playlists")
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
}

@Composable
private fun FilterSectionTitle(text: String) {
    Text(
        text = text,
        style = SolsticeTheme.typography.labelLarge,
        color = SolsticeTheme.colorScheme.onSurfaceVariant,
    )
}
