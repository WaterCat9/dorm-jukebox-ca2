package jukebox.cli

/** Adapter between command output and a service implementation. */
interface CliService {
    fun addSong(nickname: String, songTitle: String): String
    fun listSongs(): List<QueueItem>
    fun removeSong(requestId: String)
    fun nextSong(): QueueItem?
}
