package jukebox.cli.http

import java.net.URI
import java.nio.charset.StandardCharsets.UTF_8
import java.time.Duration
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JukeboxHttpTransportTest {
    @Test
    fun getPreservesPathQueryHeadersAndUtf8Response() {
        val path = AtomicReference<String>()
        val method = AtomicReference<String>()
        val accept = AtomicReference<String>()
        LocalHttpServer { exchange ->
            path.set(exchange.requestURI.toASCIIString())
            method.set(exchange.requestMethod)
            accept.set(exchange.requestHeaders.getFirst("Accept"))
            exchange.respond(200, "{\"songTitle\":\"晴天\"}")
        }.use { server ->
            val response = JukeboxHttpTransport(server.origin).get("/api/queue?view=all")
            assertEquals(200, response.statusCode())
            assertEquals("{\"songTitle\":\"晴天\"}", response.body())
            assertEquals("/api/queue?view=all", path.get())
            assertEquals("GET", method.get())
            assertEquals("application/json", accept.get())
        }
    }

    @Test
    fun postSendsJsonAsUtf8ExactlyOnce() {
        val body = AtomicReference<String>()
        val method = AtomicReference<String>()
        val contentType = AtomicReference<String>()
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            body.set(exchange.requestBody.bufferedReader(UTF_8).readText())
            method.set(exchange.requestMethod)
            contentType.set(exchange.requestHeaders.getFirst("Content-Type"))
            exchange.respond(201, "{\"id\":\"req-1\"}")
        }.use { server ->
            val json = "{\"nickname\":\"林\",\"songTitle\":\"晴天\"}"
            val response = JukeboxHttpTransport(server.origin).post("/api/requests", json)
            assertEquals(201, response.statusCode())
            assertEquals(json, body.get())
            assertEquals("POST", method.get())
            assertEquals("application/json", contentType.get())
            assertEquals(1, calls.get())
        }
    }

    @Test
    fun nextPostSupportsAnEmptyRequestBody() {
        val body = AtomicReference<String>()
        val request = AtomicReference<String>()
        LocalHttpServer { exchange ->
            body.set(exchange.requestBody.bufferedReader(UTF_8).readText())
            request.set(exchange.requestMethod + " " + exchange.requestURI)
            exchange.respond(200, "{}")
        }.use { server ->
            assertEquals(200, JukeboxHttpTransport(server.origin).post("/api/queue/next").statusCode())
            assertEquals("POST /api/queue/next", request.get())
            assertEquals("", body.get())
        }
    }

    @Test
    fun deletePreservesEncodedIdAndNoContentResponse() {
        val request = AtomicReference<String>()
        LocalHttpServer { exchange ->
            request.set(exchange.requestMethod + " " + exchange.requestURI.toASCIIString())
            exchange.respond(204)
        }.use { server ->
            val response = JukeboxHttpTransport(server.origin).delete("/api/requests/a%2Fb")
            assertEquals("DELETE /api/requests/a%2Fb", request.get())
            assertEquals(204, response.statusCode())
            assertEquals("", response.body())
        }
    }

    @Test
    fun errorStatusAndBodyReachTheAdapterWithoutRetry() {
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            exchange.respond(503, "{\"code\":\"SERVICE_UNAVAILABLE\"}")
        }.use { server ->
            val response = JukeboxHttpTransport(server.origin).post("/api/queue/next")
            assertEquals(503, response.statusCode())
            assertEquals("{\"code\":\"SERVICE_UNAVAILABLE\"}", response.body())
            assertEquals(1, calls.get())
        }
    }

    @Test
    fun redirectsAreReturnedWithoutFollowingThem() {
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            exchange.responseHeaders.add("Location", "/redirect-target")
            exchange.respond(307)
        }.use { server ->
            val response = JukeboxHttpTransport(server.origin).post("/api/queue/next")
            assertEquals(307, response.statusCode())
            assertEquals(1, calls.get())
        }
    }

    @Test
    fun rejectsInvalidConfigurationAndPathsBeforeSending() {
        val origins = listOf(
            "file:///tmp/database", "http:///missing-host", "http://localhost/api",
            "http://user:password@localhost", "http://localhost?query=1", "http://localhost#fragment",
        )
        for (origin in origins) {
            assertFailsWith<IllegalArgumentException> { JukeboxHttpTransport(URI.create(origin)) }
        }
        val origin = URI.create("http://localhost")
        for (timeout in listOf(Duration.ZERO, Duration.ofSeconds(-1))) {
            assertFailsWith<IllegalArgumentException> { JukeboxHttpTransport(origin, connectTimeout = timeout) }
            assertFailsWith<IllegalArgumentException> { JukeboxHttpTransport(origin, requestTimeout = timeout) }
        }
        val transport = JukeboxHttpTransport(origin)
        for (invalidPath in listOf("api/queue", "//other-host/api", "https://other-host/api", "/api#fragment")) {
            assertFailsWith<IllegalArgumentException> { transport.get(invalidPath) }
        }
    }
}
