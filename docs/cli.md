# CLI

The executable uses `HttpCliService` through the existing `CliService` interface. It reuses the API's `CreateSongRequest`, `SongRequestResponse`, and `ErrorResponse` models. Queue response envelopes follow `docs/api-contract.md` and reuse the song response model.

## Build and start the service

Use Java 17 and the checked-in Gradle wrapper from the repository root:

```powershell
.\gradlew.bat clean build shadowJar --console=plain
java -cp .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar jukebox.http.SongRequestApiKt
```

The service runs in this terminal. It listens on port 8080 and stores SQLite data in `data/jukebox.db` relative to its working directory. Set `PORT` and `JUKEBOX_DB` before starting the service to change these settings.

In another terminal, configure the client and run commands:

```powershell
$env:JUKEBOX_URL = 'http://127.0.0.1:8080'
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar --help
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar add Lin "Sunny Day"
# Copy the Request ID printed by add into the next command.
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar remove REQUEST_ID
$LASTEXITCODE
```

On Linux/macOS use `./gradlew`, forward slashes for paths, and `export JUKEBOX_URL=http://127.0.0.1:8080`.

`JUKEBOX_URL` defaults to `http://127.0.0.1:8080`. It must be an absolute HTTP/HTTPS origin with no credentials, path, query, or fragment. The transport retains its 2-second connection timeout and 5-second request deadline, including reading the complete response body. Help and usage validation do not connect to the service, even with an invalid URL.

## Commands and status

```text
dorm-jukebox add <nickname> <song title>
dorm-jukebox list
dorm-jukebox remove <id>
dorm-jukebox next
dorm-jukebox help
dorm-jukebox --help
dorm-jukebox -h
```

Quote nicknames containing spaces. The add handler joins remaining arguments into the title and prints both a confirmation and the service-generated request ID. Remove encodes that ID as one URL path segment.

The current real service implements `POST /api/requests` and `DELETE /api/requests/{id}`. Add and remove are covered by tests using real HTTP, Ktor, SQLite, and separate CLI processes.

List (`GET /api/queue`) and next (`POST /api/queue/next`) are wired against the agreed contract and tested with local HTTP fixtures. Their routes are still pending on the real service. Until those routes are implemented, these commands fail with `HTTP_ERROR` and exit 1; a missing route is not displayed as an empty queue. Issue #10 remains open for full real-service queue/next integration, fairness, and restart coverage.

## Output and exit codes

| Exit code | Meaning | Stream |
| --- | --- | --- |
| 0 | Successful command/help, empty list, or successful final-song completion | stdout |
| 1 | Service/domain/configuration error or invalid HTTP response | stderr |
| 2 | Invalid CLI usage | stderr |

List displays the upcoming requests in service order, excluding the current song. Next displays the new current request. A `200` next response with `currentRequest: null` successfully completes the final song, prints `Queue is empty.`, and exits 0. A `409 QUEUE_EMPTY` response is a domain error: it prints `QUEUE_EMPTY: The queue is empty.` to stderr and exits 1. A successful empty list still exits 0.

HTTP domain errors match both status and code. `VALIDATION_ERROR`, `REQUEST_NOT_FOUND`, `INVALID_STATE_TRANSITION`, `QUEUE_EMPTY`, `SERVICE_UNAVAILABLE`, and `INTERNAL_ERROR` produce fixed concise messages and exit 1. Network failures remain `SERVICE_UNAVAILABLE`. Malformed success bodies produce `INVALID_RESPONSE`; unknown statuses, mismatched codes, redirects, and non-JSON failures produce `HTTP_ERROR`. Server messages, HTML, and stack traces are not copied to terminal errors.

The client makes one service call per valid command and does not retry modifications. After an ambiguous next failure, inspect the queue before deciding whether to advance again. No automatic queue query or retry is performed.

## Verification

Run `./gradlew clean build shadowJar`. Tests cover serialization of Unicode/quotes/backslashes, path encoding, status/code mapping, malformed responses, queue semantics, actual CLI process exits, and create/cancel persistence through a real HTTP service. Existing transport tests cover refused connections, response deadlines, interruptions, and avoiding duplicate submissions.

The process tests use the main runtime classpath supplied by Gradle rather than the test runner's classpath. Release packaging checks continue to run the standalone JAR outside the checkout.
