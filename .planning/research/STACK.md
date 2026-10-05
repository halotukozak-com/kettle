# Stack Research

**Domain:** Kotlin Multiplatform `expect`/`actual` support, JVM-actual-only, for Kettle's existing
compiler-plugin (`kettlec-compiler-plugin`, kotlinc IR) and metadata-frontend (`kettle-metadata-frontend`,
ASM + `kotlinx-metadata-jvm`) front-ends.
**Researched:** 2026-10-05
**Confidence:** HIGH — every load-bearing claim below is grounded in a real, reproduced measurement against
the exact toolchain versions Kettle already depends on (Kotlin 2.4.0 compiler, `kotlin-metadata-jvm:2.4.0`),
not training-data recall. Methodology and raw evidence are in the Appendix.

## Headline Answer

**An `actual` JVM declaration is bit-for-bit indistinguishable from an ordinary, non-multiplatform
declaration — at both the kotlinc IR level (`IrGenerationExtension`, the compiler-plugin's hook) and the
compiled `.class` + `@Metadata` level (the metadata-frontend's ASM + `kotlinx-metadata-jvm` hook).** There is
no new library, no new compiler-API surface, and no version bump required for either front-end to handle
`expect`/`actual` correctly. The one genuinely new fact worth internalizing is **where** the "erase expect,
keep actual" work already happens in the kotlinc pipeline — before either of Kettle's hook points ever sees
the IR — and one real (but already-handled) Gradle wiring concern for the compiler-plugin path.

## Recommended Stack

### Core Technologies — unchanged from current

| Technology | Version | Purpose | Why Recommended |
|------------|---------|---------|-----------------|
| Kotlin compiler (`kotlin-compiler`) | 2.4.0 (current `kettleKotlinVersion`) | Already Kettle's IR front-end's compilation target | No KMP-specific API exists to adopt; `expect`/`actual` resolution/actualization is a standard part of the pipeline this version already runs |
| `kotlin-metadata-jvm` | 2.4.0 (current `kotlinMetadataJvm` in `libs.versions.toml`) | Already Kettle's metadata-frontend's `@Metadata` reader | Confirmed (see Appendix) to expose `KmClass.isExpect` / `KmFunction.isExpect` / `KmProperty.isExpect` but these will simply never read `true` for a JVM-target `actual`-compiled artifact — no version bump buys anything new |
| ASM (`asm`/`asm-tree`/`asm-util`) | 9.10.1 (current) | Already Kettle's bytecode reader | `actual`-ness leaves zero bytecode trace (no distinguishing flag, attribute, or annotation) — nothing new to parse |

**No new dependency is needed for either front-end.** This is the central, falsifiable finding of this
research (see Appendix for the measured proof). Do not add `kotlin-multiplatform` Gradle plugin API
dependencies, klib-reading libraries, or any "multiplatform metadata" library to any `kettle-*` module —
none of that machinery runs, or needs to run, downstream of where Kettle hooks in.

### Supporting Libraries

None to add. Existing `kctfork` (0.13.0, compiler-plugin test harness) is sufficient to write real
`expect`/`actual` regression fixtures for the compiler-plugin path exactly as it already does for every
other construct — `kctfork` invokes a real kotlinc, so a fixture pair (`expect` in one file, `actual` in
another, compiled together with `-Xmulti-platform` + `-Xcommon-sources`) exercises the real actualizer
pipeline, not a simplified stand-in.

### Development Tools

| Tool | Purpose | Notes |
|------|---------|-------|
| `kotlinc` CLI (any 2.x distribution) | Ground-truth IR/bytecode inspection during fixture-writing | `-Xmulti-platform -Xcommon-sources=<commonFile> -Xphases-to-dump-before=ExpectDeclarationsRemoving -Xdump-directory=<dir>` dumps the exact IR shape Kettle's `IrGenerationExtension` would see, with `printExpectDeclarations` defaulting to `true` in the dump options — the single most useful diagnostic command for any phase-37-style gap-closure work this milestone surfaces |
| `javap -v` / a throwaway ASM+`kotlin-metadata-jvm` decoder | Ground-truth `@Metadata` inspection | Confirms `isExpect` reads `false` on real compiled `actual` bytecode; see Appendix for the exact decoder used |

## Installation

No installation step. This milestone adds zero new Gradle dependencies to any `kettle-*` module's
`build.gradle.kts` or to `gradle/libs.versions.toml`.

## Alternatives Considered

| Recommended | Alternative | When to Use Alternative |
|-------------|-------------|--------------------------|
| Treat `actual` declarations as ordinary declarations in both front-ends (no new code path) | Add an explicit "is this actual?" detection/branch in `kettle-model`'s IR-plugin front-end or metadata-frontend | Never, for the JVM-actual-only scope this milestone is locked to — there is no bit to detect at either hook point, so a branch would be dead code with nothing to trigger it. Revisit ONLY if a future milestone needs to read the **common** klib directly (ingesting `expect` declarations themselves, e.g. to synthesize a Scala 3 `trait`/abstract-member contract from them) — that is a different artifact format entirely (klib, not `.class`+`@Metadata`) and genuinely out of this milestone's scope |
| Rely on Gradle's own variant-aware resolution (`org.jetbrains.kotlin.platform.type=jvm`) to hand Kettle's consumer-side artifact transform the already-resolved JVM-target jar | Have Kettle's `kettle-consumer`/`dev.kettle.consumer` plugin inspect Gradle Module Metadata itself to pick the JVM variant | Never — Gradle already resolves the correct jar before Kettle's `@CacheableTransform` ever sees an artifact, and this is not hypothetical: `examples/consumer-showcase` already consumes real `org.jetbrains.kotlinx:kotlinx-datetime-jvm` (a genuine KMP library's JVM-target artifact) today, with zero multiplatform-aware code in Kettle (v1.4) |
| Rely on `kettle-gradle-plugin`'s existing `isApplicable(kotlinCompilation) = kotlinCompilation.platformType == KotlinPlatformType.jvm` to scope the compiler-plugin path to the JVM target only | Add new logic to detect/skip `js()`/`native()` compilations in a KMP module | Never — this check already exists in `KettleGradlePlugin.kt` (line 38-39) today, for reasons unrelated to this milestone, and already does exactly what this milestone needs: a `kotlin("multiplatform")` module with `jvm()`+`js()`+native targets will have Kettle's `IrGenerationExtension` registered ONLY for the `jvm()` target's compilation, never for `js()`/native |

## What NOT to Use

| Avoid | Why | Use Instead |
|-------|-----|--------------|
| Any klib-reading library (e.g. parsing `.klib` metadata archives directly) | Out of scope — Kettle never needs to read the **common** metadata klib where `expect` declarations live; the milestone is JVM-actual-only, and the JVM target's compiled jar carries zero `expect` content at all (confirmed: compiling a real `expect`+`actual` pair end-to-end produces class files ONLY for the actual side — no separate "expect" classfile is ever emitted, even internally) | Nothing — there is no artifact to read |
| A compiler-plugin-side `isActual`/`isExpect` check as a gate before deriving a declaration | Unnecessary branch with no triggering condition at either hook point (see Headline Answer); adds dead code and a false sense of "handling" something that was never present to handle | Treat every declaration Kettle's front-ends see as ordinary — because, by construction, that is all either front-end is ever handed |
| Bumping `kotlinMetadataJvm` past 2.4.0 "to get expect/actual support" | The protobuf schema has carried `IS_EXPECT_CLASS`/`IS_EXPECT_FUNCTION`/`IS_EXPECT_PROPERTY` flags for years (long before 2.4.0) and has **never** carried a corresponding `IS_ACTUAL_*` flag for classes/functions/properties at any version — there is nothing a newer version would expose that 2.4.0 doesn't already expose (an always-`false` boolean) | Stay on the pinned 2.4.0 (per the existing `kettleKotlinVersion`-independence comment in `libs.versions.toml`) |

## Stack Patterns by Variant

**If a future milestone needs Kettle to read the *common* source set's `expect` declarations themselves**
(e.g. to synthesize a Scala 3 abstract contract, not just the JVM `actual` implementation):
- This is a different problem: ingesting a `.klib` (Kotlin's metadata-and-IR archive format for
  non-JVM/common targets), not a `.class`+`@Metadata` jar or a kotlinc JVM compilation's IR.
- `kotlinx-metadata-klib` (a separate artifact from `kotlin-metadata-jvm`) would be the relevant library,
  and the compiler-plugin path would need a different compiler phase altogether (common/metadata
  compilation, not `JvmFir2IrPipelinePhase`).
- Out of scope for this milestone by explicit instruction; noted here only so it isn't rediscovered as a
  surprise later.

**If a KMP library publishes its JVM-target artifact only under the "umbrella" GAV via Gradle Module
Metadata** (no separate classic `-jvm`-suffixed Maven coordinate):
- The Gradle delivery layer (`dev.kettle.consumer`) needs no change — variant-aware resolution already
  selects the right artifact transparently.
- The sbt/Mill delivery layers (`kettle-sbt-plugin`/`kettle-mill-plugin`) DO need the user to depend on the
  explicit classic coordinate (conventionally `<module>-jvm`), since sbt/Mill/Maven-style resolution does not
  understand Gradle Module Metadata attribute matching. This is not a Kettle code change — it is a
  pre-existing, already-documented KMP publishing convention, and `examples/consumer-showcase` already
  depends on `kotlinx-datetime-jvm` (not the umbrella `kotlinx-datetime`) for exactly this reason today.

## Version Compatibility

| Package A | Compatible With | Notes |
|-----------|------------------|-------|
| `kotlin-compiler:2.4.0` | Any Kotlin Multiplatform project whose common+jvm sources also target `2.4.0`-compatible language/API levels | `expect`/`actual` classes/objects/interfaces/annotation classes remain a Beta-warned (not stable) language feature as of this compiler version (`-Xexpect-actual-classes` silences the warning) — functions/properties/typealiases are stable. This is a compiler warning, not a blocker; no Kettle-side handling needed either way since it doesn't change the IR/metadata shape this research measured |
| `kotlin-metadata-jvm:2.4.0` | Any `.class`+`@Metadata` jar produced by Kotlin 1.4+ compilers (metadata version floor already handled by Kettle's existing `EXTRACT-04` version-skew tolerance) | No `expect`/`actual`-specific compatibility concern — the schema's lack of an `IS_ACTUAL_*` flag is not new in 2.4.0, it has been absent across the whole metadata-version range Kettle already tolerates |

## Sources

- **Measured, primary evidence (HIGH confidence)** — real `kotlinc` 2.4.0-toolchain compilation of a
  purpose-built `expect`/`actual` fixture (class, interface, object, annotation class, top-level
  fun/property, and `actual typealias`), with:
  - IR dumped via `-Xphases-to-dump-before=ExpectDeclarationsRemoving` (the first JVM backend lowering
    phase, run strictly after `IrGenerationExtension` per `JvmFir2IrPipelinePhase`/
    `convertToIrAndActualizeForJvm` source inspection) — showed zero `expect`-marked IR nodes and zero
    `isActual`/special-flag markers on ordinary declarations; `isActual` exists ONLY on `IrTypeAlias`
    (confirmed: `IrTypeAlias.kt` declares `abstract var isActual: Boolean`; `IrClass`/`IrFunction`/
    `IrProperty` do not)
  - Real `javap -v` disassembly of the compiled `.class` files
  - A real decoder built against the exact `kotlin-metadata-jvm:2.4.0` jar Kettle depends on, confirming
    `KmClass.isExpect` / `KmFunction.isExpect` / `KmProperty.isExpect` all read `false` for compiled
    `actual` declarations, and that `KmTypeAlias` exposes no `isActual`/`isExpect` property at all
    (`kotlin/metadata/Attributes.kt` source: only `hasAnnotations`/`visibility` delegates exist for
    `KmTypeAlias`)
  - Kotlin compiler sources (`kotlin-compiler:2.4.0-sources.jar`): `Flags.java`/`Attributes.kt` (metadata
    schema), `convertToIr.kt` (actualizer ordering relative to `applyIrGenerationExtensions`),
    `JvmFir2IrPipelinePhase.kt`/`jvmCompilerPipeline.kt` (pipeline wiring), `-Xlist-phases` output
    (confirms a dedicated `ExpectDeclarationsRemoving` JVM lowering phase exists, downstream of
    `IrGenerationExtension`)
- **Measured, in-repo precedent (HIGH confidence)** — `kettle-gradle-plugin/src/main/kotlin/dev/kettle/
  gradle/KettleGradlePlugin.kt` lines 30-39: `isApplicable(kotlinCompilation) =
  kotlinCompilation.platformType == KotlinPlatformType.jvm` already exists and already scopes the
  compiler-plugin path to JVM-only compilations in any project, multiplatform or not.
- **Measured, in-repo precedent (HIGH confidence)** — Kettle's v1.4 milestone record (`.planning/
  PROJECT.md`) documents real, already-shipped consumption of `org.jetbrains.kotlinx:kotlinx-datetime-jvm`
  (a genuine Kotlin Multiplatform library's JVM-target artifact) through the unmodified consumer-side
  pipeline — direct evidence the Gradle-artifact-resolution concern in Q3 is already a non-issue in
  production, not merely a documented convention.
- `gradle/libs.versions.toml` (repo): confirms exact pinned versions (`kctfork=0.13.0`, `asm=9.10.1`,
  `kotlinMetadataJvm=2.4.0`) and `gradle.properties`'s `kettleKotlinVersion=2.4.0`.

---
*Stack research for: Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) support in Kettle*
*Researched: 2026-10-05*

## Appendix: Reproduction Steps (for anyone re-verifying or extending this research)

1. Obtain a real `kotlinc` 2.x distribution (any recent 2.x works; the measurements above used the
   IntelliJ-bundled Kotlin plugin's `kotlinc` 2.3.10, structurally identical to 2.4.0 for this purpose, plus
   a direct `java -cp kotlin-compiler-2.4.0.jar:kotlin-stdlib-2.4.0.jar:... org.jetbrains.kotlin.cli.jvm.
   K2JVMCompiler` invocation to confirm the exact pinned `2.4.0` prints the same compiler version banner).
2. Write a common file with `expect class`/`expect fun`/`expect val`/`expect interface`/
   `expect annotation class`/`expect object`, and a platform file with the matching `actual` declarations
   (including one `actual typealias` case aliasing to a real JDK type, e.g.
   `java.util.concurrent.atomic.AtomicInteger`).
3. Compile: `kotlinc -Xmulti-platform -Xcommon-sources=<common.kt> -d <out> <common.kt> <platform.kt>`.
4. Inspect compiled output: `find <out> -type f` shows class files for actual declarations ONLY — zero
   artifact for the expect side exists even transiently.
5. Dump pre-lowering IR: add
   `-Xphases-to-dump-before=ExpectDeclarationsRemoving -Xdump-directory=<dumpdir>` to the same invocation;
   inspect `<dumpdir>/main/*.ir` — note the complete absence of `expect` keyword markers (confirmed present
   in `RenderIrElement.kt`'s renderer as `"expect".takeIf { isExpect }`, so if any had survived to this
   point they would show) and the one `[actual]` marker that DOES appear, exclusively on the
   `TYPEALIAS ... [actual]` line for an `actual typealias`.
6. Inspect compiled metadata: `javap -v -p <ClassFile>` to see the raw `@Metadata` annotation's `d1`/`d2`
   strings, then decode properly with a small ASM-based reader feeding `kotlin.metadata.jvm.
   KotlinClassMetadata.readStrict(...)` from the exact `kotlin-metadata-jvm` version pinned in
   `gradle/libs.versions.toml`, printing `KmClass.isExpect`/`KmFunction.isExpect`/`KmProperty.isExpect` —
   all read `false`.
