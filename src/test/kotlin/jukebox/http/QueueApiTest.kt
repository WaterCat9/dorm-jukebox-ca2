package jukebox.http

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.nio.file.Files
import java.sql.SQLException
import jukebox.persistence.SqliteSongRequestRepository
import jukebox.queue.QueueAdvance
import jukebox.queue.QueueService
import jukebox.queue.QueueSnapshot
import jukebox.queue.QueueStore
import jukebox.queue.RotationSelection
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QueueApiTest {
    @Test
    fun `HTTP queue preserves fair order and distinguishes final completion from empty`() {
        withRepository { repository ->
            val lin1 = repository.create("Lin", "L1")
            val lin2 = repository.create("Lin", "L2")
            val zhou = repository.create("Zhou", "Z1")
            testApplication {
                application { configureSongRequestApi(repository) }
                val before = repository.queueStore.readQueue()
                val listed = client.get("/api/queue")
                assertEquals(HttpStatusCode.OK, listed.status)
                assertTrue(listed.bodyAsText().contains("\"currentRequest\":null"))
                val view = Json.decodeFromString<QueueResponse>(listed.bodyAsText())
                assertEquals(listOf(lin1.id, zhou.id, lin2.id), view.upcoming.map { it.id })
                assertEquals(before, repository.queueStore.readQueue())
                for (id in listOf(lin1.id, zhou.id, lin2.id)) {
                    val response = client.post("/api/queue/next")
                    assertEquals(HttpStatusCode.OK, response.status)
                    assertEquals(id, Json.decodeFromString<NextSongResponse>(response.bodyAsText()).currentRequest?.id)
                }
                val finalResponse = client.post("/api/queue/next")
                assertEquals(HttpStatusCode.OK, finalResponse.status)
                val final = Json.decodeFromString<NextSongResponse>(finalResponse.bodyAsText())
                assertEquals(lin2.id, final.completedRequest?.id)
                assertEquals("PLAYED", final.completedRequest?.status)
                assertNull(final.currentRequest)
                assertTrue(final.upcoming.isEmpty())
                val emptyState = repository.queueStore.readQueue()
                val empty = client.post("/api/queue/next")
                assertEquals(HttpStatusCode.Conflict, empty.status)
                assertEquals("QUEUE_EMPTY", Json.decodeFromString<ErrorResponse>(empty.bodyAsText()).code)
                assertEquals(emptyState, repository.queueStore.readQueue())
            }
        }
    }

    @Test
    fun `queue errors have defined statuses and hide storage details`() {
        withRepository { repository ->
            for ((failure, status, code) in listOf(
                Triple(SQLException("private SQL"), HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE"),
                Triple(
                    IllegalStateException("private internals"), HttpStatusCode.InternalServerError, "INTERNAL_ERROR",
                ),
            )) {
                testApplication {
                    application { configureSongRequestApi(repository, QueueService(FailingQueueStore(failure))) }
                    val responses = listOf(client.get("/api/queue"), client.post("/api/queue/next"))
                    for (response in responses) {
                        assertEquals(status, response.status)
                        assertEquals(code, Json.decodeFromString<ErrorResponse>(response.bodyAsText()).code)
                        assertFalse(response.bodyAsText().contains("private"))
                    }
                }
            }
        }
    }

    private fun withRepository(block: (SqliteSongRequestRepository) -> Unit) {
        val directory = Files.createTempDirectory("queue-api-")
        try {
            block(SqliteSongRequestRepository(directory.resolve("test.db")))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}

private class FailingQueueStore(private val failure: Exception) : QueueStore {
    override fun readQueue(): QueueSnapshot = throw failure
    override fun advanceQueue(select: (QueueSnapshot) -> RotationSelection?): QueueAdvance = throw failure
}
