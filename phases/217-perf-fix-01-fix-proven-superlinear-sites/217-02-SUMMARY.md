---
phase: 217-perf-fix-01-fix-proven-superlinear-sites
plan: 02
status: partial
requirements: [PERF-02]   # NOT complete; PERF-02 stays open
key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/ClassFileStore.kt
    - kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/RuntimeBackingPassClassIoTest.kt
    - kettle-consumer/src/test/kotlin/halotukozak/kettle/consumer/SpecComputationCountTest.kt
    - kettle-consumer/src/test/kotlin/halotukozak/kettle/consumer/ParallelEmissionTest.kt
  modified:
    - kettle-consumer/build.gradle.kts
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/Scala3TastyEmitter.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/DerivedJarAssembler.kt
    - kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/RuntimeBackingPassTest.kt
---

# Phase 217 Plan 02: pipeline wins Summary (partial)

Backing specs are computed once per unit, and the runtime backing pass reads and writes each class file once; and per-unit emission runs in parallel on a bounded kotlinx-coroutines dispatcher (user decision coroutines-ci, 2026-11-19). PR: https://github.com/halotukozak-com/kettle/pull/219, merged by the user at 2026-11-19T10:13:54Z as 380414222 (no comments posted by me).

Status: partial (PERF-02 open; phase not done): allFor (done), backing pass (done), parallel emission (done, commits 9034c9626, d3fb7882f, f7cbf9c46). Audit section D: Gradle, offline-repo and plugin-on-Kotlin legs verified in PR CI; sbt/Mill launcher leg pending on the main push run.

## What was done

- Task 1: public `Scala3TastyEmitter.writeTo(unit, specs, ...)` overload, internal `specsFor` seam in `DerivedJarAssembler`. Red on the seam: 2 computations for each of 9 units. Green after: 1. The spec-throws outcome (exception escapes `assemble`, no jar) is pinned and passes before and after; the intermediate ".tasty on disk, later units emitted" steps are not observable through the seam and are not pinned. Commits 81ab61ff4, 0063b2eef, cf5b3e45d.
- Task 2: `ClassFileStore` (seam, then read-through/write-through cache flushed in a `finally`). Pins (SHA-256 of every file plus the full report over a mixed directory) green before and after; I/O count test red on the seam (reads=3, writes=3) and green after (1 and 1). Commits e153addbc, 0dda5aed4, a3791ce7d, 72d19deea.
- Task 3: audit written and committed on the planning branch; A, B, C clean; D not demonstrable -> `VERDICT: SHARED STATE FOUND` (reason: a dependency change outside kettle-consumer cannot be ruled out; no shared mutable state was found).
- Task 4 (after the user decision): seam 9034c9626 (emitUnits split, `emissionWorkers` and `beforeEmission` seams), red test d3fb7882f (concurrency latch, determinism for 1/2/4/8 workers on fixture and stdlib, single located skip for a failing middle unit, Error escapes, throwing spec function escapes with its own type), green f7cbf9c46 (`runBlocking` + `async` on `Dispatchers.Default.limitedParallelism(min(cpus,4))`, results awaited in unit order; only RuntimeException is turned into a skip entry). `implementation(libs.kotlinx.coroutines.core.jvm)` added to kettle-consumer only.
- Task 5: proofs recorded in 217-02-PARITY.txt: TASTY snapshot equal (118 units), DeterministicAssemblyTest digest equal, real stdlib and arrow-core jar plus all `.tasty` digests equal, javap differences confined to the touched classes, budgets and ratchet green, ID grep empty.

## Measured

Second spec computation removed: stdlib about 66-72 ms and 155M allocated, arrow-core about 8-10 ms and 21M. Backing stage: allocation about 14 percent lower on stdlib (114-117M to 100-102M), wall time within noise; the stage is dominated by per-spec ASM work. Disk counters were measured in the unit test only, not on real jars.

## Parallel emission results

Derived jar and per-.tasty digests are identical to the sequential baseline at 1, 2, 4 and 8 workers: stdlib jar 8914c946...c311 (293 .tasty, skipped 2846), arrow-core jar dcacaa23...1623 (43 .tasty, skipped 5); TASTY snapshot for the new head equal (118 units, 0 differences, sha dc58885b...). Wall time of the whole `assemble` call (not emission alone; warm second pass in one JVM, laptop, other builds running): stdlib 1 worker 1264 ms, 2 workers 1112 ms, 4 workers 1030 ms, 8 workers 1028 ms; arrow-core 232/197/201/200 ms. The first (cold) pass measured 3061 ms at 1 worker. The gain is modest because emission is only part of the call; scaling stops at about 4 workers.

## CI

PR run on 01b2be8be (head after the merge of main into the branch): build, lint, detekt, test-plugin, test-rest, test-gradle-plugin (includes the offline test repository resolution), showcase, plugin on Kotlin 1.9, 2.0, 2.1, 2.2, 2.3, 2.4, collect-reports all green (some jobs were cancelled externally twice and re-run). test-launchers (sbt and Mill) is skipped on pull requests by the test selection and was NOT exercised before merge; it runs on the push to main (run 44503716379 at the time of writing, result not seen). No fallback to a java.util.concurrent executor was needed so far.

## Uncovered items (neither 217-01 nor this plan fixes them)

Explode input jar, the four whole-directory walks and the jar write (row 3); `NameTableWriter.qualified` (F5); `ClasspathIndex.readBytes` reopening the zip per read (F6); nested extraction `MetadataClassExtractor.extractClass` (F7); `ModuleMapping.migrateMethods` with colliding facade names (row 11, accepted/watch list). A third plan (217-03) is needed to close the phase. PERF-02 is NOT ticked and the phase is NOT marked done; REQUIREMENTS.md, ROADMAP.md and STATE.md were not touched.

## Deviations

- The PR was opened as a regular PR instead of a draft on the coordinator's instruction (CI skips drafts).
- `origin/main` moved during the work (comment-trim commits); the branch is based on the cut commit and merges cleanly with the new head; not rebased.
- Test fixtures in `RuntimeBackingPassTest` were made `internal` so the new test reuses them.

## Open for the plan owner

Confirm the sbt/Mill launcher leg of the main push run; if it breaks, the agreed fallback is a bounded `java.util.concurrent` executor (no new dependency). Peak heap, the smallest workable -Xmx, disk counters on real jars and the ASM share were not measured.

