package jukebox.cli

import java.io.IOException
import java.net.SocketTimeoutException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CliTest {
    @Test
    fun routesAddWithFullTitle() {
        val service = RecordingCliService()
        val result = invoke(listOf("add", " Lin ", "Sunny", "Day"), service)
        assertEquals(0, result.exitCode)
        assertEquals(listOf("add:Lin:Sunny Day"), service.calls)
        assertEquals(listOf("Added \"Sunny Day\" for Lin.", "Request ID: req-1"), result.output)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun routesListInServiceOrder() {
        val service = RecordingCliService()
        val result = invoke(listOf("list"), service)
        assertEquals(0, result.exitCode)
        assertEquals(listOf("list"), service.calls)
        assertEquals(listOf("1. Lin - Sunny Day", "2. Zhou - Moon Song"), result.output)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun routesRemoveWithTrimmedId() {
        val service = RecordingCliService()
        val result = invoke(listOf("remove", " req-1 "), service)
        assertEquals(0, result.exitCode)
        assertEquals(listOf("remove:req-1"), service.calls)
        assertEquals(listOf("Removed request \"req-1\"."), result.output)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun routesNextExactlyOnce() {
        val service = RecordingCliService()
        val result = invoke(listOf("next"), service)
        assertEquals(0, result.exitCode)
        assertEquals(listOf("next"), service.calls)
        assertEquals(listOf("Next: Lin - Sunny Day"), result.output)
        assertTrue(result.errors.isEmpty())
    }

    @Test
    fun helpAliasesDoNotCallService() {
        for (alias in listOf("help", "--help", "-h")) {
            val service = RecordingCliService()
            val result = invoke(listOf(alias), service)
            assertEquals(0, result.exitCode)
            assertTrue(result.output.single().startsWith("Usage: dorm-jukebox"))
            for (command in listOf("add", "list", "remove", "next")) {
                assertTrue(result.output.single().contains(command))
            }
            assertTrue(result.errors.isEmpty())
            assertTrue(service.calls.isEmpty())
        }
    }

    @Test
    fun invalidInvocationsWriteOnlyToStderrAndSkipService() {
        val invalid = listOf(
            emptyList(), listOf("unknown"), listOf("help", "extra"),
            listOf("--help", "extra"), listOf("-h", "extra"),
            listOf("add"), listOf("add", "Lin"), listOf("remove"),
            listOf("remove", " "), listOf("remove", "id", "extra"),
            listOf("list", "extra"), listOf("next", "extra"),
        )
        for (args in invalid) {
            val service = RecordingCliService()
            val result = invoke(args, service)
            assertEquals(2, result.exitCode, args.toString())
            assertTrue(result.output.isEmpty())
            assertTrue(result.errors.isNotEmpty())
            assertTrue(service.calls.isEmpty())
        }
    }

    @Test
    fun ioFailuresAndTimeoutsReturnOneWithoutRetryingOrLeakingDetails() {
        val failures = listOf(IOException("private connection details"), SocketTimeoutException("private timeout"))
        val commands = listOf(
            listOf("add", "Lin", "Sunny Day"), listOf("list"),
            listOf("remove", "req-1"), listOf("next"),
        )
        for (failure in failures) {
            for (args in commands) {
                val service = RecordingCliService(failure)
                val result = invoke(args, service)
                assertEquals(1, result.exitCode)
                assertEquals(1, service.calls.size)
                assertTrue(result.output.isEmpty())
                assertEquals(
                    listOf("SERVICE_UNAVAILABLE: Unable to reach the jukebox service."),
                    result.errors,
                )
            }
        }
    }

    private fun invoke(args: List<String>, service: CliService): CliResult {
        val output = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val exitCode = runCli(args, service, { output.add(it) }, { errors.add(it) })
        return CliResult(exitCode, output, errors)
    }
}

private data class CliResult(val exitCode: Int, val output: List<String>, val errors: List<String>)

private class RecordingCliService(private val failure: IOException? = null) : CliService {
    val calls = mutableListOf<String>()

    override fun addSong(nickname: String, songTitle: String): String {
        record("add:$nickname:$songTitle")
        return "req-1"
    }

    override fun listSongs(): List<QueueItem> {
        record("list")
        return listOf(QueueItem("Lin", "Sunny Day"), QueueItem("Zhou", "Moon Song"))
    }

    override fun removeSong(requestId: String) {
        record("remove:$requestId")
    }

    override fun nextSong(): QueueItem {
        record("next")
        return QueueItem("Lin", "Sunny Day")
    }

    private fun record(call: String) {
        calls.add(call)
        failure?.let { throw it }
    }
}
