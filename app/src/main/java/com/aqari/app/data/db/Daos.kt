package com.aqari.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class BuildingStats(
    val id: Long,
    val name: String,
    val address: String,
    val floorCount: Int,
    val apartmentCount: Int,
    val shopCount: Int,
    val rentedCount: Int
)

@Dao
interface BuildingDao {
    @Insert suspend fun insert(building: Building): Long
    @Update suspend fun update(building: Building)
    @Query("DELETE FROM buildings WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM buildings WHERE id = :id") suspend fun get(id: Long): Building?
    @Query("SELECT * FROM buildings WHERE id = :id") fun observe(id: Long): Flow<Building?>
    @Query("SELECT COUNT(*) FROM buildings") suspend fun count(): Int

    @Query(
        """
        SELECT b.id AS id, b.name AS name, b.address AS address,
          (SELECT COUNT(*) FROM floors f WHERE f.buildingId = b.id) AS floorCount,
          (SELECT COUNT(*) FROM apartments a WHERE a.buildingId = b.id AND a.unitType = 'APARTMENT') AS apartmentCount,
          (SELECT COUNT(*) FROM apartments a WHERE a.buildingId = b.id AND a.unitType = 'SHOP') AS shopCount,
          (SELECT COUNT(*) FROM apartments a WHERE a.buildingId = b.id AND a.status = 'RENTED') AS rentedCount
        FROM buildings b ORDER BY b.id
        """
    )
    fun observeWithStats(): Flow<List<BuildingStats>>

    /** عدد السجلات المالية/التشغيلية التي تمنع حذف العمارة (عقود + مصروفات + صيانة). */
    @Query(
        """
        SELECT
          (SELECT COUNT(*) FROM contracts c JOIN apartments a ON a.id = c.apartmentId WHERE a.buildingId = :id) +
          (SELECT COUNT(*) FROM expenses WHERE buildingId = :id) +
          (SELECT COUNT(*) FROM cash_transactions WHERE buildingId = :id) +
          (SELECT COUNT(*) FROM maintenance_requests WHERE buildingId = :id)
        """
    )
    suspend fun protectedRecordCount(id: Long): Int
}

@Dao
interface FloorDao {
    @Insert suspend fun insert(floor: Floor): Long
    @Query("DELETE FROM floors WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM floors WHERE buildingId = :buildingId ORDER BY number")
    fun observeByBuilding(buildingId: Long): Flow<List<Floor>>
    @Query("SELECT id FROM floors WHERE buildingId = :buildingId AND number = 0")
    suspend fun groundFloorId(buildingId: Long): Long?
    @Query("SELECT COALESCE(MAX(number), 0) FROM floors WHERE buildingId = :buildingId")
    suspend fun maxNumber(buildingId: Long): Int
}

@Dao
interface ApartmentDao {
    @Insert suspend fun insert(apartment: Apartment): Long
    @Update suspend fun update(apartment: Apartment)
    @Query("DELETE FROM apartments WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM apartments WHERE id = :id") suspend fun get(id: Long): Apartment?
    @Query("SELECT * FROM apartments WHERE buildingId = :buildingId")
    fun observeByBuilding(buildingId: Long): Flow<List<Apartment>>
    @Query("SELECT number FROM apartments WHERE buildingId = :buildingId AND unitType = :unitType")
    suspend fun numbers(buildingId: Long, unitType: String): List<String>
    @Query("SELECT COUNT(*) FROM apartments WHERE buildingId = :buildingId AND unitType = :unitType AND number = :number AND id != :excludeId")
    suspend fun countNumber(buildingId: Long, unitType: String, number: String, excludeId: Long): Int
    @Query("SELECT * FROM apartments WHERE id = :id") fun observe(id: Long): Flow<Apartment?>
    @Query("UPDATE apartments SET status = :status WHERE id = :id") suspend fun setStatus(id: Long, status: String)
    @Query("SELECT COUNT(*) FROM contracts WHERE apartmentId = :id")
    suspend fun contractCount(id: Long): Int
    @Query("SELECT COUNT(*) FROM contracts c JOIN apartments a ON a.id = c.apartmentId WHERE a.floorId = :floorId")
    suspend fun contractCountForFloor(floorId: Long): Int
}

@Dao
interface RentHistoryDao {
    @Insert suspend fun insert(history: RentHistory)
}

@Dao
interface SettingsDao {
    @Query("SELECT settingValue FROM settings WHERE settingKey = :key")
    suspend fun get(key: String): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: Setting)
}

@Dao
interface StatsDao {
    @Query("SELECT COUNT(*) FROM buildings") fun buildingCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'APARTMENT'") fun apartmentCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'APARTMENT' AND status = 'RENTED'") fun apartmentRentedCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'APARTMENT' AND status = 'VACANT'") fun apartmentVacantCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'SHOP'") fun shopCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'SHOP' AND status = 'RENTED'") fun shopRentedCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM apartments WHERE unitType = 'SHOP' AND status = 'VACANT'") fun shopVacantCount(): Flow<Int>
    @Query("SELECT COALESCE(SUM(monthlyRent), 0) FROM apartments WHERE status = 'RENTED'")
    fun rentedRentSum(): Flow<Long>
}

data class ActiveTenantRow(val apartmentId: Long, val tenantName: String)
data class ContractAlertRow(
    val apartmentNumber: String,
    val unitType: String,
    val tenantName: String,
    val endDate: Long
)

@Dao
interface TenantDao {
    @Insert suspend fun insert(tenant: Tenant): Long
    @Update suspend fun update(tenant: Tenant)
    @Query("SELECT * FROM tenants WHERE id = :id") suspend fun get(id: Long): Tenant?
    @Query("SELECT * FROM tenants WHERE id = :id") fun observe(id: Long): Flow<Tenant?>
}

@Dao
interface ContractDao {
    @Insert suspend fun insert(contract: Contract): Long
    @Update suspend fun update(contract: Contract)

    @Query("SELECT * FROM contracts WHERE id = :id LIMIT 1") suspend fun getById(id: Long): Contract?

    @Query("SELECT * FROM contracts WHERE apartmentId = :apartmentId AND active = 1 LIMIT 1")
    suspend fun getActive(apartmentId: Long): Contract?

    @Query("SELECT * FROM contracts WHERE apartmentId = :apartmentId AND active = 1 LIMIT 1")
    fun observeActive(apartmentId: Long): Flow<Contract?>

    @Query(
        """
        SELECT c.apartmentId AS apartmentId, t.fullName AS tenantName
        FROM contracts c
        JOIN tenants t ON t.id = c.tenantId
        JOIN apartments a ON a.id = c.apartmentId
        WHERE c.active = 1 AND a.buildingId = :buildingId
        """
    )
    fun observeActiveTenants(buildingId: Long): Flow<List<ActiveTenantRow>>

    @Query(
        """
        SELECT a.number AS apartmentNumber, a.unitType AS unitType, t.fullName AS tenantName, c.endDate AS endDate
        FROM contracts c
        JOIN apartments a ON a.id = c.apartmentId
        JOIN tenants t ON t.id = c.tenantId
        WHERE c.active = 1 AND c.endDate <= :until
        ORDER BY c.endDate
        """
    )
    fun observeAlerts(until: Long): Flow<List<ContractAlertRow>>
}


data class CashBalance(val income: Long, val expense: Long) {
    val balance: Long get() = income - expense
}

data class DueTenantRow(
    val contractId: Long, val tenantId: Long, val apartmentId: Long, val tenantName: String, val phone: String,
    val buildingName: String, val apartmentNumber: String, val unitType: String,
    val totalRentDue: Long, val amountPaid: Long, val active: Boolean
) {
    val due: Long get() = (totalRentDue - amountPaid).coerceAtLeast(0L)
}

@Dao
interface CashTransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(transaction: CashTransaction): Long

    @Update suspend fun update(transaction: CashTransaction)

    @Query("SELECT * FROM cash_transactions ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<CashTransaction>>

    @Query("SELECT COALESCE(SUM(CASE WHEN type = 'INCOME' THEN amount ELSE 0 END), 0) AS income, COALESCE(SUM(CASE WHEN type = 'EXPENSE' THEN amount ELSE 0 END), 0) AS expense FROM cash_transactions")
    fun observeBalance(): Flow<CashBalance>

    @Query("SELECT COALESCE(MAX(receiptNumber), 0) + 1 FROM cash_transactions")
    suspend fun nextReceiptNumber(): Long

    @Query("SELECT * FROM cash_transactions WHERE id = :id LIMIT 1")
    suspend fun get(id: Long): CashTransaction?

    @Query("SELECT * FROM cash_transactions WHERE idempotencyKey = :key LIMIT 1")
    suspend fun getByKey(key: String): CashTransaction?

    @Query("SELECT * FROM cash_transactions WHERE paymentId = :paymentId LIMIT 1")
    suspend fun getByPaymentId(paymentId: Long): CashTransaction?

    @Query("""
        SELECT c.id AS contractId, t.id AS tenantId, a.id AS apartmentId, t.fullName AS tenantName, t.phone AS phone,
               b.name AS buildingName, a.number AS apartmentNumber, a.unitType AS unitType,
               c.active AS active,
               (((CAST(strftime('%Y', MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month) || '-01') AS INTEGER)
                 - CAST(strftime('%Y', c.startDate / 1000, 'unixepoch') AS INTEGER)) * 12)
                 + CAST(strftime('%m', MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month) || '-01') AS INTEGER)
                 - CAST(strftime('%m', c.startDate / 1000, 'unixepoch') AS INTEGER) + 1) * c.monthlyRent AS totalRentDue,
               COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.contractId = c.id
                 AND p.forMonth BETWEEN strftime('%Y-%m', c.startDate / 1000, 'unixepoch')
                 AND MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month)), 0) AS amountPaid
        FROM contracts c JOIN tenants t ON t.id = c.tenantId
        JOIN apartments a ON a.id = c.apartmentId JOIN buildings b ON b.id = a.buildingId
        WHERE strftime('%Y-%m', c.startDate / 1000, 'unixepoch') <= :month
          AND (((CAST(strftime('%Y', MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month) || '-01') AS INTEGER)
                 - CAST(strftime('%Y', c.startDate / 1000, 'unixepoch') AS INTEGER)) * 12)
                 + CAST(strftime('%m', MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month) || '-01') AS INTEGER)
                 - CAST(strftime('%m', c.startDate / 1000, 'unixepoch') AS INTEGER) + 1) * c.monthlyRent
              > COALESCE((SELECT SUM(p.amount) FROM payments p WHERE p.contractId = c.id
                 AND p.forMonth BETWEEN strftime('%Y-%m', c.startDate / 1000, 'unixepoch')
                 AND MIN(strftime('%Y-%m', c.endDate / 1000, 'unixepoch'), :month)), 0)
        ORDER BY t.fullName
    """)
    fun observeMonthlyDues(month: String): Flow<List<DueTenantRow>>
}

@Dao
interface PaymentDao {
    @Insert suspend fun insert(payment: Payment): Long
    @Query("SELECT COALESCE(MAX(receiptNumber), 0) FROM payments") suspend fun maxReceiptNumber(): Long
    @Query("SELECT * FROM payments WHERE id = :id") suspend fun get(id: Long): Payment?
    @Query("SELECT * FROM payments WHERE contractId = :contractId ORDER BY paidAt DESC")
    fun observeForContract(contractId: Long): Flow<List<Payment>>
}

@Dao
interface ExpenseDao {
    @Insert suspend fun insert(expense: Expense): Long
}
