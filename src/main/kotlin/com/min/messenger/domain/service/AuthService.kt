package com.min.messenger.domain.service

import com.min.messenger.domain.model.AuthResponse
import com.min.messenger.domain.model.CodeResponse
import com.min.messenger.domain.model.PendingRegistration
import com.min.messenger.domain.model.User
import com.min.messenger.domain.model.toDto
import com.min.messenger.domain.repository.UserRepository
import org.mindrot.jbcrypt.BCrypt
import java.security.SecureRandom
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

class AuthService(
    private val users: UserRepository,
    private val jwt: JwtService,
    private val matrixServerName: String,
    private val emailSender: EmailSender,
) {
    private val random = SecureRandom()

    suspend fun requestRegistrationCode(username: String, password: String, displayName: String, language: String): CodeResponse {
        val email = username.normalizeEmail()
        validateRegistration(email, password, displayName)
        check(users.findByUsername(email) == null) { emailAlreadyUsedMessage(language) }

        val code = (random.nextInt(900_000) + 100_000).toString()
        val preferredLanguage = if (language == "en") "en" else "ru"
        val now = Instant.now()

        users.upsertPendingRegistration(
            PendingRegistration(
                email = email,
                displayName = displayName.trim(),
                passwordHash = BCrypt.hashpw(password, BCrypt.gensalt()),
                codeHash = BCrypt.hashpw(code, BCrypt.gensalt()),
                preferredLanguage = preferredLanguage,
                expiresAt = now.plus(10, ChronoUnit.MINUTES),
                createdAt = now,
            )
        )
        emailSender.sendRegistrationCode(email, code, preferredLanguage)
        return CodeResponse(if (preferredLanguage == "en") "Confirmation code sent" else "Код подтверждения отправлен")
    }

    suspend fun confirmRegistration(email: String, code: String): AuthResponse {
        val normalizedEmail = email.normalizeEmail()
        val pending = users.findPendingRegistration(normalizedEmail) ?: error("Confirmation code was not requested")
        check(pending.expiresAt.isAfter(Instant.now())) { "Confirmation code has expired" }
        check(BCrypt.checkpw(code.trim(), pending.codeHash)) { "Invalid confirmation code" }
        check(users.findByUsername(normalizedEmail) == null) { emailAlreadyUsedMessage(pending.preferredLanguage) }

        val user = users.create(
            User(
                id = UUID.randomUUID(),
                username = normalizedEmail,
                displayName = pending.displayName,
                passwordHash = pending.passwordHash,
                matrixUserId = "@${normalizedEmail.toMatrixLocalpart()}:$matrixServerName",
                preferredLanguage = pending.preferredLanguage,
                createdAt = Instant.now(),
            )
        )
        users.deletePendingRegistration(normalizedEmail)
        return AuthResponse(jwt.createToken(user.id), user.toDto())
    }

    suspend fun login(username: String, password: String): AuthResponse {
        val user = users.findByUsername(username.trim().lowercase(Locale.ROOT))
            ?: error("Invalid username or password")
        check(BCrypt.checkpw(password, user.passwordHash)) { "Invalid username or password" }
        return AuthResponse(jwt.createToken(user.id), user.toDto())
    }
}

private fun validateRegistration(email: String, password: String, displayName: String) {
    require(email.matches(Regex("[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", RegexOption.IGNORE_CASE))) {
        "Enter a valid email"
    }
    require(email.length <= 80) { "Email must be 80 characters or fewer" }
    require(password.length >= 6) { "Password must contain at least 6 characters" }
    require(displayName.trim().length in 2..80) { "Display name must contain 2-80 characters" }
}

private fun String.normalizeEmail(): String = trim().lowercase(Locale.ROOT)

private fun emailAlreadyUsedMessage(language: String): String =
    if (language == "en") "Email is already used for another account" else "Email уже используется для другого аккаунта"

private fun String.toMatrixLocalpart(): String =
    replace(Regex("[^a-z0-9_.=-]"), "_").take(64).trim('_').ifBlank { "user" }
