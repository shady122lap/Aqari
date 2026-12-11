package com.aqari.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.security.BiometricAuth
import com.aqari.app.security.findFragmentActivity
import com.aqari.app.ui.auth.AuthViewModel
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.PremiumBorder

@Composable
fun SettingsScreen(vm: AuthViewModel, onChangePin: () -> Unit) {
    val context = LocalContext.current
    val activity = remember { context.findFragmentActivity() }
    val bioEnabled by vm.biometricEnabled.collectAsStateWithLifecycle()
    val bioAvailable = remember { BiometricAuth.isAvailable(context) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("الإعدادات", style = MaterialTheme.typography.headlineMedium, color = Gold, fontWeight = FontWeight.Bold)

        SettingRow(
            icon = Icons.Filled.Lock,
            title = "تغيير الرقم السري",
            subtitle = "يتطلب إدخال الرقم الحالي أولاً",
            onClick = onChangePin
        ) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Gold)
        }

        SettingRow(
            icon = Icons.Filled.Fingerprint,
            title = "الدخول بالبصمة",
            subtitle = if (bioAvailable) "فتح التطبيق ببصمة الإصبع" else "غير متاحة: سجّل بصمة في إعدادات الهاتف أولاً",
            onClick = null
        ) {
            Switch(
                checked = bioEnabled && bioAvailable,
                enabled = bioAvailable,
                colors = SwitchDefaults.colors(checkedThumbColor = Navy, checkedTrackColor = Gold),
                onCheckedChange = { on ->
                    if (on) {
                        activity?.let { BiometricAuth.prompt(it, onSuccess = { vm.setBiometric(true) }) }
                    } else {
                        vm.setBiometric(false)
                    }
                }
            )
        }

        SettingRow(
            icon = Icons.AutoMirrored.Filled.Logout,
            title = "قفل التطبيق الآن",
            subtitle = "يُقفل تلقائياً بعد 3 دقائق خمول أو 30 ثانية خارج التطبيق",
            onClick = { vm.lockNow() }
        ) {}

        Text(
            "عقاري • الإصدار 0.1.0",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    trailing: @Composable () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Gold)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            trailing()
        }
    }
}
