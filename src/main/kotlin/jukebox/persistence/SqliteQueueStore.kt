package jukebox.persistence

import jukebox.queue.QueueAdvance
import jukebox.queue.QueueSnapshot
import jukebox.queue.QueueStore
import jukebox.queue.RotationSelection

internal class SqliteQueueStore(
    private val database: SqliteDatabase,
    private val lock: Any,
) : QueueStore {
    override fun readQueue(): QueueSnapshot = synchronized(lock) {
        database.transaction(QueueQueries::read)
    }

    override fun advanceQueue(select: (QueueSnapshot) -> RotationSelection?): QueueAdvance = synchronized(lock) {
        database.transaction { connection -> QueueQueries.advance(connection, select) }
    }
}
