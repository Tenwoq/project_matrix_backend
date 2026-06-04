package com.min.messenger.domain.model

import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.UUID

data class User(
    val id: UUID,
    val firebaseUid: String?,
    val username: String,
    val displayName: String,
    val profileStatus: String,
    val passwordHash: String,
    val matrixUserId: String,
    val preferredLanguage: String,
    val createdAt: Instant,
)

data class Chat(
    val id: UUID,
    val firstUserId: UUID,
    val secondUserId: UUID,
    val createdAt: Instant,
)

data class Message(
    val id: UUID,
    val chatId: UUID,
    val senderId: UUID,
    val body: String,
    val matrixEventJson: String,
    val createdAt: Instant,
    val deliveredAt: Instant?,
    val readAt: Instant?,
    val deletedAt: Instant?,
)

@Serializable
data class FirebaseAuthRequest(val idToken: String)

data class PendingRegistration(
    val email: String,
    val displayName: String,
    val passwordHash: String,
    val codeHash: String,
    val preferredLanguage: String,
    val expiresAt: Instant,
    val createdAt: Instant,
)

@Serializable
data class UserDto(
    val id: String,
    val username: String,
    val displayName: String,
    val profileStatus: String,
    val matrixUserId: String,
)

@Serializable
data class UpdateProfileRequest(
    val username: String,
    val displayName: String,
    val profileStatus: String,
)

@Serializable
data class AuthResponse(
    val token: String,
    val user: UserDto,
)

@Serializable
data class RegisterRequest(
    val username: String,
    val password: String,
    val displayName: String,
    val language: String = "ru",
)

@Serializable
data class ConfirmRegistrationRequest(
    val email: String,
    val code: String,
)

@Serializable
data class CodeResponse(
    val message: String,
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
)

@Serializable
data class DirectChatRequest(val userId: String)

@Serializable
data class SendMessageRequest(val body: String)

@Serializable
data class ChatDto(
    val id: String,
    val companion: UserDto,
    val lastMessage: MessageDto? = null,
    val createdAt: String,
    val unreadCount: Int = 0,
)

@Serializable
data class MessageDto(
    val id: String,
    val chatId: String,
    val senderId: String,
    val body: String,
    val matrixEventJson: String,
    val createdAt: String,
    val deliveredAt: String? = null,
    val readAt: String? = null,
    val deletedAt: String? = null,
)

fun User.toDto(): UserDto = UserDto(
    id = id.toString(),
    username = username,
    displayName = displayName,
    profileStatus = profileStatus,
    matrixUserId = matrixUserId,
)

fun Message.toDto(): MessageDto = MessageDto(
    id = id.toString(),
    chatId = chatId.toString(),
    senderId = senderId.toString(),
    body = body,
    matrixEventJson = matrixEventJson,
    createdAt = createdAt.toString(),
    deliveredAt = deliveredAt?.toString(),
    readAt = readAt?.toString(),
    deletedAt = deletedAt?.toString(),
)
