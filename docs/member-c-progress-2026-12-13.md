# Member C progress record — 2026-12-13

## Scope and participants

Prepared by yangyawen-nuist (member C), using existing commits,
asynchronous PR reviews, and verification results.

This records progress as of this date. It is not a meeting attendance
record and does not replace missing historical weekly logs.

## Completed work

- CLI argument handling, command dispatch, HTTP transport, and
  create/cancel integration: PRs #21, #24, #25, #26, #30, #31, #34.
- Gradle CI, Detekt, and downloadable reports: PRs #27, #29, #35.
- Release workflow and packaged API verification: PRs #33, #38.
- Demonstration and acceptance documentation: PR #37.
- Peer review of member B's round-continuation algorithm: PR #36.
  Independent verification of 8afe4f1 passed 82 tests and Detekt.
  This was algorithm verification, not full queue-service acceptance.

## Review decision: empty-queue exit codes

Context: PR #34 initially treated HTTP 409 QUEUE_EMPTY as success.
Teammate review identified a mismatch with the agreed API contract.

Options: retain the success mapping or preserve the domain error.

Decision: preserve the contract. HTTP 409 QUEUE_EMPTY reports an error
and exits 1. HTTP 200 with currentRequest=null completes the final
song successfully and exits 0.

Consequences: corrected the adapter, added regression tests, and
updated documentation. PR #34 was approved and merged.

## Quality-gate verification

PR #39 demonstrated failure and recovery:

- 44f8ddc: intentional test failure; CI reported 83 tests with 1 failure.
  Both required quality-gate checks failed.
- a6c9718: removed the intentional test; both required checks passed.
- Review approval remained independently required.
- The demonstration PR was closed without merging.

Issue #11 was completed after recording the evidence.

## Release decision and evidence

Context: the release pipeline was ready, but real queue APIs were pending.
Options: wait for complete functionality or publish a limited alpha.

Decision: publish v0.1.0-alpha.1 from
a7f56e795a707d1961a573dacc5469eec680e25d, with explicit limitations.

The tag triggered Release workflow run number 15 successfully.
Windows and Ubuntu verification passed before publication.
Published assets include the executable JAR, RUNNING.md, and SHA256SUMS.

Downloaded assets passed checksum verification. The downloaded JAR
printed help and exited 0 outside the repository on the development
machine. Independent CI supplied the separate-machine verification.

Consequences: Issue #12 was completed for release-pipeline acceptance.
This alpha is not evidence of complete queue functionality.

## Blockers and next steps

- Issue #8: member B's queue query and next-song APIs are pending.
- Issue #10 remains open for real list/next integration and confirmation
  of shared queue-response models.
- Verify fairness, mid-round changes, and active-round restart behaviour
  after service integration.
- Continue demonstration preparation (#14) and the final report (#15).
- Coverage measurements, performance results, and members A/B's
  contribution statements still need to be collected.
- Select the final submission tag after acceptance; align the report,
  repository commit, and submitted build.
- Continue maintaining this team log under Issue #13.

## Evidence references

Repository: https://github.com/WaterCat9/dorm-jukebox-ca2

- Review correction: https://github.com/WaterCat9/dorm-jukebox-ca2/pull/34
- Gate demonstration: https://github.com/WaterCat9/dorm-jukebox-ca2/pull/39
- Release: https://github.com/WaterCat9/dorm-jukebox-ca2/releases/tag/v0.1.0-alpha.1

Refs #13. This record does not close the ongoing team documentation task.
