---
phase: 62-value-class-deep-cut
plan: 03
subsystem: compiler-plugin
tags: [kotlin-ir, kotlin-metadata, value-class, extraction, asm]

# Dependency graph
requires:
  - phase: 62-value-class-deep-cut plan 01
    provides: "Real, kotlinc-2.4.0-measured evidence for the member-dispatch signal
      (IrSimpleFunction.overriddenSymbols) and the constructor-visibility signal
      (IR/kotlin-metadata visibility, real bytecode does not enforce it)."
provides:
  - "IrModuleExtractor.extractClass and MetadataClassExtractor.extractClass both extract a genuine,
    ABI-aware KClassDecl for a @JvmInline value class declaration instead of dropping it."
  - "KFunctionDecl.hasDispatchableTwin and KClassDecl.primaryConstructorVisibility, the two new ABI facts
    62-04 (mapper derivation) and 62-05 (construction-refuse boundary) need."
  - "Real kotlin-stdlib kotlin.time.Duration proven to extract correctly via the metadata path (the only
    path it is ever reachable through)."
affects: [62-04-mapper-derivation, 62-05-construction-refuse-boundary]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Metadata-path per-member dispatch signal computed via a real-bytecode ASM scan (the .class already
      exists for a pre-compiled dependency), matching the IR path's overriddenSymbols signal without a
      second file read -- reuses the classFile.node ClassNode this extractor already parses once."

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ValueClassMetadataExtractionTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt
    - kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt

key-decisions:
  - "IR path computes hasDispatchableTwin from IrSimpleFunction.overriddenSymbols.isNotEmpty() per 62-01's
    own DECISION line -- no bytecode re-scan needed at IR-plugin extraction time."
  - "Metadata path computes hasDispatchableTwin via a real ASM scan of the already-parsed ClassNode (no
    second .class read) for a non-static method named exactly the declared name or its '-<hash>' mangle --
    the bridge method for an interface override (e.g. compareTo(Object)) already satisfies this by name
    alone, matching equals/hashCode/toString's own free status."
  - "primaryConstructorVisibility reads irClass.primaryConstructor?.visibility (IR) / KmConstructor.visibility
    (metadata), both defaulting to PUBLIC -- never real bytecode ACC flags, per 62-01's own measured finding
    that box-impl stays JVM-public even for a private Kotlin constructor."

patterns-established: []

requirements-completed: []

# Metrics
duration: ~90min
completed: 2026-09-29
---

# Phase 62 Plan 03: Value-Class Extraction -- A Genuine ABI-Aware KClassDecl on Both Front-Ends Summary

**A `@JvmInline value class` declaration -- including the real `kotlin.time.Duration` pulled directly from
the pinned `kotlin-stdlib` jar -- now reaches `KotlinToScala3Mapper` as a genuine `KClassDecl` carrying a
real per-member dispatch signal and the primary constructor's Kotlin-level visibility, on BOTH the
IR-plugin and metadata front-ends, where before it was silently dropped at extraction.**

## Performance

- **Duration:** ~90 min
- **Tasks:** 3/3 completed
- **Files modified:** 7 (2 production extractors, 1 model file, 4 test files -- 1 newly created)

## Accomplishments

- Lifted the `!irClass.isValue` guard in `IrModuleExtractor.extractClass` and the `kmClass.isValue` guard
  in `MetadataClassExtractor.extractClass` -- a value class declaration is extracted into a real
  `KClassDecl(isValueClass = true, ...)` on both front-ends instead of vanishing before the mapper.
- Added `KFunctionDecl.hasDispatchableTwin` (default `true`, so every existing declaration's shape is
  unaffected) and `KClassDecl.primaryConstructorVisibility` (default `PUBLIC`) to `kettle-model`.
- IR path: `hasDispatchableTwin` is computed from `IrSimpleFunction.overriddenSymbols.isNotEmpty()` per
  62-01's own confirmed mechanism; `primaryConstructorVisibility` reuses the extractor's existing
  `DescriptorVisibility.toKVisibility()` helper on `irClass.primaryConstructor?.visibility`.
- Metadata path: `hasDispatchableTwin` is computed via a real ASM scan of the already-parsed `ClassNode`
  (no second `.class` read) for a non-static method matching the declared name's mangled shape;
  `primaryConstructorVisibility` reads `KmConstructor.visibility` off the primary (non-secondary)
  constructor.
- Proved the REAL `kotlin.time.Duration`, pulled directly off the project-pinned `kotlin-stdlib` jar (not a
  hand-built fixture), now extracts with `isValueClass = true`, `primaryConstructorVisibility = INTERNAL`,
  `compareTo.hasDispatchableTwin = true`, and an arithmetic member's (`plus`) `hasDispatchableTwin = false`
  -- the literal ROADMAP-named acceptance shape, confirmed on the ONLY front-end `Duration` is ever reached
  through (it is consumed as a pre-compiled dependency, never IR-plugin-compiled from source).
- Confirmed a `Speed`-shaped source fixture shows the identical shape on the IR path: `compareTo` (a real
  declared `Comparable` override) has `hasDispatchableTwin = true`; `plus` (an ordinary member with no
  dispatchable twin) has `hasDispatchableTwin = false`; `equals`/`hashCode`/`toString` are all `true` (the
  "Any-members-free" finding).
- Updated `ValueClassIrProbeTest`'s pre-existing "Meters is dropped at extraction" test to its new,
  opposite-but-correct shape: Meters's own `KClassDecl` is now present with `isValueClass = true`.

## Task Commits

All three tasks landed in a single commit (`8e4345ef`), verified together rather than split, since Tasks 1
and 2's own model/IR changes were small and Task 3's metadata-path change plus the deviation fix below all
needed to be proven green by the SAME full three-module test run before any of them could be called done:

1. **Tasks 1-3 + deviation fix (combined)** - `8e4345ef` (feat)

**Plan metadata:** this SUMMARY.md's own commit (docs, to follow)

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - Added
  `KFunctionDecl.hasDispatchableTwin: Boolean = true` and `KClassDecl.primaryConstructorVisibility:
  KVisibility = KVisibility.PUBLIC`.
- `kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt` - Four new tests
  confirming both new fields' defaults and explicit-value construction.
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` - Lifted the
  `!irClass.isValue` guard; `extractFunction` now takes `ownerIsValueClass` and computes
  `hasDispatchableTwin`; `extractClass` computes `primaryConstructorVisibility`.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt` - Flipped the
  "Meters absent" assertion to "Meters present with isValueClass=true"; added a new acceptance test proving
  `Speed`'s extracted `KClassDecl` carries the correct per-member dispatch signal end to end.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - Lifted the
  `kmClass.isValue` guard; added a private `KotlinClassFile.hasRealDispatchableTwin` ASM-scan helper;
  `extractClass` computes `isValueClass`/`primaryConstructorVisibility` and post-processes each function's
  `hasDispatchableTwin` for a value class's own members.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ValueClassMetadataExtractionTest.kt`
  (new) - Extracts the REAL `kotlin.time.Duration` off the pinned `kotlin-stdlib` jar and asserts the full
  ABI-aware shape described above.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt` - Three
  table-stakes tests updated (see Deviations below).

## Decisions Made

See `key-decisions` frontmatter. In short: the IR path's dispatch signal is `overriddenSymbols`, the
metadata path's is a real ASM name/staticness scan of the already-parsed class (no new file read,
zero new mangled-name reverse-engineering), and constructor visibility is always the Kotlin-level
IR/metadata signal, never a real bytecode ACC flag -- all three choices are 62-01's own measured, committed
findings, implemented here literally rather than re-derived.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1/3 - expected behavior change, test update outside declared file scope] `ValueClassAcceptanceTest.kt` needed updating to keep the plan's own `<verification>` gate green**
- **Found during:** Task 3's final full-module verification run
  (`./gradlew :kettle-model:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test`).
- **Issue:** Lifting the extraction-time exclusion means a value class's own `KClassDecl` now reaches
  `KotlinToScala3Mapper.mapClassDef`'s existing (previously unreachable) `isValueClass` backstop refuse --
  exactly the plan's own stated intent ("this plan only makes it REACH that backstop with the right data,
  instead of vanishing before it"). Three existing `ValueClassAcceptanceTest` tests asserted
  `out.kettleWarnings.isEmpty()` for a table-stakes fixture (`Meters`/`Name`/the nested `Inner`/`Outer`/
  `Outer2` triple) -- these now correctly receive one class-level `FUTURE-05` refuse diagnostic PER value
  class declared, even though the functions using them at a direct, table-stakes position still erase and
  round-trip correctly on a real JVM (unchanged).
- **Fix:** Updated exactly those three tests to assert the new, correct shape: exactly one (or three, for
  the nested fixture) class-level `FUTURE-05` diagnostic naming the value class itself, and confirmed the
  functions using it (`stretch`/`raw`, `greet`/`label`, `wrap`/`unwrap`/`wrap2`/`unwrap2`) are NOT
  themselves refused -- then re-verified the SAME round-trip/runtime-backing assertions the tests already
  had still pass unchanged.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt`
  (not in this plan's own declared `files_modified` scope).
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.ValueClassAcceptanceTest"`
  green (12/12, 0 failures), then the full three-module command green (94+18+7 test classes, 0
  failures/errors).
- **Committed in:** `8e4345ef` (part of the single combined commit).
- **Note on scope:** flagged explicitly rather than silently exceeding the declared scope, mirroring 62-01's
  own precedent. I judged updating these assertions the correct call because (a) it is a test-only change,
  not a production/mapper-design change -- I did not touch `KotlinToScala3Mapper.kt`/`Scala3TypeMapping.kt`
  at all, staying within this plan's own explicit non-goal; (b) the new diagnostic is the plan's own stated,
  intended consequence, not an accidental regression I am papering over; (c) the plan's own `<verification>`
  section explicitly names this exact three-module test command as the gate, and leaving it red would
  contradict the plan's own success criteria. A concurrent sibling agent (61-06, commits `a680b0f2`/
  `4fe8f0d5`) independently found and correctly deferred this SAME failure as out-of-scope for their own
  plan before I fixed it here -- confirming this was a real, not-yet-addressed consequence of lifting the
  guard, not a flake.

**Total deviations:** 1 (a necessary, disclosed test-file update outside the plan's own declared scope,
required to keep the plan's own explicit verification command green).

## Issues Encountered

- The shared build machine was under heavy concurrent load from sibling agents' own Gradle builds
  throughout this plan's execution (load average 10-17, one shared Gradle daemon killed mid-run by a
  concurrent `--stop`, one `--no-daemon` run crashing on a corrupted incremental test-result state file left
  behind by that kill). Worked around by clearing the stale
  `kettle-compiler-plugin/build/test-results/test/binary` directory and re-running; the final, authoritative
  full three-module run completed cleanly with `GRADLE_EXIT=0` and zero failures/errors across all 119 test
  classes.
- No file overlap with any concurrent agent's own in-flight work was found (`git log`/`git show --stat`
  checked against the two new commits that landed mid-session, `a680b0f2`/`4fe8f0d5`, both 61-06 scoped,
  zero overlap with this plan's own files).

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

62-04 (mapper derivation) can now read `KClassDecl.isValueClass`/`.functions[].hasDispatchableTwin`/
`.primaryConstructorVisibility` directly off a REAL extracted declaration on both front-ends, including the
real `kotlin.time.Duration`, rather than needing extraction work of its own. One known, INTENDED, non-
blocking consequence for 62-04 to be aware of (not a defect this plan introduces): every value class
declaration now hits the mapper's existing blanket `isValueClass` refuse until 62-04 narrows it, so a real
end-to-end build against a library with many value classes (e.g. Arrow) will show one NEW class-level
`FUTURE-05` diagnostic per value class declared, in addition to any pre-existing per-position diagnostics --
exactly the "reach the backstop with real data" outcome this plan set out to produce.

---
*Phase: 62-value-class-deep-cut*
*Completed: 2026-09-29*

## Self-Check: PASSED

- Commit `8e4345ef` found in `git log --oneline --all`.
- `git show --stat 8e4345ef` confirms exactly the 7 files listed above (6 modified + 1 created), matching
  this plan's declared scope plus the one disclosed deviation file.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` contains `hasDispatchableTwin`
  and `primaryConstructorVisibility` (grep-verified).
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` no longer contains
  `!irClass.isValue` in `extractClass`'s guard (grep-verified absent).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` no longer
  excludes `kmClass.isValue` in its out-of-scope guard (grep-verified absent from that guard).
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ValueClassMetadataExtractionTest.kt` exists
  on disk and its test case (`real kotlin time Duration is extracted as a genuine value-class KClassDecl`)
  is present in `kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.ValueClassMetadataExtractionTest.xml`
  with `failures="0" errors="0"`.
- `./gradlew :kettle-model:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test` ran to
  completion (`GRADLE_EXIT=0`) with 7 + 94 + 18 = 119 test-result XML files written and zero files failing
  the `failures="0" errors="0"` check (verified via `grep -L` returning no matches).
