package jukebox.cli

class CliServiceException(val code: String, message: String) : Exception(message)
