package com.aqari.app.ui.apartment

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.ui.common.DAY_MS
import com.aqari.app.ui.common.DateField
import com.aqari.app.ui.common.FormField
import com.aqari.app.ui.common.todayUtcMillis
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Muted
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.PremiumBorder
import java.io.File
import java.util.UUID

@Composable
fun LeaseFormScreen(onDone: () -> Unit, vm: LeaseFormViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val s = state) {
        is LeaseFormState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Gold)
        }
        is LeaseFormState.Ready -> LeaseForm(s.initial, vm, onDone)
    }
}

private fun clearCameraTemp(context: Context) {
    File(context.cacheDir, "camera").deleteRecursively()
}

@Composable
private fun LeaseForm(initial: LeaseInitial?, vm: LeaseFormViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    val isEdit = initial != null

    var fullName by rememberSaveable { mutableStateOf(initial?.fullName ?: "") }
    var phone by rememberSaveable { mutableStateOf(initial?.phone ?: "") }
    var nationalId by rememberSaveable { mutableStateOf(initial?.nationalId ?: "") }
    var residents by rememberSaveable { mutableStateOf(initial?.residents ?: "1") }
    var startDate by rememberSaveable { mutableStateOf(initial?.startDate ?: todayUtcMillis()) }
    var endDate by rememberSaveable { mutableStateOf(initial?.endDate ?: (todayUtcMillis() + 365L * DAY_MS)) }
    var rent by rememberSaveable { mutableStateOf(initial?.rentText ?: "") }
    var deposit by rememberSaveable { mutableStateOf(initial?.depositText ?: "") }
    var notes by rememberSaveable { mutableStateOf(initial?.notes ?: "") }
    var idFront by rememberSaveable { mutableStateOf<Uri?>(null) }
    var idBack by rememberSaveable { mutableStateOf<Uri?>(null) }
    var contractFile by rememberSaveable { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Gold)
            }
            Text(
                if (isEdit) "تعديل ملف المستأجر" else "إضافة مستأجر وعقد",
                style = MaterialTheme.typography.titleLarge,
                color = Gold,
                fontWeight = FontWeight.Bold
            )
        }

        FormField(fullName, { fullName = it }, "اسم المستأجر")
        FormField(phone, { phone = it }, "رقم الهاتف", keyboardType = KeyboardType.Phone)
        FormField(nationalId, { nationalId = it }, "الرقم القومي (14 رقماً)", keyboardType = KeyboardType.Number)
        FormField(residents, { residents = it }, "عدد السكان", keyboardType = KeyboardType.Number)
        DateField("تاريخ بداية الإيجار", startDate) { startDate = it }
        DateField("تاريخ نهاية العقد", endDate) { endDate = it }
        FormField(rent, { rent = it }, "قيمة الإيجار الشهري (ج.م)", keyboardType = KeyboardType.Decimal)
        FormField(deposit, { deposit = it }, "مبلغ التأمين (ج.م)", keyboardType = KeyboardType.Decimal)

        DocumentSlot("صورة البطاقة - الوجه الأمامي", idFront, initial?.hasFront == true, allowPdf = false) { idFront = it }
        DocumentSlot("صورة البطاقة - الوجه الخلفي", idBack, initial?.hasBack == true, allowPdf = false) { idBack = it }
        DocumentSlot("عقد الإيجار (صورة أو PDF)", contractFile, initial?.hasContract == true, allowPdf = true) { contractFile = it }

        FormField(notes, { notes = it }, "ملاحظات إضافية", singleLine = false)

        if (error != null) {
            Text(error ?: "", color = MaterialTheme.colorScheme.error)
        }

        Button(
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy),
            onClick = {
                busy = true
                error = null
                vm.save(
                    isEdit,
                    LeaseFormData(
                        fullName = fullName,
                        phone = phone,
                        nationalId = nationalId,
                        residents = residents,
                        startDate = startDate,
                        endDate = endDate,
                        rentText = rent,
                        depositText = deposit,
                        notes = notes,
                        idFront = idFront,
                        idBack = idBack,
                        contractFile = contractFile
                    )
                ) { e ->
                    busy = false
                    if (e == null) {
                        clearCameraTemp(context)
                        onDone()
                    } else {
                        error = e
                    }
                }
            }
        ) { Text(if (busy) "جارٍ الحفظ..." else "حفظ") }
    }
}

@Composable
private fun DocumentSlot(
    label: String,
    uri: Uri?,
    hasSaved: Boolean,
    allowPdf: Boolean,
    onUri: (Uri?) -> Unit
) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            try {
                context.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
                // بعض المزودات لا تدعم الإذن الدائم
            }
            onUri(picked)
        }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) onUri(cameraUri)
    }

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, fontWeight = FontWeight.SemiBold)
            Text(
                when {
                    uri != null -> "تم اختيار ملف جديد ✓"
                    hasSaved -> "محفوظ مسبقاً (اختر ملفاً لاستبداله)"
                    else -> "لم يُرفق"
                },
                color = if (uri != null) Gold else Muted,
                style = MaterialTheme.typography.bodySmall
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    pick.launch(
                        if (allowPdf) arrayOf("image/*", "application/pdf") else arrayOf("image/*")
                    )
                }) { Text("اختيار ملف", color = Gold) }
                OutlinedButton(onClick = {
                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                    val file = File(dir, UUID.randomUUID().toString() + ".jpg")
                    val u = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
                    cameraUri = u
                    camera.launch(u)
                }) { Text("تصوير", color = Gold) }
            }
        }
    }
}
