package jukebox.cli.http

import java.io.IOException
import java.io.InterruptedIOException
import java.net.URI
import java.net.ServerSocket
import java.net.http.HttpTimeoutException
import java.time.Duration
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class JukeboxHttpTransportFailureTest {
    @Test
    fun connectionRefusalIsAnIoFailure() {
        val port = ServerSocket(0).use { it.localPort }
        val transport = JukeboxHttpTransport(
            URI.create("http://127.0.0.1:$port"),
            requestTimeout = Duration.ofSeconds(1),
        )
        assertFailsWith<IOException> { transport.get("/api/queue") }
    }

    @Test
    fun droppedNextResponseIsNotRetried() {
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            exchange.close()
        }.use { server ->
            val transport = JukeboxHttpTransport(server.origin)
            assertFailsWith<IOException> { transport.post("/api/queue/next") }
            assertEquals(1, calls.get())
        }
    }

    @Test
    fun timeoutBeforeResponseHeadersDoesNotRetryNext() {
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            exchange.use { release.await(SERVER_WAIT_SECONDS, TimeUnit.SECONDS) }
        }.use { server ->
            try {
                val transport = JukeboxHttpTransport(server.origin, requestTimeout = Duration.ofSeconds(1))
                assertFailsWith<HttpTimeoutException> { transport.post("/api/queue/next") }
                assertEquals(1, calls.get())
            } finally {
                release.countDown()
            }
        }
    }

    @Test
    fun timeoutIncludesStalledResponseBody() {
        val release = CountDownLatch(1)
        val calls = AtomicInteger()
        LocalHttpServer { exchange ->
            calls.incrementAndGet()
            exchange.sendResponseHeaders(200, DECLARED_BODY_SIZE)
            exchange.responseBody.write('a'.code)
            exchange.responseBody.flush()
            exchange.use { release.await(SERVER_WAIT_SECONDS, TimeUnit.SECONDS) }
        }.use { server ->
            try {
                val transport = JukeboxHttpTransport(server.origin, requestTimeout = Duration.ofSeconds(1))
                assertFailsWith<HttpTimeoutException> { transport.get("/api/queue") }
                assertEquals(1, calls.get())
            } finally {
                release.countDown()
            }
        }
    }

    @Test
    fun interruptionCancelsExchangeAndRestoresInterruptFlag() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        LocalHttpServer { exchange ->
            entered.countDown()
            exchange.use { release.await(SERVER_WAIT_SECONDS, TimeUnit.SECONDS) }
        }.use { server ->
            val transport = JukeboxHttpTransport(
                server.origin,
                requestTimeout = Duration.ofSeconds(SERVER_WAIT_SECONDS),
            )
            val task = FutureTask {
                assertFailsWith<InterruptedIOException> { transport.get("/api/queue") }
                Thread.currentThread().isInterrupted
            }
            val worker = Thread(task).apply { isDaemon = true }
            worker.start()
            try {
                assertTrue(entered.await(SERVER_WAIT_SECONDS, TimeUnit.SECONDS))
                worker.interrupt()
                assertTrue(task.get(SERVER_WAIT_SECONDS, TimeUnit.SECONDS))
            } finally {
                release.countDown()
                worker.interrupt()
                worker.join(TimeUnit.SECONDS.toMillis(SERVER_WAIT_SECONDS))
            }
        }
    }

    private companion object {
        const val SERVER_WAIT_SECONDS = 10L
        const val DECLARED_BODY_SIZE = 100L
    }
}
