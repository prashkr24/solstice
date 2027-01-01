package app.solstice.jellyfin.core.designsystem.adaptive

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/**
 * Runtime form factor governing layout chrome, focus ergonomics, and grid density
 * while sharing 100% of ViewModels and domain state across TV, Phone, and Tablet.
 */
enum class DeviceFormFactor {
    Tv,
    PhonePortrait,
    PhoneLandscape,
    Tablet;

    val isTv: Boolean get() = this == Tv
    val isPhone: Boolean get() = this == PhonePortrait || this == PhoneLandscape
    val isTablet: Boolean get() = this == Tablet
}

/**
 * Resolved adaptive metrics derived from hardware capabilities, [Configuration],
 * and [WindowSizeClass].
 */
@Immutable
data class AdaptiveLayoutInfo(
    val formFactor: DeviceFormFactor,
    val widthSizeClass: WindowWidthSizeClass,
    val heightSizeClass: WindowHeightSizeClass,
    val isLandscape: Boolean,
    val hasTouchScreen: Boolean,
    val horizontalSafePadding: Dp,
    val verticalSafePadding: Dp,
    val posterGridColumns: Int,
    val backdropGridColumns: Int,
    val heroHeightFraction: Float,
) {
    val isTv: Boolean get() = formFactor == DeviceFormFactor.Tv
    val isPhone: Boolean get() = formFactor.isPhone
    val isCompactPhone: Boolean get() = formFactor == DeviceFormFactor.PhonePortrait
    val isTablet: Boolean get() = formFactor == DeviceFormFactor.Tablet

    companion object {
        fun forFormFactor(
            formFactor: DeviceFormFactor,
            widthSizeClass: WindowWidthSizeClass,
            heightSizeClass: WindowHeightSizeClass,
            isLandscape: Boolean,
            hasTouchScreen: Boolean,
            screenWidthDp: Int = 411,
        ): AdaptiveLayoutInfo = when (formFactor) {
            DeviceFormFactor.Tv -> AdaptiveLayoutInfo(
                formFactor = DeviceFormFactor.Tv,
                widthSizeClass = widthSizeClass,
                heightSizeClass = heightSizeClass,
                isLandscape = true,
                hasTouchScreen = hasTouchScreen,
                horizontalSafePadding = 48.dp,
                verticalSafePadding = 27.dp,
                posterGridColumns = 6,
                backdropGridColumns = 3,
                heroHeightFraction = 0.66f,
            )
            DeviceFormFactor.Tablet -> AdaptiveLayoutInfo(
                formFactor = DeviceFormFactor.Tablet,
                widthSizeClass = widthSizeClass,
                heightSizeClass = heightSizeClass,
                isLandscape = isLandscape,
                hasTouchScreen = hasTouchScreen,
                horizontalSafePadding = 24.dp,
                verticalSafePadding = 16.dp,
                posterGridColumns = if (isLandscape) 5 else 4,
                backdropGridColumns = if (isLandscape) 3 else 2,
                heroHeightFraction = if (isLandscape) 0.58f else 0.48f,
            )
            DeviceFormFactor.PhoneLandscape -> AdaptiveLayoutInfo(
                formFactor = DeviceFormFactor.PhoneLandscape,
                widthSizeClass = widthSizeClass,
                heightSizeClass = heightSizeClass,
                isLandscape = true,
                hasTouchScreen = hasTouchScreen,
                horizontalSafePadding = 20.dp,
                verticalSafePadding = 12.dp,
                posterGridColumns = if (screenWidthDp >= 720) 4 else 3,
                backdropGridColumns = 2,
                heroHeightFraction = 0.72f,
            )
            DeviceFormFactor.PhonePortrait -> AdaptiveLayoutInfo(
                formFactor = DeviceFormFactor.PhonePortrait,
                widthSizeClass = widthSizeClass,
                heightSizeClass = heightSizeClass,
                isLandscape = false,
                hasTouchScreen = hasTouchScreen,
                horizontalSafePadding = 16.dp,
                verticalSafePadding = 12.dp,
                posterGridColumns = if (screenWidthDp >= 480) 3 else 2,
                backdropGridColumns = 1,
                heroHeightFraction = 0.56f,
            )
        }
    }
}

val LocalDeviceFormFactor = staticCompositionLocalOf<DeviceFormFactor> {
    DeviceFormFactor.PhonePortrait
}

val LocalAdaptiveLayoutInfo = compositionLocalOf<AdaptiveLayoutInfo> {
    AdaptiveLayoutInfo.forFormFactor(
        formFactor = DeviceFormFactor.PhonePortrait,
        widthSizeClass = WindowWidthSizeClass.Compact,
        heightSizeClass = WindowHeightSizeClass.Medium,
        isLandscape = false,
        hasTouchScreen = true,
    )
}

/**
 * True while the host Activity is minimized into Android Picture-in-Picture mode.
 * Feature screens (especially `:feature:player`) use this to hide OSD controls cleanly.
 */
val LocalIsInPipMode = compositionLocalOf { false }

/**
 * Detects [DeviceFormFactor] using `UiModeManager`, `FEATURE_LEANBACK`, [WindowSizeClass],
 * and a `smallestScreenWidthDp >= 600` guard so large phones in landscape never masquerade
 * as tablets, while split-screen tablets gracefully drop to compact phone layout.
 */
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

    if (isTvUiMode || hasLeanback) return DeviceFormFactor.Tv

    val isTabletHardware = configuration.smallestScreenWidthDp >= 600
    if (isTabletHardware && windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact) {
        return DeviceFormFactor.Tablet
    }

    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    return if (isLandscape) DeviceFormFactor.PhoneLandscape else DeviceFormFactor.PhonePortrait
}

/**
 * Remembers [AdaptiveLayoutInfo] from an Activity-calculated [WindowSizeClass].
 */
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
        AdaptiveLayoutInfo.forFormFactor(
            formFactor = formFactor,
            widthSizeClass = windowSizeClass.widthSizeClass,
            heightSizeClass = windowSizeClass.heightSizeClass,
            isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            hasTouchScreen = hasTouchScreen,
            screenWidthDp = configuration.screenWidthDp,
        )
    }
}

/**
 * Zero-argument convenience overload deriving [WindowSizeClass] directly from [LocalConfiguration],
 * usable in previews, tests, or any composable outside an Activity reference.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberAdaptiveLayoutInfo(
    override: DeviceFormFactor? = null,
): AdaptiveLayoutInfo {
    val configuration = LocalConfiguration.current
    val sizeClass = remember(configuration.screenWidthDp, configuration.screenHeightDp) {
        WindowSizeClass.calculateFromSize(
            DpSize(
                width = configuration.screenWidthDp.dp,
                height = configuration.screenHeightDp.dp,
            ),
        )
    }
    return rememberAdaptiveLayoutInfo(windowSizeClass = sizeClass, override = override)
}

/**
 * Provides [LocalDeviceFormFactor], [LocalAdaptiveLayoutInfo], and [LocalIsInPipMode]
 * down the Compose tree.
 */
@Composable
fun SolsticeAdaptiveProvider(
    layoutInfo: AdaptiveLayoutInfo = rememberAdaptiveLayoutInfo(),
    isInPipMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDeviceFormFactor provides layoutInfo.formFactor,
        LocalAdaptiveLayoutInfo provides layoutInfo,
        LocalIsInPipMode provides isInPipMode,
        content = content,
    )
}
