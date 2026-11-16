---
phase: 179-pins-ctor-01-reduced-arity-companion-apply
verified: 2026-11-16
status: partial
requirements: [PINS-04]
basis: origin/main 27f487d3d
---

# Phase 179 verification: reduced-arity companion apply

**Goal:** `Point(1)` works for a class with a defaulted constructor parameter (pin `ctordefault-new-companion-apply-gap`).

**Verdict: partial.** The roadmap's own fixture (`Point(1)`, `Point(1, 7)`, `new Point(1)` on a Kotlin data class) is delivered on main, merged with green PR CI. Two things are not as claimed: the SUMMARY overstates what compiles (`Prefs(fontSize = 20)` still does not), and the mechanism and red-first findings the success criteria require are not recorded in the SUMMARY. Plain (non-data) classes are not shown to work.

## Evidence

- PR #97 "Derive reduced-arity companion apply for data classes with constructor defaults", merged 2026-11-15T17:09:40Z as merge commit `b91fb4bdf` (ancestor of origin/main). Feature commits `617e9d059` and `8e07084dd` (ktlint).
- PR #97 check rollup (all SUCCESS): lint, build, plugin on Kotlin 1.9/2.0/2.1/2.2/2.3/2.4, test-plugin, test-rest, test-gradle-plugin, showcase, collect-reports (Scala 3.9.0).
- Main-branch CI runs on the merge commits were cancelled by concurrency, so there is no green push-run on `b91fb4bdf` itself. Evidence is the PR head run only.

## Success criteria

| # | Criterion | Status | Evidence |
|---|---|---|---|
| 1 | Flipped fixture fails with scalac "missing argument" first; summary records why the ctor-default forwarder alone is not enough and the chosen mechanism | PARTIAL | Red state is visible in history: before `617e9d059` the fixture had `expect=compile-error` and `knownGapReason=... scalac reports missing argument`. No commit or CI run id showing the flipped fixture red is on record. 179-01-SUMMARY.md does not state why the forwarder alone is insufficient or the chosen mechanism (the plan required it). The commit message gives the mechanism (one companion `apply` per reduced primary-constructor overload, built by allocating the root class and calling the kotlinc marker+mask constructor) but not the "why not forwarder alone" finding. |
| 2a | `Point(1)`, `Point(1, 2)`, `new Point(1)` work | VERIFIED (data class only) | `pluginDeriveFixtures/ctordefault-data-class-companion-apply` on main: `Ctors.kt` has `data class Point(val x: Int, val y: Int = 2)`; `CtorPointApply.scala` calls `Point(1)`, `Point(1, 7)`, `new Point(1)`; `expect=success`, `expected.check` is 272 (= 2*100 + 7*10 + 2). Implementation: `CaseClassSynthesis.reducedApplies` (kettle-mapper), `Scala3CtorDefaultApply` in `Scala3Tree.kt`, `CaseClassRuntimeBacking.kt` (+24 lines). Unit test `ConstructorDefaultMappingTest` (+78 lines). I did not run the fixture; it ran in the PR's plugin legs. |
| 2b | Case/data-class apply fixtures stay green | VERIFIED (via PR CI only) | All PR #97 legs SUCCESS (above). |
| 2c | Budget lowered by 1 | VERIFIED | `.github/known-gaps-budget.txt` 62 -> 61 in `b91fb4bdf`. Pin fixture `ctordefault-new-companion-apply-gap` removed, replaced by `ctordefault-data-class-companion-apply` without `knownGapReason` (`git grep knownGapReason` on main finds no `ctordefault*` fixture). |

## PINS-04

SATISFIED for the roadmap fixture (data class). Not shown for a plain `class` with a defaulted constructor parameter: `reducedApplies` is in `CaseClassSynthesis` and its KDoc says it mirrors a case-class companion; the goal text says "a class". Scala 3 creator applications may cover plain classes, but no fixture on main asserts `Sized(1)` through a companion apply (`Ctors.kt` declares `Sized`, `Middle`, `Sibling`, which are exercised via `new`).

## Gaps

1. SUMMARY overclaims: "so `Prefs(fontSize = 20)` ... compile[s] and print[s] the defaulted value". On main, `FidelityReachProofTest.kt` (~lines 494-524) still carries `// KNOWN-GAP: Prefs(fontSize = 20) fails to compile (omitting a leading and a trailing default at once is not derived)` and asserts the failure. The plan allowed this pin to stay, but the SUMMARY text is wrong.
2. SUMMARY "Not covered" lists only the nested-class constructor default; the arbitrary-subset omission gap above is not listed.
3. Mechanism decision and "why the forwarder alone does not enable `Point(1)`" not recorded (criterion 1).
4. Plain-class companion apply unverified (see PINS-04).
5. No green push CI run on the merge commit (cancelled); only PR-head evidence.
