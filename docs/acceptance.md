# Acceptance and evidence record

This is a preparation document, not a declaration that the project is complete. Main baseline when prepared: `570138a`. Recheck implementation, review, and CI status for the exact commit being accepted. Follow the [demonstration runbook](demo.md) for manual steps and the [API contract](api-contract.md) for expected behavior.

## Capability and evidence matrix

| Area | Implementation observed at preparation | Evidence required for acceptance |
| --- | --- | --- |
| Create/cancel API | Implemented on baseline main with Ktor and SQLite. | Record real HTTP create, cancel, invalid-input, missing-ID, and conflict outcomes for the accepted commit. |
| Request persistence | Repository and tests are on main. | Preserve a pending ID across a real service restart on the same database, then cancel it successfully. |
| CLI help/usage | Main dispatcher and separate process tests are on main. | Record stdout/stderr and actual exits 0 and 2 from the executable. |
| CLI HTTP add/remove | Prepared in integration commit `a9a29a9`, pending review/merge at preparation. | After merge, record add-generated ID, successful remove, repeated-remove conflict, and real process exits. |
| CLI HTTP errors | Local adapter tests cover status/code pairs, malformed responses, and bounded transport failures. | Retain matching CI results and demonstrate an unavailable service without a stack trace or false success. |
| Queue/list/next | Client contract fixtures are prepared; real queue routes are absent from baseline main. | Demonstrate full real-service behavior after the routes are integrated. Keep #10 open until its required scenarios pass. |
| Fair rotation | Main includes a pure ordering function for new rounds. | Demonstrate real persisted rounds, including a mid-round arrival, cancellation, and each person's request order. |
| Rotation restart | Repository can store rotation state; complete real-service integration is pending. | Restart during an active round; preserve the current request and resume the correct next participant exactly once. |
| CI quality gate | Build/tests/Detekt workflow is on main. | Link a successful run for the accepted commit. Preserve review and resolved-conversation evidence. |
| CI reports | Prepared in commit `90e0458`, pending review/merge at preparation. | Download the matching run/attempt artifact and inspect test HTML/XML and Detekt reports. |
| Tagged release | Pipeline configuration merged in PR #33. | Link a successful real tag-triggered run, published JAR/RUNNING.md/SHA256SUMS, and download/run evidence. Keep #12 open until accepted. |
| Performance | Owned by member B; no measurements recorded here. | Attach the agreed workload, environment, baseline/result measurements, and correctness checks. Do not invent thresholds or results. |

The 70 passing tests reported for the CLI integration branch and 55 for the CI-report branch are separate local snapshots. They are not a combined total or proof that either branch has been merged or passed GitHub CI. Record the final run below.

## Run identity

Fill in actual values after running acceptance:

| Item | Recorded value |
| --- | --- |
| Date and tester | Pending |
| Full commit SHA and branch/tag | Pending |
| Operating system and Java version | Pending |
| Build command and result | Pending |
| Test count, failures, errors, skips | Pending |
| Detekt result | Pending |
| CI run URL and attempt | Pending |
| Review/merge evidence | Pending |
| Fresh demo database path | Pending |
| Same database reused for restart? | Pending |
| Evidence attachments/links | Pending |

## Manual results

Expected results are in the runbook. Enter observed results here; use PASS, FAIL, or BLOCKED only after checking the scenario.

| Check | Observed result and exit/status | Evidence | Decision |
| --- | --- | --- | --- |
| API create/cancel/validation/conflict | Pending | Pending | Not run |
| Pending request survives service restart | Pending | Pending | Not run |
| CLI help and usage | Pending | Pending | Not run |
| CLI add/remove/conflict | Pending | Pending | Not run |
| Unavailable service and timeout | Pending | Pending | Not run |
| List is read-only | Pending | Pending | Not run |
| Fair order and mid-round arrival | Pending | Pending | Not run |
| Pending cancellation is skipped | Pending | Pending | Not run |
| Active round survives restart | Pending | Pending | Not run |
| Confirmed empty queue | Pending | Pending | Not run |
| CI report download | Pending | Pending | Not run |
| Tag-triggered release and downloaded JAR | Pending | Pending | Not run |

For a failure or blocker, record the command, inputs, output, expected behavior, commit, and follow-up Issue/owner. Do not change the database, code, or selected commit between checks without recording the change.

## Member C contribution evidence

Use this outline in the final report, with verified links and a clear distinction between implementation and acceptance:

- CLI command handlers, dispatcher, and process exit handling.
- HTTP transport deadlines, response decoding, domain errors, and create/cancel integration.
- Mock/fixture tests versus real Ktor/SQLite tests, with their different coverage limits.
- Gradle CI, Detekt quality gate, and downloadable diagnostic reports.
- Standalone JAR packaging, checksums, run instructions, and tagged release workflow.

For each contribution, cite the Issue, PR/commit, test or run evidence, reviewer/merge status, and remaining limitation. Record other members' API, persistence, and queue contributions separately. A configured release workflow is not evidence of a published release, and an ordering unit test is not proof of full service restart behavior.

### Active-round restart persistence

#### Initial check — 2026-12-13

The packaged CLI was checked on Windows at commit
`8e064fbb1a7a2247044767131854573f81d223c4`.

JAR SHA-256:
`F63C2646DB5C2BDF25E454253E05FD699A84D45D632819A0D576EEFC97B2E55A`

Requests were submitted as Lin/L1, Zhou/Z1, Lin/L2.
After starting L1 and restarting the API with the same database,
list returned Z1 followed by L2, and next returned them in that order.

Limitation identified during review: this sequence cannot distinguish
restored round progress from rebuilding the queue. Both approaches
could produce the observed order. This check alone does not establish
active-round restoration.

#### Discriminating follow-up — 2026-12-14

Review requested submission order L1, L2, Z1 so that rebuilding the
round would incorrectly put L2 before Z1 after L1 had started.

The follow-up used Windows, the packaged CLI, port 18084, and a fresh
isolated SQLite database. The same database and JAR were retained
through the API restart.

- Checkout recorded during verification:
  `5da58f22f70d66b0851e9447979efbef78bb3b3a`
  on `docs/c-final-report`.
- JAR SHA-256:
  `F63C2646DB5C2BDF25E454253E05FD699A84D45D632819A0D576EEFC97B2E55A`
- The JAR checksum matches the artifact used in the initial check.
  The documentation checkout and artifact checksum are recorded
  separately.

Service terminal, from the repository root:

```powershell
$restartDir = Join-Path $env:TEMP ("jukebox-round-review-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $restartDir | Out-Null
$env:JUKEBOX_DB = Join-Path $restartDir 'jukebox.db'
$env:PORT = '18084'
.\gradlew.bat shadowJar --console=plain
java -cp .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar jukebox.http.SongRequestApiKt
```

Client terminal, from the same repository root:

```powershell
$env:JUKEBOX_URL = 'http://127.0.0.1:18084'
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar add Lin L1
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar add Lin L2
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar add Zhou Z1
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar next
Invoke-RestMethod -Uri 'http://127.0.0.1:18084/api/queue' | ConvertTo-Json -Depth 10
```

Observed CLI output:

```text
Added "L1" for Lin.
Request ID: cd0b84fd-ecb1-4648-a360-e12fb1e0b9ba
Added "L2" for Lin.
Request ID: 8c56cff1-5396-4336-9b76-c55c282f4770
Added "Z1" for Zhou.
Request ID: e27b22b6-e105-4611-b0fb-2e95548fbede
Next: Lin - L1
```

The API was stopped with Ctrl+C. In the same service terminal, with
JUKEBOX_DB and PORT unchanged, it was restarted using:

```powershell
java -cp .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar jukebox.http.SongRequestApiKt
```

The client then repeated the queue query:

```powershell
Invoke-RestMethod -Uri 'http://127.0.0.1:18084/api/queue' | ConvertTo-Json -Depth 10
```

Selected fields observed in the JSON responses:

| Field | Before restart | After restart |
| --- | --- | --- |
| currentRequest.id | cd0b84fd-ecb1-4648-a360-e12fb1e0b9ba | cd0b84fd-ecb1-4648-a360-e12fb1e0b9ba |
| currentRequest.songTitle | L1 | L1 |
| currentRequest.status | PLAYING | PLAYING |
| currentRequest.playedOrder | 1 | 1 |
| upcoming song order | Z1, L2 | Z1, L2 |

After restart, the client executed:

```powershell
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar next
java -jar .\build\libs\dorm-jukebox-1.0-SNAPSHOT.jar next
```

Observed output:

```text
Next: Zhou - Z1
Next: Lin - L2
```

Result: in this scenario, a normal API process stop and restart with
the same SQLite database retained the current L1 request and continued
playback with Z1 before L2. This distinguishes the observed behaviour
from the round-rebuilding error described in review.

This check does not establish behaviour for crashes during writes,
concurrent requests, or every possible active-round state.