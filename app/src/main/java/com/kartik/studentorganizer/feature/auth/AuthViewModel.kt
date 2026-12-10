package com.kartik.studentorganizer.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.repository.AuthOutcome
import com.kartik.studentorganizer.core.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { SignIn, Register }

data class AuthUiState(
    val mode: AuthMode = AuthMode.SignIn,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val formError: String? = null,
    val isSubmitting: Boolean = false,
)

sealed interface AuthEvent {
    data class SignedIn(
        val userId: Long,
        val name: String,
        val email: String,
    ) : AuthEvent
}

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = Channel<AuthEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setMode(mode: AuthMode) {
        if (_uiState.value.isSubmitting) return
        _uiState.update {
            it.copy(
                mode = mode,
                nameError = null,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null, formError = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, formError = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                confirmPasswordError = null,
                formError = null,
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(confirmPassword = value, confirmPasswordError = null, formError = null)
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (!validate(state)) return

        _uiState.update { it.copy(isSubmitting = true, formError = null) }

        viewModelScope.launch {
            val outcome = try {
                when (state.mode) {
                    AuthMode.SignIn -> authRepository.login(state.email, state.password)
                    AuthMode.Register -> authRepository.register(
                        name = state.name,
                        email = state.email,
                        password = state.password,
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = "Something went wrong. Please try again.",
                    )
                }
                return@launch
            }

            when (outcome) {
                is AuthOutcome.Success -> {
                    _uiState.update { it.copy(isSubmitting = false) }
                    _events.send(
                        AuthEvent.SignedIn(
                            userId = outcome.user.id,
                            name = outcome.user.name,
                            email = outcome.user.email,
                        )
                    )
                }

                AuthOutcome.EmailTaken -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        emailError = "An account with this email already exists.",
                    )
                }

                AuthOutcome.InvalidCredentials -> _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = "Email or password is incorrect.",
                    )
                }
            }
        }
    }

    private fun validate(state: AuthUiState): Boolean {
        val isRegister = state.mode == AuthMode.Register
        val nameError = if (isRegister) AuthValidation.nameError(state.name) else null
        val emailError = AuthValidation.emailError(state.email)
        val passwordError = AuthValidation.passwordError(state.password)
        val confirmPasswordError = if (isRegister) {
            AuthValidation.confirmPasswordError(state.password, state.confirmPassword)
        } else {
            null
        }

        val hasErrors = listOfNotNull(
            nameError,
            emailError,
            passwordError,
            confirmPasswordError,
        ).isNotEmpty()

        _uiState.update {
            it.copy(
                nameError = nameError,
                emailError = emailError,
                passwordError = passwordError,
                confirmPasswordError = confirmPasswordError,
                formError = null,
            )
        }
        return !hasErrors
    }

    companion object {
        fun factory(authRepository: AuthRepository): ViewModelProvider.Factory =
            viewModelFactory {
                initializer { AuthViewModel(authRepository) }
            }
    }
}
