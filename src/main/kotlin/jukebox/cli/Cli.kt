package jukebox.cli

import java.io.IOException

private val usage = """
    Usage: dorm-jukebox <command>

    Commands:
      add <nickname> <song title>  Request a song
      list                         Show upcoming songs
      remove <id>                  Cancel a pending request
      next                         Advance playback
      help, --help, -h             Show this help
""".trimIndent()

fun runCli(
    args: List<String>,
    service: CliService,
    output: (String) -> Unit = ::println,
    errorOutput: (String) -> Unit = { System.err.println(it) },
): Int {
    return try {
        when (val command = args.firstOrNull()) {
            "add" -> runAdd(args, service::addSong, output, errorOutput)
            "list" -> runList(args, service::listSongs, output, errorOutput)
            "remove" -> runRemove(args, service::removeSong, output, errorOutput)
            "next" -> runNext(args, service::nextSong, output, errorOutput)
            "help", "--help", "-h" -> {
                if (args.size == 1) {
                    output(usage)
                    0
                } else {
                    usageError(errorOutput)
                }
            }
            null -> usageError(errorOutput)
            else -> {
                errorOutput("Unknown command: $command")
                usageError(errorOutput)
            }
        }
    } catch (error: CliServiceException) {
        errorOutput("${error.code}: ${error.message}")
        1
    } catch (_: IOException) {
        errorOutput("SERVICE_UNAVAILABLE: Unable to reach the jukebox service.")
        1
    }
}

private fun usageError(errorOutput: (String) -> Unit): Int {
    errorOutput(usage)
    return 2
}
