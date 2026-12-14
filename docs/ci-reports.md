# CI reports

The CI workflow runs Gradle build, tests, and Detekt in the `quality-gate` job. Gradle's `--continue` option lets independent tasks finish after another task fails. Failed checks still fail the build; the workflow does not use `continue-on-error`.

## Download a report

1. Open the repository's **Actions** tab and select the relevant **CI** run.
2. Confirm its branch and commit match the change being reviewed.
3. In the run's **Artifacts** section, download `quality-reports-RUN_ID-RUN_ATTEMPT`.
4. Extract the complete archive before opening an HTML report so its styles and scripts remain available.

Reports are retained for 14 days, subject to repository/organization retention limits. Each workflow attempt has its own artifact name, so retries remain distinguishable. GitHub may require sign-in and repository access to download artifacts.

## Contents

Paths below are relative to the extracted artifact, whose common source root is `build/`:

| Path | Purpose |
| --- | --- |
| `reports/tests/test/index.html` | Gradle test summary and individual test results |
| `test-results/test/TEST-*.xml` | JUnit XML with test failures and error details |
| `reports/detekt/` | Detekt's generated HTML, XML, SARIF, and text reports |
| `reports/jacoco/test/html/index.html` | JaCoCo coverage report for browsing |
| `reports/jacoco/test/jacocoTestReport.xml` | JaCoCo coverage counters in XML format |

The upload step uses `always()` so it attempts to preserve existing reports even after build/check failures. Early setup or compilation failures can leave some or all report paths absent. No files produces an upload warning; it does not hide the original failure. A runner interruption or job timeout can prevent upload entirely. Consult the workflow logs if the artifact or a report is missing.

These artifacts contain generated diagnostics rather than an executable release. Tagged release assets are handled separately by the [release workflow](releasing.md).

## Local verification

From the repository root with Java 17:

```powershell
.\gradlew.bat clean build --continue --console=plain
```

Local reports are written to `build/reports/tests/test/`, `build/test-results/test/`, and `build/reports/detekt/`. The upload itself runs only in GitHub Actions. After pushing this change, check the CI run's artifact to confirm the download and extracted paths.
