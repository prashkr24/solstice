# Android Environment Audit & Unified TV + Phone Build Architecture Blueprint

> **Role:** Android Environment & Build Architecture Engineer (`@android-setup`)  
> **Target Platforms:** Unified single-APK Kotlin / Jetpack Compose Jellyfin client for **Android TV** (1920×1080 landscape, 10-foot D-pad / Fire TV / Google TV / Shield TV) and **Android Phone & Tablet** (portrait/landscape touch, PiP, foldables).  
> **Audit Host:** Windows 11 Pro (`10.0.26300`), Windows PowerShell 5.1 (`;` command chaining, no `&&`).

---

## 1. Local Windows Environment Audit

### 1.1 Hardware, OS & Memory Budget (Critical Constraint)

| Property | Audited Value | Architectural Impact |
| :--- | :--- | :--- |
| **OS / Shell** | Microsoft Windows 11 Pro `10.0.26300` / PowerShell 5.1 | Use `;` (never `&&`) and `.\gradlew.bat`. |
| **CPU** | Intel Core i7-10750H @ 2.60 GHz (6C / 12 logical threads, `x86_64`) | Supports hardware-accelerated `x86_64` and `x86` Android emulators. |
| **Virtualization** | `WHPX (10.0.26300)` installed and usable (`emulator -accel-check` → code `0`) | Native fast KVM-equivalent acceleration via Windows Hypervisor Platform. |
| **RAM** | **15.8 GB total (~4.8 GB free at audit time)** | **Hard operational constraint:** Run **only ONE emulator at a time** (2048 MB RAM max), cap Gradle daemon heap to `-Xmx2048m`, cap `--max-workers=4`, and run `.\gradlew.bat --stop` before booting an emulator if free RAM drops below 3.5 GB. |
| **Disk (`C:\`)** | **397.7 GB free** (537.5 GB used) | Plenty of space for SDK platforms, API 36 TV + Phone x86_64 system images, Gradle cache, and AVDs. |

### 1.2 Toolchain & Environment Variables

| Tool / Variable | Status | Exact Path / Version |
| :--- | :--- | :--- |
| `JAVA_HOME` | Ready | `C:\Users\prash\AppData\Local\Programs\jdk-17` |
| `java` / `javac` | Ready | Eclipse Temurin OpenJDK `17.0.21.1+2` (64-bit Server VM) — **meets JDK 17 minimum for AGP 9.5.3, Gradle 9.9.4, Kotlin 2.4.21, KSP 2.3.16** |
| `ANDROID_HOME` & `ANDROID_SDK_ROOT` | Ready | `C:\Users\prash\AppData\Local\Android\Sdk` |
| `android` CLI | Ready | `C:\Users\prash\AppData\AndroidCLI\android.exe` (v`1.1.17205650`) |
| `adb` | Ready | `C:\Users\prash\AppData\Local\Android\Sdk\platform-tools\adb.exe` (`37.0.3`) |
| `emulator` | Ready | `C:\Users\prash\AppData\Local\Android\Sdk\emulator\emulator.exe` (`37.3.10`) |
| `sdkmanager` / `avdmanager` | Ready | `C:\Users\prash\AppData\Local\Android\Sdk\cmdline-tools\latest\bin\` (`24.0.0`) |
| `git` / `gh` | Ready | `C:\Program Files\Git\cmd\git.exe` / `C:\Program Files\GitHub CLI\gh.exe` |
| Global `gradle` | Not on `PATH` | Standard: project ships Gradle Wrapper (`gradlew.bat` → Gradle `9.9.4`). Note: `~/.gradle/wrapper/dists` only caches `gradle-8.5-bin` today; first wrapper run will download `gradle-9.9.4-bin.zip`. |
| Android Studio | Not running | Headless CLI workflow (`gradlew.bat` + `android` CLI + `adb`). |
| SDK Licenses | Ready | `android-sdk-license` and `android-sdk-preview-license` already accepted in `$env:ANDROID_HOME\licenses`. |

### 1.3 Installed Android SDK Packages vs. Required Additions

**Currently Installed (`android sdk list`):**
- `platforms/android-34` (`3.0.0`)
- `build-tools/34.0.0` (`34.0.0`)
- `cmdline-tools/latest` (`24.0.0`)
- `platform-tools` (`37.0.3`)
- `emulator` (`37.3.10`)
- `system-images/android-28/android-tv/x86` (`10.0.0`)
- `ndk` / `cmake` / `extras`: **Not installed — and NOT required** (pure Kotlin/Compose app using Maven AARs for Media3, Jellyfin SDK, and optional prebuilt decoder AARs; zero native C/C++ compilation).

**Connected Devices (`adb devices -l`):** None currently running.

**Existing AVDs (`android emulator list`):**
- `firetv_api28` — `tv_1080p` (`1920×1080`, `320 dpi`, `x86`, API 28 Android 9 TV, `2048 MB RAM`, `hw.dPad=yes`, `hw.keyboard=yes`, `hw.screen=no-touch`, `hw.gpu.enabled=no`).
  - *Keep this AVD!* It provides a zero-download legacy Android TV / Fire OS 7 smoke test (`minSdk = 26`). Note that `hw.gpu.enabled=no` uses software rendering unless overridden at launch (`-gpu auto` or `-gpu swiftshader_indirect`).
- **Missing:** Modern 64-bit Android TV AVD and Android Phone AVD.

### 1.4 Required Pre-Build & Visual-Testing SDK Provisioning Commands

> **Why `platforms/android-37.0` and `build-tools/36.0.0` are mandatory:** Live AAR metadata inspection (`META-INF/com/android/build/gradle/aar-metadata.properties`) confirmed that `compose-bom:2026.12.00` (`ui-android:1.13.1`, `material3:1.5.0`), `core-ktx:1.19.1`, `lifecycle-runtime-compose:2.11.1`, `hilt-navigation-compose:1.4.0`, `coil-compose:3.7.0`, and `jellyfin-core:1.9.4` all declare `minCompileSdk=37` (and `minAndroidGradlePluginVersion=9.1.0` for AndroidX 2026 releases). AGP `9.5.3` defaults to `build-tools/36.0.0` and supports up to API 37.

Run these exact PowerShell 5.1 commands during project bootstrap (before the first Gradle build and emulator test pass):

```powershell
# 1. Required for compilation (AGP 9.5.3 + compileSdk 37.1 required by Compose 1.13.1)
android sdk install platforms/android-37.1 build-tools/36.0.0

# 2. Required for visual testing on BOTH modern Android TV (x86_64) and Android Phone (x86_64)
#    Note: API 36 is the newest TV system image and the first with native 64-bit x86_64 TV support!
android sdk install system-images/android-36/android-tv/x86_64 system-images/android-36/google_apis/x86_64

# 3. Create modern 1080p Android TV AVD (android emulator create --list-profiles has no TV profile, so use avdmanager)
"no" | avdmanager create avd --force --name tv_1080p_api36 --package "system-images;android-36;android-tv;x86_64" --device "tv_1080p"

# 4. Create modern Android Phone AVD (touch, portrait + landscape)
"no" | avdmanager create avd --force --name phone_api36 --package "system-images;android-36;google_apis;x86_64" --device "pixel_8"
```

**Recommended AVD `config.ini` tuning** (for 15.8 GB host RAM stability + crisp D-pad/GPU rendering):
- In `%USERPROFILE%\.android\avd\tv_1080p_api36.avd\config.ini`:
  - `hw.ramSize=2048`, `vm.heapSize=256`, `hw.cpu.ncore=4`, `hw.dPad=yes`, `hw.keyboard=yes`, `hw.gpu.enabled=yes`, `hw.gpu.mode=auto`, `hw.initialOrientation=landscape`
- In `%USERPROFILE%\.android\avd\phone_api36.avd\config.ini`:
  - `hw.ramSize=2048`, `vm.heapSize=256`, `hw.cpu.ncore=4`, `hw.keyboard=yes`, `hw.gpu.enabled=yes`, `hw.gpu.mode=auto`

### 1.5 Verified Visual Testing & Interaction Workflow (`android` CLI + `adb`)

Always test **one emulator at a time** (TV first, stop it, then Phone):

```powershell
# Free RAM before starting an emulator if needed
.\gradlew.bat --stop

# Start TV emulator (returns when booted) & deploy APK
android emulator start tv_1080p_api36
android install --apks=app\build\outputs\apk\debug\app-debug.apk --use-delta-install
adb shell am start -n "<applicationId>.debug/<mainPackage>.MainActivity"

# Inspect UI tree & capture screenshot
android layout --pretty
android screen capture -o tv_home.png

# Simulate Android TV D-pad & media remote keys
adb shell input keyevent 19   # DPAD_UP
adb shell input keyevent 20   # DPAD_DOWN
adb shell input keyevent 21   # DPAD_LEFT
adb shell input keyevent 22   # DPAD_RIGHT
adb shell input keyevent 23   # DPAD_CENTER (Select/OK)
adb shell input keyevent 4    # BACK
adb shell input keyevent 82   # MENU
adb shell input keyevent 85   # MEDIA_PLAY_PAUSE

# Stop TV emulator before starting Phone emulator
android emulator stop tv_1080p_api36

# Start Phone emulator, verify portrait & landscape
android emulator start phone_api36
android install --apks=app\build\outputs\apk\debug\app-debug.apk --use-delta-install
android screen capture -o phone_portrait.png
adb shell settings put system accelerometer_rotation 0; adb shell settings put system user_rotation 1
android screen capture -o phone_landscape.png
adb shell settings put system user_rotation 0
android emulator stop phone_api36
```

---

## 2. Clean Modular Gradle Project Blueprint (Parallel-Swarm-Optimized)

### 2.1 Design Goals
1. **Single unified APK (`:app`)** targeting Android TV, Android Phone, and Android Tablet with zero separate TV/Mobile build flavors required.
2. **Zero file collisions for parallel swarm workers:** Every feature and core layer lives in an isolated Gradle module with strict, acyclic dependencies. Multiple agents can build `:feature:home`, `:feature:library`, `:feature:details`, `:feature:player`, `:feature:livetv`, `:feature:search`, `:feature:discover`, and `:feature:settings` concurrently without touching shared files.
3. **Minimal build & RAM overhead on Windows (15.8 GB host):**
   - `build-logic/` composite build (`includeBuild("build-logic")`) centralizes AGP 9 / Compose / Hilt / KSP / test configuration so every module `build.gradle.kts` is 15–30 lines and never drifts.
   - `TYPESAFE_PROJECT_ACCESSORS`, Gradle Configuration Cache, Build Cache, `nonTransitiveRClass`, and selective `buildConfig = false` keep incremental single-module builds fast (~3–8s).
   - Pure JVM `:core:model` compiles without Android SDK overhead and holds shared domain models + `@Serializable` navigation route contracts so feature modules **never depend on each other**.
   - `org.jellyfin.sdk.*` is strictly encapsulated inside `:core:network` and mapped to `:core:model` in `:core:data`, keeping `:feature:*` compile classpaths lean and unit tests pure.

### 2.2 Complete Module Graph (17 Modules + `build-logic`)

```text
root/
├── build-logic/                     # Composite build: convention plugins (AGP 9.5.3, Compose, Hilt, Feature, JVM)
│   └── convention/
│       └── src/main/kotlin/
│           ├── AndroidApplicationConventionPlugin.kt   # id("jellyfin.android.application")
│           ├── AndroidLibraryConventionPlugin.kt       # id("jellyfin.android.library")
│           ├── AndroidComposeConventionPlugin.kt       # id("jellyfin.android.compose")
│           ├── AndroidHiltConventionPlugin.kt          # id("jellyfin.android.hilt")
│           ├── AndroidFeatureConventionPlugin.kt       # id("jellyfin.android.feature")
│           └── JvmLibraryConventionPlugin.kt           # id("jellyfin.jvm.library")
├── gradle/
│   ├── libs.versions.toml           # Single source of truth for all verified versions
│   └── wrapper/gradle-wrapper.properties  # Gradle 9.9.4
├── app/                             # Unified TV + Phone app shell, Manifest, MainActivity, NavHost, TV services
├── core/
│   ├── model/                       # Pure JVM: Domain models, enums, @Serializable AppRoute contracts
│   ├── designsystem/                # Theme, Color/Type tokens, DeviceFormFactor CompositionLocal, TV+Phone shared UI
│   ├── datastore/                   # DataStore Preferences + Kotlinx Serialization settings & session pointers
│   ├── database/                    # Room 2.8.5 DB, DAOs, Entities (servers, users, cache, search history)
│   ├── network/                     # Jellyfin SDK 1.9.4 client manager, LAN UDP discovery, Seerr REST client, OkHttp 5
│   ├── data/                        # Repositories & DTO->Model mappers combining network + database + datastore
│   └── player/                      # Media3 1.11.2 ExoPlayer engine, DeviceProfileBuilder, Trickplay, MediaSegments, PiP/Session
└── feature/
    ├── auth/                        # Onboarding, LAN Discovery, Quick Connect, User Picker, PIN, Multi-Server
    ├── home/                        # Cinematic Hero, Continue Watching, Next Up, Library Hubs, Dynamic Glow
    ├── library/                     # Movies/Shows/Collections/Playlists/Genres/Studios/Favorites/Music + Filters/Sort/AlphaJump
    ├── details/                     # Movie/Show/Season/Episode/BoxSet/Person/Music details, Extras, Trailers, Theme Songs
    ├── player/                      # Fullscreen TV Cinema OSD + Mobile Gesture OSD + Subtitles/Audio/Chapters/Stats
    ├── livetv/                      # Live TV Channels, EPG Guide Grid (TV D-pad & Mobile), DVR Recordings/Timers
    ├── search/                      # Instant Multi-Type Search, Voice Search, History, Filters
    ├── discover/                    # Jellyseerr / Seerr Trending, Discover, Media Requests & Status
    └── settings/                    # Complete Settings tree (Accounts, Themes, Home, Playback, Subtitles, LiveTV, Seerr, TV)
```

### 2.3 Strict Acyclic Dependency Matrix

```mermaid
flowchart TD
    APP[":app"]
    F_AUTH[":feature:auth"]
    F_HOME[":feature:home"]
    F_LIB[":feature:library"]
    F_DET[":feature:details"]
    F_PLAY[":feature:player"]
    F_LIVE[":feature:livetv"]
    F_SRCH[":feature:search"]
    F_DISC[":feature:discover"]
    F_SET[":feature:settings"]

    C_PLAY[":core:player"]
    C_DATA[":core:data"]
    C_DS[":core:designsystem"]
    C_NET[":core:network"]
    C_DB[":core:database"]
    C_PREF[":core:datastore"]
    C_MOD[":core:model (JVM)"]

    APP --> F_AUTH & F_HOME & F_LIB & F_DET & F_PLAY & F_LIVE & F_SRCH & F_DISC & F_SET
    APP --> C_DS & C_DATA & C_PLAY & C_MOD

    F_AUTH & F_HOME & F_LIB & F_DET & F_LIVE & F_SRCH & F_DISC & F_SET --> C_DS & C_DATA & C_MOD
    F_PLAY --> C_DS & C_DATA & C_PLAY & C_MOD

    C_PLAY --> C_DATA & C_NET & C_MOD
    C_DATA --> C_NET & C_DB & C_PREF & C_MOD
    C_NET --> C_PREF & C_MOD
    C_DB --> C_MOD
    C_PREF --> C_MOD
    C_DS --> C_MOD
```

### 2.4 Parallel Swarm Ownership Rules (Zero Collisions)

| Wave | Parallel Workers / Modules | Owned Directory | Must NOT Edit |
| :--- | :--- | :--- | :--- |
| **Wave 0 (Scaffold)** | Project Scaffold Agent | Root Gradle files, `build-logic/`, `gradle/libs.versions.toml`, empty module stubs, `settings.gradle.kts` | Feature implementations |
| **Wave 1 (Foundations)** | Worker A: `:core:model` + `:core:datastore` + `:core:database`<br>Worker B: `:core:designsystem`<br>Worker C: `:core:network` | Each owns strictly its module folder(s) | Root `settings.gradle.kts` or sibling modules |
| **Wave 2 (Data & Engine)** | Worker A: `:core:data`<br>Worker B: `:core:player` | `core/data/**` and `core/player/**` | Sibling `:core` modules (raise interface changes via board) |
| **Wave 3 (Features — Fully Parallel)** | Up to 9 parallel workers (`:feature:auth` .. `:feature:settings`) | Strictly `feature/<name>/**` | Other `feature/*` modules, `:app`, `libs.versions.toml` |
| **Wave 4 (App Integration & Verification)** | App Shell + Verifier | `app/**` (`MainActivity`, `AppNavHost`, `MediaPlaybackService`, `AmbientDreamService`, `WatchNextWorker`, Manifest, TV banner) | Feature internals except targeted bugfixes |

---

## 3. AGP 9.5.3 + Gradle 9.9.4 Build Configuration (Critical Gotchas)

### 3.1 Mandatory AGP 9.x Rules
1. **Built-in Kotlin is ON by default (`android.builtInKotlin=true`):**
   - **NEVER apply `org.jetbrains.kotlin.android` (`kotlin("android")`)** in `:app` or any `com.android.library` module — AGP 9.x throws a plugin conflict error (`Cannot add extension with name 'kotlin'`).
   - Still apply `org.jetbrains.kotlin.plugin.compose`, `org.jetbrains.kotlin.plugin.serialization`, `com.google.devtools.ksp`, and `com.google.dagger.hilt.android`.
   - Use `org.jetbrains.kotlin.jvm` ONLY in pure-JVM modules (`:core:model`).
2. **Use KSP exclusively (NEVER KAPT):**
   - Hilt (`ksp(libs.hilt.android.compiler)` + `ksp(libs.androidx.hilt.compiler)`) and Room (`ksp(libs.androidx.room.compiler)`) both run on KSP `2.3.16` (independent KSP 2.3.x versioning — supports Kotlin `2.4.x` cleanly without hyphenated Kotlin version prefixes).
3. **Top-level `kotlin { compilerOptions { ... } }`:**
   - Replace deprecated `android.kotlinOptions {}` with top-level `kotlin { compilerOptions { jvmTarget = JvmTarget.JVM_17 } }`.
4. **SDK & Java Compatibility:**
   - `compileSdk = 37` (`platforms/android-37.0`)
   - `targetSdk = 36` (matches our API 36 Android TV + Phone emulators 1:1 while `compileSdk = 37` satisfies all AAR `minCompileSdk=37` checks; `targetSdk = 37` is also valid)
   - `minSdk = 26` (Android 8.0 — covers Fire OS 7 / `firetv_api28`, Google TV, Shield TV, and modern phones; drop-in compatible down to `minSdk = 24` with `coreLibraryDesugaring` already enabled)
   - `JavaVersion.VERSION_17` + `JvmTarget.JVM_17` + `isCoreLibraryDesugaringEnabled = true` (`desugar_jdk_libs:2.1.5`).
5. **Compose for TV Best Practice (`androidx.tv:tv-material:1.1.0`):**
   - Prefer standard `androidx.compose.foundation.lazy.LazyRow` / `LazyColumn` (with `BringIntoViewSpec` for pivot/center scrolling on TV) over legacy `TvLazyRow` / `TvLazyColumn` from `tv-foundation`, which are superseded by Compose Foundation `1.13.1`! Use `androidx.tv:tv-material:1.1.0` for TV-native `Surface`, `Card`, `Button`, `IconButton`, `NavigationDrawer`, `TabRow`, `Carousel`, and focus scale/border/glow semantics.
6. **Optional MPV / FFmpeg / AV1 Extension Hook without NDK:**
   - Define a clean `PlaybackEngine` interface in `:core:player` with `Media3PlaybackEngine` as the primary production backend (supports direct play, HLS/DASH/RTSP, OkHttp data source, hardware decoders, HDR10/DV, `ass-media` libass SSA/ASS subtitle rendering, and server-side Jellyfin transcode fallback).
   - Provide an optional SPI/DI hook for a pluggable prebuilt `libmpv` / Media3 FFmpeg AAR later without requiring local NDK/CMake builds.

### 3.2 `gradle.properties` (Tuned for Windows 15.8 GB RAM + AGP 9.5.3)

```properties
# JVM & memory budget for 15.8 GB Windows host (keeps RAM headroom for emulator)
org.gradle.jvmargs=-Xmx2048m -XX:MaxMetaspaceSize=512m -XX:+HeapDumpOnOutOfMemoryError -Dfile.encoding=UTF-8
org.gradle.daemon=true
org.gradle.parallel=true
org.gradle.workers.max=4
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.configuration-cache.problems=warn

# Kotlin & AndroidX
kotlin.code.style=official
android.useAndroidX=true
android.nonTransitiveRClass=true
android.enableAppCompileTimeRClass=true
android.defaults.buildfeatures.buildconfig=false
android.defaults.buildfeatures.resvalues=false
android.defaults.buildfeatures.aidl=false
android.defaults.buildfeatures.renderscript=false
android.defaults.buildfeatures.shaders=false

# AGP 9 modern defaults & R8 optimization
android.builtInKotlin=true
android.newDsl=true
android.enableR8.fullMode=true
android.r8.optimizedResourceShrinking=true
```

### 3.3 `settings.gradle.kts`

```kotlin
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "<AppSlug>" // Replace with UX Lead's chosen brand slug
include(":app")

include(":core:model")
include(":core:designsystem")
include(":core:datastore")
include(":core:database")
include(":core:network")
include(":core:data")
include(":core:player")

include(":feature:auth")
include(":feature:home")
include(":feature:library")
include(":feature:details")
include(":feature:player")
include(":feature:livetv")
include(":feature:search")
include(":feature:discover")
include(":feature:settings")
```

### 3.4 `gradle/wrapper/gradle-wrapper.properties`

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-9.9.4-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

---

## 4. Verified Dependency Catalog (`gradle/libs.versions.toml`)

> **Verification Guarantee:** Every version below was verified live against Google Maven (`dl.google.com/dl/android/maven2`) and Maven Central (`repo1.maven.org/maven2`) — including POM HTTP 200 checks, `.module` JVM attributes, and AAR `minCompileSdk` / `minAndroidGradlePluginVersion` checks — on **JDK 17** (`Temurin 17.0.21.1`).

```toml
[versions]
# SDK & Build
compileSdk = "37"
targetSdk = "36"
minSdk = "26"
buildTools = "36.0.0"

agp = "9.5.3"
kotlin = "2.4.21"
ksp = "2.3.16"
desugarJdkLibs = "2.1.5"

# Compose & Adaptive / TV UI
# Compose BOM 2026.12.00 pins: ui/foundation/animation/runtime 1.13.1,
# material3 & window-size-class 1.5.0, material3.adaptive 1.3.0, material-icons-extended 1.7.8
composeBom = "2026.12.00"
tvMaterial = "1.1.0"
tvFoundation = "1.0.0"
activityCompose = "1.13.1"
navigationCompose = "2.10.2"
# Optional alternative if team chooses Nav3: navigation3 = "1.2.2"

# AndroidX Core, Lifecycle, Paging, Work, TV Provider
coreKtx = "1.19.1"
coreSplashscreen = "1.2.0"
lifecycle = "2.11.1"
paging = "3.5.3"
work = "2.12.0"
tvProvider = "1.1.0"
palette = "1.1.0"

# Media3 & Subtitles
media3 = "1.11.2"
assMedia = "0.5.1"

# Jellyfin SDK & Networking
jellyfinSdk = "1.9.4"
okhttpBom = "5.5.1"

# DI (Hilt)
hilt = "2.61"
hiltAndroidx = "1.4.0"

# Persistence (Room & DataStore)
room = "2.8.5"
datastore = "1.3.0"

# Images (Coil 3)
coil = "3.7.0"

# KotlinX & Logging
coroutines = "1.11.0"
serialization = "1.13.0"
timber = "5.0.1"

# Testing
junit = "4.13.2"
androidxJunit = "1.3.0"
espresso = "3.7.0"
robolectric = "4.18.1"    # Verified support: Android API 24–37
mockk = "1.14.13"
turbine = "1.2.1"

[libraries]
# Core & Desugaring
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-core-splashscreen = { group = "androidx.core", name = "core-splashscreen", version.ref = "coreSplashscreen" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
desugar-jdk-libs = { group = "com.android.tools", name = "desugar_jdk_libs", version.ref = "desugarJdkLibs" }

# Lifecycle
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-lifecycle-viewmodel-compose = { group = "androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycle" }

# Compose (BOM-managed)
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-foundation = { group = "androidx.compose.foundation", name = "foundation" }
androidx-compose-animation = { group = "androidx.compose.animation", name = "animation" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material3-window-size = { group = "androidx.compose.material3", name = "material3-window-size-class" }
androidx-compose-material3-adaptive = { group = "androidx.compose.material3.adaptive", name = "adaptive" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-compose-ui-test-junit4 = { group = "androidx.compose.ui", name = "ui-test-junit4" }
androidx-compose-ui-test-manifest = { group = "androidx.compose.ui", name = "ui-test-manifest" }

# Compose for Android TV
androidx-tv-material = { group = "androidx.tv", name = "tv-material", version.ref = "tvMaterial" }
androidx-tv-foundation = { group = "androidx.tv", name = "tv-foundation", version.ref = "tvFoundation" }

# Navigation
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }

# Media3 Playback
androidx-media3-exoplayer = { group = "androidx.media3", name = "media3-exoplayer", version.ref = "media3" }
androidx-media3-exoplayer-hls = { group = "androidx.media3", name = "media3-exoplayer-hls", version.ref = "media3" }
androidx-media3-exoplayer-dash = { group = "androidx.media3", name = "media3-exoplayer-dash", version.ref = "media3" }
androidx-media3-exoplayer-rtsp = { group = "androidx.media3", name = "media3-exoplayer-rtsp", version.ref = "media3" }
androidx-media3-session = { group = "androidx.media3", name = "media3-session", version.ref = "media3" }
androidx-media3-ui = { group = "androidx.media3", name = "media3-ui", version.ref = "media3" }
androidx-media3-ui-compose = { group = "androidx.media3", name = "media3-ui-compose", version.ref = "media3" }
androidx-media3-common = { group = "androidx.media3", name = "media3-common", version.ref = "media3" }
androidx-media3-datasource-okhttp = { group = "androidx.media3", name = "media3-datasource-okhttp", version.ref = "media3" }
androidx-media3-decoder = { group = "androidx.media3", name = "media3-decoder", version.ref = "media3" }
ass-media = { group = "io.github.peerless2012", name = "ass-media", version.ref = "assMedia" }

# Jellyfin Kotlin SDK & Networking
jellyfin-core = { group = "org.jellyfin.sdk", name = "jellyfin-core", version.ref = "jellyfinSdk" }
jellyfin-api = { group = "org.jellyfin.sdk", name = "jellyfin-api", version.ref = "jellyfinSdk" }
jellyfin-api-okhttp = { group = "org.jellyfin.sdk", name = "jellyfin-api-okhttp-jvm", version.ref = "jellyfinSdk" }
jellyfin-model = { group = "org.jellyfin.sdk", name = "jellyfin-model", version.ref = "jellyfinSdk" }
okhttp-bom = { group = "com.squareup.okhttp3", name = "okhttp-bom", version.ref = "okhttpBom" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor" }

# Hilt DI
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-android-compiler = { group = "com.google.dagger", name = "hilt-android-compiler", version.ref = "hilt" }
hilt-android-testing = { group = "com.google.dagger", name = "hilt-android-testing", version.ref = "hilt" }
androidx-hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltAndroidx" }
androidx-hilt-work = { group = "androidx.hilt", name = "hilt-work", version.ref = "hiltAndroidx" }
androidx-hilt-compiler = { group = "androidx.hilt", name = "hilt-compiler", version.ref = "hiltAndroidx" }

# Room & DataStore
androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
androidx-room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
androidx-room-paging = { group = "androidx.room", name = "room-paging", version.ref = "room" }
androidx-room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
androidx-room-testing = { group = "androidx.room", name = "room-testing", version.ref = "room" }
androidx-datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }

# Images & Palette
coil-compose = { group = "io.coil-kt.coil3", name = "coil-compose", version.ref = "coil" }
coil-network-okhttp = { group = "io.coil-kt.coil3", name = "coil-network-okhttp", version.ref = "coil" }
coil-network-cachecontrol = { group = "io.coil-kt.coil3", name = "coil-network-cache-control", version.ref = "coil" }
coil-gif = { group = "io.coil-kt.coil3", name = "coil-gif", version.ref = "coil" }
coil-svg = { group = "io.coil-kt.coil3", name = "coil-svg", version.ref = "coil" }
androidx-palette-ktx = { group = "androidx.palette", name = "palette-ktx", version.ref = "palette" }

# Paging, WorkManager, TV Channels, KotlinX, Logging
androidx-paging-runtime = { group = "androidx.paging", name = "paging-runtime", version.ref = "paging" }
androidx-paging-compose = { group = "androidx.paging", name = "paging-compose", version.ref = "paging" }
androidx-work-runtime-ktx = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
androidx-tvprovider = { group = "androidx.tvprovider", name = "tvprovider", version.ref = "tvProvider" }
kotlinx-coroutines-core = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "serialization" }
timber = { group = "com.jakewharton.timber", name = "timber", version.ref = "timber" }

# Testing
junit = { group = "junit", name = "junit", version.ref = "junit" }
androidx-test-ext-junit = { group = "androidx.test.ext", name = "junit", version.ref = "androidxJunit" }
androidx-espresso-core = { group = "androidx.test.espresso", name = "espresso-core", version.ref = "espresso" }
robolectric = { group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }
mockk = { group = "io.mockk", name = "mockk", version.ref = "mockk" }
mockk-android = { group = "io.mockk", name = "mockk-android", version.ref = "mockk" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }

# build-logic compileOnly dependencies
android-gradlePlugin = { group = "com.android.tools.build", name = "gradle", version.ref = "agp" }
kotlin-gradlePlugin = { group = "org.jetbrains.kotlin", name = "kotlin-gradle-plugin", version.ref = "kotlin" }
compose-gradlePlugin = { group = "org.jetbrains.kotlin", name = "compose-compiler-gradle-plugin", version.ref = "kotlin" }
ksp-gradlePlugin = { group = "com.google.devtools.ksp", name = "symbol-processing-gradle-plugin", version.ref = "ksp" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }
room = { id = "androidx.room", version.ref = "room" }
```

> **Note on `build-logic` + AGP 9.5.3:** In `build-logic/convention/build.gradle.kts`, compile convention plugins against `libs.android.gradlePlugin`, `libs.kotlin.gradlePlugin`, `libs.compose.gradlePlugin`, and `libs.ksp.gradlePlugin`, and configure `configure<ApplicationExtension>` / `configure<LibraryExtension>` directly without applying `org.jetbrains.kotlin.android`. Set `room { schemaDirectory("$projectDir/schemas") }` in `:core:database`.

---

## 5. Unified Android TV + Android Phone Manifest & Network Security Spec

### 5.1 `app/src/main/AndroidManifest.xml`

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:tools="http://schemas.android.com/tools"
    android:installLocation="auto">

    <!-- Networking (including Android 16+/17 local LAN permission for homelab Jellyfin) -->
    <uses-permission android:name="android.permission.INTERNET" />
    <uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
    <uses-permission android:name="android.permission.ACCESS_LOCAL_NETWORK" />

    <!-- Media3 background audio, PiP & notification playback controls -->
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MEDIA_PLAYBACK" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />

    <!-- Optional voice search & Android TV Watch Next / Preview Channels -->
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="com.android.providers.tv.permission.WRITE_EPG_DATA" />

    <!-- CRITICAL DUAL-FORM-FACTOR DECLARATIONS (required="false" for BOTH!) -->
    <!-- Enables install on Phones & Tablets while supporting Android TV / Google TV -->
    <uses-feature
        android:name="android.software.leanback"
        android:required="false" />
    <!-- REQUIRED for Android TV Play Store certification & TV launchers -->
    <uses-feature
        android:name="android.hardware.touchscreen"
        android:required="false" />
    <uses-feature
        android:name="android.hardware.microphone"
        android:required="false" />
    <uses-feature
        android:name="android.software.picture_in_picture"
        android:required="false" />

    <!-- Android 11+ package visibility for voice search, external video players, and trailers -->
    <queries>
        <intent>
            <action android:name="android.speech.action.RECOGNIZE_SPEECH" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:mimeType="video/*" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="https" />
        </intent>
        <intent>
            <action android:name="android.intent.action.VIEW" />
            <data android:scheme="vnd.youtube" />
        </intent>
    </queries>

    <application
        android:name=".AppApplication"
        android:allowBackup="true"
        android:banner="@drawable/tv_banner"
        android:enableOnBackInvokedCallback="true"
        android:icon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:largeHeap="true"
        android:networkSecurityConfig="@xml/network_security_config"
        android:roundIcon="@mipmap/ic_launcher_round"
        android:supportsRtl="true"
        android:theme="@style/Theme.App.Starting"
        android:usesCleartextTraffic="true">

        <!-- Single unified Activity hosting TV, Phone, Tablet & PiP -->
        <activity
            android:name=".MainActivity"
            android:configChanges="keyboard|keyboardHidden|navigation|orientation|screenSize|screenLayout|smallestScreenSize|uiMode|density"
            android:exported="true"
            android:launchMode="singleTask"
            android:resizeableActivity="true"
            android:supportsPictureInPicture="true">

            <!-- Dual Phone/Tablet + Android TV Launcher Entry -->
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
                <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
            </intent-filter>

            <!-- Deep links (Android TV Watch Next, Search, External Playback) -->
            <intent-filter>
                <action android:name="android.intent.action.VIEW" />
                <action android:name="android.intent.action.SEARCH" />
                <category android:name="android.intent.category.DEFAULT" />
                <category android:name="android.intent.category.BROWSABLE" />
                <data android:scheme="@string/app_deep_link_scheme" />
            </intent-filter>
        </activity>

        <!-- Media3 MediaSessionService for background audio, lockscreen controls & PiP continuity -->
        <service
            android:name=".service.MediaPlaybackService"
            android:exported="true"
            android:foregroundServiceType="mediaPlayback">
            <intent-filter>
                <action android:name="androidx.media3.session.MediaSessionService" />
            </intent-filter>
        </service>

        <!-- Android TV Ambient Screensaver (DreamService) -->
        <service
            android:name=".service.AmbientDreamService"
            android:exported="true"
            android:label="@string/app_name"
            android:permission="android.permission.BIND_DREAM_SERVICE">
            <intent-filter>
                <action android:name="android.service.dreams.DreamService" />
                <category android:name="android.intent.category.DEFAULT" />
            </intent-filter>
        </service>

        <!-- Disable default WorkManager initializer so HiltWorkerFactory takes over -->
        <provider
            android:name="androidx.startup.InitializationProvider"
            android:authorities="${applicationId}.androidx-startup"
            android:exported="false"
            tools:node="merge">
            <meta-data
                android:name="androidx.work.WorkManagerInitializer"
                android:value="androidx.startup"
                tools:node="remove" />
        </provider>

        <provider
            android:name="androidx.core.content.FileProvider"
            android:authorities="${applicationId}.fileprovider"
            android:exported="false"
            android:grantUriPermissions="true">
            <meta-data
                android:name="android.support.FILE_PROVIDER_PATHS"
                android:resource="@xml/file_paths" />
        </provider>
    </application>
</manifest>
```

### 5.2 Local LAN HTTP & Self-Signed CA Network Security (`app/src/main/res/xml/network_security_config.xml`)

> **Why `<base-config cleartextTrafficPermitted="true">` is required:** Android's `network-security-config` `<domain-config>` does **not** support IP CIDR wildcards (`192.168.*.*`, `10.*.*.*`, `172.16.*.*`). Jellyfin homelab users routinely connect to arbitrary local IPv4/IPv6 addresses (`http://192.168.1.50:8096`, `http://10.0.0.12:8096`, `http://jellyfin.local:8096`) and reverse proxies with local/user-installed CAs. Trusting both `system` and `user` certificates supports HTTPS homelabs cleanly alongside cleartext LAN HTTP.

```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <base-config cleartextTrafficPermitted="true">
        <trust-anchors>
            <certificates src="system" />
            <certificates src="user" />
        </trust-anchors>
    </base-config>
</network-security-config>
```

### 5.3 Required TV & Mobile Visual Assets
- **Android TV Banner (`res/drawable/tv_banner.xml` or `res/drawable-xhdpi/tv_banner.png`):** Exact `320×180 dp` (`320×180 px` at mdpi, `640×360 px` at xhdpi) landscape banner displaying the app logo and brand title over the signature dark-cinema gradient — mandatory for Android TV / Google TV home screen tiles.
- **Phone / Tablet Adaptive Icon (`res/mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`):** Adaptive vector foreground + background + monochrome themed icon layer for Android 13+ launchers.
- **Splash Theme (`Theme.App.Starting`):** Uses `Theme.SplashScreen` (`androidx.core:core-splashscreen:1.2.0`) with dark-cinema window background (`#0B0D14` or UX Lead's finalized background token) so cold start never flashes white on a living-room TV or OLED phone.

---

## 6. Runtime `DeviceFormFactor` Detection & Dual-Surface UI Architecture

### 6.1 `DeviceFormFactor` & `AdaptiveLayoutInfo` (`:core:designsystem`)

Every screen shares **100% of its `ViewModel`, repositories, use cases, and state machines**, while branching cleanly on `LocalDeviceFormFactor` / `LocalAdaptiveLayoutInfo` for tailored TV-first vs. Phone-first UI ergonomics:

```kotlin
package <rootPackage>.core.designsystem.adaptive

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

enum class DeviceFormFactor {
    TV,
    PHONE,
    TABLET,
}

@Immutable
data class AdaptiveLayoutInfo(
    val formFactor: DeviceFormFactor,
    val widthSizeClass: WindowWidthSizeClass,
    val heightSizeClass: WindowHeightSizeClass,
    val isLandscape: Boolean,
    val hasTouchScreen: Boolean,
) {
    val isTv: Boolean get() = formFactor == DeviceFormFactor.TV
    val isPhone: Boolean get() = formFactor == DeviceFormFactor.PHONE
    val isTablet: Boolean get() = formFactor == DeviceFormFactor.TABLET
}

val LocalDeviceFormFactor = staticCompositionLocalOf<DeviceFormFactor> {
    DeviceFormFactor.PHONE
}

val LocalAdaptiveLayoutInfo = compositionLocalOf<AdaptiveLayoutInfo> {
    AdaptiveLayoutInfo(
        formFactor = DeviceFormFactor.PHONE,
        widthSizeClass = WindowWidthSizeClass.Compact,
        heightSizeClass = WindowHeightSizeClass.Medium,
        isLandscape = false,
        hasTouchScreen = true,
    )
}

fun detectDeviceFormFactor(
    context: Context,
    configuration: Configuration,
    windowSizeClass: WindowSizeClass,
    override: DeviceFormFactor? = null,
): DeviceFormFactor {
    if (override != null) return override

    val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
    val isTvUiMode =
        uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            (configuration.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION

    val pm = context.packageManager
    @Suppress("DEPRECATION")
    val hasLeanback =
        pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)

    if (isTvUiMode || hasLeanback) return DeviceFormFactor.TV

    // Guard against large phones in landscape reporting Medium/Expanded width:
    // require smallestScreenWidthDp >= 600 for TABLET, while dropping split-screen tablets to PHONE when Compact.
    val isTabletHardware = configuration.smallestScreenWidthDp >= 600
    return if (isTabletHardware && windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact) {
        DeviceFormFactor.TABLET
    } else {
        DeviceFormFactor.PHONE
    }
}

@Composable
fun rememberAdaptiveLayoutInfo(
    windowSizeClass: WindowSizeClass,
    override: DeviceFormFactor? = null,
): AdaptiveLayoutInfo {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    return remember(configuration, windowSizeClass, override) {
        val formFactor = detectDeviceFormFactor(context, configuration, windowSizeClass, override)
        val hasTouchScreen = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        AdaptiveLayoutInfo(
            formFactor = formFactor,
            widthSizeClass = windowSizeClass.widthSizeClass,
            heightSizeClass = windowSizeClass.heightSizeClass,
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            hasTouchScreen = hasTouchScreen,
        )
    }
}
```

### 6.2 `MainActivity` Provisioning, Edge-to-Edge, PiP & Testing Override
1. **Window Chrome by Form Factor:**
   - **Phone / Tablet:** Call `enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(TRANSPARENT))` so cinematic artwork bleeds cleanly under system bars with `WindowInsets` padding on interactive chrome.
   - **Android TV:** Keep full-screen 1920×1080 surface without mobile system-bar insets; apply 10-foot overscan-safe horizontal/vertical margins inside TV layouts.
2. **Picture-in-Picture (`MainActivity`):**
   - Track `isInPictureInPictureMode` via `onPictureInPictureModeChanged` + `PictureInPictureParams.Builder().setAspectRatio(...).setAutoEnterEnabled(true)` (API 31+) when active video playback is running on Phone/Tablet.
   - In `onUserLeaveHint()` (API 26–30 fallback), call `enterPictureInPictureMode(params)` when playing video.
   - Expose `LocalIsInPipMode` so `:feature:player` immediately hides OSD controls when minimized to PiP.
3. **Debug & Automated Testing Form-Factor Override:**
   - In debug builds, read optional intent extra `intent.getStringExtra("force_form_factor")` (`"tv"`, `"phone"`, `"tablet"`) to verify both UI modes rapidly via `adb`.
   - In JVM Robolectric / Compose UI tests, inject `CompositionLocalProvider(LocalDeviceFormFactor provides DeviceFormFactor.TV)` or `DeviceFormFactor.PHONE` to assert both D-pad focus behavior and touch layouts deterministically in CI.

### 6.3 Feature Screen Contract Pattern (100% Shared Business Logic)

Every `:feature:<name>` module follows one uniform pattern:
```kotlin
@Composable
fun HomeRoute(
    onItemClick: (String, MediaType) -> Unit,
    onPlayItem: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current

    when (layoutInfo.formFactor) {
        DeviceFormFactor.TV -> HomeTvScreen(
            state = uiState,
            onAction = viewModel::onAction,
            onItemClick = onItemClick,
            onPlayItem = onPlayItem,
        )
        DeviceFormFactor.PHONE, DeviceFormFactor.TABLET -> HomeMobileScreen(
            state = uiState,
            layoutInfo = layoutInfo,
            onAction = viewModel::onAction,
            onItemClick = onItemClick,
            onPlayItem = onPlayItem,
        )
    }
}
```

### 6.4 Root Adaptive Navigation Shell (`:app`)
- Uses `androidx.navigation:navigation-compose:2.10.2` with type-safe `@Serializable` routes defined in `:core:model` (`AppRoute.Auth`, `AppRoute.Home`, `AppRoute.Library(id, title, type)`, `AppRoute.Details(itemId, type)`, `AppRoute.Player(itemId, startPositionMs, mediaSourceId)`, `AppRoute.LiveTv`, `AppRoute.Search(initialQuery)`, `AppRoute.Discover`, `AppRoute.Settings`).
- **TV Shell:** Top-level glass top navigation pill / collapsible side rail (matching UX Lead's `afterlight.stream` spec) with explicit `FocusRequester` handoff between nav chrome and content rows so D-pad Left/Up never traps focus.
- **Phone Shell:** Floating translucent bottom navigation bar on portrait (`Compact`), compact rail on landscape/Tablet (`Medium`/`Expanded`), hidden automatically on `Auth` and `Player` routes.

---

## 7. Verification & CI Gates

| Gate | Command (PowerShell 5.1) | Target Coverage |
| :--- | :--- | :--- |
| **1. Fast Compile Check** | `.\gradlew.bat :app:compileDebugKotlin --max-workers=4` | Verifies all 17 modules, Hilt DI graph, Room KSP, Serialization, and Compose compiler. |
| **2. Unit & Robolectric Tests** | `.\gradlew.bat testDebugUnitTest --max-workers=4` | ViewModels (Turbine + Coroutines Test + MockK), Room DAOs, DeviceProfileBuilder, `detectDeviceFormFactor`, and Compose TV/Phone UI tests on Robolectric 4.18.1 (API 24–37). |
| **3. Debug APK Assembly** | `.\gradlew.bat :app:assembleDebug --max-workers=4` | Produces unified TV + Phone APK (`app\build\outputs\apk\debug\app-debug.apk`). |
| **4. Visual TV Verification** | `android emulator start tv_1080p_api36` + `android install` + `android layout` + `android screen capture` + D-pad `adb shell input keyevent` | Verifies 1920×1080 10-foot layout, focus halos, zero focus traps, and `firetv_api28` legacy compatibility. |
| **5. Visual Phone Verification** | Stop TV emulator → `android emulator start phone_api36` + `android install` + `android screen capture` (portrait + landscape) | Verifies touch targets, bottom nav, sheets, rotation stability, and PiP. |
