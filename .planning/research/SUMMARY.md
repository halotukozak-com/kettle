# Project Research Summary

**Project:** Kettle v2.2 — Kotlin Version Matrix
**Domain:** CI test-matrix tooling (Gradle + GitHub Actions) for a mature, IR-based Kotlin-to-Scala-3-TASTY compiler plugin
**Researched:** 2026-10-08
**Confidence:** MEDIUM-HIGH overall — HIGH on the converged mechanism findings, MEDIUM on whether the compiler-plugin's own source actually fails to compile under older Kotlin lines (plausible and well-evidenced, but genuinely unmeasured)

## Executive Summary

This milestone is **not** "flip a Gradle property three ways and watch six green CI jobs appear." All four research passes converged, independently, on the same structural fact: `dev.zacsweers.kctfork:core` (the in-process compiler driver Kettle's acceptance tests use) can only ever support one `kotlin-compiler-embeddable` version at a time, and the current pin (`0.13.0`) is three releases past the point where kctfork dropped Kotlin 1.x support entirely (`0.10.0`, "Only Kotlin 2.x is supported now"). That alone means the matrix needs a per-Kotlin-line kctfork mapping, not a shared pin. But PITFALLS research found something none of the other three found, and it is bigger: `IrModuleExtractor.kt` — the file that walks Kotlin IR into Kettle's model — already uses the unified `IrFunction.parameters`/`IrParameterKind` API (KT-68003), introduced around Kotlin 2.2.0. Neither the 1.9.x nor the 2.0.x line has this API at all. This means `kettle-compiler-plugin`'s own `src/main` may not even **compile** against two of the three target Kotlin lines, as currently written — a harder, earlier failure than "behaves differently," and a genuinely different class of risk than "pick the right kctfork version."

The recommended approach is a dedicated ground-truth spike as this milestone's first phase, matching this project's own repeatedly-applied precedent (CSPIKE-01, TSPIKE-01, COROUTINES-01, Phase 70's KMP spike). The spike must answer three related-but-distinct questions: does `kettle-compiler-plugin`'s `src/main` actually compile against real Kotlin 1.9.25 and 2.0.21 compiler coordinates; does kctfork 0.4.1/0.6.0 actually drive `KettlePluginRegistrar` correctly for at least one differential test per line; and does the rest of the module graph (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, etc.) compile cleanly under Kotlin Gradle Plugin 1.9.25/2.0.21. Everything downstream of the compiler-plugin path — the CI/Gradle matrix-generation mechanics and the compiler-plugin's own multi-version source strategy — depends on this spike's verdict.

Risk is not evenly distributed. The consumer-side path (`kettle-metadata-frontend`) is low-risk and already de-risked: Phase 24's real `skewFixture`/`JavaExec`-based out-of-process compilation mechanism already proves this path across two real Kotlin majors (1.9.25, 2.4.0) and extends to a third (2.0.21) as routine work, with zero dependency on kctfork. All the real unknown risk concentrates in the compiler-plugin (IR) path. Separately, this project's own `RETROSPECTIVE.md` already documents a real, recurring Maven Central 429 rate-limit hazard at today's 2-leg matrix (5 of 7 v2.0 closing-gate attempts hit it) — a 3x jump to 6 legs is a known, previously-encountered hazard needing a mitigation plan from the start, not a novel risk to discover the expensive way a sixth time. Finally, FEATURES research found zero real ecosystem precedent for a full multi-Kotlin-version test matrix at all: KSP and detekt each pin exactly one Kotlin version per release and publish a static compatibility table instead. This milestone's own ambition — a real, tested 3x2 matrix — exceeds standard ecosystem practice. That is a deliberate, informed choice this research surfaces, not a gap being closed to "catch up" to a norm that doesn't exist.

## Key Findings

### Recommended Stack

The three representative Kotlin lines are verified, current-as-of-2026-10-08 values: **1.9.25** (final 1.9.x patch, 2024-07-19), **2.0.21** (final 2.0.x patch, 2024-10-10), and **2.4.20** (latest stable Kotlin release, 2026-09-07 — two patches newer than today's `gradle.properties` pin of `2.4.0`; bumping it is in scope for this milestone). kctfork must be pinned **per leg, not shared**: `0.4.1` pairs with the 1.9.x leg (its own bundled compiler is `1.9.23`, two patches behind the target `1.9.25` — an honest, flagged gap, not an exact match), `0.6.0` pairs with `2.0.21` (exact match), and a kctfork release targeting `2.4.20` exactly (`0.14.0` per one research pass's changelog read — MEDIUM-HIGH confidence, not yet independently byte-verified the way the `0.13.0`<->`2.4.0` pairing was via a real downloaded `.pom`) should be checked before locking it in. No new Gradle version or build-tool capability is needed — the existing `providers.gradleProperty`/`-P`-override mechanism (VERSCFG-01/02) already supports exactly this pattern; the matrix needs new property *names*, not new mechanism.

**Core technologies:**
- Kotlin 1.9.25 / 2.0.21 / 2.4.20 — the three representative matrix legs, verified against official release history, not guessed
- kctfork, pinned per-leg (`0.4.1` / `0.6.0` / likely `0.14.0`) — the single biggest new stack-level change; a shared single kctfork pin cannot drive all three compiler versions
- Existing Gradle property + CI `matrix`-job generation pattern (VERSCFG-01/03), extended to a second, Kotlin-dimension job — reused verbatim, not reinvented

### Expected Features

**Must have (table stakes):**
- 2D CI matrix generation (3 Kotlin x 2 Scala = 6 legs), computed from `gradle.properties`, zero hardcoded version literals — matches the project's own already-established Scala-matrix convention
- Verified, current exact patch versions for the 1.9.x/2.0.x lines, covered by the existing anti-hardcode (VERSCFG-03) guard extended to every new matrix entry
- Per-Kotlin-line kctfork version resolved for the compiler-plugin path's acceptance tests
- Consumer-path version-skew mechanism (CVALID-02's `skewFixture`) extended from 2 to 3 real kotlinc versions
- Each leg scoped to CI's existing `build` task (explicitly NOT `blanket-gate.sh`, which is hand-run-only by its own documented design decision)
- A documented, user-facing compatibility table (`docs/version-configuration.md` or a new `docs/COMPATIBILITY.md`)

**Should have (differentiators):**
- Including the v2.1 KMP `expect`/`actual` JVM-target fixture as one of the representative-construct categories — this surface is the single most version-sensitivity-prone category found
- `kettle doctor` extended to flag an out-of-matrix Kotlin version at apply-time (builds on existing v2.0 tooling)

**Defer (v2.3+):**
- Derived-artifact Kotlin-stdlib-version-independence assertion (an OUTPUT-side forward/backward-compat question, genuinely new scope, not what this milestone's brief asks for)
- Kotlin pre-release/EAP tracking — no ecosystem precedent justifies this
- Testing every Kotlin minor/patch release, non-JVM targets, or crossing the matrix with every delivery-layer plugin (sbt/Mill) — all explicitly out of scope, no corroborating need found

### Architecture Approach

Kettle today has **two independent "which real kotlinc runs" knobs**, kept compatible only by human convention, not by any Gradle-enforced coupling: `kettleKotlinVersion` (drives KGP, the `kotlin-compiler` SPI dependency, and the gradle-plugin's nested `GradleRunner` fixture — four lockstep consumption sites) and kctfork's own transitively-pinned `kotlin-compiler-embeddable` (verified directly from a real downloaded `.pom`: `0.13.0` hard-pins `2.4.0`, completely independent of `-PkotlinVersion`). This milestone's core architectural work is making kctfork's version a second explicit, per-leg-lockstepped property, exactly extending the discipline `gradle.properties`' own VERSCFG-02 comment already states for the first knob.

**Major components:**
1. `kettle-compiler-plugin` (IR path) — the sole location of unresolved, unmeasured risk; depends on a matched kctfork pin AND, per PITFALLS, may need per-Kotlin-major source variants to even compile
2. `kettle-testkit`'s `skewFixture`/`skewFixtureKt19Jar` (consumer path) — already-proven, `JavaExec`-based direct CLI compiler invocation, architecturally immune to kctfork's ceiling; extending it to a third line is routine
3. `.github/workflows/ci.yml`'s `matrix` job + `scripts/blanket-gate.sh` — existing Scala-only 1D matrix/2-leg worktree pattern generalizes cleanly to a 2D Cartesian product / N-leg loop, once the compiler-plugin path's leg count is settled

### Critical Pitfalls

1. **`IrModuleExtractor.kt` already depends on an IR API (KT-68003's `IrFunction.parameters`/`IrParameterKind`) that doesn't exist in Kotlin 1.9.x or 2.0.x** — HIGH confidence the API itself is absent in those lines (confirmed via JetBrains' own 2.2.0 release notes and migration guide); genuinely UNMEASURED whether this actually breaks `kettle-compiler-plugin`'s compile, though the risk is concrete and plausible, not speculative. Avoid by running a real `compileKotlin -PkotlinVersion=1.9.25/2.0.21` first, before any matrix-mechanism code is written.
2. **K1(1.9.x)-vs-K2(2.0.x+) IR-shape divergence is narrowed but not zero** — Kettle's own `IrGenerationExtension`-only hook (not a FIR extension) is a real structural mitigation, but `IrModuleExtractor.kt`'s own in-source comment already flags a fragile seam (`SYNTHESIZED_MEMBER_ORIGIN`) that has historically differed between K1's `Psi2Ir` and K2's `Fir2Ir`. Avoid by running existing IR-shape-sensitive tests (`DataClassIrOriginTest`, `SimpleEnumAcceptanceTest`, etc.) for real against 1.9.x and comparing against 2.0.x/2.4.x.
3. **kctfork's own single-pinned-compiler ceiling blocks naive in-process multi-version testing** — forcing it past its tested range fails with unclean `NoSuchMethodError`/classpath symptoms, not a clean diagnostic, and could be conflated with Pitfall 1's compile breaks during debugging. Avoid by using the mapped kctfork-per-line release, never by forcing a shared pin across majors.
4. **A naive 6-leg Cartesian product multiplies an already-documented Maven Central 429 hazard** — `RETROSPECTIVE.md` records this hitting 5 of 7 v2.0 closing-gate attempts at today's 2-leg matrix; 6 legs, each resolving three genuinely different Kotlin coordinate sets, is a straightforward 3x multiplier of a known, not hypothetical, condition. Avoid via pre-resolved/cached coordinates, staggered leg starts, and this project's own established "narrow" verdict rule for the first several runs.
5. **Picking a stale/arbitrary patch version instead of the current verified latest** — cheap to get right, expensive to silently get wrong (validates a version nobody runs, until someone notices). Resolve exact patches immediately before locking `gradle.properties`, not from memory or an old decision.

## Implications for Roadmap

Based on research, suggested phase structure:

### Phase 1: Ground-Truth Spike (KOTLIN-SPIKE-01)
**Rationale:** All four research passes converge on needing this first; ARCHITECTURE and PITFALLS independently arrived at "spike first" from two different but related angles — does the whole module graph compile under older KGP, and does `kettle-compiler-plugin` specifically compile given its KT-68003 API usage. This matches the project's own established, repeatedly-applied precedent (CSPIKE-01, TSPIKE-01/02, COROUTINES-01, Phase 70).
**Delivers:** A GO/NO-GO/ADJUST-SCOPE verdict covering, concretely and falsifiably:
  (a) does `kettle-compiler-plugin`'s `src/main` actually compile against real Kotlin 1.9.25 and 2.0.21 compiler coordinates (the single highest-value check — run it first, before anything else)
  (b) does kctfork 0.4.1/0.6.0 actually drive `KettlePluginRegistrar` correctly for at least one differential test per line
  (c) does the REST of the module graph (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-gradle-plugin`, etc.) compile cleanly under KGP 1.9.25/2.0.21
  Plus, opportunistically in the same sweep: whether K1(1.9.x)/K2(2.0.x+) IR-shape divergence (Pitfall 2) is observable in existing IR-shape-sensitive tests, and whether forcing kctfork 0.4.1's bundled `1.9.23` up to the target `1.9.25` (same-minor-line, not cross-major) actually works.
**Addresses:** De-risks every P1 feature in FEATURES.md that touches the compiler-plugin path before any of them are built.
**Avoids:** Pitfalls 1, 2, 3, 4, and Anti-Pattern 3 (building CI/gate matrix mechanism before confirming the repo compiles under older Kotlin lines at all).

### Phase 2: Low-Risk Parallel Track — Consumer Path + Matrix Mechanics
**Rationale:** This work does not depend on the spike's verdict — it is independent of whatever the compiler-plugin path resolves to, so it can proceed in parallel with (or immediately after) Phase 1 rather than waiting on it.
**Delivers:** (i) `kettle-testkit`'s `skewFixture` mechanism extended from 2 to 3 real kotlinc versions (routine extension of Phase 24's already-proven mechanism); (ii) `gradle.properties` gains 3 named Kotlin-line keys (mirroring the existing `kettleScalaLtsVersion`/`kettleScalaLatestVersion` precedent, not a CSV list); (iii) `ci.yml` gains a second, Kotlin-dimension `matrix` job, generating a Cartesian product with the existing Scala job exactly as `VERSCFG-03`'s own pattern already establishes; (iv) the anti-hardcode guard extended to cover every new property.
**Uses:** Stack elements — the three verified Kotlin versions, the existing Gradle-property + CI-matrix-job pattern.
**Implements:** Architecture Pattern 1 (Gradle-property-driven leg selection) and Pattern 3 (direct CLI-compiler JavaExec invocation), both already proven in this repo.

### Phase 3: Compiler-Plugin Multi-Version Support (gated on Phase 1's verdict)
**Rationale:** This is where the spike's findings determine actual scope. If Pitfall 1 confirms a real compile break, this phase implements per-Kotlin-major source variants behind `IrModuleExtractor`'s existing internal seam (not a full rewrite) and wires the per-leg kctfork mapping into `kettle-compiler-plugin/build.gradle.kts`. If the spike instead finds the old API still resolves on all three lines (less likely given 2.4.0 is past the stated removal window, but must be confirmed not assumed), this phase is much smaller — kctfork pinning only, no source-variant work.
**Delivers:** A compiler-plugin path that compiles and runs its differential/acceptance test suite against all three (or a disclosed, honest subset of) target Kotlin lines.
**Avoids:** Pitfalls 1, 2, 3, 4 directly; Anti-Pattern 1 (assuming `-PkotlinVersion` alone is sufficient) and Anti-Pattern 2 (forcing kctfork across a major line it was never built against).

### Phase 4: CI/Gate Matrix Finalization + 429 Mitigation
**Rationale:** Once Phase 3 settles the real leg count/shape for the compiler-plugin path, the full 2D CI matrix and `scripts/blanket-gate.sh`'s N-leg generalization (today's hardcoded `lts`/`latest` pair does not scale to 6 without a structural rewrite) can be finalized and wired end-to-end.
**Delivers:** A working 6-leg (or disclosed-partial) CI matrix and local gate script, plus the documented compatibility table.
**Avoids:** Pitfall 5 (Maven Central 429 at 6-leg scale) — designed in from the start via pre-resolved/cached coordinates, staggered leg starts, and the project's own established "narrow" verdict rule for early runs, not retrofitted after a first failure; Pitfall 6 (stale patch version).

### Phase 5 (optional follow-up, not v2.2 core): Tooling Differentiators
**Rationale:** Nice-to-have, not required for the milestone's literal target features.
**Delivers:** `kettle doctor` out-of-matrix version warning; curated per-construct-category fixture tagging in CI output for faster failure triage.

### Phase Ordering Rationale

- The spike must come first because it resolves a genuinely open, falsifiable question (does the plugin even compile) that changes the shape of every subsequent phase — this is not a "be careful" gesture but a concrete, named, previously-validated project discipline.
- The consumer-path/matrix-mechanics track is sequenced in parallel because research found it architecturally decoupled from the compiler-plugin path's risk entirely (confirmed via `checkFrontendPurity`'s own denylist forbidding `kotlin-compiler`/`kctfork` on the metadata-frontend's classpaths).
- The compiler-plugin phase is explicitly gated on the spike, not estimated in advance, because its actual scope (kctfork-pinning only, vs. kctfork-pinning + per-major source variants) is unknown until Pitfall 1 is measured.
- CI/gate finalization comes last because it depends on a settled leg count/shape from the compiler-plugin phase, and because the 429 hazard is a known quantity best designed against with the real leg shape in hand, not guessed at.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 3 (compiler-plugin multi-version support):** Needs research into KT-68003's old/new parameter-API coexistence window, the exact shape of a per-Kotlin-major source-set seam, and K1/K2 declaration-origin divergence patterns — sparse, compiler-internals-level documentation; largely unmeasured until the spike runs.
- **Phase 4 (429 mitigation at 6-leg scale):** The exact GitHub Actions concurrent-job quota for the account/org tier is unconfirmed (LOW-MEDIUM confidence per STACK research) and worth a quick research-phase check before designing the staggering/caching mechanism.

Phases with standard patterns (skip research-phase):
- **Phase 1 (spike):** Mechanically well-understood — run real `compileKotlin`/test invocations; no new research needed, only measurement.
- **Phase 2 (consumer path + matrix mechanics):** Directly mirrors this repo's own existing, well-documented Scala-matrix and `skewFixture` patterns (Phase 24, VERSCFG-01/03) — extend verbatim, no new pattern to research.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM-HIGH | Version numbers HIGH via official Kotlin release-history sources; the kctfork-per-leg requirement itself is MEDIUM — reasoned from kctfork's own changelog/README, not yet measured against a live Kettle build; the `2.4.20`<->kctfork `0.14.0` pairing is MEDIUM-HIGH (WebFetch-summarized changelog, not a byte-level diff) |
| Features | MEDIUM-HIGH | Grounded directly in Kettle's own repo architecture (`gradle.properties`, `ci.yml`, `docs/version-configuration.md`, the real `skewFixtureKt19Jar` mechanism); ecosystem-precedent claims (KSP/detekt have no multi-version matrix) are MEDIUM, cross-checked against live docs pages |
| Architecture | HIGH for mechanism/integration points (verified by reading real build files plus a real downloaded `.pom` off disk, confirming the exact `0.13.0`<->`2.4.0` kctfork pairing byte-for-byte); MEDIUM for the broader kctfork-release-to-Kotlin-version table (WebFetch against GitHub releases, only one data point independently cross-verified); LOW/explicitly flagged for whether forcing the `1.9.23`->`1.9.25` patch inside kctfork `0.4.1` actually works — unmeasured, exactly what the spike must close |
| Pitfalls | HIGH on the single most important finding (`IrModuleExtractor.kt`'s KT-68003 usage, verified against Kettle's own source plus official JetBrains migration-guide/release-note timing); MEDIUM on K1/K2 IR-shape divergence beyond what Kettle's code already self-flags (no ground-truth spike has run yet); HIGH on the Maven Central 429 CI-cost risk (first-party evidence, `RETROSPECTIVE.md`, not hypothetical) |

**Overall confidence:** MEDIUM-HIGH — the mechanism-level findings (kctfork's version ceiling, the consumer path's low risk, the 429 hazard) are convergent and well-evidenced across all four independent research passes. The one load-bearing fact that remains genuinely unmeasured — whether `kettle-compiler-plugin` actually fails to compile against Kotlin 1.9.x/2.0.x as PITFALLS found plausible — is HIGH confidence on the API's absence but UNMEASURED on the actual compile outcome, and is exactly what Phase 1's spike exists to resolve before any downstream design commits.

### Gaps to Address

- **Does `kettle-compiler-plugin`'s `src/main` actually fail to compile against Kotlin 1.9.25/2.0.21?** PITFALLS research found this highly plausible (the KT-68003 API doesn't exist in those lines) but did not run a real compile. Resolve via Phase 1's spike, first command run.
- **Does forcing kctfork `0.4.1`'s bundled `kotlin-compiler-embeddable:1.9.23` up to the target `1.9.25` (same minor line) actually work cleanly, or must the `1.9.x` leg honestly disclose `1.9.23` coverage instead?** Unmeasured; resolve in Phase 1's spike (a same-minor-line force is a much smaller risk than the cross-major force the project's own docs already warn against, but still unverified).
- **Is there a kctfork release that exactly targets `2.4.20`** (the newer patch this milestone proposes bumping to), beyond the WebFetch-summarized `0.14.0` claim? Worth a direct CHANGELOG/`.pom` read (the same rigor ARCHITECTURE research applied to the `0.13.0`<->`2.4.0` pairing) before locking it into `gradle.properties`/the version catalog.
- **Does K1(1.9.x)/K2(2.0.x+) IR-shape divergence actually manifest in Kettle's existing IR-shape-sensitive tests** (`DataClassIrOriginTest` and similar)? Plausible and narrowed by Kettle's `IrGenerationExtension`-only hook, but unmeasured — resolve in Phase 1's spike alongside the compile check.
- **GitHub Actions concurrent-job quota for the account/org tier at 6 simultaneous jobs** — LOW-MEDIUM confidence, account-tier-specific, not checked in this research pass. Confirm before finalizing Phase 4's CI design.
- **Real frequency of Maven Central 429s at genuine 6-leg scale** (vs. today's measured 2-leg frequency) — known hazard, unmeasured at the new scale. The spike phase should capture an early signal; Phase 4 should design against a measured, not guessed, frequency.

## Sources

### Primary (HIGH confidence)
- Direct repo-source reads: `gradle.properties`, `gradle/libs.versions.toml`, `settings.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/{KettlePluginRegistrar,KettleIrGenerationExtension,ir/IrModuleExtractor}.kt`, `kettle-testkit/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `.github/workflows/ci.yml`, `scripts/blanket-gate.sh`, `docs/version-configuration.md`, `.planning/RETROSPECTIVE.md`, `.planning/PROJECT.md`
- A real downloaded `dev.zacsweers.kctfork:core:0.13.0` `.pom` from this repo's own Gradle cache — confirms the hard transitive pin on `kotlin-compiler-embeddable:2.4.0`/`kotlin-stdlib:2.4.0` byte-for-byte
- `kotlinlang.org/docs/releases.html` + `github.com/JetBrains/kotlin/releases` — confirmed exact final patches for the 1.9.x/2.0.x lines and the current latest stable (`2.4.20`)
- JetBrains official compiler-plugin stability statement (`docs/compiler-plugins/basics.md`): "no stable API for compiler plugins is available... no guarantee that a compiler plugin built against one version of the compiler will work with another version"

### Secondary (MEDIUM confidence)
- `github.com/zacsweers/kotlin-compile-testing` CHANGELOG (WebFetch-summarized, not byte-diffed) — kctfork `0.4.1`<->Kotlin `1.9.23`, `0.6.0`<->`2.0.21`, `0.10.0` dropping Kotlin 1.x support, `0.14.0`<->`2.4.20`
- Kotlin's "New IR parameter API" migration guide + 2.2.0 release notes (mirrored copies) — KT-68003 timing, old-API removal window "around Kotlin 2.2.20 or 2.3"
- detekt's published Compatibility Table and KSP's version-coordinate scheme — ecosystem-precedent comparison (neither project attempts a real multi-version matrix)

### Tertiary (LOW confidence, needs validation)
- Whether K1 frontend compile-time overhead genuinely differs from K2's in practice for this codebase — training-data-level claim, not measured here
- GitHub Actions concurrent-job quota at the account's actual tier — not checked
- Whether the `1.9.23`->`1.9.25` same-minor-line dependency force inside kctfork `0.4.1` actually works — explicitly unmeasured, the spike's job to close

---
*Research completed: 2026-10-08*
*Ready for roadmap: yes*
