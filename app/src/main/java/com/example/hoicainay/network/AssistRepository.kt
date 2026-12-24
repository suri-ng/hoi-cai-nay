package com.example.hoicainay.network

import com.example.hoicainay.ui.assistant.GuideTopic
import com.example.hoicainay.ui.assistant.OfflineGuides
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.io.IOException
import java.util.Base64
import java.util.Locale
import java.util.concurrent.TimeUnit

internal const val MAX_ASSIST_HISTORY = 6
private const val MAX_REPLY_LENGTH = 300
private const val MAX_CHOICE_LENGTH = 80

internal enum class AssistRole(val wireValue: String) { USER("user"), ASSISTANT("assistant") }

internal data class AssistTurn(val role: AssistRole, val text: String)

internal sealed interface AssistResult {
    data class Guide(val topic: GuideTopic, val message: String, val stepId: String? = null) : AssistResult
    data class Clarification(val message: String, val options: List<String>) : AssistResult
    data class Unsupported(val message: String) : AssistResult
    data class Screen(val message: String, val steps: List<String>) : AssistResult
    data object Disabled : AssistResult
    data object Unavailable : AssistResult
}

internal interface AssistApi {
    @POST("assist")
    suspend fun assist(@Body request: JsonObject): Response<JsonObject>
}

internal class AssistRepository(baseUrl: String, client: OkHttpClient = createAssistClient()) {
    private val api = baseUrl.takeIf(String::isNotBlank)?.let { url ->
        Retrofit.Builder()
            .baseUrl(url)
            .client(client)
            .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(AssistApi::class.java)
    }

    suspend fun ask(
        question: String,
        history: List<AssistTurn> = emptyList(),
        activeGuide: GuideTopic? = null,
        screenshotJpeg: ByteArray? = null
    ): AssistResult {
        val service = api ?: return AssistResult.Disabled
        val payload = buildJsonObject {
            put("question", question)
            if (history.isNotEmpty()) {
                put("history", buildJsonArray {
                    history.takeLast(MAX_ASSIST_HISTORY).forEach { turn ->
                        add(buildJsonObject {
                            put("role", turn.role.wireValue)
                            put("text", turn.text.take(MAX_REPLY_LENGTH))
                        })
                    }
                })
            }
            if (activeGuide != null) put("active_guide_id", activeGuide.id)
            if (screenshotJpeg != null) {
                put("screenshot", buildJsonObject {
                    put("mime_type", "image/jpeg")
                    put("data", Base64.getEncoder().encodeToString(screenshotJpeg))
                })
            }
        }
        return try {
            val response = service.assist(payload)
            if (!response.isSuccessful) {
                response.errorBody()?.close()
                return AssistResult.Unavailable
            }
            response.body()?.toResult(hasScreenshot = screenshotJpeg != null) ?: AssistResult.Unavailable
        } catch (_: IOException) {
            AssistResult.Unavailable
        } catch (_: SerializationException) {
            AssistResult.Unavailable
        }
    }
}

private fun createAssistClient(): OkHttpClient = OkHttpClient.Builder()
    .callTimeout(12, TimeUnit.SECONDS)
    .connectTimeout(1500, TimeUnit.MILLISECONDS)
    .readTimeout(11, TimeUnit.SECONDS)
    .retryOnConnectionFailure(false)
    .followRedirects(false)
    .build()

private fun JsonObject.toResult(hasScreenshot: Boolean): AssistResult {
    val message = stringField("message")?.trim()
    if (message.isNullOrEmpty() || message.length > MAX_REPLY_LENGTH) return AssistResult.Unavailable

    return when (stringField("status")) {
        "guide" -> {
            val id = stringField("guide_id")
            val topic = GuideTopic.entries.firstOrNull { it.id == id }
            if (topic == null) return AssistResult.Unavailable
            val requiredFields = setOf("status", "message", "guide_id")
            when (keys) {
                requiredFields -> AssistResult.Guide(topic, message)
                requiredFields + "step_id" -> {
                    val stepId = stringField("step_id")
                    if (topic == GuideTopic.SOUND && stepId == "ringtone" && OfflineGuides[topic].resume(stepId) != null) {
                        AssistResult.Guide(topic, message, stepId)
                    } else {
                        AssistResult.Unavailable
                    }
                }
                else -> AssistResult.Unavailable
            }
        }
        "clarify" -> {
            if (keys != setOf("status", "message", "options")) return AssistResult.Unavailable
            val items = this["options"] as? JsonArray ?: return AssistResult.Unavailable
            if (items.size !in 2..4) return AssistResult.Unavailable
            val options = items.map {
                val option = (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.trim()
                if (option.isNullOrEmpty() || option.length > MAX_CHOICE_LENGTH) return AssistResult.Unavailable
                option
            }
            if (options.distinctBy { it.lowercase(Locale.ROOT) }.size != options.size) {
                return AssistResult.Unavailable
            }
            AssistResult.Clarification(message, options)
        }
        "screen" -> {
            if (!hasScreenshot || keys != setOf("status", "message", "steps")) return AssistResult.Unavailable
            val items = this["steps"] as? JsonArray ?: return AssistResult.Unavailable
            if (items.size !in 1..2) return AssistResult.Unavailable
            val steps = items.map {
                val step = (it as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content?.trim()
                if (step.isNullOrEmpty() || step.length > MAX_CHOICE_LENGTH) return AssistResult.Unavailable
                step
            }
            AssistResult.Screen(message, steps)
        }
        "unsupported" -> if (keys == setOf("status", "message")) {
            AssistResult.Unsupported(message)
        } else {
            AssistResult.Unavailable
        }
        else -> AssistResult.Unavailable
    }
}

private fun JsonObject.stringField(name: String): String? =
    (this[name] as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
