package com.example.hoicainay

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hoicainay.network.AssistResult
import com.example.hoicainay.ui.assistant.AssistantUiState
import com.example.hoicainay.ui.assistant.AssistantViewModel
import com.example.hoicainay.ui.assistant.ChatMessage
import com.example.hoicainay.ui.assistant.GuideChoice
import com.example.hoicainay.ui.assistant.GuideProgressStore
import com.example.hoicainay.ui.assistant.GuideTopic
import com.example.hoicainay.ui.assistant.VoiceSpeed
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantRecoveryTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val application = instrumentation.targetContext.applicationContext as Application
    private val preferences = application.getSharedPreferences("assistant_recovery_test", Context.MODE_PRIVATE)
    private val calls = LinkedBlockingQueue<Call>()
    private val models = mutableListOf<AssistantViewModel>()

    private class Call(val question: String, val guide: GuideTopic?, val image: ByteArray?) {
        val reply = CompletableDeferred<AssistResult>()
        val finished = CompletableDeferred<Unit>()
    }

    @After
    fun cleanUp() {
        main { models.forEach { it.viewModelScope.cancel() } }
        assertTrue(preferences.edit().clear().commit())
    }

    @Test
    fun failedImageKeepsCurrentGuideAndRetrySendsOnlyTheQuestion() {
        val assistant = model()
        openWifiFollowUp(assistant)
        val question = "Tôi nên bấm gì ở đây?"
        withScreenshot(assistant, question) {
            val upload = nextCall()
            assertEquals(GuideTopic.WIFI, upload.guide)
            assertNotNull(upload.image)
            upload.reply.complete(AssistResult.Unavailable)
            val fallback = await(assistant) { ChatMessage.ServiceUnavailable in it.messages }
            assertEquals("follow_up", fallback.guideToSave()?.step?.id)

            main { assistant.retryReply(fallback.messages.lastIndex - 1) }
            val retry = nextCall()
            assertEquals(question, retry.question)
            assertEquals(GuideTopic.WIFI, retry.guide)
            assertNull(retry.image)
            retry.reply.complete(AssistResult.Clarification("Bạn thấy chữ gì?", listOf("Wi-Fi", "Chữ khác")))
            val result = await(assistant) { it.messages.lastOrNull() is ChatMessage.Clarification }
            assertEquals(listOf(ChatMessage.User(question)), result.messages.filterIsInstance<ChatMessage.User>()
                .filter { it.text == question })
        }
    }

    @Test
    fun stoppingAnImageRequestCancelsItAndColdStateKeepsOnlyProgressAndSpeed() {
        val assistant = model()
        openWifiFollowUp(assistant)
        main { assistant.selectVoiceSpeed(VoiceSpeed.SLOW) }
        withScreenshot(assistant, "Ảnh hơi mờ.") {
            val upload = nextCall()
            main { assistant.stopReply() }
            runBlocking { withTimeout(15_000) { upload.finished.await() } }
            assertEquals(ChatMessage.Stopped, assistant.state.value.messages.last())
            main { assistant.editQuestion("Bản nháp chỉ có trong bộ nhớ.") }

            val restored = model().state.value
            assertEquals("", restored.question)
            assertNull(restored.screenshot)
            assertEquals(VoiceSpeed.SLOW, restored.voiceSpeed)
            assertEquals("follow_up", restored.guideToSave()?.step?.id)
            assertEquals(1, restored.messages.size)
            assertEquals(
                mapOf("guide_id" to "wifi", "step_id" to "follow_up", "voice_speed" to "SLOW"),
                preferences.all
            )
        }
    }

    private fun model(): AssistantViewModel {
        lateinit var assistant: AssistantViewModel
        main {
            assistant = AssistantViewModel(application, SavedStateHandle(), GuideProgressStore(preferences)) {
                    question, _, activeGuide, image ->
                val call = Call(question, activeGuide, image)
                calls.add(call)
                try {
                    call.reply.await()
                } finally {
                    call.finished.complete(Unit)
                }
            }
            models += assistant
        }
        return assistant
    }

    private fun openWifiFollowUp(assistant: AssistantViewModel) = main {
        assistant.chooseTopic(GuideTopic.WIFI, "Tại sao không vào Wi-Fi được?")
        assistant.answer(1, GuideChoice.NOT_WORKED, "Chưa được")
    }

    private fun withScreenshot(assistant: AssistantViewModel, question: String, action: () -> Unit) {
        val file = File.createTempFile("screenshot-test", ".png", application.cacheDir)
        try {
            val bitmap = Bitmap.createBitmap(48, 80, Bitmap.Config.ARGB_8888)
            try {
                file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally {
                bitmap.recycle()
            }
            main {
                assistant.editQuestion(question)
                assistant.selectScreenshot(Uri.fromFile(file))
            }
            val draft = await(assistant) { it.screenshot != null }
            main {
                assertFalse(assistant.submitQuestion())
                assertTrue(assistant.submitQuestion(draft.screenshot))
            }
            action()
        } finally {
            file.delete()
        }
    }

    private fun nextCall(): Call = checkNotNull(calls.poll(15, TimeUnit.SECONDS))

    private fun await(assistant: AssistantViewModel, predicate: (AssistantUiState) -> Boolean) =
        runBlocking { withTimeout(15_000) { assistant.state.first(predicate) } }

    private fun main(action: () -> Unit) = instrumentation.runOnMainSync { action() }
}
