package com.kartik.studentorganizer.core.data.repository

import com.kartik.studentorganizer.core.data.local.dao.StudentProfileDao
import com.kartik.studentorganizer.core.data.local.entity.StudentProfile
import com.kartik.studentorganizer.core.util.PhoneNumbers
import kotlinx.coroutines.flow.Flow

/**
 * Owns the student profile row. A profile is mandatory before the main app opens,
 * so "is set up" is simply "does a row exist for this account".
 */
class ProfileRepository(
    private val profiles: StudentProfileDao,
) {
    fun observe(userId: Long): Flow<StudentProfile?> = profiles.observeForUser(userId)

    suspend fun get(userId: Long): StudentProfile? = profiles.findForUser(userId)

    suspend fun hasProfile(userId: Long): Boolean =
        userId > 0L && profiles.findForUser(userId) != null

    suspend fun save(profile: StudentProfile): Long {
        val normalized = profile.copy(
            rollNumber = profile.rollNumber.trim().uppercase(),
            programme = profile.programme.trim(),
            branch = profile.branch.trim(),
            section = profile.section.trim().uppercase(),
            phone = PhoneNumbers.normalize(profile.phone),
            guardianPhone = profile.guardianPhone?.trim()
                ?.let(PhoneNumbers::normalize)
                ?.ifBlank { null },
            address = profile.address?.trim()?.ifBlank { null },
            updatedAt = System.currentTimeMillis(),
        )

        val existing = profiles.findForUser(normalized.userId)
        return if (existing == null) {
            profiles.insert(normalized.copy(id = 0))
        } else {
            profiles.update(normalized.copy(id = existing.id))
            existing.id
        }
    }

    suspend fun deleteForUser(userId: Long) = profiles.deleteForUser(userId)
}
