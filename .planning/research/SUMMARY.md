# Project Research Summary

**Project:** Kettle — v2.6 "Community Build" milestone
**Domain:** Real-world-library validation sweep (derive → real `scalac` compile → real JVM smoke test of 10+ published, Maven-Central-popularity-selected Kotlin/JVM libraries, beyond the already-proven Arrow/http4k)
**Researched:** 2026-10-18
**Confidence:** MEDIUM-HIGH overall (architecture and pitfalls are HIGH — grounded directly in this project's own shipped source and retrospective history; stack is MEDIUM — exact current Maven Central versions could not all be corroborated to a single precise patch digit; features/acceptance-template is HIGH for the template itself, MEDIUM for library-specific wall-clock projections)

**Note on source freshness:** All four research files on disk were confirmed to be the FRESH v2.6-scoped versions, not stale carryover from an earlier milestone. `PITFALLS.md` in particular discusses exactly the expected v2.6 topics (Maven Central 429 duality, whole-classpath derivation, package-namespace collisions, sbt/Ivy variant selection, Rule-1/Rule-3 auto-fix-erosion risk) — no discrepancy found, synthesis proceeded from the correct content.

## Executive Summary

v2.6 is a breadth-measurement milestone, not a fix milestone: sweep 10+ real, published, popular Kotlin/JVM libraries through Kettle's actual production derivation pipeline (`DerivedJarAssembler`), proving each with a real `scalac` compile and a real, value-asserted JVM smoke test — then disclose findings honestly in `docs/FEATURE_PARITY.md` rather than root-causing or fixing them inline. This mirrors the project's own proven v2.4-sweep → v2.5-fix sequencing. The research converges on one strong, opinionated shape: don't invent new test-architecture, don't fix bugs found along the way, and size phases/waves by measured cost rather than by raw library count.

**The single most important cross-cutting finding, surfaced independently in STACK.md, ARCHITECTURE.md, and PITFALLS.md, is that this milestone starts from a smaller "new ground" baseline than a naive reading of the brief suggests.** Kettle has ALREADY real-library-validated (derive → real scalac compile → real JVM execution) seven libraries beyond Arrow/http4k across prior milestones: `kotlinx-datetime-jvm` (v1.4/v1.5/v2.1), `okhttp-jvm` (v1.4), `okio-jvm` (transitively, via okhttp, v1.4), `kotlinx-coroutines-core-jvm` (v2.0/v2.1), `kotlinx-atomicfu-jvm` (v2.1), `kotlinx-serialization-core-jvm` (v2.1), and `ktor-client-core-jvm` (v2.1). This is exactly the kind of stale-scope correction v2.5's own milestone start made before any phase was planned, and it must happen again here, explicitly, before the candidate list is locked: the roadmap must distinguish "genuinely NEW coverage" (Tier 1 candidates — `kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core`, `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`) from "re-confirmation of already-proven ground" (the seven above), and should spend the bulk of the 10+ slots on the former.

The recommended approach is: a foundation/selection phase that locks the real candidate list (cross-checked against the already-covered-seven), resolves each candidate's real `-jvm`/variant-correct artifact via a throwaway Gradle probe, and locks one shared, scaled acceptance template and harness mechanism — followed by 2-4 grouped sweep phases of ~3-4 libraries each (reusing the exact flat-file `*RealLibraryConsumerProofTest.kt` pattern already established at v2.1, with zero new base-class abstraction), followed by one closing/aggregation phase. The key risks are environmental, not architectural: Maven Central 429s (already cost this project 5-of-7 and 7-of-8 closing-gate attempts in prior milestones), sbt/Ivy's inability to variant-select the correct `-jvm` artifact, whole-classpath derivation silently pulling in undisclosed transitive Kotlin jars, and — the sharpest process risk — this project's own standing Rule-1/Rule-3 auto-fix executor convention silently overriding the "disclose, don't fix inline" scope decision unless an explicit override is written into CONTEXT.md/ROADMAP.md before the first wave's plans are drafted.

## Key Findings

### Recommended Stack

See `.planning/research/STACK.md`. 22 candidates were ranked into three tiers by genuinely-new construct coverage, popularity confidence, and plain-dependency fit. Tier 1 (8 libraries) is the recommended core: JSON/serialization diversity (`kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin` — three different reflective/codegen construction strategies), a rich DSL/delegated-property framework (`exposed-core`), Arrow-adjacent persistent collections (`kotlinx-collections-immutable`), a canonical receiver-lambda DSL exemplar (`kotlinx-html`), a small reified-generics probe (`kotlin-logging`), and a deliberately high-risk reified-generics stress test with an expected honest PARTIAL (`koin-core`). `kotlinx-coroutines-core` should stay in scope despite being already-proven, specifically because `kettle-coroutines-runtime` exists to make its smoke test meaningful. Explicitly excluded: Retrofit and plain Gson (Java-authored jars, no `@Metadata` — nothing for Kettle to derive), all `androidx.*`/Compose artifacts (Android-SDK-only, not resolvable on a plain JVM classpath), and Timber (thin `android.util.Log` wrapper).

**Core technologies / candidates:**
- `kotlinx-serialization-json-jvm` (1.11.0) — JSON codec; exercises sealed-class polymorphic serialization, a genuinely new shape beyond already-proven `-core`
- `jackson-module-kotlin` (2.18.x, classic `com.fasterxml` group — do not conflate with the new `tools.jackson` 3.x line) — reflection-driven default-arg-aware data class construction, ubiquitous in Spring Boot/backend Kotlin
- `moshi-kotlin` (1.15.2) — alternate reflective JSON construction strategy, different from Jackson's
- `exposed-core` (1.4.0, verify exact patch) — delegated-property DSL + receiver-lambda DSL + operator overloading, zero JDBC dependency so safe to smoke-test without a live database
- `kotlinx-collections-immutable-jvm` (0.4.0 safe pin) — persistent-collection builder DSLs, Arrow-adjacent functional style
- `kotlin-logging-jvm` (8.0.x) — small, low-risk reified-inline-function boundary probe
- `kotlinx-html-jvm` (0.12.0) — the canonical receiver-lambda DSL teaching example
- `koin-core-jvm` (4.2.2) — highest reified-generics density of any candidate; deliberately included to produce a clean, honest PARTIAL/refused disclosure against Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary

### Expected Features

See `.planning/research/FEATURES.md`. The deliverable per library is a stamped acceptance template (SC-L.1 through SC-L.5), not a bespoke bar per library.

**Must have (table stakes), every library:**
- Real Gradle resolution of the exact published coordinate (no hand-vendored jars)
- Full derivation via the real production `DerivedJarAssembler`, evidence recorded BEFORE any assertion
- >= 2 representative objects constructed via the library's own real idiom, >= 1 through a companion/module-facade entry point (highest historical defect density)
- >= 2 real method/extension calls per object (>= 4 total value-asserted smoke assertions), both Scala 3 matrix legs
- Full derivation report (skip list, diagnostics, `mapperUnsupported`) disclosed verbatim — a non-empty skip list is NOT an automatic fail (matches the existing Arrow/http4k precedent)

**Should have (scaling/differentiating mechanism):**
- +1 assertion per present construct category (sealed/data/enum/companion/generics/suspend/vararg/defaultArgs/valueClass) actually exercised by the library's own API, capped at 8-10 total — ties test depth to measured construct-shape diversity, not popularity or LOC
- Per-call-site skip-list gating (only the smoke test's own exact call sites must be clean; the broader jar's skip list may legitimately be non-empty)
- 4-way failure taxonomy (derivation crash / skip-at-call-site / compiles-but-throws-at-runtime / transitive-dependency failure), each routed to a different `docs/FEATURE_PARITY.md` disclosure shape
- A foundation/ground-truth spike phase before any wave's derivation work is committed

**Defer (explicitly out of scope for v2.6):**
- Porting any slice of a library's own original test suite (too much per-library work at 10+ breadth)
- Compile-only acceptance without a real executed, value-asserted JVM smoke test (already-proven to miss real defects: COMPANION-01, LENS-01, BYTEARRAY-01 all compiled cleanly and broke at runtime)
- Root-causing or fixing any found engine gap inline — defer to a dedicated future fix milestone, mirroring v2.4 → v2.5
- One phase per library (10+ phases — multiplies this project's single most expensive recurring cost, the full regression gate) or one mega-phase covering all 10+ (unprecedented plan count, single point of failure)

### Architecture Approach

See `.planning/research/ARCHITECTURE.md`. The real shared kernel (`ConsumerJarOracle`, `ScalaOracle`, `ClassFileFacts`, `DerivedTastyInspector`, `DerivedTastyLoadSweep` in `dev.kettle.testkit`) already exists and needs zero new abstraction. v2.6 should add 10+ new flat `*RealLibraryConsumerProofTest.kt` files following the EXACT shape already established at v2.1 (3 near-identical files, deliberately NOT given a shared base class) — composition over inheritance, one file per library, independently attributable pass/fail by JUnit class name. Each new file adds its own `<lib>Probe` Gradle Configuration + one `-Dkettle.<lib>Jvm.files=...` system property, following the same pattern as the ~9 existing real-library probes.

**Major components:**
1. `<lib>Probe` Gradle Configurations — resolvable, non-consumed, one per library, feeding the existing single shared `CommandLineArgumentProvider`
2. Per-library flat `*RealLibraryConsumerProofTest.kt` — reads its own system property, splits headline jar from siblings, calls `DerivedJarAssembler.assemble` directly, asserts via the shared utility layer
3. `dev.kettle.testkit` shared utility layer — genuinely reused (not copied) compile/run/introspection helpers, unchanged by this milestone
4. `DerivedJarAssembler` (`kettle-consumer`, production) — the identical pipeline real end users hit; v2.6 adds call sites only, zero new wiring

**Explicitly rejected:** a new `RealLibraryConsumerProofTestBase` abstract class (this project faced the identical fork-point at v2.1 with 3 files and declined it — introducing one now would also risk destabilizing the proven Arrow/http4k suites for zero benefit), and a single `@ParameterizedTest`-driven sweep class (collapses the clean 1:1 class-name-to-library attribution this project's own audit/retrospective workflow relies on).

### Critical Pitfalls

See `.planning/research/PITFALLS.md` (8 pitfalls, all HIGH confidence, each grounded in a real prior incident in this project's own history).

1. **Maven Central 429 is two distinct hazards, not one** — nested-subprocess builds (sbt/Mill/Gradle) bypass the cache entirely (unfixed since v2.0, caused only 1-of-8 clean closing-gate attempts in the v2.0 coroutines milestone); ordinary Gradle resolution paths benefit from caching and need only the already-shipped combined-invocation + concurrency-group + per-leg-stagger mitigation (Phase 77). Apply both mitigations from the foundation phase onward, never discover this a third time mid-sweep.
2. **"Derive library X" already means "derive its entire resolved Kotlin-metadata classpath," not just the headline GAV** — `KotlinJarClassifier.carriesKotlinMetadata()` is applied unconditionally to every resolved artifact already, in shipped production code. A wave's evidence must record the FULL resolved Kotlin-jar manifest per headline library (exactly how okhttp-jvm transitively pulling okio-jvm surfaced a brand-new real engine bug in a prior milestone), and dedupe shared transitive jars across the whole sweep.
3. **Package-namespace collisions across co-derived libraries are a confirmed, repeatable failure mode even at today's tiny scale (2 libraries, 2 confirmed collisions already)** — a 10+-library, popularity-clustered sweep will very likely hit more. Add one cross-library integration/load check at the end of each wave, distinct from each library's own isolated smoke test.
4. **sbt/Mill's Ivy resolution has no Gradle-style variant selection** — every one of this project's 7 already-derived real libraries needed a hand-corrected `-jvm`-suffixed coordinate; feeding a popularity ranking's bare GAV directly into a non-Gradle resolver will silently resolve the wrong (non-JVM/metadata-only) artifact and produce a false "not derivable" finding.
5. **"Disclose, don't fix inline" will erode under this project's own standing Rule-1/Rule-3 executor auto-fix convention** unless an explicit written override exists in CONTEXT.md/ROADMAP.md before the first wave's plans are drafted — this project has already auto-fixed real bugs found mid-plan by design (v2.3 Phase 78), and that same reflex applied unmodified to a library-sweep phase would silently re-introduce "fix inline" for exactly the findings this milestone's scope decision forbids fixing.

Two additional pitfalls worth carrying into roadmap framing even though not in the "top 5": a too-narrow smoke test gives a false PASS (require 2-3 distinct construct categories per library, not "whatever compiles easily"), and a too-deep root-cause investigation on any single library can legitimately consume phase after phase if unchecked (the OkHttp/okio precedent) — cap smoke-test iteration per library at one retry, then record Pending/Partial and move on.

## Implications for Roadmap

Based on combined research, the suggested phase structure is: **one foundation/selection phase + 2-4 grouped sweep phases (≈3-4 libraries each) + one closing/aggregation phase — NOT one phase per library, and NOT one giant sweep phase.**

### Phase 1: Foundation, Candidate Lock, and Harness

**Rationale:** Every later phase's plan sizing and consistency depends on a single locked candidate list, a single locked acceptance template, and a proven harness mechanism existing first — mirrors this project's own repeatedly-reused "settle the shared forking question once with real measurement" pattern (v1.2 Phase 19, v1.3 Phase 26, v2.1 Phase 70).
**Delivers:** Final candidate list (cross-checked against the seven already-covered libraries so the 10+ count isn't inflated with re-confirmations by accident), a real-Gradle-resolution spike per candidate (confirms the correct `-jvm`/variant-selected artifact per Pitfall 4, measures rough jar size/transitive graph), the locked shared acceptance template (floor + construct-category scaling rule + 4-way failure taxonomy), the Maven Central 429 mitigation baked into the harness (combined invocation + concurrency group + per-leg stagger), and an explicit written scope-override sentence in CONTEXT.md/ROADMAP.md disabling Rule-1/Rule-3 auto-fix for any gap found in swept-library code.
**Addresses:** FEATURES.md's "Launch With" item 1 (locked template); STACK.md's already-covered-ground table (prevents wasted slots).
**Avoids:** Pitfall 1 (429 duality), Pitfall 4 (wrong variant), Pitfall 8 (Rule-1/Rule-3 erosion), and the "re-sweeping an already-covered library" technical-debt pattern.

### Phase 2: Sweep Wave 1 (~3-4 libraries, highest-priority NEW coverage)

**Rationale:** Prove the shared template and harness actually work against a real library before committing to the remaining groups — the explicit MVP risk-reduction step FEATURES.md names. Group by measured cost/risk from Phase 1's spike, not alphabetically.
**Delivers:** 3-4 new flat `*RealLibraryConsumerProofTest.kt` files (e.g. `kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core` — the most construct-diverse, highest-defect-finding-potential Tier 1 picks), each derived/compiled (both Scala legs)/smoke-tested/disclosed per the stamped template, plus a cross-library integration/collision check across this wave's own jars.
**Uses:** `kotlinx-serialization-json-jvm`, `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core` from STACK.md.
**Implements:** ARCHITECTURE.md's Pattern 1 (per-library flat proof class) and Pattern 2 (shared utility layer, invoked not inherited).

### Phase 3: Sweep Wave 2 (~3-4 libraries, remaining Tier 1 + the deliberate overlap pick)

**Rationale:** Spread the remaining Tier 1 construct diversity (DSL-heavy, reified-generics-heavy) and the one deliberately-included already-proven library (`kotlinx-coroutines-core`, kept in scope because `kettle-coroutines-runtime` makes its smoke test meaningful) across a separate wave so no single phase carries both worst-case wall-clock and worst-case rediagnosis risk simultaneously.
**Delivers:** `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core` (expect an honest PARTIAL here per the reified-generics boundary), plus `kotlinx-coroutines-core-jvm` re-confirmed under the harsher v2.6 bar.
**Addresses:** FEATURES.md's construct-category scaling rule (DSL/receiver-lambda, reified-generics, delegated-property categories).
**Avoids:** Pitfall 6 (too-narrow smoke test — each of these libraries' idiomatic entry point naturally combines multiple construct categories), Pitfall 7 (too-deep investigation — cap iteration, especially on Koin's expected PARTIAL).

### Phase 4 (optional, if pushing past the 10-library floor): Sweep Wave 3

**Rationale:** Only needed if the roadmapper wants to exceed the 10-library floor using the stretch picks (`mockk-jvm`, `kotest-assertions-core-jvm`) or re-confirm the remaining already-covered libraries (`kotlinx-datetime-jvm` at its current, API-drifted `0.7.x` release, `okhttp-jvm`/`okio-jvm`) under the harsher bar.
**Delivers:** Whichever stretch/re-confirmation picks the roadmapper selects, same template.

### Phase 5: Closing / Aggregation

**Rationale:** Consistent with this milestone's own confirmed "disclose as Known gap, don't fix inline" rule — every wave's categorized findings need one place to land.
**Delivers:** `docs/FEATURE_PARITY.md` updated with new Deferred rows per category-2/3 finding and scope notes per category-4 finding; the milestone audit; one full blanket-gate run (reserved for exactly this phase, not run per-library).
**Addresses:** FEATURES.md's Q3 failure taxonomy; PITFALLS.md's "Looks Done But Isn't" checklist (verify every item before closing).

### Phase Ordering Rationale

- Foundation-first is non-negotiable: without a locked candidate list and template, each wave's planner would independently re-derive "how many assertions does this library need," producing an inconsistent bar across 10+ libraries.
- Waves are grouped by measured cost/risk (from the foundation phase's spike), not alphabetically or by popularity rank, to avoid one phase accidentally bundling every "heavy" or every "defect-prone" library together.
- This bounds total regression-gate tax to roughly 4-6 phase closes total (1 foundation + 2-4 sweep + 1 closing), versus 10+ if phased per-library — directly avoiding the single largest recurring fixed cost this project has ever measured (the full blanket gate, ~35-41 min per leg, always run twice per close).
- The explicit Rule-1/Rule-3 scope override must be written BEFORE wave 1's plans are drafted, not discovered mid-sweep when library #3 produces a real crash.

### Research Flags

Needs deeper research during planning:
- **Foundation phase (candidate resolution):** exact current Maven Central patch versions for several Tier 1 candidates (Jackson 2.18.x exact patch, Exposed 1.4.0 vs. a possibly-inconsistent 1.3.0, kotlinx-collections-immutable 0.4.0 vs. unverified 0.5.x) need a direct Central lookup before pinning — STACK.md explicitly flags these as MEDIUM, not HIGH, confidence.
- **Koin wave:** the exact non-reified fallback API surface to target for a meaningful (rather than entirely-refused) smoke test needs verification against Koin's actual public API before that plan is written.
- **Exposed wave:** whether to scope the smoke test to DSL-construction-only (no JDBC) or add H2 for a real round-trip is a real design decision the roadmap should make explicit, not leave to the executor.

Phases with standard, well-documented patterns (skip research-phase):
- **All sweep-wave phases' test-architecture shape:** the flat `*RealLibraryConsumerProofTest.kt` + shared-utility-layer pattern is already proven across 15 existing files spanning 5+ milestones — no new mechanism needed, only new call sites.
- **Maven Central 429 mitigation:** already fully designed and shipped (Phase 77's concurrency group + stagger) — reuse verbatim, no new research needed.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | MEDIUM | Exact GAVs and construct shapes are HIGH (grounded in Kettle's own prior consumption or direct Central pages); precise current micro-versions for several Tier 1 candidates (Jackson, Exposed, collections-immutable) could not be corroborated to a single exact patch and are explicitly flagged for verification before pinning. No public per-artifact download-count API exists, so "popularity" rests on cross-source consistency, not a verifiable number. |
| Features | HIGH | The acceptance template, floor, scaling rule, and failure taxonomy are all derived directly from this project's own shipped test classes (`ArrowConsumerProofTest`, `Http4kConsumerProofTest`) and its own `RETROSPECTIVE.md` cost history — not external speculation. Per-library wall-clock projections for the specific 10+ libraries this milestone will pick are MEDIUM (measured only for prior libraries, not these exact ones). |
| Architecture | HIGH | Every claim is grounded in a direct read of real source files (`ArrowConsumerProofTest.kt`, `Http4kConsumerProofTest.kt`, `AtomicfuRealLibraryConsumerProofTest.kt`, `kettle-testkit/build.gradle.kts`, `.github/workflows/ci.yml`) plus `PROJECT.md`/`RETROSPECTIVE.md` — no claim rests on file names alone. |
| Pitfalls | HIGH | Every pitfall is grounded in a real, already-documented incident in this project's own history (v2.0's 1-of-8 clean closing-gate rate, the okhttp/okio transitive-derivation discovery, the http4k-core/http4k-realtime-core and Arrow Either/Result package-merge collisions, the v2.4 sbt/Mill stdlib-mismatch incident) — not generic industry lore. |

**Overall confidence:** MEDIUM-HIGH. The process/architecture/pitfalls side is HIGH because it is almost entirely grounded in this project's own prior, directly-verified history. The stack side is the one genuine MEDIUM — exact current Maven Central micro-versions for several Tier 1 picks need a final verification pass before any phase pins them, and the roadmap should treat "verify exact version on Central" as a required first step of whichever phase first touches each flagged candidate.

### Gaps to Address

- **Exact pinned versions for Jackson-module-kotlin, Exposed-core, kotlinx-collections-immutable:** STACK.md flags these as MEDIUM-confidence "best available signal," not confirmed exact patches — resolve via a direct Central lookup during the foundation phase, before locking the final candidate list's version literals.
- **Koin / MockK reified-generics outcome:** expected to land as PARTIAL/refused given Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary — the roadmap should budget for this explicitly as an expected, not a surprising, finding, and the foundation phase should identify a non-reified fallback entry point (if one exists) before the sweep wave plan is written.
- **Package-namespace collision risk at 10+ scale:** PITFALLS.md notes this has already happened twice at a scale of 2 libraries and flags that popularity-ranked libraries cluster around shared group-IDs/packages (multiple `kotlinx-*`/`io.ktor:*` candidates). No collision has been pre-identified for THIS specific candidate list — this can only be discovered empirically once waves are assembled, so each wave's closing step must include the cross-library integration check PITFALLS.md recommends, not skip it as "probably fine."
- **Transitive sibling-jar scope for Tier 1 picks:** STACK.md did not fully map every Tier 1 candidate's complete transitive Kotlin-metadata-carrying jar graph (e.g. what else `exposed-core` or `jackson-module-kotlin` pulls in) — the foundation phase's real-Gradle-resolution spike is where this gets resolved with real data, not guessed in advance.

## Sources

### Primary (HIGH confidence)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ArrowConsumerProofTest.kt`, `Http4kConsumerProofTest.kt`, `AtomicfuRealLibraryConsumerProofTest.kt` — direct source reads confirming existing patterns
- `kettle-testkit/build.gradle.kts`, `.github/workflows/ci.yml` — direct source reads confirming harness/CI mitigation mechanisms
- `.planning/PROJECT.md`, `.planning/RETROSPECTIVE.md` — full milestone history, cost measurements, and the v2.4→v2.5 "measure first, fix second" precedent
- `docs/FEATURE_PARITY.md` — existing Supported/Deferred/Out-of-scope framing this milestone's findings must slot into
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt`, `examples/consumer-showcase/build.sbt` — production derivation-scope and sbt/Ivy variant-selection evidence

### Secondary (MEDIUM confidence)
- central.sonatype.com dependency-snippet pages for kotlinx-serialization-json, koin-core, moshi-kotlin, kotest-assertions-core, mockk, jackson-module-kotlin, kotlinx-collections-immutable, kotlin-logging-jvm, kotlinx-html-jvm, hoplite-core — version confirmation, several flagged as needing final verification
- mvnrepository.com okhttp-jvm version-history page, Kotlin/JetBrains tag "popular" sort order — weak popularity corroboration only, never the sole basis for a claim
- kotlinx-datetime official docs (WebSearch snippet) — Instant/Clock deprecation since 0.7.0

### Tertiary (LOW confidence)
- `com.sksamuel.hoplite:hoplite-core` at `3.0.0.RC3` — a release candidate, not a stable pin; flagged explicitly, not recommended without finding the actual current stable 2.x release
- `kotlinx-io-core-jvm` — exact current version unverified, lowest-confidence stack entry, included only to flag existence

---
*Research completed: 2026-10-18*
*Ready for roadmap: yes*
