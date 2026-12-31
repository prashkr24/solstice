# Solstice — UX & Design System Specification
**Unified Android TV (10-Foot) & Android Phone/Tablet Jellyfin Client**  
*Inspired by [afterlight.stream](https://afterlight.stream/) · Engineered for Full Wholphin Feature Parity*

---

## 1. Visual & UX Teardown of `afterlight.stream`

Our direct inspection of the live desktop (`1920×1080`), mobile (`390×844`), dark/light modes, and source stylesheets (`styles.css`, `stage.css`, `assets/controls/buttons.css`, `mark.svg`, `app.js`) reveals a deeply cohesive design language that balances **dark-room cinematic restraint** with **joyful, luminous accents**.

### 1.1 Layout Grammar & Spatial Rhythm
- **Edge-to-Edge Stage + Centered Editorial Grid:** The Hero spans `100vw` full-bleed with zero rounded corners in the modern Panoramic Stage (`stage.css`), seamlessly melting into the page background (`#0B0C0E`), while the catalog below sits in a breathable centered container (`max-width: 1680px`, fluid side gutters `clamp(24px, 4.55vw, 110px)`).
- **Subtle Peripheral Depth (`.orbitAmbient`):** On wide viewports, softly tilted, low-opacity (`0.5` dark / `0.34` light) masked poster silhouettes peek out along the extreme left/right gutters (`linear-gradient(90deg, #000 0%, #0007 5%, #0001 21%, ...)`), giving the living-room canvas alive, cinematic depth without distracting from primary focus areas.
- **Spatial 2D Keyboard Navigation Built-In:** `app.js` already wires directional `ArrowUp / ArrowDown / ArrowLeft / ArrowRight` spatial traversal across `#grid`, `#tools`, `.thumbs`, and `.strip`—proving the layout geometry translates natively to Android TV D-pad ergonomics.

### 1.2 Hero & Backdrop Choreography
- **Asymmetric Panoramic Framing (TV / Desktop):**
  - Backdrop artwork occupies the right `84%` (`left: 16%`) with a soft left alpha feather (`mask-image: linear-gradient(to right, transparent, #000 38%)`) and subject-aware focal positioning (`object-position: center 36%`).
  - **Triple-Layer Atmospheric Scrim:**
    1. Top-to-bottom vertical scrim (`#07080AD9` at `0%` → transparent at `38%` → `#0B0C0EE8` at `95%` → solid `--bg`) so floating nav chrome and lower sections melt cleanly.
    2. Left-to-right reading gradient (`#090A0D` at `0%` → `#0B0C0ECF` at `18%` → `#0B0C0E57` at `39%` → transparent at `63%`) creating a high-contrast stage for metadata without boxing it inside a heavy card.
    3. Subtle radial spotlight vignette (`ellipse at 68% 53%`) pulling the eye to the artwork.
- **Mobile Vertical Framing (`≤ 660px`):** Backdrop shifts to top `78%` full-width (`mask-image: linear-gradient(#000 65%, transparent)`), ClearLogo centers over the lower melt, synopsis hides to preserve vertical scan speed, and CTA pills + thumbnail reel center cleanly above the fold.
- **ClearLogo Supremacy:** Uses transparent title ClearLogos (`width: clamp(280px, 28vw, 505px); height: clamp(113px, 9vw, 162px)`) with soft `drop-shadow(0 3px 14px #0005)` instead of generic text headers; gracefully falls back to tight-tracked heavy display type (`-0.055em`) when ClearLogo is absent.
- **Editorial Eyebrow & Beam Motif:** A 5-bar graphic projector/equalizer motif (`.beam`) in primary accent precedes uppercase wide-tracked Space Grotesk labels (`SPOTLIGHT`, `FREE CINEMA`, `letter-spacing: 0.18em`).
- **Hero Action Row:**
  - Primary CTA: Pill-shaped (`30px` radius, `49px` height), vivid electric accent fill (`#D2FC58`) with deep dark ink (`#151A09`), inner top highlight (`inset 0 1px #FFF5`), bold `800` weight.
  - Secondary CTA: Translucent frosted glass pill (`#FFFFFF16`, `1px` border `#FFFFFF21`, `backdrop-filter: blur(14px)`).
  - Tertiary Bookmark/My List: Matching circular `49px` glass icon button.
- **Filmstrip Thumbnail Reel (Bottom-Right):**
  - 6 landscape (`1.46` aspect ratio, `9px` radius) preview thumbnails with a `2px` accent outline (`3px` offset) and a `3px` bottom progress bar animating across the `14s` auto-advance window.
  - Tabular-numeral counter (`01 / 06` with skewed hairline slash) and a circular glass Play/Pause button featuring a bespoke **2-polygon CSS morph** (`420ms cubic-bezier(0.4, 0, 0.2, 1)`) smoothly opening the play triangle into pause bars.

### 1.3 Multi-Hue Joyful Discovery Tiles (`#tools`)
One of Afterlight's smartest UX moves: the global chrome stays sleek so posters pop, while a horizontal 6-tile strip right below the Hero injects **vibrant jewel-toned warmth**:
- Rounded `17px` cards (`72px` height desktop / `56px` mobile) with a `125deg` corner color wash (`color-mix(in srgb, var(--hue) 8%, var(--btn))` → `var(--btn)` at `77%`) and `1px` border that brightens to `50%` `--hue` on focus/hover.
- Six joyful hues: Lime `#C8FA49`, Periwinkle `#A7A4FE`, Aurora Cyan `#38E5DB`, Coral Rose `#FF7F97`, Tangerine `#FFAB54`, Electric Orchid `#C87DFF`.
- Glowing illustrated icon badges that playfully tilt and scale (`rotate(-17deg) scale(1.16)` / `rotate(28deg) scale(1.13)`) over `650ms` deceleration curves on hover/focus.

### 1.4 Card Ratios, Overlays & Catalog Controls
- **Poster Cards (`2:3` ratio, `15px` radius):** 6 columns on desktop (`1920px`), 5 at `1080px`, 4 at `920px`, 3 on mid-mobile, 2 on compact phone (`≤ 480px`).
- **Glass Rim & Micro-Badges:** Every poster carries an inner `1px` hairline (`#FFFFFF0F`) so dark artwork never bleeds into the canvas; top-left frosted star badge (`#090B0DD4`, `blur(12px)`), top-right circular quick-bookmark (`33px`), bottom `4px` progress bar (`var(--accent)` over `#FFFFFF60`), and clean 2-line caption below (bold title + dimmed `Year · Type · Runtime`).
- **Section Header & Pill Toolbar:** Tight-tracked editorial title (`The collection.`) with muted count (`161,353 titles`), pulsing red live badge (`• TV` with `radioPulse` sonar ring animation on Watch Free), search pill with `/` shortcut hint, quick type filter pills (active pill turns solid accent with dark ink), and rounded filter dropdown chips (`Genre`, `Year`, `Rating`, `Runtime`, `Sort`).

### 1.5 Navigation Chrome & Motion DNA
- **Top Bar (`#top`, `82px` desktop / `61px` mobile):** Fully transparent over the Hero; smoothly transitions (`280ms`) on scroll to frosted dark glass (`#0B0C0EEA`, `blur(26px) saturate(140%)`, `1px` bottom hairline). Active nav tab pill gets glass fill + glowing `6px` accent indicator dot.
- **Mobile Bottom Bar (`#mobileNav`):** Fixed translucent frosted bottom navigation (`blur(24px) saturate(140%)`, `1px` top border, safe-area inset aware), accent icon + label for active destination.
- **Motion Curves:**
  - `--out`: `cubic-bezier(0.05, 0.7, 0.1, 1)` — snappy spring-out deceleration for card lifts (`-5px`), artwork zoom (`1.056x`), modal entrances, and focus transitions.
  - `--ease`: `cubic-bezier(0.2, 0, 0, 1)` — smooth standard curve for background/scrim/color morphs.
  - Press compression: `translateY(1px) scale(0.975)` in `100ms` for crisp tactile feedback.
  - Full `prefers-reduced-motion` support disabling non-essential motion.

---

## 2. App Name & Brand Proposals

All three candidates were verified free of conflicts with existing Android Jellyfin clients (`Findroid`, `Finamp`, `Fladder`, `Wholphin`, `Streamyfin`, `Swiftfin`, `Lumora`, `Afterglow`).

| Rank | Display Name | Repo Slug | Android App ID | Personality & Brand Rationale |
| :--- | :--- | :--- | :--- | :--- |
| **#1 Top Pick** | **Solstice** | `solstice` | `app.solstice.jellyfin` | Radiant, joyful, evocative of vivid horizon light and shifting cinema atmosphere. Two crisp syllables, effortless to say on TV voice search, naturally anchors our lively luminous theme presets (Electric Afterlight, Coral Sunset, Aurora Cyan, Emerald Cinema, Golden Marquee). |
| **#2** | **Matinee** | `matinee` | `app.matinee.jellyfin` | Pure warm theater excitement—evokes stepping into a bright cinema for an afternoon screening. Immediately signals film & TV joy without feeling cold or technical. |
| **#3** | **Cinelume** | `cinelume` | `app.cinelume.jellyfin` | Portmanteau of *Cinema* + *Lumen*. Luminous, sleek, flagship hardware-player aura that directly links film playback with ambient backdrop lighting. |

### Recommended Brand Identity: **Solstice**
- **Emblem Mark:** A radiant horizon disc sliced cleanly by projector scanlines / light rays with a subtle angled play aperture (echoing `afterlight.stream`'s luminous segmented sun mark), rendered in a vibrant vertical gradient matching the active theme preset (default `#F2FF9E → #D4FF52 → #8CE026`).
- **Wordmark:** Lowercase **`solstice`** set in `Space Grotesk Bold` (`-0.06em` tight tracking), clean and architectural on both 10-foot TV headers and mobile splash screens.
- **Android TV Launcher Banner (`320×180dp`):** Rich obsidian midnight backdrop (`#0A0B0F`) with soft radial horizon glow in Electric Chartreuse (`#D4FF52` at `28%`) + Aurora Mint (`#5EEAD4` at `16%`), centered luminous emblem + crisp white wordmark.

---

## 3. Lively Color Palette & Design Tokens

To feel **inviting, cinema-rich, and joyful** (never flat, muddy gray, or eye-straining neon), Solstice uses a **Deep Midnight Obsidian base** (`#0A0B0F` with subtle cool-indigo warmth instead of dead neutral `#121212`), layered translucent glass elevation tiers, **5 lively curated color presets**, an optional **OLED True-Black canvas**, **6 joyful quick-tile accents**, and **Dynamic Backdrop Ambient Glow**.

### 3.1 Core Surface Elevation & Semantic Tokens (Dark Cinema Default)
All token pairs are mathematically verified against **WCAG 2.1**.

| Token Name | Hex (`0xFF...`) | Role | Verified Contrast |
| :--- | :--- | :--- | :--- |
| `background` | `#0A0B0F` | Primary obsidian cinema canvas | Base |
| `surface` | `#12141B` | Elevated structural surface (sheets, rail, dialogs) | — |
| `surfaceContainerLow` | `#161922` | Resting card & input wells | — |
| `surfaceContainer` | `#1C202B` | Interactive chips, resting buttons, filter pills | — |
| `surfaceContainerHigh` | `#242938` | Focused/hovered neutral containers, dropdowns | — |
| `surfaceContainerHighest` | `#2E3447` | Pressed controls, active badges, slider tracks | — |
| `scrimGlass` | `#0B0D14E6` (90%) | Scrolled top bar, mobile floating nav, OSD glass | — |
| `glassFill` | `#FFFFFF1A` (10%) | Translucent buttons over hero artwork | — |
| `glassBorder` | `#FFFFFF24` (14%) | 1dp glass rim light & poster inner border (`#FFFFFF14`) | — |
| `onBackground` | `#F7F8FA` | Primary hero/headline typography | **18.51:1 (AAA)** on `background` |
| `onSurface` | `#F3F4F8` | Card titles, primary labels, settings text | **16.74:1 (AAA)** on `surface`, **14.80:1 (AAA)** on `surfaceContainer` |
| `onSurfaceVariant` | `#B4B9C9` | Secondary metadata (year, runtime, episode subtext) | **10.04:1 (AAA)** on `background`, **8.31:1 (AAA)** on `surfaceContainer` |
| `outline` | `#4A5168` | Unfocused field borders, dividers | — |
| `outlineVariant` | `#2B3042` | Subtle hairline separators (lists, EPG grid) | — |
| `error` / `onError` | `#FF6B7A` / `#2A050A` | Playback errors, destructive actions, failed requests | **6.69:1 (AA)** on `surface` / **6.79:1 (AA)** |
| `success` | `#4CE69A` | Watched check, Direct Play badge, Available status | **11.47:1 (AAA)** on `surface` |
| `warning` | `#FFC44D` | Star ratings, Transcode indicator, Pending request | **11.61:1 (AAA)** on `surface` |
| `liveRed` | `#FF4D58` | Pulsing Live TV / Recording dot & On-Air badge | **6.05:1 (AA)** on `background` |

> **Optional OLED True-Black Canvas Mode:** Users on OLED TVs & phones can enable **True Black** in Appearance Settings, shifting `background` → `#000000`, `surface` → `#0A0B0F`, `surfaceContainerLow` → `#11131A` while preserving all contrast ratios and focus halos.

### 3.2 Five Lively Theme Presets (Complete Compose `ColorScheme` Tokens)
Every preset passes **WCAG AA/AAA** on every foreground/background combination (tested `5.81:1` to `17.07:1`):

| Token | 1. **Electric Afterlight** *(Default)* | 2. **Coral Sunset** | 3. **Aurora Cyan** | 4. **Emerald Cinema** | 5. **Golden Marquee** *(Classic)* |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `primary` | `#D4FF52` *(17.07:1 AAA)* | `#FF6B5B` *(7.03:1 AAA)* | `#38E8E1` *(12.92:1 AAA)* | `#34E89E` *(12.35:1 AAA)* | `#FFC44D` *(12.41:1 AAA)* |
| `onPrimary` | `#131A04` *(15.48:1 AAA)* | `#240603` *(6.81:1 AA)* | `#031F1E` *(11.32:1 AAA)* | `#032114` *(10.70:1 AAA)* | `#211500` *(11.31:1 AAA)* |
| `primaryContainer` | `#293809` | `#4A1812` | `#0A3A3A` | `#0B3B27` | `#422C06` |
| `onPrimaryContainer` | `#E6FF94` *(11.48:1 AAA)* | `#FFD2CC` *(10.72:1 AAA)* | `#AEFAF7` *(10.61:1 AAA)* | `#B2FCE0` *(10.72:1 AAA)* | `#FFE8B8` *(10.97:1 AAA)* |
| `secondary` | `#5EEAD4` *(13.30:1 AAA)* | `#FFB84D` *(11.44:1 AAA)* | `#B28DFF` *(7.63:1 AAA)* | `#FFD166` *(13.64:1 AAA)* | `#FF7E6B` *(7.91:1 AAA)* |
| `onSecondary` | `#05221E` *(11.32:1 AAA)* | `#261500` *(10.27:1 AAA)* | `#190838` *(7.19:1 AAA)* | `#241900` *(12.00:1 AAA)* | `#240804` *(7.60:1 AAA)* |
| `secondaryContainer` | `#103733` | `#452A07` | `#2D1C59` | `#423108` | `#471A14` |
| `onSecondaryContainer` | `#A7F7EB` | `#FFE2B3` | `#E4D7FF` | `#FFF0C2` | `#FFD6D0` |
| `tertiary` | `#A78BFA` *(7.23:1 AAA)* | `#F472B6` *(7.43:1 AAA)* | `#60A5FA` *(7.74:1 AAA)* | `#5CE1E6` *(12.52:1 AAA)* | `#7DD3FC` *(11.80:1 AAA)* |
| `onTertiary` | `#180B3B` *(6.71:1 AA)* | `#2B0619` *(6.94:1 AA)* | `#061933` *(6.91:1 AA)* | `#032022` *(10.84:1 AAA)* | `#041E2B` *(10.28:1 AAA)* |
| `tertiaryContainer` | `#2B1E57` | `#4B1433` | `#132E57` | `#0D393D` | `#10374D` |
| `onTertiaryContainer` | `#DDD6FE` | `#FBCFE8` | `#CFE4FF` | `#C2F7F9` | `#D4F1FF` |
| `focusRing` | `#D4FF52` | `#FF7E6B` | `#38E8E1` | `#34E89E` | `#FFC44D` |
| `focusGlow` | `#D4FF5259` (35%) | `#FF6B5B59` (35%) | `#38E8E159` (35%) | `#34E89E59` (35%) | `#FFC44D59` (35%) |

### 3.3 Joyful Discovery & Hub Tile Palette (`SolsticeTileHues`)
Directly inspired by `afterlight.stream`'s luminous color-tinted hub row (`125°` linear gradient from `hue @ 12%` to `surfaceContainerLow @ 100%`, border `hue @ 48%` on focus):
- **Random / Surprise Me:** Electric Lime `#C8FA49`
- **Continue / Tonight:** Periwinkle Violet `#A7A4FE`
- **Collections / Universes:** Aurora Cyan `#38E5DB`
- **Favorites / My List:** Coral Rose `#FF7F97`
- **Live TV / EPG Guide:** Warm Tangerine `#FFAB54`
- **Discover / Seerr Requests:** Electric Orchid `#C87DFF`

### 3.4 Dynamic Backdrop Ambient Glow Engine
- **Extraction:** When a Hero slide changes, a Detail page opens, or a TV user pauses on a featured card for `> 220ms`, extract a single vibrant color via AndroidX `Palette` (`vibrantSwatch ?: lightVibrantSwatch ?: dominantSwatch`) from the low-res (`160px`) cached bitmap (or Jellyfin BlurHash center sample for zero-latency preview).
- **Chroma Clamping (Never Muddy, Never Neon-Washout):** Convert to HSL and clamp Saturation to `0.55..0.82` and Lightness to `0.42..0.58`.
- **Rendering:** Animate smoothly over `650ms` (`tween(650, easing = FastOutSlowInEasing)`) into a large radial top-right ambient wash (`alpha = 0.18f` on Home Hero, `0.22f` on Item Detail & Music Now Playing, `0.0f` during active video playback) drawn behind content—never tinting body text or dimming focus rings. Users can toggle **Ambient Backdrop Glow** On/Off in Settings.

### 3.5 High-Visibility TV Focus Ring & Halo Styling
At 3 meters (10 feet), subtle 1dp borders disappear. Solstice enforces an unmistakable, luminous, tactile focus treatment across all TV focusables:
- **Poster / Landscape Cards:**
  - Scale up `1.06f` (`tween(220, CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))`) with `zIndex(10f)` so adjacent cards never clip it.
  - **Double-Layer Focus Ring:** `2.5.dp` crisp outer stroke in `focusRing` (`primary`) separated by a `2.dp` dark gap (`background`) + subtle outer ambient halo (`shadowElevation = 16.dp`, `ambientColor = focusRing`, `spotColor = focusRing` on API 28+, or custom `drawBehind` radial glow).
  - Caption title shifts from `onSurface` → `primary` (`150ms`) and elevates subtly.
- **Primary / Pill Buttons:** Focused pill scales `1.04f`, fills solid `primary` with `onPrimary` ink (or receives `2.5.dp` `primary` ring + elevated glass fill `#FFFFFF2B` for secondary glass buttons), ensuring instant figure-ground clarity.
- **Top Nav Tabs:** Active route shows glowing `6.dp` `primary` dot + translucent pill; focused nav item displays crisp `2.dp` `primary` pill outline + `100%` text opacity.

### 3.6 Compose Token Implementation Blueprint (`:core:designsystem`)
```kotlin
@Immutable
data class SolsticeExtendedColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val scrimHeroStart: Color,
    val scrimHeroBottom: Color,
    val focusRing: Color,
    val focusGlow: Color,
    val success: Color,
    val warning: Color,
    val liveRed: Color,
    val ambientGlow: Color,
    val tileLime: Color = Color(0xFFC8FA49),
    val tileViolet: Color = Color(0xFFA7A4FE),
    val tileCyan: Color = Color(0xFF38E5DB),
    val tileRose: Color = Color(0xFFFF7F97),
    val tileTangerine: Color = Color(0xFFFFAB54),
    val tileOrchid: Color = Color(0xFFC87DFF),
)
```

---

## 4. Typography Scale (10-Foot TV vs. Mobile)

Directly adopting `afterlight.stream`'s crisp editorial font pairing (bundled as `.ttf`/variable fonts in `res/font/` for zero system-font drift):
- **Display & Brand / Tabular Numerals:** **`Space Grotesk`** (Bold `700`, Medium `500`) — geometric personality for Brand wordmark, Hero eyebrows, numeric ratings, timestamps, slide counters (`01 / 06`), EPG time rulers, and Stats for Nerds (`fontFeatureSettings = "tnum"`).
- **UI Body, Headlines & Captions:** **`Manrope`** (ExtraBold `800`, Bold `700`, SemiBold `600`, Medium `500`) — ultra-legible humanist-geometric clarity on both high-DPI OLED phones and 1080p/4K living-room TVs.

### 4.1 Dual-Scale Typography Specification
*(TV assumes `1920×1080` logical `960×540dp` at `2.0x` density viewed from 3m; minimum TV body/caption is **12sp**, never below 12sp, with high-priority labels `14–16sp`.)*

| Role (`MaterialTheme.typography`) | Font Family & Weight | TV (10-Foot) Size / Line / Tracking | Phone / Tablet Size / Line / Tracking | Usage |
| :--- | :--- | :--- | :--- | :--- |
| `displayLarge` | Manrope ExtraBold `800` | `40sp` / `44sp` / `-0.05em` | `32sp` / `36sp` / `-0.05em` | Hero fallback title (when no ClearLogo), Onboarding hero |
| `displayMedium` | Manrope ExtraBold `800` | `32sp` / `36sp` / `-0.05em` | `26sp` / `30sp` / `-0.045em` | Item Detail title, Library page header (`The collection.`) |
| `headlineMedium` | Manrope Bold `700` | `22sp` / `28sp` / `-0.03em` | `20sp` / `26sp` / `-0.03em` | Home row / Hub titles (`Continue Watching`, `Next Up`) |
| `titleLarge` | Manrope Bold `700` | `18sp` / `24sp` / `-0.025em` | `18sp` / `24sp` / `-0.025em` | Dialog/Sheet headers, Player overlay title, Hub tile label |
| `titleMedium` | Manrope Bold `700` | `15sp` / `20sp` / `-0.02em` | `15sp` / `20sp` / `-0.02em` | Poster card title, Episode title, Settings item title |
| `titleSmall` | Manrope SemiBold `600` | `14sp` / `18sp` / `-0.015em` | `13sp` / `18sp` / `-0.015em` | Nav tab labels, Filter chips, Primary CTA buttons |
| `bodyLarge` | Manrope Medium `500` | `15sp` / `23sp` / `-0.005em` | `15sp` / `22sp` / `0em` | Hero & Detail synopsis (max 2 lines Hero, 4 lines Detail) |
| `bodyMedium` | Manrope Medium `500` | `14sp` / `20sp` / `0em` | `13sp` / `19sp` / `0em` | Episode overview, Settings descriptions, EPG details |
| `labelLarge` | Space Grotesk Bold `700` | `14sp` / `18sp` / `+0.01em` (`tnum`) | `13sp` / `18sp` / `+0.01em` (`tnum`) | Ratings (`★ 8.7`), Player timecode, EPG clock, Year/Runtime |
| `labelMedium` | Manrope SemiBold `600` | `12sp` / `16sp` / `0em` | `12sp` / `16sp` / `0em` | Card sub-caption (`2024 · Movie · 2h 49m`), Tech badges (`4K DV`) |
| `labelSmall` | Space Grotesk Bold `700` | `12sp` / `14sp` / `+0.16em` | `11sp` / `14sp` / `+0.16em` | Uppercase eyebrows (`SPOTLIGHT`, `CONTINUE WATCHING`, `UP NEXT`) |

---

## 5. TV 10-Foot Ergonomics & D-Pad Navigation Spec

Designed from the ground up so a family member with a basic 5-way TV remote never hits a dead end, loses focus, or gets confused.

### 5.1 Overscan Safe Area & Spatial Grid
- **Safe Margins:** Every full-bleed viewport reserves `48.dp` horizontal (`start`/`end`) and `27.dp` vertical (`top`/`bottom`) safe padding for interactive elements (standard 5% overscan safe zone on `960×540dp`).
- **Full-Bleed Bleed-Through:** Hero backdrop art and horizontal `LazyRow` edge posters bleed seamlessly into the margins (`contentPadding = PaddingValues(horizontal = 48.dp)`), while the focused item always remains comfortably inside the safe zone.

### 5.2 Navigation Architecture: Glass Top Pill Bar (Primary) + Contextual Rail
Matching `afterlight.stream`'s iconic airy silhouette—so the entire `960dp` width belongs to cinema artwork:
- **Floating Glass Top Bar (`64.dp` height, inset `27.dp` top / `48.dp` horizontal):**
  - Left: **Solstice** logo mark + wordmark.
  - Center: Pill destination tabs — **`Home` · `Libraries` (or pinned top libraries: `Movies`, `TV Shows`, `Music`) · `Live TV` · `Discover` · `Favorites`**. Active pill carries frosted surface + glowing `6.dp` `primary` dot.
  - Right: Compact circular icon pills — **Search** (magnifier), **User Avatar** (quick profile/server switch), **Settings** (gear).
  - **Scroll Morph:** Transparent over the Hero top scrim; transitions smoothly to frosted dark glass (`scrimGlass` + hairline border) when scrolled down into shelves.
- **Optional Side Navigation Rail Mode (Setting):** Power users migrating from Wholphin/Plex can toggle **Navigation Style: Top Glass Pill (Default) / Collapsible Side Rail** in Appearance Settings. Both share identical ViewModel navigation state.

### 5.3 Zero Focus Traps & Predictable Focus Restoration
Every screen MUST obey five strict Compose TV focus laws:
1. **Explicit Entry Focus (`FocusRequester`):** Every screen defines a deterministic initial focus target (e.g., Hero `Watch Now` CTA on Home, first grid poster on Library, `Play/Resume` CTA on Item Details, `Search Input` on Search).
2. **`focusRestorer()` on Every Container:** All top tabs, discovery tiles, horizontal `LazyRow` shelves, vertical `LazyColumn`/`LazyVerticalGrid` feeds, and season/episode lists wrap their items in `Modifier.focusRestorer()` + save last focused item key in ViewModel/rememberSaveable—so pressing `DPAD_UP` to the top bar and `DPAD_DOWN` back restores the exact card, and returning from Item Details restores exact scroll + focus!
3. **Zero Horizontal/Vertical Traps:**
   - At the start of a `LazyRow`, `DPAD_LEFT` stays cleanly clamped (or focuses the Side Rail if Side Rail mode is enabled); it NEVER jumps unexpectedly to a random off-screen element.
   - Pressing `DPAD_UP` from the Hero CTA focuses the **Active Top Nav Tab** (not always the first tab!).
   - Pressing `DPAD_DOWN` from any Top Nav Tab always focuses the primary content area below (`Hero CTA` on Home, `Filter Bar` on Library, `Channel/Time Grid` on EPG).
   - Modal dialogs & sheets trap focus cleanly inside the overlay (`DialogProperties`) and restore focus to the exact trigger element upon `BACK` dismissal.
4. **Pivot Scrolling (`BringIntoViewSpec`):** Vertical shelves anchor the focused row cleanly at ~`32%` from the top edge (matching Android TV pivot ergonomics) so users always see both the current row title and a preview of the next row below.
5. **No Unreachable Icon-Only Controls:** Every action reachable by touch on Phone MUST have a clear D-pad focus path OR be inside the long-press/Menu Context Sheet on TV.

### 5.4 Hardware TV Remote Keymap
| Remote Key | Browse / Grid / Detail | Video Player (OSD Hidden) | Video Player (OSD Visible) |
| :--- | :--- | :--- | :--- |
| **`DPAD_CENTER` / `ENTER`** | Open item / Activate focused control | Toggle OSD (or Play/Pause if configured) | Activate focused control |
| **Long-Press `DPAD_CENTER` / `KEYCODE_MENU`** | Open **Quick Context Sheet** (Play, Resume, Mark Watched, Favorite, Add to Playlist, Go to Series, Media Info) | Open Track/Settings Quick Drawer | Open Track/Settings Quick Drawer |
| **`DPAD_LEFT` / `DPAD_RIGHT`** | Move spatial focus | Quick Seek `-10s` / `+10s` (hold for continuous Trickplay scrub) | Move OSD focus (or scrub when timeline focused) |
| **`DPAD_UP`** | Move spatial focus up | Show Full OSD + Timeline | Move focus up to top bar / chapters |
| **`DPAD_DOWN`** | Move spatial focus down | Open Quick Info / Chapters / Up Next drawer | Move focus down to action pills |
| **`KEYCODE_BACK`** | Close sheet → Scroll to Top/Nav Bar → Confirm Exit toast | Dismiss Skip/NextUp pill, or Exit Player (optional double-back confirm) | Hide OSD immediately |
| **`KEYCODE_MEDIA_PLAY_PAUSE`** | **Instant Play/Resume** focused movie/episode/channel! | Toggle Play / Pause | Toggle Play / Pause |
| **`KEYCODE_MEDIA_REWIND` / `FAST_FORWARD`** | Page-jump in EPG / Alpha Jump in Library | Step Seek `-10s / +30s` (hold accelerates) | Step Seek |
| **`KEYCODE_CHANNEL_UP` / `DOWN`** | Page Up/Down in Library & EPG | Previous / Next Live TV Channel or Chapter | Previous / Next Channel or Chapter |
| **`KEYCODE_SEARCH` / `VOICE_ASSIST`** | Open Search with Voice active | — | — |
| **`KEYCODE_INFO` / `GUIDE`** | Open Live TV EPG Guide | Toggle **Stats for Nerds** overlay | Toggle **Stats for Nerds** |

---

## 6. Android Phone & Tablet Adaptive UX Spec

Solstice detects form factor cleanly via `LocalDeviceFormFactor` (`Tv`, `PhonePortrait`, `PhoneLandscape`, `Tablet`) and adapts chrome, grids, gestures, and sheets while sharing 100% of ViewModels.

### 6.1 Ergonomics & Navigation Chrome
- **Minimum Touch Targets:** Every tappable control (buttons, bookmark icons, filter pills, scrub thumbs, bottom sheet handles, episode play buttons) is **≥ `48×48dp`**.
- **Compact Translucent Top Bar (`56.dp` + status bar inset):** Brand mark + wordmark left, quick Orbit/Live/Cast button + Search + User Avatar right. Collapses gracefully on scroll in Library/Home.
- **Floating Frosted Bottom Navigation Bar (Phone Portrait):**
  - Edge-to-edge translucent dark glass pill bar anchored above the navigation bar inset (`scrimGlass`, `1.dp` top/outer `glassBorder`, `64.dp` height, rounded `24.dp` floating capsule or full-width frosted dock).
  - 5 core tabs: **`Home` · `Libraries` · `Live TV` · `Discover` · `Profile/More`** (auto-hides Live TV or Discover tab if server/user doesn't have Live TV or Seerr configured, keeping 3–5 crisp tabs!).
- **Tablet & Foldable Adaptive Layout (`≥ 600dp` width):**
  - Switches bottom nav bar to a sleek **Navigation Rail** on the start edge.
  - Item Details renders a **2-pane panoramic layout** (backdrop + poster + synopsis left, seasons/episodes/cast right).
  - Settings renders a permanent **List-Detail 2-pane split**.
  - Grid dynamically scales columns (`2` compact phone portrait → `3` large phone / small tablet → `4–5` landscape tablet).

### 6.2 Phone Video Player Gesture Ergonomics
Full edge-to-edge immersive landscape (with portrait video & mini-detail scroll support too!):
- **Single Tap:** Toggle OSD controls with smooth `220ms` fade.
- **Double-Tap Left / Right Third:** Seek `-10s` / `+10s` (configurable `5s–30s`) with luminous circular ripple + cumulative counter (`+20s >>`).
- **Left Vertical Drag:** Smooth screen brightness slider with sun icon pill (`0%–100%`, overrides window brightness without altering system setting).
- **Right Vertical Drag:** Smooth media volume slider with dynamic speaker icon pill (supports optional audio boost up to `200%`).
- **Horizontal Drag Anywhere:** Live Trickplay thumbnail preview scrub with delta time (`01:14:22 (+02:15)`).
- **Press & Hold Anywhere:** Instant **`2.0×` Speed Boost** pill at top center (`2× Speed >>`), releases smoothly back to normal speed on lift.
- **Pinch In / Out:** Toggle Aspect Ratio seamlessly (`Fit` ↔ `Fill / Crop`) with subtle center pill confirmation.
- **Screen Lock Button:** Locks touch gestures (displaying a subtle unlock tap target) to prevent accidental taps while holding phone or handing to kids.
- **Picture-in-Picture (PiP):** Automatic `setAutoEnterEnabled(true)` on API 31+ when navigating Home during active playback, with MediaSession Play/Pause, `-10s`, `+10s`, and Next Episode remote actions.

### 6.3 Native Phone Patterns
- **Modal Bottom Sheets (`ModalBottomSheet`):** Used for Audio/Subtitle pickers, Filter/Sort panels, Quick Actions (long-press on any card), Quality/Bitrate switcher, and Seerr Request configuration—easy one-handed thumb reach!
- **Pull-to-Refresh:** Native themed refresh indicator (`primary` spinner on `surfaceContainerHigh`) on Home, Libraries, Live TV, and Discover.
- **Haptic Feedback:** Crisp `HapticFeedbackType.TextHandleMove` / `LongPress` on bookmark save, skip-intro trigger, double-tap seek, and roulette spin ticks.

---

## 7. Complete Screen-by-Screen UX Blueprint (Full Wholphin Parity)

Every screen below specifies both **TV (10-Foot)** and **Phone/Tablet** layouts, plus complete parity with Wholphin's feature set.

### 7.1 Onboarding, Server Discovery, Quick Connect, User Select & PIN
- **Visual Stage:** Rich obsidian canvas with animated soft radial **Solstice** horizon aura (`primary` + `secondary` slow breath), centered glass card (`480.dp` TV / full-width padded Phone) with step progress meter (directly inspired by Afterlight's `.passMeter`).
- **Step 1 — Server Connection:**
  - **Auto-Discovery:** Immediately broadcasts Jellyfin UDP (`7359`) local network discovery and displays found servers as one-click luminous tiles (Server Name + LAN IP + Jellyfin version).
  - **Manual URL Entry:** Smart input auto-handling `http://` / `https://` and default port `:8096`, with live connection test spinner, server name validation, and helpful error hints (e.g. mixed-content/HTTPS/self-signed guidance).
  - **Multi-Server Support:** Users can add/switch multiple Jellyfin servers seamlessly from both login and Profile menu.
- **Step 2 — User Selection & Authentication:**
  - **Public Users Grid:** Large circular/squircle user avatars (`96.dp` TV / `72.dp` Phone) with subtle ambient ring + `+ Manual Login` tile.
  - **Quick Connect (TV Default Hero Method):** Prominent **"Sign in with Quick Connect"** button displays an oversized `Space Grotesk` 6-digit code (`48sp` tracked wide) + QR code (on TV) + live animated polling pill ("Waiting for approval on your Jellyfin dashboard...").
  - **Password Login:** Clean password field with reveal toggle + "Remember me".
  - **Local User PIN Lock:** Optional 4–6 digit numeric PIN pad (D-pad numeric grid on TV, circular tactile keypad on Phone) to protect adult profiles or settings on shared family TVs.

### 7.2 Home Screen
- **TV Layout (Vertical Pivot Feed):**
  1. **Floating Glass Top Bar** (overlaid cleanly over hero top scrim).
  2. **Panoramic Hero Carousel (`~66%` viewport height, `~355.dp`):**
     - Cycles Featured / Latest / Next Up / Curated Spotlight items (`14s` auto-advance, pauses whenever Hero or thumbnails are focused or manually paused).
     - Left `52%`: Projector-beam Eyebrow (`SPOTLIGHT` / `CONTINUE WATCHING`) → ClearLogo → Metadata strip (`★ 8.6 · 2024 · 2h 46m · 4K DV · Sci-Fi`) → 2-line overview → Action Row (`[▶ Watch Now / Resume]` primary pill, `[ℹ Details]` glass pill, `[🔖 Favorite]` circular glass button).
     - Bottom-Right: **Filmstrip Thumbnail Reel** (5–6 landscape thumbnails + `01 / 06` counter + morphing Play/Pause toggle).
  3. **Joyful Quick Hub Strip (Optional / Toggleable in Settings):** 6 color-tinted Afterlight-style tiles (`Surprise Me`, `Live TV`, `Collections`, `Favorites`, `Discover`, `Music` — customizable!).
  4. **Continue Watching Row (Landscape `16:9` thumb/backdrop cards, `250×140.dp` TV / `220×124.dp` Phone):**
     - Displays episode still or movie backdrop, bottom `4.dp` `primary` progress bar, remaining time badge (`42m left`), episode code (`S02 · E05`), subtle center play badge on focus, and long-press menu (`Play from Beginning`, `Mark Watched`, `Go to Series`, `Remove from Continue Watching`).
  5. **Next Up Row (Landscape `16:9` cards):** Unwatched next episodes of in-progress TV shows with `NEW` / `S03 · E01` pill.
  6. **Dynamic Server & Custom Hubs (Poster `2:3` cards, `144×216.dp` TV):**
     - `Recently Added Movies`, `Recently Added Shows`, `Live TV On Now`, `My Libraries` tiles, `Favorites`, `Genres`, `Collections`, plus **Custom Pinned Hubs** (user-reorderable and hideable in Home Customization Settings, matching Wholphin's home row customization!).
- **Phone Layout:**
  - Vertical hero (`~56%` screen height) with centered ClearLogo, compact metadata, `Watch Now` + `Details` + `Bookmark` pills, horizontal snap filmstrip thumbnails, horizontally scrollable quick hub chips, followed by smooth `LazyRow` Continue Watching, Next Up, and Poster Hubs above the floating frosted Bottom Nav Bar.

### 7.3 Library Browse (Movies, TV Shows, Anime, Music, Home Videos, BoxSets, Playlists, Genres, Studios, Favorites)
- **Header & Afterlight-Inspired Toolbar:**
  - Editorial display heading (`Movies.` + `1,428 items` muted count + optional Library switcher pill).
  - **Quick Filter Pill Row:** `All` · `Unwatched` · `Favorites` · `4K / HDR` · `Collections` · `Genres` · `Studios` · `Years`. Active pill illuminates solid `primary` (`onPrimary` text).
  - **Control Chips (Right):** `Sort` (`Title A–Z`, `Date Added`, `Premiere Date`, `Community Rating`, `Critic Rating`, `Runtime`, `Random`, `Play Count`, Asc/Desc toggle), `Filter Drawer` (multi-select Genre, Official Rating/MPAA, Video Quality, Decade/Year, Features [Has Subtitles/Trailers]), and `View Mode` (`Poster Grid` / `Backdrop Grid` / `Compact List`).
- **Alpha-Jump Bar (`# A B C ... Z`):**
  - **TV:** Slim translucent vertical pill strip along the right edge (`focusable`, `DPAD_RIGHT` from rightmost column jumps directly into Alpha-Jump, or pressing `FF`/`RW` jumps letter groups!) with an oversized floating letter bubble indicator.
  - **Phone:** Right-edge draggable thumb scrub bar with haptic letter ticks and floating `primary` letter bubble.
- **Collection / Playlist / Studio / Genre Sub-Views:** Tapping a Genre, Studio, BoxSet, or Playlist opens a themed hero header banner showing item count, total runtime, `Play All` + `Shuffle` primary pills, and the filtered poster grid below.
- **Music Library & Audio Player Mode:** Artist / Album (`1:1` square artwork with `14.dp` radius) / Songs / Playlists / Genres tabs; tapping any track launches an ambient blurred-album-art **Now Playing** view + persistent **Mini-Player Bar** across the app so users can browse while listening.

### 7.4 Item Details (Movie, TV Series, Season, Episode, BoxSet, Person, Music)
- **Panoramic Stage Header (`58%` viewport TV / `46%` Phone):**
  - Full-bleed backdrop + dynamic ambient color glow + triple scrim.
  - ClearLogo (or bold `displayMedium` title) + tagline in italic muted white.
  - **Rich Metadata & Technical Badge Row:**
    - Community star rating (`★ 8.4` in `warning` gold), Rotten Tomatoes/Critic score badge if available, Year, Runtime + **Ends At** live clock (`Ends 10:42 PM`), Content Rating chip (`PG-13` / `TV-MA`).
    - Crisp glass technical pills: `4K UHD` · `Dolby Vision` / `HDR10` · `HEVC` · `TrueHD Atmos 7.1` · `CC`.
  - **Primary Action Row (One-Click Flow):**
    - Primary Pill: **`▶ Resume (42m left)`** or **`▶ Play`** (solid `primary`, initial TV focus!).
    - Secondary Glass Pills: **`Restart`** (when resumable), **`Trailer`** (plays local extra or YouTube/trailer), **`Shuffle`** (on Series/Season/BoxSet), **Version / Media Source Picker** (when multiple cuts e.g. `4K Remux` vs `1080p` exist), **Audio/Sub Pre-Select** chip, plus circular glass icon toggles for **Mark Watched (`✓`)**, **Favorite (`♥`)**, **Add to Playlist (`+`)**, and **More (`⋯` — Media Info, Refresh Metadata, Download Offline on Phone)**.
  - **Theme Song Ambient Playback:** When enabled in Settings, automatically fades in the show/movie's Jellyfin theme song at gentle volume (`35%`) with a subtle pulsing equalizer mute toggle chip in the corner; fades out smoothly on playback start or navigation away.
- **Content Sections Below the Fold:**
  - **Synopsis & Facts Block:** Full expandable overview + structured Director, Writers, Studios, Genres (all tappable/focusable chips that filter Library!).
  - **TV Series Seasons & Episodes:** Horizontal pill season tabs (`Specials`, `Season 1`, `Season 2`...) directly beneath the fold (matching Afterlight's `.seasons` pill bar) with unwatched episode count badges, followed by rich horizontal/vertical **Episode Cards** (`16:9` still thumbnail, episode number, title, runtime, progress bar, watched check, 2-line overview, and quick Play / Mark Watched actions).
  - **Extras & Special Features:** Dedicated shelf for Trailers, Behind the Scenes, Deleted Scenes, Featurettes, Interviews.
  - **Cast & Crew Strip:** Circular/portrait (`2:3` or `1:1` rounded) person cards with actor photo, name, and character role; selecting opens **Person Details** (bio, birth info, and full local-library Filmography split by Movies & TV Shows).
  - **Part of Collection / More Like This:** Horizontal `2:3` poster shelves for seamless rabbit-hole discovery.

### 7.5 Live TV & Full 2D EPG Guide
- **Top Sub-Navigation Pills:** **`On Now`** · **`TV Guide (EPG)`** · **`Channels`** · **`Recordings`** · **`Scheduled / Timers`**.
- **On Now View (Afterlight `.tvListings` Evolved):**
  - Pulsing red live dot (`#FF4D58` sonar animation) + current time.
  - 2-column TV / 1-column Phone glass cards displaying Channel Logo + Number, Program Poster/Thumb, Bold Program Title, live `primary` airing progress bar with start/end times (`8:00 PM — 9:00 PM`), **"Up Next"** line, and quick circular Tune button that turns solid `primary` on focus.
- **Full 2D Timeline EPG Guide:**
  - **Sticky Left Channel Column (`160.dp` TV / `96.dp` Phone):** Channel number, logo, favorite star badge.
  - **Sticky Top Time Ruler:** 30-minute slots (`8:00 PM`, `8:30 PM`, `9:00 PM`...) with a live vertical `primary` **Now Indicator Line** slicing cleanly down the grid.
  - **Color-Coded Program Blocks:** Subtle jewel-tinted left accent strips by genre (Movies = Coral, Sports = Emerald, News = Cyan, Kids = Violet, Series = Amber) + crisp `NEW` / `LIVE` / `REC ●` badges.
  - **TV D-Pad Navigation:** Smooth 2D grid navigation; `FF`/`RW` jumps `+2 hours / -2 hours`; `CH+`/`CH-` pages 6 channels; `BACK` snaps to "Now" or exits; pressing `OK` on a live program opens **Program Sheet** (`Tune Now`, `Record Episode`, `Record Series`, `Channel Favorite`) or tunes directly if "Instant Tune" is enabled in Settings.
  - **DVR Recordings & Series Timers:** Poster/backdrop grid of recorded shows with storage/delete controls, plus active/upcoming timer list with pre/post-padding settings and conflict badges.

### 7.6 Search & Voice Discovery
- **TV Layout:**
  - Clean full-canvas search header with giant translucent pill input (`Search movies, shows, actors, channels...`), prominent **`🎤 Voice Search`** pill (hooks Android TV `RecognizerIntent` + global TV Search provider!), and recent search chips.
  - Real-time debounced (`280ms`) results grouped into distinct horizontal rows by type: **`Movies`**, **`TV Shows`**, **`Episodes`**, **`People`**, **`Collections`**, **`Live Channels`**, **`Music`**, plus **`Discover / Request on Seerr`** row when Seerr is connected and no local copy exists!
- **Phone Layout:** Auto-focused search field with clear & voice mic buttons, recent searches list, instant type-filter chips (`All`, `Movies`, `Shows`, `People`, `Music`), and grouped vertical results.

### 7.7 Discover (Jellyseerr / Seerr Integration) + Joyful Local Discovery
- **Seerr / Jellyseerr Hub (Full Wholphin Parity):**
  - Tabs: **`Trending`** · **`Popular Movies`** · **`Popular TV`** · **`Upcoming`** · **`My Requests`**.
  - Every poster card carries a crisp frosted status badge top-right: **`Available`** (Emerald `#4CE69A`), **`Partially Available`** (Amber `#FFC44D`), **`Requested / Pending`** (Violet `#A78BFA`), or **`+ Request`** on focus.
  - **1-Click Request Modal/Sheet:** Displays backdrop, rating, overview, and lets the user pick **Server / Quality Profile** (e.g., Standard HD vs 4K), **Root Folder**, and **Specific Seasons** (for TV shows) with instant request submission + status toast!
- **Bonus Afterlight-Inspired Local Library Toys (Zero-Bloat Optional Discovery):**
  - **`Surprise Me` (Roulette Spinner):** Horizontal slot-reel poster spinner (from `afterlight.stream`'s `.rouletteWindow`!) that picks a random unwatched movie/show matching optional Genre/Runtime/Rating filters—solving living-room "what should we watch?" fatigue in 3 seconds!

### 7.8 Video Player OSD & Advanced Playback Controls
Built for **zero visual distraction during cinema playback** and **effortless 1-click access to every Wholphin power feature**:
- **Clean Translucent Chrome (`400ms` auto-hide after `4s` idle):**
  - **Top Gradient Bar:** Back button (Phone), Title + Subtitle (`S02 · E05 — Ozymandias`), Codec/HDR pill (`4K DV · Direct Play`), Clock + **`Ends at 10:42 PM`**, and quick Cast / PiP / Lock (Phone) / Stats (`ⓘ`) icons.
  - **Center Controls (Phone) / Subtle Status Indicator (TV):** Large frosted circular Play/Pause morphing button flanked by `-10s` / `+10s` (or Prev/Next Episode).
  - **Bottom Timeline & Scrubber:**
    - Full-width `6.dp` (expands to `10.dp` on focus/drag) `primary` progress bar with buffered bar underneath.
    - **Chapter Tick Marks** along the track + subtle tinted bar bands for **MediaSegments** (Intro, Recap, Commercial, Credits).
    - **Live Trickplay Thumbnail Preview Card:** Pops smoothly above the scrub thumb (`192×108.dp` rounded `12.dp` with `primary` border, timestamp, and chapter title) using Jellyfin Trickplay tile sheets!
  - **Bottom Quick-Action Strip (1-Click Pills):**
    - `⏮ Prev` · `▶/⏸` · `⏭ Next` · `💬 Subtitles` · `🔊 Audio` · `📑 Chapters` · `⚡ Speed (1.0×)` · `📐 Aspect` · `⚙ Quality & Engine` · `📊 Stats`.
- **Smart Floating Overlays (Visible Even When OSD Is Hidden):**
  - **MediaSegments Skip Pill (Bottom-Right):** Luminous frosted pill with `primary` border (`[ ⏭ Skip Intro ]`, `[ ⏭ Skip Recap ]`, `[ ⏭ Skip Commercial ]`, `[ ⏭ Skip Credits ]`), auto-focused on TV for instant single-click `DPAD_CENTER` skip, with optional animated auto-skip countdown ring (`3s` → auto-skip) configurable per segment type!
  - **Next Up Auto-Play Card (Bottom-Right during Credits):** Appears cleanly at Credits segment start (or final `30s` fallback) showing next episode thumbnail, `UP NEXT IN 10s` animated circular/linear countdown bar, **`▶ Play Now`** (primary focused), and **`Cancel`** glass pill.
- **In-Player Side Drawers (TV) / Bottom Sheets (Phone):**
  - **Audio Track Picker:** Lists language, codec (`TrueHD 7.1`, `EAC3 5.1`, `AAC Stereo`), channel layout, default/forced tags, and Direct Play vs Transcode impact.
  - **Subtitle Hub (4 Sub-Tabs):**
    1. *Track Select:* Embedded, External (SRT/ASS/PGS/VTT), Forced, or Off.
    2. *Live Timing Offset:* `-500ms / -100ms / Reset / +100ms / +500ms` stepper with live video visible behind!
    3. *Live Styling:* Font Size, Edge/Outline Style, Text Color, Background Opacity, Vertical Position—applied live to ExoPlayer/MPV!
    4. *Online Download:* Search & download remote subtitles via Jellyfin's OpenSubtitles/remote subtitle API right inside the player!
  - **Chapters Strip:** Horizontal `16:9` chapter thumbnail cards with chapter names & timestamps for instant jump.
  - **Video & Engine Settings:** Quality/Max Bitrate (`Auto / Direct Play`, `4K 80 Mbps`, `1080p 20 Mbps`, `720p 4 Mbps`, etc.), Playback Speed (`0.5×` to `2.0×`), Aspect Ratio/Zoom (`Fit`, `Fill/Crop`, `Stretch`, `16:9`, `4:3`, `21:9`), **Player Engine Toggle** (`Media3 ExoPlayer` vs `MPV / libmpv` — seamless instant reload at current timestamp), **Refresh Rate & Resolution Switch** status (`23.976 Hz matched`), Audio Night Mode / Stereo Downmix, and **Open in External Player**.
  - **Stats for Nerds HUD:** Semi-transparent floating telemetry card (top-left, `Space Grotesk` tabular mono) showing Player Engine (ExoPlayer/MPV), Play Method (Direct Play / Direct Stream / Transcode + reason), Video Codec/Resolution/FPS/HDR/Bitrate, Audio Codec/Channels/Sample Rate, Dropped Frames, Buffer Health, and Network Throughput.

### 7.9 Settings & Preferences (Complete Wholphin Parity)
- **TV Layout:** 2-pane split (`280.dp` left frosted category rail, right scrollable preference canvas with clear visual previews for Theme & Subtitle Styling).
- **Phone Layout:** Clean grouped category index list navigating to dedicated preference screens with live preview cards.
- **Complete Settings Taxonomy:**
  1. **Appearance & Theme:** Theme Preset picker with live color swatch cards (`Electric Afterlight`, `Coral Sunset`, `Aurora Cyan`, `Emerald Cinema`, `Golden Marquee`), OLED True-Black toggle, Dynamic Backdrop Ambient Glow toggle, TV Navigation Style (`Top Glass Pill` / `Side Rail`), Poster Card Density, Show Ratings/Badges toggles, Reduced Motion toggle, Home Hub Order & Visibility editor.
  2. **Playback & Engine:** Default Player Engine (`Auto` / `Media3 ExoPlayer` / `MPV (libmpv)`), Hardware Decoding mode, Max Local & Remote Bitrate, Direct Play / Transcode fallback rules, Refresh Rate Switching (`Off` / `On` / `Seamless Only`), Resolution Switching, HDR / Dolby Vision / AV1 / HEVC capability overrides, Audio Passthrough (Dolby/DTS/AC3/EAC3) & Stereo Downmix, External Player toggle, Seek Forward/Back interval (`5s–60s`), Resume threshold & Watched completion % (`85%–95%`).
  3. **Subtitles & Languages:** Preferred Audio & Subtitle languages, Subtitle Mode (`Default`, `Always`, `Only Forced`, `Smart`, `None`), Full Subtitle Styling with **live cinema preview box** (Font size, typeface, color, outline, drop shadow, background opacity, vertical offset), ASS/SSA libass rendering via MPV option.
  4. **Skip Segments & Auto-Play:** Per-segment behavior (`Auto-Skip`, `Ask / Show Button`, `Off`) for Intro, Outro/Credits, Recap, Commercial, Preview; Next Up Auto-Play toggle, Countdown duration, Play Next Episode automatically, Still Watching timeout.
  5. **Audio & Theme Media:** Play Theme Songs on Detail screens toggle + Volume slider, Theme Videos backdrop toggle, Background Audio Playback (Phone).
  6. **Live TV & DVR:** Default Guide view, Instant Tune on click, Show Channel Numbers, Recording default pre/post padding, Guide color-coding toggle.
  7. **Android TV & System Integration:** Watch Next (Home Screen Continue Watching channel) sync toggle, Global TV Voice Search indexing, Ambient Screensaver (Enable, Idle Timeout `2m–30m`, Show Clock, Show Title/Rating, Source Libraries), PiP auto-enter (Phone), Downloads & Offline Storage location/limit (Phone).
  8. **Discover (Jellyseerr / Seerr):** Server URL, API Key / Jellyfin SSO sign-in, Default Movie/TV Quality Profile, Enable Discover tab toggle.
  9. **Servers, Users & Security:** Manage Saved Servers, Switch User, Auto-Sign-In toggle, Local Profile PIN setup/change, Parental Controls indicator.
  10. **Diagnostics & About:** App Version & Build info, Clear Image/Metadata Cache, Export Debug Logs, Server Health & Playback Profile Inspector.

### 7.10 Ambient Screensaver
- **Trigger:** Activates automatically after user-configured idle timeout inside Solstice (and registers as an optional Android TV `DreamService`!).
- **Choreography:**
  - Full-bleed `100%` screen high-res fanart/backdrop from the user's own Jellyfin library (filtered by user's parental rating & chosen libraries—no spoilers or restricted content!).
  - Gentle **Ken Burns slow pan & zoom** (`scale 1.0 → 1.08` over `20s`) with `1500ms` silky cross-fade between slides.
  - Subtle bottom-left vignette hosting the title's **ClearLogo** (or title) + `Year · Genre`, and bottom-right translucent `Space Grotesk` minimalist clock (`9:42 PM`) that shifts slightly every few minutes for OLED burn-in protection.
  - Any D-pad press or screen tap dismisses cleanly back to the exact focused state (with optional `Play` shortcut directly into the displayed screensaver movie!).

---

## 8. Component Spacing, Radii & Motion Quick-Reference

| Token | TV (10-Foot) | Phone / Tablet |
| :--- | :--- | :--- |
| **Screen Safe Padding** | `48.dp` H / `27.dp` V | `16.dp` H / System Insets V |
| **Row-to-Row Vertical Gap** | `28.dp` | `24.dp` |
| **Card Horizontal Gap** | `16.dp` | `12.dp` |
| **Poster Card Aspect & Radius** | `2:3` (`144×216.dp`), `14.dp` radius | `2:3` (fluid grid), `12.dp` radius |
| **Landscape / Episode Card** | `16:9` (`252×142.dp`), `14.dp` radius | `16:9` (`224×126.dp`), `12.dp` radius |
| **Hero Primary Pill Radius** | `28.dp` (Full Pill), `44.dp` height | `28.dp` (Full Pill), `48.dp` height |
| **Filter / Nav Chip Radius** | `20.dp` Pill, `36.dp` height | `20.dp` Pill, `38.dp` height |
| **Discovery Hub Tile** | `16.dp` radius, `64.dp` height | `14.dp` radius, `54.dp` height |
| **Dialog / Sheet Corner Radius** | `22.dp` all corners | `24.dp` top corners (Bottom Sheet) |
| **Focus Scale & Timing** | `1.06f` · `220ms` `CubicBezier(0.05, 0.7, 0.1, 1)` | Press `0.975f` · `100ms` |
| **Scrim & Glow Cross-Fade** | `650ms` `FastOutSlowInEasing` | `500ms` `FastOutSlowInEasing` |

---

## 9. Reference Screenshots Captured from `afterlight.stream`

Stored in `C:\Users\prash\.gemini\antigravity\brain\bf1438a5-653f-409a-ae7c-efeee10b3770\`:
- `afterlight-hero-desktop.png` — Panoramic stage hero, glass top nav, filmstrip reel, 6 color-tinted hub tiles.
- `afterlight-hero-slide3.png` — Spotlight transition with Dune panoramic framing and active slide outline.
- `afterlight-watchfree-desktop.png` — Watch Free stage with live red `• TV` guide indicator and active tab dot.
- `afterlight-catalog-desktop.png` — Scrolled frosted glass header, editorial heading, filter pills, 6-column poster grid.
- `afterlight-shelves-desktop.png` — Poster cards with subtle peripheral floating ambient artwork in side gutters.
- `afterlight-light-catalog.png` — High-contrast light palette reference.
- `afterlight-mobile-home.png` — Mobile vertical hero, centered ClearLogo, pill CTAs, scrollable hub tiles, bottom nav.
- `afterlight-mobile-catalog.png` — Mobile 2-column poster grid with floating frosted bottom navigation bar.
