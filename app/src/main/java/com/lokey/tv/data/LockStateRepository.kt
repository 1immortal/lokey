package com.lokey.tv.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LockStateRepository {

    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var lastUnlockTimestamp: Long = 0L

    fun init(context: Context) {
        val prefs = PreferencesManager(context)
        _isLocked.value = prefs.isLocked
    }

    fun lock(context: Context? = null) {
        _isLocked.value = true
        context?.let {
            PreferencesManager(it).isLocked = true
        }
    }

    fun unlock(context: Context? = null) {
        _isLocked.value = false
        lastUnlockTimestamp = System.currentTimeMillis()
        context?.let {
            PreferencesManager(it).isLocked = false
        }
    }

    fun isLocked(): Boolean {
        return _isLocked.value
    }

    fun isCurrentlyUnlocked(): Boolean {
        return !_isLocked.value
    }
}
