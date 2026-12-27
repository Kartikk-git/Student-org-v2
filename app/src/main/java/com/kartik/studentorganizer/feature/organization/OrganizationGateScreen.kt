package com.kartik.studentorganizer.feature.organization

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.OrganizationAccount
import com.kartik.studentorganizer.core.model.OrganizationAccountStatus
import com.kartik.studentorganizer.core.model.OrganizationRole

/**
 * Renders everything the Organization gate can be showing. `Active` and
 * `SignedOut` only flash a spinner here while the nav host dispatches them to
 * the matching shell or to the portal chooser.
 */
@Composable
fun OrganizationGateScreen(
    state: OrganizationGateUiState,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    when (state) {
        OrganizationGateUiState.Loading -> GateLoading("Checking your account...")
        OrganizationGateUiState.SignedOut -> GateLoading("Taking you to sign in...")
        OrganizationGateUiState.NotConfigured -> NotConfiguredContent(
            onRetry = onRetry,
            onChangeMode = onChangeMode,
        )
        is OrganizationGateUiState.Error -> ErrorContent(
            message = state.message,
            onRetry = onRetry,
            onChangeMode = onChangeMode,
        )
        is OrganizationGateUiState.Active -> GateLoading("Opening your portal...")
        is OrganizationGateUiState.PendingApproval -> PendingContent(
            account = state.account,
            onRetry = onRetry,
            onSignOut = onSignOut,
            onChangeMode = onChangeMode,
        )
        is OrganizationGateUiState.Blocked -> BlockedContent(
            state = state,
            onSignOut = onSignOut,
            onChangeMode = onChangeMode,
        )
    }
}

@Composable
private fun GateLoading(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.dp,
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun GatePage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content,
    )
}

@Composable
private fun BrandRow(subtitle: String) {
    val colors = MaterialTheme.organizerColors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(42.dp)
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
                modifier = Modifier.size(22.dp),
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
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun GateBadge(
    icon: ImageVector,
    tint: Color,
    container: Color,
    size: Dp = 68.dp,
    iconSize: Dp = 32.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun GateAccountCard(account: OrganizationAccount) {
    GlassCard(contentPadding = PaddingValues(16.dp)) {
        GateRow(label = "Name", value = account.name.ifBlank { "Not recorded" })
        Spacer(Modifier.height(10.dp))
        GateRow(label = "Email", value = account.email.ifBlank { "Not recorded" })
        Spacer(Modifier.height(10.dp))
        GateRow(label = "Role", value = account.role.portalName)
        Spacer(Modifier.height(10.dp))
        GateRow(label = "Status", value = account.statusLabel())
    }
}

@Composable
private fun GateRow(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.4f),
        )
    }
}

@Composable
private fun NotConfiguredContent(
    onRetry: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    GatePage {
        BrandRow(subtitle = "Organization mode")
        GateBadge(
            icon = Icons.Rounded.CloudOff,
            tint = colors.warning,
            container = colors.glassStrong,
        )
        Text(
            text = "Backend not connected",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "This build of ClassNest doesn't have the institution's Supabase " +
                "project configured yet, so Organization mode can't sign anyone in. " +
                "Self mode still works completely offline.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        GradientButton(
            text = "Open mode chooser",
            onClick = onChangeMode,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        )
        TextButton(
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Try again",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "Your network isn't the problem - this copy of the app has no " +
                "organization server configured.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ErrorContent(
    message: String,
    onRetry: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    GatePage {
        BrandRow(subtitle = "Organization mode")
        GateBadge(
            icon = Icons.Rounded.ErrorOutline,
            tint = colors.warning,
            container = colors.glassStrong,
        )
        Text(
            text = "Couldn't check your account",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(2.dp))
        GradientButton(
            text = "Try again",
            onClick = onRetry,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        )
        TextButton(
            onClick = onChangeMode,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Switch app mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PendingContent(
    account: OrganizationAccount,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val palette = portalPalette(OrganizationRole.STUDENT)
    GatePage {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PortalMark(role = OrganizationRole.STUDENT, size = 48.dp, iconSize = 24.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                PortalEyebrow(text = "STUDENT PORTAL", role = OrganizationRole.STUDENT)
                Text(
                    text = "Registration status",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        GateBadge(
            icon = Icons.Rounded.HourglassTop,
            tint = palette.onContainer,
            container = palette.container,
            size = 72.dp,
            iconSize = 34.dp,
        )
        Text(
            text = "Waiting for approval",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "Your student registration has been received. An administrator has " +
                "to review it before your portal opens.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        GateAccountCard(account = account)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.container)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = palette.onContainer,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(17.dp),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = "You're signed in only to this waiting screen. No courses, " +
                    "attendance, fees or notes are visible until approval.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.onContainer,
            )
        }

        Text(
            text = "What happens next",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 4.dp),
        )
        PortalBullet(
            text = "The administration office checks your details against institution student records.",
            tint = palette.accent,
        )
        PortalBullet(
            text = "If no matching record exists yet, they will contact you and raise an admission enquiry.",
            tint = palette.accent,
        )
        PortalBullet(
            text = "Once approved, your courses, timetable and fees appear here automatically.",
            tint = palette.accent,
        )

        Spacer(Modifier.height(4.dp))
        PortalPrimaryButton(
            text = "Check status again",
            role = OrganizationRole.STUDENT,
            onClick = onRetry,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onSignOut) {
                Text(
                    text = "Sign out",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onChangeMode) {
                Text(
                    text = "Switch app mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = "Approval is done by a person, so it can take a little while.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BlockedContent(
    state: OrganizationGateUiState.Blocked,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val icon: ImageVector = when (state.title) {
        "Wrong portal" -> Icons.Rounded.SwapHoriz
        "Account unavailable" -> Icons.Rounded.Lock
        else -> Icons.Rounded.Block
    }
    val tint = if (state.title == "Wrong portal") colors.warning else colors.danger

    GatePage {
        BrandRow(subtitle = "Organization mode")
        GateBadge(
            icon = icon,
            tint = tint,
            container = colors.glassStrong,
        )
        Text(
            text = state.title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = state.message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val account = state.account
        if (account != null) {
            GateAccountCard(account = account)
        }

        Text(
            text = if (state.title == "Wrong portal") {
                "Sign out, then choose the ${state.account?.role?.portalName ?: "right"} " +
                    "portal and sign in again. Your account itself is fine."
            } else {
                "If you think this is a mistake, contact your institution's " +
                    "administration office."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(4.dp))
        GradientButton(
            text = "Sign out",
            onClick = onSignOut,
            leadingIcon = Icons.AutoMirrored.Rounded.Logout,
        )
        TextButton(
            onClick = onChangeMode,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Switch app mode",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "No institution data is available from this screen.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun OrganizationAccount.statusLabel(): String = when {
    status == OrganizationAccountStatus.PENDING -> "Pending approval"
    status == OrganizationAccountStatus.REJECTED -> "Not approved"
    status == OrganizationAccountStatus.DISABLED || !active -> "Inactive"
    else -> "Active"
}
