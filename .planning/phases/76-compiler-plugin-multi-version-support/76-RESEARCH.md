# Phase 76: Compiler-Plugin Multi-Version Support - Research

**Researched:** 2026-10-09
**Domain:** Kotlin compiler-plugin internals (IR API shape across Kotlin 1.9.x/2.0.x/2.4.x), kctfork
(`dev.zacsweers.kctfork:core`) in-process compilation harness, Gradle multi-version source-set/classpath design
**Confidence:** HIGH for the two concrete blockers (ground-truthed directly against decompiled/sources-jar
Kotlin compiler artifacts for all three lines plus kctfork's own real source for all three pinned releases);
MEDIUM for the Gradle wiring shape (multiple viable designs exist, no single "correct" answer); LOW/disclosed-
gap for whether the classpath fix alone is *sufficient* to reach a fully green differential suite on 1.9.x/2.0.x
(74-VERDICT.md explicitly left this unmeasured; this research closes the "how would you even attempt it" gap
but a real attempt, not just research, is what proves it).

<user_constraints>
## User Constraints (from CONTEXT.md)

No CONTEXT.md exists yet for Phase 76 (`has_context: false` per the phase-op init). The phase's scope is instead
fully gated by `.planning/REQUIREMENTS.md`'s KPLUG-01/02/03, `74-VERDICT.md`'s measured verdict, and the user's
explicit 2026-10-08 decision (recorded in the phase description) to proceed with the FULL original scope and
attempt a real fix for the classpath/stdlib-ceiling problem, rather than pre-emptively dropping to a partial
scope. If a real attempt still cannot solve it, that is itself an honest finding to disclose — not a reason to
skip attempting it.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| KPLUG-01 | `gradle/libs.versions.toml`'s `kctfork` entry becomes matrix-indexed (per-Kotlin-line), matched per KSPIKE-02's findings | See "Standard Stack" and "Architecture Patterns > Gradle wiring for KPLUG-01" — the catalog's own documented "no `-P` override possible" policy, and the concrete two-new-alias design that respects it |
| KPLUG-02 | `kettle-compiler-plugin`'s own IR-extraction logic made tolerant of / built in per-Kotlin-major variants for each target embedded compiler's IR API shape, scoped to the measured symbol families | See "Code Examples" — exact, ground-truthed per-line API diffs for all three lines (MESSAGE_COLLECTOR_KEY, hasAnnotation/JvmStatic, IrFunction.parameters/IrParameterKind, pluginId override, UnsafeDuringIrConstructionAPI), cross-validated against Phase 74's own javap-verified patches |
| KPLUG-03 | The compiler-plugin path's acceptance/differential test suite runs and passes against all three target Kotlin lines (or an honestly disclosed partial subset), including a fix for the classpath/stdlib-metadata-ceiling | See "Common Pitfalls > The classpath/stdlib ceiling" and "Architecture Patterns > Fixing the ceiling" — exact kctfork override points (`classpaths`, `kotlinStdLibJar`, `kotlinStdLibCommonJar`, `kotlinStdLibJdkJar`, `kotlinReflectJar`, `kotlinScriptRuntimeJar`, `inheritClassPath = false`), ground-truthed against kctfork's real source for all three pinned releases (0.4.1/0.6.0/0.14.0) |
</phase_requirements>

## Summary

Phase 76 has **two layered blockers**, not one. The first — two Kotlin-2.4.0-to-2.4.20-bump regressions in
`kettle-compiler-plugin/src/main` — is small, mechanical, and fully solvable today: it blocks even the
*current-pin* (2.4.20) kctfork differential suite, independent of any multi-version work. The second — the
`inheritClassPath=true`-vs-stdlib-ceiling problem 74-VERDICT.md surfaced — is architecturally solvable using
kctfork's own public override points (`classpaths`, `kotlinStdLibJar`, `kotlinReflectJar`, etc.), which this
research confirms by reading kctfork's real source for all three pinned releases (0.4.1, 0.6.0, 0.14.0): all
three expose an identical `commonClasspaths()` method that (a) always adds `classpaths` first, (b) always adds
`kotlinStdLibJar`/`kotlinStdLibCommonJar`/`kotlinStdLibJdkJar`/`kotlinReflectJar`/`kotlinScriptRuntimeJar`
regardless of `inheritClassPath`, defaulting each via `HostEnvironment`'s classpath *scan* (which is why today's
run always finds the repo's own current-pin 2.4.20 stdlib jar), and (c) only adds the full host classpath when
`inheritClassPath=true`. Setting `inheritClassPath=false` AND explicitly overriding those five jar properties to
a version-matched, Gradle-resolved stdlib/reflect/script-runtime coordinate set (mirroring the `kotlin19Stdlib`/
`kotlin20Stdlib` detached-configuration pattern Phase 75 already built for the out-of-process skew fixture) is
therefore a concrete, source-grounded fix candidate — not a guess. Whether it is *sufficient* (vs. merely
necessary) to reach a fully green differential suite on 1.9.x/2.0.x is the one thing this research cannot
settle without a real attempt; 74-VERDICT.md explicitly left it unmeasured.

Both blockers additionally require **per-Kotlin-major source variants** of `kettle-compiler-plugin`'s own
`src/main` AND several `src/test` files that touch the same compiler-internal symbols — this research
cross-validates Phase 74's own javap-verified compat patches (`74-01-compat-{1.9.25,2.0.21}.patch`,
`74-03-harness-{0.4.1,0.6.0}.patch`) against a fresh, independent decompilation of the actual pinned Kotlin
compiler jars (1.9.25, 2.0.21, 2.4.0, 2.4.20 — sources jars available for the last two) and finds them exactly
consistent, with one deepening finding: the two NEW 2.4.20-bump breaks (`@MessageCollectorAccess`,
`@K1Deprecation` on `JVM_STATIC_ANNOTATION_FQ_NAME`) are gates that **do not exist at all** in the 1.9.25/2.0.21
compiler jars (confirmed by direct classfile listing) — so the 2.4.x-only variant's fix (`@OptIn(...)` +
`JvmStandardClassIds.Annotations.JvmStatic`) must NOT be shared with the older-line variants, which should keep
using the original, still-unflagged APIs on those lines.

**Primary recommendation:** Fix the two 2.4.20-bump regressions first (small, mechanical, unblocks the default
leg immediately and is required regardless of the rest of this phase's outcome), then build the per-Kotlin-major
source-variant + explicit-classpath-override infrastructure together (they are the same Gradle axis), attempting
the real classpath fix rather than assuming it will fail.

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `dev.zacsweers.kctfork:core` | `0.14.0` (current pin, matched to `kettleKotlinVersion=2.4.20`); `0.6.0` (matched to `2.0.21`); `0.4.1` (matched to `1.9.25`/last release supporting the K1-era `ComponentRegistrar` SPI) | In-process `kotlinc` driver for compiler-plugin acceptance/differential tests | Already the project's pinned mechanism (`kettle-kctfork-version-pairing` skill); re-verified current via this research's direct inspection of each release's own source on GitHub (`ZacSweers/kotlin-compile-testing`, tags `0.4.1`/`0.6.0`/`0.14.0`) |
| `org.jetbrains.kotlin:kotlin-compiler` | `1.9.25` / `2.0.21` / `2.4.20` | The three target Kotlin lines whose IR API shape `kettle-compiler-plugin` must tolerate | Fixed by KOTVER-01/REQUIREMENTS.md; all three jars (plus `2.4.0`-before-bump and `-sources` jars for `2.4.0`/`2.4.20`) are already present in the local Gradle cache — verified directly, not assumed |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| `org.jetbrains.kotlin:kotlin-stdlib` / `kotlin-stdlib-jdk8` / `kotlin-reflect` / `kotlin-script-runtime` | matched per line (`1.9.25`/`2.0.21`/`2.4.20`) | Explicit, version-matched classpath for kctfork's forced-older-compiler legs, replacing the implicit host-classpath scan | Only needed for the two older-line kctfork `KotlinCompilation` instances; the current-line harness is unaffected and keeps `inheritClassPath=true` |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| In-process kctfork for the older-line differential suite | Out-of-process `kotlinc` CLI (`K2JVMCompiler` via `JavaExec`, same shape as Phase 75's `registerRealKotlincSkewBuild`) + `-Xplugin=<kettle-compiler-plugin jar> -P plugin:dev.kettle...` | Viable (see "Architecture Patterns > Out-of-process route"), but trades kctfork's in-process `onModuleExtracted`/`onIrModule` IR-inspection callback for file-based `.tasty`-output assertions only — a real re-architecture of the differential tests' assertion style for that leg, not a drop-in swap |
| Per-Kotlin-major source variants via new Gradle source sets in the SAME module | Separate subprojects (`kettle-compiler-plugin-kt19`, `-kt20`) | Subprojects are heavier (separate `build.gradle.kts`, separate publish-or-not decisions) but more IDE-friendly; same-module source sets keep one module but need careful `srcDir`/compileClasspath wiring per line |

**Installation:** No new external dependency is required. `libs.versions.toml` needs two new library aliases
(see "Architecture Patterns > Gradle wiring for KPLUG-01" below); no `npm install`-equivalent — this is a Gradle
Kotlin/JVM project (`./gradlew` only).

**Version verification:** Re-confirmed live against the local Gradle module cache (not the research document's
own assumed dates):
```
~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compiler/{1.9.25,2.0.21,2.4.0,2.4.20}/.../kotlin-compiler-*.jar
~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-compiler/{2.4.0,2.4.20}/.../kotlin-compiler-*-sources.jar
```
All five jars (plus the two sources jars) are already resolved and present — no network fetch needed to repeat
this research's own classfile/source inspection. kctfork 0.4.1/0.6.0/0.14.0's own source was fetched fresh from
`github.com/ZacSweers/kotlin-compile-testing` at tags `0.4.1`/`0.6.0`/`0.14.0` (not assumed from memory) and
found byte-identical in mechanism across all three releases.

## Architecture Patterns

### The two 2.4.20-bump regressions (fix FIRST, independent of everything else)

**What:** `KettleTastyPipeline.kt`'s `warn()` and `IrModuleExtractor.kt`'s `IrProperty.isJvmStatic()` both broke
when `kettleKotlinVersion` moved `2.4.0` → `2.4.20` in Plan 75-01. Confirmed via direct decompilation of both
jars' `-sources.jar` (not guessed from the error message alone):

1. `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` itself is unchanged, but accessing it (or the
   `CompilerConfiguration.messageCollector` extension property) now requires
   `@OptIn(MessageCollectorAccess::class)` — `@MessageCollectorAccess` is a brand-new `@RequiresOptIn(level =
   ERROR)` annotation that **does not exist at all in `kotlin-compiler-2.4.0.jar`** (confirmed: zero matches in
   that jar's class listing) and was added in exactly the `2.4.0`→`2.4.20` bump.
2. `JVM_STATIC_ANNOTATION_FQ_NAME` (`org.jetbrains.kotlin.resolve.annotations`) itself is unchanged in value,
   but is now annotated `@K1Deprecation` (also `@RequiresOptIn(level = ERROR)`) — confirmed via a side-by-side
   diff of `kotlin-compiler-2.4.0-sources.jar` (no annotation) vs. `kotlin-compiler-2.4.20-sources.jar` (`@K1Deprecation` added). The `K1Deprecation` annotation *class* itself already existed in `2.4.0` (used
   elsewhere), but was not yet applied to this specific constant.

**Fix for the 2.4.x (current-line) variant only** — do NOT propagate either part of this fix to the 1.9.25/2.0.21
variants (see "Code Examples" below for why):

```kotlin
// KettleTastyPipeline.kt
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.config.messageCollector

@OptIn(MessageCollectorAccess::class)
private fun warn(message: String) {
    configuration.messageCollector.report(CompilerMessageSeverity.WARNING, "Kettle: $message", null)
}
```
`CompilerConfiguration.messageCollector`'s own getter already defaults to `MessageCollector.NONE`
(`get() = get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)`, read directly from
`CommonConfigurationKeys.kt`'s real 2.4.20 source) — behaviorally identical to today's `?: MessageCollector.NONE`
fallback. This exact `@OptIn(MessageCollectorAccess::class)` + `.messageCollector` pattern is how the Kotlin
compiler's OWN internal `reportInfo`/`reportOutput`/`reportException` helpers in
`org.jetbrains.kotlin.cli.CliDiagnosticReporting` do it — not a workaround, the compiler's own idiom.

```kotlin
// IrModuleExtractor.kt
import org.jetbrains.kotlin.name.JvmStandardClassIds

private fun IrProperty.isJvmStatic(): Boolean =
    hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic) ||
        getter?.hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic) == true
```
`JvmStandardClassIds.Annotations.JvmStatic` is a `ClassId` (not `@K1Deprecation`-gated); the
`IrAnnotationContainer.hasAnnotation(classId: ClassId)` overload (not the `FqName` overload) is the one to use.
Both exist in `kotlin-compiler-2.4.20.jar` (confirmed via classfile listing) and have existed since at least
`2.0.21` (see per-line matrix below) — only the `FqName`-overload-plus-`JVM_STATIC_ANNOTATION_FQ_NAME` path is
newly gated in `2.4.20`.

### Per-Kotlin-major API matrix (ground-truthed, drives KPLUG-02's exact variant boundaries)

Confirmed by `javap`-ing the real pinned compiler jars for all three lines (not inferred from error messages):

| Symbol | 1.9.25 | 2.0.21 | 2.4.20 (current) |
|---|---|---|---|
| `MESSAGE_COLLECTOR_KEY` location | `CLIConfigurationKeys` **only** — `CommonConfigurationKeys` has no such field | Both `CommonConfigurationKeys` (canonical) and `CLIConfigurationKeys` (deprecated alias, `DeprecationLevel.ERROR`, points back to `CommonConfigurationKeys`) | `CommonConfigurationKeys` only; access requires `@OptIn(MessageCollectorAccess::class)` |
| `IrAnnotationContainer.hasAnnotation` overloads | `(FqName)`, `(IrClassSymbol)` — **no `(ClassId)` overload** | `(FqName)`, `(ClassId)`, `(IrClassSymbol)` | same as 2.0.21 |
| `JVM_STATIC_ANNOTATION_FQ_NAME` gated? | No (`@K1Deprecation` class doesn't exist in this jar at all) | No (same) | Yes, `@K1Deprecation` (ERROR) |
| `JvmStandardClassIds` class present? | **No** | Yes | Yes |
| `IrFunction.parameters` / `IrParameterKind` (unified param API, KT-68003) | **Absent** (genuinely absent, not deprecated — confirmed via `javap` against the real jar's constant pool, matching 74-01's own `KSPIKE01-SINGLE-SOURCE-VIABLE: no` finding) | Absent | Present (this is what current `src/main` uses) |
| Pre-unification equivalents (`valueParameters`, `dispatchReceiverParameter`, `extensionReceiverParameter`, `contextReceiverParametersCount`) | Present, required | Present, required | Removed/superseded |
| `UnsafeDuringIrConstructionAPI` opt-in marker | Absent | Absent | Present, required on several `IrModuleExtractor.kt` members |
| `CompilerPluginRegistrar.pluginId` | `val pluginId` must be declared **without** `override` | without `override` | **with** `override` (current shape) |
| `org.jetbrains.kotlin.ir.util.isNullable` vs. `org.jetbrains.kotlin.ir.types.isNullable` | `ir.types.isNullable` | `ir.types.isNullable` | `ir.util.isNullable` |

**This is why `KSPIKE01-SINGLE-SOURCE-VIABLE: no` is correct and not just a deprecation story**: `2.4.20`'s
variant actively needs APIs (`JvmStandardClassIds`, the `ClassId` `hasAnnotation` overload, `@OptIn`) that are
either absent or differently-shaped on `1.9.25`, and `1.9.25`/`2.0.21` need APIs (`valueParameters`,
`dispatchReceiverParameter`, un-annotated `pluginId`) that don't exist as such on `2.4.20`. A single shared
source file cannot satisfy both without `expect`/`actual` or reflection — genuine per-major source variants are
required, exactly as `74-VERDICT.md`'s `PHASE76-SCOPE` already named.

**Phase 74's own compat patches are the authoritative, javap-verified diffs** — this research's independent
re-derivation (via fresh jar decompilation) matches them exactly, which is itself useful confirmation:
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-2.0.21.patch` (2 files, 16 lines)
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-01-compat-1.9.25.patch` (3 files, 18 lines — superset of the above, plus the `MESSAGE_COLLECTOR_KEY` → `CLIConfigurationKeys` swap)
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.4.1.patch` (removes `@OptIn(UnsafeDuringIrConstructionAPI::class)` from `DataClassIrOriginTest.kt` — a **test file**, not just `src/main`; confirms the per-major-variant scope also reaches into `src/test` for any file that references the same gated compiler-internal symbols directly)
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-harness-0.6.0.patch` (no change needed — `2.0.21` tolerates the current test harness code as-is)

**Important scope note for the plan:** at least 5 test files were deleted (not patched) during Phase 74's
measurement to reach a compiling test source set per leg — `ContextParameterIrProbeTest.kt`,
`ExtensionReceiverIrProbeTest.kt`, `KettleTastyPipelineTest.kt`, `VarargIrProbeTest.kt` (2.0.21 leg, 4 files) plus
`ValueClassIrProbeTest.kt` (1.9.x leg only, 5th file). Per `74-VERDICT.md` scope point 4, these are **unresolved,
not handled** — Phase 76 must investigate and restore/patch them per line, not silently continue excluding them.

### Fixing the classpath/stdlib ceiling (KPLUG-03's new requirement)

**Root cause, confirmed by reading kctfork's actual source** (`AbstractKotlinCompilation.kt` /
`KotlinCompilation.kt` in `ZacSweers/kotlin-compile-testing`, identical shape across tags `0.4.1`, `0.6.0`, and
`0.14.0`):

```kotlin
// KotlinCompilation.kt — commonClasspaths(), unchanged across all three pinned releases
internal fun commonClasspaths() =
  mutableListOf<File>().apply {
    addAll(classpaths)
    addAll(listOfNotNull(kotlinStdLibJar, kotlinStdLibCommonJar, kotlinStdLibJdkJar,
                          kotlinReflectJar, kotlinScriptRuntimeJar))
    if (inheritClassPath) {
      addAll(hostClasspaths)
    }
  }.distinct()
```
`kotlinStdLibJar`/`kotlinReflectJar`/etc. are `var`-overridable properties on `KotlinCompilation`, each defaulting
via `by default { HostEnvironment.kotlinStdLibJar }`. `HostEnvironment` (confirmed from its real source) finds
them by **scanning the host JVM's own classpath** with a regex (`kotlin-stdlib(-X.Y.Z)?.jar`) — completely
independent of `inheritClassPath`. In `:kettle-compiler-plugin:test`'s JVM, that scan always finds the repo's
own current-pin `kotlin-stdlib-2.4.20.jar` (it's on `testRuntimeClasspath` via `kotlin-compiler-embeddable`),
regardless of which compiler coordinate the per-line-pinning mechanism forced onto the classpath for the
*compiler* itself. **Setting `inheritClassPath = false` alone does NOT fix this** — the stdlib/reflect/script-
runtime jars are added unconditionally, only the *extra* host-classpath addition is gated by that flag.

**Concrete, source-grounded fix** — explicitly override all five jar properties per forced-older line, using a
Gradle-resolved, version-matched coordinate set (the same "detached configuration, `isTransitive=false`" pattern
Phase 75 already built for the skew fixture's `kotlin19Stdlib`/`kotlin20Stdlib` configurations):

```kotlin
// test harness, per-older-line variant (NOT the current/2.4.20 variant, which keeps inheritClassPath=true)
val compilation = KotlinCompilation().apply {
    inheritClassPath = false
    classpaths = emptyList() // or a curated, non-stdlib-bearing subset if a fixture genuinely needs one
    kotlinStdLibJar = resolvedKt19StdlibJar          // from a new kotlin19Stdlib-equivalent configuration
    kotlinStdLibCommonJar = resolvedKt19StdlibCommonJar
    kotlinStdLibJdkJar = resolvedKt19StdlibJdk8Jar
    kotlinReflectJar = resolvedKt19ReflectJar
    kotlinScriptRuntimeJar = resolvedKt19ScriptRuntimeJar
    compilerPluginRegistrars = listOf(/* the 1.9.25-variant-compiled KettlePluginRegistrar */)
    commandLineProcessors = listOf(/* the 1.9.25-variant-compiled KettleCommandLineProcessor */)
    jdkHome = /* unaffected — jdkHome is independent of classpaths/inheritClassPath */
}
```
This is architecture-correction-aligned: it does NOT touch Kettle's own build-time Kotlin pin, only the
in-process compiler's view of ITS OWN compile classpath for the test-fixture source strings it compiles.

**What this research cannot settle:** whether this is *sufficient*. 74-VERDICT.md's own `KSPIKE02-RECOMMENDED-
KCTFORK-{1.9,2.0}: none` was recorded because no leg reached a full green differential — but no leg in Phase 74
attempted this specific fix either (74-03's own key-decision explicitly declined to, calling it "an
architectural change to the measurement apparatus itself"). A real implementation attempt, not further
research, is the only way to find out if a second-order ceiling (e.g., the plugin's own compiled bytecode or a
test fixture that genuinely needs kettle-model types in its compiled source) still blocks it. If it does, that
is the honest finding the user has already pre-authorized disclosing (see KPLUG-03's "or an honestly disclosed
partial subset" clause and the "Open Questions" section below).

### Out-of-process route (research question 3 — a real, viable alternative, not evaluated as primary)

Kotlin's standard `-Xplugin=<jar> -P plugin:<id>:<option>=<value>` CLI mechanism discovers a compiler plugin via
`META-INF/services/org.jetbrains.kotlin.compiler.plugin.{CompilerPluginRegistrar,CommandLineProcessor}` —
confirmed Kettle's own plugin jar ALREADY ships both service files
(`kettle-compiler-plugin/src/main/resources/META-INF/services/...`), so a per-line-compiled `kettle-compiler-
plugin.jar` could be registered via `-Xplugin=` on the SAME out-of-process `JavaExec` + `K2JVMCompiler`
mechanism Phase 75 already built (`registerRealKotlincSkewBuild` in `kettle-testkit/build.gradle.kts`) with
`-no-stdlib -classpath <version-matched stdlib>` — which is in fact the exact same "explicit, non-inherited,
version-matched classpath" shape this research independently derived for the kctfork-side fix. SPI-based plugin
loading, confirmed via Kotlin ecosystem documentation, is the standard pattern (`-Xplugin={jar}` + `-P
plugin:{pluginId}:{option}={value}`; e.g. KSP and the `jvm-abi` plugin both work this way).

**Key architectural difference from kctfork, not a drop-in swap:** kctfork's `onModuleExtracted`/`onIrModule`
callbacks hand the test an in-process `KModule`/`IrModuleFragment` object directly — impossible across a forked
`JavaExec` process boundary. An out-of-process differential test for the older lines would instead need to
assert against the **written `.tasty` files on disk** (exactly the pattern several existing Kettle tests already
use for ground-truth comparison against real `scalac` output, e.g. `FacadeJvmGroundTruthTest`) — a legitimate,
already-precedented assertion style in this codebase, but a genuine re-architecture of what "the differential
test" means for that leg, not a mechanical port.

**Recommendation:** keep this as the documented fallback/escalation path if the kctfork classpath-override fix
proves insufficient, not the first attempt — it is more Gradle/JavaExec plumbing to build from scratch, whereas
the kctfork override only needs new `var` assignments on an already-working harness.

### Gradle wiring for KPLUG-01

`gradle/libs.versions.toml`'s own header comment is an explicit, authoritative constraint already discovered by
this project: version-catalog aliases "bake in their version at TOML-parse time and cannot be overridden with
`-P`" — which is exactly why the Kotlin/Scala test-matrix versions live in `gradle.properties`, not the catalog.
The two OLDER-line kctfork pins (`0.4.1`, `0.6.0`) do NOT need `-P` overridability — per the
`kettle-kctfork-version-pairing` skill's own "hard compatibility cliff" finding, they are permanently,
historically fixed to their matching Kotlin line and are never meant to be bumped independently. The CURRENT
line's kctfork (`0.14.0`) already lives in the catalog correctly (bumped in lockstep with `kettleKotlinVersion`
per KOTVER-02). The clean, policy-consistent extension:

```toml
# [versions] — unchanged: kctfork = "0.14.0" stays the lockstep-bumped current-line pin
[libraries]
kctfork-core = { module = "dev.zacsweers.kctfork:core", version.ref = "kctfork" }
# NEW — permanently frozen per-line pins, deliberately NOT version.ref'd (never bumped independently,
# see kettle-kctfork-version-pairing skill): matches the already-measured-clean pairings from 74-VERDICT.md.
kctfork-core-kt19 = { module = "dev.zacsweers.kctfork:core", version = "0.4.1" }
kctfork-core-kt20 = { module = "dev.zacsweers.kctfork:core", version = "0.6.0" }
```
Confirmed this does NOT trip the existing anti-hardcode CI guard (`.github/workflows/ci.yml`'s "Assert no Kotlin
or Scala 3 version literal is hardcoded outside gradle.properties" step): it greps for the literal *Kotlin/Scala*
version strings (`1.9.25`/`2.0.21`/`2.4.20`/etc.), not kctfork's own version strings — `0.4.1`/`0.6.0` do not
collide with any guarded value.

**What KPLUG-01 cannot avoid:** kctfork + its matched `kotlin-compiler`/`kotlin-compiler-embeddable` coordinate
occupy the SAME classpath slot competitively (the cross-major control's clean `NoSuchMethodError` in 74-03 proves
this) — three different pairings cannot coexist on one `testRuntimeClasspath` the way the skew fixture's three
independent JAR *artifacts* coexist on one classpath today. This requires either (a) three separate Gradle test
source sets/tasks (`test`, `testKt19`, `testKt20`), each with its own resolved `testRuntimeClasspath`, or (b) a
single test task re-run three times with a `-P`-selected dependency swap (closer to the deferred-items.md
warning's literal wording, `-PkctforkKotlinLine=<key>`, but riskier for Gradle build-cache correctness across
re-invocations of the same task with different inputs). Given KPLUG-02 already requires three separately-
*compiled* `src/main` variants (their own `compileClasspath` must each point at a different `kotlin-compiler`
coordinate too), **three distinct source sets (main/mainKt19/mainKt20 and test/testKt19/testKt20) is the more
coherent design** — it solves both KPLUG-01 and KPLUG-02's classpath-separation needs with one mechanism, and
gives KGATE-01/02 three distinct, independently-cacheable task names to run in CI rather than three `-P`-flag
invocations of the same task.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Forcing a specific Kotlin compiler + stdlib + reflect + script-runtime jar set onto an in-process `KotlinCompilation` | A custom classloader-isolation shim | kctfork's own already-public `var` properties (`classpaths`, `kotlinStdLibJar`, `kotlinStdLibCommonJar`, `kotlinStdLibJdkJar`, `kotlinReflectJar`, `kotlinScriptRuntimeJar`, `inheritClassPath`) | They are the library's own supported override surface, unchanged across all three pinned releases — no fork or reflection needed |
| Registering a compiler plugin in an out-of-process `kotlinc` invocation | A hand-rolled plugin-loading shim | Standard `-Xplugin=<jar> -P plugin:<id>:<option>=<value>` CLI flags, discovered via the plugin jar's own `META-INF/services` entries (already present) | This is the exact mechanism every real consumer's build (and KSP/`jvm-abi`) already uses; Kettle's jar is already wired for it |

**Key insight:** every mechanism this phase needs (version-matched classpath construction, out-of-process plugin
registration, per-line Gradle configuration resolution) already has a working precedent somewhere in this
repo or in kctfork's own public API — Phase 76's job is composing them correctly, not inventing new ones.

## Common Pitfalls

### Pitfall 1: Assuming `inheritClassPath = false` alone fixes the ceiling
**What goes wrong:** Setting only `inheritClassPath = false` without also overriding the five stdlib/reflect/
script-runtime jar properties still resolves them via `HostEnvironment`'s host-classpath scan, which still finds
the repo's own current-pin stdlib.
**Why it happens:** `commonClasspaths()` adds those five jars UNCONDITIONALLY, before checking `inheritClassPath`
at all — confirmed by reading the real source for all three pinned releases.
**How to avoid:** Override all five properties explicitly to version-matched jars, not just `inheritClassPath`.
**Warning signs:** The exact same `"binary version of its metadata is X.Y.Z, expected version is A.B.C"` message
recurring unchanged after flipping `inheritClassPath`.

### Pitfall 2: Sharing the 2.4.20-only API fix with the older-line variants
**What goes wrong:** Using `JvmStandardClassIds` or `@OptIn(MessageCollectorAccess::class)` in a source file that
also needs to compile against the `1.9.25` compiler jar fails with an unresolved-reference error — those
classes/annotations genuinely do not exist in that jar (confirmed via classfile listing, not inferred).
**Why it happens:** It is tempting to "fix forward" everywhere once the right 2.4.20 API is found.
**How to avoid:** Per-Kotlin-major variants must diverge at exactly these points; keep the ORIGINAL,
still-unflagged `JVM_STATIC_ANNOTATION_FQ_NAME`/`hasAnnotation(FqName)`/`CLIConfigurationKeys.MESSAGE_COLLECTOR_KEY`
calls (unmodified) in the 1.9.25/2.0.21 variants.
**Warning signs:** `compileKotlin` failing with "unresolved reference: JvmStandardClassIds" (or similar) only on
the forced-older-compiler variant's own compile task.

### Pitfall 3: Treating `KSPIKE02-RECOMMENDED-KCTFORK-{1.9,2.0}: none` as "kctfork pairing is bad"
**What goes wrong:** Re-deriving or second-guessing the `0.4.1`↔`1.9.x`/`0.6.0`↔`2.0.21` pairing choice.
**Why it happens:** The literal string "none" in 74-VERDICT.md's machine-readable block reads like a rejection.
**How to avoid:** Re-read 74-VERDICT.md's own reconciliation: "none" means "no pairing reached a full green
differential end to end" — a consequence of the UNRELATED classpath ceiling, not evidence the pairing itself is
wrong. `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes` and the cross-major control's clean `NoSuchMethodError`
independently prove the pairing mechanism itself works correctly.
**Warning signs:** A plan that re-spikes kctfork-version compatibility instead of building on 74-VERDICT.md's
`PHASE76-SCOPE` line directly.

### Pitfall 4: Forgetting the 5 deleted test files
**What goes wrong:** Treating the per-line differential suite as "done" once the remaining (non-deleted) tests
pass, silently leaving `ContextParameterIrProbeTest.kt`/`ExtensionReceiverIrProbeTest.kt`/
`KettleTastyPipelineTest.kt`/`VarargIrProbeTest.kt`/`ValueClassIrProbeTest.kt` excluded forever.
**Why it happens:** They were deleted (not skipped/disabled) during Phase 74's measurement to reach a compiling
test source set, so they're invisible in a normal `./gradlew test` run unless someone goes looking.
**How to avoid:** `74-VERDICT.md`'s own scope point 4 is explicit: these are "unresolved, not merely handled."
**Warning signs:** A gate-evidence file that doesn't mention these 5 filenames at all.

## Code Examples

### Verified 2.4.20-only fix for `KettleTastyPipeline.kt`
```kotlin
// Source: direct decompilation of kotlin-compiler-2.4.20.jar / -sources.jar
// org.jetbrains.kotlin.config.MessageCollectorAccess:
//   @RequiresOptIn("Direct access to the message collector is discouraged. Consider using
//   `CompilerConfiguration.report`.") annotation class MessageCollectorAccess
// org.jetbrains.kotlin.config.CommonConfigurationKeys (messageCollector extension property):
//   @MessageCollectorAccess
//   var CompilerConfiguration.messageCollector: MessageCollector
//       get() = get(CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY, MessageCollector.NONE)
import org.jetbrains.kotlin.config.MessageCollectorAccess
import org.jetbrains.kotlin.config.messageCollector

@OptIn(MessageCollectorAccess::class)
private fun warn(message: String) {
    configuration.messageCollector.report(CompilerMessageSeverity.WARNING, "Kettle: $message", null)
}
```

### Verified 2.4.20-only fix for `IrModuleExtractor.kt`'s `isJvmStatic`
```kotlin
// Source: direct decompilation of kotlin-compiler-2.4.20.jar / -sources.jar
// org.jetbrains.kotlin.name.JvmStandardClassIds.Annotations.JvmStatic: ClassId (not K1Deprecation-gated)
// org.jetbrains.kotlin.ir.util.IrUtils.kt:
//   fun IrAnnotationContainer.hasAnnotation(classId: ClassId): Boolean = annotations.hasAnnotation(classId)
import org.jetbrains.kotlin.name.JvmStandardClassIds

private fun IrProperty.isJvmStatic(): Boolean =
    hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic) ||
        getter?.hasAnnotation(JvmStandardClassIds.Annotations.JvmStatic) == true
```

### Verified kctfork classpath-override shape (same across 0.4.1/0.6.0/0.14.0)
```kotlin
// Source: github.com/ZacSweers/kotlin-compile-testing, tags 0.4.1 / 0.6.0 / 0.14.0,
// core/src/main/kotlin/com/tschuchort/compiletesting/KotlinCompilation.kt — commonClasspaths()
internal fun commonClasspaths() =
    mutableListOf<File>().apply {
        addAll(classpaths)
        addAll(listOfNotNull(kotlinStdLibJar, kotlinStdLibCommonJar, kotlinStdLibJdkJar,
                              kotlinReflectJar, kotlinScriptRuntimeJar))
        if (inheritClassPath) { addAll(hostClasspaths) }
    }.distinct()
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| `kettle-compiler-plugin`'s `src/main` assumed single-source-tree viability across Kotlin lines | Per-Kotlin-major source variants required (KPLUG-02) | Measured by Phase 74 (`KSPIKE01-SINGLE-SOURCE-VIABLE: no`), re-confirmed independently by this research's own jar decompilation | Drives the Gradle source-set redesign this phase must do |
| kctfork's `inheritClassPath=true` assumed sufficient for any forced-compiler-version leg | Explicit `classpaths`/`kotlinStdLibJar`/etc. override required for any leg whose compiler differs from the host's own pinned stdlib | Measured by Phase 74 (`KSPIKE02`), root-caused precisely by this research (kctfork's own `commonClasspaths()` source) | The concrete fix candidate KPLUG-03 needs attempted |

**Deprecated/outdated:**
- `.claude/skills/kettle-kotlin-version-matrix-cartesian` and `.claude/skills/kettle-measurement-spike-scope-
  invisibility` both still describe the superseded "rebuild everything per `-PkotlinVersion` line" model that
  the 2026-10-08 architecture correction walked back. `deferred-items.md` already flagged these for correction
  or retirement, "likely Phase 76" — this phase is the right place to update or retire them, since it is the
  first phase to actually touch the kctfork/compiler-plugin multi-version seam these skills (incorrectly)
  describe.

## Open Questions

1. **Is the explicit-classpath-override fix actually sufficient to reach a fully green differential suite on
   1.9.25/2.0.21, or does a second-order ceiling remain?**
   - What we know: the mechanism (kctfork's own public override properties) is real, stable across all three
     pinned releases, and directly addresses the exact root cause 74-VERDICT.md measured (confirmed down to the
     `HostEnvironment` classpath-scan regex).
   - What's unclear: whether any EXISTING test fixture's inline source string references a type that still
     needs something the forced-older compiler's own metadata-read ceiling can't parse, independent of the
     stdlib swap (e.g. if a fixture snippet were ever extended to use a construct unavailable pre-2.2).
   - Recommendation: attempt the fix for real, on the smallest possible single test (mirroring Phase 74's own
     "at least one differential test per line" scope), before committing to fixing the entire suite — if it
     goes green, scale up; if not, the exact NEW error message is itself the next concrete research question.

2. **Which Gradle wiring shape (source-set-per-line within one module, vs. separate subprojects) does the rest
   of the codebase's conventions favor?**
   - What we know: the existing Scala-matrix pattern (kettle-kctfork-version-pairing skill) favors "extend the
     existing module, don't create new ones"; KPLUG-02's compile-classpath separation needs are real either way.
   - What's unclear: whether `kettle-compiler-plugin`'s existing build script can cleanly host three source
     sets' worth of distinct `kotlin-compiler` coordinate dependencies without Gradle configuration-cache or
     dependency-resolution friction (not measured by this research — no build script changes were attempted).
   - Recommendation: the planner should scope an early task to prototype just the Gradle source-set/configuration
     skeleton (no source changes yet) and confirm it resolves three distinct `kotlin-compiler` coordinates onto
     three distinct compile/test classpaths before writing any of the actual per-line Kotlin source.

3. **Do any of the 5 deleted test files (`ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
   `KettleTastyPipelineTest.kt`, `VarargIrProbeTest.kt`, `ValueClassIrProbeTest.kt`) need their OWN per-major
   variant, or do they compile unmodified once `src/main`'s variant exists?**
   - What we know: `74-03-harness-0.4.1.patch` shows at least one existing test file
     (`DataClassIrOriginTest.kt`) needed its own `@OptIn(UnsafeDuringIrConstructionAPI::class)` removed for the
     1.9.x leg — so at least some test files are NOT automatically safe.
   - What's unclear: whether the 5 deleted files specifically reference any of the gated/absent symbols this
     research catalogued, since they were deleted (not patched) and their own would-be diffs were never
     captured.
   - Recommendation: restore each deleted file on its own worktree/branch per line FIRST (before writing new
     production code), let the compiler's own error (if any) name the exact symbol, and apply the same
     per-major-variant treatment this research already worked out for `src/main`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle's `useJUnitPlatform()` — `kettle-compiler-plugin/build.gradle.kts` |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file) |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.PluginRegistrarTest"` (single-class, current/default leg) |
| Full suite command | `./gradlew :kettle-compiler-plugin:test` (default leg); per-line equivalents depend on whichever Gradle task-naming scheme this phase's plan adopts (e.g. `:kettle-compiler-plugin:testKt19`) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| KPLUG-01 | kctfork pin resolves correctly per Kotlin line | integration | `./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath` (per-line variant, once the source-set split exists) | ❌ Wave 0 — the per-line configuration/source-set doesn't exist yet |
| KPLUG-02 | `kettle-compiler-plugin:src/main`'s per-major variant compiles cleanly per line | unit (compile-only) | `./gradlew :kettle-compiler-plugin:compileKotlin` (default leg, already exists) / `:compileKotlinKt19` / `:compileKotlinKt20` (new) | ⚠️ default leg exists but currently RED (the two 2.4.20-bump regressions); the two older-line variants don't exist yet |
| KPLUG-03 | Differential/acceptance suite passes per line (or honestly discloses a partial subset) | integration | `./gradlew :kettle-compiler-plugin:test` (default)/`:testKt19`/`:testKt20` (new) | ❌ Wave 0 for the two new legs; default leg exists but currently blocked upstream by KPLUG-02's compile break |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "<ClassJustTouched>"` (fast, single-class)
- **Per wave merge:** `./gradlew :kettle-compiler-plugin:test` (default leg) plus whichever new per-line task(s) that wave introduced
- **Phase gate:** full `:kettle-compiler-plugin:test` + per-line equivalents green (or the honestly-disclosed-partial subset explicitly named in the phase's own closing docs) before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] Fix the two 2.4.20-bump regressions in `src/main` (unblocks the default leg's EXISTING test task — no new test file needed, just the two source fixes above)
- [ ] Restore the 5 deleted test files (`ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `KettleTastyPipelineTest.kt`, `VarargIrProbeTest.kt`, `ValueClassIrProbeTest.kt`) on the default leg first, confirming they still pass there, before touching any per-line variant
- [ ] Gradle source-set/configuration skeleton for the two older-line variants (`mainKt19`/`mainKt20`, `testKt19`/`testKt20`, or the subproject equivalent) — framework install/wiring, no Kotlin source changes yet
- [ ] A new, explicit, per-line resolved stdlib/reflect/script-runtime `Configuration` set (mirroring `kettle-testkit`'s `kotlin19Stdlib`/`kotlin20Stdlib`), feeding kctfork's `kotlinStdLibJar`/etc. overrides

## Sources

### Primary (HIGH confidence)
- Direct `javap`/jar-listing inspection of `~/.gradle/caches/.../kotlin-compiler-{1.9.25,2.0.21,2.4.0,2.4.20}.jar` (local, already-resolved artifacts) — `MESSAGE_COLLECTOR_KEY` location, `hasAnnotation` overloads, `JvmStandardClassIds`/`K1Deprecation`/`MessageCollectorAccess` class presence, per line
- Direct extraction of `kotlin-compiler-{2.4.0,2.4.20}-sources.jar` — `IrUtils.kt`, `AnnotationUtil.kt`, `JvmStandardClassIds.kt`, `K1Deprecation.kt`, `MessageCollectorAccess.kt`, `CliDiagnosticReporting.kt`, `ReportingUtils.kt` real source for both the before- and after-bump state
- `github.com/ZacSweers/kotlin-compile-testing` (kctfork), tags `0.4.1`/`0.6.0`/`0.14.0` — `AbstractKotlinCompilation.kt`, `KotlinCompilation.kt`, `HostEnvironment.kt` real source, fetched fresh via `raw.githubusercontent.com`
- `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-VERDICT.md` and its four `evidence/*.txt`/`*.patch` files — the phase-owned, committed, re-runnable measurement this phase's scope is gated on
- `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md` and `75-01-SUMMARY.md` — the explicit hand-off and the exact two 2.4.20-bump error messages
- Local repo source: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/{KettleTastyPipeline,KettlePluginRegistrar,KettleCommandLineProcessor}.kt`, `ir/IrModuleExtractor.kt`; `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`; `kettle-testkit/build.gradle.kts`'s `registerRealKotlincSkewBuild`; `gradle/libs.versions.toml`; `gradle.properties`; `.github/workflows/ci.yml`

### Secondary (MEDIUM confidence)
- WebSearch on `-Xplugin=`/`-P plugin:` CLI registration mechanics — cross-verified against the fact that Kettle's own plugin jar already ships the matching `META-INF/services` files, and against kctfork's own `ServiceLoaderLite.findImplementations(CompilerPluginRegistrar::class.java, ...)` discovery code (same SPI contract)

### Tertiary (LOW confidence)
- None — every claim in this document that matters for KPLUG-01/02/03 was verified against a primary source (real jar/source inspection) rather than left as a WebSearch-only claim.

## Metadata

**Confidence breakdown:**
- Standard stack (kctfork/Kotlin pinning): HIGH — unchanged from Phase 75's own already-measured pins, re-verified present in the local Gradle cache
- Architecture (per-major source variants, classpath-override fix): HIGH for WHAT needs to change (ground-truthed against real jars/source); MEDIUM for the Gradle wiring SHAPE (multiple valid designs, no single prescribed answer in this codebase yet); LOW/disclosed-gap for whether the classpath fix alone is sufficient (genuinely unmeasured — requires a real attempt)
- Pitfalls: HIGH — each pitfall traces to a specific, cited piece of real source or a specific 74-VERDICT.md finding, not speculation

**Research date:** 2026-10-09
**Valid until:** Until the next Kotlin-compiler-jar bump on any of the three lines (fast-moving — re-verify jar contents, not just version numbers, before relying on this document's per-line API matrix if any pin changes)
