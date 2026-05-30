package com.min.messenger.domain.service

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.min.messenger.config.JwtSettings
import java.time.Instant
import java.util.Date
import java.util.UUID

class JwtService(private val settings: JwtSettings) {
    private val algorithm = Algorithm.HMAC256(settings.secret)

    fun createToken(userId: UUID): String {
        val now = Instant.now()
        return JWT.create()
            .withIssuer(settings.issuer)
            .withAudience(settings.audience)
            .withSubject(userId.toString())
            .withIssuedAt(Date.from(now))
            .withExpiresAt(Date.from(now.plusSeconds(60L * 60L * 24L * 30L)))
            .sign(algorithm)
    }

    fun verifier() = JWT
        .require(algorithm)
        .withIssuer(settings.issuer)
        .withAudience(settings.audience)
        .build()

    fun userIdFromToken(token: String): UUID? = runCatching {
        UUID.fromString(verifier().verify(token).subject)
    }.getOrNull()
}
