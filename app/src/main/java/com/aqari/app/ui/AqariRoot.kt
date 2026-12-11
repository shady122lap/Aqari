package com.aqari.app.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.ui.auth.AuthViewModel
import com.aqari.app.ui.auth.LoginScreen
import com.aqari.app.ui.auth.SetupPinScreen
import com.aqari.app.ui.navigation.MainScaffold

@Composable
fun AqariRoot() {
    val vm: AuthViewModel = hiltViewModel()
    val hasPin by vm.hasPin.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val permissionPrefs = remember { context.getSharedPreferences("aqari_rent_reminders", android.content.Context.MODE_PRIVATE) }

    LaunchedEffect(unlocked) {
        if (unlocked && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !permissionPrefs.getBoolean("notification_permission_requested", false)
        ) {
            permissionPrefs.edit().putBoolean("notification_permission_requested", true).apply()
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when {
            !hasPin -> SetupPinScreen(vm)
            !unlocked -> LoginScreen(vm)
            else -> MainScaffold(vm)
        }
    }
}
