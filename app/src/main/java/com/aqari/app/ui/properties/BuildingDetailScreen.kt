package com.aqari.app.ui.properties

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.data.db.Apartment
import com.aqari.app.data.db.ApartmentStatus
import com.aqari.app.data.db.Floor
import com.aqari.app.data.db.UnitType
import com.aqari.app.ui.common.AqariDialog
import com.aqari.app.ui.common.ConfirmDialog
import com.aqari.app.ui.common.FormField
import com.aqari.app.ui.common.NoticeDialog
import com.aqari.app.ui.common.floorLabel
import com.aqari.app.ui.common.formatMoney
import com.aqari.app.ui.common.minorToInput
import com.aqari.app.ui.common.parseIntOrZero
import com.aqari.app.ui.common.parseMoneyToMinor
import com.aqari.app.ui.theme.Danger
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Muted
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.PremiumBorder
import com.aqari.app.ui.theme.NavyMid

@Composable
fun BuildingDetailScreen(
    onBack: () -> Unit,
    onOpenApartment: (Long) -> Unit,
    vm: BuildingDetailViewModel = hiltViewModel()
) {
    val building by vm.building.collectAsStateWithLifecycle()
    val floors by vm.floors.collectAsStateWithLifecycle()
    val tenantNames by vm.tenantNames.collectAsStateWithLifecycle()

    var showEdit by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showAddFloor by remember { mutableStateOf(false) }
    var showAddShops by remember { mutableStateOf(false) }
    var floorToDelete by remember { mutableStateOf<Floor?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    val current = building

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Gold)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        current?.name ?: "",
                        style = MaterialTheme.typography.titleLarge,
                        color = Gold,
                        fontWeight = FontWeight.Bold
                    )
                    if (current != null && current.address.isNotBlank()) {
                        Text(current.address, style = MaterialTheme.typography.bodySmall, color = Muted)
                    }
                }
                IconButton(onClick = { showEdit = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "تعديل العمارة", tint = Gold)
                }
                IconButton(onClick = { showDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف العمارة", tint = Danger)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showAddFloor = true },
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("  إضافة دور")
                }
                OutlinedButton(onClick = { showAddShops = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Storefront, contentDescription = null, tint = Gold)
                    Text("  إضافة محلات", color = Gold)
                }
            }
        }
        val list = floors
        if (list != null) {
            if (list.isEmpty()) {
                item { Text("لا توجد أدوار في هذه العمارة.", color = Muted) }
            } else {
                items(list, key = { it.floor.id }) { fw ->
                    FloorCard(
                        fw = fw,
                        onAddUnit = { type ->
                            vm.addUnit(fw.floor.id, type) { e -> if (e != null) notice = e }
                        },
                        onDeleteFloor = { floorToDelete = fw.floor },
                        onEditApartment = { onOpenApartment(it.id) },
                        tenantNames = tenantNames
                    )
                }
            }
        }
    }

    // ---- تعديل العمارة ----
    if (showEdit && current != null) {
        var name by remember { mutableStateOf(current.name) }
        var address by remember { mutableStateOf(current.address) }
        var error by remember { mutableStateOf<String?>(null) }
        AqariDialog(
            title = "تعديل العمارة",
            confirmText = "حفظ",
            error = error,
            onDismiss = { showEdit = false },
            onConfirm = {
                vm.updateBuilding(name, address) { e -> if (e == null) showEdit = false else error = e }
            }
        ) {
            FormField(name, { name = it }, "اسم العمارة")
            FormField(address, { address = it }, "العنوان")
        }
    }

    // ---- حذف العمارة ----
    if (showDelete) {
        ConfirmDialog(
            title = "حذف العمارة",
            message = "سيتم حذف العمارة وكل أدوارها وشقتها. لا يمكن التراجع.",
            confirmText = "حذف",
            onDismiss = { showDelete = false },
            onConfirm = {
                showDelete = false
                vm.deleteBuilding { e -> if (e == null) onBack() else notice = e }
            }
        )
    }

    // ---- إضافة دور ----
    if (showAddFloor) {
        var countText by remember { mutableStateOf("2") }
        var error by remember { mutableStateOf<String?>(null) }
        AqariDialog(
            title = "إضافة دور",
            confirmText = "إضافة",
            error = error,
            onDismiss = { showAddFloor = false },
            onConfirm = {
                vm.addFloor(parseIntOrZero(countText)) { e -> if (e == null) showAddFloor = false else error = e }
            }
        ) {
            FormField(countText, { countText = it }, "عدد الشقق في الدور الجديد", keyboardType = KeyboardType.Number)
        }
    }

    // ---- إضافة محلات ----
    if (showAddShops) {
        var countText by remember { mutableStateOf("1") }
        var error by remember { mutableStateOf<String?>(null) }
        AqariDialog(
            title = "إضافة محلات",
            confirmText = "إضافة",
            error = error,
            onDismiss = { showAddShops = false },
            onConfirm = {
                vm.addShops(parseIntOrZero(countText)) { e -> if (e == null) showAddShops = false else error = e }
            }
        ) {
            Text("تُضاف المحلات في الدور الأرضي.", color = Muted, style = MaterialTheme.typography.bodySmall)
            FormField(countText, { countText = it }, "عدد المحلات", keyboardType = KeyboardType.Number)
        }
    }

    // ---- حذف دور ----
    floorToDelete?.let { floor ->
        ConfirmDialog(
            title = "حذف ${floorLabel(floor.number)}",
            message = "سيتم حذف الدور وكل شققه.",
            confirmText = "حذف",
            onDismiss = { floorToDelete = null },
            onConfirm = {
                floorToDelete = null
                vm.deleteFloor(floor.id) { e -> if (e != null) notice = e }
            }
        )
    }

    notice?.let { NoticeDialog(it) { notice = null } }
}

@Composable
private fun FloorCard(
    fw: FloorWithApartments,
    onAddUnit: (String) -> Unit,
    onDeleteFloor: () -> Unit,
    onEditApartment: (Apartment) -> Unit,
    tenantNames: Map<Long, String>
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    floorLabel(fw.floor.number),
                    Modifier.weight(1f),
                    color = Gold,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = { onAddUnit(UnitType.APARTMENT) }) {
                    Icon(Icons.Filled.Add, contentDescription = "إضافة شقة", tint = Gold)
                }
                IconButton(onClick = { onAddUnit(UnitType.SHOP) }) {
                    Icon(Icons.Filled.Storefront, contentDescription = "إضافة محل", tint = Gold)
                }
                IconButton(onClick = onDeleteFloor) {
                    Icon(Icons.Filled.Delete, contentDescription = "حذف الدور", tint = Danger)
                }
            }
            if (fw.apartments.isEmpty()) {
                Text("لا توجد وحدات في هذا الدور.", color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            fw.apartments.forEach { apt -> ApartmentRow(apt, tenantNames[apt.id]) { onEditApartment(apt) } }
        }
    }
}

@Composable
private fun ApartmentRow(apt: Apartment, tenantName: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyMid)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            if (apt.unitType == UnitType.SHOP) Icons.Filled.Storefront else Icons.Filled.MeetingRoom,
            contentDescription = null,
            tint = Gold
        )
        Column(Modifier.weight(1f)) {
            Text(UnitType.title(apt.unitType, apt.number), fontWeight = FontWeight.SemiBold)
            if (tenantName != null) {
                Text(tenantName, style = MaterialTheme.typography.bodySmall, color = Gold)
            }
            Text(
                if (apt.monthlyRent > 0) formatMoney(apt.monthlyRent) else "الإيجار غير محدد",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )
        }
        StatusBadge(apt.status)
    }
}

@Composable
private fun StatusBadge(status: String) {
    val color = when (status) {
        ApartmentStatus.RENTED -> Gold
        ApartmentStatus.MAINTENANCE -> Danger
        else -> Muted
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(ApartmentStatus.label(status), color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun ApartmentDialog(
    apt: Apartment,
    onSave: (String, Long, String, String, (String?) -> Unit) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var number by remember { mutableStateOf(apt.number) }
    var rentText by remember { mutableStateOf(if (apt.monthlyRent > 0) minorToInput(apt.monthlyRent) else "") }
    var status by remember { mutableStateOf(apt.status) }
    var notes by remember { mutableStateOf(apt.notes) }
    var error by remember { mutableStateOf<String?>(null) }

    AqariDialog(
        title = "بيانات ${UnitType.label(apt.unitType)}",
        confirmText = "حفظ",
        error = error,
        onDismiss = onDismiss,
        extraAction = {
            TextButton(onClick = onDelete) { Text("حذف", color = MaterialTheme.colorScheme.error) }
        },
        onConfirm = {
            val rent = parseMoneyToMinor(rentText)
            if (rent == null) {
                error = "قيمة الإيجار غير صحيحة"
            } else {
                onSave(number, rent, status, notes) { e -> if (e == null) onDismiss() else error = e }
            }
        }
    ) {
        FormField(number, { number = it }, "رقم ${UnitType.label(apt.unitType)}")
        FormField(rentText, { rentText = it }, "الإيجار الشهري (ج.م)", keyboardType = KeyboardType.Decimal)
        Text("الحالة", color = Muted, style = MaterialTheme.typography.labelMedium)
        ApartmentStatus.all.forEach { s ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { status = s },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = status == s,
                    onClick = { status = s },
                    colors = RadioButtonDefaults.colors(selectedColor = Gold)
                )
                Text(ApartmentStatus.label(s))
            }
        }
        FormField(notes, { notes = it }, "ملاحظات", singleLine = false)
    }
}
