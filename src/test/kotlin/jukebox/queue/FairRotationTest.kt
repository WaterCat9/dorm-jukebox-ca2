package jukebox.queue

import jukebox.persistence.SongRequestRecord
import jukebox.persistence.SongRequestStatus
import kotlin.test.Test
import kotlin.test.assertEquals

class FairRotationTest {
    @Test
    fun `empty queue returns no requests`() {
        assertEquals(emptyList(), FairRotation.orderFromNewRound(emptyList()))
    }

    @Test
    fun `equal totals alternate between requesters`() {
        val requests = listOf(
            request(1, "Lin"),
            request(2, "Lin"),
            request(3, "Zhou"),
            request(4, "Zhou"),
        )

        assertEquals(listOf(1, 3, 2, 4), playbackOrder(requests))
    }

    @Test
    fun `requester with no songs left is skipped`() {
        val requests = listOf(
            request(1, "Lin"),
            request(2, "Lin"),
            request(3, "Lin"),
            request(4, "Zhou"),
            request(5, "Zhou"),
        )

        assertEquals(listOf(1, 4, 2, 5, 3), playbackOrder(requests))
    }

    @Test
    fun `each round uses the earliest remaining request order`() {
        val requests = listOf(
            request(4, "Lin"),
            request(2, "Zhou"),
            request(1, "Lin"),
            request(3, "Zhou"),
        )

        assertEquals(listOf(1, 2, 3, 4), playbackOrder(requests))
    }

    @Test
    fun `only pending requests are included`() {
        val requests = listOf(
            request(1, "Lin").copy(
                status = SongRequestStatus.PLAYED,
                playedOrder = 1,
            ),
            request(2, "Zhou").copy(
                status = SongRequestStatus.PLAYING,
                playedOrder = 2,
            ),
            request(3, "Lin").copy(
                status = SongRequestStatus.REMOVED,
            ),
            request(4, "Zhou"),
            request(5, "Lin"),
        )

        assertEquals(listOf(4, 5), playbackOrder(requests))
    }

    @Test
    fun `nicknames are case sensitive`() {
        val requests = listOf(
            request(1, "Lin"),
            request(2, "Lin"),
            request(3, "lin"),
        )

        assertEquals(listOf(1, 3, 2), playbackOrder(requests))
    }

    private fun playbackOrder(
        requests: List<SongRequestRecord>,
    ): List<Int> =
        FairRotation.orderFromNewRound(requests).map { it.requestOrder }

    private fun request(
        order: Int,
        nickname: String,
    ) = SongRequestRecord(
        id = "req-$order",
        nickname = nickname,
        songTitle = "Song $order",
        status = SongRequestStatus.PENDING,
        requestOrder = order,
        playedOrder = null,
        createdAt = "2026-12-10T00:00:00Z",
    )
}
