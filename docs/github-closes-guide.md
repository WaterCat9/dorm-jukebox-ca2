# Understanding `Closes #N` in GitHub Pull Requests

`Closes #N` connects a Pull Request to an Issue and closes that Issue when the Pull Request is merged.

The word `Closes` is a GitHub keyword. The `#N` part is the Issue number. For example, `Closes #3` refers to Issue #3 in the same repository.

## Where to write it

Write it as plain text in the Pull Request description:

```text
Closes #3
```

Do not place it inside backticks or a code block in the real Pull Request. GitHub does not process the keyword when it is formatted as code.

The Pull Request title does not need the keyword. The safest location is the description.

## When the Issue closes

Opening the Pull Request does not close the Issue.

If the Pull Request is closed without merging, the Issue remains open.

When the Pull Request is merged into the default branch (`main`), GitHub closes the linked Issue automatically.

## The normal flow

1. Create a branch for the Issue.
2. Commit the implementation.
3. Push the branch.
4. Open a Pull Request.
5. Add `Closes #3` to the description when the Pull Request is the change that completes Issue #3.
6. Obtain the required review and pass CI.
7. Merge the Pull Request.
8. Confirm that the Issue is closed and the project card moves to `Done`.

## Partial work

Use `Closes #N` only when the Pull Request completes the whole Issue.

When an Issue needs several Pull Requests, use a normal reference for the earlier work:

```text
Related to #3
```

The final Pull Request, which completes all acceptance criteria, uses:

```text
Closes #3
```

This prevents the Issue from closing before the task is actually complete.

## Closing more than one Issue

Use one keyword line for each Issue:

```text
Closes #3
Closes #6
```

Use this only when one Pull Request genuinely completes both Issues.

## Editing the keyword later

A Pull Request can start with:

```text
Related to #3
```

After all work is complete, edit the Pull Request description and replace it with:

```text
Closes #3
```

On GitHub:

1. Open the Pull Request.
2. Click the `...` menu at the top-right of the description.
3. Select `Edit`.
4. Change the keyword.
5. Save the description.

## Common mistakes

- Writing `Closes 3` without the `#` symbol
- Writing the keyword inside a code block
- Using `Closes` when the Pull Request only completes part of the Issue
- Expecting the Issue to close when the Pull Request is opened
- Forgetting to confirm the Issue actually closed after merging
- Writing the wrong Issue number

## Completion checklist

- [ ] All acceptance criteria in the Issue are complete
- [ ] Tests pass
- [ ] Required CI checks pass
- [ ] Another member has approved the Pull Request
- [ ] The Pull Request description contains `Closes #N`
- [ ] The Pull Request is merged
- [ ] The Issue is closed
- [ ] The project card is in `Done`
