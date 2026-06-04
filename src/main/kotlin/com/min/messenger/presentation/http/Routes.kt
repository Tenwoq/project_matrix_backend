package com.min.messenger.presentation.http

import com.min.messenger.domain.model.FirebaseAuthRequest
import com.min.messenger.domain.model.DirectChatRequest
import com.min.messenger.domain.model.SendMessageRequest
import com.min.messenger.domain.model.UpdateProfileRequest
import com.min.messenger.domain.model.toDto
import com.min.messenger.domain.repository.UserRepository
import com.min.messenger.domain.service.ChatService
import com.min.messenger.domain.service.FirebaseAuthenticationService
import com.min.messenger.presentation.ws.ChatEventBroker
import com.min.messenger.presentation.ws.chatEventsRoute
import io.ktor.http.HttpStatusCode
import io.ktor.http.HttpHeaders
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import java.util.Locale
import java.util.UUID

fun Application.configureRoutes(
    firebaseAuthentication: FirebaseAuthenticationService,
    chatService: ChatService,
    userRepository: UserRepository,
    broker: ChatEventBroker,
    matrixServerName: String,
) {
    routing {
        get("/") {
            call.respond(mapOf("status" to "MIN server is running"))
        }

        route("/api/auth") {
            post("/firebase") {
                val request = call.receive<FirebaseAuthRequest>()
                val user = firebaseAuthentication.authenticate(request.idToken)
                call.respond(com.min.messenger.domain.model.AuthResponse(request.idToken, user.toDto()))
            }
        }

        route("/api") {
            get("/profile") {
                val user = call.firebaseUser(firebaseAuthentication)
                call.respond(user.toDto())
            }

            put("/profile") {
                val user = call.firebaseUser(firebaseAuthentication)
                val request = call.receive<UpdateProfileRequest>()
                val username = normalizeUsername(request.username, user.username)
                val displayName = request.displayName.trim().take(80)
                val profileStatus = request.profileStatus.trim().take(140)
                require(displayName.isNotBlank()) { "Display name is required" }
                val existing = userRepository.findByUsername(username)
                require(existing == null || existing.id == user.id) { "Nickname is already used" }
                val updated = userRepository.updateProfile(
                    user.id,
                    username,
                    displayName,
                    profileStatus,
                    "@${username.toMatrixLocalpart()}:$matrixServerName",
                )
                    ?: throw IllegalArgumentException("User not found")
                call.respond(updated.toDto())
            }

            get("/users/search") {
                val owner = call.firebaseUser(firebaseAuthentication)
                val query = call.request.queryParameters["query"].orEmpty()
                call.respond(userRepository.search(query).filterNot { it.id == owner.id }.map { it.toDto() })
            }

            route("/chats") {
                get {
                    call.respond(chatService.listChats(call.firebaseUser(firebaseAuthentication).id))
                }

                post("/direct") {
                    val owner = call.firebaseUser(firebaseAuthentication)
                    val request = call.receive<DirectChatRequest>()
                    call.respond(HttpStatusCode.Created, chatService.getOrCreateDirectChat(owner.id, UUID.fromString(request.userId)))
                }

                get("/{chatId}/messages") {
                    call.respond(chatService.listMessages(call.firebaseUser(firebaseAuthentication).id, call.chatId()))
                }

                post("/{chatId}/messages") {
                    val owner = call.firebaseUser(firebaseAuthentication)
                    val request = call.receive<SendMessageRequest>()
                    call.respond(HttpStatusCode.Created, chatService.sendMessage(owner.id, call.chatId(), request.body))
                }

                put("/{chatId}/messages/read") {
                    val owner = call.firebaseUser(firebaseAuthentication)
                    call.respond(chatService.markMessagesRead(owner.id, call.chatId()))
                }

                delete("/{chatId}/messages/{messageId}") {
                    val owner = call.firebaseUser(firebaseAuthentication)
                    val messageId = UUID.fromString(call.parameters["messageId"] ?: throw IllegalArgumentException("Invalid message id"))
                    val scope = call.request.queryParameters["scope"].orEmpty().ifBlank { "me" }
                    val deleted = chatService.deleteMessage(owner.id, call.chatId(), messageId, scope)
                    if (deleted == null) {
                        call.respond(HttpStatusCode.NoContent)
                    } else {
                        call.respond(deleted)
                    }
                }
            }
        }

        chatEventsRoute(chatService, firebaseAuthentication, broker)
    }
}

private suspend fun ApplicationCall.firebaseUser(firebaseAuthentication: FirebaseAuthenticationService) =
    firebaseAuthentication.authenticate(bearerToken())

private fun ApplicationCall.bearerToken(): String {
    val header = request.headers[HttpHeaders.Authorization].orEmpty()
    return header.removePrefix("Bearer ").takeIf { it != header && it.isNotBlank() }
        ?: throw IllegalArgumentException("Missing Firebase bearer token")
}

private fun ApplicationCall.chatId(): UUID =
    UUID.fromString(parameters["chatId"] ?: throw IllegalArgumentException("Invalid chat id"))

private fun normalizeUsername(value: String, current: String): String {
    val raw = value.trim().removePrefix("@").lowercase(Locale.ROOT)
    if (raw == current.lowercase(Locale.ROOT)) return current
    require(raw.matches(Regex("[a-z0-9_.]{3,32}"))) {
        "Nickname must be 3-32 characters: a-z, 0-9, underscore or dot"
    }
    return raw
}

private fun String.toMatrixLocalpart(): String =
    replace(Regex("[^a-z0-9_.=-]"), "_").take(64).trim('_').ifBlank { "user" }
