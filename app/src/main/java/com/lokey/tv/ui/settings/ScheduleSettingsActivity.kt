package com.lokey.tv.ui.settings

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.lokey.tv.R
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.data.model.DaySchedule
import com.lokey.tv.databinding.ActivityScheduleSettingsBinding
import com.lokey.tv.util.LocaleHelper
import com.lokey.tv.util.ScheduleManager
import java.util.Calendar

class ScheduleSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScheduleSettingsBinding
    private lateinit var prefs: PreferencesManager

    private var weeklySchedule = mutableListOf<DaySchedule>()
    private var selectedDayIndex = 0

    override fun attachBaseContext(newBase: Context) {
        val preferences = PreferencesManager(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, preferences.selectedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        binding = ActivityScheduleSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        weeklySchedule = prefs.getWeeklySchedule().toMutableList()
        if (weeklySchedule.size < 7) {
            weeklySchedule = DaySchedule.createDefaultWeek().toMutableList()
        }

        setupHeader()
        setupDaysList()
        setupEditorControls()
        refreshAllDaysSummary()
        selectDay(0)

        // Initial focus on Master switch card
        binding.cardMasterScheduleToggle.requestFocus()
    }

    private fun setupHeader() {
        binding.switchMasterSchedule.isChecked = prefs.isWeeklyScheduleEnabled
        binding.cardMasterScheduleToggle.setOnClickListener {
            val newState = !binding.switchMasterSchedule.isChecked
            binding.switchMasterSchedule.isChecked = newState
        }

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun setupDaysList() {
        val dayCards = listOf(
            binding.dayCardSun,
            binding.dayCardMon,
            binding.dayCardTue,
            binding.dayCardWed,
            binding.dayCardThu,
            binding.dayCardFri,
            binding.dayCardSat
        )

        for (index in dayCards.indices) {
            dayCards[index].setOnClickListener {
                selectDay(index)
            }
        }
    }

    private fun selectDay(index: Int) {
        selectedDayIndex = index
        val daySchedule = weeklySchedule[index]

        // Update day cards visual selection
        val dayCards = listOf(
            binding.dayCardSun,
            binding.dayCardMon,
            binding.dayCardTue,
            binding.dayCardWed,
            binding.dayCardThu,
            binding.dayCardFri,
            binding.dayCardSat
        )
        for (i in dayCards.indices) {
            dayCards[i].isSelected = (i == index)
            dayCards[i].alpha = if (i == index) 1.0f else 0.85f
        }

        // Update editor views
        binding.tvSelectedDayTitle.text = getDayName(daySchedule.dayOfWeek)
        binding.switchDayEnable.isChecked = daySchedule.isEnabled
        updateTimeDisplays()
    }

    private fun setupEditorControls() {
        binding.cardDayEnable.setOnClickListener {
            val current = weeklySchedule[selectedDayIndex]
            current.isEnabled = !binding.switchDayEnable.isChecked
            binding.switchDayEnable.isChecked = current.isEnabled
            refreshAllDaysSummary()
        }

        // Lock time buttons
        binding.btnLockHourPlus.setOnClickListener { adjustLockHour(1) }
        binding.btnLockHourMinus.setOnClickListener { adjustLockHour(-1) }
        binding.btnLockMinPlus.setOnClickListener { adjustLockMinute(15) }
        binding.btnLockMinMinus.setOnClickListener { adjustLockMinute(-15) }
        binding.btnLockMinPlusOne.setOnClickListener { adjustLockMinute(1) }
        binding.btnLockMinMinusOne.setOnClickListener { adjustLockMinute(-1) }

        // Unlock time buttons
        binding.btnUnlockHourPlus.setOnClickListener { adjustUnlockHour(1) }
        binding.btnUnlockHourMinus.setOnClickListener { adjustUnlockHour(-1) }
        binding.btnUnlockMinPlus.setOnClickListener { adjustUnlockMinute(15) }
        binding.btnUnlockMinMinus.setOnClickListener { adjustUnlockMinute(-15) }
        binding.btnUnlockMinPlusOne.setOnClickListener { adjustUnlockMinute(1) }
        binding.btnUnlockMinMinusOne.setOnClickListener { adjustUnlockMinute(-1) }

        // Copy to all days
        binding.btnCopyAllDays.setOnClickListener {
            val source = weeklySchedule[selectedDayIndex]
            for (i in weeklySchedule.indices) {
                weeklySchedule[i] = weeklySchedule[i].copy(
                    isEnabled = source.isEnabled,
                    lockHour = source.lockHour,
                    lockMinute = source.lockMinute,
                    unlockHour = source.unlockHour,
                    unlockMinute = source.unlockMinute
                )
            }
            refreshAllDaysSummary()
            Toast.makeText(this, R.string.schedule_copied_success, Toast.LENGTH_SHORT).show()
        }

        // Save
        binding.btnSaveSchedule.setOnClickListener {
            saveAndApply()
        }
    }

    private fun adjustLockHour(delta: Int) {
        val current = weeklySchedule[selectedDayIndex]
        current.lockHour = (current.lockHour + delta + 24) % 24
        updateTimeDisplays()
        refreshAllDaysSummary()
    }

    private fun adjustLockMinute(delta: Int) {
        val current = weeklySchedule[selectedDayIndex]
        current.lockMinute = (current.lockMinute + delta + 60) % 60
        updateTimeDisplays()
        refreshAllDaysSummary()
    }

    private fun adjustUnlockHour(delta: Int) {
        val current = weeklySchedule[selectedDayIndex]
        current.unlockHour = (current.unlockHour + delta + 24) % 24
        updateTimeDisplays()
        refreshAllDaysSummary()
    }

    private fun adjustUnlockMinute(delta: Int) {
        val current = weeklySchedule[selectedDayIndex]
        current.unlockMinute = (current.unlockMinute + delta + 60) % 60
        updateTimeDisplays()
        refreshAllDaysSummary()
    }

    private fun updateTimeDisplays() {
        val current = weeklySchedule[selectedDayIndex]
        binding.tvLockTimeDisplay.text = current.getFormattedLockTime()
        binding.tvUnlockTimeDisplay.text = current.getFormattedUnlockTime()
    }

    private fun refreshAllDaysSummary() {
        val statusViews = listOf(
            binding.tvDayStatusSun,
            binding.tvDayStatusMon,
            binding.tvDayStatusTue,
            binding.tvDayStatusWed,
            binding.tvDayStatusThu,
            binding.tvDayStatusFri,
            binding.tvDayStatusSat
        )

        for (i in statusViews.indices) {
            val sched = weeklySchedule[i]
            if (sched.isEnabled) {
                statusViews[i].text = "${sched.getFormattedLockTime()} - ${sched.getFormattedUnlockTime()}"
                statusViews[i].setTextColor(getColor(R.color.tv_focus_stroke))
            } else {
                statusViews[i].text = getString(R.string.schedule_disabled_status)
                statusViews[i].setTextColor(getColor(R.color.tv_text_secondary))
            }
        }
    }

    private fun getDayName(dayOfWeek: Int): String {
        return when (dayOfWeek) {
            Calendar.SUNDAY -> getString(R.string.schedule_day_sunday)
            Calendar.MONDAY -> getString(R.string.schedule_day_monday)
            Calendar.TUESDAY -> getString(R.string.schedule_day_tuesday)
            Calendar.WEDNESDAY -> getString(R.string.schedule_day_wednesday)
            Calendar.THURSDAY -> getString(R.string.schedule_day_thursday)
            Calendar.FRIDAY -> getString(R.string.schedule_day_friday)
            Calendar.SATURDAY -> getString(R.string.schedule_day_saturday)
            else -> ""
        }
    }

    private fun saveAndApply() {
        val isMasterEnabled = binding.switchMasterSchedule.isChecked
        prefs.isWeeklyScheduleEnabled = isMasterEnabled
        prefs.saveWeeklySchedule(weeklySchedule)
        ScheduleManager.clearManualUnlock(this)

        if (isMasterEnabled) {
            com.lokey.tv.service.TvLockMonitorService.start(this)
            ScheduleManager.scheduleNextAlarm(this)
            ScheduleManager.checkAndApplySchedule(this)
        } else {
            ScheduleManager.cancelAlarms(this)
            com.lokey.tv.data.LockStateRepository.unlock(this)
        }

        Toast.makeText(this, R.string.schedule_saved_success, Toast.LENGTH_SHORT).show()
        finish()
    }
}
