package com.aqari.app.data

import androidx.room.withTransaction
import com.aqari.app.data.db.Apartment
import com.aqari.app.data.db.ApartmentDao
import com.aqari.app.data.db.ApartmentStatus
import com.aqari.app.data.db.AqariDatabase
import com.aqari.app.data.db.Building
import com.aqari.app.data.db.BuildingDao
import com.aqari.app.data.db.ContractDao
import com.aqari.app.data.db.Floor
import com.aqari.app.data.db.FloorDao
import com.aqari.app.data.db.RentHistory
import com.aqari.app.data.db.RentHistoryDao
import com.aqari.app.data.db.UnitType
import javax.inject.Inject
import javax.inject.Singleton

/** كل دوال التعديل تُرجع رسالة خطأ بالعربية، أو null عند النجاح. الوحدة = شقة أو محل. */
@Singleton
class PropertyRepository @Inject constructor(
    private val db: AqariDatabase,
    private val buildings: BuildingDao,
    private val floors: FloorDao,
    private val apartments: ApartmentDao,
    private val history: RentHistoryDao,
    private val contracts: ContractDao
) {
    fun observeBuildings() = buildings.observeWithStats()
    fun observeBuilding(id: Long) = buildings.observe(id)
    fun observeFloors(buildingId: Long) = floors.observeByBuilding(buildingId)
    fun observeApartments(buildingId: Long) = apartments.observeByBuilding(buildingId)
    fun observeApartment(id: Long) = apartments.observe(id)
    fun observeActiveTenants(buildingId: Long) = contracts.observeActiveTenants(buildingId)

    suspend fun addBuilding(
        name: String,
        address: String,
        floorCount: Int,
        perFloor: Int,
        shopCount: Int = 0
    ): String? {
        if (name.isBlank()) return "اكتب اسم العمارة"
        if (floorCount !in 1..60) return "عدد الأدوار من 1 إلى 60"
        if (perFloor !in 1..20) return "عدد الشقق في الدور من 1 إلى 20"
        if (shopCount !in 0..50) return "عدد المحلات من 0 إلى 50"
        db.withTransaction {
            val id = buildings.insert(Building(name = name.trim(), address = address.trim()))
            if (shopCount > 0) {
                val ground = floors.insert(Floor(buildingId = id, number = 0))
                createUnits(id, ground, shopCount, UnitType.SHOP)
            }
            for (n in 1..floorCount) createFloor(id, n, perFloor)
        }
        return null
    }

    suspend fun updateBuilding(id: Long, name: String, address: String): String? {
        if (name.isBlank()) return "اكتب اسم العمارة"
        val old = buildings.get(id) ?: return "العمارة غير موجودة"
        buildings.update(old.copy(name = name.trim(), address = address.trim()))
        return null
    }

    suspend fun deleteBuilding(id: Long): String? {
        if (buildings.protectedRecordCount(id) > 0) {
            return "لا يمكن حذف عمارة لها عقود أو مصروفات أو طلبات صيانة"
        }
        buildings.deleteById(id)
        return null
    }

    suspend fun addFloor(buildingId: Long, aptCount: Int): String? {
        if (aptCount !in 1..20) return "عدد الشقق في الدور من 1 إلى 20"
        db.withTransaction {
            createFloor(buildingId, floors.maxNumber(buildingId) + 1, aptCount)
        }
        return null
    }

    /** يضيف محلات في الدور الأرضي (ينشئه إن لم يكن موجوداً). */
    suspend fun addShops(buildingId: Long, count: Int): String? {
        if (count !in 1..50) return "عدد المحلات من 1 إلى 50"
        db.withTransaction {
            val ground = floors.groundFloorId(buildingId)
                ?: floors.insert(Floor(buildingId = buildingId, number = 0))
            createUnits(buildingId, ground, count, UnitType.SHOP)
        }
        return null
    }

    suspend fun deleteFloor(floorId: Long): String? {
        if (apartments.contractCountForFloor(floorId) > 0) return "لا يمكن حذف دور فيه وحدات لها عقود"
        floors.deleteById(floorId)
        return null
    }

    suspend fun addUnit(buildingId: Long, floorId: Long, unitType: String): String? {
        if (unitType !in UnitType.all) return "نوع الوحدة غير صحيح"
        db.withTransaction { createUnits(buildingId, floorId, 1, unitType) }
        return null
    }

    suspend fun updateApartment(id: Long, number: String, rent: Long, status: String, notes: String): String? {
        val n = number.trim()
        if (n.isEmpty()) return "اكتب رقم الوحدة"
        if (rent < 0) return "قيمة الإيجار غير صحيحة"
        if (status !in ApartmentStatus.all) return "حالة الوحدة غير صحيحة"
        return db.withTransaction<String?> {
            val old = apartments.get(id) ?: return@withTransaction "الوحدة غير موجودة"
            if (apartments.countNumber(old.buildingId, old.unitType, n, id) > 0) {
                return@withTransaction "هذا الرقم مستخدم في العمارة"
            }
            val active = contracts.getActive(id)
            if (active != null && status != ApartmentStatus.RENTED) {
                return@withTransaction "عليها عقد ساري. أنهِ العقد أولاً لتغيير الحالة"
            }
            if (active != null && active.monthlyRent != rent) {
                contracts.update(active.copy(monthlyRent = rent))
            }
            if (old.monthlyRent > 0 && old.monthlyRent != rent) {
                history.insert(RentHistory(apartmentId = id, oldRent = old.monthlyRent, newRent = rent))
            }
            apartments.update(old.copy(number = n, monthlyRent = rent, status = status, notes = notes.trim()))
            null
        }
    }

    suspend fun deleteApartment(id: Long): String? {
        if (apartments.contractCount(id) > 0) return "لا يمكن حذف وحدة لها عقود"
        apartments.deleteById(id)
        return null
    }

    private suspend fun nextNumber(buildingId: Long, unitType: String): Int =
        (apartments.numbers(buildingId, unitType).mapNotNull { it.toIntOrNull() }.maxOrNull() ?: 0) + 1

    private suspend fun createUnits(buildingId: Long, floorId: Long, count: Int, unitType: String) {
        val start = nextNumber(buildingId, unitType)
        for (k in 0 until count) {
            apartments.insert(
                Apartment(
                    buildingId = buildingId,
                    floorId = floorId,
                    number = (start + k).toString(),
                    unitType = unitType
                )
            )
        }
    }

    private suspend fun createFloor(buildingId: Long, number: Int, aptCount: Int) {
        val floorId = floors.insert(Floor(buildingId = buildingId, number = number))
        createUnits(buildingId, floorId, aptCount, UnitType.APARTMENT)
    }
}
