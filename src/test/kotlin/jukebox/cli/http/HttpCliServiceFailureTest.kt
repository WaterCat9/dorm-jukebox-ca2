package jukebox.cli.http

import java.util.concurrent.atomic.AtomicInteger
import jukebox.cli.runCli
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HttpCliServiceFailureTest {
    @Test
    fun `HTTP errors use status and code without exposing server details or retrying`() {
        val cases = listOf(
            400 to "VALIDATION_ERROR", 404 to "REQUEST_NOT_FOUND", 409 to "INVALID_STATE_TRANSITION",
            503 to "SERVICE_UNAVAILABLE", 500 to "INTERNAL_ERROR",
        )
        for ((status, code) in cases) {
            val calls = AtomicInteger()
            LocalHttpServer {
                calls.incrementAndGet()
                it.respond(status, """{"code":"$code","message":"private SQL stack trace"}""")
            }.use { server ->
                val errors = failure(listOf("remove", "req-1"), server.origin.toString())
                assertTrue(errors.single().startsWith("$code:"))
                assertTrue(errors.none { "private" in it })
                assertEquals(1, calls.get())
            }
        }
    }

    @Test
    fun `malformed successful JSON never produces success output`() {
        val cases = listOf(
            Triple(201, "{}", listOf("add", "Lin", "Sunny Day")),
            Triple(200, "not JSON", listOf("list")),
            Triple(200, "{}", listOf("next")),
        )
        for ((status, body, command) in cases) {
            LocalHttpServer { it.respond(status, body) }.use { server ->
                assertEquals(
                    listOf("INVALID_RESPONSE: The jukebox service returned an invalid response."),
                    failure(command, server.origin.toString()),
                )
            }
        }
    }

    @Test
    fun `unexpected responses do not leak HTML or confuse missing routes with empty queues`() {
        for ((status, body) in listOf(
            404 to "<html>private proxy details</html>",
            503 to """{"code":"QUEUE_EMPTY","message":"wrong status"}""",
            200 to "{}",
            302 to "redirect",
        )) {
            LocalHttpServer { it.respond(status, body) }.use { server ->
                assertEquals(
                    listOf("HTTP_ERROR: The jukebox service returned HTTP $status."),
                    failure(listOf("remove", "req-1"), server.origin.toString()),
                )
            }
        }
    }

    @Test
    fun `queue empty only means success for next`() {
        LocalHttpServer { it.respond(409, """{"code":"QUEUE_EMPTY","message":"Empty"}""") }.use { server ->
            val service = HttpCliService(server.origin.toString())
            val output = mutableListOf<String>()
            val errors = mutableListOf<String>()
            assertEquals(0, runCli(listOf("next"), service, output::add, errors::add))
            assertEquals(listOf("Queue is empty."), output)
            assertTrue(errors.isEmpty())
            assertEquals(listOf("QUEUE_EMPTY: The queue is empty."), failure(listOf("list"), server.origin.toString()))
        }
    }

    @Test
    fun `invalid origin is safe and lazy`() {
        for (origin in listOf("broken URL", "ftp://host", "http://user:secret@host", "http://host/api")) {
            assertEquals(
                listOf("CONFIGURATION_ERROR: JUKEBOX_URL must be an HTTP or HTTPS origin URL."),
                failure(listOf("list"), origin),
            )
            assertEquals(0, runCli(listOf("--help"), HttpCliService(origin), {}, {}))
            assertEquals(2, runCli(listOf("unknown"), HttpCliService(origin), {}, {}))
        }
    }

    private fun failure(args: List<String>, origin: String): List<String> {
        val output = mutableListOf<String>()
        val errors = mutableListOf<String>()
        assertEquals(1, runCli(args, HttpCliService(origin), output::add, errors::add))
        assertTrue(output.isEmpty())
        return errors
    }
}
