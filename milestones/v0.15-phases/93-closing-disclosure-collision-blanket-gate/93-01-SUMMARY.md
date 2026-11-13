---
phase: 93-closing-disclosure-collision-blanket-gate
plan: 01
subsystem: milestone-closing-bookkeeping
tags: [disclosure-reconfirmation, collision-test, community-build, v0.15]
dependency-graph:
  requires: []
  provides:
    - "93-GATE-EVIDENCE.md Disclosure re-confirmation + Cross-library collision check sections (93-02 appends the rest)"
    - "AllLibrariesCollisionTest.kt (the milestone's single all-9-library cross-sweep collision check)"
  affects:
    - "COMMUNITY-13 (partially -- this plan supplies two of its three pieces; 93-02 ticks the requirement)"
tech-stack:
  added: []
  patterns:
    - "Flat JUnit collision test, no base class, four file-private helpers copied verbatim (classAndTastyEntries, packageFacadeDirectories, artifactKey, dedupeByHighestVersion)"
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt
  modified:
    - .planning/phases/93-closing-disclosure-collision-blanket-gate/93-GATE-EVIDENCE.md
decisions:
  - "Re-confirmed all 12 distinct gaps from Phases 90-92 are still disclosed in docs/FEATURE_PARITY.md at execution time (HEAD 548fbba0) -- zero restorations needed, docs/FEATURE_PARITY.md left untouched"
  - "AllLibrariesCollisionTest derives all 9 non-aborting locked libraries together (moshi-kotlin excluded by design) -- zero namespace collision found"
metrics:
  duration: "~35 minutes"
  completed: "2026-10-20"
---

# Phase 93 Plan 01: Disclosure Re-confirmation and Full Cross-Library Collision Check Summary

Re-confirmed at execution time that all 12 distinct engine gaps disclosed across Phases 90-92 are still
present in `docs/FEATURE_PARITY.md`, and built the milestone's single all-9-library collision check, which
found zero package-namespace collision across the full combined classpath.

## What Was Built

**Task 1 -- Disclosure re-confirmation.** Re-ran the 12-gap cross-reference from `93-RESEARCH.md` fresh
against `docs/FEATURE_PARITY.md`'s `## Known gaps and limitations found along the way` section, using
content search (`grep -F`) rather than the research file's own line-anchor numbers (which could have drifted).
All 12 gaps -- exposed-core's two compile failures, kotlinx-serialization-json's two unreachable members,
jackson-module-kotlin's reified-generics family, moshi-kotlin's whole-jar abort, kotlinx-collections-immutable's
unresolved-supertype member loss, kotlin-logging's `var`-assignment crash, kotlinx-html's three DSL-unreachable
reasons, koin-core's seven reified refusals plus the `KoinJavaComponent` static-only gap, the incidental
`ConsumerJarOracle.kotlinStdlibJar` infra gap, and the coroutines/datetime re-confirmation's one disclosed
`Instant.plus`/`minus` limitation -- were confirmed present, each cited by its own distinctive grep term and a
one-sentence paraphrase of where it lives in the doc. Zero restorations were needed, so
`docs/FEATURE_PARITY.md` was never touched by this plan. Recorded in `93-GATE-EVIDENCE.md`'s new
`## Disclosure re-confirmation` section with a `DISCLOSURE-RECONFIRMATION: CLEAN (12/12 already disclosed, 0
restored)` verdict line.

**Task 2 -- `AllLibrariesCollisionTest.kt`.** A new flat JUnit test (package `dev.kettle.testkit.consumer`,
no base class) that derives all 9 non-aborting locked libraries together on one shared classpath:
`exposed-core`, `kotlinx-serialization-json`, `jackson-module-kotlin`, `kotlinx-collections-immutable`,
`kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`, and `kotlinx-datetime`.
`moshi-kotlin` is deliberately excluded -- its headline jar aborts whole-jar derivation before
`DerivedJarAssembler.assemble` ever returns, already confirmed and disclosed in Phase 90's
`JsonReflectiveLibrariesCollisionTest`; re-attempting it here would only re-confirm an already-pinned abort at
real wall-clock cost. The four shared file-private helpers (`classAndTastyEntries`,
`packageFacadeDirectories`, `artifactKey`, `dedupeByHighestVersion`) were copied verbatim from
`CoroutinesDatetimeCollisionTest.kt`, matching every prior collision test's own declined-shared-base-class
precedent. The combined Scala probe source is the union of all three waves' own existing `combinedSrc`
objects, each body copied verbatim (same call shape) from the corresponding existing collision test, plus
one new `Combined` object concatenating all 9.

The test asserts: zero duplicate `.class`/`.tasty` entry paths across all 9 derived jars, zero Scala package
receiving a `$package` facade from more than one jar, a clean combined `-Werror` compile with no `"Toplevel
definition"` string, and a real JVM execution of the combined probe returning the exact expected concatenated
value. All four assertions passed on the first real run -- `COLLISION-CHECK: ZERO COLLISION`, recorded in
`93-GATE-EVIDENCE.md`'s new `## Cross-library collision check (all 9 derivable libraries)` section, along with
the measured wall-clock time, the full `ALL-LIBRARIES-*` print lines (pulled from the JUnit XML's
`system-out`, since this project's default Gradle `testLogging` does not echo passing-test stdout to the
console), and a union-siblings inspection note (the union pulls in `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar`
as a transitive sibling of `exposed-core`, alongside the `kotlinx-datetime-jvm-0.8.0.jar` headline being
derived in its own right -- the already-known risk named at Phase 89 lock time; `dedupeByHighestVersion`
resolves it by construction, and the combined run executed correctly with it in place, so this is a taxonomy-4
scope note, not a collision finding).

## Verification

- `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.AllLibrariesCollisionTest" --rerun --console=plain`: `BUILD SUCCESSFUL`, test `PASSED`, zero `FAILED`. Measured: test body 22.72s, full Gradle invocation 27-33s across three runs (well under the `@Timeout(90, MINUTES)` budget; the annotation's value was left unchanged).
- The JUnit XML's `system-out` contains all five expected `ALL-LIBRARIES-*` print lines (`DERIVED-JARS`, `DUPLICATE-ENTRIES: []`, `SHARED-FACADE-PACKAGES: []`, `UNION-SIBLINGS`, `COMBINED-E2E`), and `COMBINED-E2E` equals the exact expected concatenation of all 9 libraries' own already-passing calls.
- `git diff --stat HEAD~1 HEAD` for the test-file commit (`d8767022`) lists only `AllLibrariesCollisionTest.kt`; for the evidence-update commit (`006ff7f2`) lists only `93-GATE-EVIDENCE.md`; for the disclosure-reconfirmation commit (`f7cd375e`) lists only `93-GATE-EVIDENCE.md`.
- `git diff --stat 548fbba0..HEAD -- '*/src/main/*' '*.gradle.kts' 'gradle/' '.github/'` is empty -- zero change under any engine module's production source, any Gradle script, or CI config.
- `git diff --stat 548fbba0..HEAD -- docs/FEATURE_PARITY.md` is empty -- the file was never touched by this plan.
- The test file selects all 9 headline jars by exact filename (confirmed by `grep -F` for each of the 9 names) and never references `kettle.moshiKotlinJvm.files` or `moshi-kotlin-1.15.2.jar` (its one textual mention of `kettle.moshiKotlinJvm.files` is inside a KDoc-style comment documenting the exclusion, not a property read).
- `grep -cF '@Disabled'` on the test file prints `0`.

## Deviations from Plan

### Auto-fixed Issues

None -- no bug, blocker, or missing-functionality fix was needed; the collision check passed cleanly on its
first real run.

### Environment / Tooling Notes (not code defects)

**1. `--tests "*AllLibrariesCollisionTest*"` (wildcard) reported `No tests found for given includes` on the
very first build to see the brand-new test class, despite `kettle-testkit:compileTestKotlin` running and
producing fresh `.class` output in that same invocation (confirmed by direct file inspection of
`kettle-testkit/build/classes/kotlin/test/.../AllLibrariesCollisionTest.class`).** Re-running the identical
wildcard command, and separately running with the fully-qualified class name
(`dev.kettle.testkit.consumer.AllLibrariesCollisionTest`), both passed cleanly on every subsequent invocation.
This reads as a one-time Gradle test-filter/first-compile ordering quirk on a wildcard pattern matching a
class with no prior build history, not a real "zero tests" condition, a code defect, or a collision finding.
Recorded in `93-GATE-EVIDENCE.md`.

**2. The plan's own Task 2 `<verify><automated>` command greps the plain Gradle console output for
`ALL-LIBRARIES-` lines; this project's default `testLogging` block does not echo passing-test stdout to the
console, so that grep returns nothing on a passing run.** The `ALL-LIBRARIES-*` lines are real and were
confirmed present (and correct) in the JUnit XML's `system-out` for this test class, which is the
authoritative artifact Gradle persists regardless of console logging configuration. This is a plan-authored
verify-command limitation, not a missing assertion or missing evidence -- the same facts are recorded,
sourced from the XML, in `93-GATE-EVIDENCE.md`.

**3. The plan's Task 1 acceptance criteria includes a grep (`grep -nE "Phase 9[0-3]|9[0-3]-0|COMMUNITY-"`)
expected to be empty across the whole `93-GATE-EVIDENCE.md` file, but the same plan's own `<action>` text
mandates the file's title be written verbatim as `# Phase 93 gate evidence`, which the regex itself matches
(`Phase 9[0-3]` matches "Phase 93").** This title exactly matches the established convention of every prior
phase's own `*-GATE-EVIDENCE.md` (Phases 90, 91, and 92 all open with an identical `# Phase N gate evidence`
title), so it was kept as the plan's action text literally specifies. The grep returns exactly one match (the
title line) and zero matches anywhere else in the file -- no GSD phase/plan/requirement ID leaked into the
evidence prose itself, which is the check's evident intent.

## Self-Check: PASSED

- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt` -- FOUND
- `.planning/phases/93-closing-disclosure-collision-blanket-gate/93-GATE-EVIDENCE.md` -- FOUND
- Commit `f7cd375e` ("docs(93-01): record Phase 93 disclosure re-confirmation") -- FOUND in `git log`
- Commit `d8767022` ("test(93-01): cross-library namespace collision check across all 9 derivable sweep libraries") -- FOUND in `git log`
- Commit `006ff7f2` ("docs(93-01): record the all-10-library collision check result") -- FOUND in `git log`
- `DISCLOSURE-RECONFIRMATION: CLEAN` verdict in `93-GATE-EVIDENCE.md` -- matches this session's own fresh re-run
- `COLLISION-CHECK: ZERO COLLISION` verdict in `93-GATE-EVIDENCE.md` -- matches this session's own fresh test run (`BUILD SUCCESSFUL`, `PASSED`, zero `FAILED`, zero duplicate entries, zero shared facade packages, matching combined E2E value)
