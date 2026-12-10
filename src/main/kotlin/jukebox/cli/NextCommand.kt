package jukebox.cli

fun runNext(
    args: List<String>,
    nextSong: () -> QueueItem?,
    output: (String) -> Unit = ::println,
    errorOutput: (String) -> Unit = { System.err.println(it) }
): Int {
    if (args != listOf("next")) {
        errorOutput("Usage: next")
        return 2
    }

    val song = nextSong()
    if (song == null) {
        output("Queue is empty.")
    } else {
        output("Next: ${song.nickname} - ${song.songTitle}")
    }

    return 0
}
