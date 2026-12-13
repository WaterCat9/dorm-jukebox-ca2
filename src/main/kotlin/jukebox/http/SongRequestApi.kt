package jukebox.http

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import jukebox.persistence.InvalidSongRequestStateException
import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestNotFoundException
import jukebox.persistence.SongRequestStore
import jukebox.persistence.SqliteSongRequestRepository
import jukebox.queue.QueueService
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.sql.SQLException
import java.nio.file.Path

private const val MAX_NICKNAME_LENGTH = 30
private const val MAX_SONG_TITLE_LENGTH = 100
private const val DEFAULT_PORT = 8080

@Serializable
data class CreateSongRequest(
    val nickname: String? = null,
    val songTitle: String? = null,
)

@Serializable
data class SongRequestResponse(
    val id: String,
    val nickname: String,
    val songTitle: String,
    val status: String,
    val requestOrder: Int,
    val playedOrder: Int?,
    val createdAt: String,
)

@Serializable
data class ErrorResponse(
    val code: String,
    val message: String,
    val details: Map<String, String>? = null,
)

fun Application.configureSongRequestApi(
    repository: SongRequestStore,
    queueService: QueueService? = (repository as? SqliteSongRequestRepository)?.queueStore?.let(::QueueService),
) {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = false
            },
        )
    }

    routing {
        createSongRequest(repository)
        cancelSongRequest(repository)
        if (queueService != null) queueRoutes(queueService)
    }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: DEFAULT_PORT
    val databasePath = Path.of(System.getenv("JUKEBOX_DB") ?: "data/jukebox.db")
    val repository = SqliteSongRequestRepository(databasePath)

    embeddedServer(Netty, host = "0.0.0.0", port = port) {
        configureSongRequestApi(repository)
    }.start(wait = true)
}

private fun Route.createSongRequest(repository: SongRequestStore) {
    post("/api/requests") {
        val request = runCatching { call.receive<CreateSongRequest>() }
            .getOrElse {
                call.respond(
                    HttpStatusCode.BadRequest,
                    ErrorResponse(
                        code = "VALIDATION_ERROR",
                        message = "Request body must contain valid JSON",
                    ),
                )
                return@post
            }

        val nickname = request.nickname.orEmpty().trim()
        val songTitle = request.songTitle.orEmpty().trim()
        val validationError = validateCreateRequest(nickname, songTitle)
        if (validationError != null) {
            call.respond(HttpStatusCode.BadRequest, validationError)
            return@post
        }

        val record = runCatching { repository.create(nickname, songTitle) }
            .getOrElse { error ->
                call.respondRepositoryFailure(error)
                return@post
            }
        call.response.header(HttpHeaders.Location, "/api/requests/${record.id}")
        call.respond(HttpStatusCode.Created, record.toResponse())
    }
}

private fun Route.cancelSongRequest(repository: SongRequestStore) {
    delete("/api/requests/{id}") {
        val requestId = call.parameters["id"]
        if (requestId.isNullOrBlank()) {
            call.respond(
                HttpStatusCode.BadRequest,
                ErrorResponse(
                    code = "VALIDATION_ERROR",
                    message = "Request ID must not be blank",
                    details = mapOf("field" to "id"),
                ),
            )
            return@delete
        }

        val failure = runCatching { repository.cancel(requestId) }.exceptionOrNull()
        when (failure) {
            null -> call.respond(HttpStatusCode.NoContent)
            is SongRequestNotFoundException -> call.respond(
                HttpStatusCode.NotFound,
                ErrorResponse("REQUEST_NOT_FOUND", "Song request not found"),
            )

            is InvalidSongRequestStateException -> call.respond(
                HttpStatusCode.Conflict,
                ErrorResponse(
                    code = "INVALID_STATE_TRANSITION",
                    message = failure.message ?: "Request cannot be cancelled",
                ),
            )

            else -> call.respondRepositoryFailure(failure)
        }
    }
}

internal suspend fun ApplicationCall.respondRepositoryFailure(error: Throwable) {
    if (error is SQLException) {
        respond(
            HttpStatusCode.ServiceUnavailable,
            ErrorResponse(
                code = "SERVICE_UNAVAILABLE",
                message = "The request store is temporarily unavailable",
            ),
        )
    } else {
        respond(
            HttpStatusCode.InternalServerError,
            ErrorResponse(
                code = "INTERNAL_ERROR",
                message = "An unexpected error occurred",
            ),
        )
    }
}

private fun validateCreateRequest(nickname: String, songTitle: String): ErrorResponse? {
    return when {
        nickname.isBlank() -> validationError("nickname", "Nickname must not be blank")
        nickname.length > MAX_NICKNAME_LENGTH -> validationError(
            "nickname",
            "Nickname must not exceed $MAX_NICKNAME_LENGTH characters",
        )

        songTitle.isBlank() -> validationError("songTitle", "Song title must not be blank")
        songTitle.length > MAX_SONG_TITLE_LENGTH -> validationError(
            "songTitle",
            "Song title must not exceed $MAX_SONG_TITLE_LENGTH characters",
        )

        else -> null
    }
}

private fun validationError(field: String, message: String) = ErrorResponse(
    code = "VALIDATION_ERROR",
    message = message,
    details = mapOf("field" to field),
)

internal fun SongRequestRecord.toResponse() = SongRequestResponse(
    id = id,
    nickname = nickname,
    songTitle = songTitle,
    status = status.name,
    requestOrder = requestOrder,
    playedOrder = playedOrder,
    createdAt = createdAt,
)
