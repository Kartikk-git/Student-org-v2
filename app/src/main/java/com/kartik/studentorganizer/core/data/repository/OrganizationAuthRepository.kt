package com.kartik.studentorganizer.core.data.repository

import com.kartik.studentorganizer.core.model.OrganizationAccount
import com.kartik.studentorganizer.core.model.OrganizationAccountStatus
import com.kartik.studentorganizer.core.model.OrganizationRole
import com.kartik.studentorganizer.core.remote.OrganizationAccountDto
import com.kartik.studentorganizer.core.remote.RegisterStudentRequest
import com.kartik.studentorganizer.core.security.EmailNormalizer
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** A failure whose message is safe to show on an Organization-mode login form. */
class OrganizationAuthException(
    val userMessage: String,
    val suggestSignIn: Boolean = false,
) : Exception(userMessage)

/**
 * Organization-mode authentication. Supabase Auth proves the identity; the
 * caller's row in `public.users` (read under RLS) decides role/active state.
 *
 * The repository never trusts a role supplied by the UI and never falls back to
 * the local Self-mode account.
 */
class OrganizationAuthRepository(
    private val client: SupabaseClient?,
) {
    val isConfigured: Boolean get() = client != null

    /**
     * Signs in with email/password and returns the caller's `public.users` row,
     * or `null` when Auth succeeded but no application account exists yet.
     */
    suspend fun signIn(email: String, password: String): OrganizationAccount? {
        val supabase = requireClient()
        try {
            signInAuth(supabase, email, password)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw OrganizationAuthException(mapAuthError(error))
        }

        val account = try {
            fetchOwnAccount(supabase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: OrganizationAuthException) {
            safeSignOut(supabase)
            throw error
        }

        // Auth succeeded but there is no application account row yet. Never keep
        // a half-signed-in Supabase session around.
        if (account == null) safeSignOut(supabase)
        return account
    }

    /**
     * Creates a student Auth user, then asks the `register-student` Edge
     * Function (authenticated with the new user's JWT) to create the PENDING
     * `public.users` and `registration_requests` rows atomically.
     *
     * Staff accounts are never created from the app.
     */
    suspend fun registerStudent(
        name: String,
        email: String,
        password: String,
    ): OrganizationAccount {
        val supabase = requireClient()
        val cleanName = name.trim()
        val cleanEmail = EmailNormalizer.normalize(email)

        try {
            supabase.auth.signUpWith(Email) {
                this.email = cleanEmail
                this.password = password
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            if (error.isAlreadyRegistered()) {
                // The email can already exist because of an earlier partial
                // registration attempt whose Edge Function call failed. If the
                // caller knows the password and no account row exists yet,
                // finish that registration instead of leaving them stuck.
                return recoverExistingSignup(supabase, cleanName, cleanEmail, password)
            }
            throw OrganizationAuthException(mapAuthError(error))
        }

        if (supabase.auth.currentSessionOrNull() == null) {
            // E-mail confirmation is enabled on the project. The pilot setup
            // guide recommends turning it off so the Edge Function can run
            // immediately after sign-up.
            throw OrganizationAuthException(
                "Check your email to confirm your address, then sign in to check approval.",
                suggestSignIn = true,
            )
        }

        return finishRegistration(supabase, cleanName)
    }

    /**
     * Restores an existing Auth session and loads the caller's application row.
     * Returns `null` when there is no session or the session has no account row
     * (in which case the matched Auth session is signed out).
     */
    suspend fun loadCurrentAccount(): OrganizationAccount? {
        val supabase = requireClient()
        supabase.auth.awaitInitialization()
        if (supabase.auth.currentSessionOrNull() == null) return null

        val account = fetchOwnAccount(supabase)
        if (account == null) {
            safeSignOut(supabase)
        }
        return account
    }

    suspend fun resetPassword(email: String) {
        val supabase = requireClient()
        try {
            supabase.auth.resetPasswordForEmail(EmailNormalizer.normalize(email))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw OrganizationAuthException(mapAuthError(error))
        }
    }

    suspend fun signOut() {
        client?.let { safeSignOut(it) }
    }

    /**
     * Applies a new password to the session opened by a password-recovery
     * deep link. The user must still pass the normal gate afterwards.
     */
    suspend fun updatePassword(newPassword: String) {
        val supabase = requireClient()
        try {
            supabase.auth.updateUser { password = newPassword }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw OrganizationAuthException(mapPasswordUpdateError(error))
        }
    }

    private suspend fun signInAuth(
        supabase: SupabaseClient,
        email: String,
        password: String,
    ) {
        supabase.auth.signInWith(Email) {
            this.email = EmailNormalizer.normalize(email)
            this.password = password
        }
    }

    private suspend fun recoverExistingSignup(
        supabase: SupabaseClient,
        name: String,
        email: String,
        password: String,
    ): OrganizationAccount {
        val signedIn = try {
            signInAuth(supabase, email, password)
            true
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            false
        }

        if (!signedIn) {
            throw OrganizationAuthException(
                "An account with this email already exists. Sign in instead.",
                suggestSignIn = true,
            )
        }

        val existing = try {
            fetchOwnAccount(supabase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: OrganizationAuthException) {
            safeSignOut(supabase)
            throw error
        }

        if (existing != null) {
            safeSignOut(supabase)
            throw OrganizationAuthException(
                "An account with this email already exists. Sign in instead.",
                suggestSignIn = true,
            )
        }

        return finishRegistration(supabase, name)
    }

    private suspend fun finishRegistration(
        supabase: SupabaseClient,
        name: String,
    ): OrganizationAccount {
        try {
            supabase.functions.invoke(
                function = "register-student",
                body = RegisterStudentRequest(name = name),
                headers = Headers.build {
                    append(HttpHeaders.ContentType, "application/json")
                },
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            safeSignOut(supabase)
            throw OrganizationAuthException(mapRegistrationError(error))
        }

        val account = try {
            fetchOwnAccount(supabase)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: OrganizationAuthException) {
            safeSignOut(supabase)
            throw error
        }

        if (account == null) {
            safeSignOut(supabase)
            throw OrganizationAuthException(
                "Your registration was submitted, but your account record isn't ready yet. " +
                    "Sign in to check your status.",
                suggestSignIn = true,
            )
        }
        return account
    }

    private suspend fun fetchOwnAccount(supabase: SupabaseClient): OrganizationAccount? {
        val userId = supabase.auth.currentUserOrNull()?.id
            ?: throw OrganizationAuthException("Your session has ended. Please sign in again.")

        val dto = try {
            supabase.from("users")
                .select(
                    columns = Columns.raw(
                        "id,role,active,status,name,email,roll_number,employee_id"
                    )
                ) {
                    filter { eq("id", userId) }
                }
                .decodeList<OrganizationAccountDto>()
                .firstOrNull()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            throw OrganizationAuthException(mapAccountReadError(error))
        }

        if (dto == null) return null
        return dto.toDomain()
            ?: throw OrganizationAuthException(
                "Your account record is incomplete. Contact the administration office."
            )
    }

    /**
     * Best-effort server sign-out with a short bound, then an unconditional
     * local session clear. An offline device must still be able to sign out
     * instead of staying trapped in an account.
     */
    private suspend fun safeSignOut(supabase: SupabaseClient) {
        try {
            withTimeoutOrNull(SIGN_OUT_TIMEOUT_MS) {
                supabase.auth.signOut()
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (_: Exception) {
            // Server unreachable or token already invalid: local cleanup follows.
        } finally {
            withContext(NonCancellable) {
                try {
                    if (supabase.auth.currentSessionOrNull() != null) {
                        supabase.auth.clearSession()
                    }
                } catch (_: Exception) {
                    // Nothing more can be done locally.
                }
            }
        }
    }

    private fun requireClient(): SupabaseClient = client ?: throw OrganizationAuthException(
        "ClassNest isn't connected to a backend in this build yet."
    )

    private fun OrganizationAccountDto.toDomain(): OrganizationAccount? {
        val parsedRole = OrganizationRole.fromWire(role) ?: return null
        val parsedStatus = OrganizationAccountStatus.fromWire(status) ?: return null
        return OrganizationAccount(
            id = id,
            role = parsedRole,
            active = active,
            status = parsedStatus,
            name = name.trim(),
            email = email.trim().lowercase(),
            rollNumber = rollNumber?.trim()?.ifBlank { null },
            employeeId = employeeId?.trim()?.ifBlank { null },
        )
    }

    private fun mapAccountReadError(error: Exception): String {
        if (error.looksLikeNetworkFailure()) {
            return "Can't reach ClassNest right now. Check your connection and try again."
        }
        val raw = error.debugText()
        if ("pgrst205" in raw || "could not find the table" in raw || "does not exist" in raw) {
            return "ClassNest's database isn't initialized yet. Contact the administrator."
        }
        if ("permission denied" in raw || "row-level security" in raw || "pgrst301" in raw) {
            return "This account isn't allowed to read its profile. Contact the administrator."
        }
        return "Couldn't load your account. Please try again."
    }

    private fun mapRegistrationError(error: Exception): String {
        if (error.looksLikeNetworkFailure()) {
            return "Can't reach ClassNest right now. Check your connection and try again."
        }
        val raw = error.debugText()
        return when {
            "account_disabled" in raw || "user_banned" in raw || "banned" in raw ->
                "This account is unavailable. Contact the administration office."

            "registration_exists" in raw || "email_taken" in raw ||
                "account_exists" in raw || "already been registered" in raw ||
                "already registered" in raw ->
                "An account with this email already exists. Sign in instead."

            "invalid_email" in raw || "email_address_invalid" in raw ->
                "That email address doesn't look right."

            "invalid_name" in raw || "name_required" in raw ->
                "Enter your full name."

            "invalid_programme" in raw || "invalid_term" in raw ||
                "invalid_roll_number" in raw || "invalid_phone" in raw ->
                "Check the details you entered and try again."

            "weak_password" in raw ->
                "Use a stronger password with at least 8 characters."

            "rate_limit" in raw || "rate limit" in raw || "too many" in raw ||
                "over_email_send_rate_limit" in raw || "over_request_rate_limit" in raw ->
                "Too many attempts. Please wait a moment and try again."

            "unauthenticated" in raw || "unauthorized" in raw || "401" in raw ->
                "Your session has ended. Please sign in again."

            "not_found" in raw || "not found" in raw || "404" in raw ->
                "Student registration isn't available yet. Contact the administration office."

            "pgrst202" in raw || "pgrst205" in raw || "pgrst204" in raw ||
                "could not find the function" in raw || "could not find the table" in raw ||
                "database_not_initialized" in raw || "database isn't initialized" in raw ||
                "schema cache" in raw || "does not exist" in raw ->
                "ClassNest's database isn't initialized yet. Contact the administrator."

            else -> "Registration couldn't be completed. Please try again."
        }
    }

    private fun mapPasswordUpdateError(error: Exception): String {
        if (error.looksLikeNetworkFailure()) {
            return "Can't reach ClassNest right now. Check your connection and try again."
        }
        val raw = error.debugText()
        return when {
            "same_password" in raw || "different from the old password" in raw ->
                "Choose a password you haven't used for this account before."

            "weak_password" in raw || "password should be" in raw ||
                "at least 6 characters" in raw || "at least 8 characters" in raw ->
                "Use a stronger password with at least 8 characters."

            "session" in raw || "unauthenticated" in raw || "unauthorized" in raw ||
                "jwt" in raw || "expired" in raw ->
                "Your reset link has expired. Request a new one."

            else -> "Couldn't update your password. Please try again."
        }
    }

    private fun mapAuthError(error: Exception): String {
        if (error.looksLikeNetworkFailure()) {
            return "Can't reach ClassNest right now. Check your connection and try again."
        }
        val raw = error.debugText()
        return when {
            "invalid login credentials" in raw || "invalid_credentials" in raw ->
                "Email or password is incorrect."

            "email not confirmed" in raw || "email_not_confirmed" in raw ->
                "Confirm your email before signing in."

            error.isAlreadyRegistered() ->
                "An account with this email already exists. Sign in instead."

            "email_address_invalid" in raw ||
                ("email address" in raw && "invalid" in raw) ->
                "That email address isn't accepted. Try a different address."

            "email address not authorized" in raw || "email_not_authorized" in raw ->
                "That email address isn't allowed to sign in. Contact the administration office."

            "error sending" in raw ->
                "ClassNest couldn't send the email right now. Please try again in a few minutes."

            "signup is disabled" in raw || "signup_disabled" in raw ->
                "New registrations are currently disabled. Contact the administration office."

            "banned" in raw || "user_banned" in raw ->
                "This account is unavailable. Contact the administration office."

            "rate limit" in raw || "too many" in raw ||
                "over_email_send_rate_limit" in raw || "over_request_rate_limit" in raw ->
                "Too many attempts. Please wait a moment and try again."

            "weak_password" in raw ->
                "Use a stronger password with at least 8 characters."

            else -> "Couldn't complete that request. Please try again."
        }
    }

    private fun Exception.isAlreadyRegistered(): Boolean {
        val raw = debugText()
        return "user already registered" in raw ||
            "user_already_exists" in raw ||
            "already been registered" in raw ||
            "already registered" in raw ||
            "email_exists" in raw
    }

    private fun Exception.debugText(): String = buildString {
        append(message.orEmpty())
        append(' ')
        if (this@debugText is RestException) {
            append(error)
            append(' ')
            append(description.orEmpty())
        }
    }.lowercase()

    private fun Throwable.looksLikeNetworkFailure(): Boolean =
        this is HttpRequestTimeoutException ||
            this is ConnectTimeoutException ||
            this is IOException ||
            cause is IOException ||
            message.orEmpty().contains("failed to connect", ignoreCase = true) ||
            message.orEmpty().contains("unknown host", ignoreCase = true)

    private companion object {
        const val SIGN_OUT_TIMEOUT_MS = 5_000L
    }
}
