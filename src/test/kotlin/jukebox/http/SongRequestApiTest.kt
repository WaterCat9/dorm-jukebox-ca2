package jukebox.http

import io.ktor.client.request.delete
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import jukebox.persistence.SongRequestStatus
import jukebox.persistence.SqliteSongRequestRepository
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class SongRequestApiTest {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    @Test
    fun `creates a pending request and returns its location`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val response = client.post("/api/requests") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"nickname":" Lin ","songTitle":" Sunny Day "}""")
                }

                assertEquals(HttpStatusCode.Created, response.status)
                val created = json.decodeFromString<SongRequestResponse>(response.bodyAsText())
                assertEquals("Lin", created.nickname)
                assertEquals("Sunny Day", created.songTitle)
                assertEquals("PENDING", created.status)
                assertEquals(1, created.requestOrder)
                assertEquals(
                    "/api/requests/${created.id}",
                    response.headers[HttpHeaders.Location],
                )
            }
        }
    }

    @Test
    fun `rejects blank values and overlong input with field details`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val blankNickname = client.post("/api/requests") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"nickname":" ","songTitle":"Sunny Day"}""")
                }
                assertEquals(HttpStatusCode.BadRequest, blankNickname.status)
                val blankError = json.decodeFromString<ErrorResponse>(
                    blankNickname.bodyAsText(),
                )
                assertEquals("VALIDATION_ERROR", blankError.code)
                assertEquals("nickname", blankError.details?.get("field"))

                val longTitle = client.post("/api/requests") {
                    contentType(ContentType.Application.Json)
                    setBody(
                        """{"nickname":"Lin","songTitle":"${"x".repeat(101)}"}""",
                    )
                }
                assertEquals(HttpStatusCode.BadRequest, longTitle.status)
                val titleError = json.decodeFromString<ErrorResponse>(
                    longTitle.bodyAsText(),
                )
                assertEquals("songTitle", titleError.details?.get("field"))
            }
        }
    }

    @Test
    fun `rejects malformed JSON without persisting a request`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val response = client.post("/api/requests") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"nickname":"Lin"""")
                }

                assertEquals(HttpStatusCode.BadRequest, response.status)
                assertTrue(repository.history().isEmpty())
                val error = json.decodeFromString<ErrorResponse>(response.bodyAsText())
                assertEquals("VALIDATION_ERROR", error.code)
            }
        }
    }

    @Test
    fun `persists the created request`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val response = client.post("/api/requests") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"nickname":"Zhou","songTitle":"Night Song"}""")
                }

                assertEquals(HttpStatusCode.Created, response.status)
                val created = json.decodeFromString<SongRequestResponse>(response.bodyAsText())
                val stored = repository.find(created.id)
                assertNotNull(stored)
                assertEquals(SongRequestStatus.PENDING, stored.status)
                assertEquals("Zhou", stored.nickname)
            }
        }
    }

    @Test
    fun `cancels a pending request and preserves its history`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val created = repository.create("Lin", "Sunny Day")
                val response = client.delete("/api/requests/${created.id}")

                assertEquals(HttpStatusCode.NoContent, response.status)
                assertEquals(SongRequestStatus.REMOVED, repository.find(created.id)?.status)
                assertTrue(repository.pending().isEmpty())
                assertEquals(1, repository.history().size)
            }
        }
    }

    @Test
    fun `returns defined errors when cancellation is impossible`() {
        withDatabase { repository ->
            testApplication {
                application { configureSongRequestApi(repository) }

                val missing = client.delete("/api/requests/missing-request")
                assertEquals(HttpStatusCode.NotFound, missing.status)
                val missingError = json.decodeFromString<ErrorResponse>(
                    missing.bodyAsText(),
                )
                assertEquals("REQUEST_NOT_FOUND", missingError.code)

                val playing = repository.create("Zhou", "Night Song")
                repository.startNext(playing.id)
                val invalidState = client.delete("/api/requests/${playing.id}")
                assertEquals(HttpStatusCode.Conflict, invalidState.status)
                val stateError = json.decodeFromString<ErrorResponse>(
                    invalidState.bodyAsText(),
                )
                assertEquals("INVALID_STATE_TRANSITION", stateError.code)
            }
        }
    }

    private fun withDatabase(block: (SqliteSongRequestRepository) -> Unit) {
        val tempDirectory = Files.createTempDirectory("jukebox-http-test")
        try {
            block(SqliteSongRequestRepository(tempDirectory.resolve("jukebox.db")))
        } finally {
            tempDirectory.toFile().deleteRecursively()
        }
    }
}
