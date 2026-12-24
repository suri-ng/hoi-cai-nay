package com.example.hoicainay.ui.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantUiStateTest {
    @Test
    fun questionCanBeSentOnlyWithTextAndNoPendingWork() {
        val draft = AssistantUiState(question = "Wi-Fi?")
        assertTrue(draft.canSend)
        assertFalse(draft.copy(question = "  ").canSend)
        assertFalse(draft.copy(preparingScreenshot = true).canSend)
        assertFalse(draft.copy(messages = listOf(ChatMessage.Waiting)).canSend)
    }

    @Test
    fun interruptedRequestKeepsTheCurrentGuideAndFinishedGuideClearsIt() {
        val guide = OfflineGuides[GuideTopic.WIFI].start()
        val messages = listOf(ChatMessage.Guidance(guide), ChatMessage.User("Tôi cần giúp thêm."))
        assertEquals(guide, AssistantUiState(messages = messages + ChatMessage.Waiting).guideToSave())
        assertEquals(guide, AssistantUiState(messages = messages + ChatMessage.Stopped).guideToSave())
        assertNull(AssistantUiState(messages = messages + ChatMessage.Completion(GuideEnd.RESOLVED)).guideToSave())
    }

    @Test
    fun screenshotReplyKeepsTheGuideItCanResume() {
        val guide = OfflineGuides[GuideTopic.SOUND].start()
        val reply = ChatMessage.Screen("Ảnh hơi mờ.", listOf("Cho tôi biết chữ ở đầu màn hình."), guide)
        assertEquals(guide, AssistantUiState(messages = listOf(reply)).guideToSave())
    }
}
