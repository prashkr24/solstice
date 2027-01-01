package app.solstice.jellyfin.feature.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibraryFilterOptions
import app.solstice.jellyfin.core.model.LibrarySortField
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlayedFilter
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.VideoQualityFilter
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val libraryId: String = "",
    val title: String = "Library",
    val collectionType: String? = null,
    val availableTabs: List<LibraryTab> = listOf(LibraryTab.LIBRARY),
    val selectedTab: LibraryTab = LibraryTab.LIBRARY,
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
    val recommendedSections: List<Pair<String, List<MediaItem>>> = emptyList(),
    val genres: List<MediaItem> = emptyList(),
    val studios: List<MediaItem> = emptyList(),
    val sort: LibrarySortOption = LibrarySortOption(),
    val filter: LibraryFilter = LibraryFilter(),
    val filterOptions: LibraryFilterOptions = LibraryFilterOptions(),
    val viewOptions: LibraryViewOptions = LibraryViewOptions(),
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val ambientGlowEnabled: Boolean = true,
    val userPlaylists: List<MediaItem> = emptyList(),
    val activeAlphaLetter: Char? = null,
    val scrollToIndex: Int? = null,
    val randomPickedItem: MediaItem? = null,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var initializedKey: String? = null
    private var loadJob: Job? = null
    private var viewOptionsJob: Job? = null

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

    fun initialize(
        libraryId: String,
        collectionType: String?,
        initialTabName: String?,
        title: String?,
    ) {
        val key = "$libraryId|$collectionType|$initialTabName"
        if (initializedKey == key) return
        initializedKey = key

        val tabs = tabsForCollectionType(collectionType)
        val parsedInitial = initialTabName?.let { name ->
            LibraryTab.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
        }
        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: defaultTitleForCollectionType(collectionType)

        _uiState.update {
            it.copy(
                libraryId = libraryId,
                collectionType = collectionType,
                title = resolvedTitle,
                availableTabs = tabs,
                selectedTab = parsedInitial?.takeIf { t -> t in tabs } ?: tabs.first(),
                isLoading = true,
                errorMessage = null,
            )
        }

        viewOptionsJob?.cancel()
        viewOptionsJob = viewModelScope.launch {
            libraryRepository.observeViewOptions(libraryId).collectLatest { opts ->
                _uiState.update { it.copy(viewOptions = opts) }
            }
        }

        viewModelScope.launch {
            val prefs = settingsRepository.preferences.first()
            val remembered = if (parsedInitial == null && prefs.appearance.rememberSelectedTab) {
                libraryRepository.getRememberedTab(libraryId)?.takeIf { it in tabs }
            } else {
                null
            }
            val startTab = remembered ?: _uiState.value.selectedTab
            _uiState.update { it.copy(selectedTab = startTab) }

            launch { loadFilterOptions(libraryId) }
            launch { loadUserPlaylists() }
            loadCurrentTab(reset = true)
        }
    }

    fun selectTab(tab: LibraryTab) {
        if (tab == _uiState.value.selectedTab) return
        _uiState.update {
            it.copy(
                selectedTab = tab,
                activeAlphaLetter = null,
                errorMessage = null,
            )
        }
        val libraryId = _uiState.value.libraryId
        viewModelScope.launch {
            libraryRepository.saveRememberedTab(libraryId, tab)
        }
        loadCurrentTab(reset = true)
    }

    fun refresh() {
        loadCurrentTab(reset = true)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        if (state.selectedTab in setOf(LibraryTab.RECOMMENDED, LibraryTab.GENRES, LibraryTab.STUDIOS)) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            val result = libraryRepository.getLibraryItems(
                libraryId = state.libraryId,
                collectionType = state.collectionType,
                itemTypes = itemTypesForTab(state.selectedTab, state.collectionType),
                sort = state.sort,
                filter = state.filter,
                startIndex = state.items.size,
                limit = PAGE_SIZE,
            )
            when (result) {
                is AppResult.Success -> _uiState.update { cur ->
                    val merged = (cur.items + result.data.items).distinctBy { it.id }
                    cur.copy(
                        items = merged,
                        totalCount = result.data.totalCount,
                        hasMore = result.data.hasMore,
                        isLoadingMore = false,
                    )
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoadingMore = false, snackbarMessage = result.message)
                }
            }
        }
    }

    fun updateSort(sort: LibrarySortOption) {
        _uiState.update { it.copy(sort = sort, activeAlphaLetter = null) }
        loadCurrentTab(reset = true)
    }

    fun toggleSortDirection() {
        val cur = _uiState.value.sort
        val flipped = if (cur.direction == SortDirection.ASCENDING) {
            SortDirection.DESCENDING
        } else {
            SortDirection.ASCENDING
        }
        updateSort(cur.copy(direction = flipped))
    }

    fun updateFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(filter = filter, activeAlphaLetter = null) }
        loadCurrentTab(reset = true)
    }

    fun clearFilters() {
        updateFilter(LibraryFilter())
    }

    fun toggleUnwatchedQuickFilter() {
        val cur = _uiState.value.filter
        val next = if (cur.playedFilter == PlayedFilter.UNPLAYED) PlayedFilter.ALL else PlayedFilter.UNPLAYED
        updateFilter(cur.copy(playedFilter = next))
    }

    fun toggleFavoritesQuickFilter() {
        val cur = _uiState.value.filter
        updateFilter(cur.copy(favoritesOnly = !cur.favoritesOnly))
    }

    fun toggle4kQuickFilter() {
        val cur = _uiState.value.filter
        val next = if (VideoQualityFilter.UHD_4K in cur.videoTypes) {
            cur.videoTypes - VideoQualityFilter.UHD_4K
        } else {
            cur.videoTypes + VideoQualityFilter.UHD_4K
        }
        updateFilter(cur.copy(videoTypes = next))
    }

    fun applyGenreAndBrowse(genreName: String) {
        val targetTab = if (LibraryTab.LIBRARY in _uiState.value.availableTabs) {
            LibraryTab.LIBRARY
        } else {
            _uiState.value.availableTabs.first()
        }
        _uiState.update {
            it.copy(
                selectedTab = targetTab,
                filter = it.filter.copy(genres = setOf(genreName)),
            )
        }
        loadCurrentTab(reset = true)
    }

    fun applyStudioAndBrowse(studioName: String) {
        val targetTab = if (LibraryTab.LIBRARY in _uiState.value.availableTabs) {
            LibraryTab.LIBRARY
        } else {
            _uiState.value.availableTabs.first()
        }
        _uiState.update {
            it.copy(
                selectedTab = targetTab,
                filter = it.filter.copy(studios = setOf(studioName)),
            )
        }
        loadCurrentTab(reset = true)
    }

    fun updateViewOptions(options: LibraryViewOptions) {
        _uiState.update { it.copy(viewOptions = options) }
        val libraryId = _uiState.value.libraryId
        viewModelScope.launch {
            libraryRepository.saveViewOptions(libraryId, options)
        }
    }

    fun jumpToLetter(letter: Char) {
        val state = _uiState.value
        _uiState.update { it.copy(activeAlphaLetter = letter) }

        // First try local prefix match if items are already loaded for instant zero-latency jump
        val localIdx = state.items.indexOfFirst { item ->
            val key = (item.sortName ?: item.name).trimStart().uppercase()
            if (letter == '#') {
                key.firstOrNull()?.isDigit() == true || key.firstOrNull()?.isLetter() == false
            } else {
                key.startsWith(letter.uppercaseChar())
            }
        }
        if (localIdx >= 0) {
            _uiState.update { it.copy(scrollToIndex = localIdx) }
            return
        }

        viewModelScope.launch {
            when (
                val res = libraryRepository.getAlphaJumpIndex(
                    libraryId = state.libraryId,
                    letter = letter,
                    sort = state.sort,
                    filter = state.filter,
                )
            ) {
                is AppResult.Success -> {
                    val target = res.data.coerceAtLeast(0)
                    if (target < state.items.size) {
                        _uiState.update { it.copy(scrollToIndex = target) }
                    } else {
                        // Load a window starting at target so jump always lands cleanly
                        when (
                            val page = libraryRepository.getLibraryItems(
                                libraryId = state.libraryId,
                                collectionType = state.collectionType,
                                itemTypes = itemTypesForTab(state.selectedTab, state.collectionType),
                                sort = state.sort,
                                filter = state.filter,
                                startIndex = 0,
                                limit = (target + PAGE_SIZE).coerceAtMost(300),
                            )
                        ) {
                            is AppResult.Success -> _uiState.update {
                                it.copy(
                                    items = page.data.items,
                                    totalCount = page.data.totalCount,
                                    hasMore = page.data.hasMore,
                                    scrollToIndex = target.coerceAtMost((page.data.items.size - 1).coerceAtLeast(0)),
                                )
                            }
                            is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = page.message) }
                        }
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun consumeScrollEvent() {
        _uiState.update { it.copy(scrollToIndex = null) }
    }

    fun pickRandomItem() {
        val state = _uiState.value
        viewModelScope.launch {
            when (val res = libraryRepository.getRandomItem(state.libraryId, state.filter)) {
                is AppResult.Success -> {
                    val picked = res.data ?: state.items.randomOrNull()
                    if (picked != null) {
                        _uiState.update { it.copy(randomPickedItem = picked) }
                    } else {
                        _uiState.update { it.copy(snackbarMessage = "No matching items found") }
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun consumeRandomItemEvent() {
        _uiState.update { it.copy(randomPickedItem = null) }
    }

    fun togglePlayed(item: MediaItem) {
        val newPlayed = !item.userData.played
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.setPlayed(item.id, newPlayed)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            items = state.items.map {
                                if (it.id == item.id) it.copy(userData = it.userData.copy(played = newPlayed)) else it
                            },
                            snackbarMessage = if (newPlayed) "Marked watched" else "Marked unwatched",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun toggleFavorite(item: MediaItem) {
        val newFav = !item.userData.isFavorite
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.setFavorite(item.id, newFav)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            items = state.items.map {
                                if (it.id == item.id) it.copy(userData = it.userData.copy(isFavorite = newFav)) else it
                            },
                            snackbarMessage = if (newFav) "Added to Favorites" else "Removed from Favorites",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun addItemToPlaylist(playlistId: String, item: MediaItem) {
        viewModelScope.launch {
            when (val res = libraryRepository.addToPlaylist(playlistId, listOf(item.id))) {
                is AppResult.Success -> _uiState.update { it.copy(snackbarMessage = "Added \"${item.name}\" to playlist") }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun createPlaylistWithItem(name: String, item: MediaItem) {
        if (name.isBlank()) return
        viewModelScope.launch {
            when (val res = libraryRepository.createPlaylist(name.trim(), listOf(item.id), item.type)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            userPlaylists = (listOf(res.data) + it.userPlaylists).distinctBy { p -> p.id },
                            snackbarMessage = "Created playlist \"${res.data.name}\"",
                        )
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun loadCurrentTab(reset: Boolean) {
        val state = _uiState.value
        if (state.libraryId.isBlank()) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (reset) {
                _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            }
            when (state.selectedTab) {
                LibraryTab.RECOMMENDED -> {
                    when (val res = libraryRepository.getRecommendedItems(state.libraryId, state.collectionType)) {
                        is AppResult.Success -> _uiState.update {
                            it.copy(recommendedSections = res.data, isLoading = false, errorMessage = null)
                        }
                        is AppResult.Error -> _uiState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                    }
                }
                LibraryTab.GENRES -> {
                    when (val res = libraryRepository.getGenres(state.libraryId)) {
                        is AppResult.Success -> _uiState.update {
                            it.copy(genres = res.data, totalCount = res.data.size, isLoading = false, errorMessage = null)
                        }
                        is AppResult.Error -> _uiState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                    }
                }
                LibraryTab.STUDIOS -> {
                    when (val res = libraryRepository.getStudios(state.libraryId)) {
                        is AppResult.Success -> _uiState.update {
                            it.copy(studios = res.data, totalCount = res.data.size, isLoading = false, errorMessage = null)
                        }
                        is AppResult.Error -> _uiState.update {
                            it.copy(isLoading = false, errorMessage = res.message)
                        }
                    }
                }
                else -> {
                    val effectiveFilter = if (state.selectedTab == LibraryTab.FAVORITES) {
                        state.filter.copy(favoritesOnly = true)
                    } else {
                        state.filter
                    }
                    val result = libraryRepository.getLibraryItems(
                        libraryId = state.libraryId,
                        collectionType = state.collectionType,
                        itemTypes = itemTypesForTab(state.selectedTab, state.collectionType),
                        sort = state.sort,
                        filter = effectiveFilter,
                        startIndex = 0,
                        limit = PAGE_SIZE,
                    )
                    when (result) {
                        is AppResult.Success -> _uiState.update {
                            it.copy(
                                items = result.data.items,
                                totalCount = result.data.totalCount,
                                hasMore = result.data.hasMore,
                                isLoading = false,
                                errorMessage = null,
                            )
                        }
                        is AppResult.Error -> _uiState.update {
                            it.copy(isLoading = false, errorMessage = result.message)
                        }
                    }
                }
            }
        }
    }

    private suspend fun loadFilterOptions(libraryId: String) {
        when (val res = libraryRepository.getFilterOptions(libraryId)) {
            is AppResult.Success -> _uiState.update { it.copy(filterOptions = res.data) }
            is AppResult.Error -> Unit
        }
    }

    private suspend fun loadUserPlaylists() {
        when (
            val res = libraryRepository.getLibraryItems(
                libraryId = "",
                collectionType = "playlists",
                itemTypes = setOf(MediaType.PLAYLIST),
                limit = 50,
            )
        ) {
            is AppResult.Success -> _uiState.update { it.copy(userPlaylists = res.data.items) }
            is AppResult.Error -> Unit
        }
    }

    companion object {
        private const val PAGE_SIZE = 60

        fun tabsForCollectionType(collectionType: String?): List<LibraryTab> =
            when (collectionType?.lowercase()) {
                "movies" -> listOf(
                    LibraryTab.LIBRARY,
                    LibraryTab.RECOMMENDED,
                    LibraryTab.COLLECTIONS,
                    LibraryTab.GENRES,
                    LibraryTab.STUDIOS,
                )
                "tvshows" -> listOf(
                    LibraryTab.LIBRARY,
                    LibraryTab.RECOMMENDED,
                    LibraryTab.COLLECTIONS,
                    LibraryTab.GENRES,
                    LibraryTab.STUDIOS,
                )
                "music" -> listOf(
                    LibraryTab.ALBUMS,
                    LibraryTab.ARTISTS,
                    LibraryTab.SONGS,
                    LibraryTab.GENRES,
                    LibraryTab.PLAYLISTS,
                )
                "homevideos", "photos" -> listOf(
                    LibraryTab.PHOTOS,
                    LibraryTab.LIBRARY,
                    LibraryTab.FAVORITES,
                )
                "boxsets" -> listOf(LibraryTab.COLLECTIONS, LibraryTab.LIBRARY)
                "playlists" -> listOf(LibraryTab.PLAYLISTS)
                else -> listOf(
                    LibraryTab.LIBRARY,
                    LibraryTab.COLLECTIONS,
                    LibraryTab.GENRES,
                    LibraryTab.STUDIOS,
                )
            }

        fun itemTypesForTab(tab: LibraryTab, collectionType: String?): Set<MediaType> =
            when (tab) {
                LibraryTab.COLLECTIONS -> setOf(MediaType.BOX_SET)
                LibraryTab.PLAYLISTS -> setOf(MediaType.PLAYLIST)
                LibraryTab.ALBUMS -> setOf(MediaType.MUSIC_ALBUM)
                LibraryTab.ARTISTS -> setOf(MediaType.MUSIC_ARTIST)
                LibraryTab.SONGS -> setOf(MediaType.AUDIO)
                LibraryTab.PHOTOS -> setOf(MediaType.PHOTO, MediaType.HOME_VIDEO, MediaType.FOLDER)
                LibraryTab.LIBRARY, LibraryTab.FAVORITES -> when (collectionType?.lowercase()) {
                    "movies" -> setOf(MediaType.MOVIE)
                    "tvshows" -> setOf(MediaType.SERIES)
                    "music" -> setOf(MediaType.MUSIC_ALBUM)
                    "boxsets" -> setOf(MediaType.BOX_SET)
                    "playlists" -> setOf(MediaType.PLAYLIST)
                    "homevideos", "photos" -> setOf(MediaType.PHOTO, MediaType.HOME_VIDEO)
                    else -> emptySet()
                }
                else -> emptySet()
            }

        fun defaultTitleForCollectionType(collectionType: String?): String =
            when (collectionType?.lowercase()) {
                "movies" -> "Movies"
                "tvshows" -> "TV Shows"
                "music" -> "Music"
                "homevideos", "photos" -> "Photos & Videos"
                "boxsets" -> "Collections"
                "playlists" -> "Playlists"
                else -> "Library"
            }

        fun tabLabel(tab: LibraryTab, collectionType: String?): String =
            when (tab) {
                LibraryTab.RECOMMENDED -> if (collectionType.equals("tvshows", true)) "Next Up & Picks" else "Suggestions"
                LibraryTab.LIBRARY -> "Library"
                LibraryTab.COLLECTIONS -> "Collections"
                LibraryTab.GENRES -> "Genres"
                LibraryTab.STUDIOS -> if (collectionType.equals("tvshows", true)) "Networks" else "Studios"
                LibraryTab.ALBUMS -> "Albums"
                LibraryTab.ARTISTS -> "Artists"
                LibraryTab.SONGS -> "Songs"
                LibraryTab.PLAYLISTS -> "Playlists"
                LibraryTab.FAVORITES -> "Favorites"
                LibraryTab.PHOTOS -> "Photos"
                LibraryTab.TV_GUIDE -> "Guide"
                LibraryTab.DVR_SCHEDULE -> "Schedule"
                LibraryTab.RECORDINGS -> "Recordings"
            }

        fun sortLabel(field: LibrarySortField): String =
            when (field) {
                LibrarySortField.SORT_NAME -> "Title"
                LibrarySortField.PREMIERE_DATE -> "Release Date"
                LibrarySortField.DATE_CREATED -> "Date Added"
                LibrarySortField.DATE_PLAYED -> "Date Played"
                LibrarySortField.COMMUNITY_RATING -> "Community Rating"
                LibrarySortField.CRITIC_RATING -> "Critic Rating"
                LibrarySortField.RUNTIME -> "Runtime"
                LibrarySortField.OFFICIAL_RATING -> "Content Rating"
                LibrarySortField.PLAY_COUNT -> "Play Count"
                LibrarySortField.RANDOM -> "Random"
                LibrarySortField.INDEX_NUMBER -> "Index Number"
                LibrarySortField.PARENT_INDEX_NUMBER -> "Season / Disc"
                LibrarySortField.ALBUM -> "Album"
                LibrarySortField.ALBUM_ARTIST -> "Album Artist"
                LibrarySortField.ARTIST -> "Artist"
                LibrarySortField.PRODUCTION_YEAR -> "Year"
            }
    }
}
