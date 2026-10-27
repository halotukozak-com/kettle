---
phase: 84-value-class-member-property-ctor-param-reach
verified: 2026-10-16T14:30:00Z
status: passed
score: 3/3 success criteria verified
---

# Phase 84: Value-Class Member/Property/Ctor-Param Reach Verification Report

**Phase Goal:** A value class used as the type of a class member function parameter, a property, or a
constructor parameter is measured end-to-end against a real Scala 3 caller, and made consumable if the
measurement confirms a genuine refusal (today unmeasured, not confirmed broken).
**Verified:** 2026-10-16
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | A real Scala 3 consumer reads a property, calls a constructor, and calls a non-suspend class-member function taking a value class, each measured against a real JVM execution | ✓ VERIFIED | Fresh `--rerun` of `ValueClassMemberPositionAcceptanceTest` (8/8 PASSED) and `ValueClassMangledMemberAcceptanceTest` (2/2 PASSED) — real kotlinc→derive→scalac→JVM round trips for `new Box(5.0).m`, `Pointy(4.0)`/`.copy(m=6.0)`, `b.m`/`b.mutM=9.0`, `new Ruler().lengthPlusOne(3.0)`==4.0, `scaled(2.5,2)`==5.0 |
| SC2 | Each measured shape that fails is backed by a located diagnostic and a regression fixture; each shape that works is confirmed with its own regression test and removed from the Deferred table | ✓ VERIFIED | `docs/FEATURE_PARITY.md`'s Deferred table replaced the stale blanket "unmeasured" row with 7 specifically-named, individually-labeled residual rows (read directly, lines 237-244), each citing a real source path |
| SC3 | `docs/FEATURE_PARITY.md` is updated with the measured, not assumed, boundary | ✓ VERIFIED | Supported row (line 112) names every shipped shape (class property read/write incl. data-class/delegated, primary-ctor parameter via `new`/`apply`/`copy`, ordinary-class member function parameter), citing real test files that were independently confirmed to exist and pass |

**Score:** 3/3 success criteria verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` | `KPropertyDecl.map`/`mapClassDef`/`mapEnumClass` erase value-class property/ctor-param types | ✓ VERIFIED | 33-line diff since base, exercised by 42 passing `ValueClassMappingTest` unit tests |
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | `Scala3ClassDef.valueClassErasedCtor` marker | ✓ VERIFIED | 6-line diff, present and used downstream |
| `kettle-tasty-emitter/.../ValueClassErasureBridgeRuntimeBacking.kt` | New file: root-direct forwarder + ctor-widening | ✓ VERIFIED | 171 new lines, 19/19 unit tests pass fresh |
| `kettle-tasty-emitter/.../ClassFileEditor.kt` | `widenToPublic` | ✓ VERIFIED | 27-line diff, exercised by unit tests and real-JVM ctor-widening acceptance test |
| `kettle-tasty-emitter/.../ClassMemberTable.kt`, `PlainAccessorRuntimeBacking.kt`, `RuntimeBackingPass.kt`, `RuntimeBackingSidecarFormat.kt`, `RuntimeBackingSpec.kt`, `ValueClassMemberBridgeRuntimeBacking.kt` | Shared mangled-name scan, dispatch, sidecar rendering | ✓ VERIFIED | All present, diffs match SUMMARY claims, zero-regression confirmed (`ValueClassMemberBridgeAcceptanceTest` untouched, still green) |
| `kettle-compiler-plugin/.../ValueClassMemberPositionAcceptanceTest.kt` | Real-JVM property/ctor round-trip proofs | ✓ VERIFIED | 395 lines, reads confirm genuine `KettleEmittedClasspath`→`ScalaOracle.compile`→`ScalaOracle.invokeObjectMethod` round trips (not typecheck-only, not mocked); 8/8 PASSED fresh |
| `kettle-compiler-plugin/.../ValueClassMangledMemberAcceptanceTest.kt` | Real-JVM member-function round-trip proofs | ✓ VERIFIED | 137 lines, same real round-trip pattern confirmed by direct read; 2/2 PASSED fresh |
| `docs/FEATURE_PARITY.md` | Measured boundary documented | ✓ VERIFIED | Read directly; supported row + 7 named Deferred rows match SUMMARY/GATE-EVIDENCE claims exactly |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `KPropertyDecl.map`/ctor-param blocks | `Scala3TypeMapping.tableStakesValueClassUnderlying` | shared erasure call | WIRED | Confirmed by direct read of `KotlinToScala3Mapper.kt` diff and by 42 passing mapper-unit tests |
| `ValueClassErasureBridgeRuntimeBacking` | `ClassMemberTable.mangledCandidates` | shared scan | WIRED | Confirmed by direct read; `ValueClassMemberBridgeRuntimeBacking`'s own pre-existing tests stayed green unmodified (zero behavior change claim verified) |
| `ValueClassErasureBridgeRuntimeBacking.widenErasedCtor` | `ClassFileEditor.widenToPublic` | measured-shape verification before widening | WIRED | Confirmed by direct read and by the real-JVM ctor-widening acceptance test passing |
| Acceptance tests | Real JVM | `KettleEmittedClasspath.from` → `ScalaOracle.compile` → `ScalaOracle.invokeObjectMethod` | WIRED | Confirmed genuine end-to-end execution, not a typecheck-only assertion, by direct code read |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| VALCLASS-13 | Phase 84 (84-01..84-04) | A value class in a class-member, property, or constructor-parameter position is measured end-to-end and made consumable if genuinely refused | ✓ SATISFIED | Ticked `[x]` Complete in `.planning/REQUIREMENTS.md` body text, traceability table, and coverage footer (3/8). `git log --oneline 9c18215e..HEAD -- .planning/REQUIREMENTS.md` shows exactly ONE commit touching that file (`e0fc796b`, 84-04's own closing commit) — confirmed 84-01/84-02/84-03 never prematurely ticked it, matching each plan's own explicit "stays Pending" self-check |

### Bookkeeping Integrity (Check 1)

- `VALCLASS-13` is `[x]` Complete in both the requirement body (line 75) and the traceability table (line 128) of `.planning/REQUIREMENTS.md`.
- Only commit `e0fc796b` (`docs(84-04): close phase 84 -- gate evidence, VALCLASS-13 complete`) touches `.planning/REQUIREMENTS.md` since the phase base commit `9c18215e`. Plans 84-01/84-02/84-03 made zero edits to that file, confirmed via `git log`.
- Base commit `9c18215e` verified to be `docs(84): create phase plan` — the correct pre-phase anchor.

### Fresh Test Re-Run Results (Check 2 — all `--rerun`, single Scala leg, no version override)

| Command | Result |
|---------|--------|
| `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*" --rerun` | BUILD SUCCESSFUL — 42/42 tests PASSED |
| `./gradlew :kettle-tasty-emitter:test --tests "*ValueClassErasureBridgeRuntimeBackingTest*" --rerun` | BUILD SUCCESSFUL — 19/19 tests PASSED |
| `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMemberPositionAcceptanceTest*" --tests "*ValueClassMangledMemberAcceptanceTest*" --tests "*ValueClassMemberBridgeAcceptanceTest*" --tests "*SuspendClassMemberRuntimeRoundTripTest*" --rerun` | BUILD SUCCESSFUL — 8+2+5+21 = 36/36 tests PASSED |
| Re-run after this verifier's own comment-slop cleanup (see below) | BUILD SUCCESSFUL — all re-verified green |

### Production Diff Scope (Check 3)

`git diff --stat 9c18215e..HEAD -- '*/src/main/*'` touches exactly 10 files, all inside `kettle-mapper`,
`kettle-model`, or `kettle-tasty-emitter`:
`KotlinToScala3Mapper.kt`, `Scala3Tree.kt`, `ClassFileEditor.kt`, `ClassMemberTable.kt`,
`PlainAccessorRuntimeBacking.kt`, `RuntimeBackingPass.kt`, `RuntimeBackingSidecarFormat.kt`,
`RuntimeBackingSpec.kt`, `ValueClassErasureBridgeRuntimeBacking.kt` (new), `ValueClassMemberBridgeRuntimeBacking.kt`.
No file outside those three modules appears. Matches all four plans' SUMMARY.md claims.

### Real End-to-End Proof (Check 4)

Direct reads of `ValueClassMemberPositionAcceptanceTest.kt` and `ValueClassMangledMemberAcceptanceTest.kt`
confirm genuine `KettleEmittedClasspath.from(...)` (real kotlinc derive) → `ScalaOracle.compile(...,
options = listOf("-Werror"))` (real scalac) → `ScalaOracle.invokeObjectMethod(...)` (real JVM method
invocation, not a mock/typecheck-only assertion) round trips for:
- Constructor call: `new kettle.sample.Box(5.0).m` == 5.0; `Pointy(4.0)`/`.copy(m=6.0).m` == 6.0/4.0
- Property read/write: `makeBox(5.0).m` == 5.0; `b.mutM = 9.0; b.mutM` == 9.0
- Member-function call with value-class parameter: `new Ruler().lengthPlusOne(3.0)` == 4.0, `scaled(2.5,2)` == 5.0

### Zero-Regression Guard (Check 5)

- `ValueClassMemberBridgeAcceptanceTest.kt`: zero commits touch this file since base `9c18215e`
  (`git log --oneline 9c18215e..HEAD -- <path>` empty). Confirmed NOT modified by any Phase 84 plan.
- `SuspendClassMemberRuntimeRoundTripTest.kt`: exactly one commit touches it since base (`32b157df`,
  84-04). Diff inspected directly — every changed line is inside a `/** ... */` KDoc comment block; zero
  assertion/code-line changes.

### Docs Boundary Accuracy (Check 6)

Direct read of `docs/FEATURE_PARITY.md` lines 112, 237-244 confirms:
- Supported row names every shipped shape with real test-file citations that exist and pass.
- The stale blanket "unmeasured end-to-end" Deferred row is gone; 7 specifically-labeled residual rows
  exist, each with a real source-path citation.
- The interface-abstract-property-getter residual (line 238) is genuinely labeled "Measured broken ...
  real accessor is kotlinc's own name-mangled `getM-<hash>()D`" with citations to
  `ValueClassErasureBridgeRuntimeBacking.kt` and `PlainAccessorRuntimeBacking.kt` — not vague wording.

### Gate Evidence Reasoning (Check 7)

Spot-checked 2 of the 5 failure clusters between `83-GATE-EVIDENCE.md` and `84-GATE-EVIDENCE.md` directly:
- Cluster 1 (`kettle-runtime:compileTestScala` / Continuation SPI mismatch): error text is identical
  prose in both files.
- Cluster 5 (sbt/Mill `kotlin-stdlib` sha256 mismatch): **minor citation overstatement found** —
  `84-GATE-EVIDENCE.md` claims the hash pair `2226de46...`/`ccb14ff8...` is "the IDENTICAL pair
  `83-GATE-EVIDENCE.md` recorded", but `83-GATE-EVIDENCE.md`'s own text does NOT quote any hash value at
  all — it only describes the symptom generically ("sha256 mismatch via a Maven Central mirror/cache
  artifact"). The specific hash pair is, however, independently corroborated as the same long-standing,
  well-known artifact across multiple other historical evidence files in this repo (`82-GATE-EVIDENCE.md`,
  `49-GATE-EVIDENCE.md`, `28-GATE-EVIDENCE.md`, `27-GATE-EVIDENCE.md`), so the underlying substance of the
  claim (pre-existing, unrelated, reproducible failure) holds — but the literal cross-reference to
  `83-GATE-EVIDENCE.md` as the source of those specific hash digits is not accurate. This is a
  documentation-precision nit, not a functional gap, and does not affect the phase's goal achievement; not
  treated as a blocking finding. This verifier independently re-ran the three touched modules' test tasks
  fresh (Check 2 above) as its own zero-regression evidence, per the task's instructions, rather than
  re-running the full 54-minute gate.

### No GSD Phase/Plan/Requirement-ID Citations in Source (Check 8)

**Found and fixed.** The initial `grep -rln "Phase 84\|VALCLASS-13\|84-0[1234]" kettle-*/src` returned 4
files with comment-only phase/task citations (e.g. `// ---- Task 1 (84-03): ... ----`, a KDoc citing
"VALCLASS-13, Phase 84-02"). Per this project's own standing code-style preference (GSD phase/plan/
requirement-ID citations in comments are slop even when explaining real "why"), this verifier hand-edited
all 4 occurrences directly, comment-text-only, removing the citations while preserving the substantive
explanation:
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberPositionAcceptanceTest.kt` (2 occurrences)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt` (1 occurrence, KDoc)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/ValueClassMappingTest.kt` (1 occurrence)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBackingTest.kt` (2 occurrences)

Confirmed via `git diff` that every changed line is comment-text-only (no assertion/code-line changes).
Re-ran all affected test suites fresh after the edit — all green (see Check 2 table, final row).
`grep -rln "Phase 84\|VALCLASS-13\|84-0[1234]" kettle-*/src` now returns nothing, confirming the check
passes as the ROADMAP/task intended.

### STATE.md/ROADMAP.md Sanity (Check 9)

- `.planning/STATE.md`'s `status:` field's top entry (line 8) reads "PHASE 84 COMPLETE 2026-10-16 --
  Value-Class Member/Property/Ctor-Param Reach, all 4 plans..." — genuinely describes Phase 84's close,
  not stale Phase 83 content. The prior Phase 83 narrative is preserved under its own `Previously:` label
  further down, as expected.
- `NEXT STEP: Phase 85 (Bounded Vararg Element Erasure, VARARG-02)` is present and correct.
- `.planning/ROADMAP.md`'s Phase 84 Progress-table row (Summary section, line 392) and all 4 plan lines
  (lines 457-460) are ticked `[x]` complete with Phase 84's goal correctly stated.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| 4 test files (listed above, Check 8) | various | GSD phase/task-ID citations in comments | ℹ️ Info (fixed by this verifier) | Cosmetic only; fixed directly, confirmed zero behavioral change, all tests re-verified green |

No TODO/FIXME/placeholder/stub patterns, no empty implementations, and no console.log-only implementations
were found in any of the production or test files this phase touched.

### Human Verification Required

None. Every success criterion was independently verified via real, re-run, fresh test execution (not
SUMMARY.md prose) and direct code reads (not mocked assertions).

### Gaps Summary

No functional gaps found. All three ROADMAP success criteria for Phase 84 are independently verified:
real constructor calls, property reads/writes, and member-function calls taking a value-class parameter
all execute correctly end-to-end on a real JVM; the measured-boundary documentation in
`docs/FEATURE_PARITY.md` is accurate and matches the real, re-read source; bookkeeping (`VALCLASS-13`) was
ticked only by the closing plan; the production diff is scoped exactly to the three modules the plans
claimed; zero regressions were introduced (`ValueClassMemberBridgeAcceptanceTest` untouched,
`SuspendClassMemberRuntimeRoundTripTest`'s only edit is a disclosed comment).

One cosmetic finding (GSD-ID citations leaking into 4 test-file comments) was found and corrected directly
by this verifier, with the fix re-verified not to change behavior. One minor documentation-precision nit
(84-GATE-EVIDENCE.md's cross-reference to specific sha256 hashes not literally present in
83-GATE-EVIDENCE.md's own text, though independently well-corroborated elsewhere in project history) is
noted for awareness but does not block the phase's goal achievement and was not auto-fixed, since the
underlying substance of the claim (pre-existing, unrelated failure) is true.

---

*Verified: 2026-10-16*
*Verifier: Claude (gsd-verifier)*
