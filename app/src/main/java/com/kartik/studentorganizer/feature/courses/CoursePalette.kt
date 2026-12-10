package com.kartik.studentorganizer.feature.courses

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Muted, paper-friendly course colours. Every tone is dark enough to carry white
 * text on a full-width hero, but stays warm instead of neon.
 */
@Immutable
data class CourseTone(
    val label: String,
    val argb: Int,
)

val CoursePalette: List<CourseTone> = listOf(
    CourseTone("Brass", 0xFFA8842C.toInt()),
    CourseTone("Terracotta", 0xFFB2685A.toInt()),
    CourseTone("Sage", 0xFF5F7A61.toInt()),
    CourseTone("Slate", 0xFF5B7F95.toInt()),
    CourseTone("Mauve", 0xFF8B6A8E.toInt()),
    CourseTone("Olive", 0xFF7C7A3F.toInt()),
    CourseTone("Graphite", 0xFF4A4843.toInt()),
    CourseTone("Teal", 0xFF4F7D78.toInt()),
)

val DefaultCourseColor: Int = CoursePalette.first().argb

/** Lightens a course colour in dark mode so rails and labels stay readable. */
fun courseTint(argb: Int, isDark: Boolean): Color =
    if (isDark) lerp(Color(argb), Color.White, 0.34f) else Color(argb)
