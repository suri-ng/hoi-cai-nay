package com.example.hoicainay.device

import android.os.Build
import android.provider.Settings
import androidx.annotation.StringRes
import com.example.hoicainay.R

internal enum class SettingsPage(
    val action: String,
    @get:StringRes val nameRes: Int,
    val minimumSdk: Int = Build.VERSION_CODES.Q
) {
    WIFI(Settings.ACTION_WIFI_SETTINGS, R.string.topic_wifi),
    BLUETOOTH(Settings.ACTION_BLUETOOTH_SETTINGS, R.string.topic_bluetooth),
    DISPLAY(Settings.ACTION_DISPLAY_SETTINGS, R.string.settings_display),
    SOUND(Settings.ACTION_SOUND_SETTINGS, R.string.topic_sound),
    STORAGE(Settings.ACTION_INTERNAL_STORAGE_SETTINGS, R.string.topic_storage),
    NOTIFICATIONS(
        Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS,
        R.string.topic_notifications,
        Build.VERSION_CODES.TIRAMISU
    ),
    APPS(Settings.ACTION_APPLICATION_SETTINGS, R.string.settings_apps),
    NETWORK(Settings.ACTION_WIRELESS_SETTINGS, R.string.settings_network),
    LOCATION(Settings.ACTION_LOCATION_SOURCE_SETTINGS, R.string.topic_location),
    LANGUAGE(Settings.ACTION_LOCALE_SETTINGS, R.string.topic_language),
    ACCESSIBILITY(Settings.ACTION_ACCESSIBILITY_SETTINGS, R.string.topic_accessibility),
    GENERAL(Settings.ACTION_SETTINGS, R.string.settings_android)
}

internal enum class SettingsDestination(
    val preferred: SettingsPage,
    @get:StringRes val manualInstructions: Int,
    private vararg val parents: SettingsPage
) {
    WIFI(SettingsPage.WIFI, R.string.settings_manual_wifi, SettingsPage.NETWORK),
    BLUETOOTH(SettingsPage.BLUETOOTH, R.string.settings_manual_bluetooth, SettingsPage.NETWORK),
    DISPLAY(SettingsPage.DISPLAY, R.string.settings_manual_display),
    BRIGHTNESS(SettingsPage.DISPLAY, R.string.settings_manual_brightness),
    SOUND(SettingsPage.SOUND, R.string.settings_manual_sound),
    STORAGE(SettingsPage.STORAGE, R.string.settings_manual_storage),
    NOTIFICATIONS(SettingsPage.NOTIFICATIONS, R.string.settings_manual_notifications, SettingsPage.APPS),
    MOBILE_DATA(SettingsPage.NETWORK, R.string.settings_manual_mobile_data),
    LOCATION(SettingsPage.LOCATION, R.string.settings_manual_location),
    LANGUAGE(SettingsPage.LANGUAGE, R.string.settings_manual_language),
    ACCESSIBILITY(SettingsPage.ACCESSIBILITY, R.string.settings_manual_accessibility);

    fun pages(sdkInt: Int): List<SettingsPage> =
        (listOf(preferred) + parents + SettingsPage.GENERAL).filter { sdkInt >= it.minimumSdk }
}
