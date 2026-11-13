---
phase: 100-koin-core-static-only-object-runtime-backing-forwarder
plan: 05
subsystem: testing
tags: [kotlin-metadata, jvm-static, regression-gate, cross-library-check, companion-object, arrow, http4k, kotlinx-serialization-json]

# Dependency graph
requires:
  - phase: 100-04
    provides: "KoinCoreRealLibraryConsumerProofTest fully flipped to real value assertions, SC1/SC3/SC4 closed at the koin-core level"
provides:
  - "A fresh, cache-cleared, 7-module full-suite gate confirming DI-01's own SC1/SC2/SC4 hold, and SC3 holds narrowly for koin-core's own GlobalContext/Koin.get"
  - "A confirmed, base-reproduced, phase-attributable regression in 4 OTHER real-library proof-test classes (ArrowConsumerProofTest, CompanionFixtureTest, Http4kConsumerProofTest, JsonCompletionConsumerProofTest -- 21 failing tests total), discovered by exactly the cross-library behavior-change check this plan's own objective required"
  - "The kettle-compiler-plugin IrModuleExtractor.kt:429 Scope Decision, recorded by name regardless of the gate outcome"
affects: [100-06-or-later-fix-plan]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Gate-evidence-first closing discipline: Task 1's own fresh, cache-cleared full-suite run is the authority; a plan's prior module-scoped sweeps (100-02/100-03, which only ran kettle-mapper/kettle-metadata-frontend plus a *KoinCoreRealLibraryConsumerProofTest*-scoped kettle-testkit slice) are not a substitute for a full :kettle-testkit:test run before a phase close"

key-files:
  created:
    - .planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-GATE-EVIDENCE.md
  modified: []

key-decisions:
  - "Did NOT proceed to Task 2 (docs/FEATURE_PARITY.md disclosure, VALIDATION finalize, REQUIREMENTS/ROADMAP/STATE hand-ticks) because 100-GATE-EVIDENCE.md reads PHASE100-GATE: FAIL, per this plan's own explicit gate condition ('if 100-GATE-EVIDENCE.md does not contain a line starting PHASE100-GATE: PASS, do not tick anything -- STOP and report')"
  - "Did NOT attempt to fix the regression in production code, per this plan's own scope guard ('This plan changes docs and bookkeeping only. If Task 1's fresh gate finds a real regression, STOP and report rather than fixing production code here')"
  - "Verified the regression against the pre-phase base (commit 9ad1685d, immediately before 100-01's first commit) inside a disposable detached worktree before concluding it is phase-attributable, not pre-existing -- all 21 failing tests PASS on that base"

patterns-established: []

requirements-completed: []

# Metrics
duration: ~55min
completed: 2026-10-23
---

# Phase 100 Plan 05: Closing Gate -- BLOCKED on a Confirmed Cross-Library Regression Summary

**A fresh, cache-cleared, 7-module full-suite gate confirms DI-01's own SC1/SC2/SC4 hold and SC3 holds narrowly for koin-core itself, but the gate's own required cross-library behavior-change check found a real, base-reproduction-confirmed regression in 4 OTHER real-library proof-test classes (`ArrowConsumerProofTest` x17, `CompanionFixtureTest` x1, `Http4kConsumerProofTest` x1, `JsonCompletionConsumerProofTest` x2 -- 21 failing tests), caused by 100-02/100-03's widened `hasDispatchableTwin`/`jvmOwnerIsStatic` computation wrongly marking some companion-object members as static-only; per this plan's own scope guard, the regression is disclosed and NOT fixed here, Task 2 did not run, and `DI-01` is NOT ticked.**

## Performance

- **Duration:** ~55 min (07:17:00 cache-clear start to 08:12:00 gate-evidence commit, including the ~13 min compiler-plugin run, ~5 min testkit run, and the ~2 min pre-phase-base worktree reproduction)
- **Started:** 2026-10-23T07:17:00Z (approx)
- **Completed:** 2026-10-23T08:12:00Z (approx)
- **Tasks:** 1 of 2 completed (Task 1 only; Task 2 did not run, per the plan's own gate condition)
- **Files modified:** 1 (created)

## Accomplishments

- Ran a fresh, cache-cleared (`rm -rf ~/.kettle/consumer-cache`, confirmed absent before and after), single-Scala-leg (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`), sequential (one `--rerun` per module, never concurrent) full-suite gate across all 7 modules named in `100-VALIDATION.md`.
- Confirmed DI-01's SC1 (`KoinCoreRealLibraryConsumerProofTest`, 5/5 green, including the flipped `KOIN-CORE-E2E-STATICONLY: hello from koin|hello from koin|hello from koin|hello from koin|true` and `KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (fixed, expected 0): 0`), SC2 (`StaticOnlyObjectExtractionTest` 3/3 green, `JvmStaticObjectMemberMappingTest` 4/4 green), and SC4 (single leg, same real invocation) all hold on this fresh run's own XML.
- Confirmed SC3 holds narrowly: koin-core's own `GlobalContext`/`Koin.get(KClass, ...)` call sites (the file's other 3 tests) stayed green, unregressed.
- Ran the required cross-library behavior-change check (this plan's own objective, and `100-RESEARCH.md`'s own named risk) and found a genuine regression: 21 previously-green tests across 4 OTHER real-library proof-test classes now fail, all companion-object-member-shaped failures (`arrow/core/Option$.catch`/`.tryCatchOrNone`/`.tryCatch` wrongly flagged `expected ... to be static, but it is an instance method; skipped`; `Envelope$.apply`/`Response$.apply` throwing `VerifyError: Operand stack underflow`; `WsMessage`/`Body` Companion probes throwing a wrapped `InvocationTargetException`).
- Reproduced the regression against the pre-phase base (`9ad1685d`, immediately before 100-01's first commit `64bdc78a`) inside a disposable detached worktree: all 21 tests PASS there, confirming the failures are phase-attributable, not pre-existing. Worktree removed and confirmed clean via `git worktree list`.
- Recorded the `kettle-compiler-plugin` `IrModuleExtractor.kt:429` Scope Decision by name, independent of the gate's own FAIL verdict (the decision's own reasoning is unaffected by the regression found).
- Per the plan's own explicit gate condition, stopped before Task 2: `docs/FEATURE_PARITY.md`, `100-VALIDATION.md`, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, and `.planning/STATE.md` are all untouched by this plan. `DI-01` remains unticked.

## Task Commits

1. **Task 1: Fresh cache-cleared full-suite gate, with failure attribution, cross-library behavior-change check, and the IrModuleExtractor Scope Decision (SC1-SC4)** - `d7bb5ff3` (docs) -- wrote and committed `100-GATE-EVIDENCE.md` with its own `PHASE100-GATE: FAIL` verdict line, per the plan's own unconditional Task 1 commit instruction (commit the evidence file regardless of verdict).
2. **Task 2: Disclose, finalize VALIDATION, hand-tick REQUIREMENTS/ROADMAP/STATE** - **did not run.** The task's own first instruction is: "Gate: if `100-GATE-EVIDENCE.md` does not contain a line starting `PHASE100-GATE: PASS`, do not tick anything -- STOP and report." `100-GATE-EVIDENCE.md` reads `PHASE100-GATE: FAIL`, so this task was correctly skipped in its entirety -- zero edits to any of its 5 target files.

**Plan metadata:** (this commit, created after this SUMMARY)

## Files Created/Modified

- `.planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-GATE-EVIDENCE.md` - created. 7 headed sections (`## Cache clearing`, `## Scala matrix leg`, `## Gate commands, base hash, HEAD hash`, `## Success criteria re-confirmation`, `## Cross-library behavior-change check`, `## Scope Decision -- kettle-compiler-plugin's IrModuleExtractor.kt:429`, `## Module runs`, `## Failure attribution`), ending with `PHASE100-GATE: FAIL -- ...`.

## Full gate -- module-by-module counts and verdict

| Module | Tests | Failures | Errors | Skipped | BUILD line |
|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` |
| kettle-metadata-frontend | 140 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` |
| kettle-mapper | 405 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 1m 43s` |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 12m 39s` |
| **kettle-testkit** | 349 | **21** | 0 | 1 | **`BUILD FAILED in 4m 31s`** |
| **Total** | **2489** | **21** | **0** | **1** | **6/7 SUCCESSFUL, 1/7 FAILED** |

**Overall verdict: `PHASE100-GATE: FAIL`.** 6 of 7 modules are clean; `kettle-testkit` has 21 failing tests, all confirmed as a phase-attributable regression (not pre-existing -- see below), zero errors, plus the single standing, pre-existing `ContextReuseCanaryTest` skip (unrelated).

## Cross-library behavior-change check -- finding

**A real, undisclosed behavior change WAS found** -- not "zero found." This is exactly the risk `100-RESEARCH.md`'s own Scope Guards section named ("this fix is a general front-end/mapper change... it may ALSO silently change behavior for any OTHER real-library proof test whose library directly exercises a static-only `@JvmStatic`-on-an-object/companion function shape") and exactly what this plan's own Task 1 Step 4 required checking for.

| Test class | Tests | Failures | Exact measured symptom |
|---|---|---|---|
| `ArrowConsumerProofTest` | 22 | 17 | `IllegalStateException: runtime-backing skips deriving the real arrow-core-jvm jar: [kettle: arrow/core/Option$.catch expected arrow/core/Option$Companion.tryCatchOrNone(...) to be static, but it is an instance method; skipped, ...]` (plus the dedicated zero-skips test measuring 4 skips) |
| `CompanionFixtureTest` | 6 | 1 | `java.lang.VerifyError: Operand stack underflow` at `kettle/companion/Envelope$.apply(...)` |
| `Http4kConsumerProofTest` | 14 | 1 | `java.lang.VerifyError: Operand stack underflow` at `org/http4k/core/Response$.apply(...)` |
| `JsonCompletionConsumerProofTest` | 4 | 2 | `CompanionValueProbe`/`BodyJsonProbe` outcome `Failure(java.lang.reflect.InvocationTargetException)`, expected value but got `null` |

**Pre-phase-base reproduction (confirms genuine regression, not pre-existing):** `git worktree add --detach <scratch>/p100-base 9ad1685d` (the commit immediately before 100-01's first commit `64bdc78a`), cleared `~/.kettle/consumer-cache` again inside that worktree, ran
`./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*" --tests "*CompanionFixtureTest*" --tests "*Http4kConsumerProofTest*" --tests "*JsonCompletionConsumerProofTest*" --rerun --continue --console=plain` there:

```
BUILD SUCCESSFUL in 1m 51s
```

All 21 tests that fail on HEAD PASS on the pre-phase base -- confirmed directly in that run's console output. Worktree removed (`git worktree remove --force --force`), confirmed clean via `git worktree list` (only the main working tree remains).

**Working hypothesis (disclosed as an investigative lead for a future fix plan, NOT verified to the point of a production fix):** `MetadataClassExtractor.kt`'s widened gate computes `hasRealDispatchableTwin(decl.name)` using the Kotlin-metadata-declared name of the function against the object/companion's own real class file. For `KoinJavaComponent` (no renaming/relocation anywhere in its surface) `decl.name` always equals the real compiled JVM method name, so the check is sound. For Arrow's `Option.catch`/`.tryCatchOrNone`/`.tryCatch` and for http4k's/kotlinx-serialization-json's companion `apply` factory members (plausibly routed through the already-disclosed `CompanionFactoryRelocation` mechanism in `docs/FEATURE_PARITY.md`'s own fixes table), the Kotlin-declared name and the real compiled JVM method name diverge for reasons the extractor-level check does not account for, so `hasRealDispatchableTwin` wrongly concludes "static-only" for a genuinely instance-dispatched member. The resulting wrong `jvmOwnerIsStatic = true` is either safely caught and skipped by `ModuleFacadeRuntimeBacking.apply`'s own verify step (Arrow's case) or, for a different emission path not guarded by that same verify step (the likely explanation for `Envelope$.apply`/`Response$.apply`'s `VerifyError`), produces a genuinely malformed class file. This is recorded as a lead only; a future fix plan must re-derive and confirm the exact mechanism before touching production code.

## IrModuleExtractor.kt:429 Scope Decision -- exact wording recorded

> Recorded here as a named, deliberate decision regardless of the gate's own FAIL verdict above (this
> decision is independent of the regression found in `kettle-testkit`, and `100-RESEARCH.md`'s own Open
> Question 1 reasoning holds unchanged either way): `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:429`
> has the structurally identical restrictive pattern (`hasDispatchableTwin = !ownerIsValueClass ||
> function.overriddenSymbols.isNotEmpty()`, gated to value classes only, the same restriction
> `MetadataClassExtractor.kt`'s function-side gate had before 100-02's fix) -- but it backs a genuinely
> DIFFERENT extraction path: live Kotlin IR, exercised only when Kettle's own compiler plugin is attached
> directly to a `kotlinc` invocation (Kettle's own `kettle-runtime` module and any `kettle-compiler-plugin`
> test fixture). Every real published library jar Kettle derives -- including `koin-core-jvm` -- goes through
> `kettle-metadata-frontend`'s `MetadataClassExtractor` exclusively; it is never compiled with Kettle's plugin
> attached. DI-01's own success criteria (SC1-SC4) are all scoped to the metadata-frontend path and a bare
> regression fixture that itself goes through that same path, not through `kettle-compiler-plugin`'s IR
> extraction. Widening `IrModuleExtractor.kt` too would be a second, independent generalization with its own
> separate test surface (mirroring `ValueClassIrProbeTest.kt`'s own existing precedent) and is therefore left
> deliberately out of this phase's scope -- a named, considered decision, not a silent omission. (Given the
> regression found above in the metadata-frontend path's own analogous widening, a future attempt to widen
> `IrModuleExtractor.kt` the same way should additionally account for the same declared-name-vs-real-JVM-name
> divergence risk this gate just measured.)

## docs/FEATURE_PARITY.md -- confirmed byte-for-byte unchanged, including the preserved bullet

This plan did NOT edit `docs/FEATURE_PARITY.md` at all (Task 2 did not run). The seven-reified-refusals
bullet (`**koin-core's entire registration/retrieval reified-generics family is unreachable from Scala, with
no non-reified public twin for registration at all**`, lines 453-462) and the `KoinJavaComponent`
static-only-object bullet immediately below it (`**A Kotlin \`object\` whose own members compile
STATIC-ONLY, with zero instance-dispatchable form at any arity, has no working runtime-backed forwarder**`,
lines 463-477) are BOTH still present, byte-for-byte identical to how they read before this plan started --
confirmed via `git diff --stat d8c63bc1..HEAD -- docs/FEATURE_PARITY.md` returning empty (zero diff).

## Decisions Made

- Stopped before Task 2 strictly because `100-GATE-EVIDENCE.md` reads `PHASE100-GATE: FAIL`, per this plan's own explicit, unambiguous gate condition -- no judgment call involved.
- Did not attempt any production-code fix for the regression, per this plan's own scope guard reserving that explicitly for a future plan.
- Verified the regression's phase-attribution via a disposable detached worktree at the pre-phase base before concluding it is a genuine regression rather than assuming it from the mechanism alone.
- Recorded the `IrModuleExtractor.kt:429` Scope Decision anyway (it is independent of the gate's pass/fail outcome and the plan explicitly asks for it regardless).

## Deviations from Plan

None in the sense of unauthorized scope changes -- this plan's own written contract explicitly anticipates and directs this exact outcome ("If Task 1's fresh gate finds a real regression, STOP and report rather than fixing production code here"; "fails only on HEAD -> regression: STOP and report (do not tick DI-01)"). The deviation from the HAPPY-PATH narrative implied by the plan's own `must_haves.truths` (which assumed the fresh run would be green or only pre-existing) is the measured, disclosed finding itself, not a plan violation -- the plan's own contingency path was followed exactly.

## Issues Encountered

- `kettle-testkit:test` took 4m31s and failed with 21 test failures on the very first fresh, cache-cleared run of this module since 100-01 started -- none of 100-02/100-03/100-04's own module-scoped regression sweeps ran the WHOLE `kettle-testkit` module (100-02's sweep ran `kettle-metadata-frontend`, `kettle-mapper`, and a `*ModuleFacadeRuntimeBacking*`/`*RuntimeBackingSpec*`-filtered `kettle-tasty-emitter` slice, plus a `*KoinCoreRealLibraryConsumerProofTest*`-filtered `kettle-testkit` measurement; 100-03's sweep ran only `kettle-mapper`; 100-04 ran only the one target test class), so this regression was invisible until this plan's own full, unfiltered module run.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Phase 100 is NOT closed.** `DI-01` remains unticked (`- [ ] **DI-01**` in `.planning/REQUIREMENTS.md`, unchanged by this plan); `.planning/ROADMAP.md`'s Phase 100 checkbox, plan checkboxes, and Progress row are all unchanged; `.planning/STATE.md` is unchanged; `100-VALIDATION.md`'s frontmatter is unchanged (`status: draft`, `wave_0_complete: false`).
- A new plan is needed before this phase can close: investigate and fix the regression this gate found (the working hypothesis above is a starting point, not a confirmed diagnosis), re-run the 4 affected classes (and ideally the whole `kettle-testkit` module again) to confirm green, then re-run a fresh full 7-module gate, and only then re-attempt this closing plan's own Task 2.
- `100-GATE-EVIDENCE.md` (this plan's own output) is committed and available as the exact, reproducible starting point for that next plan -- it already contains the quoted failure messages, the exact pre-phase-base reproduction command, and the working hypothesis.

---
*Phase: 100-koin-core-static-only-object-runtime-backing-forwarder*
*Completed: 2026-10-23*

## Self-Check: PASSED

- FOUND: `.planning/phases/100-koin-core-static-only-object-runtime-backing-forwarder/100-GATE-EVIDENCE.md`
- FOUND commit: `d7bb5ff3`
- CONFIRMED: `.planning/REQUIREMENTS.md` still reads `- [ ] **DI-01**` (grep count 1, unticked)
- CONFIRMED: `git worktree list` shows only the main working tree (no leftover `p100-base`)
- CONFIRMED: `git diff --stat d8c63bc1..HEAD -- docs/FEATURE_PARITY.md .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md` returns empty (zero diff on all four bookkeeping files)
