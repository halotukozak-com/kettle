# 145-05 task 3: first manual nightly run

## Run 1: 43420079078 (2026-11-13, master 81993000, `line=all`)

Conclusion `success`, every job green, and no test ran on any line. Read with `gh run view 43420079078 --log`.

| Line | Version resolved at run time | Gradle result |
|------|------------------------------|---------------|
| 3.3-nightly | 3.3.10-RC1-bin-20261112-b2ab811-NIGHTLY | BUILD FAILED in 9s |
| 3.9-nightly | 3.9.1-RC1-bin-20261113-54812e2-NIGHTLY | BUILD FAILED in 9s |
| 3-nightly (main) | 3.10.2-RC1-bin-20261113-2905165-NIGHTLY | BUILD FAILED in 12s |

What worked: the `resolve` job and the `fromJson` matrix (three versions resolved from repo.scala-lang.org).

What failed: Gradle could not resolve `org.scala-lang:scala3-library_3:<nightly>`. It asked Maven Central first, which
answered 429 (rate limit on the runner IP); Gradle stops at a non-404 answer, so it never asked the `scalaNightlies`
repository declared after Central in `settings.gradle.kts`.

Why it looked green: the Gradle step and the job both use `continue-on-error`, so the run cannot fail, and the summary
step printed no failing test because none ran.

## Fix (committed locally, not yet on master)

- `settings.gradle.kts`: `scalaNightlies` is declared before `mavenCentral()`, and Central excludes
  `org.scala-lang` `-NIGHTLY` versions, so Central is never asked for them.
- `scala-nightly.yml`: the summary step counts `TEST-*.xml` files and, when none exist, writes an `::error::` annotation
  and a `NO TESTS RAN` line in the step summary (the run still never gates).
- Checked locally: `./gradlew :kettle-runtime:dependencies --configuration compileClasspath
  -PscalaTestVersion=3.10.2-RC1-bin-20261113-2905165-NIGHTLY -PkettleScalaNightlyRepo=true` resolves
  `scala3-library_3` (BUILD SUCCESSFUL). Not checked locally: a full test run on a nightly.

## Status

Criterion 4 of phase 145 (a recorded real dispatch run) is NOT met yet: run 1 recorded a mechanism failure, not a suite
result. A second dispatch run after the fix is pending; record it here as Run 2.

## Run 2 (2026-11-13, run 43420728744, commit d19f5271, all three lines)

All four jobs concluded success (`continue-on-error`, so this is not a verdict on the suite). Unlike Run 1, tests ran:
Gradle resolved the nightly compilers and executed the suites; the `NO TESTS RAN` guard did not fire.

| Line | Result (per Gradle `tests completed` lines) |
|------|---------------------------------------------|
| nightly-main (3.10.x) | 852 / 13 failed; 474 / 6 failed; 88 / 23 failed; 986 / 3 failed |
| nightly-3.9 | 852 / 73 failed; 474 / 1 failed; 88 / 19 failed |
| nightly-3.3 | 88 / 19 failed (other modules not in grep output) |

The failures are real nightly findings, not mechanism faults; triaging them is what the nightly exists for and is
outside criterion 4. Criterion 4 (a recorded real dispatch run) is met by this run. Still open: the decision on making
the `next` push leg blocking, after several green runs.
