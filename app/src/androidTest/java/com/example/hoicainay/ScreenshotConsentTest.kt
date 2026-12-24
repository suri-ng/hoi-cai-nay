package com.example.hoicainay

import android.graphics.Bitmap
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hoicainay.ui.HomeScreen
import com.example.hoicainay.ui.assistant.AssistantUiState
import com.example.hoicainay.ui.assistant.ScreenshotAttachment
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ScreenshotConsentTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun previewAndDismissNeverSendAndRemovalLeavesTextOnly() {
        val image = ScreenshotAttachment(Bitmap.createBitmap(45, 80, Bitmap.Config.ARGB_8888), byteArrayOf(1))
        var attachment by mutableStateOf<ScreenshotAttachment?>(image)
        val sent = mutableListOf<ScreenshotAttachment?>()
        compose.setContent {
            HomeScreen(
                state = AssistantUiState(question = "Tôi nên bấm gì?", screenshot = attachment),
                active = true,
                settingsNavigator = null,
                onBeforeLeavingChat = {},
                onQuestionChange = {},
                onScreenshotSelected = {},
                onRemoveScreenshot = { attachment = null },
                onSend = { sent.add(it) },
                onTopic = { _, _ -> },
                onAnswer = { _, _, _ -> },
                onClarify = { _, _ -> },
                onStopReply = {},
                onRetry = {},
                onResumeGuide = {},
                onPreferences = {}
            )
        }

        val send = compose.onNodeWithContentDescription(text(R.string.send_question))
        send.performClick()
        compose.runOnIdle { assertEquals(emptyList<ScreenshotAttachment?>(), sent) }
        compose.onNodeWithText(text(R.string.go_back)).performClick()
        compose.runOnIdle { assertEquals(emptyList<ScreenshotAttachment?>(), sent) }

        compose.onNodeWithText(text(R.string.screenshot_remove)).performClick()
        send.performClick()
        compose.runOnIdle {
            assertEquals(listOf<ScreenshotAttachment?>(null), sent)
            attachment = image
        }
        send.performClick()
        compose.onNodeWithText(text(R.string.screenshot_confirm)).performClick()
        compose.runOnIdle { assertEquals(listOf(null, image), sent) }
    }

    private fun text(id: Int): String =
        InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
}
