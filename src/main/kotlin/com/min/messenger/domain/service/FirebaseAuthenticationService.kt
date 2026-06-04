package com.min.messenger.domain.service

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseToken
import com.min.messenger.config.FirebaseSettings
import com.min.messenger.domain.model.User
import com.min.messenger.domain.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mindrot.jbcrypt.BCrypt
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.time.Instant
import java.util.Locale
import java.util.UUID

class FirebaseAuthenticationService(
    private val settings: FirebaseSettings,
    private val users: UserRepository,
    private val matrixServerName: String,
) {
    private val app: FirebaseApp by lazy { initializeFirebaseApp() }

    suspend fun authenticate(idToken: String): User {
        val token = verify(idToken)
        check(token.isEmailVerified) { "Подтвердите email в Firebase перед входом" }
        val email = token.email?.trim()?.lowercase(Locale.ROOT)
            ?: error("Firebase token does not contain email")

        users.findByFirebaseUid(token.uid)?.let { return it }

        val existingByEmail = users.findByUsername(email)
        if (existingByEmail != null) {
            return if (existingByEmail.firebaseUid == null) {
                users.attachFirebaseUid(existingByEmail.id, token.uid) ?: existingByEmail
            } else {
                existingByEmail
            }
        }

        return users.create(
            User(
                id = UUID.randomUUID(),
                firebaseUid = token.uid,
                username = email,
                displayName = token.name?.takeIf { it.isNotBlank() } ?: email.substringBefore("@"),
                profileStatus = "",
                passwordHash = BCrypt.hashpw("firebase:${token.uid}", BCrypt.gensalt()),
                matrixUserId = "@${email.toMatrixLocalpart()}:$matrixServerName",
                preferredLanguage = "ru",
                createdAt = Instant.now(),
            )
        )
    }

    private suspend fun verify(idToken: String): FirebaseToken = withContext(Dispatchers.IO) {
        FirebaseAuth.getInstance(app).verifyIdToken(idToken)
    }

    private fun initializeFirebaseApp(): FirebaseApp {
        FirebaseApp.getApps().firstOrNull { it.name == FIREBASE_APP_NAME }?.let { return it }
        val credentials = when {
            !settings.credentialsJson.isNullOrBlank() ->
                ByteArrayInputStream(settings.credentialsJson.toByteArray()).use(GoogleCredentials::fromStream)
            !settings.credentialsPath.isNullOrBlank() ->
                FileInputStream(settings.credentialsPath).use(GoogleCredentials::fromStream)
            else -> GoogleCredentials.getApplicationDefault()
        }
        val options = FirebaseOptions.builder()
            .setCredentials(credentials)
            .build()
        return FirebaseApp.initializeApp(options, FIREBASE_APP_NAME)
    }

    private companion object {
        const val FIREBASE_APP_NAME = "min-server"
    }
}

private fun String.toMatrixLocalpart(): String =
    replace(Regex("[^a-z0-9_.=-]"), "_").take(64).trim('_').ifBlank { "user" }
