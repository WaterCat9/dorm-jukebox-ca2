package jukebox.queue

import java.util.ArrayDeque
import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestStatus

object FairRotation {
    /** Selects a request and the round state to commit if playback advances. */
    fun selectNext(
        requests: List<SongRequestRecord>,
        round: ActiveRound? = null,
    ): RotationSelection? {
        val pending = pendingInOrder(requests)
        if (pending.isEmpty()) return null

        val currentRound = round ?: startRound(pending)
        return selectFromRound(pending, currentRound)
            ?: selectFromRound(pending, startRound(pending))
    }

    /** Previews the remaining turns without changing requests or round progress. */
    fun orderFromRound(
        requests: List<SongRequestRecord>,
        round: ActiveRound? = null,
    ): List<SongRequestRecord> {
        val pending = pendingInOrder(requests)
        if (round == null) return orderPending(pending)

        val eligible = eligibleByPlayer(pending, round)
        val currentTurns = round.playerOrder.drop(round.nextPosition).mapNotNull { eligible[it] }
        val selectedIds = currentTurns.map { it.id }.toSet()
        return currentTurns + orderPending(pending.filterNot { it.id in selectedIds })
    }

    /** Orders pending requests from a new round; does not resume an active round. */
    fun orderFromNewRound(
        requests: List<SongRequestRecord>,
    ): List<SongRequestRecord> = orderPending(pendingInOrder(requests))

    private fun orderPending(pending: List<SongRequestRecord>): List<SongRequestRecord> {
        val queues = pending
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

    private fun pendingInOrder(requests: List<SongRequestRecord>) =
        requests.filter { it.status == SongRequestStatus.PENDING }.sortedBy { it.requestOrder }

    private fun startRound(pending: List<SongRequestRecord>) = ActiveRound(
        playerOrder = pending.map { it.nickname }.distinct(),
        nextPosition = 0,
        requestOrderLimit = pending.last().requestOrder,
    )

    private fun eligibleByPlayer(pending: List<SongRequestRecord>, round: ActiveRound) =
        pending.filter { it.requestOrder <= round.requestOrderLimit }
            .distinctBy { it.nickname }
            .associateBy { it.nickname }

    private fun selectFromRound(
        pending: List<SongRequestRecord>,
        round: ActiveRound,
    ): RotationSelection? {
        val eligible = eligibleByPlayer(pending, round)
        for (position in round.nextPosition until round.playerOrder.size) {
            val request = eligible[round.playerOrder[position]] ?: continue
            return RotationSelection(request, round.copy(nextPosition = position + 1))
        }
        return null
    }
}
