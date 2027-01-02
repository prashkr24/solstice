package app.solstice.jellyfin.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.Dp
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.model.AppRoute
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PinEntryMode
import app.solstice.jellyfin.core.model.SettingsSection
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.feature.auth.OnboardingRoute
import app.solstice.jellyfin.feature.auth.PinEntryRoute
import app.solstice.jellyfin.feature.auth.QuickConnectRoute
import app.solstice.jellyfin.feature.auth.UserSelectRoute
import app.solstice.jellyfin.feature.details.ItemDetailScreen
import app.solstice.jellyfin.feature.details.PersonDetailScreen
import app.solstice.jellyfin.feature.details.SeriesOverviewScreen
import app.solstice.jellyfin.feature.discover.DiscoverScreen
import app.solstice.jellyfin.feature.discover.SeerrDetailScreen
import app.solstice.jellyfin.feature.home.HomeEditorRoute
import app.solstice.jellyfin.feature.home.HomeRoute
import app.solstice.jellyfin.feature.library.CollectionDetailScreen
import app.solstice.jellyfin.feature.library.FavoritesScreen
import app.solstice.jellyfin.feature.library.LibraryScreen
import app.solstice.jellyfin.feature.library.PlaylistDetailScreen
import app.solstice.jellyfin.feature.livetv.LiveTvRecordingsScreen
import app.solstice.jellyfin.feature.livetv.LiveTvScreen
import app.solstice.jellyfin.feature.player.MusicPlayerRoute
import app.solstice.jellyfin.feature.player.PhotoSlideshowRoute
import app.solstice.jellyfin.feature.player.VideoPlayerRoute
import app.solstice.jellyfin.feature.search.SearchScreen
import app.solstice.jellyfin.feature.settings.DiagnosticsScreen
import app.solstice.jellyfin.feature.settings.SettingsScreen

/**
 * Unified type-safe Navigation Compose graph hosting all Solstice destinations across
 * Android TV, Phone, and Tablet.
 */
@OptIn(UnstableApi::class)
@Composable
fun SolsticeNavHost(
    navController: NavHostController,
    startDestination: AppRoute,
    topChromeInset: Dp,
    bottomChromeInset: Dp,
    onScrolledPastHeroChanged: (Boolean) -> Unit,
    onAmbientGlowUrlChanged: (String?) -> Unit,
    onThemeSongUrlChanged: (url: String?, volume: ThemeSongVolume) -> Unit,
    onVideoPlaybackActiveChanged: (Boolean) -> Unit,
    onRequestPip: () -> Unit,
    modifier: Modifier = Modifier,
    primaryTabLibraryIds: Set<String> = emptySet(),
    hasDiscoverTab: Boolean = false,
    homeHeroFocusRequester: FocusRequester = remember { FocusRequester() },
    onRegisterHomeFocusDown: (((() -> Boolean)?) -> Unit)? = null,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        // --- Auth & Multi-Server Flow ---
        composable<AppRoute.Onboarding> {
            OnboardingRoute(
                onServerConnected = { serverId ->
                    navController.navigate(AppRoute.UserSelect(serverId = serverId))
                },
                onDemoEntered = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.ServerSelect> {
            OnboardingRoute(
                onServerConnected = { serverId ->
                    navController.navigate(AppRoute.UserSelect(serverId = serverId))
                },
                onDemoEntered = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.UserSelect> { entry ->
            val route = entry.toRoute<AppRoute.UserSelect>()
            UserSelectRoute(
                serverId = route.serverId,
                onSwitchServer = {
                    navController.navigate(AppRoute.ServerSelect)
                },
                onOpenQuickConnect = { serverId ->
                    navController.navigate(AppRoute.QuickConnect(serverId = serverId))
                },
                onRequirePin = { serverId, userId ->
                    navController.navigate(
                        AppRoute.PinEntry(
                            serverId = serverId,
                            userId = userId,
                            mode = PinEntryMode.UNLOCK,
                        ),
                    )
                },
                onAuthenticated = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.QuickConnect> { entry ->
            val route = entry.toRoute<AppRoute.QuickConnect>()
            QuickConnectRoute(
                serverId = route.serverId,
                onBack = { navController.popBackStack() },
                onFallbackPassword = { navController.popBackStack() },
                onAuthenticated = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.PinEntry> { entry ->
            val route = entry.toRoute<AppRoute.PinEntry>()
            PinEntryRoute(
                serverId = route.serverId,
                userId = route.userId,
                mode = route.mode,
                onBack = { navController.popBackStack() },
                onUnlocked = {
                    navController.navigate(AppRoute.Home) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onPinUpdated = { navController.popBackStack() },
            )
        }

        // --- Home & Home Row Editor ---
        composable<AppRoute.Home> {
            HomeRoute(
                onItemClick = { itemId, mediaType ->
                    navigateToItem(navController, itemId, mediaType)
                },
                onPlayItem = { itemId, startPosMs ->
                    navController.navigate(
                        AppRoute.Player(
                            itemId = itemId,
                            startPositionMs = startPosMs,
                        ),
                    )
                },
                onOpenLibrary = { libraryId, collectionType, title ->
                    navController.navigate(
                        AppRoute.Library(
                            libraryId = libraryId,
                            collectionType = collectionType,
                            title = title,
                        ),
                    )
                },
                onOpenLiveTv = {
                    navController.navigate(AppRoute.LiveTvGuide())
                },
                onOpenFavorites = {
                    navController.navigate(AppRoute.Favorites)
                },
                onOpenDiscover = {
                    navController.navigate(AppRoute.Discover())
                },
                onOpenHomeEditor = {
                    navController.navigate(AppRoute.HomeEditor)
                },
                topChromeInset = topChromeInset,
                bottomChromeInset = bottomChromeInset,
                onScrolledPastHeroChanged = onScrolledPastHeroChanged,
                onAmbientGlowUrlChanged = onAmbientGlowUrlChanged,
                heroPrimaryFocusRequester = homeHeroFocusRequester,
                onRegisterTopBarDownHandler = onRegisterHomeFocusDown,
            )
        }

        composable<AppRoute.HomeEditor> {
            HomeEditorRoute(
                onBack = { navController.popBackStack() },
            )
        }

        // --- Library, Collections, Playlists & Favorites ---
        composable<AppRoute.Library> { entry ->
            val route = entry.toRoute<AppRoute.Library>()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topChromeInset, bottom = bottomChromeInset),
            ) {
                LibraryScreen(
                    libraryId = route.libraryId,
                    collectionType = route.collectionType,
                    initialTab = route.initialTab,
                    title = route.title,
                    showBackButton = !(layoutInfo.isCompactPhone && route.libraryId in primaryTabLibraryIds),
                    onItemClick = { item -> navigateToMediaItem(navController, item) },
                    onPlayItem = { item -> playMediaItem(navController, item) },
                    onCollectionClick = { collectionId, title ->
                        navController.navigate(AppRoute.CollectionDetail(collectionId, title))
                    },
                    onPlaylistClick = { playlistId, title ->
                        navController.navigate(AppRoute.PlaylistDetail(playlistId, title))
                    },
                    onPhotoSlideshowClick = { folderId, startItemId ->
                        navController.navigate(AppRoute.PhotoSlideshow(folderId, startItemId))
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable<AppRoute.CollectionDetail> { entry ->
            val route = entry.toRoute<AppRoute.CollectionDetail>()
            CollectionDetailScreen(
                collectionId = route.collectionId,
                title = route.title,
                onItemClick = { item -> navigateToMediaItem(navController, item) },
                onPlayQueue = { itemIds, shuffle ->
                    itemIds.firstOrNull()?.let { firstId ->
                        navController.navigate(
                            AppRoute.Player(
                                itemId = firstId,
                                shuffle = shuffle,
                                queueIds = itemIds,
                            ),
                        )
                    }
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.PlaylistDetail> { entry ->
            val route = entry.toRoute<AppRoute.PlaylistDetail>()
            PlaylistDetailScreen(
                playlistId = route.playlistId,
                title = route.title,
                onItemClick = { item -> navigateToMediaItem(navController, item) },
                onPlayQueue = { itemIds, shuffle ->
                    itemIds.firstOrNull()?.let { firstId ->
                        navController.navigate(
                            AppRoute.Player(
                                itemId = firstId,
                                shuffle = shuffle,
                                queueIds = itemIds,
                            ),
                        )
                    }
                },
                onPlaylistCreated = { playlistId, title ->
                    navController.navigate(AppRoute.PlaylistDetail(playlistId, title))
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Favorites> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topChromeInset, bottom = bottomChromeInset),
            ) {
                FavoritesScreen(
                    showBackButton = !layoutInfo.isCompactPhone,
                    onItemClick = { item -> navigateToMediaItem(navController, item) },
                    onPlayItem = { item -> playMediaItem(navController, item) },
                    onPersonClick = { personId, name ->
                        navController.navigate(AppRoute.PersonDetail(personId, name))
                    },
                    onCollectionClick = { collectionId, title ->
                        navController.navigate(AppRoute.CollectionDetail(collectionId, title))
                    },
                    onPlaylistClick = { playlistId, title ->
                        navController.navigate(AppRoute.PlaylistDetail(playlistId, title))
                    },
                    onBack = { navController.popBackStack() },
                )
            }
        }

        // --- Item, Series Overview & Person Details ---
        composable<AppRoute.ItemDetail> { entry ->
            val route = entry.toRoute<AppRoute.ItemDetail>()
            DisposableEffect(route.itemId) {
                onDispose {
                    onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                }
            }
            ItemDetailScreen(
                itemId = route.itemId,
                itemType = route.itemType,
                onPlayItem = { itemId, startPosMs, mediaSourceId, audioIdx, subIdx ->
                    onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                    navController.navigate(
                        AppRoute.Player(
                            itemId = itemId,
                            startPositionMs = startPosMs,
                            mediaSourceId = mediaSourceId,
                            audioStreamIndex = audioIdx,
                            subtitleStreamIndex = subIdx,
                        ),
                    )
                },
                onOpenMusicPlayer = { itemId, albumId, shuffle ->
                    onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                    navController.navigate(
                        AppRoute.MusicPlayer(
                            itemId = itemId,
                            albumId = albumId,
                            shuffle = shuffle,
                        ),
                    )
                },
                onOpenItemDetail = { itemId, itemType ->
                    navigateToItem(navController, itemId, itemType)
                },
                onOpenSeriesOverview = { seriesId, seasonId ->
                    navController.navigate(
                        AppRoute.SeriesOverview(seriesId = seriesId, seasonId = seasonId),
                    )
                },
                onOpenPersonDetail = { personId, personName ->
                    navController.navigate(AppRoute.PersonDetail(personId, personName))
                },
                onOpenCollection = { collectionId, title ->
                    navController.navigate(AppRoute.CollectionDetail(collectionId, title))
                },
                onOpenSeerrDetail = { tmdbId, mediaType ->
                    navController.navigate(AppRoute.SeerrDetail(tmdbId, mediaType))
                },
                onThemeSongUrlChanged = onThemeSongUrlChanged,
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.SeriesOverview> { entry ->
            val route = entry.toRoute<AppRoute.SeriesOverview>()
            SeriesOverviewScreen(
                seriesId = route.seriesId,
                initialSeasonId = route.seasonId,
                onPlayEpisode = { episodeId, startPosMs ->
                    navController.navigate(
                        AppRoute.Player(itemId = episodeId, startPositionMs = startPosMs),
                    )
                },
                onOpenEpisodeDetail = { episodeId ->
                    navController.navigate(
                        AppRoute.ItemDetail(itemId = episodeId, itemType = MediaType.EPISODE),
                    )
                },
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.PersonDetail> { entry ->
            val route = entry.toRoute<AppRoute.PersonDetail>()
            PersonDetailScreen(
                personId = route.personId,
                personName = route.personName,
                onOpenItemDetail = { itemId, itemType ->
                    navigateToItem(navController, itemId, itemType)
                },
                onOpenSeerrDetail = { tmdbId, mediaType ->
                    navController.navigate(AppRoute.SeerrDetail(tmdbId, mediaType))
                },
                onBack = { navController.popBackStack() },
            )
        }

        // --- Live TV & DVR ---
        composable<AppRoute.LiveTvGuide> { entry ->
            val route = entry.toRoute<AppRoute.LiveTvGuide>()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topChromeInset, bottom = bottomChromeInset),
            ) {
                LiveTvScreen(
                    initialTab = route.initialTab,
                    applySystemBarInsets = false,
                    onPlayItem = { itemId ->
                        navController.navigate(AppRoute.Player(itemId = itemId))
                    },
                    onNavigateBack = { navController.popBackStack() },
                )
            }
        }

        composable<AppRoute.LiveTvRecordings> { entry ->
            val route = entry.toRoute<AppRoute.LiveTvRecordings>()
            LiveTvRecordingsScreen(
                folderId = route.folderId,
                onPlayRecording = { recordingId ->
                    navController.navigate(AppRoute.Player(itemId = recordingId))
                },
                onNavigateBack = { navController.popBackStack() },
            )
        }

        // --- Search & Voice Search ---
        composable<AppRoute.Search> { entry ->
            val route = entry.toRoute<AppRoute.Search>()
            SearchScreen(
                initialQuery = route.initialQuery,
                voiceAutoStart = route.voiceAutoStart,
                onNavigateBack = { navController.popBackStack() },
                onOpenMediaItem = { item -> navigateToMediaItem(navController, item) },
                onOpenPerson = { personId, name ->
                    navController.navigate(AppRoute.PersonDetail(personId, name))
                },
                onPlayLiveChannel = { channelId ->
                    navController.navigate(AppRoute.Player(itemId = channelId))
                },
                onOpenLiveTvGuide = {
                    navController.navigate(AppRoute.LiveTvGuide())
                },
                onOpenSeerrItem = { tmdbId, mediaType ->
                    navController.navigate(AppRoute.SeerrDetail(tmdbId, mediaType))
                },
            )
        }

        // --- Seerr / Jellyseerr Discover ---
        composable<AppRoute.Discover> { entry ->
            val route = entry.toRoute<AppRoute.Discover>()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topChromeInset, bottom = bottomChromeInset),
            ) {
                DiscoverScreen(
                    initialTab = route.initialTab,
                    applySystemBarInsets = false,
                    showBackButton = !hasDiscoverTab,
                    onNavigateBack = { navController.popBackStack() },
                    onOpenSeerrDetail = { tmdbId, mediaType ->
                        navController.navigate(AppRoute.SeerrDetail(tmdbId, mediaType))
                    },
                    onOpenSeerrSettings = {
                        navController.navigate(AppRoute.Settings(section = SettingsSection.SEERR))
                    },
                )
            }
        }

        composable<AppRoute.SeerrDetail> { entry ->
            val route = entry.toRoute<AppRoute.SeerrDetail>()
            SeerrDetailScreen(
                tmdbId = route.tmdbId,
                mediaType = route.mediaType,
                onNavigateBack = { navController.popBackStack() },
                onOpenInJellyfin = { jellyfinItemId ->
                    navController.navigate(
                        AppRoute.ItemDetail(itemId = jellyfinItemId, itemType = MediaType.MOVIE),
                    )
                },
                onOpenSeerrDetail = { tmdbId, mediaType ->
                    navController.navigate(AppRoute.SeerrDetail(tmdbId, mediaType))
                },
                onOpenPerson = { personId, name ->
                    navController.navigate(AppRoute.PersonDetail(personId, name))
                },
            )
        }

        // --- Settings & Diagnostics ---
        composable<AppRoute.Settings> { entry ->
            val route = entry.toRoute<AppRoute.Settings>()
            SettingsScreen(
                initialSection = route.section,
                onNavigateBack = { navController.popBackStack() },
                onOpenHomeEditor = { navController.navigate(AppRoute.HomeEditor) },
                onOpenDiagnostics = { navController.navigate(AppRoute.Diagnostics) },
                onLaunchScreensaver = { navController.navigate(AppRoute.AmbientScreensaver) },
                onSwitchServer = { navController.navigate(AppRoute.ServerSelect) },
                onSwitchUser = { serverId -> navController.navigate(AppRoute.UserSelect(serverId)) },
                onAddServer = { navController.navigate(AppRoute.Onboarding) },
                onOpenPinEntry = { serverId, userId, mode ->
                    navController.navigate(AppRoute.PinEntry(serverId, userId, mode))
                },
                onSignedOut = {
                    navController.navigate(AppRoute.Onboarding) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }

        composable<AppRoute.Diagnostics> {
            DiagnosticsScreen(
                onNavigateBack = { navController.popBackStack() },
            )
        }

        // --- In-App Ambient Screensaver ---
        composable<AppRoute.AmbientScreensaver> {
            AmbientScreensaverRoute(
                onWake = { navController.popBackStack() },
            )
        }

        // --- Video, Music & Photo Players (:feature:player) ---
        composable<AppRoute.Player> { entry ->
            val route = entry.toRoute<AppRoute.Player>()
            LaunchedEffect(Unit) { onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED) }
            DisposableEffect(route.itemId) {
                onVideoPlaybackActiveChanged(true)
                onDispose { onVideoPlaybackActiveChanged(false) }
            }
            VideoPlayerRoute(
                itemId = route.itemId,
                startPositionMs = route.startPositionMs,
                mediaSourceId = route.mediaSourceId,
                audioStreamIndex = route.audioStreamIndex,
                subtitleStreamIndex = route.subtitleStreamIndex,
                shuffle = route.shuffle,
                queueIds = route.queueIds,
                forceTranscode = route.forceTranscode,
                engineOverride = route.engineOverride,
                onNavigateBack = { navController.popBackStack() },
                onEnterPip = onRequestPip,
            )
        }

        composable<AppRoute.MusicPlayer> { entry ->
            val route = entry.toRoute<AppRoute.MusicPlayer>()
            LaunchedEffect(Unit) { onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED) }
            MusicPlayerRoute(
                itemId = route.itemId,
                albumId = route.albumId,
                shuffle = route.shuffle,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.PhotoSlideshow> { entry ->
            val route = entry.toRoute<AppRoute.PhotoSlideshow>()
            PhotoSlideshowRoute(
                folderId = route.folderId,
                startItemId = route.startItemId,
                autoPlay = route.autoPlay,
                onNavigateBack = { navController.popBackStack() },
                onPlayVideoItem = { videoId ->
                    navController.navigate(AppRoute.Player(itemId = videoId))
                },
            )
        }
    }
}

private fun navigateToItem(
    navController: NavHostController,
    itemId: String,
    mediaType: MediaType,
) {
    when (mediaType) {
        MediaType.BOX_SET -> navController.navigate(AppRoute.CollectionDetail(collectionId = itemId))
        MediaType.PLAYLIST -> navController.navigate(AppRoute.PlaylistDetail(playlistId = itemId))
        MediaType.PERSON -> navController.navigate(AppRoute.PersonDetail(personId = itemId))
        MediaType.PHOTO -> navController.navigate(AppRoute.PhotoSlideshow(folderId = itemId, startItemId = itemId))
        MediaType.AUDIO -> navController.navigate(AppRoute.MusicPlayer(itemId = itemId))
        MediaType.LIVE_TV_CHANNEL -> navController.navigate(AppRoute.Player(itemId = itemId))
        MediaType.FOLDER -> navController.navigate(AppRoute.Library(libraryId = itemId))
        else -> navController.navigate(AppRoute.ItemDetail(itemId = itemId, itemType = mediaType))
    }
}

private fun navigateToMediaItem(
    navController: NavHostController,
    item: MediaItem,
) {
    when (item.type) {
        MediaType.BOX_SET -> navController.navigate(
            AppRoute.CollectionDetail(collectionId = item.id, title = item.name),
        )
        MediaType.PLAYLIST -> navController.navigate(
            AppRoute.PlaylistDetail(playlistId = item.id, title = item.name),
        )
        MediaType.PERSON -> navController.navigate(
            AppRoute.PersonDetail(personId = item.id, personName = item.name),
        )
        MediaType.PHOTO -> navController.navigate(
            AppRoute.PhotoSlideshow(folderId = item.parentId ?: item.id, startItemId = item.id),
        )
        MediaType.AUDIO -> navController.navigate(
            AppRoute.MusicPlayer(itemId = item.id, albumId = item.albumId),
        )
        MediaType.LIVE_TV_CHANNEL -> navController.navigate(AppRoute.Player(itemId = item.id))
        MediaType.FOLDER -> navController.navigate(
            AppRoute.Library(
                libraryId = item.id,
                collectionType = item.collectionType,
                title = item.name,
            ),
        )
        else -> navController.navigate(AppRoute.ItemDetail(itemId = item.id, itemType = item.type))
    }
}

private fun playMediaItem(
    navController: NavHostController,
    item: MediaItem,
) {
    when (item.type) {
        MediaType.AUDIO -> navController.navigate(
            AppRoute.MusicPlayer(itemId = item.id, albumId = item.albumId),
        )
        MediaType.MUSIC_ALBUM -> navController.navigate(
            AppRoute.MusicPlayer(albumId = item.id),
        )
        MediaType.PHOTO -> navController.navigate(
            AppRoute.PhotoSlideshow(folderId = item.parentId ?: item.id, startItemId = item.id),
        )
        else -> navController.navigate(
            AppRoute.Player(
                itemId = item.id,
                startPositionMs = item.userData.playbackPositionMs.takeIf { it > 0L },
            ),
        )
    }
}
