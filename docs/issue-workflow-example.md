# Complete Issue Workflow Example: Issue #3

This example follows Issue #3 through the complete development process.

Issue #3 is:

```text
[A][API] Implement song request creation and input validation
```

The task belongs to member A and is currently ready to start.

## Preconditions

- The team repository has been cloned locally.
- The local `main` branch is clean and up to date.
- The project card for Issue #3 is under `Ready`.
- The team members have accepted their GitHub access invitations before review is required.

## Step 1: Read the acceptance criteria

Open Issue #3:

https://github.com/WaterCat9/dorm-jukebox-ca2/issues/3

Read the goal, acceptance criteria, status, milestone, owner, and comments. The Issue is the authoritative description of the task, not the project card.

## Step 2: Move the card to In progress

On the project board:

1. Find the card for Issue #3.
2. Drag it from `Ready` to `In progress`.
3. Open the Issue and replace `status:todo` with `status:in-progress`.

The board now shows that work has started.

## Step 3: Create a feature branch

From the local repository:

```powershell
git switch main
git pull --ff-only
git switch -c feat/a-song-request-api
```

Use one short-lived branch for the task.

## Step 4: Implement and test the task

Implement the request creation endpoint, validation, persistence call, and tests described by Issue #3.

Run the shared checks before committing:

```powershell
./gradlew test
./gradlew build
```

Do not mark acceptance criteria complete until the corresponding behaviour and tests exist.

## Step 5: Commit and push

Review the changes:

```powershell
git status
git diff
```

Commit and push:

```powershell
git add .
git commit -m "feat(api): implement song request creation"
git push -u origin feat/a-song-request-api
```

## Step 6: Open a Pull Request

GitHub normally displays a `Compare & pull request` button after the branch is pushed. If it does not:

1. Open the repository `Pull requests` page.
2. Click `New pull request`.
3. Set `base` to `main`.
4. Set `compare` to `feat/a-song-request-api`.
5. Click `Create pull request`.

For an incomplete change, create a Draft Pull Request and use:

```text
Related to #3
```

When the Pull Request is complete, use:

```text
Closes #3
```

Example description:

```text
## Change
Implement POST /api/requests, request validation, persistence, and contract tests.

## Verification
- ./gradlew test
- ./gradlew build

## Risk
Adds a new endpoint and a database table.

Closes #3
```

## Step 7: Request a reviewer

On the Pull Request page:

1. Find `Reviewers` in the right sidebar.
2. Click the settings gear.
3. Select another team member.
4. Click `Request review`.

The author cannot approve their own Pull Request. Another member must submit the approval.

## Step 8: Wait for CI

The Pull Request displays the CI checks. The required outcome is:

```text
All checks have passed
```

If a check fails:

1. Click `Details`.
2. Read the failing test or analysis message.
3. Fix the code locally.
4. Commit and push to the same branch.
5. Wait for the checks to run again.

Issue #11 will add the project CI workflow. Until Issue #11 is complete, the repository has review protection but does not yet have a required `quality-gate` check.

## Step 9: Respond to review

The reviewer opens `Files changed`, adds comments, selects `Review changes`, and chooses:

- `Approve` when the change is acceptable
- `Request changes` when a correction is required

When changes are requested:

```powershell
git add .
git commit -m "test(api): cover blank song title"
git push
```

Resolve every review conversation. Because stale approvals are dismissed, request another approval if a new push invalidates the previous one.

## Step 10: Move the card to In review

After the Pull Request is ready for review:

1. Move the Issue #3 card from `In progress` to `In review`.
2. Replace `status:in-progress` with `status:in-review`.
3. Check the acceptance boxes only when each condition is genuinely satisfied.

## Step 11: Merge

Merge only when:

- All acceptance criteria are complete.
- CI passes.
- At least one other member has approved.
- All conversations are resolved.
- `main` has no conflict with the feature branch.

Click:

```text
Squash and merge
```

Confirm the squash commit.

Because the description contains `Closes #3`, merging closes Issue #3 automatically.

## Step 12: Confirm completion

Check that:

- The Pull Request is marked `Merged`.
- Issue #3 is closed.
- The project card is under `Done`.
- The work is present on `main`.

If the card did not move automatically, move it to `Done` manually.

## Step 13: Update the local repository

```powershell
git switch main
git pull --ff-only
git branch -d feat/a-song-request-api
```

## Step 14: Record weekly progress

Post a short update in Issue #17:

```text
Member: A

Completed:
- Implemented and merged song request creation
- Covered validation and persistence with tests

In progress:
- Preparing cancellation support

Blocked:
- None

Next:
- Complete cancellation and persistence integration tests
```

## Final result

The complete lifecycle is:

```text
Ready -> In progress -> In review -> Done
```

The repository provides the code and review evidence. Issue #3 provides the requirements and acceptance evidence. The project board provides the visible status.
