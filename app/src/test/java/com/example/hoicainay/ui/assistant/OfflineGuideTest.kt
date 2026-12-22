package com.example.hoicainay.ui.assistant

import com.example.hoicainay.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class OfflineGuideTest {
    @Test
    fun routesCommonVietnameseQuestionsWithOrWithoutAccents() {
        val examples = mapOf(
            "Không vào mạng được!" to GuideTopic.WIFI,
            "Không vào mạng được bằng 4G." to GuideTopic.MOBILE_DATA,
            "dien thoai khong co tieng" to GuideTopic.SOUND,
            "Không ghép nối được tai nghe Bluetooth." to GuideTopic.BLUETOOTH,
            "Chữ trên điện thoại nhỏ quá, tôi khó đọc." to GuideTopic.DISPLAY,
            "Man hinh toi qua." to GuideTopic.BRIGHTNESS,
            "Máy báo đầy bộ nhớ." to GuideTopic.STORAGE,
            "Tôi không nhận được thông báo." to GuideTopic.NOTIFICATIONS,
            "Tôi muốn bật vị trí." to GuideTopic.LOCATION,
            "Tôi muốn đổi ngôn ngữ." to GuideTopic.LANGUAGE,
            "Tôi muốn mở trợ năng." to GuideTopic.ACCESSIBILITY
        )
        for ((question, topic) in examples) assertEquals(question, topic, GuideTopic.fromQuestion(question))
    }

    @Test
    fun leavesUnknownQuestionsAndPartialWordsUnmatched() {
        for (question in listOf("Máy nóng quá.", "Màn hình bị nứt.", "Tôi muốn mua chiếc loafer.", "   ")) {
            assertNull(question, GuideTopic.fromQuestion(question))
        }
    }

    @Test
    fun everyTopicHasAUniqueIdAndAResumableInitialStep() {
        assertEquals(GuideTopic.entries.size, GuideTopic.entries.distinctBy(GuideTopic::id).size)
        for (topic in GuideTopic.entries) {
            val session = OfflineGuides[topic].start()
            assertEquals(topic, session.guide.topic)
            assertEquals(session, OfflineGuides.resume(topic.id, session.step.id))
        }
    }

    @Test
    fun wifiBranchesBasedOnWhetherAnotherDeviceCanConnect() {
        val guide = OfflineGuides[GuideTopic.WIFI]
        val followUp = guide.start().advance(GuideChoice.NOT_WORKED)
        val otherDevice = followUp.advance(GuideChoice.NOT_WORKED)
        val phone = otherDevice.advance(GuideChoice.OTHER_DEVICE_ONLINE)
        val router = otherDevice.advance(GuideChoice.OTHER_DEVICE_OFFLINE)

        assertEquals(R.string.wifi_restart, phone.step.instruction)
        assertEquals(R.string.wifi_router, router.step.instruction)
        assertNotEquals(phone.step.id, router.step.id)
        assertEquals(GuideEnd.RESOLVED, phone.answer(GuideChoice.WORKED))
        assertEquals(GuideEnd.NEEDS_HELP, router.answer(GuideChoice.NOT_WORKED))
        assertEquals(GuideEnd.NEEDS_HELP, otherDevice.answer(GuideChoice.UNSURE))
    }

    @Test
    fun storageAndSoundOfferIssueSpecificBranches() {
        val storage = OfflineGuides[GuideTopic.STORAGE].start()
        assertEquals(R.string.storage_photos, storage.advance(GuideChoice.PHOTOS).step.instruction)
        assertEquals(R.string.storage_follow_up, storage.advance(GuideChoice.APPS).step.instruction)
        val sound = OfflineGuides[GuideTopic.SOUND].start().advance(GuideChoice.NOT_WORKED)
        assertEquals(R.string.sound_ringtone, sound.advance(GuideChoice.ONLY_CALLS).step.instruction)
        assertEquals(R.string.sound_media_output, sound.advance(GuideChoice.ONLY_MEDIA).step.instruction)
        assertNull(sound.answer(GuideChoice.PHOTOS))
    }

    @Test
    fun brightnessContinuesToAdaptiveSettingsAndCanFinish() {
        val manual = OfflineGuides[GuideTopic.BRIGHTNESS].start().advance(GuideChoice.NOT_WORKED)
        val adaptive = manual.advance(GuideChoice.NOT_WORKED)
        assertEquals(R.string.brightness_adaptive, adaptive.step.instruction)
        assertEquals(GuideEnd.RESOLVED, adaptive.answer(GuideChoice.WORKED))
        assertEquals(GuideEnd.NEEDS_HELP, adaptive.answer(GuideChoice.NOT_WORKED))
    }

    @Test
    fun onlyExistingInstructionStepsCanBeRestored() {
        assertNotNull(OfflineGuides.resume("wifi", "router"))
        assertNull(OfflineGuides.resume("unknown", "start"))
        assertNull(OfflineGuides.resume("wifi", "removed"))
        assertNull(OfflineGuides.resume("wifi", "resolved"))
    }

    @Test
    fun rejectsMissingTargetsDuplicateNodesAndInvalidStartNodes() {
        val start = step("start", GuideEnd.RESOLVED.id)
        assertThrows(IllegalArgumentException::class.java) {
            OfflineGuide(GuideTopic.WIFI, "start", listOf(start))
        }
        assertThrows(IllegalArgumentException::class.java) {
            OfflineGuide(GuideTopic.WIFI, "start", listOf(start, start, GuideEnd.RESOLVED))
        }
        assertThrows(IllegalArgumentException::class.java) {
            OfflineGuide(GuideTopic.WIFI, "resolved", listOf(start, GuideEnd.RESOLVED))
        }
    }

    @Test
    fun rejectsEmptyDuplicateCyclicOrUnreachableTransitions() {
        val start = step("start", GuideEnd.RESOLVED.id)
        for (invalid in listOf(
            listOf(start.copy(options = emptyList()), GuideEnd.RESOLVED),
            listOf(start.copy(options = start.options + start.options), GuideEnd.RESOLVED),
            listOf(step("start", "repeat"), step("repeat", "start")),
            listOf(start, GuideEnd.RESOLVED, GuideEnd.NEEDS_HELP)
        )) {
            assertThrows(IllegalArgumentException::class.java) {
                OfflineGuide(GuideTopic.WIFI, "start", invalid)
            }
        }
    }

    private fun GuideSession.advance(choice: GuideChoice): GuideSession =
        copy(step = answer(choice) as GuideStep)

    private fun step(id: String, target: String) = GuideStep(
        id, R.string.wifi_first, R.string.wifi_question, null,
        listOf(GuideOption(GuideChoice.WORKED, target))
    )
}
