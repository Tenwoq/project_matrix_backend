package com.min.messenger.domain.repository

import com.min.messenger.domain.model.Chat
import com.min.messenger.domain.model.Message
import com.min.messenger.domain.model.PendingRegistration
import com.min.messenger.domain.model.User
import java.time.Instant
import java.util.UUID

interface UserRepository {
    suspend fun create(user: User): User
    suspend fun findById(id: UUID): User?
    suspend fun findByFirebaseUid(firebaseUid: String): User?
    suspend fun findByUsername(username: String): User?
    suspend fun attachFirebaseUid(userId: UUID, firebaseUid: String): User?
    suspend fun updateProfile(userId: UUID, username: String, displayName: String, profileStatus: String, matrixUserId: String): User?
    suspend fun search(query: String, limit: Int = 20): List<User>
    suspend fun upsertPendingRegistration(registration: PendingRegistration)
    suspend fun findPendingRegistration(email: String): PendingRegistration?
    suspend fun deletePendingRegistration(email: String)
}

interface ChatRepository {
    suspend fun findDirectChat(firstUserId: UUID, secondUserId: UUID): Chat?
    suspend fun createDirectChat(firstUserId: UUID, secondUserId: UUID): Chat
    suspend fun listUserChats(userId: UUID): List<Chat>
    suspend fun findChatForUser(chatId: UUID, userId: UUID): Chat?
    suspend fun createMessage(message: Message): Message
    suspend fun listMessages(chatId: UUID, ownerId: UUID, limit: Int = 80): List<Message>
    suspend fun findLastMessage(chatId: UUID, ownerId: UUID): Message?
    suspend fun findMessage(messageId: UUID): Message?
    suspend fun countUnreadMessages(chatId: UUID, ownerId: UUID): Int
    suspend fun markMessagesDelivered(chatId: UUID, receiverId: UUID, deliveredAt: Instant): List<Message>
    suspend fun markMessagesRead(chatId: UUID, readerId: UUID, readAt: Instant): List<Message>
    suspend fun hideMessageForUser(messageId: UUID, userId: UUID)
    suspend fun deleteMessageForAll(messageId: UUID, deletedAt: Instant): Message?
}
