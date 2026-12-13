package jukebox.queue

import jukebox.persistence.SongRequestRecord

data class QueueSnapshot(
    val currentRequest: SongRequestRecord?,
    val pending: List<SongRequestRecord>,
    val round: ActiveRound?,
)

data class QueueAdvance(
    val completedRequest: SongRequestRecord?,
    val snapshot: QueueSnapshot,
)

interface QueueStore {
    fun readQueue(): QueueSnapshot

    /** Read, select and commit under the same lock and database transaction. */
    fun advanceQueue(select: (QueueSnapshot) -> RotationSelection?): QueueAdvance
}

class EmptyQueueException : IllegalStateException("The queue is empty")
