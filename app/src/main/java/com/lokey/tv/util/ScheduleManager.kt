package com.lokey.tv.util

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.lokey.tv.R
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.data.model.DaySchedule
import com.lokey.tv.receiver.ScheduleAlarmReceiver
import com.lokey.tv.ui.lock.LockScreenActivity
import java.util.Calendar
import java.util.Date

object ScheduleManager {

    private const val TAG = "LokeyScheduleManager"
    const val ACTION_SCHEDULE_ALARM = "com.lokey.tv.action.SCHEDULE_ALARM"
    const val ACTION_SCHEDULE_UNLOCK = "com.lokey.tv.action.SCHEDULE_UNLOCK"

    /**
     * Determines whether a specific timestamp is within any enabled day's lock window.
     * Returns a unique key representing the window (e.g. "1-21:0") or null if outside all windows.
     */
    fun getActiveLockWindowKey(now: Calendar, schedules: List<DaySchedule>): String? {
        val currentDayOfWeek = now.get(Calendar.DAY_OF_WEEK) // 1 (Sun) .. 7 (Sat)
        val currentMinutesOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        // 1. Check today's schedule
        val todaySchedule = schedules.find { it.dayOfWeek == currentDayOfWeek }
        if (todaySchedule != null && todaySchedule.isEnabled) {
            val lockMinutes = todaySchedule.lockHour * 60 + todaySchedule.lockMinute
            val unlockMinutes = todaySchedule.unlockHour * 60 + todaySchedule.unlockMinute

            if (lockMinutes < unlockMinutes) {
                // Intra-day lock (e.g., 14:00 to 18:00)
                if (currentMinutesOfDay in lockMinutes until unlockMinutes) {
                    return "$currentDayOfWeek-${todaySchedule.lockHour}:${todaySchedule.lockMinute}"
                }
            } else if (lockMinutes > unlockMinutes) {
                // Overnight lock starting today (e.g., 21:00 to 07:00 next morning)
                if (currentMinutesOfDay >= lockMinutes) {
                    return "$currentDayOfWeek-${todaySchedule.lockHour}:${todaySchedule.lockMinute}"
                }
            } else {
                // lockMinutes == unlockMinutes: all-day 24h lock
                return "$currentDayOfWeek-${todaySchedule.lockHour}:${todaySchedule.lockMinute}"
            }
        }

        // 2. Check yesterday's schedule for overnight lock spilling into today
        val previousDayOfWeek = if (currentDayOfWeek == Calendar.SUNDAY) Calendar.SATURDAY else currentDayOfWeek - 1
        val yesterdaySchedule = schedules.find { it.dayOfWeek == previousDayOfWeek }
        if (yesterdaySchedule != null && yesterdaySchedule.isEnabled) {
            val lockMinutes = yesterdaySchedule.lockHour * 60 + yesterdaySchedule.lockMinute
            val unlockMinutes = yesterdaySchedule.unlockHour * 60 + yesterdaySchedule.unlockMinute

            if (lockMinutes > unlockMinutes) {
                // Spills into morning of current day until unlockMinutes
                if (currentMinutesOfDay < unlockMinutes) {
                    return "$previousDayOfWeek-${yesterdaySchedule.lockHour}:${yesterdaySchedule.lockMinute}"
                }
            }
        }

        return null
    }

    /**
     * Core pure logic to check if a specific Calendar timestamp is within active lock intervals.
     */
    fun isTimeInScheduledLock(now: Calendar, schedules: List<DaySchedule>): Boolean {
        return getActiveLockWindowKey(now, schedules) != null
    }

    /**
     * Checks whether the current time falls inside any active day's lock window,
     * taking into account any manual PIN unlock performed during the current window.
     */
    fun isCurrentTimeInScheduledLock(context: Context): Boolean {
        val prefs = PreferencesManager(context)
        if (!prefs.isWeeklyScheduleEnabled || !prefs.isPinConfigured()) {
            return false
        }

        val schedules = prefs.getWeeklySchedule()
        val now = Calendar.getInstance()
        val activeWindowKey = getActiveLockWindowKey(now, schedules) ?: return false

        // If the user manually unlocked with correct PIN during this exact lock window, respect it!
        val lastManualUnlockKey = prefs.lastManualUnlockWindowKey
        if (lastManualUnlockKey != null && lastManualUnlockKey == activeWindowKey) {
            Log.d(TAG, "Window $activeWindowKey is currently manually unlocked by PIN")
            return false
        }

        return true
    }

    /**
     * Records that the user manually unlocked the current lock window with PIN.
     */
    fun recordManualUnlock(context: Context) {
        val prefs = PreferencesManager(context)
        val now = Calendar.getInstance()
        val schedules = prefs.getWeeklySchedule()
        val activeWindowKey = getActiveLockWindowKey(now, schedules)
        if (activeWindowKey != null) {
            prefs.lastManualUnlockWindowKey = activeWindowKey
            Log.i(TAG, "Recorded manual PIN unlock for window: $activeWindowKey")
        }
    }

    /**
     * Clears any active manual unlock (e.g. when user clicks "Lock Now").
     */
    fun clearManualUnlock(context: Context) {
        val prefs = PreferencesManager(context)
        prefs.clearManualUnlock()
        Log.i(TAG, "Cleared manual unlock override")
    }

    /**
     * Immediately locks the TV and brings LockScreenActivity to the front.
     */
    fun lockTv(context: Context) {
        Log.i(TAG, "Applying SCHEDULED LOCK on TV")
        LockStateRepository.lock(context)

        val lockIntent = Intent(context, LockScreenActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }

        try {
            context.startActivity(lockIntent)
        } catch (e: Throwable) {
            Log.w(TAG, "startActivity failed: ${e.message}")
        }

        // In Android 14, post high-priority full-screen intent notification to bypass background start restrictions
        try {
            val pendingIntent = PendingIntent.getActivity(
                context,
                1002,
                lockIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val notification = NotificationCompat.Builder(context, "tv_lock_monitor_channel")
                .setSmallIcon(R.drawable.ic_lock)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(R.string.lock_screen_title))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(pendingIntent, true)
                .setAutoCancel(true)
                .build()
            nm?.notify(1002, notification)
        } catch (e: Throwable) {
            Log.w(TAG, "Full screen notification failed: ${e.message}")
        }
    }

    /**
     * Immediately unlocks the TV and dismisses LockScreenActivity.
     */
    fun unlockTv(context: Context) {
        Log.i(TAG, "Applying SCHEDULED UNLOCK on TV")
        LockStateRepository.unlock(context)

        // Clear manual unlock override when window ends
        val prefs = PreferencesManager(context)
        prefs.clearManualUnlock()

        // Broadcast unlock to LockScreenActivity to dismiss itself immediately
        val unlockIntent = Intent(ACTION_SCHEDULE_UNLOCK).apply {
            setPackage(context.packageName)
        }
        context.sendBroadcast(unlockIntent)
    }

    /**
     * Checks the current schedule and applies lock or unlock state immediately.
     */
    fun checkAndApplySchedule(context: Context) {
        val prefs = PreferencesManager(context)
        if (!prefs.isWeeklyScheduleEnabled || !prefs.isPinConfigured()) {
            return
        }

        val shouldBeLocked = isCurrentTimeInScheduledLock(context)
        Log.d(TAG, "Checking schedule: shouldBeLocked = $shouldBeLocked, currentlyLocked = ${LockStateRepository.isLocked()}")

        if (shouldBeLocked) {
            if (!LockStateRepository.isLocked()) {
                lockTv(context)
            }
        } else {
            if (LockStateRepository.isLocked()) {
                unlockTv(context)
            }
        }

        // Always ensure the next transition alarm is scheduled
        scheduleNextAlarm(context)
    }

    /**
     * Finds the next closest schedule transition (lock or unlock) in the upcoming 8 days
     * and sets an exact AlarmManager alarm.
     */
    fun scheduleNextAlarm(context: Context) {
        val prefs = PreferencesManager(context)
        if (!prefs.isWeeklyScheduleEnabled || !prefs.isPinConfigured()) {
            cancelAlarms(context)
            return
        }

        val schedules = prefs.getWeeklySchedule()
        val now = Calendar.getInstance()
        val candidates = mutableListOf<Long>()

        for (dayOffset in 0..7) {
            val targetCal = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val targetDayOfWeek = targetCal.get(Calendar.DAY_OF_WEEK)
            val daySched = schedules.find { it.dayOfWeek == targetDayOfWeek } ?: continue
            if (!daySched.isEnabled) continue

            // 1. Lock time candidate
            val lockCal = (targetCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, daySched.lockHour)
                set(Calendar.MINUTE, daySched.lockMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            candidates.add(lockCal.timeInMillis)

            // 2. Unlock time candidate
            val unlockCal = (targetCal.clone() as Calendar).apply {
                val isOvernight = daySched.lockHour > daySched.unlockHour ||
                        (daySched.lockHour == daySched.unlockHour && daySched.lockMinute > daySched.unlockMinute)
                if (isOvernight) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                set(Calendar.HOUR_OF_DAY, daySched.unlockHour)
                set(Calendar.MINUTE, daySched.unlockMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            candidates.add(unlockCal.timeInMillis)
        }

        // Also check yesterday's unlock time if it's an overnight schedule that unlocks today
        val currentDay = now.get(Calendar.DAY_OF_WEEK)
        val prevDayOfWeek = if (currentDay == Calendar.SUNDAY) Calendar.SATURDAY else currentDay - 1
        val yesterdaySched = schedules.find { it.dayOfWeek == prevDayOfWeek }
        if (yesterdaySched != null && yesterdaySched.isEnabled) {
            val isOvernight = yesterdaySched.lockHour > yesterdaySched.unlockHour ||
                    (yesterdaySched.lockHour == yesterdaySched.unlockHour && yesterdaySched.lockMinute > yesterdaySched.unlockMinute)
            if (isOvernight) {
                val yUnlockCal = (now.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, yesterdaySched.unlockHour)
                    set(Calendar.MINUTE, yesterdaySched.unlockMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                candidates.add(yUnlockCal.timeInMillis)
            }
        }

        val nextTriggerMillis = candidates.filter { it > now.timeInMillis }.minOrNull()

        if (nextTriggerMillis != null) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
            val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
                action = ACTION_SCHEDULE_ALARM
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                2001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, LockScreenActivity::class.java),
                        PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager.setAlarmClock(
                        AlarmManager.AlarmClockInfo(nextTriggerMillis, showIntent),
                        pendingIntent
                    )
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pendingIntent)
                }
                Log.i(TAG, "Scheduled next TV lock/unlock transition at ${Date(nextTriggerMillis)}")
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException setting alarmClock, falling back: ${e.message}")
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pendingIntent)
                    } else {
                        alarmManager.set(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pendingIntent)
                    }
                    Log.i(TAG, "Fallback scheduled alarm at ${Date(nextTriggerMillis)}")
                } catch (e2: Throwable) {
                    Log.e(TAG, "Failed to schedule alarm: ${e2.message}")
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Error setting alarm: ${e.message}")
            }
        }
    }

    fun cancelAlarms(context: Context) {
        try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            val intent = Intent(context, ScheduleAlarmReceiver::class.java).apply {
                action = ACTION_SCHEDULE_ALARM
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                2001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager?.cancel(pendingIntent)
            Log.i(TAG, "Cancelled scheduled alarms")
        } catch (e: Throwable) {
            Log.w(TAG, "Error cancelling alarms: ${e.message}")
        }
    }
}
