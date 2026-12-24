package com.example.hoicainay.navigation

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.hoicainay.device.SettingsNavigator
import com.example.hoicainay.ui.HomeScreen
import com.example.hoicainay.ui.PreferencesScreen
import com.example.hoicainay.ui.assistant.AssistantViewModel

private const val HOME = "home"
private const val PREFERENCES = "preferences"

@Composable
internal fun HoiCaiNayNavHost(assistant: AssistantViewModel = viewModel()) {
    // The inline conversation replaces the old topic, guidance, and completion destinations.
    val navController = key("conversation_navigation") { rememberNavController() }
    val state by assistant.state.collectAsStateWithLifecycle()
    val entry by navController.currentBackStackEntryAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HOME,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(HOME) {
                val focus = LocalFocusManager.current
                val keyboard = LocalSoftwareKeyboardController.current
                val activity = LocalActivity.current
                val settingsNavigator = remember(activity) {
                    activity?.let { SettingsNavigator(it.packageManager, it::startActivity) }
                }
                HomeScreen(
                    state = state,
                    active = entry?.destination?.route == HOME,
                    settingsNavigator = settingsNavigator,
                    onBeforeLeavingChat = {
                        focus.clearFocus()
                        keyboard?.hide()
                    },
                    onQuestionChange = assistant::editQuestion,
                    onScreenshotSelected = assistant::selectScreenshot,
                    onRemoveScreenshot = assistant::removeScreenshot,
                    onSend = { screenshot ->
                        if (assistant.submitQuestion(screenshot)) {
                            focus.clearFocus()
                            keyboard?.hide()
                        }
                    },
                    onTopic = assistant::chooseTopic,
                    onAnswer = assistant::answer,
                    onClarify = assistant::clarify,
                    onStopReply = assistant::stopReply,
                    onRetry = assistant::retryReply,
                    onResumeGuide = assistant::resumeGuide,
                    onPreferences = { navController.navigate(PREFERENCES) { launchSingleTop = true } }
                )
            }
            composable(PREFERENCES) {
                PreferencesScreen(
                    speed = state.voiceSpeed,
                    onSpeed = assistant::selectVoiceSpeed,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
