package jukebox.http

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import jukebox.persistence.InvalidSongRequestStateException
import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestNotFoundException
import jukebox.persistence.SqliteSongRequestRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Path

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

fun Application.configureSongRequestApi(repository: SqliteSongRequestRepository) {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            },
        )
    }

    routing {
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
            val validationError = when {
                nickname.isBlank() -> ErrorResponse(
                    code = "VALIDATION_ERROR",
                    message = "Nickname must not be blank",
                    details = mapOf("field" to "nickname"),
                )

                nickname.length > 30 -> ErrorResponse(
                    code = "VALIDATION_ERROR",
                    message = "Nickname must not exceed 30 characters",
                    details = mapOf("field" to "nickname"),
                )

                songTitle.isBlank() -> ErrorResponse(
                    code = "VALIDATION_ERROR",
                    message = "Song title must not be blank",
                    details = mapOf("field" to "songTitle"),
                )

                songTitle.length > 100 -> ErrorResponse(
                    code = "VALIDATION_ERROR",
                    message = "Song title must not exceed 100 characters",
                    details = mapOf("field" to "songTitle"),
                )

                else -> null
            }

            if (validationError != null) {
                call.respond(HttpStatusCode.BadRequest, validationError)
                return@post
            }

            val record = repository.create(nickname, songTitle)
            call.response.header(HttpHeaders.Location, "/api/requests/${record.id}")
            call.respond(HttpStatusCode.Created, record.toResponse())
        }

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

            try {
                repository.cancel(requestId)
                call.respond(HttpStatusCode.NoContent)
            } catch (_: SongRequestNotFoundException) {
                call.respond(
                    HttpStatusCode.NotFound,
                    ErrorResponse(
                        code = "REQUEST_NOT_FOUND",
                        message = "Song request not found",
                    ),
                )
            } catch (error: InvalidSongRequestStateException) {
                call.respond(
                    HttpStatusCode.Conflict,
                    ErrorResponse(
                        code = "INVALID_STATE_TRANSITION",
                        message = error.message ?: "Request cannot be cancelled",
                    ),
                )
            }
        }
    }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val databasePath = Path.of(System.getenv("JUKEBOX_DB") ?: "data/jukebox.db")
    val repository = SqliteSongRequestRepository(databasePath)

    embeddedServer(Netty, host = "0.0.0.0", port = port) {
        configureSongRequestApi(repository)
    }.start(wait = true)
}

private fun SongRequestRecord.toResponse() = SongRequestResponse(
    id = id,
    nickname = nickname,
    songTitle = songTitle,
    status = status.name,
    requestOrder = requestOrder,
    playedOrder = playedOrder,
    createdAt = createdAt,
)
