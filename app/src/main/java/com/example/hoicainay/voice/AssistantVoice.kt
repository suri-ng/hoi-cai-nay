package com.example.hoicainay.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.example.hoicainay.R
import java.util.Locale

private const val VIETNAMESE = "vi-VN"
private const val WAIT_FOR_SPEECH_MS = 12_000L
private const val MAX_SPEECH_MS = 30_000L
private const val WAIT_FOR_RESULT_MS = 8_000L
private const val WAIT_FOR_VOICE_MS = 12_000L

internal enum class SpeechCapture { IDLE, LISTENING, PROCESSING }

@StringRes
internal fun recognitionErrorMessage(error: Int): Int = when (error) {
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT, SpeechRecognizer.ERROR_NO_MATCH -> R.string.voice_no_match
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> R.string.voice_network_error
    SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
        R.string.voice_language_unavailable
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> R.string.voice_permission_denied
    else -> R.string.voice_try_again
}

@StringRes
internal fun vietnameseNarrationError(availability: Int): Int? =
    R.string.narration_language_unavailable.takeIf { availability < TextToSpeech.LANG_AVAILABLE }

/** Owns one short recognition session or one narration at a time. Called on the main thread. */
internal class AssistantVoice(private val context: Context) {
    var capture by mutableStateOf(SpeechCapture.IDLE)
        private set

    @get:StringRes
    var inputMessage by mutableStateOf<Int?>(null)
        private set

    @get:StringRes
    var narrationMessage by mutableStateOf<Int?>(null)
        private set

    private data class Narration(val id: String, val text: String, val rate: Float)

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var restoreDraft: (() -> Unit)? = null
    private var engine: TextToSpeech? = null
    private var engineReady = false
    private var narration by mutableStateOf<Narration?>(null)
    private var nextUtterance = 0L
    private var closed = false

    val reading: Boolean get() = narration != null

    private val inputTimeout = Runnable { failInput(R.string.voice_timeout) }
    private val narrationTimeout = Runnable {
        stopReading()
        narrationMessage = R.string.narration_unavailable
    }

    fun canRecognize(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun showInputMessage(@StringRes message: Int?) {
        inputMessage = message
    }

    fun startListening(draft: String, onTranscript: (String) -> Unit) {
        if (capture != SpeechCapture.IDLE || closed) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            inputMessage = R.string.voice_permission_denied
            return
        }
        if (!canRecognize()) {
            inputMessage = R.string.voice_unavailable
            return
        }
        if (!stopReading()) {
            inputMessage = R.string.voice_try_again
            return
        }

        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, VIETNAMESE)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        inputMessage = null
        try {
            val session = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = session
            restoreDraft = { onTranscript(draft) }
            capture = SpeechCapture.LISTENING
            session.setRecognitionListener(object : RecognitionListener {
                private fun update(results: Bundle?): Boolean {
                    val words = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (words.isEmpty()) return false
                    val prefix = draft.trimEnd()
                    onTranscript(if (prefix.isEmpty()) words else "$prefix $words")
                    return true
                }

                override fun onBeginningOfSpeech() {
                    if (recognizer === session && capture == SpeechCapture.LISTENING) {
                        setInputDeadline(MAX_SPEECH_MS)
                    }
                }

                override fun onEndOfSpeech() {
                    if (recognizer === session) awaitResult()
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (recognizer === session) update(partialResults)
                }

                override fun onResults(results: Bundle?) {
                    if (recognizer !== session) return
                    val hasTranscript = update(results)
                    releaseInput(cancel = false)
                    inputMessage = if (hasTranscript) R.string.voice_review else R.string.voice_no_match
                }

                override fun onError(error: Int) {
                    if (recognizer !== session) return
                    releaseInput(cancel = false)
                    inputMessage = recognitionErrorMessage(error)
                }

                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            setInputDeadline(WAIT_FOR_SPEECH_MS)
            session.startListening(request)
        } catch (_: SecurityException) {
            failInput(R.string.voice_permission_denied)
        } catch (_: IllegalStateException) {
            failInput(R.string.voice_try_again)
        }
    }

    fun finishListening() {
        val session = recognizer ?: return
        if (capture != SpeechCapture.LISTENING) return
        awaitResult()
        try {
            session.stopListening()
        } catch (_: SecurityException) {
            failInput(R.string.voice_permission_denied)
        } catch (_: IllegalStateException) {
            failInput(R.string.voice_try_again)
        }
    }

    fun cancelInput(discardTranscript: Boolean = false) {
        val restore = restoreDraft
        releaseInput(cancel = true)
        if (discardTranscript) restore?.invoke()
        inputMessage = null
    }

    private fun awaitResult() {
        if (capture != SpeechCapture.LISTENING) return
        capture = SpeechCapture.PROCESSING
        setInputDeadline(WAIT_FOR_RESULT_MS)
    }

    private fun setInputDeadline(delay: Long) {
        main.removeCallbacks(inputTimeout)
        main.postDelayed(inputTimeout, delay)
    }

    private fun failInput(@StringRes message: Int) {
        releaseInput(cancel = true)
        inputMessage = message
    }

    private fun releaseInput(cancel: Boolean) {
        main.removeCallbacks(inputTimeout)
        val session = recognizer
        recognizer = null
        restoreDraft = null
        capture = SpeechCapture.IDLE
        if (cancel) session?.cancel()
        session?.destroy()
    }

    fun read(text: String, rate: Float) {
        if (capture != SpeechCapture.IDLE || closed || !stopReading()) return
        narrationMessage = null
        narration = Narration("guidance-${++nextUtterance}", text, rate)
        main.postDelayed(narrationTimeout, WAIT_FOR_VOICE_MS)

        if (engine == null) {
            engine = TextToSpeech(context) { status ->
                main.post {
                    if (!closed) initializeVoice(status)
                }
            }
        } else if (engineReady) {
            speak()
        }
    }

    private fun initializeVoice(status: Int) {
        val tts = engine ?: return
        if (status != TextToSpeech.SUCCESS) {
            tts.shutdown()
            engine = null
            finishNarration(R.string.narration_unavailable)
            return
        }

        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                main.post {
                    if (narration?.id == utteranceId) main.removeCallbacks(narrationTimeout)
                }
            }

            override fun onDone(utteranceId: String?) = complete(utteranceId, null)

            @Deprecated("Required by UtteranceProgressListener")
            override fun onError(utteranceId: String?) =
                complete(utteranceId, R.string.narration_unavailable)

            override fun onError(utteranceId: String?, errorCode: Int) =
                complete(utteranceId, R.string.narration_unavailable)

            override fun onStop(utteranceId: String?, interrupted: Boolean) =
                complete(utteranceId, null)
        })
        engineReady = true
        speak()
    }

    private fun speak() {
        val request = narration ?: return
        val tts = engine ?: return
        val languageError = vietnameseNarrationError(tts.setLanguage(Locale.forLanguageTag(VIETNAMESE)))
        if (languageError != null) {
            finishNarration(languageError)
        } else if (tts.setSpeechRate(request.rate) != TextToSpeech.SUCCESS ||
            tts.speak(request.text, TextToSpeech.QUEUE_FLUSH, null, request.id) != TextToSpeech.SUCCESS
        ) {
            finishNarration(R.string.narration_unavailable)
        }
    }

    private fun complete(id: String?, @StringRes message: Int?) {
        main.post {
            if (narration?.id == id && id != null) finishNarration(message)
        }
    }

    private fun finishNarration(@StringRes message: Int?) {
        main.removeCallbacks(narrationTimeout)
        narration = null
        narrationMessage = message
    }

    fun stopReading(): Boolean {
        if (narration == null) return true
        if (engineReady && engine?.stop() != TextToSpeech.SUCCESS) return false
        finishNarration(null)
        return true
    }

    fun interrupt() {
        if (capture != SpeechCapture.IDLE) cancelInput()
        if (!stopReading()) {
            engine?.shutdown()
            engine = null
            engineReady = false
            finishNarration(null)
        }
    }

    fun close() {
        closed = true
        interrupt()
        engine?.shutdown()
        engine = null
    }
}
