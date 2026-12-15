# Tagged releases

Issue #12 tracks the release workflow and its end-to-end acceptance evidence.
The limited `v0.1.0-alpha.1` release exercised the complete pipeline before the
final queue implementation. `v1.0.0` is the submission release.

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

The final release must start from the tested commit on `main`. The report,
repository URL, and submitted release must all identify `v1.0.0`. Do not move or
reuse the tag after publication.

The maintainer chooses a new unused version, checks out the intended main commit, creates an annotated tag, and pushes only that tag. Pushing the tag is the publishing action; merging the workflow or running workflow_dispatch does not publish a release. This implementation work does not create or push any tag.

Before submission, record the tag and commit, the successful Release workflow
run, the release asset checksums, and the verified Linux and Windows jobs. The
release workflow runs the packaged API and checks the same artefact outside the
source checkout before publishing it.

If a publication fails after creating a draft, inspect the draft and assets before retrying. The workflow does not overwrite an existing release or use --clobber. Review the draft manually rather than deleting published assets automatically.

## Notes and checksums

.github/release.yml groups merged Pull Requests by area labels; the fallback category keeps unlabeled changes. GitHub-generated notes contain links to Pull Requests, whose descriptions reference their Issues. RUNNING.md is prepended to the generated notes and is also uploaded as a checksummed asset. Keep the runtime instructions and any known limitations current for each tag.

SHA256SUMS covers the JAR and RUNNING.md. The verification script rejects missing/duplicate/unexpected checksum entries, detects tampering, and checks actual process exits (0 for help, 2 for invalid usage).

The script tests also reject invalid versions, modified assets, and missing or duplicate checksum entries.

`verify-release.ps1` invokes `verify-packaged-api.ps1` only after checksum and
CLI checks pass. The API helper uses Java from PATH, reads the verified JAR from
the temporary directory, bounds startup to 20 seconds and HTTP calls to 5
seconds, and does not retry state-changing requests. Its database path must be
fresh. Queue fairness and active-round restoration also have separate automated
tests and packaged CLI acceptance evidence in `docs/acceptance.md`.
