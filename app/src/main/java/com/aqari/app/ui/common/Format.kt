package com.aqari.app.ui.common

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import java.util.Locale

fun formatMoney(minor: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale("ar", "EG")).apply { maximumFractionDigits = 2 }
    return nf.format(minor / 100.0) + " ج.م"
}

fun formatCount(n: Int): String = NumberFormat.getIntegerInstance(Locale("ar", "EG")).format(n)

/** يحوّل الأرقام العربية/الفارسية إلى لاتينية ويزيل فواصل الآلاف. */
fun normalizeDigits(s: String): String = buildString {
    for (c in s) {
        when (c) {
            in '٠'..'٩' -> append('0' + (c - '٠'))
            in '۰'..'۹' -> append('0' + (c - '۰'))
            '٫' -> append('.')
            ',', '٬', ' ' -> Unit
            else -> append(c)
        }
    }
}

/** نص → قروش. فارغ = 0، وغير صالح = null. */
fun parseMoneyToMinor(text: String): Long? {
    val t = normalizeDigits(text).trim()
    if (t.isEmpty()) return 0L
    return try {
        BigDecimal(t).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
    } catch (e: Exception) {
        null
    }
}

fun minorToInput(minor: Long): String =
    BigDecimal.valueOf(minor, 2).stripTrailingZeros().toPlainString()

fun parseIntOrZero(text: String): Int = normalizeDigits(text).trim().toIntOrNull() ?: 0

fun floorLabel(number: Int): String = when (number) {
    0 -> "الدور الأرضي"
    1 -> "الدور الأول"
    2 -> "الدور الثاني"
    3 -> "الدور الثالث"
    4 -> "الدور الرابع"
    5 -> "الدور الخامس"
    6 -> "الدور السادس"
    7 -> "الدور السابع"
    8 -> "الدور الثامن"
    9 -> "الدور التاسع"
    10 -> "الدور العاشر"
    else -> "الدور $number"
}

const val DAY_MS = 86_400_000L

/** منتصف الليل UTC لليوم الحالي (نفس تمثيل DatePicker). */
fun todayUtcMillis(): Long = System.currentTimeMillis() / DAY_MS * DAY_MS

fun formatDate(millis: Long): String {
    val f = SimpleDateFormat("yyyy/MM/dd", Locale("ar", "EG"))
    f.timeZone = TimeZone.getTimeZone("UTC")
    return f.format(Date(millis))
}
