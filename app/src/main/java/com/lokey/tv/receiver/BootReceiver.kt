package com.lokey.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.ui.lock.LockScreenActivity
import com.lokey.tv.util.ScheduleManager

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            // Keep QuickBars and Button Mapper accessibility persistent across reboots
            com.lokey.tv.util.AccessibilityGuardian.ensureServicesEnabled(context)

            val prefs = PreferencesManager(context)
            if (!prefs.isPinConfigured()) return

            if (prefs.isWeeklyScheduleEnabled) {
                ScheduleManager.scheduleNextAlarm(context)
                ScheduleManager.checkAndApplySchedule(context)
                if (ScheduleManager.isCurrentTimeInScheduledLock(context)) {
                    return
                }
            }

            if (prefs.isBootLockEnabled) {
                LockStateRepository.lock(context)

                val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(lockIntent)
            }
        }
    }
}
