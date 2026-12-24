package com.example.hoicainay

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hoicainay.device.SettingsDestination
import com.example.hoicainay.device.SettingsNavigator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

class MockJourneyTest {
    private val compose = createAndroidComposeRule<MainActivity>()
    private val progress by lazy {
        InstrumentationRegistry.getInstrumentation().targetContext
            .getSharedPreferences("offline_guidance", Context.MODE_PRIVATE)
    }
    private val isolatedProgress = object : ExternalResource() {
        private var previous: Map<String, String> = emptyMap()

        override fun before() {
            previous = progress.all.mapValues { (_, value) -> value as String }
            assertTrue(progress.edit().clear().commit())
        }

        override fun after() {
            val editor = progress.edit().clear()
            previous.forEach { (key, value) -> editor.putString(key, value) }
            assertTrue(editor.commit())
        }
    }

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(isolatedProgress).around(compose)

    @Test
    fun editableDraftBecomesASentMessageAndGuidanceStaysInChat() {
        show(R.string.home_description)
        sendButton().assertIsNotEnabled()

        val question = "Chữ trên điện thoại nhỏ quá, tôi khó đọc."
        compose.onNode(hasSetTextAction()).performTextReplacement(question)
        compose.onNodeWithText(label(R.string.display_first)).assertDoesNotExist()
        sendButton().assertIsEnabled().performClick()
        waitForReply(R.string.display_first)
        showMessage(question)
        showMessage(label(R.string.display_first))
        sendButton().assertIsNotEnabled()

        val activity = compose.activity
        val expectedPage = SettingsNavigator(activity.packageManager, activity::startActivity)
            .availableLinks(SettingsDestination.DISPLAY).first()
        val action = label(R.string.settings_open_action, label(expectedPage.page.nameRes))
        compose.waitUntil(timeoutMillis = 16_000) {
            compose.onAllNodesWithText(action).fetchSemanticsNodes().isNotEmpty()
        }
        showMessage(action)
        showMessage(label(R.string.display_first))
        showMessage(label(R.string.display_question))
        compose.onNodeWithText(label(R.string.resolved_title)).assertDoesNotExist()

        tapMessageAction(label(R.string.did_not_work))
        showMessage(label(R.string.display_follow_up))
        tapMessageAction(label(R.string.worked))
        showMessage(label(R.string.resolved_title))
        showMessage(label(R.string.resolved_body))
        showMessage(label(R.string.topic_sound))

        compose.onNode(hasSetTextAction()).performTextReplacement("May bao day bo nho.")
        sendButton().performClick()
        waitForReply(R.string.storage_first)
        showMessage(label(R.string.storage_first))
    }

    @Test
    fun unsupportedAndCorrectedQuestionsBothAppearInTheConversation() {
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("May nong qua.")
        sendButton().performClick()
        waitForReply(R.string.question_unsupported)
        showMessage("May nong qua.")
        showMessage(label(R.string.question_unsupported))

        field.performTextReplacement("May bao day bo nho.")
        sendButton().performClick()
        waitForReply(R.string.storage_first)
        showMessage("May bao day bo nho.")
        showMessage(label(R.string.storage_first))
        showMessage(label(R.string.question_unsupported))
        sendButton().assertIsNotEnabled()
    }

    @Test
    fun inlineSuggestionAddsAUserMessageAndAssistantReply() {
        show(R.string.topic_wifi)
        show(R.string.topic_sound)
        tapMessageAction(label(R.string.topic_display))
        showMessage(label(R.string.shortcut_display_question))
        showMessage(label(R.string.display_first))
        sendButton().assertIsNotEnabled()
    }

    @Test
    fun wifiChoiceOpensTheRouterBranchAndStoresOnlyProgress() {
        tapMessageAction(label(R.string.topic_wifi))
        tapMessageAction(label(R.string.did_not_work))
        tapMessageAction(label(R.string.did_not_work))
        tapMessageAction(label(R.string.guide_other_device_offline))
        showMessage(label(R.string.wifi_router))
        compose.runOnIdle {
            assertEquals(
                mapOf("guide_id" to "wifi", "step_id" to "router", "voice_speed" to "NORMAL"),
                progress.all
            )
        }
        tapMessageAction(label(R.string.worked))
        showMessage(label(R.string.resolved_title))
        compose.runOnIdle {
            assertEquals(mapOf("voice_speed" to "NORMAL"), progress.all)
        }
    }


    @Test
    fun activityRecreationKeepsDraftAndCurrentGuide() {
        tapMessageAction(label(R.string.topic_wifi))
        tapMessageAction(label(R.string.did_not_work))
        val draft = "Tôi đang đọc bước tiếp theo."
        compose.onNode(hasSetTextAction()).performTextReplacement(draft)

        compose.activityRule.scenario.recreate()

        compose.onNode(hasSetTextAction()).assertIsEnabled()
        compose.onNodeWithText(draft).assertIsDisplayed()
        showMessage(label(R.string.shortcut_wifi_question))
        showMessage(label(R.string.wifi_follow_up))
    }

    private fun conversation() = compose.onNodeWithTag("conversation")

    private fun sendButton() = compose.onNodeWithContentDescription(label(R.string.send_question))

    private fun label(resource: Int, vararg arguments: Any): String =
        compose.activity.getString(resource, *arguments)

    private fun show(text: Int) {
        compose.onNodeWithText(label(text)).assertIsDisplayed()
    }

    private fun waitForReply(resource: Int) {
        val expected = label(resource)
        compose.waitUntil(timeoutMillis = 16_000) {
            compose.onAllNodesWithText(expected).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun showMessage(text: String) {
        val message = compose.onNodeWithText(text)
        if (!message.isDisplayed()) conversation().performScrollToNode(hasText(text))
        message.assertIsDisplayed()
    }

    private fun tapMessageAction(text: String) {
        val matcher = hasText(text) and hasClickAction()
        val button = compose.onNode(matcher)
        if (!button.isDisplayed()) conversation().performScrollToNode(matcher)
        button.performClick()
    }
}
