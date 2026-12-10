package com.kartik.studentorganizer.core.model

/**
 * When a task deadline reminder fires relative to the due date. Stored by name
 * in preferences; delivery itself arrives with the notifications step.
 */
enum class ReminderLead(val label: String) {
    DAY_BEFORE("Day before"),
    MORNING_OF("Morning of"),
    HOUR_BEFORE("Hour before");

    companion object {
        fun fromStorage(value: String?): ReminderLead =
            entries.firstOrNull { it.name == value } ?: DAY_BEFORE
    }
}
