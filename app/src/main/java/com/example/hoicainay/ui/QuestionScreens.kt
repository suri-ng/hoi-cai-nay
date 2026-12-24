package com.example.hoicainay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.hoicainay.R
import com.example.hoicainay.ui.assistant.AssistantUiState
import com.example.hoicainay.ui.assistant.MAX_QUESTION_LENGTH

@Composable
internal fun ChatComposer(
    state: AssistantUiState,
    onQuestionChange: (String) -> Unit,
    onAttach: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val fieldDescription = stringResource(R.string.question_label)
    val canSend = state.canSend

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceContainer,
            contentColor = colors.onSurface,
            shape = MaterialTheme.shapes.extraLarge
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onAttach,
                    enabled = !state.awaitingReply && !state.preparingScreenshot,
                    modifier = Modifier.size(48.dp)
                ) {
                    DrawAssistantIcon(
                        icon = AssistantIcon.ATTACH,
                        modifier = Modifier.size(26.dp),
                        description = stringResource(R.string.attach_screenshot)
                    )
                }
                BasicTextField(
                    value = state.question,
                    onValueChange = onQuestionChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.primary),
                    maxLines = 4,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = fieldDescription },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
                    decorationBox = { innerTextField ->
                        Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), Alignment.CenterStart) {
                            if (state.question.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.type_question),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                FilledIconButton(onClick = onSend, enabled = canSend, modifier = Modifier.size(48.dp)) {
                    DrawAssistantIcon(
                        icon = AssistantIcon.SEND,
                        modifier = Modifier.size(26.dp),
                        description = stringResource(R.string.send_question)
                    )
                }
            }
        }
        if (state.question.length == MAX_QUESTION_LENGTH) {
            AssistantBody(R.string.question_limit)
        }
    }
}
