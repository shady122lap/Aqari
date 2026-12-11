package com.aqari.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * عند تعديل أي جدول مستقبلاً: ارفع version وأضف Migration صريحاً (لا نستخدم fallbackToDestructiveMigration
 * حتى لا تضيع بيانات المستخدم). مخططات الجداول تُحفظ في app/schemas.
 */
@Database(
    entities = [
        Building::class, Floor::class, Apartment::class, Tenant::class, Contract::class,
        Payment::class, Expense::class, MaintenanceRequest::class, Document::class,
        RentHistory::class, Setting::class, CashTransaction::class
    ],
    version = 4,
    exportSchema = true
)
abstract class AqariDatabase : RoomDatabase() {
    abstract fun buildingDao(): BuildingDao
    abstract fun floorDao(): FloorDao
    abstract fun apartmentDao(): ApartmentDao
    abstract fun rentHistoryDao(): RentHistoryDao
    abstract fun settingsDao(): SettingsDao
    abstract fun statsDao(): StatsDao
    abstract fun tenantDao(): TenantDao
    abstract fun contractDao(): ContractDao
    abstract fun paymentDao(): PaymentDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun cashTransactionDao(): CashTransactionDao
}

/** v2: إضافة المحلات (نوع الوحدة) وتعديل فهرس تفرّد رقم الوحدة ليشمل النوع. لا تُحذف أي بيانات. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE apartments ADD COLUMN unitType TEXT NOT NULL DEFAULT 'APARTMENT'")
        db.execSQL("DROP INDEX IF EXISTS index_apartments_buildingId_number")
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_apartments_buildingId_unitType_number " +
                "ON apartments (buildingId, unitType, number)"
        )
    }
}


/** v3: دفتر خزنة موحد، مع ترحيل القيود القديمة من payments وexpenses دون تعديلها أو حذفها. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE IF NOT EXISTS cash_transactions (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                type TEXT NOT NULL, amount INTEGER NOT NULL, occurredAt INTEGER NOT NULL,
                buildingId INTEGER, apartmentId INTEGER, tenantId INTEGER, contractId INTEGER,
                paymentId INTEGER, expenseId INTEGER, receiptNumber INTEGER,
                tenantNameSnapshot TEXT NOT NULL, propertyNameSnapshot TEXT NOT NULL,
                unitLabelSnapshot TEXT NOT NULL, forMonth TEXT NOT NULL, receiptPdfPath TEXT,
                category TEXT NOT NULL, method TEXT NOT NULL, idempotencyKey TEXT NOT NULL, notes TEXT NOT NULL,
                FOREIGN KEY(buildingId) REFERENCES buildings(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(apartmentId) REFERENCES apartments(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(tenantId) REFERENCES tenants(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(contractId) REFERENCES contracts(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(paymentId) REFERENCES payments(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
                FOREIGN KEY(expenseId) REFERENCES expenses(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
        """.trimIndent())
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cash_transactions_idempotencyKey ON cash_transactions(idempotencyKey)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cash_transactions_receiptNumber ON cash_transactions(receiptNumber)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_buildingId ON cash_transactions(buildingId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_apartmentId ON cash_transactions(apartmentId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_tenantId ON cash_transactions(tenantId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_cash_transactions_contractId ON cash_transactions(contractId)")
        db.execSQL("""
            INSERT INTO cash_transactions(type, amount, occurredAt, buildingId, apartmentId, tenantId,
                contractId, paymentId, expenseId, receiptNumber, tenantNameSnapshot, propertyNameSnapshot,
                unitLabelSnapshot, forMonth, receiptPdfPath, category, method, idempotencyKey, notes)
            SELECT 'INCOME', p.amount, p.paidAt, a.buildingId, a.id, c.tenantId, c.id, p.id, NULL,
                p.receiptNumber, t.fullName, b.name, (CASE WHEN a.unitType = 'SHOP' THEN 'محل ' ELSE 'شقة ' END) || a.number,
                p.forMonth, NULL, 'إيجار', p.method, 'legacy-payment:' || p.id, p.notes
            FROM payments p JOIN contracts c ON c.id = p.contractId
            JOIN apartments a ON a.id = c.apartmentId
            JOIN tenants t ON t.id = c.tenantId JOIN buildings b ON b.id = a.buildingId
        """.trimIndent())
        db.execSQL("""
            INSERT INTO cash_transactions(type, amount, occurredAt, buildingId, apartmentId, tenantId,
                contractId, paymentId, expenseId, receiptNumber, tenantNameSnapshot, propertyNameSnapshot,
                unitLabelSnapshot, forMonth, receiptPdfPath, category, method, idempotencyKey, notes)
            SELECT 'EXPENSE', e.amount, e.spentAt, e.buildingId, NULL, NULL, NULL, NULL, e.id, NULL,
                '', b.name, '', '', NULL, e.category, 'CASH', 'legacy-expense:' || e.id, e.notes
            FROM expenses e JOIN buildings b ON b.id = e.buildingId
        """.trimIndent())
    }
}


/** v4: ضمان أن كل دفعة/مصروف أصلي يقابله قيد خزنة واحد فقط. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cash_transactions_paymentId ON cash_transactions(paymentId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cash_transactions_expenseId ON cash_transactions(expenseId)")
    }
}
