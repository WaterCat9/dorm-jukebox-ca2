package jukebox.queue

import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ActiveRoundTest {
    @Test
    fun `starts a round from sorted pending requests only`() {
        val requests = listOf(
            request(4, "lin"), request(2, "Lin"), request(1, "Zhou"),
            request(5, "Mei", SongRequestStatus.REMOVED),
            request(3, "Lin", SongRequestStatus.PLAYING),
        )

        val selected = assertNotNull(FairRotation.selectNext(requests))

        assertEquals(1, selected.request.requestOrder)
        assertEquals(ActiveRound(listOf("Zhou", "Lin", "lin"), 1, 4), selected.round)
    }

    @Test
    fun `resumes frozen order instead of starting another round`() {
        val round = ActiveRound(listOf("Lin", "Zhou"), 1, 4)
        val requests = listOf(request(4, "Zhou"), request(2, "Lin"), request(3, "Zhou"))

        val selected = assertNotNull(FairRotation.selectNext(requests, round))

        assertEquals(3, selected.request.requestOrder)
        assertEquals(round.copy(nextPosition = 2), selected.round)
        assertEquals(listOf(3, 2, 4), preview(requests, round))
    }

    @Test
    fun `new participants wait until the next round`() {
        val round = ActiveRound(listOf("Lin", "Zhou"), 1, 3)
        val requests = listOf(request(2, "Lin"), request(3, "Zhou"), request(4, "Mei"))

        assertEquals(listOf(3, 2, 4), preview(requests, round))
        assertEquals(listOf(3, 2, 4), advanceAll(requests, round))
    }

    @Test
    fun `cancelling and rejoining cannot reclaim a turn in the current round`() {
        val round = ActiveRound(listOf("Lin", "Zhou", "Mei"), 1, 4)
        val requests = listOf(
            request(1, "Lin", SongRequestStatus.PLAYING),
            request(2, "Lin"),
            request(3, "Zhou", SongRequestStatus.REMOVED),
            request(4, "Mei"),
            request(5, "Zhou"),
        )

        val selected = assertNotNull(FairRotation.selectNext(requests, round))

        assertEquals(4, selected.request.requestOrder)
        assertEquals(3, selected.round.nextPosition)
        assertEquals(listOf(4, 2, 5), preview(requests, round))
        assertEquals(listOf(4, 2, 5), advanceAll(requests, round))
    }

    @Test
    fun `another request accepted before the round can replace a cancelled song`() {
        val round = ActiveRound(listOf("Lin", "Zhou", "Mei"), 1, 4)
        val requests = listOf(
            request(2, "Zhou", SongRequestStatus.REMOVED),
            request(3, "Zhou"), request(4, "Mei"), request(5, "Zhou"),
        )

        assertEquals(listOf(3, 4, 5), preview(requests, round))
        assertEquals(listOf(3, 4, 5), advanceAll(requests, round))
    }

    @Test
    fun `rebuilds player order when all remaining turns are ineligible`() {
        val round = ActiveRound(listOf("Lin", "Zhou"), 1, 2)
        val requests = listOf(request(4, "Zhou"), request(3, "Mei"), request(5, "Lin"))

        val selected = assertNotNull(FairRotation.selectNext(requests, round))

        assertEquals(3, selected.request.requestOrder)
        assertEquals(ActiveRound(listOf("Mei", "Zhou", "Lin"), 1, 5), selected.round)
    }

    @Test
    fun `reconstructed round state produces the same remaining sequence`() {
        val requests = listOf(request(1, "Lin"), request(2, "Lin"), request(3, "Zhou"))
        val first = assertNotNull(FairRotation.selectNext(requests))
        val restored = ActiveRound(
            first.round.playerOrder.toList(), first.round.nextPosition, first.round.requestOrderLimit,
        )
        val remaining = requests.filterNot { it.id == first.request.id } + request(4, "Mei")

        assertEquals(listOf(3, 2, 4), advanceAll(remaining, restored))
        assertEquals(advanceAll(remaining, first.round), advanceAll(remaining, restored))
    }

    @Test
    fun `preview and selection leave supplied requests and progress unchanged`() {
        val round = ActiveRound(listOf("Lin", "Zhou"), 1, 3)
        val requests = listOf(request(2, "Lin"), request(3, "Zhou"))
        val originalRequests = requests.toList()
        val first = FairRotation.selectNext(requests, round)

        repeat(2) {
            assertEquals(listOf(3, 2), preview(requests, round))
            assertEquals(first, FairRotation.selectNext(requests, round))
        }
        assertEquals(originalRequests, requests)
        assertEquals(ActiveRound(listOf("Lin", "Zhou"), 1, 3), round)
    }

    @Test
    fun `no pending songs produces no selection or upcoming songs`() {
        val round = ActiveRound(listOf("Lin"), 1, 1)
        val requests = listOf(request(1, "Lin", SongRequestStatus.PLAYING))

        assertNull(FairRotation.selectNext(requests, round))
        assertEquals(emptyList(), preview(requests, round))
        assertNull(FairRotation.selectNext(emptyList()))
    }

    @Test
    fun `exhausted round starts again in earliest remaining request order`() {
        val round = ActiveRound(listOf("Lin", "Zhou"), 2, 4)
        val requests = listOf(request(4, "Lin"), request(3, "Zhou"))

        assertEquals(listOf(3, 4), advanceAll(requests, round))
        assertEquals(listOf(3, 4), preview(requests, round))
    }

    @Test
    fun `rejects inconsistent round metadata`() {
        assertFailsWith<IllegalArgumentException> { ActiveRound(listOf("Lin", "Lin"), 0, 2) }
        assertFailsWith<IllegalArgumentException> { ActiveRound(listOf(" "), 0, 1) }
        assertFailsWith<IllegalArgumentException> { ActiveRound(listOf("Lin"), -1, 1) }
        assertFailsWith<IllegalArgumentException> { ActiveRound(listOf("Lin"), 2, 1) }
        assertFailsWith<IllegalArgumentException> { ActiveRound(emptyList(), 0, -1) }
    }

    private fun preview(requests: List<SongRequestRecord>, round: ActiveRound) =
        FairRotation.orderFromRound(requests, round).map { it.requestOrder }

    private fun advanceAll(requests: List<SongRequestRecord>, initialRound: ActiveRound): List<Int> {
        var round = initialRound
        val remaining = requests.toMutableList()
        return buildList {
            while (true) {
                val selected = FairRotation.selectNext(remaining, round) ?: break
                add(selected.request.requestOrder)
                remaining.removeAll { it.id == selected.request.id }
                round = selected.round
            }
        }
    }

    private fun request(
        order: Int,
        nickname: String,
        status: SongRequestStatus = SongRequestStatus.PENDING,
    ) = SongRequestRecord(
        id = "req-$order",
        nickname = nickname,
        songTitle = "Song $order",
        status = status,
        requestOrder = order,
        playedOrder = null,
        createdAt = "2026-12-10T00:00:00Z",
    )
}
