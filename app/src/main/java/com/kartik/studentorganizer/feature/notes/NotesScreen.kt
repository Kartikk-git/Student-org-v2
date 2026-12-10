package com.kartik.studentorganizer.feature.notes

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.entity.Note
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.designsystem.component.GlassCard
import com.kartik.studentorganizer.core.designsystem.component.GradientButton
import com.kartik.studentorganizer.core.designsystem.component.SectionHeader
import com.kartik.studentorganizer.core.designsystem.theme.organizerColors
import com.kartik.studentorganizer.core.util.rememberHaptics
import com.kartik.studentorganizer.feature.courses.courseTint

private object NoteRoutes {
    const val List = "notes/list"
    const val DetailPattern = "notes/detail/{noteId}"
    const val NoteIdArg = "noteId"

    fun detail(noteId: Long): String = "notes/detail/$noteId"
}

@Composable
fun NotesScreen(
    repository: OrganizerRepository,
    attachments: NoteAttachmentStore,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val viewModel: NotesViewModel = viewModel(
        factory = NotesViewModel.factory(repository, attachments),
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is NoteEvent.Message -> onMessage(event.text)
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = NoteRoutes.List,
        modifier = modifier.fillMaxSize(),
    ) {
        composable(NoteRoutes.List) {
            NoteListScreen(
                state = state,
                onQueryChange = viewModel::onQueryChange,
                onCourseFilterChange = viewModel::onCourseFilterChange,
                onAdd = viewModel::openCreate,
                onOpen = { noteId -> navController.navigate(NoteRoutes.detail(noteId)) },
                onTogglePin = viewModel::togglePinned,
                onClearFilters = {
                    viewModel.onQueryChange("")
                    viewModel.onCourseFilterChange(null)
                },
            )
        }

        composable(
            route = NoteRoutes.DetailPattern,
            arguments = listOf(
                navArgument(NoteRoutes.NoteIdArg) { type = NavType.LongType },
            ),
        ) { entry ->
            val noteId = entry.arguments?.getLong(NoteRoutes.NoteIdArg) ?: 0L
            val detailViewModel: NoteDetailViewModel = viewModel(
                factory = NoteDetailViewModel.factory(repository, attachments, noteId),
            )
            val detailState by detailViewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(detailViewModel) {
                detailViewModel.events.collect { event ->
                    when (event) {
                        NoteDetailEvent.Deleted -> {
                            onMessage("Note deleted.")
                            navController.popBackStack()
                        }

                        NoteDetailEvent.DeleteFailed -> onMessage(
                            "Couldn't delete this note. Please try again.",
                        )

                        is NoteDetailEvent.Message -> onMessage(event.text)

                        is NoteDetailEvent.OpenAttachment -> {
                            try {
                                val chooser = Intent.createChooser(
                                    event.intent,
                                    "Open attachment",
                                ).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(chooser)
                            } catch (error: Exception) {
                                onMessage("No app on this device can open that file.")
                            }
                        }
                    }
                }
            }

            NoteDetailScreen(
                state = detailState,
                onBack = { navController.popBackStack() },
                onEdit = { detailState.note?.let(viewModel::openEdit) },
                onTogglePin = detailViewModel::togglePinned,
                onOpenAttachment = detailViewModel::openAttachment,
                onDelete = detailViewModel::delete,
            )
        }
    }

    if (state.editor.isVisible) {
        NoteEditorSheet(
            editor = state.editor,
            courses = state.courses,
            onTitleChange = viewModel::onTitleChange,
            onContentChange = viewModel::onContentChange,
            onCourseChange = viewModel::onCourseChange,
            onPinnedChange = viewModel::onPinnedChange,
            onAttachFile = viewModel::attachFile,
            onRemoveAttachment = viewModel::removeAttachment,
            onDismiss = viewModel::dismissEditor,
            onSave = viewModel::save,
        )
    }
}

@Composable
private fun NoteListScreen(
    state: NotesUiState,
    onQueryChange: (String) -> Unit,
    onCourseFilterChange: (Long?) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onTogglePin: (Note) -> Unit,
    onClearFilters: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 110.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Notes",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Your own words, one search away.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.totalCount > 0) {
                        NoteCountPill(state.totalCount)
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search titles, notes and courses") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = if (state.query.isNotEmpty()) {
                        {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(),
                )
            }

            if (state.courses.isNotEmpty()) {
                item {
                    CourseFilterRow(
                        courses = state.courses,
                        selected = state.courseFilter,
                        onSelect = onCourseFilterChange,
                    )
                }
            }

            when {
                state.isLoading -> item { LoadingCard("Loading your notes…") }

                state.totalCount == 0 -> item { EmptyNotesCard(onAdd = onAdd) }

                state.matchCount == 0 -> item {
                    NoMatchesCard(
                        query = state.query,
                        hasCourseFilter = state.courseFilter != null,
                        onClear = onClearFilters,
                    )
                }

                else -> {
                    if (state.pinned.isNotEmpty()) {
                        item(key = "section-pinned") {
                            SectionHeader(title = "Pinned · ${state.pinned.size}")
                        }
                        items(state.pinned, key = { "note-${it.id}" }) { card ->
                            NoteCard(
                                card = card,
                                onOpen = { onOpen(card.id) },
                                onTogglePin = { onTogglePin(card.note) },
                            )
                        }
                    }

                    if (state.others.isNotEmpty()) {
                        item(key = "section-others") {
                            SectionHeader(
                                title = if (state.pinned.isEmpty()) {
                                    "Notes · ${state.others.size}"
                                } else {
                                    "All notes · ${state.others.size}"
                                },
                            )
                        }
                        items(state.others, key = { "note-${it.id}" }) { card ->
                            NoteCard(
                                card = card,
                                onOpen = { onOpen(card.id) },
                                onTogglePin = { onTogglePin(card.note) },
                            )
                        }
                    }

                    item {
                        Text(
                            text = "Tap a note to open it. Pin the ones you come back to; " +
                                "search covers the title, body and course.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }

        if (!state.isLoading && state.totalCount > 0) {
            AddNoteButton(
                onClick = onAdd,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 22.dp),
            )
        }
    }
}

@Composable
private fun NoteCountPill(count: Int) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 11.dp, vertical = 6.dp),
    ) {
        Text(
            text = if (count == 1) "1 note" else "$count notes",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun CourseFilterRow(
    courses: List<NoteCourseOption>,
    selected: Long?,
    onSelect: (Long?) -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPill(
            label = "All notes",
            selected = selected == null,
            onClick = { onSelect(null) },
        )
        courses.forEach { course ->
            FilterPill(
                label = course.code,
                selected = selected == course.id,
                dotColor = courseTint(course.colorArgb, isDark = dark),
                onClick = { onSelect(course.id) },
            )
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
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
            .clickable {
                haptics.tap()
                onClick()
            }
            .padding(horizontal = 13.dp, vertical = 8.dp),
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

@Composable
private fun NoteCard(
    card: NoteCardUi,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }

    GlassCard(onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (card.pinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) {
                        haptics.tap()
                        onTogglePin()
                    }
                    .semantics {
                        contentDescription = if (card.pinned) {
                            "Unpin this note"
                        } else {
                            "Pin this note"
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = if (card.pinned) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        if (card.snippet.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = card.snippet,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(9.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (card.courseCode != null && card.courseColorArgb != null) {
                CourseTag(
                    code = card.courseCode,
                    color = courseTint(card.courseColorArgb, isDark = dark),
                )
            }
            if (card.hasAttachment) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = "File",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = card.updatedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CourseTag(code: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (code.length > 1) 0.6.sp else 0.sp,
        )
    }
}

@Composable
private fun EmptyNotesCard(onAdd: () -> Unit) {
    val colors = MaterialTheme.organizerColors

    GlassCard(contentPadding = PaddingValues(24.dp)) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(colors.gradientStart, colors.gradientMiddle, colors.gradientEnd),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.EditNote,
                contentDescription = null,
                tint = colors.onGradient,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Start with a note",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Write down a definition, a lecture idea or a worked example. Link a " +
                "course, pin the important ones and attach a file if you need it.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(18.dp))
        GradientButton(
            text = "Write your first note",
            onClick = onAdd,
            leadingIcon = Icons.Rounded.Add,
        )
    }
}

@Composable
private fun NoMatchesCard(
    query: String,
    hasCourseFilter: Boolean,
    onClear: () -> Unit,
) {
    val detail = when {
        query.isNotBlank() && hasCourseFilter -> "No notes match “$query” in this course."
        query.isNotBlank() -> "No notes match “$query”."
        else -> "This course has no notes yet."
    }

    GlassCard(contentPadding = PaddingValues(18.dp)) {
        Text(
            text = "Nothing found",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = onClear) {
            Text("Clear search and filters")
        }
    }
}

@Composable
private fun LoadingCard(message: String) {
    GlassCard(contentPadding = PaddingValues(20.dp)) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AddNoteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.organizerColors
    val haptics = rememberHaptics()
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(60.dp)
            .shadow(12.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(colors.gradientStart, colors.gradientEnd),
                ),
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
            ) {
                haptics.confirm()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Add note",
            tint = colors.onGradient,
            modifier = Modifier.size(26.dp),
        )
    }
}
