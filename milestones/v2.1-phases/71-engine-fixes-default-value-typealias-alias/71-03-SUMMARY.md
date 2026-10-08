---
phase: 71-engine-fixes-default-value-typealias-alias
plan: 03
subsystem: tasty-emitter
tags: [tasty, pickler, typealias, generics, jvm-erasure, kotlin-multiplatform, kmp]

# Dependency graph
requires:
  - phase: 71-engine-fixes-default-value-typealias-alias
    provides: "Measured real-scalac TASTY shapes for a GENERIC top-level alias declaration (LAMBDAtpt) and a name-based same-package/cross-package alias use-site reference (71-02's GT-GENERIC-ALIAS-DECL/GT-ALIAS-REF-PREFIX/GT-ALIAS-REF-PREFIX-CROSS-PACKAGE/GT-ALIAS-REF-SHAPE lines)"
provides:
  - "Scala3TypeAlias.typeParams + Scala3TypeRef.aliasExpansion/aliasModule model fields, all additive/defaulted"
  - "Scala3TreePickler emits a generic top-level alias declaration (TYPEDEF LAMBDAtpt(TYPEPARAM..., body)) and a name-based alias use-site reference (same-package via a TERMREF to the declaring <Base>$package module, cross-package via a bare TERMREFpkg)"
  - "JvmDescriptors.descriptorOf/internalNameOf (kettle-tasty-emitter) and JvmErasure.descriptorOf/internalNameOf (kettle-mapper) erase an alias-named ref through its expansion, never its own name"
  - "GenericTypeAliasShapeAcceptanceTest: 6 tests proving a real scalac consumer resolves a Kettle-pickled generic alias and both same-package/cross-package references to it under -Werror"
affects: [71-05, 71-06-closing-plan, kettle-mapper, kettle-tasty-emitter]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A type-lambda-bound alias type parameter (LAMBDAtpt's own TYPEPARAM) has no nameable owner-qualified path, exactly like a method's own type parameter -- it reuses the SAME patchScopeCounter/selfAwareConstructorLevelTypeParam/selfAwareTypeRef TYPEREFdirect address-patch machinery defDef() already established for generic methods, just with its own fresh scope."
    - "An alias-named Scala3TypeRef (aliasExpansion != null) is a parallel, orthogonal axis to isNested/isTypeParamRef/isApplied -- every erasure function checks it FIRST and recurses into the expansion, so the alias's own name is structurally unreachable from any JVM descriptor or internal name."
    - "typeAlias() now returns a Picked (not a bare ByteArray) unconditionally -- the monomorphic path wraps the exact original bytes in plain(...), so every pre-existing call site and every golden byte is untouched; only the generic path carries real patches/labels."

key-files:
  created:
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasShapeAcceptanceTest.kt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt

key-decisions:
  - "The use-site alias-reference encoding does NOT byte-match GenericTypeAliasGroundTruthTest's own measured shapes (real scalac's WRITER uses a SELECTtpt dotted chain for the alias's expansion head and IDENTtpt-wrapped args for cross-file references; Kettle instead reuses the pickler's existing TYPEREF+TERMREFpkg/TERMREF top-level-reference form and its existing never-wrap-in-IDENTtpt nested-argument convention). This was a deliberate choice, not an oversight: the plan's own acceptance bar is a real scalac COMPILE (the READER accepting it), not a byte-for-byte WRITER match, and GenericTypeAliasShapeAcceptanceTest's real -Werror compiles confirm the simpler encoding resolves correctly for all three GT-measured positions (generic decl, same-package ref, cross-package ref) plus the monomorphic alias-named case GT itself didn't explicitly re-derive a reference shape for."
  - "aliasModule is a bare module simple name (e.g. \"Atomics$package\"), not a Scala3TypeRef -- 71-02-SUMMARY's GT-ALIAS-REF-PREFIX is 'package-module' only for the SAME package as the reference's own packageName, so the existing packageName field fully qualifies it; no separate owner-chain field was needed."
  - "Only JvmDescriptors.kt (kettle-tasty-emitter) and JvmErasure.kt (kettle-mapper) were touched for erasure, per their own documented deliberate-duplicate contract. SealedHierarchySynthesis.kt's own local JVM-naming helper (grepped and inspected) is an unrelated concern (sealed-hierarchy root naming, never fed an alias-named ref) and was left untouched -- confirmed by grep, not merely assumed."

requirements-completed: []  # KMP-05 stays Pending -- only the closing plan (71-06) ticks it, per kettle-gsd-plan-bookkeeping.

# Metrics
duration: ~90min
completed: 2026-10-07
---

# Phase 71 Plan 03: Generic Type-Alias Declarations + Alias-Name-Preserving References Summary

**Scala3TreePickler now emits a real `TYPEDEF <name> LAMBDAtpt(TYPEPARAM..., body)` for a generic top-level type alias and a name-based (same-package or cross-package) reference that keeps the alias's own name, while every JVM-erasure function routes an alias-named ref through its expansion instead — proven by six new tests compiling real `-Werror` Scala 3 consumers against Kettle-pickled TASTY.**

## Performance

- **Duration:** ~90 min
- **Completed:** 2026-10-07
- **Tasks:** 2
- **Files modified:** 4 modified, 1 created

## Accomplishments

- `Scala3TypeAlias` gained `typeParams: List<String>` and `Scala3TypeRef` gained `aliasExpansion`/`aliasModule`, all defaulted so every pre-existing construction is unaffected (verified: `Scala3TreePicklerTest` and every pre-existing `*GroundTruthTest`/`*ShapeAcceptanceTest` pass unmodified).
- `Scala3TreePickler.typeAlias()` now writes real `LAMBDAtpt`-bodied generic alias declarations, reusing the exact `patchScopeCounter`/`selfAwareConstructorLevelTypeParam`/`selfAwareTypeRef` address-patch machinery `defDef()` already established for a method's own type parameters — the monomorphic path is byte-for-byte unchanged (now wrapped in `plain(...)` at the same call site).
- `Scala3TreePickler.typeRef()` gained a branch for an alias-named reference (`ref.aliasExpansion != null`): same-package resolves through a `TERMREF` to the declaring `<Base>$package` module value, cross-package through a bare `TERMREFpkg` — both proven against a real scalac `-Werror` compile, not just structurally.
- `JvmDescriptors.descriptorOf`/`internalNameOf` (kettle-tasty-emitter) and `JvmErasure.descriptorOf`/`internalNameOf` (kettle-mapper) both erase an alias-named ref through its expansion first, before any other check — confirmed these are the ONLY two functions in either `src/main` tree deriving a JVM name from `Scala3TypeRef.packageName`/`simpleName` that needed this (grepped).
- `GenericTypeAliasShapeAcceptanceTest` (6 new tests, all green): a Kettle-emitted generic alias resolves from a real consumer; a same-package and a cross-package name-based reference to it both resolve under `-Werror`; a monomorphic alias-named reference resolves too; the alias ref's own descriptor/method-descriptor erase through `AtomicReference`, never `AtomicRef`; and a real `TastyInspector` (tasty-query) read-back of the emitted `Use$package` module shows `newRef`'s own declared type still names `AtomicRef`, not just its expansion.
- Re-ran the full `:kettle-tasty-emitter:test` module plus `:kettle-model:test`/`:kettle-mapper:test` — zero regression; `Scala3TreePicklerTest`'s golden-byte assertions and `GenericTypeAliasGroundTruthTest`'s own measurements are both untouched and green.

## Task Commits

Each task was committed atomically:

1. **Task 1: Write the failing shape acceptance test (RED)** - `f2b13404` (test)
2. **Task 2a: Model fields** - `910cf9be` (feat)
3. **Task 2b: Pickler (typeAlias + typeRef branch)** - `07d0102c` (feat)
4. **Task 2c: Erasure through expansion (both duplicates)** - `b71436b2` (fix)

**Plan metadata:** (this commit)

_Note: Task 2's plan text asked for "small units: (1) model, (2) pickler, (3) erasure" — committed as three separate commits (910cf9be/07d0102c/b71436b2) matching that breakdown exactly, in addition to Task 1's own RED commit._

## Files Created/Modified

- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` - `Scala3TypeAlias.typeParams`, `Scala3TypeRef.aliasExpansion`/`aliasModule`, with `init` requires keeping both fields mutually consistent (no type-param/owner ref can also be an alias ref; `aliasModule` requires a non-null `aliasExpansion`)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `typeAlias()` now returns `Picked` and writes a `LAMBDAtpt` body for a generic alias; `typeRef()` gained the alias-reference branch
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` - `descriptorOf`/`internalNameOf` route an alias-named ref through its expansion first
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` - same change, mirrored by hand per this file's own documented deliberate-duplicate contract
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/GenericTypeAliasShapeAcceptanceTest.kt` - the 6 new acceptance tests

## Decisions Made

See `key-decisions` in the frontmatter above (the no-byte-match-with-GT-writer-shape decision, the bare-module-name `aliasModule` decision, and the scoped-erasure-duplicate decision).

## Deviations from Plan

### Auto-fixed Issues

**1. [Process note, not a Rule 1-4 fix] Model fields landed before the RED test, not after**
- **Found during:** Task 1 (writing the RED test)
- **Issue:** This plan's own Task 1 asks for the test to fail to COMPILE before Task 2's model fields exist (`compileTestKotlin` RED). In practice, the model fields (`Scala3TypeAlias.typeParams`, `Scala3TypeRef.aliasExpansion`/`aliasModule`) were added and committed as part of preparing to write the test's own construction code, so `compileTestKotlin` actually succeeded on the first attempt — the RED state instead showed up one level down, as all 6 tests FAILING AT RUNTIME against the still-unmodified pickler/erasure code (`IllegalArgumentException: type-parameter reference 'T' has no enclosing class to qualify it` from `typeAlias()` ignoring `alias.typeParams`, and an `assertEquals` mismatch `Lkettle/emitted/AtomicRef;` vs the expected `Ljava/util/concurrent/atomic/AtomicReference;` from the un-updated erasure functions).
- **Fix:** No code fix needed — this is purely a documentation note about commit sequencing. The model-fields commit (`910cf9be`) was still committed and verified SEPARATELY from the test commit (`f2b13404`), preserving each commit's own intended scope; the actual RED evidence (all 6 tests failing, with the exact stack traces above) was captured by running `:kettle-tasty-emitter:test` (not `compileTestKotlin`) before Task 2's pickler/erasure commits landed.
- **Files modified:** none beyond what was already planned.
- **Verification:** `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.GenericTypeAliasShapeAcceptanceTest'` run before the pickler/erasure commits: `6 tests completed, 6 failed`, all five pickler-dependent tests throwing the type-parameter-reference exception above and the erasure test failing its `assertEquals`.
- **Committed in:** `f2b13404` (test), `910cf9be` (model) — kept as separate commits despite the order inversion.

---

**Total deviations:** 1 (a process/sequencing note; zero scope creep, zero architectural change, zero unplanned production-code behavior).
**Impact on plan:** None on the delivered behavior — every acceptance criterion in the plan (6/6 tests green, zero golden-byte movement, both erasure duplicates updated) is met exactly as specified; only the RED-state verification MECHANISM differed from the plan's literal `compileTestKotlin`-fails expectation.

## Issues Encountered

- This plan ran concurrently with plan 71-04 in the same Wave 2, sharing one working directory/`.git` index (not separate worktrees). Every commit in this plan used an explicit pathspec (`git commit -m ... -- <paths>`), and `git diff --cached --stat` was checked immediately before each commit to confirm it contained only this plan's own files — no cross-contamination occurred; `git log --oneline` shows 71-03's and 71-04's commits cleanly interleaved, each touching only its own files.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- A real Scala 3 consumer can now resolve a Kettle-pickled generic alias declaration and a name-based reference to it, both same-package and cross-package, with correct JVM erasure through the expansion in both erasure duplicates — the two new emitter capabilities KMP-05 needs.
- `GenericTypeAliasShapeAcceptanceTest` and `GenericTypeAliasGroundTruthTest` both stay green and untouched going forward; any future plan touching `typeAlias()`/`typeRef()`/either erasure duplicate should re-run both.
- Per this project's `kettle-gsd-plan-bookkeeping` skill, KMP-05 itself is NOT ticked in `REQUIREMENTS.md` by this plan — that remains the closing plan's (71-06) exclusive responsibility.
- `ROADMAP.md`/`STATE.md` are hand-edited in this plan's final commit, zero `gsd-tools` state/roadmap-mutating subcommand invoked, per this project's own standing discipline (the roadmap tool is documented to corrupt Kettle's phase tracking).

## Self-Check: PASSED

All 5 modified/created files confirmed present on disk with the expected content; all 4 task commits (`f2b13404`, `910cf9be`, `07d0102c`, `b71436b2`) confirmed present in `git log --oneline --all`.

---
*Phase: 71-engine-fixes-default-value-typealias-alias*
*Completed: 2026-10-07*
