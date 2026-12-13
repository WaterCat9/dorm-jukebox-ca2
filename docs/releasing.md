# Tagged releases

Issue #12 tracks the release workflow and its end-to-end acceptance evidence. This change prepares the pipeline; a verified tag-triggered run and an actual published-asset check are still needed before the issue can close.

## Pipeline

- Relevant pull requests and manual workflow dispatches build verification artifacts without publishing a Release.
- Pushing a SemVer tag such as v1.0.0 or v1.0.0-rc.1 starts the publishing path. Tags must point to commits already in main history. Build metadata suffixes (+...) are not supported by this workflow.
- The build runs the existing tests and Detekt, then Shadow 9.2.2 packages application classes and runtime dependencies into an executable JAR. Service descriptors are merged, invalidated dependency signatures are omitted, and file order/timestamps are normalized.
- The workflow creates SHA256SUMS and version-specific RUNNING.md, then uploads one immutable workflow artifact.
- Separate Linux and Windows jobs download that same artifact, verify its checksums and bundled dependencies, and run it from a fresh temporary directory with no Gradle or source checkout on the process classpath.
- In that directory, verification also starts the packaged Ktor API on an ephemeral port with a fresh SQLite database. It checks Unicode/escaped input, create/cancel success, validation/not-found/conflict errors, and a full service-process restart that preserves a pending ID and the request-order counter. Both service processes are stopped before temporary files are removed.
- After both checks pass, a tag-only job creates a draft GitHub Release with the exact verified assets, generated change notes, and run instructions, then publishes it. Prerelease tags are marked as prereleases. Only that job receives contents: write.

Release assets are dorm-jukebox-VERSION.jar, SHA256SUMS, and RUNNING.md. GitHub-generated source ZIP/tar files are source snapshots, not executable release artifacts.

## Local verification

Use PowerShell 7, Java 17, and the Gradle wrapper:

~~~powershell
.\gradlew.bat clean build shadowJar "-PreleaseVersion=0.0.0-local" --console=plain
.\.github\scripts\prepare-release.ps1 -Version 0.0.0-local
.\.github\scripts\test-release.ps1 -ArtifactDirectory .\build\release
~~~

The project uses Shadow 9.2.2 because that line supports Gradle 8.14 and Java 17. Do not upgrade to a Shadow line requiring Gradle 9 without upgrading and validating the wrapper first.

## Publishing a version

First complete the functional acceptance criteria, merge and review the release workflow on main, and update docs/release-running.md to describe the functionality of the intended release. The executable now uses the HTTP adapter and supports the current real service's add/remove routes. Queue/next routes and complete real-service acceptance remain pending; do not describe this snapshot as a complete jukebox release. Stable tags should follow successful CLI/service integration.

The maintainer chooses a new unused version, checks out the intended main commit, creates an annotated tag, and pushes only that tag. Pushing the tag is the publishing action; merging the workflow or running workflow_dispatch does not publish a release. This implementation work does not create or push any tag.

Before closing #12, record the tag and commit, the successful Release workflow run, the release asset checksums, and a download/run check of the published JAR on a clean directory or separate machine. PR/local smoke checks alone are not a completed tag-triggered release acceptance run.

If a publication fails after creating a draft, inspect the draft and assets before retrying. The workflow does not overwrite an existing release or use --clobber. Review the draft manually rather than deleting published assets automatically.

## Notes and checksums

.github/release.yml groups merged Pull Requests by area labels; the fallback category keeps unlabeled changes. GitHub-generated notes contain links to Pull Requests, whose descriptions reference their Issues. RUNNING.md is prepended to the generated notes and is also uploaded as a checksummed asset. Keep the runtime instructions and any known limitations current for each tag.

SHA256SUMS covers the JAR and RUNNING.md. The verification script rejects missing/duplicate/unexpected checksum entries, detects tampering, and checks actual process exits (0 for help, 2 for invalid usage).

The script tests also reject invalid versions, modified assets, and missing or duplicate checksum entries.

`verify-release.ps1` invokes `verify-packaged-api.ps1` only after checksum and CLI checks pass. The API helper uses Java from PATH, reads the verified JAR from the temporary directory, bounds startup to 20 seconds and HTTP calls to 5 seconds, and does not retry state-changing requests. Its database path must be fresh. These checks cover the implemented request API; queue fairness, active-round restoration, full CLI integration, and an actual published release still require their separate acceptance evidence.
