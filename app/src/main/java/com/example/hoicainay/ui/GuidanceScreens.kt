package com.example.hoicainay.ui

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.example.hoicainay.R
import com.example.hoicainay.device.SettingsDestination
import com.example.hoicainay.device.SettingsNavigator
import com.example.hoicainay.device.SettingsPage
import com.example.hoicainay.ui.assistant.GuideChoice
import com.example.hoicainay.ui.assistant.GuideEnd
import com.example.hoicainay.ui.assistant.GuideSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun GuidanceReply(
    session: GuideSession,
    introduction: String?,
    active: Boolean,
    settingsNavigator: SettingsNavigator?,
    onBeforeOpeningSettings: () -> Unit,
    onAnswer: (GuideChoice, String) -> Unit,
    reading: Boolean,
    @StringRes narrationMessage: Int?,
    onNarration: () -> Unit
) {
    val step = session.step

    AssistantBubble {
        if (introduction != null) Text(introduction, style = MaterialTheme.typography.bodyLarge)
        AssistantBody(step.instruction)
        if (active && step.destination != null) {
            SettingsAction(step.destination, settingsNavigator, onBeforeOpeningSettings)
        }
        AssistantBody(step.question)
        if (active) {
            NarrationControls(reading, narrationMessage, onNarration)
            step.options.forEach { option ->
                val choice = option.choice
                val label = stringResource(choice.label)
                AssistantButton(label, onClick = { onAnswer(choice, label) }, primary = choice == GuideChoice.WORKED)
            }
        }
    }
}

private val boldLabel = Regex("[*][*]([^*]+)[*][*]")

@Composable
internal fun ScreenReplyText(text: String, modifier: Modifier = Modifier) {
    val formatted = remember(text) {
        buildAnnotatedString {
            var start = 0
            for (match in boldLabel.findAll(text)) {
                append(text.substring(start, match.range.first))
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(match.groupValues[1]) }
                start = match.range.last + 1
            }
            append(text.substring(start))
        }
    }
    Text(formatted, modifier, style = MaterialTheme.typography.bodyLarge)
}

@Composable
internal fun NarrationControls(
    reading: Boolean,
    @StringRes narrationMessage: Int?,
    onNarration: () -> Unit,
    @StringRes listenLabel: Int = R.string.narration_replay
) {
    TextButton(onClick = onNarration) {
        Text(stringResource(if (reading) R.string.narration_stop else listenLabel))
    }
    if (narrationMessage != null) {
        AssistantBody(narrationMessage, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
private fun SettingsAction(
    destination: SettingsDestination,
    navigator: SettingsNavigator?,
    onBeforeOpening: () -> Unit
) {
    var failedLinks by rememberSaveable(destination) { mutableIntStateOf(0) }
    val links by produceState<List<SettingsNavigator.Link>?>(null, navigator, destination) {
        value = withContext(Dispatchers.IO) { navigator?.availableLinks(destination).orEmpty() }
    }
    val options = links ?: return
    val link = options.getOrNull(failedLinks)
    if (link == null) {
        AssistantBody(R.string.settings_unavailable)
        AssistantBody(destination.manualInstructions)
    } else {
        if (link.page != destination.preferred) {
            AssistantBody(destination.manualInstructions)
        }
        val label = if (link.page == SettingsPage.GENERAL) {
            stringResource(R.string.settings_open_android)
        } else {
            stringResource(R.string.settings_open_action, stringResource(link.page.nameRes))
        }
        AssistantButton(
            label = label,
            onClick = {
                onBeforeOpening()
                // Offer the next page with its own label if an activity becomes unavailable.
                if (navigator?.open(link) != true) failedLinks++
            },
            primary = false
        )
    }
}

@Composable
internal fun CompletionReply(outcome: GuideEnd) {
    AssistantBubble {
        if (outcome == GuideEnd.RESOLVED) {
            AssistantBody(R.string.resolved_title)
            AssistantBody(R.string.resolved_body)
        } else {
            AssistantBody(R.string.needs_help_body)
        }
    }
}
