package com.min.messenger.data.repository

import com.min.messenger.domain.model.Chat
import com.min.messenger.domain.model.Message
import com.min.messenger.domain.repository.ChatRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.sql.ResultSet
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID
import javax.sql.DataSource

class JdbcChatRepository(private val dataSource: DataSource) : ChatRepository {
    override suspend fun findDirectChat(firstUserId: UUID, secondUserId: UUID): Chat? = withContext(Dispatchers.IO) {
        val (first, second) = ordered(firstUserId, secondUserId)
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM chats WHERE first_user_id = ? AND second_user_id = ?").use { statement ->
                statement.setObject(1, first)
                statement.setObject(2, second)
                statement.executeQuery().use { result -> if (result.next()) result.toChat() else null }
            }
        }
    }

    override suspend fun createDirectChat(firstUserId: UUID, secondUserId: UUID): Chat = withContext(Dispatchers.IO) {
        val (first, second) = ordered(firstUserId, secondUserId)
        val chatId = UUID.randomUUID()
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO chats (id, first_user_id, second_user_id)
                VALUES (?, ?, ?)
                ON CONFLICT (first_user_id, second_user_id) DO UPDATE SET first_user_id = EXCLUDED.first_user_id
                RETURNING *
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, chatId)
                statement.setObject(2, first)
                statement.setObject(3, second)
                statement.executeQuery().use { result ->
                    result.next()
                    result.toChat()
                }
            }
        }
    }

    override suspend fun listUserChats(userId: UUID): List<Chat> = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT * FROM chats
                WHERE first_user_id = ? OR second_user_id = ?
                ORDER BY created_at DESC
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, userId)
                statement.setObject(2, userId)
                statement.executeQuery().use { result ->
                    buildList { while (result.next()) add(result.toChat()) }
                }
            }
        }
    }

    override suspend fun findChatForUser(chatId: UUID, userId: UUID): Chat? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                "SELECT * FROM chats WHERE id = ? AND (first_user_id = ? OR second_user_id = ?)"
            ).use { statement ->
                statement.setObject(1, chatId)
                statement.setObject(2, userId)
                statement.setObject(3, userId)
                statement.executeQuery().use { result -> if (result.next()) result.toChat() else null }
            }
        }
    }

    override suspend fun createMessage(message: Message): Message = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO messages (id, chat_id, sender_id, body, matrix_event_json, created_at, deleted_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, message.id)
                statement.setObject(2, message.chatId)
                statement.setObject(3, message.senderId)
                statement.setString(4, message.body)
                statement.setString(5, message.matrixEventJson)
                statement.setTimestamp(6, Timestamp.from(message.createdAt))
                statement.setTimestamp(7, message.deletedAt?.let(Timestamp::from))
                statement.executeUpdate()
            }
        }
        message
    }

    override suspend fun listMessages(chatId: UUID, ownerId: UUID, limit: Int): List<Message> = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT * FROM messages
                WHERE chat_id = ?
                  AND NOT EXISTS (
                      SELECT 1 FROM message_deletions
                      WHERE message_deletions.message_id = messages.id
                        AND message_deletions.user_id = ?
                  )
                ORDER BY created_at DESC
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, chatId)
                statement.setObject(2, ownerId)
                statement.setInt(3, limit)
                statement.executeQuery().use { result ->
                    buildList { while (result.next()) add(result.toMessage()) }.asReversed()
                }
            }
        }
    }

    override suspend fun findLastMessage(chatId: UUID, ownerId: UUID): Message? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT * FROM messages
                WHERE chat_id = ?
                  AND NOT EXISTS (
                      SELECT 1 FROM message_deletions
                      WHERE message_deletions.message_id = messages.id
                        AND message_deletions.user_id = ?
                  )
                ORDER BY created_at DESC
                LIMIT 1
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, chatId)
                statement.setObject(2, ownerId)
                statement.executeQuery().use { result -> if (result.next()) result.toMessage() else null }
            }
        }
    }

    override suspend fun findMessage(messageId: UUID): Message? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement("SELECT * FROM messages WHERE id = ?").use { statement ->
                statement.setObject(1, messageId)
                statement.executeQuery().use { result -> if (result.next()) result.toMessage() else null }
            }
        }
    }

    override suspend fun countUnreadMessages(chatId: UUID, ownerId: UUID): Int = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                SELECT COUNT(*) FROM messages
                WHERE chat_id = ?
                  AND sender_id <> ?
                  AND read_at IS NULL
                  AND deleted_at IS NULL
                  AND NOT EXISTS (
                      SELECT 1 FROM message_deletions
                      WHERE message_deletions.message_id = messages.id
                        AND message_deletions.user_id = ?
                  )
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, chatId)
                statement.setObject(2, ownerId)
                statement.setObject(3, ownerId)
                statement.executeQuery().use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }
    }

    override suspend fun markMessagesDelivered(chatId: UUID, receiverId: UUID, deliveredAt: Instant): List<Message> =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.prepareStatement(
                    """
                    UPDATE messages
                    SET delivered_at = COALESCE(delivered_at, ?)
                    WHERE chat_id = ?
                      AND sender_id <> ?
                      AND delivered_at IS NULL
                      AND deleted_at IS NULL
                    RETURNING *
                    """.trimIndent()
                ).use { statement ->
                    statement.setTimestamp(1, Timestamp.from(deliveredAt))
                    statement.setObject(2, chatId)
                    statement.setObject(3, receiverId)
                    statement.executeQuery().use { result ->
                        buildList { while (result.next()) add(result.toMessage()) }
                    }
                }
            }
        }

    override suspend fun markMessagesRead(chatId: UUID, readerId: UUID, readAt: Instant): List<Message> =
        withContext(Dispatchers.IO) {
            dataSource.connection.use { connection ->
                connection.prepareStatement(
                    """
                    UPDATE messages
                    SET delivered_at = COALESCE(delivered_at, ?),
                        read_at = COALESCE(read_at, ?)
                    WHERE chat_id = ?
                      AND sender_id <> ?
                      AND (delivered_at IS NULL OR read_at IS NULL)
                      AND deleted_at IS NULL
                    RETURNING *
                    """.trimIndent()
                ).use { statement ->
                    val timestamp = Timestamp.from(readAt)
                    statement.setTimestamp(1, timestamp)
                    statement.setTimestamp(2, timestamp)
                    statement.setObject(3, chatId)
                    statement.setObject(4, readerId)
                    statement.executeQuery().use { result ->
                        buildList { while (result.next()) add(result.toMessage()) }
                    }
                }
            }
        }

    override suspend fun hideMessageForUser(messageId: UUID, userId: UUID): Unit = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO message_deletions (message_id, user_id)
                VALUES (?, ?)
                ON CONFLICT (message_id, user_id) DO NOTHING
                """.trimIndent()
            ).use { statement ->
                statement.setObject(1, messageId)
                statement.setObject(2, userId)
                statement.executeUpdate()
            }
        }
    }

    override suspend fun deleteMessageForAll(messageId: UUID, deletedAt: Instant): Message? = withContext(Dispatchers.IO) {
        dataSource.connection.use { connection ->
            connection.prepareStatement(
                """
                UPDATE messages
                SET deleted_at = COALESCE(deleted_at, ?),
                    body = ''
                WHERE id = ?
                RETURNING *
                """.trimIndent()
            ).use { statement ->
                statement.setTimestamp(1, Timestamp.from(deletedAt))
                statement.setObject(2, messageId)
                statement.executeQuery().use { result -> if (result.next()) result.toMessage() else null }
            }
        }
    }

    private fun ordered(first: UUID, second: UUID): Pair<UUID, UUID> =
        if (first.toString() < second.toString()) first to second else second to first
}

private fun ResultSet.toChat(): Chat = Chat(
    id = getObject("id", UUID::class.java),
    firstUserId = getObject("first_user_id", UUID::class.java),
    secondUserId = getObject("second_user_id", UUID::class.java),
    createdAt = getTimestamp("created_at").toInstant(),
)

private fun ResultSet.toMessage(): Message = Message(
    id = getObject("id", UUID::class.java),
    chatId = getObject("chat_id", UUID::class.java),
    senderId = getObject("sender_id", UUID::class.java),
    body = getString("body"),
    matrixEventJson = getString("matrix_event_json"),
    createdAt = getTimestamp("created_at").toInstant(),
    deliveredAt = getTimestamp("delivered_at")?.toInstant(),
    readAt = getTimestamp("read_at")?.toInstant(),
    deletedAt = getTimestamp("deleted_at")?.toInstant(),
)
