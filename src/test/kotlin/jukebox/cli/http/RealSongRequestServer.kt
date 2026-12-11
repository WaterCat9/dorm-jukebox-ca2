package jukebox.cli.http

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.net.URI
import java.nio.file.Files
import jukebox.http.configureSongRequestApi
import jukebox.persistence.SqliteSongRequestRepository
import kotlinx.coroutines.runBlocking

internal class RealSongRequestServer : AutoCloseable {
    private val directory = Files.createTempDirectory("jukebox-cli-api-")
    val repository = SqliteSongRequestRepository(directory.resolve("jukebox.db"))
    private val server = embeddedServer(Netty, host = "127.0.0.1", port = 0) {
        configureSongRequestApi(repository)
    }.start(wait = false)
    val origin: URI = runBlocking {
        URI.create("http://127.0.0.1:${server.engine.resolvedConnectors().single().port}")
    }

    override fun close() {
        try {
            server.stop(0, STOP_TIMEOUT_MILLIS)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 1000L
    }
}
