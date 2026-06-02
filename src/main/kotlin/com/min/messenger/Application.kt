package com.min.messenger

import com.min.messenger.config.AppSettings
import com.min.messenger.config.EmailMode
import com.min.messenger.data.db.DatabaseFactory
import com.min.messenger.data.db.SchemaMigrator
import com.min.messenger.data.repository.JdbcChatRepository
import com.min.messenger.data.repository.JdbcUserRepository
import com.min.messenger.domain.service.AuthService
import com.min.messenger.domain.service.ChatService
import com.min.messenger.domain.service.ConsoleEmailSender
import com.min.messenger.domain.service.JwtService
import com.min.messenger.domain.service.SmtpEmailSender
import com.min.messenger.presentation.http.configureHttp
import com.min.messenger.presentation.http.configureRoutes
import com.min.messenger.presentation.http.configureSecurity
import com.min.messenger.presentation.http.configureSerialization
import com.min.messenger.presentation.http.configureStatusPages
import com.min.messenger.presentation.http.configureWebSockets
import com.min.messenger.presentation.ws.ChatEventBroker
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopped
import io.ktor.server.netty.EngineMain

fun main(args: Array<String>) {
    EngineMain.main(args)
}

fun Application.module() {
    val settings = AppSettings.load()
    val dataSource = DatabaseFactory.create(settings.database)
    environment.monitor.subscribe(ApplicationStopped) {
        dataSource.close()
    }

    SchemaMigrator(dataSource).migrate()

    val jwtService = JwtService(settings.jwt)
    val userRepository = JdbcUserRepository(dataSource)
    val chatRepository = JdbcChatRepository(dataSource)
    val broker = ChatEventBroker()
    val emailSender = when (settings.email.mode) {
        EmailMode.CONSOLE -> ConsoleEmailSender()
        EmailMode.SMTP -> SmtpEmailSender(settings.email)
    }
    val authService = AuthService(userRepository, jwtService, settings.matrixServerName, emailSender)
    val chatService = ChatService(chatRepository, userRepository, broker)

    configureSerialization()
    configureHttp()
    configureStatusPages()
    configureWebSockets()
    configureSecurity(settings.jwt)
    configureRoutes(authService, chatService, userRepository, jwtService, broker)
}
