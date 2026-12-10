package jukebox.queue

import java.util.ArrayDeque
import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestStatus

object FairRotation {
    /** Orders pending requests from a new round; does not resume an active round. */
    fun orderFromNewRound(
        requests: List<SongRequestRecord>,
    ): List<SongRequestRecord> {
        val queues = requests
            .filter { it.status == SongRequestStatus.PENDING }
            .sortedBy { it.requestOrder }
            .groupBy { it.nickname }
            .values
            .map { ArrayDeque(it) }
            .toMutableList()

        val ordered = mutableListOf<SongRequestRecord>()

        while (queues.isNotEmpty()) {
            // Each round uses the earliest remaining request for each person.
            queues.sortBy { it.first().requestOrder }

            for (queue in queues) {
                ordered.add(queue.removeFirst())
            }

            queues.removeAll { it.isEmpty() }
        }

        return ordered
    }
}
