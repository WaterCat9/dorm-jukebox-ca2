package jukebox.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class AddCommandTest {
    @Test
    fun `add sends the full song title and prints a confirmation`() {
        val requests = mutableListOf<Pair<String, String>>()
        val output = mutableListOf<String>()

        val exitCode = runAdd(
            args = listOf("add", "Lin", "Sunny", "Day"),
            addSong = { nickname, title -> requests.add(nickname to title); "req-1" },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(listOf("Lin" to "Sunny Day"), requests)
        assertEquals(listOf("Added \"Sunny Day\" for Lin.", "Request ID: req-1"), output)
        assertEquals(0, exitCode)
    }

    @Test
    fun `add without a song title prints usage and skips the service`() {
        val errors = mutableListOf<String>()

        val exitCode = runAdd(
            args = listOf("add", "Lin"),
            addSong = { _, _ -> fail("Missing title should skip the service call") },
            output = { fail("Unexpected output: $it") },
            errorOutput = { errors.add(it) }
        )

        assertEquals(listOf("Usage: add <nickname> <song title>"), errors)
        assertEquals(2, exitCode)
    }
}
