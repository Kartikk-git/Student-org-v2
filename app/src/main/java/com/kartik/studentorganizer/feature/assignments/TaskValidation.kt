package com.kartik.studentorganizer.feature.assignments

/**
 * Pure rules for the task editor. The repository repeats trimming on write so
 * these messages can never be bypassed by another entry point.
 */
object TaskValidation {
    const val MAX_TITLE_LENGTH = 120
    const val MAX_DESCRIPTION_LENGTH = 2000

    fun titleError(input: String): String? {
        val title = input.trim()
        return when {
            title.isEmpty() -> "Give this task a title."
            title.length > MAX_TITLE_LENGTH ->
                "Keep the title to $MAX_TITLE_LENGTH characters or fewer."

            else -> null
        }
    }

    fun descriptionError(input: String): String? {
        val description = input.trim()
        return if (description.length > MAX_DESCRIPTION_LENGTH) {
            "Keep the description to $MAX_DESCRIPTION_LENGTH characters or fewer."
        } else {
            null
        }
    }
}
