package com.lhrc.inventorycount.ui.room

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lhrc.inventorycount.model.CountSession
import com.lhrc.inventorycount.model.RoomAssignment
import com.lhrc.inventorycount.repository.CountSessionRepository
import com.lhrc.inventorycount.repository.RoomRepository
import kotlinx.coroutines.launch
import java.time.LocalDate

sealed class RoomSelectState {
    object Loading : RoomSelectState()
    object NoActiveSession : RoomSelectState()
    data class Ready(val session: CountSession, val rooms: List<RoomAssignment>) : RoomSelectState()
    data class Error(val message: String) : RoomSelectState()
}

class RoomSelectViewModel(private val restaurantId: String) : ViewModel() {

    private val sessionRepo = CountSessionRepository(restaurantId)
    private val roomRepo    = RoomRepository(restaurantId)

    private val _state = MutableLiveData<RoomSelectState>()
    val state: LiveData<RoomSelectState> = _state

    private val _claimResult = MutableLiveData<Result<Int>>()
    val claimResult: LiveData<Result<Int>> = _claimResult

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

    fun claimRoom(sessionId: Int, roomId: Int, userId: Int) {
        viewModelScope.launch {
            try {
                val assignmentId = roomRepo.claimRoom(sessionId, roomId, userId)
                _claimResult.value = Result.success(assignmentId)
            } catch (e: Exception) {
                _claimResult.value = Result.failure(e)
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

    fun adminReleaseRoom(assignmentId: Int, adminUserId: Int, reason: String) {
        viewModelScope.launch {
            try {
                roomRepo.adminReleaseRoom(assignmentId, adminUserId, reason)
                _actionResult.value = Result.success(Unit)
                load()
            } catch (e: Exception) {
                _actionResult.value = Result.failure(e)
            }
        }
    }
}
