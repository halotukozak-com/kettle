---
phase: 36-kotlinx-collections-immutable-integration
plan: 01
subsystem: infra
tags: [kotlinx-collections-immutable, kci, dependency-wiring, internal-package-suppression, codegen]

requires:
  - phase: 35-function3-bridge
    provides: Function1/2/3+ bridge infrastructure (latent for KCI mutate Function1 emission)
provides:
  - "kotlinx-collections-immutable-jvm 0.4.0 declared in plugin Test scope (build.sbt:29) and example compile scope (build.sbt:84)"
  - "internalPackages set in CodeGenerator extended with KCI HAMT/CHAMP impl + adapter prefixes (CodeGenerator.scala:25-38)"
  - "First-run KCI extension file generated: kotlinx_collections_immutable_extensions.scala (41 def lines, single file)"
  - "Pitfall 9 cleared: example/compile passes with KCI on classpath (no Dotty ICE on KCI classfile metadata)"
  - "Pitfall 11 cleared: existing 4-jar MilestoneGateTest GATE-01a/b/c/d/e/f and GATE-03 all green; 348/348 plugin/test pass; 636/636 example/test pass"
affects: [36-02-PLAN, phase-37-five-jar-gate]

tech-stack:
  added: ["org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0"]
  patterns:
    - "JVM-suffix Maven artifact ID convention (-jvm) extends to KCI per Pitfall 1"
    - "internalPackages trailing-slash discipline prevents future name-collision (kotlinx/collections/immutable/implementations/ vs implementationsX)"
    - "Plumbing-then-validation plan cadence (Plan 36-01 wires + suppresses; Plan 36-02 asserts yield + mutate gates) — mirrors v2.5 Phase 33 cadence"

key-files:
  created:
    - "example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_collections_immutable_extensions.scala (auto-generated, 41 def lines)"
  modified:
    - "build.sbt (+2 lines: KCI in plugin Test + example compile scopes)"
    - "plugin/src/main/scala/kotlininterop/CodeGenerator.scala (+7 lines: 2 KCI internalPackages entries + 5 lines of explanatory comments)"
    - "example/src/test/scala/KotlinFunction3BridgeTest.scala (one-shot scalafmt fix; pre-existing format violation surfaced by pre-commit gate; not Phase 36 logic)"

key-decisions:
  - "Generated KCI extension file landed as kotlinx_collections_immutable_extensions.scala (single file, top-level package) — matches CONTEXT.md prediction exactly. Plan 36-02 grep paths can target this exact filename."
  - "Generator log shows '8 Kotlin jar(s)' (was 7 pre-edit), not the planner's '5 Kotlin jar(s)' expectation. Discrepancy is benign: kotlinJars filter at build.sbt:97-106 picks up arrow transitive deps (arrow-atomic, arrow-annotations) in addition to the 5 production jars. Delta of +1 confirms KCI auto-pickup (JAR-02 satisfied)."
  - "KCI def-count baseline is 41 — significantly below the FEATURES.md F yield estimate (84-100) and below Plan 36-02's ≥80 gate target. Plan 36-02 must investigate yield gap (likely candidates: hasUnboundTypeParams blocking generic receivers, $-suffix Builder receivers via Pitfall 12, mutate type-param threading on PersistentMap)."
  - "KCI adds 1 line to compile-failures.txt (PersistentMap.mutate K vs K² type-param mismatch). Pre-existing 4-jar compile-failure lines unchanged at 1013. Plan 36-02 candidate for investigation but not a Plan 36-01 blocker."

patterns-established:
  - "Pre-commit gate enforcement: scalafmt one-shot fix on pre-existing test format violation (KotlinFunction3BridgeTest.scala) committed as separate chore: commit, NOT folded into feat: commits — keeps task commits scope-clean"
  - "KCI internal-package suppression via trailing-slash entries in internalPackages — avoids future name-collision with hypothetical implementationsX/adaptersX classes"

requirements-completed: [JAR-01, JAR-02, JAR-03]

duration: 6m
completed: 2026-05-04
---

# Phase 36 Plan 01: kotlinx-collections-immutable Integration (Plumbing + Suppression) Summary

**Wired kotlinx-collections-immutable-jvm 0.4.0 as the 5th production-scope jar via build.sbt declarations + extended CodeGenerator's internalPackages set to suppress KCI HAMT/CHAMP impl + adapter receivers; first-run regeneration emits 41 KCI extension methods with zero references to suppressed internal packages.**

## Performance

- **Duration:** 6m 14s
- **Started:** 2026-05-04T10:17:52Z
- **Completed:** 2026-05-04T10:24:06Z
- **Tasks:** 3 (Task 1: build.sbt; Task 2: CodeGenerator.scala; Task 3: regression sanity — read-only)
- **Files modified:** 3 (build.sbt, CodeGenerator.scala, KotlinFunction3BridgeTest.scala — last is pre-existing scalafmt prep)

## Accomplishments

- **JAR-01 closed:** `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0` declared in both required scopes (plugin Test, example compile). `-jvm` suffix used per Pitfall 1 (bare ID resolves to klib, no JVM bytecode).
- **JAR-02 closed:** `kotlinJars` filter at build.sbt:97-106 auto-picked up `kotlinx-collections-immutable-jvm-0.4.0.jar` with zero filter modification. Generator log shows 8 Kotlin jar(s) (was 7 pre-edit; +1 = KCI). Filter remains UNMODIFIED.
- **JAR-03 closed:** `internalPackages` Set in CodeGenerator extended with `kotlinx/collections/immutable/implementations/` and `kotlinx/collections/immutable/adapters/` (both with trailing slash). Generated KCI source contains 0 references to these prefixes.
- **Pitfall 9 sanity (Dotty ICE on KCI classfile metadata):** CLEARED. `sbt example/compile` exits 0 with KCI on classpath; no `ClassfileFormatException` or cyclic-reference errors.
- **Pitfall 11 sanity (4→5 jar transition InlineClassMangledMethod regression):** CLEARED. All MilestoneGateTest gates (GATE-01a/b/c/d/e/f, GATE-03, GATE-02a/b, GATE-03b, plus all SkipReductionTest cases) green at 348/348. No threshold modification needed in Plan 36-01 (5-jar gate extension is Phase 37 work).

## Task Commits

Each task was committed atomically:

0. **Pre-commit prep:** `6004690` (chore) — scalafmt KotlinFunction3BridgeTest one-shot reformat (pre-existing format violation surfaced by pre-commit invariant; out-of-scope for KCI logic)
1. **Task 1: Declare KCI dependency in build.sbt** — `443b9e2` (feat) — closes JAR-01; smoke-tested with example/compile (Pitfall 9 cleared)
2. **Task 2: Extend internalPackages with KCI prefixes** — `52f969e` (feat) — closes JAR-03; first-run regeneration produces 41-method extension file with zero internal-package references (proves suppression works); JAR-02 verified via 8-jar log line
3. **Task 3: Regression sanity** — no commit (read-only verification per plan); 348 plugin/test + 636 example/test all pass

**Plan metadata commit (next):** docs(36-01): complete plumbing + suppression plan — bundles SUMMARY.md + STATE.md + ROADMAP.md + REQUIREMENTS.md updates

## Files Created/Modified

- `build.sbt` — `+2 lines`. KCI declared at line 29 (plugin Test scope) and line 84 (example compile scope). No version constants introduced (matches existing 4-jar inline-version-string pattern).
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `+7 lines`. internalPackages Set grew from 5 entries to 7. Two new entries with explanatory comments referencing v2.6 Phase 36 + KCI HAMT/CHAMP/adapter rationale.
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_collections_immutable_extensions.scala` — auto-generated, 41 def lines, single top-level file in `package kotlinx.collections.immutable` (object `_ktInterop`). Receivers seen: CharSequence, java.lang.Iterable, java.util.Map, kotlin.sequences.Sequence, kotlin.Array, PersistentList, PersistentSet (mutate emitted on List + Set; Map mutate landed in compile-failures.txt). Plan 36-02 will assert ≥80 against this 41 baseline.
- `example/src/test/scala/KotlinFunction3BridgeTest.scala` — pre-existing scalafmt violation (multiline import → single-line); pre-commit-gate prep only, no Phase 36 logic change.

## Decisions Made

1. **8 Kotlin jars (not 5) is correct.** kotlinJars filter at build.sbt:97-106 includes any jar whose name contains "kotlin" OR "arrow" — this picks up arrow transitive deps (arrow-atomic, arrow-annotations) in addition to the 5 production jars. The "5 Kotlin jar(s)" expectation in PLAN.md was a planner mental-model simplification. The CRITICAL invariant — that adding KCI increments the kotlinJars count by exactly 1 — is satisfied (7 → 8). JAR-02 evidence is the +1 delta, not the absolute "5".
2. **41 KCI methods is below ≥80 gate target.** Plan 36-02 will need to investigate yield gap. Likely root causes (per Pitfalls research):
   - `hasUnboundTypeParams` filter (CodeGenerator.scala:1539-1566) may block generic-receiver KCI extensions on Iterable/List/Array (precedent: FUNCN-04 audit yield collapse from 135 → 12 for Function3+ on raw-generic receivers per Phase 35 PROJECT.md note)
   - Nested `$Builder` receivers may be silently filtered by Pitfall 12 (no explicit `$` → `.` transform in TypeMapper.mapClassName fallback)
   - PersistentMap.mutate type-param threading bug (visible in compile-failures.txt as the lone KCI failure)
3. **PersistentMap.mutate compile failure tolerated this plan.** Plan 36-01 acceptance criterion 6 says "no NEW compile failures attributable to KCI in EXISTING 4-jar files" — pre-existing 4-jar compile-failures lines remain at 1013 (unchanged). The single KCI failure (`mutate — Found: PersistentMap[self.K, V]; Required: PersistentMap[K², V]`) is in the new KCI file and is a candidate for Plan 36-02 investigation, NOT a regression in this plan's scope.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] scalafmt format violation in KotlinFunction3BridgeTest.scala**
- **Found during:** Task 1 pre-commit gate (`sbt scalafmtCheckAll`)
- **Issue:** Pre-existing format violation (multiline import block) committed in 0181d7e (Phase 35-02). Blocked Task 1 commit because kettle pre-commit invariant requires `sbt scalafmtCheckAll` to exit 0.
- **Fix:** Ran `sbt scalafmtAll` — single file reformatted to single-line import. 1 insertion, 7 deletions. Pure formatting, no semantic change.
- **Files modified:** example/src/test/scala/KotlinFunction3BridgeTest.scala
- **Verification:** `sbt scalafmtCheckAll` exits 0 post-fix
- **Committed in:** `6004690` (separate chore: commit, kept out of feat: task commits to preserve scope cleanliness)

**2. [Discovery — Plan 36-02 handoff signal] KCI baseline def-count is 41, not the 84-100 estimate**
- **Found during:** Task 2 verification (post-regeneration grep)
- **Type:** NOT a deviation needing fix in this plan; recorded as handoff signal so Plan 36-02 starts with correct expectations
- **Implication:** Plan 36-02's ≥80 gate (JAR-04) cannot be satisfied without investigation/relaxation. Likely candidates: `hasUnboundTypeParams` filter (similar to FUNCN-FOLLOWUP from Phase 35), nested-class `$` Builder receivers (Pitfall 12), or PersistentMap mutate type-threading.
- **Recommendation for Plan 36-02:** Begin with a yield-investigation task before asserting the gate; may require either (a) widening filters to capture more methods or (b) re-baselining the gate to 41 + documenting the 84-100 estimate as audit over-count (precedent: FUNCN-04 re-baselined ≥130 → ≥10 in Phase 35).

---

**Total deviations:** 1 auto-fixed (1 blocking) + 1 handoff signal (no fix this plan)
**Impact on plan:** Auto-fix was a one-shot pre-commit gate prep, not new logic. Handoff signal will inform Plan 36-02 scope — does not block Plan 36-01 acceptance.

## Issues Encountered

- **Generator cache invalidation:** Initial `sbt example/compile` run after Task 1 build.sbt edits showed "Cache hit - 87 files up to date, skipping generation" because the cache hash matched a stale entry. Investigation revealed the generator's cache (`computeHash` at GeneratorMain.scala:343-352) hashes only kotlin-jar paths/mtime/size — NOT the plugin assembly jar. Resolution: deleted `.kotlin-interop-cache` after Task 2 internalPackages edit to force regeneration. The cache mechanism does NOT bust on plugin-source changes; this is a known characteristic and matches the pattern used in Phase 33 / Phase 34 plans. Documenting here for Plan 36-02 awareness.
- **Pre-existing scalafmt violation surfaced as commit blocker:** Resolved via Rule 3 (blocking issue auto-fix). Documented under Deviations.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness (Plan 36-02 handoff)

**Ready for Plan 36-02:**
- KCI generated extension filename confirmed: `kotlinx_collections_immutable_extensions.scala` (single file, no per-package split). Plan 36-02 grep paths can target this exact name.
- KCI def-count baseline: **41** (Plan 36-02 must reconcile with planned ≥80 JAR-04 gate)
- `mutate` Function1 emission: **2 sites** (PersistentList, PersistentSet) — JAR-05 partially satisfied; PersistentMap.mutate sits in compile-failures.txt with type-threading mismatch (K vs K²)
- 4-jar regression baseline preserved: kotlin_collections_extensions.scala = 439 def, plugin/test = 348 pass, example/test = 636 pass
- Compile-failures count: 4-jar pre-existing = 1013 (unchanged); +1 new from KCI (PersistentMap.mutate)

**Plan 36-02 must decide:**
1. Investigate KCI yield gap (41 vs ≥80) — relax `hasUnboundTypeParams`? Fix Pitfall 12 (`$` → `.`)? Fix PersistentMap mutate type threading?
2. Re-baseline JAR-04 to 41 if 84-100 estimate is provably an audit over-count (precedent: FUNCN-04 in Phase 35).
3. Decide whether to land KotlinKciSmokeTest.scala in 36-02 or fold into Phase 37 5-jar gate extension.

**No blockers** for Plan 36-02 start.

## Self-Check: PASSED

Verified post-summary creation:
- build.sbt grep for `kotlinx-collections-immutable-jvm`: **2 matches** (PASS)
- internalPackages grep for KCI prefixes: **2 matches, both trailing-slash** (PASS)
- Generated KCI extension file exists: `kotlinx_collections_immutable_extensions.scala` (PASS)
- Internal-package refs in generated KCI source: **0** (PASS — JAR-03 suppression confirmed)
- 4-jar def-count regression: kotlin_collections_extensions.scala = **439** unchanged (PASS)
- plugin/test result: **348/348** (PASS)
- example/test result: **636/636** (PASS)
- scalafmtCheckAll exit: **0** (PASS)
- Commits exist on master: `6004690`, `443b9e2`, `52f969e` (verified via git log)

---
*Phase: 36-kotlinx-collections-immutable-integration*
*Plan: 01 — plumbing + suppression*
*Completed: 2026-05-04*
