---
phase: 12-type-aliases-interface-delegation
plan: 02
subsystem: api
tags: [typealias, tasty, scala3, ir-extractor, mapper, unsupported-feature, arrow]

# Dependency graph
requires:
  - phase: 12-type-aliases-interface-delegation
    provides: "12-01's frozen package-level TYPEDEF shape + PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE=true + delegation zero-code verdict"
provides:
  - "A public top-level Kotlin `typealias` is extracted (KTypeAliasDecl on KFileDecl), mapped onto the file's `<Base>$package` module as a Scala 3 `type` alias, and pickled by the pre-existing Scala3TreePickler.typeAlias() with NO pickler change"
  - "Generic aliases + unrepresentable-target aliases are refused with a located, categorized UnsupportedFeature (never silently dropped, never aborting); the underlying Scala3TypeMapping reason is propagated verbatim"
  - "TypeAliasExtractionTest / TypeAliasMappingTest / TypeAliasShapeAcceptanceTest — extraction, mapping, and real-scalac-resolves-it (both matrix legs, -Werror, negative control)"
affects: [12-03, typealias, inner-classes]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A top-level typealias is the ONLY place an alias survives extraction: Fir2Ir expands every use site, so KTypeAliasDecl carries the expanded target directly"
    - "A GENERIC alias is carried through the extractor (with its typeParameterNames) rather than filtered, because only KotlinToScala3Mapper has an UnsupportedFeature channel — the extractor has none"
    - "mapTypeAlias propagates Scala3TypeMapping.unrepresentableReason/Construct verbatim for a bad target rather than re-wording it as a generic 'type alias' message"

key-files:
  created:
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasExtractionTest.kt"
    - "kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt"
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TypeAliasShapeAcceptanceTest.kt"
  modified:
    - "kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt"
    - "kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt"
    - "kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt"
    - "kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md"

key-decisions:
  - "KTypeAliasDecl carries typeParameterNames (4-field), deviating from 12-RESEARCH §1's 3-field proposal — the extractor has no UnsupportedFeature channel, so a generic alias must reach the mapper to be refused there"
  - "Alias cycles: kotlinc's own frontend rejects them (RECURSIVE_TYPEALIAS_EXPANSION) before IR — measured, so NO Kettle-side cycle-refusal path exists and none was added"
  - "Scala3TreePickler.kt was NOT modified — PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE=true (12-01), so the $package-object route reuses typeAlias() verbatim"

patterns-established:
  - "Generic typealias -> UnsupportedConstruct.TYPE_ALIAS with a type-lambda-gap reason; bad-target typealias -> the propagated underlying reason"

requirements-completed: []

# Metrics
duration: 60min
completed: 2026-08-31
---

# Phase 12 Plan 02: Type-Alias Emission Summary

**A public top-level Kotlin `typealias` now survives IR extraction (`KTypeAliasDecl`), maps onto the file's `<Base>$package` module as a Scala 3 `type` alias resolvable by real scalac on both matrix legs, and generic / unrepresentable-target aliases are refused with a located diagnostic — all with zero pickler change.**

## Performance

- **Duration:** ~60 min (three tasks + one deviation commit; two full ~8–10 min Gradle gates)
- **Started:** 2026-08-31
- **Completed:** 2026-08-31
- **Tasks:** 3
- **Files modified:** 8 (3 production, 3 new test files, 2 deviation test/baseline files)

## Accomplishments

- `KTypeAliasDecl` + `KFileDecl.topLevelTypeAliases`; `hasTopLevelDeclarations` now counts a typealias, so a typealias-only file still gets a `$package` unit.
- `IrModuleExtractor` gained an `is IrTypeAlias` arm (PUBLIC-only) replacing the silent `else -> Unit` drop; it carries the expanded target, the type-parameter names, and a real source location.
- `KotlinToScala3Mapper.mapTypeAlias` populates `Scala3ObjectDef.typeAliases` on the `$package` module; the emission guard now also fires on `typeAliases.isNotEmpty()`.
- Generic aliases refused as `TYPE_ALIAS` (type-lambda gap); unrepresentable-target aliases propagate `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct` verbatim (e.g. a `@JvmInline value class` target → `VALUE_CLASS`).
- Real scalac resolves a Kettle-pickled monomorphic AND `kotlin.jvm.functions.Function1` top-level alias under `-Werror` on 3.8.4 and 3.3.8, with a negative control proving the TASTY is genuinely read and a `TastyInspector` check that `Name`/`Handler` are declared members of `Aliases$package`.
- Alias cycles measured: kotlinc rejects `typealias A = B; typealias B = A` at the frontend — no Kettle path needed or added.
- `Scala3TreePickler.kt` byte-identical to its pre-plan state.

## Task Commits

1. **Task 1: un-drop top-level typealias in the IR extractor** — `3063729` (feat)
2. **Task 2: map the alias into the `$package` module + refusals** — `23013a9` (feat)
3. **Task 3: real scalac resolves a Kettle-pickled top-level type alias** — `82e3184` (test)
4. **Deviation: update Arrow ratchet for the generic-typealias refusal** — `b6ebee1` (test)

_TDD tasks 1 & 2: tests were written alongside the production change in a single commit each (the plan's `<files>` names one new test file per task; the model/extractor and mapper changes are compile-coupled to their tests)._

## Files Created/Modified

- `kettle-model/.../intermediate/KotlinDecls.kt` — `KTypeAliasDecl`, `KFileDecl.topLevelTypeAliases`, extended `hasTopLevelDeclarations`.
- `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` — `is IrTypeAlias` extraction arm; stale drop comment removed; `facadeInternalName` comment notes a typealias-only file has no facade.
- `kettle-mapper/.../KotlinToScala3Mapper.kt` — `mapTypeAlias` + `$package` `typeAliases` wiring + emission-guard extension + refusals.
- `kettle-compiler-plugin/.../TypeAliasExtractionTest.kt` — 6 real-kotlinc extraction tests incl. the alias-cycle measurement.
- `kettle-mapper/.../TypeAliasMappingTest.kt` — 7 hand-built-`KModule` mapping/refusal tests.
- `kettle-tasty-emitter/.../TypeAliasShapeAcceptanceTest.kt` — 3 real-scalac shape-acceptance tests (both legs).
- `kettle-compiler-plugin/.../ArrowIorAcceptanceTest.kt` — `IorNel` now expects the located generic-alias refusal (was: expects none). **Deviation.**
- `kettle-compiler-plugin/.../resources/arrow/ARROW-COVERAGE-BASELINE.md` — `unsupportedCount` 122→128, `type alias` row 0→6, `emittedTastyCount` 33→34, Phase 12 note. **Deviation.**

## Decisions Made

- **`KTypeAliasDecl(name, target, typeParameterNames, location)` — 4 fields, not 12-RESEARCH §1's 3.** The extractor has no `UnsupportedFeature` channel (it never constructs one; the registry is populated exclusively by `KotlinToScala3Mapper.refuse`). A generic alias must therefore be carried to the mapper — with its type-parameter names — to be refused there with a located diagnostic, instead of being silently filtered in the extractor.
- **Alias cycles: no Kettle path.** Measured — kotlinc's frontend rejects `typealias A = B; typealias B = A` with its own recursive-typealias diagnostic before IR is built. `UnsupportedConstruct.TYPE_ALIAS` is not used for cycles and no dead code exists for them.
- **`12-DELEGATION-PROBE.md` said `delegation zero-code: yes`** — this plan is typealias-only and touched nothing delegation-related.
- **`Scala3TreePickler.kt` unmodified** — confirmed byte-identical; the `$package`-object route (`Scala3ObjectDef.typeAliases` → `typeAlias()`) was already correct per 12-01's `PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true`.
- **NO requirement IDs ticked** — `requirements: []`. `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` are UNCHANGED (verified `git diff --name-only db09777 HEAD | grep -c 'REQUIREMENTS.md\|FEATURE-PARITY.md'` = 0). 12-03 ticks TYPEALIAS-01/02 + DELEG-01.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Two pre-existing Arrow tests encoded the now-obsolete "typealias silently dropped" contract**
- **Found during:** Task 3 (full plan gate `./gradlew build --continue -PscalaTestVersion=3.8.4`)
- **Issue:** `ArrowIorAcceptanceTest.what kettle emitted for arrow Ior` asserted NO diagnostic ever names the `IorNel` typealias ("typealiases are silently skipped, not diagnosed"). `ArrowModuleCompileSmokeTest.arrow coverage does not regress` ratchets `out.kettleWarnings.size <= baseline.unsupportedCount` and the count rose 122 → 128. Both are the *direct, intended* consequence of this plan's must-have "a generic `typealias` is refused with a located, categorized diagnostic — never silently dropped".
- **Fix:** Measured the real breakdown (throwaway test, removed): the +6 are all `type alias` category — 6 generic public typealiases in vendored Arrow (`arrow.atomic.Atomic`, `arrow.core.EitherNel`, `arrow.core.IorNel`, `arrow.core.Nel`, `arrow.core.raise.Effect`, `arrow.core.raise.EagerEffect`). `emittedTastyCount` rose 33 → 34 (a monomorphic-alias-only file now emits its `$package`). Updated `ARROW-COVERAGE-BASELINE.md` deliberately (its own documented mechanism: "If this rise is intended … update … deliberately") — `unsupportedCount: 128`, `type alias` row `6`, `emittedTastyCount: 34`, added a dated Phase 12 note. Rewrote the `IorNel` assertion to expect exactly the located generic-alias refusal.
- **Files modified:** `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowIorAcceptanceTest.kt`, `kettle-compiler-plugin/src/test/resources/arrow/ARROW-COVERAGE-BASELINE.md`
- **Verification:** `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.ArrowModuleCompileSmokeTest' --tests 'dev.kettle.plugin.ArrowIorAcceptanceTest' -PscalaTestVersion=3.8.4` green; full gate green.
- **Committed in:** `b6ebee1`

---

**Total deviations:** 1 auto-fixed (1 bug — obsolete-contract test + ratcheted baseline).
**Impact on plan:** Necessary — the failing tests asserted the exact old behavior this plan deliberately replaces. No scope creep: two test-only files, no production code beyond the three named, no pickler, no reformatting. `git diff --name-only db09777 HEAD` = the 6 named files + these 2.

## Issues Encountered

- The Task 3 `kotlin.jvm.functions.Function1` alias target is not on the `scalaOracle` classpath (kettle-tasty-emitter has no kotlin-stdlib there). Resolved by resolving the stdlib jar at test runtime via `Class.forName("kotlin.jvm.internal.Intrinsics").protectionDomain.codeSource` and passing it as `extraClasspath` — the same idiom `FunctionTypeAcceptanceTest` uses. No build-script change.

## Next Phase Readiness

- 12-03 can close the phase: tick TYPEALIAS-01, TYPEALIAS-02, DELEG-01 with rung-3 acceptance tests + full both-legs gate + showcases. `typealias` emission is proven end-to-end here; delegation needs acceptance tests only (12-01 verdict).

## Self-Check: PASSED

- All 3 created test files + 5 modified files exist on disk.
- Commits `3063729`, `23013a9`, `82e3184`, `b6ebee1` present in `git log`.
- `Scala3TreePickler.kt` NOT in `git diff --name-only db09777 HEAD`.
- `REQUIREMENTS.md` / `FEATURE-PARITY.md` NOT in the diff.
- Full plan gate `./gradlew build --continue -PscalaTestVersion=3.8.4` — BUILD SUCCESSFUL (8m 5s).
- Named tripwires green: `Scala3TreePicklerTest`, `NestedClassShapeAcceptanceTest`, `MirrorAcceptanceTest`, `*TastyQueryReadBackTest*`.

---
*Phase: 12-type-aliases-interface-delegation*
*Completed: 2026-08-31*
