package app.solstice.jellyfin.system

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import app.solstice.jellyfin.core.model.AppRoute
import app.solstice.jellyfin.core.model.LiveTvTab
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SeerrDiscoverTab
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SettingsSection

/**
 * Result of parsing an incoming Android [Intent] (custom URI deep link, Android TV Watch Next
 * card click, Voice Search intent, or external automation intent — Domain 12).
 */
data class ParsedDeepLink(
    val route: AppRoute,
    val serverId: String? = null,
    val userId: String? = null,
)

/**
 * Parses `solstice://`, `jellyfin://`, Android TV Watch Next, Voice Search (`ACTION_SEARCH`),
 * and automation (`ACTION_PLAYBACK`) intents into type-safe [AppRoute] destinations.
 */
object DeepLinkParser {

    const val SCHEME_SOLSTICE = "solstice"
    const val SCHEME_JELLYFIN = "jellyfin"

    const val ACTION_PLAYBACK = "app.solstice.jellyfin.action.PLAYBACK"

    const val EXTRA_SERVER_ID = "serverId"
    const val EXTRA_USER_ID = "userId"
    const val EXTRA_ITEM_ID = "itemId"
    const val EXTRA_QUERY = "query"
    const val EXTRA_POSITION = "position"
    const val EXTRA_SHUFFLE = "shuffle"

    private val SUPPORTED_SCHEMES = setOf(SCHEME_SOLSTICE, SCHEME_JELLYFIN)

    fun parseIntent(intent: Intent?): ParsedDeepLink? {
        if (intent == null) return null

        val action = intent.action
        val extraServerId = intent.getStringExtra(EXTRA_SERVER_ID)?.takeIf { it.isNotBlank() }
        val extraUserId = intent.getStringExtra(EXTRA_USER_ID)?.takeIf { it.isNotBlank() }

        // 1. Direct automation playback action (Wholphin Intents.md parity)
        if (action == ACTION_PLAYBACK) {
            val itemId = intent.getStringExtra(EXTRA_ITEM_ID)?.trim().orEmpty()
            if (itemId.isNotEmpty()) {
                val positionMs = intent.getLongExtra(EXTRA_POSITION, -1L).takeIf { it >= 0L }
                val shuffle = intent.getBooleanExtra(EXTRA_SHUFFLE, false)
                return ParsedDeepLink(
                    route = AppRoute.Player(
                        itemId = itemId,
                        startPositionMs = positionMs,
                        shuffle = shuffle,
                    ),
                    serverId = extraServerId,
                    userId = extraUserId,
                )
            }
        }

        // 2. Android TV / Phone Voice Search & Global Search intent
        if (action == Intent.ACTION_SEARCH || action == "com.google.android.gms.actions.SEARCH_ACTION") {
            val query = intent.getStringExtra(SearchManager.QUERY)
                ?: intent.getStringExtra(EXTRA_QUERY)
            return ParsedDeepLink(
                route = AppRoute.Search(
                    initialQuery = query?.trim()?.takeIf { it.isNotEmpty() },
                    voiceAutoStart = query.isNullOrBlank(),
                ),
                serverId = extraServerId,
                userId = extraUserId,
            )
        }

        // 3. URI-based deep links (solstice:// or jellyfin://)
        val dataUri = intent.data ?: return null
        val parsedFromUri = parseUri(dataUri) ?: return null
        return parsedFromUri.copy(
            serverId = parsedFromUri.serverId ?: extraServerId,
            userId = parsedFromUri.userId ?: extraUserId,
        )
    }

    fun parseUri(uri: Uri?): ParsedDeepLink? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme !in SUPPORTED_SCHEMES) return null

        val host = uri.host?.lowercase().orEmpty()
        val segments = uri.pathSegments.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }
        val serverId = uri.getQueryParameter(EXTRA_SERVER_ID)?.takeIf { it.isNotBlank() }
        val userId = uri.getQueryParameter(EXTRA_USER_ID)?.takeIf { it.isNotBlank() }

        val route: AppRoute = when (host) {
            "home", "" -> AppRoute.Home

            "play", "player", "playback" -> {
                val itemId = segments.firstOrNull()
                    ?: uri.getQueryParameter(EXTRA_ITEM_ID)
                    ?: return null
                val positionMs = (uri.getQueryParameter("positionMs") ?: uri.getQueryParameter(EXTRA_POSITION))
                    ?.toLongOrNull()
                    ?.takeIf { it >= 0L }
                val mediaSourceId = uri.getQueryParameter("mediaSourceId")?.takeIf { it.isNotBlank() }
                val audioIndex = uri.getQueryParameter("audioIndex")?.toIntOrNull()
                val subtitleIndex = uri.getQueryParameter("subtitleIndex")?.toIntOrNull()
                val shuffle = uri.getQueryParameter(EXTRA_SHUFFLE).toBooleanFlexible()
                val forceTranscode = uri.getQueryParameter("forceTranscode").toBooleanFlexible()
                AppRoute.Player(
                    itemId = itemId,
                    startPositionMs = positionMs,
                    mediaSourceId = mediaSourceId,
                    audioStreamIndex = audioIndex,
                    subtitleStreamIndex = subtitleIndex,
                    shuffle = shuffle,
                    forceTranscode = forceTranscode,
                )
            }

            "item", "details", "movie", "episode" -> {
                val itemId = segments.firstOrNull()
                    ?: uri.getQueryParameter(EXTRA_ITEM_ID)
                    ?: return null
                val defaultType = when (host) {
                    "episode" -> MediaType.EPISODE
                    else -> MediaType.MOVIE
                }
                val itemType = parseMediaType(uri.getQueryParameter("type"), defaultType)
                AppRoute.ItemDetail(itemId = itemId, itemType = itemType)
            }

            "series", "show" -> {
                val seriesId = segments.firstOrNull()
                    ?: uri.getQueryParameter("seriesId")
                    ?: uri.getQueryParameter(EXTRA_ITEM_ID)
                    ?: return null
                val seasonId = uri.getQueryParameter("seasonId")?.takeIf { it.isNotBlank() }
                val episodeId = uri.getQueryParameter("episodeId")?.takeIf { it.isNotBlank() }
                if (seasonId != null || episodeId != null) {
                    AppRoute.SeriesOverview(
                        seriesId = seriesId,
                        seasonId = seasonId,
                        initialEpisodeId = episodeId,
                    )
                } else {
                    AppRoute.ItemDetail(itemId = seriesId, itemType = MediaType.SERIES)
                }
            }

            "library" -> {
                val libraryId = segments.firstOrNull()
                    ?: uri.getQueryParameter("libraryId")
                    ?: return null
                AppRoute.Library(
                    libraryId = libraryId,
                    collectionType = uri.getQueryParameter("collectionType")?.takeIf { it.isNotBlank() },
                    initialTab = uri.getQueryParameter("tab")?.takeIf { it.isNotBlank() },
                    title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() },
                )
            }

            "collection", "boxset" -> {
                val collectionId = segments.firstOrNull()
                    ?: uri.getQueryParameter("collectionId")
                    ?: return null
                AppRoute.CollectionDetail(
                    collectionId = collectionId,
                    title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() },
                )
            }

            "playlist" -> {
                val playlistId = segments.firstOrNull()
                    ?: uri.getQueryParameter("playlistId")
                    ?: return null
                AppRoute.PlaylistDetail(
                    playlistId = playlistId,
                    title = uri.getQueryParameter("title")?.takeIf { it.isNotBlank() },
                )
            }

            "person" -> {
                val personId = segments.firstOrNull()
                    ?: uri.getQueryParameter("personId")
                    ?: return null
                AppRoute.PersonDetail(
                    personId = personId,
                    personName = uri.getQueryParameter("name")?.takeIf { it.isNotBlank() },
                )
            }

            "music", "audio" -> AppRoute.MusicPlayer(
                itemId = segments.firstOrNull() ?: uri.getQueryParameter(EXTRA_ITEM_ID)?.takeIf { it.isNotBlank() },
                albumId = uri.getQueryParameter("albumId")?.takeIf { it.isNotBlank() },
                shuffle = uri.getQueryParameter(EXTRA_SHUFFLE).toBooleanFlexible(),
            )

            "photos", "slideshow" -> {
                val folderId = segments.firstOrNull()
                    ?: uri.getQueryParameter("folderId")
                    ?: return null
                AppRoute.PhotoSlideshow(
                    folderId = folderId,
                    startItemId = uri.getQueryParameter("startItemId")?.takeIf { it.isNotBlank() },
                    autoPlay = uri.getQueryParameter("autoPlay").toBooleanFlexible(),
                )
            }

            "livetv", "guide", "epg" -> {
                val tab = uri.getQueryParameter("tab")?.let { raw ->
                    LiveTvTab.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                } ?: LiveTvTab.GUIDE
                AppRoute.LiveTvGuide(initialTab = tab)
            }

            "recordings", "dvr" -> AppRoute.LiveTvRecordings(
                folderId = segments.firstOrNull() ?: uri.getQueryParameter("folderId")?.takeIf { it.isNotBlank() },
            )

            "search" -> AppRoute.Search(
                initialQuery = (uri.getQueryParameter(EXTRA_QUERY) ?: uri.getQueryParameter("q"))
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() },
                voiceAutoStart = uri.getQueryParameter("voice").toBooleanFlexible(),
            )

            "discover" -> {
                val tab = uri.getQueryParameter("tab")?.let { raw ->
                    SeerrDiscoverTab.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                } ?: SeerrDiscoverTab.DISCOVER
                AppRoute.Discover(initialTab = tab)
            }

            "seerr" -> {
                val mediaTypeSeg = segments.getOrNull(0)
                val tmdbId = segments.getOrNull(1)?.toIntOrNull()
                    ?: uri.getQueryParameter("tmdbId")?.toIntOrNull()
                    ?: return null
                val mediaType = when (mediaTypeSeg?.lowercase()) {
                    "tv", "series", "show" -> SeerrMediaType.TV
                    else -> SeerrMediaType.MOVIE
                }
                AppRoute.SeerrDetail(tmdbId = tmdbId, mediaType = mediaType)
            }

            "favorites" -> AppRoute.Favorites

            "settings" -> {
                val sectionRaw = segments.firstOrNull() ?: uri.getQueryParameter("section")
                val section = sectionRaw?.let { raw ->
                    SettingsSection.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                }
                AppRoute.Settings(section = section)
            }

            "diagnostics", "debug" -> AppRoute.Diagnostics

            "screensaver" -> AppRoute.AmbientScreensaver

            else -> return null
        }

        return ParsedDeepLink(route = route, serverId = serverId, userId = userId)
    }

    // --- Canonical Deep-Link URI Builders (for Android TV Watch Next, Preview Channels, Shortcuts) ---

    fun buildHomeUri(): Uri = Uri.Builder()
        .scheme(SCHEME_SOLSTICE)
        .authority("home")
        .build()

    fun buildItemPlayUri(
        itemId: String,
        positionMs: Long? = null,
        serverId: String? = null,
        userId: String? = null,
    ): Uri = Uri.Builder()
        .scheme(SCHEME_SOLSTICE)
        .authority("play")
        .appendPath(itemId)
        .apply {
            if (positionMs != null && positionMs > 0L) {
                appendQueryParameter("positionMs", positionMs.toString())
            }
            if (!serverId.isNullOrBlank()) appendQueryParameter(EXTRA_SERVER_ID, serverId)
            if (!userId.isNullOrBlank()) appendQueryParameter(EXTRA_USER_ID, userId)
        }
        .build()

    fun buildItemDetailUri(
        itemId: String,
        mediaType: MediaType = MediaType.MOVIE,
        serverId: String? = null,
        userId: String? = null,
    ): Uri = Uri.Builder()
        .scheme(SCHEME_SOLSTICE)
        .authority("item")
        .appendPath(itemId)
        .appendQueryParameter("type", mediaType.name)
        .apply {
            if (!serverId.isNullOrBlank()) appendQueryParameter(EXTRA_SERVER_ID, serverId)
            if (!userId.isNullOrBlank()) appendQueryParameter(EXTRA_USER_ID, userId)
        }
        .build()

    fun buildSearchUri(query: String? = null, voice: Boolean = false): Uri = Uri.Builder()
        .scheme(SCHEME_SOLSTICE)
        .authority("search")
        .apply {
            if (!query.isNullOrBlank()) appendQueryParameter(EXTRA_QUERY, query)
            if (voice) appendQueryParameter("voice", "true")
        }
        .build()

    private fun parseMediaType(raw: String?, fallback: MediaType): MediaType {
        if (raw.isNullOrBlank()) return fallback
        return MediaType.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
    }

    private fun String?.toBooleanFlexible(): Boolean =
        this.equals("true", ignoreCase = true) || this == "1"
}
