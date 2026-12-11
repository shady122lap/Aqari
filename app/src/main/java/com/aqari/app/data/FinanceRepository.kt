package com.aqari.app.data

import androidx.room.withTransaction
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import com.aqari.app.data.db.ApartmentDao
import com.aqari.app.data.db.BuildingDao
import com.aqari.app.data.db.CashBalance
import com.aqari.app.data.db.CashTransaction
import com.aqari.app.data.db.CashTransactionDao
import com.aqari.app.data.db.CashTransactionType
import com.aqari.app.data.db.ContractDao
import com.aqari.app.data.db.Expense
import com.aqari.app.data.db.ExpenseDao
import com.aqari.app.data.db.Payment
import com.aqari.app.data.db.PaymentDao
import com.aqari.app.data.db.TenantDao
import com.aqari.app.data.db.AqariDatabase
import com.aqari.app.data.db.DueTenantRow
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FinanceRepository @Inject constructor(
    private val db: AqariDatabase,
    private val cash: CashTransactionDao,
    private val payments: PaymentDao,
    private val expenses: ExpenseDao,
    private val contracts: ContractDao,
    private val apartments: ApartmentDao,
    private val buildings: BuildingDao,
    private val tenants: TenantDao,
    @ApplicationContext private val context: Context
) {
    fun observeBalance(): Flow<CashBalance> = cash.observeBalance()
    fun observeTransactions(): Flow<List<CashTransaction>> = cash.observeAll()
    fun observeDues(month: String): Flow<List<DueTenantRow>> =
        cash.observeMonthlyDues(month)
    fun observeBuildings() = buildings.observeWithStats()

    suspend fun receiveRent(
        contractId: Long, month: String, amount: Long, method: String, paidAt: Long,
        notes: String, idempotencyKey: String = UUID.randomUUID().toString()
    ): String? {
        if (amount <= 0) return "مبلغ القبض يجب أن يكون أكبر من صفر"
        if (!Regex("\\d{4}-\\d{2}").matches(month)) return "شهر الإيجار غير صحيح"
        val result = try {
            db.withTransaction {
                cash.getByKey(idempotencyKey)?.let { return@withTransaction null }
                val contract = contracts.getById(contractId)
                    ?: return@withTransaction "العقد غير موجود"
                val apartment = apartments.get(contract.apartmentId)
                    ?: return@withTransaction "الوحدة غير موجودة"
                val tenant = tenants.get(contract.tenantId) ?: return@withTransaction "بيانات المستأجر غير موجودة"
                val building = buildings.get(apartment.buildingId) ?: return@withTransaction "العقار غير موجود"
                val paymentId = payments.insert(
                    Payment(
                        contractId = contractId, forMonth = month, amount = amount,
                        method = method, paidAt = paidAt,
                        receiptNumber = cash.nextReceiptNumber(), notes = notes
                    )
                )
                val payment = payments.get(paymentId) ?: return@withTransaction "تعذر حفظ الدفعة"
                val inserted = cash.insertIgnore(
                    CashTransaction(
                        type = CashTransactionType.INCOME, amount = amount, occurredAt = paidAt,
                        buildingId = apartment.buildingId, apartmentId = apartment.id,
                        tenantId = contract.tenantId, contractId = contract.id, paymentId = paymentId,
                        receiptNumber = payment.receiptNumber, tenantNameSnapshot = tenant.fullName,
                        propertyNameSnapshot = building.name,
                        unitLabelSnapshot = (if (apartment.unitType == "SHOP") "محل " else "شقة ") + apartment.number,
                        forMonth = month, category = "إيجار", method = method,
                        idempotencyKey = idempotencyKey, notes = notes
                    )
                )
                if (inserted == -1L) throw IllegalStateException("تم تسجيل هذه العملية من قبل") else null
            }
        } catch (e: Exception) {
            "تعذر تسجيل القبض: ${e.message ?: "خطأ غير معروف"}"
        }
        if (result == null) {
            val transaction = cash.getByKey(idempotencyKey)
            val receiptFile = transaction?.let { generateReceipt(it.id) }
            if (receiptFile == null) {
                return "تم تسجيل القبض، لكن تعذر إنشاء ملف الإيصال PDF. يمكنك إعادة المحاولة من سجل العمليات."
            }
        }
        return result
    }

    /** إيراد عام غير مرتبط بعقد إيجار (مثل رسوم خدمات أو إيراد آخر)، مع إيصال قبض مستقل. */
    suspend fun addOtherIncome(
        buildingId: Long, category: String, amount: Long, receivedAt: Long,
        notes: String, idempotencyKey: String = UUID.randomUUID().toString()
    ): String? {
        if (amount <= 0) return "مبلغ الإيراد يجب أن يكون أكبر من صفر"
        if (category.isBlank()) return "اكتب بند الإيراد"
        val result = try {
            db.withTransaction {
                cash.getByKey(idempotencyKey)?.let { return@withTransaction null }
                val building = buildings.get(buildingId)
                    ?: return@withTransaction "العقار غير موجود"
                val receiptNumber = cash.nextReceiptNumber()
                val inserted = cash.insertIgnore(
                    CashTransaction(
                        type = CashTransactionType.INCOME, amount = amount, occurredAt = receivedAt,
                        buildingId = buildingId, receiptNumber = receiptNumber,
                        propertyNameSnapshot = building.name, category = category.trim(),
                        method = "CASH", idempotencyKey = idempotencyKey, notes = notes
                    )
                )
                if (inserted == -1L) throw IllegalStateException("تم تسجيل هذه العملية من قبل")
                null
            }
        } catch (e: Exception) {
            "تعذر تسجيل الإيراد: ${e.message ?: "خطأ غير معروف"}"
        }
        if (result == null) {
            val tx = cash.getByKey(idempotencyKey)
            if (tx != null && generateReceipt(tx.id) == null) {
                return "تم تسجيل الإيراد، لكن تعذر إنشاء الإيصال PDF. يمكنك إعادة المحاولة من سجل العمليات."
            }
        }
        return result
    }

    suspend fun addExpense(
        buildingId: Long, category: String, amount: Long, spentAt: Long,
        notes: String, idempotencyKey: String = UUID.randomUUID().toString()
    ): String? {
        if (amount <= 0) return "مبلغ الصرف يجب أن يكون أكبر من صفر"
        if (category.isBlank()) return "اكتب بند المصروف"
        return try {
            db.withTransaction {
                cash.getByKey(idempotencyKey)?.let { return@withTransaction null }
                if (buildings.get(buildingId) == null) return@withTransaction "العقار غير موجود"
                val expenseId = expenses.insert(
                    Expense(buildingId = buildingId, category = category.trim(), amount = amount,
                        spentAt = spentAt, notes = notes)
                )
                val inserted = cash.insertIgnore(
                    CashTransaction(
                        type = CashTransactionType.EXPENSE, amount = amount, occurredAt = spentAt,
                        buildingId = buildingId, expenseId = expenseId,
                        propertyNameSnapshot = buildings.get(buildingId)?.name.orEmpty(),
                        category = category.trim(), method = "CASH", idempotencyKey = idempotencyKey, notes = notes
                    )
                )
                if (inserted == -1L) throw IllegalStateException("تم تسجيل هذه العملية من قبل") else null
            }
        } catch (e: Exception) {
            "تعذر تسجيل المصروف: ${e.message ?: "خطأ غير معروف"}"
        }
    }

    suspend fun generateReceiptForPayment(paymentId: Long): File? {
        val transaction = cash.getByPaymentId(paymentId) ?: return null
        return generateReceipt(transaction.id)
    }

    /** ينشئ الإيصال من لقطة البيانات المحفوظة وقت القبض، لا من بيانات المستأجر القابلة للتغيير. */
    suspend fun generateReceipt(transactionId: Long): File? {
        var output: File? = null
        return try {
            val tx = cash.get(transactionId) ?: return null
            if (tx.type != CashTransactionType.INCOME || tx.receiptNumber == null) return null
            tx.receiptPdfPath?.let { path -> File(path).takeIf { it.exists() }?.let { return it } }
            val directory = File(context.filesDir, "receipts").apply { mkdirs() }
            output = File(directory, "receipt-${tx.receiptNumber}.pdf")
            val pdf = PdfDocument()
            try {
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 25f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }
                page.canvas.drawText("AQARI - إيصال قبض", 340f, 65f, titlePaint)
                val dateText = java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale("ar", "EG"))
                    .format(java.util.Date(tx.occurredAt))
                val content = buildString {
                    append("رقم الإيصال: ${tx.receiptNumber}\nالتاريخ: $dateText\n\n")
                    if (tx.tenantNameSnapshot.isNotBlank()) append("استلمنا من السيد/ة: ${tx.tenantNameSnapshot}\n")
                    else append("بند الإيراد: ${tx.category}\n")
                    if (tx.propertyNameSnapshot.isNotBlank()) append("العقار: ${tx.propertyNameSnapshot}\n")
                    if (tx.unitLabelSnapshot.isNotBlank()) append("الوحدة: ${tx.unitLabelSnapshot}\n")
                    if (tx.forMonth.isNotBlank()) append("عن شهر: ${tx.forMonth}\n")
                    append("المبلغ: ${java.math.BigDecimal.valueOf(tx.amount, 2).toPlainString()} جنيه مصري\n")
                    append("طريقة الدفع: ${tx.method}\nالبيان: ${tx.notes}\n\n")
                    append("هذا الإيصال صادر آليًا من تطبيق عقاري.")
                }
                val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = 19f
                    color = android.graphics.Color.BLACK
                }
                val layout = StaticLayout.Builder.obtain(content, 0, content.length, textPaint, 515)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(android.text.TextDirectionHeuristics.FIRSTSTRONG_RTL)
                    .setIncludePad(true)
                    .build()
                page.canvas.save()
                page.canvas.translate(40f, 115f)
                layout.draw(page.canvas)
                page.canvas.restore()
                pdf.finishPage(page)
                FileOutputStream(output!!).use { pdf.writeTo(it) }
            } finally {
                pdf.close()
            }
            cash.update(tx.copy(receiptPdfPath = output!!.absolutePath))
            output
        } catch (e: Exception) {
            output?.delete()
            null
        }
    }

}
