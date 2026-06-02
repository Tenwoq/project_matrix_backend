package com.min.messenger.domain.service

import com.min.messenger.config.EmailSettings
import jakarta.mail.Authenticator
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

class SmtpEmailSender(private val settings: EmailSettings) : EmailSender {
    override fun sendRegistrationCode(email: String, code: String, language: String) {
        check(settings.isConfigured) {
            "SMTP is not configured. Set MIN_SMTP_HOST, MIN_SMTP_USERNAME, MIN_SMTP_PASSWORD and MIN_SMTP_FROM"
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
        Transport.send(message)
    }
}
