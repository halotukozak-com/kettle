# Requirements: Kettle v2.2 — Kotlin Version Matrix

**Defined:** 2026-10-08
**Core Value:** Prove Kettle actually derives correct TASTY from Kotlin **input** compiled by real Kotlin compiler releases (1.9.x / 2.0.x / 2.4.x) — crossed with the full existing Scala 3 matrix (LTS + latest) on the TASTY-consuming side — via a genuine tested matrix, not a single pinned-but-overridable property. This is about which `kotlinc` produced the input being derived, NOT about which Kotlin Gradle Plugin version builds Kettle's own tool (Kettle's own modules always build with Kettle's own current/latest pinned Kotlin version — see the KOTVER section's 2026-10-08 architecture correction note).

## v1 Requirements

### Ground-Truth Spike (KSPIKE)

- [x] **KSPIKE-01**: Measure whether `kettle-compiler-plugin`'s `src/main` actually compiles against real Kotlin `1.9.25` and `2.0.21` compiler coordinates, given `IrModuleExtractor.kt`'s existing use of the unified `IrFunction.parameters`/`IrParameterKind` API (KT-68003, ~Kotlin 2.2.0+) — measured: FAILS on both (55/73 real `e:` errors), small javap-verified compat patches exist per line (2 files/16 lines for 2.0.21, 3 files/18 lines for 1.9.25) but `KSPIKE01-SINGLE-SOURCE-VIABLE: no` — a real per-Kotlin-major source split is needed, not a single shim. See `74-VERDICT.md` SC1.
- [x] **KSPIKE-02**: Measure whether kctfork `0.4.1` (paired with `1.9.x`) and `0.6.0` (paired with `2.0.21`) actually drive `KettlePluginRegistrar` correctly for at least one differential test per line — measured: both pairings resolve exactly as documented and are free of kctfork-API-uncleanliness in isolation (cross-major control throws a clean `NoSuchMethodError`, confirming per-line pinning is load-bearing), but EVERY real differential test still FAILs end to end (`KSPIKE02-{1.9,2.0}-LINE-DIFFERENTIAL: FAIL`) due to a newly-surfaced classpath/stdlib-metadata-ceiling (`inheritClassPath=true` vs. the repo's own `2.4.0` stdlib), not a kctfork defect. See `74-VERDICT.md` SC2.
- [x] **KSPIKE-03**: Measure whether the rest of the module graph (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`, etc.) compiles cleanly under Kotlin Gradle Plugin `1.9.25`/`2.0.21` — measured: NO, 3 independent real breaks found (`kettle-util`'s `context(...)` params, `kettle-model`/`kettle-testkit`'s multi-dollar interpolation, `kettle-gradle-plugin`'s Gradle-9.6.1-API-jar-metadata mismatch), cascading to 6 further NOT-REACHED modules; Gradle itself does NOT block KGP application at either version. See `74-VERDICT.md` SC3.
- [x] **KSPIKE-04**: Measure whether K1(1.9.x)/K2(2.0.x+) IR-shape divergence is observable in existing IR-shape-sensitive tests (e.g. `DataClassIrOriginTest`) — measured: `KSPIKE04-K1-K2-DIVERGENCE: observed` (1.9.25's own stdlib-metadata ceiling is crossed by ordinary bare data-class synthesis alone, 2.0.21's is not), beneath a shared classpath-ceiling blocking 99/100 and 98/99 classes full-suite with zero genuine behavioural divergence otherwise. See `74-VERDICT.md` SC4.
- [x] **KSPIKE-05**: Document a GO/NO-GO/ADJUST-SCOPE verdict covering KSPIKE-01..04, driving the scope of KPLUG below — delivered: `74-VERDICT.md`, rule-derived `KSPIKE-VERDICT: NO-GO` (both lines `dropped` because the kctfork differential FAILs on both), `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling`, PLUS a newly-required, unmeasured classpath/stdlib-ceiling fix Phase 76 must also solve before KPLUG-03 can pass.

### Version Matrix Core (KOTVER)

**Architecture correction (2026-10-08, user-identified):** the matrix is about which `kotlinc` version produced the Kotlin **input** being derived (test fixtures, consumer-path skew jars) — NOT about which Kotlin Gradle Plugin version builds Kettle's own modules. Kettle's own source (`kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-gradle-plugin`, `kettle-consumer*`, `kettle-runtime*`, `kettle-testkit`) is built ONCE, always with Kettle's own current/latest pinned Kotlin version — it never flips `-PkotlinVersion` to an older line. Only two things actually vary per Kotlin line: (1) the out-of-process `kotlinc` invocation that compiles consumer-path skew fixtures (KSKEW-01, already correctly scoped, zero change), and (2) the in-process compiler kctfork drives for `kettle-compiler-plugin`'s own differential tests (KPLUG, Phase 76 — the ONE place real coupling is unavoidable, because the plugin's compiled bytecode is loaded INTO that specific live compiler as an IR extension, exactly as it would be in a real consumer's build). The original KOTVER-03/05 wording ("CI's matrix-generation job... 6 jobs", "each leg runs CI's existing `build --continue` scope... parameterized by `-PkotlinVersion`") encoded the incorrect "rebuild everything 6 times" model and is corrected below. This also means Phase 74's KSPIKE-03 finding (kettle-util/kettle-model/kettle-testkit/kettle-gradle-plugin failing to compile under KGP 1.9.25/2.0.21) is **informational, not an action item** — those modules are never built under those lines, so there is nothing to fix there. The 75-02 (`$$` multi-dollar rewrite) and 75-03 (`context(...)` rewrite) work done under the old model has been reverted (commits `fdba2afa`/`11283ca3`/`dfb87791`/`c9b57fdc`) — Kettle's own source may freely use any syntax its current pinned Kotlin version supports.

- [x] **KOTVER-01**: `gradle.properties` carries a genuine list of representative Kotlin versions (`1.9.25`, `2.0.21`, current verified `2.4.x` patch) as NEW, additively-named keys, used only to drive (a) the consumer-path skew-fixture `kotlinc` invocations and (b) kctfork's per-line pin selection — `kettleKotlinVersion` itself stays exactly as today (the single version Kettle's own modules are always built with) and is NOT replaced or overridden by the matrix — delivered: Phase 75 Plan 75-01 added `kettleKotlinLine19Version=1.9.25`/`kettleKotlinLine20Version=2.0.21` alongside the untouched `kettleKotlinVersion` knob; closing Plan 75-04's gate re-confirmed via `printResolvedVersions` (`kettleKotlinMatrix=1.9.25,2.0.21,2.4.20`). See `75-GATE-EVIDENCE.md` SC1.
- [x] **KOTVER-02**: `gradle.properties`'s Kotlin pin (`kettleKotlinVersion`, Kettle's own build-time version) is bumped to the current verified latest stable patch (re-verify at execution time, don't trust this document), with kctfork bumped to its matching release in the same commit, preserving the "two knobs move in lockstep" invariant on Kettle's own current/default build — delivered: Phase 75 Plan 75-01 bumped `kettleKotlinVersion` 2.4.0 -> 2.4.20 and `kctfork` 0.13.0 -> 0.14.0 in the same commit (2.4.21 exists but has no exact kctfork POM match, so the plan's own fallback rule to the nearest matched patch applied). See `75-GATE-EVIDENCE.md` SC1.
- [x] **KOTVER-03**: A CI/test mechanism drives, per Kotlin line, (a) the consumer-path skew-fixture tests and (b) the compiler-plugin's kctfork-driven differential tests — crossed with the existing Scala LTS/latest dimension on the TASTY-consuming side only (Kettle's own module compilation happens once per Scala version, not once per Kotlin-line × Scala-line pair) — with zero hardcoded version literals, extending the existing VERSCFG-01/03 zero-hardcode pattern — delivered: (a) Phase 75 (three real kotlinc lines, crossed with both Scala legs via `:kettle-testkit:test`, zero literals); (b) Phase 76 — matrix-indexed kctfork aliases plus the `test`/`testKt19`/`testKt20`/`testAllKotlinLines` Gradle task mechanism, crossed with `-PscalaTestVersion`, zero hardcoded literal in `kettle-compiler-plugin/build.gradle.kts`. See `76-GATE-EVIDENCE.md` SC1/KOTVER-03(b) section.
- [x] **KOTVER-04**: The existing anti-hardcode guard (VERSCFG-03) is extended to validate every new Kotlin-version-list entry, not just the original scalar — delivered: Phase 75 Plan 75-04 extended `.github/workflows/ci.yml`'s guard step to read and grep `kettleKotlinLine19Version`/`kettleKotlinLine20Version` alongside the original three keys, with a fail-fast non-empty check; proven clean locally and proven to fail on a planted literal for both new keys. Plan 75-02 also fixed a genuine pre-existing hardcoded-`"1.9.25"`-literal violation in `kettle-testkit/build.gradle.kts` predating this phase. See `75-GATE-EVIDENCE.md` SC2.
- [x] **KOTVER-05**: Each Kotlin line's input-side tests (consumer-path skew + compiler-plugin differential) run via the appropriate out-of-process/kctfork mechanism — explicitly NOT a `-PkotlinVersion`-parameterized full `./gradlew build` of the whole repo, and explicitly NOT `blanket-gate.sh` — delivered: (a) Phase 75 via the existing `JavaExec`/`K2JVMCompiler` mechanism (Plans 75-02/75-03; the gate itself ran `:kettle-testkit:test` directly on both Scala legs with zero `-PkotlinVersion` override and zero `blanket-gate.sh` invocation, see `75-GATE-EVIDENCE.md` SC3); (b) Phase 76 — `testKt19`/`testKt20`/`testAllKotlinLines` are distinct Gradle TASK NAMES (never a `-P` flag), re-run clean at the Phase 76 closing HEAD with zero `blanket-gate.sh` invocation anywhere in the phase. See `76-GATE-EVIDENCE.md` KOTVER-03(b)/KOTVER-05(b) section.
- [x] **KOTVER-06**: Each Kotlin line's test coverage includes a curated fixture per major construct category (data class, sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) as a legible, traceable subset — not a full re-derivation of every real showcase library per line — delivered: Phase 75 Plan 75-03 grew the `kettle.skew.*` fixture from four to all seven categories (added value class, suspend fn, KMP expect/actual), proven on all three Kotlin lines via `SkewFixtureHygieneTest`'s `constructCategories` map and `VersionSkewConsumerProofTest`'s consumer assertions — the full 7x3 outcome table is in `evidence/75-03-construct-coverage.txt` (`COVERAGE-FINDINGS=0` -- no per-line FINDING/EXCLUDED cell was recorded). See `75-GATE-EVIDENCE.md` SC4.

### Compiler-Plugin Multi-Version Support (KPLUG)

- [x] **KPLUG-01**: `gradle/libs.versions.toml`'s `kctfork` entry becomes matrix-indexed (per-Kotlin-line), matched per KSPIKE-02's findings — extending VERSCFG-02's "lockstep consumption sites" rule to a kctfork axis. Kettle's own build continues compiling `kettle-compiler-plugin` with its single current/latest Kotlin pin regardless — only the TEST-time in-process compiler kctfork drives varies. — delivered: Phase 76 Plan 76-03 (`8bdec76a`) added the frozen `kctfork-core-kt19`(`0.4.1`)/`kctfork-core-kt20`(`0.6.0`) catalog aliases alongside the unchanged current-line `kctfork`(`0.14.0`); `testKt19RuntimeClasspath`/`testKt20RuntimeClasspath`/`testRuntimeClasspath` each independently proven to resolve their own matched pair. See `76-GATE-EVIDENCE.md` SC1.
- [x] **KPLUG-02**: `kettle-compiler-plugin`'s own IR-extraction logic (`IrModuleExtractor.kt` and any other code that calls compiler-internal IR APIs) is made tolerant of, or built in per-Kotlin-major variants for, the IR API shape of EACH target embedded compiler it may be loaded into at runtime (via kctfork in tests, or via a real consumer's own KGP/compiler version in production) — scoped exactly to the measured symbol families (KT-68003's `IrFunction.parameters`/`IrParameterKind`, `pluginId` override direction, `MESSAGE_COLLECTOR_KEY` qualifier), no speculative generalization. This is the one place real multi-version coupling is architecturally unavoidable: Kettle's compiled plugin bytecode gets loaded into whichever live compiler process it's registered against, exactly as any Kotlin compiler plugin is. — delivered: Phase 76 Plan 76-02 (`26c1d266`/`c98fcb01`) moved every version-specific symbol family behind a one-file-per-symbol compat seam (`src/compatKt24`/`src/compatPre22`/`src/compatKt19`/`src/compatKt20`), with `mainKt19`/`mainKt20` compiling the IDENTICAL shared `src/main/kotlin` against real `1.9.25`/`2.0.21` compiler coordinates. Test-time exercise against all three lines (76-03..76-05) and the compiler-plugin-kotlin-api-migration skill both confirm no speculative generalization beyond the measured symbol families. Production per-line artifact delivery (loading into a REAL consumer's own KGP/compiler) remains an open, unscoped hand-off — see `deferred-items.md` item 2; the "production" clause of this requirement's own wording is therefore satisfied for the TEST-time coupling only, per KPLUG-03's own disclosed-subset framing. See `76-GATE-EVIDENCE.md` SC2.
- [x] **KPLUG-03**: The compiler-plugin path's acceptance/differential test suite runs and passes against all three target Kotlin lines (or an honestly disclosed partial subset, per KSPIKE-05's verdict), including a fix for the classpath/stdlib-metadata-ceiling finding (kctfork's `inheritClassPath=true` vs. Kettle's own current-version stdlib) — delivered: Phase 76 Plan 76-04 (`59dff527`) fixed the classpath/stdlib-metadata ceiling for real (`KPLUG76-04-CEILING-FIXED`, no escalation needed) via explicit version-matched stdlib/reflect overrides; Plan 76-05 (`8c377317`/`882b6010`) closed the one remaining CEILING bypass and completed the exclusion ledgers. Disclosed-subset counts per line (re-confirmed fresh at the Phase 76 closing HEAD, `76-GATE-EVIDENCE.md` SC3): default `test` 601/601 (0 excluded); `testKt19` 514/514 run (2 whole-file API-ABSENT, 74 runtime-excluded: 57 CONSTRUCT-ABSENT + 17 K1-BEHAVIOURAL); `testKt20` 528/528 run (2 API-ABSENT, 60 runtime-excluded: 57 CONSTRUCT-ABSENT + 3 K1-BEHAVIOURAL). Zero FIXTURE-CLASSPATH, zero CEILING, zero OTHER on either line.

### Consumer-Path Skew Extension (KSKEW)

- [x] **KSKEW-01**: `kettle-testkit`'s `skewFixture`/`skewFixtureKt19Jar` mechanism (CVALID-02) is extended from 2 to 3 real kotlinc versions, covering the full `1.9.x`/`2.0.x`/`2.4.x` matrix via the existing out-of-process `JavaExec` invocation — no kctfork dependency, no change to Kettle's own build — delivered: Phase 75 Plan 75-02 added the `skewFixtureKt20Jar` line (via the new shared `registerRealKotlincSkewBuild` helper) and Plan 75-03 moved the pinned line (`skewFixtureKt24Jar`) onto the same helper, so all three lines (`kt19`/`kt20`/`kt24`) now share one out-of-process `kotlinc` route with zero `kctfork` dependency. See `75-GATE-EVIDENCE.md` SC5.

### CI/Gate Finalization + Rate-Limit Mitigation (KGATE)

- [x] **KGATE-01**: The Kotlin-line × Scala-line test matrix runs green (or honestly discloses a partial/adjusted scope per KSPIKE-05) with a documented mitigation for Maven Central 429s at the resulting scale (pre-resolved/cached coordinates and/or staggered starts), addressing the hazard already recorded in `RETROSPECTIVE.md` at 2-leg scale. Note the corrected model's real CI cost is LOWER than a naive 6-leg full-rebuild: Kettle's own module compilation happens once per Scala version (not ×3 for Kotlin lines), so only the input-production/differential-test steps multiply by 3. — delivered: Phase 77 Plans 77-01 (`ccc2009a`) / 77-03 (`cdda0c32`, `cf706a1a`): the real shape is **N Scala legs × 3 Kotlin-line test tasks** (measured N=1 at this HEAD, since `kettleScalaLtsVersion` == `kettleScalaLatestVersion`), wired into each leg's single `./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue` invocation, NOT into `check`. Mitigation: combined invocation (one resolution pass), a top-level per-ref `concurrency` group, and a `strategy.job-index`-based per-leg stagger — all targeting only the NEW ordinary-resolution path (`kotlin-compiler-embeddable`/kctfork coordinates); the pre-existing `:kettle-gradle-plugin:test` nested-subprocess 429 exposure is explicitly documented as separate and unfixed by this phase (see `77-GATE-EVIDENCE.md` SC1). Real-CI outcome (Plan 77-04 Task 2, `8a453000`): the user chose local evidence only — **real GitHub Actions run not yet observed**, push is user-controlled. Disclosed: the workflow stays red on three known pre-existing failures (`kettle-runtime:compileTestScala`, `kettle-testkit:test`, `kettle-gradle-plugin:test`), zero of them traceable to this phase. Cite `77-GATE-EVIDENCE.md` SC1.
- [x] **KGATE-02**: GitHub Actions concurrent-job quota for the account/org tier is confirmed sufficient for the finalized job count before the matrix is finalized (or the job count/concurrency is adjusted to fit) — delivered: Phase 77 Plan 77-01 (`32f18f83`) measured, by actually running the ci.yml matrix-generation script and walking the job DAG, `PEAK_PER_RUN=1` / `WORST_CASE_PER_RUN=2` concurrent jobs per run, against the documented 20-job Free-tier floor — `KGATE02-VERDICT: SUFFICIENT`. Cite `77-GATE-EVIDENCE.md` SC2.

### Documentation (KDOC)

- [x] **KDOC-01**: A documented, user-facing compatibility table (in `docs/version-configuration.md` or a new `docs/COMPATIBILITY.md`) states exactly which Kotlin/Scala combinations are tested and what "representative line" means (these are deliberately-pinned historical lines for 1.9.x/2.0.x, not "currently maintained" in JetBrains' own support sense) — delivered: Phase 77 Plan 77-02 (`f3a2ece2`) published `docs/COMPATIBILITY.md` with one table per delivery path (consumer-side vs. author-side), a "representative line" definition naming 1.9.x/2.0.x as deliberately-pinned historical lines (never "currently maintained"), and Plan 77-03 (`cdda0c32`) added a CI drift guard proving the table can't silently drop a tested version or reintroduce the forbidden phrase (proven red on two planted failures, restored byte-identical). Cite `77-GATE-EVIDENCE.md` SC3.

## v2 Requirements

Deferred to a future milestone. Tracked but not in current roadmap.

### Tooling Differentiators (KTOOL)

- **KTOOL-01**: `kettle doctor` extended to flag an out-of-matrix Kotlin version at apply-time, once the compatibility table exists as structured data and real users report confusing failures
- **KTOOL-02**: Explicit per-construct-category fixture tagging/labeling in CI output, so a leg failure immediately names which construct category regressed

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| Derived-artifact Kotlin-stdlib-version-independence assertion (output-side forward/backward compat, independent of which kotlinc built the input) | Genuinely new, unscoped research question with no existing mechanism to extend; not what this milestone's brief asks for |
| Kotlin pre-release/EAP/RC/beta tracking | No ecosystem precedent (KSP, detekt, kctfork) justifies this; EAP compilers also routinely break the `@ExperimentalCompilerApi` SPIs kctfork depends on |
| Testing every Kotlin minor/patch release | No real ecosystem precedent (KSP/detekt pin exactly one version per release); 3 representative lines already exceed standard practice |
| Kotlin/JS or Kotlin/Native toolchain legs | Kettle is JVM-only by repeatedly-reaffirmed, written project scope |
| Crossing the Kotlin-version matrix with every delivery-layer plugin (sbt/Mill/scala-cli-redirect) | Combinatorial explosion for no new engine-correctness signal — those adapters consume the same headless contract regardless of which kotlinc built the input |
| Running the full hand-run-only `blanket-gate.sh` across all 6 legs | Contradicts `blanket-gate.sh`'s own documented "not wired into CI" design decision; multiplies an already-expensive manual ritual sixfold for marginal signal |
| Re-validating the full real-library showcase sweep (Arrow, http4k, kotlinx-datetime, OkHttp, 5 KMP libraries) on every leg | Already validated the general mechanism once (v1.4/v1.5/v2.1); a curated per-construct fixture set catches version-specific regressions at a fraction of the cost |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| KSPIKE-01 | Phase 74 | Validated |
| KSPIKE-02 | Phase 74 | Validated |
| KSPIKE-03 | Phase 74 | Validated |
| KSPIKE-04 | Phase 74 | Validated |
| KSPIKE-05 | Phase 74 | Validated |
| KOTVER-01 | Phase 75 | Validated |
| KOTVER-02 | Phase 75 | Validated |
| KOTVER-03 | Phase 75/76 | Validated |
| KOTVER-04 | Phase 75 | Validated |
| KOTVER-05 | Phase 75/76 | Validated |
| KOTVER-06 | Phase 75 | Validated |
| KSKEW-01 | Phase 75 | Validated |
| KPLUG-01 | Phase 76 | Validated |
| KPLUG-02 | Phase 76 | Validated |
| KPLUG-03 | Phase 76 | Validated |
| KGATE-01 | Phase 77 | Validated |
| KGATE-02 | Phase 77 | Validated |
| KDOC-01 | Phase 77 | Validated |

**Coverage:**
- v1 requirements: 18 total (corrected from an initial miscount of 22 at requirements-definition time — recounted directly against the checklist above: KSPIKE-01..05 (5) + KOTVER-01..06 (6) + KPLUG-01..03 (3) + KSKEW-01 (1) + KGATE-01..02 (2) + KDOC-01 (1) = 18)
- Mapped to phases: 18/18 ✓
- Unmapped: 0 ✓
- Validated: 18/18 (recounted directly against the checklist above — KSPIKE-01..05, KOTVER-01..06, KPLUG-01..03, KSKEW-01, KGATE-01..02, KDOC-01)
- Partial: 0/18
- Pending: 0/18

---
*Requirements defined: 2026-10-08*
*Last updated: 2026-10-09 — PHASE 77 CLOSED (plan 77-04): KGATE-01/02 and KDOC-01 ticked Validated. KGATE-01:
  the real matrix shape is N Scala legs × 3 Kotlin-line test tasks (N=1 measured today), wired into each
  leg's combined `./gradlew build :...:testKt19 :...:testKt20 --continue` invocation with a designed-in 429
  mitigation (combined invocation, per-ref concurrency group, `strategy.job-index` stagger) targeting the new
  ordinary-resolution path only; the pre-existing `kettle-gradle-plugin:test` nested-subprocess 429 hazard is
  disclosed, not fixed. KGATE-02: measured PEAK_PER_RUN=1/WORST_CASE_PER_RUN=2 against the 20-job Free-tier
  floor, verdict SUFFICIENT. KDOC-01: `docs/COMPATIBILITY.md` published with a drift guard proven red on
  planted failures. Real-CI disclosure: the user (Task 1, plan 77-04) chose local evidence only — real
  GitHub Actions run not yet observed, push is user-controlled — gate verdict `PHASE77-GATE: PASS (disclosed:
  local CI-equivalent only, real Actions run not yet observed)`. All four v2.2 phases (74-77) now closed.
  Coverage: Validated 15→18/18, Partial 0/18, Pending 3→0/18. See `77-GATE-EVIDENCE.md`.
  Previously: 2026-10-09 — PHASE 76 CLOSED (plan 76-06): KPLUG-01..03 ticked Validated (matrix-indexed
  kctfork catalog aliases; per-Kotlin-major compat seam behind `IrModuleExtractor`'s own seam, scoped to the
  measured symbol families; the classpath/stdlib-metadata ceiling fixed for real on the first attempt, zero
  escalation; `testKt19`/`testKt20`/`testAllKotlinLines` green on both Scala legs with a disclosed partial
  subset per line — see `76-GATE-EVIDENCE.md`); KOTVER-03/05 upgraded from Partial to fully Validated now
  that half (b) (the compiler-plugin kctfork mechanism) has shipped alongside half (a) (Phase 75's
  consumer-path skew). Coverage: Validated 10→15/18, Partial 2→0/18, Pending 6→3/18.
  Previously: 2026-10-09 — PHASE 75 CLOSED (plan 75-04): KOTVER-01/02/04/06 and KSKEW-01 ticked Validated
  (three-line Kotlin test matrix, lockstep Kotlin/kctfork bump, anti-hardcode guard extended to all five
  version keys, seven-category skew-fixture coverage proven per line, zero-kctfork three-line skew
  mechanism); KOTVER-03/05 left unticked, honestly Partial (consumer-path skew half (a) delivered in Phase
  75, compiler-plugin kctfork half (b) carried to Phase 76 — see Phase 75's own `deferred-items.md` and
  `75-GATE-EVIDENCE.md`). Coverage: Validated 5→10/18, Partial 0→2/18, Pending 13→6/18.
  Previously: 2026-10-08 — ARCHITECTURE CORRECTION (user-identified, mid-Phase-75): KOTVER-01..06/KPLUG-01..03/
  KGATE-01..02 rewritten to fix a scope conflation — the matrix tests which `kotlinc` produced the Kotlin
  *input* being derived, not which KGP version builds Kettle's own tool. Kettle's own modules always build
  with Kettle's own current/latest Kotlin pin; only consumer-path skew-fixture production and the
  compiler-plugin's own in-process-compiler coupling (kctfork) actually vary per Kotlin line. Phase 75's
  75-02 (`$$` rewrite) and 75-03 (`context(...)` rewrite) work, done under the incorrect model, was reverted
  (commits `fdba2afa`/`11283ca3`/`dfb87791`/`c9b57fdc`) — Kettle's own source may freely use its current
  Kotlin version's full syntax. Phase 74's KSPIKE-03 module-graph-census finding stands as measured fact but
  is no longer an action item for any phase.
  Previously: 2026-10-08 — Phase 74 (Ground-Truth Spike) CLOSED, KSPIKE-01..05 Validated via `74-VERDICT.md`
  (rule-derived `KSPIKE-VERDICT: NO-GO`, `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+
  k1-behavioural-handling`, plus a new, unmeasured classpath/stdlib-ceiling fix routed forward to Phase 76).
  Previously: 2026-10-08 — roadmap created (Phases 74-77), all 18 v1 requirements mapped, zero orphans.
  Coverage count corrected 22 → 18 (recount, not a scope change).*
