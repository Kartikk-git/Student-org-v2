package com.kartik.studentorganizer.feature.organization

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kartik.studentorganizer.core.data.repository.OrganizationAuthException
import com.kartik.studentorganizer.core.data.repository.OrganizationAuthRepository
import com.kartik.studentorganizer.core.model.OrganizationAccessPolicy
import com.kartik.studentorganizer.core.model.OrganizationAccount
import com.kartik.studentorganizer.core.model.OrganizationGate
import com.kartik.studentorganizer.core.model.OrganizationRole
import com.kartik.studentorganizer.feature.auth.AuthValidation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PortalAuthMode { SignIn, Register }

data class PortalAuthUiState(
    val expectedRole: OrganizationRole,
    val mode: PortalAuthMode = PortalAuthMode.SignIn,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val nameError: String? = null,
    val emailError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    val formError: String? = null,
    val infoMessage: String? = null,
    val isSubmitting: Boolean = false,
) {
    val canRegister: Boolean get() = expectedRole == OrganizationRole.STUDENT
}

sealed interface PortalAuthEvent {
    /** Auth succeeded and the account passed the portal's role/status checks. */
    data object Authenticated : PortalAuthEvent
}

/**
 * Shared login/sign-up plumbing for the three Organization portals. The portal
 * only sets [expectedRole] for presentation and pre-navigation checks; the role
 * that actually unlocks a shell always comes from `public.users`.
 */
class OrganizationAuthViewModel(
    private val expectedRole: OrganizationRole,
    private val repository: OrganizationAuthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PortalAuthUiState(expectedRole = expectedRole))
    val uiState: StateFlow<PortalAuthUiState> = _uiState.asStateFlow()

    private val _events = Channel<PortalAuthEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun setMode(mode: PortalAuthMode) {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (mode == PortalAuthMode.Register && !state.canRegister) return
        _uiState.update {
            it.copy(
                mode = mode,
                confirmPassword = "",
                nameError = null,
                passwordError = null,
                confirmPasswordError = null,
                formError = null,
                infoMessage = null,
            )
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, nameError = null, formError = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update {
            it.copy(email = value, emailError = null, formError = null, infoMessage = null)
        }
    }

    fun onPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                passwordError = null,
                confirmPasswordError = null,
                formError = null,
                infoMessage = null,
            )
        }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update {
            it.copy(
                confirmPassword = value,
                confirmPasswordError = null,
                formError = null,
                infoMessage = null,
            )
        }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isSubmitting) return
        if (!validate(state)) return

        _uiState.update { it.copy(isSubmitting = true, formError = null, infoMessage = null) }

        viewModelScope.launch {
            val account: OrganizationAccount? = try {
                when (state.mode) {
                    PortalAuthMode.SignIn ->
                        repository.signIn(state.email, state.password)

                    PortalAuthMode.Register ->
                        repository.registerStudent(
                            name = state.name,
                            email = state.email,
                            password = state.password,
                        )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: OrganizationAuthException) {
                if (error.suggestSignIn) {
                    _uiState.update {
                        it.copy(
                            mode = PortalAuthMode.SignIn,
                            password = "",
                            confirmPassword = "",
                            isSubmitting = false,
                            infoMessage = error.userMessage,
                            formError = null,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formError = error.userMessage,
                            infoMessage = null,
                        )
                    }
                }
                return@launch
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = "Something went wrong. Please try again.",
                        infoMessage = null,
                    )
                }
                return@launch
            }

            val gate = OrganizationAccessPolicy.evaluate(account, expectedRole)
            when (gate) {
                is OrganizationGate.Active,
                is OrganizationGate.PendingApproval -> {
                    _uiState.update { it.copy(isSubmitting = false, formError = null) }
                    _events.send(PortalAuthEvent.Authenticated)
                }

                else -> {
                    // A wrong portal, disabled account or missing record must not
                    // keep a live Supabase Auth session around.
                    repository.signOut()
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            formError = OrganizationAccessPolicy.blockedMessage(gate),
                            infoMessage = null,
                        )
                    }
                }
            }
        }
    }

    fun sendPasswordReset() {
        val state = _uiState.value
        if (state.isSubmitting) return
        val emailError = AuthValidation.emailError(state.email)
        if (emailError != null) {
            _uiState.update { it.copy(emailError = emailError, formError = null, infoMessage = null) }
            return
        }

        _uiState.update { it.copy(isSubmitting = true, formError = null, infoMessage = null) }
        viewModelScope.launch {
            try {
                repository.resetPassword(state.email)
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        infoMessage = "If an account exists for that email, " +
                            "a password reset link is on its way.",
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: OrganizationAuthException) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = error.userMessage,
                        infoMessage = null,
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        formError = "Couldn't send a reset link. Please try again.",
                        infoMessage = null,
                    )
                }
            }
        }
    }

    private fun validate(state: PortalAuthUiState): Boolean {
        val isRegister = state.mode == PortalAuthMode.Register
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
                infoMessage = null,
            )
        }
        return !hasErrors
    }

    companion object {
        fun factory(
            expectedRole: OrganizationRole,
            repository: OrganizationAuthRepository,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { OrganizationAuthViewModel(expectedRole, repository) }
        }
    }
}
