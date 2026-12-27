package com.kartik.studentorganizer.feature.organization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.studentorganizer.core.model.OrganizationAccount

/**
 * Collects an [OrganizationGateViewModel] for a portal shell. Only an
 * `Active` account that passed the server check and the portal's role check
 * reaches [onActive]; every other state renders the shared gate/status UI
 * (pending, blocked, signed out, error, not configured) and signs out when the
 * state becomes `SignedOut`.
 */
@Composable
fun OrganizationGateRoute(
    viewModel: OrganizationGateViewModel,
    onActive: @Composable (OrganizationAccount) -> Unit,
    onSignedOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state) {
        if (state is OrganizationGateUiState.SignedOut) onSignedOut()
    }

    val active = state as? OrganizationGateUiState.Active
    if (active != null) {
        onActive(active.account)
    } else {
        OrganizationGateScreen(
            state = state,
            onRetry = viewModel::refresh,
            onSignOut = viewModel::signOut,
            onChangeMode = onChangeMode,
        )
    }
}
