package jukebox.cli

import kotlin.system.exitProcess

fun main(args: Array<String>) {
    exitProcess(runCli(args.toList(), UnavailableCliService))
}
