package jukebox.persistence

import java.sql.Connection
import java.sql.ResultSet

internal object SongRequestSchema {
    fun initialize(connection: Connection) {
        createTables(connection)
        migrateMetadata(connection)
        seedMetadata(connection)
    }

    private fun createTables(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.execute("PRAGMA journal_mode = WAL")
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS song_requests (
                    id TEXT PRIMARY KEY,
                    nickname TEXT NOT NULL,
                    song_title TEXT NOT NULL,
                    status TEXT NOT NULL CHECK (
                        status IN ('PENDING', 'PLAYING', 'PLAYED', 'REMOVED')
                    ),
                    request_order INTEGER NOT NULL UNIQUE CHECK (request_order > 0),
                    played_order INTEGER UNIQUE CHECK (
                        played_order IS NULL OR played_order > 0
                    ),
                    created_at TEXT NOT NULL
                )
                """.trimIndent(),
            )
            statement.execute(
                """
                CREATE UNIQUE INDEX IF NOT EXISTS one_playing_request
                ON song_requests(status)
                WHERE status = 'PLAYING'
                """.trimIndent(),
            )
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS playback_metadata (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    next_request_order INTEGER NOT NULL,
                    next_played_order INTEGER NOT NULL,
                    next_rotation_position INTEGER NOT NULL
                )
                """.trimIndent(),
            )
            statement.execute(
                """
                CREATE TABLE IF NOT EXISTS rotation_state (
                    position INTEGER PRIMARY KEY,
                    nickname TEXT NOT NULL UNIQUE
                )
                """.trimIndent(),
            )
        }
    }

    private fun migrateMetadata(connection: Connection) {
        if (!columnExists(connection, "playback_metadata", "rotation_request_order_limit")) {
            connection.createStatement().use { statement ->
                statement.execute(
                    "ALTER TABLE playback_metadata ADD COLUMN rotation_request_order_limit INTEGER NOT NULL DEFAULT -1",
                )
            }
        }

        if (!columnExists(connection, "playback_metadata", "next_rotation_position")) {
            connection.createStatement().use { statement ->
                statement.execute(
                    """
                    ALTER TABLE playback_metadata
                    ADD COLUMN next_rotation_position INTEGER NOT NULL DEFAULT 0
                    """.trimIndent(),
                )
            }
        }
    }

    private fun seedMetadata(connection: Connection) {
        connection.createStatement().use { statement ->
            statement.execute(
                """
                INSERT OR IGNORE INTO playback_metadata (
                    id, next_request_order, next_played_order, next_rotation_position
                ) VALUES (1, 1, 1, 0)
                """.trimIndent(),
            )
        }
    }

    private fun columnExists(connection: Connection, table: String, column: String): Boolean {
        return connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA table_info($table)").use { resultSet ->
                resultSet.hasColumn(column)
            }
        }
    }

    private fun ResultSet.hasColumn(column: String): Boolean {
        while (next()) {
            if (getString("name") == column) return true
        }
        return false
    }
}
