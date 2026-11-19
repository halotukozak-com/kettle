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
  modified:
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/Scala3TastyEmitter.kt
    - kettle-tasty-emitter/src/main/kotlin/halotukozak/kettle/emitter/classfile/RuntimeBackingPass.kt
    - kettle-consumer/src/main/kotlin/halotukozak/kettle/consumer/DerivedJarAssembler.kt
    - kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/RuntimeBackingPassTest.kt
---

# Phase 217 Plan 02: pipeline wins Summary (partial)

Backing specs are computed once per unit, and the runtime backing pass reads and writes each class file once; parallel emission was not implemented because the audit gate stopped it. PR: https://github.com/halotukozak-com/kettle/pull/219 (regular, non-draft PR, not merged, no comments posted).

Status: partial: allFor (done), backing pass (done), parallel emission (not done, audit verdict `SHARED STATE FOUND`, see below).

## What was done

- Task 1: public `Scala3TastyEmitter.writeTo(unit, specs, ...)` overload, internal `specsFor` seam in `DerivedJarAssembler`. Red on the seam: 2 computations for each of 9 units. Green after: 1. The spec-throws outcome (exception escapes `assemble`, no jar) is pinned and passes before and after; the intermediate ".tasty on disk, later units emitted" steps are not observable through the seam and are not pinned. Commits 81ab61ff4, 0063b2eef, cf5b3e45d.
- Task 2: `ClassFileStore` (seam, then read-through/write-through cache flushed in a `finally`). Pins (SHA-256 of every file plus the full report over a mixed directory) green before and after; I/O count test red on the seam (reads=3, writes=3) and green after (1 and 1). Commits e153addbc, 0dda5aed4, a3791ce7d, 72d19deea.
- Task 3: audit written and committed on the planning branch; A, B, C clean; D not demonstrable -> `VERDICT: SHARED STATE FOUND` (reason: a dependency change outside kettle-consumer cannot be ruled out; no shared mutable state was found).
- Task 4: skipped by the gate; `kettle-consumer/build.gradle.kts` untouched.
- Task 5: proofs recorded in 217-02-PARITY.txt: TASTY snapshot equal (118 units), DeterministicAssemblyTest digest equal, real stdlib and arrow-core jar plus all `.tasty` digests equal, javap differences confined to the touched classes, budgets and ratchet green, ID grep empty.

## Measured

Second spec computation removed: stdlib about 66-72 ms and 155M allocated, arrow-core about 8-10 ms and 21M. Backing stage: allocation about 14 percent lower on stdlib (114-117M to 100-102M), wall time within noise; the stage is dominated by per-spec ASM work. Disk counters were measured in the unit test only, not on real jars.

## Uncovered items (neither 217-01 nor this plan fixes them)

Explode input jar, the four whole-directory walks and the jar write (row 3); `NameTableWriter.qualified` (F5); `ClasspathIndex.readBytes` reopening the zip per read (F6); nested extraction `MetadataClassExtractor.extractClass` (F7); `ModuleMapping.migrateMethods` with colliding facade names (row 11, accepted/watch list). Plus parallel emission (blocked on audit part D). A third plan (217-03) is needed to close the phase. PERF-02 is NOT ticked and the phase is NOT marked done; REQUIREMENTS.md, ROADMAP.md and STATE.md were not touched.

## Deviations

- The PR was opened as a regular PR instead of a draft on the coordinator's instruction (CI skips drafts).
- `origin/main` moved during the work (comment-trim commits); the branch is based on the cut commit and merges cleanly with the new head; not rebased.
- Test fixtures in `RuntimeBackingPassTest` were made `internal` so the new test reuses them.

## Open for the plan owner

Audit A to C show a bounded `java.util.concurrent` executor inside kettle-consumer would need no new dependency; whether to take that route, or to verify the coroutines dependency in the sbt/Mill/offline legs, is undecided.

CI state: see the final report (recorded there at hand-off).
