package com.lokey.tv.ui.lock

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.animation.AnimationUtils
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.lokey.tv.R
import com.lokey.tv.data.LockStateRepository
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.databinding.ActivityLockScreenBinding
import com.lokey.tv.service.TvLockMonitorService
import com.lokey.tv.ui.settings.SettingsActivity
import com.lokey.tv.ui.setup.SetupPinActivity
import com.lokey.tv.util.LocaleHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class LockScreenActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLockScreenBinding
    private lateinit var prefs: PreferencesManager
    private val currentPin = StringBuilder()
    private val pinLength = 4
    private var cooldownTimer: CountDownTimer? = null

    private val scheduleUnlockReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == com.lokey.tv.util.ScheduleManager.ACTION_SCHEDULE_UNLOCK) {
                Log.i(TAG, "Dismissing lock screen due to schedule unlock")
                runOnUiThread {
                    if (!isFinishing) {
                        handleExitToTv()
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "LokeyLockScreen"
        const val EXTRA_FORCE_LOCK = "extra_force_lock"
    }

    override fun attachBaseContext(newBase: Context) {
        val preferences = PreferencesManager(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, preferences.selectedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)

        // Route to first-time setup if no PIN is configured yet
        if (!prefs.isPinConfigured()) {
            LockStateRepository.unlock(this)
            startActivity(Intent(this, SetupPinActivity::class.java))
            finish()
            return
        }

        // Lock TV immediately whenever Lokey is launched
        LockStateRepository.lock(this)

        // Keep foreground monitor active (safely guarded)
        try {
            TvLockMonitorService.start(this)
        } catch (e: Throwable) {
            Log.w(TAG, "Monitor service start: ${e.message}")
        }

        // Enable show when locked on modern Android TV
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        binding = ActivityLockScreenBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Intercept system Back button via OnBackPressedDispatcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (LockStateRepository.isLocked()) {
                    handleBackBlocked()
                } else {
                    handleExitToTv()
                }
            }
        })

        setupDateDisplay()
        setupKeypadListeners()
        setupActionButtons()
        setupDashboardButtons()
        updateUiState()

        val unlockFilter = android.content.IntentFilter(com.lokey.tv.util.ScheduleManager.ACTION_SCHEDULE_UNLOCK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(scheduleUnlockReceiver, unlockFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(scheduleUnlockReceiver, unlockFilter)
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        // If re-launched from TV menu or intent, enforce lock
        LockStateRepository.lock(this)
        updateUiState()
    }

    override fun onResume() {
        super.onResume()
        updateUiState()
        if (LockStateRepository.isLocked()) {
            applyLockTaskMode(true)
            checkLockoutStatus()
            updatePinDots()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Prevent escaping to TV Home / Recents while locked
        if (!isFinishing && LockStateRepository.isLocked() && prefs.isPinConfigured()) {
            val intent = Intent(this, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
        }
    }

    override fun onStop() {
        super.onStop()
        // If someone minimized the locked activity, pull it back immediately
        if (!isFinishing && LockStateRepository.isLocked() && prefs.isPinConfigured()) {
            val intent = Intent(this, LockScreenActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        cooldownTimer?.cancel()
        try {
            unregisterReceiver(scheduleUnlockReceiver)
        } catch (e: Throwable) {
            // Ignore
        }
    }

    /**
     * Intercept physical remote number buttons (0-9), Back button, and D-Pad actions.
     */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            if (LockStateRepository.isLocked()) {
                handleBackBlocked()
                return true
            } else {
                handleExitToTv()
                return true
            }
        }

        if (LockStateRepository.isLocked()) {
            if (prefs.getRemainingLockoutSeconds() > 0) {
                return super.onKeyDown(keyCode, event)
            }

            when (keyCode) {
                KeyEvent.KEYCODE_0, KeyEvent.KEYCODE_NUMPAD_0 -> { appendDigit("0"); return true }
                KeyEvent.KEYCODE_1, KeyEvent.KEYCODE_NUMPAD_1 -> { appendDigit("1"); return true }
                KeyEvent.KEYCODE_2, KeyEvent.KEYCODE_NUMPAD_2 -> { appendDigit("2"); return true }
                KeyEvent.KEYCODE_3, KeyEvent.KEYCODE_NUMPAD_3 -> { appendDigit("3"); return true }
                KeyEvent.KEYCODE_4, KeyEvent.KEYCODE_NUMPAD_4 -> { appendDigit("4"); return true }
                KeyEvent.KEYCODE_5, KeyEvent.KEYCODE_NUMPAD_5 -> { appendDigit("5"); return true }
                KeyEvent.KEYCODE_6, KeyEvent.KEYCODE_NUMPAD_6 -> { appendDigit("6"); return true }
                KeyEvent.KEYCODE_7, KeyEvent.KEYCODE_NUMPAD_7 -> { appendDigit("7"); return true }
                KeyEvent.KEYCODE_8, KeyEvent.KEYCODE_NUMPAD_8 -> { appendDigit("8"); return true }
                KeyEvent.KEYCODE_9, KeyEvent.KEYCODE_NUMPAD_9 -> { appendDigit("9"); return true }
                KeyEvent.KEYCODE_DEL -> { deleteLastDigit(); return true }
                KeyEvent.KEYCODE_CLEAR -> { clearPin(); return true }
            }
        }

        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK && LockStateRepository.isLocked()) {
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (LockStateRepository.isLocked()) {
            handleBackBlocked()
        } else {
            handleExitToTv()
        }
    }

    private fun handleBackBlocked() {
        showErrorMessage(getString(R.string.lock_screen_back_blocked))
        try {
            val shake = AnimationUtils.loadAnimation(this, R.anim.shake)
            binding.imgLockStatus.startAnimation(shake)
            binding.keypadCard.startAnimation(shake)
        } catch (e: Exception) {
            Log.w(TAG, "Shake animation failed", e)
        }
    }

    private fun handleExitToTv() {
        applyLockTaskMode(false)
        val pm = packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val resolveInfos = pm.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        var launchedSystemHome = false
        for (info in resolveInfos) {
            if (info.activityInfo.packageName != packageName) {
                val intent = pm.getLaunchIntentForPackage(info.activityInfo.packageName)
                if (intent != null) {
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    startActivity(intent)
                    launchedSystemHome = true
                    break
                }
            }
        }
        if (!launchedSystemHome) {
            moveTaskToBack(true)
        }
        finish()
    }

    private fun applyLockTaskMode(enable: Boolean) {
        try {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val isCurrentlyLocked = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am?.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
            } else {
                false
            }

            if (enable) {
                if (!isCurrentlyLocked) {
                    startLockTask()
                }
            } else {
                if (isCurrentlyLocked) {
                    stopLockTask()
                }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Screen pinning / kiosk toggle: ${e.message}")
        }
    }

    private fun updateUiState() {
        val isLocked = LockStateRepository.isLocked()

        if (isLocked) {
            binding.keypadCard.visibility = View.VISIBLE
            binding.dashboardCard.visibility = View.GONE
            binding.layoutLockActions.visibility = View.VISIBLE

            binding.tvTitle.text = getString(R.string.lock_screen_title)
            binding.tvSubtitle.text = getString(R.string.lock_screen_enter_pin)
            binding.imgLockStatus.setImageResource(R.drawable.ic_lock)
            binding.imgLockStatus.setColorFilter(getColor(R.color.tv_focus_stroke))

            binding.btn5.requestFocus()
        } else {
            binding.keypadCard.visibility = View.GONE
            binding.dashboardCard.visibility = View.VISIBLE
            binding.layoutLockActions.visibility = View.GONE

            binding.tvTitle.text = getString(R.string.dashboard_title)
            binding.tvSubtitle.text = getString(R.string.dashboard_desc_unlocked)
            binding.imgLockStatus.setImageResource(R.drawable.ic_lock)
            binding.imgLockStatus.setColorFilter(getColor(R.color.tv_success))

            binding.btnLockNow.requestFocus()
        }
    }

    private fun setupDateDisplay() {
        val dateFormat = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault())
        binding.tvDate.text = dateFormat.format(Date())
    }

    private fun setupKeypadListeners() {
        val digitButtons = mapOf(
            binding.btn1 to "1", binding.btn2 to "2", binding.btn3 to "3",
            binding.btn4 to "4", binding.btn5 to "5", binding.btn6 to "6",
            binding.btn7 to "7", binding.btn8 to "8", binding.btn9 to "9",
            binding.btn0 to "0"
        )

        for ((button, digit) in digitButtons) {
            button.setOnClickListener { appendDigit(digit) }
        }

        binding.btnClear.setOnClickListener { clearPin() }
        binding.btnDelete.setOnClickListener { deleteLastDigit() }
    }

    private fun setupActionButtons() {
        binding.btnForgotPin.setOnClickListener { showForgotPinDialog() }
        binding.btnSettings.setOnClickListener {
            // Verify PIN before opening settings
            if (currentPin.length == pinLength && prefs.verifyPin(currentPin.toString())) {
                LockStateRepository.unlock(this)
                startActivity(Intent(this, SettingsActivity::class.java))
            } else {
                showErrorMessage(getString(R.string.lock_screen_enter_pin))
                binding.btn5.requestFocus()
            }
        }
    }

    private fun setupDashboardButtons() {
        binding.btnLockNow.setOnClickListener {
            com.lokey.tv.util.ScheduleManager.clearManualUnlock(this)
            LockStateRepository.lock(this)
            applyLockTaskMode(true)
            clearPin()
            updateUiState()
            Toast.makeText(this, R.string.lock_engaged_success, Toast.LENGTH_SHORT).show()
        }

        binding.btnExitHome.setOnClickListener {
            handleExitToTv()
        }

        binding.btnDashboardSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    private fun appendDigit(digit: String) {
        if (prefs.getRemainingLockoutSeconds() > 0) return
        if (currentPin.length < pinLength) {
            currentPin.append(digit)
            updatePinDots()

            if (currentPin.length == pinLength) {
                verifyEnteredPin()
            }
        }
    }

    private fun deleteLastDigit() {
        if (currentPin.isNotEmpty()) {
            currentPin.deleteCharAt(currentPin.length - 1)
            hideErrorMessage()
            updatePinDots()
        }
    }

    private fun clearPin() {
        currentPin.clear()
        hideErrorMessage()
        updatePinDots()
    }

    private fun updatePinDots() {
        val dots = listOf(binding.dot1, binding.dot2, binding.dot3, binding.dot4)
        for (i in dots.indices) {
            if (i < currentPin.length) {
                dots[i].setImageResource(R.drawable.pin_dot_filled)
            } else {
                dots[i].setImageResource(R.drawable.pin_dot_empty)
            }
        }
    }

    private fun verifyEnteredPin() {
        val entered = currentPin.toString()
        if (prefs.verifyPin(entered)) {
            // PIN Correct! Unlock TV and stop screen pinning
            LockStateRepository.unlock(this)
            com.lokey.tv.util.ScheduleManager.recordManualUnlock(this)
            applyLockTaskMode(false)
            clearPin()
            updateUiState()
        } else {
            // PIN Incorrect
            showErrorState()
        }
    }

    private fun showErrorState() {
        listOf(binding.dot1, binding.dot2, binding.dot3, binding.dot4).forEach {
            it.setImageResource(R.drawable.pin_dot_error)
        }

        val remainingLockout = prefs.getRemainingLockoutSeconds()
        if (remainingLockout > 0) {
            startCooldown(remainingLockout)
        } else {
            val remainingAttempts = PreferencesManager.MAX_FAILED_ATTEMPTS - prefs.getFailedAttempts()
            showErrorMessage(
                getString(R.string.lock_screen_pin_incorrect) + " " +
                getString(R.string.lock_screen_attempts_remaining, remainingAttempts)
            )
            binding.root.postDelayed({
                clearPin()
            }, 800)
        }
    }

    private fun startCooldown(seconds: Int) {
        setKeypadEnabled(false)
        cooldownTimer?.cancel()
        cooldownTimer = object : CountDownTimer((seconds * 1000).toLong(), 1000) {
            override fun onTick(millisUntilFinished: Long) {
                val secs = (millisUntilFinished / 1000).toInt() + 1
                showErrorMessage(getString(R.string.lock_screen_cooldown, secs))
            }

            override fun onFinish() {
                setKeypadEnabled(true)
                hideErrorMessage()
                clearPin()
                binding.btn5.requestFocus()
            }
        }.start()
    }

    private fun checkLockoutStatus() {
        val remaining = prefs.getRemainingLockoutSeconds()
        if (remaining > 0) {
            startCooldown(remaining)
        } else {
            setKeypadEnabled(true)
            hideErrorMessage()
        }
    }

    private fun setKeypadEnabled(enabled: Boolean) {
        val buttons = listOf(
            binding.btn1, binding.btn2, binding.btn3,
            binding.btn4, binding.btn5, binding.btn6,
            binding.btn7, binding.btn8, binding.btn9,
            binding.btnClear, binding.btn0, binding.btnDelete
        )
        buttons.forEach { it.isEnabled = enabled }
    }

    private fun showErrorMessage(msg: String) {
        binding.tvErrorMessage.text = msg
        binding.tvErrorMessage.visibility = View.VISIBLE
    }

    private fun hideErrorMessage() {
        binding.tvErrorMessage.visibility = View.INVISIBLE
    }

    private fun showForgotPinDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.setup_security_answer_hint)
            setTextColor(getColor(R.color.tv_text_primary))
            setHintTextColor(getColor(R.color.tv_text_secondary))
        }

        AlertDialog.Builder(this, R.style.Theme_LokeyTv)
            .setTitle(getString(R.string.recovery_title))
            .setMessage(getString(R.string.setup_security_question_label))
            .setView(input)
            .setPositiveButton(R.string.action_unlock) { _, _ ->
                val answer = input.text.toString()
                if (prefs.verifyRecoveryAnswer(answer)) {
                    prefs.resetFailedAttempts()
                    startActivity(Intent(this, SetupPinActivity::class.java))
                    finish()
                } else {
                    showErrorMessage(getString(R.string.recovery_incorrect))
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
