package jukebox.persistence

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

internal class SqliteDatabase(databasePath: Path) {
    private val jdbcUrl: String = databasePath
        .toAbsolutePath()
        .also { Files.createDirectories(it.parent) }
        .toString()
        .replace('\\', '/')
        .let { "jdbc:sqlite:$it" }

    init {
        Class.forName("org.sqlite.JDBC")
    }

    fun <T> connection(block: (Connection) -> T): T {
        return DriverManager.getConnection(jdbcUrl).use { connection ->
            connection.createStatement().use { statement ->
                statement.execute("PRAGMA busy_timeout = 5000")
            }
            block(connection)
        }
    }

    fun <T> transaction(block: (Connection) -> T): T = connection { connection ->
        connection.autoCommit = false
        var committed = false
        try {
            val result = block(connection)
            connection.commit()
            committed = true
            result
        } finally {
            if (!committed) connection.rollback()
        }
    }
}
