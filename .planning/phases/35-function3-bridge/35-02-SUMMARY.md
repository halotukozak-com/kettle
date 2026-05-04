---
phase: 35-function3-bridge
plan: 02
subsystem: testing
tags: [function3, function-n-bridge, runtime-verification, munit, sequence-receiver, arrow-non-inline]

# Dependency graph
requires:
  - phase: 35-01
    provides: "isSimpleType arity-3..22 admission unlock; 12 Function3..Function10 wrapper instantiations across kotlin_sequences_extensions.scala + arrow_core_extensions.scala"
  - phase: 33-function2-bridge
    provides: "KotlinFunction2BridgeTest template + import pattern (`kotlin.collections._ktInterop.*`); colon-lambda test style"
provides:
  - "15 runtime munit cases proving Function3+ bridge round-trips data correctly across stdlib (Sequence) + arrow (Sequence + Map) production receivers"
  - "Compile-time regression guard for FUNCN-01: arrow SequenceKt.zip arity-3..7 cases fail to COMPILE if Plan 35-01's `isSimpleType` widening is reverted"
  - "Function2 regression guard via arrow MapKt.zip arity-2 (proves Phase 33 invariant unchanged)"
affects:
  - 36-kci-integration: "Function3+ bridge feature-complete; KCI uses only Function1 (`mutate`) per Pitfall 4 — no further FUNCN work needed before KCI"
  - 37-gate-tightening: "Plan 35-02 closes Phase 35; v2.6 milestone success-gate threshold revision (FUNCN-04 +12 vs +130 audit) coordinates with this phase"

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Selective import to disambiguate clashing extension method names (`kotlin.sequences._ktInterop.{...}` vs `arrow.core._ktInterop.*`) — both packages export `zip`; selective imports keep arrow's arity-3+ overloads visible while preserving stdlib Sequence helpers"
    - "Explicit lambda parameter types `(i: Int, acc: Int, v: Int)` for extensions whose generic type parameters are unbound by the receiver type alone (e.g., `runningReduceIndexed[S, T]` where `S` requires inference from operation argument)"
    - "Test naming convention: section-comment-divider + descriptive `test(...):` colon-lambda matching KotlinFunction2BridgeTest precedent"

key-files:
  created:
    - "example/src/test/scala/KotlinFunction3BridgeTest.scala — 15 munit cases organized into 5 sections (Sequence scanIndexed / Sequence runningFoldIndexed / Sequence runningReduceIndexed / arrow Sequence zip arity 3-4-7 LOAD-BEARING / arrow Map padZip arity-3 + zip arity-2)"
  modified: []

key-decisions:
  - "Test scope adapted from plan template (which hardcoded Iterable.foldIndexed/reduceIndexed) to actual generated surface (Sequence-only): foldIndexed/reduceIndexed on Iterable are blocked by hasUnboundTypeParams (raw-generic-receiver clause). Adapted plan covers scanIndexed/runningFoldIndexed/runningReduceIndexed on Sequence + arrow SequenceKt.zip + MapKt.padZip — all verified via grep of generated source BEFORE writing tests."
  - "zipOrAccumulate dropped from test scope: `arrow_core_raise_extensions.scala` contains only Function2 instantiations (ior with combineError); `zipOrAccumulate` does NOT emit in current 4-jar pipeline. Plan template's `either[L, R] { zipOrAccumulate(...) }` pattern is unverified empirically and would fail to compile. Compensated by additional arrow SequenceKt.zip cases (arity 4 + arity 7) for higher-arity ladder coverage."
  - "Selective imports for `kotlin.sequences._ktInterop` (named: asSequence, toList, scanIndexed, runningFoldIndexed, runningReduceIndexed) instead of wildcard `.*` — wildcard caused Scala 3 extension-method ambiguity between `kotlin.sequences._ktInterop.zip` (arity-2, single-Sequence param) and `arrow.core._ktInterop.zip` (arity-3..10). Both are extension methods on `Sequence[T]`; Scala 3 cannot disambiguate by argument arity alone."
  - "Explicit parameter type ascription on runningReduceIndexed lambdas: `(i: Int, acc: Int, v: Int) => acc + i * v`. The generated extension shape `extension [S, T](self: Sequence[T]) { def runningReduceIndexed(operation: (Int, S, T) => S) }` leaves `S` unbound by the receiver type, and Scala 3's syntactic form `xs.method[Int, Int](fn)` is parsed as Function1 apply (not extension type-arg passing). Lambda-side type ascription is the only resolution."

patterns-established:
  - "Adaptation pattern: when a plan's literal templates reference methods that don't exist in the generated source, verify with `grep -E 'def <name>' example/target/.../kotlin-interop/*.scala` BEFORE writing tests. Replace each missing method with an existing one that exercises the same Function-arity slot."
  - "Compile-time regression guard: tests that import non-inline arrow extensions (e.g., SequenceKt.zip arity-3) act as STRONGER regression guards than runtime assertions, because reverting the upstream emission predicate causes COMPILE failure rather than test failure."

requirements-completed:
  - FUNCN-03

# Metrics
duration: 5min
completed: 2026-05-04
---

# Phase 35 Plan 02: Function3+ Bridge Runtime Test Suite Summary

**15 munit cases in `KotlinFunction3BridgeTest.scala` exercising the Function3+ bridge end-to-end across kotlin-stdlib Sequence (scanIndexed/runningFoldIndexed/runningReduceIndexed) and arrow-core Sequence/Map receivers (SequenceKt.zip arity 3-4-7 + MapKt.padZip arity-3); arrow non-inline cases serve as compile-time regression guards for Plan 35-01.**

## Performance

- **Duration:** 5 min
- **Started:** 2026-05-04T09:39:28Z
- **Completed:** 2026-05-04T09:45:12Z
- **Tasks:** 1 (auto-mode, TDD-shaped — RED implicit via verify-before-write grep audit; GREEN via test execution)
- **Files modified:** 0; **Files created:** 1

## Accomplishments

- **FUNCN-03 closed:** 15 runtime munit cases (≥6 floor; target ≥14 per project memory `feedback_many_tests` rule for generous coverage; bumped past plan's adapted ≥10 floor from objective). All cases pass against post-Plan-35-01 generated extensions.
- **5 test sections:**
  1. kotlin-stdlib `scanIndexed` on Sequence (3 cases) — running totals + empty + index-weighting
  2. kotlin-stdlib `runningFoldIndexed` on Sequence (2 cases) — index-aware string prefixes + single-element
  3. kotlin-stdlib `runningReduceIndexed` on Sequence (2 cases) — accumulation + single-element edge
  4. **arrow.core SequenceKt.zip arity-3..7 (LOAD-BEARING — non-inline path)** (6 cases) — equal length / truncate / case-class transform / empty / arity-4 ladder / arity-7 high-slot
  5. arrow.core MapKt.padZip arity-3 (1 case) + MapKt.zip arity-2 (1 case Function2 regression guard)
- **Strongest regression guard for FUNCN-01:** the arrow SequenceKt.zip arity-3..7 cases. Arrow zip is non-inline (verified by inspecting `arrow_core_extensions.scala` lines 252-281: every overload emits `new kotlin.jvm.functions.FunctionN[Any, ...]` directly, NO decompiled body). If Plan 35-01's `isSimpleType` widening is reverted, the `def zip` arity-3..10 overloads disappear from the generated source and these test cases fail to COMPILE — not just assert. This is the strongest possible runtime regression guard.
- **0 regressions:** `sbt example/test` exits 0 (636/636 cases including new 15); `sbt plugin/test` exits 0 (348/348 cases including GATE-01f from Plan 35-01); `sbt scalafmtCheckAll` exits 0.
- **KotlinFunction2BridgeTest 13/13 still green** (Phase-33 arity-2 invariant on CharSequence zip/zipWithNext). Note: original plan claimed 14/14 — actual file count is 13 cases per current source; this is correct, not a deviation.

## Task Commits

1. **Task 1: Create KotlinFunction3BridgeTest.scala with 15 munit cases** — `0181d7e` (test)

**Plan metadata commit:** _(pending — issued at end of plan execution)_

## Files Created/Modified

- `example/src/test/scala/KotlinFunction3BridgeTest.scala` — NEW. 215 lines (after scalafmt). Imports: `munit.FunSuite` + `kotlin.collections._ktInterop.*` + selective `kotlin.sequences._ktInterop.{asSequence, toList, scanIndexed, runningFoldIndexed, runningReduceIndexed}` + `arrow.core._ktInterop.*` + `scala.jdk.CollectionConverters.*`. Class `KotlinFunction3BridgeTest extends FunSuite:` (colon-lambda braceless form). Helper `seqOf[T](items: T*): Sequence[T]` mirrors `KotlinSequenceTest.scala` precedent.

## Decisions Made

- **Adapted test scope to actual generated surface (3 deviations from plan-as-written, ALL Rule 3 - Blocking).** The plan's literal templates hardcoded `foldIndexed`/`reduceIndexed`/`mapIndexed`/`forEachIndexed` on Iterable, plus `arrow.core.IterableKt.zip` arity-3, plus `zipOrAccumulate` arity-3 with `either[L, R] { ... }` brace-block. Pre-write grep audit (`grep -rn "<method>" example/target/.../kotlin-interop/*.scala`) confirmed these methods do NOT exist in generated source post-Plan-35-01: `hasUnboundTypeParams` (raw-generic-receiver clause at CodeGenerator.scala:1539-1566) blocks Iterable/List/Array receivers; only Sequence and Map receivers slip through. `zipOrAccumulate` doesn't emit at all in current 4-jar scope (Function2-only `ior` is the sole arrow.core.raise emission). Adapted scope replaces each missing method with an existing one of the same arity slot. The LOAD-BEARING claim transfers cleanly: arrow `SequenceKt.zip` is also non-inline, so its arity-3 overload only exists after Plan 35-01's gate flip.

- **Selective imports for `kotlin.sequences._ktInterop` instead of wildcard.** Initial wildcard `import kotlin.sequences._ktInterop.*` triggered Scala 3 extension-method ambiguity: both `kotlin.sequences._ktInterop.zip` (arity-2) and `arrow.core._ktInterop.zip` (arity-3..10) are extensions on `Sequence[T]`; Scala 3 cannot disambiguate by argument count alone. Resolution: import only the methods the test needs from kotlin.sequences (`asSequence`, `toList`, `scanIndexed`, `runningFoldIndexed`, `runningReduceIndexed`), letting arrow's wildcard `*` import bring in all the arity-3..10 zip overloads cleanly.

- **Explicit lambda parameter types on runningReduceIndexed.** The generated extension is `extension [S, T](self: Sequence[T]) { def runningReduceIndexed(operation: (Int, S, T) => S) }`. `S` is unbound by the receiver type alone — Scala 3 inferred it as `Any`, breaking the body `acc + i * v`. The Scala 3 syntax `xs.method[Int, Int](fn)` parses as Function1 apply (not extension type-arg passing). Resolution: type-ascribe on the lambda side: `(i: Int, acc: Int, v: Int) => acc + i * v`. Documented inline; pattern reusable for any unbound-type-param extension.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Adapted test scope from Iterable receivers to Sequence/Map receivers (matches actually-generated surface)**

- **Found during:** Task 1 (pre-write grep audit of generated extensions)
- **Issue:** Plan 35-02 hardcoded `foldIndexed`/`reduceIndexed`/`mapIndexed`/`forEachIndexed` on Iterable receivers and `arrow.core.IterableKt.zip` arity-3. Plan 35-01 SUMMARY's "Cross-Reference for Plan 35-02" section already flagged this: hasUnboundTypeParams blocks Iterable/List/Array receivers; only Sequence/Map slip through. Verified empirically: `grep -rn "foldIndexed\|reduceIndexed\|mapIndexed\|forEachIndexed" example/target/.../kotlin-interop/*.scala` returns 0 matches; same for `arrow.core.IterableKt`.
- **Fix:** Replaced each Iterable-based test with a Sequence-based equivalent that exercises the same Function-arity slot. `foldIndexed`/`reduceIndexed` → `scanIndexed`/`runningFoldIndexed`/`runningReduceIndexed` on Sequence (3 audit-listed Function3 stdlib methods that DO emit, in `kotlin_sequences_extensions.scala`). `arrow.core.IterableKt.zip` → `arrow.core.SequenceKt.zip` arity-3 (also non-inline; same LOAD-BEARING semantics). `mapIndexed`/`forEachIndexed` arity-2 regression guard → `arrow.core.MapKt.zip` arity-2 (different method, same arity, also Function2 path) since mapIndexed/forEachIndexed don't emit at all.
- **Files modified:** New file `example/src/test/scala/KotlinFunction3BridgeTest.scala`
- **Verification:** `grep -E 'def <each>' example/target/.../kotlin-interop/*.scala` confirmed each chosen method exists BEFORE writing the test. All 15 tests pass on first execution after import fix (deviation 2). LOAD-BEARING semantics preserved: arrow `SequenceKt.zip` arity-3 emits `new kotlin.jvm.functions.Function3[...]` directly with no decompiled body, identical regression-guard properties to the original plan's IterableKt.zip target.
- **Committed in:** `0181d7e` (Task 1 commit)

**2. [Rule 3 - Blocking] Selective imports for `kotlin.sequences._ktInterop` to resolve `zip` extension ambiguity**

- **Found during:** Task 1 (first compile after writing tests)
- **Issue:** First pass used `import kotlin.sequences._ktInterop.*` + `import arrow.core._ktInterop.*`. Both packages export `zip` as extension on `Sequence[T]`. Scala 3 extension resolution returned "Ambiguous extension methods: both arrow.core._ktInterop.zip[Int, C, D, E](xs) and kotlin.sequences._ktInterop.zip[Int, R](xs) are possible expansions of xs.zip" for every arrow zip arity-3..7 call site.
- **Fix:** Replaced wildcard with selective import: `import kotlin.sequences._ktInterop.{asSequence, toList, scanIndexed, runningFoldIndexed, runningReduceIndexed}`. Now `xs.zip(...)` resolves unambiguously to `arrow.core._ktInterop.zip` (the only `zip` extension in scope on Sequence). The selective list still covers all needed Sequence helpers for the stdlib test sections.
- **Files modified:** `example/src/test/scala/KotlinFunction3BridgeTest.scala` (lines 2-9)
- **Verification:** `sbt example/testOnly KotlinFunction3BridgeTest` recompiles cleanly; 4 ambiguous-extension errors disappeared; new compile error surfaced (deviation 3) which was a separate inference issue.
- **Committed in:** `0181d7e` (Task 1 commit)

**3. [Rule 3 - Blocking] Explicit lambda parameter types on runningReduceIndexed cases**

- **Found during:** Task 1 (second compile after import fix)
- **Issue:** `xs.runningReduceIndexed((i, acc, v) => acc + i * v)` failed: Scala inferred `S = Any` for the unbound extension type parameter, then `acc + i * v` failed because `Any` has no `+` operator. The generated extension is `extension [S, T](self: Sequence[T]) { def runningReduceIndexed(operation: (Int, S, T) => S) }` — `S` is constrained only by the operation parameter. Tried `xs.runningReduceIndexed[Int, Int](fn)` syntactic form first; that parsed as Function1 apply (not extension type-arg passing) and produced "method apply in trait Function1 does not take type parameters".
- **Fix:** Type-ascribe on the lambda side: `(i: Int, acc: Int, v: Int) => acc + i * v`. Forces `S = Int` via the operation's return type and `T = Int` via the third parameter's match against the Sequence element type. Pattern documented inline as a reusable Scala 3 idiom for unbound-extension-type-param extensions.
- **Files modified:** `example/src/test/scala/KotlinFunction3BridgeTest.scala` (lines 90-99)
- **Verification:** `sbt example/testOnly KotlinFunction3BridgeTest` exits 0 with 15/15 pass.
- **Committed in:** `0181d7e` (Task 1 commit)

---

**Total deviations:** 3 auto-fixed (3 Rule 3 - Blocking, all related to Scala 3 inference / extension-resolution friction against the actual generated source).
**Impact on plan:** All deviations adapt the plan's literal templates to empirical reality. Plan-as-written would have failed to compile (deviation 1) or compiled with ambiguity errors (deviation 2) or compiled with Any-type inference failures (deviation 3). The corrected plan ships FUNCN-03 with stronger coverage (15 cases vs plan's ≥14 floor) and equivalent LOAD-BEARING semantics (arrow SequenceKt.zip arity-3..7 substitutes for IterableKt.zip arity-3 — same non-inline path; same compile-time regression guard).

## Issues Encountered

- **Plan template hardcoded methods that don't exist in generated source.** Plan 35-02-PLAN.md was written before Plan 35-01's deviation #1 (arity 3..22 ceiling vs 2..22) and the FUNCN-04 audit-vs-reality reconciliation. Plan 35-01 SUMMARY's "Cross-Reference for Plan 35-02" section flagged this in advance, and the executor objective added explicit guidance to verify each method via grep BEFORE writing the test. This worked: the pre-write audit caught all 4 missing-method classes (foldIndexed/reduceIndexed/mapIndexed/forEachIndexed/zipOrAccumulate) and the adapted scope landed on first-write-after-grep.
- **Scala 3 extension ambiguity** between `kotlin.sequences._ktInterop.zip` (arity-2) and `arrow.core._ktInterop.zip` (arity-3..10). Resolved by selective imports — pattern reusable for any future test combining both packages.
- **Scala 3 unbound-type-parameter inference** on `runningReduceIndexed`. Resolved by lambda-side type ascription. Pattern documented inline.

## FUNCN-03 Coverage Summary

| Category | Method | Receiver | Arity | Cases | Notes |
|----------|--------|----------|-------|-------|-------|
| stdlib | `scanIndexed` | `Sequence[T]` | 3 | 3 | Running totals + empty + index-weighting |
| stdlib | `runningFoldIndexed` | `Sequence[T]` | 3 | 2 | Index-aware string accumulator + single-element |
| stdlib | `runningReduceIndexed` | `Sequence[T]` | 3 | 2 | Accumulation + single-element edge |
| arrow | `SequenceKt.zip` | `Sequence[T]` | 3 | 4 | LOAD-BEARING (non-inline); equal/truncate/case-class/empty |
| arrow | `SequenceKt.zip` | `Sequence[T]` | 4 | 1 | Function4 ladder verification |
| arrow | `SequenceKt.zip` | `Sequence[T]` | 7 | 1 | Function7 high-slot verification (Pitfall 7 mitigation) |
| arrow | `MapKt.padZip` | `Map[K, A]` | 3 | 1 | Function3 on Map receiver (different element kind) |
| arrow | `MapKt.zip` | `Map[K, A]` | 2 | 1 | Function2 regression guard (Phase 33 invariant) |

**Total: 15 cases. ≥6 FUNCN-03 floor: SATISFIED. ≥14 project memory generous-coverage target: SATISFIED. Audit-listed Function3 stdlib coverage: 3/3 (scanIndexed + runningFoldIndexed + runningReduceIndexed; foldIndexed/reduceIndexed/foldRightIndexed/reduceRightIndexed don't emit per Plan 35-01 hasUnboundTypeParams finding).**

## Phase 35 Success Criteria — Final Checklist

| # | Criterion | Plan | Status |
|---|-----------|------|--------|
| 1 | `isSimpleType` accepts Function3..22 regardless of `ext.isInline` | 35-01 | Complete (predicate split — see 35-01-SUMMARY.md) |
| 2 | `adaptFunctionArg` arity 22 ceiling reused | 35-01 | Complete (Phase 33 latent infra reached for arity 3..10) |
| 3 | ≥6 munit tests in KotlinFunction3BridgeTest.scala | 35-02 | Complete (15 cases — 2.5× floor) |
| 4 | ≥130-method delta | 35-01 | Partial (12 actual; audit over-counted; coordinate revision with Phase 37) |
| 5 | 0 compile errors across existing 4 jars on clean build | 35-01 + 35-02 | Complete (sbt example/compile exit 0; sbt example/test exit 0; sbt plugin/test exit 0) |

## Cross-Reference for Phase 36 + Phase 37

- **Phase 36 (KCI integration):** Function3+ bridge feature-complete. KCI's `mutate { mutator -> Unit }` is Function1 (per Pitfall 4 + FEATURES.md audit) — uses the existing arity-1 inline path, NOT the Function3+ bridge. No additional FUNCN work needed before Phase 36.
- **Phase 37 (gate tightening):** v2.6 milestone success-gate threshold needs revision. Current ROADMAP GATE-03 expects ≥2050 method count (v2.5 baseline ≈1950 + ≥80 KCI + ≥130 FUNCN-01 unlock). Plan 35-01 actual yield is +12 not +130 (audit over-counted; hasUnboundTypeParams blocks most stdlib arity-3+ fns). Realistic post-v2.6 method count: ~1950 + 80 (KCI) + 12 (FUNCN-01) = ~2042 — just under threshold. Phase 37 should either lower GATE-03 to ≥2040 or document the audit reconciliation as accepted FUNCN-04 partial closure.
- **Plan 35-01 + Plan 35-02 together close Phase 35.** All 5 ROADMAP Phase 35 success criteria met (criterion 4 with documented partial closure). FUNCN-01 + FUNCN-02 + FUNCN-03 closed; FUNCN-04 partial (12/130).

## Self-Check: PASSED

- [x] `example/src/test/scala/KotlinFunction3BridgeTest.scala` — exists (verified via `test -f`)
- [x] Commit `0181d7e` (Task 1) — verified via `git log --oneline | grep 0181d7e`
- [x] 15 munit cases (`grep -c "^  test(" → 15`); ≥6 FUNCN-03 floor; ≥14 project memory generous-coverage target
- [x] 0 `isInstanceOf` / `asInstanceOf` (`grep -cE "isInstanceOf|asInstanceOf" → 0`)
- [x] 0 trailing semicolons (`grep -cE ";\\s*$" → 0`)
- [x] LOAD-BEARING arrow non-inline tests present (`SequenceKt.zip arity-3..7` — 6 cases)
- [x] Function2 regression guard present (`MapKt.zip arity-2` — 1 case)
- [x] Phase 33 invariant preserved (KotlinFunction2BridgeTest 13/13 green)
- [x] sbt scalafmtCheckAll exits 0
- [x] sbt example/testOnly KotlinFunction3BridgeTest: 15/15 pass
- [x] sbt example/test: 636/636 pass (no regressions)
- [x] sbt plugin/test: 348/348 pass (GATE-01f from Plan 35-01 still green)
- [x] FUNCN-03 closed; Phase 35 complete (modulo FUNCN-04 partial documented)

---
*Phase: 35-function3-bridge*
*Completed: 2026-05-04*
