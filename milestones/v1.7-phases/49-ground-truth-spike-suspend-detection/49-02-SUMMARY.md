---
phase: 49-ground-truth-spike-suspend-detection
plan: 02
subsystem: compiler-frontend
tags: [kotlin-ir, kotlin-metadata, kmfunction, kfunctiondecl, differential-test, suspend]

# Dependency graph
requires:
  - phase: 49-01
    provides: real compiled suspend ABI ground truth (descriptor invariance, COROUTINE_SUSPENDED accessor)
provides:
  - KFunctionDecl.isSuspend, a pure declaration-fact field carrying Kotlin's suspend modifier
  - IrModuleExtractor and MetadataMemberExtractor both reading isSuspend from their own pre-lowering source
  - SuspendDetectionDifferentialTest, proving both front-ends agree (SC3) and pinning per-front-end
    suspend-function-TYPE scope boundary disagreement (SC4)
  - committed evidence transcript with measured classifier shapes and a computed untouched-code-paths proof
affects: [50, 51, 52, 53, 54, 55]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Declaration-fact-only flag: isSuspend carries no Scala-target shape decision, mirroring isOperator"
    - "Per-front-end SC4 pinning: two front-ends measured and asserted to genuinely DISAGREE on a
       structurally different construct (suspend function TYPE), rather than forcing false agreement"

key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt
    - .planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-02-suspend-detection.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt

key-decisions:
  - "SC4 deliberately asserts the two front-ends DISAGREE on the suspend-function-TYPE construct (IR sees
     kotlin.coroutines.SuspendFunction1/2-args, metadata sees kotlin.Function2/3-args with a Continuation)
     rather than being gated on agreement -- forcing agreement here would have required faking something"
  - "Remediation of the suspend-function-TYPE gap is explicitly out of scope (future SUSPENDLAMBDA-01);
     this plan only measures and pins the pre-existing behaviour"

patterns-established:
  - "SC4-style honest divergence pinning: when two front-ends structurally disagree on an unsupported
     construct, write two separately-labelled per-front-end assertions plus one assertNotEquals proving
     the disagreement itself, instead of a single misleading combined assertion"

requirements-completed: [SUSPEND-01]

# Metrics
duration: 55min
completed: 2026-09-23
---

# Phase 49 Plan 2: Suspend Detection (SC3/SC4) Summary

**Both front-ends now read Kotlin's `suspend` modifier into a shared `KFunctionDecl.isSuspend` declaration
fact, proven equal on a real compiled fixture, while the structurally different suspend-function-TYPE
construct is measured and pinned as two honestly-disagreeing per-front-end baselines.**

## Performance

- **Duration:** 55 min
- **Started:** 2026-09-23T15:38:00Z (approx, first Read call)
- **Completed:** 2026-09-23T16:33:00Z
- **Tasks:** 3/3 completed
- **Files modified:** 5 (4 source/test files + 1 new differential test) + 1 evidence file created

## Accomplishments
- `KFunctionDecl` carries a new `isSuspend: Boolean = false` field, encoding ONLY the Kotlin modifier -- no
  `Continuation` parameter, no union return type, no Scala-target shape decision (that stays Phase 51+'s job)
- `IrModuleExtractor.extractFunction` reads `IrSimpleFunction.isSuspend` and
  `MetadataMemberExtractor.extractFunction` reads `KmFunction.isSuspend` -- neither front-end silently drops
  the signal any more
- A committed differential test (`SuspendDetectionDifferentialTest`, 7 test cases) proves both front-ends
  agree `isSuspend == true` for a real top-level suspend fun and a suspend class member, and `== false` for
  ordinary controls, on ONE real compile
- The suspend-function-TYPE construct (`suspend (Int) -> String` as a parameter type) is measured and pinned
  SEPARATELY per front-end: IR sees `kotlin.coroutines.SuspendFunction1<Int, String>` (2 type args, no real
  `.class` file, unrefused/unmapped); metadata sees `kotlin.Function2<Int, Continuation<String>, Any?>` (3
  type args, silently passes the `MetadataTypeMapperImpl` function-type regex as ordinary). Neither is fixed --
  both are honestly pinned as pre-existing gaps, with the two front-ends' disagreement itself asserted
- A suspend-typed PARAMETER is proven not to make the enclosing declaration itself suspend, on both paths
- Evidence transcript captures the real measured classifier shapes (matching this plan's own predictions with
  zero divergence) and a git-computed proof that this phase's diff touches zero `kettle-mapper`/
  `kettle-tasty-emitter`/`MetadataTypeMapper.kt` files, and exactly one line of `IrModuleExtractor.kt`
  (`IrType.toKotlin()` itself byte-unchanged)

## Task Commits

Each task was committed atomically:

1. **Task 1: Wire isSuspend through KFunctionDecl and both front-ends, proven by a differential test (SC3)** -
   `6692f919` (feat)
2. **Task 2: Pin the suspend-function-TYPE scope boundary separately per front-end (SC4)** - `a7a20390`
   (test)
3. **Task 3: Capture the detection evidence and compute the untouched-code-paths proof** - `107a09d2` (docs)

_TDD note: Task 1's RED (unresolved `isSuspend` reference, compile failure) was verified before the four
source edits were made; no separate RED commit was created since `tdd="true"` here means "write the test
first and watch it fail to compile," not a full committed RED/GREEN/REFACTOR cycle -- the plan's own
`<action>` explicitly describes this as one combined task._

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - adds `KFunctionDecl.isSuspend`
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - reads
  `function.isSuspend` in `extractFunction`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` - imports and
  reads `fn.isSuspend`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt` -
  `functionFields` names `isSuspend`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt` - new,
  7 test cases (3 SC3, 4 SC4)
- `.planning/phases/49-ground-truth-spike-suspend-detection/evidence/49-02-suspend-detection.txt` - new,
  real run transcript, measured classifier shapes, computed untouched-code-paths proof, machine-readable
  block

## Decisions Made
- SC4's four tests assert the two front-ends DISAGREE on the suspend-function-TYPE construct, rather than
  being forced into false agreement -- matches the plan's explicit instruction that a combined "both degrade
  the same way" assertion would be wrong here.
- Remediation of the suspend-function-TYPE gap is explicitly out of scope for this plan (tracked informally
  as future `SUSPENDLAMBDA-01` territory per the plan's own note); only measurement and pinning were done.

## Deviations from Plan

None - plan executed exactly as written. All four source edits, the differential test's shape and content,
and the evidence file's sections match the plan's `<action>` blocks. The one measured value not explicitly
predicted in the plan text (`Any` vs `Any?` rendering in `KTypeRef.toString()`) was disclosed as a finding in
the evidence file rather than silently worked around.

## Issues Encountered

**Concurrent single-checkout execution hazard (operational, not a code issue).** Plan 49-01 was executing in
this SAME git working directory at the same time as this plan (no separate `git worktree`, contrary to this
plan's own `important_context` recommendation for genuine concurrency). Both plans repeatedly invoked
`:kettle-compiler-plugin:test`, which several times corrupted or fully wiped the shared
`build/test-results/test/` output mid-run (`EOFException`/`KryoException: Buffer underflow` from a stale
Kryo-serialized previous-failed-test-classes store, and once a full directory wipe from a concurrent
`--rerun-tasks` invocation while this plan's own evidence-capture run was in flight). Recovered each time by
waiting for the other process to exit, deleting the stale `kettle-compiler-plugin/build/test-results/test/binary`
store, and re-running with `--rerun-tasks`; final verification re-ran the full three-module suite
uninterrupted and green. No source, test, or plan file needed any change because of this -- it is disclosed
in `49-02-suspend-detection.txt`'s own `## Findings` section as a real, encountered hazard, not a defect.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- `KFunctionDecl.isSuspend` is available as a shared, agreed-upon declaration fact for Phase 51+ (union
  return type + `Continuation` context-parameter TASTY emission) to consume.
- The suspend-function-TYPE scope boundary (SC4) is on the record as measured and unfixed; any future work
  touching `kettle-mapper`/`kettle-tasty-emitter`/`MetadataTypeMapper.kt` for that construct should re-read
  this plan's evidence file rather than re-deriving the classifier shapes from scratch.
- Zero files under `kettle-mapper/` or `kettle-tasty-emitter/`, and `MetadataTypeMapper.kt`, were touched --
  the flag is a pure declaration fact, confirmed by both `git diff` and the evidence file's computed proof.
- This plan does NOT own `49-GATE-EVIDENCE.md`, the SUSPEND-01 verdict, or any `.planning/REQUIREMENTS.md`/
  `.planning/ROADMAP.md`/`.planning/STATE.md` edit -- those remain 49-03's job per this plan's own scope note.

---
*Phase: 49-ground-truth-spike-suspend-detection*
*Completed: 2026-09-23*

## Self-Check: PASSED

All 7 created/modified files verified present on disk; all 3 task commits (`6692f919`, `a7a20390`,
`107a09d2`) verified present in `git log`.
