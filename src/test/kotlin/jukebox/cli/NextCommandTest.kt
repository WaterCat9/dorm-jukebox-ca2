package jukebox.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class NextCommandTest {
    @Test
    fun `next prints the song returned by the service`() {
        val output = mutableListOf<String>()
        var calls = 0

        val exitCode = runNext(
            args = listOf("next"),
            nextSong = {
                calls++
                QueueItem("Lin", "Sunny Day")
            },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(listOf("Next: Lin - Sunny Day"), output)
        assertEquals(1, calls)
        assertEquals(0, exitCode)
    }

    @Test
    fun `next with an empty queue prints an empty message`() {
        val output = mutableListOf<String>()
        var calls = 0

        val exitCode = runNext(
            args = listOf("next"),
            nextSong = {
                calls++
                null
            },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(listOf("Queue is empty."), output)
        assertEquals(1, calls)
        assertEquals(0, exitCode)
    }

    @Test
    fun `invalid arguments print usage without calling the service`() {
        val invalidArguments = listOf(
            emptyList(),
            listOf("list"),
            listOf("next", "extra"),
            listOf("next", "")
        )

        for (args in invalidArguments) {
            val errors = mutableListOf<String>()

            val exitCode = runNext(
                args = args,
                nextSong = { fail("Service must not be called") },
                output = { fail("Unexpected output: $it") },
                errorOutput = { errors.add(it) }
            )

            assertEquals(listOf("Usage: next"), errors)
            assertEquals(2, exitCode)
        }
    }
}
