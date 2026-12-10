package jukebox.queue

import jukebox.persistence.SongRequestRecord

/** All three fields must be saved together with the playback transition. */
data class ActiveRound(
    val playerOrder: List<String>,
    val nextPosition: Int,
    val requestOrderLimit: Int,
) {
    init {
        require(playerOrder.all { it.isNotBlank() }) { "Round player names must not be blank" }
        require(playerOrder.distinct().size == playerOrder.size) { "Round players must be unique" }
        require(nextPosition in 0..playerOrder.size) { "Round position is out of bounds" }
        require(requestOrderLimit >= 0) { "Request order limit must not be negative" }
    }
}

data class RotationSelection(
    val request: SongRequestRecord,
    val round: ActiveRound,
)
