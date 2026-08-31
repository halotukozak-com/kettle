---
gsd_state_version: 1.0
milestone: v1.1
milestone_name: Extended Kotlin Fidelity
status: in_progress
stopped_at: Completed 12-01-PLAN.md
last_updated: "2026-08-31T07:43:32.274Z"
last_activity: "2026-08-31 — 12-01 committed (162d985, 9e090a7); TypeAliasGroundTruthTest froze real-scalac package-level alias TYPEDEF shapes both legs (no TEMPLATE, lives in the Alias$package$ module TEMPLATE), Mirror/match transparency proven by JVM execution under -Werror; InterfaceDelegationProbeTest + 12-DELEGATION-PROBE.md: delegation zero production code, generic-supertype delegation resolved (GStore.pick extracts kotlin.Int); full fast-leg gate green; zero production code changed"
progress:
  total_phases: 8
  completed_phases: 1
  total_plans: 6
  completed_plans: 4
---

# Project State

## Project Reference

See: `.planning/PROJECT.md` (updated 2026-08-29 — v1.1 milestone started).

**Core value:** A Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac`
resolves and typechecks it directly from the generated TASTY — extension methods, data classes, sealed class
hierarchies, `Mirror` derivation, and context parameters behave as native Scala 3 constructs, no Java-interop
fallback needed. **Validated in v1.0.**

**Current focus:** v1.1 (Extended Kotlin Fidelity) — deepen Kotlin→Scala 3 fidelity: finish default argument
values (FIDELITY-01), full `@JvmInline value class` support (FUTURE-05/06), fix generic-constructor type
inference (FEATURE-PARITY row 27, architectural), and add new constructs (`typealias`, interface delegation,
`inner class`, complex type bounds). Also retroactively formalize the 2026-08-29 post-v1.0 gap-closure work
(FIDELITY-02..06, FUTURE-07/10/11, mutable `var` properties) as tracked v1.1 requirements. Scala 2 → TASTY
stays out of scope. Currently defining requirements → roadmap.

## Current Position

Phase: 12 — Type Aliases & Interface Delegation (IN PROGRESS)
Plan: 12-01 complete (ground truth & delegation probe — measurement only); next is 12-02 (typealias implementation)
Status: 12-01 done — `delegation zero-code: yes` means 12-02 is typealias-only; 12-03 closes and ticks TYPEALIAS-01/02 + DELEG-01
Last activity: 2026-08-31 — 12-01 committed (162d985, 9e090a7); TypeAliasGroundTruthTest froze real-scalac package-level alias TYPEDEF shapes both legs (no TEMPLATE, lives in the Alias$package$ module TEMPLATE), Mirror/match transparency proven by JVM execution under -Werror; InterfaceDelegationProbeTest + 12-DELEGATION-PROBE.md: delegation zero production code, generic-supertype delegation resolved (GStore.pick extracts kotlin.Int); full fast-leg gate green; zero production code changed

v1.1 roadmap: 8 phases (11-18), execute in numeric order.
- **11** Retroactive Formalization & Row 27 Spike → **12** Type Aliases & Interface Delegation →
  **13** Inner Classes → **14** Default Argument Values (Full) → **15** Complex Type-Parameter Bounds →
  **16** Generic-Constructor Type Inference & F-Bounds (gated on Phase 11 verdict) →
  **17** Value Classes & Unsigned Primitives → **18** Milestone Validation

v1.0 shipped 2026-08-28 (tag `v1.0`, archived to `.planning/milestones/v1.0-*`). Between v1.0 and v1.1's
formal start, 37 ad-hoc post-v1.0 commits (2026-08-29) closed most of the original v1.1 candidate list
directly against `FEATURE-PARITY.md` — Phase 11 formalizes those as tracked v1.1 requirements
(FIDELITY-01a/02..06/14, FUTURE-07/10/11).

## Performance Metrics

Resets per milestone. v1.0 metrics: see `.planning/milestones/v1.0-ROADMAP.md` and phase `SUMMARY.md` files.

| Phase-Plan | Duration | Tasks | Files |
|------------|----------|-------|-------|
| 11-01 | ~40 min | 3 | 8 |
| 11-02 | ~90 min | 3 | 2 (0 production on master) |
| 11-03 | ~35 min | 2 | 2 (0 production) |
| Phase 12 P01 | 35min | 3 tasks | 3 files |

## Accumulated Context

### Established Project-Wide Disciplines (carry forward into every future milestone)

- **"Measured, not assumed"**: every new TASTY/JVM shape is verified against real dotc/scalac/kotlinc output
  (javap, TASTY byte dumps, tasty-query) before being implemented. Founding discipline since Phase 1,
  reconfirmed every phase through Phase 10 and every 2026-08-29 gap-closure commit.
- **Rung-3 evidence bar**: a requirement is only tickable with real kotlinc → real Kettle plugin → real scalac
  → real JVM EXECUTION, not typecheck-only success. Typecheck-only success has historically hidden real gaps
  (the `MODULE$` bug, FIDELITY-09/10/11, the reified/value-class runtime traps found 2026-08-29).
- **Multi-plan-requirements bookkeeping**: only a phase's designated CLOSING plan may mark that phase's
  requirement IDs `[x]` Complete in REQUIREMENTS.md. A real past bug (an executor ticking early) is why this
  is enforced — held across every multi-plan phase in v1.0 (3, 4, 5, 6, 8, 10), verified at milestone audit.
- **Concurrent-Gradle-build hazard**: never run two full Gradle builds against the same non-worktree checkout
  concurrently (documented occurrences at 08-05, 08-10). Plan execution within a phase runs fully sequential
  for this reason.
- **"Skip with warning, never abort"**: an unrepresentable Kotlin construct is refused via the
  `UnsupportedFeature`/`UnsupportedConstruct` registry with a located, categorized diagnostic — the module
  still compiles, nothing is silently mis-emitted. Reconfirmed 2026-08-29 for reified type params and value
  classes (both were silently-broken runtime traps before, now correctly refused).

### Row 27 / GENINFER-01 spike verdict (11-02, 2026-08-30)

- **GO.** Full evidence in `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`.
- **Corrected root cause:** real scalac writes a FRESH `TYPEPARAM` in the primary-constructor `DEFDEF`
  (not the hypothesised cross-scope `SHAREDtype`) and references it from the ctor's value-parameter types
  via `TYPEREFdirect` — the existing DEFDEF-local 08-06 `Picked`/`Patch`/`resolvePatches` mechanism.
  `Row27GroundTruthTest` (permanent, MEASUREMENT ONLY) pins this on both legs.
- **Prototype proven:** pickling `primaryConstructor` exactly like a generic method (~53-line change to one
  function + one call site, no `Scala3TypeMapping.kt` change) turned all three PINNED
  `GenericConstructorInferenceAcceptanceTest` cases green on 3.3.8 AND 3.8.4, with 0 newly-red tests,
  0 golden-byte movement, `TastyQueryReadBackTest` clean, both showcases clean on both consumer legs.
- **Per-leg answer:** inference-acceptance — on 3.3.8: yes, on 3.8.4: yes.
- **Generic data-class companion `apply`** already infers on the unmodified baseline (both legs) — the
  defect is `primaryConstructor`-specific; no companion-apply work needed in Phase 16.
- Phase 16 (GENINFER-02) can be scoped from the verdict's § "What Phase 16 must do" without re-measuring.
- 11-02 ticked NO requirement IDs and merged NO production code (spike branch `spike/row-27-shared-typeparam`
  deleted). GENINFER-01 is ticked only by 11-03.

### Phase 11 close (11-03, 2026-08-30)

- Full phase-close gate green on BOTH legs, run sequentially: `./gradlew build --continue -PscalaTestVersion=3.3.8`
  (6m28s, 693 tests) and `-PscalaTestVersion=3.8.4` (test tasks FROM-CACHE = green); 10 formalization acceptance
  tests + 2 ground-truth tests re-run with `--rerun` on each leg (38 + 5 green per leg); both showcases REBUILT
  (not typechecked) clean on both consumer legs (`run.sh` 3.3.8, `scala-cli --scala 3.8.4`).
- **11 requirement IDs Validated:** FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01 — checkbox list
  + traceability table; REQUIREMENTS.md diff reviewed line by line (exactly 11 + 11 flips, 24 total unchanged,
  no Phase 12–18 row touched, GENINFER-02 still `- [ ]`).
- FEATURE-PARITY.md: dated 2026-08-30 footer (v1.1 formalization + row 27 GO verdict); row 27 status cell updated
  to record GO + Phase 16 (GENINFER-02) scoping.
- `git stash@{0}` (the rogue 85-file 11-01 reformat) **dropped**; `git stash list` empty.
- **Zero production code changed across all three Phase 11 plans.**

### Phase 12 — 12-01 ground truth & delegation probe (2026-08-31)

- **`delegation zero-code: yes`** (`12-DELEGATION-PROBE.md`, `InterfaceDelegationProbeTest`). kotlinc's
  `DELEGATED_MEMBER` forwarders (`find` / `getCount` / `getCursor` / `setCursor` on `class Store : Repo by b`)
  are plain `public` methods carrying neither `ACC_SYNTHETIC` nor `ACC_BRIDGE`; they pass
  `IrModuleExtractor.isEligibleMember()` unchanged, `cursor` extracts mutable, the `$$delegate_0` `IrField`
  is dropped and never reaches TASTY, dual-channel clean. **12-02 is typealias-only**; 12-03 covers DELEG-01
  with acceptance tests only.
- **`generic-supertype delegation: resolved`** — `class GStore : GRepo<Int> by b`: forwarder
  `pick()Ljava/lang/Integer;` (+ erased `()Ljava/lang/Object;` bridge), extracted `GStore.pick` return type
  is `kotlin.Int`. The monomorphic generic-supertype case is free, not refused.
- **`typealias` shape frozen both legs** (`TypeAliasGroundTruthTest`, MEASUREMENT ONLY): a package-level
  `type Name = Box` pickles as `TYPEDEF [IDENTtpt, TYPEREF, SHAREDtype]` with NO `TEMPLATE`, sitting inside
  the `Alias$package$` module-class `TEMPLATE`. `PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true` — 12-02
  reuses `Scala3ObjectDef.typeAliases` / the `$package`-object route with no new pickler branch. Function-type
  alias `type F = Int => String` → `TYPEDEF [APPLIEDtpt, TYPEREF(Function1), ...]`; Kettle will write
  `kotlin.jvm.functions.Function1` (only the structure is reused).
- **Transparency proven by execution**: real scalac under `-Werror` compiled and ran
  `summon[Mirror.ProductOf[B]]` + `case Box(v)` through `type B = Box` to `"7|9"`, both legs.
- 12-01 ticked NO requirement IDs; ZERO production code changed; full fast-leg gate green (9m 22s).

### Open Items Carried Into v1.1

- ~~**Retroactive formalization**~~ — DONE (11-03): FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01
  are `[x]` Validated in `.planning/REQUIREMENTS.md`.
- **Non-blocking tech debt** (documented, not regressing): parameterized enum cases remain typecheck-only, not
  execution-proven (Phase 4); a pre-existing flaky multi-module parallel-test-execution race unrelated to
  Kettle's own code (Phase 3). See `.planning/milestones/v1.0-MILESTONE-AUDIT.md`.
- **FUTURE-02** (`Raise` DSL surface), **FUTURE-04** (Scala 2 → TASTY), FUTURE-07 DSL-ergonomics residual
  (row 24), FUTURE-10 reflective-handle residual (row 25), FIDELITY-13 Scala→Kotlin `Option.None` identity
  direction — all remain out of v1.1 scope, tracked in `FEATURE-PARITY.md`.

## Session Continuity

Last session: 2026-08-31T07:43:32.270Z
Resume file: None
Stopped at: Completed 12-01-PLAN.md
