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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.model.OrganizationRole

/**
 * UX-only portal chooser. The selection decides which login screen opens; the
 * server's `public.users.role` still has to match after sign-in.
 */
@Composable
fun RoleChoiceScreen(
    onSelectRole: (OrganizationRole) -> Unit,
    onBack: () -> Unit,
    notice: String? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrganizationBackButton(
                contentDescription = "Back to app mode",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "ORGANIZATION MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "Choose your portal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        notice?.let { message ->
            PortalErrorBanner(message = message)
        }

        Text(
            text = "Which one is yours?",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Pick the portal that matches your institution account. After you sign " +
                "in, ClassNest checks your role and status with the server - a wrong " +
                "choice is stopped there.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        RoleCard(
            role = OrganizationRole.TEACHER,
            title = "Teacher",
            label = "FACULTY PORTAL",
            description = "Start attendance sessions, share notes with your classes and " +
                "manage your teaching day.",
            onClick = { onSelectRole(OrganizationRole.TEACHER) },
        )
        RoleCard(
            role = OrganizationRole.STUDENT,
            title = "Student",
            label = "STUDENT PORTAL",
            description = "See your courses and attendance, share notes and track fees, " +
                "self-study and announcements.",
            onClick = { onSelectRole(OrganizationRole.STUDENT) },
        )
        RoleCard(
            role = OrganizationRole.ADMIN,
            title = "Other",
            label = "ADMINISTRATION",
            description = "For office staff and administrators - opens the Administration " +
                "portal for accounts, admissions, academics and fees.",
            onClick = { onSelectRole(OrganizationRole.ADMIN) },
        )

        Text(
            text = "Teacher and administrator accounts are created by the institution - " +
                "there is no self-registration for them. Students can create an account " +
                "and wait for administrator approval.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RoleCard(
    role: OrganizationRole,
    title: String,
    label: String,
    description: String,
    onClick: () -> Unit,
) {
    val palette = portalPalette(role)
    GlassCard(
        onClick = onClick,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.container),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = role.icon,
                    contentDescription = null,
                    tint = palette.onContainer,
                    modifier = Modifier.size(25.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    letterSpacing = 1.2.sp,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
