package com.lokey.tv.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class DaySchedule(
    val dayOfWeek: Int, // Calendar.SUNDAY (1) .. Calendar.SATURDAY (7)
    var isEnabled: Boolean = false,
    var lockHour: Int = 21,
    var lockMinute: Int = 0,
    var unlockHour: Int = 7,
    var unlockMinute: Int = 0
) {
    fun getFormattedLockTime(): String {
        return String.format("%02d:%02d", lockHour, lockMinute)
    }

    fun getFormattedUnlockTime(): String {
        return String.format("%02d:%02d", unlockHour, unlockMinute)
    }

    fun toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("dayOfWeek", dayOfWeek)
            put("isEnabled", isEnabled)
            put("lockHour", lockHour)
            put("lockMinute", lockMinute)
            put("unlockHour", unlockHour)
            put("unlockMinute", unlockMinute)
        }
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): DaySchedule {
            return DaySchedule(
                dayOfWeek = obj.optInt("dayOfWeek", Calendar.SUNDAY),
                isEnabled = obj.optBoolean("isEnabled", false),
                lockHour = obj.optInt("lockHour", 21),
                lockMinute = obj.optInt("lockMinute", 0),
                unlockHour = obj.optInt("unlockHour", 7),
                unlockMinute = obj.optInt("unlockMinute", 0)
            )
        }

        fun createDefaultWeek(): List<DaySchedule> {
            val days = listOf(
                Calendar.SUNDAY,
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY,
                Calendar.SATURDAY
            )
            return days.map { day ->
                DaySchedule(
                    dayOfWeek = day,
                    isEnabled = false,
                    lockHour = 21,
                    lockMinute = 0,
                    unlockHour = 7,
                    unlockMinute = 0
                )
            }
        }

        fun toJsonArray(list: List<DaySchedule>): String {
            val array = JSONArray()
            list.forEach { array.put(it.toJsonObject()) }
            return array.toString()
        }

        fun fromJsonArray(jsonStr: String): List<DaySchedule> {
            if (jsonStr.isBlank()) return createDefaultWeek()
            return try {
                val array = JSONArray(jsonStr)
                val list = mutableListOf<DaySchedule>()
                for (i in 0 until array.length()) {
                    list.add(fromJsonObject(array.getJSONObject(i)))
                }
                if (list.size < 7) createDefaultWeek() else list
            } catch (e: Exception) {
                createDefaultWeek()
            }
        }
    }
}
