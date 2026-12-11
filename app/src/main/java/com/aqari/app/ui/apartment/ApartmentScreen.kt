package com.aqari.app.ui.apartment

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.data.db.Apartment
import com.aqari.app.data.db.ApartmentStatus
import com.aqari.app.data.db.UnitType
import com.aqari.app.ui.common.ConfirmDialog
import com.aqari.app.ui.common.NoticeDialog
import com.aqari.app.ui.common.formatDate
import com.aqari.app.ui.common.formatMoney
import com.aqari.app.ui.common.todayUtcMillis
import com.aqari.app.ui.properties.ApartmentDialog
import com.aqari.app.ui.theme.Danger
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Muted
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.PremiumBorder
import com.aqari.app.ui.theme.NavyLight

@Composable
fun ApartmentScreen(
    onBack: () -> Unit,
    onEditLease: () -> Unit,
    vm: ApartmentViewModel = hiltViewModel()
) {
    val apartment by vm.apartment.collectAsStateWithLifecycle()
    val lease by vm.lease.collectAsStateWithLifecycle()
    val payments by vm.payments.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var viewer by remember { mutableStateOf<Pair<String, String>?>(null) }

    val apt = apartment

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Gold)
            }
            Text(
                if (apt != null) UnitType.title(apt.unitType, apt.number) else "",
                style = MaterialTheme.typography.titleLarge,
                color = Gold,
                fontWeight = FontWeight.Bold
            )
        }

        if (apt != null) {
            ApartmentInfoCard(apt, onEdit = { showEdit = true })
        }

        when (val l = lease) {
            is LeaseUi.Loading -> Unit
            is LeaseUi.None -> NoTenantCard(onAdd = onEditLease)
            is LeaseUi.Active -> TenantCard(
                lease = l,
                onEdit = onEditLease,
                onEnd = { showEnd = true },
                onView = { title, file -> viewer = title to file },
                payments = payments,
                onReceipt = { paymentId ->
                    vm.generateReceipt(paymentId) { file ->
                        if (file != null) {
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/pdf"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "مشاركة إيصال القبض")) }
                        }
                    }
                }
            )
        }
    }

    if (showEdit && apt != null) {
        ApartmentDialog(
            apt = apt,
            onSave = { number, rent, status, notes, done ->
                vm.updateApartment(number, rent, status, notes, done)
            },
            onDelete = {
                showEdit = false
                showDelete = true
            },
            onDismiss = { showEdit = false }
        )
    }

    if (showDelete && apt != null) {
        ConfirmDialog(
            title = "حذف الوحدة",
            message = "هل تريد حذف ${UnitType.title(apt.unitType, apt.number)}؟",
            confirmText = "حذف",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                vm.deleteApartment { e -> if (e == null) onBack() else notice = e }
            }
        )
    }

    if (showEnd) {
        ConfirmDialog(
            title = "إنهاء العقد",
            message = "ستعود الشقة «فارغة» ويُحفظ ملف المستأجر في الأرشيف. هل تريد المتابعة؟",
            confirmText = "إنهاء العقد",
            onDismiss = { showEnd = false },
            onConfirm = {
                showEnd = false
                vm.endLease { e -> if (e != null) notice = e }
            }
        )
    }

    viewer?.let { (title, file) ->
        DocumentViewerDialog(
            title = title,
            fileName = file,
            load = { name -> vm.loadPages(name) },
            onDismiss = { viewer = null }
        )
    }

    notice?.let { NoticeDialog(it) { notice = null } }
}

@Composable
private fun ApartmentInfoCard(apt: Apartment, onEdit: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoRow("الحالة", ApartmentStatus.label(apt.status))
            InfoRow("الإيجار", if (apt.monthlyRent > 0) formatMoney(apt.monthlyRent) else "غير محدد")
            if (apt.notes.isNotBlank()) InfoRow("ملاحظات", apt.notes)
            OutlinedButton(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text("تعديل بيانات الوحدة", color = Gold)
            }
        }
    }
}

@Composable
private fun NoTenantCard(onAdd: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("لا يوجد مستأجر حالياً.", color = Muted)
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
            ) { Text("إضافة مستأجر وعقد") }
        }
    }
}

@Composable
private fun TenantCard(
    lease: LeaseUi.Active,
    onEdit: () -> Unit,
    onEnd: () -> Unit,
    onView: (String, String) -> Unit,
    payments: List<com.aqari.app.data.db.Payment>,
    onReceipt: (Long) -> Unit
) {
    val context = LocalContext.current
    val tenant = lease.details.tenant
    val contract = lease.details.contract
    val expired = contract.endDate < todayUtcMillis()

    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("المستأجر والعقد", color = Gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            InfoRow("الاسم", tenant.fullName)
            if (tenant.phone.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { InfoRow("الهاتف", tenant.phone) }
                    IconButton(onClick = {
                        try {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + tenant.phone)))
                        } catch (e: ActivityNotFoundException) {
                            // لا يوجد تطبيق اتصال
                        }
                    }) { Icon(Icons.Filled.Call, contentDescription = "اتصال", tint = Gold) }
                }
            }
            if (lease.nationalId.isNotBlank()) InfoRow("الرقم القومي", lease.nationalId)
            InfoRow("عدد السكان", tenant.residents.toString())
            InfoRow("بداية العقد", formatDate(contract.startDate))
            InfoRow("نهاية العقد", formatDate(contract.endDate) + if (expired) "  (منتهي)" else "")
            InfoRow("الإيجار", formatMoney(contract.monthlyRent))
            InfoRow("التأمين", if (contract.deposit > 0) formatMoney(contract.deposit) else "لا يوجد")
            if (tenant.notes.isNotBlank()) InfoRow("ملاحظات", tenant.notes)

            tenant.idFrontFile?.let { file ->
                OutlinedButton(onClick = { onView("البطاقة (الوجه الأمامي)", file) }, modifier = Modifier.fillMaxWidth()) {
                    Text("عرض صورة البطاقة (أمامي)", color = Gold)
                }
            }
            tenant.idBackFile?.let { file ->
                OutlinedButton(onClick = { onView("البطاقة (الوجه الخلفي)", file) }, modifier = Modifier.fillMaxWidth()) {
                    Text("عرض صورة البطاقة (خلفي)", color = Gold)
                }
            }
            contract.contractFile?.let { file ->
                OutlinedButton(onClick = { onView("عقد الإيجار", file) }, modifier = Modifier.fillMaxWidth()) {
                    Text("عرض عقد الإيجار", color = Gold)
                }
            }

            Text("سجل المدفوعات", color = Gold, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            if (payments.isEmpty()) {
                Text("لا توجد مدفوعات مسجلة لهذا العقد", color = Muted)
            } else {
                payments.forEach { payment ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            InfoRow("${formatDate(payment.paidAt)} - ${payment.forMonth}", formatMoney(payment.amount))
                            Text("طريقة الدفع: ${payment.method} | إيصال رقم ${payment.receiptNumber}", color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { onReceipt(payment.id) }) {
                            Icon(Icons.Filled.Share, contentDescription = "مشاركة الإيصال", tint = Gold)
                        }
                    }
                }
            }

            Button(
                onClick = onEdit,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
            ) { Text("تعديل ملف المستأجر") }
            OutlinedButton(onClick = onEnd, modifier = Modifier.fillMaxWidth()) {
                Text("إنهاء العقد", color = Danger)
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.width(110.dp), color = Muted, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), fontWeight = FontWeight.Medium)
    }
}
