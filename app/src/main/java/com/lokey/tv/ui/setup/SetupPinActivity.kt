package com.lokey.tv.ui.setup

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.lokey.tv.R
import com.lokey.tv.data.PreferencesManager
import com.lokey.tv.databinding.ActivitySetupPinBinding
import com.lokey.tv.ui.lock.LockScreenActivity
import com.lokey.tv.util.LocaleHelper

class SetupPinActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySetupPinBinding
    private lateinit var prefs: PreferencesManager

    private val pinLength = 4
    private val currentPin = StringBuilder()
    private var firstEnteredPin: String? = null

    override fun attachBaseContext(newBase: Context) {
        val preferences = PreferencesManager(newBase)
        super.attachBaseContext(LocaleHelper.applyLocale(newBase, preferences.selectedLanguage))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        binding = ActivitySetupPinBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupKeypadListeners()
        updatePinDots()

        // Focus on button 5
        binding.setupBtn5.requestFocus()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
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
        return super.onKeyDown(keyCode, event)
    }

    private fun setupKeypadListeners() {
        val digitButtons = mapOf(
            binding.setupBtn1 to "1", binding.setupBtn2 to "2", binding.setupBtn3 to "3",
            binding.setupBtn4 to "4", binding.setupBtn5 to "5", binding.setupBtn6 to "6",
            binding.setupBtn7 to "7", binding.setupBtn8 to "8", binding.setupBtn9 to "9",
            binding.setupBtn0 to "0"
        )

        for ((button, digit) in digitButtons) {
            button.setOnClickListener { appendDigit(digit) }
        }

        binding.setupBtnClear.setOnClickListener { clearPin() }
        binding.setupBtnDelete.setOnClickListener { deleteLastDigit() }
    }

    private fun appendDigit(digit: String) {
        if (currentPin.length < pinLength) {
            currentPin.append(digit)
            updatePinDots()

            if (currentPin.length == pinLength) {
                handlePinCompleted()
            }
        }
    }

    private fun deleteLastDigit() {
        if (currentPin.isNotEmpty()) {
            currentPin.deleteCharAt(currentPin.length - 1)
            hideError()
            updatePinDots()
        }
    }

    private fun clearPin() {
        currentPin.clear()
        hideError()
        updatePinDots()
    }

    private fun updatePinDots() {
        val dots = listOf(binding.setupDot1, binding.setupDot2, binding.setupDot3, binding.setupDot4)
        for (i in dots.indices) {
            if (i < currentPin.length) {
                dots[i].setImageResource(R.drawable.pin_dot_filled)
            } else {
                dots[i].setImageResource(R.drawable.pin_dot_empty)
            }
        }
    }

    private fun handlePinCompleted() {
        val entered = currentPin.toString()

        if (firstEnteredPin == null) {
            // Move to Step 2: Confirmation
            firstEnteredPin = entered
            currentPin.clear()
            updatePinDots()
            binding.tvSetupStep.text = getString(R.string.setup_step_confirm)
            binding.setupBtn5.requestFocus()
        } else {
            // Check matching
            if (firstEnteredPin == entered) {
                promptRecoveryQuestion(entered)
            } else {
                showError(getString(R.string.setup_pin_mismatch))
                firstEnteredPin = null
                currentPin.clear()
                binding.tvSetupStep.text = getString(R.string.setup_step_create)
                binding.root.postDelayed({
                    updatePinDots()
                    binding.setupBtn5.requestFocus()
                }, 1000)
            }
        }
    }

    private fun promptRecoveryQuestion(pinToSave: String) {
        val input = EditText(this).apply {
            hint = getString(R.string.setup_security_answer_hint)
            setTextColor(getColor(R.color.tv_text_primary))
            setHintTextColor(getColor(R.color.tv_text_secondary))
        }

        AlertDialog.Builder(this, R.style.Theme_LokeyTv)
            .setTitle(getString(R.string.setup_security_question_title))
            .setMessage(getString(R.string.setup_security_question_label))
            .setView(input)
            .setCancelable(false)
            .setPositiveButton(R.string.setup_complete_button) { _, _ ->
                val answer = input.text.toString().ifBlank { "tv" }
                prefs.setPin(pinToSave)
                prefs.setRecoveryAnswer(answer)
                com.lokey.tv.data.LockStateRepository.lock(this)

                val intent = Intent(this, LockScreenActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(intent)
                finish()
            }
            .show()
    }

    private fun showError(msg: String) {
        binding.tvSetupError.text = msg
        binding.tvSetupError.visibility = View.VISIBLE
        listOf(binding.setupDot1, binding.setupDot2, binding.setupDot3, binding.setupDot4).forEach {
            it.setImageResource(R.drawable.pin_dot_error)
        }
    }

    private fun hideError() {
        binding.tvSetupError.visibility = View.INVISIBLE
    }
}
