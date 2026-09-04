---
phase: 12-type-aliases-interface-delegation
plan: 01
subsystem: testing
tags: [typealias, tasty, interface-delegation, ground-truth, mirror, scala3, kotlinc, asm]

# Dependency graph
requires:
  - phase: 11-retroactive-formalization-row-27-spike
    provides: "the MEASUREMENT-ONLY ground-truth idiom (Row27GroundTruthTest), the dual-channel acceptance assertion"
provides:
  - "TypeAliasGroundTruthTest.kt — frozen real-scalac package-level monomorphic + function-type alias TYPEDEF shapes, the $package-module-membership boolean, and execution-proven Mirror/match transparency, both matrix legs"
  - "InterfaceDelegationProbeTest.kt — frozen kotlinc DELEGATED_MEMBER forwarder members/flags, the $$delegate_0 field, the extractor outcome, and the resolved generic-supertype behavior"
  - "12-DELEGATION-PROBE.md — machine-readable verdicts: delegation zero-code: yes / generic-supertype delegation: resolved"
affects: [12-02, 12-03, typealias, interface-delegation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Package-level Scala 3 type alias measured to live inside the <File>$package$ module-class TEMPLATE, not as a direct PACKAGE child — confirms 12-02 reuses Scala3ObjectDef.typeAliases with no new pickler branch"
    - "kotlinc interface-delegation forwarders are plain public methods (no ACC_SYNTHETIC/ACC_BRIDGE) that pass IrModuleExtractor.isEligibleMember() unchanged — DELEG-01 is zero production code"

key-files:
  created:
    - "kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TypeAliasGroundTruthTest.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationProbeTest.kt"
    - ".planning/phases/12-type-aliases-interface-delegation/12-DELEGATION-PROBE.md"
  modified: []

key-decisions:
  - "12-02 scope is typealias-only: interface delegation needs no production change (measured zero-code)"
  - "12-02 uses the $package-object route (Scala3ObjectDef.typeAliases), no new pickler branch — PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true on both legs"
  - "Monomorphic generic-supertype delegation (by to GRepo<Int>) is free — forwarder and extracted model both carry the resolved kotlin.Int; not refused"

patterns-established:
  - "Alias TYPEDEF carries no TEMPLATE — the structural property that distinguishes an alias from a class, asserted explicitly"

requirements-completed: []

# Metrics
duration: 35min
completed: 2026-08-31
---

# Phase 12 Plan 01: Type-Alias Ground Truth & Interface-Delegation Probe Summary

**Real scalac pickles a package-level `type` alias as a bare `TYPEDEF` (no `TEMPLATE`) inside the `<File>$package$` module-class `TEMPLATE`, it is execution-proven transparent to `Mirror` derivation and `match`, and kotlinc's interface-delegation forwarders pass `IrModuleExtractor` unchanged — so 12-02 is typealias-only and needs no new pickler branch.**

## Performance

- **Duration:** ~35 min
- **Started:** 2026-08-31
- **Completed:** 2026-08-31
- **Tasks:** 3
- **Files modified:** 3 (all new; 0 production)

## Accomplishments

- `TypeAliasGroundTruthTest` freezes, identical on 3.3.8 and 3.8.4:
  - `MONOMORPHIC_ALIAS_TAGS = [TYPEDEF, IDENTtpt, TYPEREF, SHAREDtype]` for `type Name = Box`
  - `FUNCTION_TYPE_ALIAS_TAGS = [TYPEDEF, APPLIEDtpt, TYPEREF(Function1), SHAREDtype, IDENTtpt, TYPEREF, TERMREFpkg, IDENTtpt, TYPEREF, TERMREF, SHAREDtype]` for `type F = Int => String`
  - `MONOMORPHIC_ALIAS_HAS_NO_TEMPLATE = true`, `PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true`
- Transparency proven by real JVM EXECUTION under `-Werror`: `summon[Mirror.ProductOf[B]]` + `case Box(v)` through `type B = Box` returns `"7|9"`, both legs.
- `InterfaceDelegationProbeTest` freezes the `Store` forwarder set, the `$$delegate_0` field, `FORWARDERS_ARE_ACC_SYNTHETIC = false` / `FORWARDERS_ARE_ACC_BRIDGE = false`, the extractor outcome (find/count/cursor survive, cursor mutable, delegate field dropped and absent from TASTY, dual-channel clean), and `GSTORE_PICK_EXTRACTED_RETURN_TYPE = kotlin.Int` (resolved).
- `12-DELEGATION-PROBE.md` written with `delegation zero-code: yes` and `generic-supertype delegation: resolved` on their own lines, plus 12-02 / 12-03 scope.

## Task Commits

1. **Task 1 + 2: measure real-scalac package-level type-alias shape + transparency** - `162d985` (test)
2. **Task 3: probe kotlinc DELEGATED_MEMBER forwarders + write zero-code verdict** - `9e090a7` (test)

## Files Created/Modified

- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TypeAliasGroundTruthTest.kt` - MEASUREMENT-ONLY ground truth: monomorphic + function-type package-level alias shapes, `$package$`-membership boolean, Mirror/match transparency by execution
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationProbeTest.kt` - MEASUREMENT-ONLY probe: ASM forwarder bytecode + flags, extractor outcome, TASTY delegate-field-absence, generic-supertype return type
- `.planning/phases/12-type-aliases-interface-delegation/12-DELEGATION-PROBE.md` - the written zero-code verdict 12-02 branches on

## Measured vs `12-RESEARCH.md` § 2 expectation

`12-RESEARCH.md` § 2 predicted "a bare `TYPEDEF(name)` with a type RHS, no `TEMPLATE`, as a member of the `<File>$package` module". **Confirmed, not refuted**, with one naming precision: the enclosing module CLASS `TYPEDEF` is named `Alias$package$` (trailing `$`), and the alias `TYPEDEF`s sit directly in its `TEMPLATE` alongside the synthetic `<init>` / `writeReplace` DEFDEFs. The Open Question ("direct `PACKAGE` child vs `$package` module member?") is resolved: **`$package` module member** on both legs.

Transparency: **worked.** Real scalac accepted and executed `Mirror.ProductOf` + `case Box(v)` through a bare top-level `type` alias; the phase's "cheap additive construct" premise holds.

Delegation: `delegation zero-code: yes`. `generic-supertype delegation: resolved` (`GStore.pick` extracts as `kotlin.Int`, forwarder `pick()Ljava/lang/Integer;` + erased bridge).

## Scope handed to 12-02

**typealias-only.** Extractor `IrTypeAlias` arm + `KTypeAliasDecl` + `KFileDecl.topLevelTypeAliases` + `hasTopLevelDeclarations` extension; mapper `mapTypeAlias` + `$package` `typeAliases` population + typealias-only-file guard; refusals. **No pickler change. No delegation production change** (12-03 covers DELEG-01 with acceptance tests only, including the monomorphic generic-supertype case).

## Decisions Made

- 12-02 is typealias-only — interface delegation confirmed zero production code.
- 12-02 reuses `Scala3ObjectDef.typeAliases` / the `$package`-object route with no new pickler branch (`PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true`).
- Monomorphic generic-supertype delegation is not refused — the resolved type argument flows through.

## Deviations from Plan

None - plan executed exactly as written. Tasks 1 and 2 target the same new file (`TypeAliasGroundTruthTest.kt`) and were committed together in `162d985` (per the plan's own `<files>` structure, which names that one file for both tasks).

## Issues Encountered

- First measurement run: the `$package` module CLASS TYPEDEF is named `Alias$package$`, not `Alias$package` (the latter is the module VALDEF). The membership finder was corrected to locate the enclosing `TYPEDEF` whose `TEMPLATE` contains the alias, then compare its name. Purely a test-side fix; no production impact.

## Bookkeeping

- NO requirement IDs ticked (`requirements: []`). `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` UNCHANGED — verified `git diff --name-only | grep -c 'REQUIREMENTS.md\|FEATURE-PARITY.md'` = 0.
- ZERO production code changed — `git status --porcelain kettle-*/src/main` empty at every task boundary and at plan close.
- Full plan gate `./gradlew build --continue -PscalaTestVersion=3.8.4` green (9m 22s).

## Next Phase Readiness

12-02 can proceed with a fully-scoped, measured target: the frozen alias TYPEDEF shapes, the `$package` route confirmation, and the zero-code delegation verdict. No re-measurement needed.

## Self-Check: PASSED

- All 4 created files/artifacts exist on disk.
- Both task commits (`162d985`, `9e090a7`) present in git history.
- `TypeAliasGroundTruthTest`: 3 `@Test`, green on 3.8.4 and 3.3.8.
- `InterfaceDelegationProbeTest`: 4 `@Test`, green on 3.8.4.
- `12-DELEGATION-PROBE.md`: both machine-readable verdict lines present, no `...` placeholder rows.
- `git status --porcelain kettle-*/src/main` empty; `REQUIREMENTS.md` / `FEATURE-PARITY.md` untouched.
- Full plan gate `./gradlew build --continue -PscalaTestVersion=3.8.4` green.

---
*Phase: 12-type-aliases-interface-delegation*
*Completed: 2026-08-31*
