package com.example.hoicainay.ui.assistant

import androidx.annotation.StringRes
import com.example.hoicainay.R
import com.example.hoicainay.device.SettingsDestination

internal object OfflineGuides {
    private val catalog = listOf(
        guide(
            GuideTopic.WIFI,
            check("start", R.string.wifi_first, R.string.wifi_question, SettingsDestination.WIFI, "follow_up"),
            check("follow_up", R.string.wifi_follow_up, R.string.wifi_question, SettingsDestination.WIFI, "other_device"),
            GuideStep(
                "other_device", R.string.wifi_other_device, R.string.wifi_other_device_question, null,
                listOf(
                    GuideOption(GuideChoice.OTHER_DEVICE_ONLINE, "restart_wifi"),
                    GuideOption(GuideChoice.OTHER_DEVICE_OFFLINE, "router"),
                    GuideOption(GuideChoice.UNSURE, GuideEnd.NEEDS_HELP.id)
                )
            ),
            check("restart_wifi", R.string.wifi_restart, R.string.wifi_question, SettingsDestination.WIFI),
            check("router", R.string.wifi_router, R.string.wifi_question, null)
        ),
        guide(
            GuideTopic.MOBILE_DATA,
            check("start", R.string.mobile_data_first, R.string.mobile_data_question, SettingsDestination.MOBILE_DATA, "follow_up"),
            check("follow_up", R.string.mobile_data_follow_up, R.string.mobile_data_question, SettingsDestination.MOBILE_DATA, "signal"),
            check("signal", R.string.mobile_data_signal, R.string.mobile_data_question, null)
        ),
        guide(
            GuideTopic.SOUND,
            check("start", R.string.sound_first, R.string.sound_question, SettingsDestination.SOUND, "follow_up"),
            GuideStep(
                "follow_up", R.string.sound_follow_up, R.string.sound_where_question, SettingsDestination.SOUND,
                listOf(
                    GuideOption(GuideChoice.WORKED, GuideEnd.RESOLVED.id),
                    GuideOption(GuideChoice.ONLY_CALLS, "ringtone"),
                    GuideOption(GuideChoice.ONLY_MEDIA, "media_output"),
                    GuideOption(GuideChoice.NOT_WORKED, "media_output")
                )
            ),
            check("ringtone", R.string.sound_ringtone, R.string.sound_ringtone_question, SettingsDestination.SOUND),
            check("media_output", R.string.sound_media_output, R.string.sound_question, SettingsDestination.BLUETOOTH)
        ),
        guide(
            GuideTopic.BLUETOOTH,
            check("start", R.string.bluetooth_first, R.string.bluetooth_question, SettingsDestination.BLUETOOTH, "follow_up"),
            check("follow_up", R.string.bluetooth_follow_up, R.string.bluetooth_question, SettingsDestination.BLUETOOTH, "reconnect"),
            check("reconnect", R.string.bluetooth_reconnect, R.string.bluetooth_question, SettingsDestination.BLUETOOTH)
        ),
        twoSteps(
            GuideTopic.DISPLAY, R.string.display_first, R.string.display_follow_up,
            R.string.display_question, SettingsDestination.DISPLAY
        ),
        guide(
            GuideTopic.BRIGHTNESS,
            check("start", R.string.brightness_first, R.string.brightness_question, SettingsDestination.BRIGHTNESS, "follow_up"),
            check("follow_up", R.string.brightness_follow_up, R.string.brightness_question, SettingsDestination.BRIGHTNESS, "adaptive"),
            check("adaptive", R.string.brightness_adaptive, R.string.brightness_question, SettingsDestination.BRIGHTNESS)
        ),
        guide(
            GuideTopic.STORAGE,
            GuideStep(
                "start", R.string.storage_first, R.string.storage_type_question, SettingsDestination.STORAGE,
                listOf(
                    GuideOption(GuideChoice.PHOTOS, "photos"),
                    GuideOption(GuideChoice.APPS, "follow_up"),
                    GuideOption(GuideChoice.UNSURE, "follow_up")
                )
            ),
            check("photos", R.string.storage_photos, R.string.storage_space_question, SettingsDestination.STORAGE),
            check("follow_up", R.string.storage_follow_up, R.string.storage_space_question, SettingsDestination.STORAGE, "app_cache"),
            check("app_cache", R.string.storage_cache, R.string.storage_space_question, SettingsDestination.STORAGE)
        ),
        guide(
            GuideTopic.NOTIFICATIONS,
            check("start", R.string.notifications_first, R.string.notifications_question, SettingsDestination.NOTIFICATIONS, "follow_up"),
            check("follow_up", R.string.notifications_follow_up, R.string.notifications_question, SettingsDestination.NOTIFICATIONS, "do_not_disturb"),
            check("do_not_disturb", R.string.notifications_do_not_disturb, R.string.notifications_question, SettingsDestination.SOUND)
        ),
        twoSteps(
            GuideTopic.LOCATION, R.string.location_first, R.string.location_follow_up,
            R.string.location_question, SettingsDestination.LOCATION
        ),
        twoSteps(
            GuideTopic.LANGUAGE, R.string.language_first, R.string.language_follow_up,
            R.string.language_question, SettingsDestination.LANGUAGE
        ),
        twoSteps(
            GuideTopic.ACCESSIBILITY, R.string.accessibility_first, R.string.accessibility_follow_up,
            R.string.accessibility_question, SettingsDestination.ACCESSIBILITY
        )
    ).associateBy(OfflineGuide::topic)

    operator fun get(topic: GuideTopic): OfflineGuide = catalog.getValue(topic)

    fun resume(guideId: String?, stepId: String?): GuideSession? =
        GuideTopic.entries.firstOrNull { it.id == guideId }?.let { this[it].resume(stepId) }

    private fun guide(topic: GuideTopic, vararg steps: GuideStep) =
        OfflineGuide(topic, "start", steps.toList() + GuideEnd.entries)

    private fun twoSteps(
        topic: GuideTopic,
        @StringRes first: Int,
        @StringRes followUp: Int,
        @StringRes question: Int,
        destination: SettingsDestination
    ) = guide(
        topic,
        check("start", first, question, destination, "follow_up"),
        check("follow_up", followUp, question, destination)
    )

    private fun check(
        id: String,
        @StringRes instruction: Int,
        @StringRes question: Int,
        destination: SettingsDestination?,
        nextIfUnsolved: String = GuideEnd.NEEDS_HELP.id
    ) = GuideStep(
        id, instruction, question, destination,
        listOf(
            GuideOption(GuideChoice.WORKED, GuideEnd.RESOLVED.id),
            GuideOption(GuideChoice.NOT_WORKED, nextIfUnsolved)
        )
    )
}
