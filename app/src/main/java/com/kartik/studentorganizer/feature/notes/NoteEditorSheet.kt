package com.kartik.studentorganizer.feature.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kartik.studentorganizer.core.designsystem.component.GlassIconButton
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.rememberHaptics
import com.kartik.studentorganizer.feature.courses.courseTint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorSheet(
    editor: NoteEditorState,
    courses: List<NoteCourseOption>,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCourseChange: (Long?) -> Unit,
    onPinnedChange: (Boolean) -> Unit,
    onAttachFile: (android.net.Uri) -> Unit,
    onRemoveAttachment: () -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val fieldShape = RoundedCornerShape(14.dp)
    val colors = MaterialTheme.organizerColors
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = rememberHaptics()

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let(onAttachFile)
    }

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
                        text = if (editor.isEditing) "Edit note" else "New note",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (editor.isEditing) {
                            "Refine what you wrote and where it belongs."
                        } else {
                            "Capture it now; link a course or attach a file if it helps."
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
                value = editor.title,
                onValueChange = onTitleChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !editor.isBusy,
                label = { Text("Title") },
                placeholder = { Text("Normalisation and 3NF") },
                singleLine = true,
                isError = editor.titleError != null,
                shape = fieldShape,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                ),
                supportingText = editor.titleError?.let { message -> { Text(message) } },
                colors = OutlinedTextFieldDefaults.colors(),
            )

            OutlinedTextField(
                value = editor.content,
                onValueChange = onContentChange,
                modifier = Modifier.fillMaxWidth(),
                enabled = !editor.isBusy,
                label = { Text("Note") },
                placeholder = { Text("Write the idea, the definition, the worked example…") },
                minLines = 6,
                maxLines = 12,
                isError = editor.contentError != null,
                shape = fieldShape,
                supportingText = editor.contentError?.let { message -> { Text(message) } },
                colors = OutlinedTextFieldDefaults.colors(),
            )

            Text(
                text = "Course",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (courses.isEmpty()) {
                Text(
                    text = "Add a course from the Courses tab to group notes by subject.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NoteChoiceChip(
                        label = "No course",
                        selected = editor.courseId == null,
                        enabled = !editor.isBusy,
                        onClick = { onCourseChange(null) },
                    )
                    courses.forEach { course ->
                        NoteChoiceChip(
                            label = course.code,
                            selected = editor.courseId == course.id,
                            dotColor = courseTint(course.colorArgb, isDark = dark),
                            enabled = !editor.isBusy,
                            onClick = { onCourseChange(course.id) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(fieldShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Pin to top",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Keep this note above the rest of your list.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = editor.pinned,
                    onCheckedChange = {
                        haptics.tap()
                        onPinnedChange(it)
                    },
                    enabled = !editor.isBusy,
                )
            }

            Text(
                text = "Attachment",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (editor.isImporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, fieldShape)
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Copying file into this app…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (editor.hasAttachment) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(fieldShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .padding(start = 14.dp, top = 10.dp, end = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = editor.attachmentName ?: "Attachment",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Copied into this app",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !editor.isBusy) {
                                haptics.tap()
                                onRemoveAttachment()
                            }
                            .semantics { contentDescription = "Remove attachment" },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        haptics.tap()
                        picker.launch(arrayOf("*/*"))
                    },
                    enabled = !editor.isBusy,
                    shape = fieldShape,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.size(8.dp))
                    Text("Attach a file")
                }
                Text(
                    text = "PDFs, images or documents are copied into app storage, so the " +
                        "note keeps working even if the original moves.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                    editor.isImporting -> "Copying file…"
                    editor.isSaving -> "Saving…"
                    editor.isEditing -> "Save changes"
                    else -> "Add note"
                },
                onClick = onSave,
                enabled = !editor.isBusy,
                leadingIcon = if (editor.isBusy) null else Icons.Rounded.Check,
            )
        }
    }
}

@Composable
private fun NoteChoiceChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    dotColor: Color? = null,
) {
    val haptics = rememberHaptics()

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
            )
            .border(
                width = 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                },
                shape = RoundedCornerShape(50),
            )
            .clickable(enabled = enabled) {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 13.dp, vertical = 8.dp)
            .semantics { this.selected = selected },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}
