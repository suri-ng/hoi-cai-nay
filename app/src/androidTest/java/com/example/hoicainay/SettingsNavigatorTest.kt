package com.example.hoicainay

import android.accessibilityservice.AccessibilityService
import android.app.UiAutomation
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.example.hoicainay.device.SettingsDestination
import com.example.hoicainay.device.SettingsNavigator
import com.example.hoicainay.device.SettingsPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsNavigatorTest {
    private val packageManager = InstrumentationRegistry.getInstrumentation().targetContext.packageManager

    @Test
    fun resolverOnlyLaunchesTheChosenSystemActivity() {
        var dispatched: Intent? = null
        val navigator = SettingsNavigator(packageManager) { dispatched = it }
        val link = navigator.availableLinks(SettingsDestination.WIFI).first()

        assertEquals(SettingsPage.WIFI, link.page)
        assertTrue(navigator.open(link))
        assertEquals(SettingsPage.WIFI.action, dispatched?.action)
        assertEquals(link.component, dispatched?.component)
    }

    @Test
    fun supportedSettingsPagesOpenFromTheAppAndReturnOnBack() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        val appPackage = instrumentation.targetContext.packageName

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val navigator = SettingsNavigator(packageManager) { intent ->
                scenario.onActivity { activity -> activity.startActivity(intent) }
            }
            val primaryLinks = SettingsDestination.entries.map { destination ->
                navigator.availableLinks(destination).first()
            }
            val fallbackLinks = navigator.availableLinks(SettingsDestination.NOTIFICATIONS)
                .filter { it.page == SettingsPage.APPS || it.page == SettingsPage.GENERAL }
            (primaryLinks + fallbackLinks).distinctBy { it.page }.forEach { link ->
                assertTrue("Could not launch ${link.page.action}", navigator.open(link))
                assertTrue("Settings did not open for ${link.page.action}", awaitPackage(automation, link.component.packageName))
                Log.i("SettingsMatrix", "${link.page.action} -> ${link.component.flattenToShortString()}")
                assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                assertTrue("Back did not return from ${link.page.action}", awaitPackage(automation, appPackage))
            }
        }
    }

    private fun awaitPackage(automation: UiAutomation, packageName: String): Boolean {
        val deadline = SystemClock.elapsedRealtime() + 12_000
        while (SystemClock.elapsedRealtime() < deadline) {
            if (automation.rootInActiveWindow?.packageName == packageName) return true
            SystemClock.sleep(100)
        }
        return false
    }

    @Test
    fun unavailableAndProtectedSettingsActivitiesDoNotCrash() {
        val unavailable = SettingsNavigator(packageManager) { throw ActivityNotFoundException() }
        val candidates = unavailable.availableLinks(SettingsDestination.WIFI)
        assertFalse(unavailable.open(candidates.first()))
        assertEquals(SettingsPage.NETWORK, candidates[1].page)

        val protected = SettingsNavigator(packageManager) { throw SecurityException() }
        assertFalse(protected.open(candidates[1]))
    }
}
