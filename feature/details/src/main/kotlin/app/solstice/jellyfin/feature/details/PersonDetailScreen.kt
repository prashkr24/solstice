package app.solstice.jellyfin.feature.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class PersonDetailUiState(
    val personId: String = "",
    val person: PersonCredit? = null,
    val credits: List<MediaItem> = emptyList(),
    val seerrCredits: List<SeerrMediaItem> = emptyList(),
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val ambientGlowEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val movies: List<MediaItem> get() = credits.filter { it.type == MediaType.MOVIE }
    val series: List<MediaItem> get() = credits.filter { it.type == MediaType.SERIES }
    val episodes: List<MediaItem> get() = credits.filter { it.type == MediaType.EPISODE }
    val otherAppearances: List<MediaItem>
        get() = credits.filter { it.type !in setOf(MediaType.MOVIE, MediaType.SERIES, MediaType.EPISODE) }
}

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val seerrRepository: SeerrRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PersonDetailUiState())
    val uiState: StateFlow<PersonDetailUiState> = _uiState.asStateFlow()

    private var loadedId: String? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                _uiState.update {
                    it.copy(
                        cardBadgeConfig = prefs.cardBadgeConfig,
                        ambientGlowEnabled = prefs.ambientBackdropGlow,
                    )
                }
            }
        }
    }

    fun load(personId: String, fallbackName: String?) {
        if (loadedId == personId) return
        loadedId = personId
        _uiState.update {
            it.copy(
                personId = personId,
                person = fallbackName?.let { n -> PersonCredit(id = personId, name = n) },
                isLoading = true,
                errorMessage = null,
            )
        }
        refresh()
    }

    fun refresh() {
        val personId = _uiState.value.personId
        if (personId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = mediaDetailsRepository.getPersonDetails(personId)) {
                is AppResult.Success -> {
                    val (person, credits) = res.data
                    _uiState.update {
                        it.copy(
                            person = person,
                            credits = credits,
                            isLoading = false,
                            errorMessage = null,
                        )
                    }
                    loadSeerrCredits(person.name)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun toggleFavorite() {
        val person = _uiState.value.person ?: return
        val next = !person.isFavorite
        viewModelScope.launch {
            if (mediaDetailsRepository.setFavorite(person.id, next) is AppResult.Success) {
                _uiState.update { it.copy(person = person.copy(isFavorite = next)) }
            }
        }
    }

    private fun loadSeerrCredits(personName: String) {
        if (personName.isBlank()) return
        viewModelScope.launch {
            val cfg = seerrRepository.config.first()
            if (!cfg.enabled || cfg.serverUrl.isBlank()) return@launch
            when (val res = seerrRepository.getPersonCredits(personName)) {
                is AppResult.Success -> _uiState.update { it.copy(seerrCredits = res.data) }
                is AppResult.Error -> Unit
            }
        }
    }
}

@Composable
fun PersonDetailScreen(
    personId: String,
    personName: String? = null,
    onOpenItemDetail: (itemId: String, itemType: MediaType) -> Unit,
    onOpenSeerrDetail: (tmdbId: Int, mediaType: SeerrMediaType) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    viewModel: PersonDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(personId, personName) {
        viewModel.load(personId, personName)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    var expandBio by remember(personId) { mutableStateOf(false) }

    val ambientColor = rememberAmbientGlowColor(
        imageUrl = state.person?.imageUrl ?: state.credits.firstOrNull()?.backdropImageUrl,
        enabled = state.ambientGlowEnabled,
    )

    val statusTopInset = if (!layoutInfo.isTv) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val navBottomInset = if (!layoutInfo.isTv) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    SolsticeAmbientCanvas(glowColor = ambientColor, enabled = state.ambientGlowEnabled) {
        when {
            state.isLoading && state.person == null -> Column(
                modifier = Modifier
                    .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                    .padding(top = layoutInfo.verticalSafePadding + 24.dp),
            ) {
                SolsticePosterRowSkeleton(itemCount = layoutInfo.posterGridColumns)
            }

            state.errorMessage != null && state.credits.isEmpty() -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                    .padding(layoutInfo.horizontalSafePadding),
                contentAlignment = Alignment.Center,
            ) {
                SolsticeErrorBanner(message = state.errorMessage!!, onRetry = viewModel::refresh)
            }

            else -> {
                val person = state.person
                ProvideSolsticePivotScroll {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            top = if (layoutInfo.isTv) layoutInfo.verticalSafePadding + 16.dp else statusTopInset + 10.dp,
                            bottom = if (layoutInfo.isTv) 56.dp else navBottomInset + 36.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.rowGap),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // Person Header + Portrait + Biography
                        item(key = "personHeader") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = layoutInfo.horizontalSafePadding),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                if (!layoutInfo.isTv) {
                                    SolsticeCircularGlassIconButton(
                                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        onClick = onBack,
                                        size = 44.dp,
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (layoutInfo.isTv) 152.dp else 108.dp)
                                            .clip(CircleShape)
                                            .background(colorScheme.surfaceContainerHigh, CircleShape)
                                            .border(2.dp, colorScheme.primary.copy(alpha = 0.55f), CircleShape),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (!person?.imageUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = person!!.imageUrl,
                                                contentDescription = person.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(56.dp),
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ProjectorBeamEyebrow(text = person?.type?.uppercase(Locale.US) ?: "CAST & CREW")
                                        Text(
                                            text = person?.name ?: "Person",
                                            style = SolsticeTheme.typography.displayMedium,
                                            color = colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        val lifeMeta = listOfNotNull(
                                            person?.birthDate?.take(10)?.let { "Born $it" },
                                            person?.deathDate?.take(10)?.let { "Died $it" },
                                            person?.birthPlace,
                                        ).joinToString(" · ")
                                        if (lifeMeta.isNotBlank()) {
                                            Text(
                                                text = lifeMeta,
                                                style = SolsticeTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        SolsticeGlassPillButton(
                                            text = if (person?.isFavorite == true) "Favorited" else "Favorite",
                                            icon = if (person?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            active = person?.isFavorite == true,
                                            onClick = viewModel::toggleFavorite,
                                        )
                                    }
                                }

                                if (!person?.biography.isNullOrBlank()) {
                                    Text(
                                        text = person!!.biography!!,
                                        style = SolsticeTheme.typography.bodyLarge,
                                        color = colorScheme.onSurface.copy(alpha = 0.9f),
                                        maxLines = if (expandBio) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier
                                            .widthIn(max = 820.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { expandBio = !expandBio }
                                            .padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        // Local Movies Rail
                        if (state.movies.isNotEmpty()) {
                            item(key = "movies") {
                                PersonCreditsPosterRail(
                                    title = "Movies in Your Library",
                                    items = state.movies,
                                    badgeConfig = state.cardBadgeConfig,
                                    onItemClick = { onOpenItemDetail(it.id, it.type) },
                                )
                            }
                        }

                        // Local TV Shows Rail
                        if (state.series.isNotEmpty()) {
                            item(key = "series") {
                                PersonCreditsPosterRail(
                                    title = "TV Shows in Your Library",
                                    items = state.series,
                                    badgeConfig = state.cardBadgeConfig,
                                    onItemClick = { onOpenItemDetail(it.id, it.type) },
                                )
                            }
                        }

                        // Local Episodes / Appearances Rail
                        if (state.episodes.isNotEmpty()) {
                            item(key = "episodes") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Episode Appearances",
                                        countText = "${state.episodes.size}",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(state.episodes, key = { it.id }) { ep ->
                                            SolsticeBackdropCard(
                                                title = ep.name,
                                                subtitle = ep.toSolsticeCardSubtitle(),
                                                imageUrl = ep.primaryImageUrl ?: ep.thumbImageUrl ?: ep.backdropImageUrl,
                                                cardWidth = if (layoutInfo.isTv) 244.dp else 208.dp,
                                                onClick = { onOpenItemDetail(ep.id, ep.type) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.otherAppearances.isNotEmpty()) {
                            item(key = "otherAppearances") {
                                PersonCreditsPosterRail(
                                    title = "Other Appearances",
                                    items = state.otherAppearances,
                                    badgeConfig = state.cardBadgeConfig,
                                    onItemClick = { onOpenItemDetail(it.id, it.type) },
                                )
                            }
                        }

                        // Seerr Discoverable Credits Rail
                        if (state.seerrCredits.isNotEmpty()) {
                            item(key = "seerrCredits") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "More on Discover (Seerr)",
                                        countText = "${state.seerrCredits.size}",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(state.seerrCredits, key = { "${it.mediaType}_${it.tmdbId}" }) { sm ->
                                            val statusPair = when (sm.status) {
                                                SeerrAvailabilityStatus.AVAILABLE -> "Available" to extended.success
                                                SeerrAvailabilityStatus.PARTIALLY_AVAILABLE -> "Partial" to extended.tileCyan
                                                SeerrAvailabilityStatus.PENDING, SeerrAvailabilityStatus.PROCESSING -> "Requested" to extended.warning
                                                else -> null to null
                                            }
                                            SolsticePosterCard(
                                                title = sm.title,
                                                subtitle = sm.releaseDate?.take(4),
                                                imageUrl = sm.posterUrl,
                                                badges = SolsticeCardBadges(
                                                    rating = sm.voteAverage?.let { String.format(Locale.US, "%.1f", it) },
                                                    statusLabel = statusPair.first,
                                                    statusColor = statusPair.second,
                                                ),
                                                cardWidth = if (layoutInfo.isTv) 148.dp else 126.dp,
                                                onClick = { onOpenSeerrDetail(sm.tmdbId, sm.mediaType) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonCreditsPosterRail(
    title: String,
    items: List<MediaItem>,
    badgeConfig: CardBadgeConfig,
    onItemClick: (MediaItem) -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SolsticeSectionHeader(
            title = title,
            countText = "${items.size}",
            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
            horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
            modifier = Modifier.solsticeFocusGroup(),
        ) {
            items(items, key = { it.id }) { item ->
                SolsticePosterCard(
                    title = item.name,
                    subtitle = item.toSolsticeCardSubtitle(),
                    imageUrl = item.primaryImageUrl,
                    badges = item.toSolsticeCardBadges(badgeConfig),
                    cardWidth = if (layoutInfo.isTv) 152.dp else 128.dp,
                    onClick = { onItemClick(item) },
                )
            }
        }
    }
}
