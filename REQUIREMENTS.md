# Requirements: Kettle v2.2 — Kotlin Version Matrix

**Defined:** 2026-10-08
**Core Value:** Prove Kettle actually works across real Kotlin compiler releases (1.9.x / 2.0.x / 2.4.x), crossed with the full existing Scala 3 matrix (LTS + latest), via a genuine tested CI matrix — not a single pinned-but-overridable property.

## v1 Requirements

### Ground-Truth Spike (KSPIKE)

- [x] **KSPIKE-01**: Measure whether `kettle-compiler-plugin`'s `src/main` actually compiles against real Kotlin `1.9.25` and `2.0.21` compiler coordinates, given `IrModuleExtractor.kt`'s existing use of the unified `IrFunction.parameters`/`IrParameterKind` API (KT-68003, ~Kotlin 2.2.0+) — measured: FAILS on both (55/73 real `e:` errors), small javap-verified compat patches exist per line (2 files/16 lines for 2.0.21, 3 files/18 lines for 1.9.25) but `KSPIKE01-SINGLE-SOURCE-VIABLE: no` — a real per-Kotlin-major source split is needed, not a single shim. See `74-VERDICT.md` SC1.
- [x] **KSPIKE-02**: Measure whether kctfork `0.4.1` (paired with `1.9.x`) and `0.6.0` (paired with `2.0.21`) actually drive `KettlePluginRegistrar` correctly for at least one differential test per line — measured: both pairings resolve exactly as documented and are free of kctfork-API-uncleanliness in isolation (cross-major control throws a clean `NoSuchMethodError`, confirming per-line pinning is load-bearing), but EVERY real differential test still FAILs end to end (`KSPIKE02-{1.9,2.0}-LINE-DIFFERENTIAL: FAIL`) due to a newly-surfaced classpath/stdlib-metadata-ceiling (`inheritClassPath=true` vs. the repo's own `2.4.0` stdlib), not a kctfork defect. See `74-VERDICT.md` SC2.
- [x] **KSPIKE-03**: Measure whether the rest of the module graph (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`, etc.) compiles cleanly under Kotlin Gradle Plugin `1.9.25`/`2.0.21` — measured: NO, 3 independent real breaks found (`kettle-util`'s `context(...)` params, `kettle-model`/`kettle-testkit`'s multi-dollar interpolation, `kettle-gradle-plugin`'s Gradle-9.6.1-API-jar-metadata mismatch), cascading to 6 further NOT-REACHED modules; Gradle itself does NOT block KGP application at either version. See `74-VERDICT.md` SC3.
- [x] **KSPIKE-04**: Measure whether K1(1.9.x)/K2(2.0.x+) IR-shape divergence is observable in existing IR-shape-sensitive tests (e.g. `DataClassIrOriginTest`) — measured: `KSPIKE04-K1-K2-DIVERGENCE: observed` (1.9.25's own stdlib-metadata ceiling is crossed by ordinary bare data-class synthesis alone, 2.0.21's is not), beneath a shared classpath-ceiling blocking 99/100 and 98/99 classes full-suite with zero genuine behavioural divergence otherwise. See `74-VERDICT.md` SC4.
- [x] **KSPIKE-05**: Document a GO/NO-GO/ADJUST-SCOPE verdict covering KSPIKE-01..04, driving the scope of KPLUG below — delivered: `74-VERDICT.md`, rule-derived `KSPIKE-VERDICT: NO-GO` (both lines `dropped` because the kctfork differential FAILs on both), `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling`, PLUS a newly-required, unmeasured classpath/stdlib-ceiling fix Phase 76 must also solve before KPLUG-03 can pass.

### Version Matrix Core (KOTVER)

- [ ] **KOTVER-01**: `gradle.properties` carries a genuine list of representative Kotlin versions (`1.9.25`, `2.0.21`, current verified `2.4.x` patch), replacing the single-scalar-only `kettleKotlinVersion`, while keeping a single-version override for everyday local builds
- [ ] **KOTVER-02**: `gradle.properties`'s Kotlin pin is bumped to the current verified latest stable patch (`2.4.20` or whatever is current at execution time — re-verify, don't trust this document)
- [ ] **KOTVER-03**: CI's matrix-generation job computes the full Kotlin x Scala Cartesian product (3 Kotlin lines x 2 Scala legs = 6 jobs) as an `include` list, extending the existing VERSCFG-01/03 zero-hardcode pattern
- [ ] **KOTVER-04**: The existing anti-hardcode guard (VERSCFG-03) is extended to validate every new Kotlin-version-list entry, not just the original scalar
- [ ] **KOTVER-05**: Each of the 6 legs runs CI's existing `build --continue` scope (plus the 2 scala-cli showcase runs) parameterized by both `-PkotlinVersion` and `-PscalaTestVersion` — explicitly NOT `blanket-gate.sh`, which stays hand-run-only and single-Kotlin-version
- [ ] **KOTVER-06**: Each leg's "full representative test package" includes a curated fixture per major construct category (data class, sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) as a legible, traceable subset — not a full re-derivation of every real showcase library per leg

### Compiler-Plugin Multi-Version Support (KPLUG)

- [ ] **KPLUG-01**: `gradle/libs.versions.toml`'s `kctfork` entry becomes matrix-indexed (per-Kotlin-line), matched per KSPIKE-02's findings — extending VERSCFG-02's "lockstep consumption sites" rule to a kctfork axis
- [ ] **KPLUG-02**: If KSPIKE-01 finds a real compile break, `kettle-compiler-plugin` gains per-Kotlin-major source variants behind `IrModuleExtractor`'s existing internal seam, scoped to exactly what KSPIKE measured as broken — no speculative generalization beyond the measured gap
- [ ] **KPLUG-03**: The compiler-plugin path's acceptance/differential test suite runs and passes against all three target Kotlin lines (or an honestly disclosed partial subset, per KSPIKE-05's verdict)

### Consumer-Path Skew Extension (KSKEW)

- [ ] **KSKEW-01**: `kettle-testkit`'s `skewFixture`/`skewFixtureKt19Jar` mechanism (CVALID-02) is extended from 2 to 3 real kotlinc versions, covering the full `1.9.x`/`2.0.x`/`2.4.x` matrix via the existing out-of-process `JavaExec` invocation — no kctfork dependency

### CI/Gate Finalization + Rate-Limit Mitigation (KGATE)

- [ ] **KGATE-01**: The 6-leg CI matrix runs green (or honestly discloses a partial/adjusted leg count per KSPIKE-05) with a documented mitigation for Maven Central 429s at 6-leg scale (pre-resolved/cached coordinates and/or staggered leg starts), addressing the hazard already recorded in `RETROSPECTIVE.md` at 2-leg scale
- [ ] **KGATE-02**: GitHub Actions concurrent-job quota for the account/org tier is confirmed sufficient for 6 simultaneous jobs before the matrix is finalized (or the job count/concurrency is adjusted to fit)

### Documentation (KDOC)

- [ ] **KDOC-01**: A documented, user-facing compatibility table (in `docs/version-configuration.md` or a new `docs/COMPATIBILITY.md`) states exactly which Kotlin/Scala combinations are tested and what "representative line" means (these are deliberately-pinned historical lines for 1.9.x/2.0.x, not "currently maintained" in JetBrains' own support sense)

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
| KOTVER-01 | Phase 75 | Pending |
| KOTVER-02 | Phase 75 | Pending |
| KOTVER-03 | Phase 75 | Pending |
| KOTVER-04 | Phase 75 | Pending |
| KOTVER-05 | Phase 75 | Pending |
| KOTVER-06 | Phase 75 | Pending |
| KSKEW-01 | Phase 75 | Pending |
| KPLUG-01 | Phase 76 | Pending |
| KPLUG-02 | Phase 76 | Pending |
| KPLUG-03 | Phase 76 | Pending |
| KGATE-01 | Phase 77 | Pending |
| KGATE-02 | Phase 77 | Pending |
| KDOC-01 | Phase 77 | Pending |

**Coverage:**
- v1 requirements: 18 total (corrected from an initial miscount of 22 at requirements-definition time — recounted directly against the checklist above: KSPIKE-01..05 (5) + KOTVER-01..06 (6) + KPLUG-01..03 (3) + KSKEW-01 (1) + KGATE-01..02 (2) + KDOC-01 (1) = 18)
- Mapped to phases: 18/18 ✓
- Unmapped: 0 ✓
- Validated: 5/18 (KSPIKE-01..05)
- Pending: 13/18 (KOTVER-01..06, KSKEW-01, KPLUG-01..03, KGATE-01..02, KDOC-01)

---
*Requirements defined: 2026-10-08*
*Last updated: 2026-10-08 — Phase 74 (Ground-Truth Spike) CLOSED, KSPIKE-01..05 Validated via `74-VERDICT.md`
  (rule-derived `KSPIKE-VERDICT: NO-GO`, `PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+
  k1-behavioural-handling`, plus a new, unmeasured classpath/stdlib-ceiling fix routed forward to Phase 76).
  Previously: 2026-10-08 — roadmap created (Phases 74-77), all 18 v1 requirements mapped, zero orphans.
  Coverage count corrected 22 → 18 (recount, not a scope change).*
