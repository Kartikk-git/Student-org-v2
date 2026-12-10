package com.kartik.studentorganizer.core.data.attachments

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class StoredAttachment(
    val path: String,
    val name: String,
    val mimeType: String?,
)

/**
 * Owns the `note_attachments/` folder in app storage. Picked files are copied in,
 * never referenced in place, so a note survives the source document being moved
 * or deleted. Deletes are restricted to this folder.
 */
class NoteAttachmentStore(private val context: Context) {

    private val directory: File
        get() = File(context.filesDir, NoteAttachmentPaths.DIRECTORY)

    suspend fun copyIn(uri: Uri): StoredAttachment = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val resolver = context.contentResolver
        val displayName = queryDisplayName(uri) ?: "Attachment"
        val safeName = NoteAttachmentPaths.sanitizeFileName(displayName)
        val file = File(directory, "${UUID.randomUUID()}-$safeName")

        val source = resolver.openInputStream(uri)
            ?: throw IOException("The selected file could not be opened.")
        try {
            source.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
        } catch (error: Exception) {
            file.delete()
            throw error
        }

        StoredAttachment(
            path = file.absolutePath,
            name = displayName.take(120),
            mimeType = resolver.getType(uri),
        )
    }

    /** Deletes a copied file only when it lives inside this store's folder. */
    suspend fun delete(path: String?) = withContext(Dispatchers.IO) {
        val candidate = path?.let(::File) ?: return@withContext
        if (NoteAttachmentPaths.isInside(candidate, directory)) {
            candidate.delete()
        }
    }

    fun viewIntent(path: String?, mimeType: String?): Intent? {
        val file = path?.let(::File) ?: return null
        if (!file.exists() || !NoteAttachmentPaths.isInside(file, directory)) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType?.takeIf { it.isNotBlank() } ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
