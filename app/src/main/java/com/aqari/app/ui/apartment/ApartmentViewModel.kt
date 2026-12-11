package com.aqari.app.ui.apartment

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aqari.app.data.LeaseDetails
import com.aqari.app.data.LeaseInput
import com.aqari.app.data.LeaseRepository
import com.aqari.app.data.FinanceRepository
import com.aqari.app.data.db.Payment
import com.aqari.app.data.db.PaymentDao
import com.aqari.app.data.PropertyRepository
import com.aqari.app.data.db.Apartment
import com.aqari.app.security.DocumentLoader
import com.aqari.app.ui.common.launchOp
import com.aqari.app.ui.common.minorToInput
import com.aqari.app.ui.common.normalizeDigits
import com.aqari.app.ui.common.parseMoneyToMinor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface LeaseUi {
    data object Loading : LeaseUi
    data object None : LeaseUi
    data class Active(val details: LeaseDetails, val nationalId: String) : LeaseUi
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ApartmentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val properties: PropertyRepository,
    private val leases: LeaseRepository,
    private val loader: DocumentLoader,
    private val paymentDao: PaymentDao,
    private val finance: FinanceRepository
) : ViewModel() {

    private val apartmentId: Long = checkNotNull(savedStateHandle.get<Long>("apartmentId"))

    val apartment: StateFlow<Apartment?> = properties.observeApartment(apartmentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val lease: StateFlow<LeaseUi> = leases.observeLease(apartmentId)
        .map<LeaseDetails?, LeaseUi> { details ->
            if (details == null) LeaseUi.None else LeaseUi.Active(details, leases.decryptNationalId(details.tenant))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LeaseUi.Loading)

    val payments: StateFlow<List<Payment>> = lease
        .map { state -> (state as? LeaseUi.Active)?.details?.contract?.id }
        .flatMapLatest { contractId ->
            if (contractId == null) flowOf(emptyList()) else paymentDao.observeForContract(contractId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun generateReceipt(paymentId: Long, onResult: (java.io.File?) -> Unit) {
        viewModelScope.launch { onResult(finance.generateReceiptForPayment(paymentId)) }
    }

    fun updateApartment(
        number: String, rent: Long, status: String, notes: String, onResult: (String?) -> Unit
    ) = launchOp(onResult) { properties.updateApartment(apartmentId, number, rent, status, notes) }

    fun deleteApartment(onResult: (String?) -> Unit) =
        launchOp(onResult) { properties.deleteApartment(apartmentId) }

    fun endLease(onResult: (String?) -> Unit) =
        launchOp(onResult) { leases.endLease(apartmentId) }

    suspend fun loadPages(fileName: String): List<Bitmap>? = loader.loadPages(fileName)
}

// ---------------- نموذج المستأجر والعقد ----------------

data class LeaseInitial(
    val fullName: String,
    val phone: String,
    val nationalId: String,
    val residents: String,
    val startDate: Long,
    val endDate: Long,
    val rentText: String,
    val depositText: String,
    val notes: String,
    val hasFront: Boolean,
    val hasBack: Boolean,
    val hasContract: Boolean
)

data class LeaseFormData(
    val fullName: String,
    val phone: String,
    val nationalId: String,
    val residents: String,
    val startDate: Long,
    val endDate: Long,
    val rentText: String,
    val depositText: String,
    val notes: String,
    val idFront: Uri?,
    val idBack: Uri?,
    val contractFile: Uri?
)

sealed interface LeaseFormState {
    data object Loading : LeaseFormState
    data class Ready(val initial: LeaseInitial?) : LeaseFormState
}

@HiltViewModel
class LeaseFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val leases: LeaseRepository
) : ViewModel() {

    private val apartmentId: Long = checkNotNull(savedStateHandle.get<Long>("apartmentId"))

    private val _state = MutableStateFlow<LeaseFormState>(LeaseFormState.Loading)
    val state: StateFlow<LeaseFormState> = _state

    init {
        viewModelScope.launch {
            val details = try {
                leases.getLease(apartmentId)
            } catch (e: Exception) {
                null
            }
            val initial = details?.let { d ->
                LeaseInitial(
                    fullName = d.tenant.fullName,
                    phone = d.tenant.phone,
                    nationalId = leases.decryptNationalId(d.tenant),
                    residents = d.tenant.residents.toString(),
                    startDate = d.contract.startDate,
                    endDate = d.contract.endDate,
                    rentText = minorToInput(d.contract.monthlyRent),
                    depositText = if (d.contract.deposit > 0) minorToInput(d.contract.deposit) else "",
                    notes = d.tenant.notes,
                    hasFront = d.tenant.idFrontFile != null,
                    hasBack = d.tenant.idBackFile != null,
                    hasContract = d.contract.contractFile != null
                )
            }
            _state.value = LeaseFormState.Ready(initial)
        }
    }

    fun save(isEdit: Boolean, form: LeaseFormData, onResult: (String?) -> Unit) =
        launchOp(onResult) {
            val rent = parseMoneyToMinor(form.rentText) ?: return@launchOp "قيمة الإيجار غير صحيحة"
            val deposit = parseMoneyToMinor(form.depositText) ?: return@launchOp "مبلغ التأمين غير صحيح"
            val residents = normalizeDigits(form.residents).trim().toIntOrNull()
                ?: return@launchOp "عدد السكان غير صحيح"
            val input = LeaseInput(
                fullName = form.fullName,
                phone = normalizeDigits(form.phone).trim(),
                nationalId = normalizeDigits(form.nationalId).trim(),
                residents = residents,
                startDate = form.startDate,
                endDate = form.endDate,
                rent = rent,
                deposit = deposit,
                notes = form.notes,
                idFront = form.idFront,
                idBack = form.idBack,
                contractFile = form.contractFile
            )
            if (isEdit) leases.updateLease(apartmentId, input) else leases.createLease(apartmentId, input)
        }
}
