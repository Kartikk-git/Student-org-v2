package com.kartik.studentorganizer.feature.organization

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors

/**
 * Opened when a `classnest://login-callback?...type=recovery` link arrives
 * while Organization mode is active. Saving calls Supabase Auth's updateUser;
 * the gate decides where the account may go next.
 */
@Composable
fun NewPasswordScreen(
    viewModel: OrganizationPasswordResetViewModel,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val scheme = MaterialTheme.colorScheme
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val busy = state.isSubmitting

    var newVisible by rememberSaveable { mutableStateOf(false) }
    var confirmVisible by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.glass,
        unfocusedContainerColor = colors.glass,
        disabledContainerColor = colors.glass,
        focusedBorderColor = scheme.primary,
        unfocusedBorderColor = colors.glassBorder,
        disabledBorderColor = colors.glassBorder,
        cursorColor = scheme.primary,
    )

    LaunchedEffect(state.isDone) {
        if (state.isDone) onDone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(colors.gradientStart, colors.gradientMiddle, colors.gradientEnd)
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.onGradient,
                    modifier = Modifier.size(27.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(
                    text = "PASSWORD RECOVERY",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "Organization mode",
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onBackground,
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        Text(
            text = "Choose a new password.",
            style = MaterialTheme.typography.displaySmall,
            color = scheme.onBackground,
        )
        Text(
            text = "Your reset link opened a secure session. Pick a password with at least " +
                "8 characters that you haven't used for this account before.",
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurfaceVariant,
        )

        OutlinedTextField(
            value = state.newPassword,
            onValueChange = viewModel::onNewPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            isError = state.newPasswordError != null,
            supportingText = state.newPasswordError?.let { message ->
                { Text(message) }
            },
            label = { Text("New password") },
            leadingIcon = {
                Icon(Icons.Rounded.Lock, contentDescription = null)
            },
            trailingIcon = {
                IconButton(onClick = { newVisible = !newVisible }) {
                    Icon(
                        imageVector = if (newVisible) {
                            Icons.Rounded.VisibilityOff
                        } else {
                            Icons.Rounded.Visibility
                        },
                        contentDescription = if (newVisible) {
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
            visualTransformation = if (newVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next,
            ),
        )

        OutlinedTextField(
            value = state.confirmPassword,
            onValueChange = viewModel::onConfirmPasswordChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy,
            isError = state.confirmPasswordError != null,
            supportingText = state.confirmPasswordError?.let { message ->
                { Text(message) }
            },
            label = { Text("Confirm new password") },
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

        state.formError?.let { message ->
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

        GradientButton(
            text = when {
                busy -> "Saving password..."
                else -> "Save new password"
            },
            onClick = viewModel::submit,
            enabled = !busy,
            leadingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
        )

        TextButton(
            onClick = onCancel,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "Cancel and sign out",
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
