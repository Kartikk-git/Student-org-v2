package com.kartik.studentorganizer.core.model

/**
 * How much a task should stand out in the list. Stored as text so the enum can
 * grow without a destructive migration.
 */
enum class TaskPriority {
    LOW,
    NORMAL,
    HIGH,
}
