package com.min.messenger.data.repository

import com.min.messenger.domain.model.PendingRegistration
import com.min.messenger.domain.model.User
import com.min.messenger.domain.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.ResultSet
import java.sql.Timestamp
import java.util.UUID
import javax.sql.DataSource

class JdbcUserRepository(private val dataSource: DataSource) : UserRepository {
    override suspend fun create(user: User): User = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO users (id, firebase_uid, username, display_name, profile_status, password_hash, matrix_user_id, preferred_language, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, user.id)
                statement.setString(2, user.firebaseUid)
                statement.setString(3, user.username)
                statement.setString(4, user.displayName)
                statement.setString(5, user.profileStatus)
                statement.setString(6, user.passwordHash)
                statement.setString(7, user.matrixUserId)
                statement.setString(8, user.preferredLanguage)
                statement.setTimestamp(9, Timestamp.from(user.createdAt))
                statement.executeUpdate()
            }
        }
        user
    }

    override suspend fun findById(id: UUID): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM users WHERE id = ?").use { statement ->
                statement.setObject(1, id)
                statement.executeQuery().use { result -> if (result.next()) result.toUser() else null }
            }
        }
    }

    override suspend fun findByFirebaseUid(firebaseUid: String): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM users WHERE firebase_uid = ?").use { statement ->
                statement.setString(1, firebaseUid)
                statement.executeQuery().use { result -> if (result.next()) result.toUser() else null }
            }
        }
    }

    override suspend fun findByUsername(username: String): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM users WHERE lower(username) = lower(?)").use { statement ->
                statement.setString(1, username)
                statement.executeQuery().use { result -> if (result.next()) result.toUser() else null }
            }
        }
    }

    override suspend fun attachFirebaseUid(userId: UUID, firebaseUid: String): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("UPDATE users SET firebase_uid = ? WHERE id = ?").use { statement ->
                statement.setString(1, firebaseUid)
                statement.setObject(2, userId)
                statement.executeUpdate()
            }
        }
        findById(userId)
    }

    override suspend fun updateProfile(
        userId: UUID,
        username: String,
        displayName: String,
        profileStatus: String,
        matrixUserId: String,
    ): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                UPDATE users
                SET username = ?, display_name = ?, profile_status = ?, matrix_user_id = ?
                WHERE id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, username)
                statement.setString(2, displayName)
                statement.setString(3, profileStatus)
                statement.setString(4, matrixUserId)
                statement.setObject(5, userId)
                statement.executeUpdate()
            }
        }
        findById(userId)
    }

    override suspend fun search(query: String, limit: Int): List<User> = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT * FROM users
                WHERE lower(username) LIKE lower(?) OR lower(display_name) LIKE lower(?)
                ORDER BY username
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                val pattern = "%${query.trim()}%"
                statement.setString(1, pattern)
                statement.setString(2, pattern)
                statement.setInt(3, limit)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) add(result.toUser())
                    }
                }
            }
        }
    }

    override suspend fun upsertPendingRegistration(registration: PendingRegistration): Unit = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO pending_registrations
                    (email, display_name, password_hash, code_hash, preferred_language, expires_at, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (email) DO UPDATE SET
                    display_name = EXCLUDED.display_name,
                    password_hash = EXCLUDED.password_hash,
                    code_hash = EXCLUDED.code_hash,
                    preferred_language = EXCLUDED.preferred_language,
                    expires_at = EXCLUDED.expires_at,
                    created_at = EXCLUDED.created_at
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, registration.email)
                statement.setString(2, registration.displayName)
                statement.setString(3, registration.passwordHash)
                statement.setString(4, registration.codeHash)
                statement.setString(5, registration.preferredLanguage)
                statement.setTimestamp(6, Timestamp.from(registration.expiresAt))
                statement.setTimestamp(7, Timestamp.from(registration.createdAt))
                statement.executeUpdate()
            }
        }
    }

    override suspend fun findPendingRegistration(email: String): PendingRegistration? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM pending_registrations WHERE lower(email) = lower(?)").use { statement ->
                statement.setString(1, email)
                statement.executeQuery().use { result -> if (result.next()) result.toPendingRegistration() else null }
            }
        }
    }

    override suspend fun deletePendingRegistration(email: String): Unit = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("DELETE FROM pending_registrations WHERE lower(email) = lower(?)").use { statement ->
                statement.setString(1, email)
                statement.executeUpdate()
            }
        }
    }
}

private fun ResultSet.toUser(): User = User(
    id = getObject("id", UUID::class.java),
    firebaseUid = getString("firebase_uid"),
    username = getString("username"),
    displayName = getString("display_name"),
    profileStatus = getString("profile_status"),
    passwordHash = getString("password_hash"),
    matrixUserId = getString("matrix_user_id"),
    preferredLanguage = getString("preferred_language"),
    createdAt = getTimestamp("created_at").toInstant(),
)

private fun ResultSet.toPendingRegistration(): PendingRegistration = PendingRegistration(
    email = getString("email"),
    displayName = getString("display_name"),
    passwordHash = getString("password_hash"),
    codeHash = getString("code_hash"),
    preferredLanguage = getString("preferred_language"),
    expiresAt = getTimestamp("expires_at").toInstant(),
    createdAt = getTimestamp("created_at").toInstant(),
)
