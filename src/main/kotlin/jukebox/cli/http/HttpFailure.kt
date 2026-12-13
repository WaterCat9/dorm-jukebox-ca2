package jukebox.cli.http

import jukebox.cli.CliServiceException
import jukebox.http.ErrorResponse
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

private const val BAD_REQUEST = 400
private const val NOT_FOUND = 404
private const val CONFLICT = 409
private const val UNAVAILABLE = 503
private const val INTERNAL_ERROR = 500

// Match status and code together; do not print arbitrary server messages or response bodies.
internal fun mapHttpFailure(status: Int, body: String, json: Json): CliServiceException {
    val code = try {
        json.decodeFromString<ErrorResponse>(body).code
    } catch (_: SerializationException) {
        null
    }
    val message = when (status to code) {
        BAD_REQUEST to "VALIDATION_ERROR" -> "The request failed service validation."
        NOT_FOUND to "REQUEST_NOT_FOUND" -> "Song request not found."
        CONFLICT to "INVALID_STATE_TRANSITION" -> "This request cannot be cancelled in its current state."
        CONFLICT to "QUEUE_EMPTY" -> "The queue is empty."
        UNAVAILABLE to "SERVICE_UNAVAILABLE" -> "The jukebox service is temporarily unavailable."
        INTERNAL_ERROR to "INTERNAL_ERROR" -> "The jukebox service could not complete the request."
        else -> null
    }
    return if (message == null) {
        CliServiceException("HTTP_ERROR", "The jukebox service returned HTTP $status.")
    } else {
        CliServiceException(checkNotNull(code), message)
    }
}
