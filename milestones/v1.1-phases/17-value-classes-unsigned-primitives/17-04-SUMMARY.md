---
phase: 17-value-classes-unsigned-primitives
plan: 04
subsystem: testing
tags: [value-class, jvm-inline, unsigned-primitives, erase-everywhere, requirements-bookkeeping, feature-parity, phase-close, fast-leg]

# Dependency graph
requires:
  - phase: 17-value-classes-unsigned-primitives (17-01)
    provides: "17-VALUE-CLASS-VERDICT.md — target shape: erase-everywhere / valclass-01 route: ship / valclass-02 route: rides-01 / valclass scope: functions / iface-impl guard: targeted"
  - phase: 17-value-classes-unsigned-primitives (17-02)
    provides: "VALCLASS-01 table-stakes SHIPS (fast leg): KTypeRef.valueClassUnderlying, Scala3TypeMapping.tableStakesValueClassUnderlying, ModuleFacadeRuntimeBacking .class-scan mangled-name forwarder; raw(stretch(3.0))==6.0, label(greet(\"bob\"))==\"hi bob\""
  - phase: 17-value-classes-unsigned-primitives (17-03)
    provides: "VALCLASS-02 SHIPS (fast leg): UInt/ULong/UByte/UShort ride the mechanism unchanged (SANCTIONED_UNSIGNED_PRIMITIVES carve-out); iface-impl guard + kotlin.Result explicit diagnostic; Arrow @JvmInline baseline confirmed at 106"
  - phase: 16-generic-constructor-type-inference-f-bounds (16-04)
    provides: "the post-Phase-16 Scala3TreePickler (primaryConstructor / GENINFER-02 change) this plan re-confirms byte-unmoved"
provides:
  - "VALCLASS-01 and VALCLASS-02 ticked [x] \"Validated (fast leg)\" in REQUIREMENTS.md (checkbox + traceability row) — FULL SHIP fork outcome"
  - "FEATURE-PARITY.md: Extended Fidelity FUTURE-05/06 rows + JVM-Interop-Pain-Points rows 3/4 moved 🔭 Deferred → ✅ Complete in place; roughly-N% recomputed 73% → 80% (24/30); dated 2026-09-04 footer"
  - "17-04-GATE-EVIDENCE.md — fast-leg full gate + --rerun regression guard + both showcases, verbatim"
  - "Phase 17 CLOSED on fast-leg evidence; both-legs (3.3.8) confirmation of VALCLASS-01/02 batched into Phase 18"
affects: [18-milestone-validation]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "\"Validated (fast leg)\" provisional traceability status (Phases-14-17 fast-leg-only policy) — 4th consecutive use (14-05, 16-04, now 17-04)"
    - "Closing-plan-only requirement tick: 17-01/02/03 all carried requirements: [] and left REQUIREMENTS.md/FEATURE-PARITY.md untouched; only 17-04 ticks VALCLASS-01/02 — the multi-plan-bookkeeping discipline, verified by git log"

key-files:
  created:
    - .planning/phases/17-value-classes-unsigned-primitives/17-04-SUMMARY.md
    - .planning/phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/FEATURE-PARITY.md

key-decisions:
  - "Ship-or-refuse fork outcome: FULL SHIP (both VALCLASS-01 and VALCLASS-02 round-trip rung-3 on the fast leg per 17-02/17-03). Decision was made in 17-01's verdict and 17-02/17-03's execution — 17-04 only gathered evidence and worded the tracking files, never re-derived it."
  - "Ticked both VALCLASS IDs [x] \"Validated (fast leg)\" (not bare \"Validated\") per the STATE.md Phases-14-17 fast-leg-only policy; 3.3.8 confirmation is a Phase-18 item."
  - "Arrow @JvmInline value class baseline is 106, not 111 — used 106 everywhere (baseline-unmoved assertion, FEATURE-PARITY footer). The plan/verdict's original 111 was pre-Phase-16 stale (16-03 re-categorized 5 NonEmptyList refusals)."
  - "MirrorAcceptanceTest re-run in kettle-compiler-plugin (dev.kettle.plugin.*), not kettle-tasty-emitter as the plan's Task-1 command text assumed — same correction 16-04's gate evidence made."
  - "Kept a separate 17-04-GATE-EVIDENCE.md file (user instruction + 16-04 precedent), even though the plan's naive acceptance grep expects only the 2 tracking files to change — documented as an intentional deviation."

patterns-established:
  - "A milestone feature phase can close FULL SHIP on fast-leg evidence with the tick explicitly marked provisional, the both-legs gate batched to the validation phase — established 14-05, now the norm for 14-17"

requirements-completed: [VALCLASS-01, VALCLASS-02]

# Metrics
duration: ~40min
completed: 2026-09-04
---

# Phase 17 Plan 04: Value Classes & Unsigned Primitives — Closing Summary

**Phase 17 closed FULL SHIP on fast-leg evidence: VALCLASS-01 (value classes over primitives/String) and VALCLASS-02 (`UInt`/`ULong`/`UByte`/`UShort`) ticked "Validated (fast leg)" in REQUIREMENTS.md, FEATURE-PARITY.md's value-class/unsigned rows moved Deferred → Complete in place (73% → 80% pain-points), the mandatory regression guard re-confirmed Phase 15's `ANDtype` and Phase 16's generic-constructor inference byte-unmoved, `Scala3TreePickler.kt` byte-identical across the whole phase, both showcases rebuilt clean on 3.8.4 — zero production code changed.**

## Performance

- **Duration:** ~40 min
- **Started:** 2026-09-04 (~22:24Z)
- **Completed:** 2026-09-04
- **Tasks:** 2
- **Files modified:** 2 tracking files (`.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`) + 2 planning docs created (SUMMARY, GATE-EVIDENCE)

## Ship-or-refuse fork outcome

**FULL SHIP.** Both VALCLASS-01 and VALCLASS-02 round-trip rung-3 on the fast leg (proven by 17-02 and 17-03). The `refuse` and `partial ship` branches did not fire. The decision was made in `17-VALUE-CLASS-VERDICT.md` (`valclass-01 route: ship`, `valclass-02 route: rides-01`) and executed by 17-02/17-03; this closing plan gathered the evidence and worded the tracking files, never re-litigated it.

One-line reason: value classes over a primitive or `String` (and the four stdlib unsigned primitives, which are themselves `@JvmInline value class`es) erase EVERYWHERE to their underlying type at the mapper's position-scoped `mapFunction` sites and forward to kotlinc's real `-<hash>` mangled method resolved by a compiled-`.class` scan — **zero `Scala3TreePickler` change**, the value-class name reaches emitted TASTY nowhere.

## Accomplishments

- **Task 1 — evidence (no files modified):**
  - Full fast-leg gate `./gradlew build --continue -PscalaTestVersion=3.8.4` → **BUILD SUCCESSFUL in 11s** (cache-served from 17-03's final gate; underlying on-disk JUnit XML = **1194 tests, 0 failures** across all 6 modules).
  - **Every Phase-17 test class + the complete mandatory regression guard re-run with `--rerun`** (real re-execution, no cache): 26 classes, 209 tests, 0 failures.
    - emitter (`BUILD SUCCESSFUL in 44s`, 18 classes / 153 tests): `Scala3TreePicklerTest` (65), every `dev.kettle.emitter.*GroundTruthTest` (15, incl. `ValueClassGroundTruthTest` 4, **Phase 15 `IntersectionBoundGroundTruthTest` 8**, **Phase 16 `Row27GroundTruthTest` 3 / `FBoundGroundTruthTest` 2**), `NestedClassShapeAcceptanceTest` (4).
    - testkit (`10s`): `TastyQueryReadBackTest` (6).
    - plugin (`1m 43s`, 7 classes / 50 tests): `ValueClassIrProbeTest` (10), `ValueClassAcceptanceTest` (10), `UnsignedPrimitiveAcceptanceTest` (4), `MirrorAcceptanceTest` (9), `ArrowEitherAcceptanceTest` (7), `ArrowIorAcceptanceTest` (6), **`GenericConstructorInferenceAcceptanceTest` (4)**.
  - **Regression guard byte-unmoved:** `Scala3TreePickler.kt` (main), `Scala3TreePicklerTest.kt`, every `*GroundTruthTest.kt`, and `ARROW-COVERAGE-BASELINE.md` — all `git diff --stat` empty. `Scala3TreePickler.kt` last touched by 16-02 (`bd67202`/`2ef0397`); **byte-identical across the entire phase 17-01 → 17-04**.
  - **Post-Phase-16 reconciliation:** Phase 16's `GenericConstructorInferenceAcceptanceTest` green on `--rerun` + `Row27GroundTruthTest` byte-unmoved; Phase 15's `IntersectionBoundGroundTruthTest` green + byte-unmoved. Neither guard test has a Phase-17 commit in its history.
  - **Arrow baseline confirmed unmoved at 106** (not 111) by a real `git diff --stat` (empty) + `grep` (`| @JvmInline value class | 106 |`). `ValueClassAcceptanceTest` pins `"106"`.
  - **ROADMAP criterion 4:** `out.attribution.runtimeBacking.skipped.isEmpty()` asserted for every shipped fixture (`ValueClassAcceptanceTest` METERS/NAME, `UnsignedPrimitiveAcceptanceTest` — verbatim assertion lines quoted in the gate-evidence file); a located `FUTURE-05` diagnostic asserted for every still-refused sub-case (generic / nullable / `Any` position, non-primitive underlying, nested, interface-impl, `kotlin.Result`) — each listed by test name.
  - **Both showcases REBUILT (not typechecked) on the 3.8.4 consumer leg** — `feature-showcase` (`backed=34 skipped=0`) and `arrow-showcase` (`backed=58 skipped=28`, the unchanged out-of-scope FUTURE-02 surface) — real verbatim output recorded, identical to 16-04's. Neither showcase source edited.
- **Task 2 — tracking files:**
  - **Discipline confirmed held:** `git log 8b9843c..HEAD -- .planning/REQUIREMENTS.md .planning/FEATURE-PARITY.md` shows only the phase-closing commits for Phases 11-16 + roadmap creation — NO v1.1 Phase-17 (value-classes) commit touched either file before this one. (A naive `grep '17-0'` matches `996449e docs(17-01): complete DurationSyntax` — a 2026-04-19 commit from an entirely separate milestone's "17-duration-scala-side-ux" phase that predates this REQUIREMENTS.md's creation; not a violation.)
  - **REQUIREMENTS.md** (6 changed lines, all within the acceptance-grep allowlist — `git diff | grep -Ev 'VALCLASS-0[12]|Coverage|tickable|Last updated' == 0`): VALCLASS-01 and VALCLASS-02 checkboxes `[ ]` → `[x]` (text unchanged); traceability rows `Pending` → `Validated (fast leg)`; Coverage "tickable" line annotated (21 Validated / only VALID-01 remains); footer `Last updated` → 2026-09-04.
  - **FEATURE-PARITY.md** (80 insertions, 8 deletions): the Extended Fidelity `@JvmInline value class` (FUTURE-05) and Unsigned primitives (FUTURE-06) rows, and JVM-Interop-Pain-Points rows 3 and 4, moved `🔭 Deferred (v2+)` → `✅ Complete` **in place** (not duplicated), each cell rewritten with the mechanism (erase-everywhere + mangled-name forwarder), the executed round-trip values, the scope (`valclass scope: functions`), and the v2-deferred deep-cut. "Reading this table" `roughly 73% (22/30)` → `roughly 80% (24/30 Complete rows)`, enumeration gains rows 3, 4, and the arithmetic disclosed. Dated `*Updated: 2026-09-04*` footer paragraph records the target-shape decision + zero-pickler-change rationale, the mangled-name mechanism, every guard, the 106 Arrow-baseline confirmation, the phase deviations, and the fast-leg-provisional / Phase-18 handoff.
  - Task-2 verify: `./gradlew build --continue -PscalaTestVersion=3.8.4` → BUILD SUCCESSFUL (doc-only edits broke nothing).

## Task Commits

This plan changes ZERO production/test code and creates no test file. There are no per-task feature commits — Task 1 modified no files, Task 2 modified only the two tracking files. Everything lands in a single closing docs commit:

1. **Task 1: regression guard + fast-leg gate + showcases** — no commit (evidence-gathering only; `17-04-GATE-EVIDENCE.md` folded into the closing commit)
2. **Task 2: tick VALCLASS-01/02 + update FEATURE-PARITY.md** — folded into the closing commit

**Plan metadata / close commit:** `docs(17-04): close Phase 17 — tick VALCLASS-01/02 (fast leg), update FEATURE-PARITY.md` (REQUIREMENTS.md, FEATURE-PARITY.md, 17-04-SUMMARY.md, 17-04-GATE-EVIDENCE.md, STATE.md, ROADMAP.md).

## Files Created/Modified

- `.planning/REQUIREMENTS.md` — VALCLASS-01/02 ticked `[x]` "Validated (fast leg)" (checkbox + traceability), Coverage + footer updated
- `.planning/FEATURE-PARITY.md` — value-class/unsigned rows Deferred → Complete in place, 73% → 80%, dated 2026-09-04 footer
- `.planning/phases/17-value-classes-unsigned-primitives/17-04-GATE-EVIDENCE.md` — created; fast-leg gate + `--rerun` guard + showcases, verbatim
- `.planning/phases/17-value-classes-unsigned-primitives/17-04-SUMMARY.md` — created (this file)
- `.planning/STATE.md`, `.planning/ROADMAP.md` — Phase 17 close bookkeeping

## Decisions Made

See frontmatter `key-decisions`. Headline: FULL SHIP per the verdict; VALCLASS-01/02 ticked "Validated (fast leg)" (provisional, Phase-18 3.3.8 confirmation); Arrow baseline is 106 not 111; `Scala3TreePickler.kt` byte-identical across the whole phase.

## Deviations from Plan

**No production/test code deviations** — this plan changed zero code, exactly as designed.

### Process / instruction deviations

**1. [Doc] Arrow `@JvmInline value class` count is 106, not 111**
- The plan's original `must_haves` / `key_links` and the verdict's "Consequences for 17-04" said 111. 17-03-SUMMARY established the real committed value is **106** — Phase 16 (16-03) re-categorized 5 `NonEmptyList` `compareTo`-shaped refusals from `@JvmInline value class` to `f-bounded method type parameter`. The user's launch prompt corrected this (plan commits `8ecd575` / `54de1e3`). Used 106 in the baseline-unmoved assertion check and the FEATURE-PARITY footer.

**2. [Instruction] Kept a separate `17-04-GATE-EVIDENCE.md`**
- The plan's Task-2 acceptance criterion `git status --porcelain | grep -vE 'REQUIREMENTS|FEATURE-PARITY' | wc -l == 0` implies only the two tracking files should change. The user explicitly asked for "evidence written to a gate-evidence file", and 16-04 set the precedent (`16-04-GATE-EVIDENCE.md`). Kept the separate file; it is committed in the closing docs commit alongside the SUMMARY, not left stray. The criterion's intent (no stray *source* files) holds: `git status --porcelain -- '*/src/*'` is empty.

**3. [Command] `MirrorAcceptanceTest` module**
- The plan's Task-1 step-3 command names `dev.kettle.emitter.MirrorAcceptanceTest`; the class lives in `kettle-compiler-plugin` (`dev.kettle.plugin.MirrorAcceptanceTest`) and was re-run there — the same correction 16-04's gate evidence recorded for the same class.

**4. [Bookkeeping guard false-positive]**
- `git log --oneline -- .planning/REQUIREMENTS.md | grep -c '17-0[123]'` prints `1`, not `0`, because of `996449e docs(17-01): complete DurationSyntax plan` — a 2026-04-19 commit from a different milestone iteration's Phase 17 ("17-duration-scala-side-ux"), predating the v1.1 REQUIREMENTS.md's creation (`8b9843c`). The real discipline check (`git log 8b9843c..HEAD -- ...`) confirms NO v1.1 Phase-17 plan touched the tracking files before this one.

---

**Total deviations:** 4 (all doc/instruction/process — 0 code). No scope creep. `Scala3TreePickler.kt` byte-identical throughout.
**Impact on plan:** none material — the fork outcome, evidence, and tracking-file wording are exactly as the plan's FULL SHIP branch specifies.

## Issues Encountered

None. The gate and every `--rerun` guard passed first time; no concurrent Gradle build (`./gradlew --status` IDLE, `ps aux` checked before every invocation; `kettle-lts` worktree idle; every Gradle / scala-cli invocation strictly sequential); `git stash list` empty throughout.

## Carried Forward Into Phase 18 (Milestone Validation)

- **VALCLASS-01 / VALCLASS-02 tick is FAST-LEG-PROVISIONAL** — the both-legs (3.3.8) confirmation (full `./gradlew build` gate + full regression guard + both showcases on 3.3.8) is batched into Phase 18 alongside DEFARG-01/02/03, BOUNDS-01/02, and GENINFER-02.
- **VALID-01** (Phase 18) must extend `examples/feature-showcase` with value-class + unsigned-primitive consumer code (top-level function taking/returning a value class over a primitive/String; a `UInt`/`ULong` function) — currently no showcase source exercises them.
- **Still deferred to v2** (the milestone's final accounting — every one carries a located `FUTURE-05` diagnostic today): value class at a generic / nullable / `Any` / type-parameter position; non-primitive underlying type (Arrow's `NonEmptyList` / `NonEmptySet` — the 106-strong `ARROW-COVERAGE-BASELINE.md` cohort); nested value class; interface-implementing value class (scope decision, even though a direct-position erase would functionally work); `kotlin.Result<T>`; a value-class-mangled fun with a Kotlin default parameter; class-member / property / constructor-param value-class positions (`valclass scope: functions`); **unsigned-correct arithmetic semantics** (permanently out of scope — a Scala consumer gets the raw round-trip value only).
- **Phase 17 is CLOSED.** Phase 18 (Milestone Validation) is next — not started here.

---
*Phase: 17-value-classes-unsigned-primitives*
*Completed: 2026-09-04*

## Self-Check: PASSED

- Created files on disk: `17-04-SUMMARY.md`, `17-04-GATE-EVIDENCE.md` — both FOUND.
- Full fast-leg gate `./gradlew build --continue -PscalaTestVersion=3.8.4` → BUILD SUCCESSFUL (twice — before and after the doc edits); 1194 tests on disk, 0 failures.
- `--rerun` regression guard: 26 classes / 209 tests / 0 failures across emitter + testkit + plugin (BUILD SUCCESSFUL 44s / 10s / 1m43s).
- `git diff --stat` empty for `Scala3TreePickler.kt`, `Scala3TreePicklerTest.kt`, `*GroundTruthTest.kt`, `ARROW-COVERAGE-BASELINE.md`.
- REQUIREMENTS.md: `git diff | grep -Ev 'VALCLASS-0[12]|Coverage|tickable|Last updated' == 0` (no unrelated line touched); both checkboxes `[x]`, both traceability rows "Validated (fast leg)".
- FEATURE-PARITY.md: `VALCLASS-01` present, `2026-09-04` footer present, rows 3/4 + FUTURE-05/06 rows `✅ Complete`.
- `git status --porcelain -- '*/src/*'` empty (zero production/test code changed); `git stash list` empty.
- Bookkeeping discipline: `git log 8b9843c..HEAD -- .planning/REQUIREMENTS.md .planning/FEATURE-PARITY.md` shows no v1.1 Phase-17 commit before this one.
