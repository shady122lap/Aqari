package com.aqari.app.data

import com.aqari.app.data.db.ContractAlertRow
import com.aqari.app.data.db.ContractDao
import com.aqari.app.data.db.StatsDao
import com.aqari.app.data.db.UnitType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** المبالغ بالقروش (وحدة صغرى) لتفادي أخطاء الأعداد العشرية. */
data class DashboardSummary(
    val buildings: Int = 0,
    val apartments: Int = 0,
    val rented: Int = 0,
    val vacant: Int = 0,
    val shops: Int = 0,
    val shopsRented: Int = 0,
    val shopsVacant: Int = 0,
    val monthlyRent: Long = 0,
    val collected: Long = 0,
    val overdue: Long = 0,
    val partial: Long = 0,
    val expenses: Long = 0,
    val alerts: List<String> = emptyList()
) {
    val netIncome: Long get() = collected - expenses
}

/** الأعداد والإيجار وتنبيهات العقود من القاعدة. التحصيل والمتأخرات والمصروفات تُربط في مراحلها. */
@Singleton
class DashboardRepository @Inject constructor(
    private val stats: StatsDao,
    private val contracts: ContractDao
) {
    fun observeSummary(): Flow<DashboardSummary> {
        val today = System.currentTimeMillis() / DAY_MS * DAY_MS
        val apartmentStats = combine(
            stats.apartmentCount(), stats.apartmentRentedCount(), stats.apartmentVacantCount()
        ) { total, rented, vacant -> Triple(total, rented, vacant) }
        val shopStats = combine(
            stats.shopCount(), stats.shopRentedCount(), stats.shopVacantCount()
        ) { total, rented, vacant -> Triple(total, rented, vacant) }
        val base = combine(
            stats.buildingCount(), apartmentStats, shopStats, stats.rentedRentSum()
        ) { buildings, apt, shop, rentSum ->
            DashboardSummary(
                buildings = buildings,
                apartments = apt.first,
                rented = apt.second,
                vacant = apt.third,
                shops = shop.first,
                shopsRented = shop.second,
                shopsVacant = shop.third,
                monthlyRent = rentSum
            )
        }
        return combine(base, contracts.observeAlerts(today + ALERT_DAYS * DAY_MS)) { summary, rows ->
            summary.copy(alerts = rows.map { alertText(it, today) })
        }
    }

    private fun alertText(row: ContractAlertRow, today: Long): String {
        val days = Math.floorDiv(row.endDate - today, DAY_MS)
        val who = "${UnitType.title(row.unitType, row.apartmentNumber)} (${row.tenantName})"
        return when {
            days < 0 -> "انتهى عقد $who منذ ${-days} يوم"
            days == 0L -> "ينتهي عقد $who اليوم"
            else -> "ينتهي عقد $who خلال $days يوم"
        }
    }

    private companion object {
        const val DAY_MS = 86_400_000L
        const val ALERT_DAYS = 30L
    }
}
