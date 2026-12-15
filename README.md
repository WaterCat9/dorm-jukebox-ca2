# Dorm Jukebox

A CA2 team project built around a Kotlin service, a command-line client, and an automated delivery pipeline. The first release manages song titles, requester names, and play order. Fair rotation is the core domain rule.

## Current status

The application and delivery pipeline are complete and versioned as `v1.0.0`.
The final revision contains the REST service, SQLite persistence, fair queue,
CLI client, automated tests, static analysis, coverage, performance evidence,
and a tag-triggered release process.

- [Project board](https://github.com/WaterCat9/projects/1)
- [Progress overview](https://github.com/WaterCat9/dorm-jukebox-ca2/issues/17)
- [Issue tracker](https://github.com/WaterCat9/dorm-jukebox-ca2/issues)
- [Milestones](https://github.com/WaterCat9/dorm-jukebox-ca2/milestones)
- [API contract](docs/api-contract.md)
- [Contributing workflow](CONTRIBUTING.md)
- [Download CI reports](docs/ci-reports.md)
- [Run a release](docs/release-running.md)
- [Release workflow](docs/releasing.md)
- [Project record](docs/project-log.md)
- [Acceptance evidence](docs/acceptance.md)
- [Final report source](docs/final-report.md)

## Team responsibilities

| Member | Scope |
| --- | --- |
| A | REST service, song request and cancellation APIs, SQLite persistence, API contract, persistence tests, repository governance |
| B | Fair rotation algorithm, queue query and next-song APIs, performance measurement and optimisation |
| C | Kotlin CLI, integration tests, CI/CD, quality gate, tagged releases |

All three members contribute to integration, the final report, and the live demonstration.

## First-release scope

- Request a song by using a nickname
- View the pending queue
- Cancel a request that has not started playing
- Use the `next` command to simulate the end of a song
- Play one song per person in each rotation round
- Preserve each person's request order
- Restore the queue and rotation progress after a service restart

Fair rotation example: Lin requests `Lin 1`, `Lin 2`, and `Lin 3`; Zhou then requests `Zhou 1` and `Zhou 2`. The play order is:

```text
Lin 1 -> Zhou 1 -> Lin 2 -> Zhou 2 -> Lin 3
```

## Technology direction

The final technology choice depends on the team decision recorded in the API contract. The current proposal uses Kotlin, Ktor, SQLite, and the Gradle Wrapper. The CLI and REST service share request, response, and error models.

## Development

Read [CONTRIBUTING.md](CONTRIBUTING.md) before starting a task. All changes reach `main` through an Issue, a feature branch, a Pull Request, and review.

```powershell
git clone git@github.com:WaterCat9/dorm-jukebox-ca2.git
cd dorm-jukebox-ca2
git switch main
git pull --ff-only
```

## Demonstration and acceptance

- [Demonstration runbook](docs/demo.md)
- [Acceptance and evidence record](docs/acceptance.md)
