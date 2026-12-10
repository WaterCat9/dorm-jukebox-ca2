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

Exit codes: 0 for success/help, 1 for service unavailable, and 2 for invalid usage. Capture the process exit code with $LASTEXITCODE in PowerShell or $? in a POSIX shell.

## Current functionality

The CLI entry point and HTTP transport have been implemented, but Main still uses UnavailableCliService. In this snapshot, help and usage validation work; valid service commands return SERVICE_UNAVAILABLE and exit 1. HTTP adapter wiring, shared API model integration, and real-service end-to-end coverage are still tracked by Issue #10. This is a packaging and delivery milestone, not evidence that the complete jukebox service is ready.

Update this section when real-service integration is complete, including the service startup and client configuration instructions before publishing a functional release.
