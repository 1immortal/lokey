package com.lokey.tv.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.data.model.DaySchedule
import com.lokey.tv.receiver.ScheduleAlarmReceiver
import com.lokey.tv.ui.lock.LockScreenActivity
import java.util.Calendar

object ScheduleManager {

    private const val TAG = "LokeyScheduleManager"
    const val ACTION_SCHEDULE_ALARM = "com.lokey.tv.action.SCHEDULE_ALARM"

    /**
     * Checks whether the current time falls inside any active day's lock window.
     */
    fun isCurrentTimeInScheduledLock(context: Context): Boolean {
        val prefs = PreferencesManager(context)
        if (!prefs.isWeeklyScheduleEnabled || !prefs.isPinConfigured()) {
            return false
        }

        val schedules = prefs.getWeeklySchedule()
        val now = Calendar.getInstance()
        return isTimeInScheduledLock(now, schedules)
    }

    /**
     * Core pure logic to check if a specific Calendar timestamp is within the active lock intervals.
     */
    fun isTimeInScheduledLock(now: Calendar, schedules: List<DaySchedule>): Boolean {
        val currentDayOfWeek = now.get(Calendar.DAY_OF_WEEK) // Calendar.SUNDAY (1) .. SATURDAY (7)
        val currentMinutesOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)

        // 1. Check today's schedule
        val todaySchedule = schedules.find { it.dayOfWeek == currentDayOfWeek }
        if (todaySchedule != null && todaySchedule.isEnabled) {
            val lockMinutes = todaySchedule.lockHour * 60 + todaySchedule.lockMinute
            val unlockMinutes = todaySchedule.unlockHour * 60 + todaySchedule.unlockMinute

            if (lockMinutes < unlockMinutes) {
                // Intra-day schedule (e.g., 14:00 to 18:00)
                if (currentMinutesOfDay in lockMinutes until unlockMinutes) {
                    return true
                }
            } else if (lockMinutes > unlockMinutes) {
                // Overnight schedule starting today (e.g., 21:00 to 07:00 next day)
                if (currentMinutesOfDay >= lockMinutes) {
                    return true
                }
            } else {
                // lockMinutes == unlockMinutes: all-day 24h lock if enabled
                return true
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
                    return true
                }
            }
        }

        return false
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
        Log.i(TAG, "Checking schedule: shouldBeLocked = $shouldBeLocked")

        if (shouldBeLocked) {
            LockStateRepository.lock(context)
            val intent = Intent(context, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            }
            context.startActivity(intent)
        } else {
            // Unlock TV if currently outside lock window
            LockStateRepository.unlock(context)
        }

        // Always schedule the next transition alarm
        scheduleNextAlarm(context)
    }

    /**
     * Finds the next closest schedule transition (lock or unlock) in the upcoming 7 days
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
        var nextTriggerMillis: Long = Long.MAX_VALUE

        // Iterate through the next 7 days and find all enabled transition points
        for (dayOffset in 0..7) {
            val targetCal = (now.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val targetDayOfWeek = targetCal.get(Calendar.DAY_OF_WEEK)
            val daySched = schedules.find { it.dayOfWeek == targetDayOfWeek } ?: continue
            if (!daySched.isEnabled) continue

            // Transition 1: Lock time
            val lockCal = (targetCal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, daySched.lockHour)
                set(Calendar.MINUTE, daySched.lockMinute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (lockCal.timeInMillis > now.timeInMillis && lockCal.timeInMillis < nextTriggerMillis) {
                nextTriggerMillis = lockCal.timeInMillis
            }

            // Transition 2: Unlock time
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
            if (unlockCal.timeInMillis > now.timeInMillis && unlockCal.timeInMillis < nextTriggerMillis) {
                nextTriggerMillis = unlockCal.timeInMillis
            }
        }

        if (nextTriggerMillis != Long.MAX_VALUE) {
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

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val showIntent = PendingIntent.getActivity(
                        context,
                        0,
                        Intent(context, LockScreenActivity::class.java),
                        PendingIntent.FLAG_IMMUTABLE
                    )
                    alarmManager?.setAlarmClock(
                        AlarmManager.AlarmClockInfo(nextTriggerMillis, showIntent),
                        pendingIntent
                    )
                } else {
                    alarmManager?.setExact(AlarmManager.RTC_WAKEUP, nextTriggerMillis, pendingIntent)
                }
                Log.i(TAG, "Scheduled next TV lock/unlock transition at ${Calendar.getInstance().apply { timeInMillis = nextTriggerMillis }.time}")
            } catch (e: Exception) {
                Log.w(TAG, "Error setting alarm: ${e.message}")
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
        } catch (e: Exception) {
            Log.w(TAG, "Error cancelling alarms: ${e.message}")
        }
    }
}
