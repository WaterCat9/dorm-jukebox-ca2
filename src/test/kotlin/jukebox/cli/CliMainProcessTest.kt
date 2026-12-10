package jukebox.cli

import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import jukebox.cli.http.LocalHttpServer
import jukebox.cli.http.RealSongRequestServer
import jukebox.cli.http.respond
import jukebox.http.SongRequestResponse
import jukebox.persistence.SongRequestStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CliMainProcessTest {
    @Test
    fun helpProcessExitsSuccessfullyOnStdout() {
        val result = launch(listOf("--help"))
        assertEquals(0, result.exitCode)
        assertTrue(result.output.startsWith("Usage: dorm-jukebox"))
        assertEquals("", result.errors)
    }

    @Test
    fun missingAndInvalidArgumentsExitWithUsageError() {
        for (args in listOf(emptyList(), listOf("unknown"), listOf("add", "Lin"))) {
            val result = launch(args)
            assertEquals(2, result.exitCode)
            assertEquals("", result.output)
            assertTrue(result.errors.contains("Usage:"))
        }
    }

    @Test
    fun unreachableServiceExitsWithFailureInsteadOfPretendingSuccess() {
        val port = ServerSocket(0).use { it.localPort }
        val result = launch(listOf("list"), "http://127.0.0.1:$port")
        assertEquals(1, result.exitCode)
        assertEquals("", result.output)
        assertEquals("SERVICE_UNAVAILABLE: Unable to reach the jukebox service.", result.errors.trim())
    }

    @Test
    fun processUsesConfiguredServiceAndPersistsChanges() {
        RealSongRequestServer().use { server ->
            val origin = server.origin.toString()
            val added = launch(listOf("add", "Lin", "Sunny Day"), origin)
            assertEquals(0, added.exitCode)
            assertEquals("", added.errors)
            val request = server.repository.history().single()
            assertEquals(
                listOf("Added \"Sunny Day\" for Lin.", "Request ID: ${request.id}"),
                added.output.trim().lines(),
            )
            val removed = launch(listOf("remove", request.id), origin)
            assertEquals(0, removed.exitCode)
            assertEquals("", removed.errors)
            assertEquals(SongRequestStatus.REMOVED, server.repository.find(request.id)?.status)
            val repeated = launch(listOf("remove", request.id), origin)
            assertEquals(1, repeated.exitCode)
            assertEquals("", repeated.output)
            assertTrue(repeated.errors.startsWith("INVALID_STATE_TRANSITION:"))
        }
    }

    @Test
    fun badConfigurationDoesNotPreventHelpOrUsageErrors() {
        assertEquals(0, launch(listOf("--help"), "not a URL").exitCode)
        assertEquals(2, launch(listOf("unknown"), "not a URL").exitCode)
        val result = launch(listOf("list"), "not a URL")
        assertEquals(1, result.exitCode)
        assertEquals("", result.output)
        assertEquals(
            "CONFIGURATION_ERROR: JUKEBOX_URL must be an HTTP or HTTPS origin URL.",
            result.errors.trim(),
        )
    }

    @Test
    fun nextProcessDistinguishesFinalCompletionFromQueueEmptyConflict() {
        val completed = Json.encodeToString(
            SongRequestResponse("req-1", "Lin", "Last Song", "PLAYED", 1, 1, "2026-12-10T00:00:00Z"),
        )
        val cases = listOf(
            Triple(200, """{"completedRequest":$completed,"currentRequest":null,"upcoming":[]}""", 0),
            Triple(409, """{"code":"QUEUE_EMPTY","message":"No songs"}""", 1),
        )
        for ((status, body, expectedExit) in cases) {
            val calls = AtomicInteger()
            LocalHttpServer {
                calls.incrementAndGet()
                it.respond(status, body)
            }.use { server ->
                val result = launch(listOf("next"), server.origin.toString())
                assertEquals(expectedExit, result.exitCode)
                assertEquals(1, calls.get())
                if (expectedExit == 0) {
                    assertEquals("Queue is empty.", result.output.trim())
                    assertEquals("", result.errors)
                } else {
                    assertEquals("", result.output)
                    assertEquals("QUEUE_EMPTY: The queue is empty.", result.errors.trim())
                }
            }
        }
    }

    private fun launch(args: List<String>, origin: String = "http://127.0.0.1:1"): ProcessResult {
        val directory = Files.createTempDirectory("jukebox-cli-process-test")
        try {
            return launchInDirectory(args, directory, origin)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun launchInDirectory(args: List<String>, directory: Path, origin: String): ProcessResult {
        val mainClass = Class.forName("jukebox.cli.MainKt")
        val classpath = checkNotNull(System.getProperty("jukebox.test.runtimeClasspath"))
        val executable = if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java"
        val javaPath = Path.of(System.getProperty("java.home"), "bin", executable).toString()
        val stdout = directory.resolve("stdout.txt").toFile()
        val stderr = directory.resolve("stderr.txt").toFile()
        val process = ProcessBuilder(listOf(javaPath, "-cp", classpath, mainClass.name) + args)
            .directory(directory.toFile())
            .redirectOutput(stdout)
            .redirectError(stderr)
            .apply { environment()["JUKEBOX_URL"] = origin }
            .start()
        try {
            assertTrue(process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS), "CLI process timed out")
            return ProcessResult(process.exitValue(), stdout.readText(), stderr.readText())
        } finally {
            if (process.isAlive) {
                process.destroyForcibly()
                check(process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS))
            }
        }
    }

    private companion object {
        const val PROCESS_TIMEOUT_SECONDS = 10L
    }
}

private data class ProcessResult(val exitCode: Int, val output: String, val errors: String)
