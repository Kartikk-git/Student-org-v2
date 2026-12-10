package com.kartik.studentorganizer.core.data.repository

import com.kartik.studentorganizer.core.data.local.dao.UserDao
import com.kartik.studentorganizer.core.data.local.entity.User
import com.kartik.studentorganizer.core.security.EmailNormalizer

/**
 * Thin, password-agnostic wrapper around [UserDao]. Hashing and session rules live
 * in `AuthRepository` so this class stays easy to reuse for editable profiles later.
 */
class UserRepository(private val userDao: UserDao) {

    suspend fun findById(id: Long): User? = userDao.findById(id)

    suspend fun findByEmail(email: String): User? =
        userDao.findByEmail(EmailNormalizer.normalize(email))

    suspend fun create(user: User): Long = userDao.insert(user)

    suspend fun update(user: User) = userDao.update(user)

    suspend fun deleteById(id: Long): Int = userDao.deleteById(id)

    suspend fun count(): Int = userDao.count()
}
