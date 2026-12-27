package com.kartik.studentorganizer.feature.organization

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.theme.PortalPalette
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.model.OrganizationRole
import com.kartik.studentorganizer.core.util.MotionPrefs
import com.kartik.studentorganizer.core.util.rememberHaptics

/**
 * Student portal login: warm paper/gold identity, sign in + create account
 * (which always lands in PENDING approval) + forgot password.
 */
@Composable
fun StudentLoginScreen(
    viewModel: OrganizationAuthViewModel,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    PortalAuthForm(
        viewModel = viewModel,
        role = OrganizationRole.STUDENT,
        eyebrow = "STUDENT PORTAL",
        portalName = "Student portal",
        signIn = PortalFormCopy(
            title = "Student sign in",
            subtitle = "Welcome back. Sign in to check your approval status or open your student portal.",
            footerNote = "New here? Choose Create account above. Every student account needs " +
                "administrator approval before courses, attendance or fees unlock.",
            actionLabel = "Sign in",
        ),
        register = PortalFormCopy(
            title = "Create your student account",
            subtitle = "Register with your institution email. An administrator approves every " +
                "new student before the portal opens.",
            footerNote = "Your registration goes to the administration office. Until it's " +
                "approved you'll only see a waiting screen - no institution data is visible.",
            actionLabel = "Create account",
        ),
        onBack = onBack,
        onAuthenticated = onAuthenticated,
    )
}

/**
 * Faculty portal login: deep blue identity, sign-in only. Teacher accounts are
 * provisioned by the institution, so no register tab or link is offered.
 */
@Composable
fun FacultyLoginScreen(
    viewModel: OrganizationAuthViewModel,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    PortalAuthForm(
        viewModel = viewModel,
        role = OrganizationRole.TEACHER,
        eyebrow = "FACULTY PORTAL",
        portalName = "Faculty portal",
        signIn = PortalFormCopy(
            title = "Faculty sign in",
            subtitle = "For teachers and class mentors. Start attendance sessions, share " +
                "notes and manage your teaching day.",
            footerNote = "Faculty accounts are created by the administration office. " +
                "There is no self-registration for teachers.",
            actionLabel = "Sign in",
        ),
        register = null,
        onBack = onBack,
        onAuthenticated = onAuthenticated,
    )
}

/**
 * Administration portal login: plum identity, sign-in only. Admin accounts are
 * bootstrapped or provisioned by the institution, never self-registered.
 */
@Composable
fun AdministrationLoginScreen(
    viewModel: OrganizationAuthViewModel,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    PortalAuthForm(
        viewModel = viewModel,
        role = OrganizationRole.ADMIN,
        eyebrow = "ADMINISTRATION PORTAL",
        portalName = "Administration portal",
        signIn = PortalFormCopy(
            title = "Administration sign in",
            subtitle = "For office staff and administrators. Manage people, admissions, " +
                "academics, fees and announcements.",
            footerNote = "Administrator accounts are provisioned by the institution. " +
                "There is no self-registration for administrators.",
            actionLabel = "Sign in",
        ),
        register = null,
        onBack = onBack,
        onAuthenticated = onAuthenticated,
    )
}

private data class PortalFormCopy(
    val title: String,
    val subtitle: String,
    val footerNote: String,
    val actionLabel: String,
)

@Composable
private fun PortalAuthForm(
    viewModel: OrganizationAuthViewModel,
    role: OrganizationRole,
    eyebrow: String,
    portalName: String,
    signIn: PortalFormCopy,
    register: PortalFormCopy?,
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val palette = portalPalette(role)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busy = state.isSubmitting
    val canRegister = register != null && state.canRegister
    val isRegister = canRegister && state.mode == PortalAuthMode.Register
    val copy = if (isRegister) register ?: signIn else signIn
    val fieldColors = portalFieldColors(role)
    val context = LocalContext.current
    val reducedMotion = remember { MotionPrefs.isReducedMotion(context) }

    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                PortalAuthEvent.Authenticated -> onAuthenticated()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrganizationBackButton(
                contentDescription = "Back to portal choice",
                onClick = onBack,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = "Choose another portal",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(2.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            PortalMark(role = role, size = 58.dp, iconSize = 29.dp)
            Spacer(Modifier.width(14.dp))
            Column {
                PortalEyebrow(text = eyebrow, role = role)
                Text(
                    text = portalName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        Text(
            text = copy.title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = copy.subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (canRegister) {
            PortalModeSwitcher(
                mode = state.mode,
                palette = palette,
                enabled = !busy,
                onModeChange = viewModel::setMode,
            )
        }

        AnimatedContent(
            targetState = isRegister,
            transitionSpec = {
                val duration = if (reducedMotion) 0 else 180
                fadeIn(animationSpec = tween(duration)) togetherWith
                    fadeOut(animationSpec = tween(if (reducedMotion) 0 else 110))
            },
            label = "portalAuthFields",
        ) { registerMode ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (registerMode) {
                    OutlinedTextField(
                        value = state.name,
                        onValueChange = viewModel::onNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        isError = state.nameError != null,
                        supportingText = state.nameError?.let { message ->
                            { Text(message) }
                        },
                        label = { Text("Full name") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null)
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                    )
                }

                OutlinedTextField(
                    value = state.email,
                    onValueChange = viewModel::onEmailChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    isError = state.emailError != null,
                    supportingText = state.emailError?.let { message ->
                        { Text(message) }
                    },
                    label = { Text("Email") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Email, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                )

                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    isError = state.passwordError != null,
                    supportingText = state.passwordError?.let { message ->
                        { Text(message) }
                    },
                    label = { Text("Password") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lock, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                },
                            )
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = fieldColors,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = if (registerMode) ImeAction.Next else ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { viewModel.submit() },
                    ),
                )

                if (registerMode) {
                    OutlinedTextField(
                        value = state.confirmPassword,
                        onValueChange = viewModel::onConfirmPasswordChange,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy,
                        isError = state.confirmPasswordError != null,
                        supportingText = state.confirmPasswordError?.let { message ->
                            { Text(message) }
                        },
                        label = { Text("Confirm password") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(onClick = { confirmVisible = !confirmVisible }) {
                                Icon(
                                    imageVector = if (confirmVisible) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    contentDescription = if (confirmVisible) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    },
                                )
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors,
                        visualTransformation = if (confirmVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submit() },
                        ),
                    )
                }
            }
        }

        // Messages: "check your email / sign in instead" from a previous attempt.
        state.infoMessage?.let { message ->
            PortalInfoBanner(message = message, palette = palette)
        }
        // Role mismatch, disabled/rejected account, network or validation failures
        // from the server. Shown as a prominent banner instead of a tiny caption.
        state.formError?.let { message ->
            PortalErrorBanner(message = message)
        }

        PortalPrimaryButton(
            text = when {
                busy && isRegister -> "Creating account..."
                busy -> "Signing in..."
                else -> copy.actionLabel
            },
            role = role,
            onClick = viewModel::submit,
            enabled = !busy,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        )

        if (!isRegister) {
            val haptics = rememberHaptics()
            TextButton(
                onClick = {
                    haptics.tap()
                    viewModel.sendPasswordReset()
                },
                enabled = !busy,
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(
                    text = "Forgot password?",
                    color = palette.accent,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        GlassCard(contentPadding = PaddingValues(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(17.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = copy.footerNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = "ClassNest - Organization mode",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 6.dp),
        )
    }
}

@Composable
private fun PortalModeSwitcher(
    mode: PortalAuthMode,
    palette: PortalPalette,
    enabled: Boolean,
    onModeChange: (PortalAuthMode) -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(colors.glass)
            .padding(4.dp),
    ) {
        PortalModeTab(
            label = "Sign in",
            selected = mode == PortalAuthMode.SignIn,
            palette = palette,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = {
                haptics.tap()
                onModeChange(PortalAuthMode.SignIn)
            },
        )
        PortalModeTab(
            label = "Create account",
            selected = mode == PortalAuthMode.Register,
            palette = palette,
            enabled = enabled,
            modifier = Modifier.weight(1f),
            onClick = {
                haptics.tap()
                onModeChange(PortalAuthMode.Register)
            },
        )
    }
}

@Composable
private fun PortalModeTab(
    label: String,
    selected: Boolean,
    palette: PortalPalette,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    // Only tint the selected pill: Color.Transparent.copy(alpha = 1f) would become opaque black.
    val background = if (selected) {
        palette.accent.copy(alpha = if (enabled) 1f else 0.6f)
    } else {
        Color.Transparent
    }
    val content = when {
        selected -> palette.onAccent.copy(alpha = if (enabled) 1f else 0.7f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(
            alpha = if (enabled) 1f else 0.6f,
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = content,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PortalInfoBanner(
    message: String,
    palette: PortalPalette,
) {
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
                .size(18.dp),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = palette.onContainer,
        )
    }
}

@Composable
internal fun PortalErrorBanner(message: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(scheme.errorContainer)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = scheme.onErrorContainer,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp),
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onErrorContainer,
        )
    }
}
