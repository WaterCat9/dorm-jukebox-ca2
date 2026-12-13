package jukebox.cli.http

import jukebox.cli.runCli
import jukebox.persistence.SongRequestStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HttpCliServiceIntegrationTest {
    @Test
    fun `CLI list and next use the real queue routes`() {
        RealSongRequestServer().use { server ->
            val first = server.repository.create("Lin", "L1")
            val second = server.repository.create("Zhou", "Z1")
            val service = HttpCliService(server.origin.toString())
            assertEquals(listOf(first.songTitle, second.songTitle), service.listSongs().map { it.songTitle })
            assertEquals(first.songTitle, service.nextSong()?.songTitle)
            assertEquals(listOf(second.songTitle), service.listSongs().map { it.songTitle })
            assertEquals(second.songTitle, service.nextSong()?.songTitle)
            val output = mutableListOf<String>()
            val errors = mutableListOf<String>()
            assertEquals(0, runCli(listOf("next"), service, output::add, errors::add))
            assertEquals(listOf("Queue is empty."), output)
            output.clear()
            assertEquals(1, runCli(listOf("next"), service, output::add, errors::add))
            assertTrue(output.isEmpty())
            assertEquals(listOf("QUEUE_EMPTY: The queue is empty."), errors)
        }
    }

    @Test
    fun `CLI creates and cancels through real HTTP and SQLite`() {
        RealSongRequestServer().use { server ->
            val service = HttpCliService(server.origin.toString())
            val output = mutableListOf<String>()
            val errors = mutableListOf<String>()
            val title = "晴天 \"Live\" \\ acoustic"
            assertEquals(0, runCli(listOf("add", "小林", title), service, output::add, errors::add))
            val record = server.repository.history().single()
            assertEquals("小林", record.nickname)
            assertEquals(title, record.songTitle)
            assertEquals(SongRequestStatus.PENDING, record.status)
            assertEquals(listOf("Added \"$title\" for 小林.", "Request ID: ${record.id}"), output)
            assertEquals(0, runCli(listOf("remove", record.id), service, output::add, errors::add))
            assertEquals(SongRequestStatus.REMOVED, server.repository.find(record.id)?.status)
            assertEquals("Removed request \"${record.id}\".", output.last())
            assertTrue(errors.isEmpty())
        }
    }

    @Test
    fun `real validation missing request and conflict produce failure without success output`() {
        RealSongRequestServer().use { server ->
            val service = HttpCliService(server.origin.toString())
            val record = server.repository.create("Lin", "Sunny Day")
            server.repository.cancel(record.id)
            val cases = listOf(
                listOf("add", "Lin", "x".repeat(101)) to "VALIDATION_ERROR",
                listOf("remove", "missing") to "REQUEST_NOT_FOUND",
                listOf("remove", record.id) to "INVALID_STATE_TRANSITION",
            )
            for ((args, code) in cases) {
                val output = mutableListOf<String>()
                val errors = mutableListOf<String>()
                assertEquals(1, runCli(args, service, output::add, errors::add))
                assertTrue(output.isEmpty())
                assertTrue(errors.single().startsWith("$code:"))
            }
            assertEquals(1, server.repository.history().size)
            assertEquals(SongRequestStatus.REMOVED, server.repository.find(record.id)?.status)
        }
    }

}
