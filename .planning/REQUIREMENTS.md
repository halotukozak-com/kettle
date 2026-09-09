# Requirements: Kettle v1.3 — Build-Tool Delivery Beyond Gradle

**Defined:** 2026-09-06
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from generated TASTY, with native fidelity and no Java-interop fallback — *v1.3 extends the "one
plugin/config line, no manual step" delivery experience v1.2 proved on Gradle to sbt and Mill, and gives
scala-cli an honest, documented answer.*

Requirements derived from `.planning/research/SUMMARY.md` (+ STACK / FEATURES / ARCHITECTURE / PITFALLS,
researched 2026-09-06). Kotlin-fidelity coverage itself is NOT re-validated this milestone — every new
delivery layer is a thin adapter in front of the unchanged, already-shipped `kettle-consumer` headless CLI
contract (`ConsumerMain <plainJar> <outJar> [classpathRoot...]`). Confidence: MEDIUM-HIGH — sbt/Mill
mechanisms are documentation-grounded (not yet measured with a live build in this repo), which is exactly
why Phase 2's foundation spikes exist before implementation commits, mirroring v1.2 Phase 19's discipline.

## v1.3 Requirements

### Shared Foundation

- [x] **SHARE-01**: Jar-classification logic (`carriesKotlinMetadata`/`isKotlinRuntimeJar`, currently living
  inside `kettle-gradle-plugin`) is extracted into a new, tool-agnostic `kettle-consumer-support` module,
  reused unchanged by every new delivery layer — never copy-pasted per tool.
  **Validated** — see `25-GATE-EVIDENCE.md` (SC1 + SC2): `dev.kettle.consumer.support.KotlinJarClassifier`
  is a verbatim hoist in the new `kettle-consumer-support` module (11 real hand-built-jar unit tests, 0
  failures); `KettleDerivedJarTransform.transform()` delegates both guards to it and its own private
  `carriesKotlinMetadata`/`indexOfBytes` + companion `isKotlinRuntimeJar` + 5 denylist constants are
  DELETED (`grep` → 0 residual duplicate).
- [x] **SHARE-02**: A shared, content-hash-addressed on-disk cache format —
  `(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath` — lives in `kettle-consumer-support`,
  available to any build-tool integration that lacks its own native cache-key equivalent (sbt 1.x, scala-cli).
  **Validated** — see `25-GATE-EVIDENCE.md` (SC4): `dev.kettle.consumer.support.DerivedJarCache`
  (SHA-256 content-hash, temp-then-`ATOMIC_MOVE`) proven by 8 real `@TempDir` on-disk write-then-read
  round-trip tests, each of the three key axes independently flipping hit→miss. Build-tool-independent
  (zero gradle/sbt/mill imports); Phases 27/28 consume it directly.
- [x] **SHARE-03**: `kettle-gradle-plugin`'s existing v1.2 Gradle delivery mechanism continues to pass its
  full existing test suite unmodified after being refactored to consume the shared module — zero regression.
  **Validated** — see `25-GATE-EVIDENCE.md` (SC3): `./gradlew :kettle-gradle-plugin:test --rerun`
  `BUILD SUCCESSFUL in 8m 11s`, 10 classes / 30 tests / 0 failures / 0 errors, forced fresh. Only
  mechanical test-import changes; every v1.2 rung-3 consumer-transform test, the real-Arrow
  `ArrowTransformAcceptanceTest`, `ScalaConsumerDependencyTest`, and `StdlibPassThroughTest`'s
  load-bearing nested build all pass unmodified.

### Foundation Spikes (Scope-Lock)

- [x] **TSPIKE-01**: A written scope-lock verdict exists — backed by a REAL measured sbt scratch-project
  probe, not just documentation research — covering: which sbt major(s) are in scope (1.x, 2.x, or both;
  sbt 1.x and 2.x plugins are mutually incompatible, one artifact cannot serve both), and how
  `kettle-consumer`'s own tool dependencies (ASM, `kotlin-metadata-jvm`) are isolated from the host sbt
  build's and any neighboring plugin's classloader (the `extraProjects` pattern or an equivalent, measured
  not assumed). **Validated** — see `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (sections 1-2; section 1 PASS on tool-classpath isolation, section 2 CONFIRMED on sbt 1.x/2.x mutual incompatibility with `LOCKED: v1.3 Phase 27 targets sbt 1.x`).
- [x] **TSPIKE-02**: The "GAV-identical shadow Maven repository" idea — a single dependency-substitution
  mechanism potentially shared across sbt/Mill/scala-cli — is measured (a real scratch probe against at
  least one tool), and a written go/no-go verdict is recorded; a "no" answer is an acceptable outcome that
  simply confirms three separate task/target-override implementations are needed. **Validated** — see `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` (section 3; NO-GO on the shadow-Maven-repo idea).

### sbt Delivery

- [x] **SBT-01**: A Scala 3 sbt project adds a single `addSbtPlugin(...)` line (the plugin auto-triggers,
  `allRequirements`) and its plain Kotlin dependencies are automatically substituted with Kettle-derived
  jars on BOTH `Compile`- and `Runtime`-scoped classpaths before `scalac` runs — no other manual step,
  matching Gradle's v1.2 "one config block" bar. **Validated** — see `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (§1; both-scope substitution + a real forked-JVM run printing `KETTLE-SBT-RUN=8`).
- [x] **SBT-02**: The derived jar for a given `(jar content hash, Kettle version, Scala version)` is
  generated once and cached via `kettle-consumer-support`'s `DerivedJarCache` (Phase 25) — a second
  consecutive build is a no-op. (sbt 2.x is out of v1.3 scope per 26-SPIKE-VERDICT.md §2, so no
  sbt-2.x-native-caching path exists.) **Validated** — see `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (§2; three-run cold/warm/re-derive log-and-SHA256 table, byte-identical mtime on the no-op run).
- [x] **SBT-03**: `kettle-consumer`'s own tool dependencies never leak onto the host build's classpath or a
  neighboring plugin's classpath — proven by a hostile-neighboring-plugin negative-control test, and by a
  genuine forked-subprocess invocation (never sbt's `run`-task classloader-sandbox shortcut, which shares
  the sbt session's own JVM). **Validated** — see `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (§3; hostile-neighbour purity + the `KETTLE-FORK-PROOF` out-of-process proof).
- [x] **SBT-04**: Real published `io.arrow-kt:arrow-core`, consumed via the new sbt plugin (no Kettle
  anywhere in Arrow's own build), compiles and executes on a real JVM — the sbt-delivery analogue of
  v1.2's CVALID-01 falsifiable bar, scoped to delivery correctness only (Kotlin-fidelity itself is not
  re-validated). **Validated** — see `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (§4; real Maven Central Arrow, both scopes derived, real forked-JVM execution matching the v1.2 Gradle precedent byte-for-byte).

### Mill Delivery

- [x] **MILL-01**: A Scala 3 Mill module mixes in a `KettleConsumerModule`-style trait (one header-import
  line + one trait mixin) and its plain Kotlin `mvnDeps` are automatically substituted with Kettle-derived
  jars on BOTH `compileClasspath` and `runClasspath` targets before `scalac` runs — no other manual step.
  **Validated** — see `.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md` (section 1; both-target
  substitution + a real forked-JVM run printing `KETTLE-MILL-RUN=8`, plus the persistent-daemon isolation
  question CLOSED with a decisive `KETTLE-MILL-FORK-PROOF` measurement).
- [x] **MILL-02**: The derived-jar-producing Mill target returns a `PathRef` and participates correctly in
  Mill's own content-hash task caching — a second consecutive build is a no-op, and Mill's remote/persistent
  caching does not silently drop the derived jar (a bare `os.Path`/non-`PathRef` return is a located bug).
  **Validated** — see `.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md` (section 2; three-run
  cold/warm/cache-deleted no-op proof, byte-identical mtime on the warm run, every derived entry
  `PathRef`-wrapped and `.dest`-rooted).
- [x] **MILL-03**: Real published `io.arrow-kt:arrow-core`, consumed via the new Mill plugin, compiles and
  executes on a real JVM — the Mill-delivery analogue of CVALID-01, scoped to delivery correctness only.
  **Validated** — see `.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md` (section 3; real Maven Central
  Arrow, both targets derived, real forked-JVM execution matching the v1.2 Gradle / SBT-04 precedent
  byte-for-byte).

### scala-cli — Honest Answer

- [x] **SCALACLI-01**: Kettle's documentation states the honest scala-cli answer — `scala-cli export
  --sbt|--mill` to generate an sbt or Mill project, then apply the corresponding new Kettle plugin — backed
  by TSPIKE research's measured finding that scala-cli exposes no post-resolution extension point of any
  kind (an architectural fact to document, not a gap to close in code this milestone).
  **Validated 2026-09-09** (`.planning/phases/29-scala-cli-honest-answer/29-GATE-EVIDENCE.md` — real
  `scala-cli export --sbt` and `--mill`, each retrofitted with the corresponding Kettle plugin, compiling a
  TASTY-only construct and executing on a real JVM; `docs/USAGE.md` states the honest answer with the
  architectural reason and both copy-pasteable redirects).

## v2 Requirements

Deferred to a future milestone. Tracked but not in v1.3's roadmap.

### Deferred from v1.3's own research

- **SCALACLI-02**: A true scala-cli-native wrapper/launcher (Pattern 3: pre-resolve declared coordinates,
  derive jars, substitute via a GAV-identical shadow Maven repository or `--jar`/`using` rewriting) — a
  materially different, unprecedented-in-this-project control-flow shape; pursue only if TSPIKE-02 proves
  the shadow-repository idea feasible AND there is demonstrated user demand.
- **METALS-01**: Metals/BSP-visible derived symbols (navigate-to-definition into synthetic
  runtime-backing members) for sbt and Mill — real, unverified risk that a classpath override may not
  propagate to each tool's independently-computed BSP export path; needs its own targeted spike.
- **DOCTOR-01**: A uniform `kettle doctor`/`--dry-run` diagnostic subcommand across all delivery layers,
  listing which dependencies would be substituted and why.

### Carried forward from v1.1/v1.2 (not v1.3's theme — build-tool breadth vs. fidelity depth)

- **BOUNDS-01/BOUNDS-02**: v1.1's all-interface intersection-bound runtime round-trip and f-bounded type
  parameters — a real Kotlin↔Scala JVM erasure divergence plus a TASTY tag-selection bug, both deferred to
  v2 by locked 2026-09-03 decisions.
- **Value-class deep-cut** (v1.1 Phase 17): generic/nullable/`Any` position, non-primitive underlying type,
  nested value class, interface-implementing value class, `kotlin.Result` — all refused with located
  diagnostics today.
- **EXTRACT-02's `PermittedSubclasses`** (v1.2 Phase 20): captured but not yet consumed by any mapping step
  — real published Arrow's Java-8 bytecode carries no such attribute, so nothing has forced consumption yet.
- **Nested-plain-class `val`-accessor-name gap** (v1.2 Phase 24): `Owner$Nested.name()` emitted vs kotlinc's
  real `getName()` — a frozen shared-mapper/emitter naming choice, orthogonal to metadata-version skew.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| scala-cli native automatic dependency substitution | No post-resolution extension point exists in scala-cli today (architecturally blocked, confirmed by exhaustive directive-reference research) — see SCALACLI-01/SCALACLI-02 |
| Re-validating Kotlin-fidelity coverage per build tool | Already closed and proven v1.0-v1.2 (real Arrow, both Scala 3 matrix legs); this milestone validates DELIVERY correctness only, reusing the unchanged `kettle-consumer` engine |
| Rebuilding any tool's own dependency-resolution engine | Every delivery layer post-processes an already-resolved classpath/report — never hooks the resolver itself (coursier checksum verification actively fights that pattern, per PITFALLS.md) |
| A single "universal" cross-tool plugin, assumed upfront | Only pursued if TSPIKE-02 measures it feasible; the default assumption is three separate, tool-native integrations |
| Kotlin-module-depended-on-by-Scala-module inside one Mill/sbt build (library-author-controlled scenario) | A materially different scenario than this project's consumer-side framing (already-published, plain jars) |
| A second sbt major as a first-class parallel target without TSPIKE-01's verdict | sbt 1.x/2.x plugins are mutually incompatible (different Scala majors); which major(s) ship is TSPIKE-01's decision, not assumed upfront |

## Traceability

Which phases cover which requirements. Populated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| SHARE-01 | Phase 25 | Validated |
| SHARE-02 | Phase 25 | Validated |
| SHARE-03 | Phase 25 | Validated |
| TSPIKE-01 | Phase 26 | Validated |
| TSPIKE-02 | Phase 26 | Validated |
| SBT-01 | Phase 27 | Validated |
| SBT-02 | Phase 27 | Validated |
| SBT-03 | Phase 27 | Validated |
| SBT-04 | Phase 27 | Validated |
| MILL-01 | Phase 28 | Validated |
| MILL-02 | Phase 28 | Validated |
| MILL-03 | Phase 28 | Validated |
| SCALACLI-01 | Phase 29 | Validated |

**Coverage:**
- v1.3 requirements: 13 total
- Mapped to phases: 13 (100%)
- Unmapped: 0 ✓
- Validated: 13 (SHARE-01/02/03, TSPIKE-01/02, SBT-01/02/03/04, MILL-01/02/03, SCALACLI-01) — Pending: 0

---
*Requirements defined: 2026-09-06*
*Last updated: 2026-09-09 — Phase 29 closed (29-03): SCALACLI-01 Validated (`29-GATE-EVIDENCE.md`), 13 Validated / 0 Pending.*
