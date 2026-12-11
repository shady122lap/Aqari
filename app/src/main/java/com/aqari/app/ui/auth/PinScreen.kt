package com.aqari.app.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.GoldLight
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.NavyMid

const val PIN_LENGTH = 6
private val KEY_SIZE = 72.dp

fun isWeakPin(pin: String): Boolean =
    pin.toSet().size == 1 || pin == "123456" || pin == "654321"

@Composable
fun PinScreen(
    title: String,
    subtitle: String,
    error: String?,
    enabled: Boolean,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
    showBiometric: Boolean = false,
    onBiometric: () -> Unit = {},
    onCancel: (() -> Unit)? = null
) {
    var pin by remember { mutableStateOf("") }

    LaunchedEffect(pin) {
        if (pin.length == PIN_LENGTH) {
            onComplete(pin)
            pin = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyMid, Navy)))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically)
    ) {
        Box(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Gold, GoldLight))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Apartment, contentDescription = null, tint = Navy, modifier = Modifier.size(46.dp))
        }
        Text("عقاري", color = Gold, fontSize = 44.sp, fontWeight = FontWeight.Bold)
        Text("AQARI", color = GoldLight, fontSize = 13.sp, letterSpacing = 6.sp)

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(PIN_LENGTH) { i ->
                Box(
                    Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(if (i < pin.length) Gold else Color.Transparent)
                        .border(1.5.dp, Gold, CircleShape)
                )
            }
        }

        Text(
            text = error ?: " ",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        // لوحة الأرقام تبقى بترتيب 1-2-3 من اليسار حتى في الواجهة العربية
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { d ->
                            KeyButton(enabled = enabled, onClick = { if (pin.length < PIN_LENGTH) pin += d }) {
                                Text(d, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    if (showBiometric) {
                        KeyButton(enabled = true, onClick = onBiometric) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = "الدخول بالبصمة", tint = Gold)
                        }
                    } else {
                        Spacer(Modifier.size(KEY_SIZE))
                    }
                    KeyButton(enabled = enabled, onClick = { if (pin.length < PIN_LENGTH) pin += "0" }) {
                        Text("0", fontSize = 26.sp, fontWeight = FontWeight.Medium)
                    }
                    KeyButton(enabled = true, onClick = { pin = pin.dropLast(1) }) {
                        Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "حذف")
                    }
                }
            }
        }

        if (onCancel != null) {
            TextButton(onClick = onCancel) { Text("إلغاء", color = GoldLight) }
        }
    }
}

@Composable
private fun KeyButton(enabled: Boolean, onClick: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier
            .size(KEY_SIZE)
            .clip(CircleShape)
            .background(NavyLight)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
        content = content
    )
}
