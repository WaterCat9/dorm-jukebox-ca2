package jukebox.persistence

import java.nio.file.Path
import java.time.Clock
import java.util.UUID
import jukebox.queue.QueueStore
import jukebox.persistence.SongRequestQueries.findById
import jukebox.persistence.SongRequestQueries.insert
import jukebox.persistence.SongRequestQueries.readMany
import jukebox.persistence.SongRequestQueries.readMetadata
import jukebox.persistence.SongRequestQueries.readOne
import jukebox.persistence.SongRequestQueries.updateMetadata
import jukebox.persistence.SongRequestQueries.updateStatus

private const val MAX_NICKNAME_LENGTH = 30
private const val MAX_SONG_TITLE_LENGTH = 100

enum class SongRequestStatus {
    PENDING,
    PLAYING,
    PLAYED,
    REMOVED,
}

data class SongRequestRecord(
    val id: String,
    val nickname: String,
    val songTitle: String,
    val status: SongRequestStatus,
    val requestOrder: Int,
    val playedOrder: Int?,
    val createdAt: String,
)

data class PlaybackTransition(
    val completedRequest: SongRequestRecord?,
    val currentRequest: SongRequestRecord,
)

data class RotationSnapshot(
    val playerOrder: List<String>,
    val nextPosition: Int,
)

class SongRequestNotFoundException(requestId: String) :
    NoSuchElementException("Song request not found: $requestId")

class InvalidSongRequestStateException(message: String) : IllegalStateException(message)

interface SongRequestStore {
    fun create(nickname: String, songTitle: String): SongRequestRecord
    fun cancel(requestId: String): SongRequestRecord
}

class SqliteSongRequestRepository(
    databasePath: Path,
    private val clock: Clock = Clock.systemUTC(),
) : SongRequestStore {
    private val database = SqliteDatabase(databasePath)

    init {
        database.connection(SongRequestSchema::initialize)
    }

    val queueStore: QueueStore = SqliteQueueStore(database, this)

    @Synchronized
    override fun create(nickname: String, songTitle: String): SongRequestRecord {
        val cleanNickname = nickname.trim()
        val cleanSongTitle = songTitle.trim()

        require(cleanNickname.isNotEmpty() && cleanNickname.length <= MAX_NICKNAME_LENGTH) {
            "Nickname must contain between 1 and 30 characters"
        }
        require(cleanSongTitle.isNotEmpty() && cleanSongTitle.length <= MAX_SONG_TITLE_LENGTH) {
            "Song title must contain between 1 and 100 characters"
        }

        return database.transaction { connection ->
            val requestOrder = readMetadata(connection, "next_request_order")
            updateMetadata(connection, "next_request_order", requestOrder + 1)

            val record = SongRequestRecord(
                id = UUID.randomUUID().toString(),
                nickname = cleanNickname,
                songTitle = cleanSongTitle,
                status = SongRequestStatus.PENDING,
                requestOrder = requestOrder,
                playedOrder = null,
                createdAt = clock.instant().toString(),
            )

            insert(connection, record)

            record
        }
    }

    @Synchronized
    fun find(requestId: String): SongRequestRecord? = database.connection { connection ->
        findById(connection, requestId)
    }

    @Synchronized
    fun pending(): List<SongRequestRecord> = database.connection { connection ->
        readMany(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PENDING' ORDER BY request_order",
        )
    }

    @Synchronized
    fun current(): SongRequestRecord? = database.connection { connection ->
        readOne(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1",
        )
    }

    @Synchronized
    fun history(): List<SongRequestRecord> = database.connection { connection ->
        readMany(connection, "SELECT * FROM song_requests ORDER BY request_order")
    }

    @Synchronized
    fun rotationSnapshot(): RotationSnapshot = database.connection { connection ->
        val playerOrder = connection.createStatement().use { statement ->
            statement.executeQuery(
                "SELECT nickname FROM rotation_state ORDER BY position",
            ).use { resultSet ->
                buildList {
                    while (resultSet.next()) {
                        add(resultSet.getString("nickname"))
                    }
                }
            }
        }
        RotationSnapshot(
            playerOrder = playerOrder,
            nextPosition = readMetadata(connection, "next_rotation_position"),
        )
    }

    @Synchronized
    fun saveRotationSnapshot(snapshot: RotationSnapshot) {
        require(snapshot.playerOrder.all { it.isNotBlank() }) {
            "Rotation player names must not be blank"
        }
        require(snapshot.playerOrder.distinct().size == snapshot.playerOrder.size) {
            "Rotation player order must not contain duplicates"
        }
        require(snapshot.nextPosition in 0..snapshot.playerOrder.size) {
            "Rotation position must be between 0 and the order size"
        }

        database.transaction { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate("DELETE FROM rotation_state")
            }
            connection.prepareStatement(
                "INSERT INTO rotation_state(position, nickname) VALUES (?, ?)",
            ).use { statement ->
                snapshot.playerOrder.forEachIndexed { index, nickname ->
                    statement.setInt(1, index)
                    statement.setString(2, nickname)
                    statement.addBatch()
                }
                statement.executeBatch()
            }
            updateMetadata(connection, "next_rotation_position", snapshot.nextPosition)
        }
    }

    @Synchronized
    override fun cancel(requestId: String): SongRequestRecord = database.transaction { connection ->
        val request = findById(connection, requestId)
            ?: throw SongRequestNotFoundException(requestId)

        if (request.status != SongRequestStatus.PENDING) {
            throw InvalidSongRequestStateException(
                "Only PENDING requests can be cancelled; ${request.id} is ${request.status}",
            )
        }

        updateStatus(connection, requestId, SongRequestStatus.REMOVED)
        findById(connection, requestId)
            ?: throw SongRequestNotFoundException(requestId)
    }

    /**
     * Atomically completes the current song, if any, and starts the supplied pending request.
     * The caller owns the fair-rotation selection and supplies the next request ID.
     */
    @Synchronized
    fun startNext(nextRequestId: String): PlaybackTransition = database.transaction { connection ->
        val current = readOne(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1",
        )
        val next = findById(connection, nextRequestId)
            ?: throw SongRequestNotFoundException(nextRequestId)

        if (next.status != SongRequestStatus.PENDING) {
            throw InvalidSongRequestStateException(
                "Only PENDING requests can start playing; ${next.id} is ${next.status}",
            )
        }

        if (current != null) {
            updateStatus(connection, current.id, SongRequestStatus.PLAYED)
        }

        val nextPlayedOrder = readMetadata(connection, "next_played_order")
        connection.prepareStatement(
            """
            UPDATE song_requests
            SET status = 'PLAYING', played_order = ?
            WHERE id = ?
            """.trimIndent(),
        ).use { statement ->
            statement.setInt(1, nextPlayedOrder)
            statement.setString(2, next.id)
            statement.executeUpdate()
        }
        updateMetadata(connection, "next_played_order", nextPlayedOrder + 1)

        PlaybackTransition(
            completedRequest = current?.let { findById(connection, it.id) },
            currentRequest = findById(connection, next.id)
                ?: throw SongRequestNotFoundException(next.id),
        )
    }

    /** Marks the current request as played and leaves no current request. */
    @Synchronized
    fun completeCurrent(): SongRequestRecord? = database.transaction { connection ->
        val current = readOne(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1",
        ) ?: return@transaction null

        updateStatus(connection, current.id, SongRequestStatus.PLAYED)
        findById(connection, current.id)
            ?: throw SongRequestNotFoundException(current.id)
    }

}
