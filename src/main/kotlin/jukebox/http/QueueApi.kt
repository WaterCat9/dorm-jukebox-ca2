package jukebox.http

import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import jukebox.queue.EmptyQueueException
import jukebox.queue.QueueService
import kotlinx.serialization.Serializable

@Serializable
data class QueueResponse(
    val currentRequest: SongRequestResponse?,
    val upcoming: List<SongRequestResponse>,
)

@Serializable
data class NextSongResponse(
    val completedRequest: SongRequestResponse?,
    val currentRequest: SongRequestResponse?,
    val upcoming: List<SongRequestResponse>,
)

internal fun Route.queueRoutes(service: QueueService) {
    get("/api/queue") {
        val view = runCatching { service.list() }.getOrElse { error ->
            call.respondRepositoryFailure(error)
            return@get
        }
        call.respond(QueueResponse(view.currentRequest?.toResponse(), view.upcoming.map { it.toResponse() }))
    }
    post("/api/queue/next") {
        val result = runCatching { service.next() }.getOrElse { error ->
            if (error is EmptyQueueException) {
                call.respond(HttpStatusCode.Conflict, ErrorResponse("QUEUE_EMPTY", "The queue is empty"))
            } else {
                call.respondRepositoryFailure(error)
            }
            return@post
        }
        call.respond(
            NextSongResponse(
                result.completedRequest?.toResponse(),
                result.queue.currentRequest?.toResponse(),
                result.queue.upcoming.map { it.toResponse() },
            ),
        )
    }
}
