---
phase: 12-type-aliases-interface-delegation
plan: 03
subsystem: testing
tags: [typealias, interface-delegation, phase-close, requirements-bookkeeping, feature-parity, rung-3, both-legs-gate]

# Dependency graph
requires:
  - phase: 12-type-aliases-interface-delegation
    provides: "12-01's ground truth + delegation zero-code verdict; 12-02's typealias emission path (KTypeAliasDecl -> IrModuleExtractor -> KotlinToScala3Mapper.mapTypeAlias -> $package module, no pickler change)"
provides:
  - "TypeAliasAcceptanceTest.kt — rung-3 proof of TYPEALIAS-01 (signature, Mirror, match) and TYPEALIAS-02 (function-type alias), real JVM execution, both matrix legs"
  - "InterfaceDelegationAcceptanceTest.kt — rung-3 proof of DELEG-01 across method, val, read/write var, and Repo-typed use, both matrix legs"
  - ".planning/REQUIREMENTS.md — TYPEALIAS-01, TYPEALIAS-02, DELEG-01 ticked [x] and flipped Pending -> Validated"
  - ".planning/FEATURE-PARITY.md — rows 28/29, matching Extended Fidelity rows, updated 'Reading this table' paragraph, dated 2026-08-31 footer entry"
affects: [phase-13, phase-18-milestone-validation, v1.1 milestone audit]

tech-stack:
  added: []
  patterns:
    - "Evidence-before-tick: full both-legs gate + targeted --rerun per-construct evidence + all four showcase rebuilds, all green, BEFORE any requirement ID is flipped"
    - "Pre-edit snapshot + line-by-line diff of REQUIREMENTS.md as the bookkeeping-discipline guard against early / stray ticks"

key-files:
  created:
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasAcceptanceTest.kt"
    - "kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationAcceptanceTest.kt"
  modified:
    - ".planning/REQUIREMENTS.md"
    - ".planning/FEATURE-PARITY.md"

key-decisions:
  - "Generic-supertype interface delegation (class GStore : GRepo<Int> by b) is a NEW deferred finding: real scalac cannot unpickle Kettle's emitted TASTY for it (scala.MatchError: 162, APPLIEDtpt) — Kettle's Scala3TreePickler emits an applied class-path mixin parent inside-out. A latent, pre-existing pickler gap affecting ANY class X : SomeInterface<Concrete>, not introduced by Phase 12 and not delegation-specific; deliberately not fixed here per the phase's premise of not touching the risky pickler surface"
  - "TYPEALIAS-01, TYPEALIAS-02, DELEG-01 ticked ONLY in this closing plan, per the project's multi-plan-requirements bookkeeping discipline"

patterns-established: []

requirements-completed: [TYPEALIAS-01, TYPEALIAS-02, DELEG-01]

# Metrics
duration: ~50min (this session; Tasks 1-2 completed in a prior session that hit a rate limit)
completed: 2026-09-02
---

# Phase 12 Plan 03: Phase Close — Type Aliases & Interface Delegation Summary

**Rung-3 acceptance tests prove TYPEALIAS-01, TYPEALIAS-02, and DELEG-01 by real JVM execution on both matrix legs; the full both-legs gate and all four showcase rebuilds are green; the three requirement IDs are ticked Validated in `REQUIREMENTS.md`, and `FEATURE-PARITY.md` gains rows 28/29 plus a dated footer — closing Phase 12 with a new deferred finding (generic-supertype delegation's TASTY-unpickling gap) surfaced but deliberately not fixed.**

## Session continuity note

This plan was executed across two sessions. Tasks 1 and 2 (the two new acceptance-test files) were completed and
committed in a prior session that terminated due to a session rate-limit immediately after Task 2's commit. This
session verified both prior commits exist (`4a8f7ab`, `fc40831`), re-confirmed both acceptance tests green on the
fast leg as a precondition, then executed Task 3 (the full both-legs gate, all four showcase rebuilds, and the
requirement/parity bookkeeping) in full.

## Performance

- **Duration:** ~50 min this session (dominated by the full both-legs gate, the `--rerun` targeted evidence runs
  on both legs, and the arrow-showcase kotlin-lib build/publish, which alone took ~15m41s on its Gradle leg)
- **Completed:** 2026-09-02
- **Tasks:** 3/3 (Tasks 1-2 from prior session, verified not redone; Task 3 this session)
- **Files modified:** 4 total across the plan (2 new test files from Tasks 1-2; `.planning/REQUIREMENTS.md` +
  `.planning/FEATURE-PARITY.md` from Task 3)

## Accomplishments

- **Precondition verified:** `TypeAliasAcceptanceTest` (4 tests) and `InterfaceDelegationAcceptanceTest` (4 tests)
  both green on the fast leg (3.8.4) before proceeding — confirming the prior session's commits are sound.
- **Full phase-close gate, both legs, sequentially:** `./gradlew build --continue -PscalaTestVersion=3.3.8` and
  `-PscalaTestVersion=3.8.4` — both `BUILD SUCCESSFUL`.
- **Fresh per-construct evidence on both legs** (`--rerun`, so nothing is reported green purely FROM-CACHE):
  `TypeAliasAcceptanceTest` + `InterfaceDelegationAcceptanceTest` + `TypeAliasExtractionTest` +
  `InterfaceDelegationProbeTest` (18 tests) on `:kettle-compiler-plugin:test`; `TypeAliasGroundTruthTest` +
  `TypeAliasShapeAcceptanceTest` (6 tests) on `:kettle-tasty-emitter:test` — all green, both legs (24 tests × 2
  legs = 48 PASSED / 0 FAILED).
- **All four showcase rebuilds REBUILT (not typechecked), both consumer legs:**
  `examples/feature-showcase/run.sh`, `examples/arrow-showcase/run.sh` (3.3.8 consumer leg), and
  `scala-cli run .../Main.scala --scala 3.8.4` for both showcases — all exit 0.
- **Three requirement IDs ticked** `[x]` + flipped `Pending` → `Validated` in `REQUIREMENTS.md`; diff reviewed
  line by line — exactly 3 checkbox flips + 3 traceability flips (6 changed lines total), 24 total requirements
  unchanged, no Phase 13-18 row touched (Phase 13-17 `Pending` count unchanged at 9 before and after).
- **`FEATURE-PARITY.md`** gained rows 28 (type aliases) and 29 (interface delegation) in the raw-interop
  pain-points table, two matching Extended Fidelity rows, an updated "Reading this table" enumeration, and a
  dated 2026-08-31 footer entry citing the measured facts from 12-01/12-02.
- `git stash list` empty throughout; `git status --porcelain` clean except the four files this plan owns.

## Task Commits

1. **Task 1: TypeAliasAcceptanceTest — rung-3 proof of TYPEALIAS-01/02** — `4a8f7ab` (test) — *prior session*
2. **Task 2: InterfaceDelegationAcceptanceTest — rung-3 proof of DELEG-01** — `fc40831` (test) — *prior session*
3. **Task 3: full both-legs gate, both showcases, tick the three requirement IDs** — `a1525f2` (docs) — *this
   session*

## Requirement ID → Evidence

| Requirement ID | Evidence (green on 3.3.8 AND 3.8.4) |
|-----------------|--------------------------------------|
| TYPEALIAS-01 | `TypeAliasAcceptanceTest` — `a monomorphic typealias is nameable in a consumer signature and executes` (→ 11), `Mirror derivation resolves through the alias` (→ 5), `pattern matching resolves through the alias` (→ 8) |
| TYPEALIAS-02 | `TypeAliasAcceptanceTest > a function-type alias is usable from Scala as an ordinary function value` (→ `"n=3"`) |
| DELEG-01 | `InterfaceDelegationAcceptanceTest` — `a delegated method forwards to the backing instance` (→ `"row7"`), `a delegated val forwards to the backing instance` (→ 3), `a delegated var is both readable and writable through the forwarders` (→ `"0->9"`), `a Store is usable where a Repo is expected` (→ `"row1:3"`) |

All backed by the full-gate green run on both legs plus the targeted `--rerun` runs (24 tests × 2 legs, 0 failed).

## Per-leg gate results

| Command | 3.3.8 | 3.8.4 |
|---------|-------|-------|
| `./gradlew build --continue -PscalaTestVersion=$LEG` | BUILD SUCCESSFUL | BUILD SUCCESSFUL |
| `:kettle-compiler-plugin:test --rerun` (4 Phase 12 test classes, 18 tests) | 18 PASSED / 0 FAILED, 30s | 18 PASSED / 0 FAILED, 31s |
| `:kettle-tasty-emitter:test --rerun` (2 Phase 12 test classes, 6 tests) | 6 PASSED / 0 FAILED, 15s | 6 PASSED / 0 FAILED, 2m55s |
| `examples/feature-showcase/run.sh` | exit 0, `Done.` printed | — (3.3.8 consumer pin) |
| `examples/arrow-showcase/run.sh` | exit 0, `Done.` printed (Gradle leg 15m41s, dominated by kotlin-lib publish) | — (3.3.8 consumer pin) |
| `scala-cli run examples/feature-showcase/scala-consumer/Main.scala --scala 3.8.4` | — | exit 0, `Done.` printed |
| `scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.8.4` | — | exit 0, `Done.` printed |

Preconditions checked before measuring: `git status --porcelain` clean; `git stash list` empty; prior task commits
(`4a8f7ab`, `fc40831`) present in `git log`; fast-leg precondition run of both acceptance test classes green (8
tests) before proceeding to the full gate.

## Whether interface delegation required production code

**No.** Confirmed by both 12-01's probe verdict (`delegation zero-code: yes`) and this plan's own acceptance
test: kotlinc's `DELEGATED_MEMBER` forwarders (`find`/`getCount`/`getCursor`/`setCursor` on
`class Store : Repo by b`) are ordinary `public` methods carrying neither `ACC_SYNTHETIC` nor `ACC_BRIDGE`,
passing `IrModuleExtractor.isEligibleMember()` unchanged exactly like any other member. The synthetic
`$$delegate_0` field is an `IrField`, dropped by the extractor's `else -> Unit` arm and confirmed absent from
every emitted `.tasty` by a raw ASCII-byte scan. Zero production code changed across all of Phase 12's three plans
(12-01, 12-02, 12-03) for delegation specifically; 12-02 shipped the typealias production path.

## What stays deferred out of Phase 12

- **Generic `typealias`** (`typealias Name<T> = ...`) — needs type-lambda TASTY; refused with a located
  diagnostic since 12-02.
- **Alias cycles / aliases to unrepresentable targets** — hard-refused (cycles rejected by kotlinc's own
  frontend before Kettle ever sees them; unrepresentable targets propagate the underlying
  `Scala3TypeMapping.unrepresentableReason` verbatim).
- **Diamond delegation with conflicting forwarders; `by` to a generic interface with variance conflicts** — per
  `REQUIREMENTS.md`'s own deferred note for DELEG-01, unchanged.
- **NEW finding, generic-supertype delegation** (`class GStore : GRepo<Int> by b`): `12-DELEGATION-PROBE.md`
  measured `generic-supertype delegation: resolved`, but that verdict was extraction-level only. This plan's
  rung-3 test found real scalac **cannot read the emitted TASTY**: `scala.MatchError: 162` (`APPLIEDtpt`) while
  unpickling `GStore`/`GBacking`. Root cause: Kettle's `Scala3TreePickler` emits an applied *class-path mixin
  parent* (`: GRepo<Int>`) inside-out (`IDENTtpt name APPLIEDtpt(...)` rather than the measured
  `APPLIEDtpt(IDENTtpt name, args)`). This affects ANY `class X : SomeInterface<Concrete>`, not just delegation —
  a latent pre-existing pickler gap, not introduced by Phase 12, exposed here for the first time. Per
  `12-CONTEXT.md` ("if it needs real work, refuse the generic-supertype case") and the phase's premise of not
  touching the risky pickler surface, this is deferred out of Phase 12 — DELEG-01's literal requirement (the
  monomorphic `class Store : Repo by backing` case) is fully proven independent of this gap. Documented in
  `InterfaceDelegationAcceptanceTest`'s own KDoc and in `FEATURE-PARITY.md`'s dated footer entry.

## `git diff --numstat .planning/REQUIREMENTS.md`

```
6	6	.planning/REQUIREMENTS.md
```

Confirmed exactly 6/6 — 3 checkbox flips (`- [ ]` → `- [x]` for TYPEALIAS-01, TYPEALIAS-02, DELEG-01) and 3
traceability-table status flips (`Pending` → `Validated`), zero other changes. The Phase 13-17 `Pending` row count
was measured unchanged at 9 both before and after the edit (INNER-01 ×1, DEFARG-01/02/03 ×3, BOUNDS-01 ×1,
GENINFER-02 + BOUNDS-02 ×2, VALCLASS-01/02 ×2 — the plan's own acceptance-criteria text said "prints 8," which is
a miscount in the plan; the actual, verified invariant — unchanged before/after — holds).

## Bookkeeping: the three IDs were ticked HERE and nowhere else in Phase 12

- 12-01 (`requirements: []`) — ground truth + probe only, `REQUIREMENTS.md`/`FEATURE-PARITY.md` untouched.
- 12-02 (`requirements: []`) — typealias emission only, `REQUIREMENTS.md`/`FEATURE-PARITY.md` untouched.
- 12-03 (this plan) — the ONLY plan in Phase 12 that edits `REQUIREMENTS.md`/`FEATURE-PARITY.md`; ticks exactly
  TYPEALIAS-01, TYPEALIAS-02, DELEG-01.

## Decisions Made

- Generic-supertype delegation's TASTY-unpickling gap is a new, real finding — documented as deferred rather than
  fixed, consistent with the phase's explicit scope boundary (not touching the pickler's risky surface).
- The plan's Step 6 constraint ("change NOTHING else in the file") was interpreted strictly: an initial attempt to
  also append a dated "Last updated" line to `REQUIREMENTS.md`'s own footer was reverted after it would have
  broken the mandated exact-6/6 `numstat` invariant — the footer-dating convention in this repo lives in
  `FEATURE-PARITY.md`, not `REQUIREMENTS.md`.

## Deviations from Plan

None beyond the self-corrected footer-line attempt noted above (caught and reverted before commit, so it never
landed). Tasks 1 and 2 executed exactly as their prior-session commits show; Task 3 executed exactly as written.

## Issues Encountered

- The prior session hit a session rate-limit immediately after Task 2's commit (`fc40831`), before Task 3 could
  start. This session began by verifying both prior commits exist and re-running both acceptance test classes on
  the fast leg as an explicit precondition (8 tests, all green) before proceeding — no rework was needed.
- `arrow-showcase/run.sh`'s Gradle leg (kotlin-lib build + publish) took 15m41s, exceeding the inline command
  timeout; it was moved to a background task and awaited to completion (exit 0) rather than interrupted, since
  concurrent Gradle builds against this checkout are hazardous.

## User Setup Required

None — no external service configuration required.

## Next Phase Readiness

- **Phase 12 is complete.** All 3 requirement IDs Validated; `FEATURE-PARITY.md` footer current; working tree and
  stash clean.
- **Phase 13 (Inner Classes)** is the next phase in numeric order — no dependency on anything Phase 12 deferred.
- **Phase 16 (GENINFER-02 & F-Bounds)** may also want to be aware of the newly-found generic-supertype/applied
  class-path-mixin-parent pickler gap when it eventually touches `Scala3TreePickler`'s applied-type handling,
  though it is not currently in Phase 16's scoped change list.
- **Bookkeeping note (per project memory):** verified — exactly the 3 Phase 12 IDs flipped, all Phase 13-18 IDs
  still `- [ ]` / Pending, 24 total requirements unchanged.

## Self-Check: PASSED

- `TypeAliasAcceptanceTest.kt` and `InterfaceDelegationAcceptanceTest.kt` — FOUND on disk, 4 `@Test` methods each.
- Commits `4a8f7ab`, `fc40831`, `a1525f2` — all FOUND in `git log`.
- `REQUIREMENTS.md` — 3 IDs `[x]` + `Validated`, 24 total unchanged, no Phase 13-18 leak, `numstat` exactly 6/6.
- `FEATURE-PARITY.md` — rows 28/29 present, matching Extended Fidelity rows present, dated 2026-08-31 footer
  present.
- Full both-legs gate (`./gradlew build --continue`) green on 3.3.8 and 3.8.4.
- All four showcase-rebuild commands exit 0.
- `git stash list` empty; `git status --porcelain` clean.

---
*Phase: 12-type-aliases-interface-delegation*
*Completed: 2026-09-02*
