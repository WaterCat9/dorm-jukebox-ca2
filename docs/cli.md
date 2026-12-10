# CLI entry point

The application exposes a single command dispatcher for the existing add, list, remove, and next handlers. The dispatcher accepts a CliService adapter so command routing can be verified independently of HTTP transport.

## Current integration status

The executable currently uses UnavailableCliService. Service commands return SERVICE_UNAVAILABLE and exit 1 until a real HTTP adapter is wired in. Issue #10 remains open: the transport layer now supports configurable timeouts, but the executable does not yet use it and CLI-to-real-service integration coverage is still missing. No shared API models or REST contract fields are changed.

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

## HTTP transport

JukeboxHttpTransport provides GET, POST, and DELETE over the JDK 17 HTTP client. It adds Accept: application/json, sends supplied JSON bodies as UTF-8 with Content-Type: application/json, and preserves response status, headers, and body for the future service adapter. It does not serialize or duplicate shared API models.

The constructor accepts an absolute HTTP/HTTPS service origin (for example, http://localhost:8080), a connection timeout (default 2 seconds), and a request timeout (default 5 seconds). The request deadline includes consuming the complete response body. Timeout values must be positive; request timeouts must fit into a Java Duration nanosecond value. Credentials, paths, query strings, and fragments are not accepted in the service origin. Request paths start with / and resolve only against that origin.

~~~kotlin
val transport = JukeboxHttpTransport(
    baseUri = URI.create("http://localhost:8080"),
    connectTimeout = Duration.ofSeconds(2),
    requestTimeout = Duration.ofSeconds(5),
)
val response = transport.get("/api/queue")
~~~

Redirects are returned to the adapter rather than followed. The transport adds no application-level retry loop; in particular, an ambiguous next response must be resolved by querying the queue before another attempt. Timeouts and connection failures propagate as IOException subtypes so the existing dispatcher can return SERVICE_UNAVAILABLE once the adapter is connected. An interrupted caller cancels the exchange and retains its interrupt flag. HTTP error responses remain available for later code/status-based domain-error mapping.

The new tests use a local test HTTP server to verify wire behavior, timeouts, interrupted requests, and failed modifications without duplicate submissions. They do not run the team's real REST service. Wiring the adapter, reusing the shared models, configuring the executable, and real-service integration tests remain follow-up work.

## Verification

Run ./gradlew clean build. Unit tests cover routing, argument validation, help aliases, output streams, and I/O error mapping. Separate JVM process tests verify the actual main entry point and exit codes 0, 1, and 2. These tests do not start an HTTP service.
