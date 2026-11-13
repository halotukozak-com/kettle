---
phase: 133-sweep-wave-2-io-structural-dsl-cluster
plan: 04
subsystem: kettle-testkit (real-library consumer sweep)
tags: [community-sweep, kotlinx-io, operator-overload, extension-functions]
requires: [kotlinxIoCoreProbe wiring (131-01)]
provides: [KotlinxIoCoreRealLibraryConsumerProofTest, 133-EVIDENCE-kotlinx-io.md, kotlinx-io FULL PASS verdict]
affects: [133-05 closing plan (bookkeeping, gate evidence row)]
tech-stack:
  added: []
  patterns: [flat per-library proof class, per-method @TempDir derivation, per-call-site skip gate]
key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxIoCoreRealLibraryConsumerProofTest.kt
    - .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-kotlinx-io.md
  modified: []
decisions:
  - "Indexed-access call site spelled as Scala apply-sugar buf(0): Kettle's OPERATOR_ALIAS_MAP renames operator fun get to apply"
  - "writeString called with all explicit args (buf.writeString(\"hi\", 0, 2)) so the probe does not depend on the $default bridge"
  - "5th assertion recorded plainly as above the floor, not as a scaling-rule category match"
metrics:
  duration: "~3h wall clock (includes a rate-limit pause); two Gradle gates ~12m + ~1m"
  completed: 2026-11-09
requirements: [COMMUNITY2-09]
---

# Phase 133 Plan 04: kotlinx-io-core sweep Summary

The real `kotlinx-io-core-jvm-0.9.2.jar` derives with 0 skips. A real Scala 3 consumer compiles under `-Werror`
and runs on a real JVM, covering `Buffer` write/read/exhausted, the real `operator fun get` indexed-access
operator (via apply-sugar, a first against a published library), and the `Utf8Kt` `writeString`/`readString`
extension facade. Verdict: **FULL PASS, 5/5 assertions**.

## Tasks

| Task | Name | Commit | Files |
|---|---|---|---|
| 1 | Derive the real jar, gate the smoke call sites | f2203936 | test file (gate method), evidence (call shapes, report, gate) |
| 2 | Value-asserted Scala probes, record verdict | 0a1a32fb | test file (+3 probe methods), evidence (smoke table, row, verdict) |

## Results

- Derivation produced 9 frontEndDiagnostics, all annotation classes or `module-info`, and 0 `skipped`. It
  also produced 3 `mapperUnsupported` entries, all the general SEALED-01 limit on `Sink`/`Source`/`FileSystem`
  (each has a non-public subclass); none of them is at a call site.
- Probes: `KOTLINX-IO-E2E-1: 65|true`, `KOTLINX-IO-E2E-2: 10|2`, `KOTLINX-IO-E2E-3: hi`.
- Final JUnit XML (committed version, `--rerun`, timestamp 2026-11-09T15:04:10Z): tests=4, failures=0, errors=0.
- Underived siblings: `kotlinx-io-bytestring-jvm-0.9.2.jar`, plus the denylisted `kotlin-stdlib-2.5.0-Beta2.jar`
  and the plain `annotations-13.0.jar`.

## Deviations from Plan

- The gate's `forbiddenDeclarations` also covers `Buffer.getSize`, because probe B reads `buf2.size`. That
  makes it a superset of the list the plan named.
- One comment in the test file was reworded to drop a "Task 2" planning reference (project comment style).
  The committed file was re-run after this change and is green.
- All Gradle runs were in the detached worktree `scratchpad/kxio-wt`. No engine, Gradle, docs, STATE,
  ROADMAP or REQUIREMENTS edits.

Otherwise the plan was executed as written. No gaps were found, so nothing is pinned.

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxIoCoreRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/133-sweep-wave-2-io-structural-dsl-cluster/133-EVIDENCE-kotlinx-io.md
- FOUND commits: f2203936, 0a1a32fb (each touches only this plan's 2 files)
- Committed test file re-run: BUILD SUCCESSFUL, 4/4 PASSED, XML failures=0 errors=0
