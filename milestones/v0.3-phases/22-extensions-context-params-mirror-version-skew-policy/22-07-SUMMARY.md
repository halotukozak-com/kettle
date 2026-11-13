---
phase: 22-extensions-context-params-mirror-version-skew-policy
plan: 07
subsystem: bookkeeping
tags: [phase-gate, both-legs, requirement-tick, gate-evidence, EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05]

# Dependency graph
requires:
  - phase: 22-extensions-context-params-mirror-version-skew-policy
    provides: "22-01 through 22-06 -- the extension/context-parameter/operator-alias fixtures + proofs,
      the CPARITY-05 Mirror formal validation, the EXTRACT-04 too-new-mv diagnostic, and the signed/MRJAR
      jar hygiene, each proven on both Scala 3 matrix legs"
provides:
  - "22-GATE-EVIDENCE.md -- one section per ROADMAP Phase-22 success criterion (1-4) plus a
    boundary/carried-forward section, with quoted per-leg measured evidence"
  - "EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05 flipped to Validated in REQUIREMENTS.md (the ONLY
    requirement tick of this phase) + traceability rows + recomputed Coverage (16 Validated / 6 Pending)"
  - "Phase 22 marked Complete 7/7 in ROADMAP.md + STATE.md; the SECOND pre-blessed pickler-boundary
    exception (22-02 operator-alias routing) named in the v0.3 cross-cutting rules"
affects: ["phase-23", "phase-24"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A phase's designated closing plan runs the full both-legs gate, writes a per-criterion evidence
      document, and ticks its requirement IDs exactly once -- with a --rerun regression guard forcing
      genuine re-execution of the per-leg-varying evidence regardless of Gradle up-to-date / FROM-CACHE
      status"
    - "gsd-tools `phase complete` corrupts REQUIREMENTS.md / ROADMAP.md / STATE.md on every v0.3 phase --
      run it AFTER the hand-made tick commit, then git diff and hand-revert the corruption before the
      final commit"

key-files:
  created:
    - .planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-GATE-EVIDENCE.md
  modified:
    - .planning/REQUIREMENTS.md
    - .planning/ROADMAP.md
    - .planning/STATE.md

key-decisions:
  - "The 3.8.4 full-build leg served kettle-testkit:test FROM-CACHE (a genuine prior 3.8.4 result,
    cache-keyed on scalaTestVersion, from the 22-06 session) and left kettle-consumer/-metadata-frontend/
    -mapper/-model test tasks UP-TO-DATE -- correct Gradle incrementality, not a false pass. The --rerun
    regression guard (24 classes, both legs, 118 tests each) forces genuine re-execution and is the real
    per-leg proof, per the 21-06 precedent."
  - "DJAR-04 closed via FULL SUPPORT on both jar shapes (signed + MRJAR), not the permitted
    refuse-with-diagnostic fallback -- recorded explicitly in the evidence and the REQUIREMENTS prose."
  - "EXTRACT-04's scope bound named explicitly: no genuinely newer Kotlin metadata format exists to test a
    real unrecognized-construct against; the version-ceiling comparison + module-level emission are what is
    proven (BOUNDS-01 / EXTRACT-02 partial-close precedent)."
  - "contextReceiverTypes 'reads both' is VACUOUSLY satisfied -- pinned kotlinc 2.4.0 hard-rejects
    -Xcontext-receivers and never populates the legacy field; pinned by ContextReceiverTypesMeasurementTest."

patterns-established: []

requirements-completed: [EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05]

# Metrics
duration: ~55min
completed: 2026-09-05
---

# Phase 22 Plan 07: Both-Legs Phase Gate + Requirement Ticks Summary

**The full downstream gate is green on Scala 3.3.8 (`BUILD SUCCESSFUL in 7m 59s`) then 3.8.4
(`BUILD SUCCESSFUL in 8m 29s`), strictly sequential, 1407 tests / 0 failures / 0 errors / 8 modules both
legs; purity guards green; a 24-class `--rerun` regression guard green on both legs with non-overlapping
XML; both showcases rebuilt and executed on both legs. `kettle-model/src/main` is byte-unchanged the whole
phase; `kettle-mapper`/`kettle-tasty-emitter` `src/main` carry ONLY 22-02's operator-alias change, traced
file-by-file. EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05 are Validated -- the ONLY requirement tick of
Phase 22.**

## Performance

- **Duration:** ~55 min
- **Tasks:** 3/3 complete
- **Files modified:** 4 (1 created: `22-GATE-EVIDENCE.md`; 3 bookkeeping: REQUIREMENTS/ROADMAP/STATE)

## Boundary-check result

`f2b477e` (`docs(22): capture phase context`) is the commit immediately preceding the first Phase-22 plan
commit (`20729c4`); `git diff --stat f2b477e..2d014b1` confirms everything between them is planning-only.

| Tree | `git diff --stat f2b477e..HEAD` | Verdict |
|---|---|---|
| `kettle-model/src/main` | empty | byte-unchanged the whole phase (no exception exists) |
| `kettle-mapper/src/main` + `kettle-tasty-emitter/src/main` | `KotlinToScala3Mapper.kt` (+88/-45), `RuntimeBackingSpec.kt` (+58/-13) | the two files, traced entirely to **22-02** — `git log f2b477e..HEAD` on those two trees shows commits `4cf9ed4` / `37e3c3c` and nothing else. The phase's one pre-blessed pickler-boundary exception (extension-operator-alias routing). |
| `kettle-metadata-frontend/src/main` | `MetadataModuleExtractor.kt` (+23) | 22-04's too-new-`mv` diagnostic, in this phase's OWN front-end module — in-scope |
| `kettle-consumer/src/main` | `SignedJarHygiene.kt` (new), `MultiReleaseJarSupport.kt` (new), `DerivedJarAssembler.kt` (+35) | 22-05 / 22-06, in this phase's OWN assembler module — in-scope |

`OperatorAliasRuntimeBacking.kt` / `ModuleFacadeRuntimeBacking.kt` (also inside the blessed emitter module)
ended up byte-unchanged. `git status --porcelain` empty before the gate started.

## Full-gate test counts, BOTH legs

Both run strictly sequentially (single Bash invocation each; `./gradlew --status` showed one IDLE, no
`BUSY`, before starting):

| Leg | Result | Actionable tasks |
|---|---|---|
| `-PscalaTestVersion=3.3.8` | `BUILD SUCCESSFUL in 7m 59s` | 75: 22 executed, 1 from cache, 52 up-to-date |
| `-PscalaTestVersion=3.8.4` | `BUILD SUCCESSFUL in 8m 29s` | 75: 21 executed, 2 from cache, 52 up-to-date |

**Per-module test counts (`build/test-results/test/*.xml`), byte-identical between legs, 0 failures /
0 errors across all 8 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 181 | 0 | 0 |
| kettle-tasty-emitter | 421 | 0 | 0 |
| kettle-testkit | 121 | 0 | 0 |
| kettle-metadata-frontend | 74 | 0 | 0 |
| kettle-compiler-plugin | 440 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| kettle-consumer | 33 | 0 | 0 |
| **Total** | **1407** | **0** | **0** |

Recorded transparently: on the 3.8.4 leg `kettle-testkit:test` was `FROM-CACHE` (a genuine prior 3.8.4
result, cache-keyed on `scalaTestVersion`, from the 22-06 session) and the other
non-Scala-version-dependent test tasks were `UP-TO-DATE` — correct Gradle incrementality. The
actually-per-leg-varying evidence was forced to re-execute by the `--rerun` guard below.

### `checkFrontendPurity` + `checkModelPurity`

`BUILD SUCCESSFUL in 3s` — both executed (not up-to-date) and green.

### `--rerun` regression guard — 24 named classes, both legs, non-overlapping XML

15 Phase-22 classes (`ExtContextFixtureHygieneTest`, `ExtensionContextParamProofTest`,
`ContextReceiverTypesMeasurementTest`, `ExtensionOperatorAliasMapperTest`,
`OperatorAliasRuntimeBackingSpecTest`, `ExtensionOperatorAliasProofTest`, `MirrorFormalValidationTest`,
`TooNewMetadataVersionDiagnosticTest`, `TooNewMetadataVersionAssemblyTest`, `SignedFixtureHygieneTest`,
`SignedJarHygieneTest`, `SignedJarAssemblerProofTest`, `MrjarFixtureHygieneTest`,
`MultiReleaseJarSupportTest`, `MultiReleaseJarAssemblerProofTest`) plus 9 Phase-19/20/21 permanent
ground-truth classes (`MetadataVersionGroundTruthTest`, `DataEnumSealedProofTest`, `SealedRefusalTest`,
`DerivedJarSubstitutionTest`, `DerivedJarAssemblerTest`, `DeterministicAssemblyTest`, `ConsumerMainTest`,
`CoreSurfaceProofTest`, `ConsumerJarProofTest`).

| Leg | Result | XML window | Tests | Failures | Errors |
|---|---|---|---|---|---|
| 3.3.8 | `BUILD SUCCESSFUL in 38s` | `17:55:47Z`–`17:56:21Z` | 118 | 0 | 0 |
| 3.8.4 | `BUILD SUCCESSFUL in 37s` | `17:56:48Z`–`17:57:21Z` (strictly and entirely after the 3.3.8 window) | 118 | 0 | 0 |

All 24 classes green, same per-class counts, both legs. Full per-class table in `22-GATE-EVIDENCE.md`.

### Both showcases — REBUILT and executed, both legs

3.3.8 via the unmodified `run.sh` scripts; 3.8.4 via republish + `scala-cli run … --scala 3.8.4`. Both exit
`0`, zero `AssertionError`. Program output: `arrow-showcase` BYTE-IDENTICAL between legs (50 lines);
`feature-showcase` identical (72 lines) except ONE
`new Box(Circle(1.0)) [inferred] = com.example.features.Box@<hash>` line — a raw JVM `Object.toString()`
identity hash code, non-deterministic across any two JVM process runs, not a per-leg logic divergence
(identical to the 21-06 precedent).

## Requirement IDs ticked — the pre-tick proof

- `git log --oneline f2b477e..HEAD -- .planning/REQUIREMENTS.md` — **empty** before this plan's own
  bookkeeping commit (`77ef3a1`).
- `grep -c 'requirements: \[\]'` across `22-0{1,2,3,4,5,6}-PLAN.md` — **2 each** (frontmatter + body), all
  six matched. No earlier Phase-22 plan ticked anything.

| ID | Now | Evidence (see `22-GATE-EVIDENCE.md`) |
|---|---|---|
| **EXTRACT-04** | Validated | criterion 3 — exactly one `<module>` diagnostic for a too-new `mv`, module still fully extracts, derived jar still executes `Money.copy(amount=5)` → `8` both legs; `@Metadata`-less refusal separate. Scope bound (no real newer format) named. |
| **DJAR-04** | Validated | criterion 4 — signed jar (`jarsigner` fixture, `*.SF`/`*.RSA` stripped, manifest regenerated) executes `Ticket(1,"gold").label.length` → `4`; MRJAR every `META-INF/versions/9/` copy TASTY-patched with the base UUID, executes `Coupon("SAVE10").codeLength()` → `6` against the JDK-21-resolved copy. **Full support on both shapes, no refusal invoked.** Unsigned/no-versions inputs byte-for-byte inert. |
| **CPARITY-04** | Validated | criterion 1 — `Point(3,4).doubled().x` → `6`, `weight(5)`/`weight(using x)(5)` → `15`, `(Point(1,1)+Point(2,2)).x` → `3`, both legs; operator alias via a Kettle-authored `Point$package$` facade `Forwarder`, dependency jar SHA-256-unchanged. |
| **CPARITY-05** | Validated | criterion 2 — `MirrorFormalValidationTest` (its own dedicated evidence): `Mirror.ProductOf[Money]` both fields (`11`/`"USD"`), discriminating `Mirror.SumOf[Shape].ordinal` (`Circle(1)=1`, `Square(2)=0`), both legs; zero hand-rolled Mirror instance, measured 10-file surface baseline. |

**Deliberately NOT ticked** (per the plan-checker and 22-CONTEXT.md):
- **EXTRACT-02's `PermittedSubclasses` partial** — still captured-but-unconsumed; Phase 22 built no
  sealed-hierarchy fixture of its own. Already Validated in Phase 20; NOT re-ticked. Carried to Phase 23/24.
- **`MetadataTypeMapper.classifierRef` nested-class-name gap** — still unexercised (`git log f2b477e..HEAD`
  on the file empty; 22-01's `extContextFixture` used top-level types). Carried to Phase 23/24.
- **DELIVER-01/02/03, CPARITY-06, CVALID-01/02** — untouched, still `Pending` (Phases 23/24).

Coverage recomputed by counting: **Validated 16** (CSPIKE-01 · EXTRACT-01/02/03/04/05/06 ·
CPARITY-01/02/03/04/05 · DJAR-01/02/03/04) / **Pending 6** — sums to 22.

## Bookkeeping — tooling used and repair needed

- **Tasks 1–3 (the tick itself): hand edits only, no `gsd-tools`.** `REQUIREMENTS.md` / `ROADMAP.md` /
  `STATE.md` were edited directly and `git diff -U0` / `git diff --numstat` reviewed line by line before
  committing (`77ef3a1`). `git diff -U0 -- .planning/REQUIREMENTS.md` touched only the four Phase-22 IDs'
  checkboxes, four traceability rows, four prose blocks, and the Coverage line; no other requirement row.
- **`node gsd-tools.cjs phase complete "22"` was run afterward** per the orchestrator's instruction. It
  reported `plans_executed: "6/7"` (miscount) and CORRUPTED both files, exactly as every prior v0.3 phase:
  - `ROADMAP.md`: the Phase 22 Progress-table row lost its `7/7` cell →
    `| v0.3 | Complete | 2026-09-05 | 2026-09-05 |`. **Hand-reverted** to
    `| v0.3 | 7/7 | Complete | 2026-09-05 |` (column-count-matched to the Phase 21 row).
  - `STATE.md` frontmatter: `status` overwritten with a stale Phase-20 fragment; `stopped_at` → "Phase 22
    context gathered"; `last_activity` → a stale "2026-09-03 — 16-04 committed" line;
    `completed_phases` → 3; `completed_plans` → 23. **All hand-reverted** to the correct Phase-22-close
    values (`completed_phases: 4`, `completed_plans: 24`, `stopped_at: Completed 22-07-PLAN.md`). The only
    surviving change from the tool is the `last_updated` timestamp bump (`18:07:21Z`, accurate — kept).
  - No other `.planning/` file was created or modified by the tool (`git status --porcelain` = only
    `STATE.md`).
- Post-repair: STATE.md frontmatter re-validated as YAML (`progress` = `{total_phases: 6,
  completed_phases: 4, total_plans: 24, completed_plans: 24}`); ROADMAP Progress row matches; the three
  files are mutually consistent.

## Task Commits

1. **Task 1 + 2: the both-legs phase gate + `22-GATE-EVIDENCE.md`** — `3fe3a73` (docs)
2. **Task 3: tick EXTRACT-04/DJAR-04/CPARITY-04/CPARITY-05; close Phase 22** — `77ef3a1` (docs)

**Plan metadata / phase-close repair:** _this commit_ (docs: complete plan — SUMMARY + STATE.md
timestamp + the `gsd-tools phase complete` corruption revert).

## Deviations from Plan

**None in execution.** The gate ran exactly as specified; every criterion is evidenced cleanly on both
legs. The one non-plan action is the mandated post-hoc `gsd-tools phase complete "22"` and its immediate
hand-revert (documented above) — a known, tracked tool bug, not a deviation in this plan's own work.

## Carried-forward hazards for Phase 23/24

1. **EXTRACT-02's `PermittedSubclasses` partial** — still captured, still unconsumed. No Phase-22 fixture
   exercised it. Will need addressing whenever a sealed hierarchy from a plain jar must cross-check the JVM
   `PermittedSubclasses` attribute.
2. **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap** — still unexercised. 22-01's
   fixture used top-level types to sidestep it. A nested classifier in a context-parameter / extension-
   receiver / supertype position from a real library (Phase 24 / Arrow) will trigger it.
3. **The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy** (21-05 finding) —
   untouched (22-04 touched a different code path). Non-blocking verbosity, not a dangling-`@Child` risk.
4. **DJAR-04 closed via FULL support on both jar shapes** — the refuse-with-diagnostic fallback remains
   available but was never needed; a jar that is BOTH signed AND multi-release was not exercised by a
   dedicated fixture (the two mechanisms compose without conflict by construction — `stripSignature`
   preserves `Multi-Release`, `patchVersionedCopies` is a no-op with no `META-INF/versions/`).
5. **`gsd-tools phase complete` will corrupt STATE.md / ROADMAP.md again** on the Phase 23 close — run it
   after the hand-made commit and hand-revert.

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Completed: 2026-09-05*

## Self-Check: PASSED

- `22-GATE-EVIDENCE.md` — FOUND (554 lines; `grep -c "Criterion"` = 5; contains
  `attribution.runtimeBacking.skipped`; `3.3.8`/`3.8.4` ≥ 4 each; `contextReceiverTypes` = 9;
  `Xcontext-receivers` = 3; `22-02` = 9; `EXTRACT-02\|classifierRef` = 5)
- `22-07-SUMMARY.md` — FOUND
- commit `3fe3a73` (gate + evidence) — FOUND
- commit `77ef3a1` (requirement ticks) — FOUND
- `REQUIREMENTS.md`: 4 rows flipped to `[x]` (EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05); 4 traceability
  rows `Validated`; Coverage `16 / 6` sums to 22
- `ROADMAP.md`: Phase 22 bullet + all 7 `22-0N-PLAN.md` checkboxes `[x]`; Progress row `7/7 | Complete`
- `STATE.md`: frontmatter valid YAML, `completed_phases: 4`, `completed_plans: 24`; Phase 22 close section
  added
