package com.lokey.tv.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object LockStateRepository {

    private val _isLocked = MutableStateFlow(true)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private var lastUnlockTimestamp: Long = 0L

    fun lock() {
        _isLocked.value = true
    }

    fun unlock() {
        _isLocked.value = false
        lastUnlockTimestamp = System.currentTimeMillis()
    }

    fun isCurrentlyUnlocked(): Boolean {
        return !_isLocked.value
    }
}
