package com.example.hoicainay.voice

import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.example.hoicainay.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssistantVoiceTest {
    @Test
    fun recognitionErrorsProvideTheRelevantRecoveryMessage() {
        val errors = mapOf(
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS to R.string.voice_permission_denied,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT to R.string.voice_network_error,
            SpeechRecognizer.ERROR_NO_MATCH to R.string.voice_no_match,
            SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE to R.string.voice_language_unavailable,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY to R.string.voice_try_again
        )
        errors.forEach { (error, expected) -> assertEquals(expected, recognitionErrorMessage(error)) }
    }

    @Test
    fun narratorReportsMissingVietnameseAndAcceptsSupportedVoices() {
        assertEquals(R.string.narration_language_unavailable, vietnameseNarrationError(TextToSpeech.LANG_MISSING_DATA))
        assertEquals(R.string.narration_language_unavailable, vietnameseNarrationError(TextToSpeech.LANG_NOT_SUPPORTED))
        assertNull(vietnameseNarrationError(TextToSpeech.LANG_AVAILABLE))
        assertNull(vietnameseNarrationError(TextToSpeech.LANG_COUNTRY_AVAILABLE))
    }
}
