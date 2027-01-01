package app.solstice.jellyfin.core.datastore

import androidx.datastore.core.Serializer
import app.solstice.jellyfin.core.model.AppPreferences
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.io.InputStream
import java.io.OutputStream

/**
 * Resilient JSON-backed DataStore serializer for [AppPreferences].
 * Tolerates forward/backward schema drift via `ignoreUnknownKeys` and falls back to defaults on corruption.
 */
object AppPreferencesSerializer : Serializer<AppPreferences> {
    internal val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    override val defaultValue: AppPreferences = AppPreferences()

    override suspend fun readFrom(input: InputStream): AppPreferences {
        return try {
            val raw = input.readBytes().decodeToString()
            if (raw.isBlank()) {
                defaultValue
            } else {
                json.decodeFromString(AppPreferences.serializer(), raw)
            }
        } catch (ex: SerializationException) {
            Timber.e(ex, "Failed to deserialize AppPreferences; falling back to defaults")
            defaultValue
        } catch (ex: IllegalArgumentException) {
            Timber.e(ex, "Invalid AppPreferences payload; falling back to defaults")
            defaultValue
        }
    }

    override suspend fun writeTo(
        t: AppPreferences,
        output: OutputStream,
    ) {
        val encoded = json.encodeToString(AppPreferences.serializer(), t)
        output.write(encoded.encodeToByteArray())
    }
}
