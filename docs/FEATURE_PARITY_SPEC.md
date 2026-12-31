# Wholphin Feature Parity & Technical Reference Specification

> **Source Reference**: [`damontecres/Wholphin`](https://github.com/damontecres/Wholphin) — inspected at HEAD commit `993188d` (*"Set max audio channels on the video transcoding profile (#2306)"*), 444 files under `app/src/main` plus `:wholphin-mpv-stub`.
> **Target Product**: Brand-new original Jellyfin client supporting **BOTH Android TV and Android Phone** with **100% Wholphin feature parity** and an original UI/UX inspired by `afterlight.stream`.
> **Scope**: Zero-omission functional specification, complete settings catalog, exact dependency/architecture inventory, Jellyfin/Seerr API edge-case handbook, and incremental delivery roadmap.

---

## Executive Summary

Wholphin is a deeply engineered, pure Kotlin + Jetpack Compose Android TV client for Jellyfin featuring **14 active functional domains** spanning video, Live TV/DVR, full-featured music playback (with synced lyrics and real-time audio visualizer), photo/home-video slideshows (with OpenGL/color filters), Seerr/Jellyseerr media discovery & requests, an extensible Home Page row editor, dual playback backends (**Media3/ExoPlayer** with FFmpeg/AV1/libass/HDR bitstream filters + **libmpv** + **External Players**), Android TV Watch Next & Preview Channels, ambient screensaver (`DreamService` + in-app), and server-side diagnostic log/crash reporting.

**Architectural Takeaway for Dual TV + Phone Delivery**:
~85% of Wholphin's codebase (Jellyfin SDK integration, Room schema, Proto DataStore, Seerr OpenAPI client, Media3/ExoPlayer + MPV + libass playback pipeline, `StreamChoiceService`, `DeviceProfileService`, `HomeDataService`, `BackdropService`, `MusicService`, `LiveTvService`, `SuggestionsWorker`) is **completely form-factor agnostic** and works cleanly on both Android TV and Android Phone. Only the presentation shell (`androidx.tv:tv-material` vs `androidx.compose.material3` touch/adaptive layouts), Android TV launcher sync (`androidx.tvprovider`), and hardware-specific toggles (HDMI resolution switching, D-pad key bindings vs touch gestures/PiP) require form-factor specialization.

---

## 1. Complete Feature Inventory Matrix

### Legend
- **TV**: Behavior on Android TV / Google TV (D-pad, 10-foot landscape).
- **Phone**: Required parity + touch-ergonomic adaptation on Android Phone (portrait & landscape).

---

### Domain 1: Authentication, Multi-Server, Multi-User, PIN Lock & Quick Connect

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Multi-Server Storage** | Persists unlimited servers in Room (`JellyfinServer`: UUID, name, URL, version). Live connection status probe (6s timeout) per server on switcher screen (`SwitchServerViewModel`). | Identical core. Phone uses swipe/overflow actions for Edit/Delete server; TV uses D-pad long-press/context menu. |
| **Server Version Gating** | Evaluates `ServerVersion` against minimum supported & deprecation thresholds (`SUPPORTED`, `NOT_SUPPORTED`, `NOT_SUPPORTED_IN_FUTURE`, `UNKNOWN`). Displays warnings in switcher & settings. | Identical on TV & Phone. |
| **LAN Auto-Discovery** | UDP/local network discovery via `jellyfin.discovery.discoverLocalServers()`. Prompts for Android 16+ `ACCESS_LOCAL_NETWORK` permission when needed. | Identical on TV & Phone. |
| **Smart URL Resolution** | Uses `jellyfin.discovery.getRecommendedServers(inputUrl)` to normalize HTTP/HTTPS, ports (`8096`/`8920`), and subpaths, scoring candidates by connectivity & version. | Identical on TV & Phone. |
| **Multi-User Switcher** | Merges locally cached users (`JellyfinUser`) with `userApi.getPublicUsers()` on the active server (`SwitchUserViewModel`). Displays server avatars (`getUserImageUrl`), lock badges, and "Switch Server" / "Add User" actions. | Identical core. Phone renders responsive user grid/list; TV renders horizontal focusable avatar row. |
| **Username & Password Login** | Authenticates via `userApi.authenticateUserByName`, stores encrypted `accessToken` in Room (`EncryptedString`), refreshes `UserDto`, initializes `ApiClient`. | Identical on TV & Phone (Phone supports Android Autofill / Password Manager). |
| **Quick Connect Login** | Checks `quickConnectApi.getQuickConnectEnabled()`, initiates via `initiateQuickConnect()` -> displays 6-digit code, polls `getQuickConnectState(secret)` every **5 seconds**, then calls `userApi.authenticateWithQuickConnect(secret)`. | Identical on TV & Phone (especially useful on TV; still keep on Phone for parity). |
| **Quick Connect Authorization** | Authenticated user can authorize *other* devices from Settings -> Advanced -> Quick Connect (`quickConnectApi.authorizeQuickConnect(code, userId)`). | Identical on TV & Phone (great feature on Phone for signing in TVs!). |
| **Auto Sign-In** | Global toggle (`signInAutomatically`, default `true`). Restores last active server/user unless protected by PIN or `requireLogin`. | Identical on TV & Phone. |
| **Profile Protection (PIN / Require Login)** | Per-user options (`SetPinFlow`, `ServerRepository.updateUserAuth`): (1) **None**, (2) **Local PIN** (stored in Room; activates `WindowManager.LayoutParams.FLAG_SECURE` to prevent screenshots/recents thumbnails when active), (3) **Require Server Login** (`requireLogin = true`, forces password/QC re-auth on switch). | Identical on TV & Phone. On Phone, optional biometric unlock can complement (not replace) PIN. |
| **Per-User UI Locale** | Overrides app language per user via `LocaleChoiceDialog` (`AppCompatDelegate.setApplicationLocales` + `AppLocalesMetadataHolderService`, `generateLocaleConfig = true`). | Identical on TV & Phone. |
| **Per-User Profile Overrides** | Local overrides (`JellyfinUserPreferences` via `UserProfilePreferencesPage`) for Preferred Audio Language (filterable ISO list / Any / Server Profile), Preferred Subtitle Language, and Subtitle Mode (`USE_USER_PROFILE`, `DEFAULT`, `SMART`, `ONLY_FORCED`, `ALWAYS`, `NONE`). | Identical on TV & Phone. |
| **Remove User / Server** | Delete saved credentials/user locally or remove entire server (cascades user/playback records in Room). | Identical on TV & Phone. |

---

### Domain 2: Navigation Shell, App Chrome, Themes, Dynamic Backdrops & Card Customization

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Primary Navigation Shell** | Collapsible left-rail **Navigation Drawer** (`NavDrawerService`): Top Profile/Switch User chip, Built-ins (**Home**, **Search**, **Favorites**, **Discover** [if Seerr active & flavor enabled], **Now Playing** [visible while music active and for up to **2 hours** after pause]), all user Jellyfin libraries, DVR Recording folders, and bottom **Settings**. | **TV**: Focus-expandable left rail (keeping `afterlight.stream` clean chrome). **Phone**: Adaptive Bottom Navigation Bar (compact) / Navigation Rail (tablet/landscape) + Library/Profile drawer sheet. |
| **Nav Drawer Pinning & Reordering** | Users choose which libraries are **Pinned** vs tucked under **More**, and reorder pinned items (`NavDrawerPinnedItem` in Room). | Identical underlying Room model. Phone supports drag-to-reorder in addition to Up/Down controls. |
| **Switch on Focus (Optional)** | Preference `navDrawerSwitchOnFocus` (proto present; temporarily hidden in Wholphin UI due to upstream TV focus issue #127). | TV-only optional behavior; N/A on touch Phone. |
| **8 App Color Themes** | `PURPLE` (default), `BLUE`, `GREEN`, `ORANGE`, `BOLD_BLUE`, `OLED_BLACK`, `RED`, `BROWN`. | Preserve all 8 selectable color accents/themes alongside our `afterlight.stream`-inspired dark cinema visual tokens (with OLED Black support). |
| **Dynamic Backdrop Engine** | `BackdropService`: 3 modes — `BACKDROP_DYNAMIC_COLOR` (downloads artwork, extracts 3 Palette swatches using cool/warm heuristic with **50-entry LRU cache**, renders smooth ambient radial/gradient glow), `BACKDROP_IMAGE_ONLY`, `BACKDROP_NONE`. Debounced **500ms** on focus change. | **TV**: Full-bleed ambient backdrop + dynamic color wash. **Phone**: Top hero backdrop bleed + dynamic accent tinting on detail & home headers. |
| **Header Clock** | `showClock` (default `true`) displays localized current time in top-right chrome. | **TV**: Shown in top chrome. **Phone**: Optional (hidden by default when system status bar is visible, toggleable in full-screen/landscape). |
| **Prefer Logos** | `showLogos` (default `true`): displays item Logo artwork (`ImageType.LOGO`) instead of plain text title on details/hero/screensaver; falls back to text title if absent. | Identical on TV & Phone. |
| **Metadata Rating Display Toggles** | Multi-select `displayToggles`: `OFFICIAL_RATING` (PG-13/TV-MA), `CRITIC_RATING` (Rotten Tomatoes tomato/splat icon + %), `COMMUNITY_RATING` (star + score). All 3 enabled by default. | Identical on TV & Phone. |
| **Granular Card Customization** | `CardInterfacePreferences`: Per-entity-type toggles (`MOVIE`, `EPISODE`, `TV_SEASON`, `TV_SHOW`, `COLLECTION`, `PLAYLIST`, `OTHER`) for **Watched Checkmark** and **Watched Progress Bar**; plus global toggles for **Favorite Heart**, **Unwatched Episode Count Badge**, **Multi-Version Badge**, **Episode Number Text**, and **Season Number Text**. | Identical settings applied consistently to all media cards on both TV & Phone. |

---

### Domain 3: Home Screen, Hubs, Personalization & Full Home Page Editor

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **15 Configurable Home Row Types** | `HomeRowConfig` sealed hierarchy: (1) `ContinueWatching`, (2) `NextUp`, (3) `ContinueWatchingCombined` (interleaves resume + next-up chronologically using `DatePlayedService`), (4) `RecentlyAdded` (per library), (5) `RecentlyReleased` (per library), (6) `Genres` (in library, with dynamic item artwork), (7) `Studios` (in library), (8) `Favorite` (by `BaseItemKind`), (9) `Recordings` (active DVR), (10) `TvPrograms` (Live TV on-now), (11) `TvChannels`, (12) `Suggestions` (background-computed personalized feed), (13) `ByParent` (pinned Collection/Playlist/Folder with sort/filter/custom title), (14) `GetItems` (custom Jellyfin query builder), (15) `CustomEndpoint` (relative Jellyfin plugin path returning `BaseItemDtoQueryResult` — enables Home Sections server plugins!). | Identical `HomeDataService` & row engine on both TV & Phone. On Phone, rows scroll horizontally with snap/momentum and a cinematic hero featured item at top. |
| **Personalized Suggestions Engine** | `SuggestionsWorker` + `SuggestionService`: Periodically computes & caches a blended personalized row per library — **40%** genre-matched unwatched items derived from top-3 recently played items, **30%** fresh unwatched items, **30%** random unwatched items. | Identical background WorkManager worker on TV & Phone. |
| **5 Home Settings Sync Sources** | `HomeSettingsService` resolves layout from: `LOCAL` (per-user JSON), `SERVER_PROFILE` (Jellyfin `DisplayPreferences` `customPrefs["home_settings"]`), `PLUGIN` (Wholphin companion plugin `/wholphin/homesettings`), `WEB_CONFIG` (imports Jellyfin Web `usersettings` client=`emby` `homesection0..9`), or `DEFAULT`. | Identical on TV & Phone — changes saved to `SERVER_PROFILE` automatically sync between the user's TV and Phone! |
| **Full Visual Home Page Editor** | `HomeSettingsPage`: Choose built-in **Presets** (`HomeRowPresets`), Add any of the 15 row types, Remove rows, Reorder Up/Down, **Search & Pin** any Collection/Playlist/Folder (`SearchForDialog`), configure per-row `HomeRowViewOptions` (`heightDp`, `spacing`, `contentScale`, `aspectRatio`, `imageType` [Primary/Thumb], `showTitles`, `useSeries`, plus separate episode `scale`/`aspectRatio`/`imageType`), and toggle Global Home Settings. | **TV**: Focus-driven editor with live preview. **Phone**: Touch list with drag-handles + bottom-sheet per-row options. |
| **Continue Watching & Next Up Controls** | `maxItemsPerRow` (5–50, def 25), `maxDaysNextUp` (7/14/30/60/90/180/365/No limit, def No limit `-1`), `enableRewatchingNextUp` (def `false`), `clickToPlay` (Continue Watching click -> open Details [default] vs Play Immediately). | Identical on TV & Phone. |
| **Remove from Next Up + Manager** | Context menu action hides a series from Next Up (`DisplayPreferences["removeNextUp"]` JSON map of seriesId -> timestamp). `RemovedNextUpContent` lets users view & restore hidden shows; `LatestNextUpWorker` prunes entries when new episodes are watched/added. | Identical on TV & Phone. |

---

### Domain 4: Library Browsing, Tabs, Filtering, Sorting, Collections, Playlists, Genres, Studios, Favorites & People

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Library-Specific Tabbed Views** | Remembered per user & library in Room (`RememberedTab` when `rememberSelectedTab = true`):<br>• **Movies**: *Recommended* (Continue Watching, Recently Released, Recently Added, Top Unwatched, Suggestions), *Library*, *Collections*, *Genres*.<br>• **TV Shows**: *Recommended* (Continue Watching, Next Up, Recently Released, Recently Added, Top Unwatched, Suggestions), *Library*, *Genres*, *Studios*.<br>• **Music**: *Recommended*, *Albums*, *Artists* (supports `ARTIST` vs `ALBUM_ARTIST` toggle), *Genres*, *Songs* + Play All / Shuffle All.<br>• **Live TV**: *TV Guide (EPG)*, *DVR Schedule*, + dynamic tab per Recording Folder.<br>• **Photos / Home Videos**: Direct folder/media grid opening `SlideshowPage` or video player.<br>• **Collections / Playlists / Generic Folders**: Direct browsable grid/list. | **TV**: Top tab bar with D-pad navigation. **Phone**: Scrollable TabRow / segmented tabs with horizontal swipe between tabs. |
| **Per-Library View Options** | Persisted per `(user, library)` in Room (`LibraryDisplayInfo`): Layout (`GRID`, `LIST`, `DENSE_LIST`), Columns (`1–12`), Spacing (`0–32`), Aspect Ratio (`Poster 2:3`, `Wide 16:9`, `4:3`, `Square 1:1`), Image Type (`Primary`, `Thumb`), Content Scale (`Fit`, `Crop`, `Fill`, etc.), Show Details Header, Show Backdrop, Show Titles, Artist Source (`Artist` vs `Album Artist`), Reset to Defaults. | Identical Room model; responsive column defaults per form factor (e.g. Phone defaults 2–3 cols portrait, TV 5–7 cols). |
| **9-Facet Library Filtering** | `ItemFilterBy` + `GetItemsFilter` (cached via `FilterOptionCache`): (1) Played/Unplayed, (2) Favorite, (3) Genres (multi-select), (4) Studios (multi-select), (5) Min Community Rating, (6) Official Rating / Content Certification (multi-select), (7) Video Type (`4K`, `HD`, `SD`, `3D`, `Blu-Ray`, `DVD`), (8) Release Year (multi-select), (9) Decade (multi-select). Clear All Filters action. | **TV**: Side drawer/dialog filter picker. **Phone**: Modal Bottom Sheet with filter chips + active count badge. |
| **16 Context-Aware Sort Options** | `SortAndDirection` (ascending/descending toggle) tailored per media type (Movie, Series, Episode, Video, Playlist, BoxSet, Album, Artist, Song): Sort Name, Premiere Date, Date Added, Date Played, Community Rating, Critic Rating, Runtime, Official Rating, Play Count, Random, Track/Index Number, Album Artist, etc. | Identical on TV & Phone. |
| **A–Z Quick Jump Bar** | Alphabet strip jumping directly to items starting with letter `X` via fast count query (`nameLessThan = letter`, `limit = 0`, `enableTotalRecordCount = true`). Properly reverses index math when sort direction is Descending. | **TV**: Vertical/horizontal focusable letter strip. **Phone**: Touch-draggable fast-scroller alphabet rail along right edge. |
| **Random Item Picker** | `RandomButtonUtils` toolbar action opens a random item matching current library + active filters. | Identical on TV & Phone. |
| **Favorites Hub** | `FavoritesViewModel`: Auto-hides empty tabs across **15 `BaseItemKind` categories** (Movies, Shows, Episodes, Collections, Playlists, People, Music Albums, Artists, Songs, Videos, Photos, Channels, etc.). Each tab keeps independent sort/filter/viewOptions. | Identical on TV & Phone. |
| **Collections (BoxSets)** | `CollectionViewModel`: Displays collection overview, artwork, total item count, theme song playback, and `CollectionViewOptions.separateTypes` toggle (mixed grid vs grouped rows by `BaseItemKind`). | Identical on TV & Phone. |
| **Playlists Management** | `PlaylistDetails` + `PlaylistCreator`: Create new server playlists, Add/Remove items from any context menu, Reorder items Up/Down via `playlistApi.moveItem`, Play / Shuffle playlist, handles Audio/Video/Mixed playlists with `ConfirmMediaTypeDialog` when media type is ambiguous. | Identical on TV & Phone (Phone supports drag handle reorder). |
| **Genres & Studios Browsing** | Dedicated Genre & Studio cards with dynamic library artwork opening filtered library grids. | Identical on TV & Phone. |
| **Person Page** | `PersonPage`: Portrait, Born / Died dates with auto-calculated age, Birthplace, expandable Biography dialog, Favorite toggle, separate rows with item counts for **Movies**, **TV Shows**, **Episodes**, plus **Seerr Discover Filmography** row & full credits grid when Seerr is connected. | Identical on TV & Phone. |

---

### Domain 5: Item Details, Metadata, Extras, Trailers, Theme Songs, Media Management & Context Menus

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Movie Details** | Logo (or title), QuickDetails bar (year, runtime, computed "Ends at" wall-clock time, Official/Critic/Community ratings, codec/HDR/audio/resolution stream badges), expandable Overview dialog (includes physical file path for Admin users), **Play / Resume / Restart**, **Multi-Version Picker**, pre-playback **Audio & Subtitle Track Pickers** (showing *why* track was selected: Item/Season/Series/Profile + Clear Track Choices), Watched & Favorite toggles, **Trailers**, **Chapters** row (click to jump directly to chapter timestamp), **Cast & Crew** row (with favorite heart), **Extras** (`ExtrasService`), **Member Collections** (`getItemCollections`), **Similar Items** (Jellyfin), **Similar Discover Items** (Seerr), Theme Song auto-play, Delete action. | **TV**: Cinematic full-screen backdrop + horizontal action bar + below-the-fold rows. **Phone**: Scrollable hero poster/backdrop header, sticky/compact action bar, full touch rows. |
| **TV Series Two-Tier Details** | `SeriesPageType.DETAILS` (Series landing: Play Next Up, Shuffle Series, Seasons row, Trailers, Cast, Extras, Collections, Similar, Seerr Similar & Seerr Request status) **AND** `SeriesPageType.OVERVIEW` (Season tab strip + Episode list with instant O(1) index jump `findIndexByNumberOrIdFast`, per-episode cast cached via Guava Cache, per-episode version/audio/subtitle pickers, Season Extras, Mark Season/Series Watched, Shuffle Season). | Identical dual-view or unified expandable Season/Episode experience on Phone preserving all actions (Shuffle, per-episode track pickers, Season Extras, Mark Season Watched). |
| **Episode Details** | Resume/Play/Restart, Go to Series, Version/Audio/Subtitle pickers, Watched/Favorite toggles, Chapters, Cast, Theme Song, Delete. | Identical on TV & Phone. |
| **Extras / Special Features** | `ExtrasService` fetches `userLibraryApi.getSpecialFeatures`, groups by `ExtraType` (Behind the Scenes, Deleted Scenes, Interviews, Featurettes, Scenes, Samples, Theme Videos, Trailers) into single-item cards or expandable group cards. | Identical on TV & Phone. |
| **Local & Remote Trailers** | `TrailerService`: Combines `userLibraryApi.getLocalTrailers` (played in-app) + remote `remoteTrailers` sorted `Official -> Trailer -> Teaser` (launched via `vnd.youtube://` intent, respecting user-configured `trailerApp` component for SmartTube/YouTube/NewPipe compatibility on Android 12+). | Identical on TV & Phone. |
| **Theme Songs** | `ThemeSongPlayer`: Dedicated lightweight ExoPlayer fetching `libraryApi.getThemeSongs` on Movie, Series, Episode, and Collection detail screens; 5 volume levels (`DISABLED`, `LOWEST`, `LOW`, `MEDIUM` [default], `HIGH`, `HIGHEST`); automatically pauses/duck-stops when video or music plays. | Identical on TV & Phone (respects Phone silent/media volume & AudioFocus). |
| **Media Management (Delete)** | Gated by BOTH `enableMediaManagement` preference (default `false`) AND Jellyfin server `item.canDelete == true`. Shows confirmation dialog before calling `libraryApi.deleteItem`. | Identical on TV & Phone. |
| **Comprehensive Context Menus** | `ContextMenu` (`ForBaseItem`, `ForPerson`, `ForMusic`, `ForQueue`): Go To, Play / Resume / Restart, Shuffle, **Play With** (ExoPlayer / MPV / External Player / Force Transcoding), Choose Version / Audio / Subtitle, Clear Track Choices, Add to / Remove from Playlist, Add to Music Queue / Play Next / Instant Mix, Remove from Continue Watching, Remove from Next Up, Mark Watched / Unwatched, Favorite / Unfavorite, Go to Album / Artist / Series, **Media Info Dialog** (detailed stream/codec/bitrate/file breakdown), **Send Media Info Log to Server**, Delete. | **TV**: Long-press OK or Menu button opens modal side/center menu. **Phone**: Long-press card or `⋮` overflow icon opens Material 3 Modal Bottom Sheet with all identical actions. |

---

### Domain 6: Playback Engine (Core Video & Audio Pipeline)

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **4 Player Backends** | `EXO_PLAYER` (default), `MPV` (libmpv wrapped in `SimpleBasePlayer` via `MpvPlayer`), `PREFER_MPV` (automatically picks ExoPlayer for HDR or 4K software-decoded content, MPV otherwise), `EXTERNAL_PLAYER` (`PlayExternalPage`). Per-item override available via Context Menu -> *Play With*. | Identical on TV & Phone! (`libmpv` native `.so` works on both `arm64-v8a` & `armeabi-v7a` Android TV & Phone). |
| **ExoPlayer Pipeline & Native Decoders** | Media3 `1.11.1` + OkHttp DataSource + HLS & DASH + optional prebuilt extensions: **FFmpeg audio/video decoder** (`MES_FALLBACK` [default], `MES_PREFERRED`, `MES_DISABLED`), **AV1 software decoder** (`Libdav1dVideoRenderer`, toggleable via `decodeAv1`), **libass SSA/ASS renderer** (`ass-media` `AssHandler` with OpenGL overlay on API 29+ / Canvas on <=28 + `withAssMkvSupport`). | Identical on TV & Phone. |
| **ASS/SSA & PGS Subtitle Modes** | `AssPlaybackMode`: `ASS_LIBASS` (direct play via libass, default), `ASS_EXO_PLAYER` (Media3 built-in), `ASS_TRANSCODE` (server burn-in). Separate `directPlayPgs` toggle (default `true`). | Identical on TV & Phone. |
| **HDR / Dolby Vision Overrides & Bitstream Filters** | Per-format `HdrOverrideMode` (`AUTO`, `ENABLE`, `DISABLE`) for: **HDR10**, **HDR10+**, **Dolby Vision Profile 5**, **Dolby Vision Profile 7**, **Dolby Vision Profile 8**. Custom `WholphinRenderersFactory` + `BitstreamFilteringCodecAdapterFactory` supporting experimental **Convert Dolby Vision Profile 7 -> Profile 8.1** on-the-fly (`DolbyVisionProfile7ExtractorsFactory` + `DolbyVisionProfile7Filter`), **Prefer Dolby Vision over HDR10+** (`Hdr10PlusMaskingFilter`), and **Direct Play Invalid Dolby Vision**. | Identical on TV & Phone (many modern Android phones have HDR10+/DV OLED panels and benefit directly). |
| **Direct Play / Direct Stream / Transcode & Bitrate Control** | Dynamic `DeviceProfile` (`DeviceProfileService` + `DeviceProfileUtils`): Max Bitrate (`500 kbps` – `200 Mbps`, default `100 Mbps`, changeable live during playback!), Max Resolution (`No Limit`, `8K`, `4K`, `1080p`, `720p`, `576p`, `480p`, `360p`), `ac3Supported`, `downmixStereo`, AVC Level override (Auto / 4.0–6.2), HEVC Level override (Auto / 4.0–6.2), `KnownDefects` device workarounds, experimental `preferAc3Surround` / `videoTunnelingEnabled` / `disableAudioOffload`. Automatic fallback **Direct Play -> Direct Stream -> Transcode** on `PlaybackException` or unsupported track switch. | Identical core. On Phone, consider exposing a quick "Cellular/Low Bitrate" preset alongside the full bitrate list. |
| **3-Tier Smart Track Selection (`StreamChoiceService`)** | Auto-selects highest-resolution MediaSource unless saved per item. Resolves Audio & Subtitle tracks in 3 tiers: (1) Saved Item override (`ItemPlayback` in Room), (2) Saved Season/Series fuzzy weighted matcher (`SeriesTrackChoice` scoring language, forced, signs/songs, default, SDH, external, relative index, title, audio channels), (3) User Profile / App Override (`preferredAudioLanguage`, `preferredSubtitleLanguage`, `subtitleMode` incl. `ONLY_FORCED`). Seamless live switching during Direct Play without reload. | Identical on TV & Phone. |
| **Subtitle Styling + Separate HDR Subtitle Style** | Full plain-text styling applied identically to **ExoPlayer** (`SubtitleView` + `Media3SubtitleOverride` outline-width fix) **AND MPV** (`applyToMpv`): Font Size (`8–70`, def `24`), Font Color (10 colors), Bold, Italic, Font Opacity (`10–100%`), Edge Style (`None`/`Outline`/`Shadow`), Edge Color, Edge Thickness (`0.5–16.0dp`), Background Style (`None`/`Wrap`/`Boxed`), Background Color, Background Opacity (`10–100%`), Bottom Margin (`0–100%`), Image Subtitle Opacity (`10–100%`), Reset. Optional **Separate HDR Subtitle Style** (`useSeparateHdr`, shown when `display.isHdr` on API 26+) so subtitles aren't blinding on HDR displays. | Identical on TV & Phone (live preview on both!). |
| **Live Subtitle Offset / Delay** | In-player `SubtitleDelay` overlay (`-1s`, `-250ms`, `-50ms`, `Reset`, `+50ms`, `+250ms`, `+1s`), debounced **1.5s** and persisted per `(user, item, subtitleIndex)` in Room (`ItemTrackModification`). Works on both ExoPlayer & MPV. | Identical on TV & Phone. |
| **In-App Subtitle Search & Download** | `DownloadSubtitlesDialog` + `SubtitleSearchUtils`: Searches Jellyfin subtitle plugins (e.g., OpenSubtitles) by language, sorts results by **Hash Match -> Community Rating -> Download Count**, downloads to server, polls `getItem` up to 4×1.5s until stream appears, compensates for shifted `audioIndex` if server inserts subtitle before audio, and activates immediately. | Identical on TV & Phone. |
| **Trickplay Scrubbing & Seek Acceleration** | `TrickplayPreview` + `SeekPreviewImage`: Prefetches server trickplay sprite sheets and slices exact tile for hover/scrub position. TV supports 3 `DpadSeekMode`s (`SEEKBAR_MINIMAL`, `SEEKBAR_TRICKPLAY`, `SEEKBAR_NONE`) + hold-to-seek **Seek Acceleration** (`1x–10x` dynamically scaled by media duration). | **TV**: D-pad left/right + hold acceleration + Trickplay preview card. **Phone**: Touch drag scrub bar showing floating Trickplay thumbnail + double-tap left/right to skip back/forward. |
| **Chapters, Multi-Part Videos, Cinema Mode & Queue** | `ChapterRowOverlay` (thumbnail + timestamp jump), Multi-part video auto-queueing (`videoApi.getAdditionalPart`), **Cinema Mode** pre-roll intros (`libraryApi.getIntros` when `positionMs == 0` and `cinemaMode = true`), `QueueRowOverlay` (reorder/jump playlist/episode queue). | Identical on TV & Phone. |
| **MediaSegments Skip (Intro/Outro/Recap/Commercial/Preview)** | Queries `mediaSegmentApi.getItemSegments`, polls every **500ms**. Individual `IGNORE` / `AUTO_SKIP` / `ASK_TO_SKIP` policies for **Intro** (def Ask), **Outro** (def Ask), **Commercial** (def Ask), **Preview** (def Ignore), **Recap** (def Ignore). | Identical on TV & Phone (floating skip pill button). |
| **Next Up Auto-Play & Pass-Out Protection** | `ShowNextUpWhen`: `END_OF_PLAYBACK` (default), `DURING_CREDITS` (triggered on Outro MediaSegment), or `NEXT_UP_NEVER`. `autoPlayNext` (def `true`), `autoPlayNextDelaySeconds` (`0–60s`, def `15s`), **Pass-Out Protection** (`0–3h`, def `2h` since last user interaction suppresses auto-play). | Identical on TV & Phone. |
| **Playback Controls, Speed, Scale & Skip** | Playback Speed (`0.25x`, `0.5x`, `0.75x`, `1.0x`, `1.25x`, `1.5x`, `1.75x`, `2.0x`), Video Content Scale (`FIT`, `NONE`, `CROP`, `FILL`, `FILL_WIDTH`, `FILL_HEIGHT`), Skip Forward (`5s–5m`, def `30s`), Skip Back (`5s–5m`, def `10s`), Skip Back on Resume (`0–10s`, def `0s`), One-Click Pause (`oneClickPause`), Controller Timeout (`0.5–15s`, def `5s`), Seek Bar Steps (`4–64`, def `16`). | **TV**: Full D-pad key handler (`PlaybackKeyHandler`). **Phone**: Add pinch-to-zoom (Fit/Crop), left/right vertical swipe for brightness/volume, screen rotation/orientation lock toggle, and **Picture-in-Picture (PiP)**! |
| **Refresh Rate & Resolution Switching** | `RefreshRateService`: Matches video FPS to display modes (exact integer multiples + 2.5x for 24->60Hz), detects Android 12+ seamless switching (`alternativeRefreshRates`), applies **2s settle delay** on non-seamless HDMI switches, optional resolution switching (auto-enables refresh rate switching), restores `preferredDisplayModeId = 0` on playback exit. | **TV**: Full refresh rate + resolution switching. **Phone**: Refresh rate matching works on 90/120Hz phones; hide/guard `resolutionSwitching` on phones where display resolution is fixed. |
| **Video Color & Rotation Filters (`GlEffect`)** | `VideoFilter` + `PlaybackEffectDao`: Live Media3 `GlEffect` pipeline for Rotation (0°/90°/180°/270°), Brightness, Contrast, Saturation, Hue, RGB channel scales, Gaussian Blur — persisted per item/parent in Room. | Identical on TV & Phone. |
| **Stats for Nerds (`PlaybackDebugOverlay`)** | Displays Backend, PlayMethod, HW/SW Video & Audio Decoder names, active Display Mode (WxH @ Hz), Live & Estimated Bitrate, Dropped Frames, App Heap Memory, Server `TranscodingInfo` (transcode reasons, HW accel type, container, bitrate, video/audio direct flags), and Media3 `TrackSupport` details. | Identical on TV & Phone (compact semi-transparent overlay). |
| **External Player Integration** | `PlayExternalPage`: Dynamically discovers installed `video/*` players via `PackageManager` (`PreferencesViewModel.getExternalPlayers`). Launches with comprehensive intent extras for **VLC**, **MX Player**, **mpv-android**, and **Vimu** (title, start position, external subtitle URIs, headers), parses returned stop position (`position`, `extra_position`, `end_by`), and reports PlaybackStart / PlaybackStopped to Jellyfin! | Identical on TV & Phone. |
| **MediaSession & WebSocket Remote Control** | Exposes `MediaSession` with `TrustAllControllersCallback` (required on Media3 1.11+ for Google Home/Cast controls). Handles Jellyfin WebSocket `PlaystateMessage` (`STOP`, `PAUSE`, `UNPAUSE`, `NEXT_TRACK`, `PREVIOUS_TRACK`, `SEEK`, `REWIND`, `FAST_FORWARD`, `PLAY_PAUSE`) + `TrackActivityPlaybackListener` reporting every **5s** and on state transitions. | Identical on TV & Phone (Phone also gets lock-screen / notification media controls via `MediaSessionService`). |

---

### Domain 7: Live TV, EPG, Channels & DVR Recordings

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **48-Hour EPG Grid** | `LiveTvViewModel` + `LiveTvService` using `programguide` grid: Fast initial load of first **10 channels**, followed by **100-channel rolling windowed lazy loading** as user scrolls. Automatic gap-filling (`"No data"` placeholder slots) to keep grid aligned. | **TV**: 2D D-pad EPG grid. **Phone**: Verify touch scroll performance of `programguide` or render a touch-optimized synchronized horizontal/vertical EPG timeline with current-time indicator line. |
| **Channel Sorting, Favorites & Color Coding** | 4 Live TV Guide Options (`LiveTvPreferences`): `showHeader` (details pane above guide, def `true`), `favoriteChannelsAtBeginning` (def `true`), `sortByRecentlyWatched` (def `false`), `colorCodePrograms` (def `true` — distinct colors for **Kids**, **News**, **Movie**, **Sports**). Toggle favorite channel directly from guide. | Identical on TV & Phone. |
| **Program Details & Live Playback** | Clicking any program opens Program Dialog (title, episode, time slot, description, channel logo, badges) with **Watch Live** (tunes channel via `PlaybackViewModel`, supports HLS/Direct Play + live stream lifecycle). | Identical on TV & Phone. |
| **DVR Recording & Series Timers** | Create single-episode recording (`liveTvApi.getDefaultTimer` -> `createTimer`), Create recurring Series Timer (`createSeriesTimer`), Cancel existing Timer or Series Timer directly from EPG, Search, or DVR Schedule. | Identical on TV & Phone. |
| **DVR Schedule & Recording Folders** | Dedicated **DVR Schedule** tab showing Active Recordings + Scheduled Timers grouped by date, plus dynamic tabs for every server **Recording Folder** (also surfaced in Nav Drawer). | Identical on TV & Phone. |

---

### Domain 8: Music & Audio Playback

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Music Library Browsing** | Dedicated tabs: *Recommended* (`RecommendedMusic`), *Albums*, *Artists* (toggleable `ARTIST` vs `ALBUM_ARTIST`), *Genres*, *Songs*; Album Details, Artist Details, Song Details; Play All / Shuffle All. | Identical on TV & Phone. |
| **Dedicated Audio Playback Service** | `MusicService`: Independent ExoPlayer + `MediaSession` + WebSocket `PlaystateMessage` handler + `TrackMusicPlaybackListener` (reports progress to Jellyfin). Nav Drawer shows **Now Playing** entry while active and hides it **2 hours** after pausing. | **TV**: In-app `MusicService` + `NowPlayingOverlay`. **Phone**: Upgrade to Android Foreground `MediaSessionService` with persistent Media Notification, mini-player bar across screens, and background playback when screen is off! |
| **Queue & Instant Mix** | Play, Play All, Shuffle, **Play Next**, **Add to Queue**, Reorder Queue Up/Down, Remove from Queue, Repeat/Shuffle modes, **Instant Mix** (`instantMixApi.getInstantMixFromItem`, limit `200`). | Identical on TV & Phone (Phone supports drag-reorder in queue sheet). |
| **Synced Lyrics** | `LyricsContent`: Fetches via `lyricApi.getLyrics`, Kache-cached, **150ms** position polling, honors `metadata.offset`, highlights active line with auto-scroll, clicking any lyric line seeks playback to that timestamp. | Identical on TV & Phone. |
| **Real-Time Audio Visualizer** | Uses `android.media.audiofx.Visualizer` waveform capture (requests `RECORD_AUDIO` runtime permission), renders **96 animated bars** synced to audio output. | Identical on TV & Phone. |
| **Now Playing Visual Customization** | Rotating Song + Artist Backdrops (rotates every **2 minutes**) with Palette tinting. 4 toggles in `MusicPreferences`: Show Album Cover (def `true`), Show Visualizer (def `false`), Show Backdrop (def `true`), Show Lyrics (def `true`). | Identical on TV & Phone. |

---

### Domain 9: Photos & Home Videos Slideshow

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Full-Resolution Photo & Album Viewer** | `SlideshowViewModel` + `CollectionFolderPhotoAlbum`: Loads original high-res photo via `getDownloadUrl`, prefetches previous/next images via Coil for instant switching, keeps screen awake during slideshow. | **TV**: D-pad left/right + Play/Pause slideshow. **Phone**: Horizontal `HorizontalPager` swipe + pinch-to-zoom on photos + tap to toggle overlay. |
| **Inline Home Videos in Slideshow** | Controlled by `slideshowPlayVideos` (def `false`): seamlessly plays home videos inline within photo album slideshows; configurable `slideshowDuration` (`1.0s–30.0s` step `0.25s`, def `5.0s`), looping playback. | Identical on TV & Phone. |
| **Real-Time Image & Video Filters** | Live sliders (`VideoFilter`: Brightness, Contrast, Saturation, RGB, Rotation) persisted per-photo and per-album in Room (`PlaybackEffectDao`). | Identical on TV & Phone. |

---

### Domain 10: Search & Voice Search

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Unified Multi-Type Search** | `SearchViewModel`: Searches **15 Jellyfin `BaseItemKind` types** dynamically filtered by the user's accessible libraries and Live TV permissions, PLUS **Seerr Discover** results when Seerr is configured. | Identical on TV & Phone. |
| **Grouped vs Combined Mode & Relevance** | Toggle between **Grouped-by-Type** rows and **Combined** flat results (`combinedSearchResults`, def `false`), ranked via client-side `SearchRelevance` scoring. Per-type exclusion filter & toggle for Seerr results. Live TV program results open Program Dialog directly for watching/recording. | Identical on TV & Phone. |
| **Voice Search** | `VoiceInputManager`: Uses Android `SpeechRecognizer` with live partial results, normalized RMS amplitude metering (for animated mic pulse), **8-second timeout** falling back to best partial transcript, audio focus management, zombie-recognizer cleanup, and `showVoiceSearchButton` toggle (def `true`). | Identical on TV & Phone (`RECORD_AUDIO` runtime permission). |

---

### Domain 11: Seerr / Jellyseerr Discover & Media Requests

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Multi-Method Seerr Auth** | `SeerrServerRepository` + OpenAPI-generated `SeerrApiClient` (`seerr-api.yml`): Supports `API_KEY`, `LOCAL` (email + password session cookie), `JELLYFIN` (Jellyfin credentials session cookie), **AND** automatic zero-config discovery from Wholphin Companion Server Plugin (`/wholphin/seerrsettings`). Credentials encrypted at rest in Room (`SeerrServer`, `SeerrUser`). | Identical on TV & Phone (respects flavor flag `DISCOVER_ENABLED`). |
| **5-Tab Discover Hub** | `DiscoverPage`: (1) **Discover** (Trending, Popular Movies, Movie Genres, Upcoming Movies, Popular TV, TV Genres, Upcoming TV), (2) **Requests** (grid of user/server requests with status badges), (3) **Search**, (4) **Movies** (filterable/sortable grid), (5) **TV** (filterable/sortable grid). | Identical on TV & Phone. |
| **Discover Filtering & Sorting** | `DiscoverFilter`: Sort by Popularity, Release Date, TMDB Vote Average, Alphabetical (asc/desc); Filter by Genre, Studio / Watch Provider, Min Rating, Certification / Content Rating, TV Production Status. | **TV**: Dialog/side panel. **Phone**: Bottom sheet filter chips. |
| **Discover Details & Media Requests** | `DiscoverMovieViewModel` / `DiscoverSeriesViewModel` / `DiscoverPersonPage`: Displays Rotten Tomatoes critic & audience scores, Trailers, Cast & Crew, Similar & Recommended, **"Go to Jellyfin"** button if already available. **Request & 4K Request** (per-season picker + Specials for TV; updates pending request via `PUT`), **Advanced Radarr/Sonarr Picker** (Server + Quality Profile + Root Folder showing free disk space, gated by `REQUEST_ADVANCED` permission), **Cancel Request** (honors `MANAGE_REQUESTS` vs own pending request), **Blocklist Toggle**, and TMDB image proxy support (`cacheImages` -> `/imageproxy/tmdb`). | Identical on TV & Phone. |
| **Deep Jellyfin Cross-Integration** | Surfaces Seerr Similar items on Jellyfin Movie/Series detail pages, Seerr series availability/request actions on Jellyfin Series pages, and full Seerr filmography on Jellyfin Person pages. | Identical on TV & Phone. |

---

### Domain 12: Android TV System Integration & Deep-Link Intents

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Android TV Watch Next Sync** | `TvProviderWorker` (WorkManager periodic + triggered on `MainActivity.onStop`): Syncs combined Continue Watching + Next Up into Android TV home **Watch Next** row via `androidx.tvprovider`. Respects user-removed entries (`!isBrowsable`), classifies >=2min progress as `WATCH_NEXT_TYPE_CONTINUE` else `WATCH_NEXT_TYPE_NEXT`. | **TV-only** — MUST guard behind `PackageManager.FEATURE_LEANBACK` check so it is a clean no-op on Android Phones. |
| **Android TV Preview Channel** | `TvProviderWorker` publishes a `"Recently Added"` Android TV home **Preview Channel** (`Channels.TYPE_PREVIEW`). | **TV-only** — guarded by `FEATURE_LEANBACK`. |
| **ContentProvider Artwork Proxy** | `ImageProvider` (`ContentProvider`): Fetches authenticated/LAN Jellyfin images and streams them compressed to **WebP** over a `content://` pipe so the Android TV launcher can load artwork from private servers without auth errors. | **TV-only** (declared in manifest; harmless when unused on Phone). |
| **Deep-Link & Automation Intents** | `IntentService` (`Intents.md`): Supports `wholphin://` URI scheme plus `ACTION_VIEW`, `ACTION_SEARCH`, and custom `PLAYBACK` action accepting `serverId`, `userId`, `itemId`, `query`, `position`, and `shuffle`. | **Both TV & Phone** — use our new app's URI scheme/action constants for launcher shortcuts, Google Assistant, and external automation. |

---

### Domain 13: Ambient Screensaver

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **In-App Screensaver** | `AppScreensaver` + `ScreensaverService`: Activates after configurable idle timer (`startDelay`), cycles random backdrops/photos filtered by `itemTypes` (`Movie`, `Series`, `Photo`) and `maxOfficialRating` (`maxAgeFilter`). Features **Ken Burns 1.0x -> 1.1x zoom animation** (`animate`), **2s crossfade**, Logo (fallback Title), optional Clock, optional **Screen Dimming overlay** (`dimEnabled`, `dimPercent` `0–95%`), and **"Start Now"** preview trigger. | **TV**: Primary ambient mode. **Phone**: Works identically while docked/idle (optional toggle, off by default just like Wholphin). |
| **Android OS Daydream (`DreamService`)** | `WholphinDreamService` extends `DreamService` hosting a `ComposeView` with custom `LifecycleRegistry` & `SavedStateRegistryOwner`, sharing the exact same `ScreensaverService` & preferences. | Works on **BOTH Android TV and Android Phone** (Android System Screen Saver while charging/docked). |

---

### Domain 14: Diagnostics, Reporting, Self-Updater & Companion Server Plugin

| Feature | Exact Wholphin Behavior & Source Details | TV & Phone Adaptation Notes |
|---|---|---|
| **Upload Logs & Media Info to Jellyfin Server** | `ServerReportService`: Uploads full app logs (`Send App Logs`) or item technical MediaInfo (`Send Media Info Log` from context menu) directly to the user's Jellyfin server via `api.systemApi.logFile(body)`. | Identical on TV & Phone. |
| **ACRA Crash Reporting to Jellyfin Server** | `CrashReportSenderFactory` (auto-registered via `auto-service-ksp`): Prompts user via dialog on crash (`sendCrashReports`, default `true`) and uploads crash JSON directly to the user's own Jellyfin server (zero third-party telemetry!). | Identical on TV & Phone. |
| **Comprehensive Debug Page** | `DebugPage`: Shows App/Build/Native Extension load status (FFmpeg/AV1/libmpv), Device model/API info, **Live Audio Sink Capabilities** (HDMI/ARC/eARC + every `AudioFormat` encoding), **Display Modes Table** (ID/WxH/FPS/HDR/AltFPS), **Detected HDR Support Matrix**, live `AppPreferences` dump, User/Server config, Room `ItemPlayback` table, and a **Live Color-Coded 500-Line Logcat Viewer**. | Identical on TV & Phone (huge asset for debugging playback across diverse TVs and phones). |
| **In-App GitHub Self-Updater** | `UpdateChecker` + `InstallUpdatePage`: Checks GitHub Releases API (configurable `updateUrl`, 12h toast cooldown, `autoCheckForUpdates`), selects ABI-matched APK (`arm64-v8a` / `armeabi-v7a` / `x86_64` / universal), renders Markdown release notes (supporting `<!-- app-note:... -->`), installs APK via `FileProvider`/MediaStore. Disabled on store flavors (`UPDATING_ENABLED = false`). | Identical on TV & Phone (gated by build flavor for Play Store / Amazon Appstore compliance). |
| **Companion Server Plugin Support** | `ServerPluginApi`: Probes `/wholphin/public` on server connect; if installed, auto-syncs `/wholphin/homesettings` and `/wholphin/seerrsettings`. | Identical on TV & Phone (maintain compatibility with Wholphin server plugin endpoints or make plugin path configurable). |
| **WebSocket Server Events** | `ServerEventListener`: Registers session capabilities (`playableMediaTypes=[VIDEO]`, `DISPLAY_MESSAGE`, `SEND_STRING`, `supportsMediaControl=true`), renders server admin broadcast toasts (`GeneralCommandType.DISPLAY_MESSAGE`), and live-refreshes user profile on `UserUpdatedMessage`. | Identical on TV & Phone. |

---

### Explicit Non-Features in Wholphin (Verified via Full Repo Audit)

| Feature | Status in Wholphin | Recommendation for Our App |
|---|---|---|
| **SyncPlay (Group Watch)** | **Not implemented** (zero references in repo). | Not required for Wholphin parity; can be evaluated post-parity as an enhancement. |
| **Offline Video / Audio Downloads** | **Not implemented** (only subtitle downloads to server). | Not required for Wholphin parity; consider as a future Phone-focused post-parity milestone. |
| **Books / Audiobooks** | **Explicitly unsupported** (`playable = false`). | Out of scope for Wholphin parity. |
| **BlurHash Decoding** | **Not implemented** (uses `imageTags` + Coil caching + `Palette` dynamic colors). | Not required; our Coil 3 + Palette pipeline matches Wholphin cleanly (optional lightweight BlurHash placeholder if desired for slow mobile networks). |
| **Picture-in-Picture (PiP)** | **Not implemented** (TV-only app). | **Strongly recommended for Phone** (`android:supportsPictureInPicture="true"` + automatic `enterPictureInPictureMode` on home gesture while playing video). |

---

### Master Settings & Preferences Reference (EVERY Setting Item in Wholphin)

> **Storage Layers**: `Proto` = `AppPreferences` Proto3 DataStore (`WholphinDataStore.proto`); `Room` = SQLite entities in `AppDatabase`; `PrefsDS` = Key-Value Preferences DataStore (`KeyValueService`); `SharedPrefs` = default SharedPreferences (ACRA); `Server` = Jellyfin `DisplayPreferences` / server API; `File` = internal app file (`mpv.conf`).

#### A. Basic Settings (`basicPreferences`)
| Group | Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|---|
| **Interface** | Sign In Automatically | Switch | On / Off | `true` | `Proto` (`sign_in_automatically`) |
| Interface | Remember Selected Tab | Switch | On / Off | `false` | `Proto` (`interface.remember_selected_tab`) + `Room` (`RememberedTab`) |
| Interface | Play Theme Music | Choice | Disabled, Lowest, Low, Medium, High, Highest | `MEDIUM` | `Proto` (`interface.play_theme_songs`) |
| Interface | Subtitle Style | Sub-screen | Opens Subtitle Style Page (+ HDR Subtitle Style) | — | `Proto` (`interface.subtitles_preferences`) |
| Interface | Card Customization | Sub-screen | Opens Card Customization Page | — | `Proto` (`interface.card_interface_preferences`) |
| Interface | App Theme | Choice | Purple, Blue, Green, Orange, Bold Blue, OLED Black, Red, Brown | `PURPLE` | `Proto` (`interface.app_theme_colors`) |
| Interface | Screensaver Settings | Sub-screen | Opens Screensaver Settings Page | — | `Proto` (`interface.screensaver_preference`) |
| **Playback** | Skip Forward | Slider | `5s – 300s` (step `5s`) | `30s` (`30000ms`) | `Proto` (`playback.skip_forward_ms`) |
| Playback | Skip Back | Slider | `5s – 300s` (step `5s`) | `10s` (`10000ms`) | `Proto` (`playback.skip_back_ms`) |
| Playback | Skip Back on Resume | Slider | `0s (Disabled) – 10s` (step `1s`) | `0s` | `Proto` (`playback.skip_back_on_resume_seconds` — *stored in ms!*) |
| **Next Up** | Show Next Up When | Choice | End of Playback, During Credits, Never | `END_OF_PLAYBACK` | `Proto` (`playback.show_next_up_when`) |
| Next Up | Auto-Play Next | Switch | On / Off | `true` | `Proto` (`playback.auto_play_next`) |
| Next Up | Auto-Play Next Delay | Slider | `0s (Immediate) – 60s` (step `5s`) | `15s` | `Proto` (`playback.auto_play_next_delay_seconds`) |
| Next Up | Pass-Out Protection | Slider | `0h (Disabled) – 3h` (step `1h`) | `2h` (`7200000ms`) | `Proto` (`playback.pass_out_protection_ms`) |
| **Profile-Specific** | Profile Protection | Action/Flow | None / Local PIN (`FLAG_SECURE`) / Require Server Login | None | `Room` (`JellyfinUser.pin`, `requireLogin`) |
| Profile-Specific | Customize Home | Sub-screen | Full Home Row Editor + Presets + Sync Source + Global Home Options | Default layout | `PrefsDS` / `Server` / `Plugin` |
| Profile-Specific | Nav Drawer Pins | Dialog | Pin/Unpin & Reorder libraries in Nav Drawer | All pinned | `Room` (`NavDrawerPinnedItem`) |
| Profile-Specific | User Interface Language | Dialog | System Default or per-user AppCompat Locale | System Default | `AppCompatDelegate` / `PrefsDS` |
| Profile-Specific | Override User Profile Settings | Sub-screen | Audio Lang, Subtitle Lang, Subtitle Mode overrides | Use Server Profile | `PrefsDS` (`JellyfinUserPreferences`) |
| **About** | Installed Version | Action | Shows version & fetches Release Notes dialog | — | `BuildConfig` |
| About | Check for Updates | Action | Runs `UpdateChecker` *(hidden if `!UpdateChecker.ACTIVE`)* | — | — |
| **More** | Seerr Integration | Dialog/Flow | Configure/disconnect Seerr server & user *(if `DISCOVER_ENABLED`)* | Disconnected | `Room` (`SeerrServer`, `SeerrUser`) |
| More | Advanced Settings | Sub-screen | Opens Advanced Settings | — | — |

#### B. Advanced Settings (`advancedPreferences`)
| Group | Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|---|
| **Interface** | Show Clock | Switch | On / Off | `true` | `Proto` (`interface.show_clock`) |
| Interface | Backdrop Display | Choice | Dynamic Color, Image Only, None | `BACKDROP_DYNAMIC_COLOR` | `Proto` (`interface.backdrop_style`) |
| Interface | Prefer Logos | Switch | On / Off | `true` | `Proto` (`interface.show_logos`) |
| Interface | Enable Media Management (Delete) | Switch | On / Off | `false` | `Proto` (`interface.enable_media_management`) |
| Interface | Display Toggles (Ratings) | Multi-Choice | Official Rating, Critic Rating, Community Rating | All 3 selected | `Proto` (`interface.display_toggles`) |
| Interface | *(Proto-only)* Nav Drawer Switch on Focus | Switch | On / Off *(commented out in Wholphin UI due to #127)* | `true` | `Proto` (`interface.nav_drawer_switch_on_focus`) |
| Interface | Slideshow Duration | Slider | `1.0s – 30.0s` (step `0.25s`) | `5.0s` (`5000ms`) | `Proto` (`photo.slideshow_duration`) |
| Interface | Play Videos During Slideshow | Switch | On / Off | `false` | `Proto` (`photo.slideshow_play_videos`) |
| **Playback** | One-Click Pause | Switch | On / Off (OK button pauses directly without showing controls first) | `false` | `Proto` (`playback.one_click_pause`) |
| Playback | Hide Controller Timeout | Slider | `0.5s – 15.0s` (step `0.1s`) | `5.0s` (`5000ms`) | `Proto` (`playback.controller_timeout_ms`) |
| Playback | Cinema Mode (Pre-roll Intros) | Switch | On / Off | `true` | `Proto` (`playback.cinema_mode`) |
| Playback | Global Content Scale | Choice | Fit, None, Crop, Fill, Fill Width, Fill Height | `FIT` | `Proto` (`playback.global_content_scale`) |
| Playback | Skip Segments | Sub-screen | Intro, Outro, Commercials, Previews, Recaps | See Group E | `Proto` (`playback.skip_*`) |
| Playback | D-Pad Seek Mode | Choice | Minimal Seekbar, Trickplay Preview, None | `SEEKBAR_MINIMAL` | `Proto` (`playback.dpad_seek_mode`) |
| Playback | Max Resolution | Choice | No Limit, 8K, 4K, 1080p, 720p, 576p, 480p, 360p | `NO_LIMIT` (`0`) | `Proto` (`playback.overrides.max_resolution`) |
| Playback | Max Bitrate | Slider | 23 discrete stops: `500k, 750k, 1M, 2M, 3M, 5M, 8M, 10M, 15M, 20M, 30M..100M (step 10M), 120M..200M (step 20M)` | `100 Mbps` (`100*1024*1024`) | `Proto` (`playback.max_bitrate`) |
| Playback | Refresh Rate Switching | Switch | On / Off *(disabling also turns off Resolution Switching)* | `false` | `Proto` (`playback.refresh_rate_switching`) |
| Playback | Resolution Switching | Switch | On / Off *(enabling also turns on Refresh Rate Switching)* | `false` | `Proto` (`playback.resolution_switching`) |
| Playback | Trailer App | App Picker | System Default + installed `vnd.youtube://` handlers (e.g., SmartTube) | `""` (System Default) | `Proto` (`interface.trailer_app`) |
| Playback | Playback Debug Info (Stats for Nerds) | Switch | Show / Hide | `false` | `Proto` (`playback.show_debug_info`) |
| Playback | *(Proto-only)* Seek Bar Steps | Slider | `4 – 64` (step `1`) *(defined in `AppPreference.SeekBarSteps`)* | `16` | `Proto` (`playback.seek_bar_steps`) |
| **Player Backend** | Player Backend | Choice | ExoPlayer, MPV, Prefer MPV, External Player | `EXO_PLAYER` | `Proto` (`playback.player_backend`) |
| Player Backend | *(Conditional)* ExoPlayer / MPV / External App | Inline / Sub-screen | Displays matching backend options (or both links for `PREFER_MPV`) | — | `Proto` (`playback.overrides` / `mpv_options` / `external_player`) |
| **Updates** *(if active)* | Auto Check for Updates | Switch | On / Off | `true` | `Proto` (`auto_check_for_updates`) |
| Updates *(if active)* | Update URL | String | GitHub Releases API endpoint | `https://api.github.com/repos/damontecres/Wholphin/releases/latest` | `Proto` (`update_url`) |
| **More** | Quick Connect (Authorize Device) | Dialog | Enter 6-digit code from another device to authorize | — | Server API |
| More | Send App Logs | Action | Uploads Timber log buffer to Jellyfin server | — | Server API |
| More | Send Crash Reports | Switch | On / Off (ACRA -> Jellyfin server) | `true` | `Proto` + `SharedPrefs` (`acra.enable`) |
| More | Verbose Logging | Switch | On / Off (`DebugLogTree.INSTANCE.enabled`) | `false` | `Proto` (`debug_logging`) |
| More | Image Disk Cache Size | Slider | `25 MB – 1,000 MB` (step `25 MB`) | `200 MB` | `Proto` (`advanced.image_disk_cache_size_bytes`) |
| More | Clear Image Cache | Action | Purges Coil disk & memory cache | — | Coil cache |
| More | Experimental Settings Toggle | Switch | On / Off (reveals Experimental Settings sub-screen) | `false` | `Proto` (`experimental.enabled`) |
| More | Open Source Licenses | Sub-screen | AboutLibraries license viewer | — | — |

#### C. ExoPlayer Options & HDR Formats (`ExoPlayerPreferences` & `HdrFormatPreferences`)
| Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|
| FFmpeg Extension | Choice | Fallback (`MES_FALLBACK`), Preferred (`MES_PREFERRED`), Disabled (`MES_DISABLED`) | `MES_FALLBACK` | `Proto` (`overrides.media_extensions_enabled`) |
| Downmix to Stereo | Switch | On / Off *(enabling clears `preferAc3Surround`)* | `false` | `Proto` (`overrides.downmix_stereo`) |
| AC3 Supported | Switch | On / Off *(disabling clears `preferAc3Surround`)* | `true` | `Proto` (`overrides.ac3_supported`) |
| ASS/SSA Subtitle Playback | Choice | Direct Play via libass (`ASS_LIBASS`), ExoPlayer Built-in (`ASS_EXO_PLAYER`), Transcode Burn-in (`ASS_TRANSCODE`) | `ASS_LIBASS` | `Proto` (`overrides.ass_playback_mode`) |
| Direct Play PGS Subtitles | Switch | On / Off | `true` | `Proto` (`overrides.direct_play_pgs`) |
| Software Decode AV1 (`libdav1d`) | Switch | On / Off | `true` | `Proto` (`overrides.decode_av1`) |
| AVC Level Override | Choice | Detected default + `AvcLevel` entries (4.0 – 6.2) | Auto-detected (`0`) | `Proto` (`overrides.avc_level`) |
| HEVC Level Override | Choice | Detected default + `HevcLevel` entries (4.0 – 6.2) | Auto-detected (`0`) | `Proto` (`overrides.hevc_level`) |
| HDR10 Override | Choice | Auto, Force Enable, Force Disable | `HDR_OVERRIDE_AUTO` | `Proto` (`overrides.hdr10_override`) |
| HDR10+ Override | Choice | Auto, Force Enable, Force Disable | `HDR_OVERRIDE_AUTO` | `Proto` (`overrides.hdr10_plus_override`) |
| Dolby Vision Profile 5 Override | Choice | Auto, Force Enable, Force Disable | `HDR_OVERRIDE_AUTO` | `Proto` (`overrides.dovi_profile_5_override`) |
| Dolby Vision Profile 7 Override | Choice | Auto, Force Enable, Force Disable | `HDR_OVERRIDE_AUTO` | `Proto` (`overrides.dovi_profile_7_override`) |
| Dolby Vision Profile 8 Override | Choice | Auto, Force Enable, Force Disable | `HDR_OVERRIDE_AUTO` | `Proto` (`overrides.dovi_profile_8_override`) |

#### D. MPV & External Player Options (`MpvPreferences`)
| Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|
| Hardware Decoding | Switch | On / Off (*"Disable if crashing"*) | `true` | `Proto` (`mpv_options.enable_hardware_decoding`) |
| Use `gpu-next` | Switch | On / Off | `false` | `Proto` (`mpv_options.use_gpu_next`) |
| Edit `mpv.conf` | Text Editor | Direct read/write editor for custom libmpv configuration | Empty | `File` (`filesDir/mpv.conf`) |
| External Player App | App Picker | System Default + installed `video/*` activity components | `""` (System Default) | `Proto` (`playback.external_player`) |

#### E. Skip Segments (`SkipSegmentPreferences`)
| Setting | Control | Options | Default | Storage |
|---|---|---|---|---|
| Skip Intros | Choice | Ignore, Auto-Skip, Ask to Skip | `ASK_TO_SKIP` | `Proto` (`playback.skip_intros`) |
| Skip Outros | Choice | Ignore, Auto-Skip, Ask to Skip | `ASK_TO_SKIP` | `Proto` (`playback.skip_outros`) |
| Skip Commercials | Choice | Ignore, Auto-Skip, Ask to Skip | `ASK_TO_SKIP` | `Proto` (`playback.skip_commercials`) |
| Skip Previews | Choice | Ignore, Auto-Skip, Ask to Skip | `IGNORE` | `Proto` (`playback.skip_previews`) |
| Skip Recaps | Choice | Ignore, Auto-Skip, Ask to Skip | `IGNORE` | `Proto` (`playback.skip_recaps`) |

#### F. Subtitle Style & Separate HDR Subtitle Style (`SubtitleSettings`)
*(All 13 style settings exist independently for SDR `subtitles_preferences` AND HDR `hdr_subtitles_preferences`!)*
| Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|
| Font Size | Slider | `8 – 70` (step `2`) | `24` | `Proto` (`font_size`) |
| Font Color | Choice | White, Black, Light Gray, Dark Gray, Red, Yellow, Green, Cyan, Blue, Magenta | `White` | `Proto` (`font_color`) |
| Bold Font | Switch | On / Off | `false` | `Proto` (`font_bold`) |
| Italic Font | Switch | On / Off | `false` | `Proto` (`font_italic`) |
| Font Opacity | Slider | `10% – 100%` (step `10%`) | `100%` | `Proto` (`font_opacity`) |
| Edge Style | Choice | None, Outline (`EDGE_SOLID`), Drop Shadow (`EDGE_SHADOW`) | `EDGE_SOLID` | `Proto` (`edge_style`) |
| Edge Color | Choice | 10-color palette | `Black` | `Proto` (`edge_color`) |
| Edge Thickness | Slider | `1 – 32` displayed as `0.5 – 16.0 dp` (step `0.5`) | `4` (`2.0 dp`) | `Proto` (`edge_thickness`) |
| Background Style | Choice | None (`BG_NONE`), Wrap Text (`BG_WRAP`), Boxed (`BG_BOXED`) | `BG_NONE` | `Proto` (`background_style`) |
| Background Color | Choice | 10-color palette | `Transparent` | `Proto` (`background_color`) |
| Background Opacity | Slider | `10% – 100%` (step `10%`) | `50%` | `Proto` (`background_opacity`) |
| Bottom Margin | Slider | `0% – 100%` (step `1%`) | `8%` | `Proto` (`margin`) |
| Image Subtitle Opacity | Slider | `10% – 100%` (step `5%`) | `100%` | `Proto` (`image_subtitle_opacity`) |
| Reset to Defaults | Action | Resets all 13 style properties | — | — |
| Use Different Style for HDR *(API 26+ HDR display)* | Switch | On / Off (reveals HDR Subtitle Style sub-screen) | `false` | `Proto` (`use_separate_hdr`) |

#### G. Card Customization (`CardPreferences`)
| Setting | Control | Options | Default | Storage |
|---|---|---|---|---|
| Watched Indicator | Multi-Choice | Movie, Episode, TV Season, TV Show, Collection, Playlist, Other | Movie, Episode, TV Show, TV Season | `Proto` (`card_interface.watched_indicator`) |
| Watched Progress Bar | Multi-Choice | Movie, Episode, TV Season, TV Show, Collection, Playlist, Other | Movie, Episode, TV Show, TV Season | `Proto` (`card_interface.watched_progress`) |
| Favorite Indicator | Switch | Show / Hide | `true` | `Proto` (`card_interface.favorite_indicator`) |
| Unwatched Count Badge | Switch | Show / Hide | `true` | `Proto` (`card_interface.unwatched_count`) |
| Multi-Version Badge | Switch | Show / Hide | `true` | `Proto` (`card_interface.versions_indicator`) |
| Show Episode Number | Switch | Show / Hide | `true` | `Proto` (`card_interface.episode_episode_number`) |
| Show Season Number | Switch | Show / Hide | `false` | `Proto` (`card_interface.episode_season_number`) |

#### H. Screensaver Settings (`ScreensaverPreference`)
| Setting | Control | Options / Range | Default | Storage |
|---|---|---|---|---|
| In-App Screensaver | Switch | Yes / No | `false` | `Proto` (`screensaver.enabled`) |
| Start After (Delay) | Slider | `30s, 1m, 2m, 5m, 10m, 15m, 30m, 60m` | `15m` | `Proto` (`screensaver.start_delay`) |
| Slide Duration | Slider | `15s, 30s, 1m, 2m` | `30s` | `Proto` (`screensaver.duration`) |
| Show Clock | Switch | Yes / No | `true` | `Proto` (`screensaver.show_clock`) |
| Animate (Ken Burns) | Switch | On / Off | `true` | `Proto` (`screensaver.animate`) |
| Max Age Rating | Slider | `All Ages (0), 5, 10, 13, 14, 16, 18, 21, No Max (-1)` | `16` | `Proto` (`screensaver.max_age_filter`) |
| Include Item Types | Multi-Choice | Movies, TV Shows, Photos | Movies, TV Shows | `Proto` (`screensaver.item_types`) |
| Start Screensaver Now | Action | Launches screensaver preview immediately | — | — |
| Dim Screen After Delay | Switch | Yes / No | `false` *(serializer proto default)* | `Proto` (`screensaver.dim_enabled`) |
| Dim Percentage | Slider | `0% – 95%` (step `5%`) | `75%` | `Proto` (`screensaver.dim_percent`) |

#### I. Experimental Settings (`ExperimentalPreference` — all gated behind `experimental.enabled`)
| Setting | Control | Behavior | Default | Storage |
|---|---|---|---|---|
| Video Tunneling | Switch | Enables Media3 ExoPlayer tunneled video playback | `false` | `Proto` (`experimental.video_tunneling_enabled`) |
| Prefer Dolby Vision over HDR10+ | Switch | Applies `Hdr10PlusMaskingFilter` on dual-layer DV/HDR10+ streams | `false` | `Proto` (`experimental.prefer_dolby_vision_over_hdr10_plus`) |
| Convert Dolby Vision Profile 7 | Switch | Real-time DV P7 -> P8.1 RPU conversion via `DolbyVisionProfile7Filter` | `false` | `Proto` (`experimental.convert_dolby_vision_profile_7`) |
| Direct Play Invalid Dolby Vision | Switch | Excludes `DOVI_INVALID` from unsupported HDR list on Jellyfin 10.11+ | `false` | `Proto` (`experimental.direct_play_invalid_dolby_vision`) |
| Prefer AC3 for Surround | Switch | Forces >2ch non-AC3 audio to transcode to AC3 *(validated: requires `ac3Supported && !downmixStereo`)* | `false` | `Proto` (`experimental.prefer_ac3_surround`) |
| Disable Audio Offload | Switch | Disables Android AudioTrack offload for problematic receivers | `false` | `Proto` (`experimental.disable_audio_offload`) |

#### J. Domain-Local & Per-User Preferences
| Domain | Settings | Storage |
|---|---|---|
| **Global Home Settings** (inside Home Editor) | `maxItemsPerRow` (5–50, def 25), `maxDaysNextUp` (7/14/30/60/90/180/365/No limit, def `-1`), `enableRewatchingNextUp` (def `false`), `clickToPlay` (def `false`), Home Settings Sync Source (`LOCAL`/`SERVER_PROFILE`/`PLUGIN`/`WEB_CONFIG`/`DEFAULT`), Manage Removed Next Up list | `Proto` (`home_page_preferences`) + `Server` (`DisplayPreferences`) |
| **User Profile Overrides** (`UserProfilePreferencesPage`) | Preferred Audio Language (Filterable ISO / Any / Server Profile), Preferred Subtitle Language, Subtitle Mode (`USE_USER_PROFILE`, `DEFAULT`, `SMART`, `ONLY_FORCED`, `ALWAYS`, `NONE`) | `PrefsDS` (`JellyfinUserPreferences`) |
| **Live TV Guide Options** (`liveTvPreferences`) | Show Details Header (`true`), Favorite Channels at Beginning (`true`), Sort by Recently Watched (`false`), Color Code Programs (`true`) | `Proto` (`interface.live_tv_preferences`) |
| **Music Now Playing** (`MusicPreference`) | Show Album Cover (`true`), Show Visualizer (`false`), Show Backdrop (`true`), Show Lyrics (`true`) | `Proto` (`music_preferences`) |
| **Search Settings** (`SearchPreferences`) | Combined Search Results (`false`), Show Voice Search Button (`true`), Per-type search exclusions, Include Seerr Results | `Proto` (`interface.search_preferences`) + session state |
| **Library View Options** (`ViewOptions`) | Layout (`GRID`/`LIST`/`DENSE_LIST`), Columns (`1–12`), Spacing (`0–32`), Aspect Ratio, Image Type, Content Scale, Show Details, Show Backdrop, Show Titles, Artist Source, Collection `separateTypes` | `Room` (`LibraryDisplayInfo`) |

---

## 2. Wholphin's Exact Tech Stack, Schema & Dual TV + Phone Guide

### A. Build Toolchain, SDK & Flavors (`gradle/libs.versions.toml` + `app/build.gradle.kts`)
- **SDK Targets**: `compileSdk = 37` (minor 1), `targetSdk = 37`, `minSdk = 24`, Java `11` + `desugar_jdk_libs:2.1.5`.
- **Plugins**: AGP `9.5.3`, Kotlin `2.4.21`, KSP `2.3.15`, Hilt `2.61`, Room `2.8.5`, Protobuf `0.10.1`, OpenAPI Generator `7.28.0`, AboutLibraries `15.3.0`. *(Note: Our new project may align to the latest stable installed AGP/Kotlin/SDK available in our build environment while keeping identical API semantics.)*
- **Build Flavors**:
  - `default`: `leanback=false`, `UPDATING_ENABLED=true`, `DISCOVER_ENABLED=true`
  - `appstore`: `leanback=true`, `UPDATING_ENABLED=false`, `DISCOVER_ENABLED=true`
  - `firetv`: `leanback=true`, `UPDATING_ENABLED=false`, `DISCOVER_ENABLED=false`
- **Packaging & Native Collisions**:
  - ABI splits for `armeabi-v7a`, `arm64-v8a`, `x86_64` + universal APK (disabled when building Play Store `.aab`).
  - **Critical**: `packaging.jniLibs.pickFirsts += "lib/*/libc++_shared.so"` (resolves collision between `libass-android` and `wholphin-mpv`).

### B. Exact Dependency Inventory & Dual TV + Phone Compatibility

| Category | Exact Wholphin Dependency & Version | Role | TV + Phone Compatibility |
|---|---|---|---|
| **Compose UI** | `compose-bom:2026.12.00`, `material3`, `activity-compose:1.13.0`, `palette-ktx:1.1.0` | Core reactive UI & Palette color extraction | **Both** (Core M3 + shared composables) |
| **TV Compose** | `androidx.tv:tv-foundation:1.0.0`, `androidx.tv:tv-material:1.1.0-alpha01` | 10-foot TV focus surfaces & D-pad containers | **TV Layer Only** — isolate to TV UI; use Material 3 Adaptive on Phone |
| **Navigation** | `navigation3-runtime/ui:1.2.2`, `lifecycle-viewmodel-navigation3:2.11.1`, `adaptive-navigation3:1.3.0`, `kotlinx-serialization:1.13.0` | Type-safe `@Serializable NavKey` backstack persisted to JSON in `onSaveInstanceState` | **Both** (cleanly supports TV & Phone adaptive panes) |
| **DI & Background** | `hilt-android:2.61`, `hilt-navigation-compose:1.4.0`, `hilt-work:1.4.0`, `work-runtime-ktx:2.12.0` | Singleton services, ViewModels, HiltWorkerFactory (removes default `WorkManagerInitializer`) | **Both** |
| **Storage & Cache** | `room:2.8.5`, `datastore:1.3.0`, `datastore-preferences:1.3.0`, `protobuf-kotlin-lite:4.36.2`, `kache:2.1.1`, `file-kache:2.1.1` | 12-table SQLite DB, Proto3 prefs, KV store, memory/file LRU caches | **Both** |
| **Jellyfin & HTTP** | `jellyfin-core/api/api-okhttp-jvm:1.9.4`, `okhttp-bom:5.5.1` | Jellyfin REST + WebSocket SDK + dual OkHttp clients | **Both** |
| **Seerr API** | `openapi-generator:7.28.0` generating `SeerrApiClient` from `seerr-api.yml` | Type-safe Jellyseerr/Seerr client (kotlinx.serialization + coroutines) | **Both** |
| **Images** | `coil-core/compose/network-okhttp/network-cache-control/gif/svg:3.6.3` | Async image pipeline, disk cache sizing, GIF/SVG badges | **Both** |
| **Video/Audio Core** | `media3-exoplayer/session/datasource-okhttp/hls/dash/ui/ui-compose/effect:1.11.1` | ExoPlayer, HLS/DASH, MediaSession, GL Video Effects | **Both** |
| **ASS Subtitles** | `io.github.peerless2012:ass-media:0.5.1` | Native `libass` OpenGL/Canvas SSA/ASS renderer | **Both** |
| **HDR Utilities** | `com.suyashbelekar:exoplayerhdrutils:0.4.1` | Bitstream filtering & DV/HDR10+ codec inspection | **Both** |
| **Native Extensions** | `com.github.damontecres.wholphin.{mpv:wholphin-mpv, media3:decoder-ffmpeg, media3:decoder-av1}:0.2.4` + `:wholphin-mpv-stub` | Optional prebuilt AARs (FFmpeg, libdav1d AV1, libmpv); stub module allows clean compilation without native AARs | **Both** (adopt same optional/stub module pattern!) |
| **Live TV EPG** | `io.github.oleksandrbalan:programguide:1.6.0` | 2D EPG timeline grid | **TV Ready**; verify/adapt touch scrolling on Phone |
| **TV Launcher** | `androidx.tvprovider:tvprovider:1.1.0` | Android TV Watch Next & Preview Channels | **TV Only** (runtime guard on `FEATURE_LEANBACK`) |
| **Diagnostics & UI Utils** | `acra-http/dialog/limiter:5.14.2`, `auto-service-ksp:1.2.0`, `timber:5.0.1`, `slf4j2-timber:1.2`, `multiplatform-markdown-renderer:0.46.0`, `aboutlibraries:15.3.0`, `profileinstaller:1.4.1` | Server crash uploads, logging, Markdown release notes, OSS licenses, Baseline Profiles | **Both** |

### C. Persistence Schema (Room v41 — All 12 Entities)
1. `JellyfinServer` — Server UUID, name, URL, `serverVersion`.
2. `JellyfinUser` — User UUID, serverId FK, name, encrypted `accessToken`, `pin`, `requireLogin`.
3. `ItemPlayback` — Per `(user, item)` saved `sourceId`, `audioIndex`, `subtitleIndex`, `audioIndexEnabled`, `subtitleIndexEnabled`.
4. `NavDrawerPinnedItem` — Per-user pinned state & display order for Nav Drawer items.
5. `LibraryDisplayInfo` — Per `(user, library)` `SortAndDirection`, `GetItemsFilter`, and `ViewOptions` JSON.
6. `PlaybackEffect` — Per `(user, item/parent)` `VideoFilter` (rotation, brightness, contrast, saturation, hue, RGB, blur).
7. `PlaybackLanguageChoice` — Per-series/item preferred audio/subtitle language fallbacks.
8. `ItemTrackModification` — Per `(user, item, trackIndex)` persisted `subtitleDelayMs`.
9. `SeerrServer` — Seerr URL, auth type (`API_KEY`/`LOCAL`/`JELLYFIN`), plugin-managed flag.
10. `SeerrUser` — Linked Jellyfin user, encrypted credentials/API key/session cookies.
11. `RememberedTab` — Last selected tab index per `(user, library/screen)`.
12. `SeriesTrackChoice` — Detailed track fingerprints (language, forced, SDH, signs/songs, title, channels, relative index) for smart cross-episode track matching.

### D. Dual Android TV + Android Phone Architecture Rules
1. **Manifest Setup**:
   - Declare `<uses-feature android:name="android.software.leanback" android:required="false" />` AND `<uses-feature android:name="android.hardware.touchscreen" android:required="false" />` so a **single APK/AAB** installs cleanly on both Android Phones/Tablets and Android TV/Google TV.
   - Include BOTH `CATEGORY_LAUNCHER` (Phone/Tablet) and `CATEGORY_LEANBACK_LAUNCHER` (Android TV) intent filters + `android:banner` for TV launcher.
   - Set `android:supportsPictureInPicture="true"` and `android:configChanges="orientation|screenSize|smallestScreenSize|screenLayout|keyboard|keyboardHidden"` on `MainActivity` for seamless Phone rotation & PiP.
   - Retain `network_security_config.xml` with `cleartextTrafficPermitted="true"` + `<certificates src="system"/>` + `<certificates src="user"/>` (essential for self-signed/LAN Jellyfin & Seerr instances).
2. **Form-Factor Detection**:
   - Detect runtime form factor via `UiModeManager.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION || packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)` combined with `WindowSizeClass` (Compact / Medium / Expanded).
   - Keep **100% shared**: Domain/Data/Services/Repositories/ViewModels/Playback Engines/Room/Proto DataStore.
   - Specialize **UI Chrome & Input**:
     - **TV**: D-pad focus engine, collapsible left rail, 10-foot typography & card sizing, `PlaybackKeyHandler`, Watch Next & Preview Channel sync.
     - **Phone**: Touch-first Material 3 adaptive navigation (Bottom Bar on compact portrait, Rail on landscape/tablet), modal bottom sheets for context menus/filters/track pickers, swipe gestures in player (double-tap seek, brightness/volume vertical drag, pinch-to-zoom), Foreground `MediaSessionService` for background music, and PiP for video.

---

## 3. Crucial Jellyfin & Seerr API Edge-Case Notes

Every item below was extracted directly from battle-tested workarounds inside Wholphin's production code — ignoring these causes real playback, transcoding, or API failures against Jellyfin 10.10/10.11+ servers:

1. **Transcoding `maxAudioChannels` 128 kbps Trap (`DeviceProfileUtils.kt:167`)**:
   - You **MUST** explicitly set `maxAudioChannels` on the Video `transcodingProfile` (`"2"` if downmixStereo else `"8"`). Without it, Jellyfin server transcodes audio streams with unknown bitrate down to **128 kbps**, even for 5.1 surround!
2. **HDR `VIDEO_RANGE_TYPE` `notEquals` + `applyConditions` StreamBuilder Workaround (`DeviceProfileUtils.kt:540`)**:
   - Jellyfin's `ConditionProcessor` always fails a raw `VIDEO_RANGE_TYPE notEquals` check unless guarded by `applyConditions { VIDEO_RANGE_TYPE inCollection unsupportedRangeTypes }`. Pairing both makes the profile activate *only* when the media uses an unsupported HDR range, feeding the pipe-delimited exclusion list (`"DOVI|HDR10Plus|..."`) cleanly to `StreamBuilder` for tone-mapping/transcoding.
3. **Jellyfin 10.10 vs 10.11+ `VideoRangeType` Differences (`DeviceProfileUtils.kt:486-537`)**:
   - Jellyfin `10.11.0+` introduced `DOVI_INVALID`, `DOVI_WITH_EL`, `DOVI_WITH_HDR10_PLUS`, and `DOVI_WITH_EL_HDR10_PLUS`. Check `serverVersion >= ServerVersion(10, 11, 0)` before adding those strings to unsupported sets; otherwise 10.10 servers misparse range conditions.
4. **Known Device Hardware Defects (`KnownDefects.kt`)**:
   - **Amazon Fire TV 4K Max 1st Gen (`AFTKA`) & Fire TV 4K 2nd Gen (`AFTKM`)**: HEVC DoVi + HDR10+ dual-layer bug -> exclude `DOVI_WITH_HDR10_PLUS` and `DOVI_WITH_EL_HDR10_PLUS`.
   - **Amazon Fire TV 4K Max 2nd Gen (`AFTKRT`)**: 8-channel EAC3 passthrough fails in MPEG-TS -> cap `VIDEO_AUDIO` `TS` `EAC3` to `AUDIO_CHANNELS <= 7`.
   - **Fire TV H264 Hi10P 5.2 Undocumented Support (`AFTMA08C15`, `AFTKRT`, `AFTKA`, `AFTKM`, `AFTMM`)**: Devices support Hi10P Level 5.2 without advertising it via `MediaCodecInfo`.
5. **HLS Subtitles Must Be WebVTT-Only (`DeviceProfileUtils.kt:615`)**:
   - Only enable `SubtitleDeliveryMethod.HLS` on `VTT` and `WEBVTT`. Allowing HLS delivery on SRT/ASS causes Jellyfin to rewrite them into WebVTT and strip styling. Deliver `SRT`/`SUBRIP`/`TTML` as `EMBED` + `EXTERNAL`; `PGS`/`PGSSUB` as `EMBED` (if enabled) + `ENCODE`; `ASS`/`SSA` as `EMBED` + `EXTERNAL` (when libass/ExoPlayer mode) + `ENCODE`.
6. **Subtitle Download Polling & Shifted `audioIndex` Trap (`SubtitleSearchUtils.kt` + `PlaybackViewModel.kt`)**:
   - After calling `subtitleApi.downloadRemoteSubtitles`, the server indexes the new `.srt`/`.ass` asynchronously. Poll `userLibraryApi.getItem` up to **4 times × 1.5s** until `mediaStreams` includes the new external stream. **Critical**: if the newly inserted subtitle index is `<=` the currently playing `audioIndex`, Jellyfin shifts subsequent stream indices by `+1` — you MUST increment `currentAudioIndex` or audio silently switches tracks!
7. **ExoPlayer Outline Width & MPV Subtitle Parity (`Media3SubtitleOverride.kt` + `SubtitleSettings.kt`)**:
   - Media3 `SubtitleView` hardcodes text outline stroke width regardless of user preferences; Wholphin uses `Media3SubtitleOverride` reflection on `SubtitlePainter` (guard gracefully against Media3 updates) to apply custom `edgeThickness`. For MPV parity, Wholphin scales `fontSize` and `margin` by `0.8x` when setting `sub-font-size`, `sub-margin-y`, `sub-outline-size`, `sub-shadow-offset`, and `sub-border-style` (`outline-and-shadow`, `opaque-box`, `background-box`).
8. **Media3 1.11+ `MediaSession` `TrustAllControllersCallback`**:
   - Media3 1.11 tightened controller verification, causing Google Home / Cast / Bluetooth remotes to lose transport controls unless `MediaSession.Callback.onConnect` explicitly accepts external controllers with playback commands.
9. **Playback Reporting Lifecycle (`TrackActivityPlaybackListener.kt`)**:
   - Send `reportPlaybackStart` on media start with `playSessionId`, `liveStreamId`, `mediaSourceId`, `audioStreamIndex`, `subtitleStreamIndex`, `playMethod`.
   - Send `reportPlaybackProgress` every **5 seconds** AND immediately on pause/unpause/seek/track-change/mute/speed change (convert ms to ticks: `ms * 10_000L`).
   - Send `reportPlaybackStopped` with final position ticks + `liveStreamId` (essential to release Live TV tuners & active FFmpeg transcode sessions!).
10. **WebSocket Session Capabilities & Remote Control (`ServerEventListener.kt`)**:
    - Immediately after auth/connect, POST `sessionApi.postFullCapabilities` with `playableMediaTypes = [VIDEO]` (and `AUDIO`), `supportedCommands = [DISPLAY_MESSAGE, SEND_STRING]`, `supportsMediaControl = true`.
    - Listen to WebSocket `PlaystateMessage`, `GeneralCommandMessage`, and `UserUpdatedMessage` (auto-reconnecting on token/network changes).
11. **Dual OkHttp Clients (`AppModule.kt`)**:
    - Keep `@StandardOkHttpClient` (public requests, GitHub updates, TMDB/external URLs — NEVER leaks Jellyfin auth tokens!) strictly separate from `@AuthOkHttpClient` (injects `Authorization: MediaBrowser ...` header via `AuthorizationHeaderBuilder` for Coil artwork, Trickplay tiles, ExoPlayer streams, and Download URLs).
12. **3-Tier `StreamChoiceService` Matching**:
    - Detect anime "Signs & Songs" subtitle tracks via title regex heuristics (`signs`, `songs`, `forced`) so `SeriesTrackChoice` consistently selects full dialogue vs signs-only across seasons even when stream indices shift between release groups.
13. **MediaSegments Polling & Next Up Precedence (`PlaybackViewModel.kt`)**:
    - Fetch `mediaSegmentApi.getItemSegments(itemId)` once on load; evaluate position every **500ms**. If `showNextUpWhen == DURING_CREDITS` and an `OUTRO` segment begins while a next episode exists, trigger the Next Up overlay instead of just a skip pill! Track each skipped segment ID so users who manually scrub back aren't trapped in an infinite auto-skip loop.
14. **Trickplay Tile Coordinate Math (`TrickplayPreview.kt`)**:
    - Given `TrickplayInfo` (`interval`, `tileWidth`, `tileHeight`, `width`, `height`): `globalIndex = (positionMs / interval).toInt()`, `tilesPerSheet = tileWidth * tileHeight`, `sheetIndex = globalIndex / tilesPerSheet`, `localIndex = globalIndex % tilesPerSheet`, `row = localIndex / tileWidth`, `col = localIndex % tileWidth`. Fetch sprite sheet via `/Videos/{itemId}/Trickplay/{width}/{sheetIndex}.jpg?mediaSourceId={sourceId}` and crop `(col * width, row * height, width, height)`.
15. **Next Up Removal & Chronological Interleaving (`LatestNextUpService.kt` + `DatePlayedService.kt`)**:
    - Jellyfin has no native "Remove from Next Up" API. Wholphin persists a JSON map of `{seriesId: removedEpochMs}` inside `DisplayPreferences["removeNextUp"]` (client `"wholphin"`), filtering out series unless a newer episode was played/added after that timestamp (`LatestNextUpWorker` prunes stale entries).
    - For `ContinueWatchingCombined`, Jellyfin's Next Up response doesn't reliably carry the last-watched episode's `lastPlayedDate` for sorting; `DatePlayedService` looks up the true last-played timestamp so Resume items and Next Up episodes interleave in exact reverse-chronological order.
16. **Quick Connect Polling**:
    - Poll `quickConnectApi.getQuickConnectState(secret)` every **5 seconds** inside a cancellable coroutine tied to dialog lifecycle; stop polling immediately on `authenticated == true` or dismissal, then call `authenticateWithQuickConnect(QuickConnectDto(secret))`.
17. **Refresh Rate Switching Safety (`RefreshRateService.kt`)**:
    - Prefer exact integer refresh multiples (`23.976 -> 23.976/47.95/71.93/119.88`), fallback to `2.5x` (`24 -> 60Hz` pulldown). On Android 12+ (`API 31+`), check `currentMode.alternativeRefreshRates` to know whether the switch is seamless; if **non-seamless**, pause playback for **2 seconds** after switching HDMI mode so the TV finishes handshaking before video/audio starts! Always restore `window.attributes.preferredDisplayModeId = 0` on playback exit/dispose.
18. **Android TV Watch Next Artwork Proxy (`ImageProvider.kt`)**:
    - Android TV Launcher cannot pass Jellyfin `MediaBrowser` auth headers and may fail on private LAN/self-signed HTTPS URLs. Serving artwork via a local `ContentProvider` (`content://<authority>/...`) backed by `@AuthOkHttpClient` piping compressed **WebP** solves both auth and TLS cleanly.
19. **Android 12+ YouTube / SmartTube Trailer Launch (`TrailerService.kt`)**:
    - On Android 12+, `https://youtube.com/...` intents are intercepted by verified App Links (always forcing official YouTube). Using `vnd.youtube://<videoId>` allows `PackageManager.queryIntentActivities` to discover & target third-party clients like **SmartTube** or **NewPipe** stored as `ComponentName.flattenToString()`.
20. **External Player Intent Contracts (`PlayExternalPage.kt`)**:
    - Pass all standard vendor extras together (`title`, `position` [ms], `return_result = true`, `subs` / `subtitles_location`, `headers`) and parse returned stop position across `position` (Long/Int), `extra_position`, and `end_by` (`playback_completion` -> mark 100% watched) so Jellyfin resume position stays accurate even with VLC/MX/mpv/Vimu.
21. **Android 16+ Local Network Permission & PIN `FLAG_SECURE`**:
    - On Android 16+, check/request `ACCESS_LOCAL_NETWORK` before LAN UDP server discovery.
    - When a PIN-protected user is logged in, set `WindowManager.LayoutParams.FLAG_SECURE` on `MainActivity` window so Android recents thumbnails cannot leak private libraries.
22. **Seerr Image Proxy & Cookie Persistence (`SeerrService.kt`)**:
    - Check Seerr public settings for `cacheImages == true`; when enabled, rewrite TMDB image URLs through `{seerrUrl}/imageproxy/tmdb/...`. For `LOCAL`/`JELLYFIN` auth, persist the `connect.sid` session cookie securely in Room and attach via OkHttp `CookieJar`.

---

## 4. Priority Phasing Plan (Core MVP -> Full Wholphin Parity)

Each phase ships verifiable functionality on **BOTH Android TV (D-pad 10-foot)** and **Android Phone (Touch portrait/landscape)** without leaving any Wholphin feature behind.

### Phase 1: Core Foundation, Auth, Navigation & Basic Playback (MVP)
- **Deliverables**:
  - Dual-form-factor project setup (single APK/AAB with TV Leanback + Phone Touch adaptive shell, original `afterlight.stream`-inspired design system & 8 color themes, Room schema, Proto DataStore, Hilt, dual OkHttp clients, `network_security_config.xml`).
  - **Domain 1**: Multi-server switcher, LAN discovery, smart URL recommendation, version gating, multi-user switcher, Username/Password + Quick Connect login + Quick Connect authorization, Auto sign-in, Profile PIN (`FLAG_SECURE`) / Require Login, Per-user UI locale & profile language overrides.
  - **Domain 2**: Adaptive Navigation Shell (TV collapsible rail / Phone Bottom Bar + Rail), Nav Drawer pinning/reordering, Dynamic Backdrop Engine (Palette 50-LRU cache), Logos, Clock, Rating toggles, Card Customization.
  - **Domain 3 (Core)**: Home screen with default rows (`ContinueWatching`, `NextUp`, `ContinueWatchingCombined`, `RecentlyAdded`) + `HomeDataService`.
  - **Domain 4 (Core)**: Movies & TV Shows libraries (Recommended + Library tabs), basic Sort/Filter, Item Details (Movie, Series Details + Season/Episode Overview, Episode, Person).
  - **Domain 6 (Core)**: Media3/ExoPlayer playback with `DeviceProfileService`, Direct Play/Direct Stream/Transcode, Bitrate & Max Resolution selection, Track selection (`StreamChoiceService`), `TrackActivityPlaybackListener` (5s reporting), Play/Pause/Seek/Skip Forward & Back, Basic Controls (TV `PlaybackKeyHandler` + Phone touch controls & PiP).
- **Exit Criteria**: Sign in via password & Quick Connect on both TV emulator and Phone emulator; browse libraries; play Direct Play & Transcoded movies/episodes with accurate resume reporting.

### Phase 2: Full Playback Engine & Subtitle Parity
- **Deliverables**:
  - **Subtitles**: Full 13-option Subtitle Styling + Separate HDR Subtitle Style (`SubtitleSettings` + `Media3SubtitleOverride`), live **Subtitle Delay** persisted in Room (`ItemTrackModification`), **In-App Subtitle Search & Download** (with polling + `audioIndex` shift fix), `ass-media` (libass) SSA/ASS direct play & PGS direct play.
  - **Playback UX**: **Trickplay** scrubbing & prefetching + TV Seek Acceleration + 3 D-pad seek modes, **Chapters** row & overlay, **Queue** overlay, Multi-part videos, **Cinema Mode** pre-roll intros, **MediaSegments** (Intro/Outro/Commercial/Preview/Recap with Ignore/Auto/Ask), **Next Up Overlay** (`END_OF_PLAYBACK` / `DURING_CREDITS` / `NEVER` + Auto-play delay + Pass-Out Protection), Playback Speed, Video Content Scale, One-Click Pause, Skip Back on Resume.
  - **Hardware & Power**: **Refresh Rate & Resolution Switching** (seamless + 2s non-seamless settle), **Stats for Nerds** (`PlaybackDebugOverlay`), **MediaSession** (`TrustAllControllersCallback`) + WebSocket Remote Control (`ServerEventListener`), **External Player** integration (`PlayExternalPage` for VLC/MX/mpv/Vimu).
  - **Details Enrichment**: Local & Remote **Trailers** (`vnd.youtube://` + `trailerApp` picker), **Extras / Special Features**, **Theme Songs** (`ThemeSongPlayer`), **Media Management (Delete)**, full **Context Menus**.
- **Exit Criteria**: Verified ASS/PGS/SRT playback with live offset & OpenSubtitles download, MediaSegments auto/ask skip, Next Up during credits, Trickplay scrubbing, External Player return-position sync, and WebSocket remote pause/seek on TV & Phone.

### Phase 3: Full Home Editor, Library Depth & Search
- **Deliverables**:
  - **Home Page Editor (`HomeSettingsPage`)**: All 15 `HomeRowConfig` types (incl. `Suggestions` via `SuggestionsWorker`, `ByParent`, `GetItems`, `CustomEndpoint`), Presets, Per-row `HomeRowViewOptions`, all 5 sync sources (`LOCAL`, `SERVER_PROFILE`, `PLUGIN`, `WEB_CONFIG`, `DEFAULT`), Remove from Next Up + Manager (`LatestNextUpWorker`).
  - **Full Library Power**: All 9 filter facets (`FilterOptionCache`), all 16 sort options, A–Z Quick Jump Bar, Random Item button, Per-library `ViewOptions` (`GRID`/`LIST`/`DENSE_LIST`, columns, spacing, aspect ratio, image type), Remembered Tabs, Collections (`separateTypes`), Full Playlist creation/reordering/removal, Genres/Studios pages, 15-tab Favorites Hub.
  - **Search & Voice Search**: 15-type Jellyfin search, Grouped vs Combined mode, client-side `SearchRelevance`, per-type exclusions, `VoiceInputManager` (`SpeechRecognizer` + RMS meter + 8s fallback).
- **Exit Criteria**: Customize Home layout on Phone, verify `SERVER_PROFILE` syncs layout onto TV; filter/sort/A–Z jump large library; create & reorder playlist; complete voice search on TV & Phone.

### Phase 4: Live TV / DVR, Music & Photos Slideshow
- **Deliverables**:
  - **Domain 7 (Live TV & DVR)**: 48h EPG grid (10-channel fast init + 100-channel rolling window + gap filling), 4 Live TV guide preferences (header, favorites first, recently watched, 4-category color coding), Program Dialog, Watch Live, Single & Series DVR Timers, DVR Schedule tab, Recording Folders.
  - **Domain 8 (Music)**: Music library tabs (Recommended, Albums, Artists with Artist/AlbumArtist toggle, Genres, Songs), `MusicService` (Foreground `MediaSessionService` on Phone + `NowPlayingPage`/Overlay + 2h auto-hide nav item), Queue + **Instant Mix** (200), **Synced Lyrics** (150ms polling + tap-to-seek + offset), **96-bar Audio Visualizer**, Rotating Artist/Song Backdrops + 4 Music display toggles.
  - **Domain 9 (Photos & Home Videos)**: High-res photo viewer (`getDownloadUrl`), prev/next Coil prefetch, looping slideshow timer, inline home video playback (`slideshowPlayVideos`), real-time `VideoFilter` color & rotation sliders persisted in Room (`PlaybackEffectDao`) — also wired into Media3 `GlEffect` for video playback.
- **Exit Criteria**: Tune Live TV & schedule/cancel DVR timer; play Music queue with synced lyrics, visualizer, and Phone background notification; run mixed Photo/Video slideshow with saved color filters.

### Phase 5: Seerr Discover & System Integrations (Watch Next, Screensaver, Intents)
- **Deliverables**:
  - **Domain 11 (Seerr / Jellyseerr)**: OpenAPI `SeerrApiClient`, all 4 auth paths (`API_KEY`, `LOCAL`, `JELLYFIN`, Companion Plugin auto-sync), 5-tab `DiscoverPage` (Discover, Requests, Search, Movies, TV), `DiscoverFilter`, Discover Movie/Series/Person pages (RT scores, Trailers, Cast, Similar, Go to Jellyfin), Request & 4K Request (season picker, PUT updates, Advanced Radarr/Sonarr Server/Profile/Root Folder picker, Cancel, Blocklist), TMDB image proxy, cross-integration into Jellyfin Details & Person pages.
  - **Domain 12 (Android TV Integration & Intents)**: `TvProviderWorker` (Watch Next + Recently Added Preview Channel, guarded by `FEATURE_LEANBACK`), `ImageProvider` WebP `ContentProvider` proxy, Deep-link Intents (`VIEW`, `SEARCH`, `PLAYBACK` with `serverId`/`userId`/`itemId`/`query`/`position`/`shuffle`).
  - **Domain 13 (Ambient Screensaver)**: In-app idle `AppScreensaver` + Android OS `DreamService` (`WholphinDreamService`), Ken Burns animation, 2s crossfade, Logo/Title, Clock, Age rating & Item type filters, Screen Dimming overlay, Start Now button.
- **Exit Criteria**: Request & cancel a 4K TV season via Seerr; verify Android TV Watch Next & Preview Channel artwork loads over LAN via `ImageProvider`; trigger both in-app and OS `DreamService` screensaver; launch direct playback via ADB deep-link intent.

### Phase 6: MPV Backend, Native Extensions, HDR Bitstream Filters & Diagnostics
- **Deliverables**:
  - **MPV & Native Extensions**: Optional prebuilt AAR integration (`wholphin-mpv`, `decoder-ffmpeg`, `decoder-av1`) with compile-safe `:mpv-stub` fallback, `MpvPlayer` (`SimpleBasePlayer`), `PREFER_MPV` auto-routing, MPV hardware decoding / `gpu-next` / editable `mpv.conf`, `applyToMpv` subtitle parity.
  - **ExoPlayer Advanced & Experimental**: Per-HDR-format overrides (HDR10, HDR10+, DV P5/P7/P8), AVC/HEVC level overrides, `KnownDefects` Fire TV workarounds, Experimental screen (Video Tunneling, Prefer DV over HDR10+ `Hdr10PlusMaskingFilter`, Convert DV Profile 7 -> 8.1 `DolbyVisionProfile7Filter`, Direct Play Invalid DV, Prefer AC3 Surround, Disable Audio Offload).
  - **Domain 14 (Diagnostics, Companion Plugin & Updater)**: `DebugPage` (extensions, audio sink, display modes, HDR matrix, prefs, Room DB, 500-line live Logcat viewer), `ServerReportService` (`Send App Logs` + `Send Media Info Log`), ACRA crash reporting to Jellyfin server, Companion Server Plugin (`/wholphin/*`), GitHub Self-Updater (`UpdateChecker` + Markdown release notes, non-store flavors), AboutLibraries OSS Licenses.
- **Exit Criteria**: Full regression matrix passing across ExoPlayer, FFmpeg, AV1, libass, MPV, and External Player; DV P7/HDR10+ filters verified; server log upload & Debug Page live logcat verified; 100% Wholphin Settings checklist verified across TV & Phone.
