package com.min.messenger.presentation.ws

import com.min.messenger.domain.service.ChatService
import com.min.messenger.domain.service.JwtService
import io.ktor.server.routing.Route
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

fun Route.chatEventsRoute(chatService: ChatService, jwtService: JwtService, broker: ChatEventBroker) {
    webSocket("/api/chats/{chatId}/events") {
        val token = call.request.queryParameters["token"]
        val userId = token?.let(jwtService::userIdFromToken)
        val chatId = call.parameters["chatId"]?.let(UUID::fromString)
        if (userId == null || chatId == null) {
            close()
            return@webSocket
        }

        chatService.listMessages(userId, chatId)
        val collector = launch {
            broker.events(chatId).collect { message ->
                send(Frame.Text(Json.encodeToString(message)))
            }
        }

        try {
            while (true) {
                incoming.receive()
            }
        } finally {
            collector.cancel()
        }
    }
}
