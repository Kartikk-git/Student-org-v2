package com.kartik.studentorganizer.core.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class OrganizationAccountDto(
    val id: String,
    val role: String,
    val active: Boolean = false,
    val status: String,
    val name: String = "",
    val email: String = "",
    @SerialName("roll_number") val rollNumber: String? = null,
    @SerialName("employee_id") val employeeId: String? = null,
)

/**
 * Body for the `register-student` Edge Function. The account is created with
 * Supabase Auth first, so the function gets the verified email from the JWT
 * and never needs the password.
 */
@Serializable
internal data class RegisterStudentRequest(
    val name: String,
)
