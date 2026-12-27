package com.kartik.studentorganizer.feature.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.rememberHaptics
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    viewModel: ProfileSetupViewModel,
    onFinished: () -> Unit,
    onCancel: () -> Unit,
    onSignOut: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { onFinished() }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = colors.glassBorder,
        cursorColor = MaterialTheme.colorScheme.primary,
    )
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(colors.gradientStart, colors.gradientEnd),
                        ),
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
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (state.isEditing) "STUDENT RECORD" else "CLASSNEST · SELF MODE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = if (state.isEditing) {
                        "Keep your details current"
                    } else {
                        "Set up your student profile"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (state.isEditing) {
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onCancel,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        StepProgress(current = state.step)
        Spacer(Modifier.height(18.dp))

        if (state.isLoading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            AnimatedContent(
                targetState = state.step,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                transitionSpec = {
                    val forward = targetState > initialState
                    if (forward) {
                        (slideInHorizontally(tween(240)) { it / 5 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(180)) { -it / 5 } + fadeOut(tween(120)))
                    } else {
                        (slideInHorizontally(tween(240)) { -it / 5 } + fadeIn(tween(200))) togetherWith
                            (slideOutHorizontally(tween(180)) { it / 5 } + fadeOut(tween(120)))
                    }
                },
                label = "setupStep",
            ) { step ->
                when (step) {
                    SetupSteps.Personal -> PersonalStep(
                        state = state,
                        fieldColors = fieldColors,
                        shape = shape,
                        onNameChange = viewModel::onNameChange,
                        onRollNumberChange = viewModel::onRollNumberChange,
                        onPickDate = { showDatePicker = true },
                    )

                    SetupSteps.Course -> CourseStep(
                        state = state,
                        fieldColors = fieldColors,
                        shape = shape,
                        onProgrammeChange = viewModel::onProgrammeChange,
                        onBranchChange = viewModel::onBranchChange,
                    )

                    SetupSteps.Academic -> AcademicStep(
                        state = state,
                        fieldColors = fieldColors,
                        shape = shape,
                        onYearChange = viewModel::onYearChange,
                        onSemesterChange = viewModel::onSemesterChange,
                        onSectionChange = viewModel::onSectionChange,
                    )

                    else -> ContactStep(
                        state = state,
                        fieldColors = fieldColors,
                        shape = shape,
                        onPhoneChange = viewModel::onPhoneChange,
                        onGuardianPhoneChange = viewModel::onGuardianPhoneChange,
                        onAddressChange = viewModel::onAddressChange,
                    )
                }
            }

            val formError = state.formError
            if (formError != null) {
                Text(
                    text = formError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.canGoBack) {
                    OutlinedButton(
                        onClick = viewModel::back,
                        modifier = Modifier.height(56.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Text(text = "Back")
                    }
                }
                GradientButton(
                    text = when {
                        state.isSaving -> "Saving…"
                        state.isLastStep && state.isEditing -> "Save details"
                        state.isLastStep -> "Finish setup"
                        else -> "Continue"
                    },
                    onClick = viewModel::continueStep,
                    modifier = Modifier.weight(1f),
                    enabled = !state.isSaving,
                    leadingIcon = if (state.isLastStep) {
                        Icons.Rounded.Check
                    } else {
                        Icons.AutoMirrored.Rounded.ArrowForward
                    },
                )
            }

            if (!state.isEditing && state.step == SetupSteps.Personal) {
                TextButton(
                    onClick = { confirmSignOut = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Use a different account",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val initial = state.dateOfBirth ?: remember {
            LocalDate.now().minusYears(18)
                .atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onDateOfBirthChange(pickerState.selectedDateMillis)
                        showDatePicker = false
                    },
                ) {
                    Text("Set date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            },
            colors = DatePickerDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
        ) {
            DatePicker(
                state = pickerState,
                title = null,
                headline = null,
                showModeToggle = false,
            )
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Use a different account?") },
            text = {
                Text(
                    "Your account and any saved data stay on this device. " +
                        "You'll be asked to finish your student details after signing back in.",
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
                    Text("Cancel")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
        )
    }
}

@Composable
private fun StepProgress(current: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SetupSteps.labels.forEachIndexed { index, label ->
            val active = index <= current
            val color by animateColorAsState(
                targetValue = if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                animationSpec = tween(220),
                label = "stepColor$index",
            )
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(color),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (index == current) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = if (index == current) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun StepScaffold(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

@Composable
private fun PersonalStep(
    state: ProfileSetupUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    shape: androidx.compose.ui.graphics.Shape,
    onNameChange: (String) -> Unit,
    onRollNumberChange: (String) -> Unit,
    onPickDate: () -> Unit,
) {
    StepScaffold(
        title = "Personal details",
        subtitle = "This is how you'll appear on class lists and your student ID.",
    ) {
        SetupTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = "Full name",
            placeholder = "Ada Lovelace",
            error = state.nameError,
            colors = fieldColors,
            shape = shape,
        )
        SetupTextField(
            value = state.rollNumber,
            onValueChange = onRollNumberChange,
            label = "Roll / enrollment number",
            placeholder = "CS22B1042",
            error = state.rollNumberError,
            colors = fieldColors,
            shape = shape,
            capitalization = KeyboardCapitalization.Characters,
        )
        DateOfBirthField(
            millis = state.dateOfBirth,
            error = state.dateOfBirthError,
            onClick = onPickDate,
        )
        NoteCard(
            text = "Your details stay on this device and are used only for your student record.",
        )
    }
}

@Composable
private fun CourseStep(
    state: ProfileSetupUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    shape: androidx.compose.ui.graphics.Shape,
    onProgrammeChange: (String) -> Unit,
    onBranchChange: (String) -> Unit,
) {
    StepScaffold(
        title = "Your course",
        subtitle = "The degree and department that your classes belong to.",
    ) {
        SetupTextField(
            value = state.programme,
            onValueChange = onProgrammeChange,
            label = "Course / programme",
            placeholder = "B.Tech",
            error = state.programmeError,
            colors = fieldColors,
            shape = shape,
        )
        SetupTextField(
            value = state.branch,
            onValueChange = onBranchChange,
            label = "Branch / department",
            placeholder = "Computer Science",
            error = state.branchError,
            colors = fieldColors,
            shape = shape,
        )
        NoteCard(
            text = "Teachers will use this to find your class once class lists are added.",
        )
    }
}

@Composable
private fun AcademicStep(
    state: ProfileSetupUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    shape: androidx.compose.ui.graphics.Shape,
    onYearChange: (Int) -> Unit,
    onSemesterChange: (Int) -> Unit,
    onSectionChange: (String) -> Unit,
) {
    StepScaffold(
        title = "Where you are now",
        subtitle = "This keeps timetables, attendance and fee records pointing at the right class.",
    ) {
        Text(
            text = "Current year",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        OptionGrid(
            options = SetupSteps.yearOptions,
            selected = state.year,
            onSelect = onYearChange,
        )
        if (state.yearError != null) {
            ErrorText(state.yearError)
        }

        Text(
            text = "Current semester",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        OptionGrid(
            options = SetupSteps.semesterOptions,
            selected = state.semester,
            onSelect = onSemesterChange,
        )
        if (state.semesterError != null) {
            ErrorText(state.semesterError)
        }

        SetupTextField(
            value = state.section,
            onValueChange = { onSectionChange(it.uppercase(Locale.ROOT)) },
            label = "Section",
            placeholder = "A",
            error = state.sectionError,
            colors = fieldColors,
            shape = shape,
            capitalization = KeyboardCapitalization.Characters,
        )
    }
}

@Composable
private fun ContactStep(
    state: ProfileSetupUiState,
    fieldColors: androidx.compose.material3.TextFieldColors,
    shape: androidx.compose.ui.graphics.Shape,
    onPhoneChange: (String) -> Unit,
    onGuardianPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
) {
    StepScaffold(
        title = "Contact details",
        subtitle = "Used for fee reminders and important announcements later.",
    ) {
        SetupTextField(
            value = state.phone,
            onValueChange = onPhoneChange,
            label = "Phone number",
            placeholder = "+91 98765 43210",
            error = state.phoneError,
            colors = fieldColors,
            shape = shape,
            keyboardType = KeyboardType.Phone,
        )
        SetupTextField(
            value = state.guardianPhone,
            onValueChange = onGuardianPhoneChange,
            label = "Guardian phone (optional)",
            placeholder = "+91 98765 43210",
            error = state.guardianPhoneError,
            colors = fieldColors,
            shape = shape,
            keyboardType = KeyboardType.Phone,
        )
        SetupTextField(
            value = state.address,
            onValueChange = onAddressChange,
            label = "Address (optional)",
            placeholder = "Hostel / apartment, city",
            error = state.addressError,
            colors = fieldColors,
            shape = shape,
            minLines = 3,
            singleLine = false,
        )
    }
}

@Composable
private fun SetupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    error: String?,
    colors: androidx.compose.material3.TextFieldColors,
    shape: androidx.compose.ui.graphics.Shape,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.Words,
    minLines: Int = 1,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        isError = error != null,
        supportingText = error?.let { message -> { Text(message) } },
        singleLine = singleLine,
        minLines = minLines,
        shape = shape,
        colors = colors,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            capitalization = capitalization,
        ),
    )
}

@Composable
private fun DateOfBirthField(
    millis: Long?,
    error: String?,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.organizerColors
    val shape = RoundedCornerShape(14.dp)
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .border(
                    width = 1.dp,
                    color = if (error != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        colors.glassBorder
                    },
                    shape = shape,
                )
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Date of birth",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = millis?.let(::formatDateOfBirth) ?: "Optional — tap to choose",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (millis == null) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = "Choose date of birth",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
    }
}

@Composable
private fun OptionGrid(
    options: List<Int>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    columns: Int = 4,
) {
    val haptics = rememberHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.chunked(columns).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { value ->
                    val isSelected = value == selected
                    val shape = RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(shape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = shape,
                            )
                            .clickable {
                                haptics.tap()
                                onSelect(value)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                repeat(columns - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NoteCard(text: String) {
    val colors = MaterialTheme.organizerColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glass)
            .border(1.dp, colors.glassBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ErrorText(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.padding(bottom = 2.dp),
        textAlign = TextAlign.Start,
    )
}

private fun formatDateOfBirth(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneOffset.UTC)
        .format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault()))
