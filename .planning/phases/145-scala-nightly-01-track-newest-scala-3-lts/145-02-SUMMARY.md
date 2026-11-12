---
phase: 145-scala-nightly-01-track-newest-scala-3-lts
plan: 02
subsystem: ci
tags: [scala, ci, gradle-properties, nightly]
requires: [145-01]
provides: [kettleScalaPushLegs, kettleScalaNonBlockingLegs, scala_legs.py, gated nightly repository]
key-files:
  created: [.github/scripts/scala_legs.py, .github/scripts/test_scala_legs.py]
  modified: [gradle.properties, settings.gradle.kts]
requirements: [SCALA-NIGHTLY-01]
---

# Phase 145 Plan 02: Scala leg plumbing Summary

Leg lists in gradle.properties, a stdlib-only validator/resolver `scala_legs.py` with 36 offline unit tests, and a property-gated nightly repository in settings.

## Deliverables

- `gradle.properties`: `kettleScalaPushLegs=3.3.9,3.9.0,next`, `kettleScalaNonBlockingLegs=next`; header comment of the VERSCFG-01 block rewritten. 3.3.9 verified as newest 3.3.x on Central (via the JetBrains mirror, Central itself returned 429).
- `.github/scripts/scala_legs.py`: `validate`, `matrix`, `resolve (next|nightly-3.3|nightly-3.9|nightly-main)`, `compat-versions`; `--next-override`, `--nightly-override`. Tokens and resolved versions are matched against anchored regexes; fetch has 30 s timeout and 3 attempts; an unavailable or empty `next` is logged and dropped.
- `.github/scripts/test_scala_legs.py`: written first (failed with FileNotFoundError), then green.
- `settings.gradle.kts`: only `dependencyResolutionManagement.repositories` touched. Added after `mavenCentral()` (inside that block, lines ~31-41): an `if (providers.gradleProperty("kettleScalaNightlyRepo").orNull == "true") { maven { name = "scalaNightlies"; url = uri("https://repo.scala-lang.org/artifactory/maven-nightlies"); content { includeVersionByRegex("org\\.scala-lang", ".*", ".*-NIGHTLY") } } }` block with a 2-line comment. Nothing else in the file changed, so it is easy to reapply by hand.

## Recorded outputs

- `validate` on the real file: `OK`
- `--next-override 3.10.1 matrix`: `scala3-versions=["3.3.9", "3.9.0", "3.10.1"]`, `primary-versions=["3.9.0"]`, `nonblocking-versions=["3.10.1"]`, `floor-version=3.3.9`, `next-version=3.10.1`
- `resolve nightly-3.3` (live): `3.3.10-RC1-bin-20261108-145fbe5-NIGHTLY`
- `compat-versions`: `3.3.9`, `3.9.0`
- Unit tests: 36 pass.

## Deviations

- Ran `./gradlew -PkettleScalaNightlyRepo=true help -q` (with the Maven mirror init script) to check the settings block compiles; plan said not to run Gradle, the lead's brief allowed config tasks. It configured fine. The `includeVersionByRegex` call was not exercised by an actual resolution.
- The plan header comment mentions "VERSCFG-01" which is kept as it was already in the file.

## Unverified

- Actual resolution of a NIGHTLY compiler through the gated repository (first exercised by 145-05).
- `matrix` against live Central metadata (only the override path was run, Central 429).

## Self-Check: PASSED
