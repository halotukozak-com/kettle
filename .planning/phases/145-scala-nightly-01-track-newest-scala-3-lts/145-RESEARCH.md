# Phase 145 Research: SCALA-NIGHTLY-01 (single leg, newest Scala 3 LTS)

Researched 2026-11-10 at HEAD 1e94db79. No Gradle/sbt/tests were run.

## Findings

- Version plumbing: `gradle.properties` holds `kettleScalaLtsVersion=3.9.0` and `kettleScalaLatestVersion=3.9.0`.
  Consumers: root `build.gradle.kts` (L106-111, printResolvedVersions), `kettle-testkit`, `kettle-tasty-emitter`
  (Latest, overridable via `-PscalaTestVersion`), `kettle-runtime`, `kettle-coroutines-runtime` (Lts).
  `kettle-testkit/.../ScalaVersions.kt` reads the resolved value. `gradle/libs.versions.toml` pins `tastyQuery=1.9.0`
  (must read the TASTY version the oracle stamps, 28.9-0 for 3.9.0) and `tastyCore=3.8.4` (deliberately independent).
- CI: `.github/workflows/ci.yml` already generates the matrix from gradle.properties and collapses to ONE leg when
  LTS == Latest. So the single-leg state exists today; what is missing is (a) a guard that keeps it single
  (LTS must equal Latest, otherwise a future edit silently re-creates a two-leg matrix, which the user rejected),
  (b) removal of the now-meaningless matrix machinery/stagger step is optional and NOT done: it is the mechanism
  the "bump together" rule relies on, and removing it widens the diff without user value.
- Maven Central (scala3-compiler_3 maven-metadata.xml, checked 2026-11-10): newest release is 3.9.0; no 3.9.1.
  So the bump itself is not executable today. The phase delivers the guard, the corrected docs and a bump runbook;
  the bump is conditional.
- Stale statements to fix (grep): README.md L60-61 (two rows "LTS floor"/"latest"), L118, L136 ("both Scala 3 legs"),
  L143-144 and L174 (3.3.8 floor, `-PscalaTestVersion=3.3.8`), L157 ("both Scala 3 matrix legs");
  docs/FEATURE_PARITY.md L32, L47-48, L219; docs/tasty-version-target.md L14-22; docs/ARCHITECTURE.md L292 and
  docs/SUPPORT.md L230 (3.3.8 mentions; check whether they are historical measurements, keep those, fix claims).
  Note the TASTY emit target 28.3-0 is a separate, deliberate design choice (TastyVersionTarget.kt): do not change it.
- CI guard `Assert the compatibility table lists every tested version` greps docs/COMPATIBILITY.md for both keys'
  values; keep it satisfied.

## Decisions / assumptions

- Keep both property keys (user: "bumped together"); add a CI guard asserting equality instead of merging keys.
- No nightly leg, no nightly resolution, no new repositories in the build. Nightly research is one-off, written
  only into a planning doc, never into README/FEATURE_PARITY.

## Open questions

- Should the two keys eventually merge into one `kettleScalaVersion`? Out of scope (touches 6 build files).
