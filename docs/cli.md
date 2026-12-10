# CLI entry point

The application exposes a single command dispatcher for the existing add, list, remove, and next handlers. The dispatcher accepts a CliService adapter so command routing can be verified independently of HTTP transport.

## Current integration status

The executable currently uses UnavailableCliService. Service commands return SERVICE_UNAVAILABLE and exit 1 until a real HTTP adapter is wired in. This change does not complete Issue #10, implement network timeout configuration, or provide CLI-to-real-service integration coverage. No shared API models or REST contract fields are changed.

## Build and run

Use JDK 17 and the checked-in Gradle wrapper:

~~~powershell
.\gradlew.bat run --args="--help" --console=plain
.\gradlew.bat installDist --console=plain
.\build\install\dorm-jukebox\bin\dorm-jukebox.bat --help
$LASTEXITCODE
~~~

On Linux/macOS, build with ./gradlew installDist, then run ./build/install/dorm-jukebox/bin/dorm-jukebox --help.

Use the installed launcher when reading the CLI exit code from scripts. Gradle run can report its own task failure status instead of forwarding the CLI exit code unchanged.

## Commands

~~~text
dorm-jukebox add <nickname> <song title>
dorm-jukebox list
dorm-jukebox remove <id>
dorm-jukebox next
dorm-jukebox help
dorm-jukebox --help
dorm-jukebox -h
~~~

Quote a nickname containing spaces. The add handler joins all remaining arguments into the song title. Help is accepted only as a standalone command. Empty arguments, unknown commands, and invalid command arguments write usage information to stderr without calling the service.

## Output and exit codes

| Exit code | Meaning | Output stream |
| --- | --- | --- |
| 0 | Successful command or help | stdout |
| 1 | Service unavailable or an I/O failure reported by an adapter | stderr |
| 2 | Invalid usage | stderr |

The dispatcher makes one service call per valid service command and does not retry failures. I/O exceptions (including an adapter's socket timeout exception) produce a concise SERVICE_UNAVAILABLE message without stack traces or connection details. Empty queues retain the existing normal-success behavior of the list/next handlers. Domain-error mapping remains part of the HTTP integration work.

## Verification

Run ./gradlew clean build. Unit tests cover routing, argument validation, help aliases, output streams, and I/O error mapping. Separate JVM process tests verify the actual main entry point and exit codes 0, 1, and 2. These tests do not start an HTTP service.
