package jukebox.cli

fun runRemove(
    args: List<String>,
    removeSong: (String) -> Unit,
    output: (String) -> Unit = ::println,
    errorOutput: (String) -> Unit = { System.err.println(it) }
): Int {
    val id = args.getOrNull(1).orEmpty().trim()

    if (args.firstOrNull() != "remove" || args.size != 2 || id.isBlank()) {
        errorOutput("Usage: remove <id>")
        return 2
    }

    removeSong(id)
    output("Removed request \"$id\".")
    return 0
}
