package jukebox.cli.http

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.net.URI
import java.nio.charset.StandardCharsets.UTF_8
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

internal class LocalHttpServer(handler: (HttpExchange) -> Unit) : AutoCloseable {
    private val executor = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        createContext("/", handler)
        this.executor = this@LocalHttpServer.executor
        start()
    }
    val origin: URI = URI.create("http://127.0.0.1:${server.address.port}")

    override fun close() {
        server.stop(0)
        executor.shutdownNow()
        check(executor.awaitTermination(5, TimeUnit.SECONDS))
    }
}

internal fun HttpExchange.respond(status: Int, body: String = "") {
    val bytes = body.toByteArray(UTF_8)
    responseHeaders.add("Content-Type", "application/json; charset=utf-8")
    sendResponseHeaders(status, if (body.isEmpty()) -1 else bytes.size.toLong())
    use {
        if (bytes.isNotEmpty()) responseBody.write(bytes)
    }
}
