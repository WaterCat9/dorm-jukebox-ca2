# Run Dorm Jukebox @VERSION@

This release requires Java 17 or newer. Gradle, Kotlin, a source checkout, and
separately installed libraries are not required because the runtime is bundled
in the JAR.

## Download and verify

Download these files into one directory:

- `dorm-jukebox-@VERSION@.jar`
- `SHA256SUMS`
- `RUNNING.md`

On Linux or macOS:

```sh
sha256sum --check SHA256SUMS
```

On Windows PowerShell:

```powershell
Get-Content .\SHA256SUMS | ForEach-Object {
    $expected, $file = $_ -split '  ', 2
    if ((Get-FileHash -LiteralPath $file -Algorithm SHA256).Hash -ine $expected) {
        throw "Checksum mismatch: $file"
    }
}
```

## Start the service

```powershell
$env:PORT = '8080'
$env:JUKEBOX_DB = Join-Path (Get-Location) 'jukebox.db'
java -cp .\dorm-jukebox-@VERSION@.jar jukebox.http.SongRequestApiKt
```

The service listens on `http://127.0.0.1:8080` by default and stores data in
`data/jukebox.db` under the working directory when `JUKEBOX_DB` is not set.

## Use the CLI

In another terminal in the same directory:

```powershell
$env:JUKEBOX_URL = 'http://127.0.0.1:8080'
java -jar .\dorm-jukebox-@VERSION@.jar --help
java -jar .\dorm-jukebox-@VERSION@.jar add Lin "Sunny Day"
java -jar .\dorm-jukebox-@VERSION@.jar list
java -jar .\dorm-jukebox-@VERSION@.jar remove REQUEST_ID
java -jar .\dorm-jukebox-@VERSION@.jar next
```

Exit codes:

- `0`: success, help, an empty list, or successful final-song completion;
- `1`: unavailable service, timeout, configuration error, or domain error;
- `2`: invalid command usage.

HTTP `409 QUEUE_EMPTY` is a domain error and exits 1. HTTP `200` with no current
request after `next` means the final song completed successfully.

## Known limits

The application is intended for one local service process. It has no user
authentication and uses SQLite rather than a shared database server. The restart
acceptance covers a normal stop and restart, not power loss during a write.
