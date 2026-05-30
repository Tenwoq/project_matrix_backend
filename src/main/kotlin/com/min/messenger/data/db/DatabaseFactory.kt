package com.min.messenger.data.db

import com.min.messenger.config.DatabaseSettings
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource

object DatabaseFactory {
    fun create(settings: DatabaseSettings): HikariDataSource {
        val config = HikariConfig().apply {
            jdbcUrl = settings.jdbcUrl
            username = settings.username
            password = settings.password
            maximumPoolSize = 6
            minimumIdle = 1
            driverClassName = if (settings.jdbcUrl.startsWith("jdbc:h2:")) {
                "org.h2.Driver"
            } else {
                "org.postgresql.Driver"
            }
            validate()
        }
        return HikariDataSource(config)
    }
}
