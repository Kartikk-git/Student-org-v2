package com.kartik.studentorganizer.core.remote

import android.content.Intent
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.parseSessionFromFragment
import io.github.jan.supabase.auth.status.SessionSource
import io.github.jan.supabase.auth.user.UserSession
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import kotlinx.coroutines.CancellationException

/**
 * Builds the single Organization-mode client. Self mode never calls this.
 *
 * Only the project URL and publishable key come from `BuildConfig`. The
 * service/secret key and database password never belong in the app.
 */
object SupabaseClientFactory {

    const val AUTH_SCHEME = "classnest"
    const val AUTH_HOST = "login-callback"

    fun create(url: String, publishableKey: String): SupabaseClient? {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanKey = publishableKey.trim()
        if (cleanUrl.isEmpty() || cleanKey.isEmpty()) return null
        if (!cleanUrl.startsWith("https://")) return null

        return runCatching {
            createSupabaseClient(
                supabaseUrl = cleanUrl,
                supabaseKey = cleanKey,
            ) {
                install(Auth) {
                    scheme = AUTH_SCHEME
                    host = AUTH_HOST
                    alwaysAutoRefresh = true
                }
                install(Postgrest)
                install(Storage)
                install(Realtime)
                install(Functions)
            }
        }.getOrNull()
    }

    fun isAuthRedirect(intent: Intent): Boolean {
        val data = intent.data ?: return false
        return data.scheme == AUTH_SCHEME && data.host == AUTH_HOST
    }

    /**
     * Supabase's implicit-flow recovery link carries `type=recovery` in the
     * URI fragment. `Intent.data` drops the fragment, so inspect the full
     * data string before the SDK imports the session.
     */
    fun isPasswordRecovery(intent: Intent): Boolean {
        val raw = intent.dataString ?: return false
        return isAuthRedirect(intent) && raw.contains("type=recovery")
    }
}

/**
 * Imports a `classnest://login-callback#...` redirect (implicit flow: e-mail
 * confirmation or password recovery) and returns the signed-in session, or
 * `null` when the link is malformed, expired or rejected by the server.
 *
 * supabase-kt's own `handleDeeplinks` looks the user up inside its internal
 * uncaught scope, so opening an expired or tampered link would crash the app
 * (uncaught `AuthRestException`). Doing the same steps here lets the caller
 * catch that, leave any existing session untouched and show a friendly notice.
 * The Activity calls this only for matching intents while Organization mode
 * is active, so Self mode stays completely offline.
 */
@OptIn(kotlin.time.ExperimentalTime::class)
internal suspend fun SupabaseClient.importClassNestAuthLink(intent: Intent): UserSession? {
    val data = intent.data ?: return null
    if (data.scheme != SupabaseClientFactory.AUTH_SCHEME) return null
    if (data.host != SupabaseClientFactory.AUTH_HOST) return null
    val fragment = data.fragment ?: return null
    if (fragment.isBlank()) return null

    val parsed = try {
        auth.parseSessionFromFragment(fragment)
    } catch (_: Exception) {
        // Malformed fragment / error redirect (e.g. error=access_denied).
        null
    } ?: return null

    val user = try {
        auth.retrieveUser(parsed.accessToken)
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        // Expired, forged or already-revoked token.
        return null
    }

    val session = parsed.copy(user = user)
    return try {
        auth.importSession(session, source = SessionSource.External)
        session
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (_: Exception) {
        null
    }
}
