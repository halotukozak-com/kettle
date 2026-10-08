# Architecture Research

**Domain:** Multi-dimension (Kotlin × Scala) CI test-matrix integration into an existing Gradle multi-module
Kotlin-to-Scala-3-TASTY compiler project (Kettle)
**Researched:** 2026-10-08
**Confidence:** HIGH for the mechanism/integration-point findings (verified by reading real
`build.gradle.kts`/`gradle.properties`/`settings.gradle.kts`/`ci.yml`/`scripts/blanket-gate.sh`/test-support
source, plus a real `.pom` read off disk for kctfork's own transitive dependency); MEDIUM for the exact
kctfork↔Kotlin-release pairing (WebFetch against GitHub's releases page, not Context7 — no kctfork library
entry exists there); LOW/flagged for whether forcing an exact 1.9.25 patch inside the nearest kctfork release
actually works (unmeasured, exactly the open question a spike must close).

This research departs from the template's generic web-app shape where the domain itself doesn't fit it (no
users/requests/scaling-to-1M-users axis here) — sections are relabelled to fit a build/CI-matrix domain, per
the template's own guidance to match the actual project's conventions.

## Standard Architecture

### System Overview — TWO independent version knobs, today coupled only by convention

The single most important finding: **Kettle today has two separate "which real kotlinc runs" knobs, not
one**, and they are currently kept compatible only by a human choosing matching values, not by any Gradle
mechanism that enforces agreement. This is the crux of the whole research question.

```
┌───────────────────────────────────────────────────────────────────────────────────┐
│  gradle.properties: kettleKotlinVersion=2.4.0   (VERSCFG-02, -PkotlinVersion=<X>)  │
└───────────────────────────────────────────────────────────────────────────────────┘
        │                              │                              │
        │ (A) settings.gradle.kts      │ (B) kettle-compiler-plugin/  │ (D) KettleSampleProject's
        │ pluginManagement: KGP        │ build.gradle.kts & kettle-   │ GradleRunner fixture,
        │ version — recompiles         │ gradle-plugin/build.gradle   │ system property
        │ EVERY Kettle module          │ .kts: compileOnly/testImpl   │ "kettle.kotlinVersion"
        │ (kettle-util/model/mapper/   │ ("org.jetbrains.kotlin:      │
        │ tasty-emitter/metadata-      │  kotlin-compiler:$v") — the │
        │ frontend/compiler-plugin/    │ @ExperimentalCompilerApi SPI │
        │ consumer/consumer-support/   │ Kettle's OWN registrar/      │
        │ gradle-plugin/testkit/       │ command-line-processor code  │
        │ runtime/coroutines-runtime)  │ is WRITTEN AGAINST and       │
        │                              │ COMPILED against             │
        ▼                              ▼                              ▼
  Kettle's own src/main           KettlePluginRegistrar /        a nested real Gradle
  Kotlin source gets              KettleCommandLineProcessor     build's own dependency
  COMPILED by whichever           are COMPILED against this      resolution picks up
  KGP version this is             exact SPI shape — but this     this stdlib version
                                  is NOT the compiler INSTANCE
                                  that actually RUNS at test time

┌───────────────────────────────────────────────────────────────────────────────────┐
│  gradle/libs.versions.toml: kctfork = "0.13.0"   (a version-catalog alias —        │
│  currently a SINGLE hardcoded version, NOT property-overridable)                  │
└───────────────────────────────────────────────────────────────────────────────────┘
        │
        │ kctfork 0.13.0's OWN real Maven POM (verified by reading the actual downloaded
        │ .pom from the Gradle cache, not assumed) hard-pins, as its own transitive
        │ `compile`-scope dependency:
        │   org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.0
        │   org.jetbrains.kotlin:kotlin-stdlib:2.4.0
        ▼
  THIS is the actual live in-process kotlinc instance kctfork's `KotlinCompilation().compile()`
  spins up and drives (KettleCompilation.kt, kettle-compiler-plugin/src/test/.../support/
  KettleCompilation.kt) — the one that ACTUALLY performs every differential/acceptance test's
  "compile these .kt sources with KettlePluginRegistrar attached" step.

TODAY: these two knobs happen to agree (both effectively "2.4.0") only because a human picked
kctfork 0.13.0 BECAUSE its own pinned kotlin-compiler-embeddable happens to equal
kettleKotlinVersion's value — gradle.properties' own VERSCFG-02 comment says this explicitly:
"They are deliberately NOT independently overridable... a build could otherwise compile against
one API shape while kctfork loads a different compiler at runtime." There is no Gradle-level
assertion that catches a drift between them if someone bumps one without the other — this already
is Kettle's highest-risk coupling, and the v2.2 matrix multiplies it by 3.
```

### Component Responsibilities

| Component | Responsibility | Current version-knob behavior (verified) |
|-----------|----------------|------------------------|
| `settings.gradle.kts` `pluginManagement` | Declares the Kotlin Gradle Plugin version that compiles **every** Kettle module's own `src/main`/`src/test` | Reads `kotlinVersion` (fallback `kettleKotlinVersion`) via `providers.gradleProperty(...)` — the only file reachable from settings scope, because version catalogs are explicitly unreachable there |
| `kettle-compiler-plugin/build.gradle.kts` | Declares the `@ExperimentalCompilerApi` SPI (`kotlin-compiler:$kotlinVersion`) Kettle's own `KettlePluginRegistrar`/`KettleCommandLineProcessor` are compiled against, AND the `kctfork` test dependency that drives an actual in-process kotlinc | Hand-built coordinate string (not a catalog alias) for `kotlin-compiler`, so it genuinely reads `-PkotlinVersion`; `kctfork` is still `libs.kctfork.core`, a catalog alias — **not** property-overridable today |
| `kctfork` (`dev.zacsweers.kctfork:core`, `KettleCompilation.kt`) | Runs a real kotlinc **in-process** with Kettle's registrar attached, via `KotlinCompilation().compile()` | Brings its own hard-pinned `kotlin-compiler-embeddable` + `kotlin-stdlib` transitively (verified from the real `.pom`) — the version is baked into which kctfork release is chosen, completely independent of `kettleKotlinVersion` |
| `kettle-gradle-plugin/build.gradle.kts` | Delivers the compiler-plugin to a real consumer Gradle build (`KotlinCompilerPluginSupportPlugin`) and runs a nested real `GradleRunner` functional-test build | Same hand-built `kotlinVersion` property pattern; feeds `kettle.kotlinVersion` system property into the nested build |
| `kettle-metadata-frontend` (consumer-side path) | Reads already-compiled `.class` + `@kotlin.Metadata` bytes — **no live kotlinc dependency at all** | Its real production dependency `kotlin-metadata-jvm` is pinned **independently** of `kettleKotlinVersion` (currently also 2.4.0 by coincidence, per its own libs.versions.toml comment) — version-skew tolerance (`EXTRACT-04`, `MetadataReader.readMetadataLenient`) is a pure byte-format reader concern, unrelated to either knob above |
| `kettle-testkit` (`skewFixture`/`skewFixtureKt19Jar`) | Builds real fixture jars with a genuinely different real kotlinc, for the metadata-frontend path | **Phase 24's already-proven THIRD mechanism**: resolves `org.jetbrains.kotlin:kotlin-compiler:1.9.25` (full CLI jar, not embeddable) as a plain Maven coordinate and invokes `K2JVMCompiler` directly via Gradle `JavaExec` — entirely decoupled from both `kettleKotlinVersion` and `kctfork` |
| `.github/workflows/ci.yml` | Generates the Scala 3 matrix FROM `gradle.properties` (`fromJson`), runs one `build` job per leg | Today **one dimension only** (`scala3-version`); Kotlin is exercised at a single fixed value every CI run, never matrixed |
| `scripts/blanket-gate.sh` | Hand-run, worktree-parallel, two-leg (`lts`/`latest`) full `check` gate | Hardcodes exactly two named legs (`lts_version`/`latest_version` read from `gradle.properties`); has no Kotlin dimension at all today — adding one is a structural rewrite, not a parameter tweak |

## Recommended Project Structure (what's NEW vs MODIFIED)

```
gradle.properties                          # MODIFIED — kettleKotlinVersion becomes 3 values (a
                                            #   matrix list), likely kettleKotlinVersions=1.9.25,2.0.21,2.4.0
                                            #   (mirroring how kettleScalaLtsVersion/kettleScalaLatestVersion
                                            #   are two separate named keys, not one list — precedent favors
                                            #   3 NAMED keys over a CSV list, see Pattern 1 below)
                                            # NEW — a kctfork-version-per-Kotlin-line mapping (kctfork's own
                                            #   release numbering does NOT track Kotlin's, see Pattern 2)

gradle/libs.versions.toml                  # MODIFIED — kctfork alias removed/replaced by the same
                                            #   hand-built-coordinate-string pattern kettleKotlinVersion
                                            #   already uses (a catalog alias cannot hold 3 values any
                                            #   more than it could hold kettleKotlinVersion's 3 values)

kettle-compiler-plugin/build.gradle.kts    # MODIFIED — kctfork test dependency becomes a hand-built
                                            #   coordinate string read from a new property, moved in
                                            #   LOCKSTEP with kotlinVersion per invocation (never
                                            #   independently settable — same VERSCFG-02 discipline)

kettle-testkit/build.gradle.kts            # MODIFIED (extended, not rewritten) — the EXISTING
                                            #   skewFixture/skewFixtureKt19Jar JavaExec pattern (Phase 24)
                                            #   gains a third real-kotlinc CLI leg (2.0.21), reusing the
                                            #   identical K2JVMCompiler-via-JavaExec mechanism already
                                            #   proven — NO new mechanism needed here

scripts/blanket-gate.sh                    # MODIFIED (structural) — today's lts/latest-named 2-leg
                                            #   script becomes a generic N-leg loop (6 legs: 3 Kotlin ×
                                            #   2 Scala), each still its own worktree + GRADLE_USER_HOME
                                            #   + backgrounded job; the hand-written "lts"/"latest"
                                            #   variable pairs do not scale to 6 without a real rewrite

.github/workflows/ci.yml                   # MODIFIED — the existing "resolve Scala 3 matrix" job
                                            #   pattern (read gradle.properties → emit JSON array →
                                            #   strategy.matrix) gets a SECOND, parallel "resolve Kotlin
                                            #   matrix" job; the `build` job's strategy.matrix becomes
                                            #   2-dimensional (Cartesian product), 6 jobs instead of 2

.planning/milestones/v2.2-phases/NN-spike/ # NEW — a dedicated ground-truth spike phase (see Build
                                            #   Order below), following the Phase 19/26/70 precedent
                                            #   exactly: measure before committing to the mechanism above
```

### Structure Rationale

- **`gradle.properties` as 3 named keys, not a CSV list:** the existing Scala dimension already
  establishes the project's own convention — `kettleScalaLtsVersion` / `kettleScalaLatestVersion` are two
  separate keys, each independently `-P`-overridable for a single invocation, not one
  `kettleScalaVersions=X,Y` list. `ci.yml`'s matrix-generation step and `blanket-gate.sh` both already parse
  `gradle.properties` with a `grep -E '^key='` one-liner — a list value would need a second parsing step
  (split on comma) duplicated in both places; 3 named keys keeps every existing parse site working with the
  same one-line `grep` pattern, just three greps instead of two.
- **kctfork version must move in lockstep with Kotlin version, never independently** — this is a literal
  restatement of VERSCFG-02's own existing rule for `kotlin-compiler`, extended to cover the artifact kctfork
  itself resolves transitively. A kctfork-version-to-Kotlin-line mapping table is new, unavoidable metadata
  (see Pattern 2) because kctfork's own release numbers (`0.4.1`, `0.6.0`, `0.13.0`) don't derive from or
  equal the Kotlin versions they target.
- **`kettle-testkit`'s skew-fixture mechanism is extended, not replaced:** Phase 24 already built and proved
  (real, shipped, CI-green since v1.2) a JavaExec-based direct-CLI-invocation mechanism for running a second
  real kotlinc without touching the Kotlin Gradle Plugin at all. This is the RIGHT reusable building block for
  the consumer-side (`kettle-metadata-frontend`) matrix leg specifically because it never needs kctfork, never
  needs the whole-repo KGP-version swap, and can run all 3 Kotlin lines' fixture builds inside a SINGLE Gradle
  invocation (they're just 3 independent `JavaExec` tasks) — a materially cheaper mechanism than the
  compiler-plugin path's "whole separate build invocation per leg" requirement.

## Architectural Patterns

### Pattern 1: Gradle-property-driven single-invocation leg selection (existing, VERSCFG-01/02)

**What:** Every cross-cutting version dimension lives in `gradle.properties` as the single source of truth,
never duplicated as a literal anywhere else (`ci.yml` even has a dedicated CI step, "Assert no Kotlin or
Scala 3 version literal is hardcoded outside gradle.properties," that fails the build if one leaks). A
`-P<name>Version=<X>` Gradle project property overrides the default for exactly one invocation; nothing is
matrixed inside a single `./gradlew` call.

**When to use:** Any new cross-cutting dimension (this is precisely the v2.2 Kotlin dimension). Already true
for Scala (`kettleScalaLtsVersion`/`kettleScalaLatestVersion`, `-PscalaTestVersion`) and for Kotlin
(`kettleKotlinVersion`, `-PkotlinVersion`) — the v2.2 work is extending Kotlin from "one value, never
matrixed" to "three values, matrixed outside the build" (CI workflow matrix + `blanket-gate.sh` loop), not
inventing a new mechanism inside Gradle itself. A single Gradle invocation builds and tests exactly ONE
Kotlin×Scala combination; the matrix is **external** orchestration (CI's `strategy.matrix`, the gate script's
per-leg worktree loop), never a Gradle task that iterates internally.

**Trade-offs:** Clean, already-proven, zero new Gradle-internal complexity. Cost: every leg is a full
separate `./gradlew` invocation (own daemon warm-up, own dependency resolution, own compile of every Kettle
module) — 6 legs is a real wall-clock multiplier, which is exactly why Requirement scope explicitly calls out
needing "a CI/Gradle mechanism to run the full Kotlin×Scala Cartesian product without an unbounded wall-clock
blowup" (see Scaling/Matrix-Growth section below).

**Example (existing code, `kettle-compiler-plugin/build.gradle.kts`):**
```kotlin
val kotlinVersion: String = (findProperty("kotlinVersion") as String?)
    ?: (findProperty("kettleKotlinVersion") as String?)
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")
dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion")
}
```

### Pattern 2: A pinned-tool's own release-to-target-version mapping (NEW, needed for kctfork)

**What:** Some tools (kctfork) release in lockstep with the thing they wrap (Kotlin), but their own version
numbers don't equal or derive from the wrapped tool's version. Verified real mapping (WebFetch against
`github.com/zacsweers/kotlin-compile-testing/releases`, cross-checked against the real downloaded
`core-0.13.0.pom`):

| kctfork release | Its own pinned `kotlin-compiler-embeddable` | Matches a v2.2 matrix leg? |
|---|---|---|
| `0.3.0` | `1.9.0` | close to, not exactly, `1.9.25` |
| `0.4.0` | `1.9.20` | close to, not exactly, `1.9.25` |
| `0.4.1` | `1.9.23` | **closest available to the `1.9.25` leg** — no kctfork release targets `1.9.25` exactly |
| `0.5.0` | `2.0.0` | close to, not exactly, `2.0.21` |
| `0.6.0` | `2.0.21` | **exact match for the `2.0.21` leg** |
| `0.13.0` | `2.4.0` | **exact match for the `2.4.x` leg (today's pin)** |

(Also verified: kctfork `0.10.0`+ "Remove support for Kotlin `1.x`. Only Kotlin 2.x is supported now" — this
is itself a load-bearing fact: it is architecturally impossible to run the `1.9.x` leg's in-process
compilation with any kctfork release newer than `0.9.x`, confirming the project's existing "KNOWN CEILING"
comment in `gradle.properties` is real and already anticipates exactly this.)

**When to use:** Whenever the matrix needs kctfork specifically (the `kettle-compiler-plugin` in-process
test suite). A small, explicit, hand-maintained mapping (Kotlin line → kctfork version) is required — there
is no formula. The `2.0.21` and `2.4.0` legs get an **exact** kctfork-release match; the `1.9.25` leg does
NOT — the nearest release (`0.4.1`) bundles `1.9.23`, two patches behind. Whether a same-minor-line
dependency-resolution force (`1.9.23` → `1.9.25`, NOT a cross-major force) inside kctfork `0.4.1` actually
still works is unmeasured and is exactly the kind of fact this project's own spike-first discipline exists to
check before committing to a design — the delta is a patch bump within the same 1.9 line, a much smaller risk
than the cross-major force the `gradle.properties` comment already warns against, but still unverified.

**Trade-offs:** New maintenance burden (the mapping must be revisited whenever a Kotlin or kctfork version
changes), but there is no alternative — kctfork's own public stance ("the fork can only support one
kotlin-compiler-embeddable version at a time") rules out any single-kctfork-version approach for a 3-line
Kotlin matrix.

### Pattern 3: Direct CLI-compiler JavaExec invocation, bypassing both KGP and kctfork (existing, Phase 24)

**What:** For code that only needs to be COMPILED by a specific real kotlinc (not run in-process with a
compiler plugin attached), resolve the plain `org.jetbrains.kotlin:kotlin-compiler:<version>` CLI jar (not
`-embeddable`) as an ordinary Maven dependency and invoke `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` via a
Gradle `JavaExec` task, with `-no-stdlib` plus an explicit matching stdlib on `-classpath`. Already real,
shipped, CI-green code (`kettle-testkit/build.gradle.kts`'s `skewFixture`/`skewFixtureKt19Jar`, built for
v1.2 Phase 24's CVALID-02 version-skew slice, 1.9.25 vs 2.4.0).

**When to use:** The `kettle-metadata-frontend` consumer-side path's matrix need — it never touches a live
kotlinc at extraction time (ASM + `kotlin-metadata-jvm` only), so the ONLY new-real-kotlinc need here is
building fixture jars with 3 different real compilers. This mechanism already handles that, for the two
endpoints (1.9.25, 2.4.0) proven in Phase 24; extending it to a third line (2.0.21) is adding one more
resolvable configuration + one more `JavaExec` task of the identical shape, not new design.

**Trade-offs:** Completely decoupled from `kettleKotlinVersion`/KGP/kctfork — all 3 fixture variants can be
built inside ONE Gradle invocation (they're independent tasks, not alternative leg selections), which is
strictly cheaper than the compiler-plugin path's per-leg-full-invocation requirement. The limitation: this
only produces compiled `.class` + `@Metadata` bytes for the metadata-frontend to read — it says nothing about
whether `kettle-compiler-plugin`'s own IR-extraction surface (which DOES need a live attached compiler)
works across the same 3 lines.

## Data Flow — which path needs which mechanism, and why they diverge

### Compiler-plugin path (kctfork-bound, the hard case)

```
-PkotlinVersion=1.9.25  (single Gradle invocation, one leg)
    ↓
settings.gradle.kts pluginManagement → Kotlin Gradle Plugin 1.9.25
    ↓ (recompiles EVERY Kettle module's own src/main/src/test, incl. kettle-compiler-plugin itself)
kettle-compiler-plugin/build.gradle.kts:
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:1.9.25")   ← SPI shape Kettle's registrar compiles against
    testImplementation(<kctfork release resolved from the NEW Kotlin→kctfork mapping, e.g. 0.4.1>)
    ↓
kctfork 0.4.1's own transitively-pinned kotlin-compiler-embeddable:1.9.23 (NOT 1.9.25 — nearest available)
    ↓
KettleCompilation.compile(...) → KotlinCompilation().compile()
    ↓ (the REAL in-process kotlinc instance that actually runs KettlePluginRegistrar)
differential/acceptance test assertions (IR-extraction correctness for THIS Kotlin line)
```

### Consumer-side / metadata-frontend path (kctfork-free, the easy case)

```
kettle-testkit/build.gradle.kts (single Gradle invocation, ALL 3 lines simultaneously — no leg looping needed)
    ↓
kotlin19Compiler / (NEW) kotlin20Compiler / kotlinPinnedCompiler configurations
    resolve org.jetbrains.kotlin:kotlin-compiler:{1.9.25, 2.0.21, 2.4.0} directly, Maven coordinate only
    ↓
JavaExec → K2JVMCompiler, 3 independent tasks, 3 real compiled fixture jars
    ↓
kettle-metadata-frontend's MetadataReader.readMetadataLenient(...)
    ↓ (kotlin-metadata-jvm:2.4.0, PINNED, independent of kettleKotlinVersion — already proven in
       v1.2 Phase 24 to read BOTH a 1.9.25-produced and a 2.4.0-produced @Metadata cleanly)
EXTRACT-04 already satisfies whatever this matrix needs — zero new tolerance code
```

### Key Data Flows

1. **Why the two paths need genuinely different new work:** the compiler-plugin path's mechanism
   (kctfork-in-process) is the ONLY one of the two that requires a brand-new per-leg lockstep version
   coupling (Pattern 2) and a brand-new full-build-per-leg CI/gate structure. The consumer-side path's
   mechanism (Pattern 3) already exists, already handles exactly this kind of skew, and needs only a routine
   extension (one more fixture variant), confirmed by direct source read of `kettle-testkit/build.gradle.kts`
   lines ~380-420 and `MetadataReader.kt`.
2. **Why `EXTRACT-04` doesn't need new design work:** `kotlin-metadata-jvm`'s `readLenient` behavior is a
   pure byte-format reader concern, entirely decoupled from which live kotlinc produced the bytes. It was
   already measured (Phase 19/24) to handle metadata versions both older (1.9.x-era `mv`) and synthetically
   newer than its own pin — the 3-line matrix doesn't introduce any new `mv` value `readLenient` hasn't
   already been proven against in this exact repo.

## Matrix-Growth Considerations (the template's "Scaling" section, reframed for this domain)

| Scale | Architecture adjustment |
|-------|--------------------------|
| Today: 1 Kotlin value × 2 Scala legs, 2 total CI jobs | Single Scala-only `strategy.matrix`; `blanket-gate.sh` hardcodes 2 named legs (`lts`/`latest`) |
| v2.2 target: 3 Kotlin lines × 2 Scala legs, 6 total CI jobs/gate legs | `ci.yml` needs a 2-dimensional `strategy.matrix` (Cartesian product via a second `fromJson` matrix-resolution job); `blanket-gate.sh` needs a generic N-leg loop, not 2 named variables — a genuine structural rewrite of the script, not a parameter addition |
| If a 4th Kotlin line or 3rd Scala leg is later added | The property-per-key + mapping-table pattern (Patterns 1/2) scales linearly by adding one more named `gradle.properties` key + one more mapping-table row; the CI/gate mechanism (once rewritten to be N-ary for v2.2) needs no further structural change |

### Matrix-Growth Priorities

1. **First bottleneck: wall-clock.** 6 full `./gradlew check`-equivalent invocations (vs today's 2) is a
   ~3x wall-clock multiplier if run fully sequentially. The existing `blanket-gate.sh` worktree-parallel
   pattern (today: 2 concurrent legs) is the right mechanism to extend — but 6 concurrent legs each running
   a full `check` is a real CPU/memory contention risk on a single dev machine (`org.gradle.jvmargs=-Xmx4g`
   per daemon × 6 concurrent worktrees); this is itself worth a small measured check (how many legs can
   actually run concurrently before thrashing) alongside the spike, not assumed safe at 6x.
2. **Second bottleneck: the kctfork/exact-patch-version gap.** If forcing `1.9.23→1.9.25` inside kctfork
   `0.4.1` doesn't work cleanly, the fallback (accept kctfork's own nearest bundled patch, `1.9.23`, instead
   of the user-requested `1.9.25` for the compiler-plugin path specifically, while the consumer-side path via
   Pattern 3 still uses the exact `1.9.25`) is a real, disclosable, honest-partial outcome this project has
   taken before (e.g. v1.5's "2/5 honestly disclosed PARTIAL" pattern) — not a blocker to redesign around.

## Anti-Patterns

### Anti-Pattern 1: Assuming `-PkotlinVersion` alone drives the compiler-plugin's test suite

**What people would do:** See that `kettleKotlinVersion`/`-PkotlinVersion` already exists and is described as
"the single Kotlin version knob," and assume looping it 3 ways is sufficient for the WHOLE matrix, including
`kettle-compiler-plugin`'s own kctfork-driven differential/acceptance tests.
**Why it's wrong:** Verified directly from kctfork's own real `.pom` — `kotlin-compiler-embeddable` is a
SEPARATE transitive dependency, hard-pinned by whichever kctfork release is in `libs.versions.toml`, utterly
unaffected by `-PkotlinVersion`. Changing `-PkotlinVersion` to `1.9.25` alone would leave kctfork still
driving a `2.4.0` in-process compiler — the test suite would still only ever exercise Kotlin 2.4.0's real
compiler behavior, silently making the "matrix" a no-op for this module specifically.
**Do this instead:** Treat kctfork's version as a SECOND property that must move in lockstep with
`kotlinVersion` via an explicit mapping table (Pattern 2), exactly as rigorously as `kotlin-compiler` itself.

### Anti-Pattern 2: Forcing kctfork's bundled `kotlin-compiler-embeddable` across a Kotlin MAJOR line

**What people would do:** Keep kctfork pinned at `0.13.0` and use Gradle's `resolutionStrategy.force(...)` or
a dependency constraint to override its transitive `kotlin-compiler-embeddable:2.4.0` down to `1.9.25`,
reasoning "it's just a version number."
**Why it's wrong:** `gradle.properties`' own existing VERSCFG-02 comment already names this exact failure
mode for the SINGLE-version case today: "overriding far past that will fail with classpath/
NoSuchMethodError-style internal-API errors, not with a clean diagnostic" — `@ExperimentalCompilerApi` has no
binary/source stability guarantee across Kotlin releases, and kctfork's own driver code is written against
one specific major's internal API shape (confirmed externally: kctfork `0.10.0`+ literally removed all K1
code paths — a `0.13.0`-vintage driver forced onto a `1.9.x` compiler is not just "a version mismatch," it is
calling APIs that may not exist in that compiler generation at all).
**Do this instead:** Use the actual kctfork release that targets that Kotlin line (Pattern 2) — never force
across a major/minor kctfork was never built against.

### Anti-Pattern 3: Building the CI/gate matrix mechanism before confirming the whole repo even compiles under older Kotlin lines

**What people would do:** Jump straight to rewriting `ci.yml`'s `strategy.matrix` and `blanket-gate.sh`'s
leg-loop, since "the Scala matrix precedent already shows the shape."
**Why it's wrong:** Swapping `kettleKotlinVersion` to `1.9.25`/`2.0.21` doesn't just affect
`kettle-compiler-plugin` — `settings.gradle.kts`'s `pluginManagement` block recompiles **every** Kettle
module's own `src/main` with that older Kotlin Gradle Plugin, including modules this milestone's own context
calls "Scala-version-agnostic by design" but never claims are verified Kotlin-1.9/2.0-compilable. Whether
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`/
`kettle-runtime`/`kettle-coroutines-runtime`'s own OWN SOURCE (not generated/derived code — Kettle's own
hand-written Kotlin) actually compiles under an older KGP is an unmeasured, falsifiable, foundational fact —
exactly the kind this project's own precedent (Phase 19 CSPIKE-01: "measured both foundation blockers
ground-truth... before any construct-specific work"; Phase 26 TSPIKE-01/02: "real measured scratch-project
spikes — not documentation assumptions"; Phase 70: "real measured kotlinc compiles... found `expect`/`actual`
fully resolves away... before either Kettle front-end observes it") always measures FIRST.
**Do this instead:** Run the ground-truth spike (see Build Order below) before writing any CI/gate matrix
code.

## Integration Points

### Files/properties/scripts this milestone touches (verified by direct read, not assumed)

| File | Current state (verified) | What v2.2 needs |
|------|---------------------------|------------------|
| `gradle.properties` | `kettleKotlinVersion=2.4.0` (one value); `kettleScalaLtsVersion`/`kettleScalaLatestVersion` (two named keys) | 3 named Kotlin keys (mirroring the Scala precedent) + a new kctfork-version-per-line mapping |
| `gradle/libs.versions.toml` | `kctfork = "0.13.0"` as a plain catalog alias (NOT property-overridable — confirmed, unlike every test-matrix version which deliberately avoids this file per its own header comment) | kctfork moves OUT of the catalog into a hand-built-coordinate-string pattern, read from a new Gradle property, exactly like `kettleKotlinVersion`/`kotlin-compiler` already are |
| `settings.gradle.kts` | `pluginManagement` reads `kotlinVersion`/`kettleKotlinVersion` via `providers.gradleProperty` | No change needed — already correctly reads whichever value `-PkotlinVersion` supplies per invocation |
| `kettle-compiler-plugin/build.gradle.kts` | `compileOnly`/`testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion")`; `testImplementation(libs.kctfork.core)` | kctfork line becomes a hand-built coordinate string driven off the new mapping, selected by whatever `kotlinVersion` resolved to this invocation |
| `kettle-gradle-plugin/build.gradle.kts` | Same `kotlinVersion` pattern; feeds `kettle.kotlinVersion` system property to a nested `GradleRunner` build | No new mechanism — already correctly parameterized; just needs to be exercised per leg |
| `kettle-testkit/build.gradle.kts` | `skewFixture`/`skewFixtureKt19Jar` — real `K2JVMCompiler`-via-`JavaExec` already proven for 1.9.25 vs 2.4.0 (Phase 24) | Extend with a third real-kotlinc (2.0.21) `JavaExec` task of the identical shape — routine, not novel |
| `kettle-metadata-frontend/build.gradle.kts` | `checkFrontendPurity` denylist already forbids `kotlin-compiler`/`kctfork` on ANY of its 4 classpaths | No change — this module structurally cannot and should not gain a live-kotlinc dependency; its matrix need is already served by Pattern 3's fixture-jar mechanism living in `kettle-testkit`, consumed as a FILE |
| `.github/workflows/ci.yml` | One `matrix` job (`resolve Scala 3 matrix`, reads `gradle.properties`, emits JSON) feeding one `build` job's 1-D `strategy.matrix` | A second, parallel `matrix`-resolution job for Kotlin lines; `build` job's `strategy.matrix` becomes 2-D (`kotlin-version` × `scala3-version`, 6 combinations); the existing "assert no hardcoded literal" and "assert resolved version" guard steps need to run per-leg against BOTH dimensions |
| `scripts/blanket-gate.sh` | Hardcoded `lts`/`latest` named legs, 2 worktrees, 2 background jobs, a 2-arm poll loop | Structural rewrite to a generic array-driven N-leg loop (6 legs) — explicitly flagged in the script's own header as "HAND-RUN ONLY... not wired into CI," so this is the right and ALREADY-intended single place to extend for local use, but it cannot be stretched from 2 named variables to 6 without a real refactor |
| `kettle-compiler-plugin/src/test/.../support/KettleCompilation.kt` | Calls `KotlinCompilation().compile()` unconditionally — no version-awareness of its own | Likely no code change — the version lives entirely in which kctfork is on the classpath; this file is already version-agnostic by construction (confirmed by reading it in full) |

### Internal Boundaries

| Boundary | Communication | Notes |
|----------|---------------|-------|
| `kettleKotlinVersion` property ↔ kctfork version | Must become a NEW explicit mapping (Gradle property or lookup block), not independent properties | Today's VERSCFG-02 comment already states they are "deliberately NOT independently overridable" for the SPI dependency — the v2.2 work must extend this same discipline to kctfork, which currently has NO such coupling at all (it's a bare catalog alias) |
| `kettle-compiler-plugin` path ↔ `kettle-metadata-frontend` path | None at build-tool level — structurally separate mechanisms (kctfork in-process vs. `JavaExec` CLI) | Confirmed by `checkFrontendPurity`'s own denylist: the metadata-frontend module is FORBIDDEN from ever resolving `kotlin-compiler`/`kctfork` on any classpath, so these two matrix needs cannot share a mechanism even if it seemed convenient to unify them |
| `blanket-gate.sh` (local) ↔ `ci.yml` (remote) | Deliberately divergent already (fail-fast local vs. `fail-fast: false` remote, documented in the script's own header) | The v2.2 rewrite of both should preserve this existing deliberate divergence, not attempt to unify the two orchestration layers |

## Build Order

**Ground-truth spike FIRST, matrix-mechanism build SECOND** — this follows the project's own established,
repeatedly-applied precedent (Phase 19 CSPIKE-01 for the entire v1.2 consumer-side path; Phase 26
TSPIKE-01/02 for sbt/Mill delivery; Phase 70 for KMP `expect`/`actual`) of measuring a new cross-cutting
dimension's real behavior before committing to a design, every time a milestone introduces one. v2.2's
Kotlin dimension is exactly this kind of cross-cutting addition, and it has a CONCRETE, already-identified,
unmeasured foundational risk — not a vague "let's be careful" gesture.

**Recommended spike scope** (the open questions this research could NOT resolve by reading code alone):

1. **Blocker A — whole-repo compilability:** does the ENTIRE Kettle module graph's own `src/main`/`src/test`
   Kotlin source actually compile under Kotlin Gradle Plugin `1.9.25` and `2.0.21` (not just `2.4.0`)? This is
   checked by literally running `./gradlew compileKotlin` (or `build`) across all modules with
   `-PkotlinVersion=1.9.25` / `-PkotlinVersion=2.0.21` once the 3-named-key property change is made, BEFORE
   touching kctfork at all. A real, fast, cheap, falsifiable first check.
2. **Blocker B — kctfork-per-line correctness:** with kctfork swapped to the mapped release (`0.4.1` for the
   `1.9.x` line, `0.6.0` for `2.0.21`), does at least one representative existing differential/acceptance
   test in `kettle-compiler-plugin` still pass end-to-end? This is the direct test of whether
   `KettlePluginRegistrar`/`KettleCommandLineProcessor`, compiled against the matching `kotlin-compiler:$v`
   SPI, actually registers and runs correctly against that older kctfork-bundled compiler instance.
3. **Blocker C — the exact-patch gap:** does forcing kctfork `0.4.1`'s bundled `kotlin-compiler-embeddable`
   from `1.9.23` up to the user-confirmed target `1.9.25` (same minor line, 2 patches newer) work cleanly, or
   does it need to be disclosed as an honest partial (the matrix's `1.9.x` leg effectively validates `1.9.23`,
   not exactly `1.9.25`)?
4. **Not a spike item — already resolved by this research:** the consumer-side (`kettle-metadata-frontend`)
   matrix need does NOT require a spike — Phase 24 already measured and shipped exactly this mechanism
   (Pattern 3) for 2 of the 3 target lines; extending it to the third (`2.0.21`) is routine, low-risk work
   that can proceed immediately, in parallel with the spike above if desired.

**Why build-order matters here specifically:** if Blocker A or B comes back NO-GO for `1.9.25` as a kctfork
target, the entire CI-workflow/`blanket-gate.sh` 2-D-matrix rewrite (Integration Points above) would need to
be redesigned around a different leg count or a documented partial-coverage disclosure (e.g., "the
compiler-plugin path's matrix covers `1.9.23`/`2.0.21`/`2.4.0`; the consumer-side path's matrix covers the
user-confirmed exact `1.9.25`/`2.0.21`/`2.4.0`") BEFORE that CI/script work is written, not after — exactly
the class of costly rework a spike-first order is meant to prevent.

## Sources

- Direct file reads (HIGH confidence, this repo): `gradle.properties`, `gradle/libs.versions.toml`,
  `settings.gradle.kts`, `build.gradle.kts` (root), `kettle-compiler-plugin/build.gradle.kts`,
  `kettle-gradle-plugin/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`,
  `kettle-testkit/build.gradle.kts`, `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/
  KettleCompilation.kt`, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt`,
  `.github/workflows/ci.yml`, `scripts/blanket-gate.sh`, `.planning/PROJECT.md`
- Direct artifact read (HIGH confidence): `dev.zacsweers.kctfork:core:0.13.0`'s real downloaded `.pom` from
  this repo's own `.gate-worktrees/gradle-home-*/caches/modules-2/files-2.1/dev.zacsweers.kctfork/` —
  confirms the hard transitive pin on `kotlin-compiler-embeddable:2.4.0`/`kotlin-stdlib:2.4.0`
- Prior-phase precedent (HIGH confidence, this repo): `.planning/milestones/v1.2-phases/
  19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` (spike-first methodology example; also the direct
  source of the `readLenient`/version-skew-tolerance policy this research confirms still applies)
- WebFetch (MEDIUM confidence — GitHub releases page, cross-checked against the real `.pom` for the one
  overlapping data point, `0.13.0`↔`2.4.0`, which matched exactly): `github.com/zacsweers/
  kotlin-compile-testing/releases` — kctfork's own per-release Kotlin-compiler-embeddable version history,
  and its explicit "only one kotlin-compiler-embeddable version at a time" / "Remove support for Kotlin 1.x"
  policy statements
- WebSearch (MEDIUM confidence, corroborated by two independent query results): current exact final patch
  versions for the EOL `1.9.x` (`1.9.25`) and `2.0.x` (`2.0.21`) Kotlin lines

---
*Architecture research for: Kettle v2.2 Kotlin Version Matrix*
*Researched: 2026-10-08*
