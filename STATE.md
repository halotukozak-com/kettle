---
gsd_state_version: 1.0
milestone: v2.2
milestone_name: Operator Symbols + Arrow Parity
status: unknown
stopped_at: Completed 20-03-PLAN.md (v2.2 milestone shipped — all 31 requirements complete or explicitly deferred to v3)
last_updated: "2026-04-22T15:31:38.615Z"
progress:
  total_phases: 6
  completed_phases: 6
  total_plans: 13
  completed_plans: 13
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-04-19)

**Core value:** Generator NEVER produces code that doesn't compile — any Kotlin jar in, correct Scala extensions out
**Current focus:** Phase 20 — volatile-refactor-and-success-gate

## Current Position

Phase: 20 (volatile-refactor-and-success-gate) — COMPLETE
Plan: 3 of 3 (v2.2 milestone shipped 2026-04-22)

## Performance Metrics

| Metric | v2.1 Baseline | v2.2 Target |
|--------|---------------|-------------|
| Plugin tests | 198 | ≥ 198 |
| Example tests | 578 | ≥ 578 |
| Total tests | 776 | ≥ 776 |
| Generated methods | 1940 | ≥ 1950 |
| Avoidable skips | 44 | ≤ 44 |
| WrapperCompileFailed | 2 (NEL, NSet) | 0 (DONE — Phase 18 complete) |
| Plugin tests | 198 | 215 (after Phase 18) |
| parallelExecution | false | true |
| Phase 16-operator-symbol-verification P01 | 18 | 4 tasks | 6 files |
| Phase 17-duration-scala-side-ux P01 | 12 | 3 tasks | 3 files |
| Phase 18-arrow-nel-nset-wrapper-fix P01 | 2 | 2 tasks | 2 files |
| Phase 18-arrow-nel-nset-wrapper-fix P02 | 7 | 1 task | 1 file |
| Phase 19 P01 | 24 | 4 tasks | 2 files |
| Phase 19 P02 | 10 | 3 tasks | 4 files |
| Phase 19.1 P01 | 577 | 2 tasks | 1 files |
| Phase 19.1 P02 | 264 | 2 tasks | 4 files |
| Phase 19.1 P03 | 11 | 2 tasks | 7 files |
| Phase 19.1 P04 | 5 | 2 tasks | 2 files |
| Phase 20 P01 | 55 | 2 tasks | 12 files |
| Phase 20 P03 | 403 | 2 tasks | 6 files |

## Accumulated Context

### Decisions

Carrying forward all v2.0/v2.1 decisions.

v2.2 scoping decisions (locked in questioning):

- Target 4 categories ALL in scope: (1) operator symbols, (2) Arrow NEL/NonEmptySet wrapper fix, (3) ULongProgression receivers, (4) test parallelization + Duration UX
- Success metric: all 4 categories resolved (ambitious)
- Research first: investigate Phase 14 spec vs reality gap for operator symbols, NEL wrapper compile failure, ULongProgression classfile issue
- Post-v2.1 validation findings: KtorArrowDemo (c6c4dcc) ran end-to-end with 44 avoidable skips, 96% reduction, 1940 methods, 200 HTTP response

Hotfix applied between v2.1 and v2.2:

- @deprecated escape regression: `escapeForScalaStringLiteral` helper handles `\`, `"`, `\n`, `\r`, `\t` — Ktor transitive deps triggered multi-line deprecation messages
- Plugin test parallelization disabled (`Test / parallelExecution := false`) — tech debt tracked as v2.2 scope item

v2.2 roadmap decisions:

- Phase ordering: SYM investigation first (16) → Duration UX (17, lowest risk) → NEL (18) → ULR (19) → STATE refactor + gate (20, must be last)
- Phase 20 must follow 16-19: state refactor touches all components; doing it last avoids rebasing functional fixes
- NEVER add ULong progression types to `unsupportedReceiverTypes` — proven 194-test regression (ULR-02)
- Duration UX implemented as hand-written runtime module additions, zero generator changes (DUR-04)
- [Phase 16-operator-symbol-verification]: Verdict: BUG — MetadataReader lines 167-189 omit isOperator/isInfix/isInline/isDeprecated on inline class member extraction path; 0/126 mangled operators had isOperator=true pre-fix, 126/126 post-fix
- [Phase 16-operator-symbol-verification]: Symbol aliases on relay-path types (Duration, UInt, ULong, UByte, UShort) remain suppressed at WrapperGenerator.scala:355 — structural by design; WrapperGenerator.renderConflictingWrapper now uses isSafeForRelay filter to prevent cyclically-broken proxy signatures
- [Phase 17]: Duration.box-impl via reflection: Kotlin @JvmInline value class DurationKt.toDuration returns raw Long; asInstanceOf[Duration] compiles but throws ClassCastException at runtime; box-impl static method exists but Scala 3 classfile reader does not surface it as companion member; use reflection (mirrors _DurationRelay/_DurationOps generated pattern)
- [Phase 17]: Duration unbox-impl and static -impl via reflection: Duration.unbox-impl() instance method not surfaced by Scala 3 classfile reader; static toLong-impl/getInWhole*-impl etc. require raw Long parameter; use reflection in tests for both unbox and -impl static calls
- [Phase 18-arrow-nel-nset-wrapper-fix]: ListIterator and MutableListIterator map to java.util.ListIterator — JVM fictions with no independent classfile; entries placed between kotlin/collections/Iterator and Map.Entry
- [Phase 18-arrow-nel-nset-wrapper-fix P02]: referencesTypeParam recursion in WrapperGenerator was already correct — it handles nested type args via t.arguments.flatMap(_.argType); WrapperCompileFailed root cause was entirely TypeMapper gap (Plan 18-01); no behavioral change to WrapperGenerator needed
- [Phase 19]: BRANCH D-hybrid: add kotlin/ranges/ULongProgression to CodeGenerator.problematicReceivers Set (CodeGenerator.scala:51), NOT unsupportedReceiverTypes — resolves 3 kotlin_ranges_extensions.scala:135/138/139 compile errors without regression
- [Phase 19]: Option B rejected: hasConflictingKotlinClassfile pipeline is only for @JvmInline value classes (inlineClasses list); ULongProgression is a regular class, never enters WrapperGenerator pipeline
- [Phase 19]: Probe finding: Class.forName succeeds for ULongProgression at runtime (8 methods); failure is purely Dotty compile-time classfile reader traversal of ULong inline-class metadata chain
- [Phase 19]: BRANCH D-hybrid: ULongProgression AND UIntProgression added to problematicReceivers — clean compile exposed UIntProgression also fails Dotty cyclic reader via kotlin.UInt
- [Phase 19]: ULR-03/05 DEFERRED: problematicReceivers suppresses broken blocks; relay-emission path (Long/Int surrogate) needed for ≥12 new methods in follow-on plan
- [Phase 19.1]: 5 MissingFacadeClass cases fix-in-place: StringsKt___StringsJvmKt skipContainingClasses entry over-broad; real statics exist for toSortedSet/max/maxWith/min/minWith
- [Phase 19.1]: Post-fix avoidable floor: 36 (41 baseline - 5 fix-in-place); MissingFacadeClass reaches 0 after fix; other categories defer to v3
- [Phase 19.1-02]: skipContainingClasses emptied (Map.empty); individual method skips handled by missingJvmClassMethods; StringsKt___StringsJvmKt 5 real statics now generate
- [Phase 19.1-02]: elementAt/sumOf reclassified from MissingFacadeClass to MissingFacadeMethod; MissingFacadeMethod floor = 7
- [Phase 19.1-02]: No isAvoidable flips applied for any category; deferred categories stay avoidable=true for gap visibility
- [Phase 19.1-02]: FAC-04 threshold updated to <10 to reflect reclassification; SKIP-01 requirement satisfied
- [Phase 19.1-03]: DeprecatedRemoved + FacadeReplacedByOrNull isAvoidable flipped to true; @deprecated redirects emitted via tryEmitDeprecatedRedirect + buildDeprecatedRedirectDef; replacement=None entries (maxWithOrNull/minWithOrNull) moved to missingJvmClassMethods; SKIP-05/06 satisfied
- [Phase 19.1-03]: Post-emission avoidable count ~36 (DeprecatedRemoved/FacadeReplacedByOrNull no longer in skip list; they generate)
- [Phase 19.1]: PostPhaseAvoidableThreshold = 41 (floor 36 + 5 tolerance) — matches SkipReductionTest and MilestoneGateTest GATE-01a
- [Phase 19.1]: GATE-03 bumped to >= 1950: v2.2 target from ROADMAP; GATE-01b MissingFacadeClass == 0 (SKIP-01 satisfied)
- [Phase 20-01]: WrapperResult case class carries 6 fields (wrapperFiles + 5 former @volatile vars); generate() returns WrapperResult; RelayResult carries files + relayObjectNames
- [Phase 20-01]: WrapperResult.empty default param enables backward-compat for ~25 CodeGeneratorTest tests that never call WrapperGenerator
- [Phase 20-01]: setupUIntEnv() in CodeGeneratorTest returns WrapperResult so T2a-T2h tests can pass it to generateFilesFull
- [Phase 20-01]: renderConflictingWrapper now accepts conflictingClasses: Set[String]; dead stateful helpers (resolveTypeForRelay, isMangledSafeForRelay, isSafeTypeForRelay, isSafeForRelay) deleted; R-suffixed variants are the canonical implementation

### Pending Todos

None.

### Blockers/Concerns

- Operator symbol generation: Phase 14 spec promised +/-/*//%, actual output has named only. Root cause investigation needed — likely filter or emission path bug
- ULongProgression: kotlin-stdlib classfile references unsigned inline class metadata that Scala 3 Dotty classfile reader cannot parse. Cannot simply add to unsupportedReceiverTypes (breaks Phase 14 UByte/UShort operators)
- Shared `@volatile var` state (lastSkippedMethods, lastAmbiguousSkips, conflictingClassProxyObjects) couples tests — refactor to per-invocation return values

## Session Continuity

Last session: 2026-04-22T15:30:00Z
Stopped at: Completed 20-03-PLAN.md (v2.2 milestone shipped — all 31 requirements complete or explicitly deferred to v3)
Resume file: None
