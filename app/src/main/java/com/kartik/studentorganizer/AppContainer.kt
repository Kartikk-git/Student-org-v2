package com.kartik.studentorganizer

import android.content.Context
import com.kartik.studentorganizer.core.data.attachments.NoteAttachmentStore
import com.kartik.studentorganizer.core.notifications.ReminderScheduler
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.AuthRepository
import com.kartik.studentorganizer.core.data.repository.OrganizerRepository
import com.kartik.studentorganizer.core.data.repository.ProfileRepository
import com.kartik.studentorganizer.core.data.repository.UserRepository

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
}
