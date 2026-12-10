package com.familytracker.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.familytracker.app.data.remote.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ProfileUiState(
    val fullName: String = "",
    val email: String = "",
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val error: String? = null,
)

class ProfileViewModel(
    private val authRepository: AuthRepository = AuthRepository(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            fullName = authRepository.currentUser?.displayName ?: "",
            email = authRepository.currentUser?.email ?: "",
        )
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun setFullName(value: String) {
        _uiState.value = _uiState.value.copy(fullName = value, error = null, isSaved = false)
    }

    fun save() {
        val name = _uiState.value.fullName.trim()
        if (name.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "Введите ФИО")
            return
        }
        _uiState.value = _uiState.value.copy(isSaving = true, error = null)
        viewModelScope.launch {
            try {
                authRepository.updateDisplayName(name)
                _uiState.value = _uiState.value.copy(fullName = name, isSaving = false, isSaved = true)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isSaving = false, error = e.message ?: "Не удалось сохранить")
            }
        }
    }
}
