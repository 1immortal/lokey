package com.lokey.tv.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.lokey.tv.R
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.databinding.ActivitySettingsBinding
import com.lokey.tv.databinding.DialogProminentDisclosureBinding
import com.lokey.tv.ui.lock.LockScreenActivity
import com.lokey.tv.ui.setup.SetupPinActivity
import com.lokey.tv.util.LocaleHelper

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: PreferencesManager

    override fun attachBaseContext(newBase: Context) {
        val preferences = PreferencesManager(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, preferences.selectedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        setupListeners()

        // Focus first card for D-Pad navigation
        binding.cardChangePin.requestFocus()
    }

    private fun setupUI() {
        binding.switchLockOnBoot.isChecked = prefs.isBootLockEnabled
        binding.switchLockOnWake.isChecked = prefs.isWakeLockEnabled

        val currentLangLabel = when (prefs.selectedLanguage) {
            LocaleHelper.LANG_HEBREW -> getString(R.string.lang_hebrew)
            LocaleHelper.LANG_ENGLISH -> getString(R.string.lang_english)
            else -> getString(R.string.lang_system)
        }
        binding.tvCurrentLanguage.text = currentLangLabel

        if (prefs.isWeeklyScheduleEnabled) {
            binding.tvScheduleSummary.text = getString(R.string.schedule_master_enable) + " (פעיל)"
        } else {
            binding.tvScheduleSummary.text = getString(R.string.settings_schedule_card_desc)
        }
    }

    private fun setupListeners() {
        binding.btnBackToLock.setOnClickListener {
            startActivity(Intent(this, LockScreenActivity::class.java))
            finish()
        }

        binding.cardChangePin.setOnClickListener {
            startActivity(Intent(this, SetupPinActivity::class.java))
        }

        binding.cardLockOnBoot.setOnClickListener {
            val newState = !binding.switchLockOnBoot.isChecked
            binding.switchLockOnBoot.isChecked = newState
            prefs.isBootLockEnabled = newState
        }

        binding.cardLockOnWake.setOnClickListener {
            val newState = !binding.switchLockOnWake.isChecked
            binding.switchLockOnWake.isChecked = newState
            prefs.isWakeLockEnabled = newState
        }

        binding.cardWeeklySchedule.setOnClickListener {
            startActivity(Intent(this, ScheduleSettingsActivity::class.java))
        }

        binding.cardLanguage.setOnClickListener {
            toggleLanguage()
        }

        binding.cardDisclosure.setOnClickListener {
            showProminentDisclosureDialog()
        }
    }

    private fun toggleLanguage() {
        val nextLang = when (prefs.selectedLanguage) {
            LocaleHelper.LANG_HEBREW -> LocaleHelper.LANG_ENGLISH
            LocaleHelper.LANG_ENGLISH -> LocaleHelper.LANG_HEBREW
            else -> {
                // If system default, switch to the other one
                if (resources.configuration.locales[0].language.startsWith("iw") ||
                    resources.configuration.locales[0].language.startsWith("he")
                ) {
                    LocaleHelper.LANG_ENGLISH
                } else {
                    LocaleHelper.LANG_HEBREW
                }
            }
        }

        prefs.selectedLanguage = nextLang
        // Recreate activity to apply locale changes
        val intent = intent
        finish()
        startActivity(intent)
    }

    private fun showProminentDisclosureDialog() {
        val dialogBinding = DialogProminentDisclosureBinding.inflate(layoutInflater)

        val dialog = AlertDialog.Builder(this, R.style.Theme_LokeyTv)
            .setView(dialogBinding.root)
            .create()

        dialogBinding.btnDialogCancel.setOnClickListener {
            dialog.dismiss()
        }

        dialogBinding.btnDialogAgree.setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        dialogBinding.btnDialogAgree.requestFocus()
    }
}
