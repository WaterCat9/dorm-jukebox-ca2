package jukebox.queue

import java.nio.file.Files
import java.nio.file.Path
import java.sql.DriverManager
import java.sql.SQLException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import jukebox.persistence.SqliteSongRequestRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class QueuePersistenceTest {
    @Test
    fun `preview is read only and restart preserves cutoff after cancellation and rejoin`() = withDatabase { path ->
        val repository = SqliteSongRequestRepository(path)
        val lin = repository.create("Lin", "L1")
        val lin2 = repository.create("Lin", "L2")
        val zhou = repository.create("Zhou", "Z1")
        val mei = repository.create("Mei", "M1")
        val service = QueueService(repository.queueStore)
        assertEquals(lin.id, service.next().queue.currentRequest?.id)
        repository.cancel(zhou.id)
        val rejoined = repository.create("Zhou", "Z2")
        val before = repository.queueStore.readQueue()
        repeat(2) {
            assertEquals(listOf(mei.id, lin2.id, rejoined.id), service.list().upcoming.map { it.id })
        }
        assertEquals(before, repository.queueStore.readQueue())
        val reopened = SqliteSongRequestRepository(path)
        assertEquals(before, reopened.queueStore.readQueue())
        val resumed = QueueService(reopened.queueStore)
        assertEquals(mei.id, resumed.next().queue.currentRequest?.id)
        assertEquals(lin2.id, resumed.next().queue.currentRequest?.id)
        assertEquals(rejoined.id, resumed.next().queue.currentRequest?.id)
        assertNull(resumed.next().queue.currentRequest)
        val empty = reopened.queueStore.readQueue()
        assertFailsWith<EmptyQueueException> { resumed.next() }
        assertEquals(empty, reopened.queueStore.readQueue())
    }

    @Test
    fun `failed round write rolls back playback and sequence counters`() = withDatabase { path ->
        val repository = SqliteSongRequestRepository(path)
        val first = repository.create("Lin", "L1")
        val second = repository.create("Zhou", "Z1")
        val service = QueueService(repository.queueStore)
        service.next()
        val before = repository.queueStore.readQueue()
        sql(path, """
            CREATE TRIGGER reject_round BEFORE UPDATE OF rotation_request_order_limit ON playback_metadata
            BEGIN SELECT RAISE(ABORT, 'injected storage failure'); END
        """.trimIndent())
        assertFailsWith<SQLException> { service.next() }
        assertEquals(before, repository.queueStore.readQueue())
        sql(path, "DROP TRIGGER reject_round")
        val result = service.next()
        assertEquals(first.id, result.completedRequest?.id)
        assertEquals(second.id, result.queue.currentRequest?.id)
        assertEquals(2, result.queue.currentRequest?.playedOrder)
    }

    @Test
    fun `concurrent advances start each request once`() = withDatabase { path ->
        val repository = SqliteSongRequestRepository(path)
        val count = 12
        repeat(count) { repository.create("P$it", "Song$it") }
        val service = QueueService(repository.queueStore)
        val executor = Executors.newFixedThreadPool(4)
        try {
            val results = executor.invokeAll(List(count) { Callable { service.next().queue.currentRequest } })
                .map { assertNotNull(it.get(10, TimeUnit.SECONDS)) }
            assertEquals(count, results.map { it.id }.toSet().size)
            assertEquals((1..count).toList(), results.map { it.playedOrder }.sortedBy { it })
            assertEquals(count, repository.current()?.playedOrder)
        } finally {
            executor.shutdownNow()
            executor.awaitTermination(10, TimeUnit.SECONDS)
        }
    }

    @Test
    fun `old metadata migrates without losing requests`() = withDatabase { path ->
        val repository = SqliteSongRequestRepository(path)
        val first = repository.create("Lin", "L1")
        sql(path, "ALTER TABLE playback_metadata DROP COLUMN rotation_request_order_limit")
        val migrated = SqliteSongRequestRepository(path)
        assertNull(migrated.queueStore.readQueue().round)
        assertEquals(first.id, QueueService(migrated.queueStore).next().queue.currentRequest?.id)
        assertEquals(2, migrated.create("Zhou", "Z1").requestOrder)
    }

    private fun sql(path: Path, command: String) {
        DriverManager.getConnection("jdbc:sqlite:${path.toAbsolutePath()}").use { connection ->
            connection.createStatement().use { it.execute(command) }
        }
    }

    private fun withDatabase(block: (Path) -> Unit) {
        val directory = Files.createTempDirectory("queue-persistence-")
        try { block(directory.resolve("test.db")) } finally { directory.toFile().deleteRecursively() }
    }
}
