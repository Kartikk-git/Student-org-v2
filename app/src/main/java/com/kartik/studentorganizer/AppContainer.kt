package com.kartik.studentorganizer

import android.content.Context
import android.content.Intent
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.AuthRepository
import com.kartik.studentorganizer.core.data.repository.OrganizationAuthRepository
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.data.repository.PortalRepository
import com.kartik.studentorganizer.core.data.repository.ProfileRepository
import com.kartik.studentorganizer.core.data.repository.UserRepository
import com.kartik.studentorganizer.core.model.AppMode
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.remote.SupabaseClientFactory
import com.kartik.studentorganizer.core.remote.importClassNestAuthLink
import io.github.jan.supabase.SupabaseClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manual dependency container. One instance lives on the Application,
 * so every future ViewModel can be created with a simple factory.
 */
class AppContainer(context: Context) {
    val preferences: AppPreferences = AppPreferences(context)

    private val database: AppDatabase by lazy { AppDatabase.get(context) }

    val noteAttachmentStore: NoteAttachmentStore by lazy {
        NoteAttachmentStore(context.applicationContext)
    }

    val organizerRepository: OrganizerRepository by lazy {
        OrganizerRepository(
            database = database,
            attachments = noteAttachmentStore,
        )
    }

    val userRepository: UserRepository by lazy {
        UserRepository(database.userDao())
    }

    val authRepository: AuthRepository by lazy {
        AuthRepository(userRepository, preferences)
    }

    val profileRepository: ProfileRepository by lazy {
        ProfileRepository(database.studentProfileDao())
    }

    val reminderScheduler: ReminderScheduler by lazy {
        ReminderScheduler(
            context = context.applicationContext,
            repository = organizerRepository,
            preferences = preferences,
        )
    }

    /**
     * Created lazily and only from Organization-mode paths. Self mode never
     * touches this property, so building the client cannot trigger Supabase
     * session restore or refresh calls while the user is in Self mode.
     */
    internal val supabaseClient: SupabaseClient? by lazy {
        SupabaseClientFactory.create(
            url = BuildConfig.SUPABASE_URL,
            publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        )
    }

    val organizationAuthRepository: OrganizationAuthRepository by lazy {
        OrganizationAuthRepository(supabaseClient)
    }

    /**
     * Organization-mode portal data owner. Built lazily so Self mode never
     * instantiates the Supabase client through this property.
     */
    val portalRepository: PortalRepository by lazy {
        PortalRepository(supabaseClient)
    }

    private val _passwordRecovery = MutableStateFlow(false)

    /** True after a recovery deep link opened a session that still needs a new password. */
    val passwordRecovery: StateFlow<Boolean> = _passwordRecovery.asStateFlow()

    fun clearPasswordRecovery() {
        _passwordRecovery.value = false
    }

    private val _authLinkNotice = MutableStateFlow<String?>(null)

    /**
     * Friendly message for an auth redirect that could not be used (expired,
     * already used or malformed link). Shown on the portal chooser so the
     * student can start a fresh password reset.
     */
    val authLinkNotice: StateFlow<String?> = _authLinkNotice.asStateFlow()

    fun clearAuthLinkNotice() {
        _authLinkNotice.value = null
    }

    /**
     * Handles Auth redirect intents only while Organization mode is selected
     * and the redirect matches `classnest://login-callback`.
     *
     * Returns true only when a session was imported. Never throws: a bad or
     * expired link sets [authLinkNotice] instead of crashing the app.
     */
    internal suspend fun handleAuthDeepLink(intent: Intent): Boolean {
        if (preferences.appMode.value != AppMode.ORGANIZATION) return false
        if (!SupabaseClientFactory.isAuthRedirect(intent)) return false
        val client = supabaseClient ?: return false
        val isRecovery = SupabaseClientFactory.isPasswordRecovery(intent)
        val session = client.importClassNestAuthLink(intent)
        if (session == null) {
            _authLinkNotice.value = INVALID_AUTH_LINK_MESSAGE
            return false
        }
        _authLinkNotice.value = null
        if (isRecovery) _passwordRecovery.value = true
        return true
    }

    private companion object {
        const val INVALID_AUTH_LINK_MESSAGE =
            "That link has expired or was already used. Request a new password " +
                "reset from your portal sign-in screen."
    }
}
