# Feature Research

**Domain:** Multi-Kotlin-version CI test matrix for a Kotlin→Scala-3-TASTY compiler-plugin project (Kettle v2.2)
**Researched:** 2026-10-08
**Confidence:** MEDIUM-HIGH (grounded directly in Kettle's own repo architecture — `gradle.properties`,
`.github/workflows/ci.yml`, `docs/version-configuration.md`, `kettle-testkit`'s existing CVALID-02 skew
mechanism — cross-checked against real, citable ecosystem precedent: KSP's own README/versioning scheme,
detekt's published compatibility policy, and kctfork's own README)

## Feature Landscape

### Table Stakes (Users/Maintainers Expect These)

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| 2D CI matrix generation (3 Kotlin lines × 2 Scala legs = 6 jobs), computed from `gradle.properties`, zero hardcoded version literals | Matches the project's own already-established, zero-hardcode Scala-matrix convention (VERSCFG-01/03: a dedicated `matrix:` job reads `gradle.properties` and emits JSON for `fromJson(...)` in the `build` job's `strategy.matrix`). A Kotlin matrix built any other way (e.g. hand-maintained YAML) would be inconsistent with the project's own stated rule ("gradle.properties is the single source of truth for every Kotlin/Scala version in this repo") | LOW-MEDIUM | Today `gradle.properties` carries one `kettleKotlinVersion` scalar. This needs to become a genuine list (e.g. `kettleKotlinVersions=1.9.25,2.0.21,2.4.0`) with the existing single `kettleKotlinVersion` kept as the default single-version override for everyday local builds. The matrix-generation job's shell script needs to emit the Cartesian product (`include:` list of `{kotlin, scala}` pairs), not just two independent lists — GitHub Actions does not cross two `matrix:` arrays automatically into all 6 pairs when generated dynamically via `include` unless built explicitly. |
| Current, verified exact patch versions pinned for the `1.9.x` and `2.0.x` lines (not guessed), same anti-hardcode discipline as today | The project's own VERSCFG-03 CI step already fails the build if a Kotlin/Scala version literal leaks outside `gradle.properties` — extending the matrix without extending that guard to cover every new list entry would be a regression of an existing, explicit guarantee | LOW | `1.9.25` is already pinned and proven in-repo (`kettle-testkit`'s `skewFixtureKt19Jar`, CVALID-02, Phase 24). Kotlin 1.9.x and 2.0.x are both now end-of-life lines (confirmed via kotlinlang.org release history: `1.9.25` final 1.9.x patch, `2.0.21` final 2.0.x patch) — fine for this milestone's "representative line" framing, but worth flagging explicitly in docs as deliberately-pinned historical lines, not "currently maintained" in JetBrains' own support sense. |
| Per-Kotlin-line **kctfork** version pinned alongside each Kotlin line (compiler-plugin path only) | `kettle-compiler-plugin`'s acceptance tests run `kctfork` (`dev.zacsweers.kctfork:core`) in-process. kctfork's own README is explicit and absolute: *"Because the internal APIs of the Kotlin compiler often change between versions, we can only support one `kotlin-compiler-embeddable` version at a time."* This is NOT a hypothetical risk — `docs/version-configuration.md` already documents this exact ceiling for the single-pin case today ("A Kotlin version bump therefore usually needs a matching kctfork bump in `gradle/libs.versions.toml` alongside it.") | HIGH | This is the single biggest new engineering surface in the whole milestone. A 3-line Kotlin matrix most likely needs 3 *different* kctfork coordinates (one matched to 1.9.x, one to 2.0.x, one to 2.4.x), not one kctfork version spanning the range — i.e. `gradle/libs.versions.toml`'s `kctfork` entry becomes matrix-indexed, extending VERSCFG-02's existing "four consumption sites must stay in lockstep" rule into a fifth, per-leg-selected one. Verify kctfork's actual published version history against each target Kotlin line before locking the roadmap (a STACK-research, not FEATURES-research, follow-up). |
| Each leg runs the SAME scope CI already runs today per Scala leg (`./gradlew build --continue -PscalaTestVersion=X -PkotlinVersion=Y` + the two scala-cli showcase runs) — **not** the hand-run-only `blanket-gate.sh` | `blanket-gate.sh`'s own header is explicit: "HAND-RUN ONLY: this is not a Gradle task and is not wired into CI (both were considered and rejected — see 44-CONTEXT.md's own 'Orchestration/automation level' decision)." Re-opening that decision to force 6× the heavier `--rerun-tasks` ritual into CI would contradict an already-made, written project decision, not merely be "more thorough" | LOW | This is the cheapest, most mechanically-reusable part of the whole milestone: CI's `build` job today is already parameterized per Scala leg; adding `-PkotlinVersion=${{ matrix.kotlin-version }}` to the SAME existing step, now driven by a 2D matrix instead of a 1D one, is close to zero new task-graph work. |
| Consumer-path version-skew mechanism (CVALID-02's `skewFixtureKt19Jar`: a REAL second `kotlin-compiler-embeddable` resolved as a Gradle configuration, invoked out-of-process via `JavaExec`, producing a `.class`+`@Metadata` jar) extended from 2 real kotlinc versions to 3 | Already shipped, proven mechanism (Phase 24, v1.2) for exactly this concern on the consumer-side (`kettle-metadata-frontend`/`kettle-consumer`) path — critically, this path is architecturally IMMUNE to kctfork's in-process ceiling, because it never loads the Kotlin compiler in-process at all; it only reads the `.class`+`@Metadata` output that a separately-invoked real `kotlinc` produced | LOW | The consumer path can cover the FULL 3-line matrix cheaply and safely even where the compiler-plugin path cannot — this is the part of the milestone most likely to come in exactly as scoped, since it is additive to code that already exists and already passed its own real-measurement bar. |
| A documented, user-facing minimum/representative-supported-Kotlin-version table (e.g. in `docs/version-configuration.md`, which already exists and already half-covers this topic, or a new `docs/COMPATIBILITY.md`) | Real, citable precedent: detekt publishes a public [Compatibility Table](https://detekt.dev/docs/introduction/compatibility) pairing every detekt release with the exact Kotlin/Gradle/AGP/JDK versions it was built and tested against, explicitly telling users to "align your tool versions with the one listed." Kettle's own documentation culture (every milestone updates `docs/` as a deliverable — v1.6's DOCS-01..05, `docs/version-configuration.md` itself) makes this a natural, expected deliverable, not an add-on | LOW | Content is nearly free once the matrix is green — it is substantially a restatement of what CI already proves, in table form, in the file that already exists for this exact purpose. |

### Differentiators (Beyond What Comparable Projects Do)

| Feature | Value Proposition | Complexity | Notes |
|---------|--------------------|------------|-------|
| Asserting the DERIVED ARTIFACT's own Kotlin-stdlib-version independence (does a Kettle-derived TASTY/bridge reference any API surface that only exists in a specific Kotlin stdlib release, independent of which kotlinc built the input jar?) | No real-world compiler-plugin project reviewed (KSP, detekt, kctfork) publishes this as a claim — it would be a genuinely new, stronger guarantee than "Kettle's own build+test suite stays green across versions." Directly relevant because Kettle's derived artifacts are CONSUMED by a downstream Scala build that may pin its own, independent `kotlin-stdlib` version on the runtime classpath | HIGH | This is a materially different question from CVALID-02 (which proves "Kettle correctly reads input built by different kotlinc versions," an INPUT-side property) — it is an OUTPUT-side forward/backward-compat question with no existing mechanism to extend. Flag as explicitly OUT of this milestone's literal goal ("Kettle actually works across real Kotlin compiler releases") unless the user wants to broaden scope; a good "open question for the next milestone" candidate, not a v2.2 requirement. |
| `kettle doctor` (already shipped, v2.0 DOCTOR-01) extended to flag "this project's Kotlin version is outside Kettle's tested matrix" at apply-time | Builds on existing, already-delivered tooling-ergonomics investment (Phase 57-58). No comparable project reviewed does *runtime* self-diagnosis of version support — KSP/detekt only publish a static table and let the build fail opaquely (per detekt's own admission: "backward compatibility when possible, although that's not always trivial") | MEDIUM | Depends on the compatibility table (table stakes item above) existing as structured data `kettle doctor` can read, not just prose — a genuine differentiator but not required to satisfy the milestone's literal target features. |
| Including the KMP `expect`/`actual` JVM-target surface (v2.1's newest capability) as one of the "one fixture per major construct category" representative set | v2.1's own research found KMP expect/actual resolution mechanics are sensitive to exactly which kotlinc version is used (e.g., whether `FunctionDefaultParametersActualizer` backfills a given default value) — this is the single construct category in the whole fidelity surface MOST likely to regress silently across a Kotlin-version matrix, making it a disproportionately high-value inclusion relative to its complexity | LOW (fixtures already exist from v2.1; mostly reuse) | Not strictly "new," but worth calling out explicitly as a differentiator over a naive "data class + sealed + generics only" representative set — the milestone context's own suggested category list already includes it. |

### Anti-Features (Explicitly Out of Scope)

| Feature | Why It Seems Appealing | Why Problematic | Alternative |
|---------|--------------------------|------------------|-------------|
| Testing every Kotlin minor/patch release (e.g. all of `2.4.0`, `2.4.1`, `2.4.2`, …) | Feels more "thorough" / exhaustive | No real precedent found anywhere in the ecosystem for this — KSP and detekt don't even attempt a MATRIX at all; they pin exactly ONE Kotlin version per their own release and publish a compat table. Kettle's user-confirmed 3-line scope already exceeds typical ecosystem ambition; going further multiplies CI cost with no corroborating industry practice to justify it | 3 representative lines only (`1.9.x`, `2.0.x`, `2.4.x`), as already user-confirmed |
| Kotlin/JS or Kotlin/Native toolchain legs in the matrix | "Complete" Kotlin version coverage might seem to imply all targets | Kettle is JVM-only by repeatedly-reaffirmed, written project scope (reversed only once, deliberately and narrowly, for KMP's JVM `actual` target in v2.1 — never for non-JVM compilation targets themselves) | Stay JVM-only; the Kotlin version axis is orthogonal to target platform and should stay that way |
| Crossing the Kotlin-version matrix with every build-tool delivery layer (Gradle/sbt/Mill/scala-cli-redirect) too | Would seem like "full" coverage of every dimension Kettle supports | Combinatorial explosion (3 Kotlin × 2 Scala × 4 delivery layers = 24 legs) for no clear NEW engine-correctness signal — the delivery-layer adapters (`kettle-sbt-plugin`, `kettle-mill-plugin`) don't touch Kotlin-version-sensitive code paths at all; they consume the same `kettle-consumer-support` headless contract regardless of which kotlinc built the input | Keep the Kotlin×Scala matrix inside the existing Gradle-only CI job (exactly where both existing matrices already live); leave build-tool-layer validation at its current, already-proven single-Kotlin-pin bar |
| Running the full hand-run-only `blanket-gate.sh` (`--rerun-tasks`, 8 module commands + root `check`) across all 6 legs | Would feel like the "real," complete gate, not a lighter CI proxy | Contradicts `blanket-gate.sh`'s own documented design decision ("not wired into CI... both were considered and rejected") and multiplies an already-expensive manual ritual sixfold for marginal signal beyond what CI's lighter `build` task already provides | 6-leg matrix runs CI's existing `build` scope; `blanket-gate.sh` stays single-Kotlin-version, hand-run, milestone-end-only, unchanged |
| Exhaustive pre-release/EAP/RC/beta Kotlin compiler testing | Might catch regressions before they ship | No stable-release precedent found for this in any project reviewed; EAP compilers also routinely break `@ExperimentalCompilerApi` SPIs kctfork depends on, which would make the compiler-plugin leg's own kctfork-pinning problem (see table stakes) strictly worse with no corresponding user benefit today | 3 stable, released lines only |
| Re-validating the FULL `examples/consumer-showcase`/`arrow-showcase` real-library sweep (Arrow, http4k, kotlinx-datetime, OkHttp, 5 KMP libraries) on every one of the 6 legs | Would feel like the strongest possible proof per leg | Redundant — those real-library sweeps already validated the GENERAL mechanism once (v1.4/v1.5/v2.1); the version matrix's job is catching version-specific REGRESSIONS, which a smaller, curated per-construct-category fixture set (data class, sealed hierarchy, generics, suspend fn, value class, expect/actual) does just as well at a fraction of the wall-clock cost | A curated representative fixture subset, reusing `kettle-testkit`'s existing per-construct test fixtures and `examples/*-showcase` projects rather than re-deriving every real published library from scratch per leg |

## Feature Dependencies

```
2D CI matrix generation (table stakes)
    └──requires──> gradle.properties carries a genuine LIST of Kotlin versions
                       └──requires──> VERSCFG-03 anti-hardcode guard extended to validate every list entry

Compiler-plugin path per-leg correctness
    └──requires──> a matching kctfork version pinned PER Kotlin line
                       └──requires──> gradle/libs.versions.toml's kctfork entry becomes matrix-indexed
                                          (a NEW coupling -- did not exist when only one Kotlin version existed)

Consumer-path per-leg correctness
    └──reuses (unchanged in kind)──> CVALID-02's existing JavaExec-based out-of-process compilation mechanism
                                          (already proven for 2 versions; this is a parameter-count change, not
                                          a new mechanism)

Curated representative fixture set (data class / sealed / generics / suspend fn / value class / expect-actual)
    ──enhances──> base matrix plumbing (table stakes)
                       (NOT a hard prerequisite -- the matrix could run with ZERO new fixtures, reusing CI's
                       existing `build` task scope, which already exercises every construct via kettle-testkit's
                       current suite; curated fixtures make "full representative" legible/traceable PER
                       CONSTRUCT CATEGORY per leg, not a blocking dependency)

Documented min-version-policy / compatibility table
    ──enhances──> the whole matrix (communicates it to users)
                       (no code dependency -- can be written once the real legs are green)

`kettle doctor` runtime version-check (differentiator)
    └──requires──> the compatibility table existing as structured data, not just prose
```

### Dependency Notes

- **Compiler-plugin path requires a per-leg kctfork pin:** this is the dependency most likely to drive roadmap
  phase ordering — it should be investigated and locked (a GO/NO-GO/ADJUST-SCOPE spike, in this project's own
  established style, e.g. CSPIKE-01/TSPIKE-01/COROUTINES-01 precedent) BEFORE committing to "3 full Kotlin
  lines × 2 Scala legs, both paths, no exceptions" as a hard milestone bar. If no single kctfork release
  supports, say, both `1.9.25` and `2.0.21` cleanly, the compiler-plugin leg of the matrix may need to be
  explicitly scoped down or handled differently from the consumer-path leg, which has no such constraint.
- **Consumer-path reuses CVALID-02 unchanged in kind:** this is the lowest-risk, most "just extend it" part of
  the milestone — treat it as the anchor/reference implementation for how the other two Kotlin lines get
  wired in, since it is architecturally immune to the in-process-SPI ceiling that constrains the
  compiler-plugin path.
- **Curated fixtures enhance rather than block:** do not let fixture curation become a prerequisite that delays
  shipping the matrix plumbing itself — the base CI mechanism (table stakes) and the representative-fixture
  legibility work (nice-to-have framing) can and should be sequenced as separate, independently shippable
  phases, matching this project's own consistent pattern of separating infrastructure phases from
  construct-specific validation phases (e.g. v1.4 Phase 35's Scala-bump-as-its-own-phase precedent).

## MVP Definition

### Launch With (v2.2 core scope)

- [ ] 2D CI matrix generation (3 Kotlin × 2 Scala = 6 legs), built by extending the existing VERSCFG-01/03
      generation pattern to a Cartesian product — essential because it is the literal target feature named in
      the milestone brief
- [ ] Exact, verified current patch versions for the `1.9.x`/`2.0.x` lines pinned in `gradle.properties`,
      covered by the existing anti-hardcode guard extended to every matrix entry — essential, the brief
      explicitly calls out "not guessed"
- [ ] Per-Kotlin-line kctfork version resolved for the compiler-plugin path's acceptance tests — essential;
      without it the compiler-plugin leg of the matrix will fail with opaque classpath/`NoSuchMethodError`
      symptoms exactly as `docs/version-configuration.md` already warns
- [ ] Consumer-path version-skew mechanism (CVALID-02) extended from 2 to 3 real kotlinc versions — essential,
      lowest-risk path to real coverage
- [ ] Each leg runs CI's existing `build` task scope (not `blanket-gate.sh`) — essential to avoid an
      unbounded wall-clock blowup, which the milestone brief itself names as a concern
- [ ] A documented compatibility table (in `docs/version-configuration.md` or a new `docs/COMPATIBILITY.md`) —
      essential as the user-facing half of the deliverable, not just an internal CI artifact

### Add After Validation (v2.2.x / near-term follow-up)

- [ ] `kettle doctor` extended to flag an out-of-matrix Kotlin version at apply-time — trigger: once the
      compatibility table exists as structured data and real users report confusing failures outside the
      tested matrix
- [ ] Explicit per-construct-category fixture tagging/labeling in CI output (so a leg failure immediately
      names which construct category regressed, not just "build failed") — trigger: if triaging 6-leg
      failures from the generic `build` task's existing output proves slow in practice

### Future Consideration (v2.3+)

- [ ] Derived-artifact Kotlin-stdlib-version independence assertion (output-side forward/backward
      compatibility, independent of which kotlinc built the input) — defer: this is a genuinely new,
      unscoped research question with no existing mechanism to extend, and is NOT what the milestone brief
      asks for ("Kettle's own build+derivation step succeeds and its existing test suite stays green" is the
      stated bar)
- [ ] Kotlin pre-release/EAP tracking — defer until a concrete, named user need arises; no ecosystem precedent
      (KSP, detekt, kctfork) justifies doing this routinely

## Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|----------------------|----------|
| 2D CI matrix generation | HIGH | MEDIUM | P1 |
| Verified exact patch-version pins (1.9.x/2.0.x) | HIGH | LOW | P1 |
| Per-Kotlin-line kctfork pinning | HIGH | HIGH | P1 |
| Consumer-path skew mechanism extended to 3 versions | HIGH | LOW | P1 |
| Each leg scoped to CI's existing `build` task (not blanket-gate.sh) | HIGH | LOW | P1 |
| Documented compatibility table in `docs/` | MEDIUM | LOW | P1 |
| Curated representative fixture set per construct category | MEDIUM | LOW-MEDIUM | P2 |
| `kettle doctor` out-of-matrix version warning | MEDIUM | MEDIUM | P3 |
| Derived-artifact stdlib-version-independence assertion | LOW (not asked for) | HIGH | P3 (future milestone) |

**Priority key:**
- P1: Must have — directly named in the milestone brief's "Target features"
- P2: Should have — makes the P1 deliverable legible and well-organized, low incremental cost
- P3: Nice to have / explicitly deferred — genuinely new scope beyond this milestone's stated goal

## Comparable-Project Feature Analysis

No direct "competitor" exists (Kettle's Kotlin→Scala-3-TASTY space is novel), so this compares against the
closest real analogues: other Kotlin-compiler-ecosystem tools that face the exact same
"Kotlin-compiler-internal-API-instability" constraint.

| Concern | KSP (Google) | detekt | Kettle's v2.2 approach |
|---------|---------------|--------|--------------------------|
| Multi-Kotlin-version CI test matrix | **None** — pins exactly one Kotlin version per release, versions its own artifact in lockstep (e.g. `2.1.0-1.0.29` embeds the exact Kotlin version in the coordinate itself) | **None** — pins exactly one Kotlin version per release; publishes a static [compatibility table](https://detekt.dev/docs/introduction/compatibility) instead of testing a range | Real 3-line matrix (`1.9.x`/`2.0.x`/`2.4.x`) × 2 Scala legs — more ambitious than either reviewed precedent |
| Compatibility communication | Version string itself IS the compatibility declaration | Public compatibility table; explicit "align your tool versions with the one listed" guidance; admits backward-compat is "attempted... not always trivial" | Planned `docs/version-configuration.md`/`COMPATIBILITY.md` table — same spirit as detekt, but backed by a real tested matrix rather than a single-pin "best effort" |
| In-process compiler-API coupling | Same root constraint ("internal APIs of the Kotlin compiler often change between versions") — this is WHY KSP doesn't attempt a matrix at all | N/A in the same acute form (detekt's own plugin architecture is less tightly IR-coupled) | Same kctfork ceiling, confirmed directly from kctfork's own README; Kettle's compiler-plugin path inherits exactly the constraint that makes KSP's own one-version-per-release model the ecosystem norm |

**Implication:** Kettle's user-confirmed 3-line matrix is **more ambitious than standard ecosystem practice**,
not a catch-up to some existing norm. This is not a reason to abandon it (Kettle's architecture is
sufficiently different — it is not itself distributed as a build-time compiler plugin consumers install per
Kotlin version the way KSP/detekt are, so the "pin one version forever" escape hatch those projects use isn't
available in the same way) — but it does mean there is no off-the-shelf playbook to copy wholesale, and the
kctfork-pinning risk (table stakes item above) deserves a real spike before the roadmap locks phase scope.

## Sources

- `/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/PROJECT.md` (VERSCFG-01..04, CVALID-01/02 history;
  Current Milestone v2.2 brief)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/gradle.properties` (VERSCFG-01/02 comments)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/.github/workflows/ci.yml` (existing Scala-matrix generation job,
  anti-hardcode guard step, per-leg build/showcase steps)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/docs/version-configuration.md` (explicit kctfork
  one-version-at-a-time ceiling, already documented in-repo)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/scripts/blanket-gate.sh` (HAND-RUN ONLY design decision)
- `/Users/bartlomiejkozak/IdeaProjects/kettle/kettle-testkit/build.gradle.kts` (CVALID-02's real
  `skewFixtureKt19Jar`/`JavaExec`-based out-of-process second-kotlinc mechanism, lines ~385-483)
- [detekt Compatibility Table](https://detekt.dev/docs/introduction/compatibility) — MEDIUM confidence
  (WebFetch-verified against live docs page), one-Kotlin-version-per-release policy, explicit
  backward-compat-is-best-effort admission
- [ZacSweers/kotlin-compile-testing (kctfork) README](https://github.com/ZacSweers/kotlin-compile-testing) —
  HIGH confidence (WebFetch-verified direct quote): "Because the internal APIs of the Kotlin compiler often
  change between versions, we can only support one `kotlin-compiler-embeddable` version at a time."
- [Kotlin release history, kotlinlang.org](https://kotlinlang.org/docs/releases.html) — MEDIUM confidence
  (WebSearch, cross-referenced): `1.9.25` final 1.9.x patch (2024-07-19), `2.0.21` final 2.0.x patch
  (2024-10-10), both lines now EOL in JetBrains' own support sense
- KSP (`google/ksp`) release-notes pattern (`<kotlin-version>-<ksp-version>` coordinate scheme) — MEDIUM
  confidence (WebSearch, partially corroborated; exact version-to-version mapping not independently fetched)

---
*Feature research for: Kettle v2.2 Kotlin Version Matrix milestone*
*Researched: 2026-10-08*
