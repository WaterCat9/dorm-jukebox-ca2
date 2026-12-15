# Acceptance and evidence record

- **Final product version:** `v1.0.0`
- **Final source of truth:** the tagged commit and GitHub Release
- **Local build and test record:** 2026-12-14
- **Release verification:** 2026-12-15

## Automated verification

The final code was built in an ASCII-only worktree to avoid the local Windows
test-runner issue caused by the Chinese path used for development.

| Item | Result |
| --- | --- |
| Build command | `.\gradlew.bat clean build shadowJar "-PreleaseVersion=1.0.0"` |
| Build result | PASS |
| Test suites | 19 |
| Tests | 89 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Detekt | PASS, no unresolved findings |
| JaCoCo instructions | 82.1% |
| JaCoCo branches | 77.9% |
| JaCoCo lines | 94.5% |

## Functional acceptance

| Capability | Evidence | Result |
| --- | --- | --- |
| Request creation and validation | PR #28 API tests and final CI | PASS |
| Pending cancellation | PR #28 state-transition tests | PASS |
| SQLite persistence and restart | Repository tests and PR #44 packaged check | PASS |
| CLI help and usage exits | Process tests and release verification | PASS |
| CLI create/cancel against real service | PR #34 and Issue #10 acceptance record | PASS |
| Unavailable service and timeout | Adapter failure tests | PASS |
| Read-only queue listing | Queue API tests and packaged CLI check | PASS |
| Fair order | Rotation tests and Issue #10 packaged check | PASS |
| Late request waits for next round | PR #36 integration and packaged check | PASS |
| Cancellation removes pending song | API, persistence, and CLI checks | PASS |
| Active round survives restart | PR #44 discriminating restart test | PASS |
| Final song completes with exit 0 | CLI integration test | PASS |
| Empty queue returns `409 QUEUE_EMPTY` and exit 1 | CLI integration test | PASS |
| Failed quality gate blocks merge | PR #39 red and green runs | PASS |
| Performance evidence | Member B benchmark record | PASS |
| Pipeline rehearsal | `v0.1.0-alpha.1` tested the release process before the product was complete | PASS |
| Final `v1.0.0` release | [Release run 25](https://github.com/WaterCat9/dorm-jukebox-ca2/actions/runs/49517975774) for `d86ac27` and [published assets](https://github.com/WaterCat9/dorm-jukebox-ca2/releases/tag/v1.0.0) | PASS |

## Distinguishing restart evidence

The packaged API and CLI used one SQLite database and the same JAR before and
after a normal process restart.

Requests were submitted as:

```text
Lin - L1
Lin - L2
Zhou - Z1
```

`next` started `L1`. Before and after restart, the current request remained
`L1` with `PLAYING` status and the upcoming order remained `Z1`, then `L2`.
Two further `next` commands after restart returned:

```text
Next: Zhou - Z1
Next: Lin - L2
```

This sequence is discriminating: rebuilding the round from all pending
requests after restart would place `L2` before `Z1`.

## Demonstration status

The command sequence and expected observations are complete in `docs/demo.md`.
The live ten-minute presentation is a scheduled team activity and is not
claimed as completed by this repository record.

## Release verification

On 15 December 2026, the `v1.0.0` tag triggered release run 25 for commit
`d86ac27`. The workflow packaged the JAR once and verified the same artefact
on Ubuntu and Windows outside the source checkout. Both checks passed before
GitHub Actions published the release.

The release includes `dorm-jukebox-1.0.0.jar`, `SHA256SUMS`, `RUNNING.md`
and the release notes. The published JAR's SHA-256 matches the candidate
digest recorded in PR #46 and [Section 7 of the report](final-report.md#7-release-and-reproducibility).
