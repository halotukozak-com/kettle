# Phase 25: Shared Consumer-Support Extraction — Context

**Gathered:** 2026-09-06
**Status:** Ready for planning
**Source:** Authored autonomously (standing autonomy grant — full milestone lifecycle including phase
kickoff, per `feedback_kettle_autonomy_scope` memory). Grounded directly in `.planning/research/SUMMARY.md`
+ `ARCHITECTURE.md` (v1.3 project research, 2026-09-06) and the actual current
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` source (read
in full before writing this file).

<domain>
## Phase Boundary

Phase 25 is a pure extraction + one genuinely new piece of design (a shared on-disk cache), NOT new
delivery-mechanism work — that's Phases 27 (sbt) and 28 (Mill). Two things move into a new module:

1. **The jar classifier** (`carriesKotlinMetadata` + `isKotlinRuntimeJar`) — currently private/companion
   methods on `KettleDerivedJarTransform` (lines 117 and 177 of the file above). Hoist verbatim (same
   three-signal denylist logic, same behavior) into a new, tool-agnostic module. Zero behavior change.
2. **A shared on-disk derived-jar cache** — this does NOT currently exist as hand-rolled code. Today,
   Gradle's own transform-cache machinery (keyed automatically off `@Input kettleVersion`/`scalaVersion` +
   the input artifact's content hash, thanks to `@CacheableTransform` + `PathSensitivity.NONE`) is the ONLY
   cache — there is no explicit path/naming helper to "extract". Per v1.3 research (SUMMARY.md's single
   biggest new recommendation): neither sbt 1.x nor scala-cli gives Kettle a free, Gradle-transform-cache
   equivalent, so this phase must DESIGN AND BUILD a new, standalone cache format Phases 27+ can use
   directly — this is genuinely new code, not extraction, even though it lives in the same "shared support"
   module for packaging convenience.

Explicitly NOT in scope for Phase 25: any sbt/Mill/scala-cli-specific code, any change to
`kettle-consumer`'s own `src/main` (its CLI contract — `ConsumerMain <plainJar> <outJar>
[classpathRoot...]` — is frozen), any change to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-metadata-frontend`.

</domain>

<decisions>
## Implementation Decisions

### Module shape and location

- New Gradle module: `kettle-consumer-support`, sibling to `kettle-consumer` and `kettle-gradle-plugin` at
  the repo root (own `build.gradle.kts`, added to `settings.gradle.kts`'s `include(...)` list and to root
  `build.gradle.kts`'s `publishableModules` — mirroring exactly how `kettle-metadata-frontend` and
  `kettle-consumer` were added in Phase 23, `23-01-SUMMARY.md`).
- Package: `dev.kettle.consumer.support` (mirrors `kettle-consumer`'s own `dev.kettle.consumer` package,
  signals "supporting library for consumer-side delivery", not a build-tool-specific namespace).
- Purity guard: add a `checkConsumerSupportPurity` task mirroring `kettle-consumer`'s existing
  `checkConsumerPurity` (denylist `gradle-api-`, `gradle-test-kit-`, `gradle-installation-beacon-`,
  `gradle-core-api-`, `gradle-base-services-`) — this module must stay usable from a non-Gradle build tool
  (sbt/Mill/scala-cli in later phases), so it must never accidentally pick up a Gradle API dependency.
  Wire into `check`.
- Dependency direction: `kettle-consumer-support` depends on NOTHING project-internal (no
  `kettle-consumer`, no `kettle-model`) — it is a pure, small, standalone library (jar classification is
  pure `java.util.zip.ZipFile` + byte-scanning; the cache is pure `java.nio.file`/`java.security.MessageDigest`
  code). `kettle-gradle-plugin` gains a new `implementation(project(":kettle-consumer-support"))` dependency
  (or `api`, planner's call based on whether Gradle-side code needs the types at its own public surface —
  it currently doesn't, so `implementation` is the default assumption unless a task finds otherwise).

### Jar classifier — verbatim hoist

- Two public functions, same semantics, same three-signal logic as the current
  `KettleDerivedJarTransform` companion object:
  - `fun carriesKotlinMetadata(jar: File): Boolean` — the `kotlin/Metadata` constant-pool byte-scan.
  - `fun isKotlinRuntimeJar(jar: File): Boolean` — the three-signal denylist (filename prefix OR
    `Kotlin-Runtime-Component:` manifest line OR `META-INF/kotlin-stdlib*.kotlin_module` entry).
  Suggested home: an object `KotlinJarClassifier` in `kettle-consumer-support` (planner may rename; the
  point is one canonical implementation, not the exact identifier). Keep the `KOTLIN_RUNTIME_JAR_NAME_PREFIXES`/
  manifest/module-entry constants exactly as they are today (verbatim values, not just verbatim logic —
  the `24-03`-derived denylist has already been measured against real Arrow/stdlib jars; do not "improve"
  it in this phase).
- `KettleDerivedJarTransform.transform()` calls `KotlinJarClassifier.isKotlinRuntimeJar(input)` /
  `.carriesKotlinMetadata(input)` instead of its own private methods; the private methods and the
  companion-object constants/functions are DELETED from `KettleDerivedJarTransform.kt` once the call sites
  are updated (no dead duplicate left behind).
- Unit tests move/are added in `kettle-consumer-support`'s own test source set, exercised against REAL jar
  fixtures (a real Kotlin-compiled toy jar carrying `@Metadata`, a real non-Kotlin jar, and ideally a copy
  of the existing Kotlin-runtime-jar test fixtures `StdlibPassThroughTest` already built for 24-03) — never
  mocks. `kettle-gradle-plugin`'s own `StdlibPassThroughTest`/`ConsumerTransformSanityProbeTest` etc. must
  keep passing unmodified (SHARE-03) — they exercise the classifier indirectly through the transform, which
  now just delegates.

### Shared cache — new design

- Format: `(jarContentHash: String, kettleVersion: String, scalaVersion: String) -> derivedJarPath: Path`.
  `jarContentHash` is a SHA-256 hex digest of the ORIGINAL (not derived) jar's full bytes — the same
  identity signal Gradle's `@CacheableTransform` + `PathSensitivity.NONE` already keys on for the Gradle
  path, so a future cross-tool cache-hit-rate comparison stays meaningful.
- On-disk layout: a single cache-root directory (caller-supplied, e.g. `~/.kettle/consumer-cache` as the
  suggested default — planner's call on the exact default path, but it MUST be caller-overridable, never
  hardcoded to a Gradle-specific location) containing one derived jar per
  `<jarContentHash>-<kettleVersion>-<scalaVersion>.jar` (or an equivalent nested-directory scheme — planner's
  call; the requirement is that the SAME cache root, reused across multiple invocations, produces a cache
  hit without any build-tool-specific state).
- API shape (planner's call on exact signatures): something like
  `DerivedJarCache.lookup(jarContentHash, kettleVersion, scalaVersion): Path?` (returns null/None on miss)
  and `DerivedJarCache.store(jarContentHash, kettleVersion, scalaVersion, derivedJarBytes): Path` (writes
  and returns the stored path). Must be safe under concurrent-process access at a basic level (e.g.
  write-to-temp-then-atomic-rename) — Phases 27/28's own build-tool-daemon-hazard testing will exercise
  concurrency further; this phase proves the format and a single-process round-trip, not concurrency
  hardening.
- Phase 25 does NOT wire this cache into `kettle-gradle-plugin` — Gradle already has its own, better,
  transform-level cache and must keep using it unmodified (SHARE-03's "zero regression" bar). The shared
  cache exists in `kettle-consumer-support` purely so Phases 27 (sbt) and 28 (Mill) can consume it directly
  without inventing their own format independently. Prove it via a real on-disk write-then-read round-trip
  test in `kettle-consumer-support`'s own test suite (SHARE-02's acceptance bar) — no build-tool integration
  needed to prove it here.

### Claude's Discretion

- Exact class/object names inside `kettle-consumer-support` (as long as the module is named exactly
  `kettle-consumer-support` and the package is `dev.kettle.consumer.support`, per the locked decisions
  above).
- Exact default cache-root path and whether `store`/`lookup` take a `Path` or a `File` (match this
  project's existing style — `kettle-consumer`'s `DerivedJarAssembler` and `KettleDerivedJarTransform` both
  use `java.io.File` in their public surfaces, so default to `File` for consistency unless a concrete reason
  favors `java.nio.file.Path`).
- Whether `kettle-gradle-plugin`'s new dependency on `kettle-consumer-support` is `api` or `implementation`
  — default `implementation` per the reasoning above, upgrade to `api` only if a task discovers Gradle-side
  code needs to expose `kettle-consumer-support` types on its own public API surface.

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### The exact code being extracted
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt` — the
  ENTIRE current classifier implementation (lines 117-195), the transform's call sites (lines 85, 100), and
  the `@CacheableTransform`/`@Input`/`Parameters` shape that is the reference for what Gradle's OWN cache
  already does automatically (this phase must not duplicate or interfere with it — SHARE-03).
- `kettle-gradle-plugin/build.gradle.kts` — current `checkConsumerPurity`-equivalent pattern lives on
  `kettle-consumer/build.gradle.kts`; read that file for the exact denylist-scan idiom to mirror in
  `checkConsumerSupportPurity`.
- `kettle-consumer/build.gradle.kts` — the `checkConsumerPurity` task implementation to mirror exactly
  (same four-classpath-scan idiom: `compileClasspath`+`runtimeClasspath`+`testCompileClasspath`+
  `testRuntimeClasspath`, same denylist).
- Root `build.gradle.kts`'s `publishableModules` list and `settings.gradle.kts`'s `include(...)` list — the
  exact places `kettle-metadata-frontend` and `kettle-consumer` were added in Phase 23 (23-01); add
  `kettle-consumer-support` the same way.

### Research grounding this phase's cache-design decision
- `.planning/research/SUMMARY.md` §"Recommended Stack" and §"Architecture Approach" — the "none of the
  three tools give Kettle a free... cache" finding and the `kettle-consumer-support` module recommendation.
- `.planning/research/ARCHITECTURE.md` — full per-tool caching-strategy detail (which tool needs the shared
  cache vs. can use its own native mechanism).

### Existing test-fixture precedent to reuse, not reinvent
- `kettle-gradle-plugin/src/test/.../StdlibPassThroughTest.kt` (Phase 24-03) — the real Kotlin-runtime-jar
  fixtures already built to exercise `isKotlinRuntimeJar`'s three signals independently; reuse/copy these
  fixtures for `kettle-consumer-support`'s own unit tests rather than building new ones from scratch.

No external specs beyond the above — this phase's scope is fully captured by the roadmap's 4 success
criteria (SHARE-01/02/03) plus the decisions above.

</canonical_refs>

<specifics>
## Specific Ideas

- Roadmap's 4th success criterion is explicit: "The shared cache format... is exercised by a real on-disk
  write-then-read round-trip test, independent of any specific build tool" — this is the falsifiable bar
  for SHARE-02, satisfiable entirely within `kettle-consumer-support`'s own test suite, no sbt/Mill needed.
- SHARE-03's "zero regression" bar should be proven by literally re-running `kettle-gradle-plugin`'s full
  existing test suite (including the real-Arrow CVALID-01/02-adjacent tests) after the refactor and
  confirming identical pass/fail — not just "the refactored code compiles."

</specifics>

<deferred>
## Deferred Ideas

- Wiring the shared cache into any actual build-tool plugin — that's Phase 27 (sbt) and Phase 28 (Mill).
- Deciding sbt major-version scope, classloader isolation strategy, or the shadow-Maven-repo idea — that's
  Phase 26 (Foundation Spikes), which depends on this phase but is a separate concern.
- Any performance/concurrency hardening of the shared cache beyond a basic atomic-write — flagged in
  `.planning/REQUIREMENTS.md`'s v2 section only implicitly; Phases 27/28 will surface if more is needed.

</deferred>

---

*Phase: 25-shared-consumer-support-extraction*
*Context authored: 2026-09-06 (autonomous, standing milestone-lifecycle authority)*
