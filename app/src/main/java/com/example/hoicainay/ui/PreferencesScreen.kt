package com.example.hoicainay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.hoicainay.R
import com.example.hoicainay.ui.assistant.VoiceSpeed

@Composable
internal fun PreferencesScreen(speed: VoiceSpeed, onSpeed: (VoiceSpeed) -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large

    AssistantScreen(title = R.string.preferences, onBack = onBack) {
        SectionTitle(R.string.voice_speed)
        AssistantBody(R.string.voice_speed_note)
        Column(modifier = Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceSpeed.entries.forEach { option ->
                val selected = option == speed
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(shape)
                        .background(colors.surfaceContainer)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = { onSpeed(option) })
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Text(stringResource(option.label), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        InfoCard {
            SectionTitle(R.string.privacy_title)
            AssistantBody(R.string.privacy_description)
        }
    }
}
