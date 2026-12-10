package com.kartik.studentorganizer

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.prefs.AppPreferences
import com.kartik.studentorganizer.core.data.repository.AuthOutcome
import com.kartik.studentorganizer.core.data.repository.AuthRepository
import com.kartik.studentorganizer.core.data.repository.UserRepository
import com.kartik.studentorganizer.core.security.PasswordHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end checks against an in-memory Room database and an isolated prefs file.
 * Covers the Step 2 acceptance criteria without touching the real app data.
 */
@RunWith(AndroidJUnit4::class)
class AuthRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var context: Context
    private lateinit var prefsName: String
    private lateinit var preferences: AppPreferences
    private lateinit var repository: AuthRepository

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefsName = "auth_test_${System.nanoTime()}"
        preferences = AppPreferences(context, prefsName)
        repository = AuthRepository(UserRepository(db.userDao()), preferences)
    }

    @After
    fun tearDown() {
        db.close()
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun registerNormalizesEmailAndPersistsSession() = runBlocking {
        val outcome = repository.register("Ada Lovelace", "  Ada@Example.COM ", "analytical1")

        assertTrue(outcome is AuthOutcome.Success)
        val user = (outcome as AuthOutcome.Success).user
        assertEquals("ada@example.com", user.email)
        assertEquals("Ada Lovelace", user.name)
        assertEquals(com.kartik.studentorganizer.core.model.UserRole.STUDENT, user.role)
        assertTrue(preferences.isLoggedIn.value)
        assertEquals(user.id, preferences.userId.value)
        assertEquals("ada@example.com", preferences.email.value)
    }

    @Test
    fun duplicateEmailIsRejectedRegardlessOfCase() = runBlocking {
        repository.register("Ada", "ada@example.com", "analytical1")
        preferences.signOut()

        val duplicate = repository.register("Ada Again", "ADA@example.COM", "analytical1")

        assertTrue(duplicate is AuthOutcome.EmailTaken)
    }

    @Test
    fun loginVerifiesPasswordAndRejectsWrongOne() = runBlocking {
        val registered = repository.register("Kartik", "kartik@example.com", "semester1")
        preferences.signOut()

        val wrong = repository.login("kartik@example.com", "not-the-password")
        assertTrue(wrong is AuthOutcome.InvalidCredentials)
        assertFalse(preferences.isLoggedIn.value)

        val success = repository.login("KARTIK@example.com", "semester1")
        assertTrue(success is AuthOutcome.Success)
        assertEquals((registered as AuthOutcome.Success).user.id, (success as AuthOutcome.Success).user.id)
        assertTrue(preferences.isLoggedIn.value)
    }

    @Test
    fun storedPasswordIsHashedAndNeverPlaintext() = runBlocking {
        repository.register("Kartik", "kartik@example.com", "semester1")

        val stored = db.userDao().findByEmail("kartik@example.com")!!
        assertTrue(PasswordHasher.isHashed(stored.passwordHash))
        assertFalse(stored.passwordHash.contains("semester1"))
        assertTrue(PasswordHasher.verify("semester1", stored.passwordHash))
    }

    @Test
    fun revalidateSignsOutWhenAccountRowIsGone() = runBlocking {
        val outcome = repository.register("Kartik", "kartik@example.com", "semester1")
        db.userDao().deleteById((outcome as AuthOutcome.Success).user.id)

        repository.revalidateSession()

        assertFalse(preferences.isLoggedIn.value)
        assertEquals(0L, preferences.userId.value)
        assertEquals("", preferences.email.value)
    }

    @Test
    fun revalidateKeepsAValidSession() = runBlocking {
        repository.register("Kartik", "kartik@example.com", "semester1")

        repository.revalidateSession()

        assertTrue(preferences.isLoggedIn.value)
        assertEquals("Kartik", preferences.displayName.value)
    }

    @Test
    fun revalidateSignsOutALegacySessionWithoutAUserId() = runBlocking {
        preferences.signIn(
            userId = 0L,
            displayName = "Old Session",
            email = "old@example.com",
        )

        repository.revalidateSession()

        assertFalse(preferences.isLoggedIn.value)
        assertEquals(0L, preferences.userId.value)
        assertEquals("", preferences.email.value)
    }
}
