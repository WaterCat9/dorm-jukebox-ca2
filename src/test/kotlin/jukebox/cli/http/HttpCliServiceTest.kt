package jukebox.cli.http

import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import jukebox.cli.QueueItem
import jukebox.cli.CliServiceException
import jukebox.http.CreateSongRequest
import jukebox.http.SongRequestResponse
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class HttpCliServiceTest {
    @Test
    fun `add serializes shared model with unicode quotes and backslashes`() {
        val requests = LinkedBlockingQueue<List<String>>()
        LocalHttpServer { exchange ->
            requests.add(
                listOf(exchange.requestMethod, exchange.requestURI.rawPath, exchange.requestBody.reader().readText()),
            )
            exchange.respond(201, songJson())
        }.use { server ->
            val title = "晴天 \"Live\" \\ acoustic"
            HttpCliService(server.origin.toString()).addSong("小林", title)
            val request = requests.poll(1, TimeUnit.SECONDS)
            assertEquals("POST", request[0])
            assertEquals("/api/requests", request[1])
            assertEquals(CreateSongRequest("小林", title), Json.decodeFromString<CreateSongRequest>(request[2]))
        }
    }

    @Test
    fun `list preserves upcoming order and excludes the current song`() {
        val requests = LinkedBlockingQueue<String>()
        LocalHttpServer { exchange ->
            requests.add("${exchange.requestMethod} ${exchange.requestURI.rawPath}")
            exchange.respond(
                200,
                """{"currentRequest":${songJson()},"upcoming":[${songJson("Zhou")},${songJson("Mei")}],""" +
                    """"futureField":42}""",
            )
        }.use { server ->
            assertEquals(
                listOf(QueueItem("Zhou", "Sunny Day"), QueueItem("Mei", "Sunny Day")),
                HttpCliService(server.origin.toString()).listSongs(),
            )
            assertEquals("GET /api/queue", requests.poll(1, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `empty list is normal success`() {
        LocalHttpServer { it.respond(200, """{"currentRequest":null,"upcoming":[]}""") }.use { server ->
            assertEquals(emptyList(), HttpCliService(server.origin.toString()).listSongs())
        }
    }

    @Test
    fun `next uses POST and returns the new current request`() {
        val requests = LinkedBlockingQueue<String>()
        LocalHttpServer { exchange ->
            requests.add("${exchange.requestMethod} ${exchange.requestURI.rawPath}")
            exchange.respond(200, """{"completedRequest":null,"currentRequest":${songJson()},"upcoming":[]}""")
        }.use { server ->
            assertEquals(QueueItem("Lin", "Sunny Day"), HttpCliService(server.origin.toString()).nextSong())
            assertEquals("POST /api/queue/next", requests.poll(1, TimeUnit.SECONDS))
        }
    }

    @Test
    fun `final completion returns null but empty queue conflict is a domain error`() {
        LocalHttpServer {
            it.respond(200, """{"completedRequest":${songJson()},"currentRequest":null,"upcoming":[]}""")
        }.use { assertNull(HttpCliService(it.origin.toString()).nextSong()) }
        LocalHttpServer {
            it.respond(409, """{"code":"QUEUE_EMPTY","message":"No pending songs"}""")
        }.use { server ->
            val error = assertFailsWith<CliServiceException> { HttpCliService(server.origin.toString()).nextSong() }
            assertEquals("QUEUE_EMPTY", error.code)
        }
    }

    @Test
    fun `remove encodes an opaque ID as one path segment`() {
        val requests = LinkedBlockingQueue<String>()
        LocalHttpServer { exchange ->
            requests.add("${exchange.requestMethod} ${exchange.requestURI.rawPath}")
            exchange.respond(204)
        }.use { server ->
            val service = HttpCliService(server.origin.toString())
            service.removeSong("a/b ?#%")
            assertEquals("DELETE /api/requests/a%2Fb%20%3F%23%25", requests.poll(1, TimeUnit.SECONDS))
            service.removeSong("..")
            assertEquals("DELETE /api/requests/%2E%2E", requests.poll(1, TimeUnit.SECONDS))
        }
    }
}

internal fun songJson(nickname: String = "Lin"): String = Json.encodeToString(
    SongRequestResponse("req-1", nickname, "Sunny Day", "PENDING", 1, null, "2026-12-09T10:30:00Z"),
)
