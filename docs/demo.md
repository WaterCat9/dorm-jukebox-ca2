# Demonstration runbook

Use this with the [acceptance record](acceptance.md). Record the demonstrated commit, commands, actual outputs, and any failures. Expected outputs below are instructions, not a record that the demonstration has passed.

Preparation baseline: main commit `570138a`. It includes the request API, SQLite persistence, and standalone packaging. The HTTP CLI adapter in commit `a9a29a9` and CI report uploads in `90e0458` were prepared separately and require review/merge. Recheck the actual main branch before presenting.

## Preparation

Use Java 17 and PowerShell 7, with two terminal windows. Start in the repository root, not the nested untracked `dorm-jukebox-ca2/` directory.

```powershell
git status --short --branch
git rev-parse HEAD
java -version
.\gradlew.bat clean build shadowJar --console=plain
```

Stop if the build fails. Check that the selected commit contains the features you intend to show. Record the full commit and the build result in the acceptance record. Do not include database files or generated build reports in Git commits.

## 1. Start the current real service

In terminal A, from the repository root:

```powershell
$jar = Join-Path (Get-Location).Path 'build/libs/dorm-jukebox-1.0-SNAPSHOT.jar'
$demoDirectory = Join-Path ([IO.Path]::GetTempPath()) ('dorm-jukebox-demo-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $demoDirectory | Out-Null
$env:PORT = '18080'
$env:JUKEBOX_DB = Join-Path $demoDirectory 'jukebox.db'
Write-Output "Demo database: $env:JUKEBOX_DB"
java -cp "$jar" jukebox.http.SongRequestApiKt
```

Leave this terminal running. If port 18080 is occupied, choose another port and use the same port in terminal B. A new temporary database is created for each preparation; keep its path for the restart demonstration.

## 2. Create and cancel through the API

In terminal B:

```powershell
$origin = 'http://127.0.0.1:18080'
$body = @{ nickname = 'Lin'; songTitle = 'Sunny Day' } | ConvertTo-Json
$created = Invoke-RestMethod -Method Post -Uri "$origin/api/requests" -ContentType 'application/json' -Body $body -TimeoutSec 5
$created | Format-List id, nickname, songTitle, status

$cancelled = Invoke-WebRequest -Method Delete -Uri "$origin/api/requests/$($created.id)" -TimeoutSec 5
$cancelled.StatusCode

$repeated = Invoke-WebRequest -Method Delete -Uri "$origin/api/requests/$($created.id)" -SkipHttpErrorCheck -TimeoutSec 5
$repeated.StatusCode
$repeated.Content
```

Expected: create returns a service-generated ID and `PENDING` status; cancellation returns HTTP 204; repeated cancellation returns HTTP 409 with `INVALID_STATE_TRANSITION`. Keep the request ID and actual outputs as evidence.

Show input validation separately:

```powershell
$invalidBody = @{ nickname = ' '; songTitle = 'Sunny Day' } | ConvertTo-Json
$invalid = Invoke-WebRequest -Method Post -Uri "$origin/api/requests" -ContentType 'application/json' -Body $invalidBody -SkipHttpErrorCheck -TimeoutSec 5
$invalid.StatusCode
$invalid.Content
```

Expected: HTTP 400 and `VALIDATION_ERROR`.

## 3. Restart without losing a pending request

In terminal B, create a new request and keep its ID:

```powershell
$body = @{ nickname = 'Zhou'; songTitle = 'Restart Song' } | ConvertTo-Json
$persisted = Invoke-RestMethod -Method Post -Uri "$origin/api/requests" -ContentType 'application/json' -Body $body -TimeoutSec 5
$persisted.id
```

In terminal A, press Ctrl+C. Restart in that same terminal without changing `JUKEBOX_DB` or recreating the preparation directory:

```powershell
java -cp "$jar" jukebox.http.SongRequestApiKt
```

Once it is listening again, in terminal B:

```powershell
$afterRestart = Invoke-WebRequest -Method Delete -Uri "$origin/api/requests/$($persisted.id)" -TimeoutSec 5
$afterRestart.StatusCode
```

Expected: HTTP 204 for the original ID. This checks persistence across a service-process restart; it does not demonstrate restoration of an active rotation round.

## 4. CLI demonstration after the HTTP adapter is merged

Prerequisite: the selected commit wires `Main.kt` to `HttpCliService`. The baseline `570138a` still uses `UnavailableCliService`; on that baseline, use sections 1–3 and do not present valid CLI commands as working.

Rebuild the selected merged commit, restart the service with that JAR, and in terminal B from the repository root:

```powershell
$env:JUKEBOX_URL = $origin
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar --help
$LASTEXITCODE
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar add Lin 'CLI Demo Song'
$LASTEXITCODE
```

Expected after adapter integration: help and add exit 0; add prints `Request ID: ...`. Copy that ID into a variable, then cancel it:

```powershell
$requestId = 'PASTE_THE_GENERATED_ID_HERE'
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar remove $requestId
$LASTEXITCODE
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar remove $requestId
$LASTEXITCODE
```

Expected: first cancellation exits 0; repeated cancellation exits 1 with `INVALID_STATE_TRANSITION` on stderr. An unknown command should exit 2 with usage information. To show service unavailability, stop terminal A and run a valid command; it should exit 1 within the bounded request timeout. Restart the service before continuing.

## 5. Full queue demonstration when its routes are available

These are planned scenarios. Do not mark them passed using mocked HTTP responses or the standalone ordering algorithm alone. Start each scenario with a fresh demo database and use the same real service/CLI build.

| Scenario | Setup and expected observation |
| --- | --- |
| Fair order | Add Lin 1, Lin 2, Lin 3, Zhou 1, Zhou 2 in that order before starting playback. Next should start Lin 1, Zhou 1, Lin 2, Zhou 2, Lin 3. |
| Read-only list | Repeated list calls leave the current song and upcoming order unchanged. |
| Mid-round arrival | Add Lin 1, Lin 2, Zhou 1, Zhou 2. Start Lin 1, then add Mei 1. Next starts Zhou 1; the following round starts Lin 2, Zhou 2, Mei 1 in order. |
| Cancellation | Add Lin 1 and Zhou 1, cancel Zhou 1 while pending, then advance. Only Lin 1 starts, and the cancelled request's historical state remains REMOVED. |
| Active-round restart | Add two songs each for Lin and Zhou, start Lin 1, then restart on the same database. Current remains Lin 1; next starts Zhou 1, without replaying or skipping a turn. |
| Last song finishes | With one song playing and nothing pending, call next. It returns 200 with completedRequest set and currentRequest = null, and the CLI exits 0. |
| Empty queue | After the last song has finished, list exits 0 with an empty result. A further next call returns 409 QUEUE_EMPTY, reports the domain error on stderr, and exits 1. No state changes. |

Use persistence test evidence for historical states that are not exposed by the public API.

## 6. Delivery evidence

Open the matching GitHub CI run and record its commit, checks, and results. If the report-upload change has been merged, download its `quality-reports-...` artifact and open the extracted HTML report.

For release acceptance, record the actual tag-triggered workflow, published assets, checksums, and a download/run check outside the checkout. An untagged local build or PR artifact does not complete Issue #12. Follow [releasing.md](releasing.md) when a maintainer is ready to publish.
