package com.kartik.studentorganizer.core.model

/**
 * Account role. Students are the only self-registering role today; teacher and
 * admin accounts will be provisioned later and will share the same identity table.
 */
enum class UserRole {
    STUDENT,
    TEACHER,
    ADMIN,
}
