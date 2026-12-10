package jukebox.persistence

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.time.Clock
import java.util.UUID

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

class SqliteSongRequestRepository(
    databasePath: Path,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val jdbcUrl: String = databasePath
        .toAbsolutePath()
        .also { Files.createDirectories(it.parent) }
        .toString()
        .replace('\\', '/')
        .let { "jdbc:sqlite:$it" }

    init {
        Class.forName("org.sqlite.JDBC")
        initializeSchema()
    }

    @Synchronized
    fun create(nickname: String, songTitle: String): SongRequestRecord {
        val cleanNickname = nickname.trim()
        val cleanSongTitle = songTitle.trim()

        require(cleanNickname.isNotEmpty() && cleanNickname.length <= 30) {
            "Nickname must contain between 1 and 30 characters"
        }
        require(cleanSongTitle.isNotEmpty() && cleanSongTitle.length <= 100) {
            "Song title must contain between 1 and 100 characters"
        }

        return transaction { connection ->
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

            connection.prepareStatement(
                """
                INSERT INTO song_requests (
                    id, nickname, song_title, status, request_order, played_order, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
            ).use { statement ->
                statement.setString(1, record.id)
                statement.setString(2, record.nickname)
                statement.setString(3, record.songTitle)
                statement.setString(4, record.status.name)
                statement.setInt(5, record.requestOrder)
                statement.setNull(6, java.sql.Types.INTEGER)
                statement.setString(7, record.createdAt)
                statement.executeUpdate()
            }

            record
        }
    }

    @Synchronized
    fun find(requestId: String): SongRequestRecord? = connection { connection ->
        findById(connection, requestId)
    }

    @Synchronized
    fun pending(): List<SongRequestRecord> = connection { connection ->
        readMany(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PENDING' ORDER BY request_order",
        )
    }

    @Synchronized
    fun current(): SongRequestRecord? = connection { connection ->
        readOne(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1",
        )
    }

    @Synchronized
    fun history(): List<SongRequestRecord> = connection { connection ->
        readMany(connection, "SELECT * FROM song_requests ORDER BY request_order")
    }

    @Synchronized
    fun rotationSnapshot(): RotationSnapshot = connection { connection ->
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

        transaction { connection ->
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
    fun cancel(requestId: String): SongRequestRecord = transaction { connection ->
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
    fun startNext(nextRequestId: String): PlaybackTransition = transaction { connection ->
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
    fun completeCurrent(): SongRequestRecord? = transaction { connection ->
        val current = readOne(
            connection,
            "SELECT * FROM song_requests WHERE status = 'PLAYING' LIMIT 1",
        ) ?: return@transaction null

        updateStatus(connection, current.id, SongRequestStatus.PLAYED)
        findById(connection, current.id)
            ?: throw SongRequestNotFoundException(current.id)
    }

    private fun initializeSchema() {
        connection { connection ->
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
    }

    private fun findById(connection: Connection, requestId: String): SongRequestRecord? {
        return connection.prepareStatement(
            "SELECT * FROM song_requests WHERE id = ?",
        ).use { statement ->
            statement.setString(1, requestId)
            statement.executeQuery().use { resultSet ->
                if (resultSet.next()) resultSet.toRecord() else null
            }
        }
    }

    private fun readOne(connection: Connection, sql: String): SongRequestRecord? {
        return connection.createStatement().use { statement ->
            statement.executeQuery(sql).use { resultSet ->
                if (resultSet.next()) resultSet.toRecord() else null
            }
        }
    }

    private fun readMany(connection: Connection, sql: String): List<SongRequestRecord> {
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

    private fun updateStatus(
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

    private fun readMetadata(connection: Connection, key: String): Int {
        return connection.createStatement().use { statement ->
            statement.executeQuery(
                "SELECT $key FROM playback_metadata WHERE id = 1",
            ).use { resultSet ->
                check(resultSet.next()) { "Missing playback metadata row" }
                resultSet.getInt(key)
            }
        }
    }

    private fun updateMetadata(connection: Connection, key: String, value: Int) {
        connection.prepareStatement(
            "UPDATE playback_metadata SET $key = ? WHERE id = 1",
        ).use { statement ->
            statement.setInt(1, value)
            statement.executeUpdate()
        }
    }

    private fun columnExists(
        connection: Connection,
        table: String,
        column: String,
    ): Boolean {
        connection.createStatement().use { statement ->
            statement.executeQuery("PRAGMA table_info($table)").use { resultSet ->
                while (resultSet.next()) {
                    if (resultSet.getString("name") == column) return true
                }
            }
        }
        return false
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

    private fun <T> connection(block: (Connection) -> T): T {
        return DriverManager.getConnection(jdbcUrl).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout = 5000")
            }
            block(connection)
        }
    }

    private fun <T> transaction(block: (Connection) -> T): T {
        return DriverManager.getConnection(jdbcUrl).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout = 5000")
            }
            connection.autoCommit = false
            try {
                val result = block(connection)
                connection.commit()
                result
            } catch (error: Throwable) {
                connection.rollback()
                throw error
            }
        }
    }
}
