package com.kartik.studentorganizer.feature.notes

/**
 * Pure editor rules. The repository trims on write, so these messages only guide
 * the person typing.
 */
object NoteValidation {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_CONTENT_LENGTH = 20_000

    fun titleError(input: String): String? {
        val title = input.trim()
        return when {
            title.isEmpty() -> "Give this note a title."
            title.length > MAX_TITLE_LENGTH ->
                "Keep the title to $MAX_TITLE_LENGTH characters or fewer."

            else -> null
        }
    }

    fun contentError(input: String): String? {
        val content = input.trim()
        return if (content.length > MAX_CONTENT_LENGTH) {
            "Keep the note to $MAX_CONTENT_LENGTH characters or fewer."
        } else {
            null
        }
    }
}
