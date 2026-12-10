package com.kartik.studentorganizer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.studentorganizer.core.designsystem.component.AuroraBackground
import com.kartik.studentorganizer.core.designsystem.theme.StudentOrganizerTheme
import com.kartik.studentorganizer.navigation.AppNavHost

@Composable
fun StudentOrganizerRoot(container: AppContainer) {
    val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()

    StudentOrganizerTheme(themeMode = themeMode) {
        AuroraBackground {
            AppNavHost(container = container)
        }
    }
}
