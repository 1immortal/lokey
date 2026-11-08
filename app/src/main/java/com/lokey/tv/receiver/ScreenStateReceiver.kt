package com.lokey.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.ui.lock.LockScreenActivity

class ScreenStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        com.lokey.tv.util.AccessibilityGuardian.ensureServicesEnabled(context)
        val prefs = PreferencesManager(context)

        if (!prefs.isPinConfigured()) {
            return
        }

        // Check weekly schedule first
        if (prefs.isWeeklyScheduleEnabled) {
            com.lokey.tv.util.ScheduleManager.checkAndApplySchedule(context)
            if (com.lokey.tv.util.ScheduleManager.isCurrentTimeInScheduledLock(context)) {
                return
            }
        }

        if (!prefs.isWakeLockEnabled) {
            return
        }

        when (action) {
            Intent.ACTION_SCREEN_OFF -> {
                LockStateRepository.lock()
            }
            Intent.ACTION_SCREEN_ON,
            "android.intent.action.DREAMING_STOPPED" -> {
                LockStateRepository.lock()
                val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
                context.startActivity(lockIntent)
            }
        }
    }
}
