package jukebox.cli

import java.io.IOException

/** Used by the executable until the HTTP service adapter is wired in. */
internal object UnavailableCliService : CliService {
    override fun addSong(nickname: String, songTitle: String): Unit = unavailable()
    override fun listSongs(): List<QueueItem> = unavailable()
    override fun removeSong(requestId: String): Unit = unavailable()
    override fun nextSong(): QueueItem? = unavailable()

    private fun unavailable(): Nothing = throw IOException("HTTP service adapter is not configured")
}
