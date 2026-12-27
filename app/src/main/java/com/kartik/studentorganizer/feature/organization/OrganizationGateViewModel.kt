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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface OrganizationGateUiState {
    data object Loading : OrganizationGateUiState
    data object NotConfigured : OrganizationGateUiState
    data object SignedOut : OrganizationGateUiState
    data class Active(val account: OrganizationAccount) : OrganizationGateUiState
    data class PendingApproval(val account: OrganizationAccount) : OrganizationGateUiState
    data class Blocked(
        val title: String,
        val message: String,
        val account: OrganizationAccount?,
    ) : OrganizationGateUiState

    data class Error(val message: String) : OrganizationGateUiState
}

/**
 * Single server-checked entry point for Organization mode. It is used after
 * sign-in, after process restore and from the pending screen's refresh button.
 */
class OrganizationGateViewModel(
    private val repository: OrganizationAuthRepository,
    private val expectedRole: OrganizationRole? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow<OrganizationGateUiState>(
        OrganizationGateUiState.Loading
    )
    val uiState: StateFlow<OrganizationGateUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        if (!repository.isConfigured) {
            _uiState.value = OrganizationGateUiState.NotConfigured
            return
        }
        _uiState.value = OrganizationGateUiState.Loading
        viewModelScope.launch {
            val account = try {
                repository.loadCurrentAccount()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: OrganizationAuthException) {
                _uiState.value = OrganizationGateUiState.Error(error.userMessage)
                return@launch
            } catch (_: Exception) {
                _uiState.value = OrganizationGateUiState.Error(
                    "Couldn't check your account right now. Please try again."
                )
                return@launch
            }

            if (account == null) {
                _uiState.value = OrganizationGateUiState.SignedOut
                return@launch
            }

            _uiState.value = when (
                val gate = OrganizationAccessPolicy.evaluate(account, expectedRole)
            ) {
                is OrganizationGate.Active ->
                    OrganizationGateUiState.Active(account)

                is OrganizationGate.PendingApproval ->
                    OrganizationGateUiState.PendingApproval(account)

                OrganizationGate.MissingAccount ->
                    OrganizationGateUiState.SignedOut

                is OrganizationGate.Rejected -> OrganizationGateUiState.Blocked(
                    title = "Registration not approved",
                    message = OrganizationAccessPolicy.blockedMessage(gate),
                    account = account,
                )

                is OrganizationGate.Disabled -> OrganizationGateUiState.Blocked(
                    title = "Account unavailable",
                    message = OrganizationAccessPolicy.blockedMessage(gate),
                    account = account,
                )

                is OrganizationGate.WrongPortal -> OrganizationGateUiState.Blocked(
                    title = "Wrong portal",
                    message = OrganizationAccessPolicy.blockedMessage(gate),
                    account = account,
                )
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.value = OrganizationGateUiState.SignedOut
        }
    }

    companion object {
        /**
         * @param expectedRole `null` for the entry gate (route by server role);
         * pass a role when guarding a specific portal shell so a restored back
         * stack still rejects a mismatched account.
         */
        fun factory(
            repository: OrganizationAuthRepository,
            expectedRole: OrganizationRole? = null,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { OrganizationGateViewModel(repository, expectedRole) }
        }
    }
}
