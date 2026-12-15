# Project record

This record is reconstructed from repository timestamps, Issues, pull requests,
CI runs, and acceptance evidence. It does not claim that every listed member
attended a synchronous meeting. The team worked asynchronously and used GitHub
as the authoritative record.

## Week 7 - repository and contract foundation

**Recorded:** 2026-12-07  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Initialised the repository and collaboration rules in PR #16.
- Added a project-board entry point and progress Issue #17.
- Standardised repository documentation in English through PR #19.
- Added the Issue and pull-request workflow guide in PR #20.
- Started the API contract and identified the queue semantics that needed
  agreement before implementation.

Decisions:

- `main` is protected and every change uses an Issue, branch, pull request,
  review, and the required `quality-gate`.
- API, CLI, and persistence work proceed in parallel from documented contract
  changes rather than verbal assumptions.

## Week 8 - API, persistence, CLI, and quality-gate baseline

**Recorded:** 2026-12-09 to 2026-12-10  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Merged the initial `add`, `list`, `remove`, and `next` command handlers through
  PRs #21 and #24-#26.
- Added the first Gradle CI workflow in PR #27.
- Merged the REST contract in PR #22 and SQLite persistence in PR #23.
- Added Detekt in PR #29 and the unified CLI entry point in PR #30.
- Added the HTTP transport in PR #31.

Review and integration:

- Queue semantics were clarified before implementation: case-sensitive nickname
  identity, one turn per requester per round, an explicit empty-queue response,
  and persisted request order.
- The team chose SQLite soft deletion so cancellation removes a request from
  future playback without erasing its state history.

## Week 9 - service integration

**Recorded:** 2026-12-10 to 2026-12-11  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Merged fair ordering for new rounds in PR #32.
- Added the tagged release workflow in PR #33.
- Added downloadable test and Detekt reports in PR #35.
- Added packaged API and restart verification in PR #38.
- Completed request creation and cancellation in PR #28 after review.

Review outcome:

- The API review found that created responses omitted the required
  `playedOrder: null` field and that storage failures did not yet use the common
  JSON error envelope.
- The final PR #28 commit added strict response-field coverage, `503` and `500`
  mappings, boundary tests, and repeated-cancellation coverage.
- The final head passed the quality gate and packaged-JAR checks on Linux and
  Windows before merge.

## Week 10 - complete CLI and pipeline evidence

**Recorded:** 2026-12-13  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Connected the CLI to the real HTTP service in PR #34.
- Added active-round continuation and late-request deferral in PR #36.
- Added the demonstration runbook and acceptance structure in PR #37.
- Demonstrated a deliberately failing quality gate in PR #39.
- Added queue APIs and atomic persistence in PR #41.
- Reused shared queue response models in PR #42.

Review outcomes:

- PR #34 initially mapped `409 QUEUE_EMPTY` to success. Review required the CLI
  to report the domain error and exit 1, while `200` with no current request
  remains successful final-song completion.
- PR #39 first produced a red pipeline with 83 tests and one failure, then
  returned to green after the intentional failure was removed. The PR was
  closed without merging because it existed only to prove the gate.

## Week 11 - performance and release rehearsal

**Recorded:** 2026-12-13  
**Active contributors:** Matthew-tab, yangyawen-nuist, WaterCat9

Completed:

- Merged the queue optimisation in PR #43.
- Recorded four benchmark runs over 100, 1,000, and 5,000 requests.
- Published the limited `v0.1.0-alpha.1` release to exercise the complete tag
  workflow.
- Downloaded and ran the published artefact and checked its checksums.
- Added JaCoCo workflow reports in PR #45.

Decision:

- The alpha release was not described as the final application because it
  predates the complete queue routes. It demonstrated the release mechanism
  without overstating functional completeness.

## Week 12 - acceptance and report review

**Recorded:** 2026-12-14  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Corrected the active-round restart scenario and merged PR #44.
- Ran the packaged CLI against the real service for fair order, late arrival,
  restart, cancellation, final-song completion, and empty-queue errors.
- Recorded the distinguishing restart case `L1, L2, Z1`: rebuilding the queue
  after restart would put `L2` first, but the persisted round correctly returned
  `Z1` before `L2`.
- Reviewed the report draft and identified missing contributions, references,
  design trade-offs, disclosure, and final release details.

## Week 13 - final submission record

**Recorded:** 2026-12-14  
**Active contributors:** WaterCat9, Matthew-tab, yangyawen-nuist

Completed:

- Recorded the final clean build: 89 tests, zero failures, errors, or skips.
- Recorded JaCoCo results from the tested revision.
- Consolidated the final report and submission evidence in PR #46.
- Updated the release instructions for the complete `v1.0.0` application.
- Prepared the ten-minute demonstration sequence in `docs/demo.md`.

Final control:

- `v1.0.0` is the submission tag.
- The report, repository URL, and release artifact use the same version.
- The live presentation remains a scheduled team event rather than a repository
  operation.
