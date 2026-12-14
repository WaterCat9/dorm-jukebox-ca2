# Dorm Jukebox CA2 - Final Report

Status: Draft for team review.
Unconfirmed items are marked TODO.

## 1. Project overview

Dorm Jukebox provides a command-line interface for submitting song
requests, cancelling requests, viewing the upcoming queue, and advancing
playback. The implementation combines a Kotlin CLI, an HTTP API,
SQLite persistence, and a fair queue rotation algorithm.

The project includes automated tests, Detekt analysis, CI reports,
and a workflow for packaging and verifying standalone release JARs.

## 2. Design and toolchain

### Component responsibilities

- The CLI handles arguments, command dispatch, user-facing output,
&#x20; and exit codes.
- HttpCliService translates CLI operations into HTTP requests.
- Shared API response models keep the CLI and service aligned.
- QueueService connects queue operations to ordering and persistence.
- FairRotation determines playback order and continues active rounds.
- SQLite stores requests and queue state across process restarts.

These boundaries allow command behaviour, HTTP handling, persistence,
and ordering to be tested separately and in integration.

PR #42 replaced duplicate CLI queue-response models with the shared
API models, reducing the number of definitions that must be maintained
when the contract changes.

### Toolchain choices

Kotlin and Gradle provide the implementation and build workflow.
Ktor supplies the HTTP service, kotlinx.serialization handles JSON,
and SQLite provides local persistent storage.

Detekt supplies static analysis. JaCoCo supplies coverage measurements.
The Shadow plugin packages runtime dependencies into an executable JAR.
GitHub Actions runs verification and preserves generated reports.

TODO: Members A and B should confirm and expand the rationale for
their API, database, and ordering design choices, including alternatives
considered and relevant trade-offs.

## 3. Testing and quality evidence

### Automated verification

Tests cover CLI command behaviour, HTTP adapter behaviour, API routes,
SQLite persistence, and queue ordering. Integration tests exercise real
HTTP and SQLite, while separate CLI process tests check executable
command behaviour.

A clean build and standalone JAR build passed at commit:

`8e064fbb1a7a2247044767131854573f81d223c4`

This is a verified development revision. The final submission revision
will be recorded separately.

### Coverage

PR #45 introduces JaCoCo HTML and XML reports and includes them in
the CI report artifact.

The downloaded CI HTML report opened successfully. Its totals were:

| Metric | Covered | Total | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 4594 | 5594 | 82.1% |
| Branches | 314 | 403 | 77.9% |
| Lines | 688 | 728 | 94.5% |

These are measurements for the tested revision. No minimum coverage
threshold is enforced by this change. Coverage does not establish
that every requirement or every separate process execution was tested.

The downloaded CI artifact contains both the JaCoCo HTML and XML reports.
CI evidence: [CI run #114](https://github.com/WaterCat9/dorm-jukebox-ca2/actions/runs/49129474260?pr=45).
The run succeeded, and the downloaded coverage HTML opened correctly.

CI run #114 checked out and tested revision
`3238069b195e6157f083ebe027044d4a0649cf17`.
Refresh these figures for the final submission revision.

### Static analysis and CI

The quality-gate job runs the Gradle build, tests, and Detekt.
The build uses --continue so independent tasks can finish after a
failure; failed checks still fail the job.

Generated test and Detekt reports are uploaded as CI artifacts.
PR #45 extends the artifact to include coverage reports.

TODO: Record the final revision's CI run and Detekt result.

### Packaged CLI restart acceptance

The initial Windows check on 2026-12-13 submitted Lin/L1, Zhou/Z1,
and Lin/L2. Review identified that its observed order could result
from either restored round progress or rebuilding the queue.
That check alone did not establish active-round restoration.

A follow-up on 2026-12-14 used a fresh isolated SQLite database and
submitted Lin/L1, Lin/L2, and Zhou/Z1 in that order.

After next started L1, GET /api/queue showed L1 as PLAYING and
the upcoming order as Z1, L2. The API was stopped normally and
restarted with the same database.

After restart, the API returned the same current L1 request ID,
PLAYING status, and playedOrder of 1. The upcoming order remained
Z1, L2. Two subsequent packaged CLI next commands returned:

- Next: Zhou - Z1
- Next: Lin - L2

This scenario distinguishes the observed continuation from rebuilding
the round, which would incorrectly put L2 first.

JAR SHA-256:
`F63C2646DB5C2BDF25E454253E05FD699A84D45D632819A0D576EEFC97B2E55A`

The checksum matches the artifact recorded for the initial check at
commit `8e064fbb1a7a2247044767131854573f81d223c4`.
The documentation checkout recorded during the follow-up was
`5da58f22f70d66b0851e9447979efbef78bb3b3a`.

PR #44, updated in commit 37d793b, records the commands and observed
results. The conclusion is limited to this normal process restart
scenario; crashes during writes, concurrency, and other round states
were not established by this check.


## 4. Performance evaluation

Member B supplied the queue optimisation and benchmark evidence in
PR #43. Raw samples, a summary, and environment details are stored in
`benchmarks/queue/2026-12-13/`.

The benchmark used Windows 11, JDK 17.0.21.1, 50 players, and pending
request counts of 100, 1000, and 5000. Each phase used 100 warm-up
iterations and 200 measured samples. Each version ran in two separate
JVM processes, in baseline/optimised/optimised/baseline order.

At 5000 pending requests:

| Measurement | Baseline runs, median ms | Optimised runs, median ms |
| --- | --- | --- |
| Ordering | 1.0709, 1.0216 | 0.8566, 0.9240 |
| Queue query | 20.8251, 20.6213 | 20.2641, 19.9734 |

Ordering medians were lower in both optimised runs. The complete query
showed a smaller change, and query p95 results did not improve
consistently. Complete request-order hashes matched across all four runs.

The query measurement includes SQLite access and ordering, but excludes
HTTP and JSON. Background system load was uncontrolled. Two runs per
version on one development machine do not establish statistical
significance or production latency guarantees.

## 5. Collaboration and review

Issues tracked work, branches isolated changes, and pull requests
provided review and CI evidence.

### Contract correction: PR #34

The initial CLI adapter treated HTTP 409 QUEUE\_EMPTY as success.
Peer review identified a mismatch with the API contract.

The adapter and regression tests were corrected:

- HTTP 409 QUEUE\_EMPTY reports a domain error and exits 1.
- HTTP 200 with currentRequest=null successfully completes the final
&#x20; song and exits 0.

Documentation was updated to explain the distinction.

### Quality-gate demonstration: PR #39

Commit 44f8ddc introduced an intentional failing test. CI reported
83 tests with one failure, and both required quality checks failed.

Commit a6c9718 removed the intentional failure, after which both checks
passed. Reviewer approval remained independently required.

The demonstration PR was closed without merging.

### Review status

PR #45 was approved by Matthew-tab and merged into main.
Six checks passed. The reviewer examined the configuration and artifact
confirmation recorded in the PR, but did not independently rerun tests
or download the reports. Member C performed the artifact download check.

PR #44 received a request for changes because the original scenario
could not distinguish round restoration from rebuilding the queue.
Commit 37d793b adds the requested distinguishing scenario, commands,
and observed results. Matthew-tab approved the revised evidence,
and PR #44 was merged as 63b9263. The reviewer did not independently
rerun the scenario.

## 6. Individual contributions

### Member A — WaterCat9

TODO: Member A must provide and confirm their contribution statement,
including API and persistence work, relevant PRs, review activity,
validation evidence, and limitations.

### Member B — Matthew-tab

TODO: Member B must provide and confirm their contribution statement,
including queue ordering, active-round continuation, queue APIs,
persistence, optimisation, and benchmark evidence.

### Member C — yangyawen-nuist

My contributions covered CLI argument handling and command dispatch,
the add/list/remove/next commands, HTTP transport and service
integration, and reuse of shared queue-response models.

I also contributed the Gradle CI workflow, Detekt integration,
downloadable diagnostic reports, release packaging and verification,
and the JaCoCo reporting change.

I prepared demonstration and acceptance documentation, reviewed
member B's round-continuation change, and performed packaged CLI
restart acceptance.

Relevant PRs include #21, #24, #25, #26, #27, #29, #30, #31, #33,
#34, #35, #37, #38, #40, and #42. Review and gate-demonstration
evidence includes #36 and #39. PR #45 was approved and merged.
PR #44 was revised after review, approved, and merged.

The queue algorithm, queue API implementation, database implementation,
and performance optimisation are attributed to their respective
contributors.

TODO: Each member must confirm their statement before submission.

## 7. Release and reproducibility

The published v0.1.0-alpha.1 release points to:

`a7f56e795a707d1961a573dacc5469eec680e25d`

It provides evidence of the release pipeline and its declared alpha
scope. It predates the later queue integration and must not be presented
as the final implementation described in this report.

Final submission details:

- Repository: https://github.com/WaterCat9/dorm-jukebox-ca2
- Final tag: TODO
- Final commit: TODO
- Build command and release version: TODO
- Submitted JAR SHA-256: TODO
- Final CI run and report artifacts: TODO
- Final PDF filename: TODO

Before submission, complete team review, verify the selected revision,
and export this Markdown report to PDF. The PDF, repository, tag,
and submitted artifact must identify the same reproducible version.

## 8. Evidence locations

- `docs/acceptance.md`: acceptance scenarios and recorded results.
- `docs/demo.md`: demonstration runbook.
- `docs/api-contract.md`: API contract.
- `docs/ci-reports.md`: CI artifact contents and access instructions.
- `docs/releasing.md`: release workflow.
- `docs/release-running.md`: packaged application instructions.
- `docs/member-c-progress-2026-12-13.md`: historical member C record.
- `benchmarks/queue/2026-12-13/`: member B's performance evidence.

Refs #15. This draft does not close the final-report task.
