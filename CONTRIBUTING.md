# Team collaboration workflow

GitHub is the source of truth for tasks, code, decisions, and progress. Chat applications are used for reminders; conclusions must be recorded in an Issue or Pull Request.

## Issues

Every piece of work starts with an Issue. Each Issue must identify an owner, a goal, acceptance criteria, and a milestone.

Maintain status with labels:

- `status:todo`: Not started
- `status:in-progress`: In progress
- `status:in-review`: Pull Request awaiting review
- `status:blocked`: A specific blocker prevents progress
- `status:done`: Merged and accepted

Each task has one primary owner. When several members need to collaborate, list the supporting scope in the Issue instead of assigning several vague owners.

## Branches

Create a short-lived branch from the latest `main`:

```powershell
git switch main
git pull --ff-only
git switch -c feat/a-song-request-api
```

Naming conventions:

```text
feat/a-song-request-api
feat/b-fair-queue
feat/c-cli-client
test/a-persistence
ci/c-quality-gate
docs/api-contract
fix/queue-empty-state
```

## Pull Requests

Every PR description must contain:

```markdown
## Change
Describe what was implemented.

## Verification
List the build, test, and analysis commands that were run.

## Risk
State whether status codes, the database schema, or shared models changed.

Closes #3
```

Run the shared check before requesting review:

```powershell
./gradlew build
```

A PR may be merged only when:

- At least one other member has approved it
- The CI quality gate has passed
- All review conversations have been resolved
- The branch has been synchronised with `main`
- Squash Merge is used, and the commit message describes the user-visible change

## API changes

A maintains the API paths, fields, status codes, and error format. B and C must confirm breaking changes in the relevant Issue. Update `docs/api-contract.md` in the same change; do not modify code and leave the contract stale.

## Progress updates

Update an Issue or Draft PR daily. Do not rely on verbal status reports.

- Start work: add `status:in-progress` and remove `status:todo`
- Open a Draft PR: add `status:in-review`
- Discover a problem: include reproduction steps, error output, and the required assistance
- Complete and merge work: close the Issue and add `status:done`
- Every week: record completed work, decisions, blockers, and next steps in a comment

## Milestones

```text
M1 Freeze API contract
M2 Service and persistence
M3 Queue and CLI integration
M4 CI/CD quality gate
M5 Versioned release and report
```

M1 is the current critical path. Until the contract is frozen, B can implement the algorithm with test data and C can use the contract examples to build the CLI. Neither member needs to wait for the complete service implementation.

## Submission checks

The repository must not contain:

- SQLite database files
- `build/`, `.gradle/`, or local IDE configuration
- API keys, access tokens, or `.env` files
- Build outputs, temporary PDF render files, or downloaded packages
