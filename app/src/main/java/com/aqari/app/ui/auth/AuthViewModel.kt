package com.aqari.app.ui.auth

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aqari.app.security.BiometricAuth
import com.aqari.app.security.PinStore
import com.aqari.app.security.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val store: PinStore,
    private val session: SessionManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _hasPin = MutableStateFlow(store.hasPin())
    val hasPin: StateFlow<Boolean> = _hasPin.asStateFlow()

    val unlocked: StateFlow<Boolean> = session.unlocked

    private val _biometricEnabled = MutableStateFlow(store.biometricEnabled)
    val biometricEnabled: StateFlow<Boolean> = _biometricEnabled.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _lockSeconds = MutableStateFlow(0)
    val lockSeconds: StateFlow<Int> = _lockSeconds.asStateFlow()

    private var ticker: Job? = null

    init {
        if (store.lockRemainingMs() > 0) startLockTicker()
    }

    fun clearError() {
        _error.value = null
    }

    fun createPin(pin: String) {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { store.setPin(pin) }
            val bio = BiometricAuth.isAvailable(context)
            store.biometricEnabled = bio
            _biometricEnabled.value = bio
            _hasPin.value = true
            session.unlock()
        }
    }

    fun login(pin: String) {
        verifyThen(pin) {
            _error.value = null
            session.unlock()
        }
    }

    /** يتحقق من الرقم السري (مع الحماية من التخمين) وينفذ onOk عند النجاح. */
    fun verifyThen(pin: String, onOk: () -> Unit) {
        viewModelScope.launch {
            if (verifyInternal(pin)) onOk()
        }
    }

    private suspend fun verifyInternal(pin: String): Boolean {
        if (store.lockRemainingMs() > 0) {
            startLockTicker()
            return false
        }
        val ok = withContext(Dispatchers.Default) { store.verify(pin) }
        if (ok) {
            store.resetFailures()
            _error.value = null
            return true
        }
        store.registerFailure()
        if (store.lockRemainingMs() > 0) startLockTicker() else _error.value = "الرقم السري غير صحيح"
        return false
    }

    private fun startLockTicker() {
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                val remaining = store.lockRemainingMs()
                if (remaining <= 0) {
                    _lockSeconds.value = 0
                    _error.value = null
                    break
                }
                _lockSeconds.value = ((remaining + 999) / 1000).toInt()
                delay(500)
            }
        }
    }

    fun biometricSuccess() {
        store.resetFailures()
        _error.value = null
        session.unlock()
    }

    fun setBiometric(enabled: Boolean) {
        store.biometricEnabled = enabled
        _biometricEnabled.value = enabled
    }

    fun changePin(newPin: String) {
        viewModelScope.launch {
            withContext(Dispatchers.Default) { store.setPin(newPin) }
        }
    }

    fun lockNow() = session.lock()
}
