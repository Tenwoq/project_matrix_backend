package com.min.messenger.config

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

data class AppSettings(
    val database: DatabaseSettings,
    val email: EmailSettings,
    val jwt: JwtSettings,
    val matrixServerName: String,
) {
    companion object {
        fun load(): AppSettings {
            return AppSettings(
                database = DatabaseSettings.fromUrl(readRequired("MIN_DATABASE_URL")),
                email = EmailSettings(
                    mode = EmailMode.from(read("MIN_EMAIL_MODE")),
                    host = read("MIN_SMTP_HOST"),
                    port = read("MIN_SMTP_PORT")?.toIntOrNull() ?: 587,
                    username = read("MIN_SMTP_USERNAME"),
                    password = read("MIN_SMTP_PASSWORD"),
                    fromAddress = read("MIN_SMTP_FROM") ?: read("MIN_SMTP_USERNAME") ?: "no-reply@min.local",
                    startTls = read("MIN_SMTP_STARTTLS")?.toBooleanStrictOrNull() ?: true,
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

enum class EmailMode {
    SMTP,
    CONSOLE;

    companion object {
        fun from(raw: String?): EmailMode =
            if (raw.equals("console", ignoreCase = true)) CONSOLE else SMTP
    }
}

data class EmailSettings(
    val mode: EmailMode,
    val host: String?,
    val port: Int,
    val username: String?,
    val password: String?,
    val fromAddress: String,
    val startTls: Boolean,
) {
    val isConfigured: Boolean
        get() = !host.isNullOrBlank() && !username.isNullOrBlank() && !password.isNullOrBlank()
}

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
