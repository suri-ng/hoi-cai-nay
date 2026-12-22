package com.example.hoicainay.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.hoicainay.R
import com.example.hoicainay.ui.assistant.GuideTopic

private data class Shortcut(
    val topic: GuideTopic,
    val icon: AssistantIcon,
    @param:StringRes val question: Int
)

private val shortcuts = listOf(
    Shortcut(GuideTopic.WIFI, AssistantIcon.WIFI, R.string.shortcut_wifi_question),
    Shortcut(GuideTopic.SOUND, AssistantIcon.SOUND, R.string.shortcut_sound_question),
    Shortcut(GuideTopic.DISPLAY, AssistantIcon.TEXT_SIZE, R.string.shortcut_display_question),
    Shortcut(GuideTopic.STORAGE, AssistantIcon.STORAGE, R.string.shortcut_storage_question),
    Shortcut(GuideTopic.BLUETOOTH, AssistantIcon.BLUETOOTH, R.string.shortcut_bluetooth_question),
    Shortcut(GuideTopic.MOBILE_DATA, AssistantIcon.MOBILE_DATA, R.string.shortcut_mobile_data_question),
    Shortcut(GuideTopic.BRIGHTNESS, AssistantIcon.BRIGHTNESS, R.string.shortcut_brightness_question),
    Shortcut(GuideTopic.NOTIFICATIONS, AssistantIcon.NOTIFICATIONS, R.string.shortcut_notifications_question)
)

@Composable
internal fun TopicSuggestions(onTopic: (GuideTopic, String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.common_problems),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant.copy(alpha = 0.82f),
            textAlign = TextAlign.Center
        )
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val tileSize = minOf(96.dp * fontScale.coerceIn(1f, 1.5f), (maxWidth - 8.dp) / 2)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.chunked(2).forEach { topics ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        topics.forEach { (topic, icon, questionResource) ->
                            val label = stringResource(topic.title)
                            val question = stringResource(questionResource)
                            Surface(
                                onClick = { onTopic(topic, question) },
                                modifier = Modifier.size(tileSize),
                                shape = MaterialTheme.shapes.large,
                                color = colors.surfaceContainerHigh.copy(alpha = 0.30f),
                                contentColor = colors.onSurfaceVariant.copy(alpha = 0.86f)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                                ) {
                                    DrawAssistantIcon(
                                        icon = icon,
                                        modifier = Modifier.size(26.dp),
                                        tint = colors.primary.copy(alpha = 0.76f)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 17.sp, lineHeight = 22.sp
                                        ),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
