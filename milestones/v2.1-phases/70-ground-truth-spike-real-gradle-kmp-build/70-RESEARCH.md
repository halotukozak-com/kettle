# Phase 70: Ground-Truth Spike — Real Gradle KMP Build - Research

**Researched:** 2026-10-06
**Domain:** Real Gradle `kotlin("multiplatform")` build mechanics, driven through Kettle's own unmodified
`kettle-gradle-plugin`/`kettle-compiler-plugin`, to close the one residual empirical gap the milestone's own
upstream research (`STACK.md`/`ARCHITECTURE.md`/`SUMMARY.md`) explicitly flagged and deferred to this phase.
**Confidence:** HIGH for what the real build must look like and how this project already builds this exact
kind of spike (direct precedent read in full); MEDIUM for what the real Gradle build will actually find,
since — by this project's own research-session finding — no probe to date has driven a real
`kotlin("multiplatform")` Gradle module through the real `kettle-gradle-plugin`/`kettle-compiler-plugin`.

## Summary

This phase has no new technology to adopt and no new library to select — every tool it needs
(`kotlin("multiplatform")` Gradle plugin, `linuxX64()` Kotlin/Native target, ASM, `kotlin-metadata-jvm`,
JUnit 5, Gradle TestKit's `GradleRunner`) is either already a transitive dependency of the real Kotlin Gradle
Plugin this repo already applies, or already used by an existing committed test in this exact module. The
work is almost entirely mechanical: extend this project's own, already-proven "write a throwaway sample
project to a `@TempDir`, run it through a real `GradleRunner`, assert on the real task graph and real output"
pattern (`KettleSampleProject` / `KettleGradlePluginFunctionalTest`) to a `kotlin("multiplatform") { jvm() }`
module, then to the same module with `linuxX64()` added. No committed test anywhere in this repo today
builds a real Gradle KMP module — this is a new fixture, not a variant of an existing one — but the
*mechanism* for building and asserting on a real throwaway Gradle project is already fully proven, twice
over (`kettle-gradle-plugin`'s own functional test and `kettle-sbt-plugin`/`kettle-mill-plugin`'s "spike"
test family under `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`).

**Primary recommendation:** Do not invent a new test-harness shape for this phase. Clone
`KettleSampleProject`/`KettleGradlePluginFunctionalTest`'s exact pattern — write a `kotlin("multiplatform") {
jvm() }` sample project (resolving `id("dev.kettle")` and `kotlin("multiplatform")` by Maven coordinate from
the same build-local `kettle.testRepo`, same `kettle.kotlinVersion` system property) — add a second variant
with `linuxX64()` appended sharing the same `commonMain`, and assert directly on the real Gradle task graph
(`:compileKotlinJvm` ran Kettle's plugin, `:compileKotlinLinuxX64` did not) plus on the real derived `.tasty`
content for every `actual` declaration kind named in SC1. Treat this exactly as this project's own
`SUSPEND-01` (Phase 49) ground-truth-spike precedent treated its own open question: write a phase-owned,
committed, re-runnable test; let the real run decide; record divergence from the research's prediction as a
finding, never silently correct it.

## User Constraints

No `CONTEXT.md` exists for this phase (`/gsd:discuss-phase` was not run) — there are no locked decisions,
discretion areas, or deferred ideas to carry forward from a user discussion. The only binding constraints
are `.planning/REQUIREMENTS.md`'s KMP-01 text and `.planning/ROADMAP.md`'s Phase 70 success criteria, both
quoted in full in `<phase_requirements>` below and treated as locked scope for planning purposes.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KMP-01 | A real, unmodified `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module, run through Kettle's real, unmodified `kettle-compiler-plugin`, confirms the direct-probe findings generalize: zero `expect` IR nodes reach `IrModuleExtractor`, every `actual` declaration is structurally ordinary. Also confirms `kettle-gradle-plugin`'s existing `isApplicable` JVM-only gate behaves correctly against a module declaring `jvm()` alongside a non-JVM target (e.g. `linuxX64()`) — the one shape no prior probe exercised. | This document's "Architecture Patterns" and "Code Examples" sections give the exact fixture shape (one module, two build variants) and the exact existing test-harness pattern (`KettleSampleProject`/`KettleGradlePluginFunctionalTest`) to extend. "Validation Architecture" maps each of the four ROADMAP success criteria to a concrete, automatable test. |

ROADMAP's own four success criteria for this phase, quoted verbatim (the planner should treat these as the
literal acceptance bar, more granular than KMP-01's one-paragraph summary above):

> 1. A real, minimal `kotlin("multiplatform") { jvm() }` module (`commonMain` + `jvmMain`, covering
>    `expect`/`actual` class/fun/val/object/interface/annotation class/typealias) builds via a real
>    `./gradlew` invocation with Kettle's real, unmodified `kettle-compiler-plugin` applied, and the
>    derived TASTY for every `actual` declaration is confirmed structurally ordinary — zero `isExpect`
>    nodes ever reach `IrModuleExtractor` — recorded in a written, evidence-backed spike verdict.
> 2. The same module, with a second, non-JVM target added alongside `jvm()` (e.g. `linuxX64()`) sharing the
>    same `commonMain`, is built the same real way; the verdict records whether this routes through the
>    same single-fragment actualization path Kettle's hook already sees, or differently — either outcome
>    is a located, measured finding, not an assumption.
> 3. The real build confirms `kettle-gradle-plugin`'s `isApplicable` gate correctly applies Kettle's plugin
>    to the module's `jvm()` compilation and correctly skips the non-JVM target's compilation — no misfire
>    in either direction, checked directly against the real Gradle task graph.
> 4. A metadata-version-skew pre-flight check — current published KMP-library `@Metadata` versions against
>    Kettle's existing `readMetadataLenient` tolerance — is run and its result recorded in the same verdict
>    document, re-confirming EXTRACT-04's mechanism on current releases rather than the stale two-version
>    gap it was last measured against.

## Architecture Patterns

### How this project structures a spike phase (read from `.planning/milestones/v1.7-phases/49-ground-truth-spike-suspend-detection/`)

This is the most recent, most directly comparable precedent and the roadmap's own `SUSPEND-01` citation.
Its concrete shape, file-by-file:

```
49-ground-truth-spike-suspend-detection/
├── 49-CONTEXT.md              # user decisions (absent for Phase 70 — no discuss-phase run)
├── 49-RESEARCH.md             # this phase's own research doc
├── 49-VALIDATION.md           # pre-execution validation strategy (nyquist test mapping)
├── 49-01-PLAN.md / -SUMMARY.md    # Wave 1, Plan 1: SC1+SC2 (one committed test class + evidence + verdict)
├── 49-02-PLAN.md / -SUMMARY.md    # Wave 1, Plan 2: SC3+SC4 (differential-equivalence test, parallel plan)
├── 49-03-PLAN.md / -SUMMARY.md    # Wave 2, Plan 3: closing plan — full gate run + bookkeeping
├── 49-VERDICT.md               # standalone verdict doc written by Plan 1 (SC1/SC2 only)
├── 49-GATE-EVIDENCE.md         # the PHASE-level gate evidence, written by the CLOSING plan (49-03),
│                                 covering ALL FOUR success criteria + the full-suite gate run + the
│                                 requirement bookkeeping call ("SUSPEND-01-CALL: tick")
└── evidence/
    ├── 49-01-suspend-abi-ground-truth.txt      # raw test-run transcript + `## Machine-readable` KEY: value block
    ├── 49-02-suspend-detection.txt
    └── 49-03-gate-and-scope.txt
```

**Naming convention, confirmed by direct inspection (not guessed):**
- `{phase}-VERDICT.md` — written by the plan whose task directly produces the measurement (here, Plan 1),
  readable standalone, cites only that plan's own evidence file. Scoped to the specific success
  criteria that plan's own test(s) settle (SC1+SC2 here, not all four).
- `{phase}-GATE-EVIDENCE.md` — written by the phase's CLOSING plan (last plan, last wave), aggregates every
  success criterion across every plan in the phase, runs the full project-wide gate (`blanket-gate.sh` or
  equivalent), and makes the final `{REQ-ID}-CALL: tick|no-tick` bookkeeping call with explicit reasoning —
  this is the document `/gsd:verify-work`-equivalent tooling actually reads to decide whether to tick the
  requirement.
- `evidence/{phase}-{plan}-{short-name}.txt` — one evidence file per plan, containing: the real captured
  command transcript, a human-readable interpretation section, and a `## Machine-readable` section of
  `KEY: value` lines that both the verdict and the gate-evidence doc quote verbatim (never paraphrase).

**What every plan in this family does NOT do:** touch `.planning/REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`
except the closing plan, which owns all bookkeeping in one place. Every non-closing plan computes and prints
a `SCOPE-MAIN-SRC-FILES` guard (count of `/src/main/` files touched) using a literal `grep -c '/src/main/'`
over a computed file list — **never a wildcarded git pathspec** (`git diff --name-only -- 'kettle-*/src/main'`
is a confirmed structural no-op on this repo's git 2.47.0: it silently matches nothing even when a file
under that exact tree changed). Phase 70's plans should carry forward this exact guard idiom if any plan
needs to prove it touched zero `/src/main/` files (expected for Phase 70 overall, since the milestone's own
research predicts zero production-code change from this phase specifically — Phase 71 is where the located
`IrModuleExtractor.kt:622` fix lands).

**Recommended Phase 70 plan/wave shape, by direct analogy to Phase 49** (the planner's call, not pre-decided
here): one "real Gradle build + SC1/SC2 measurement" plan, in principle parallelizable with one "SC3
`isApplicable` task-graph assertion" plan if they touch disjoint files, closed by one "SC4 metadata
version-skew pre-flight + `70-GATE-EVIDENCE.md` + bookkeeping" plan — mirroring 49's 2-plan-wave-1 +
1-plan-wave-2 structure. SC1 and SC2 are almost certainly the same real Gradle build (one `GradleRunner.build()`
produces both the derived TASTY to inspect for SC1 and the task graph to inspect for SC2/SC3), so they may
collapse into fewer plans than Phase 49's four criteria did.

### How this project already stands up a real, throwaway Gradle module to test a plugin (read from `kettle-gradle-plugin/src/test`)

**This is the load-bearing existing mechanism Phase 70 must extend — there is no KMP-specific version of it
anywhere in the repo today, but the non-KMP version is fully proven and battle-tested.**

`kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleSampleProject.kt` (object, not a
class) writes a complete, minimal Gradle project to a `@TempDir`:
- `settings.gradle.kts` with `pluginManagement { repositories { maven { url = uri(repoUri) } ... } }`
  pointing at a **build-local Maven repo** (`kettle.testRepo` system property,
  `rootProject.layout.buildDirectory.dir("kettle-test-repo")`), so `id("dev.kettle")` resolves by real Maven
  coordinate exactly as a real external consumer would — **not** via TestKit's `withPluginClasspath()`,
  which was tried and rejected (injects the Kettle plugin into an isolated classloader that cannot see the
  Kotlin Gradle Plugin's own `KotlinCompilerPluginSupportPlugin` SPI type, producing `NoClassDefFoundError`).
- `build.gradle.kts` applying `kotlin("jvm") version "$kotlinVersion"` + `id("dev.kettle") version
  "$kettleVersion"`, both version strings threaded in from `kettle.kotlinVersion`/`kettle.version` system
  properties the outer Gradle build sets (`kettle-gradle-plugin/build.gradle.kts` — see Code Examples).
- A handful of plain `.kt` source files under `src/main/kotlin/com/example/`.

`KettleGradlePluginFunctionalTest.kt` then drives it with a real `GradleRunner.create().withProjectDir(...)
.withArguments("build", "--stacktrace").forwardOutput().build()`, and asserts directly on:
- `result.task(":compileKotlin")?.outcome == TaskOutcome.SUCCESS`
- `result.task(":kettleAttachTastyMain")?.outcome == TaskOutcome.SUCCESS` (Kettle's own post-compile task)
- the real files written under `build/classes/kotlin/main` (`.class` AND `.tasty` side by side)
- the real assembled jar's zip entries
- a second `build()` invocation to prove up-to-date / idempotency behavior

**The `kettle-gradle-plugin/build.gradle.kts` wiring this depends on** (read directly, lines ~165-213):
the `test` task `dependsOn` a list of `publishAllPublicationsToKettleTestRepoRepository` tasks for every
`kettle-*` module the sample project's build might resolve by coordinate (`kettle-model`, `kettle-util`,
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-consumer`,
`kettle-metadata-frontend`, `kettle-consumer-support`), and sets `systemProperty("kettle.testRepo", ...)`,
`systemProperty("kettle.version", ...)`, `systemProperty("kettle.kotlinVersion", ...)`. **A Phase 70 KMP
sample project needs no new entry in this publish list** — it resolves the exact same `dev.kettle` Maven
coordinates the existing sample project already resolves; only the KMP sample project's own
`build.gradle.kts`/`settings.gradle.kts` content differs (new DSL shape, not a new resolved artifact).

**Also directly relevant precedent, found the same way:** `kettle-gradle-plugin/src/test/kotlin/dev/kettle/
gradle/spike/` (`SbtScratchProject.kt`, `MillScratchProject.kt`, `SpikeHarnessSmokeTest.kt`, and 15 other
files) is this project's own established convention for "throwaway scratch project + real external tool
invocation, with its own `assumeTrue`-based skip when the external tool binary is genuinely absent (never
when it's present and fails)". The `kettle.sbtLauncher`/`kettle.millLauncher`/`kettle.scalaCliLauncher`
system-property pattern (defaulting to a real local path like `/opt/homebrew/bin/sbt`, overridable via
`-PsbtLauncher`) is the right model for Phase 70's `linuxX64()` variant too, **if** the Kotlin/Native
toolchain cannot be assumed present/downloadable in every CI environment this gate runs in (see Pitfalls).

### No existing Kotlin Multiplatform Gradle module exists anywhere in this repo today

Confirmed by direct search: zero `.kts`/`.gradle` files anywhere in the repo (outside `.planning/` prose)
reference `multiplatform`, `linuxX64`, or any other native-target DSL call. The only KMP-DSL-aware code in
the whole repo is `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`'s
own string literal (unrelated — it is reading *consumed* multiplatform jars' metadata, not building one).
**This phase's fixture is new ground, not an extension of an existing fixture.** The closest adjacent
precedent is NOT a real Gradle KMP module at all, but an **in-process kctfork compile of real, vendored
Arrow-core multiplatform source** (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/
KettleCompilation.kt`'s `compileFiles`, used by `ArrowSourceFixtureTest.kt`): it already drives
`-Xmulti-platform -Xcommon-sources=<paths>` against real `expect`/`actual` source (Arrow's own
`Atomic`/`AtomicInt`/`NonFatal`/`RaiseCancellationException`), splitting files into "platform" (containing a
top-level `actual` declaration, via a regex) vs. "common" fragments. **This is valuable corroborating
evidence for SC1's "zero `isExpect` nodes" claim, but it is NOT a substitute for SC1-SC3's real Gradle
build requirement** — it runs kctfork's in-process `KotlinCompilation`, never a real `./gradlew`, never the
real `kettle-gradle-plugin`'s `isApplicable` gate or `KotlinCompilerPluginSupportPlugin` wiring, and never a
real `kotlin("multiplatform")` Gradle-DSL module with its own target-to-compilation mapping. It is good
supporting context to cite in the verdict (a second, independent corroboration of "no production code
change"), not a way to skip writing the real Gradle fixture ROADMAP SC1-SC3 demand.

### Recommended fixture shape for the real KMP Gradle module

A new sample-project object analogous to `KettleSampleProject`, e.g. `KettleKmpSampleProject`, parameterized
by whether to add the second target (so one object serves both SC1's single-target build and SC2's
dual-target build, rather than duplicating all the KDoc/system-property plumbing):

```kotlin
object KettleKmpSampleProject {
    fun write(projectDir: Path, withNonJvmTarget: Boolean = false, /* same testRepo/kotlinVersion/kettleVersion params as KettleSampleProject */): Path {
        // settings.gradle.kts: identical pluginManagement/dependencyResolutionManagement block to
        // KettleSampleProject, PLUS mavenCentral()/gradlePluginPortal() already present is sufficient for
        // kotlin("multiplatform") itself (no extra plugin repo needed — it ships inside kotlin-gradle-plugin).
        // build.gradle.kts:
        //   plugins { kotlin("multiplatform") version "$kotlinVersion"; id("dev.kettle") version "$kettleVersion" }
        //   kotlin {
        //       jvm()
        //       if (withNonJvmTarget) linuxX64()
        //       jvmToolchain(21)
        //       sourceSets {
        //           commonMain.dependencies { }
        //       }
        //   }
        // src/commonMain/kotlin/com/example/Api.kt — expect class/fun/val/interface/annotation class/object/typealias
        // src/jvmMain/kotlin/com/example/ApiJvm.kt — matching actual declarations (ARCHITECTURE.md's own fixture,
        //   reused verbatim: Greeter(class+ctor+property+fun+companion), platformName (fun), CONSTANT (val),
        //   Formatter (interface), MyAnno (annotation class), Registry (object), AliasTarget (typealias to a real
        //   JDK type, e.g. java.util.Date or AtomicInteger per KMP-05's own future real-world shape)
    }
}
```

Reusing ARCHITECTURE.md's exact fixture declaration set (Greeter/platformName/CONSTANT/Formatter/MyAnno/
Registry/AliasTarget) rather than inventing a new one means SC1's real-Gradle result is directly comparable,
declaration-for-declaration, to the already-measured direct-CLI-probe result — any divergence is then
unambiguously attributable to "real Gradle wiring" rather than "a different fixture shape happened to
behave differently."

**Where to assert the derived TASTY is "structurally ordinary" (SC1):** the existing
`KettleGradlePluginFunctionalTest` pattern already proves `.tasty` files land beside `.class` files from a
real Gradle build. For SC1's specific "zero `isExpect` nodes reached `IrModuleExtractor`" claim, the
strongest real-Gradle-level evidence is: (a) the build succeeds with Kettle's plugin attached and produces
a `.tasty` for every `actual` declaration (not for the `expect`-only common file, which should produce no
JVM output at all — directly checkable by listing `build/classes/kotlin/jvmMain` and asserting no
`Api`/`ApiKt`-named artifact independent of `ApiJvm` exists), and (b) decoding the real derived `.tasty`
bytes (or the attributed `.class`'s own content) shows no synthetic "isExpect"-flavored marker — there is no
existing TASTY-level `isExpect` output to assert False on (the research already confirmed none would ever be
set), so the strongest available real-Gradle assertion is structural: the shape and member list of the
derived `Greeter` etc. is byte-for-byte what a plain, non-multiplatform `kotlin("jvm")` compile of the same
`actual`-equivalent declarations would produce — i.e. a differential-equivalence check against a sibling
plain-JVM fixture, exactly the `DifferentialEquivalenceTest.kt` family's own established pattern in
`kettle-compiler-plugin`.

### Where SC3's `isApplicable` gate assertion lives

Real `GradleRunner` output already distinguishes which tasks ran. For the dual-target build
(`withNonJvmTarget = true`), the concrete, directly-checkable real-task-graph assertions are:
- `result.task(":compileKotlinJvm")` exists and is `SUCCESS` (note: NOT `:compileKotlin` — a real
  multiplatform module names its per-target compile tasks `compileKotlin<Target>`, confirmed by the Kotlin
  Gradle Plugin's own public task-naming convention; the planner/executor should verify the EXACT real task
  name from this build's own real output, not assume it, since this is precisely the kind of real-wiring
  fact this phase exists to measure rather than guess).
- Kettle's own post-compile attribution task (`kettleAttachTasty<Classifier><CompilationName>`, per
  `KettleGradlePlugin.kt`'s own `ATTRIBUTION_TASK_PREFIX + classifier + name` naming, confirmed from source)
  exists and is `SUCCESS` for the JVM compilation.
- No Kettle attribution task, and no Kettle-authored `.tasty` output, exists anywhere under the
  `linuxX64` target's own output directory (`build/classes/kotlin/linuxX64/...` or the klib Gradle produces
  for that target) — the real, positive proof `isApplicable` correctly skipped it, not merely "no crash was
  observed."
- `:compileKotlinLinuxX64` itself still ran and succeeded (proving the skip is really `isApplicable`
  returning `false` for that one compilation, not some broader failure that happened to also skip Kettle).

## Code Examples

### The exact existing GradleRunner pattern to extend (verbatim read, `KettleGradlePluginFunctionalTest.kt`)

```kotlin
// Source: kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt
private fun runner(projectDir: Path): GradleRunner =
    // No withPluginClasspath(): id("dev.kettle") is resolved by Maven coordinate from the build-local
    // test repo, exactly like a real consumer, since TestKit injection isolates the injected plugin
    // classloader from the Kotlin Gradle Plugin's own classes (see KettleSampleProject's kdoc).
    GradleRunner
        .create()
        .withProjectDir(projectDir.toFile())
        .withArguments("build", "--stacktrace")
        .forwardOutput()

private fun build(projectDir: Path): BuildResult {
    KettleSampleProject.write(projectDir)
    return runner(projectDir).build()
}
```

### The exact existing `isApplicable` gate this phase must prove correct for a second case (verbatim read)

```kotlin
// Source: kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt:38-39
override fun isApplicable(kotlinCompilation: KotlinCompilation<*>): Boolean =
    kotlinCompilation.platformType == KotlinPlatformType.jvm
```
This already exists, unmodified, and per upstream research is expected to need no change — `KotlinCompilation
<*>` is the Kotlin Gradle Plugin's own per-target-per-sourceset compilation unit, and `platformType` is
populated identically whether the module is `kotlin("jvm")` or `kotlin("multiplatform") { jvm() }` — but this
has never been exercised against a real multi-target module's real `KotlinCompilation` instances before.

### The existing version-skew probe to re-point at current KMP-library jars (SC4)

```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:49-56
fun readMetadataLenient(node: ClassNode): KotlinClassMetadata? = nullable {
    val metadata = node.metadataAnnotation()?.toKotlinMetadata().nn()
    try {
        KotlinClassMetadata.readLenient(metadata)
    } catch (_: Exception) {
        null
    }
}
```
SC4 does not need new code — it needs this exact function re-run (via `MetadataReader.read`, or via the
existing `kettle-metadata-frontend` extractor pipeline end-to-end) against the current published `-jvm`
jars of real KMP libraries, with the result (non-null `KotlinClassMetadata` reconstructing a usable model,
not just "didn't throw") recorded. `kettle-testkit`'s own fixture-resolution convention (`consumerFixture`,
`arrowGlueFixture` detached configurations in `kettle-gradle-plugin/build.gradle.kts`) is the established
way to pull a real Maven artifact onto a test classpath by coordinate for exactly this kind of probe — add
a new detached configuration (e.g. `kmpVersionSkewProbe`) resolving `kotlinx-atomicfu-jvm`,
`kotlinx-serialization-core-jvm`, and `ktor-client-core-jvm` (current coordinates/versions below), rather
than hand-downloading jars or inventing a new resolution mechanism.

**Current published versions to probe against** (WebSearch, MEDIUM confidence — not independently
cross-verified against Maven Central's raw metadata this session; the planner/executor should confirm the
exact latest version at execution time with `./gradlew` dependency resolution or a direct Maven Central
query, since these move monthly):
- `org.jetbrains.kotlinx:kotlinx-atomicfu-jvm` — latest reported ~0.33.0 (May 2026)
- `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm` — latest reported ~1.11.0 (Apr 2026)
- `io.ktor:ktor-client-core-jvm` — latest reported ~3.5.2 (Aug 2026)

These three are the exact artifact family `.planning/research/PITFALLS.md` (Pitfall 5) and `SUMMARY.md` name
by name as the intended pre-flight targets — this phase should use the same three, not a different
substitute set, so the "current releases" claim in SC4's wording is answered for the libraries the rest of
the milestone (Phase 72's `KMP-06`) will validate end-to-end against anyway.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Resolving `id("dev.kettle")`/`kotlin("multiplatform")` in a throwaway test project | A custom classloader-injection or `withPluginClasspath()` mechanism | The existing `kettle.testRepo` build-local Maven repo + real Maven-coordinate `plugins {}` block | Already tried and rejected in this exact codebase (`KettleSampleProject`'s own KDoc) — `withPluginClasspath()` isolates Kettle's classloader from the Kotlin Gradle Plugin's own SPI types and throws `NoClassDefFoundError` |
| Driving a real Gradle build from a test | A hand-rolled `ProcessBuilder` invocation of `./gradlew` | `org.gradle.testkit.runner.GradleRunner` (already a test dependency of `kettle-gradle-plugin`, already used by 10+ existing test classes in this exact module) | TestKit already manages the embedded/isolated Gradle daemon correctly, parses task outcomes, and captures output — a `ProcessBuilder` would reinvent all of that incorrectly |
| Resolving a real KMP library jar onto a test classpath to probe metadata version-skew (SC4) | Manually downloading a jar to a fixed path, or shelling out to `curl`/`wget` | A new Gradle detached configuration (`project.configurations.detachedConfiguration(...)`), exactly the existing `consumerFixture`/`arrowGlueFixture`/`kotlinStdlibProbe` pattern in `kettle-gradle-plugin/build.gradle.kts` | Gradle's own dependency resolution already handles caching, checksum verification, and transitive resolution; a hand-rolled download reinvents all of that and loses the build-cache-awareness the existing pattern already has via `inputs.files(...)` |
| Deciding whether `linuxX64()` routes through a different actualization path than `jvm()`-only | Reasoning from documentation/blog posts about `IrActualizer` | A real, measured Gradle build of the dual-target module, inspecting the real derived TASTY/IR the same way SC1's single-target build does | This is explicitly SC2's own instruction: "either outcome is a located, measured finding, not an assumption" — the milestone's own upstream research already flagged this as the one case no prior probe (including its own hand-written `IrGenerationExtension` probe plugin) exercised |

**Key insight:** every mechanism this phase needs to build a real Gradle KMP fixture and assert on its real
output already exists in this exact repository, proven against a non-KMP module. The only genuinely new
artifact is the KMP-shaped sample-project writer and its KMP-specific assertions — not a new test-running
mechanism, not a new Gradle-plugin-resolution mechanism, not a new metadata-probing mechanism.

## Common Pitfalls

### Pitfall 1: Assuming `linuxX64()` "just works" without a real Kotlin/Native toolchain being available/downloadable

**What goes wrong:** `linuxX64()` is a Kotlin/Native target. The Kotlin Gradle Plugin downloads a real
Kotlin/Native compiler distribution (several hundred MB) on first use of any native target, via the
`kotlin.native.*` Gradle properties, unless it is already cached in `~/.konan` (or the project-local
equivalent) or `kotlin.native.enableKlibsCrossCompilation`/platform-library pre-fetch is configured. On a
sandboxed, network-restricted, or first-run CI environment, `:compileKotlinLinuxX64` (or even Gradle's own
`kotlin {}` block configuration phase, which resolves the toolchain before any task runs) can hang, time
out, or fail for reasons entirely unrelated to Kettle's own plugin — exactly the kind of "external, not a
genuine regression" failure mode `49-GATE-EVIDENCE.md`'s own HTTP-429 finding already names as a recurring
risk class in this project's gate runs.
**Why it happens:** Kotlin/Native cross-compilation to `linuxX64` from a macOS host (this project's own dev
machine, confirmed `Darwin ... arm64`) is supported and does not require an actual Linux machine to produce
a klib — but it does require the K/N compiler distribution for that host/target pair to be fetched once.
**How to avoid:** Before planning assumes a `linuxX64()` build will "just work" in whatever environment
executes this phase's plans, confirm network access to the Kotlin/Native distribution host and/or a warm
`~/.konan` cache is available, exactly the way this project already gates its sbt/mill/scala-cli spike
probes on launcher-binary presence (`kettle.sbtLauncher`/`kettle.millLauncher` system properties,
`assumeTrue`-skip pattern in `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/`). If the K/N
toolchain is unavailable, the SC2/SC3 dual-target test should **skip with a loud, named reason** (never
silently pass), and the verdict should record the skip explicitly as "not measured this run," not claim a
PASS it didn't earn. Consider substituting a lighter non-JVM target if `linuxX64()`'s toolchain weight turns
out to be prohibitive in the executing environment — any genuine non-JVM `KotlinPlatformType` (e.g. `js()`,
which uses a much lighter, often-already-cached toolchain) equally exercises the `isApplicable` gate's real
discriminating logic (`platformType == KotlinPlatformType.jvm`), since the gate itself does not distinguish
which specific non-JVM platform it is rejecting.
**Warning signs:** A build that hangs during Gradle configuration (before any task starts) rather than
failing fast; a `:compileKotlinLinuxX64` task that fails with a download/network error rather than a real
compile error.

### Pitfall 2: Asserting "no `isExpect` reached `IrModuleExtractor`" by re-deriving a claim the research already measured, instead of adding a real, phase-owned measurement

**What goes wrong:** Because `ARCHITECTURE.md`/`STACK.md` already measured (via a direct-CLI probe, not a
real Gradle build) that zero `expect` IR nodes reach `IrGenerationExtension.generate`, a plan could be
tempted to simply **cite** that prior finding in `70-VERDICT.md` rather than add this phase's own,
independently re-runnable measurement against the real Gradle-driven compile. This project's own `SUSPEND-
01` precedent explicitly rejects this shortcut (`49-01-PLAN.md`'s own instruction: "a committed, re-runnable
test in THIS repo ... the phase's own evidence, not a citation of `.planning/research/STACK.md`").
**Why it happens:** The direct-CLI probe's finding is HIGH confidence and already measured against the exact
pinned toolchain — it is tempting to treat "the same finding, via a different invocation path" as redundant
work.
**How to avoid:** The whole POINT of Phase 70 is that "via a different invocation path" is not redundant —
the real Gradle plugin wiring (`KotlinCompilerPluginSupportPlugin.applyToCompilation`, the Kotlin Gradle
Plugin's own task-to-compilation mapping, a real multi-target module's real source-set graph) is exactly
what the direct-CLI probe could not exercise. The verdict must be grounded in this phase's own committed,
real-Gradle-build test output, with the prior research's finding cited only as "this corroborates / is
corroborated by" framing, never as a substitute for the real measurement.
**Warning signs:** A verdict document whose only evidence is a restatement of `ARCHITECTURE.md`'s Finding 1,
with no new evidence file under this phase's own `evidence/` directory.

### Pitfall 3: Treating a `commonMain`-only `expect` declaration's absence from JVM output as itself provable without a differential control

**What goes wrong:** Asserting "no classfile exists for the expect-only side" is weak evidence on its own —
it is equally consistent with "the build silently failed to compile the common source at all" as with "the
expect/actual mechanism correctly resolved it away." The real, already-measured direct-CLI probe avoided
this trap with a **falsifiability control**: confirming the harness (and the build) really can distinguish
between a construct that should and shouldn't appear.
**Why it happens:** It is easy to write "classfile X does not exist" as the whole test and forget that a
test which always reports "does not exist" (because the build is secretly broken) passes just as easily.
**How to avoid:** Mirror `SUSPEND-01`'s own "falsifiability control" idiom (Task 1's `plainString`/`Function2`
asserts) for Phase 70: include at least one plain, non-multiplatform-flavored declaration in the same
`commonMain`/`jvmMain` fixture whose presence IS expected in the JVM output, and assert both halves — the
`expect`-only declaration's absence AND the matching `actual`/plain declaration's presence — in the same
test, so a broken build cannot silently satisfy the "absence" half alone.
**Warning signs:** A test with only negative assertions ("X is not present") and no positive control proving
the harness can detect presence at all.

### Pitfall 4: Assuming the dual-target variant's `commonMain` compiles only once

**What goes wrong:** Per the real, current (2026) Kotlin Multiplatform compilation scheme (JetBrains's own
Sept 2026 blog post, already cited in `ARCHITECTURE.md`): a platform target's compilation (`jvmMain`)
compiles its own sources together with ALL relevant shared source sets' sources (`commonMain`) in one
compiler invocation, FOR THAT TARGET. When a second target (`linuxX64()`) is added, Gradle additionally
produces a **separate metadata klib** for `commonMain` (and runs `compileKotlinLinuxX64` with its own
`commonMain`+`linuxX64Main` compile). This means `commonMain`'s `expect` declarations are, in a genuine
dual-target module, compiled/analyzed at least twice — once inside the JVM-target single-module compile
Kettle's hook sees, and once (as metadata only, no Kettle hook attached — `isApplicable` returns `false` for
that compilation too) for the native-target compile. A plan that assumes "there's only one `commonMain`
compile to reason about" even in the dual-target case would be wrong about the real build topology, even
though the conclusion (Kettle's hook still only ever sees the already-actualized JVM-target compile) is very
likely to hold.
**Why it happens:** The single-module JVM scheme (Finding 1) is easy to over-generalize to "there's exactly
one compile of `commonMain`, period," which is true for a `jvm()`-only module but not for a true multi-target
one.
**How to avoid:** When writing SC2's real assertions, explicitly enumerate every `compileKotlin*` task Gradle
actually created for the dual-target module (read from the real `BuildResult`, not assumed from documentation)
and state, per task, whether Kettle's `isApplicable` gate applied to it — this directly serves SC3 at the
same time, and avoids silently assuming a topology the real build might contradict.
**Warning signs:** A plan or test that references "the commonMain compile" (singular) for the dual-target
variant without first enumerating the real task list.

## State of the Art

| Old Approach (pre-this-milestone assumption) | Current, Measured Approach | When Changed | Impact |
|---|---|---|---|
| "expect/actual resolution is a monolithic, self-evidently-true claim" (treated as needing no per-front-end verification) | Two independently falsifiable claims (compiler-plugin-path, metadata-frontend-path), each separately measured — `SUMMARY.md`'s own "Resolved Contradiction" | 2026-10-05, this milestone's own research session | Phase 70 inherits the discipline: treat "real Gradle build generalizes the direct-CLI finding" as its own falsifiable claim too, not assumed from the CLI probe |
| Direct `K2JVMCompiler -Xfragments`/`-Xfragment-sources` CLI invocation as sufficient ground truth for the compiler-plugin path | A real `./gradlew` build through the real, unmodified `kettle-gradle-plugin`/`kettle-compiler-plugin`, because the CLI probe cannot exercise Gradle-level task/compilation wiring | This phase (70) is explicitly the step that makes this change | Closes `ARCHITECTURE.md`'s own named residual risk |
| EXTRACT-04's version-skew tolerance assumed to "already cover multiplatform" because the mechanism exists | Re-measured against CURRENT published KMP-library `-jvm` jars specifically (not the stale two-Kotlin-major-version gap it was last measured against, and not a non-multiplatform library like Arrow) | This phase (70), per SC4 | Confirms (or refutes) that `readMetadataLenient` really covers what current KMP libraries actually ship, not just what the mechanism is theoretically capable of |

**Deprecated/outdated:** Nothing in Kettle's own code is deprecated by this phase. The only "old approach"
being retired is a *research-session* assumption (treating the direct-CLI probe as sufficient), not any
production code or library choice.

## Open Questions

1. **What exact per-target compile task names does a real `kotlin("multiplatform") { jvm() }` module produce
   in this project's pinned Kotlin Gradle Plugin version?**
   - What we know: the Kotlin Gradle Plugin's general convention is `compileKotlin<TargetName>` for each
     target's main compilation (e.g. `compileKotlinJvm`), distinct from the single `compileKotlin` task a
     plain `kotlin("jvm")` module has.
   - What's unclear: the EXACT task name and Kettle's own generated attribution-task name
     (`ATTRIBUTION_TASK_PREFIX + classifier + name`, per `KettleGradlePlugin.kt`) for this specific multi-
     platform shape have never been observed in this repo.
   - Recommendation: have the executing plan print the real `BuildResult`'s full task list on first run and
     pin the real names into the committed test/evidence file — exactly the "measured, not forced" discipline
     `49-01-PLAN.md` itself models.

2. **Is a Kotlin/Native toolchain (for `linuxX64()`) reliably available in whatever environment executes this
   phase's plans?**
   - What we know: this repo's own dev machine is Darwin/arm64; Kotlin/Native supports cross-compiling a
     `linuxX64` klib from that host, but the first real build still needs to fetch the K/N compiler
     distribution.
   - What's unclear: whether the execution sandbox has network access to fetch it, and how large/slow that
     fetch is in practice.
   - Recommendation: see Pitfall 1 — gate the dual-target variant on toolchain/network availability with a
     loud, named skip (never a silent pass), and consider `js()` as a lighter-weight substitute non-JVM
     target if `linuxX64()` proves impractical in the executing environment. Either choice equally answers
     SC2/SC3's own question (does a non-JVM target get skipped by `isApplicable`), since the gate's own logic
     (`platformType == KotlinPlatformType.jvm`) does not distinguish among non-JVM platform types.

3. **Should the metadata-version-skew pre-flight (SC4) assert full `kettle-metadata-frontend` extraction
   success, or only that `readMetadataLenient` itself does not throw/return null?**
   - What we know: `readMetadataLenient` returning a non-null `KotlinClassMetadata` is necessary but not
     sufficient — `MetadataClassExtractor`/`MetadataMemberExtractor` could still fail or silently drop
     members downstream of a successful lenient read.
   - What's unclear: ROADMAP's SC4 wording ("re-confirming EXTRACT-04's mechanism on current releases") reads
     as scoped to the lenient-read mechanism specifically, mirroring EXTRACT-04's own original Phase 22 scope
     — not a full end-to-end KMP-library consumption proof (that is explicitly Phase 72's `KMP-06` job).
   - Recommendation: scope SC4 to `readMetadataLenient` succeeding + reconstructing a non-trivially-empty
     `KotlinClassMetadata` for each of the three named libraries' `-jvm` jars, explicitly deferring full
     end-to-end consumption proof to Phase 72, and say so explicitly in `70-VERDICT.md`'s "what this does NOT
     claim" section (mirroring `49-VERDICT.md`'s own such section) to avoid SC4 being mistaken for KMP-06.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter`), already the sole test framework in `kettle-gradle-plugin` |
| Config file | `kettle-gradle-plugin/build.gradle.kts`'s `tasks.test { useJUnitPlatform() ... }` block (no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-gradle-plugin:test --tests 'dev.kettle.gradle.KettleKmpGroundTruth*' --console=plain` (name TBD by the plan; pattern confirmed from the existing `SuspendAbiGroundTruthTest`/`KettleGradlePluginFunctionalTest` naming convention) |
| Full suite command | `./gradlew :kettle-gradle-plugin:test --console=plain` (module-scoped); `scripts/blanket-gate.sh` equivalent for the phase's closing-plan full-project gate, per the Phase 49 precedent |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| KMP-01 / SC1 | Real `kotlin("multiplatform") { jvm() }` module builds via real `./gradlew`; derived output for every `actual` kind is structurally ordinary (differential-equivalence vs. a plain-JVM sibling fixture); zero expect-only artifact exists | integration (GradleRunner, real build) | `./gradlew :kettle-gradle-plugin:test --tests '...KmpGroundTruthTest'` | ❌ Wave 0 — new test class + new `KettleKmpSampleProject` support object |
| KMP-01 / SC2 | Dual-target (`jvm()`+`linuxX64()`) module builds the same real way; routing of `commonMain` actualization measured and recorded (not assumed) | integration (GradleRunner, real build; possibly `assumeTrue`-gated on K/N toolchain presence) | Same test class, a second `@Test` / variant | ❌ Wave 0 — same new file, additional case |
| KMP-01 / SC3 | Real Gradle task graph shows Kettle's plugin ran for the `jvm()` compilation and did NOT run (no attribution task, no `.tasty` output) for the non-JVM compilation | integration (same real `BuildResult`, task-list assertions) | Same test class, assertions against the SC2 build's `BuildResult` | ❌ Wave 0 — same new file |
| KMP-01 / SC4 | `readMetadataLenient` succeeds and reconstructs usable metadata against current published `kotlinx-atomicfu-jvm`/`kotlinx-serialization-core-jvm`/`ktor-client-core-jvm` jars | integration (real jar resolved via a new detached Gradle configuration, read via `kettle-metadata-frontend`'s existing `MetadataReader`) | A new small test in `kettle-metadata-frontend` or a probe in `kettle-gradle-plugin` resolving the three jars; exact module TBD by the plan | ❌ Wave 0 — new detached configuration + new test |

### Sampling Rate
- **Per task commit:** targeted `--tests` run against the new test class(es) only (seconds-to-low-minutes;
  real Gradle KMP builds are slower than kctfork in-process compiles, so avoid re-running the full module
  suite per commit).
- **Per wave merge:** full `:kettle-gradle-plugin:test` (and `:kettle-metadata-frontend:test` if SC4 lands
  there) module suite.
- **Phase gate:** full-project gate run (this project's `blanket-gate.sh` or equivalent), per the Phase 49
  closing-plan precedent, before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleKmpSampleProject.kt` — new sample-
      project writer (single-target and dual-target variants), analogous to `KettleSampleProject.kt`.
- [ ] `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleKmpGroundTruthTest.kt` (or similarly named,
      per the plan) — covers SC1/SC2/SC3.
- [ ] A metadata-version-skew probe (SC4) — new detached Gradle configuration resolving the three named
      KMP-library `-jvm` jars, plus a small test driving `MetadataReader.readMetadataLenient` (or the fuller
      `kettle-metadata-frontend` extraction pipeline, per Open Question 3's scoping call) against each.
- [ ] No new test framework/config needed — `kettle-gradle-plugin`'s existing JUnit 5 + TestKit setup already
      covers everything this phase's test shape needs.
- [ ] Possible: a `kotlin.native`-toolchain-presence guard/`assumeTrue` helper if Pitfall 1's risk is judged
      real for the executing environment — not strictly a "gap" so much as a defensive addition the planner
      should explicitly decide on, not silently add or silently omit.

## Sources

### Primary (HIGH confidence)
- `.planning/REQUIREMENTS.md` (KMP-01's exact wording), `.planning/ROADMAP.md` (`#### Phase 70`'s four
  success criteria, quoted verbatim above)
- `.planning/research/STACK.md`, `.planning/research/ARCHITECTURE.md`, `.planning/research/SUMMARY.md` — this
  milestone's own prior research session, read in full; directly names Phase 70's own residual gap and why it
  exists
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` — the real, unmodified
  `isApplicable` gate this phase must exercise against a second case, read in full
- `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginFunctionalTest.kt` and
  `.../support/KettleSampleProject.kt` — the exact existing real-Gradle-build test pattern this phase extends,
  read in full
- `kettle-gradle-plugin/build.gradle.kts` (the `tasks.test` block, `kettleTestRepoPublishTasks` list,
  `systemProperty`/detached-configuration conventions), read directly
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`'s `compileFiles`
  (real Arrow-core KMP source, `-Xmulti-platform`/`-Xcommon-sources` precedent) and
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt`'s
  `readMetadataLenient` (EXTRACT-04's own mechanism, SC4's direct target), both read in full
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (doc comment lines 54-61
  confirming the hook's own documented pre-lowering premise; line 622's already-located, out-of-scope-for-
  this-phase `hasDefault` gap), read directly
- `.planning/milestones/v1.7-phases/49-ground-truth-spike-suspend-detection/` (all files: `49-01-PLAN.md`,
  `49-VERDICT.md`, `49-GATE-EVIDENCE.md`), read in full — this project's own concrete spike-phase structure
  and verdict/gate-evidence naming convention, the direct template for how Phase 70 should be organized
- `.planning/research/PITFALLS.md` (Pitfalls 5 and 6, the version-skew and typealias-to-generic-platform-class
  risk patterns this phase's SC4 directly addresses), read directly

### Secondary (MEDIUM confidence)
- [A More Reliable Compilation Scheme for Kotlin Multiplatform Modules — JetBrains Blog, Sept 2026](https://blog.jetbrains.com/kotlin/2026/09/a-more-reliable-compilation-scheme-for-kotlin-multiplatform-modules/) — WebSearch-corroborated confirmation that a platform target's compile includes shared source sets, and that non-JVM targets additionally produce a separate metadata klib for common code (Pitfall 4's basis)
- WebSearch, current (as of this session) published versions of `kotlinx-atomicfu`, `kotlinx-serialization-core`, `ktor-client-core` — not independently cross-verified against raw Maven Central metadata this session; flagged as needing a direct confirmation at execution time

### Tertiary (LOW confidence — needs validation)
- None beyond what is already flagged inline above (version numbers, exact Gradle task names for this
  specific KGP version, Kotlin/Native toolchain availability in the execution sandbox)

## Metadata

**Confidence breakdown:**
- Standard stack / tooling: HIGH — nothing new to adopt; every mechanism already exists in-repo, verified by
  direct source read, not inferred
- Architecture / fixture shape: HIGH for "what pattern to clone and extend"; MEDIUM for "what the real Gradle
  build will actually find," since that is precisely this phase's own unmeasured question
- Pitfalls: HIGH for the ones grounded in direct source/precedent read (Pitfalls 2, 3, 4); MEDIUM for Pitfall
  1 (Kotlin/Native toolchain availability), since no prior phase in this repo has exercised a native target
  and the executing environment's real network/cache state is unknown to this research session

**Research date:** 2026-10-06
**Valid until:** 30 days (stable domain — Gradle/KGP plugin wiring conventions in this repo change slowly;
the three named library versions for SC4 should be re-checked at execution time regardless of this window)
