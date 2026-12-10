package jukebox.persistence

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SqliteSongRequestRepositoryTest {
    @Test
    fun `request order and playback state survive reopening the database`() {
        val tempDirectory = Files.createTempDirectory("jukebox-persistence-test")
        val databasePath = tempDirectory.resolve("jukebox.db")

        try {
            val firstRepository = SqliteSongRequestRepository(databasePath)
            val linOne = firstRepository.create("Lin", "Lin 1")
            val linTwo = firstRepository.create("Lin", "Lin 2")
            val zhouOne = firstRepository.create("Zhou", "Zhou 1")

            assertEquals(listOf(1, 2, 3), listOf(
                linOne.requestOrder,
                linTwo.requestOrder,
                zhouOne.requestOrder,
            ))

            val firstTransition = firstRepository.startNext(linTwo.id)
            assertNull(firstTransition.completedRequest)
            assertEquals(SongRequestStatus.PLAYING, firstTransition.currentRequest.status)
            assertEquals(1, firstTransition.currentRequest.playedOrder)

            val reopenedRepository = SqliteSongRequestRepository(databasePath)
            val zhouTwo = reopenedRepository.create("Zhou", "Zhou 2")
            assertEquals(4, zhouTwo.requestOrder)
            assertEquals(linTwo.id, reopenedRepository.current()?.id)
            assertEquals(
                listOf(linOne.id, zhouOne.id, zhouTwo.id),
                reopenedRepository.pending().map { it.id },
            )

            val secondTransition = reopenedRepository.startNext(zhouOne.id)
            assertEquals(SongRequestStatus.PLAYED, secondTransition.completedRequest?.status)
            assertEquals(linTwo.id, secondTransition.completedRequest?.id)
            assertEquals(SongRequestStatus.PLAYING, secondTransition.currentRequest.status)
            assertEquals(2, secondTransition.currentRequest.playedOrder)
            assertEquals(
                listOf(
                    SongRequestStatus.PENDING,
                    SongRequestStatus.PLAYED,
                    SongRequestStatus.PLAYING,
                    SongRequestStatus.PENDING,
                ),
                reopenedRepository.history().map { it.status },
            )
        } finally {
            tempDirectory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `cancellation is soft and rejects invalid state transitions`() {
        val tempDirectory = Files.createTempDirectory("jukebox-cancellation-test")
        val databasePath = tempDirectory.resolve("jukebox.db")

        try {
            val repository = SqliteSongRequestRepository(databasePath)
            val request = repository.create("Lin", "Sunny Day")
            val cancelled = repository.cancel(request.id)

            assertEquals(SongRequestStatus.REMOVED, cancelled.status)
            assertTrue(repository.pending().isEmpty())
            assertTrue(repository.history().any { it.id == request.id })

            assertFailsWith<InvalidSongRequestStateException> {
                repository.cancel(request.id)
            }
            assertFailsWith<SongRequestNotFoundException> {
                repository.cancel("missing-request")
            }
        } finally {
            tempDirectory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `starting a non-pending request is rejected`() {
        val tempDirectory = Files.createTempDirectory("jukebox-transition-test")
        val databasePath = tempDirectory.resolve("jukebox.db")

        try {
            val repository = SqliteSongRequestRepository(databasePath)
            val first = repository.create("Lin", "Lin 1")
            repository.startNext(first.id)

            assertFailsWith<InvalidSongRequestStateException> {
                repository.startNext(first.id)
            }
        } finally {
            tempDirectory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `rotation snapshot and end-of-queue completion survive restart`() {
        val tempDirectory = Files.createTempDirectory("jukebox-rotation-test")
        val databasePath = tempDirectory.resolve("jukebox.db")

        try {
            val repository = SqliteSongRequestRepository(databasePath)
            val lin = repository.create("Lin", "Lin 1")
            repository.create("Zhou", "Zhou 1")
            repository.startNext(lin.id)

            repository.saveRotationSnapshot(
                RotationSnapshot(
                    playerOrder = listOf("Lin", "Zhou"),
                    nextPosition = 1,
                ),
            )

            val reopenedRepository = SqliteSongRequestRepository(databasePath)
            assertEquals(
                RotationSnapshot(listOf("Lin", "Zhou"), 1),
                reopenedRepository.rotationSnapshot(),
            )

            val completed = reopenedRepository.completeCurrent()
            assertEquals(SongRequestStatus.PLAYED, completed?.status)
            assertNull(reopenedRepository.current())

            val finalRepository = SqliteSongRequestRepository(databasePath)
            assertNull(finalRepository.completeCurrent())
            assertEquals(
                SongRequestStatus.PLAYED,
                finalRepository.find(lin.id)?.status,
            )
        } finally {
            tempDirectory.toFile().deleteRecursively()
        }
    }
}
