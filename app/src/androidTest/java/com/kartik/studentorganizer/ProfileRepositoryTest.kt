package com.kartik.studentorganizer

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kartik.studentorganizer.core.data.local.AppDatabase
import com.kartik.studentorganizer.core.data.local.entity.StudentProfile
import com.kartik.studentorganizer.core.data.local.entity.User
import com.kartik.studentorganizer.core.data.repository.ProfileRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: ProfileRepository
    private var userId: Long = 0L

    @Before
    fun setUp() = runBlocking {
        val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProfileRepository(db.studentProfileDao())
        userId = db.userDao().insert(
            User(
                name = "Ada Lovelace",
                email = "ada@example.com",
                passwordHash = "pbkdf2:test",
            ),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun savingProfileNormalizesFieldsAndMarksSetupComplete() = runBlocking {
        assertFalse(repository.hasProfile(userId))

        repository.save(
            StudentProfile(
                userId = userId,
                rollNumber = " cs22b1042 ",
                programme = " B.Tech ",
                branch = " Computer Science ",
                year = 2,
                semester = 3,
                section = " a ",
                phone = "+91 98765 43210",
                guardianPhone = "98765-43210",
                address = "  Hostel B  ",
            ),
        )

        assertTrue(repository.hasProfile(userId))
        val stored = repository.get(userId)!!
        assertEquals("CS22B1042", stored.rollNumber)
        assertEquals("B.Tech", stored.programme)
        assertEquals("Computer Science", stored.branch)
        assertEquals("A", stored.section)
        assertEquals("+919876543210", stored.phone)
        assertEquals("9876543210", stored.guardianPhone)
        assertEquals("Hostel B", stored.address)
    }

    @Test
    fun savingAgainUpdatesTheSameRowInsteadOfDuplicating() = runBlocking {
        val profile = StudentProfile(
            userId = userId,
            rollNumber = "CS22B1042",
            programme = "B.Tech",
            branch = "Computer Science",
            year = 2,
            semester = 3,
            section = "A",
            phone = "9876543210",
        )
        val firstId = repository.save(profile)
        val secondId = repository.save(profile.copy(year = 3, semester = 5))

        assertEquals(firstId, secondId)
        assertEquals(3, repository.get(userId)!!.year)
        assertEquals(5, repository.get(userId)!!.semester)
    }

    @Test
    fun deletingUserCascadesToProfile() = runBlocking {
        repository.save(
            StudentProfile(
                userId = userId,
                rollNumber = "CS22B1042",
                programme = "B.Tech",
                branch = "Computer Science",
                year = 2,
                semester = 3,
                section = "A",
                phone = "9876543210",
            ),
        )

        db.userDao().deleteById(userId)

        assertFalse(repository.hasProfile(userId))
    }
}
