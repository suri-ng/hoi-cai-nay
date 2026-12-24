package com.example.hoicainay

import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hoicainay.ui.GuidanceReply
import com.example.hoicainay.ui.HomeScreen
import com.example.hoicainay.ui.VoiceInput
import com.example.hoicainay.ui.assistant.AssistantUiState
import com.example.hoicainay.ui.assistant.GuideTopic
import com.example.hoicainay.ui.assistant.OfflineGuides
import com.example.hoicainay.ui.theme.HoiCaiNayTheme
import com.example.hoicainay.voice.AssistantVoice
import com.example.hoicainay.voice.recognitionErrorMessage
import com.example.hoicainay.voice.vietnameseNarrationError
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AssistantAccessibilityTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun voiceAndTextControlsStayReachableAtLargeFontScale() {
        var sendCount = 0
        compose.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 660.dp))) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                    HoiCaiNayTheme {
                        HomeScreen(
                            state = AssistantUiState(question = "Wi-Fi không vào được."),
                            active = true,
                            settingsNavigator = null,
                            onBeforeLeavingChat = {},
                            onQuestionChange = {},
                            onScreenshotSelected = {},
                            onRemoveScreenshot = {},
                            onSend = { sendCount++ },
                            onTopic = { _, _ -> },
                            onAnswer = { _, _, _ -> },
                            onClarify = { _, _ -> },
                            onStopReply = {},
                            onRetry = {},
                            onResumeGuide = {},
                            onPreferences = {}
                        )
                    }
                }
            }
        }

        for (id in listOf(R.string.speak, R.string.attach_screenshot, R.string.send_question)) {
            compose.onNodeWithContentDescription(text(id))
                .assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        }
        compose.onNode(hasSetTextAction()).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.send_question)).performClick()
        compose.runOnIdle { assertEquals(1, sendCount) }
    }

    @Test
    fun recognitionFailureKeepsTheMicrophoneControlVisible() {
        compose.setContent {
            val context = LocalContext.current.applicationContext
            val voice = remember(context) {
                AssistantVoice(context).apply {
                    showInputMessage(recognitionErrorMessage(SpeechRecognizer.ERROR_NETWORK))
                }
            }
            DisposableEffect(voice) { onDispose { voice.close() } }
            Column { VoiceInput(voice, active = true, draft = "Câu hỏi đã nhập", onTranscript = {}) }
        }

        compose.onNodeWithText(text(R.string.voice_network_error)).assertIsDisplayed()
        compose.onNodeWithContentDescription(text(R.string.speak)).assertIsDisplayed()
    }

    @Test
    fun unavailableSettingsAndMissingVietnameseNarrationKeepTheGuideReadable() {
        val session = OfflineGuides[GuideTopic.WIFI].start()
        compose.setContent {
            GuidanceReply(
                session = session,
                introduction = null,
                active = true,
                settingsNavigator = null,
                onBeforeOpeningSettings = {},
                onAnswer = { _, _ -> },
                reading = false,
                narrationMessage = vietnameseNarrationError(TextToSpeech.LANG_MISSING_DATA),
                onNarration = {}
            )
        }

        val setting = text(R.string.settings_unavailable)
        compose.waitUntil(15_000) { compose.onAllNodesWithText(setting).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(setting).assertIsDisplayed()
        compose.onNodeWithText(text(session.step.destination!!.manualInstructions)).assertIsDisplayed()
        compose.onNodeWithText(text(R.string.narration_language_unavailable)).assertIsDisplayed()
        compose.onNodeWithText(text(session.step.instruction)).assertIsDisplayed()
    }

    private fun text(resource: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(resource)
}
