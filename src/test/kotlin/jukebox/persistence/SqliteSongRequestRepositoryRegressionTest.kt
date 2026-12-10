package jukebox.persistence

import java.nio.file.Files
import java.sql.DriverManager
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SqliteSongRequestRepositoryRegressionTest {
    @Test
    fun `input limits and trimming preserve request order`() {
        val directory = Files.createTempDirectory("jukebox-limits-test")
        try {
            val repository = SqliteSongRequestRepository(directory.resolve("jukebox.db"))
            val nickname = "n".repeat(30)
            val title = "t".repeat(100)
            val first = repository.create(" $nickname ", " $title ")
            assertEquals(nickname, first.nickname)
            assertEquals(title, first.songTitle)
            assertFailsWith<IllegalArgumentException> { repository.create(nickname + "n", title) }
            assertFailsWith<IllegalArgumentException> { repository.create(nickname, title + "t") }
            assertFailsWith<IllegalArgumentException> { repository.create(" ", title) }
            assertFailsWith<IllegalArgumentException> { repository.create(nickname, " ") }
            assertEquals(2, repository.create("Lin", "Next").requestOrder)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `legacy metadata gains rotation position without resetting counters`() {
        val directory = Files.createTempDirectory("jukebox-migration-test")
        val databasePath = directory.resolve("jukebox.db")
        try {
            DriverManager.getConnection("jdbc:sqlite:$databasePath").use { connection ->
                connection.createStatement().use { statement ->
                    statement.execute(
                        """
                        CREATE TABLE playback_metadata (
                            id INTEGER PRIMARY KEY CHECK (id = 1),
                            next_request_order INTEGER NOT NULL,
                            next_played_order INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    statement.execute("INSERT INTO playback_metadata VALUES (1, 7, 4)")
                }
            }
            val repository = SqliteSongRequestRepository(databasePath)
            assertEquals(RotationSnapshot(emptyList(), 0), repository.rotationSnapshot())
            val request = repository.create("Lin", "After migration")
            assertEquals(7, request.requestOrder)
            assertEquals(4, repository.startNext(request.id).currentRequest.playedOrder)
            val reopened = SqliteSongRequestRepository(databasePath)
            assertEquals(8, reopened.create("Zhou", "After restart").requestOrder)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `failed insert rolls back request order metadata`() {
        val directory = Files.createTempDirectory("jukebox-insert-rollback-test")
        val databasePath = directory.resolve("jukebox.db")
        try {
            val repository = SqliteSongRequestRepository(databasePath)
            val first = repository.create("Lin", "First")
            DriverManager.getConnection("jdbc:sqlite:$databasePath").use { connection ->
                connection.createStatement().use { statement ->
                    statement.execute(
                        """
                        CREATE TRIGGER reject_insert BEFORE INSERT ON song_requests
                        BEGIN SELECT RAISE(ABORT, 'forced insert failure'); END
                        """.trimIndent(),
                    )
                }
            }
            assertFailsWith<SQLException> { repository.create("Zhou", "Rejected") }
            assertEquals(listOf(first), repository.history())
            DriverManager.getConnection("jdbc:sqlite:$databasePath").use { connection ->
                connection.createStatement().use { it.execute("DROP TRIGGER reject_insert") }
            }
            assertEquals(2, repository.create("Zhou", "Accepted").requestOrder)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
