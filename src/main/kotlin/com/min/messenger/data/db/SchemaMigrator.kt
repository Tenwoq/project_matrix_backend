package com.min.messenger.data.db

import javax.sql.DataSource

class SchemaMigrator(private val dataSource: DataSource) {
    fun migrate() {
        dataSource.connection.use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS users (
                        id UUID PRIMARY KEY,
                        firebase_uid VARCHAR(128) UNIQUE,
                        username VARCHAR(80) NOT NULL UNIQUE,
                        display_name VARCHAR(80) NOT NULL,
                        profile_status VARCHAR(140) NOT NULL DEFAULT '',
                        password_hash VARCHAR(80) NOT NULL,
                        matrix_user_id VARCHAR(128) NOT NULL UNIQUE,
                        preferred_language VARCHAR(8) NOT NULL DEFAULT 'ru',
                        created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("ALTER TABLE users ALTER COLUMN username TYPE VARCHAR(80)")
                statement.executeUpdate("ALTER TABLE users ADD COLUMN IF NOT EXISTS firebase_uid VARCHAR(128) UNIQUE")
                statement.executeUpdate("ALTER TABLE users ADD COLUMN IF NOT EXISTS profile_status VARCHAR(140) NOT NULL DEFAULT ''")
                if (connection.metaData.databaseProductName.equals("PostgreSQL", ignoreCase = true)) {
                    statement.executeUpdate("CREATE UNIQUE INDEX IF NOT EXISTS users_username_lower_unique ON users (lower(username))")
                }
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS pending_registrations (
                        email VARCHAR(80) PRIMARY KEY,
                        display_name VARCHAR(80) NOT NULL,
                        password_hash VARCHAR(80) NOT NULL,
                        code_hash VARCHAR(80) NOT NULL,
                        preferred_language VARCHAR(8) NOT NULL DEFAULT 'ru',
                        expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
                        created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS chats (
                        id UUID PRIMARY KEY,
                        first_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        second_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                        CONSTRAINT chats_users_unique UNIQUE (first_user_id, second_user_id),
                        CONSTRAINT chats_users_distinct CHECK (first_user_id <> second_user_id)
                    )
                    """.trimIndent()
                )
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS messages (
                        id UUID PRIMARY KEY,
                        chat_id UUID NOT NULL REFERENCES chats(id) ON DELETE CASCADE,
                        sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        body TEXT NOT NULL,
                        matrix_event_json TEXT NOT NULL,
                        delivered_at TIMESTAMP WITH TIME ZONE,
                        read_at TIMESTAMP WITH TIME ZONE,
                        deleted_at TIMESTAMP WITH TIME ZONE,
                        created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
                    )
                    """.trimIndent()
                )
                statement.executeUpdate("ALTER TABLE messages ADD COLUMN IF NOT EXISTS delivered_at TIMESTAMP WITH TIME ZONE")
                statement.executeUpdate("ALTER TABLE messages ADD COLUMN IF NOT EXISTS read_at TIMESTAMP WITH TIME ZONE")
                statement.executeUpdate("ALTER TABLE messages ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITH TIME ZONE")
                statement.executeUpdate("CREATE INDEX IF NOT EXISTS messages_chat_created_idx ON messages(chat_id, created_at)")
                statement.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS message_deletions (
                        message_id UUID NOT NULL REFERENCES messages(id) ON DELETE CASCADE,
                        user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                        deleted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
                        PRIMARY KEY (message_id, user_id)
                    )
                    """.trimIndent()
                )
            }
        }
    }
}
