package com.min.messenger

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import kotlin.test.*

class ServerTest {

    @Test
    fun `test root endpoint`() = testApplication {
        System.setProperty("MIN_DATABASE_URL", "jdbc:h2:mem:min_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
        System.setProperty("MIN_JWT_SECRET", "test-secret-with-enough-length")
        configure()
        assertEquals(HttpStatusCode.OK, client.get("/").status)
    }
}
