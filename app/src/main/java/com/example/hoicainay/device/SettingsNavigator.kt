package com.example.hoicainay.device

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

internal class SettingsNavigator(
    private val packageManager: PackageManager,
    private val startActivity: (Intent) -> Unit
) {
    class Link internal constructor(val page: SettingsPage, val component: ComponentName) {
        internal fun intent(): Intent = Intent(page.action).setComponent(component)
    }

    fun availableLinks(destination: SettingsDestination): List<Link> =
        destination.pages(Build.VERSION.SDK_INT).mapNotNull(::resolve)

    fun open(link: Link): Boolean = try {
        startActivity(link.intent())
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    @Suppress("DEPRECATION")
    private fun resolve(page: SettingsPage): Link? {
        val handler = packageManager.queryIntentActivities(
            Intent(page.action),
            PackageManager.MATCH_DEFAULT_ONLY or PackageManager.MATCH_SYSTEM_ONLY
        ).firstOrNull { result ->
            result.activityInfo?.let { it.exported && it.permission == null } == true
        }?.activityInfo ?: return null

        return Link(page, ComponentName(handler.packageName, handler.name))
    }
}
