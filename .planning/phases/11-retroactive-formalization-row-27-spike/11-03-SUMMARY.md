---
phase: 11-retroactive-formalization-row-27-spike
plan: 03
subsystem: testing
tags: [phase-close, requirements-bookkeeping, feature-parity, rung-3, both-legs-gate, row-27, geninfer]

requires:
  - phase: 11
    provides: 11-01 test hardening (dual-channel assertions, broadened operators) + 11-02 row 27 GO verdict + Row27GroundTruthTest
  - phase: 10
    provides: the v1.0 pipeline the whole hardened suite runs against
provides:
  - .planning/REQUIREMENTS.md — FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01 ticked [x] and flipped Pending -> Validated
  - .planning/FEATURE-PARITY.md — dated 2026-08-30 footer covering the v1.1 formalization + the GENINFER-01 spike GO verdict; row 27 status cell updated
  - phase-close evidence: full both-legs gate green + both showcases rebuilt on both consumer legs, recorded per requirement ID
affects: [phase-12, phase-16-geninfer-02, phase-18-milestone-validation, v1.1 milestone audit]

tech-stack:
  added: []
  patterns:
    - "Evidence-before-tick: the designated closing plan runs the full both-legs gate + targeted per-construct reruns BEFORE any requirement ID is flipped"
    - "Pre-edit snapshot + line-by-line diff of REQUIREMENTS.md as the bookkeeping-discipline guard against early / stray ticks"

key-files:
  created:
    - .planning/phases/11-retroactive-formalization-row-27-spike/11-03-SUMMARY.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md

key-decisions:
  - "The 3.8.4 full-build test tasks resolved FROM-CACHE (Gradle never caches failing tasks); fresh per-construct evidence was produced by re-running the 10 formalization acceptance tests + 2 ground-truth tests with --rerun on BOTH legs (38 + 5 green per leg)"
  - "Row 27 stays Deferred (GO verdict), GENINFER-02 scoped for Phase 16 from the verdict; row 27 status cell rewritten to say so rather than left as 'root-caused not fixed'"
  - "git stash@{0} (the rogue 85-file project-wide reformat from the rate-limited 11-01 executor) dropped — not part of any plan; git stash list now empty"

patterns-established:
  - "A phase's requirement IDs are ticked in exactly one plan (the closing plan), gated on a green both-legs gate recorded in that plan's SUMMARY"

requirements-completed: [FIDELITY-01a, FIDELITY-02, FIDELITY-03, FIDELITY-04, FIDELITY-05, FIDELITY-06, FIDELITY-14, FUTURE-07, FUTURE-10, FUTURE-11, GENINFER-01]

duration: ~35min
completed: 2026-08-30
---

# Phase 11 Plan 03: Phase-Close & Requirement Formalization Summary

**The full hardened suite is green on both matrix legs with both showcases rebuilt on both consumer legs; on that evidence the eleven Phase 11 requirement IDs (FIDELITY-01a/02/03/04/05/06/14, FUTURE-07/10/11, GENINFER-01) are ticked Validated, FEATURE-PARITY.md carries a dated footer for the v1.1 formalization and the row 27 GO verdict, and the rogue 11-01 reformat stash is dropped — zero production code changed across all of Phase 11.**

## Performance

- **Duration:** ~35 min (dominated by two sequential ~6.5-min full-gate builds + showcase publish/resolve)
- **Completed:** 2026-08-30
- **Tasks:** 2/2 (Task 1 verification-only, no commit; Task 2 committed)
- **Files modified:** 2 (`.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`)

## Accomplishments

- **Full phase-close gate, both legs, sequentially:** `./gradlew build --continue -PscalaTestVersion=3.3.8` → BUILD SUCCESSFUL 6m28s, 693 tests PASSED / 0 FAILED; `./gradlew build --continue -PscalaTestVersion=3.8.4` → BUILD SUCCESSFUL (test tasks resolved FROM-CACHE — a passing outcome; Gradle never caches failures).
- **Fresh per-construct evidence on both legs:** re-ran the 10 formalization acceptance tests (`:kettle-compiler-plugin:test --rerun`) + the 2 ground-truth tests (`:kettle-tasty-emitter:test --rerun`) explicitly on each leg — 38 + 5 tests PASSED / 0 FAILED on 3.3.8, and 38 + 5 PASSED / 0 FAILED on 3.8.4.
- **Both showcases REBUILT (not typechecked) on both consumer legs:** `examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh` each exit 0 (3.3.8 consumer leg, real kotlinc → real Kettle plugin → real scalac → real JVM); `scala-cli run .../Main.scala --scala 3.8.4` for both showcases each exit 0.
- **Verdict-doc completeness confirmed:** `11-ROW-27-VERDICT.md` has all 6 mandated sections, a first-word `GO`, and a per-leg `SHAREDtype`/inference-acceptance answer (on 3.3.8: yes, on 3.8.4: yes).
- **11 requirement IDs ticked** `[x]` + flipped `Pending` → `Validated` in REQUIREMENTS.md; diff reviewed line by line — exactly 11 checkbox flips + 11 traceability flips, zero other changes, 24 total requirements unchanged, no Phase 12–18 row touched, GENINFER-02 still `- [ ]`.
- **FEATURE-PARITY.md** dated 2026-08-30 footer added covering both halves (v1.1 formalization + row 27 GO verdict); row 27 status cell rewritten to record the GO verdict and Phase 16 scoping.
- **`git stash@{0}` dropped** (confirmed first: 85 files, ~25 Arrow test resources, includes `pickle/Scala3TreePickler.kt` — the rogue project-wide reformat); `git stash list` now empty.

## Task Commits

1. **Task 1: Prove the phase gate (both legs, both showcases, per-construct evidence)** — verification only, no file modified, no commit
2. **Task 2: Tick the 11 requirement IDs + FEATURE-PARITY dated footer** — `64a10a0` (docs)

**Plan metadata:** (final docs commit — this SUMMARY + STATE + ROADMAP)

## Requirement ID → Evidence

| Requirement ID | Evidence (green on 3.3.8 AND 3.8.4) |
|----------------|------------------------------------|
| FIDELITY-01a | `dev.kettle.plugin.NamedArgumentAcceptanceTest` |
| FIDELITY-02  | `dev.kettle.plugin.OperatorOverloadAcceptanceTest` (9 operators incl. `minus`/`times`/`unaryPlus`/`not` + `set`→`update`) |
| FIDELITY-03  | `dev.kettle.plugin.NullableTypeAcceptanceTest` (`Int?` → `java.lang.Integer` runtime-class assertion) |
| FIDELITY-04  | `dev.kettle.plugin.DelegatedPropertyAcceptanceTest` (self-contained `var`-delegated `setValue`/`getValue` case — confirmed self-contained per 11-01-SUMMARY) |
| FIDELITY-05  | `dev.kettle.plugin.CompanionFactoryAcceptanceTest` |
| FIDELITY-06  | `dev.kettle.plugin.InternalVisibilityAcceptanceTest` (`internal` member genuinely absent from emitted TASTY) |
| FIDELITY-14  | `dev.kettle.plugin.MutablePropertyAcceptanceTest` + `dev.kettle.emitter.MutablePropertyGroundTruthTest` |
| FUTURE-07    | `dev.kettle.plugin.FunctionLiteralWithReceiverAcceptanceTest` |
| FUTURE-10    | `dev.kettle.plugin.CallableReferenceAcceptanceTest` |
| FUTURE-11    | `dev.kettle.plugin.FunInterfaceAcceptanceTest` |
| GENINFER-01  | `.planning/phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md` (6 sections, GO, per-leg answer) + `dev.kettle.emitter.Row27GroundTruthTest` |

All 11 backed by a full-gate green run on both legs plus the targeted `--rerun` runs (38 plugin tests + 5 emitter tests green per leg).

## Per-leg gate results

| Command | 3.3.8 | 3.8.4 |
|---------|-------|-------|
| `./gradlew build --continue -PscalaTestVersion=$LEG` | BUILD SUCCESSFUL, 6m28s, 693 PASSED / 0 FAILED | BUILD SUCCESSFUL (test tasks FROM-CACHE = green) |
| `:kettle-compiler-plugin:test --rerun` (10 formalization tests) | 38 PASSED / 0 FAILED, 1m | 38 PASSED / 0 FAILED, 1m1s |
| `:kettle-tasty-emitter:test --rerun` (MutablePropertyGroundTruthTest, Row27GroundTruthTest) | 5 PASSED / 0 FAILED, 7s | 5 PASSED / 0 FAILED, 9s |
| `examples/feature-showcase/run.sh` | exit 0 | — (3.3.8 consumer pin) |
| `examples/arrow-showcase/run.sh` | exit 0 | — (3.3.8 consumer pin) |
| `scala-cli run examples/feature-showcase/scala-consumer/Main.scala --scala 3.8.4` | — | exit 0 |
| `scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.8.4` | — | exit 0 |

Preconditions checked before measuring: `git status --porcelain kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/` empty; `git branch --list 'spike/*'` empty; `git status --porcelain .planning/` empty; 11-01-PLAN.md and 11-02-PLAN.md both `requirements: []`.

## `diff /tmp/REQUIREMENTS.before.md .planning/REQUIREMENTS.md`

```
25c25
< - [ ] **FIDELITY-01a**: Scala 3 named-argument syntax (`f(y = 2, x = 1)`) resolves against Kettle-emitted
---
> - [x] **FIDELITY-01a**: Scala 3 named-argument syntax (`f(y = 2, x = 1)`) resolves against Kettle-emitted
27c27
< - [ ] **FIDELITY-02**: A Kotlin `operator fun` matching a recognized Scala convention
---
> - [x] **FIDELITY-02**: A Kotlin `operator fun` matching a recognized Scala convention
30c30
< - [ ] **FIDELITY-03**: Kotlin nullable types — reference types map to plain `T`; a nullable primitive (`Int?`)
---
> - [x] **FIDELITY-03**: Kotlin nullable types — reference types map to plain `T`; a nullable primitive (`Int?`)
32c32
< - [ ] **FIDELITY-04**: Kotlin delegated properties (`by lazy`, custom delegate class), both `val` and `var`,
---
> - [x] **FIDELITY-04**: Kotlin delegated properties (`by lazy`, custom delegate class), both `val` and `var`,
34c34
< - [ ] **FIDELITY-05**: Kotlin companion factory patterns (`companion object { operator fun invoke(...) }`)
---
> - [x] **FIDELITY-05**: Kotlin companion factory patterns (`companion object { operator fun invoke(...) }`)
36,37c36,37
< - [ ] **FIDELITY-06**: Kotlin `internal` members are absent from the Kettle-emitted TASTY surface entirely
< - [ ] **FIDELITY-14**: Mutable class-body `var` properties (outside the primary constructor), delegated or
---
> - [x] **FIDELITY-06**: Kotlin `internal` members are absent from the Kettle-emitted TASTY surface entirely
> - [x] **FIDELITY-14**: Mutable class-body `var` properties (outside the primary constructor), delegated or
39c39
< - [ ] **FUTURE-07**: Kotlin function literals with receiver (`T.() -> R`) — functional half: the receiver is a
---
> - [x] **FUTURE-07**: Kotlin function literals with receiver (`T.() -> R`) — functional half: the receiver is a
41c41
< - [ ] **FUTURE-10**: A Kotlin callable/property reference used where a function type is expected
---
> - [x] **FUTURE-10**: A Kotlin callable/property reference used where a function type is expected
43c43
< - [ ] **FUTURE-11**: A Kotlin `fun interface` (SAM) triggers automatic Scala 3 lambda conversion
---
> - [x] **FUTURE-11**: A Kotlin `fun interface` (SAM) triggers automatic Scala 3 lambda conversion
78c78
< - [ ] **GENINFER-01**: A written go/no-go decision exists, backed by ground-truth `SHAREDtype` cross-scope
---
> - [x] **GENINFER-01**: A written go/no-go decision exists, backed by ground-truth `SHAREDtype` cross-scope
167,177c167,177
< | FIDELITY-01a | Phase 11 | Pending |
< | FIDELITY-02  | Phase 11 | Pending |
< | FIDELITY-03  | Phase 11 | Pending |
< | FIDELITY-04  | Phase 11 | Pending |
< | FIDELITY-05  | Phase 11 | Pending |
< | FIDELITY-06  | Phase 11 | Pending |
< | FIDELITY-14  | Phase 11 | Pending |
< | FUTURE-07    | Phase 11 | Pending |
< | FUTURE-10    | Phase 11 | Pending |
< | FUTURE-11    | Phase 11 | Pending |
< | GENINFER-01  | Phase 11 | Pending |
---
> | FIDELITY-01a | Phase 11 | Validated |
> | FIDELITY-02  | Phase 11 | Validated |
> | FIDELITY-03  | Phase 11 | Validated |
> | FIDELITY-04  | Phase 11 | Validated |
> | FIDELITY-05  | Phase 11 | Validated |
> | FIDELITY-06  | Phase 11 | Validated |
> | FIDELITY-14  | Phase 11 | Validated |
> | FUTURE-07    | Phase 11 | Validated |
> | FUTURE-10    | Phase 11 | Validated |
> | FUTURE-11    | Phase 11 | Validated |
> | GENINFER-01  | Phase 11 | Validated |
```

Exactly 11 checkbox flips + 11 `Pending`→`Validated` flips, zero other changes. (The `GENINFER-01` diff line shows the literal requirement text — which itself contains the words "ground-truth `SHAREDtype` cross-scope" — is byte-identical; only the `[ ]`→`[x]` changed.)

## GO/NO-GO verdict and what it means for Phase 16

**GENINFER-01 = GO.** Phase 16 (GENINFER-02) is a ~53-line DEFDEF-local `Scala3TreePickler` change: pickle a generic class's primary constructor exactly like a generic method (own `patchScopeCounter` scope, fresh labelled `TYPEPARAM` nodes, `selfAwareTpt` value-parameter types referencing them via `TYPEREFdirect`). The pre-spike hypothesis of a cross-scope `SHAREDtype` back-reference was measured false — real scalac uses the existing 08-06 DEFDEF-local `Picked`/`Patch`/`resolvePatches` mechanism. `Row27GroundTruthTest` (permanent, MEASUREMENT ONLY) pins the shape on both legs. The throwaway prototype turned all three PINNED `GenericConstructorInferenceAcceptanceTest` cases green on both legs with 0 newly-red tests and 0 golden-byte movement. The generic data-class companion `apply` already infers on the unmodified baseline — the defect is `primaryConstructor`-specific, no companion-apply work needed in Phase 16. Full change list, drafted KDoc, and test-update estimate are in `11-ROW-27-VERDICT.md` § "What Phase 16 must do".

## Zero production code changed in Phase 11

Across all three plans (11-01 test hardening, 11-02 row 27 spike, 11-03 phase close): **no file under `src/main/` in any module was modified.** 11-01 touched 8 test files only; 11-02 added 1 permanent test + 1 verdict doc (its prototype lived on a deleted branch); 11-03 touched 2 `.planning/` docs only. Confirmed at close: `git status --porcelain kettle-tasty-emitter/src/main/kotlin/ kettle-compiler-plugin/src/main/kotlin/` empty.

## Decisions Made

- **3.8.4 full-build test tasks came FROM-CACHE.** Gradle's build cache had matching entries from the 11-01/11-02 3.8.4 runs. A FROM-CACHE result is a passing result (Gradle never caches a failed task). To produce genuine fresh per-construct evidence for the tick, the 10 formalization tests + 2 ground-truth tests were re-run with `--rerun` on both legs — all green (38 + 5 per leg).
- **Row 27 status cell rewritten, not just footnoted.** On a GO verdict the plan says leave row 27 Deferred and note Phase 16 scoping; the cell's opening "(v2+, root-caused not fixed)" framing was stale, so it now reads "spike-proven GO … fix scoped for Phase 16 (GENINFER-02)" with the corrected root cause and the `Row27GroundTruthTest` reference.
- **Dropped `git stash@{0}`** after confirming it is the rogue 85-file reformat (verified via `git stash show --stat`: 85 files, ~25 Arrow test resources, includes `pickle/Scala3TreePickler.kt` and production `classfile/*` files). Not part of any plan — per 11-01-SUMMARY it was the rate-limited executor's unrelated IDE-style reformat, never committed. `git stash list` now empty.

## Deviations from Plan

None - plan executed exactly as written. (Task 1 verification-only, no commit; Task 2 committed as `64a10a0`. The `--rerun` on the targeted tests and the stash drop are both explicitly called for by the plan / its constraints.)

## Issues Encountered

- The 3.8.4 full gate reported "BUILD SUCCESSFUL in 3s" because every test task was cache-served. Resolved by the explicit `--rerun` targeted runs on both legs (see Decisions). No actual failure at any point.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- **Phase 11 is complete.** All 11 requirement IDs Validated; FEATURE-PARITY.md footer current; working tree and stash clean; zero production-code risk carried forward.
- **Phase 12 (Type Aliases & Interface Delegation)** is the next phase in numeric order — no dependency on anything Phase 11 deferred.
- **Phase 16 (GENINFER-02 & F-Bounds)** can be scoped directly from `11-ROW-27-VERDICT.md` § "What Phase 16 must do" without re-measuring; BOUNDS-02's method-level f-bounded self-reference is unblocked by the same settled symbol-identity model.
- **Bookkeeping note (per project memory):** verify REQUIREMENTS.md after this plan — done here: exactly the 11 Phase 11 IDs flipped, GENINFER-02 and all Phase 12–18 IDs still `- [ ]` / Pending, 24 total unchanged.

## Self-Check: PASSED

- `.planning/phases/11-retroactive-formalization-row-27-spike/11-03-SUMMARY.md` — FOUND
- `.planning/REQUIREMENTS.md` — 11 IDs `[x]` + Validated, 24 total unchanged, no Phase 12–18 leak, GENINFER-02 still `- [ ]`
- `.planning/FEATURE-PARITY.md` — dated 2026-08-30 footer present in tail; row 27 cell updated
- Commit `64a10a0` (Task 2) — FOUND
- `git stash list` — empty
- `git status --porcelain kettle-*/src/main/` — empty (zero production code changed)

---
*Phase: 11-retroactive-formalization-row-27-spike*
*Completed: 2026-08-30*
