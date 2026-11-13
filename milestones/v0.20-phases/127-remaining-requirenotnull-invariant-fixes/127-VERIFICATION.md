---
phase: 127-remaining-requirenotnull-invariant-fixes
verified: 2026-11-06T18:00:00Z
status: passed
score: 5/5 success criteria verified; 4/4 requirements satisfied
retroactive: true
retroactive_reason: >
  Phase 127 was executed, gated, and closed during manual wave orchestration
  earlier in this session. No gsd-verifier was spawned at close time. This
  verification was produced after the fact, reading the phase's own
  PLAN/SUMMARY/GATE-EVIDENCE files and the live source tree, per the
  orchestrator's request to fill the VERIFICATION.md gap ahead of
  /gsd:audit-milestone for v0.20.
---

# Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes Verification Report

**Phase Goal:** The 4 smaller, independent `requireNotNull`/`!!` sites are each resolved by a named reason, a
single captured non-null value, or a merged helper function — closing real modeling gaps rather than
asserting past them, with zero behavior change.

**Verified:** 2026-11-06 (retroactive)
**Status:** passed
**Re-verification:** No — initial verification (retroactive, after the fact)

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `Scala3TastyEmitter.kt`'s bare `requireNotNull(unit.objectDef)` carries a named reason documenting the moduleClassPath-implies-objectDef invariant | ✓ VERIFIED | Live source `Scala3TastyEmitter.kt:99-101`: `requireNotNull(unit.objectDef) { "moduleClassPath is derived from objectDef, so objectDef is non-null whenever moduleClassPath is" }.moduleClassName`. Zero bare `requireNotNull(unit.objectDef).` remains (`grep -cE` = 0). |
| 2 | `NestedClassRouting.kt`'s `innerRefusalReason(this, bad)!!` recompute-after-filter is replaced by a single captured value, zero duplicate computation, zero bare `!!` | ✓ VERIFIED | Live source: `refusedInner = nestedDecls.filter { it.isInner }.mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }`, loop destructures `for ([bad, reason] in refusedInner)` and passes the captured `reason` directly. `grep -c '!!'` on the file = 0. |
| 3 | `VarargOverloadDisambiguation.kt`'s `d.varargElementInternalName!!` replaced by a captured non-null value at the point of knowledge | ✓ VERIFIED | Live source: `val varargs = group.mapNotNull { [def, d] -> d.varargElementInternalName?.let { def to it } }`, then `associate { [def, elementName] -> ... simpleElementName(elementName) }`. `grep -c '!!'` on the file = 0. (Citation corrected from stale `:109` to measured `:110` at PHASE_BASE, recorded in ROADMAP/REQUIREMENTS.) |
| 4 | `unrepresentableReason`/`unrepresentableConstruct` merged into one function returning `UnrepresentableInfo(construct, reason)`, both bare `!!` sites gone | ✓ VERIFIED | Live source `Scala3TypeMapping.kt:217,233`: `data class UnrepresentableInfo(val construct: UnsupportedConstruct, val reason: String)` and `val unrepresentableInfo = DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?> { ... }`; `unrepresentableReason`/`unrepresentableConstruct` are now 1-line delegates. `FunctionMapping.kt:225-227` and `KotlinToScala3Mapper.kt:157-158` both read `.construct`/`.reason` off one captured `UnrepresentableInfo`; `grep -c '!!'` on both files = 0. `fallbackConstruct` removed from `KotlinToScala3Mapper.kt` and its sole call site in `ModuleMapping.kt:509`. |
| 5 | A real before/after test re-run for `kettle-tasty-emitter`, `kettle-mapper`, and every downstream-dependent module produces identical pass/fail/skip counts to the pre-change baseline | ✓ VERIFIED | `127-GATE-EVIDENCE.md`: two-detached-worktree gate (PHASE_BASE `0bf9e992` vs PHASE_HEAD `896d16c3`) over the re-derived 7-module closure (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`): all 7 byte-identical per-testcase (445/445, 740/740, 44/44, 371/371, 666/666, 15/15, 71/71), including 22 pre-existing `kettle-gradle-plugin` failures reproducing identically on both sides (root-caused by Phase 126's own gate, unrelated to this phase). Independently re-confirmed by Phase 130's whole-milestone gate, which classified all 4 of this phase's commits as `PHASE-CODE` with zero undisclosed regression. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` | named-reason `requireNotNull` at the module-class write site | ✓ VERIFIED | Confirmed in live source; wired into `writeTo`'s existing call path (no new caller needed — same production code path exercised by `Scala3TastyEmitterTest`). |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` | single-pass captured refusal reasons in `emittableNestedDecls` | ✓ VERIFIED | Confirmed in live source; wired — `emittableNestedDecls()` is the only caller of the refusal loop, exercised by `InnerClassMappingTest`. |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` | captured non-null vararg element name in `targetNames` | ✓ VERIFIED | Confirmed in live source; wired — `targetNames` is exercised by `VarargOverloadDisambiguationTest` (15 tests, identical before/after per the gate). |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` | `UnrepresentableInfo` data class, `unrepresentableInfo` DeepRecursiveFunction, two thin delegates | ✓ VERIFIED | Confirmed in live source at lines 217-280; wired — delegates keep the ~30 existing test call sites compiling unchanged (confirmed by identical `Scala3TypeMappingTest`/`TypeAliasMappingTest`/`AppliedGenericMappingTest`/`PlatformTypeAliasMappingTest` counts in 127-04-SUMMARY). |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` | extension-receiver refusal from one captured `UnrepresentableInfo` | ✓ VERIFIED | Confirmed in live source at lines 225-227; wired into the extension-function mapping path, exercised by `ExtensionMappingTest`. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | `refuseAndAbortIfUnrepresentable` from one captured `UnrepresentableInfo` | ✓ VERIFIED | Confirmed in live source at lines 157-158; wired, `fallbackConstruct` param removed with its only call site. Exercised by `KotlinToScala3MapperTest`. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|----|--------|---------|
| `Scala3TastyEmitter.writeTo` | `Scala3SourceUnit.moduleClassPath` (kettle-model) | reason message names the derivation `moduleClassPath = objectDef?.let { ... }` | ✓ WIRED | Message text matches the invariant exactly; `kettle-model/.../Scala3Tree.kt`'s `moduleClassPath` getter unchanged, still `objectDef?.let { ... }` per 127-01-SUMMARY confirmation. |
| `emittableNestedDecls` refusal loop | `mapper.refuse(UnsupportedConstruct.INNER_CLASS, ...)` | captured `reason` from the `[bad, reason]` pair, not a recomputation | ✓ WIRED | Confirmed in live source: `reason` passed directly, no second `innerRefusalReason` call inside the loop. |
| `targetNames` varargs list | `simpleElementName(elementName)` | `[def, elementName]` destructuring in `associate` | ✓ WIRED | Confirmed in live source. |
| `unrepresentableReason` / `unrepresentableConstruct` | `unrepresentableInfo` | one-line delegates `unrepresentableInfo(ref)?.reason` / `?.construct` | ✓ WIRED | Confirmed in live source at lines 278, 280. |
| `unrepresentableInfo` else-branch | `unrepresentableInfo` itself | `callRecursive` (stack-safe), never a direct self-call | ✓ WIRED | Live source's recursive branch uses `callRecursive(it)`, not `unrepresentableInfo(it)`; `grep` for a direct self-call inside the function body returns 0 (consistent with 127-04-SUMMARY's `selfCall=0` structural check). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| INVARIANT-02 | 127-01 | Named reason on `Scala3TastyEmitter.kt`'s bare `requireNotNull(unit.objectDef)` | ✓ SATISFIED | Live source confirmed; REQUIREMENTS.md line 96 `[x]`; traceability row 173 `Complete`; commit `f03bc949`. |
| INVARIANT-03 | 127-02 | Single captured refusal reason in `NestedClassRouting.kt`, removing `innerRefusalReason(this, bad)!!` | ✓ SATISFIED | Live source confirmed; REQUIREMENTS.md line 99 `[x]`; traceability row 174 `Complete`; commit `d962b53c`. |
| INVARIANT-04 | 127-03 | Captured non-null vararg element name in `VarargOverloadDisambiguation.kt`, removing `d.varargElementInternalName!!` | ✓ SATISFIED | Live source confirmed; REQUIREMENTS.md line 102 `[x]` (citation corrected to `:110`); traceability row 175 `Complete`; commit `72b03cd8`. |
| INVARIANT-05 | 127-04 | `unrepresentableReason`/`unrepresentableConstruct` merged into one `UnrepresentableInfo`-returning function, removing both `!!` sites | ✓ SATISFIED | Live source confirmed; REQUIREMENTS.md line 104 `[x]`; traceability row 176 `Complete`; commit `7d1f5e81`. |

No orphaned requirements: all 4 requirement IDs declared across the phase's PLAN frontmatter (127-01..04) match exactly the 4 IDs REQUIREMENTS.md's traceability table maps to Phase 127.

### Anti-Patterns Found

None. No `TODO`/`FIXME`/`PLACEHOLDER` comments, no empty implementations, no `console.log`/`println`-only bodies, and no GSD-phase/requirement-ID citations in any added line (`git show <commit> | grep '^+' | grep -cE '[A-Z][A-Z0-9]+-[0-9]{2}|[0-9]{2,3}-[0-9]{2}'` = 0 for each of the 4 refactor commits, per the plans' own acceptance criteria, re-spot-checked against live source for comment-hygiene compliance).

### Human Verification Required

None. This phase is a pure internal refactor with zero behavior change, fully covered by existing automated tests and a two-worktree before/after gate across the full downstream closure (7 modules). No UI, external service, or timing-sensitive behavior is involved.

### Mid-Plan Interruption Note (127-03)

127-03-SUMMARY.md documents a benign session interruption (rate limit) that occurred *after* the task's commit (`72b03cd8`) had already landed and `git status` was already clean. On resumption, the landed commit was verified via `git log`/`git status --short` before any further action; no re-edit or re-commit occurred. This resumed work's commit is present in the repository (`git cat-file -e 72b03cd8` succeeds) and is correctly attributed in both `127-GATE-EVIDENCE.md`'s per-plan attribution table and Phase 130's independent whole-milestone commit classification (`PHASE-CODE`). No gap or inconsistency found from the interruption.

### Gaps Summary

No gaps. All 5 ROADMAP success criteria and all 4 INVARIANT-02..05 requirements are verified against live source, not merely against SUMMARY claims:

- Every cited `!!`/bare `requireNotNull` site was independently re-grepped in the current source tree and confirmed absent (0 occurrences each in `Scala3TastyEmitter.kt`, `NestedClassRouting.kt`, `VarargOverloadDisambiguation.kt`, `FunctionMapping.kt`, `KotlinToScala3Mapper.kt`).
- The replacement constructs (named-reason `requireNotNull`, `.mapNotNull`-captured pairs, the merged `unrepresentableInfo` function with its delegates) all exist exactly as the SUMMARYs and GATE-EVIDENCE describe.
- All commit SHAs cited across the 5 SUMMARYs and the GATE-EVIDENCE (`f03bc949`, `d962b53c`, `72b03cd8`, `7d1f5e81`, `74f42561`, `53f07f64`) exist in the repository.
- `.planning/REQUIREMENTS.md`'s traceability table and `.planning/ROADMAP.md`'s Phase 127 section both reflect Complete/`[x]` status consistent with the gate evidence, including the two citation corrections (`:99` module-class site unaffected; `VarargOverloadDisambiguation.kt:109` → `:110`).
- `.planning/phases/130-milestone-closure-scope-guard-validation/130-GATE-EVIDENCE.md` independently re-classified all 4 of this phase's refactor commits as `PHASE-CODE` within a whole-milestone before/after gate that found zero regressions — a second, independent confirmation beyond this phase's own self-reported gate.

No `./gradlew` command was run during this verification pass, per the task's instruction; all evidence is from reading committed SUMMARY/GATE-EVIDENCE/VALIDATION files, the live source tree, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and Phase 130's independent gate record.

---

_Verified: 2026-11-06 (retroactive)_
_Verifier: Claude (gsd-verifier)_
