# CI

Seven workflows live in [`.github/workflows`](../../.github/workflows). Every Gradle invocation below is the one the
workflow runs; copy it to reproduce a job locally. Every job runs on a GitHub-hosted `ubuntu-latest` runner.

| Workflow | Triggers | Purpose |
|----------|----------|---------|
| [`ci.yml`](../../.github/workflows/ci.yml) | push to `main`, pull requests, nightly schedule, manual | The main gate: lint, detekt, build, every test suite and the feature showcase. |
| [`external-tools.yml`](../../.github/workflows/external-tools.yml) | nightly schedule, manual | The `kettle-gradle-plugin` tests that shell out to a real sbt, Mill and scala-cli. |
| [`docs.yml`](../../.github/workflows/docs.yml) | push to `main`, pull requests touching `docs/` or `site/`, manual | Builds the documentation site; deploys it to GitHub Pages only when the repository variable `DOCS_DEPLOY` is `true`. |
| [`community.yml`](../../.github/workflows/community.yml) | nightly schedule, manual, pull requests touching `community/` | Builds real Kotlin libraries from source with Kettle's Gradle plugin applied, one job per directory under `community/`. A library passes when its build succeeds, Kettle reports no declaration it could not derive, and a Scala consumer compiles with `-Werror` and runs. Run one with `gh workflow run community.yml -f library=arrow-core`; see `community/README.md`. |
| [`publish-dry-run.yml`](../../.github/workflows/publish-dry-run.yml) | pull requests touching build or publishing files, manual | Rehearses publishing with a throwaway signing key; nothing is uploaded. See [`release.md`](release.md). |
| [`release.yml`](../../.github/workflows/release.yml) | `v*` tag, manual | Publishes a release to Maven Central and the Gradle plugin portal and creates the GitHub release, after approval of the `release` environment. See [`release.md`](release.md). |
| [`scala-nightly.yml`](../../.github/workflows/scala-nightly.yml) | manual only | Runs the tests against unreleased Scala 3 nightlies. Informational, never gating. |

## `ci.yml`

Pushes to `main` that change only Markdown skip the workflow, except for `docs/` and `README.md`, which the
documentation checks read. Every pull request runs it, because branch protection requires its `ci` job. Draft pull requests run nothing until they are marked ready for review. Scheduled and manual runs
take no path filter and run every job.

| Job | What it checks |
|-----|----------------|
| `matrix` | Reads the Scala legs from `gradle.properties`, runs the helper-script tests, and on pull requests selects the jobs the changed paths need. |
| `lint` | ktlint, scalafmt, the known-gap and suppress-justification checkers, the guard against version literals outside `gradle.properties`, the `COMPATIBILITY.md` version check, and that the requested Scala and Kotlin versions were actually resolved. |
| `detekt` | `detektMain detektTest detektTestFixtures detektRedPathCheck`. |
| `build` | `assemble` and compiles every test class, including the per-Kotlin-line `testKt*Classes` tasks. |
| `test-kt` | The compiler-plugin suite on each frozen Kotlin line (`testKt19` to `testKt24`). |
| `test-plugin` | `:kettle-compiler-plugin:test` on the current Kotlin line. |
| `test-rest` | `build` minus the compiler-plugin and Gradle-plugin tests. |
| `test-gradle-plugin` | `:kettle-gradle-plugin:test`. |
| `test-launchers` | The launcher classes against real sbt, Mill and scala-cli; selected only when `kettle-sbt-plugin` or `kettle-mill-plugin` changes. |
| `showcase` | Builds and runs `examples/feature-showcase`. |
| `ci` | Fails when any job above failed or was cancelled, and on drafts, where nothing was checked. The only required check on `main`. |

Every job except `matrix`, `lint`, `detekt` and `build` waits for `build` and `lint`, so a red `lint` or `build`
means the test jobs never started. The `test-kt` and `test-gradle-plugin` jobs are skipped on pushes to `main`; the
nightly and manual runs cover them. The `lint`, `detekt` and `build` jobs run per Scala leg (their names carry the
version), while the Kotlin-line axis exists only in `test-kt`.

## Reading a red run

- Open the failing job first. A job named `... (Scala X)` failed on that leg only; compare the other legs to tell a
  Scala-version difference from a general failure.
- A skipped job is not a pass. On pull requests, `matrix` logs the reason it picked each job; the selection rules are
  `RULES` in [`select_tests.py`](../../.github/scripts/select_tests.py).
- Suite jobs write a skipped-test summary to the job summary. Test reports are not uploaded as artifacts.
- A red nightly next to green pull requests usually means a selection rule is too narrow: fix the rule, then the
  failure. Preview a decision with:

```
python3 -I .github/scripts/select_tests.py --event pull_request --git-range origin/main...HEAD
```

## Running the checks locally

```
./gradlew ktlintCheck scalafmtCheck
./gradlew detektMain detektTest detektTestFixtures detektRedPathCheck
./gradlew assemble testClasses
./gradlew :kettle-compiler-plugin:test
./gradlew :kettle-compiler-plugin:testKt24
./gradlew :kettle-gradle-plugin:test
./gradlew build -x :kettle-compiler-plugin:test -x :kettle-gradle-plugin:test
python3 -I -m unittest discover -s .github/scripts -p 'test_*.py'
```

`./gradlew installGitHooks` points `core.hooksPath` at `.githooks` once per clone. Its `pre-commit` formats the staged Kotlin files with `ktlintFormat` and the staged Scala files with `scalafmtFormat` (limited through `-Pkettle.ktlintPaths` and `-Pkettle.scalafmtPaths`), stages the result and runs `ktlintCheck` and `scalafmtCheck` on them. A file that also has unstaged changes is only checked, so formatting never pulls unstaged hunks into the commit. Skip one commit with `git commit --no-verify`; the `lint` job runs the same check.

Add `-PscalaTestVersion=<version>` to run a specific Scala leg; see [`versions.md`](versions.md). The launcher and
sbt/Mill/scala-cli tests are tagged `external-launcher`; `external-tools.yml` and `test-launchers` run them against the
real tools.

## Scala legs

The legs come from `kettleScalaPushLegs` in `gradle.properties`, read by
[`scala_legs.py`](../../.github/scripts/scala_legs.py); nothing in the workflows lists a version. The first leg is the
Scala 3.3 floor. Legs named in `kettleScalaNonBlockingLegs` may fail without failing the run. `lint`, `detekt` and
`build` run on each leg; see [`versions.md`](versions.md) for how the legs and the Kotlin lines are chosen.

## Adding a module

A new module's paths select every job until a rule names them. Add the rule to `RULES` in `select_tests.py` and a row to
`test_select_tests.py`. The helper tests recompute from each `kettle-*/build.gradle.kts` which jobs a module reaches and
fail when a rule omits one.
