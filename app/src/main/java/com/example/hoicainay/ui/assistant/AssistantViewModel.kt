package com.example.hoicainay.ui.assistant

import android.app.Application
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.core.os.BundleCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.hoicainay.BuildConfig
import com.example.hoicainay.R
import com.example.hoicainay.network.AssistRepository
import com.example.hoicainay.network.AssistResult
import com.example.hoicainay.network.AssistRole
import com.example.hoicainay.network.AssistTurn
import com.example.hoicainay.network.MAX_ASSIST_HISTORY
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class VoiceSpeed(@get:StringRes val label: Int, val rate: Float) {
    SLOW(R.string.speed_slow, 0.8f),
    NORMAL(R.string.speed_normal, 1.0f),
    FAST(R.string.speed_fast, 1.2f)
}

internal sealed interface ChatMessage {
    data class User(val text: String) : ChatMessage
    data class Guidance(val session: GuideSession, val introduction: String? = null) : ChatMessage
    data class Completion(val outcome: GuideEnd) : ChatMessage
    data class Clarification(val message: String, val options: List<String>) : ChatMessage
    data class Unsupported(val message: String? = null) : ChatMessage
    data object Waiting : ChatMessage
    data object Stopped : ChatMessage
    data object ServiceUnavailable : ChatMessage
}

internal const val MAX_QUESTION_LENGTH = 300
private const val LEGACY_STATE_KEY = "mock_assistant"

internal data class AssistantUiState(
    val question: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val voiceSpeed: VoiceSpeed = VoiceSpeed.NORMAL
) {
    val awaitingReply: Boolean get() = messages.lastOrNull() == ChatMessage.Waiting
}

internal class AssistantViewModel(
    application: Application,
    savedStateHandle: SavedStateHandle
) : AndroidViewModel(application) {
    private val store = GuideProgressStore(application)
    private val repository = AssistRepository(BuildConfig.ASSIST_BASE_URL)
    private val mutableState = MutableStateFlow(restore(savedStateHandle.remove<Bundle>(LEGACY_STATE_KEY)))
    val state = mutableState.asStateFlow()
    private var requestJob: Job? = null

    fun editQuestion(question: String) {
        val current = mutableState.value
        mutableState.value = current.copy(question = question.take(MAX_QUESTION_LENGTH))
    }

    fun submitQuestion(): Boolean {
        val current = mutableState.value
        val question = current.question.trim()
        if (question.isEmpty() || current.awaitingReply) return false

        send(current.copy(question = ""), question)
        return true
    }

    fun clarify(replyIndex: Int, option: String) {
        val current = mutableState.value
        if (replyIndex != current.messages.lastIndex) return
        val clarification = current.messages.lastOrNull() as? ChatMessage.Clarification ?: return
        if (option in clarification.options) send(current, option)
    }

    fun stopReply() {
        val current = mutableState.value
        if (!current.awaitingReply) return
        requestJob?.cancel()
        requestJob = null
        update(current.copy(messages = current.messages.dropLast(1) + ChatMessage.Stopped))
    }

    fun retryReply(replyIndex: Int) {
        val current = mutableState.value
        val messages = current.messages
        val reply = messages.getOrNull(replyIndex)
        val tailSize = when {
            reply == ChatMessage.Stopped && replyIndex == messages.lastIndex -> 2
            reply == ChatMessage.ServiceUnavailable && replyIndex == messages.lastIndex - 1 -> 3
            else -> return
        }
        val question = (messages.getOrNull(messages.size - tailSize) as? ChatMessage.User)?.text ?: return
        send(current.copy(messages = messages.dropLast(tailSize)), question)
    }

    private fun send(current: AssistantUiState, question: String) {
        val conversation = current.messages
        val activeGuide = (conversation.lastOrNull() as? ChatMessage.Guidance)?.session?.guide?.topic
        mutableState.value = current.copy(messages = conversation + ChatMessage.User(question) + ChatMessage.Waiting)
        requestJob = viewModelScope.launch {
            val result = repository.ask(question, history(conversation), activeGuide)
            ensureActive()
            val reply = when (result) {
                is AssistResult.Guide -> {
                    val guide = OfflineGuides[result.topic]
                    ChatMessage.Guidance(guide.resume(result.stepId) ?: guide.start(), result.message)
                }
                is AssistResult.Clarification -> ChatMessage.Clarification(result.message, result.options)
                is AssistResult.Unsupported -> localReply(question, conversation, result.message)
                AssistResult.Disabled, AssistResult.Unavailable -> localReply(question, conversation)
            }
            val latest = mutableState.value
            val previous = latest.messages.dropLast(1)
            val messages = if (result == AssistResult.Unavailable) {
                previous + ChatMessage.ServiceUnavailable + reply
            } else {
                previous + reply
            }
            update(latest.copy(messages = messages))
        }
    }

    private fun history(messages: List<ChatMessage>): List<AssistTurn> {
        val app = getApplication<Application>()
        return messages.asReversed().asSequence().mapNotNull { message ->
            when (message) {
                is ChatMessage.User -> AssistTurn(AssistRole.USER, message.text)
                is ChatMessage.Guidance -> {
                    val step = message.session.step
                    val text = listOfNotNull(message.introduction, app.getString(step.instruction), app.getString(step.question))
                        .joinToString(" ")
                    AssistTurn(AssistRole.ASSISTANT, text)
                }
                is ChatMessage.Clarification -> AssistTurn(AssistRole.ASSISTANT, message.message)
                is ChatMessage.Unsupported -> AssistTurn(
                    AssistRole.ASSISTANT, message.message ?: app.getString(R.string.question_unsupported)
                )
                is ChatMessage.Completion -> AssistTurn(
                    AssistRole.ASSISTANT,
                    app.getString(if (message.outcome == GuideEnd.RESOLVED) R.string.resolved_title else R.string.needs_help_body)
                )
                ChatMessage.Waiting, ChatMessage.Stopped, ChatMessage.ServiceUnavailable -> null
            }
        }.take(MAX_ASSIST_HISTORY).toList().asReversed()
    }

    fun chooseTopic(topic: GuideTopic, question: String) {
        val current = mutableState.value
        if (current.awaitingReply || current.messages.lastOrNull() is ChatMessage.Guidance) return
        val reply = ChatMessage.Guidance(OfflineGuides[topic].start())
        update(current.copy(messages = current.messages + ChatMessage.User(question) + reply))
    }

    fun answer(replyIndex: Int, choice: GuideChoice, label: String) {
        val current = mutableState.value
        if (replyIndex != current.messages.lastIndex) return
        val guidance = current.messages.lastOrNull() as? ChatMessage.Guidance ?: return
        val reply = when (val next = guidance.session.answer(choice)) {
            is GuideStep -> ChatMessage.Guidance(guidance.session.copy(step = next))
            is GuideEnd -> ChatMessage.Completion(next)
            null -> return
        }
        update(current.copy(messages = current.messages + ChatMessage.User(label) + reply))
    }

    fun selectVoiceSpeed(speed: VoiceSpeed) {
        update(mutableState.value.copy(voiceSpeed = speed))
    }

    private fun localReply(
        question: String,
        conversation: List<ChatMessage>,
        unsupportedMessage: String? = null
    ): ChatMessage {
        val clarification = conversation.lastOrNull() as? ChatMessage.Clarification
        val topic = GuideTopic.fromQuestion(question) ?: if (clarification != null && question in clarification.options) {
            val previousQuestion = conversation.filterIsInstance<ChatMessage.User>().lastOrNull()
            previousQuestion?.let { GuideTopic.fromQuestion(it.text) }
        } else {
            null
        }
        return topic?.let { ChatMessage.Guidance(OfflineGuides[it].start()) }
            ?: ChatMessage.Unsupported(unsupportedMessage)
    }

    private fun update(state: AssistantUiState) {
        val unfinished = state.awaitingReply || state.messages.lastOrNull() == ChatMessage.Stopped
        val replyIndex = state.messages.lastIndex - if (unfinished) 2 else 0
        val guidance = state.messages.getOrNull(replyIndex) as? ChatMessage.Guidance
        store.save(SavedGuideProgress(guidance?.session, state.voiceSpeed))
        mutableState.value = state
    }

    private fun restore(legacy: Bundle?): AssistantUiState {
        val progress = store.load() ?: legacy?.let { saved ->
            val latest = BundleCompat.getParcelableArrayList(saved, "messages", Bundle::class.java)
                ?.lastOrNull() ?: saved
            val session = if (latest.getString("outcome") == null) {
                restoreMockSession(latest.getString("topic"), latest.getBoolean("followUp"))
            } else {
                null
            }
            val speed = VoiceSpeed.entries.firstOrNull { it.name == saved.getString("voiceSpeed") }
                ?: VoiceSpeed.NORMAL
            SavedGuideProgress(session, speed).also(store::save)
        } ?: return AssistantUiState()

        return AssistantUiState(
            messages = listOfNotNull(progress.session?.let { ChatMessage.Guidance(it) }),
            voiceSpeed = progress.voiceSpeed
        )
    }
}
