package com.lokey.tv.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.lokey.tv.util.ScheduleManager

class ScheduleAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        Log.i("ScheduleAlarmReceiver", "Received scheduled lock/unlock alarm trigger")
        ScheduleManager.checkAndApplySchedule(context)
    }
}
