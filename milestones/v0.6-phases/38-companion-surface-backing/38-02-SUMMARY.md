---
phase: 38-companion-surface-backing
plan: 02
subsystem: metadata-frontend
tags: [kotlin-metadata, jvm-abi, companion-object, jvmfield, jvmname, mapper, kettle-model]

# Dependency graph
requires:
  - phase: 38-companion-surface-backing
    provides: "companionFixture jar/source set + RED baseline (plan 38-01)"
provides:
  - "KPropertyDecl.jvmGetterName/.jvmFieldName and KFunctionDecl.jvmMethodName, populated on the metadata
    extraction path from JvmSignatureFacts (Phase 20, now wired for the first time)"
  - "Scala3ValDef.jvmGetterName/.jvmFieldName and Scala3DefDef.jvmMethodName, threaded by
    KotlinToScala3Mapper.mapProperty/mapFunction, inherited by the FIDELITY-02 operator alias via
    primary.copy(...)"
  - "A fixed IR-vs-metadata differential-test harness (KModuleNormalizer) that tolerates this new,
    deliberate metadata-only asymmetry the same way it already tolerates KSourceLocation.line"
affects: [38-03, 38-04, 38-05, 38-06]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Defaulted-extra-field evolution: new JVM-ABI fact fields added at the END of KPropertyDecl/
      KFunctionDecl/Scala3ValDef/Scala3DefDef with null defaults, so every existing construction site
      compiles unchanged -- the same pattern ABSTRACT-01/FIDELITY-01/FIDELITY-02 already established in
      these same classes"
    - "takeIf { it != fn.name } as the null-means-no-divergence guarantee for jvmMethodName -- every
      non-diverging declaration in the whole codebase keeps null by construction, not by convention"

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/JvmAbiFactThreadingTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmAbiFactMappingTest.kt
    - .planning/phases/38-companion-surface-backing/evidence/38-02-red-before-fix.txt
    - .planning/phases/38-companion-surface-backing/evidence/38-02-golden-byte-movement.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt

key-decisions:
  - "KModuleNormalizer.kt (a kettle-compiler-plugin TEST file, not in the plan's own files_modified list)
    was fixed as an in-scope Rule 1 auto-fix: Task 2's new KPropertyDecl/KFunctionDecl fields made the
    IR-vs-metadata differential-test harness's full structural equality check fail on a KNOWN, DELIBERATE
    asymmetry (IrModuleExtractor never computes these facts, by design -- 38-RESEARCH.md Open Question 2).
    Nulled both sides in normalizeFunction/normalizeProperty, mirroring the existing zero-line-location
    tolerance, landed as its own atomic commit."
  - "extractFunction/extractProperty derive the new facts INSIDE the function body from the KmProperty/
    KmFunction argument already in hand -- their signatures are unchanged, so MetadataModuleExtractor.kt's
    four call sites (the user's own live-edited file) needed zero changes, per the plan's hard constraint."

patterns-established:
  - "A synthesized forwarder (FIDELITY-02's operator alias, FIDELITY-01's default-forward overloads) built
    via primary.copy(...) automatically inherits any new field set once on primary -- no per-forwarder
    threading needed, verified here for jvmMethodName by asserting it on both invoke (primary) and apply
    (the alias)."

requirements-completed: []

# Metrics
duration: ~90min (including two rate-limit interruptions and one 40s→17min real-scalac/JVM test-suite wait)
completed: 2026-09-14
---

# Phase 38 Plan 02: JVM-ABI Fact Threading Summary

**Wired the already-built-but-dead `JvmSignatureFacts` (Phase 20) into `MetadataMemberExtractor`, added
`jvmGetterName`/`jvmFieldName`/`jvmMethodName` to `KPropertyDecl`/`KFunctionDecl` and their Scala3-model
mirrors on `Scala3ValDef`/`Scala3DefDef`, and threaded them through `KotlinToScala3Mapper` -- zero emitter
changes, zero behavioural change, golden-byte-movement audit shows `UNEXPECTED: 0`.**

## Performance

- **Duration:** ~90 min of active work (spread across a session with two account-rate-limit interruptions)
- **Tasks:** 3/3 completed
- **Files modified:** 6 production/test files modified, 4 new files created, 1 collateral test-infra fix

## Accomplishments

- `JvmAbiFactThreadingTest` (Task 1) pins six behaviours against the real `companionFixture` jar (plan
  38-01): `Signal.READY`/`.DONE` are `@JvmField`-hoisted (`jvmGetterName == null`, `jvmFieldName` set);
  `Signal.PLAIN`'s negative control carries both; `Envelope`'s `invoke` keeps its Kotlin source name but
  carries the real `@JvmName`-compiled name `create`; `Envelope.plainFactory`'s negative control stays
  `null`. Confirmed genuinely RED (compile failure) before the model fields existed; evidence captured.
- `KPropertyDecl.jvmGetterName`/`.jvmFieldName` and `KFunctionDecl.jvmMethodName` added (defaulted `null`,
  every existing construction site unaffected). `MetadataMemberExtractor.extractProperty`/`.extractFunction`
  now populate them from `JvmSignatureFacts.getterName`/`.fieldName`/`.jvmName` -- `JvmSignatureFacts` has
  its first three real production call sites since Phase 20. `jvmMethodName` uses
  `takeIf { it != fn.name }` so it is non-null ONLY on genuine `@JvmName` divergence. Neither
  `extractFunction`'s nor `extractProperty`'s signature changed, so `MetadataModuleExtractor.kt` (the
  user's own live-edited file) needed zero edits -- verified via `git status --porcelain` before and after,
  and via `git show --name-only` on every commit in this plan.
- `Scala3ValDef.jvmGetterName`/`.jvmFieldName` and `Scala3DefDef.jvmMethodName` added, mirroring the model
  fields. `KotlinToScala3Mapper.mapProperty` threads both property facts; `mapFunction` sets
  `jvmMethodName` on `primary` only -- every default-forward overload and the FIDELITY-02 operator alias
  inherit it automatically via `primary.copy(...)` (verified directly: `Envelope`'s `invoke`-primary and its
  synthesized `apply`-alias both carry `jvmMethodName == "create"`).
- Golden-byte-movement audit across `kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin`: the
  only delta is this plan's own new test file (+1 class/+4 tests in `kettle-mapper`); `kettle-tasty-emitter`
  and `kettle-compiler-plugin` show zero movement. `grep -rn 'jvmMethodName\|jvmFieldName\|jvmGetterName'
  kettle-tasty-emitter/src/main/` returns nothing, confirming the emitter does not yet consume these facts
  (that is plans 38-03/38-04's job).
- All 7 steps of the plan's own closing `<verification>` block passed, run strictly sequentially with no
  `--rerun-tasks`: `kettle-model`, `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-compiler-plugin`, `kettle-consumer`+`kettle-testkit`, and the `MetadataModuleExtractor.kt`
  zero-touch git check.

## Task Commits

Each task was committed atomically:

1. **Task 1: RED tests pinning the JVM-ABI facts at the metadata-frontend boundary** - `2f60f53` (test)
2. **Task 2: Add the three model fields and produce them in MetadataMemberExtractor** - `c651830` (feat)
   - Collateral fix, discovered while establishing Task 3's own "before" baseline: `841fb50` (test) --
     `KModuleNormalizer.kt` neutralizes the new fields in the IR-vs-metadata differential harness
3. **Task 3: Thread the facts through the mapper into the Scala3 model** - `c9bc170` (feat)

## Files Created/Modified

- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/JvmAbiFactThreadingTest.kt` - RED-first
  proof against the real companionFixture jar (6 behaviours, 4 positive + 2 negative controls).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/CoreFixtureJars.kt` - added
  `companionFixtureJar`/`companionEntry`, mirroring the existing `dataEnumSealedFixtureJar` trio.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` -
  `KPropertyDecl.jvmGetterName`/`.jvmFieldName`, `KFunctionDecl.jvmMethodName`.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` - the three
  `JvmSignatureFacts` call sites; updated class KDoc.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt` - neutralizes the
  new fields (nulls both sides) in the IR-vs-metadata differential comparison.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` -
  `Scala3ValDef.jvmGetterName`/`.jvmFieldName`, `Scala3DefDef.jvmMethodName`.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` - `mapProperty`/`mapFunction`
  wiring.
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmAbiFactMappingTest.kt` - mapper-level threading proof,
  including alias inheritance.
- `.planning/phases/38-companion-surface-backing/evidence/38-02-red-before-fix.txt` - Task 1's captured RED
  compile-failure output.
- `.planning/phases/38-companion-surface-backing/evidence/38-02-golden-byte-movement.txt` - Task 3's
  before/after counts, `UNEXPECTED: 0`.

## Decisions Made

- `KModuleNormalizer.kt` fix landed as its own atomic commit rather than folded into Task 2's commit,
  since it was discovered only while establishing Task 3's golden-byte-movement baseline (after Task 2 was
  already committed) -- keeps each commit's own diff attributable to what caused it.
- No IR-path (`IrModuleExtractor.kt`) change: per the plan's explicit scoping (38-RESEARCH.md Open
  Question 2), these facts are metadata-path-only this phase; the IR path's fields stay at their `null`
  defaults by design, not by omission.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed a differential-test regression caused by Task 2's own new model fields**
- **Found during:** Task 3, while establishing the golden-byte-movement "before" baseline
  (`./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`)
- **Issue:** `NestedClassifierDifferentialTest` (and its `DataEnumSealedDifferentialTest`/
  `InnerClassDifferentialTest`/`FidelityReachDifferentialTest`/`DifferentialEquivalenceTest` siblings, all
  sharing `KModuleNormalizer`) compare the IR oracle against the metadata path via full data-class
  structural equality. Task 2's new `jvmGetterName`/`jvmFieldName`/`jvmMethodName` fields are populated on
  the metadata path but always `null` on the IR path (a documented, deliberate asymmetry) -- the
  differential harness had no way to know this and reported it as a spurious fidelity divergence.
- **Fix:** `KModuleNormalizer.normalizeFunction`/`.normalizeProperty` now null the three new fields on BOTH
  sides before comparing, mirroring the existing `KSourceLocation.line` -> 0 tolerance for the same
  underlying reason (a known information asymmetry between the two front ends, not a real bug).
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests '*NestedClassifierDifferentialTest*'`
  flipped from FAILED to 4/4 PASSED; the full golden-byte-movement "before" and "after" runs (this plan's
  own Task 3 verification) both show `kettle-compiler-plugin` at 77 classes/452 tests/0 failures.
- **Committed in:** `841fb50` (its own atomic commit, landed after Task 2's `c651830`)

---

**Total deviations:** 1 auto-fixed (1 bug fix, Rule 1)
**Impact on plan:** Necessary for `kettle-compiler-plugin:test` (part of the plan's own closing
`<verification>` block, step 5) to pass at all after Task 2's model change. No scope creep -- the fix is
narrowly confined to the test-support file whose own job is exactly this front-end-vs-front-end comparison.

## Issues Encountered

- A pre-existing, already-logged bug class (STATE.md, from plan 37-03: stale `*Evidence.dir`-style evidence
  files get non-deterministically regenerated by re-running a module's test suite) surfaced again: running
  `:kettle-testkit:test` as part of this plan's own closing verification (step 6) rewrote
  `.planning/phases/38-companion-surface-backing/evidence/38-01-red-baseline-scala-3.9.0.txt` (plan 38-01's
  own evidence, not this plan's) with a fresh, non-deterministic temp-dir path in two lines, content
  otherwise unchanged. Reverted with `git checkout` (not committed) -- out of this plan's own scope to fix
  the underlying evidence-dir mechanism; consistent with the already-logged finding.
- Two account-level rate-limit interruptions occurred mid-session; work was resumed cleanly each time by
  re-verifying git state (`git status`/`git log`/`git diff`) before continuing, per this project's own
  "verify before proceeding" discipline. No work was lost or duplicated.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- `KPropertyDecl`/`KFunctionDecl`/`Scala3ValDef`/`Scala3DefDef` all carry the real JVM-ABI facts plans
  38-03 (COMPANION-01, the field-backed accessor) and 38-04 (COMPANION-02, the real-name-aware forwarder)
  need. Neither plan needs any further metadata-frontend or mapper work -- only `kettle-tasty-emitter`
  (`RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking` or a new sibling) needs to start reading
  `jvmGetterName`/`jvmFieldName`/`jvmMethodName`.
- `JvmAbiFactThreadingTest`/`JvmAbiFactMappingTest` give 38-03/38-04 a fast, network-free regression surface
  to extend if needed, independent of the real-http4k rung-3 proof reserved for plan 38-05.
- COMPANION-01/COMPANION-02 remain unticked in `.planning/REQUIREMENTS.md` -- confirmed this plan touched
  zero lines of that file (`git log --oneline 20e5980..HEAD -- .planning/REQUIREMENTS.md` is empty); only
  the phase's closing plan (38-06) may tick them.
- No blockers for 38-03.

---
*Phase: 38-companion-surface-backing*
*Completed: 2026-09-14*

## Self-Check: PASSED

All 11 claimed files found on disk; all 4 task/collateral commit hashes (2f60f53, c651830, 841fb50,
c9bc170) found in git log.
