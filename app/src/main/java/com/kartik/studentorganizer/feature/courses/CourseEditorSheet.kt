package com.kartik.studentorganizer.feature.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.util.rememberHaptics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseEditorSheet(
    editor: CourseEditorState,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onInstructorChange: (String) -> Unit,
    onColorChange: (Int) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = rememberHaptics()
    val fieldShape = RoundedCornerShape(14.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = if (editor.isEditing) "Edit course" else "New course",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (editor.isEditing) {
                            "Update the details for this subject."
                        } else {
                            "Group tasks and notes under one subject."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                )
            }

            OutlinedTextField(
                value = editor.code,
                onValueChange = onCodeChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !editor.isSaving,
                label = { Text("Course code") },
                placeholder = { Text("CS301") },
                singleLine = true,
                isError = editor.codeError != null,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                ),
                supportingText = editor.codeError?.let { message -> { Text(message) } },
                colors = OutlinedTextFieldDefaults.colors(),
            )

            OutlinedTextField(
                value = editor.name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !editor.isSaving,
                label = { Text("Course name") },
                placeholder = { Text("Data Structures") },
                singleLine = true,
                isError = editor.nameError != null,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                ),
                supportingText = editor.nameError?.let { message -> { Text(message) } },
                colors = OutlinedTextFieldDefaults.colors(),
            )

            OutlinedTextField(
                value = editor.instructor,
                onValueChange = onInstructorChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !editor.isSaving,
                label = { Text("Instructor") },
                placeholder = { Text("Optional") },
                singleLine = true,
                isError = editor.instructorError != null,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                ),
                supportingText = editor.instructorError?.let { message -> { Text(message) } },
                colors = OutlinedTextFieldDefaults.colors(),
            )

            Text(
                text = "Colour",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoursePalette.forEach { tone ->
                    val isSelected = tone.argb == editor.colorArgb
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(tone.argb))
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = CircleShape,
                            )
                            .clickable(enabled = !editor.isSaving) {
                                haptics.tap()
                                onColorChange(tone.argb)
                            }
                            .semantics {
                                contentDescription = "${tone.label} course colour"
                                selected = isSelected
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            if (editor.formError != null) {
                Text(
                    text = editor.formError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(Modifier.height(2.dp))

            GradientButton(
                text = when {
                    editor.isSaving -> "Saving…"
                    editor.isEditing -> "Save changes"
                    else -> "Add course"
                },
                onClick = onSave,
                enabled = !editor.isSaving,
                leadingIcon = if (editor.isSaving) null else Icons.Rounded.Check,
            )
        }
    }
}
