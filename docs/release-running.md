# Run Dorm Jukebox @VERSION@

This release requires a Java 17 runtime or newer. Gradle, Kotlin, a source checkout, and separately installed Java libraries are not required. Runtime libraries are bundled in the JAR.

## Download and verify

Download these assets into one directory:

- dorm-jukebox-@VERSION@.jar
- SHA256SUMS
- RUNNING.md

On Linux or macOS:

~~~sh
# Linux
sha256sum --check SHA256SUMS
# macOS
shasum -a 256 --check SHA256SUMS
~~~

On Windows PowerShell:

~~~powershell
Get-Content .\SHA256SUMS | ForEach-Object {
    $expected, $file = $_ -split '  ', 2
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ine $expected) {
        throw "Checksum mismatch: $file"
    }
}
~~~

Only run the JAR when both checksum entries match.

## Run

~~~sh
java -version
java -jar dorm-jukebox-@VERSION@.jar --help
java -jar dorm-jukebox-@VERSION@.jar add Lin "Sunny Day"
java -jar dorm-jukebox-@VERSION@.jar list
java -jar dorm-jukebox-@VERSION@.jar remove REQUEST_ID
java -jar dorm-jukebox-@VERSION@.jar next
~~~

Exit codes: 0 for success/help, an empty list, or successful final-song completion; 1 for service/domain/configuration errors (including HTTP 409 QUEUE_EMPTY); and 2 for invalid usage. A 200 next response with currentRequest = null is successful final-song completion; HTTP 409 QUEUE_EMPTY reports a domain error on stderr. Capture the process exit code with $LASTEXITCODE in PowerShell or $? in a POSIX shell.

## Current functionality

The CLI now uses the HTTP adapter. Start the current service in a separate terminal:

~~~sh
java -cp dorm-jukebox-@VERSION@.jar jukebox.http.SongRequestApiKt
~~~

The service defaults to port 8080 and SQLite file data/jukebox.db in its working directory. Configure PORT and JUKEBOX_DB before starting it if needed. The CLI defaults to http://127.0.0.1:8080; set JUKEBOX_URL to an HTTP/HTTPS origin to use another address (PowerShell: $env:JUKEBOX_URL = 'http://127.0.0.1:8080'; POSIX shell: export JUKEBOX_URL=http://127.0.0.1:8080).

Add and remove work against the current real service. Add prints the generated Request ID for use with remove. List and next are implemented against the agreed contract, but their real-service routes are pending; the current service returns HTTP 404 for these commands. They have HTTP-fixture coverage, not full real-service acceptance. Issue #10 remains open for queue/next, fairness, and restart integration. This snapshot is not yet a complete jukebox release.

Update this section when real-service integration is complete, including the service startup and client configuration instructions before publishing a functional release.
