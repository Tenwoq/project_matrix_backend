package com.min.messenger.domain.service

import com.min.messenger.domain.model.ChatDto
import com.min.messenger.domain.model.Message
import com.min.messenger.domain.model.MessageDto
import com.min.messenger.domain.model.toDto
import com.min.messenger.domain.repository.ChatRepository
import com.min.messenger.domain.repository.UserRepository
import com.min.messenger.matrix.MatrixEventFactory
import com.min.messenger.presentation.ws.ChatEventBroker
import java.time.Instant
import java.util.UUID

class ChatService(
    private val chats: ChatRepository,
    private val users: UserRepository,
    private val broker: ChatEventBroker,
    private val matrixEvents: MatrixEventFactory = MatrixEventFactory(),
) {
    suspend fun getOrCreateDirectChat(ownerId: UUID, companionId: UUID): ChatDto {
        require(ownerId != companionId) { "You cannot create chat with yourself" }
        val companion = users.findById(companionId) ?: error("User not found")
        val chat = chats.findDirectChat(ownerId, companionId) ?: chats.createDirectChat(ownerId, companionId)
        val lastMessage = chats.findLastMessage(chat.id, ownerId)?.toDto()
        val unreadCount = chats.countUnreadMessages(chat.id, ownerId)
        return ChatDto(chat.id.toString(), companion.toDto(), lastMessage, chat.createdAt.toString(), unreadCount)
    }

    suspend fun listChats(ownerId: UUID): List<ChatDto> {
        return chats.listUserChats(ownerId).mapNotNull { chat ->
            val companionId = if (chat.firstUserId == ownerId) chat.secondUserId else chat.firstUserId
            val companion = users.findById(companionId) ?: return@mapNotNull null
            val deliveredMessages = chats.markMessagesDelivered(chat.id, ownerId, Instant.now())
            deliveredMessages.forEach { broker.publish(chat.id, it.toDto()) }
            ChatDto(
                id = chat.id.toString(),
                companion = companion.toDto(),
                lastMessage = chats.findLastMessage(chat.id, ownerId)?.toDto(),
                createdAt = chat.createdAt.toString(),
                unreadCount = chats.countUnreadMessages(chat.id, ownerId),
            )
        }
    }

    suspend fun listMessages(ownerId: UUID, chatId: UUID): List<MessageDto> {
        chats.findChatForUser(chatId, ownerId) ?: error("Chat not found")
        return chats.listMessages(chatId, ownerId).map { it.toDto() }
    }

    suspend fun sendMessage(ownerId: UUID, chatId: UUID, body: String): MessageDto {
        val chat = chats.findChatForUser(chatId, ownerId) ?: error("Chat not found")
        val sender = users.findById(ownerId) ?: error("User not found")
        val trimmed = body.trim()
        require(trimmed.isNotEmpty()) { "Message is empty" }
        require(trimmed.length <= 4000) { "Message is too long" }
        val id = UUID.randomUUID()
        val createdAt = Instant.now()
        val message = chats.createMessage(
            Message(
                id = id,
                chatId = chat.id,
                senderId = ownerId,
                body = trimmed,
                matrixEventJson = matrixEvents.textMessageEvent(id, chat.id, sender.matrixUserId, trimmed, createdAt),
                createdAt = createdAt,
                deliveredAt = null,
                readAt = null,
                deletedAt = null,
            )
        ).toDto()
        broker.publish(chat.id, message)
        return message
    }

    suspend fun markMessagesRead(ownerId: UUID, chatId: UUID): List<MessageDto> {
        val chat = chats.findChatForUser(chatId, ownerId) ?: error("Chat not found")
        return chats.markMessagesRead(chat.id, ownerId, Instant.now())
            .map { it.toDto() }
            .also { messages ->
                messages.forEach { broker.publish(chat.id, it) }
            }
    }

    suspend fun deleteMessage(ownerId: UUID, chatId: UUID, messageId: UUID, scope: String): MessageDto? {
        val chat = chats.findChatForUser(chatId, ownerId) ?: error("Chat not found")
        val message = chats.findMessage(messageId) ?: error("Message not found")
        require(message.chatId == chat.id) { "Message not found" }
        require(message.senderId == ownerId) { "You can delete only your own messages" }

        return when (scope) {
            "all" -> {
                val deleted = chats.deleteMessageForAll(message.id, Instant.now()) ?: error("Message not found")
                deleted.toDto().also { broker.publish(chat.id, it) }
            }
            else -> {
                chats.hideMessageForUser(message.id, ownerId)
                null
            }
        }
    }
}
