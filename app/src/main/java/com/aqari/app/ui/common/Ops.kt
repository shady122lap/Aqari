package com.aqari.app.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

/** ينفذ عملية ويُرجع رسالة الخطأ (أو null عند النجاح) إلى الواجهة، مع منع انهيار التطبيق. */
fun ViewModel.launchOp(onResult: (String?) -> Unit, block: suspend () -> String?) {
    viewModelScope.launch {
        val result = try {
            block()
        } catch (e: Exception) {
            "تعذر تنفيذ العملية، حاول مرة أخرى"
        }
        onResult(result)
    }
}
