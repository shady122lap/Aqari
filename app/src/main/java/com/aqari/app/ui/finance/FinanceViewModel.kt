package com.aqari.app.ui.finance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aqari.app.data.FinanceRepository
import com.aqari.app.data.db.BuildingStats
import com.aqari.app.data.db.CashBalance
import com.aqari.app.data.db.CashTransaction
import com.aqari.app.data.db.DueTenantRow
import com.aqari.app.ui.common.parseMoneyToMinor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FinanceViewModel @Inject constructor(private val repository: FinanceRepository) : ViewModel() {
    private val now = Calendar.getInstance().apply {
        // إيجار كل شهر يستحق يوم 5؛ قبل هذا اليوم نعرض مستحقات الشهر السابق فقط.
        if (get(Calendar.DAY_OF_MONTH) < 5) add(Calendar.MONTH, -1)
    }
    private val month = SimpleDateFormat("yyyy-MM", Locale.US).format(now.time)

    private val balance = repository.observeBalance()
    private val transactions = repository.observeTransactions()
    private val dues = repository.observeDues(month)
    private val buildings = repository.observeBuildings()
    private val _message = MutableStateFlow<String?>(null)
    private var operationInProgress = false
    val message: StateFlow<String?> = _message

    val state: StateFlow<FinanceState> = combine(balance, transactions, dues, buildings) { b, t, d, bs ->
        FinanceState(b, t, d, bs)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FinanceState())

    fun receive(row: DueTenantRow, amountText: String) {
        if (operationInProgress) return
        val amount = parseMoneyToMinor(amountText)
        if (amount == null || amount <= 0) { _message.value = "اكتب مبلغًا صحيحًا"; return }
        operationInProgress = true
        viewModelScope.launch {
            try {
                _message.value = repository.receiveRent(row.contractId, month, amount, "CASH", System.currentTimeMillis(), "دفعة إيجار $month")
                    ?: "تم تسجيل القبض بنجاح"
            } finally {
                operationInProgress = false
            }
        }
    }

    fun receiveOther(buildingId: Long, category: String, amountText: String, notes: String) {
        if (operationInProgress) return
        val amount = parseMoneyToMinor(amountText)
        if (amount == null || amount <= 0) { _message.value = "اكتب مبلغًا صحيحًا"; return }
        operationInProgress = true
        viewModelScope.launch {
            try {
                _message.value = repository.addOtherIncome(
                    buildingId, category, amount, System.currentTimeMillis(), notes
                ) ?: "تم تسجيل الإيراد وإصدار الإيصال بنجاح"
            } finally {
                operationInProgress = false
            }
        }
    }

    fun spend(buildingId: Long, category: String, amountText: String, notes: String) {
        if (operationInProgress) return
        val amount = parseMoneyToMinor(amountText)
        if (amount == null || amount <= 0) { _message.value = "اكتب مبلغًا صحيحًا"; return }
        operationInProgress = true
        viewModelScope.launch {
            try {
                _message.value = repository.addExpense(buildingId, category, amount, System.currentTimeMillis(), notes)
                    ?: "تم تسجيل المصروف بنجاح"
            } finally {
                operationInProgress = false
            }
        }
    }

    fun generateReceipt(transactionId: Long, onReady: (java.io.File?) -> Unit) {
        viewModelScope.launch { onReady(repository.generateReceipt(transactionId)) }
    }

    fun clearMessage() { _message.value = null }
}

data class FinanceState(
    val balance: CashBalance = CashBalance(0, 0),
    val transactions: List<CashTransaction> = emptyList(),
    val dues: List<DueTenantRow> = emptyList(),
    val buildings: List<BuildingStats> = emptyList()
)
