package com.min.messenger.presentation.http

import com.min.messenger.domain.model.DirectChatRequest
import com.min.messenger.domain.model.LoginRequest
import com.min.messenger.domain.model.RegisterRequest
import com.min.messenger.domain.model.ConfirmRegistrationRequest
import com.min.messenger.domain.model.SendMessageRequest
import com.min.messenger.domain.model.toDto
import com.min.messenger.domain.repository.UserRepository
import com.min.messenger.domain.service.AuthService
import com.min.messenger.domain.service.ChatService
import com.min.messenger.domain.service.JwtService
import com.min.messenger.presentation.ws.ChatEventBroker
import com.min.messenger.presentation.ws.chatEventsRoute
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.util.UUID

fun Application.configureRoutes(
    authService: AuthService,
    chatService: ChatService,
    userRepository: UserRepository,
    jwtService: JwtService,
    broker: ChatEventBroker,
) {
    routing {
        get("/") {
            call.respond(mapOf("status" to "MIN server is running"))
        }

        route("/api/auth") {
            post("/register/request-code") {
                val request = call.receive<RegisterRequest>()
                call.respond(authService.requestRegistrationCode(request.username, request.password, request.displayName, request.language))
            }

            post("/register/confirm") {
                val request = call.receive<ConfirmRegistrationRequest>()
                call.respond(HttpStatusCode.Created, authService.confirmRegistration(request.email, request.code))
            }

            post("/login") {
                val request = call.receive<LoginRequest>()
                call.respond(authService.login(request.username, request.password))
            }
        }

        authenticate("auth-jwt") {
            get("/api/profile") {
                val user = userRepository.findById(call.userId()) ?: error("User not found")
                call.respond(user.toDto())
            }

            get("/api/users/search") {
                val query = call.request.queryParameters["query"].orEmpty()
                call.respond(userRepository.search(query).filterNot { it.id == call.userId() }.map { it.toDto() })
            }

            route("/api/chats") {
                get {
                    call.respond(chatService.listChats(call.userId()))
                }

                post("/direct") {
                    val request = call.receive<DirectChatRequest>()
                    call.respond(HttpStatusCode.Created, chatService.getOrCreateDirectChat(call.userId(), UUID.fromString(request.userId)))
                }

                get("/{chatId}/messages") {
                    call.respond(chatService.listMessages(call.userId(), call.chatId()))
                }

                post("/{chatId}/messages") {
                    val request = call.receive<SendMessageRequest>()
                    call.respond(HttpStatusCode.Created, chatService.sendMessage(call.userId(), call.chatId(), request.body))
                }
            }
        }

        chatEventsRoute(chatService, jwtService, broker)
    }
}

private fun ApplicationCall.userId(): UUID =
    UUID.fromString(principal<JWTPrincipal>()?.subject ?: error("Unauthorized"))

private fun ApplicationCall.chatId(): UUID =
    UUID.fromString(parameters["chatId"] ?: throw IllegalArgumentException("Invalid chat id"))
