package com.aqari.app.ui.properties

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aqari.app.data.PropertyRepository
import com.aqari.app.data.db.Apartment
import com.aqari.app.data.db.Building
import com.aqari.app.data.db.BuildingStats
import com.aqari.app.data.db.Floor
import com.aqari.app.ui.common.launchOp
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PropertiesViewModel @Inject constructor(
    private val repo: PropertyRepository
) : ViewModel() {

    /** null = جارٍ التحميل. */
    val buildings: StateFlow<List<BuildingStats>?> = repo.observeBuildings()
        .stateIn<List<BuildingStats>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addBuilding(
        name: String, address: String, floors: Int, perFloor: Int, shops: Int, onResult: (String?) -> Unit
    ) = launchOp(onResult) { repo.addBuilding(name, address, floors, perFloor, shops) }
}

data class FloorWithApartments(val floor: Floor, val apartments: List<Apartment>)

@HiltViewModel
class BuildingDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: PropertyRepository
) : ViewModel() {

    private val buildingId: Long = checkNotNull(savedStateHandle.get<Long>("buildingId"))

    val building: StateFlow<Building?> = repo.observeBuilding(buildingId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val floors: StateFlow<List<FloorWithApartments>?> = combine(
        repo.observeFloors(buildingId),
        repo.observeApartments(buildingId)
    ) { floorList, apartmentList ->
        val byFloor = apartmentList.groupBy { it.floorId }
        floorList.map { floor ->
            FloorWithApartments(
                floor,
                (byFloor[floor.id] ?: emptyList()).sortedBy { it.number.toIntOrNull() ?: Int.MAX_VALUE }
            )
        }
    }.stateIn<List<FloorWithApartments>?>(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val tenantNames: StateFlow<Map<Long, String>> = repo.observeActiveTenants(buildingId)
        .map { rows -> rows.associate { it.apartmentId to it.tenantName } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun updateBuilding(name: String, address: String, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.updateBuilding(buildingId, name, address) }

    fun deleteBuilding(onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.deleteBuilding(buildingId) }

    fun addFloor(aptCount: Int, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.addFloor(buildingId, aptCount) }

    fun deleteFloor(floorId: Long, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.deleteFloor(floorId) }

    fun addUnit(floorId: Long, unitType: String, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.addUnit(buildingId, floorId, unitType) }

    fun addShops(count: Int, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.addShops(buildingId, count) }

    fun updateApartment(
        id: Long, number: String, rent: Long, status: String, notes: String, onResult: (String?) -> Unit
    ) = launchOp(onResult) { repo.updateApartment(id, number, rent, status, notes) }

    fun deleteApartment(id: Long, onResult: (String?) -> Unit) =
        launchOp(onResult) { repo.deleteApartment(id) }
}
