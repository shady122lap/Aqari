package com.aqari.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

object ApartmentStatus {
    const val VACANT = "VACANT"
    const val RENTED = "RENTED"
    const val MAINTENANCE = "MAINTENANCE"
    val all = listOf(VACANT, RENTED, MAINTENANCE)

    fun label(status: String): String = when (status) {
        RENTED -> "مؤجرة"
        MAINTENANCE -> "تحت الصيانة"
        else -> "فارغة"
    }
}

object UnitType {
    const val APARTMENT = "APARTMENT"
    const val SHOP = "SHOP"
    val all = listOf(APARTMENT, SHOP)

    fun label(type: String): String = if (type == SHOP) "محل" else "شقة"
    fun title(type: String, number: String): String = label(type) + " " + number
}

/** كل المبالغ بالقروش (Long) لتفادي أخطاء الأعداد العشرية. كل التواريخ epoch milliseconds. */

@Entity(tableName = "buildings")
data class Building(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val address: String = "",
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "floors",
    foreignKeys = [ForeignKey(Building::class, ["id"], ["buildingId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["buildingId", "number"], unique = true)]
)
data class Floor(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingId: Long,
    val number: Int
)

@Entity(
    tableName = "apartments",
    foreignKeys = [
        ForeignKey(Building::class, ["id"], ["buildingId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Floor::class, ["id"], ["floorId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("floorId"), Index(value = ["buildingId", "unitType", "number"], unique = true)]
)
data class Apartment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingId: Long,
    val floorId: Long,
    val number: String,
    val monthlyRent: Long = 0,
    val status: String = ApartmentStatus.VACANT,
    val notes: String = "",
    /** شقة أو محل. الجدول يخزن الوحدتين معاً. */
    val unitType: String = UnitType.APARTMENT
)

@Entity(tableName = "tenants")
data class Tenant(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fullName: String,
    val phone: String = "",
    /** الرقم القومي مشفّر (Base64 لناتج AES-GCM) ولا يُخزَّن كنص مكشوف. */
    val nationalIdEnc: String? = null,
    val idFrontFile: String? = null,
    val idBackFile: String? = null,
    val residents: Int = 1,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contracts",
    foreignKeys = [
        ForeignKey(Apartment::class, ["id"], ["apartmentId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Tenant::class, ["id"], ["tenantId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [Index("apartmentId"), Index("tenantId")]
)
data class Contract(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val apartmentId: Long,
    val tenantId: Long,
    val startDate: Long,
    val endDate: Long,
    val monthlyRent: Long,
    val deposit: Long = 0,
    val contractFile: String? = null,
    val active: Boolean = true,
    val notes: String = ""
)

@Entity(
    tableName = "payments",
    foreignKeys = [ForeignKey(Contract::class, ["id"], ["contractId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("contractId"), Index(value = ["receiptNumber"], unique = true)]
)
data class Payment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractId: Long,
    /** الشهر الذي تخصه الدفعة بصيغة yyyy-MM */
    val forMonth: String,
    val amount: Long,
    val method: String,
    val paidAt: Long,
    val receiptNumber: Long,
    val receiptImageFile: String? = null,
    val notes: String = ""
)

@Entity(
    tableName = "expenses",
    foreignKeys = [ForeignKey(Building::class, ["id"], ["buildingId"], onDelete = ForeignKey.RESTRICT)],
    indices = [Index("buildingId")]
)
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingId: Long,
    val category: String,
    val amount: Long,
    val spentAt: Long,
    val invoiceFile: String? = null,
    val notes: String = ""
)

@Entity(
    tableName = "maintenance_requests",
    foreignKeys = [
        ForeignKey(Building::class, ["id"], ["buildingId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Apartment::class, ["id"], ["apartmentId"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("buildingId"), Index("apartmentId")]
)
data class MaintenanceRequest(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val buildingId: Long,
    val apartmentId: Long? = null,
    val title: String,
    val description: String = "",
    val status: String = "OPEN",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "documents")
data class Document(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: String,
    val ownerId: Long,
    val kind: String,
    val fileName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "rent_history",
    foreignKeys = [ForeignKey(Apartment::class, ["id"], ["apartmentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("apartmentId")]
)
data class RentHistory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val apartmentId: Long,
    val oldRent: Long,
    val newRent: Long,
    val changedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val settingKey: String,
    val settingValue: String
)


/** سجل موحد لحركة الخزنة. يرتبط بسجل الدفع/المصروف الأصلي لمنع ازدواجية البيانات. */
@Entity(
    tableName = "cash_transactions",
    foreignKeys = [
        ForeignKey(Building::class, ["id"], ["buildingId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Apartment::class, ["id"], ["apartmentId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Tenant::class, ["id"], ["tenantId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Contract::class, ["id"], ["contractId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Payment::class, ["id"], ["paymentId"], onDelete = ForeignKey.RESTRICT),
        ForeignKey(Expense::class, ["id"], ["expenseId"], onDelete = ForeignKey.RESTRICT)
    ],
    indices = [
        Index("buildingId"), Index("apartmentId"), Index("tenantId"), Index("contractId"),
        Index(value = ["paymentId"], unique = true), Index(value = ["expenseId"], unique = true),
        Index(value = ["idempotencyKey"], unique = true),
        Index(value = ["receiptNumber"], unique = true)
    ]
)
data class CashTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // INCOME / EXPENSE
    val amount: Long,
    val occurredAt: Long,
    val buildingId: Long? = null,
    val apartmentId: Long? = null,
    val tenantId: Long? = null,
    val contractId: Long? = null,
    val paymentId: Long? = null,
    val expenseId: Long? = null,
    val receiptNumber: Long? = null,
    val tenantNameSnapshot: String = "",
    val propertyNameSnapshot: String = "",
    val unitLabelSnapshot: String = "",
    val forMonth: String = "",
    val receiptPdfPath: String? = null,
    val category: String = "",
    val method: String = "CASH",
    val idempotencyKey: String,
    val notes: String = ""
)

object CashTransactionType {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}
