package com.min.messenger.matrix

import de.connect2x.trixnity.core.model.events.m.room.RoomMessageEventContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.util.UUID

class MatrixEventFactory {
    fun textMessageEvent(
        eventId: UUID,
        roomId: UUID,
        senderMatrixUserId: String,
        body: String,
        createdAt: Instant,
    ): String {
        val content = RoomMessageEventContent.TextBased.Text(body = body)
        val event = buildJsonObject {
            put("event_id", "$${eventId}:min.local")
            put("room_id", "!${roomId}:min.local")
            put("sender", senderMatrixUserId)
            put("origin_server_ts", createdAt.toEpochMilli())
            put("type", "m.room.message")
            put(
                "content",
                buildJsonObject {
                    put("msgtype", content.type)
                    put("body", content.body)
                },
            )
        }
        return Json.encodeToString(event)
    }
}
