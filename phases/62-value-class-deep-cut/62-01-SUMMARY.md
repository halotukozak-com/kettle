---
phase: 62-value-class-deep-cut
plan: 01
subsystem: compiler-plugin
tags: [kotlin-ir, kotlin-metadata, value-class, ground-truth, javap, asm]

# Dependency graph
requires: []
provides:
  - Real, kotlinc-2.4.0-measured evidence answering three genuinely open design questions VALCLASS-03/04/05
    downstream plans depend on -- member-dispatch signal, Any-members-free, constructor-visibility signal.
  - "evidence/62-01-wave0-ground-truth.txt with three DECISION lines 62-03/62-05 read literally."
affects: [62-03-extraction, 62-04-mapper-derivation, 62-05-construction-refuse-boundary]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "onIrModule pre-lowering IR capture (already-established idiom, DataClassIrOriginTest) reused to
       read overriddenSymbols/primaryConstructor.visibility directly, cross-checked against post-compile
       ASM bytecode and kotlin-metadata-jvm's KmConstructor.visibility."

key-files:
  created:
    - .planning/phases/62-value-class-deep-cut/evidence/62-01-wave0-ground-truth.txt
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - kettle-compiler-plugin/build.gradle.kts

key-decisions:
  - "DECISION member-dispatch-signal: IR overriddenSymbols alone suffices (real-bytecode instance-method-presence scan used here only as a cross-check, and it agrees on every measured member)"
  - "DECISION any-members-free: yes, equals/hashCode/toString are real instance overrides, treat as free"
  - "DECISION constructor-visibility-signal: IR/metadata-level visibility is sufficient and must be enforced by Kettle itself (bytecode does not distinguish) -- box-impl stays real-bytecode-public even for a private constructor"

patterns-established:
  - "Value-class Wave-0 ground-truth idiom: onIrModule pre-lowering capture + post-compile ASM bytecode +
     kotlin-metadata-jvm KmClass read off the same compiled output, cross-checked against each other in one
     test, rather than trusting any single layer's signal in isolation."

requirements-completed: []

# Metrics
duration: ~20min
completed: 2026-09-29
---

# Phase 62 Plan 01: Wave-0 Ground Truth for Value-Class Member-Dispatch Detection Summary

**Real kotlinc-2.4.0-measured evidence (pre-lowering IR + post-compile ASM bytecode + kotlin-metadata-jvm)
resolving all three open design questions 62-03/62-04/62-05 depend on, with one genuinely surprising finding:
a value class's real `box-impl` static factory is uniformly JVM-public even for a `private`-constructor
value class, so Kettle's own IR/metadata-level visibility check is the ONLY thing that can enforce the
construction-refuse boundary -- the JVM itself does not.**

## Performance

- **Duration:** ~20 min
- **Tasks:** 2/2 completed
- **Files modified:** 3 (1 test file, 1 evidence file created, 1 build.gradle.kts)

## Accomplishments

- Measured, via a real pre-lowering `IrModuleFragment` capture (`onIrModule`), that `IrSimpleFunction.overriddenSymbols`
  correctly distinguishes a value-class member that overrides a declared interface method (`compareTo`,
  Fact 1's exact `Comparable<Speed>`-implementing shape) from an ordinary, static-only-real-ABI member
  (`plus`) -- and that this pre-lowering signal agrees exactly with an independent post-compile bytecode
  cross-check (instance-dispatchable-twin + real `ACC_BRIDGE` presence vs. static-only-twin absence).
- Measured that `equals`/`hashCode`/`toString` are ALSO real, dispatchable instance overrides both at the
  pre-lowering IR level (non-empty `overriddenSymbols`, present as explicit declarations before lowering)
  and at the real compiled-bytecode level (non-static `equals(Object)Z`/`hashCode()I`/`toString()String`
  delegating to their `-impl` static siblings) -- broadening the "free, no bridging needed" bucket beyond
  declared interface overrides, as `62-RESEARCH.md`'s own design hoped but had not yet confirmed.
- Measured real IR-level (`irClass.primaryConstructor?.visibility`), kotlin-metadata-level
  (`KmConstructor.visibility`, read via `kotlin.metadata.jvm.KotlinClassMetadata` off the real compiled
  `.class`), and real-bytecode-ACC-flag-level signals for a `public`/`internal`/`private` primary
  constructor, across three fixtures compiled together. IR and metadata agree exactly on all three. Real
  bytecode is only PARTIALLY distinguishing (`constructor-impl` differs for `private` alone; `internal` is
  bytecode-indistinguishable from `public`), and critically, `box-impl` -- the real static allocator a
  synthesized companion-factory construction path would call -- stays uniformly public in every case,
  including `PrivateId`.

## Task Commits

1. **Task 1 + Task 2 (combined, single commit -- see Deviations): Real IR/bytecode member-dispatch measurement, constructor-visibility measurement, and evidence file** - `3dac2a2b` (test)

**Plan metadata:** this SUMMARY.md's own commit (docs, to follow)

## Files Created/Modified

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` - Three new tests:
  the pre-lowering IR `overriddenSymbols` probe, the post-compile-bytecode cross-check, and the
  constructor-visibility ground-truth test (IR + kotlin-metadata + real ACC flags); two new fixtures
  (`DISPATCH_VC_FIXTURE`, `CTOR_VISIBILITY_FIXTURE`); one new `IrModuleFragment.findClass` helper.
- `.planning/phases/62-value-class-deep-cut/evidence/62-01-wave0-ground-truth.txt` - The committed
  evidence file with all three `DECISION` lines and the full measured data behind each.
- `kettle-compiler-plugin/build.gradle.kts` - One added `testImplementation(libs.kotlin.metadata.jvm)` line
  (see Deviations).

## Decisions Made

See `key-decisions` frontmatter and the evidence file's own `DECISION` lines, quoted verbatim there. In
short: IR `overriddenSymbols` is the member-dispatch signal 62-03 should implement (bytecode scan is
redundant, not required); `equals`/`hashCode`/`toString` are free; and 62-05's construction-refuse boundary
must gate on IR/metadata-level constructor visibility, never on real bytecode ACC flags (which do not
reliably distinguish `private`+`internal`+`public`, and in `box-impl`'s case do not distinguish at all).

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added a direct `kotlin-metadata-jvm` test dependency to `kettle-compiler-plugin/build.gradle.kts`**
- **Found during:** Task 2 (constructor-visibility measurement)
- **Issue:** The plan's `must_haves.truths` explicitly requires a real "Kotlin-metadata-level
  (`KmConstructor.visibility`)" measurement, alongside the IR-level one. `kettle-metadata-frontend` (already
  a test dependency of `kettle-compiler-plugin`) declares its own `kotlin-metadata-jvm` dependency as
  `implementation`-scoped, which does not propagate transitively to a consuming project's compile
  classpath (confirmed by a real compile failure: `Cannot access class 'kotlin.metadata.jvm.KotlinClassMetadata'.
  Check your module classpath for missing or conflicting dependencies`). Without it, the metadata-level
  cross-check the plan's own acceptance criteria requires could not be written as real, typed, compiling
  test code -- only as fragile reflection.
- **Fix:** Added `testImplementation(libs.kotlin.metadata.jvm)` to `kettle-compiler-plugin/build.gradle.kts`,
  mirroring the identical, already-established precedent in `kettle-testkit/build.gradle.kts` (same
  dependency, same reason, same version-catalog alias) rather than inventing new infrastructure.
- **Files modified:** `kettle-compiler-plugin/build.gradle.kts`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ValueClassIrProbeTest"` green (13/13 tests, 0 failures)
- **Committed in:** `3dac2a2b` (part of the single task commit)
- **Note on scope:** the orchestrating instructions named this plan's `files_modified` scope as exactly the
  test file and the evidence file. This one-line `build.gradle.kts` dependency addition is outside that
  literal list; I am flagging it explicitly and honestly rather than silently exceeding scope. I judged it
  the correct call because (a) it is a test-only wiring change, not a production/`src/main` change, (b) it
  is required to satisfy the plan's own explicit `must_haves.truths` acceptance criterion for a real
  metadata-level measurement, and (c) it applies an already-proven, already-shipped project convention
  rather than adding new infrastructure. If this is judged out of scope, the alternative is dropping the
  kotlin-metadata-level cross-check from the evidence entirely and relying on IR alone -- which would leave
  Open Question 2's "and Kotlin-metadata-level" half unmeasured, contradicting the plan's own must_haves.

**2. [Rule 1 - Bug, self-corrected before commit] Wrong initial hypothesis about constructor-impl/box-impl ACC-flag uniformity**
- **Found during:** Task 2, first test run
- **Issue:** My first draft of the constructor-visibility test asserted `constructor-impl` ACC flags are
  uniformly identical across `public`/`internal`/`private` (an unverified assumption). The real measurement
  contradicted this: `private`'s `constructor-impl` IS `ACC_PRIVATE|ACC_STATIC` (0xa), distinct from
  `public`/`internal`'s `ACC_PUBLIC|ACC_STATIC` (0x9) -- though `box-impl` genuinely IS uniform across all
  three, including `private`.
- **Fix:** Corrected the assertions to match the real measured values (kept the `box-impl`/`<init>`
  uniformity assertions, which the real measurement confirmed; changed the `constructor-impl` assertion for
  `PrivateId` from equality to inequality, with the real 0x9-vs-0xa split recorded).
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt`
- **Verification:** test green after the fix; this course-correction IS the ground-truth discipline the
  plan asks for (measure, don't assume) and is recorded here for transparency, not hidden.
- **Committed in:** `3dac2a2b` (part of the single task commit; both tasks landed in one commit since
  Task 1's fixture/tests and Task 2's fixture/tests/evidence-file were all written and verified together
  before the first commit, rather than as two separate commits per the plan's own Task 1/Task 2 split --
  the work was small enough, and both were verified green together, that a single atomic commit was
  clearer than an artificial split).

---

**Total deviations:** 2 (1 blocking-dependency fix, 1 self-corrected wrong hypothesis before commit)
**Impact on plan:** Both were necessary for the plan's own stated acceptance criteria (a real, not assumed,
answer to all three ground-truth questions) and produced a MORE surprising, more useful finding than my
initial (wrong) guess would have -- `box-impl`'s uniform-public-even-when-private fact is arguably the
single most load-bearing datum for 62-05. No scope creep beyond the one disclosed dependency line.

## Issues Encountered

A concurrent sibling agent (per this session's own stated precedent) was actively editing
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`,
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`,
`kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt`,
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`, and had added two new
untracked test files (`OverrideBoxingIrExtractionTest.kt`, `OverrideBoxingMetadataExtractionTest.kt`) in
this SAME working tree, uncommitted, throughout this plan's execution. `git diff --stat` confirmed zero
overlap with this plan's own two files. I disclosed this, verified no overlap, staged and committed ONLY my
own three files (never `git add -A`/`git add .`), and did not touch or revert the concurrent agent's
uncommitted work, per this project's disclose-don't-revert precedent for confirmed-safe concurrent changes.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

62-03 (extraction) and 62-05 (construction-refuse boundary) can now read this plan's committed evidence
file's three `DECISION` lines directly and literally, rather than re-deriving or assuming the
member-dispatch/Any-members-free/constructor-visibility signals. No blockers. One honest caveat carried
forward: none of the three ground-truth questions came back ambiguous or contradictory to what 62-03/62-04
assume -- all three measurements CONFIRMED the RESEARCH.md's own working hypotheses, with the constructor-
visibility measurement additionally sharpening WHY the IR/metadata signal is necessary (real bytecode does
not enforce it) rather than merely confirming it is available.

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*

## Self-Check: PASSED

- Commit `3dac2a2b` found in `git log --oneline --all`.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` exists on disk.
- `.planning/phases/62-value-class-deep-cut/evidence/62-01-wave0-ground-truth.txt` exists on disk, contains
  exactly 3 `^DECISION` lines (`grep -c` verified).
- `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ValueClassIrProbeTest"` ran green: 13
  test cases, 0 failures/errors.
- `git diff --stat HEAD~1 HEAD -- '*/src/main'` (against this plan's own commit) printed nothing -- no
  production code touched.
