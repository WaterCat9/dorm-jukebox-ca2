package jukebox.cli

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit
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
    fun unwiredServiceExitsWithFailureInsteadOfPretendingSuccess() {
        val result = launch(listOf("list"))
        assertEquals(1, result.exitCode)
        assertEquals("", result.output)
        assertEquals("SERVICE_UNAVAILABLE: Unable to reach the jukebox service.", result.errors.trim())
    }

    private fun launch(args: List<String>): ProcessResult {
        val directory = Files.createTempDirectory("jukebox-cli-process-test")
        try {
            return launchInDirectory(args, directory)
        } finally {
            directory.toFile().deleteRecursively()
        }
    }

    private fun launchInDirectory(args: List<String>, directory: Path): ProcessResult {
        val mainClass = Class.forName("jukebox.cli.MainKt")
        val classpath = listOf(mainClass, Unit::class.java).map { type ->
            File(type.protectionDomain.codeSource.location.toURI()).absolutePath
        }.distinct().joinToString(File.pathSeparator)
        val executable = if (System.getProperty("os.name").startsWith("Windows")) "java.exe" else "java"
        val javaPath = Path.of(System.getProperty("java.home"), "bin", executable).toString()
        val stdout = directory.resolve("stdout.txt").toFile()
        val stderr = directory.resolve("stderr.txt").toFile()
        val process = ProcessBuilder(listOf(javaPath, "-cp", classpath, mainClass.name) + args)
            .redirectOutput(stdout)
            .redirectError(stderr)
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
