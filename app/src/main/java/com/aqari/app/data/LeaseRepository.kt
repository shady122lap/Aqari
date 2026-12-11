package com.aqari.app.data

import android.net.Uri
import androidx.room.withTransaction
import com.aqari.app.data.db.ApartmentDao
import com.aqari.app.data.db.ApartmentStatus
import com.aqari.app.data.db.AqariDatabase
import com.aqari.app.data.db.Contract
import com.aqari.app.data.db.ContractDao
import com.aqari.app.data.db.RentHistory
import com.aqari.app.data.db.RentHistoryDao
import com.aqari.app.data.db.Tenant
import com.aqari.app.data.db.TenantDao
import com.aqari.app.security.KeystoreCrypto
import com.aqari.app.security.SecureFileStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

data class LeaseInput(
    val fullName: String,
    val phone: String,
    val nationalId: String,
    val residents: Int,
    val startDate: Long,
    val endDate: Long,
    val rent: Long,
    val deposit: Long,
    val notes: String,
    val idFront: Uri?,
    val idBack: Uri?,
    val contractFile: Uri?
)

data class LeaseDetails(val contract: Contract, val tenant: Tenant)

/** المستأجر + العقد الساري للشقة. كل الدوال تُرجع رسالة خطأ بالعربية أو null عند النجاح. */
@Singleton
class LeaseRepository @Inject constructor(
    private val db: AqariDatabase,
    private val tenants: TenantDao,
    private val contracts: ContractDao,
    private val apartments: ApartmentDao,
    private val history: RentHistoryDao,
    private val files: SecureFileStore,
    private val crypto: KeystoreCrypto
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeLease(apartmentId: Long): Flow<LeaseDetails?> =
        contracts.observeActive(apartmentId).flatMapLatest { contract ->
            if (contract == null) {
                flowOf<LeaseDetails?>(null)
            } else {
                tenants.observe(contract.tenantId).map { tenant ->
                    if (tenant == null) null else LeaseDetails(contract, tenant)
                }
            }
        }

    suspend fun getLease(apartmentId: Long): LeaseDetails? {
        val contract = contracts.getActive(apartmentId) ?: return null
        val tenant = tenants.get(contract.tenantId) ?: return null
        return LeaseDetails(contract, tenant)
    }

    fun decryptNationalId(tenant: Tenant): String {
        val enc = tenant.nationalIdEnc ?: return ""
        return try {
            crypto.decryptFromString(enc)
        } catch (e: Exception) {
            ""
        }
    }

    private fun validate(input: LeaseInput): String? {
        if (input.fullName.isBlank()) return "اكتب اسم المستأجر"
        if (input.phone.isNotBlank() && !Regex("\\+?\\d{7,15}").matches(input.phone)) {
            return "رقم الهاتف غير صحيح"
        }
        if (input.nationalId.isNotBlank() && !Regex("\\d{14}").matches(input.nationalId)) {
            return "الرقم القومي يجب أن يكون 14 رقماً"
        }
        if (input.residents !in 1..30) return "عدد السكان من 1 إلى 30"
        if (input.endDate <= input.startDate) return "تاريخ نهاية العقد يجب أن يكون بعد تاريخ البداية"
        if (input.rent <= 0) return "اكتب قيمة الإيجار"
        if (input.deposit < 0) return "مبلغ التأمين غير صحيح"
        return null
    }

    private fun encryptedId(nationalId: String): String? =
        if (nationalId.isBlank()) null else crypto.encryptToString(nationalId)

    suspend fun createLease(apartmentId: Long, input: LeaseInput): String? {
        validate(input)?.let { return it }
        val saved = mutableListOf<String>()
        return try {
            val front = input.idFront?.let { uri -> files.save(uri).also { saved.add(it) } }
            val back = input.idBack?.let { uri -> files.save(uri).also { saved.add(it) } }
            val contractFile = input.contractFile?.let { uri -> files.save(uri).also { saved.add(it) } }

            val error = db.withTransaction<String?> {
                val apt = apartments.get(apartmentId) ?: return@withTransaction "الشقة غير موجودة"
                if (contracts.getActive(apartmentId) != null) {
                    return@withTransaction "هذه الشقة عليها عقد ساري بالفعل"
                }
                val tenantId = tenants.insert(
                    Tenant(
                        fullName = input.fullName.trim(),
                        phone = input.phone.trim(),
                        nationalIdEnc = encryptedId(input.nationalId),
                        idFrontFile = front,
                        idBackFile = back,
                        residents = input.residents,
                        notes = input.notes.trim()
                    )
                )
                contracts.insert(
                    Contract(
                        apartmentId = apartmentId,
                        tenantId = tenantId,
                        startDate = input.startDate,
                        endDate = input.endDate,
                        monthlyRent = input.rent,
                        deposit = input.deposit,
                        contractFile = contractFile
                    )
                )
                if (apt.monthlyRent > 0 && apt.monthlyRent != input.rent) {
                    history.insert(RentHistory(apartmentId = apartmentId, oldRent = apt.monthlyRent, newRent = input.rent))
                }
                apartments.update(apt.copy(monthlyRent = input.rent, status = ApartmentStatus.RENTED))
                null
            }
            if (error != null) saved.forEach { files.delete(it) }
            error
        } catch (e: IOException) {
            saved.forEach { files.delete(it) }
            e.message ?: "تعذر قراءة الملف"
        } catch (e: Exception) {
            saved.forEach { files.delete(it) }
            "تعذر حفظ البيانات، حاول مرة أخرى"
        }
    }

    suspend fun updateLease(apartmentId: Long, input: LeaseInput): String? {
        validate(input)?.let { return it }
        val saved = mutableListOf<String>()
        val replaced = mutableListOf<String>()
        return try {
            val front = input.idFront?.let { uri -> files.save(uri).also { saved.add(it) } }
            val back = input.idBack?.let { uri -> files.save(uri).also { saved.add(it) } }
            val contractFile = input.contractFile?.let { uri -> files.save(uri).also { saved.add(it) } }

            val error = db.withTransaction<String?> {
                val contract = contracts.getActive(apartmentId) ?: return@withTransaction "لا يوجد عقد ساري لهذه الشقة"
                val tenant = tenants.get(contract.tenantId) ?: return@withTransaction "بيانات المستأجر غير موجودة"
                val apt = apartments.get(apartmentId) ?: return@withTransaction "الشقة غير موجودة"

                var newTenant = tenant.copy(
                    fullName = input.fullName.trim(),
                    phone = input.phone.trim(),
                    nationalIdEnc = encryptedId(input.nationalId),
                    residents = input.residents,
                    notes = input.notes.trim()
                )
                if (front != null) {
                    tenant.idFrontFile?.let { replaced.add(it) }
                    newTenant = newTenant.copy(idFrontFile = front)
                }
                if (back != null) {
                    tenant.idBackFile?.let { replaced.add(it) }
                    newTenant = newTenant.copy(idBackFile = back)
                }
                var newContract = contract.copy(
                    startDate = input.startDate,
                    endDate = input.endDate,
                    monthlyRent = input.rent,
                    deposit = input.deposit
                )
                if (contractFile != null) {
                    contract.contractFile?.let { replaced.add(it) }
                    newContract = newContract.copy(contractFile = contractFile)
                }
                tenants.update(newTenant)
                contracts.update(newContract)
                if (apt.monthlyRent != input.rent) {
                    if (apt.monthlyRent > 0) {
                        history.insert(RentHistory(apartmentId = apartmentId, oldRent = apt.monthlyRent, newRent = input.rent))
                    }
                    apartments.update(apt.copy(monthlyRent = input.rent))
                }
                null
            }
            if (error == null) replaced.forEach { files.delete(it) } else saved.forEach { files.delete(it) }
            error
        } catch (e: IOException) {
            saved.forEach { files.delete(it) }
            e.message ?: "تعذر قراءة الملف"
        } catch (e: Exception) {
            saved.forEach { files.delete(it) }
            "تعذر حفظ البيانات، حاول مرة أخرى"
        }
    }

    /** إنهاء العقد: يبقى سجل المستأجر وملفاته للأرشيف، وتعود الشقة فارغة. */
    suspend fun endLease(apartmentId: Long): String? =
        db.withTransaction<String?> {
            val contract = contracts.getActive(apartmentId) ?: return@withTransaction "لا يوجد عقد ساري لهذه الشقة"
            contracts.update(contract.copy(active = false))
            apartments.setStatus(apartmentId, ApartmentStatus.VACANT)
            null
        }
}
