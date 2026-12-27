package com.kartik.studentorganizer.feature.organization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.repository.OrganizationAuthException
import com.kartik.studentorganizer.core.data.repository.OrganizationAuthRepository
import com.kartik.studentorganizer.feature.auth.AuthValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewPasswordUiState(
    val newPassword: String = "",
    val confirmPassword: String = "",
    val newPasswordError: String? = null,
    val confirmPasswordError: String? = null,
    val formError: String? = null,
    val isSubmitting: Boolean = false,
    val isDone: Boolean = false,
)

/**
 * Finishes the password-recovery deep-link flow: the SDK already imported the
 * recovery session, so this screen only asks for the new password. It never
 * decides portal access - the Organization gate runs again after saving.
 */
class OrganizationPasswordResetViewModel(
    private val repository: OrganizationAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewPasswordUiState())
    val uiState: StateFlow<NewPasswordUiState> = _uiState.asStateFlow()

    fun onNewPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                newPassword = value,
                newPasswordError = null,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting || state.isDone) return

        val newPasswordError = AuthValidation.passwordError(state.newPassword)
        val confirmPasswordError = AuthValidation.confirmPasswordError(
            password = state.newPassword,
            confirm = state.confirmPassword,
        )
        if (newPasswordError != null || confirmPasswordError != null) {
            _uiState.update {
                it.copy(
                    newPasswordError = newPasswordError,
                    confirmPasswordError = confirmPasswordError,
                    formError = null,
                )
            }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, formError = null) }
        viewModelScope.launch {
            try {
                repository.updatePassword(state.newPassword)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        isDone = true,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: OrganizationAuthException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = error.userMessage,
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = "Couldn't update your password. Please try again.",
                    )
                }
            }
        }
    }

    companion object {
        fun factory(repository: OrganizationAuthRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { OrganizationPasswordResetViewModel(repository) }
            }
    }
}
