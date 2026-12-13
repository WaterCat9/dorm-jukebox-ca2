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

Verified on 2026-12-13 on Windows with the packaged CLI.

- Commit: `8e064fbb1a7a2247044767131854573f81d223c4`
- JAR SHA-256: `F63C2646DB5C2BDF25E454253E05FD699A84D45D632819A0D576EEFC97B2E55A`
- Using an isolated SQLite database, added `Lin - L1`, `Zhou - Z1`, and `Lin - L2`.
- Started playback; `next` returned `Lin - L1`.
- Stopped and restarted the API process while that round was active.
- After restart, `list` returned `Zhou - Z1`, then `Lin - L2`; subsequent `next` calls returned them in that order.

Result: the active round and its pending order persisted across the service restart.