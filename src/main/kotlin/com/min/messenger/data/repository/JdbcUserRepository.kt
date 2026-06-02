package com.min.messenger.data.repository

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
                INSERT INTO users (id, username, display_name, password_hash, matrix_user_id, preferred_language, created_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, user.id)
                statement.setString(2, user.username)
                statement.setString(3, user.displayName)
                statement.setString(4, user.passwordHash)
                statement.setString(5, user.matrixUserId)
                statement.setString(6, user.preferredLanguage)
                statement.setTimestamp(7, Timestamp.from(user.createdAt))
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

    override suspend fun findByUsername(username: String): User? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM users WHERE lower(username) = lower(?)").use { statement ->
                statement.setString(1, username)
                statement.executeQuery().use { result -> if (result.next()) result.toUser() else null }
            }
        }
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
}

private fun ResultSet.toUser(): User = User(
    id = getObject("id", UUID::class.java),
    username = getString("username"),
    displayName = getString("display_name"),
    passwordHash = getString("password_hash"),
    matrixUserId = getString("matrix_user_id"),
    preferredLanguage = getString("preferred_language"),
    createdAt = getTimestamp("created_at").toInstant(),
)
