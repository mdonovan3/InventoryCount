package com.lhrc.inventorycount.ui.count

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lhrc.inventorycount.model.CheckItem
import com.lhrc.inventorycount.model.CheckSummary
import com.lhrc.inventorycount.model.CountEntry
import com.lhrc.inventorycount.repository.CountStagingRepository
import com.lhrc.inventorycount.repository.SalesActivityRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

class CountEntryViewModel(
    private val restaurantId: String,
    private val assignmentId: Int,
    private val inventoryId: Int,
    private val roomId: Int,
    private val countDate: LocalDate
) : ViewModel() {

    private val stagingRepo  = CountStagingRepository(restaurantId)
    private val salesRepo    = SalesActivityRepository(restaurantId)

    private val _entries     = MutableLiveData<List<CountEntry>>()
    val entries: LiveData<List<CountEntry>> = _entries

    private val _filterActive = MutableLiveData(false)
    val filterActive: LiveData<Boolean> = _filterActive

    val displayedEntries: List<CountEntry>
        get() {
            val all = _entries.value ?: return emptyList()
            return if (_filterActive.value == true) all.filter { it.hasActivity } else all
        }

    // Determines display mode for location labels (bin vs col/row)
    var isBinRoom = false
        private set

    private val _loading  = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error    = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _submitResult = MutableLiveData<Result<Unit>?>()
    val submitResult: LiveData<Result<Unit>?> = _submitResult

    // Sales drill-down
    private val _checkSummaries = MutableLiveData<List<CheckSummary>?>()
    val checkSummaries: LiveData<List<CheckSummary>?> = _checkSummaries

    private val _checkItems = MutableLiveData<List<CheckItem>?>()
    val checkItems: LiveData<List<CheckItem>?> = _checkItems

    fun load() {
        _loading.value = true
        viewModelScope.launch {
            try {
                val list = stagingRepo.loadRoomEntries(assignmentId, roomId, countDate)
                // Detect bin room: all location_column values are 0
                isBinRoom = list.isNotEmpty() && list.all { it.locationColumn == 0 }
                _entries.value = list
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }

    fun toggleFilter() {
        _filterActive.value = !(_filterActive.value ?: false)
        // Trigger re-render via entries
        _entries.value = _entries.value
    }

    fun updateCount(entry: CountEntry, newValue: Double) {
        val list = _entries.value?.toMutableList() ?: return
        val idx  = list.indexOfFirst { it.productInstanceLocationId == entry.productInstanceLocationId }
        if (idx < 0) return
        val updated = list[idx].copy(quantityCounted = newValue)
        list[idx] = updated
        _entries.value = list
        // Persist to staging async
        viewModelScope.launch {
            try {
                stagingRepo.upsertEntry(assignmentId, updated)
            } catch (e: Exception) {
                _error.value = "Save failed: ${e.message}"
            }
        }
    }

    fun addToCount(entry: CountEntry, addValue: Double) =
        updateCount(entry, entry.quantityCounted + addValue)

    fun clearCount(entry: CountEntry) = updateCount(entry, 0.0)

    fun submitRoomCount() {
        val entries = _entries.value ?: return
        _loading.value = true
        viewModelScope.launch {
            try {
                stagingRepo.completeRoomCount(assignmentId, inventoryId, entries)
                _submitResult.value = Result.success(Unit)
            } catch (e: Exception) {
                _submitResult.value = Result.failure(e)
            } finally {
                _loading.value = false
            }
        }
    }

    var drillDownProductInstanceId: Int = 0
        private set

    // Sales drill-down level 2
    fun loadCheckSummaries(productInstanceId: Int) {
        drillDownProductInstanceId = productInstanceId
        _checkSummaries.value = null
        viewModelScope.launch {
            try {
                // Period = from last count date to count date
                val start = countDate.minusMonths(3) // fallback; ideally pass real last count date
                val end   = countDate
                _checkSummaries.value = salesRepo.getCheckSummaries(productInstanceId, start, end)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    // Sales drill-down level 3
    fun loadCheckItems(productInstanceId: Int, dateOfSale: LocalDate, checkNum: Int) {
        _checkItems.value = null
        viewModelScope.launch {
            try {
                _checkItems.value = salesRepo.getCheckItems(productInstanceId, dateOfSale, checkNum)
            } catch (e: Exception) {
                _error.value = e.message
            }
        }
    }

    fun clearDrillDown() {
        _checkSummaries.value = null
        _checkItems.value     = null
    }
}
