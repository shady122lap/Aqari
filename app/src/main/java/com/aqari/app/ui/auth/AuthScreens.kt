package com.aqari.app.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.security.BiometricAuth
import com.aqari.app.security.findFragmentActivity

@Composable
fun SetupPinScreen(vm: AuthViewModel) {
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    PinScreen(
        title = if (first == null) "أنشئ رقمك السري" else "أعد إدخال الرقم السري",
        subtitle = "رقم من 6 أرقام لحماية بيانات عقاراتك ومستأجريك",
        error = error,
        enabled = true,
        onComplete = { pin ->
            val f = first
            if (f == null) {
                if (isWeakPin(pin)) {
                    error = "الرقم ضعيف، اختر رقماً أصعب في التخمين"
                } else {
                    first = pin
                    error = null
                }
            } else if (f == pin) {
                vm.createPin(pin)
            } else {
                first = null
                error = "الرقمان غير متطابقين، ابدأ من جديد"
            }
        }
    )
}

@Composable
fun LoginScreen(vm: AuthViewModel) {
    val context = LocalContext.current
    val activity = remember { context.findFragmentActivity() }
    val bioEnabled by vm.biometricEnabled.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val lockSeconds by vm.lockSeconds.collectAsStateWithLifecycle()
    val canBio = bioEnabled && remember { BiometricAuth.isAvailable(context) }

    fun promptBiometric() {
        activity?.let { BiometricAuth.prompt(it, onSuccess = { vm.biometricSuccess() }) }
    }

    LaunchedEffect(canBio) {
        if (canBio) promptBiometric()
    }

    PinScreen(
        title = "أهلاً بك",
        subtitle = "أدخل الرقم السري للدخول",
        error = if (lockSeconds > 0) "تم إيقاف المحاولات مؤقتاً. حاول بعد $lockSeconds ثانية" else error,
        enabled = lockSeconds == 0,
        onComplete = { vm.login(it) },
        showBiometric = canBio,
        onBiometric = { promptBiometric() }
    )
}

@Composable
fun ChangePinScreen(vm: AuthViewModel, onDone: () -> Unit) {
    var stage by remember { mutableIntStateOf(0) }
    var newPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }
    val vmError by vm.error.collectAsStateWithLifecycle()
    val lockSeconds by vm.lockSeconds.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.clearError() }

    PinScreen(
        title = when (stage) {
            0 -> "أدخل الرقم السري الحالي"
            1 -> "أدخل الرقم السري الجديد"
            else -> "أعد إدخال الرقم الجديد"
        },
        subtitle = "تغيير الرقم السري",
        error = if (lockSeconds > 0) "تم إيقاف المحاولات مؤقتاً. حاول بعد $lockSeconds ثانية" else (localError ?: vmError),
        enabled = lockSeconds == 0,
        onComplete = { pin ->
            when (stage) {
                0 -> vm.verifyThen(pin) {
                    stage = 1
                    localError = null
                }
                1 -> {
                    if (isWeakPin(pin)) {
                        localError = "الرقم ضعيف، اختر رقماً أصعب في التخمين"
                    } else {
                        newPin = pin
                        stage = 2
                        localError = null
                    }
                }
                else -> {
                    if (pin == newPin) {
                        vm.changePin(pin)
                        onDone()
                    } else {
                        stage = 1
                        localError = "الرقمان غير متطابقين، أعد المحاولة"
                    }
                }
            }
        },
        onCancel = onDone
    )
}
