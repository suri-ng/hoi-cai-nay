package com.example.hoicainay.device

import android.os.Build
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsDestinationTest {
    @Test
    fun wifiTriesItsOwnPageBeforeParentAndGeneralSettings() {
        assertEquals(
            listOf(SettingsPage.WIFI, SettingsPage.NETWORK, SettingsPage.GENERAL),
            SettingsDestination.WIFI.pages(Build.VERSION_CODES.Q)
        )
    }

    @Test
    fun notificationsUseAppsAndGeneralSettingsBeforeAndroid13() {
        assertEquals(
            listOf(SettingsPage.APPS, SettingsPage.GENERAL),
            SettingsDestination.NOTIFICATIONS.pages(Build.VERSION_CODES.S_V2)
        )
        assertEquals(
            listOf(SettingsPage.NOTIFICATIONS, SettingsPage.APPS, SettingsPage.GENERAL),
            SettingsDestination.NOTIFICATIONS.pages(Build.VERSION_CODES.TIRAMISU)
        )
    }

    @Test
    fun displayAndMobileDataUseSupportedParentPages() {
        assertEquals(
            listOf(SettingsPage.DISPLAY, SettingsPage.GENERAL),
            SettingsDestination.DISPLAY.pages(Build.VERSION_CODES.Q)
        )
        assertEquals(
            listOf(SettingsPage.NETWORK, SettingsPage.GENERAL),
            SettingsDestination.MOBILE_DATA.pages(Build.VERSION_CODES.Q)
        )
    }
}
