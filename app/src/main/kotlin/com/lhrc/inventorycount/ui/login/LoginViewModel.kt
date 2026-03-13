package com.lhrc.inventorycount.ui.login

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lhrc.inventorycount.model.User
import com.lhrc.inventorycount.repository.AuthRepository
import kotlinx.coroutines.launch

sealed class LoginState {
    object Idle : LoginState()
    object Loading : LoginState()
    data class Success(val user: User) : LoginState()
    data class Error(val message: String) : LoginState()
}

class LoginViewModel(private val restaurantId: String) : ViewModel() {

    private val repo = AuthRepository(restaurantId)

    private val _state = MutableLiveData<LoginState>(LoginState.Idle)
    val state: LiveData<LoginState> = _state

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _state.value = LoginState.Error("Email and password are required")
            return
        }
        _state.value = LoginState.Loading
        viewModelScope.launch {
            try {
                val user = repo.login(email, password)
                _state.value = if (user != null) LoginState.Success(user)
                               else LoginState.Error("Invalid email or password")
            } catch (e: Exception) {
                _state.value = LoginState.Error("Connection error: ${e.message}")
            }
        }
    }
}
