package com.example.hoicainay.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.hoicainay.R
import com.example.hoicainay.device.SettingsNavigator
import com.example.hoicainay.ui.assistant.AssistantUiState
import com.example.hoicainay.ui.assistant.ChatMessage
import com.example.hoicainay.ui.assistant.GuideChoice
import com.example.hoicainay.ui.assistant.GuideTopic
import com.example.hoicainay.ui.assistant.ScreenshotAttachment
import com.example.hoicainay.voice.AssistantVoice

@Composable
internal fun HomeScreen(
    state: AssistantUiState,
    active: Boolean,
    settingsNavigator: SettingsNavigator?,
    onBeforeLeavingChat: () -> Unit,
    onQuestionChange: (String) -> Unit,
    onScreenshotSelected: (Uri) -> Unit,
    onRemoveScreenshot: () -> Unit,
    onSend: (ScreenshotAttachment?) -> Unit,
    onTopic: (GuideTopic, String) -> Unit,
    onAnswer: (Int, GuideChoice, String) -> Unit,
    onClarify: (Int, String) -> Unit,
    onStopReply: () -> Unit,
    onRetry: (Int) -> Unit,
    onResumeGuide: (Int) -> Unit,
    onPreferences: () -> Unit
) {
    val listState = rememberLazyListState()
    val offline = rememberIsOffline()
    val context = LocalContext.current.applicationContext
    val voice = remember(context) { AssistantVoice(context) }
    var showScreenshotPreview by rememberSaveable { mutableStateOf(false) }
    val screenshotPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onScreenshotSelected(uri)
    }
    var lastMessageCount by rememberSaveable { mutableIntStateOf(state.messages.size) }
    val latestMessage = state.messages.lastOrNull()
    val narration = when (latestMessage) {
        is ChatMessage.Guidance -> listOfNotNull(
            latestMessage.introduction,
            stringResource(latestMessage.session.step.instruction),
            stringResource(latestMessage.session.step.question)
        ).joinToString(" ")
        is ChatMessage.Clarification -> latestMessage.message
        is ChatMessage.Screen -> (listOf(latestMessage.message) + latestMessage.steps)
            .joinToString(" ") { it.replace("**", "") }
        else -> null
    }
    val onNarration: () -> Unit = {
        if (voice.reading) {
            voice.stopReading()
        } else if (narration != null) {
            voice.cancelInput()
            voice.read(narration, state.voiceSpeed.rate)
        }
    }
    val retry: (Int) -> Unit = { index ->
        voice.cancelInput()
        voice.interrupt()
        onRetry(index)
    }
    val sendTopic: (GuideTopic, String) -> Unit = { topic, question ->
        voice.cancelInput()
        voice.interrupt()
        onTopic(topic, question)
    }

    DisposableEffect(voice) {
        onDispose { voice.close() }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { voice.interrupt() }
    LaunchedEffect(active, state.messages.size, latestMessage) {
        if (!active) {
            voice.interrupt()
        } else if (state.awaitingReply) {
            // A retry can replace a stopped reply with one at the same position.
            lastMessageCount = -1
        } else if (state.messages.size != lastMessageCount) {
            lastMessageCount = state.messages.size
            if (narration != null) voice.read(narration, state.voiceSpeed.rate)
        }
    }

    LaunchedEffect(state.messages.size, latestMessage) {
        if (state.messages.isNotEmpty()) {
            // The opening assistant prompt is the first list item.
            listState.requestScrollToItem(state.messages.size)
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 620.dp).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 24.sp, lineHeight = 32.sp),
                    modifier = Modifier.weight(1f).semantics { heading() }
                )
                IconButton(onClick = {
                    voice.interrupt()
                    onPreferences()
                }) {
                    DrawAssistantIcon(
                        icon = AssistantIcon.SETTINGS,
                        modifier = Modifier.size(26.dp),
                        description = stringResource(R.string.preferences)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().testTag("conversation"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AssistantBubble {
                        AssistantBody(R.string.home_description)
                        if (offline) AssistantBody(R.string.offline_help)
                    }
                }
                if (state.messages.isEmpty()) {
                    item { TopicSuggestions(onTopic = sendTopic) }
                }
                itemsIndexed(state.messages) { index, message ->
                    val latest = index == state.messages.lastIndex
                    val screenshotRequest = (state.messages.getOrNull(index - 1) as? ChatMessage.User)
                        ?.includedScreenshot == true
                    when (message) {
                        is ChatMessage.User -> MessageBubble(outgoing = true) {
                            if (message.includedScreenshot) {
                                Text(stringResource(R.string.screenshot_attached), style = MaterialTheme.typography.labelLarge)
                            }
                            Text(message.text, style = MaterialTheme.typography.bodyLarge)
                        }
                        is ChatMessage.Guidance -> GuidanceReply(
                            session = message.session,
                            introduction = message.introduction,
                            active = latest,
                            settingsNavigator = settingsNavigator,
                            onBeforeOpeningSettings = {
                                voice.interrupt()
                                onBeforeLeavingChat()
                            },
                            onAnswer = { choice, label ->
                                voice.interrupt()
                                onAnswer(index, choice, label)
                            },
                            reading = voice.reading,
                            narrationMessage = voice.narrationMessage,
                            onNarration = onNarration
                        )
                        is ChatMessage.Clarification -> AssistantBubble {
                            Text(
                                message.message,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                            )
                            if (latest) {
                                NarrationControls(voice.reading, voice.narrationMessage, onNarration, R.string.narration_question)
                                message.options.forEach { option ->
                                    AssistantButton(option, onClick = {
                                        voice.cancelInput()
                                        voice.interrupt()
                                        onClarify(index, option)
                                    }, primary = false)
                                }
                            }
                        }
                        is ChatMessage.Completion -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CompletionReply(message.outcome)
                            if (latest) TopicSuggestions(onTopic = sendTopic)
                        }
                        is ChatMessage.Unsupported -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            AssistantBubble {
                                Text(
                                    message.message ?: stringResource(R.string.question_unsupported),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                            if (latest) TopicSuggestions(onTopic = sendTopic)
                        }
                        is ChatMessage.Screen -> AssistantBubble {
                            ScreenReplyText(message.message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            message.steps.forEachIndexed { stepIndex, step ->
                                ScreenReplyText("${stepIndex + 1}. $step")
                            }
                            if (latest) {
                                NarrationControls(voice.reading, voice.narrationMessage, onNarration)
                                if (message.guideToResume != null) {
                                    AssistantButton(
                                        stringResource(R.string.screenshot_resume_guide),
                                        onClick = {
                                            voice.interrupt()
                                            onResumeGuide(index)
                                        },
                                        primary = false
                                    )
                                }
                            }
                        }
                        ChatMessage.Waiting -> AssistantBubble {
                            AssistantBody(R.string.assist_waiting, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            AssistantButton(
                                stringResource(if (screenshotRequest) R.string.screenshot_stop else R.string.assist_stop),
                                onClick = onStopReply,
                                primary = false
                            )
                        }
                        ChatMessage.Stopped -> AssistantBubble {
                            val label = if (screenshotRequest) R.string.screenshot_stopped else R.string.assist_stopped
                            AssistantBody(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                            if (latest) {
                                val retryLabel = if (screenshotRequest) R.string.screenshot_retry_text else R.string.assist_retry
                                AssistantButton(stringResource(retryLabel), onClick = { retry(index) }, primary = false)
                            }
                        }
                        ChatMessage.ServiceUnavailable -> AssistantBubble {
                            AssistantBody(if (screenshotRequest) R.string.screenshot_unavailable else R.string.assist_unavailable)
                            if (index == state.messages.lastIndex - 1) {
                                val retryLabel = if (screenshotRequest) R.string.screenshot_retry_text else R.string.assist_retry
                                AssistantButton(stringResource(retryLabel), onClick = { retry(index) }, primary = false)
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainer)
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VoiceInput(
                    voice = voice,
                    active = active,
                    draft = state.question,
                    onTranscript = onQuestionChange
                )
                if (state.screenshot != null || state.preparingScreenshot) {
                    ScreenshotDraft(
                        screenshot = state.screenshot,
                        preparing = state.preparingScreenshot,
                        onPreview = {
                            voice.interrupt()
                            onBeforeLeavingChat()
                            showScreenshotPreview = true
                        },
                        onRemove = {
                            showScreenshotPreview = false
                            onRemoveScreenshot()
                        }
                    )
                }
                if (state.screenshotError) {
                    AssistantBody(R.string.screenshot_invalid, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
                ChatComposer(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                    onQuestionChange = { question ->
                        voice.cancelInput()
                        onQuestionChange(question)
                    },
                    onAttach = {
                        voice.interrupt()
                        onBeforeLeavingChat()
                        screenshotPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onSend = {
                        voice.cancelInput()
                        voice.interrupt()
                        if (state.screenshot == null) {
                            onSend(null)
                        } else {
                            onBeforeLeavingChat()
                            showScreenshotPreview = true
                        }
                    }
                )
            }
        }
    }

    val screenshot = state.screenshot
    if (showScreenshotPreview && screenshot != null) {
        ScreenshotPreview(
            screenshot = screenshot,
            canSend = state.canSend,
            onConfirm = {
                showScreenshotPreview = false
                onSend(screenshot)
            },
            onDismiss = { showScreenshotPreview = false }
        )
    }
}

@Composable
internal fun AssistantBubble(content: @Composable ColumnScope.() -> Unit) {
    MessageBubble(outgoing = false, content = content)
}

@Composable
private fun MessageBubble(outgoing: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .align(if (outgoing) Alignment.CenterEnd else Alignment.CenterStart)
                .widthIn(max = maxWidth * if (outgoing) 0.82f else 0.92f),
            shape = RoundedCornerShape(
                topStart = 24.dp,
                topEnd = 24.dp,
                bottomStart = if (outgoing) 24.dp else 6.dp,
                bottomEnd = if (outgoing) 6.dp else 24.dp
            ),
            color = if (outgoing) colors.primary else colors.surfaceContainer,
            contentColor = if (outgoing) colors.onPrimary else colors.onSurface
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}
