package com.lhrc.inventorycount.ui.count

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lhrc.inventorycount.model.CheckItem
import com.lhrc.inventorycount.model.CheckSummary
import com.lhrc.inventorycount.model.CountEntry
import com.lhrc.inventorycount.repository.CountStagingRepository
import com.lhrc.inventorycount.repository.LocalCountRepository
import com.lhrc.inventorycount.repository.SalesActivityRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

class CountEntryViewModel(
    private val restaurantId: String,
    private val assignmentId: Int,
    private val inventoryId: Int,
    private val countDate: LocalDate,
    private val localRepo: LocalCountRepository
) : ViewModel() {

    private val submitRepo = CountStagingRepository(restaurantId)
    private val salesRepo  = SalesActivityRepository(restaurantId)

    private val _allEntries   = MutableLiveData<List<CountEntry>>(emptyList())
    private val _filterActive = MutableLiveData(false)
    val filterActive: LiveData<Boolean> = _filterActive

    private val _displayedEntries = MutableLiveData<List<CountEntry>>(emptyList())
    val displayedEntries: LiveData<List<CountEntry>> = _displayedEntries

    var isBinRoom = false
        private set

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _error = MutableLiveData<String?>()
    val error: LiveData<String?> = _error

    private val _submitResult = MutableLiveData<Result<Unit>?>()
    val submitResult: LiveData<Result<Unit>?> = _submitResult

    var drillDownProductInstanceId: Int = 0
        private set

    private val _checkSummaries = MutableLiveData<List<CheckSummary>?>()
    val checkSummaries: LiveData<List<CheckSummary>?> = _checkSummaries

    private val _checkItems = MutableLiveData<List<CheckItem>?>()
    val checkItems: LiveData<List<CheckItem>?> = _checkItems

    fun load() {
        _loading.value = true
        viewModelScope.launch {
            try {
                val entries = localRepo.getEntries(assignmentId)
                isBinRoom = entries.isNotEmpty() && entries.all { it.locationColumn == 0 }
                _allEntries.value = entries
                refreshDisplay()
            } catch (e: Exception) {
                _error.value = e.message
            } finally {
                _loading.value = false
            }
        }
    }

    fun toggleFilter() {
        _filterActive.value = !(_filterActive.value ?: false)
        refreshDisplay()
    }

    private fun refreshDisplay() {
        val all = _allEntries.value ?: emptyList()
        _displayedEntries.value = if (_filterActive.value == true)
            all.filter { it.hasActivity } else all
    }

    /** Called for direct count entry — updates in-memory list and persists locally. */
    fun updateCount(entry: CountEntry, newValue: Double) {
        val list = _allEntries.value?.toMutableList() ?: return
        val idx  = list.indexOfFirst {
            it.productInstanceLocationId == entry.productInstanceLocationId
        }
        if (idx < 0) return
        list[idx] = list[idx].copy(quantityCounted = newValue)
        _allEntries.value = list
        refreshDisplay()

        // Persist to local DB (fast, no network)
        viewModelScope.launch {
            try {
                localRepo.updateCount(assignmentId, list[idx])
            } catch (e: Exception) {
                _error.value = "Local save failed: ${e.message}"
            }
        }
    }

    /** += : add delta to running total for this location */
    fun addToCount(entry: CountEntry, delta: Double) =
        updateCount(entry, entry.quantityCounted + delta)

    fun clearCount(entry: CountEntry) = updateCount(entry, 0.0)

    fun roomTotal(): Pair<Double, Double> {
        val entries = _allEntries.value ?: return 0.0 to 0.0
        return entries.sumOf { it.theoreticalOnHand } to entries.sumOf { it.quantityCounted }
    }

    /** Manual submit — requires connectivity. Reads from local DB, sends to server. */
    fun submitRoomCount() {
        val entries = _allEntries.value ?: return
        _loading.value = true
        viewModelScope.launch {
            try {
                submitRepo.submitRoomCount(assignmentId, inventoryId, entries)
                localRepo.markSubmitted(assignmentId)
                _submitResult.value = Result.success(Unit)
            } catch (e: Exception) {
                localRepo.markFailed(assignmentId)
                _submitResult.value = Result.failure(e)
            } finally {
                _loading.value = false
            }
        }
    }

    // Sales drill-down (requires connectivity, on-demand)
    fun loadCheckSummaries(productInstanceId: Int) {
        drillDownProductInstanceId = productInstanceId
        _checkSummaries.value = null
        viewModelScope.launch {
            try {
                _checkSummaries.value = salesRepo.getCheckSummaries(
                    productInstanceId, countDate.minusMonths(3), countDate
                )
            } catch (e: Exception) {
                _error.value = "Could not load sales (requires connection): ${e.message}"
            }
        }
    }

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
