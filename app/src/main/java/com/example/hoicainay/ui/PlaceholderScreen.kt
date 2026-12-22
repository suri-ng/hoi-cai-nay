package com.example.hoicainay.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.example.hoicainay.R

@Composable
internal fun ScreenshotPreview(onDismiss: () -> Unit) {
    PreviewDialog(
        title = stringResource(R.string.screenshot_preview_title),
        description = R.string.screenshot_preview_body,
        dismissLabel = R.string.close,
        onDismiss = onDismiss
    )
}
