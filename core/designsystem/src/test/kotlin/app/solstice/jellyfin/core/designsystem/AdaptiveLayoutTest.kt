package app.solstice.jellyfin.core.designsystem

import android.content.res.Configuration
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.adaptive.AdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.adaptive.DeviceFormFactor
import app.solstice.jellyfin.core.designsystem.adaptive.detectDeviceFormFactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AdaptiveLayoutTest {

    @Test
    fun detectsTvFromUiMode() {
        val context = RuntimeEnvironment.getApplication()
        val config = Configuration(context.resources.configuration).apply {
            uiMode = Configuration.UI_MODE_TYPE_TELEVISION
            orientation = Configuration.ORIENTATION_LANDSCAPE
            smallestScreenWidthDp = 540
        }
        val sizeClass = WindowSizeClass.calculateFromSize(DpSize(960.dp, 540.dp))

        val result = detectDeviceFormFactor(context, config, sizeClass)
        assertEquals(DeviceFormFactor.Tv, result)

        val info = AdaptiveLayoutInfo.forFormFactor(
            formFactor = result,
            widthSizeClass = sizeClass.widthSizeClass,
            heightSizeClass = sizeClass.heightSizeClass,
            isLandscape = true,
            hasTouchScreen = false,
        )
        assertTrue(info.isTv)
        assertEquals(48.dp, info.horizontalSafePadding)
        assertEquals(27.dp, info.verticalSafePadding)
        assertEquals(6, info.posterGridColumns)
    }

    @Test
    fun largePhoneLandscapeDoesNotMasqueradeAsTablet() {
        val context = RuntimeEnvironment.getApplication()
        val config = Configuration(context.resources.configuration).apply {
            uiMode = Configuration.UI_MODE_TYPE_NORMAL
            orientation = Configuration.ORIENTATION_LANDSCAPE
            smallestScreenWidthDp = 411
        }
        val sizeClass = WindowSizeClass.calculateFromSize(DpSize(915.dp, 411.dp))

        val result = detectDeviceFormFactor(context, config, sizeClass)
        assertEquals(DeviceFormFactor.PhoneLandscape, result)
        assertFalse(result.isTablet)
        assertTrue(result.isPhone)
    }

    @Test
    fun tabletHardwareInExpandedWidthDetectsTablet() {
        val context = RuntimeEnvironment.getApplication()
        val config = Configuration(context.resources.configuration).apply {
            uiMode = Configuration.UI_MODE_TYPE_NORMAL
            orientation = Configuration.ORIENTATION_LANDSCAPE
            smallestScreenWidthDp = 768
        }
        val sizeClass = WindowSizeClass.calculateFromSize(DpSize(1200.dp, 800.dp))

        val result = detectDeviceFormFactor(context, config, sizeClass)
        assertEquals(DeviceFormFactor.Tablet, result)
    }

    @Test
    fun tabletInCompactSplitScreenDropsToPhonePortrait() {
        val context = RuntimeEnvironment.getApplication()
        val config = Configuration(context.resources.configuration).apply {
            uiMode = Configuration.UI_MODE_TYPE_NORMAL
            orientation = Configuration.ORIENTATION_PORTRAIT
            smallestScreenWidthDp = 768
        }
        val sizeClass = WindowSizeClass.calculateFromSize(DpSize(360.dp, 800.dp))

        val result = detectDeviceFormFactor(context, config, sizeClass)
        assertEquals(DeviceFormFactor.PhonePortrait, result)
    }
}
