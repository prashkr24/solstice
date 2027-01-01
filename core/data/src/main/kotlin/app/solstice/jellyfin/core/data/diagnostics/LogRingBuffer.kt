package app.solstice.jellyfin.core.data.diagnostics

import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogSeverity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Thread-safe 500-line in-memory ring buffer backing the Diagnostics live logcat viewer
 * and Jellyfin server log upload (`ClientLog/Document`).
 */
@Singleton
class LogRingBuffer @Inject constructor() {
    private val lock = Any()
    private val entries = ArrayDeque<LogEntry>(MAX_CAPACITY)
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())

    fun append(severity: LogSeverity, tag: String, message: String) {
        val entry = LogEntry(
            timestampEpochMs = System.currentTimeMillis(),
            severity = severity,
            tag = tag,
            message = message,
        )
        val snapshot = synchronized(lock) {
            if (entries.size >= MAX_CAPACITY) {
                entries.removeFirst()
            }
            entries.addLast(entry)
            entries.toList()
        }
        _logs.value = snapshot
    }

    fun observe(maxLines: Int = MAX_CAPACITY): Flow<List<LogEntry>> =
        _logs.map { list ->
            if (list.size <= maxLines) list else list.takeLast(maxLines)
        }

    fun snapshotText(): String =
        synchronized(lock) {
            entries.joinToString(separator = "\n") { e ->
                "[${e.timestampEpochMs}] ${e.severity.name.first()}/${e.tag}: ${e.message}"
            }
        }

    fun createTimberTree(): Timber.Tree = object : Timber.Tree() {
        override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
            val sev = when (priority) {
                android.util.Log.VERBOSE -> LogSeverity.VERBOSE
                android.util.Log.DEBUG -> LogSeverity.DEBUG
                android.util.Log.INFO -> LogSeverity.INFO
                android.util.Log.WARN -> LogSeverity.WARN
                else -> LogSeverity.ERROR
            }
            val fullMsg = if (t != null) "$message\n${t.stackTraceToString()}" else message
            append(sev, tag ?: "Solstice", fullMsg)
        }
    }

    companion object {
        const val MAX_CAPACITY = 500
    }
}
