package com.kartik.studentorganizer.feature.main

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.util.MotionPrefs
import com.kartik.studentorganizer.core.designsystem.component.AnimatedBottomBar
import com.kartik.studentorganizer.core.designsystem.component.BottomBarItem
import com.kartik.studentorganizer.feature.assignments.AssignmentsScreen
import com.kartik.studentorganizer.feature.calendar.CalendarScreen
import com.kartik.studentorganizer.feature.courses.CoursesScreen
import com.kartik.studentorganizer.feature.home.HomeScreen
import com.kartik.studentorganizer.feature.notes.NotesScreen
import com.kartik.studentorganizer.navigation.TabRoutes
import kotlinx.coroutines.launch

private val bottomItems = listOf(
    BottomBarItem(TabRoutes.Home, "Home", Icons.Rounded.Home),
    BottomBarItem(TabRoutes.Courses, "Courses", Icons.AutoMirrored.Rounded.MenuBook),
    BottomBarItem(TabRoutes.Notes, "Notes", Icons.Rounded.EditNote),
    BottomBarItem(TabRoutes.Calendar, "Calendar", Icons.Rounded.CalendarMonth),
    BottomBarItem(TabRoutes.Assignments, "Tasks", Icons.AutoMirrored.Rounded.Assignment),
)

@Composable
fun MainScreen(
    displayName: String,
    organizerRepository: OrganizerRepository,
    noteAttachments: NoteAttachmentStore,
    reminderScheduler: ReminderScheduler,
    onOpenProfile: () -> Unit,
) {
    val tabController = rememberNavController()
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val backStackEntry by tabController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showMessage: (String) -> Unit = remember(scope, snackbarHostState) {
        { message ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    fun openTab(route: String): () -> Unit = {
        tabController.navigate(route) {
            popUpTo(TabRoutes.Home) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openCourses: () -> Unit = remember(tabController) { openTab(TabRoutes.Courses) }
    val openTasks: () -> Unit = remember(tabController) { openTab(TabRoutes.Assignments) }
    val openCalendar: () -> Unit = remember(tabController) { openTab(TabRoutes.Calendar) }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            AnimatedBottomBar(
                items = bottomItems,
                currentRoute = currentRoute,
                onSelect = { item ->
                    tabController.navigate(item.route) {
                        popUpTo(TabRoutes.Home) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        },
    ) { innerPadding ->
        NavHost(
            navController = tabController,
            startDestination = TabRoutes.Home,
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
            enterTransition = { fadeIn(animationSpec = tween(if (reducedMotion) 0 else 220)) },
            exitTransition = { fadeOut(animationSpec = tween(if (reducedMotion) 0 else 140)) },
        ) {
            composable(TabRoutes.Home) {
                HomeScreen(
                    displayName = displayName,
                    repository = organizerRepository,
                    onOpenProfile = onOpenProfile,
                    onOpenCourses = openCourses,
                    onOpenTasks = openTasks,
                    onOpenCalendar = openCalendar,
                )
            }
            composable(TabRoutes.Courses) {
                CoursesScreen(
                    repository = organizerRepository,
                    onMessage = showMessage,
                )
            }
            composable(TabRoutes.Notes) {
                NotesScreen(
                    repository = organizerRepository,
                    attachments = noteAttachments,
                    onMessage = showMessage,
                )
            }
            composable(TabRoutes.Calendar) {
                CalendarScreen(
                    repository = organizerRepository,
                    onMessage = showMessage,
                )
            }
            composable(TabRoutes.Assignments) {
                AssignmentsScreen(
                    repository = organizerRepository,
                    reminderScheduler = reminderScheduler,
                    onMessage = showMessage,
                )
            }
        }
    }
}
