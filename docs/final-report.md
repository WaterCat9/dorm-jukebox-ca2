# Dorm Jukebox CA2 - Final Report

- **Team 11:** WangBoyi, WangZhenyang (Team Leader), YangYawen
- **Module:** Software Development Tools, Continuous Assessment 2
- **Report date:** 14 December 2026
- **Planned submission tag:** `v1.0.0`
- **Repository:** <https://github.com/WaterCat9/dorm-jukebox-ca2>
- **Report file:** `CA2_Team_Report_Dorm_Jukebox_v1.0.0.pdf`

## Abstract

We built Dorm Jukebox so that residents in shared accommodation could take
turns choosing what to play. Residents use a Kotlin command-line client to
request songs. A Ktor service gives each person one turn per round and saves
the playback order in SQLite so that the queue survives a restart.

We kept the application small enough to follow a change from the API contract
through implementation, review, testing and release. All 89 tests passed, and
JaCoCo reported 82.1% instruction coverage, 77.9% branch coverage and 94.5%
line coverage. We built the executable JAR from scratch several times.
Removing a redundant sort made ordering faster in both benchmark runs,
although the improvement in overall query time was smaller and less
consistent.

## 1. Problem and Scope

If one resident requests ten songs in a row, a first-come, first-served queue
makes everyone else wait through all ten. We wanted each resident to get a
turn and to keep that turn even if the service restarted halfway through a
round.

We gave the client four commands.

```text
add <nickname> <song title>
list
remove <request-id>
next
```

We made the service responsible for assigning request IDs and timestamps,
validating input, ordering songs and enforcing state transitions. The client
accesses the queue only through the HTTP API, so we can test the same rules
regardless of how a request reaches the service.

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

We use `HttpCliService` to translate commands into HTTP requests and map
transport, protocol and domain errors to process exit codes. Ktor routes
validate input and call the relevant service. `QueueService` applies the
rotation rules and coordinates updates to the queue. We keep SQL and schema
management in `SqliteSongRequestRepository` and `SqliteQueueStore`.

### 2.1 API and error contract

We document all four routes in `docs/api-contract.md`.

| Method | Route | Purpose | Success |
| --- | --- | --- | --- |
| `POST` | `/api/requests` | Submit a song | `201` |
| `DELETE` | `/api/requests/{id}` | Cancel a pending song | `204` |
| `GET` | `/api/queue` | Read current and upcoming songs | `200` |
| `POST` | `/api/queue/next` | Finish the current song and advance | `200` |

We return errors in a common format with a `code`, a `message` and optional
`details`. We use `400` for invalid input, `404` for an unknown request and
`409` for an invalid state transition. If storage is unavailable, we return
`503`. Unexpected failures return `500` without exposing SQL or stack traces.

We use Ktor Content Negotiation and kotlinx.serialization to handle JSON [2].
We reject unknown fields, including attempts to set a request's ID, status,
timestamp or play order.

### 2.2 Persistence

We chose SQLite because we run a single local service and need to preserve its
state across restarts. SQLite gives us transactions, constraints and
file-based recovery without the overhead of running a separate database server
such as PostgreSQL or MySQL [3].

When a resident cancels a pending request, we mark it as `REMOVED` so that it
stays in the request history and drops out of the queue. We also store the
active round and the request order counter. When playback advances, we save
the change in playback state and the new position in the round in one
transaction.

We chose JDBC over an ORM because the schema is small and writing the SQL
directly makes it easier to inspect query plans and check the ordering rules.

### 2.3 Fair rotation

At the start of each round, we sort residents by the `requestOrder` of their
earliest pending song. We save that order and the highest request number
accepted so far. Each resident gets one turn. If they cancel all their
eligible songs before their turn, we skip them.

Any song requested after the round starts waits until the next round. Saving
the cut-off matters when someone cancels a song and immediately requests
another one. Even after a restart, we can tell that the new song has to wait.
We also restore the current song, the play order and our position in the round
from SQLite.

### 2.4 A round across a restart

Lin requests `L1` and `L2`, then Zhou requests `Z1`. Once `L1` starts, Mei
requests `M1`. The first round still belongs to Lin and Zhou. The next round
starts with `L2` because Lin requested it before Mei requested `M1`.

| Event | Playing | Upcoming |
| --- | --- | --- |
| Start the first round | `L1` | `Z1`, `L2` |
| Mei adds `M1` | `L1` | `Z1`, `L2`, `M1` |
| Restart the service | `L1` | `Z1`, `L2`, `M1` |
| Advance once | `Z1` | `L2`, `M1` |

## 3. Toolchain and Design Decisions

We used Kotlin 2.2.20 with JDK 17 to take advantage of Kotlin's null safety
and run the application on the lab JDK [1, 9]. We chose Ktor 3.2.3 because we
could define all four routes explicitly with very little configuration [2].
Spring Boot offered more auto-configuration and a larger ecosystem, but we had
little use for those features in a service this small.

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

We committed the Gradle Wrapper so that a fresh checkout uses the intended
Gradle version [4]. We attached JaCoCo to the Gradle test task [5] and
configured Detekt to fail the build if any findings under the default rules
remain unresolved [6]. We used Shadow to package the application and its
runtime dependencies in a single executable JAR [7].

In PR #42 we removed duplicate client models so the CLI and service now share
the same response types. This makes it easier to keep the client in sync with
the API. It also ties them to the same build, a trade-off we accepted because
we release them together from one repository.

## 4. Testing and Quality

We tested command parsing and exit codes, HTTP responses and error handling,
and SQLite schema creation, persistence and recovery. Our queue tests covered
fair ordering, cancellations, skipped turns and late arrivals. We also ran the
CLI against a local Ktor service backed by SQLite to check how the components
worked together. The final clean build passed all 89 tests across 19 suites.
Detekt reported no unresolved findings.

PR #46 records the following results for the candidate build.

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

On every push and pull request, we run a clean Gradle build, the tests, Detekt
and report generation. We upload the test, coverage and Detekt reports as
workflow artefacts [8]. The `quality-gate` check must pass before a change can
merge into `main`.

Earlier in the project, we deliberately introduced a failing test in PR #39
to check whether the quality gate would block a merge. One of the 83 tests
in that run failed as intended. After we removed it, the pipeline passed
again. All 89 tests passed in the later build recorded in PR #46.

## 5. Performance Evidence

We measured how long it took to order pending songs and how long it took to
retrieve the complete queue. We used fixed sets of 100, 1,000 and 5,000
requests from 50 people. For each version, we ran two separate JVM processes
on Windows 11 with JDK 17.0.21.1. Each process ran 100 warm-up iterations
before we collected 200 samples. We saved the raw samples and environment
details in `benchmarks/queue/2026-12-13/`.

The table shows the median time for each run with 5,000 pending requests.

| Operation | Baseline medians (ms) | Optimised medians (ms) |
| --- | --- | --- |
| Ordering | 1.0709, 1.0216 | 0.8566, 0.9240 |
| Complete queue query | 20.8251, 20.6213 | 20.2641, 19.9734 |

We found that the queue code sorted the same pending requests twice. Reusing
the sorted list reduced the median ordering time in both runs. The
request-order hashes matched across all four runs, so the change preserved the
playback order in every case we measured.

The complete query also includes SQLite reads and object construction. Its
median improved by about 3%, and the 95th percentile did not improve
consistently. We ran both versions on one development machine
without controlling background activity. Two runs per version give us too
little evidence to establish statistical significance or predict performance
under production load.

## 6. Team Process

How could we give everyone a fair turn? How could we tell whether the service
kept its place after a restart? We used those questions to connect the API
design and implementation with the tests we ran and the scenarios we chose for
the demonstration.

WangZhenyang led the planning and coordinated our day-to-day work. We agreed
on the API contract early so that WangBoyi could work on the service and
SQLite storage, WangZhenyang on the queue, and YangYawen on the CLI and
delivery pipeline. We used daily check-ins to work out which tasks depended on
one another and what each of us needed to do next.

We tracked tasks through GitHub Issues and the project board, worked on
short-lived branches and reviewed each other's pull requests. We recorded
project milestones in `docs/project-log.md`. Our reviews were especially
useful when two parts of the application had to agree on what a result meant.

In PR #28, we found that the API omitted `playedOrder: null` from newly
created requests and did not map storage failures to the agreed `503` and
`500` responses. We corrected both issues and added regression tests before
merging.

In PR #34, we found that the CLI treated `409 QUEUE_EMPTY` as a successful
empty listing. We changed the client to report `QUEUE_EMPTY` and exit with
code 1. Finishing the last song still succeeds because the service returns
`200` with `currentRequest` set to `null`.

In PR #44, we revised the restart check so that we could tell whether the
service had restored the active round. We submitted `L1` and `L2` for Lin,
then `Z1` for Zhou. Once `L1` started, we restarted the service. It kept `L1`
playing and put `Z1` ahead of `L2`, as promised. Rebuilding the round from
pending requests would have put `L2` first.

We protect `main` by requiring a pull request, approval from another member,
resolution of all review conversations, a passing strict `quality-gate` check
and a linear history. We block direct pushes and force-pushes.

## 7. Release and Reproducibility

We plan to tag the reviewed commit as `v1.0.0` for submission. Pushing the
tag will start the release workflow.

1. Read the version from the tag.
2. Run a clean build, tests and Detekt analysis, then package the application.
3. Produce `dorm-jukebox-1.0.0.jar`, `RUNNING.md` and `SHA256SUMS`.
4. Verify the same artefact on Linux and Windows outside the source checkout.
5. Start the packaged API with a fresh SQLite database and check requests,
   queue order, cancellation and restart behaviour.
6. Publish the verified files and automatically generated change notes.

PR #46 records this SHA-256 for the candidate build of `dorm-jukebox-1.0.0.jar`.

```text
54c4c2e87ddd48bdf82768a681645d731cac07d64150da07e51226693c1de6eb
```

We rehearsed the workflow with `v0.1.0-alpha.1`. The `v1.0.0` release is still
pending. After publication, we will check the tag against the reviewed commit,
verify the downloaded JAR against `SHA256SUMS`, compare its digest with the
candidate above and run it outside the checkout using `RUNNING.md`.

## 8. Individual Contribution Statements

### Member A - WangBoyi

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

Peer review of my first API revision identified a missing null field and
incomplete database-error mapping. I corrected
both and added regression coverage before the change was merged.

### Member B - WangZhenyang (Team Leader)

As team leader, I planned the project from the initial design through to the
final demonstration. I used the coursework brief to decide what each stage
would cover, from defining the API and building the queue to testing the
integrated application, measuring performance and preparing the release. I
broke that plan down into tasks and assigned them across the team.

Much of my day-to-day coordination happened outside GitHub. I checked in with
each teammate daily to find out what they had finished and where they needed
help. I followed up on outstanding tasks, adjusted assignments as priorities
changed and brought people together when a decision affected more than one
part of the application.

For example, I raised a question about what should happen if someone cancelled
their only pending song and requested another during the same round. Saving
the names and the next turn alone would let the new song slip into the current
round after a restart. I proposed saving the highest request number at the
start of the round so that we could apply the same rule before and after a
restart.

In PRs #32, #36 and #41, I implemented fair rotation and the endpoints for
viewing the queue and advancing playback. Each resident gets one turn per
round. New requests wait for the next round, and the service skips anyone with
no eligible songs left. I made sure the service saves playback changes and the
position in the round in a single transaction. I also wrote tests for
case-sensitive nicknames, empty queues and recovery after a restart.

I reviewed changes to the API, persistence layer, CLI, CI pipeline, coverage
reports and acceptance checks, as well as the draft report. In PR #44, I
spotted that the original restart check could pass even if the service had
lost its place. I asked the team to try the sequence described in Section 6,
which would produce a different result if the service rebuilt the queue.

I ran the benchmarks in Section 5 and removed a redundant sort in PR #43. I
recorded the environment, raw timings and results so that others could repeat
the comparison. My measurements covered two local JVM runs per version and did
not test concurrent clients.

### Member C - YangYawen

I implemented argument parsing and dispatch for the `add`, `list`, `remove`
and `next` commands. I connected the CLI to the HTTP service and updated it
to use the same queue response models as the API.

I contributed the Gradle CI workflow, Detekt integration, downloadable
diagnostic reports, release packaging and verification, and JaCoCo reporting.
I prepared demonstration and acceptance documentation, reviewed the fair-round
continuation change, and checked how the packaged CLI behaved after a service restart.

Relevant PRs include #21, #24, #25, #26, #27, #29, #30, #31, #33, #34,
#35, #37, #38, #40, #42, and #45. Review and gate-demonstration evidence
includes #36, #39, and #44. In PR #34, I corrected the way the CLI handled an empty queue after review.
I checked that finishing the last song and trying to advance an empty queue
produced the different exit codes described in Section 6.

## 9. Limitations

We designed the application for a single local service without authentication.
We have not tested horizontal scaling, concurrent client load or recovery from
power loss or a crash during a write. Our restart checks covered a normal stop
and restart. We limited the user interface to the command line to match the
coursework brief.

A useful next step would be to run several CLI clients against the same
service and measure how long `next` takes as the number of clients increases.
We would also check that no two calls start the same request. This would test
both the cost and the correctness of serialising queue updates.

## 10. Conclusion

We built a jukebox that gives each resident a turn and preserves the order of
an active round across a restart. One of the most useful lessons came from
testing that second requirement. Seeing the same queue before and after a
restart told us very little until we chose a sequence that would expose a lost
turn. We applied the same principle to delivery by deliberately testing a
failed quality gate and checking the packaged JAR outside the source checkout.

## AI Assistance Disclosure

### Member A - WangBoyi

I occasionally used AI as a second opinion while working on the REST API. I
found it useful for thinking through edge cases, especially when a response
could look reasonable in isolation but still cause problems for the client.

When deciding whether to use a suggestion, I went back to our API contract and
checked the JSON the service actually returned. For instance, a new request
has no play order yet, but the client still expects the `playedOrder` field to
be present with a value of `null`.

### Member B - WangZhenyang (Team Leader)

I used AI mainly to help me divide the work among the three of us, find and
fix bugs, and keep my code consistent with the project's coding conventions.
As team leader, I used its suggestions to weigh up different ways of splitting
the work. I made the final decisions about who would take on each task and
adjusted assignments as the project progressed.

AI also helped me draft code and test cases for the fair-rotation algorithm
and refine the English in this report. I take responsibility for the code and
explanations I contributed.

### Member C - YangYawen

I used AI a few times to help me think through how the CLI should handle
different responses from the service. It helped to consider each case from two
perspectives. What would someone see in the terminal, and how would a script
know whether the command had succeeded?

I checked suggestions against the command output and exit codes. With `next`,
for example, finishing the last song succeeds and returns 0. Running the same
command again when the queue is already empty reports `QUEUE_EMPTY` and
returns 1.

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
