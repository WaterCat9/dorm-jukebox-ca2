# Ten-minute demonstration plan

Use the `v1.0.0` executable JAR and the [acceptance record](acceptance.md).
Run from a fresh temporary directory so the demonstration also proves that the
release does not depend on a source checkout.

## Preparation

```powershell
java -version
Get-FileHash .\dorm-jukebox-1.0.0.jar -Algorithm SHA256
Get-Content .\SHA256SUMS
```

Open three terminals:

- terminal 1 for the service;
- terminal 2 for CLI requests;
- terminal 3 for the GitHub Actions run and release page.

Use a fresh database owned by the demonstration process. Do not reuse a
developer database.

## 0:00-1:00 - problem and architecture

Member A states the two requirements that shape the design: a resident must not
be starved by a first-come queue, and restarting the service must not rewrite an
active round. Show the architecture diagram in the final report.

## 1:00-3:00 - API and persistence

Start the service:

```powershell
$env:PORT = '18080'
$env:JUKEBOX_DB = Join-Path ([IO.Path]::GetTempPath()) 'jukebox-demo.db'
java -cp .\dorm-jukebox-1.0.0.jar jukebox.http.SongRequestApiKt
```

Member A demonstrates:

1. Invalid blank input returns `400 VALIDATION_ERROR`.
2. A valid request returns `201` with a service-generated ID and
   `playedOrder: null`.
3. Cancelling the request returns `204`.
4. Repeating the cancellation returns `409 INVALID_STATE_TRANSITION`.
5. Restarting the service on the same database preserves pending requests.

The point to explain is ownership: the client cannot choose its ID, order, or
state.

## 3:00-5:30 - fair queue

Member B creates:

```text
Lin L1, Lin L2, Lin L3, Zhou Z1, Zhou Z2
```

The expected first round is:

```text
L1 -> Z1 -> L2 -> Z2 -> L3
```

Explain the active-round snapshot. Start `L1`, add `Mei M1`, and show that `M1`
waits for the next round. Restart the process and show that `Z1` still follows
`L1`. Show the benchmark summary and state its limitations.

## 5:30-8:00 - CLI

Member C demonstrates:

```powershell
$env:JUKEBOX_URL = 'http://127.0.0.1:18080'
java -jar .\dorm-jukebox-1.0.0.jar --help
java -jar .\dorm-jukebox-1.0.0.jar list
java -jar .\dorm-jukebox-1.0.0.jar add Lin "Demo Song"
java -jar .\dorm-jukebox-1.0.0.jar next
```

Show the actual exit code after a successful command, an unavailable service,
an invalid command, and `QUEUE_EMPTY`. The CLI must not print a stack trace or
map a domain error to false success.

## 8:00-9:15 - pipeline and release

Open PR #39 and contrast the red run containing the intentional failure with
the green recovery run. Then open PR #46 as the real final change:

- code and documentation commit;
- green `quality-gate`;
- peer review;
- merge to `main`;
- tag-triggered `v1.0.0` workflow;
- Linux and Windows artefact verification;
- published JAR, checksums, and generated notes.

The distinction matters: PR #39 proves the gate can fail; PR #46 proves a real
change moved through it and into the release.

## 9:15-10:00 - questions

Keep the report, API contract, benchmark summary, and acceptance record open.
Likely questions concern why SQLite was chosen, how the active round is
persisted atomically, why strict JSON rejects unknown fields, what coverage does
not prove, and why the performance result is deliberately narrow.
