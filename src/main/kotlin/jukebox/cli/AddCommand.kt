package jukebox.cli

fun runAdd(
    args: List<String>,
    addSong: (String, String) -> String,
    output: (String) -> Unit = ::println,
    errorOutput: (String) -> Unit = { System.err.println(it) }
): Int {
    val nickname = args.getOrNull(1).orEmpty().trim()
    val songTitle = args.drop(2).joinToString(" ").trim()

    if (args.firstOrNull() != "add" || nickname.isBlank() || songTitle.isBlank()) {
        errorOutput("Usage: add <nickname> <song title>")
        return 2
    }

    val requestId = addSong(nickname, songTitle)
    output("Added \"$songTitle\" for $nickname.")
    output("Request ID: $requestId")
    return 0
}
