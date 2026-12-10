package com.kartik.studentorganizer.core.data.attachments

import java.io.File

/**
 * Pure path rules for copied note attachments. Keeping this separate from the
 * Android store lets the deletion guard be unit-tested on the JVM.
 */
object NoteAttachmentPaths {
    const val DIRECTORY = "note_attachments"

    /** Strips directories and unsafe characters from a picked file's display name. */
    fun sanitizeFileName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base
            .replace(Regex("[^A-Za-z0-9._ ()\\-]"), "_")
            .trim('.', ' ')
            .take(80)
        return cleaned.ifBlank { "attachment" }
    }

    /**
     * True only when [candidate] resolves inside [directory]. A plain
     * `startsWith` on the string is not enough because `/data/note_attachments_old`
     * shares the prefix; canonical paths plus a separator close that gap.
     */
    fun isInside(candidate: File, directory: File): Boolean {
        val dir = runCatching { directory.canonicalFile }.getOrElse { directory.absoluteFile }
        val file = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
        return file.path == dir.path || file.path.startsWith(dir.path + File.separator)
    }
}
