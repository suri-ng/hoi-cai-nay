package com.example.hoicainay.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.hoicainay.R
import com.example.hoicainay.voice.AssistantVoice
import com.example.hoicainay.voice.SpeechCapture

private const val MIC_PERMISSION = Manifest.permission.RECORD_AUDIO

@Composable
internal fun VoiceInput(
    voice: AssistantVoice,
    active: Boolean,
    draft: String,
    onTranscript: (String) -> Unit
) {
    val activity = LocalActivity.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var showRationale by remember { mutableStateOf(false) }
    var startAfterPermission by remember { mutableStateOf(false) }
    var showPermissionSettings by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        startAfterPermission = granted
        showPermissionSettings = !granted && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, MIC_PERMISSION)
        if (!granted) voice.showInputMessage(R.string.voice_permission_denied)
    }

    LaunchedEffect(startAfterPermission, active, lifecycleState) {
        if (startAfterPermission && active && lifecycleState == Lifecycle.State.RESUMED) {
            startAfterPermission = false
            voice.startListening(draft, onTranscript)
        }
    }
    BackHandler(enabled = active && voice.capture != SpeechCapture.IDLE) {
        voice.cancelInput(discardTranscript = true)
    }

    val message = when (voice.capture) {
        SpeechCapture.LISTENING -> R.string.voice_listening
        SpeechCapture.PROCESSING -> R.string.voice_processing
        SpeechCapture.IDLE -> voice.inputMessage
    }
    if (message != null) {
        AssistantBody(message, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }

    FilledIconButton(
        onClick = {
            when (voice.capture) {
                SpeechCapture.LISTENING -> voice.finishListening()
                SpeechCapture.PROCESSING -> Unit
                SpeechCapture.IDLE -> {
                    focus.clearFocus()
                    keyboard?.hide()
                    showPermissionSettings = false
                    when {
                        !voice.canRecognize() -> voice.showInputMessage(R.string.voice_unavailable)
                        activity == null -> voice.showInputMessage(R.string.voice_permission_denied)
                        ContextCompat.checkSelfPermission(activity, MIC_PERMISSION) ==
                            PackageManager.PERMISSION_GRANTED -> voice.startListening(draft, onTranscript)
                        ActivityCompat.shouldShowRequestPermissionRationale(activity, MIC_PERMISSION) ->
                            showRationale = true
                        else -> {
                            voice.interrupt()
                            permissionLauncher.launch(MIC_PERMISSION)
                        }
                    }
                }
            }
        },
        enabled = active && voice.capture != SpeechCapture.PROCESSING,
        modifier = Modifier.size(80.dp)
    ) {
        val idle = voice.capture == SpeechCapture.IDLE
        DrawAssistantIcon(
            icon = if (idle) AssistantIcon.MIC else AssistantIcon.STOP,
            modifier = Modifier.size(36.dp),
            description = stringResource(if (idle) R.string.speak else R.string.stop_speaking)
        )
    }
    if (voice.capture != SpeechCapture.IDLE) {
        TextButton(onClick = { voice.cancelInput(discardTranscript = true) }) {
            Text(stringResource(R.string.voice_cancel))
        }
    } else if (showPermissionSettings && message == R.string.voice_permission_denied && activity != null) {
        TextButton(onClick = { openMicrophoneSettings(activity, voice) }) {
            Text(stringResource(R.string.voice_permission_settings))
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            title = { Text(stringResource(R.string.voice_permission_title)) },
            text = { Text(stringResource(R.string.voice_permission_rationale)) },
            confirmButton = {
                TextButton(onClick = {
                    showRationale = false
                    voice.interrupt()
                    permissionLauncher.launch(MIC_PERMISSION)
                }) { Text(stringResource(R.string.voice_permission_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

private fun openMicrophoneSettings(activity: Activity, voice: AssistantVoice) {
    val settings = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", activity.packageName, null)
    }
    voice.interrupt()
    try {
        activity.startActivity(settings)
    } catch (_: ActivityNotFoundException) {
        voice.showInputMessage(R.string.voice_permission_denied)
    } catch (_: SecurityException) {
        voice.showInputMessage(R.string.voice_permission_denied)
    }
}
