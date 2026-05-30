package com.min.messenger.presentation.ws

import com.min.messenger.domain.model.MessageDto
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class ChatEventBroker {
    private val streams = ConcurrentHashMap<UUID, MutableSharedFlow<MessageDto>>()

    fun events(chatId: UUID) = stream(chatId).asSharedFlow()

    suspend fun publish(chatId: UUID, message: MessageDto) {
        stream(chatId).emit(message)
    }

    private fun stream(chatId: UUID): MutableSharedFlow<MessageDto> =
        streams.getOrPut(chatId) { MutableSharedFlow(extraBufferCapacity = 64) }
}
