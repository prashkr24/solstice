package app.solstice.jellyfin.feature.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewStream
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePersonCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSquareCard
import app.solstice.jellyfin.core.designsystem.components.formatEpisodeCode
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import java.util.Locale

@Composable
internal fun SearchInputHeaderBar(
    query: String,
    showVoiceButton: Boolean,
    isListeningVoice: Boolean,
    layoutMode: SearchResultLayoutMode,
    inputFocusRequester: FocusRequester,
    onQueryChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onStartVoice: () -> Unit,
    onToggleLayoutMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val layoutInfo = LocalAdaptiveLayoutInfo.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .solsticeFocusGroup(fallback = inputFocusRequester),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChanged,
            singleLine = true,
            placeholder = {
                Text(
                    text = "Search movies, shows, people, live channels, music...",
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
            },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.Clear,
                        contentDescription = "Clear search",
                        onClick = onClear,
                        size = 34.dp,
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colorScheme.primary,
                unfocusedBorderColor = colorScheme.outline,
                focusedContainerColor = colorScheme.surfaceContainer,
                unfocusedContainerColor = colorScheme.surfaceContainerLow,
                focusedTextColor = colorScheme.onBackground,
                unfocusedTextColor = colorScheme.onSurface,
                cursorColor = colorScheme.primary,
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(inputFocusRequester),
        )

        if (showVoiceButton) {
            if (layoutInfo.isTv) {
                SolsticePrimaryPillButton(
                    text = if (isListeningVoice) "Listening..." else "Voice",
                    icon = Icons.Rounded.Mic,
                    onClick = onStartVoice,
                )
            } else {
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Mic,
                    contentDescription = "Voice search",
                    active = isListeningVoice,
                    onClick = onStartVoice,
                    size = 48.dp,
                )
            }
        }

        SolsticeCircularGlassIconButton(
            icon = if (layoutMode == SearchResultLayoutMode.GROUPED) Icons.Rounded.GridView else Icons.Rounded.ViewStream,
            contentDescription = if (layoutMode == SearchResultLayoutMode.GROUPED) {
                "Switch to Combined grid"
            } else {
                "Switch to Grouped shelves"
            },
            active = layoutMode == SearchResultLayoutMode.COMBINED,
            onClick = onToggleLayoutMode,
            size = if (layoutInfo.isTv) 46.dp else 48.dp,
        )
    }
}

@Composable
internal fun SearchTypeFilterStrip(
    uiState: SearchUiState,
    onSelectFilter: (SearchTypeFilter) -> Unit,
    onToggleSeerr: () -> Unit,
    contentPadding: PaddingValues,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .solsticeFocusGroup(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "filter_all") {
            SolsticeFilterChip(
                label = if (uiState.hasActiveQuery) "All (${uiState.totalResultCount})" else "All Types",
                selected = uiState.activeFilter == SearchTypeFilter.All,
                onClick = { onSelectFilter(SearchTypeFilter.All) },
            )
        }

        items(SearchableJellyfinMediaTypes, key = { it.name }) { type ->
            val count = uiState.countForType(type)
            val label = if (count > 0) "${type.searchDisplayLabel()} ($count)" else type.searchDisplayLabel()
            SolsticeFilterChip(
                label = label,
                selected = uiState.activeFilter == SearchTypeFilter.JellyfinType(type),
                onClick = { onSelectFilter(SearchTypeFilter.JellyfinType(type)) },
            )
        }

        if (uiState.seerrEnabled) {
            item(key = "filter_seerr") {
                val count = uiState.seerrResults.size
                SolsticeFilterChip(
                    label = if (count > 0) "Discover / Seerr ($count)" else "Discover / Seerr",
                    selected = uiState.activeFilter == SearchTypeFilter.SeerrOnly,
                    onClick = {
                        if (!uiState.includeSeerrResults) onToggleSeerr()
                        onSelectFilter(SearchTypeFilter.SeerrOnly)
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RecentSearchHistoryCard(
    recentQueries: List<String>,
    onSelectRecent: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            ProjectorBeamEyebrow(text = "RECENT SEARCHES")
            SolsticeGlassPillButton(
                text = "Clear",
                icon = Icons.Rounded.DeleteSweep,
                height = 36.dp,
                onClick = onClearHistory,
            )
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recentQueries.forEach { query ->
                SolsticeFilterChip(
                    label = query,
                    selected = false,
                    leadingIcon = Icons.Rounded.History,
                    onClick = { onSelectRecent(query) },
                )
            }
        }
    }
}

@Composable
internal fun SearchMediaResultCard(
    item: MediaItem,
    badgeConfig: CardBadgeConfig,
    onClick: () -> Unit,
    cardWidth: Dp? = null,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val resolvedPosterWidth = cardWidth ?: if (layoutInfo.isTv) 144.dp else 124.dp
    val resolvedWideWidth = cardWidth ?: if (layoutInfo.isTv) 252.dp else 212.dp
    val resolvedSquareWidth = cardWidth ?: if (layoutInfo.isTv) 148.dp else 132.dp

    when (item.type) {
        MediaType.PERSON -> SolsticePersonCard(
            name = item.name,
            role = item.tagline ?: "Person",
            imageUrl = item.primaryImageUrl,
            onClick = onClick,
        )
        MediaType.EPISODE, MediaType.LIVE_TV_CHANNEL, MediaType.LIVE_TV_PROGRAM, MediaType.HOME_VIDEO ->
            SolsticeBackdropCard(
                title = item.name,
                subtitle = item.toSolsticeCardSubtitle().ifBlank { item.channelName },
                imageUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl,
                badgeTopStart = if (item.type == MediaType.LIVE_TV_CHANNEL || item.type == MediaType.LIVE_TV_PROGRAM) {
                    item.channelNumber ?: "LIVE"
                } else {
                    formatEpisodeCode(item)
                },
                isLive = item.type == MediaType.LIVE_TV_CHANNEL || item.type == MediaType.LIVE_TV_PROGRAM,
                progress = item.progressFraction.takeIf { it > 0.01f && !item.userData.played },
                cardWidth = if (cardWidth == null) resolvedWideWidth else null,
                onClick = onClick,
            )
        MediaType.MUSIC_ALBUM, MediaType.MUSIC_ARTIST, MediaType.AUDIO, MediaType.PHOTO ->
            SolsticeSquareCard(
                title = item.name,
                subtitle = item.toSolsticeCardSubtitle().ifBlank { item.type.searchDisplayLabel() },
                imageUrl = item.primaryImageUrl ?: item.thumbImageUrl,
                cardWidth = if (cardWidth == null) resolvedSquareWidth else null,
                onClick = onClick,
            )
        else -> SolsticePosterCard(
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            imageUrl = item.primaryImageUrl ?: item.thumbImageUrl,
            badges = item.toSolsticeCardBadges(badgeConfig),
            cardWidth = if (cardWidth == null) resolvedPosterWidth else null,
            onClick = onClick,
        )
    }
}

@Composable
internal fun SeerrSearchResultCard(
    item: SeerrMediaItem,
    onClick: () -> Unit,
    cardWidth: Dp? = null,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val (statusLabel, statusColor) = when (item.status) {
        SeerrAvailabilityStatus.AVAILABLE -> "Available" to SolsticePalette.Success
        SeerrAvailabilityStatus.PARTIALLY_AVAILABLE -> "Partial" to SolsticePalette.Warning
        SeerrAvailabilityStatus.PENDING, SeerrAvailabilityStatus.PROCESSING -> "Requested" to SolsticePalette.TileOrchid
        else -> "Request" to SolsticePalette.TileCyan
    }
    val year = item.releaseDate?.take(4)
    val kind = when (item.mediaType) {
        SeerrMediaType.MOVIE -> "Movie"
        SeerrMediaType.TV -> "TV"
        SeerrMediaType.PERSON -> "Person"
    }
    SolsticePosterCard(
        title = item.title,
        subtitle = listOfNotNull(year, kind).joinToString(" · "),
        imageUrl = item.posterUrl,
        badges = SolsticeCardBadges(
            rating = item.voteAverage?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1f", it) },
            statusLabel = statusLabel,
            statusColor = statusColor,
        ),
        cardWidth = cardWidth ?: if (layoutInfo.isTv) 144.dp else 124.dp,
        onClick = onClick,
    )
}

/**
 * Animated Voice Search overlay showing live RMS equalizer bars, partial transcript,
 * 8-second countdown timer, and fallback error / permission prompt.
 */
@Composable
internal fun VoiceSearchOverlayDialog(
    voiceState: VoiceSearchState,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (voiceState == VoiceSearchState.Idle) return

    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(SolsticeTheme.spacing.dialogRadius)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(colorScheme.surface, shape)
                .border(1.dp, extended.glassBorder, shape)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (voiceState) {
                is VoiceSearchState.Listening -> {
                    ProjectorBeamEyebrow(text = "VOICE SEARCH • ${voiceState.remainingSeconds}S")
                    AnimatedRmsBars(rmsNormalized = voiceState.rmsNormalized)
                    Text(
                        text = voiceState.partialTranscript.ifBlank { "Speak a movie, show, actor, or channel..." },
                        style = SolsticeTheme.typography.titleLarge,
                        color = colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    SolsticeGlassPillButton(
                        text = "Stop Listening",
                        icon = Icons.Rounded.MicOff,
                        onClick = onStop,
                    )
                }
                VoiceSearchState.Processing -> {
                    ProjectorBeamEyebrow(text = "PROCESSING VOICE")
                    Text(
                        text = "Understanding your search...",
                        style = SolsticeTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                }
                is VoiceSearchState.Error -> {
                    ProjectorBeamEyebrow(text = "VOICE SEARCH", accentColor = colorScheme.error)
                    Text(
                        text = voiceState.message,
                        style = SolsticeTheme.typography.bodyLarge,
                        color = colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SolsticeGlassPillButton(text = "Close", onClick = onDismiss)
                        SolsticePrimaryPillButton(
                            text = if (voiceState.permissionRequired) "Grant Mic" else "Try Again",
                            icon = Icons.Rounded.Mic,
                            onClick = onRetry,
                        )
                    }
                }
                VoiceSearchState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun AnimatedRmsBars(rmsNormalized: Float) {
    val primary = SolsticeTheme.colorScheme.primary
    val secondary = SolsticeTheme.colorScheme.secondary
    val level by animateFloatAsState(
        targetValue = rmsNormalized.coerceIn(0.12f, 1f),
        animationSpec = tween(durationMillis = 100),
        label = "VoiceRms",
    )
    val multipliers = floatArrayOf(0.45f, 0.72f, 0.95f, 1.0f, 0.85f, 0.65f, 0.42f)

    Canvas(
        modifier = Modifier
            .width(168.dp)
            .height(52.dp),
    ) {
        val barWidth = 10.dp.toPx()
        val gap = (size.width - barWidth * multipliers.size) / (multipliers.size - 1)
        multipliers.forEachIndexed { idx, mult ->
            val barH = (size.height * (0.18f + 0.82f * level * mult)).coerceAtLeast(8.dp.toPx())
            val top = (size.height - barH) / 2f
            drawRoundRect(
                color = if (idx % 2 == 0) primary else secondary,
                topLeft = Offset(idx * (barWidth + gap), top),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
internal fun LiveProgramQuickDialog(
    program: MediaItem,
    onWatchLive: (String) -> Unit,
    onOpenLiveTvGuide: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(SolsticeTheme.spacing.dialogRadius)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .padding(horizontal = 20.dp)
                .clip(shape)
                .background(colorScheme.surface, shape)
                .border(1.dp, extended.glassBorder, shape)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProjectorBeamEyebrow(
                text = listOfNotNull("LIVE TV", program.channelNumber, program.channelName).joinToString(" • "),
                accentColor = extended.liveRed,
            )
            Text(
                text = program.name,
                style = SolsticeTheme.typography.headlineSmall,
                color = colorScheme.onBackground,
            )
            if (!program.overview.isNullOrBlank()) {
                Text(
                    text = program.overview.orEmpty(),
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 4,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(text = "TV Guide", icon = Icons.Rounded.LiveTv, onClick = {
                    onDismiss()
                    onOpenLiveTvGuide()
                })
                SolsticePrimaryPillButton(text = "Watch Live", onClick = {
                    onDismiss()
                    onWatchLive(program.id)
                })
            }
        }
    }
}
