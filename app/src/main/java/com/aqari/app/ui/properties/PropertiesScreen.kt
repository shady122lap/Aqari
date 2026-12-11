package com.aqari.app.ui.properties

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aqari.app.data.db.BuildingStats
import com.aqari.app.ui.common.AqariDialog
import com.aqari.app.ui.common.FormField
import com.aqari.app.ui.common.formatCount
import com.aqari.app.ui.common.parseIntOrZero
import com.aqari.app.ui.theme.Gold
import com.aqari.app.ui.theme.Navy
import com.aqari.app.ui.theme.NavyLight
import com.aqari.app.ui.theme.PremiumBorder

@Composable
fun PropertiesScreen(onOpenBuilding: (Long) -> Unit, vm: PropertiesViewModel = hiltViewModel()) {
    val buildings by vm.buildings.collectAsStateWithLifecycle()
    var showAdd by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("العقارات", style = MaterialTheme.typography.headlineMedium, color = Gold, fontWeight = FontWeight.Bold)
            }
            val list = buildings
            if (list != null) {
                if (list.isEmpty()) {
                    item {
                        Card(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
                        ) {
                            Text(
                                "لا توجد عمارات بعد. اضغط «إضافة عمارة» للبدء.",
                                Modifier.padding(16.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(list, key = { it.id }) { stats ->
                        BuildingCard(stats) { onOpenBuilding(stats.id) }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { showAdd = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("إضافة عمارة") },
            containerColor = Gold,
            contentColor = Navy,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        )
    }

    if (showAdd) {
        AddBuildingDialog(
            onDismiss = { showAdd = false },
            onSubmit = { name, address, floors, perFloor, shops, done ->
                vm.addBuilding(name, address, floors, perFloor, shops, done)
            }
        )
    }
}

@Composable
private fun BuildingCard(stats: BuildingStats, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = NavyLight),
        border = PremiumBorder
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(Icons.Filled.Apartment, contentDescription = null, tint = Gold)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stats.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                if (stats.address.isNotBlank()) {
                    Text(stats.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    "${formatCount(stats.floorCount)} أدوار • ${formatCount(stats.apartmentCount)} شقق • " +
                        (if (stats.shopCount > 0) "${formatCount(stats.shopCount)} محلات • " else "") +
                        "${formatCount(stats.rentedCount)} مؤجرة",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AddBuildingDialog(
    onDismiss: () -> Unit,
    onSubmit: (String, String, Int, Int, Int, (String?) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var floorsText by remember { mutableStateOf("5") }
    var perFloorText by remember { mutableStateOf("2") }
    var shopsText by remember { mutableStateOf("0") }
    var error by remember { mutableStateOf<String?>(null) }

    AqariDialog(
        title = "إضافة عمارة",
        confirmText = "إضافة",
        error = error,
        onDismiss = onDismiss,
        onConfirm = {
            onSubmit(
                name, address, parseIntOrZero(floorsText), parseIntOrZero(perFloorText), parseIntOrZero(shopsText)
            ) { e ->
                if (e == null) onDismiss() else error = e
            }
        }
    ) {
        FormField(name, { name = it }, "اسم العمارة")
        FormField(address, { address = it }, "العنوان (اختياري)")
        FormField(floorsText, { floorsText = it }, "عدد الأدوار", keyboardType = KeyboardType.Number)
        FormField(perFloorText, { perFloorText = it }, "عدد الشقق في كل دور", keyboardType = KeyboardType.Number)
        FormField(shopsText, { shopsText = it }, "عدد المحلات (في الدور الأرضي)", keyboardType = KeyboardType.Number)
    }
}
