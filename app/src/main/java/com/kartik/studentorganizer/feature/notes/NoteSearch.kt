package com.kartik.studentorganizer.feature.notes

import com.kartik.studentorganizer.core.data.local.entity.Note
import java.util.Locale

/**
 * Pure search rule for the notes list: every whitespace-separated token must
 * appear somewhere in the title, body, subject or linked course code.
 */
object NoteSearch {
    fun matches(note: Note, courseCode: String?, query: String): Boolean {
        val tokens = normalize(query).split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return true

        val haystack = buildString {
            append(note.title.lowercase(Locale.ROOT))
            append('\n')
            append(note.content.lowercase(Locale.ROOT))
            append('\n')
            append(note.subject.lowercase(Locale.ROOT))
            if (!courseCode.isNullOrBlank()) {
                append('\n')
                append(courseCode.lowercase(Locale.ROOT))
            }
        }

        return tokens.all(haystack::contains)
    }

    fun normalize(query: String): String =
        query.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
}
