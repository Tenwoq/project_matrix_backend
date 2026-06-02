package com.min.messenger.domain.service

import com.min.messenger.config.EmailSettings
import jakarta.mail.Authenticator
import jakarta.mail.AuthenticationFailedException
import jakarta.mail.Message
import jakarta.mail.PasswordAuthentication
import jakarta.mail.Session
import jakarta.mail.Transport
import jakarta.mail.internet.InternetAddress
import jakarta.mail.internet.MimeMessage
import java.util.Properties

interface EmailSender {
    fun sendRegistrationCode(email: String, code: String, language: String)
}

class ConsoleEmailSender : EmailSender {
    override fun sendRegistrationCode(email: String, code: String, language: String) {
        println("MIN confirmation code for $email: $code")
    }
}

class SmtpEmailSender(private val settings: EmailSettings) : EmailSender {
    override fun sendRegistrationCode(email: String, code: String, language: String) {
        check(settings.isConfigured) {
            if (language == "en") {
                "SMTP is not configured"
            } else {
                "SMTP не настроен"
            }
        }

        val properties = Properties().apply {
            put("mail.smtp.auth", "true")
            put("mail.smtp.starttls.enable", settings.startTls.toString())
            put("mail.smtp.host", settings.host)
            put("mail.smtp.port", settings.port.toString())
        }
        val session = Session.getInstance(
            properties,
            object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication =
                    PasswordAuthentication(settings.username, settings.password)
            },
        )

        val subject = if (language == "en") "MIN confirmation code" else "Код подтверждения MIN"
        val body = if (language == "en") {
            "Your MIN confirmation code: $code\n\nThe code is valid for 10 minutes."
        } else {
            "Ваш код подтверждения MIN: $code\n\nКод действителен 10 минут."
        }

        val message = MimeMessage(session).apply {
            setFrom(InternetAddress(settings.fromAddress, "MIN"))
            setRecipients(Message.RecipientType.TO, InternetAddress.parse(email))
            setSubject(subject, Charsets.UTF_8.name())
            setText(body, Charsets.UTF_8.name())
        }
        try {
            Transport.send(message)
        } catch (cause: AuthenticationFailedException) {
            throw IllegalStateException(
                if (language == "en") {
                    "SMTP username or app password is incorrect"
                } else {
                    "Неверная почта SMTP или пароль приложения"
                },
                cause,
            )
        }
    }
}
