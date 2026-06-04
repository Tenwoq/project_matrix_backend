package com.min.messenger.config

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class AppSettings(
    val database: DatabaseSettings,
    val firebase: FirebaseSettings,
    val jwt: JwtSettings,
    val matrixServerName: String,
) {
    companion object {
        fun load(): AppSettings {
            return AppSettings(
                database = DatabaseSettings.fromUrl(readRequired("MIN_DATABASE_URL")),
                firebase = FirebaseSettings(
                    credentialsPath = read("MIN_FIREBASE_CREDENTIALS_PATH") ?: read("GOOGLE_APPLICATION_CREDENTIALS"),
                    credentialsJson = read("MIN_FIREBASE_CREDENTIALS_JSON"),
                ),
                jwt = JwtSettings(
                    secret = readRequired("MIN_JWT_SECRET"),
                    issuer = read("MIN_JWT_ISSUER") ?: "min-messenger",
                    audience = read("MIN_JWT_AUDIENCE") ?: "min-mobile-client",
                    realm = read("MIN_JWT_REALM") ?: "MIN Messenger",
                ),
                matrixServerName = read("MIN_MATRIX_SERVER_NAME") ?: "min.local",
            )
        }
    }
}

data class FirebaseSettings(
    val credentialsPath: String?,
    val credentialsJson: String?,
)

data class JwtSettings(
    val secret: String,
    val issuer: String,
    val audience: String,
    val realm: String,
)

data class DatabaseSettings(
    val jdbcUrl: String,
    val username: String,
    val password: String,
) {
    companion object {
        fun fromUrl(rawUrl: String): DatabaseSettings {
            if (rawUrl.startsWith("jdbc:")) {
                return DatabaseSettings(rawUrl, read("MIN_DATABASE_USER") ?: "", read("MIN_DATABASE_PASSWORD") ?: "")
            }

            val uri = URI(rawUrl)
            val userInfo = uri.userInfo?.split(":", limit = 2)
                ?: error("MIN_DATABASE_URL must contain database user and password")
            val query = uri.rawQuery
                ?.split("&")
                ?.filterNot { it.startsWith("channel_binding=") }
                ?.joinToString("&")
                ?.takeIf { it.isNotBlank() }
                ?.let { "?$it" }
                ?: ""
            val port = if (uri.port == -1) "" else ":${uri.port}"
            val jdbcUrl = "jdbc:postgresql://${uri.host}$port${uri.path}$query"
            return DatabaseSettings(
                jdbcUrl = jdbcUrl,
                username = decode(userInfo[0]),
                password = decode(userInfo.getOrElse(1) { "" }),
            )
        }

        private fun decode(value: String): String =
            URLDecoder.decode(value, StandardCharsets.UTF_8)
    }
}

private fun read(name: String): String? = System.getenv(name) ?: System.getProperty(name)

private fun readRequired(name: String): String =
    read(name)?.takeIf { it.isNotBlank() } ?: error("$name is required")
