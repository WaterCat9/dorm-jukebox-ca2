package jukebox.cli

data class QueueItem(
    val nickname: String,
    val songTitle: String
)

fun runList(
    args: List<String>,
    listSongs: () -> List<QueueItem>,
    output: (String) -> Unit = ::println,
    errorOutput: (String) -> Unit = { System.err.println(it) }
): Int {
    if (args != listOf("list")) {
        errorOutput("Usage: list")
        return 2
    }

    val songs = listSongs()
    if (songs.isEmpty()) {
        output("Queue is empty.")
    } else {
        songs.forEachIndexed { index, song ->
            output("${index + 1}. ${song.nickname} - ${song.songTitle}")
        }
    }

    return 0
}