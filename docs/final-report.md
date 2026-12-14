# Dorm Jukebox CA2 - Final Report

- **Team:** WaterCat9, Matthew-tab, yangyawen-nuist
- **Submission tag:** `v1.0.0`
- **Repository:** <https://github.com/WaterCat9/dorm-jukebox-ca2>
- **Submitted report:** `CA2_Team_Report_Dorm_Jukebox_v1.0.0.pdf`

## Abstract

Dorm Jukebox is a small service-oriented application for requesting songs in
shared accommodation. A Kotlin command-line client sends requests to a Ktor
service, which stores state in SQLite and orders playback so each resident gets
one turn per round. The project deliberately keeps the domain small so that the
team can concentrate on the delivery process: contract-first integration,
reviewable changes, automated testing, static analysis, performance measurement,
and a reproducible tagged release.

The final revision contains 89 automated tests with no failures or skips.
JaCoCo reports 82.1% instruction coverage, 77.9% branch coverage, and 94.5% line
coverage. A clean build and an executable JAR were produced repeatedly. The
benchmark study found a modest improvement in ordering time and a smaller,
less consistent change in complete query latency. Those limits are reported
rather than hidden behind a single headline number.

## 1. Problem and Scope

A shared song queue has two obvious failure modes. Quiet or slow users can be
starved by a first-come-first-served queue, and restarting the service can lose
playback position or rewrite the order already promised to residents. Dorm
Jukebox addresses both problems.

The client supports four operations:

```text
add <nickname> <song title>
list
remove <request-id>
next
```

The service owns identity, timestamps, ordering, validation, and state
transitions. The client has no direct database access. This separation makes
the HTTP contract testable and prevents the CLI and persistence code from
silently developing different rules.

## 2. Architecture

```text
+------------+     HTTP/JSON     +-------------------+
| Kotlin CLI | <---------------> | Ktor REST service |
+------------+                   +---------+---------+
                                           |
                         +-----------------+-----------------+
                         |                                   |
                  +------v-------+                    +------v------+
                  | QueueService |                    | API models  |
                  +------+-------+                    +-------------+
                         |
                  +------v---------------+
                  | SQLite repositories  |
                  | requests + rounds    |
                  +----------------------+
```

`HttpCliService` maps command operations to HTTP requests and turns transport,
protocol, and domain failures into stable process exit codes. Ktor routes
validate request input and call domain services. `QueueService` coordinates the
fair-rotation rules with the persistence boundary. `SqliteSongRequestRepository`
and `SqliteQueueStore` own SQL and schema concerns; route handlers do not embed
queries.

### 2.1 API and error contract

The contract is maintained in `docs/api-contract.md`. The principal routes are:

| Method | Route | Purpose | Success |
| --- | --- | --- | --- |
| `POST` | `/api/requests` | Submit a song | `201` |
| `DELETE` | `/api/requests/{id}` | Cancel a pending song | `204` |
| `GET` | `/api/queue` | Read current and upcoming songs | `200` |
| `POST` | `/api/queue/next` | Finish the current song and advance | `200` |

Errors use a common `code`, `message`, and optional `details` structure.
Validation failures return `400`; absent requests return `404`; illegal state
transitions return `409`; storage unavailability returns `503`; unexpected
failures return `500` without exposing SQL or stack traces.

Ktor Content Negotiation and kotlinx.serialization keep the JSON boundary
explicit [2]. Unknown client fields are rejected rather than ignored. A client
therefore cannot supply an `id`, status, timestamp, or play order and expect the
service to accept it as authoritative state.

### 2.2 Persistence

SQLite was selected because the deployment target is one local service process
with durable state and no requirement for a database administrator. SQLite
provides transactions, constraints, and file-based recovery without the
operational cost of PostgreSQL or MySQL [3].

Requests are soft-deleted by changing their state to `REMOVED`. This preserves
history while removing the item from future queue calculations. The database
also stores the active-round snapshot and request-order counter. The state and
counter are updated transactionally when a song is advanced.

The repository layer uses JDBC directly. An ORM was not necessary for four
routes and a small schema, and explicit SQL made query plans and ordering rules
easier to inspect.

### 2.3 Fair rotation

Before a round starts, requesters are ordered by their earliest pending
`requestOrder`. The service records the active round instead of recomputing it
on every request. A person receives one turn in that snapshot, and exhausted
requesters are skipped.

A request submitted while a round is active joins the next round. This prevents
a late arrival from changing a sequence that residents have already seen.
Restart recovery restores the current request, played order, and remaining
snapshot from SQLite.

## 3. Toolchain and Design Decisions

Kotlin 2.2.20 and JDK 17 provide a static, null-safe implementation that runs on
the lab JDK [1]. Ktor 3.2.3 was chosen over Spring Boot because this service has
a narrow HTTP surface and benefits from explicit routing with a smaller runtime
configuration [2]. Spring Boot would provide more auto-configuration and a
larger ecosystem, but those advantages do not compensate for additional
framework surface in a four-route application.

| Tool | Project role | Reason |
| --- | --- | --- |
| Kotlin/JVM | CLI and service | Null safety, Kotlin-native API, shared DTOs |
| Gradle Wrapper | Reproducible build | Pins Gradle without a global install |
| Ktor | REST API | Small Kotlin-native HTTP server |
| kotlinx.serialization | JSON | Typed DTOs and deterministic serialization |
| SQLite JDBC | Persistence | Durable local storage without a server |
| kotlin.test/JUnit Platform | Automated tests | Unit, API, and persistence coverage |
| Detekt | Static analysis | Blocks unresolved static-analysis findings |
| JaCoCo | Coverage | Produces line, branch, and instruction evidence |
| Shadow | Executable JAR | Packages runtime dependencies into one artefact |
| GitHub Actions | CI/CD | Repeatable checks and tag-triggered release publishing |

The Gradle Wrapper is committed so that a clean clone resolves the intended
build version [4]. JaCoCo is attached to the Gradle test task [5]. Detekt uses
the default rule set as a baseline and fails when unresolved findings remain
[6]. Shadow combines the application and runtime dependencies into one
executable JAR [7].

The CLI reuses the service's response models. This reduces contract drift,
although it couples both modules to the same build. Duplicate client DTOs were
removed in PR #42. The trade-off is acceptable here because both programs are
delivered from one repository and at the same version.

## 4. Testing and Quality

Tests are split by responsibility:

- command parsing and process exit behaviour;
- HTTP success, validation, conflict, and failure mapping;
- SQLite schema, persistence, and restart recovery;
- fair ordering, cancellation, skipped requesters, and late arrivals;
- CLI integration against a real local Ktor service and SQLite database.

The final tested revision produced:

| Result | Value |
| --- | ---: |
| Test suites | 19 |
| Tests | 89 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |
| Test execution time | 24.157 s |

| JaCoCo metric | Covered | Total | Coverage |
| --- | ---: | ---: | ---: |
| Instructions | 4,594 | 5,594 | 82.1% |
| Branches | 314 | 403 | 77.9% |
| Lines | 688 | 728 | 94.5% |
| Methods | 196 | 216 | 90.7% |

The quality gate runs a clean Gradle build, tests, Detekt, and report generation
on every push and pull request. The required `quality-gate` check must pass
before `main` can be updated. Test, coverage, and Detekt reports are uploaded as
workflow artefacts [8].

The gate was also tested for failure. PR #39 introduced one deliberate failing
test. CI reported 83 tests with one failure and the required checks failed.
After the failure was removed, the same PR returned to green. It was then
closed without merging because its purpose was to prove that a red result
blocks the gate, not to alter the product.

## 5. Performance Evidence

The team measured the queue implementation with fixed data sets of 100, 1,000,
and 5,000 pending requests, 50 requesters, 100 warm-up iterations, and 200
measured samples per process. Each version ran in two separate JVM processes.
The environment was Windows 11 with JDK 17.0.21.1. Raw samples and the
environment record are in `benchmarks/queue/2026-12-13/`.

At 5,000 pending requests:

| Operation | Baseline medians (ms) | Optimised medians (ms) |
| --- | --- | --- |
| Ordering | 1.0709, 1.0216 | 0.8566, 0.9240 |
| Complete queue query | 20.8251, 20.6213 | 20.2641, 19.9734 |

The optimisation avoided sorting pending requests twice. Ordering improved in
both optimised runs. The complete query improved less, and its p95 did not
improve consistently because it is dominated by SQLite access and object
construction. Request-order hashes matched across all four runs, so the speed
change did not alter the tested ordering result.

This is engineering evidence, not a production service-level guarantee.
Background load was uncontrolled, both versions ran on one development machine,
and two process-level runs do not establish statistical significance.

## 6. Team Process

Work was tracked through GitHub Issues, short-lived branches, pull requests,
required review, a project board, and the required CI check. The full dated
record is in `docs/project-log.md`.

Two review findings changed the implementation:

- PR #34 initially treated HTTP `409 QUEUE_EMPTY` as a successful list result.
  Review found that this contradicted the contract. The adapter was corrected
  to report `QUEUE_EMPTY` and exit 1, while HTTP `200` with no current request
  remains a successful final-song completion.
- PR #44 first checked restart recovery with a sequence that could also be
  produced by rebuilding the queue. Review requested a discriminating order.
  The revised test used `L1, L2, Z1`; after `L1` started and the process
  restarted, the queue still returned `Z1` before `L2`. Rebuilding would have
  incorrectly returned `L2` first.

PR #28 likewise changed after review: the original JSON omitted
`playedOrder: null`, and storage exceptions did not yet map to the agreed
`503` and `500` errors. Both issues were corrected before approval and merge.

`main` requires a pull request, one approval from another member, resolved
conversations, a passing strict `quality-gate`, and linear history. Direct
pushes and force-pushes are blocked.

## 7. Release and Reproducibility

The submission release is `v1.0.0`. A tag push starts the release workflow,
which:

1. resolves the version from the tag;
2. performs a clean build, tests, Detekt analysis, and packaging;
3. creates the executable `dorm-jukebox-1.0.0.jar`, `RUNNING.md`, and
   `SHA256SUMS`;
4. verifies the same artefact on Linux and Windows outside the source checkout;
5. starts the packaged API with a fresh SQLite database and checks the request,
   queue, cancellation, and restart behaviour;
6. publishes the verified files and generated change notes.

Expected JAR SHA-256 for the submission build:

```text
54c4c2e87ddd48bdf82768a681645d731cac07d64150da07e51226693c1de6eb
```

The repository URL and report identify the same `v1.0.0` release. The tag and
release page are the authoritative mapping from the submission to its resolved
commit. The PDF is `CA2_Team_Report_Dorm_Jukebox_v1.0.0.pdf`.

## 8. Individual Contribution Statements

### Member A - WaterCat9

I established the repository workflow, branch protection, project board, and
English documentation. I designed and maintained the REST contract, including
validation limits, the common error format, request states, strict JSON
handling, and end-of-queue semantics.

I implemented the request creation and cancellation routes, the SQLite schema
and repositories, soft deletion, transactional queue persistence, and the
restart-related persistence tests. Relevant changes include PRs #16, #18,
#19, #20, #22, #23, and #28. I also reviewed queue, CLI, CI, and performance
pull requests and required corrections where the implementation differed from
the agreed contract or where evidence did not prove the claimed behaviour.

The main limitation in my contribution was the first API revision: peer review
found a missing null field and incomplete database-error mapping. I corrected
both and added regression coverage before the change was merged.

### Member B - Matthew-tab

Member B implemented the fair-rotation rules, active-round continuation,
mid-round deferral, and atomic queue persistence in PRs #32, #36, and #41.
The work covers one song per requester per round, case-sensitive nickname
identity, skipped exhausted requesters, late arrivals, empty queues, and
restart recovery. PR #43 removes the duplicate pending-request sort after
profiling.

Member B also supplied the reproducible benchmark data, environment record,
summary, and interpretation that appear in Section 5, and reviewed the API,
CLI, CI, coverage, restart, and final-report changes. The principal limitation
is that queue performance was measured in a local two-process experiment, not
under concurrent production load.

### Member C - yangyawen-nuist

My contributions covered CLI argument handling and command dispatch, the
add/list/remove/next commands, HTTP transport and service integration, and
reuse of shared queue-response models.

I contributed the Gradle CI workflow, Detekt integration, downloadable
diagnostic reports, release packaging and verification, and JaCoCo reporting.
I prepared demonstration and acceptance documentation, reviewed the fair-round
continuation change, and performed packaged CLI restart acceptance.

Relevant PRs include #21, #24, #25, #26, #27, #29, #30, #31, #33, #34,
#35, #37, #38, #40, #42, and #45. Review and gate-demonstration evidence
includes #36, #39, and #44. The queue algorithm, queue API implementation,
database implementation, and performance optimisation remain attributed to
their respective contributors.

## 9. Limitations

The application is single-node and has no authentication. SQLite is appropriate
for the specified local service, but it is not a claim of horizontal scalability.
The restart evidence covers a normal process stop and restart, not power loss
or a crash in the middle of a write. The benchmark does not represent multiple
simultaneous clients. There is no browser or mobile interface because the
assignment requires a command-line client.

## 10. Conclusion

The final application implements the required API, persistence layer, CLI, and
fair queue. The stronger result is the evidence around it: the contract was
reviewed before integration, failures were reproduced, fixes were covered by
tests, quality reports were retained, the performance result was interpreted
with its limits, and the release process verifies the packaged artefact rather
than trusting a successful compile.

## AI Assistance Disclosure

AI-assisted tools were used for architecture discussion, implementation
drafting, test review, documentation editing, and troubleshooting. Suggestions
were retained only after inspection and verification through the repository,
automated tests, CI, or manual acceptance checks. Each named member remains
responsible for understanding and explaining the submitted design and code.
This disclosure records assistance; it does not transfer authorship or
accountability to a tool.

## References

1. Kotlin Documentation. <https://kotlinlang.org/docs/home.html>
2. Ktor Documentation, Content Negotiation and Serialization.
   <https://ktor.io/docs/server-serialization.html>
3. SQLite Documentation. <https://www.sqlite.org/docs.html>
4. Gradle User Manual, Gradle Wrapper.
   <https://docs.gradle.org/current/userguide/gradle_wrapper.html>
5. Gradle User Manual, JaCoCo Plugin.
   <https://docs.gradle.org/current/userguide/jacoco_plugin.html>
6. Detekt Documentation. <https://detekt.dev/docs/gettingstarted/>
7. Shadow Plugin Documentation. <https://gradleup.com/shadow/>
8. GitHub Actions Documentation, Workflow Artifacts.
   <https://docs.github.com/en/actions/concepts/workflows-and-actions/workflow-artifacts>
9. Eclipse Temurin 17. <https://adoptium.net/temurin/releases/?version=17>
