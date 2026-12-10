package jukebox.cli.http

import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets.UTF_8
import jukebox.cli.CliService
import jukebox.cli.CliServiceException
import jukebox.cli.QueueItem
import jukebox.http.CreateSongRequest
import jukebox.http.SongRequestResponse
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class HttpCliService(private val baseUrl: String = "http://127.0.0.1:8080") : CliService {
    private val json = Json { ignoreUnknownKeys = true }
    private val transport by lazy {
        try {
            JukeboxHttpTransport(URI.create(baseUrl))
        } catch (_: IllegalArgumentException) {
            throw CliServiceException("CONFIGURATION_ERROR", "JUKEBOX_URL must be an HTTP or HTTPS origin URL.")
        }
    }

    override fun addSong(nickname: String, songTitle: String): String {
        val response = transport.post("/api/requests", json.encodeToString(CreateSongRequest(nickname, songTitle)))
        requireStatus(response, CREATED)
        return decode<SongRequestResponse>(response.body()).id
    }

    override fun listSongs(): List<QueueItem> {
        val response = transport.get("/api/queue")
        requireStatus(response, OK)
        return decode<QueueViewResponse>(response.body()).upcoming.map { it.toQueueItem() }
    }

    override fun removeSong(requestId: String) {
        val id = URLEncoder.encode(requestId, UTF_8).replace("+", "%20").replace(".", "%2E")
        requireStatus(transport.delete("/api/requests/$id"), NO_CONTENT)
    }

    override fun nextSong(): QueueItem? {
        val response = transport.post("/api/queue/next")
        if (response.statusCode() == CONFLICT && decodeError(response).code == "QUEUE_EMPTY") return null
        requireStatus(response, OK)
        return decode<NextSongResponse>(response.body()).currentRequest?.toQueueItem()
    }

    private fun requireStatus(response: HttpResponse<String>, expected: Int) {
        if (response.statusCode() != expected) throw decodeError(response)
    }

    private fun decodeError(response: HttpResponse<String>): CliServiceException =
        mapHttpFailure(response.statusCode(), response.body(), json)

    private inline fun <reified T> decode(body: String): T = try {
        json.decodeFromString<T>(body)
    } catch (_: SerializationException) {
        throw CliServiceException("INVALID_RESPONSE", "The jukebox service returned an invalid response.")
    }

    private fun SongRequestResponse.toQueueItem() = QueueItem(nickname, songTitle)

    private companion object {
        const val OK = 200
        const val CREATED = 201
        const val NO_CONTENT = 204
        const val CONFLICT = 409
    }
}
