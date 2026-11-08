package com.lokey.tv.data

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "lokey_tv_prefs"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_RECOVERY_HASH = "recovery_hash"
        private const val KEY_BOOT_LOCK = "boot_lock_enabled"
        private const val KEY_WAKE_LOCK = "wake_lock_enabled"
        private const val KEY_LANGUAGE = "selected_language"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until_timestamp"
        private const val KEY_LOCKED_PACKAGES = "locked_packages"
        private const val KEY_IS_LOCKED = "is_device_locked"
        private const val KEY_SCHEDULE_ENABLED = "weekly_schedule_enabled"
        private const val KEY_WEEKLY_SCHEDULE_JSON = "weekly_schedule_json"
        private const val KEY_LAST_MANUAL_UNLOCK_KEY = "last_manual_unlock_key"

        const val MAX_FAILED_ATTEMPTS = 5
        const val COOLDOWN_SECONDS = 30
    }

    /**
     * Checks whether the user has already configured a master PIN.
     */
    fun isPinConfigured(): Boolean {
        return !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty()
    }

    /**
     * Securely sets a new PIN with a cryptographic salt and SHA-256 hash.
     */
    fun setPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashString(pin + salt)

        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0)
            .apply()
    }

    /**
     * Validates whether the entered PIN matches the stored salted hash.
     */
    fun verifyPin(pin: String): Boolean {
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val storedSalt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val computedHash = hashString(pin + storedSalt)
        val matches = storedHash == computedHash

        if (matches) {
            resetFailedAttempts()
        } else {
            incrementFailedAttempts()
        }
        return matches
    }

    /**
     * Sets emergency recovery answer hash for forgotten PIN.
     */
    fun setRecoveryAnswer(answer: String) {
        val cleanAnswer = answer.trim().lowercase()
        val hash = hashString(cleanAnswer)
        prefs.edit().putString(KEY_RECOVERY_HASH, hash).apply()
    }

    /**
     * Verifies emergency recovery answer.
     */
    fun verifyRecoveryAnswer(answer: String): Boolean {
        val storedHash = prefs.getString(KEY_RECOVERY_HASH, null) ?: return false
        val cleanAnswer = answer.trim().lowercase()
        return storedHash == hashString(cleanAnswer)
    }

    var isLocked: Boolean
        get() = prefs.getBoolean(KEY_IS_LOCKED, true)
        set(value) = prefs.edit().putBoolean(KEY_IS_LOCKED, value).apply()

    var isBootLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_BOOT_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_BOOT_LOCK, value).apply()

    var isWakeLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_WAKE_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_WAKE_LOCK, value).apply()

    var selectedLanguage: String
        get() = prefs.getString(KEY_LANGUAGE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var isWeeklyScheduleEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCHEDULE_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_SCHEDULE_ENABLED, value).apply()

    fun getWeeklySchedule(): List<com.lokey.tv.data.model.DaySchedule> {
        val json = prefs.getString(KEY_WEEKLY_SCHEDULE_JSON, "") ?: ""
        return com.lokey.tv.data.model.DaySchedule.fromJsonArray(json)
    }

    fun saveWeeklySchedule(list: List<com.lokey.tv.data.model.DaySchedule>) {
        val json = com.lokey.tv.data.model.DaySchedule.toJsonArray(list)
        prefs.edit().putString(KEY_WEEKLY_SCHEDULE_JSON, json).apply()
    }

    var lastManualUnlockWindowKey: String?
        get() = prefs.getString(KEY_LAST_MANUAL_UNLOCK_KEY, null)
        set(value) = prefs.edit().putString(KEY_LAST_MANUAL_UNLOCK_KEY, value).apply()

    fun clearManualUnlock() {
        prefs.edit().remove(KEY_LAST_MANUAL_UNLOCK_KEY).apply()
    }

    var lockedPackages: Set<String>
        get() = prefs.getStringSet(KEY_LOCKED_PACKAGES, emptySet()) ?: emptySet()
        set(value) = prefs.edit().putStringSet(KEY_LOCKED_PACKAGES, value).apply()

    fun getFailedAttempts(): Int = prefs.getInt(KEY_FAILED_ATTEMPTS, 0)

    private fun incrementFailedAttempts() {
        val attempts = getFailedAttempts() + 1
        val editor = prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts)
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            val lockoutUntil = System.currentTimeMillis() + (COOLDOWN_SECONDS * 1000L)
            editor.putLong(KEY_LOCKOUT_UNTIL, lockoutUntil)
        }
        editor.apply()
    }

    fun resetFailedAttempts() {
        prefs.edit()
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0)
            .apply()
    }

    fun getRemainingLockoutSeconds(): Int {
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0)
        val now = System.currentTimeMillis()
        if (lockoutUntil > now) {
            return ((lockoutUntil - now) / 1000).toInt() + 1
        }
        return 0
    }

    private fun hashString(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
