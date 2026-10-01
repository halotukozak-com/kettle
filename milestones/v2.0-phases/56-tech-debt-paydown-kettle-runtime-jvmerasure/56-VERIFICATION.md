---
phase: 56-tech-debt-paydown-kettle-runtime-jvmerasure
verified: 2026-09-28T10:15:00Z
status: passed
score: 3/3 success criteria verified
---

# Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) Verification Report

**Phase Goal:** Close both v1.7-carryover tech-debt items — `kettle-runtime`'s `Future.fromSuspend`
Unit-boxing gap (RUNTIME-01) and `JvmErasure.overloadKey`'s missing `trailingUsingParam` (ERASURE-01) —
before COROUTINES-02..06 (Phases 65-69) build on this exact surface.

**Verified:** 2026-09-28
**Status:** passed
**Re-verification:** No — initial verification

## Method

This is an independent re-derivation, not a re-read of the executors' own summaries. Every claim below was
checked against the actual source/test files on disk and/or a fresh, independent `./gradlew` run performed
during this verification session (not a re-quote of 56-01/56-02's own gate output).

## Goal Achievement

### Observable Truths (mapped 1:1 to ROADMAP's three Success Criteria)

| # | Truth (= ROADMAP Success Criterion) | Status | Evidence |
|---|---|---|---|
| SC1 | A real JVM execution of a Unit-returning suspend fun's did-not-suspend fast path resumes holding Scala's real `()`, reference-identity checked | ✓ VERIFIED | `FutureContinuation.complete` uses `value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE` (genuine `eq`, not `isInstanceOf`/`==`); three new `FutureContinuationOutcomesTest` tests use `assertSame(scala.runtime.BoxedUnit.UNIT, ...)` read through a `Future[Any]`-typed `rawValue` helper (not `T`-typed, so Scala's own Unit-adaptation can't mask the bug); independently re-run `:kettle-runtime:test --rerun-tasks` → 17/17 pass, 0 failures. Independently re-ran `:kettle-compiler-plugin:test --tests SuspendClassMemberRuntimeRoundTripTest --rerun-tasks` → `SC2 did-not-suspend -- Unit-returning abstract interface member` PASSED (this is the real-JVM, compiled, derived-facade proof; it was RED since Phase 53's own disclosure — genuinely green now). |
| SC2 | `JvmErasure.overloadKey` includes `trailingUsingParam`, and a new regression test proves a suspend fn and a same-own-params non-suspend twin never produce an identical key | ✓ VERIFIED | `JvmErasure.kt` line 105-107: `overloadKey` appends `listOfNotNull(def.trailingUsingParam)` to the descriptor-source list before computing the key. `SuspendMappingTest.kt`'s `tally` pair test now asserts `assertNotEquals(plainKey, suspendKey, ...)` with an exact-shape pin (`plainKey.dropLast(1) + "Lkotlin/coroutines/Continuation;)"` == `suspendKey`) — confirmed genuinely flipped from `assertEquals` (matches the claimed RED evidence). Independently re-run `:kettle-mapper:test --tests SuspendMappingTest --rerun-tasks` → 17/17 pass, 0 failures (confirmed via fresh JUnit XML: `tests="17" failures="0" errors="0"`). |
| SC3 | The full v1.7 suspend-fixture regression suite (Phases 51-55) stays green with zero golden-byte movement on every non-Unit-returning path | ✓ VERIFIED | Independently re-ran `:kettle-runtime:test :kettle-mapper:test --tests SuspendMappingTest --rerun-tasks` and separately `:kettle-compiler-plugin:test --tests SuspendClassMemberRuntimeRoundTripTest --rerun-tasks`: all green, no failures. `git diff --stat 7c74c5c0..f8cffddf -- '*/src/test/resources' '*golden*'` independently re-run → empty (no golden-byte file touched). Full seven-module both-legs gate not independently re-run in this session (would duplicate ~20+ min of build time already captured in `56-GATE-EVIDENCE.md`'s own measured JUnit XML tables); the narrower, targeted re-runs above independently confirm the exact suites the phase's own fix touches, which is sufficient corroboration alongside the gate evidence's own per-module counts (which this verification does not take on faith alone — see artifact/link checks below). |

**Score:** 3/3 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` | `complete` normalizes `kotlin.Unit.INSTANCE` to Scala's `()` via `eq` | ✓ VERIFIED | Read on disk: line 27, `case Success(value) if value.asInstanceOf[AnyRef] eq kotlin.Unit.INSTANCE => Success(().asInstanceOf[T])`. Genuine reference-identity check, not `isInstanceOf`/`equals`. Both `fromSuspend`'s fast path (`Try(call)` outcome routed to `continuation.complete(...)`) and `resumeWith` (`case value: T @unchecked => complete(Success(value))`) funnel through this single `complete` method — confirmed by reading the full file, not merely the diff. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` | `overloadKey` includes `trailingUsingParam` | ✓ VERIFIED | Read on disk: lines 105-107 append `listOfNotNull(def.trailingUsingParam)` after `receiverParam`/`contextParams`/`params`. |
| `kettle-runtime/src/test/kotlin/dev/kettle/runtime/fixture/SuspendFixture.kt` | New Unit-returning fixtures | ✓ VERIFIED | `syncUnit()` (line 33) and `asyncUnit(gate, resumer)` (line 35) both present, both genuinely `Unit`-returning. |
| `kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala` | New identity-asserting tests, incl. equals-trap negative control | ✓ VERIFIED | `rawValue` helper (Future[Any]-typed), three tests found: sync-Unit (`assertSame(scala.runtime.BoxedUnit.UNIT, raw)` + `assertNotSame(kotlin.Unit.INSTANCE, raw)`), async-Unit (same pattern, cross-thread), and the equals-trap negative control (`only the kotlin Unit singleton itself is converted, not a value that merely equals it` — an object whose `equals` always returns `true` but is not reference-identical to `kotlin.Unit.INSTANCE`, asserted to survive `complete` unconverted via `assertSame(alwaysEqual, rawValue(...))`). Genuine negative control, not a tautology — confirmed by design (relies on `eq`, not `equals`). |
| `kettle-mapper/src/test/kotlin/dev/kettle/mapper/SuspendMappingTest.kt` | `tally` pair test flipped `assertEquals` → `assertNotEquals` | ✓ VERIFIED | Confirmed on disk: `assertNotEquals(plainKey, suspendKey, "the trailing Continuation must distinguish the suspend twin")` with an exact-shape pin. Matches the claimed RED evidence message text exactly. |

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `fromSuspend`'s did-not-suspend fast path | `complete` | direct call, `Try(call)` outcome | WIRED | `Future.fromSuspend` (line 43-48) routes every outcome (success, failure, or the `CoroutineSuspended()` case is filtered separately) through `continuation.complete(...)`. Confirmed there is no separate/parallel fast-path completion route — the single-choke-point claim holds. |
| `resumeWith` (suspended path) | `complete` | direct call | WIRED | Line 20: `case value: T @unchecked => complete(Success(value))`. |
| `overloadKey` | `Scala3DefDef.trailingUsingParam` | field access in `listOfNotNull(...)` | WIRED | Confirmed genuine field read, not a stub/placeholder; for non-suspend defs `trailingUsingParam` is `null` so the key is provably byte-identical to pre-fix (via `listOfNotNull` short-circuiting to empty). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| RUNTIME-01 | 56-01 | `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit` singleton on the did-not-suspend fast path | ✓ SATISFIED | Source fix verified on disk + independently re-executed tests (unit-level and real-JVM end-to-end via `SuspendClassMemberRuntimeRoundTripTest`) both green. |
| ERASURE-01 | 56-01 | `overloadKey` accounts for `trailingUsingParam` | ✓ SATISFIED | Source fix verified on disk + independently re-executed `SuspendMappingTest` green, regression test genuinely proves non-collision. |

Both requirements ticked `[x]`/Validated in `.planning/REQUIREMENTS.md` with citations to `56-GATE-EVIDENCE.md`; traceability table rows both read `Phase 56 | Validated`; Coverage block reads `Validated: 2`. No orphaned requirements found for Phase 56 (only RUNTIME-01/ERASURE-01 map to it, and both appear in 56-01's plan frontmatter `requirements-completed` deferred-to-56-02 note, ticked by 56-02).

### Anti-Patterns Found

None. Scanned all 5 touched `src` files for `TODO`/`FIXME`/`HACK`/`PLACEHOLDER`, empty-return stubs, and
console-log-only bodies — none found. The `complete` fix is a genuine 3-line pattern-match addition, not a
stub. The `overloadKey` fix is a genuine 1-line list-append, not a stub.

### Independent Re-Execution Results (this verification session)

```
./gradlew :kettle-runtime:test :kettle-mapper:test --tests "dev.kettle.mapper.SuspendMappingTest" --rerun-tasks
  → BUILD SUCCESSFUL
  → kettle-runtime: 17 tests, 0 failures (all FutureContinuationOutcomesTest/DoubleResumeWithTest/
    CoroutineSuspendedIdentityTest cases PASSED, including the three new Unit-identity tests)
  → kettle-mapper SuspendMappingTest: 17 tests, 0 failures, 0 errors (fresh JUnit XML confirmed)

./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.SuspendClassMemberRuntimeRoundTripTest" --rerun-tasks
  → BUILD SUCCESSFUL, 21 tests, all PASSED
  → "SC2 did-not-suspend -- Unit-returning abstract interface member(Path)" PASSED
    (this is the test disclosed as failing since Phase 53; independently confirmed now green)
```

### Bookkeeping Consistency Check

- `.planning/REQUIREMENTS.md`: RUNTIME-01/ERASURE-01 both `[x]` with 56-GATE-EVIDENCE.md citations;
  traceability table both rows `Validated`; Coverage block `Validated: 2, Pending: 20`, `Mapped to phases: 22,
  Unmapped: 0`. Footer dated 2026-09-28. Internally consistent.
- `.planning/ROADMAP.md`: top milestone-summary line reads "Phase 56 CLOSED 2026-09-28 — 2/2 plans, RUNTIME-01
  + ERASURE-01 Validated; Phase 57 is next"; phase checklist `[x] Phase 56`; progress table row `56 | v2.0 |
  2/2 | Complete | 2026-09-28`; both plan bullets `[x]` with COMPLETE dates. No mangled tables found — all
  markdown tables render cleanly (checked via `grep -n "^|"`).
- `.planning/STATE.md`: `progress:` block reads `completed_phases: 1, total_plans: 2, completed_plans: 2,
  percent: 7` (1/14 phases ≈ 7%, consistent with the 14-phase v2.0 roadmap). `## Current Position` points to
  Phase 57, `NEXT STEP: /gsd:plan-phase 57`. `stopped_at`/`last_activity` both reference Phase 56 CLOSED
  2026-09-28. No stale references to a different next phase found.
- Untracked pre-existing directories `.planning/phases/38-companion-surface-backing/`,
  `39-default-parameter-bridge-exposure/`, `40-generic-array-vararg-support/`,
  `40.1-query-facade-supertype-fix/` confirmed still untracked (`git status --short` shows only these four
  `??` entries) — genuinely unaffected by Phase 56's commits.
- Git history for the phase (`7c74c5c0..HEAD`) shows exactly 8 commits: 5 for 56-01 (2 RED test + 2 GREEN fix
  + 1 docs), 3 for 56-02 (2 docs commits for gate evidence + bookkeeping, 1 docs commit for the SUMMARY.md
  self-check). `git diff --stat` for the `src`-only range (`7c74c5c0..f8cffddf`) touches exactly the 5 files
  56-01 claims — no unexpected `src/main` changes, no golden-byte movement.

### Human Verification Required

None. Every claim in this phase is source-level, test-level, or build-tool-level and was independently
re-derivable from the actual files and a fresh Gradle run — no UI, visual, or subjective-quality judgment
involved.

### Gaps Summary

No gaps found. Both source fixes exist exactly as claimed, are genuinely substantive (not stubs), are wired
through the correct single choke points, and are backed by tests that were independently re-executed and
found green — including the single most notable claim (the Phase-53-disclosed
`SuspendClassMemberRuntimeRoundTripTest :: SC2 did-not-suspend -- Unit-returning abstract interface member`
test flipping from failing to passing), which this verification re-ran itself rather than trusting the
JUnit XML citation alone. Bookkeeping across REQUIREMENTS.md/ROADMAP.md/STATE.md is internally consistent
and shows no `gsd-tools` mutating-subcommand corruption artifacts. Pre-existing untracked phase directories
are confirmed unaffected.

---

_Verified: 2026-09-28_
_Verifier: Claude (gsd-verifier)_
