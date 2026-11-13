# CI layout

`.github/workflows/ci.yml` runs on every push to `master`/`main` and on every pull request. One run per ref is in flight at a time (a new pull-request push cancels the older run; pushes to `master`/`main` are not cancelled). The Gradle JVM runs with `-Xmx4g` and no daemon (`GRADLE_OPTS`).

## Scala matrix

The `matrix` job reads `kettleScalaLtsVersion` and `kettleScalaLatestVersion` from `gradle.properties` and emits the list of Scala 3 versions (a single version when they are equal, two otherwise). Every other job fans out over that list, so each job below exists once per Scala version. Nothing in the workflow hard-codes a Kotlin or Scala version.

## Jobs

`lint` and `build` start as soon as `matrix` finishes. `build` compiles every module and test class once; `test-kt`, `test-plugin`, `test-rest`, `test-gradle-plugin` and `showcase` wait for it (`needs: build`) and then run concurrently, restoring the compile and build-cache entries that `build` saved on master/main instead of recompiling the same modules. On a pull request `build` does not save the cache, so the gate only orders the jobs there. If `build` fails, the dependent jobs are skipped and `collect-reports` fails on the missing reports.

| job | what it runs | cache role |
|-----|--------------|------------|
| `matrix` | generates the Scala version list | none |
| `lint` | the guard steps: no Kotlin or Scala version literal outside `gradle.properties`, `COMPATIBILITY.md` lists every tested version, the requested Scala 3 version and the requested Kotlin version are actually resolved (Gradle dependency reports); plus `Kotlin style (ktlint)`: `./gradlew ktlintCheck`, Kotlin sources checked against `.editorconfig`, run in the first leg of the lint matrix only, not per leg. No tests. | read-only |
| `build` | `./gradlew assemble testClasses` plus `testKt19Classes` to `testKt24Classes` of `:kettle-compiler-plugin`, `--continue`. A fast compile signal; no tests run. | writer on `master`/`main` |
| `test-kt` | one leg per frozen Kotlin line (19 to 24): `./gradlew :kettle-compiler-plugin:testKt<N> --continue`. Runs the compiler-plugin suite against that older Kotlin compiler; CI-only, not part of `check`. Uploads `reports-test-kt<N>-scala-<ver>`. | read-only |
| `test-plugin` | `./gradlew :kettle-compiler-plugin:test --continue`: the compiler-plugin suite on the default Kotlin line, the longest single task, alone on its runner. Uploads `reports-test-plugin-scala-<ver>`. | writer on `master`/`main` |
| `test-rest` | `./gradlew build --continue -x :kettle-compiler-plugin:test -x :kettle-gradle-plugin:test`: assemble plus every other module's `test` and `check` on the default Kotlin line. Uploads `reports-test-rest-scala-<ver>`. | writer on `master`/`main` |
| `test-gradle-plugin` | `./gradlew :kettle-gradle-plugin:test --continue`: the sbt/Mill spike tests, the longest single task on a cold run (about 13 minutes of summed test time). Uploads `reports-test-gradle-plugin-scala-<ver>`. | writer on `master`/`main` |
| `showcase` | publishes the plugin modules to the job-local test repository (`build/kettle-test-repo`), then builds `examples/feature-showcase/kotlin-lib` and runs the Scala consumer with `scala-cli`. Uploads nothing. | read-only |
| `collect-reports` | waits for `test-plugin`, `test-rest`, `test-gradle-plugin` and `test-kt` (runs even if they failed), merges all `reports-*-scala-<ver>` artifacts and re-uploads them as `test-reports-scala-<ver>`. | none |

Every Gradle test invocation passes `--continue` (one failing module does not hide the others) and `-PscalaTestVersion=<ver>`.

Setup-gradle caching: a job restores the cache through restore keys that fall back from the job to the workflow level, so read-only jobs restore what the writer jobs saved on `master`/`main`. `test-plugin`, `test-rest` and `test-gradle-plugin` each write because each is the sole executor of its task set, so no two jobs save the same entries. On pull requests no job writes the cache.

## The report artifact contract

`collect-reports` produces the artifact `test-reports-scala-<ver>` with the layout `<module>/build/reports/tests/<task>/...` (for example `kettle-compiler-plugin/build/reports/tests/test` and `kettle-compiler-plugin/build/reports/tests/testKt21`). It is the same name and layout the single-job workflow used to upload, and local analysis scripts that download it with `gh run download` (for example scripts that render the case list from the HTML reports) depend on it. The uploads come in four path-disjoint families, so the merge is lossless: `reports-test-plugin-scala-<ver>` (only `kettle-compiler-plugin/build/reports/tests/test`), `reports-test-gradle-plugin-scala-<ver>` (only `kettle-gradle-plugin/build/reports/tests/test`), `reports-test-rest-scala-<ver>` (every other module's `test` reports; the plugin's and the gradle plugin's `test` tasks are excluded there) and `reports-test-kt<N>-scala-<ver>` (the plugin's `testKt<N>` dirs). The job fails if `kettle-compiler-plugin/build/reports/tests/test` (from `test-plugin`) or `kettle-testkit/build/reports/tests/test` (from `test-rest`) is missing after the merge, so a lost module prefix is loud. Do not upload any other artifact under that name: `upload-artifact@v4` cannot hold two artifacts with one name, which is why the per-job uploads use the `reports-<job>-scala-<ver>` names.

## Adding a task

A Gradle task that runs tests belongs in exactly one job: either `test-rest` (through `build`/`check`), `test-plugin` (the compiler-plugin default-line `test` task) or its own leg like `test-kt`. If it produces test reports, upload them from that job as `reports-<something>-scala-<ver>` so `collect-reports` picks them up; a task that runs in two jobs is paid for twice.

## Kotlin style (ktlint)

`./gradlew ktlintCheck` checks Kotlin style and `./gradlew ktlintFormat` rewrites sources in place. Neither is part of `check` (that would run ktlint in every Scala leg of `test-rest`); the `lint` job is the only CI caller. Both need only the pinned ktlint jar from Maven Central (version in `gradle/libs.versions.toml`, task classes in `buildSrc/src/main/kotlin/KettleKtlint.kt`). `.editorconfig` is the single rule source.

Scope: tracked `.kt` files under module and `buildSrc` sources and `examples`. Excluded:

- `src/test/resources` fixture sources: they are compiler input, tests compare against `expected.*` files beside them.
- the vendored arrow trees and `*.gradle.kts`, disabled in `.editorconfig`.
- the files in `config/ktlint/unparseable.txt`: ktlint cannot parse them because of Kotlin 2.5 experimental syntax (name-based destructuring, collection-literal destructuring, `companion { }` blocks). `ktlintCheck` prints the count on every run and fails when a listed file starts parsing or an unlisted file stops parsing; refresh the list with `./gradlew ktlintUnparseableList`.

Scala sources are not formatted: `.scalafmt.conf` is run by nothing.

Suppression policy: use `@Suppress("ktlint:standard:<rule>")` on the narrowest declaration. Never disable a rule in `.editorconfig` to reduce counts.

### Known baseline

`config/ktlint/baseline.xml` records 17 violations that existed when the check was wired: the `filename` rule on the two `RegistrarCompat.kt` files (one per compat source set, the name is shared on purpose) and 15 findings in `kettle-compiler-plugin/src/testFixtures/.../LookupMatchers.kt`. They are baselined instead of fixed because the files were out of scope for the formatting work. Entries are keyed by file, line, column and rule, so editing a baselined line needs `./gradlew ktlintBaseline`; fixing a file means deleting its entries (or regenerating) in the same change.

### IDE

`.idea` is not tracked, so nothing can be committed there. `.editorconfig` carries `ktlint_official` and the `ij_kotlin_*` keys IntelliJ honours. IntelliJ's own Kotlin formatter with the `Default` code style is a different formatter from ktlint, so turn Kotlin format-on-save and reformat-on-commit off, or format with the ktlint plugin's action or `./gradlew ktlintFormat`. This guidance was not verified in an IDE.
