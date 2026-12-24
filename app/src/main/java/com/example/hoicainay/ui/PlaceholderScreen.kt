package com.example.hoicainay.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.hoicainay.R
import com.example.hoicainay.ui.assistant.ScreenshotAttachment

@Composable
internal fun ScreenshotDraft(
    screenshot: ScreenshotAttachment?,
    preparing: Boolean,
    onPreview: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (preparing) {
            AssistantBody(
                R.string.screenshot_preparing,
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }
            )
        } else if (screenshot != null) {
            val bitmap = remember(screenshot) { screenshot.preview.asImageBitmap() }
            Image(bitmap, contentDescription = null, modifier = Modifier.size(44.dp))
            TextButton(onClick = onPreview, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.screenshot_view))
            }
        }
        TextButton(onClick = onRemove) {
            Text(stringResource(if (preparing) R.string.screenshot_cancel else R.string.screenshot_remove))
        }
    }
}

@Composable
internal fun ScreenshotPreview(
    screenshot: ScreenshotAttachment,
    canSend: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val bitmap = remember(screenshot) { screenshot.preview.asImageBitmap() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.screenshot_preview_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(R.string.screenshot_preview_title),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp)
                )
                Text(stringResource(R.string.screenshot_preview_body), style = MaterialTheme.typography.bodyMedium)
                if (!canSend) {
                    Text(stringResource(R.string.screenshot_add_question), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = canSend) {
                Text(stringResource(R.string.screenshot_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.go_back))
            }
        }
    )
}
