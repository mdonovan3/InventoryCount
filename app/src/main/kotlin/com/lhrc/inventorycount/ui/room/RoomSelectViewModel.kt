package com.lhrc.inventorycount.ui.room

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lhrc.inventorycount.local.LocalCountSession
import com.lhrc.inventorycount.model.CountSession
import com.lhrc.inventorycount.model.RoomAssignment
import com.lhrc.inventorycount.repository.CountSessionRepository
import com.lhrc.inventorycount.repository.CountStagingRepository
import com.lhrc.inventorycount.repository.LocalCountRepository
import com.lhrc.inventorycount.repository.RoomRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed class RoomSelectState {
    object Loading : RoomSelectState()
    object NoActiveSession : RoomSelectState()
    data class Ready(val session: CountSession, val rooms: List<RoomAssignment>) : RoomSelectState()
    data class Error(val message: String) : RoomSelectState()
}

sealed class ClaimState {
    object Idle : ClaimState()
    object Claiming : ClaimState()       // locking room in DB
    object PullingData : ClaimState()    // downloading room snapshot
    data class Ready(val assignmentId: Int, val roomId: Int, val roomName: String,
                     val inventoryId: Int, val countDate: String) : ClaimState()
    data class Error(val message: String) : ClaimState()
}

class RoomSelectViewModel(
    private val restaurantId: String,
    private val localRepo: LocalCountRepository
) : ViewModel() {

    private val sessionRepo = CountSessionRepository(restaurantId)
    private val roomRepo    = RoomRepository(restaurantId)
    private val snapRepo    = CountStagingRepository(restaurantId)

    private val _state = MutableLiveData<RoomSelectState>()
    val state: LiveData<RoomSelectState> = _state

    private val _claimState = MutableLiveData<ClaimState>(ClaimState.Idle)
    val claimState: LiveData<ClaimState> = _claimState

    private val _actionResult = MutableLiveData<Result<Unit>>()
    val actionResult: LiveData<Result<Unit>> = _actionResult

    fun load() {
        _state.value = RoomSelectState.Loading
        viewModelScope.launch {
            try {
                val session = sessionRepo.getActiveSession()
                if (session == null) {
                    _state.value = RoomSelectState.NoActiveSession
                    return@launch
                }
                val rooms = roomRepo.getRoomsWithStatus(session.countSessionId)
                _state.value = RoomSelectState.Ready(session, rooms)
            } catch (e: Exception) {
                _state.value = RoomSelectState.Error(e.message ?: "Unknown error")
            }
        }
    }

    fun initiateSession(adminUserId: Int, date: LocalDate) {
        viewModelScope.launch {
            try {
                sessionRepo.initiateSession(adminUserId, date)
                load()
            } catch (e: Exception) {
                _actionResult.value = Result.failure(e)
            }
        }
    }

    fun finalizeSession(session: CountSession, adminUserId: Int) {
        viewModelScope.launch {
            try {
                sessionRepo.finalizeSession(session.countSessionId, session.inventoryId, adminUserId)
                load()
            } catch (e: Exception) {
                _actionResult.value = Result.failure(e)
            }
        }
    }

    fun reopenSession(sessionId: Int, inventoryId: Int, newDate: LocalDate?) {
        viewModelScope.launch {
            try {
                sessionRepo.reopenSession(sessionId, inventoryId, newDate)
                load()
            } catch (e: Exception) {
                _actionResult.value = Result.failure(e)
            }
        }
    }

    /**
     * Full claim flow:
     * 1. Lock room in DB
     * 2. Pull theoreticals + item data from server
     * 3. Save snapshot to local DB
     * 4. Emit Ready with assignmentId
     */
    fun claimAndPull(session: CountSession, room: RoomAssignment, userId: Int) {
        _claimState.value = ClaimState.Claiming
        viewModelScope.launch {
            try {
                // Step 1: lock in DB
                val assignmentId = roomRepo.claimRoom(
                    session.countSessionId, room.roomId, userId
                )

                // Step 2: pull room snapshot from server
                _claimState.value = ClaimState.PullingData
                val entries = snapRepo.pullRoomSnapshot(room.roomId, session.countDate)
                    .map { it.copy(assignmentId = assignmentId) }

                // Step 3: save to local DB
                val localSession = LocalCountSession(
                    assignmentId   = assignmentId,
                    countSessionId = session.countSessionId,
                    inventoryId    = session.inventoryId,
                    roomId         = room.roomId,
                    roomName       = room.roomName,
                    countDate      = session.countDate.toString(),
                    restaurantId   = restaurantId
                )
                localRepo.saveRoomSnapshot(localSession, entries)

                // Step 4: ready
                _claimState.value = ClaimState.Ready(
                    assignmentId = assignmentId,
                    roomId       = room.roomId,
                    roomName     = room.roomName,
                    inventoryId  = session.inventoryId,
                    countDate    = session.countDate.toString()
                )
            } catch (e: Exception) {
                _claimState.value = ClaimState.Error(e.message ?: "Failed to claim room")
            }
        }
    }

    fun adminReleaseRoom(assignmentId: Int, adminUserId: Int, reason: String) {
        viewModelScope.launch {
            try {
                roomRepo.adminReleaseRoom(assignmentId, adminUserId, reason)
                // Also clean up local DB if present
                localRepo.deleteSession(assignmentId)
                _actionResult.value = Result.success(Unit)
                load()
            } catch (e: Exception) {
                _actionResult.value = Result.failure(e)
            }
        }
    }

    fun resetClaimState() {
        _claimState.value = ClaimState.Idle
    }
}
