package com.aqari.app.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.aqari.app.data.db.CashTransactionType
import com.aqari.app.ui.common.formatMoney
import com.aqari.app.ui.common.minorToInput
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.PremiumBorder
import androidx.compose.material3.CardDefaults

@Composable
fun FinanceScreen(onOpenApartment: (Long) -> Unit, vm: FinanceViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val message by vm.message.collectAsState()
    var showExpense by remember { mutableStateOf(false) }
    var showIncome by remember { mutableStateOf(false) }
    var amountByContract by remember { mutableStateOf("") }
    var selectedContract by remember { mutableStateOf<com.aqari.app.data.db.DueTenantRow?>(null) }
    var selectedTenant by remember { mutableStateOf<com.aqari.app.data.db.DueTenantRow?>(null) }
    var expenseCategory by remember { mutableStateOf("") }
    var expenseAmount by remember { mutableStateOf("") }
    var expenseNotes by remember { mutableStateOf("") }
    var incomeCategory by remember { mutableStateOf("") }
    var incomeAmount by remember { mutableStateOf("") }
    var incomeNotes by remember { mutableStateOf("") }
    var incomeBuildingId by remember { mutableStateOf<Long?>(null) }
    var buildingId by remember { mutableStateOf<Long?>(null) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الخزنة والحسابات", style = MaterialTheme.typography.headlineSmall, color = Gold)
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = NavyLight), border = PremiumBorder) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("رصيد الخزنة", style = MaterialTheme.typography.titleMedium)
                Text(formatMoney(state.balance.balance), style = MaterialTheme.typography.headlineMedium)
                Text("إجمالي القبض: ${formatMoney(state.balance.income)}")
                Text("إجمالي الصرف: ${formatMoney(state.balance.expense)}")
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showIncome = true }, modifier = Modifier.weight(1f)) { Text("إيراد آخر") }
            OutlinedButton(onClick = { showExpense = true }, modifier = Modifier.weight(1f)) { Text("تسجيل مصروف") }
        }
        Text("المتأخرات (ميعاد الاستحقاق يوم 5 من كل شهر)", style = MaterialTheme.typography.titleLarge)
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.dues, key = { it.contractId }) { due ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = NavyLight), border = PremiumBorder) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(due.tenantName, style = MaterialTheme.typography.titleMedium)
                        Text("${due.buildingName} - ${if (due.unitType == "SHOP") "محل" else "شقة"} ${due.apartmentNumber}")
                        Text("إجمالي الإيجار المستحق: ${formatMoney(due.totalRentDue)} | المدفوع: ${formatMoney(due.amountPaid)}")
                        Text("المتبقي: ${formatMoney(due.due)}", color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { selectedTenant = due }) { Text("ملف المستأجر") }
                        if (due.due > 0) OutlinedButton(onClick = { selectedContract = due; amountByContract = minorToInput(due.due) }) { Text("تسجيل دفعة") }
                    }
                }
            }
            item { Text("آخر حركات الخزنة", style = MaterialTheme.typography.titleLarge) }
            items(state.transactions, key = { "tx-${it.id}" }) { tx ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = NavyLight), border = PremiumBorder) {
                    Row(Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(if (tx.type == CashTransactionType.INCOME) "قبض - ${tx.category}" else "صرف - ${tx.category}")
                            Text("${tx.propertyNameSnapshot}${if (tx.unitLabelSnapshot.isNotBlank()) " - ${tx.unitLabelSnapshot}" else ""}", style = MaterialTheme.typography.bodySmall)
                            Text("${java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("ar", "EG")).format(java.util.Date(tx.occurredAt))} | ${tx.notes} | ${tx.receiptNumber?.let { "إيصال #$it" } ?: "بدون إيصال"}", style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                            Text(formatMoney(tx.amount), color = if (tx.type == CashTransactionType.INCOME) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            if (tx.type == CashTransactionType.INCOME) {
                                TextButton(onClick = {
                                    vm.generateReceipt(tx.id) { file ->
                                        if (file != null) {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val intent = Intent(Intent.ACTION_SEND).apply { type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                            context.startActivity(Intent.createChooser(intent, "مشاركة إيصال القبض"))
                                        }
                                    }
                                }) { Text("مشاركة PDF") }
                                TextButton(onClick = {
                                    vm.generateReceipt(tx.id) { file ->
                                        if (file != null) {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                            val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, "application/pdf"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                            runCatching { context.startActivity(intent) }
                                        }
                                    }
                                }) { Text("طباعة / فتح") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedTenant != null) {
        val tenant = selectedTenant!!
        val history = state.transactions.filter { it.tenantId == tenant.tenantId }
        AlertDialog(
            onDismissRequest = { selectedTenant = null },
            title = { Text("ملف المستأجر: ${tenant.tenantName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("الهاتف: ${tenant.phone.ifBlank { "غير مسجل" }}")
                    Text("العقار: ${tenant.buildingName}")
                    Text("الوحدة: ${tenant.apartmentNumber}")
                    Text("إجمالي الإيجار المستحق: ${formatMoney(tenant.totalRentDue)}")
                    Text("إجمالي المدفوع: ${formatMoney(tenant.amountPaid)}")
                    Text("المتأخرات: ${formatMoney(tenant.due)}", color = MaterialTheme.colorScheme.error)
                    Text("سجل العمليات", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { onOpenApartment(tenant.apartmentId); selectedTenant = null }) { Text("فتح ملف الوحدة والعقد والمستندات") }
                    if (history.isEmpty()) Text("لا توجد عمليات مسجلة")
                    history.forEach { item ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("${if (item.type == CashTransactionType.INCOME) "قبض" else "صرف"}: ${formatMoney(item.amount)}")
                                Text("${item.category} - ${item.notes}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (item.type == CashTransactionType.INCOME) TextButton(onClick = {
                                vm.generateReceipt(item.id) { file ->
                                    if (file != null) {
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"; putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(intent, "مشاركة الإيصال"))
                                    }
                                }
                            }) { Text("الإيصال") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedTenant = null }) { Text("إغلاق") } }
        )
    }

    if (selectedContract != null) AlertDialog(
        onDismissRequest = { selectedContract = null },
        title = { Text("تسجيل قبض") },
        text = { OutlinedTextField(value = amountByContract, onValueChange = { amountByContract = it }, label = { Text("المبلغ بالجنيه") }) },
        confirmButton = { Button(onClick = { selectedContract?.let { vm.receive(it, amountByContract) }; selectedContract = null }) { Text("حفظ وإصدار الإيصال") } },
        dismissButton = { TextButton(onClick = { selectedContract = null }) { Text("إلغاء") } }
    )

    if (showIncome) AlertDialog(
        onDismissRequest = { showIncome = false },
        title = { Text("تسجيل إيراد آخر") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = incomeCategory, onValueChange = { incomeCategory = it }, label = { Text("بند الإيراد") })
                OutlinedTextField(value = incomeAmount, onValueChange = { incomeAmount = it }, label = { Text("المبلغ بالجنيه") })
                OutlinedTextField(value = incomeNotes, onValueChange = { incomeNotes = it }, label = { Text("ملاحظات") })
                Text("اختر العقار:")
                state.buildings.forEach { building ->
                    OutlinedButton(onClick = { incomeBuildingId = building.id }) {
                        Text((if (incomeBuildingId == building.id) "✓ " else "") + building.name)
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = incomeBuildingId != null && incomeCategory.isNotBlank(), onClick = {
                incomeBuildingId?.let { vm.receiveOther(it, incomeCategory, incomeAmount, incomeNotes) }
                showIncome = false
            }) { Text("حفظ وإصدار إيصال") }
        },
        dismissButton = { TextButton(onClick = { showIncome = false }) { Text("إلغاء") } }
    )

    if (showExpense) AlertDialog(
        onDismissRequest = { showExpense = false },
        title = { Text("تسجيل مصروف") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = expenseCategory, onValueChange = { expenseCategory = it }, label = { Text("بند المصروف") })
                OutlinedTextField(value = expenseAmount, onValueChange = { expenseAmount = it }, label = { Text("المبلغ بالجنيه") })
                OutlinedTextField(value = expenseNotes, onValueChange = { expenseNotes = it }, label = { Text("ملاحظات") })
                Text("اختر العقار:")
                state.buildings.forEach { building ->
                    OutlinedButton(onClick = { buildingId = building.id }) {
                        Text((if (buildingId == building.id) "✓ " else "") + building.name)
                    }
                }
            }
        },
        confirmButton = { Button(enabled = buildingId != null, onClick = { buildingId?.let { vm.spend(it, expenseCategory, expenseAmount, expenseNotes) }; showExpense = false }) { Text("حفظ") } },
        dismissButton = { TextButton(onClick = { showExpense = false }) { Text("إلغاء") } }
    )
    if (message != null) AlertDialog(onDismissRequest = vm::clearMessage, title = { Text("نتيجة العملية") }, text = { Text(message.orEmpty()) }, confirmButton = { TextButton(onClick = vm::clearMessage) { Text("حسنًا") } })
}
