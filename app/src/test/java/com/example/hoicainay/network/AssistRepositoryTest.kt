package com.example.hoicainay.network

import com.example.hoicainay.ui.assistant.GuideTopic
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import java.util.concurrent.TimeUnit

class AssistRepositoryTest {
    @get:Rule
    val server = MockWebServer()

    @Test
    fun postsOnlyTheQuestionAndMapsAKnownGuide() = runBlocking {
        server.enqueue(json("""{"status":"guide","guide_id":"wifi","message":"Ta cùng kiểm tra Wi-Fi nhé."}"""))
        val question = "Wi-Fi không vào được"
        val response = repository().ask(question)

        assertEquals(AssistResult.Guide(GuideTopic.WIFI, "Ta cùng kiểm tra Wi-Fi nhé."), response)
        val request = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals("/assist", request.path)
        assertEquals("POST", request.method)
        assertEquals(buildJsonObject { put("question", question) }, Json.parseToJsonElement(request.body.readUtf8()))
    }

    @Test
    fun sendsBoundedHistoryAndReadsClarificationChoices() = runBlocking {
        server.enqueue(json("""{"status":"clarify","message":"Bạn mất tiếng khi nào?","options":["Khi gọi","Khi phát video"]}"""))
        val history = (0..7).map { index -> AssistTurn(AssistRole.USER, "Câu ${index}") }
        val repository = repository()

        val reply = repository.ask("Máy mất tiếng.", history, GuideTopic.SOUND)
        assertEquals(AssistResult.Clarification("Bạn mất tiếng khi nào?", listOf("Khi gọi", "Khi phát video")), reply)
        val payload = Json.parseToJsonElement(checkNotNull(server.takeRequest(1, TimeUnit.SECONDS)).body.readUtf8())
        assertEquals(buildJsonObject {
            put("question", "Máy mất tiếng.")
            put("active_guide_id", "sound")
            put("history", buildJsonArray {
                for (index in 2..7) add(buildJsonObject {
                    put("role", "user")
                    put("text", "Câu ${index}")
                })
            })
        }, payload)
    }

    @Test
    fun sendsOneConfirmedImageAndAcceptsScreenStepsOnlyForThatRequest() = runBlocking {
        val body = """{"status":"screen","message":"Ảnh có thể là phần Wi-Fi.","steps":["Xem **Wi-Fi**."]}"""
        server.enqueue(json(body))
        server.enqueue(json(body))
        val repository = repository()
        val question = "Tôi nên bấm gì?"
        val result = repository.ask(question, screenshotJpeg = byteArrayOf(1, 2, 3))

        assertEquals(AssistResult.Screen("Ảnh có thể là phần Wi-Fi.", listOf("Xem **Wi-Fi**.")), result)
        val withImage = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals(buildJsonObject {
            put("question", question)
            put("screenshot", buildJsonObject {
                put("mime_type", "image/jpeg")
                put("data", "AQID")
            })
        }, Json.parseToJsonElement(withImage.body.readUtf8()))

        assertEquals(AssistResult.Unavailable, repository.ask(question))
        val withoutImage = checkNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertEquals(buildJsonObject { put("question", question) }, Json.parseToJsonElement(withoutImage.body.readUtf8()))
    }

    @Test
    fun opensOnlyTheVerifiedRingtoneStep() = runBlocking {
        val repository = repository()
        server.enqueue(json("""{"status":"guide","guide_id":"sound","step_id":"ringtone","message":"Kiểm tra nhạc chuông nhé."}"""))
        server.enqueue(json("""{"status":"guide","guide_id":"wifi","step_id":"ringtone","message":"Kiểm tra Wi-Fi nhé."}"""))
        assertEquals(AssistResult.Guide(GuideTopic.SOUND, "Kiểm tra nhạc chuông nhé.", "ringtone"), repository.ask("Chuông"))
        assertEquals(AssistResult.Unavailable, repository.ask("Wi-Fi"))
    }

    @Test(timeout = 5_000)
    fun cancellingARequestDoesNotReturnAFallbackResult() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        var result: AssistResult? = null
        val call = launch { result = repository().ask("Wi-Fi") }
        yield()
        checkNotNull(server.takeRequest(2, TimeUnit.SECONDS))
        call.cancelAndJoin()
        assertEquals(null, result)
        assertEquals(true, call.isCancelled)
    }

    @Test
    fun returnsValidatedUnsupportedReply() = runBlocking {
        server.enqueue(json("""{"status":"unsupported","message":"Bạn có thể chọn một gợi ý."}"""))
        assertEquals(AssistResult.Unsupported("Bạn có thể chọn một gợi ý."), repository().ask("Máy nóng quá."))
    }

    @Test
    fun rejectsMalformedRepliesAndUnknownGuideIds() = runBlocking {
        val repository = repository()
        for (body in listOf(
            "not json",
            """{"status":"guide","guide_id":"other","message":"Không hợp lệ."}""",
            """{"status":"guide","guide_id":"wifi","message":true}""",
            """{"status":"guide","guide_id":"wifi","message":" "}""",
            """{"status":"unsupported","message":"Chọn một gợi ý.","guide_id":"wifi"}""",
            """{"status":"clarify","message":"Bạn thấy gì?","options":["Có","có"]}""",
            """{"status":"clarify","message":"Bạn thấy gì?","options":["Có"]}""",
            """{"status":"clarify","message":"Bạn thấy gì?","options":["Có","Không"],"guide_id":"wifi"}"""
        )) {
            server.enqueue(json(body))
            assertEquals(body, AssistResult.Unavailable, repository.ask("Wi-Fi"))
        }
    }

    @Test
    fun fallsBackWhenTheBackendRejectsTheRequestOrDisconnects() = runBlocking {
        val repository = repository()
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(AssistResult.Unavailable, repository.ask("Wi-Fi"))
        assertEquals(AssistResult.Unavailable, repository.ask("Wi-Fi"))
    }

    @Test(timeout = 5_000)
    fun fallsBackWhenTheBackendDoesNotRespond() = runBlocking {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val client = OkHttpClient.Builder().callTimeout(250, TimeUnit.MILLISECONDS).build()
        val repository = AssistRepository(server.url("/").toString(), client)
        assertEquals(AssistResult.Unavailable, repository.ask("Wi-Fi"))
    }

    @Test
    fun emptyEndpointKeepsTheAppOffline() = runBlocking {
        assertEquals(AssistResult.Disabled, AssistRepository("").ask("Wi-Fi"))
        assertEquals(0, server.requestCount)
    }

    private fun repository() = AssistRepository(server.url("/").toString())

    private fun json(body: String) = MockResponse()
        .setHeader("Content-Type", "application/json; charset=utf-8")
        .setBody(body)
}
