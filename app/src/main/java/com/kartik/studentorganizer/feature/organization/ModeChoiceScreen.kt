package com.kartik.studentorganizer.feature.organization

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.AppMode

/**
 * Shown once after onboarding, and again whenever the user changes app mode
 * from Profile or a portal shell. No Supabase client is touched until the
 * Organization branch actually opens a portal.
 */
@Composable
fun ModeChoiceScreen(
    currentMode: AppMode?,
    onSelectMode: (AppMode) -> Unit,
    onCancel: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.organizerColors
    val studentPalette = colors.studentPortal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onCancel != null) {
                OrganizationBackButton(
                    contentDescription = "Cancel and keep current mode",
                    onClick = onCancel,
                )
                Spacer(Modifier.width(12.dp))
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(colors.gradientStart, colors.gradientEnd))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.School,
                    contentDescription = null,
                    tint = colors.onGradient,
                    modifier = Modifier.size(23.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "CLASSNEST",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "One app, two ways to use it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        Text(
            text = "Choose your mode.",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Organization connects you to your institution's portal. Self is a " +
                "private, manual organiser that never talks to a server. Your choice is " +
                "remembered and can be changed later.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ModeCard(
            icon = Icons.Rounded.Business,
            accent = colors.facultyPortal.accent,
            container = colors.facultyPortal.container,
            onContainer = colors.facultyPortal.onContainer,
            eyebrow = "FOR INSTITUTIONS",
            title = "Organization",
            summary = "For students, teachers and administrators at one institution.",
            bullets = listOf(
                "Sign in with an institution account verified by the server",
                "Courses appear automatically from your programme and semester",
                "Attendance, fees, shared notes and announcements in one place",
            ),
            onClick = { onSelectMode(AppMode.ORGANIZATION) },
        )

        ModeCard(
            icon = Icons.AutoMirrored.Rounded.MenuBook,
            accent = studentPalette.accent,
            container = studentPalette.container,
            onContainer = studentPalette.onContainer,
            eyebrow = "JUST FOR YOU",
            title = "Self",
            summary = "A local, manual study organiser for one person.",
            bullets = listOf(
                "Local account that stays on this device only",
                "No admin, no cloud sync, works without a connection",
                "You add courses, notes and attendance yourself",
            ),
            onClick = { onSelectMode(AppMode.SELF) },
        )

        if (currentMode != null) {
            val modeName = if (currentMode == AppMode.ORGANIZATION) "Organization" else "Self"
            Text(
                text = "You're currently in $modeName mode. Each mode keeps its own data; " +
                    "switching back later picks up where you left off.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(
                text = "You can change this later from Profile, under App mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ModeCard(
    icon: ImageVector,
    accent: Color,
    container: Color,
    onContainer: Color,
    eyebrow: String,
    title: String,
    summary: String,
    bullets: List<String>,
    onClick: () -> Unit,
) {
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = onContainer,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            bullets.forEach { bullet ->
                PortalBullet(text = bullet, tint = accent)
            }
        }
    }
}
