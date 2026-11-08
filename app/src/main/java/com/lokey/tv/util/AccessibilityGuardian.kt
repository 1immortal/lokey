package com.lokey.tv.util

import android.content.Context
import android.provider.Settings
import android.util.Log

object AccessibilityGuardian {

    private const val TAG = "AccessibilityGuardian"
    private val TARGET_SERVICES = listOf(
        "flar2.homebutton/a.i",
        "dev.trooped.tvquickbars/dev.trooped.tvquickbars.services.QuickBarService"
    )

    fun ensureServicesEnabled(context: Context) {
        try {
            val cr = context.contentResolver
            val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
            val currentList = current.split(":").filter { it.isNotBlank() }.toMutableSet()
            var modified = false

            for (target in TARGET_SERVICES) {
                if (!currentList.contains(target)) {
                    currentList.add(target)
                    modified = true
                }
            }

            val isAccessibilityOn = Settings.Secure.getInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1

            if (modified || !isAccessibilityOn) {
                val updated = currentList.joinToString(":")
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, updated)
                Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
                Log.i(TAG, "Enforced active accessibility services: $updated")
            }
        } catch (e: Throwable) {
            Log.w(TAG, "AccessibilityGuardian check: ${e.message}")
        }
    }
}
