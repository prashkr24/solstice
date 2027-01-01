package app.solstice.jellyfin.feature.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Wraps Android's [SpeechRecognizer] with live RMS level updates, partial transcripts,
 * an 8-second timeout fallback to the best partial result, and deterministic cleanup.
 */
class VoiceSearchController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onListeningStarted: () -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onCountdownTick: (Int) -> Unit,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var timeoutJob: Job? = null
    private var latestPartial: String = ""
    private var active: Boolean = false

    fun startListening() {
        stopListening()
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Voice recognition is not available on this device.")
            return
        }

        latestPartial = ""
        active = true

        val instance = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (instance == null) {
            active = false
            onError("Unable to initialize voice recognizer.")
            return
        }
        recognizer = instance

        instance.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onListeningStarted()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    // Map typical Android SpeechRecognizer range (-2 dB .. 10 dB) into 0f..1f
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    onRmsChanged(normalized)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    val fallback = latestPartial.trim()
                    cleanupInternal()
                    if (fallback.isNotEmpty()) {
                        onFinalResult(fallback)
                    } else {
                        onError(errorMessageFor(error))
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                        .ifEmpty { latestPartial.trim() }
                    cleanupInternal()
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    } else {
                        onError("No speech detected. Please try again.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        latestPartial = partial
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            },
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        }

        onListeningStarted()
        runCatching { instance.startListening(intent) }.onFailure {
            cleanupInternal()
            onError(it.message ?: "Failed to start voice input.")
            return
        }

        timeoutJob = scope.launch {
            for (remaining in TIMEOUT_SECONDS downTo 1) {
                onCountdownTick(remaining)
                delay(1_000L)
            }
            if (active) {
                val fallback = latestPartial.trim()
                cleanupInternal()
                if (fallback.isNotEmpty()) {
                    onFinalResult(fallback)
                } else {
                    onError("Voice search timed out. Tap microphone to try again.")
                }
            }
        }
    }

    fun stopListening() {
        cleanupInternal()
    }

    fun destroy() {
        cleanupInternal()
    }

    private fun cleanupInternal() {
        active = false
        timeoutJob?.cancel()
        timeoutJob = null
        recognizer?.let { rec ->
            runCatching { rec.cancel() }
            runCatching { rec.destroy() }
        }
        recognizer = null
    }

    private fun errorMessageFor(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required for voice search."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error during voice search."
        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking closer to the mic."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard before timeout."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy. Try again."
        else -> "Voice search failed (code $code)."
    }

    companion object {
        const val TIMEOUT_SECONDS = 8
    }
}
