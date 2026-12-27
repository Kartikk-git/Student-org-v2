package com.kartik.studentorganizer.core.model

/** Roles stored in `public.users.role`; never chosen by a client as proof of access. */
enum class OrganizationRole(val wireValue: String) {
    STUDENT("STUDENT"),
    TEACHER("TEACHER"),
    ADMIN("ADMIN");

    /** Short portal name used in copy such as "open the Faculty portal". */
    val portalName: String
        get() = when (this) {
            STUDENT -> "Student"
            TEACHER -> "Faculty"
            ADMIN -> "Administration"
        }

    companion object {
        fun fromWire(value: String?): OrganizationRole? =
            entries.firstOrNull { it.wireValue == value?.trim()?.uppercase() }
    }
}

/** `public.users.status`. Only ACTIVE with `active = true` unlocks a portal. */
enum class OrganizationAccountStatus(val wireValue: String) {
    ACTIVE("ACTIVE"),
    PENDING("PENDING"),
    REJECTED("REJECTED"),
    DISABLED("DISABLED");

    companion object {
        fun fromWire(value: String?): OrganizationAccountStatus? =
            entries.firstOrNull { it.wireValue == value?.trim()?.uppercase() }
    }
}

/**
 * The caller's own row from `public.users`, read after Supabase Auth succeeds.
 * The JWT only proves *who* signed in; this row decides whether and where they
 * may enter. RLS and Edge Functions repeat the same checks on every request.
 */
data class OrganizationAccount(
    val id: String,
    val role: OrganizationRole,
    val active: Boolean,
    val status: OrganizationAccountStatus,
    val name: String,
    val email: String,
    val rollNumber: String? = null,
    val employeeId: String? = null,
)
