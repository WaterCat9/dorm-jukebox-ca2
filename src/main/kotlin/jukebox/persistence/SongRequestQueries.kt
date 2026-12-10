package jukebox.persistence

import java.sql.Connection
import java.sql.ResultSet

internal object SongRequestQueries {
    private const val REQUEST_ID_PARAMETER = 1
    private const val NICKNAME_PARAMETER = 2
    private const val SONG_TITLE_PARAMETER = 3
    private const val STATUS_PARAMETER = 4
    private const val REQUEST_ORDER_PARAMETER = 5
    private const val PLAYED_ORDER_PARAMETER = 6
    private const val CREATED_AT_PARAMETER = 7

    fun insert(connection: Connection, record: SongRequestRecord) {
        connection.prepareStatement(
            """
            INSERT INTO song_requests (
                id, nickname, song_title, status, request_order, played_order, created_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
        ).use { statement ->
            statement.setString(REQUEST_ID_PARAMETER, record.id)
            statement.setString(NICKNAME_PARAMETER, record.nickname)
            statement.setString(SONG_TITLE_PARAMETER, record.songTitle)
            statement.setString(STATUS_PARAMETER, record.status.name)
            statement.setInt(REQUEST_ORDER_PARAMETER, record.requestOrder)
            statement.setNull(PLAYED_ORDER_PARAMETER, java.sql.Types.INTEGER)
            statement.setString(CREATED_AT_PARAMETER, record.createdAt)
            statement.executeUpdate()
        }
    }

    fun findById(connection: Connection, requestId: String): SongRequestRecord? {
        return connection.prepareStatement(
            "SELECT * FROM song_requests WHERE id = ?",
        ).use { statement ->
            statement.setString(1, requestId)
            statement.executeQuery().use { resultSet ->
                if (resultSet.next()) resultSet.toRecord() else null
            }
        }
    }

    fun readOne(connection: Connection, sql: String): SongRequestRecord? {
        return connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { resultSet ->
                if (resultSet.next()) resultSet.toRecord() else null
            }
        }
    }

    fun readMany(connection: Connection, sql: String): List<SongRequestRecord> {
        return connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { resultSet ->
                buildList {
                    while (resultSet.next()) {
                        add(resultSet.toRecord())
                    }
                }
            }
        }
    }

    fun updateStatus(
        connection: Connection,
        requestId: String,
        status: SongRequestStatus,
    ) {
        connection.prepareStatement(
            "UPDATE song_requests SET status = ? WHERE id = ?",
        ).use { statement ->
            statement.setString(1, status.name)
            statement.setString(2, requestId)
            statement.executeUpdate()
        }
    }

    fun readMetadata(connection: Connection, key: String): Int {
        return connection.createStatement().use { statement ->
            statement.executeQuery(
                "SELECT $key FROM playback_metadata WHERE id = 1",
            ).use { resultSet ->
                check(resultSet.next()) { "Missing playback metadata row" }
                resultSet.getInt(key)
            }
        }
    }

    fun updateMetadata(connection: Connection, key: String, value: Int) {
        connection.prepareStatement(
            "UPDATE playback_metadata SET $key = ? WHERE id = 1",
        ).use { statement ->
            statement.setInt(1, value)
            statement.executeUpdate()
        }
    }

    private fun ResultSet.toRecord(): SongRequestRecord {
        val playedOrder = getInt("played_order").let { value ->
            if (wasNull()) null else value
        }
        return SongRequestRecord(
            id = getString("id"),
            nickname = getString("nickname"),
            songTitle = getString("song_title"),
            status = SongRequestStatus.valueOf(getString("status")),
            requestOrder = getInt("request_order"),
            playedOrder = playedOrder,
            createdAt = getString("created_at"),
        )
    }
}
