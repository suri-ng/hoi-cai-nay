package com.example.hoicainay.ui.assistant

/** Maps an in-progress Stage 4 session to the corresponding offline guide step. */
internal fun restoreMockSession(topicName: String?, followUp: Boolean): GuideSession? {
    val topic = GuideTopic.entries.firstOrNull { it.name == topicName } ?: return null
    return OfflineGuides[topic].resume(if (followUp) "follow_up" else "start")
}
