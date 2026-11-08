package com.lokey.tv.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.ui.lock.LockScreenActivity

/**
 * Android TV App Lock Accessibility Service.
 *
 * Strict Google Play Policy Compliance:
 * 1. Used strictly for Parental Control / Application Lock protection.
 * 2. Only listens to TYPE_WINDOW_STATE_CHANGED to detect when a protected app is brought to foreground.
 * 3. does NOT retrieve window content (canRetrieveWindowContent=false).
 * 4. does NOT log keystrokes, passwords, or personal user data.
 * 5. does NOT prevent uninstallation or block system settings.
 */
class TvAppLockAccessibilityService : AccessibilityService() {

    private lateinit var preferencesManager: PreferencesManager

    override fun onCreate() {
        super.onCreate()
        preferencesManager = PreferencesManager(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return
        }

        val packageName = event.packageName?.toString() ?: return

        // Skip our own package
        if (packageName == applicationContext.packageName) {
            return
        }

        // Never intercept Android TV System Settings or Package Installer (mandatory Google policy)
        if (packageName.contains("settings", ignoreCase = true) ||
            packageName.contains("packageinstaller", ignoreCase = true)
        ) {
            return
        }

        val lockedApps = preferencesManager.lockedPackages
        if (lockedApps.contains(packageName)) {
            if (!LockStateRepository.isCurrentlyUnlocked()) {
                val lockIntent = Intent(this, LockScreenActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("EXTRA_LOCKED_PACKAGE", packageName)
                }
                startActivity(lockIntent)
            }
        }
    }

    override fun onInterrupt() {
        // Service interrupted
    }
}
