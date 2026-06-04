package com.min.messenger

import com.min.messenger.config.AppSettings
import com.min.messenger.data.db.DatabaseFactory
import com.min.messenger.data.db.SchemaMigrator
import com.min.messenger.data.repository.JdbcChatRepository
import com.min.messenger.data.repository.JdbcUserRepository
import com.min.messenger.domain.service.ChatService
import com.min.messenger.domain.service.FirebaseAuthenticationService
import com.min.messenger.presentation.http.configureHttp
import com.min.messenger.presentation.http.configureRoutes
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

    val userRepository = JdbcUserRepository(dataSource)
    val chatRepository = JdbcChatRepository(dataSource)
    val broker = ChatEventBroker()
    val firebaseAuthentication = FirebaseAuthenticationService(settings.firebase, userRepository, settings.matrixServerName)
    val chatService = ChatService(chatRepository, userRepository, broker)

    configureSerialization()
    configureHttp()
    configureStatusPages()
    configureWebSockets()
    configureRoutes(firebaseAuthentication, chatService, userRepository, broker, settings.matrixServerName)
}
