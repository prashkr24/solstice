package app.solstice.jellyfin.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.NavigationStyle
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.SolsticeThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SolsticePreferencesDataSourceTest {

    private class InMemoryDataStore<T>(initialValue: T) : DataStore<T> {
        private val mutex = Mutex()
        private val state = MutableStateFlow(initialValue)
        override val data: Flow<T> = state

        override suspend fun updateData(transform: suspend (t: T) -> T): T =
            mutex.withLock {
                val updated = transform(state.value)
                state.value = updated
                updated
            }
    }

    @Test
    fun `serializer tolerates unknown keys and corrupted json`() = runTest {
        val futureJson = """{"appearance":{"themePreset":"AURORA_CYAN","futureUnknownField":123},"brandNewTopLevel":true}"""
        val parsed = AppPreferencesSerializer.readFrom(ByteArrayInputStream(futureJson.toByteArray()))
        assertEquals(SolsticeThemePreset.AURORA_CYAN, parsed.themePreset)
        assertTrue(parsed.ambientBackdropGlow)

        val corrupted = AppPreferencesSerializer.readFrom(ByteArrayInputStream("{broken json".toByteArray()))
        assertEquals(AppPreferencesSerializer.defaultValue, corrupted)

        val out = ByteArrayOutputStream()
        AppPreferencesSerializer.writeTo(parsed, out)
        val roundTrip = AppPreferencesSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
        assertEquals(parsed, roundTrip)
    }

    @Test
    fun `data source updates preference categories and session pointers atomically`() = runTest {
        val appStore = InMemoryDataStore(AppPreferences())
        val sessionStore = InMemoryDataStore<Preferences>(emptyPreferences())
        val dataSource = SolsticePreferencesDataSource(appStore, sessionStore)

        // Update appearance, playback, subtitles, skip segments
        dataSource.updateAppearance {
            it.copy(
                themePreset = SolsticeThemePreset.CORAL_SUNSET,
                oledTrueBlack = true,
                navigationStyle = NavigationStyle.COLLAPSIBLE_SIDE_RAIL,
            )
        }
        dataSource.updatePlayback {
            it.copy(
                engineType = PlaybackEngineType.AUTO_PREFER_MPV,
                skipForwardMs = 45_000L,
            )
        }
        dataSource.updateSkipSegments {
            it.copy(intro = SkipSegmentBehavior.AUTO_SKIP)
        }
        dataSource.updateSubtitleStyle(isHdr = false) {
            it.copy(fontSizeSp = 36, fontBold = true, useSeparateHdrStyle = true)
        }
        dataSource.updateSubtitleStyle(isHdr = true) {
            it.copy(fontOpacityPercent = 70)
        }

        val updated = dataSource.preferences.first()
        assertEquals(SolsticeThemePreset.CORAL_SUNSET, updated.themePreset)
        assertTrue(updated.oledTrueBlack)
        assertEquals(NavigationStyle.COLLAPSIBLE_SIDE_RAIL, updated.navigationStyle)
        assertEquals(PlaybackEngineType.AUTO_PREFER_MPV, updated.playback.engineType)
        assertEquals(45_000L, updated.playback.skipForwardMs)
        assertEquals(SkipSegmentBehavior.AUTO_SKIP, updated.playback.skipSegments.intro)
        assertEquals(36, updated.subtitleStyle.fontSizeSp)
        assertTrue(updated.subtitleStyle.fontBold)
        assertEquals(70, updated.hdrSubtitleStyle.fontOpacityPercent)

        // Reset HDR subtitles only while preserving SDR style and separate HDR toggle
        dataSource.resetSubtitleStyle(isHdr = true)
        val afterReset = dataSource.preferences.first()
        assertEquals(36, afterReset.subtitleStyle.fontSizeSp)
        assertEquals(100, afterReset.hdrSubtitleStyle.fontOpacityPercent)
        assertTrue(afterReset.hdrSubtitleStyle.useSeparateHdrStyle)

        // Session pointer & stable deviceId
        val id1 = dataSource.getOrCreateDeviceId()
        val id2 = dataSource.getOrCreateDeviceId()
        assertNotEquals("", id1)
        assertEquals(id1, id2)

        dataSource.setActiveSession(serverId = "srv-1", userId = "usr-9", isDemoMode = false)
        dataSource.setLastRouteJson("""{"type":"Home"}""")
        val session = dataSource.sessionPointer.first()
        assertEquals("srv-1", session.activeServerId)
        assertEquals("usr-9", session.activeUserId)
        assertTrue(session.hasActiveSession)
        assertFalse(session.isDemoMode)
        assertEquals("""{"type":"Home"}""", session.lastRouteJson)

        dataSource.setDemoMode(true)
        assertTrue(dataSource.sessionPointer.first().isDemoMode)
        assertTrue(dataSource.preferences.first().demoModeEnabled)

        dataSource.clearSession()
        val cleared = dataSource.sessionPointer.first()
        assertNull(cleared.activeServerId)
        assertNull(cleared.activeUserId)
        assertFalse(cleared.hasActiveSession)
        assertFalse(dataSource.preferences.first().demoModeEnabled)
    }
}
