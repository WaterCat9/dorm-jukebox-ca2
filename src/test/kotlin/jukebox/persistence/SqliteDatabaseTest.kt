package jukebox.persistence

import java.nio.file.Files
import java.sql.Connection
import java.sql.SQLException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame

class SqliteDatabaseTest {
    @Test
    fun `successful transaction commits and returns its result`() {
        val directory = Files.createTempDirectory("jukebox-commit-test")
        try {
            val database = SqliteDatabase(directory.resolve("jukebox.db"))
            database.connection { connection ->
                connection.createStatement().use { it.execute("CREATE TABLE events (id INTEGER)") }
            }
            val result = database.transaction { connection ->
                connection.createStatement().use { it.execute("INSERT INTO events VALUES (1)") }
                "committed"
            }
            assertEquals("committed", result)
            assertEquals(1, database.connection(::eventCount))
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    @Test
    fun `all failure types roll back writes and preserve the original failure`() {
        val directory = Files.createTempDirectory("jukebox-rollback-test")
        try {
            val database = SqliteDatabase(directory.resolve("jukebox.db"))
            database.connection { connection ->
                connection.createStatement().use { it.execute("CREATE TABLE events (id INTEGER)") }
            }
            val failures = listOf(
                SQLException("SQL failure"),
                IllegalStateException("Domain failure"),
                AssertionError("Error failure"),
            )
            for (failure in failures) {
                val thrown = assertFailsWith<Throwable> {
                    database.transaction { connection ->
                        connection.createStatement().use { it.execute("INSERT INTO events VALUES (1)") }
                        throw failure
                    }
                }
                assertSame(failure, thrown)
                assertEquals(0, database.connection(::eventCount))
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun eventCount(connection: Connection): Int {
        return connection.createStatement().use { statement ->
            statement.executeQuery("SELECT COUNT(*) FROM events").use { resultSet ->
                check(resultSet.next())
                resultSet.getInt(1)
            }
        }
    }
}
