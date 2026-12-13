package jukebox.queue

import jukebox.persistence.SongRequestRecord

data class QueueView(
    val currentRequest: SongRequestRecord?,
    val upcoming: List<SongRequestRecord>,
)

data class NextSongResult(
    val completedRequest: SongRequestRecord?,
    val queue: QueueView,
)

class QueueService(private val store: QueueStore) {
    fun list(): QueueView = store.readQueue().toView()

    fun next(): NextSongResult {
        val result = store.advanceQueue { snapshot ->
            FairRotation.selectNext(snapshot.pending, snapshot.round)
        }
        return NextSongResult(result.completedRequest, result.snapshot.toView())
    }

    private fun QueueSnapshot.toView() = QueueView(
        currentRequest,
        FairRotation.orderFromRound(pending, round),
    )
}
