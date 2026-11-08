package com.lokey.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.ui.lock.LockScreenActivity

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.Action_BOOT_COMPLETED || action == Intent.Action_MY_PACKAGE_REPLACED) {
            val prefs = PreferencesManager(context)
            if (prefs.isPinConfigured() && prefs.isBootLockEnabled) {
                LockStateRepository.lock()

                val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                context.startActivity(lockIntent)
            }
        }
    }
}
