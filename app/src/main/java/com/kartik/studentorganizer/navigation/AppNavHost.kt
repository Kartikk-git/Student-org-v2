package com.kartik.studentorganizer.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kartik.studentorganizer.AppContainer
import com.kartik.studentorganizer.core.model.AppMode
import com.kartik.studentorganizer.core.model.OrganizationRole
import com.kartik.studentorganizer.core.util.MotionPrefs
import com.kartik.studentorganizer.feature.auth.AuthScreen
import com.kartik.studentorganizer.feature.auth.AuthViewModel
import com.kartik.studentorganizer.feature.main.MainScreen
import com.kartik.studentorganizer.feature.onboarding.OnboardingScreen
import com.kartik.studentorganizer.feature.organization.AdministrationLoginScreen
import com.kartik.studentorganizer.feature.organization.AdministrationShellScreen
import com.kartik.studentorganizer.feature.organization.FacultyLoginScreen
import com.kartik.studentorganizer.feature.organization.FacultyShellScreen
import com.kartik.studentorganizer.feature.organization.ModeChoiceScreen
import com.kartik.studentorganizer.feature.organization.NewPasswordScreen
import com.kartik.studentorganizer.feature.organization.OrganizationAuthViewModel
import com.kartik.studentorganizer.feature.organization.OrganizationGateRoute
import com.kartik.studentorganizer.feature.organization.OrganizationGateScreen
import com.kartik.studentorganizer.feature.organization.OrganizationGateUiState
import com.kartik.studentorganizer.feature.organization.OrganizationGateViewModel
import com.kartik.studentorganizer.feature.organization.OrganizationPasswordResetViewModel
import com.kartik.studentorganizer.feature.organization.RoleChoiceScreen
import com.kartik.studentorganizer.feature.organization.StudentLoginScreen
import com.kartik.studentorganizer.feature.organization.StudentShellScreen
import com.kartik.studentorganizer.feature.profile.ProfileScreen
import com.kartik.studentorganizer.feature.setup.ProfileSetupScreen
import com.kartik.studentorganizer.feature.setup.ProfileSetupViewModel
import com.kartik.studentorganizer.feature.splash.SplashScreen
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private fun shellRouteFor(role: OrganizationRole): String = when (role) {
    OrganizationRole.STUDENT -> Routes.StudentShell
    OrganizationRole.TEACHER -> Routes.FacultyShell
    OrganizationRole.ADMIN -> Routes.AdministrationShell
}

private fun loginRouteFor(role: OrganizationRole): String = when (role) {
    OrganizationRole.STUDENT -> Routes.StudentLogin
    OrganizationRole.TEACHER -> Routes.FacultyLogin
    OrganizationRole.ADMIN -> Routes.AdministrationLogin
}

@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val preferences = container.preferences

    val displayName by preferences.displayName.collectAsStateWithLifecycle()
    val email by preferences.email.collectAsStateWithLifecycle()
    val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
    val userId by preferences.userId.collectAsStateWithLifecycle()
    val appMode by preferences.appMode.collectAsStateWithLifecycle()
    val passwordRecovery by container.passwordRecovery.collectAsStateWithLifecycle()
    val authLinkNotice by container.authLinkNotice.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }
    val enterMillis = if (reducedMotion) 0 else 260
    val exitMillis = if (reducedMotion) 0 else 180

    /** Resets the whole back stack to [route], so Back never re-enters a stale shell. */
    fun clearTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    /** Entry screen for Self mode: local login, profile setup or the local home. */
    suspend fun selfEntryDestination(): String {
        if (!preferences.isLoggedIn.value) return Routes.Auth
        val id = preferences.userId.value
        return if (container.profileRepository.hasProfile(id)) {
            Routes.Main
        } else {
            Routes.profileSetup(editing = false)
        }
    }

    /**
     * Where "not now" goes while the mode chooser is open: staying in the
     * current mode returns to that mode's entry screen (Self restores the
     * local session; Organization re-runs the gate).
     */
    suspend fun stayInCurrentModeDestination(): String = when (preferences.appMode.value) {
        AppMode.ORGANIZATION -> Routes.OrganizationGate
        AppMode.SELF -> selfEntryDestination()
        null -> Routes.ModeChoice
    }

    fun chooseMode(mode: AppMode) {
        scope.launch {
            // Leaving Organization: end the Supabase session first. This is the
            // only place Self mode can trigger a sign-out, and only while the
            // stored mode is still Organization. In Self mode (or right after
            // onboarding) no Supabase client is touched.
            container.clearAuthLinkNotice()
            if (mode == AppMode.SELF) container.clearPasswordRecovery()
            if (preferences.appMode.value == AppMode.ORGANIZATION && mode == AppMode.SELF) {
                container.organizationAuthRepository.signOut()
            }
            preferences.setAppMode(mode)
            when (mode) {
                AppMode.SELF -> clearTo(selfEntryDestination())
                AppMode.ORGANIZATION -> clearTo(Routes.RoleChoice)
            }
        }
    }

    // A password-recovery redirect can arrive on cold start, while the splash
    // is up, or as onNewIntent while Organization screens are already showing.
    LaunchedEffect(passwordRecovery, appMode) {
        if (passwordRecovery && appMode == AppMode.ORGANIZATION) {
            clearTo(Routes.NewPassword)
        }
    }

    // An expired/used reset link lands on the portal chooser with an explanation
    // instead of crashing (the link is validated before its session is imported).
    LaunchedEffect(authLinkNotice, appMode) {
        if (authLinkNotice != null && appMode == AppMode.ORGANIZATION) {
            clearTo(Routes.RoleChoice)
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.Splash,
        modifier = Modifier.fillMaxSize(),
        enterTransition = { fadeIn(animationSpec = tween(enterMillis)) },
        exitTransition = { fadeOut(animationSpec = tween(exitMillis)) },
        popEnterTransition = { fadeIn(animationSpec = tween(enterMillis)) },
        popExitTransition = { fadeOut(animationSpec = tween(exitMillis)) },
    ) {
        composable(Routes.Splash) {
            SplashScreen(
                onFinished = {
                    val mode = preferences.appMode.value
                    val destination = when {
                        !preferences.onboardingCompleted.value -> Routes.Onboarding

                        // Finished onboarding after modes existed but never chose.
                        mode == null -> Routes.ModeChoice

                        mode == AppMode.SELF -> {
                            // Validate the stored local session before Self opens.
                            // A removed account is signed out here.
                            container.authRepository.revalidateSession()
                            selfEntryDestination()
                        }

                        // A deep link that finished validating while the splash
                        // was still showing decides where Organization mode opens.
                        passwordRecovery -> Routes.NewPassword
                        authLinkNotice != null -> Routes.RoleChoice

                        else -> Routes.OrganizationGate
                    }
                    navController.navigate(destination) {
                        popUpTo(Routes.Splash) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.Onboarding) {
            OnboardingScreen(
                onFinished = {
                    // Marks onboarding complete and clears the mode marker so the
                    // chooser is shown next, even if the process dies here.
                    preferences.completeOnboarding()
                    navController.navigate(Routes.ModeChoice) {
                        popUpTo(Routes.Onboarding) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.ModeChoice) {
            ModeChoiceScreen(
                currentMode = appMode,
                onSelectMode = ::chooseMode,
                onCancel = if (appMode != null) {
                    {
                        scope.launch {
                            clearTo(stayInCurrentModeDestination())
                        }
                    }
                } else {
                    null
                },
            )
        }

        // ------------------------------------------------------------------
        // Organization mode: portal chooser, three login screens, gate, shells
        // ------------------------------------------------------------------

        composable(Routes.RoleChoice) {
            RoleChoiceScreen(
                notice = authLinkNotice,
                onSelectRole = { role ->
                    container.clearAuthLinkNotice()
                    navController.navigate(loginRouteFor(role))
                },
                onBack = {
                    container.clearAuthLinkNotice()
                    navController.navigate(Routes.ModeChoice) {
                        popUpTo(Routes.RoleChoice) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.StudentLogin) {
            val authViewModel: OrganizationAuthViewModel = viewModel(
                factory = OrganizationAuthViewModel.factory(
                    expectedRole = OrganizationRole.STUDENT,
                    repository = container.organizationAuthRepository,
                ),
            )
            StudentLoginScreen(
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onAuthenticated = { clearTo(Routes.OrganizationGate) },
            )
        }

        composable(Routes.FacultyLogin) {
            val authViewModel: OrganizationAuthViewModel = viewModel(
                factory = OrganizationAuthViewModel.factory(
                    expectedRole = OrganizationRole.TEACHER,
                    repository = container.organizationAuthRepository,
                ),
            )
            FacultyLoginScreen(
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onAuthenticated = { clearTo(Routes.OrganizationGate) },
            )
        }

        composable(Routes.AdministrationLogin) {
            val authViewModel: OrganizationAuthViewModel = viewModel(
                factory = OrganizationAuthViewModel.factory(
                    expectedRole = OrganizationRole.ADMIN,
                    repository = container.organizationAuthRepository,
                ),
            )
            AdministrationLoginScreen(
                viewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onAuthenticated = { clearTo(Routes.OrganizationGate) },
            )
        }

        composable(Routes.OrganizationGate) {
            val gateViewModel: OrganizationGateViewModel = viewModel(
                factory = OrganizationGateViewModel.factory(
                    repository = container.organizationAuthRepository,
                ),
            )
            val gateState by gateViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(gateState) {
                when (val state = gateState) {
                    is OrganizationGateUiState.Active ->
                        clearTo(shellRouteFor(state.account.role))

                    OrganizationGateUiState.SignedOut ->
                        clearTo(Routes.RoleChoice)

                    else -> Unit
                }
            }

            OrganizationGateScreen(
                state = gateState,
                onRetry = gateViewModel::refresh,
                onSignOut = gateViewModel::signOut,
                onChangeMode = { clearTo(Routes.ModeChoice) },
            )
        }

        composable(Routes.NewPassword) {
            val resetViewModel: OrganizationPasswordResetViewModel = viewModel(
                factory = OrganizationPasswordResetViewModel.factory(
                    repository = container.organizationAuthRepository,
                ),
            )
            NewPasswordScreen(
                viewModel = resetViewModel,
                onDone = {
                    container.clearPasswordRecovery()
                    clearTo(Routes.OrganizationGate)
                },
                onCancel = {
                    scope.launch {
                        container.organizationAuthRepository.signOut()
                        container.clearPasswordRecovery()
                        clearTo(Routes.RoleChoice)
                    }
                },
            )
        }

        composable(Routes.StudentShell) {
            val sessionViewModel: OrganizationGateViewModel = viewModel(
                factory = OrganizationGateViewModel.factory(
                    repository = container.organizationAuthRepository,
                    expectedRole = OrganizationRole.STUDENT,
                ),
            )
            OrganizationGateRoute(
                viewModel = sessionViewModel,
                onActive = { account ->
                    StudentShellScreen(
                        account = account,
                        onSignOut = sessionViewModel::signOut,
                        onChangeMode = { clearTo(Routes.ModeChoice) },
                    )
                },
                onSignedOut = { clearTo(Routes.RoleChoice) },
                onChangeMode = { clearTo(Routes.ModeChoice) },
            )
        }

        composable(Routes.FacultyShell) {
            val sessionViewModel: OrganizationGateViewModel = viewModel(
                factory = OrganizationGateViewModel.factory(
                    repository = container.organizationAuthRepository,
                    expectedRole = OrganizationRole.TEACHER,
                ),
            )
            OrganizationGateRoute(
                viewModel = sessionViewModel,
                onActive = { account ->
                    FacultyShellScreen(
                        account = account,
                        onSignOut = sessionViewModel::signOut,
                        onChangeMode = { clearTo(Routes.ModeChoice) },
                    )
                },
                onSignedOut = { clearTo(Routes.RoleChoice) },
                onChangeMode = { clearTo(Routes.ModeChoice) },
            )
        }

        composable(Routes.AdministrationShell) {
            val sessionViewModel: OrganizationGateViewModel = viewModel(
                factory = OrganizationGateViewModel.factory(
                    repository = container.organizationAuthRepository,
                    expectedRole = OrganizationRole.ADMIN,
                ),
            )
            OrganizationGateRoute(
                viewModel = sessionViewModel,
                onActive = { account ->
                    AdministrationShellScreen(
                        account = account,
                        onSignOut = sessionViewModel::signOut,
                        onChangeMode = { clearTo(Routes.ModeChoice) },
                    )
                },
                onSignedOut = { clearTo(Routes.RoleChoice) },
                onChangeMode = { clearTo(Routes.ModeChoice) },
            )
        }

        // ------------------------------------------------------------------
        // Self mode: original local-only flow (no Supabase calls anywhere here)
        // ------------------------------------------------------------------

        composable(Routes.Auth) {
            val authViewModel: AuthViewModel = viewModel(
                factory = AuthViewModel.factory(container.authRepository),
            )
            AuthScreen(
                viewModel = authViewModel,
                onAuthenticated = { signedInId, _, _ ->
                    scope.launch {
                        val destination = if (
                            container.profileRepository.hasProfile(signedInId)
                        ) {
                            Routes.Main
                        } else {
                            Routes.profileSetup(editing = false)
                        }
                        navController.navigate(destination) {
                            popUpTo(Routes.Auth) { inclusive = true }
                        }
                    }
                },
            )
        }

        composable(
            route = Routes.ProfileSetup,
            arguments = listOf(
                navArgument("editing") {
                    type = NavType.BoolType
                    defaultValue = false
                },
            ),
        ) { entry ->
            val editing = entry.arguments?.getBoolean("editing") ?: false
            val setupViewModel: ProfileSetupViewModel = viewModel(
                factory = ProfileSetupViewModel.factory(
                    profiles = container.profileRepository,
                    users = container.userRepository,
                    preferences = preferences,
                    editing = editing,
                ),
            )

            ProfileSetupScreen(
                viewModel = setupViewModel,
                onFinished = {
                    if (editing) {
                        navController.popBackStack()
                    } else {
                        navController.navigate(Routes.Main) {
                            popUpTo(navController.graph.id) { inclusive = true }
                        }
                    }
                },
                onCancel = { navController.popBackStack() },
                onSignOut = {
                    container.authRepository.signOut()
                    navController.navigate(Routes.Auth) {
                        popUpTo(navController.graph.id) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.Main) {
            MainScreen(
                displayName = displayName.ifBlank { "Student" },
                organizerRepository = container.organizerRepository,
                noteAttachments = container.noteAttachmentStore,
                reminderScheduler = container.reminderScheduler,
                onOpenProfile = { navController.navigate(Routes.Profile) },
            )
        }

        composable(Routes.Profile) {
            val profileFlow = remember(userId) {
                if (userId > 0L) {
                    container.profileRepository.observe(userId)
                } else {
                    flowOf(null)
                }
            }
            val profile by profileFlow.collectAsStateWithLifecycle(initialValue = null)

            ProfileScreen(
                name = displayName,
                email = email,
                profile = profile,
                themeMode = themeMode,
                preferences = preferences,
                reminderScheduler = container.reminderScheduler,
                onThemeModeChange = preferences::setThemeMode,
                onEditDetails = {
                    navController.navigate(Routes.profileSetup(editing = true))
                },
                onChangeMode = { clearTo(Routes.ModeChoice) },
                onBack = { navController.popBackStack() },
                onSignOut = {
                    container.authRepository.signOut()
                    navController.navigate(Routes.Auth) {
                        popUpTo(Routes.Main) { inclusive = true }
                    }
                },
            )
        }
    }
}
