package jukebox.persistence

import java.sql.Connection
import jukebox.persistence.SongRequestQueries.findById
import jukebox.persistence.SongRequestQueries.readMany
import jukebox.persistence.SongRequestQueries.readMetadata
import jukebox.persistence.SongRequestQueries.readOne
import jukebox.persistence.SongRequestQueries.updateMetadata
import jukebox.persistence.SongRequestQueries.updateStatus
import jukebox.queue.ActiveRound
import jukebox.queue.EmptyQueueException
import jukebox.queue.QueueAdvance
import jukebox.queue.QueueSnapshot
import jukebox.queue.RotationSelection

internal object QueueQueries {
    fun read(connection: Connection): QueueSnapshot {
        val current = readOne(connection, "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1")
        val pending = readMany(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PENDING' ORDER BY request_order",
        )
        val limit = readMetadata(connection, "rotation_request_order_limit")
        // Older databases have no cutoff. Their next round must be rebuilt from pending requests.
        val round = if (limit < 0) null else readRound(connection, limit)
        return QueueSnapshot(current, pending, round)
    }

    fun advance(connection: Connection, select: (QueueSnapshot) -> RotationSelection?): QueueAdvance {
        val before = read(connection)
        if (before.currentRequest == null && before.pending.isEmpty()) throw EmptyQueueException()
        val selection = select(before)
        check(selection != null || before.pending.isEmpty()) { "Selection must include a pending request" }
        if (selection != null) {
            check(before.pending.any { it.id == selection.request.id }) { "Selected request is not pending" }
        }
        before.currentRequest?.let { updateStatus(connection, it.id, SongRequestStatus.PLAYED) }
        if (selection != null) start(connection, selection.request.id)
        saveRound(connection, selection?.round)
        return QueueAdvance(
            before.currentRequest?.let { findById(connection, it.id) },
            read(connection),
        )
    }

    private fun start(connection: Connection, requestId: String) {
        val playedOrder = readMetadata(connection, "next_played_order")
        connection.prepareStatement(
            "UPDATE song_requests SET status = 'PLAYING', played_order = ? WHERE id = ?",
        ).use { statement ->
            statement.setInt(1, playedOrder)
            statement.setString(2, requestId)
            check(statement.executeUpdate() == 1) { "Selected request disappeared" }
        }
        updateMetadata(connection, "next_played_order", playedOrder + 1)
    }

    private fun readRound(connection: Connection, limit: Int): ActiveRound {
        val players = connection.createStatement().use { statement ->
            statement.executeQuery("SELECT nickname FROM rotation_state ORDER BY position").use { rows ->
                buildList { while (rows.next()) add(rows.getString("nickname")) }
            }
        }
        return ActiveRound(players, readMetadata(connection, "next_rotation_position"), limit)
    }

    private fun saveRound(connection: Connection, round: ActiveRound?) {
        connection.createStatement().use { it.executeUpdate("DELETE FROM rotation_state") }
        connection.prepareStatement("INSERT INTO rotation_state(position, nickname) VALUES (?, ?)").use { statement ->
            round?.playerOrder?.forEachIndexed { position, nickname ->
                statement.setInt(1, position)
                statement.setString(2, nickname)
                statement.addBatch()
            }
            statement.executeBatch()
        }
        updateMetadata(connection, "next_rotation_position", round?.nextPosition ?: 0)
        updateMetadata(connection, "rotation_request_order_limit", round?.requestOrderLimit ?: -1)
    }
}
