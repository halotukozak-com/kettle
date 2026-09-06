# Phase 19: Consumer-Side Feasibility Spike - Context

**Gathered:** 2026-09-04
**Status:** Ready for planning

> Decisions below were made autonomously (standing autonomy grant + Auto Mode). Phase 19 is a
> measurement + prototype spike whose architecture was already resolved by `.planning/research/`;
> the gray areas are scoping calls Claude owns, not user-vision questions. Each call is logged so
> the planner and researcher can act without re-asking.

<domain>
## Phase Boundary

This phase delivers **no shippable consumer-side feature and near-zero production code**. It is the
v1.2 analogue of v1.1's Phase 11 Row-27 spike. It produces:

1. **A written go / adjust-scope / no-go verdict** (`19-SPIKE-VERDICT.md`) for consumer-side TASTY
   generation, concrete enough that Phase 20's planner can build `kettle-metadata-frontend` from it
   without re-measuring.
2. **Blocker A resolved by measurement** — a hand-built **derived jar** (a plain-kotlinc toy's
   `.class` files patched with a matching `TASTY` attribute + generated `.tasty` + backing classes)
   resolves and **rung-3 executes** through a new `ConsumerJarOracle` harness on **both** Scala 3
   matrix legs (3.3.8 LTS + 3.8.4); a deliberately mismatched TASTY UUID produces the loud dotty
   error; the newest leg is checked for any standalone-`.tasty` classpath mode.
3. **Blocker B resolved by measurement** — a permanent `MetadataVersionGroundTruthTest` pinning
   `kotlin-metadata-jvm` `readStrict` vs `readLenient` behavior across a kotlinc-version-skew matrix
   (older / pinned 2.4.0 / synthetic too-new) + a `@Metadata`-stripped class.
4. **Three audits** feeding the verdict: a field-by-field walk of `KotlinDecls.kt` (each field:
   full / partial / needs-v1.2-fallback from `@Metadata` + ASM); the metadata-vs-bytecode
   source-of-truth matrix; the `kettle-tasty-emitter/.../classfile/` pure-`bytes→bytes` vs
   filesystem-orchestrator classification.
5. **Module topology settled** — `kettle-metadata-frontend` scaffolded with a working
   `checkFrontendPurity` task, `kotlin-metadata` + `asm` added to `kettle-model`'s
   `forbiddenModelArtifacts` denylist as a tripwire, `ConsumerJarOracle` living in `kettle-testkit`
   with a `dev.kettle`-free toy fixture build.

**Out of this phase:** any real `@Metadata` → `KModule` extraction logic; any change to
`kettle-mapper` / `kettle-tasty-emitter` beyond adding new *callers*; the real derived-jar
assembler as a production class (the spike hand-builds ONE derived jar, via a throwaway test
helper is fine); the Gradle artifact transform; anything construct-specific (Phases 20-24).
A "no-go / adjust-scope" verdict reshapes the milestone before any Phase 20 work begins.
</domain>

<decisions>
## Implementation Decisions

### Toy fixture library (for the derived-jar + ConsumerJarOracle proof)
- **Hand-written minimal Kotlin toy**, NOT a slice of a real published library. A real-library pass
  is Phase 24's job (Arrow) against a stable pipeline — the spike needs a controlled, deterministic
  2-class shape.
- Two classes minimum: one plain class with a field/method (e.g. `Point(val x: Int, val y: Int)`)
  and one generic class (`Box<T>(val value: T)`) — enough to exercise a non-trivial `.tasty` and a
  runtime-backing case (the generic/plain-accessor path).
- Built by **plain `kotlinc`** in a fixture source set with **no `dev.kettle` dependency** — the
  fixture's build is grep-asserted free of `dev.kettle` (carries the v1.1 "every acceptance fixture
  built by plain kotlinc" rule into v1.2).
- Lives under `kettle-testkit` test fixtures (co-located with `ConsumerJarOracle`).

### Version-skew matrix (Blocker B / `MetadataVersionGroundTruthTest`)
- Three metadata-version points, all against the **same toy source**:
  1. **Older** — compiled by the earliest kotlinc whose `@Metadata` the pinned `kotlin-metadata-jvm`
     `2.4.0` still reads cleanly (target a 2.0.x-era metadata version; exact kotlinc chosen by the
     researcher against what the build toolchain can run).
  2. **Pinned** — the toy's normal build (kotlinc matching Kettle's current pin).
  3. **Synthetic too-new** — ASM-patch the `mv` (metadata-version) array in the `@Metadata`
     annotation of point 2's `.class` to `reader-ceiling + 1`. No real future kotlinc needed.
- Plus a **`@Metadata`-stripped** class (ASM-remove the annotation) → must be *detected and refused
  with a clear message*, not silently skipped.
- Pinned expectations: too-new reads **leniently** with **exactly one** module-level diagnostic and
  **never aborts**; a lenient read that itself throws → a **located refusal**; stripped → refusal.
- This test is **permanent** (ships, runs in CI) — it is the ground-truth tripwire, not spike
  scaffolding.

### Verdict document
- Path: `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`
  (mirrors `11-ROW-27-VERDICT.md`).
- Must contain, each as a resolved answer with evidence: Blocker A mechanism (derived-jar packaging
  + invented-coordinate identity + classpath **substitution**, delivery = build-tool pre-step, NOT
  a scalac plugin — restate the research conclusion with the measured proof); Blocker B policy +
  the reader-ceiling constant; the `KotlinDecls.kt` field-by-field table; the
  metadata-vs-bytecode source-of-truth matrix; the `classfile/` pure-vs-orchestrator table with a
  per-file "reusable as-is / needs a v1.2 caller / needs adaptation" verdict; and whether
  `kettle-mapper` survives unchanged or needs the pre-blessed `KSourceLocation.UNKNOWN` tolerance.
- Concrete enough that Phase 20's planner scopes `kettle-metadata-frontend` from it **alone**.

### Go / adjust-scope / no-go semantics
- **GO** — the derived jar resolves + rung-3-executes on **both** legs with the plain
  "patched `.class` + `.tasty` + backing classes" packaging; `readLenient` + one module diagnostic
  is a workable policy; the `KotlinDecls.kt` walk shows every field fillable from `@Metadata` + ASM
  (or the losses are diagnostic-cosmetic only, e.g. source line positions); `kettle-mapper`
  survives unchanged or with only the pre-blessed `KSourceLocation.UNKNOWN` tolerance.
- **ADJUST SCOPE** — the derived jar works but needs a materially more complex mechanism than the
  plain packaging (e.g. per-construct patching); OR specific `KotlinDecls` fields need fallbacks
  that shrink construct coverage; OR an emitter orchestrator pass needs more than a new caller. The
  verdict names exactly which requirements/phases move and how.
- **NO-GO** — Scala 3 fundamentally rejects a jar carrying an externally-added `TASTY` attribute on
  one or both legs (research says unlikely — dotty's `ClassfileParser` explicitly reads it — but
  this spike exists to prove it). On no-go: v1.2 is reshaped or paused; the verdict says what a
  viable alternative would need.
- **A "no-go" or "adjust-scope" outcome is an acceptable, non-failing result of this phase** (v1.1
  Phase 11 precedent — the spike succeeds by producing a trustworthy verdict, whatever it says).

### Production-code boundary (what scaffolding IS allowed)
- **Allowed:** the `kettle-metadata-frontend` module skeleton (`build.gradle.kts` with the three
  deps `kettle-model` + `kotlin-metadata-jvm` + `asm`, an empty package, NO kotlinc); the
  `checkFrontendPurity` task (mirror of `checkModelPurity`, forbidding `kotlin-compiler` / `dotc` /
  `scala`); the `forbiddenModelArtifacts` denylist additions (`kotlin-metadata`, `asm`);
  `ConsumerJarOracle` in `kettle-testkit/src/main`; the permanent `MetadataVersionGroundTruthTest`;
  the toy fixture module/source set.
- **NOT allowed:** any `KotlinClassMetadata` → `KModule` mapping logic; the classifier resolver;
  the real derived-jar assembler; any edit to `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter`
  `src/main` (denylist additions to `kettle-model/build.gradle.kts` are config, not `src/main` — OK).
- The one hand-built derived jar may be assembled by a **throwaway test helper** (an ASM script in
  the spike's test source set), explicitly marked as not-the-real-assembler.

### ConsumerJarOracle (the new rung-3 harness)
- Lives in `kettle-testkit/src/main` alongside `ScalaOracle`; the published-jar analogue of
  `ScalaOracle`.
- Contract: given a plain-kotlinc toy jar + a Kettle-derived jar, put the **derived jar** on
  `scalac`'s classpath (substituting the original), compile a Scala 3 source string `-Werror`, run
  it on a **real JVM**, assert a concrete returned value — never `.compile(...).success` alone.
- Honors the matrix-leg switch exactly as `ScalaOracle` does (`-PscalaTestVersion=3.3.8` / `3.8.4`).
- Exposes the `attribution.runtimeBacking.skipped` list so acceptance tests can assert it empty.

### Both legs from the start
- The v1.1 "fast-leg-only" speed lever does **NOT** carry into v1.2 (research recommendation —
  the derived-jar / consumer-side-TASTY mechanism is new surface where malformed TASTY can hide).
  Every Phase 19 measurement that has a leg dimension runs on **both** 3.3.8 and 3.8.4.

### Bookkeeping discipline (tracked past bug)
- Phase 19 has exactly one requirement ID: **CSPIKE-01**. Measurement/spike plans carry
  `requirements: []`; only the phase's designated **closing plan** ticks CSPIKE-01, and only once
  the verdict document exists and both blockers are resolved with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every plan (gsd-tools corruption).
- Plans execute strictly sequentially (concurrent-Gradle-build hazard); no background `./gradlew`.

### Claude's Discretion
- Plan decomposition (how many plans; how the derived-jar spike / metadata-skew test / the three
  audits / module scaffolding are grouped).
- Exact kotlinc version chosen for the "older" metadata point (pick against what the toolchain runs).
- Exact toy class shapes beyond the `Point` + `Box<T>` minimum.
- Verdict document wording and internal structure.
- Whether the `KotlinDecls.kt` walk, the source-of-truth matrix, and the `classfile/` audit are one
  plan or three.
</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### v1.2 research (the architecture this spike validates)
- `.planning/research/SUMMARY.md` — reconciled phase plan; Blocker A / Blocker B statements;
  the "foundation phase = measurement + prototype, near-zero production code" mandate; the
  emitter-reuse correction ("pickler + runtime-backing cores reuse; the two orchestrator passes
  need new consumer-side callers").
- `.planning/research/PITFALLS.md` §1 (Blocker A / standalone `.tasty`), §2 (Blocker B /
  metadata skew), §3 (runtime-backing passes assume a writable dir), §5 (metadata-vs-bytecode
  source-of-truth rule), §6 (no "consume a real published jar" harness → build `ConsumerJarOracle`).
- `.planning/research/ARCHITECTURE.md` — the five-layer seam; `KmClass` → `KClassDecl` field map
  (Q2); `kettle-model` agnosticism evidence.
- `.planning/research/STACK.md` — `kotlin-metadata-jvm` `2.4.0` compiler-free positioning;
  `readStrict`/`readLenient`; the "measure first" edge-case list (data-class `copy`/`componentN`
  presence, `readLenient` drop behavior).
- `.planning/research/FEATURES.md` — the ~31/35 construct reachability table.

### Requirement + milestone framing
- `.planning/REQUIREMENTS.md` — CSPIKE-01 (the five lettered sub-deliverables a-e); the v1.2
  cross-cutting rung-3 / both-legs / differential-test / "refuse more ship less" rules.
- `.planning/ROADMAP.md` §"v1.2 Consumer-Side TASTY Generation" — Phase 19 goal + 4 success
  criteria + the cross-cutting rules block.
- `.planning/PROJECT.md` — v1.2 milestone section; the "build-tool pre-step, not a scalac plugin"
  correction.

### v1.1 Phase 11 spike precedent (format + discipline to mirror)
- `.planning/milestones/v1.1-phases/11-retroactive-formalization-row-27-spike/11-CONTEXT.md`
- `.planning/milestones/v1.1-phases/11-retroactive-formalization-row-27-spike/11-ROW-27-VERDICT.md`
  — the verdict-document shape to follow.

### Kettle source the audits must read directly
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — the field-by-field
  walk target.
- `kettle-model/build.gradle.kts` — `forbiddenModelArtifacts` + `checkModelPurity` (the
  `checkFrontendPurity` task is modeled on this; denylist gets `kotlin-metadata` + `asm`).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` — every file; the
  pure-`bytes→bytes` vs filesystem-orchestrator classification. Start with `RuntimeBackingPass.kt`,
  `TastyAttributionPass.kt`, `ClassFileEditor.kt`, `RuntimeBackingSpec.kt`.
- `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` — the fact inventory the metadata front-end
  must reproduce (mirror image).
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` — the harness `ConsumerJarOracle`
  is modeled on (matrix-leg switch, `invokeObjectMethod`).
- `gradle/libs.versions.toml`, `gradle.properties` — the ASM pin to reuse; where a
  `kotlin-metadata-jvm` version knob goes.

### External (read as needed during the spike)
- dotty `compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala` (main) — the `TASTY`
  attribute scan / `hasSiblingTasty` / "should have been loaded from `.tasty`" error; confirms no
  standalone-`.tasty` classpath path. (research already cited; re-confirm on the 3.8.4 leg.)
- https://kotlinlang.org/docs/metadata-jvm.html + `KotlinClassMetadata.readStrict`/`readLenient`
  API pages.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `kettle-testkit` `ScalaOracle` (`src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`) — the tier-3
  harness; `compile(...)` vs `invokeObjectMethod(...)`; the `-PscalaTestVersion` matrix-leg switch.
  `ConsumerJarOracle` is its published-jar sibling.
- `kettle-model/build.gradle.kts` `checkModelPurity` + `forbiddenModelArtifacts` — the exact
  template for `checkFrontendPurity`; add `kotlin-metadata`, `asm` to the denylist.
- ASM is already a pinned Kettle dependency (used by `ClassFileEditor.augment` / the runtime-backing
  writers) — reuse the `libs.versions.toml` pin verbatim; no new bytecode-tool dependency.
- `kettle-tasty-emitter/.../classfile/ClassFileEditor.kt` — already adds a `TASTY` attribute to a
  `.class`; the hand-built derived-jar helper reuses this logic (or calls it directly from a test).
- `RuntimeBackingPass.kt` / `TastyAttributionPass.kt` — the two orchestrator passes; the spike
  classifies them but does NOT rewire them.

### Established Patterns
- "Measured, not assumed" — ground-truth every byte shape against real scalac/kotlinc before
  trusting it (the founding discipline; this whole phase is an instance of it).
- "Skip with warning, never abort" — the `UnsupportedFeature` / `UnsupportedConstruct` registry;
  Blocker B's lenient policy extends it to a module-level metadata-version diagnostic.
- Spike output = a written verdict a later phase's planner consumes without re-measuring
  (`11-ROW-27-VERDICT.md` → Phase 16).
- Every acceptance fixture built by plain kotlinc, grep-asserted free of `dev.kettle`.

### Integration Points
- `settings.gradle.kts` — the new `kettle-metadata-frontend` module registers here.
- `.planning/REQUIREMENTS.md` traceability table (CSPIKE-01 row) — the closing plan ticks it.
- `.planning/FEATURE-PARITY.md` — cross-reference; note the v1.2 consumer-path column/footer when
  the verdict lands (discretionary).
- `gradle/libs.versions.toml` — a `kotlin-metadata-jvm` entry gets added here (module skeleton).

</code_context>

<specifics>
## Specific Ideas

- This spike is deliberately modeled 1:1 on v1.1's Phase 11 Row-27 spike: measurement + a
  throwaway prototype + a written go/adjust verdict, near-zero production code, "no-go is
  acceptable". Read `11-CONTEXT.md` and `11-ROW-27-VERDICT.md` first.
- The derived-jar proof is the single most load-bearing measurement — if a hand-built derived jar
  does not rung-3-execute on both legs, the entire v1.2 delivery mechanism is in question. Do this
  one first.
- The verdict must explicitly restate (with the measured proof attached) that delivery is a
  build-tool pre-step / Gradle artifact transform, NOT a scalac compiler plugin — PROJECT.md and
  an earlier framing waffled on this; the research resolved it; the spike nails it down.

</specifics>

<deferred>
## Deferred Ideas

- The real `kettle-metadata-frontend` extraction logic (`@Metadata` → `KModule`) — Phase 20.
- The classpath-wide classifier resolver — Phase 20.
- The real derived-jar assembler + `kettle-consumer` module — Phase 21.
- The Gradle artifact-transform delivery plugin — Phase 23.
- Differential equivalence test harness (IR path as oracle) — stood up in Phase 20, used from
  construct one.
- `.klib` input, Scala 2 → TASTY, full transitive emit — v1.3+ (REQUIREMENTS.md v2 section).

</deferred>

---

*Phase: 19-consumer-side-feasibility-spike*
*Context gathered: 2026-09-04*
