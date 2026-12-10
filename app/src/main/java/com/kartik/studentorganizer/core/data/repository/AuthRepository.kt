package com.kartik.studentorganizer.core.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.kartik.studentorganizer.core.data.local.entity.User
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.model.UserRole
import com.kartik.studentorganizer.core.security.EmailNormalizer
import com.kartik.studentorganizer.core.security.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The minimal identity the session needs; never exposes the password hash to the UI. */
data class AuthedUser(
    val id: Long,
    val name: String,
    val email: String,
    val role: UserRole,
)

sealed interface AuthOutcome {
    data class Success(val user: AuthedUser) : AuthOutcome
    data object EmailTaken : AuthOutcome
    data object InvalidCredentials : AuthOutcome
}

/**
 * Owns the account + session workflow: hashing, duplicate detection, session
 * persistence and launch-time re-validation. The UI only ever passes plain text in
 * and receives [AuthOutcome] / [AuthedUser] out.
 */
class AuthRepository(
    private val users: UserRepository,
    private val preferences: AppPreferences,
) {

    suspend fun register(name: String, email: String, password: String): AuthOutcome {
        val cleanName = name.trim()
        val cleanEmail = EmailNormalizer.normalize(email)

        if (users.findByEmail(cleanEmail) != null) return AuthOutcome.EmailTaken

        return try {
            // PBKDF2 is intentionally slow; keep it off the main thread.
            val passwordHash = withContext(Dispatchers.Default) {
                PasswordHasher.hash(password)
            }
            val id = users.create(
                User(
                    name = cleanName,
                    email = cleanEmail,
                    passwordHash = passwordHash,
                    role = UserRole.STUDENT,
                ),
            )
            val authed = AuthedUser(
                id = id,
                name = cleanName,
                email = cleanEmail,
                role = UserRole.STUDENT,
            )
            preferences.signIn(
                userId = authed.id,
                displayName = authed.name,
                email = authed.email,
            )
            AuthOutcome.Success(authed)
        } catch (e: SQLiteConstraintException) {
            // Unique index on email - covers the rare race between check and insert.
            AuthOutcome.EmailTaken
        }
    }

    suspend fun login(email: String, password: String): AuthOutcome {
        val cleanEmail = EmailNormalizer.normalize(email)
        val user = users.findByEmail(cleanEmail) ?: return AuthOutcome.InvalidCredentials

        val matches = withContext(Dispatchers.Default) {
            PasswordHasher.verify(password, user.passwordHash)
        }
        if (!matches) {
            return AuthOutcome.InvalidCredentials
        }

        // Transparent upgrade for any account still holding a legacy plaintext value.
        if (!PasswordHasher.isHashed(user.passwordHash)) {
            val upgradedHash = withContext(Dispatchers.Default) {
                PasswordHasher.hash(password)
            }
            users.update(user.copy(passwordHash = upgradedHash))
        }

        preferences.signIn(
            userId = user.id,
            displayName = user.name,
            email = user.email,
        )
        return AuthOutcome.Success(
            AuthedUser(user.id, user.name, user.email, user.role),
        )
    }

    /**
     * Called once from the splash screen. A session is checked against the
     * database; if the account was removed, or belongs to an old guest-style
     * session with no row, the user is signed out before the app opens.
     */
    suspend fun revalidateSession() {
        if (!preferences.isLoggedIn.value) return

        val storedId = preferences.userId.value
        val user = if (storedId > 0L) {
            users.findById(storedId)
        } else {
            null
        }

        if (user == null) {
            preferences.signOut()
        } else {
            preferences.updateSession(user.id, user.name, user.email)
        }
    }

    fun signOut() = preferences.signOut()
}
