package com.kartik.studentorganizer.feature.organization

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FactCheck
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.core.designsystem.component.Avatar
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.OrganizationAccount
import com.kartik.studentorganizer.core.model.OrganizationRole

/**
 * Student portal shell. Warm paper/gold identity, an approved-account summary
 * and the modules that will unlock from the auto-built course list in the next
 * phases. Tasks stay personal and remain on the existing Home tab in Self mode.
 */
@Composable
fun StudentShellScreen(
    account: OrganizationAccount,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    PortalShellScaffold(
        account = account,
        role = OrganizationRole.STUDENT,
        portalTitle = "Student portal",
        heroTitle = "Your studies, gathered in one nest.",
        heroSubtitle = "Once the administration office publishes your programme, " +
            "everything below builds itself from your enrolled subjects - no manual " +
            "course entry.",
        facts = listOf(
            "Roll number" to (account.rollNumber ?: "Assigned on approval"),
            "Account status" to "Approved and active",
        ),
        featuresTitle = "What your portal will hold",
        features = listOf(
            ShellFeature(
                icon = Icons.AutoMirrored.Rounded.MenuBook,
                title = "Courses",
                description = "Required subjects for your programme and semester are added automatically.",
            ),
            ShellFeature(
                icon = Icons.Rounded.QrCodeScanner,
                title = "Attendance",
                description = "Scan your teacher's live QR in class and see your own attendance record.",
            ),
            ShellFeature(
                icon = Icons.Rounded.EditNote,
                title = "Notes",
                description = "Read teacher broadcasts, keep private notes and accept notes shared by classmates.",
            ),
            ShellFeature(
                icon = Icons.Rounded.Timer,
                title = "Self-study",
                description = "Start a focus timer or log a session manually, then review progress and your heatmap.",
            ),
            ShellFeature(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Fees",
                description = "See fee heads, concessions and due dates, then download receipts.",
            ),
            ShellFeature(
                icon = Icons.Rounded.Notifications,
                title = "Notifications & polls",
                description = "Announcements and action-required polls from the institution arrive here.",
            ),
        ),
        onSignOut = onSignOut,
        onChangeMode = onChangeMode,
    )
}

/**
 * Faculty portal shell. Deep blue identity, sign-in only, with the teaching
 * workflows this portal will hold.
 */
@Composable
fun FacultyShellScreen(
    account: OrganizationAccount,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    PortalShellScaffold(
        account = account,
        role = OrganizationRole.TEACHER,
        portalTitle = "Faculty portal",
        heroTitle = "Your teaching day, in one place.",
        heroSubtitle = "Your assigned classes, attendance sessions and staff tools appear " +
            "here as the administration office sets up subjects and timetables.",
        facts = listOf(
            "Employee ID" to (account.employeeId ?: "Not recorded yet"),
            "Account status" to "Approved and active",
        ),
        featuresTitle = "What your portal will hold",
        features = listOf(
            ShellFeature(
                icon = Icons.Rounded.CalendarMonth,
                title = "Today & classes",
                description = "Your assigned classes and today's timetable show up here.",
            ),
            ShellFeature(
                icon = Icons.Rounded.QrCodeScanner,
                title = "QR attendance",
                description = "Start a session for an assigned class and show the rotating QR on your phone.",
            ),
            ShellFeature(
                icon = Icons.Rounded.EditNote,
                title = "Notes broadcast",
                description = "Share notes with students of your assigned subjects or the class you mentor.",
            ),
            ShellFeature(
                icon = Icons.Rounded.EventAvailable,
                title = "Staff attendance",
                description = "Punch in and out each day and review your worked time.",
            ),
            ShellFeature(
                icon = Icons.Rounded.EventBusy,
                title = "Leave requests",
                description = "Request leave with documents and follow the approval status.",
            ),
            ShellFeature(
                icon = Icons.Rounded.Campaign,
                title = "Announcements & polls",
                description = "Broadcast updates to your assigned students and respond to institution polls.",
            ),
        ),
        onSignOut = onSignOut,
        onChangeMode = onChangeMode,
    )
}

/**
 * Administration portal shell. Plum identity for office staff and
 * administrators; lists the institution-wide tools that follow in later phases.
 */
@Composable
fun AdministrationShellScreen(
    account: OrganizationAccount,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    PortalShellScaffold(
        account = account,
        role = OrganizationRole.ADMIN,
        portalTitle = "Administration portal",
        heroTitle = "Run the institution from your pocket.",
        heroSubtitle = "Approve people, shape academics and keep everyone informed. " +
            "The setup tools for this portal are the next phase of ClassNest.",
        facts = listOf(
            "Account status" to "Approved and active",
            "Portal" to "Administration",
        ),
        featuresTitle = "What your portal will hold",
        features = listOf(
            ShellFeature(
                icon = Icons.Rounded.HowToReg,
                title = "People & admissions",
                description = "Approve student registrations, provision staff accounts and raise admission enquiries.",
            ),
            ShellFeature(
                icon = Icons.Rounded.AccountTree,
                title = "Academics",
                description = "Define subjects and place them in semesters or classes; assign teachers and timetables.",
            ),
            ShellFeature(
                icon = Icons.AutoMirrored.Rounded.FactCheck,
                title = "Attendance oversight",
                description = "Monitor sessions, enter offline roll call and resolve reconciliation conflicts.",
            ),
            ShellFeature(
                icon = Icons.Rounded.Badge,
                title = "Staff & leave",
                description = "Manage staff records, punch logs and leave approvals.",
            ),
            ShellFeature(
                icon = Icons.Rounded.AccountBalanceWallet,
                title = "Fees",
                description = "Set fee heads and concessions, issue invoices and record receipts.",
            ),
            ShellFeature(
                icon = Icons.Rounded.Campaign,
                title = "Announcements & polls",
                description = "Message everyone, one role, a class or one person, and run polls.",
            ),
            ShellFeature(
                icon = Icons.Rounded.History,
                title = "Audit trail",
                description = "Every official action is recorded in an append-only log.",
            ),
        ),
        onSignOut = onSignOut,
        onChangeMode = onChangeMode,
    )
}

private data class ShellFeature(
    val icon: ImageVector,
    val title: String,
    val description: String,
)

@Composable
private fun PortalShellScaffold(
    account: OrganizationAccount,
    role: OrganizationRole,
    portalTitle: String,
    heroTitle: String,
    heroSubtitle: String,
    facts: List<Pair<String, String>>,
    featuresTitle: String,
    features: List<ShellFeature>,
    onSignOut: () -> Unit,
    onChangeMode: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val palette = portalPalette(role)
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmChangeMode by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PortalMark(role = role, size = 46.dp, iconSize = 23.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    PortalEyebrow(
                        text = "ORGANIZATION MODE",
                        role = role,
                    )
                    Text(
                        text = portalTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }
        }

        item {
            GlassCard(contentPadding = PaddingValues(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(name = account.name.ifBlank { role.portalName }, size = 60.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Welcome,",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = account.name.ifBlank { role.portalName },
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = account.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.container)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = palette.onContainer,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Institution account - approved and active",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onContainer,
                    )
                }

                Spacer(Modifier.height(14.dp))
                facts.forEachIndexed { index, (label, value) ->
                    if (index > 0) {
                        HorizontalDivider(
                            color = colors.glassBorder,
                            modifier = Modifier.padding(vertical = 10.dp),
                        )
                    }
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
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = heroTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = heroSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SectionHeader(title = featuresTitle)
        }

        item {
            GlassCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                features.forEachIndexed { index, feature ->
                    ShellFeatureRow(feature = feature, role = role)
                    if (index != features.lastIndex) {
                        HorizontalDivider(
                            color = colors.glassBorder,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                }
            }
        }

        item {
            SectionHeader(title = "App mode")
        }

        item {
            GlassCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Organization mode is active. Self mode on this device keeps " +
                        "its own local account and data, separate from this portal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { confirmChangeMode = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.glassBorder),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Switch app mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { confirmSignOut = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.danger),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Sign out",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        item {
            Text(
                text = "ClassNest - Organization mode - $portalTitle",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = {
                Text(
                    text = "Sign out?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "You'll be signed out of the ${role.portalName} portal and " +
                        "returned to the portal chooser. You'll need your email and " +
                        "password to sign back in.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmSignOut = false
                        onSignOut()
                    },
                ) {
                    Text(text = "Sign out", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) {
                    Text(text = "Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }

    if (confirmChangeMode) {
        AlertDialog(
            onDismissRequest = { confirmChangeMode = false },
            title = {
                Text(
                    text = "Switch app mode?",
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = "Changing to Self mode signs you out of the ${role.portalName} " +
                        "portal. Your Self-mode data on this device stays untouched, and " +
                        "you can return to Organization mode later.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmChangeMode = false
                        onChangeMode()
                    },
                ) {
                    Text(text = "Change mode", color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmChangeMode = false }) {
                    Text(text = "Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun ShellFeatureRow(
    feature: ShellFeature,
    role: OrganizationRole,
) {
    val palette = portalPalette(role)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = feature.icon,
                contentDescription = null,
                tint = palette.onContainer,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = feature.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Coming next",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.container)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = feature.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
