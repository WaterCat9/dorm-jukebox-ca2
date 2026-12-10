package jukebox.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class ListCommandTest {
    @Test
    fun `list prints songs in service order`() {
        val output = mutableListOf<String>()
        val songs = listOf(
            QueueItem("Lin", "Sunny Day"),
            QueueItem("Zhou", "Moon Song")
        )

        val exitCode = runList(
            args = listOf("list"),
            listSongs = { songs },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(
            listOf("1. Lin - Sunny Day", "2. Zhou - Moon Song"),
            output
        )
        assertEquals(0, exitCode)
    }

    @Test
    fun `list with an empty queue prints an empty message`() {
        val output = mutableListOf<String>()

        val exitCode = runList(
            args = listOf("list"),
            listSongs = { emptyList() },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(listOf("Queue is empty."), output)
        assertEquals(0, exitCode)
    }
}
