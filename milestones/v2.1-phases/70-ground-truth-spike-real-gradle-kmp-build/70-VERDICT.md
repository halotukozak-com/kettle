# Phase 70: Ground-Truth Spike -- Real Gradle KMP Build -- Verdict

Measured 2026-10-06. Tools: Gradle 9.6.1, Kotlin (KGP) 2.4.0, Java 21 (`jdk-home` observed in every captured
compile: `/usr/local/Cellar/openjdk@21/21.0.10/libexec/openjdk.jdk/Contents/Home`), Scala 3.9.0
(`kettleScalaLtsVersion`/`kettleScalaLatestVersion`, both pinned to the same version this run).

This document settles all four ROADMAP Phase 70 success criteria against three phase-owned, committed,
re-runnable evidence files -- not against `.planning/research/*` or this plan's own `important_context`
predictions, which this phase's own real measurement corrected in several places (see `## New findings`):

- `evidence/70-01-kmp-jvm-ground-truth.txt` -- SC1 (single-target JVM-only KMP vs plain-JVM differential)
- `evidence/70-02-metadata-skew-preflight.txt` -- SC4 (metadata-version-skew pre-flight)
- `evidence/70-03-kmp-dual-target-gate.txt` -- SC2/SC3 (dual-target task-graph measurement)

Re-runnable mechanisms, all committed, unmodified-plugin, real-`GradleRunner`/real-JVM tests:
`KettleKmpGroundTruthTest.kt`, `KettleKmpGroundTruthDualTargetTest.kt`, `KmpLibraryMetadataSkewTest.kt`.

## SC1 -- real jvm()-only KMP build; actual declarations structurally ordinary

> A real, minimal `kotlin("multiplatform") { jvm() }` module (`commonMain` + `jvmMain`, covering
> `expect`/`actual` class/fun/val/object/interface/annotation class/typealias) builds via a real
> `./gradlew` invocation with Kettle's real, unmodified `kettle-compiler-plugin` applied, and the
> derived TASTY for every `actual` declaration is confirmed structurally ordinary -- zero `isExpect`
> nodes ever reach `IrModuleExtractor` -- recorded in a written, evidence-backed spike verdict.

## Verdict: PASS

From `evidence/70-01-kmp-jvm-ground-truth.txt`'s `## Machine-readable` block, quoted verbatim:

```
KMP-JVM-COMPILE-TASK: :compileKotlinJvm
KMP-JVM-COMPILE-OUTCOME: SUCCESS
KMP-ATTRIBUTION-TASK: :kettleAttachTastyjvmMain
KMP-ATTRIBUTION-OUTCOME: SUCCESS
KMP-JVM-ARGS-HAS-KETTLE-PLUGIN: true
KMP-JVM-ARGS-HAS-COMMONMAIN-SOURCE: true
KMP-JVM-ARGS-MULTIPLATFORM-FLAGS: -Xfragment-refines=jvmMain:commonMain | -Xfragment-sources=jvmMain:<projectDir>/src/jvmMain/kotlin/com/example/ApiJvm.kt,commonMain:<projectDir>/src/commonMain/kotlin/com/example/Api.kt,commonMain:<projectDir>/src/commonMain/kotlin/com/example/Common.kt | -Xfragments=jvmMain,commonMain | -Xmulti-platform
KMP-CONTROL-TASTY-FILES-IDENTICAL: true
KMP-CONTROL-CLASS-FILES-IDENTICAL: true
KMP-TASTY-BYTE-IDENTICAL-COUNT: 5/5
KMP-STRUCTURAL-DECLS-COMPARED: 7
KMP-STRUCTURAL-DECLS-EQUAL: 7
KMP-EXPECT-ONLY-ARTIFACTS: none
KMP-POSITIVE-CONTROL-COMMON-PACKAGE-TASTY: true
KMP-KETTLE-DIAGNOSTICS-KMP: 0
KMP-KETTLE-DIAGNOSTICS-CONTROL: 0
```

The real `:compileKotlinJvm` invocation's own logged kotlinc args contain `-Xplugin=.../kettle-compiler-plugin-...jar`
(Kettle genuinely ran) and `-Xfragment-sources=...,commonMain:<projectDir>/src/commonMain/kotlin/com/example/Api.kt,...`
(the real KGP single-module JVM-target compilation scheme folds the `expect`-only `Api.kt` into the SAME
`kotlinc` invocation Kettle's `IrGenerationExtension` hook runs inside, together with `-Xfragment-refines=jvmMain:commonMain`
and `-Xmulti-platform` -- the actualization already happened by the time Kettle's hook sees this module).
Every `actual` declaration -- `Greeter` class+companion, `Formatter`, `MyAnno`, `Registry`, both file facades
(`ApiJvm$package`, `Common$package`) -- derives a `.tasty` that is byte-identical to the plain `kotlin("jvm")`
control's own output (`KMP-TASTY-BYTE-IDENTICAL-COUNT: 5/5`) and structurally identical via `tasty-query`'s
`declaredNames`/`parentNames`/`signedNamesOf` (`KMP-STRUCTURAL-DECLS-EQUAL: 7/7`). The `expect`-only `Api.kt`
produces zero JVM artifacts of its own (`KMP-EXPECT-ONLY-ARTIFACTS: none`) while the plain `Common.kt` facade in
the SAME source set does produce one (`KMP-POSITIVE-CONTROL-COMMON-PACKAGE-TASTY: true`) -- the falsifiability
control that rules out "a silently broken build that emits nothing for anything."

**Inference chain and its limit, stated exactly as `evidence/70-01-kmp-jvm-ground-truth.txt`'s own
`## Interpretation` states it:** a direct IR-node-level count of `isExpect` nodes reaching
`IrGenerationExtension.generate` inside this real compile is NOT available without instrumenting
`kettle-compiler-plugin`'s own `src/main` production code, which both 70-01 and this verdict are scoped not to
do. The chain above -- real `-Xplugin` presence, real `-Xfragment-sources` showing the expect-only file folded
into the actualized single-module compile, zero JVM output for the expect-only file, byte/structurally
identical `actual`-side output, zero Kettle diagnostics -- is the strongest available real-Gradle-level
substitute for that direct count, not an equivalent replacement for it. The research session's own direct-CLI
`K2JVMCompiler` probe and kctfork's `ArrowSourceFixtureTest` corroborate this same conclusion from a different
angle (neither drove the real `kettle-gradle-plugin` wiring or a real multiplatform Gradle module) but are
cited here only as corroboration, never as the evidence this verdict rests on.

## SC2 -- second, non-JVM target sharing commonMain

> The same module, with a second, non-JVM target added alongside `jvm()` (e.g. `linuxX64()`) sharing the
> same `commonMain`, is built the same real way; the verdict records whether this routes through the
> same single-fragment actualization path Kettle's hook already sees, or differently -- either outcome
> is a located, measured finding, not an assumption.

## Verdict: PASS

From `evidence/70-03-kmp-dual-target-gate.txt`'s `## Machine-readable` block and `## Run A` section, quoted
verbatim:

```
DUAL-JS-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true
DUAL-LINUXX64-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: true
DUAL-JS-JVM-TASTY-SET-EQUALS-SINGLE-TARGET: true
DUAL-LINUXX64-JVM-TASTY-SET-EQUALS-SINGLE-TARGET: true
DUAL-JS-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7
DUAL-LINUXX64-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7
DUAL-JS-COMMONMAIN-COMPILE-COUNT: 3
DUAL-LINUXX64-COMMONMAIN-COMPILE-COUNT: 2
DUAL-LINUXX64-MEASURED: yes
```

**The real answer: adding a second, non-JVM target does NOT change the single-fragment actualization path
Kettle's JVM hook already sees.** The JVM target's own compile (`:compileKotlinJvm`) logs the identical
`-Xfragment-refines`/`-Xfragment-sources`/`-Xfragments`/`-Xmulti-platform` flags, after `<projectDir>`
redaction, whether or not a js or linuxX64 target also exists (`DUAL-*-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET:
true` for both variants, compared against a single-target reference module built in the same test run) -- the
non-JVM target gets its OWN, separate compile task; it does not fold into or alter the JVM target's own
compile. The derived `.tasty` set and `tasty-query` structural comparison of all 7 `actual` declarations are
also unchanged (`JVM-TASTY-SET-EQUALS-SINGLE-TARGET: true`, `JVM-STRUCTURE-EQUALS-SINGLE-TARGET: 7/7`, both
variants).

**commonMain's real compile count, measured rather than assumed:** 3 for the js variant
(`:compileCommonMainKotlinMetadata`, `:compileKotlinJs`, `:compileKotlinJvm` -- each one's own logged args
reference `src/commonMain/kotlin/com/example/Api.kt`), 2 LOGGED for linuxX64
(`:compileCommonMainKotlinMetadata`, `:compileKotlinJvm`) -- `:compileKotlinLinuxX64`'s own compiler args are
never logged by the `-Pkotlin.internal.compiler.arguments.log.level=warning` mechanism (it runs through
`KotlinNativeToolRunner`, a different execution path), so this verdict reports the real, LOGGED count rather
than assuming a third compile also references it.

**Both targets really measured, honestly:** `js()` is always-run and was measured in every one of the three
captured runs. `linuxX64()` was ALSO really measured, not merely toolchain-gated-and-skipped --
`DUAL-LINUXX64-MEASURED: yes` in Run A (default `auto` mode), because the real JVM process running
`./gradlew` on the capture host is an x86_64 binary under Rosetta 2 (`os.arch=x86_64`), and the matching
`kotlin-native-prebuilt-macos-x86_64-2.4.0` toolchain was already cached. This is a stronger result than this
plan's own planning-time prediction (which assumed, incorrectly, that `uname -m`'s `arm64` would govern and
that `auto` would skip) -- see `## New findings` #1. ROADMAP's own criterion text uses "e.g. `linuxX64()`"
(non-binding example), and both the always-run js leg and the really-measured linuxX64 leg independently
confirm the same conclusion, so this PASS does not lean on the non-binding example alone.

## SC3 -- isApplicable against the real task graph

> The real build confirms `kettle-gradle-plugin`'s `isApplicable` gate correctly applies Kettle's plugin
> to the module's `jvm()` compilation and correctly skips the non-JVM target's compilation -- no misfire
> in either direction, checked directly against the real Gradle task graph.

## Verdict: PASS

From `evidence/70-03-kmp-dual-target-gate.txt`'s `## Machine-readable` block, quoted verbatim:

```
DUAL-JS-KETTLE-ATTACHED-COMPILES: :compileKotlinJvm
```

And from the same file's `## Run A` section (identical in Run B and Run C):

```
DUAL-LINUXX64-KETTLE-ATTACHED-COMPILES: :compileKotlinJvm
DUAL-JS-ATTRIBUTION-TASKS-REGISTERED: kettleAttachTastyjvmMain,kettleAttachTastyjvmTest
DUAL-LINUXX64-ATTRIBUTION-TASKS-REGISTERED: kettleAttachTastyjvmMain,kettleAttachTastyjvmTest
DUAL-JS-NONJVM-COMPILE-OUTCOME: SUCCESS
DUAL-LINUXX64-NONJVM-COMPILE-OUTCOME: SUCCESS
DUAL-JS-TASTY-OUTSIDE-JVM-DIR: 0
DUAL-LINUXX64-TASTY-OUTSIDE-JVM-DIR: 0
```

**Applied direction:** for both the js and linuxX64 variants, `:compileKotlinJvm` is the ONLY compile task
whose own logged args ever contain `kettle-compiler-plugin` -- confirmed against every real `compile*Kotlin*`
task that ran (`DUAL-*-COMPILE-TASKS` lists 3-4 tasks per variant; only the jvm one carries the plugin).
**Skipped direction:** the non-JVM target's own compile (`:compileKotlinJs` / `:compileKotlinLinuxX64`) still
runs to real `SUCCESS` (`DUAL-*-NONJVM-COMPILE-OUTCOME: SUCCESS` -- Kettle being correctly absent does not
break the non-JVM compile), and zero `.tasty` files exist anywhere outside the JVM classes dir
(`DUAL-*-TASTY-OUTSIDE-JVM-DIR: 0`) -- checked by walking the ENTIRE `build/` directory of each variant, not
just the expected location. **Real task graph, not just executed tasks:** a real `tasks --all` invocation (a
second, separate `GradleRunner` run per variant) lists exactly the tasks `kettleAttachTastyjvmMain` and
`kettleAttachTastyjvmTest` under the `kettleAttachTasty*` prefix -- both are `platformType == jvm`
compilations (`jvmMain` and `jvmTest`), so BOTH are correctly attached; neither name references the non-JVM
target. This is two tasks, not the one this plan's own planning-time text assumed (see `## New findings` #2) --
a corrected understanding, not a misfire, since `jvmTest` genuinely is a JVM compilation the gate is supposed
to accept.

## SC4 -- metadata-version-skew pre-flight

> A metadata-version-skew pre-flight check -- current published KMP-library `@Metadata` versions against
> Kettle's existing `readMetadataLenient` tolerance -- is run and its result recorded in the same verdict
> document, re-confirming EXTRACT-04's mechanism on current releases rather than the stale two-version
> gap it was last measured against.

## Verdict: PASS

From `evidence/70-02-metadata-skew-preflight.txt`'s `## Machine-readable` block, quoted verbatim:

| library (coordinate) | with-metadata | lenient-ok | lenient-null | mv max | above ceiling |
| --- | --- | --- | --- | --- | --- |
| `org.jetbrains.kotlinx:atomicfu-jvm:0.33.0` | 46 | 46 | 0 | `[2, 2, 0]` | 0 |
| `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0` | 228 | 228 | 0 | `[2, 3, 0]` | 0 |
| `io.ktor:ktor-client-core-jvm:3.6.0` | 500 | 500 | 0 | `[2, 3, 0]` | 0 |

```
SKEW-READER-CEILING: [2, 4, 0]
SKEW-STRIP-CONTROL-DISTINGUISHES: true (kotlinx/atomicfu/AtomicArray)
```

All 774 `@Metadata`-bearing classes across all three current, published, real `-jvm` jars yield a non-null
`MetadataReader.readMetadataLenient` result (zero lenient-null reads, any jar); the highest observed metadata
version across all three jars (`[2, 3, 0]`) is strictly below the pinned reader ceiling `[2, 4, 0]`
(`JvmMetadataVersion.LATEST_STABLE_SUPPORTED`) -- EXTRACT-04's lenient-read mechanism is re-confirmed on
current releases, not the stale two-version gap it was last measured against. The strip-metadata
falsifiability control (`SKEW-STRIP-CONTROL-DISTINGUISHES: true`) confirms the harness genuinely distinguishes
a metadata-bearing class from the same class with `@Metadata` removed, rather than vacuously agreeing with
everything. This measures the lenient metadata READ only -- see `## What this does NOT claim`.

## New findings

1. **This plan's own planning-time Kotlin/Native toolchain prediction was wrong, corrected by real
   execution.** `70-03-PLAN.md`'s own `important_context` predicted, from `uname -m` = `arm64`, that `auto`
   mode would skip `linuxX64` until an opt-in run fetched the toolchain. Real measurement
   (`evidence/70-03-kmp-dual-target-gate.txt`'s `## Command` section) shows the opposite: the actual JVM
   process running `./gradlew` on this host is an x86_64 binary under Rosetta 2
   (`os.arch=x86_64`, confirmed directly via `java -XshowSettings:properties`), and
   `kotlin-native-prebuilt-macos-x86_64-2.4.0` was already cached -- so `linuxX64` ran for real on the very
   first, default-mode invocation, with zero skips across all three runs (A/B/C). A stronger result than
   planned, not a defect.
2. **Two `kettleAttachTasty*` tasks register per compilation set, not one.** Both this plan's `important_context`
   and its Task 1 behavior spec assumed "exactly one" registered attribution task
   (`kettleAttachTastyjvmMain`). Real measurement shows `kettleAttachTastyjvmMain,kettleAttachTastyjvmTest`
   both register, because `jvmTest` is ALSO a `platformType == jvm` compilation -- correct, not a misfire. The
   committed test's own assertion was corrected in-flight to check "every registered attribution task is
   jvm-only," which is the stronger and more accurate SC3 check (see `KettleKmpGroundTruthDualTargetTest.kt`
   commit `ffb50c42`).
3. **`:compileKotlinLinuxX64` never logs a `Kotlin compiler args:` line via this plan's warning-log
   mechanism.** Measured directly, not assumed -- the Kotlin/Native backend runs through
   `KotlinNativeToolRunner`, a different execution path from the `KotlinCompile`/`Kotlin2JsCompile` worker
   invocation the JVM/JS/metadata compiles use. `DUAL-LINUXX64-COMMONMAIN-COMPILE-COUNT` is therefore reported
   as 2 (the real, LOGGED count), with `:compileKotlinLinuxX64` separately disclosed as `args-not-logged`.
4. **A real, measured task-graph asymmetry between the js and linuxX64 KGP backends:** the linuxX64 variant's
   `assemble`-reachable task graph includes `:compileTestKotlinLinuxX64` (outcome `NO_SOURCE`); the js
   variant's does not include an equivalent `compileTestKotlinJs` task at all. Noted as a real difference,
   not investigated further (out of this phase's scope).
5. **70-01's own two real-name corrections (`:compileKotlinJvm`, `:kettleAttachTastyjvmMain`, both matching
   the research's prediction exactly) and its one honest scope deviation (`SCOPE-BUILD-FILES: 1`, from adding
   `testImplementation(libs.tasty.query)`) are reconfirmed unchanged by this plan's own identical scope-guard
   measurement (`SCOPE-MAIN-SRC-FILES: 0`, `SCOPE-BUILD-FILES: 1` for this plan's own, separate, one-line
   `kettle.kmpNativeProbe` system-property addition).**
6. **70-02's two coordinate/version corrections** (`atomicfu-jvm`, not `kotlinx-atomicfu-jvm`;
   `kotlinx-serialization-core-jvm:1.11.0`, the newest STABLE release, not the Maven Central `<release>` tag's
   pre-release `1.12.0-RC`) carry forward unchanged into this verdict's SC4 table.

## What this does NOT claim

- No end-to-end consumption of `atomicfu`/`kotlinx-serialization-core`/`ktor-client-core` through Kettle's
  consumer path (metadata extractor -> mapper -> scalac) -- that is Phase 72's (KMP-06's) job. SC4 here
  measures the lenient metadata READ only.
- No real `scalac` compile + JVM execution of each `actual` declaration kind driven through this phase's own
  fixtures -- SC1/SC2/SC3 measure the derived `.tasty`'s structural shape via `tasty-query`, not a round-trip
  Scala consumption. That full round-trip is Phase 72's regression-fixture sweep.
- No fix for the two already-known, separately-tracked engine gaps this milestone's research located
  (`expect`-side-only default parameter values narrowing the derived Scala facade; `actual typealias` to a
  generic platform class losing its alias name) -- both are Phase 71's (KMP-04/KMP-05's) job; this phase only
  confirms the baseline extraction those fixes land against.
- JS and Native (linuxX64) compiled outputs (`.klib`, `.js`) are not read by Kettle at all, and this verdict
  makes no claim about them beyond "the non-JVM compile itself succeeds and carries no Kettle output" --
  Kettle's own concern is, and remains, the `jvm()` target's compiled output only.
- No direct IR-node-level (`isExpect`) count from inside `IrGenerationExtension.generate` -- see SC1's own
  stated inference-chain limit above. Not available without instrumenting production code, which every plan
  in this phase is scoped not to do.
- Every fact in this verdict is pinned to Kotlin 2.4.0 / KGP 2.4.0 / Gradle 9.6.1 / Scala 3.9.0, on this one
  capture host (`macos`, JVM `os.arch=x86_64` under Rosetta 2) and says nothing about any other
  Kotlin/Gradle/Scala version combination or host architecture.
- The `auto`-mode Kotlin/Native toolchain gate's own `SKIPPED-NO-KOTLIN-NATIVE-TOOLCHAIN` code path is
  confirmed correct by source inspection and was exercised structurally, but this run never actually hit it
  (the toolchain was already present) -- the skip path itself is not independently re-confirmed by a run that
  took it.
