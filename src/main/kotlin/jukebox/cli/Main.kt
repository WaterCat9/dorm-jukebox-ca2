package jukebox.cli

import kotlin.system.exitProcess
import jukebox.cli.http.HttpCliService

fun main(args: Array<String>) {
    val service = HttpCliService(System.getenv("JUKEBOX_URL") ?: "http://127.0.0.1:8080")
    exitProcess(runCli(args.toList(), service))
}
