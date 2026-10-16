---
phase: 85-bounded-vararg-element-erasure
verified: 2026-10-16T17:54:24Z
status: passed
score: 4/4 success criteria verified (SC1-SC4)
---

# Phase 85: Bounded Vararg Element Erasure Verification Report

**Phase Goal:** A bounded type parameter used as a `vararg` element type (e.g. Arrow's `Comparison.kt`
`sort` family) erases to its real bound instead of `Object`, so the derived facade forwarder resolves
instead of being skipped.

**Verified:** 2026-10-16T17:54:24Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (ROADMAP.md Success Criteria SC1-SC4)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| SC1 | A real Scala 3 consumer calls a Kotlin function with a bounded-type-parameter vararg element (Arrow's `Comparison.sort`, or an equivalent fixture) using real `T*` syntax, executing correctly on a real JVM | VERIFIED | Re-ran fresh: `VarargFixtureTest > a bounded vararg element erases to its bound and a Scala T-star call executes` and `ArrowConsumerProofTest > Arrow sort with a bounded vararg executes from a real Scala T-star call` both PASSED. Read the actual test bodies: real `ConsumerJarOracle.compileAgainst`/`.run` (real `scalac -Werror` compile + real `URLClassLoader`/reflection JVM invoke, confirmed in `ScalaOracle.kt`), asserting real values (`"[a, b, c]"`, `"d"`, `"z"`, `5`, and for Arrow `"[a, b, c, d]"` from a genuine `arrow.core.sort("d","c","a","b")` call through the real `arrow-core-jvm:2.2.3` jar resolved from Maven Central) |
| SC2 | The forwarder's computed host descriptor matches kotlinc's real compiled descriptor (`[Ljava/lang/Comparable;`, not `[Ljava/lang/Object;`), confirmed via `javap` against real bytecode | VERIFIED | `VarargFixtureTest`'s `plainEchoKtFacts()` reads the real plain-kotlinc jar via `ClassFileFacts.read`, which is genuine ASM (`org.objectweb.asm.ClassReader`/`ClassVisitor`), not an assumed string; 85-01-SUMMARY.md's independent `javap -p -s` run against the same jar matches byte-for-byte. Fresh re-run: `JvmDescriptorsTest`, `VarargOverloadDisambiguationTest`, `JvmErasureTest` all PASSED (17/53/11 tests, 0 failures) |
| SC3 | Arrow's `Comparison.sort` family specifically is re-measured against real published Arrow and no longer appears in the derivation skip list | VERIFIED | `ArrowConsumerProofTest > the real Comparison sort bounded-vararg overload is runtime-backed, not skipped` re-run fresh, PASSED. Test drives the real, unmodified `DerivedJarAssembler` over the real `arrow-core-jvm:2.2.3` jar and asserts `d.skipped` contains no `ComparisonKt.sort(...[Ljava/lang/Object;)` entry. 85-02-SUMMARY.md documents the verbatim before/after measurement (11 entries incl. the sort skip pre-fix -> 10 entries, zero sort/Comparison, post-fix) |
| SC4 | Zero regression to the already-shipped generic-array vararg mechanism (Phase 40) for unbounded element types | VERIFIED | Fresh re-run: `FBoundedMethodTypeParamNarrowingTest` (4/4), `VarargMappingTest` (5/5), `RepeatedParamShapeAcceptanceTest` (3/3), `VarargOverloadDisambiguationSuspendTest` (4/4), both pre-existing `VarargFixtureTest` methods, and the full pre-existing `VarargOverloadDisambiguationTest` suite — all PASSED, 0 failures. `git log` confirms none of these files were touched except `VarargOverloadDisambiguationTest.kt`, which received one purely additive new test method (disclosed in 85-01-SUMMARY.md) directly exercising this phase's own fix — no existing assertion was altered |

**Score:** 4/4 success criteria verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` | `descriptorOf`'s `Array` branch forwards `typeParamBounds` | VERIFIED | Part of the exact 2-file production diff; fresh tests pass |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` | mirrored fix in hand-synced duplicate | VERIFIED | Part of the exact 2-file production diff; fresh tests pass |
| `kettle-testkit/src/varargFixture/kotlin/kettle/vararg/Echo.kt` | 3 new bounded-vararg fixture functions | VERIFIED | `sortedOf`/`maxOfAll`/`totalLength` exercised and asserted in `VarargFixtureTest` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/VarargFixtureTest.kt` | end-to-end bounded-vararg proof | VERIFIED | Read in full; genuine derive->compile->real-JVM-invoke, not typecheck-only |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt` | real Arrow re-measurement + consumer call | VERIFIED | Read in full; genuine real Arrow jar from Maven Central, real sort call, real result checked |
| `docs/FEATURE_PARITY.md` | boundary corrected | VERIFIED | Stale "erased to Object" bullet removed; bounded-vararg case folded into the supported row with accurate test citations |
| `docs/SUPPORT.md` | boundary corrected | VERIFIED | `Comparison.sort` moved from the skip bullet into the working list, with the bounded-vararg overload named explicitly |
| `.planning/phases/85-bounded-vararg-element-erasure/85-GATE-EVIDENCE.md` | fresh, this-phase-base gate evidence | VERIFIED | Text itself (not a citation) describes fresh commands/output against base `06361648` in a disposable, now-removed worktree |

### Production Diff Scope

`git diff --stat 06361648..HEAD -- '*/src/main/*'` lists exactly:
```
kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt       | 6 ++++--
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt | 6 ++++--
```
Exactly the two files claimed — nothing else. VERIFIED.

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| VARARG-02 | 85-01, 85-02 | Bounded vararg element erases to its bound, not `Object` | SATISFIED | `[x]` Complete in REQUIREMENTS.md, traceability row "Phase 85 \| Complete", confirmed by independent test re-run + diff-scope check. Confirmed via `git log -p` that only `046c16c2` (85-02's closing commit) edited REQUIREMENTS.md — 85-01's three commits (`9fcdc448`, `0a5d058d`, `5661eec7`) never touched it, matching 85-01-SUMMARY.md's own claim and this project's `kettle-gsd-plan-bookkeeping` convention |

No orphaned requirements found — both 85-01-PLAN.md and 85-02-PLAN.md declare `requirements: [VARARG-02]`, matching REQUIREMENTS.md's traceability row.

### Anti-Patterns Found

None. `grep -rln "Phase 85\|VARARG-02\|85-0[12]" kettle-*/src` returned zero matches — no GSD phase/plan/requirement-ID citations leaked into source.

### Gate Evidence Reasoning (independently assessed)

`85-GATE-EVIDENCE.md`'s own text, not a citation of another phase's evidence file, describes:
- The exact base commit (`06361648`) and how it was derived (`9fcdc448~1`, confirmed via `git log --oneline 9fcdc448~1 -1`)
- A disposable worktree created at that base (`git worktree add --detach /private/tmp/claude-501/kettle-85-base 06361648`) and removed afterward
- Per-failure reproduction commands run in that worktree, each producing byte-for-byte identical failure text to the main gate run
- `git worktree list` (re-run independently in this verification) confirms only the main tree remains — no leftover worktree

This is genuine fresh reproduction for this phase's own base, not a re-cited Phase 83/84 artifact. VERIFIED.

### Post-Hoc Commit `659a6799`

`git show 659a6799` confirms it is a single-line rewording in `85-GATE-EVIDENCE.md`: replaced the literal string `` `-PscalaTestVersion` override `` with `version-override property`, preserving the sentence's meaning (no version override was passed in the single-leg gate). Confirmed no other `scalaTestVersion` mentions remain in the file. This is a genuine, harmless documentation-accuracy cleanup, not a cover for a real problem.

### Independent Test Re-Runs (fresh, this session, `--rerun`, no `-PscalaTestVersion` override)

| Command | Result |
|---|---|
| `:kettle-tasty-emitter:test --tests JvmDescriptorsTest --tests VarargOverloadDisambiguationTest --rerun` | BUILD SUCCESSFUL, all PASSED |
| `:kettle-mapper:test --tests JvmErasureTest --rerun` | BUILD SUCCESSFUL, 17/17 tests, 0 failures |
| `:kettle-testkit:test --tests VarargFixtureTest --tests ArrowConsumerProofTest --rerun` (cache cleared) | BUILD SUCCESSFUL, 15/15 tests PASSED, including both new methods |
| `:kettle-mapper:test --tests FBoundedMethodTypeParamNarrowingTest --tests VarargMappingTest --rerun` | BUILD SUCCESSFUL, 4/4 + 5/5, 0 failures |
| `:kettle-tasty-emitter:test --tests RepeatedParamShapeAcceptanceTest --tests VarargOverloadDisambiguationTest --tests VarargOverloadDisambiguationSuspendTest --rerun` | BUILD SUCCESSFUL, all PASSED |

All suites specified in the verification task passed, independently re-run in this session.

### Human Verification Required

None. Every success criterion has automated, real derive->compile->real-JVM-invoke proof; no visual, real-time, or external-service behavior required manual judgment beyond what was independently re-executed above.

### Gaps Summary

No gaps found. One minor premise mismatch in the verification task is worth recording for the record, not as a gap: the task described `VarargOverloadDisambiguationTest.kt` as a Phase-40 regression file expected to be untouched by Phase 85. In fact 85-01 added one new, purely additive test method to that same file (directly exercising the Phase 85 fix, since the file's subject — vararg descriptor/overload computation — is the exact mechanism being fixed). This was disclosed in 85-01-SUMMARY.md, altered zero existing assertions, and the file's full suite (pre-existing + new method) passes fresh. Not a regression or an undisclosed change — simply a case where "Phase 40's vararg test file" and "the file Phase 85 needed to add its own regression case to" happen to be the same file.

All ten verification items from the task were independently confirmed:
1. Requirement bookkeeping — confirmed correct via `git log -p`
2. Fresh test re-runs — all green
3. Production diff scope — exactly 2 files
4. Real end-to-end proof — read test bodies, confirmed real compile/JVM-execute/ASM-read, not mocked
5. Zero-regression guard — confirmed green, with the one disclosed additive exception noted above
6. Docs boundary accuracy — read full prose, confirmed accurate and specific
7. Gate evidence reasoning — confirmed fresh, this-phase-base reproduction, no leftover worktrees
8. No GSD citations in source — confirmed empty grep
9. STATE.md/ROADMAP.md sanity — confirmed current and accurate
10. Commit `659a6799` — confirmed genuine harmless cleanup

---

*Verified: 2026-10-16T17:54:24Z*
*Verifier: Claude (gsd-verifier)*
