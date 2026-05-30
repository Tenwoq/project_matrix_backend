package com.min.messenger.domain.service

import com.min.messenger.domain.model.AuthResponse
import com.min.messenger.domain.model.User
import com.min.messenger.domain.model.toDto
import com.min.messenger.domain.repository.UserRepository
import org.mindrot.jbcrypt.BCrypt
import java.time.Instant
import java.util.Locale
import java.util.UUID

class AuthService(
    private val users: UserRepository,
    private val jwt: JwtService,
    private val matrixServerName: String,
) {
    suspend fun register(username: String, password: String, displayName: String, language: String): AuthResponse {
        val normalizedUsername = username.trim().lowercase(Locale.ROOT)
        require(normalizedUsername.matches(Regex("[a-z0-9_.@-]{3,80}"))) {
            "Login must contain 3-80 latin letters, digits, dots, hyphens, underscores or @"
        }
        require(password.length >= 6) { "Password must contain at least 6 characters" }
        require(displayName.trim().length in 2..80) { "Display name must contain 2-80 characters" }
        check(users.findByUsername(normalizedUsername) == null) { "Username is already taken" }

        val user = users.create(
            User(
                id = UUID.randomUUID(),
                username = normalizedUsername,
                displayName = displayName.trim(),
                passwordHash = BCrypt.hashpw(password, BCrypt.gensalt()),
                matrixUserId = "@${normalizedUsername.toMatrixLocalpart()}:$matrixServerName",
                preferredLanguage = if (language == "en") "en" else "ru",
                createdAt = Instant.now(),
            )
        )
        return AuthResponse(jwt.createToken(user.id), user.toDto())
    }

    suspend fun login(username: String, password: String): AuthResponse {
        val user = users.findByUsername(username.trim().lowercase(Locale.ROOT))
            ?: error("Invalid username or password")
        check(BCrypt.checkpw(password, user.passwordHash)) { "Invalid username or password" }
        return AuthResponse(jwt.createToken(user.id), user.toDto())
    }
}

private fun String.toMatrixLocalpart(): String =
    replace(Regex("[^a-z0-9_.=-]"), "_").take(64).trim('_').ifBlank { "user" }
