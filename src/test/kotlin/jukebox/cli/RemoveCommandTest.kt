package jukebox.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

class RemoveCommandTest {
    @Test
    fun `remove sends the request id and prints a confirmation`() {
        val removedIds = mutableListOf<String>()
        val output = mutableListOf<String>()

        val exitCode = runRemove(
            args = listOf("remove", "req-001"),
            removeSong = { removedIds.add(it) },
            output = { output.add(it) },
            errorOutput = { fail("Unexpected error: $it") }
        )

        assertEquals(listOf("req-001"), removedIds)
        assertEquals(listOf("Removed request \"req-001\"."), output)
        assertEquals(0, exitCode)
    }

    @Test
    fun `remove with invalid arguments prints usage and skips the service`() {
        val invalidArguments = listOf(
            listOf("remove"),
            listOf("remove", "   "),
            listOf("remove", "req-001", "extra")
        )

        for (args in invalidArguments) {
            val errors = mutableListOf<String>()

            val exitCode = runRemove(
                args = args,
                removeSong = { fail("Invalid input should skip the service") },
                output = { fail("Unexpected output: $it") },
                errorOutput = { errors.add(it) }
            )

            assertEquals(listOf("Usage: remove <id>"), errors)
            assertEquals(2, exitCode)
        }
    }
}
