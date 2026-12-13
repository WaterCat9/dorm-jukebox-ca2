package jukebox.cli.http

import jukebox.http.SongRequestResponse
import kotlinx.serialization.Serializable

@Serializable
internal data class NextSongResponse(
    val completedRequest: SongRequestResponse?,
    val currentRequest: SongRequestResponse?,
    val upcoming: List<SongRequestResponse>,
)
