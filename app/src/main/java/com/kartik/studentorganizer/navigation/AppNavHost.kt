package com.kartik.studentorganizer.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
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
import com.kartik.studentorganizer.core.util.MotionPrefs
import com.kartik.studentorganizer.feature.auth.AuthScreen
import com.kartik.studentorganizer.feature.auth.AuthViewModel
import com.kartik.studentorganizer.feature.main.MainScreen
import com.kartik.studentorganizer.feature.onboarding.OnboardingScreen
import com.kartik.studentorganizer.feature.profile.ProfileScreen
import com.kartik.studentorganizer.feature.setup.ProfileSetupScreen
import com.kartik.studentorganizer.feature.setup.ProfileSetupViewModel
import com.kartik.studentorganizer.feature.splash.SplashScreen
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun AppNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val preferences = container.preferences

    val displayName by preferences.displayName.collectAsStateWithLifecycle()
    val email by preferences.email.collectAsStateWithLifecycle()
    val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
    val userId by preferences.userId.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }
    val enterMillis = if (reducedMotion) 0 else 260
    val exitMillis = if (reducedMotion) 0 else 180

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
                    // Validate the stored session before the app opens. A removed
                    // account is signed out here.
                    container.authRepository.revalidateSession()

                    val destination = when {
                        !preferences.onboardingCompleted.value -> Routes.Onboarding
                        !preferences.isLoggedIn.value -> Routes.Auth
                        !container.profileRepository.hasProfile(preferences.userId.value) ->
                            Routes.profileSetup(editing = false)

                        else -> Routes.Main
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
                    preferences.completeOnboarding()
                    navController.navigate(Routes.Auth) {
                        popUpTo(Routes.Onboarding) { inclusive = true }
                    }
                }
            )
        }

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
