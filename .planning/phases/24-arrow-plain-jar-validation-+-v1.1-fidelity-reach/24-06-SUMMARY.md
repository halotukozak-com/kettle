---
phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach
plan: 06
subsystem: testing
tags: [metadata-frontend, consumer-side-tasty, fidelity-reach, inner-classes, value-classes, unsigned-primitives, differential-test, scala3, reach-ledger]

requires:
  - phase: 24-05
    provides: "reachFixture source set (kettle.reach.*) + FidelityReachProofTest / FidelityReachDifferentialTest; the XS-S v1.1 fidelity batch"
  - phase: 24-01
    provides: "MetadataTypeMapper.classifierRef dot-vs-$ fix (underpins nested value-class-typed refs) + toAsmInternalName promoted internal"
  - phase: v1.1/13
    provides: "the IR-path inner-class Option-B behaviour (outer folded as leading ctor param) + the isOuterGeneric refusal -- the oracle"
  - phase: v1.1/17
    provides: "the IR-path @JvmInline value-class top-level-fun slice (erase-everywhere + mangled-name forwarder) + the FUTURE-05 located refusal for every deeper shape"
  - phase: v1.1/16
    provides: "GENINFER-02 + the class X : Interface<Concrete> APPLIEDtpt/162 residual pickler gap (refused, not fixed)"
provides:
  - "InnerAndValue.kt -- the M-batch reach surface (inner classes + @JvmInline value class slice + applied-parent) as one plain-kotlinc jar"
  - "InnerClassConsumerProofTest -- rung-3 inner-class proof (Outer.Inner SHIPPED; GenericOuter.View LOCATED SKIP), both Scala 3 legs"
  - "ValueClassConsumerProofTest -- rung-3 value-class-slice proof (render/mint, slugify, twice SHIPPED; idCount FUTURE-05; AppliedIntRepo APPLIEDtpt/162), both legs"
  - "InnerClassDifferentialTest -- metadata front-end $outer synthesis vs the Phase-13 IR oracle, normalized-KModule equivalence"
  - "24-REACH-LEDGER.md -- the complete per-construct CPARITY-06 ship/skip/refuse record (24-05 + 24-06), the closing plan's input"
  - "MetadataClassExtractor: the value-class/annotation-class declaration skip is now LOCATED at its own SourceFile (last unlocated front-end diagnostic closed)"
affects: [24-07]

tech-stack:
  added: []
  patterns:
    - "Inner-class rung-3: construct via the folded leading outer param (`new Outer.Inner(o, n)`), assert a method that reads BOTH outer + inner state; identity control with two distinct outers"
    - "Value-class rung-3: call the top-level fun with a bare erased-underlying literal (`render(mint(42L))`); the value class name never appears consumer-side"

key-files:
  created:
    - kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt
    - .planning/phases/24-arrow-plain-jar-validation-+-v1.1-fidelity-reach/24-REACH-LEDGER.md
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FidelityReachDifferentialTest.kt

key-decisions:
  - "Inner classes SHIP: the metadata front-end's $outer synthesis (MetadataClassExtractor.OUTER_BASE_NAME / isOuterGeneric -- 'fully general but UNTESTED' since Phase 20) matches the Phase-13 IR oracle's normalized KModule byte-for-byte for the single-level non-generic-outer case, ZERO front-end logic change"
  - "The nested-plain-class val-accessor gap is NOT a front-end population gap -- the front-end extracts the property faithfully; name() vs getName() is a frozen shared-mapper/emitter nested-class accessor-name choice. Recorded as a located, narrow v1.1-boundary limitation; every reach construct that touches it ships its verdict via method calls / structural use, not a nested val read"
  - "One front-end fix: the value-class/annotation-class declaration skip is now located at its own SourceFile (it was the last unlocated front-end diagnostic; 'never a silent/unlocated gap'). KDoc-only otherwise -- no logic change to the $outer path"
  - "The plan's literal APPLIEDtpt/162 fixture (class Wrapper : Comparable<Wrapper>) does not reproduce the gap on the metadata path -- kotlin/Comparable is a compiler built-in dropped by the supertype partition. Substituted a user generic interface (class AppliedIntRepo : GRepo<Int>)"

patterns-established:
  - "24-REACH-LEDGER.md: the per-construct three-way outcome table with the executed value or the verbatim located diagnostic -- 24-07 folds it into 24-GATE-EVIDENCE.md + FEATURE-PARITY.md"

requirements-completed: []

duration: ~40min
completed: 2026-09-06
---

# Phase 24 Plan 06: v1.1 Fidelity Reach (M batch) Summary

**Inner classes execute rung-3 on both Scala 3 legs from a plain-kotlinc jar -- the FIRST fixture exercise of the metadata front-end's `$outer`-param synthesis, matching the Phase-13 IR oracle byte-for-byte -- and the `@JvmInline value class` top-level-`fun` slice (primitive + `String` underlying + an unsigned primitive) erases and executes; the generic-outer inner class, every deeper value-class shape, and `class X : Interface<Concrete>` are located skips / refusals; `24-REACH-LEDGER.md` records every v1.1 construct's consumer-path outcome.**

## Performance

- **Duration:** ~40 min
- **Started:** 2026-09-06T19:30:00Z
- **Completed:** 2026-09-06T20:10:00Z
- **Tasks:** 3
- **Files modified:** 7 (1 fixture + 3 test classes + 1 front-end file + 1 existing differential test + 1 ledger)

## Accomplishments

- **Inner classes SHIPPED, both legs.** `new Outer.Inner(o, 5).describe()` = `"x:5"` (reads BOTH outer `tag` and inner `n` -- the folded `$outer` param, Option B); identity control `"a:1|b:2"` (two distinct outers). `MetadataClassExtractor.OUTER_BASE_NAME` / `isOuterGeneric` -- "fully general but UNTESTED" per its own KDoc since Phase 20 -- is fixture-exercised for the first time and produces a normalized `KModule` **byte-identical to the Phase-13 IR oracle** for `Outer.Inner` (`InnerClassDifferentialTest`). **Zero front-end logic change.**
- **Inner class of a generic outer (`isOuterGeneric`): LOCATED SKIP**, both legs -- the frozen shared mapper's `INNER_CLASS` diagnostic (`kettle.reach.View: "an inner class of a generic outer captures the outer's type parameters..." [at InnerAndValue.kt]`); `GenericOuter$View.class` present for Java-interop. Both paths carry `isOuterGeneric=true` -- refused identically to the IR path.
- **`@JvmInline value class` top-level-`fun` slice SHIPPED, both legs.** `render(mint(42L))` = `"user-42"` (value class over `Long`, erases everywhere); `slugify("Hello")` = `"hello"` (over `String`); `twice(21)` = `42` (`kotlin.UInt` rides the same erase+mangle, RAW round-trip only). The metadata front-end already populates `isValueClass` / `valueClassUnderlying` for a value-class-typed param -- **zero mapper/emitter spec-population needed**.
- **Every deeper value-class shape REFUSED with the located `FUTURE-05` diagnostic** -- `idCount(List<UserId>)` (generic position): `"kettle.reach.UserId is a @JvmInline value class; its real compiled ABI ... is not representable [at InnerAndValue.kt] [@JvmInline value class; tracked as FUTURE-05]"`.
- **`class X : Interface<Concrete>` REFUSED** (`AppliedIntRepo : GRepo<Int>`) -- consumer compile fails loudly with the pre-existing `Scala3TreePickler` `APPLIEDtpt`/162 gap (`scala.MatchError: 162`), asserted, NOT fixed.
- **`24-REACH-LEDGER.md`** -- the full per-construct CPARITY-06 record: all 10 v1.1 construct groups have a shipped slice; one LOCATED SKIP (generic-outer inner class); a bounded set of pre-existing refusals matching the IR path; the `classifierRef` gap CLOSED (24-01); EXTRACT-02 `PermittedSubclasses` still-deferred with the measured reason.

## Per-Construct Outcome (M batch -- see 24-REACH-LEDGER.md for the full table)

| Construct | Outcome | Evidence |
|---|---|---|
| Inner class, single-level, non-generic outer | **SHIPPED** both legs | `new Outer.Inner(o, 5).describe()` = `"x:5"`; identity control `"a:1|b:2"`; differential vs Phase-13 IR oracle byte-identical |
| Inner class of a generic outer (`isOuterGeneric`) | **LOCATED SKIP** both legs | frozen mapper `INNER_CLASS` diagnostic at `InnerAndValue.kt`; `GenericOuter$View.class` Java-interop fallback |
| `@JvmInline value class` over a primitive, top-level fun | **SHIPPED** both legs | `render(mint(42L))` = `"user-42"` |
| `@JvmInline value class` over `String`, top-level fun | **SHIPPED** both legs | `slugify("Hello")` = `"hello"` |
| Unsigned primitive (`kotlin.UInt`), top-level fun | **SHIPPED** both legs | `twice(21)` = `42` (raw round-trip) |
| Value class in generic position (`List<UserId>`) | **REFUSED (FUTURE-05)** located | `function InnerAndValue.idCount: ... not representable [at InnerAndValue.kt] [... FUTURE-05]` |
| Value-class DECLARATION (`UserId` / `Slug`) | skipped, now **LOCATED** | front-end out-of-scope guard, mirrors `IrModuleExtractor`'s value-class early-return |
| `class X : Interface<Concrete>` (`AppliedIntRepo : GRepo<Int>`) | **REFUSED (APPLIEDtpt/162)** | consumer compile fails loudly `scala.MatchError: 162`; NOT fixed |

## Task Commits

1. **Task 1: inner classes rung-3 both legs + Phase-13 IR-oracle differential** -- `1dd4104` (feat)
2. **Task 2: value-class top-level-fun slice + APPLIEDtpt/162 refusal** -- `824dc68` (feat)
3. **Task 3: 24-REACH-LEDGER.md** -- part of the plan-metadata commit (docs)

**Plan metadata:** (this commit -- SUMMARY + LEDGER + STATE + ROADMAP)

## Files Created/Modified

- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` -- `Outer.Inner` / `GenericOuter.View` (inner classes); `UserId` / `Slug` value classes + `mint` / `render` / `slugify` / `twice` / `idCount` top-level funs; `AppliedIntRepo : GRepo<Int>`.
- `kettle-testkit/src/test/.../consumer/InnerClassConsumerProofTest.kt` -- rung-3 inner-class proof, both legs.
- `kettle-testkit/src/test/.../consumer/ValueClassConsumerProofTest.kt` -- rung-3 value-class-slice proof + FUTURE-05 + APPLIEDtpt/162, both legs.
- `kettle-compiler-plugin/src/test/.../InnerClassDifferentialTest.kt` -- `$outer` synthesis vs the Phase-13 IR oracle.
- `kettle-metadata-frontend/src/main/.../MetadataClassExtractor.kt` -- value-class/annotation-class declaration skip now LOCATED (2-line change: `location` computed before the guard); KDoc updated (`OUTER_BASE_NAME` / `outerTypeRefOf` -- Plan 24-06 discharged the "Phase 21+ owns exercising it" note).
- `kettle-compiler-plugin/src/test/.../FidelityReachDifferentialTest.kt` -- tolerate the now-located value-class-declaration skip as benign (mirrors the IR early-return), alongside the existing `MemberKind.DELEGATION` allowance.
- `.planning/phases/24-.../24-REACH-LEDGER.md` -- the per-construct CPARITY-06 ledger.

## Decisions Made

See frontmatter `key-decisions`. Highlights: inner classes ship with zero front-end logic change; the nested-plain-class `val`-accessor gap is a frozen-mapper/emitter concern, not a front-end gap -- recorded as a located v1.1-boundary limitation (no construct verdict depends on it); one minimal front-end fix to locate the last unlocated diagnostic.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] The plan's literal `APPLIEDtpt`/162 fixture (`class Wrapper : Comparable<Wrapper>`) cannot reproduce the gap on the metadata path**
- **Found during:** Task 2
- **Issue:** `kotlin/Comparable` is a compiler built-in with no `.class` file; `MetadataClassExtractor`'s supertype partition resolves each non-`Any` supertype against the classpath and DROPS `Comparable<Wrapper>` (unresolvable), so `Wrapper` maps as a plain class with no applied parent -- the consumer compiles fine, no `162`.
- **Fix:** Substituted a USER generic interface -- `class AppliedIntRepo(private val n: Int) : GRepo<Int>` (`GRepo<T>` is declared in `ReachSurface.kt`). `GRepo` resolves, so the applied class-path mixin parent is genuinely emitted and the `APPLIEDtpt`/162 unpickle gap fires as intended (`scala.MatchError: 162`). Recorded verbatim in the fixture KDoc and `24-REACH-LEDGER.md` row 10.
- **Files modified:** `InnerAndValue.kt`, `ValueClassConsumerProofTest.kt` (both test-scope).
- **Verification:** `ValueClassConsumerProofTest` green both legs; the consumer compile fails loudly with the 162 gap.
- **Committed in:** `824dc68` (Task 2 commit)

**2. [Rule 3 - Blocking] The value-class DECLARATION skip was the one unlocated front-end diagnostic; adding value classes to the shared `reachFixture` broke `FidelityReachProofTest` / `FidelityReachDifferentialTest`**
- **Found during:** Task 2
- **Issue:** `MetadataClassExtractor.extractClass`'s out-of-scope guard skipped a `@JvmInline value class` declaration with `KSourceLocation.UNKNOWN` -- unlocated. `FidelityReachProofTest.the reach fixture derives` asserts every front-end diagnostic is located; `FidelityReachDifferentialTest.the metadata path reports only located, benign diagnostics` asserts nothing but `MemberKind.DELEGATION`. Both broke the moment `UserId` / `Slug` entered the fixture.
- **Fix:** (a) `kettle-metadata-frontend/src/main` (IN SCOPE) -- compute `location = locationOf(classFile.node)` BEFORE the guard and pass it to `diagnostics.skip(...)` instead of `KSourceLocation.UNKNOWN` (2 lines). The skip is now located at the declaration's own `SourceFile`, mirroring the milestone principle "never a silent/unlocated gap". `ANNOTATION_CLASS` / `ENUM_ENTRY` skips are located too (same line). (b) `FidelityReachDifferentialTest` (24-05's, this plan extends it per the plan text) -- tolerate the now-located `"out of scope ... value class"` skip as benign alongside `MemberKind.DELEGATION` (the IR path's own value-class early-return emits nothing, so the skip is a front-end courtesy, not a divergence).
- **Verification:** `checkFrontendPurity` / `checkModelPurity` green; `kettle-metadata-frontend:test` green; `ArrowConsumerProofTest` green on 3.3.8 (no Arrow value class is declared in `Either.kt`/`Option.kt`/`Ior.kt`, so the required-surface filter is unaffected); `FidelityReachProofTest` / `FidelityReachDifferentialTest` / `InnerClassDifferentialTest` green both legs.
- **Files modified:** `MetadataClassExtractor.kt` (src/main), `FidelityReachDifferentialTest.kt` (test).
- **Committed in:** `824dc68` (Task 2 commit)

---

**Total deviations:** 2 auto-fixed (1 × Rule 1 fixture correction, 1 × Rule 3 blocking -- one 2-line front-end locate + one test-tolerance extension).
**Impact on plan:** No scope creep. The one `src/main` change is `kettle-metadata-frontend` (in scope), 2 lines, and strictly improves diagnostic location -- no `$outer` logic touched, no mapper/pickler/emitter change. `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` byte-unchanged.

## Issues Encountered

- **Pitfall G (24-RESEARCH) -- "inner-class `$outer` synthesis has never run against a real fixture; budget debugging."** It cleared on the first run: the `Outer.Inner` normalized `KModule` matched the Phase-13 IR oracle byte-for-byte with zero front-end change. The one documented divergence -- the generic-outer `View`'s folded-param type args (IR attaches `GenericOuter<T>`, the metadata path builds `GenericOuter` from the ASM internal name only) -- is immaterial: both frozen mappers refuse `View` on `isOuterGeneric` before it reaches TASTY.
- **Nested-plain-class `val`-accessor gap (24-04 → 24-05):** assessed (24-06 owns the inner/nested paths). Not a front-end population gap -- it is a frozen shared-mapper/emitter nested-class accessor-name choice (`name()` vs kotlinc `getName()`). Recorded in `24-REACH-LEDGER.md` as a located, narrow v1.1-boundary limitation; every affected construct ships its verdict via method calls / structural use, so no verdict changed. Closing it is a v1.3 shared-mapper change.

## Next Phase Readiness

- CPARITY-06's reach is complete: `24-REACH-LEDGER.md` records every v1.1 construct's consumer-path outcome (10/10 groups have a shipped slice; 1 LOCATED SKIP; a bounded set of IR-path-matching refusals). 24-07 folds it into `24-GATE-EVIDENCE.md` + `FEATURE-PARITY.md` and ticks CPARITY-06 (+ CVALID-01/02).
- `requirements: []` -- `REQUIREMENTS.md` untouched by this plan.
- Frozen `src/main` (`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer`) byte-unchanged across 24-05 + 24-06.

---
*Phase: 24-arrow-plain-jar-validation-+-v1.1-fidelity-reach*
*Completed: 2026-09-06*

## Self-Check: PASSED

- `kettle-testkit/src/reachFixture/kotlin/kettle/reach/InnerAndValue.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/InnerClassConsumerProofTest.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ValueClassConsumerProofTest.kt` — FOUND
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InnerClassDifferentialTest.kt` — FOUND
- `.planning/phases/24-.../24-REACH-LEDGER.md` — FOUND
- Commits `1dd4104` (Task 1), `824dc68` (Task 2) — FOUND
- `git status --porcelain` on `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-consumer` `src/main` — EMPTY
- `git diff -- .planning/REQUIREMENTS.md` — EMPTY (this plan ticks nothing)
- `InnerClassConsumerProofTest` / `ValueClassConsumerProofTest` — green on 3.3.8 AND 3.8.4, strictly sequential
- `InnerClassDifferentialTest` / `FidelityReachDifferentialTest` — green (in the full `:kettle-compiler-plugin:test`, BUILD SUCCESSFUL in 8m 33s, 0 failures — the whole differential suite unregressed by the `MetadataClassExtractor` locate fix)
- `ArrowConsumerProofTest` — green on 3.3.8 (front-end locate fix does not touch Arrow's required surface)
- `checkFrontendPurity` / `checkModelPurity` — green
