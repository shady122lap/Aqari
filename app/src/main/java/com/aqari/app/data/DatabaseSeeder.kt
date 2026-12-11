package com.aqari.app.data

import com.aqari.app.data.db.BuildingDao
import com.aqari.app.data.db.Setting
import com.aqari.app.data.db.SettingsDao
import javax.inject.Inject

/** ينشئ العمارة الافتراضية (5 أدوار × شقتان) مرة واحدة فقط عند أول تشغيل. */
class DatabaseSeeder @Inject constructor(
    private val settings: SettingsDao,
    private val buildings: BuildingDao,
    private val repository: PropertyRepository
) {
    suspend fun seedIfNeeded() {
        if (settings.get(KEY) != null) return
        if (buildings.count() == 0) {
            repository.addBuilding("العمارة الرئيسية", "", floorCount = 5, perFloor = 2)
        }
        settings.put(Setting(KEY, "1"))
    }

    private companion object {
        const val KEY = "default_building_seeded"
    }
}
