package com.aqari.app.security

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** حالة الجلسة: القفل التلقائي عند الخمول أو بعد مغادرة التطبيق. */
@Singleton
class SessionManager @Inject constructor() {

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private var lastInteraction = SystemClock.elapsedRealtime()
    private var backgroundedAt = 0L

    fun unlock() {
        lastInteraction = SystemClock.elapsedRealtime()
        _unlocked.value = true
    }

    fun lock() {
        _unlocked.value = false
    }

    fun touch() {
        lastInteraction = SystemClock.elapsedRealtime()
    }

    fun checkIdle() {
        if (_unlocked.value && SystemClock.elapsedRealtime() - lastInteraction > IDLE_LOCK_MS) lock()
    }

    fun onBackgrounded() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun onForegrounded() {
        val now = SystemClock.elapsedRealtime()
        if (backgroundedAt != 0L && _unlocked.value && now - backgroundedAt > BACKGROUND_LOCK_MS) lock()
        backgroundedAt = 0L
        lastInteraction = now
    }

    private companion object {
        const val IDLE_LOCK_MS = 3 * 60_000L
        const val BACKGROUND_LOCK_MS = 30_000L
    }
}
