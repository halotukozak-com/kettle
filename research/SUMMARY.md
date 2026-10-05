# Project Research Summary

**Project:** Kettle — Kotlin Multiplatform `expect`/`actual` support (JVM-actual-only scope)
**Domain:** Kotlin→Scala-3-TASTY compiler — extending an already-shipping two-front-end pipeline to correctly handle `expect`/`actual` declarations, scoped strictly to a module's JVM-target `actual` output (JS/Native/common-klib ingestion explicitly excluded; Kettle itself does not become multiplatform-aware beyond this)
**Researched:** 2026-10-05
**Confidence:** HIGH overall, with one explicit correction applied below (see "Resolved Contradiction")

## Resolved Contradiction (read this first)

Two of the four research files disagree about whether `kettle-compiler-plugin`'s `IrModuleExtractor` sees `expect` declarations at its `IrGenerationExtension.generate()` hook, and the disagreement is deliberately **not** silently smoothed over here:

- **PITFALLS.md (Pitfall 1)** claims `expect` declarations ARE visible at that hook, reasoning from compiler pass ordering (`ExpectDeclarationsRemoveLowering` is a backend lowering pass that runs after `IrGenerationExtension`). This was reasoned from reading pass names/source, not measured against a real KMP fixture, and Pitfalls itself rated this specific claim MEDIUM-HIGH, explicitly flagging it as "not yet confirmed via an actual IR dump against a real KMP fixture."
- **STACK.md** and **ARCHITECTURE.md** each **independently measured this directly** and found the opposite: Stack via a real `kotlinc` compile with `-Xphases-to-dump-before=ExpectDeclarationsRemoving`; Architecture via a hand-written `IrGenerationExtension` probe plugin compiled against Kettle's own pinned `kotlin-compiler:2.4.0`, invoked through the real `-Xfragments`/`-Xfragment-sources`/`-Xfragment-refines` single-module KMP compilation scheme the Kotlin Gradle plugin itself uses for the JVM target. Both rated HIGH confidence. Both found: `IrActualizer`/Fir2Ir resolves and merges `expect`/`actual` **before** `IrGenerationExtension.generate()` ever runs, so Kettle's hook sees **zero** `expect` IR nodes — every `actual` declaration carries `isExpect=false, origin=DEFINED`, structurally identical to an ordinary non-multiplatform declaration. The sole exception is `IrTypeAlias`, which carries an internal `isActual` bit that needs no new handling.

**Resolution: the two directly-measured, HIGH-confidence findings (Stack + Architecture) supersede Pitfalls' reasoned-but-unmeasured MEDIUM-HIGH claim on this specific point.** Pitfall 1's recommended mitigation — do not assume, measure with a real ground-truth spike before writing any filtering code — is exactly correct and is carried forward as this milestone's Phase 0; its *prediction* of what that spike will find is superseded by the direct measurement. Architecture itself independently flags this as the one residual empirical gap worth closing: its two-fragment CLI probe was not driven through an actual `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module with Kettle's real, unmodified Gradle plugin applied — so the spike is still warranted, just to *confirm generalization* rather than to *discover a gap*.

All of Pitfalls' **other** findings are unaffected by this correction and stand independently: the default-value fidelity gap in `IrModuleExtractor.kt:622`, the Gradle multi-target/`isApplicable` wiring questions, the companion-object collision risk (KT-59644), the metadata version-skew re-check, and the `actual typealias`-to-generic-platform-class scope question. These are carried forward normally below.

## Executive Summary

This is a Kotlin-to-Scala-3 compiler extending its existing two-front-end pipeline (`kettle-compiler-plugin`'s kotlinc IR hook, and `kettle-metadata-frontend`'s ASM+`@Metadata` consumer-side reader) to correctly handle Kotlin Multiplatform `expect`/`actual` code, restricted to the JVM target's `actual` output only. Four independent research passes — stack, features, architecture, pitfalls — converge, after resolving one internal disagreement (above), on the same conclusion: **by the time a Kotlin Multiplatform module's JVM target is compiled, `expect`/`actual` has already resolved away into ordinary Kotlin/JVM IR and bytecode, indistinguishable from a non-multiplatform declaration, at every point either of Kettle's front-ends observes it.** `expect` declarations produce zero IR at the compiler-plugin's hook (single-module JVM+common HMPP compilation, measured directly) and zero bytecode/`@Metadata` trace at the consumer-side hook (also measured directly, and independently corroborated by Kettle's own history: `kotlinx-datetime-jvm` and `kotlinx-coroutines-core-jvm`, both real KMP libraries, have already been consumed through the unmodified pipeline with zero expect/actual-specific defect ever reported). The one metadata construct genuinely exercised — `actual typealias` — reuses the exact `KmTypeAlias`/`IrTypeAlias` machinery Kettle has parsed since v1.1's ordinary `typealias` support.

The recommended approach is therefore validation and documentation, not engine construction: confirm the measured findings generalize through a real `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module (mirroring this project's own `COROUTINES-01` ground-truth-spike-first precedent), close one real code-level gap already found by direct source inspection (the default-value fidelity loss described below), build regression fixtures per declaration kind using real libraries as proof points, and write the scope statement that distinguishes "Kettle handles a multiplatform library's JVM target" from "Kettle understands `expect`/`actual` as a language construct" (it does not need to, and should not pretend to). Two items are explicitly left open for requirements/roadmap decision rather than pre-closed by research: the `expect class` companion-object collision risk (a real, filed JetBrains compiler-plugin bug class, KT-59644) and whether `actual typealias`-to-generic-platform-class (e.g. `kotlinx-atomicfu`'s `AtomicRef`) should preserve the Kotlin-facing alias name for Scala callers or accept the expanded JDK type name for free.

The key risk this research surfaces is not an engineering risk but a *framing* risk: treating "expect/actual resolves away" as one monolithic, self-evidently-true claim rather than two independently falsifiable claims (one per front-end), and skipping the direct measurement for the compiler-plugin path specifically because the consumer path's evidence is already strong. This research closes that gap by measuring both paths directly, but the roadmap should still open with a confirmatory ground-truth spike against a real Gradle-built KMP module before declaring either front-end's zero-change status final.

## Key Findings

### Recommended Stack

No new dependency, library, or version bump is needed for either front-end. `kotlin-compiler:2.4.0` (compiler-plugin path) and `kotlin-metadata-jvm:2.4.0`/ASM 9.10.1 (metadata-frontend path) — Kettle's current pinned versions — already expose everything needed, because there is nothing new to expose: the metadata schema has never carried an `IS_ACTUAL_*` flag for classes/functions/properties at any version, and `actual`-ness leaves zero bytecode trace. `kctfork` (0.13.0, the existing compiler-plugin test harness) is sufficient to write real `expect`/`actual` regression fixtures, since it drives a real kotlinc through the real actualizer pipeline.

**Core technologies (all unchanged):**
- `kotlin-compiler:2.4.0` — already the IR front-end's target; no KMP-specific compiler API exists to adopt
- `kotlin-metadata-jvm:2.4.0` — already the metadata reader; `isExpect` flags exist but simply never read `true` for JVM-actual-compiled artifacts
- ASM 9.10.1 — already the bytecode reader; nothing new to parse
- `kctfork:0.13.0` — sufficient, unmodified, for writing real `expect`/`actual` fixtures via `-Xmulti-platform`/`-Xcommon-sources`

**Explicitly rejected:** any klib-reading library (`kotlinx-metadata-klib` etc.) — out of scope; JVM/Android targets never produce klibs, only JS/Native/common-metadata compilation does, and this milestone excludes those entirely.

### Expected Features

All table-stakes features for this milestone are **already satisfied by existing, unmodified Kettle machinery** — this is the central, load-bearing finding of Features research, corroborated by Stack and Architecture.

**Must have (table stakes — zero new code predicted):**
- Consume a published multiplatform library's `-jvm` artifact unchanged through `kettle-metadata-frontend`/`kettle-consumer` — already proven (`kotlinx-datetime-jvm`, v1.4)
- Derive `actual class`/`actual fun`/`actual val`/`actual object` as ordinary declarations — same code path as any plain Kotlin construct since v1.0
- Derive `actual typealias Foo = some.jvm.Class` — reuses `KmTypeAlias`/`IrTypeAlias` handling from TYPEALIAS-01/02 (v1.1) verbatim
- Tolerate `@JvmMultifileClass`/`@JvmName`-merged facades spanning common+platform source sets — already fixed (MULTIFILE-01/02, v1.4), general rather than expect/actual-specific, but wants one more real-library data point
- A precise written scope statement: Kettle reads the already-resolved JVM-target artifact; it never ingests a `.klib`, never a non-JVM target's output

**Should have (differentiators — prove breadth, not required for a minimal claim):**
- Real validation against 2-3 more KMP libraries beyond `kotlinx-datetime` (recommended: `okio-jvm`, `kotlinx-coroutines-core-jvm`, `kotlinx-serialization-core-jvm`, `kotlinx-atomicfu`, `ktor-client-core`)
- `actual` declarations combined with already-supported constructs (value classes, suspend functions, default arguments, generics, enums) — each resolves to its already-supported ordinary shape; composition only, no new mapper logic predicted

**Defer / explicitly future, not this milestone:**
- Android (`.aar`) target consumption — distinct packaging/desugaring concerns, not named in scope
- JS/Native/Wasm or klib-based consumption — a different input format entirely, a new front-end, not an extension of this one
- Source-level `expect`/`actual` relationship awareness (matching, validating) — only meaningful to `kotlinc`/IDE tooling, irrelevant to a compiled-JVM-artifact consumer

### Architecture Approach

Both of Kettle's two live front-ends sit upstream of the shared `KModule` IR; everything downstream (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`'s assembler) is, by construction, out of scope — nothing expect/actual-shaped reaches `KModule` from either front-end in the first place (per the resolved contradiction above). Three integration points were directly measured and all three need **zero** production code change: `IrModuleExtractor.kt` (receives only resolved `actual` IR, `isExpect=false, origin=DEFINED` throughout, single-module JVM+common HMPP compilation means no cross-module `IrActualizer` link step to handle); `kettle-metadata-frontend`'s ASM/`kotlinx-metadata-jvm` extractors (a real MPP JVM-target jar is bytecode-for-bytecode ordinary, confirmed via real `javap -v`); and `KettleDerivedJarTransform`/`KettleConsumerGradlePlugin` (Gradle's own variant-aware resolution via `org.jetbrains.kotlin.platform.type` already hands the transform exactly one resolved jvm-target jar before the transform ever runs).

**Major components, all confirmed UNMODIFIED:**
1. `kettle-compiler-plugin`'s `IrModuleExtractor.kt`/`KettleIrGenerationExtension.kt`/`KettlePluginRegistrar.kt` — the single existing `IrGenerationExtension.generate` hook already sees the fully-actualized module
2. `kettle-metadata-frontend`'s `AsmClassFacts`/`MetadataClassExtractor`/`MetadataMemberExtractor`/`MetadataModuleExtractor`/`MetadataReader`/`MetadataTypeMapper` — ordinary ASM+metadata shapes, nothing to branch on
3. `kettle-gradle-plugin`'s `KettleDerivedJarTransform`/`KettleConsumerGradlePlugin` and `KotlinJarClassifier` — variant selection and content-classification both already correct
4. The one genuinely **new** artifact this milestone needs: a ground-truth validation phase (test/spike-only, no new production module) — a real `./gradlew` build of a tiny `kotlin("multiplatform") { jvm() }` module applying the real, unmodified `kettle-compiler-plugin`, asserting derived TASTY matches an equivalent single-platform module

Architecture's own residual-risk note: the direct-CLI probe used `-Xfragments`/`-Xfragment-sources`/`-Xfragment-refines` rather than a real Gradle build, and did not exercise a module declaring an *additional* non-JVM target (e.g. `jvm()` + `linuxX64()` together) — this is the one scenario that could plausibly route through a different, klib-linking `IrActualizer` path instead of the single-fragment path measured here, and is exactly what the ground-truth spike should confirm or refute.

### Critical Pitfalls

1. **Default parameter values on the `expect` side are invisible to the `actual` declaration's own IR** — Kotlin's language rule forbids `actual` from repeating an `expect`-side default, and `IrModuleExtractor.kt:622`'s `hasDefault = this.defaultValue != null` reads only the `actual` declaration, which will read `false`. This silently narrows the derived Scala API (every argument becomes required) with no crash to signal it. Real code-level bug, HIGH confidence, found by direct source inspection — not affected by the resolved contradiction. Fix: locate the actual-to-expect IR correspondence (resolvable via FIR/IR's own expect/actual-matching mechanism) and pull default-presence from the `expect` side too.
2. **Gradle wiring for multi-target/multi-compilation shapes is unverified** — the existing `platformType == KotlinPlatformType.jvm` gate is a good first-order filter (and already avoids a real mistake JetBrains' own Compose compiler plugin shipped and had to patch), but two real KMP shapes have never been exercised: multiple distinct `jvm()` targets in one module sharing a `commonMain`, and `jvmTest` compilations also compiling `commonTest`'s `expect`/`actual` pairs through the same unfiltered extractor. Fold verification into the same ground-truth spike fixture.
3. **`expect class` companion objects collide with Kettle's companion-object synthesis (COMPANION-01/02)** — a real, filed JetBrains bug (KT-59644) shows compiler plugins + expect-class companions is genuinely fragile. Resolves mostly for free once the ground-truth spike confirms `expect`-side declarations never reach extraction at all; the residual risk is confirming the `actual class`'s own companion round-trips through COMPANION-01/02 unmodified.
4. **Metadata version-skew tolerance has only been measured against one stale two-version gap** — `readMetadataLenient`/EXTRACT-04 is the right existing mechanism, but KMP-publishing libraries (kotlinx-datetime, kotlinx-serialization, Ktor) historically adopt new compiler/metadata features faster than the median JVM-only library. Cheap pre-flight: re-run the same probe against current published `-jvm` jars.
5. **`actual typealias` to a generic platform class (e.g. `kotlinx-atomicfu`'s `AtomicRef<T>` → `AtomicReference<T>`) is a real, legal, non-obvious shape** — never produces its own IR/bytecode class, so the extractor never sees an `AtomicRef` node at all; the original alias name is recoverable only from `kotlin-metadata-jvm`'s `KmType.abbreviatedType`, a field no existing extractor code reads. Requires no new engineering if the goal is correct type-checking/execution (the expanded type already works everywhere); becomes a real scoped spike only if Scala-facing alias-name preservation is explicitly required.

## Implications for Roadmap

Given the resolved contradiction, this milestone's net shape is: **a validation/documentation milestone with two small, real residual-engineering items**, not an engine-change milestone. Suggested phase structure:

### Phase 0: Ground-truth spike — real Gradle KMP build through Kettle's real, unmodified plugin
**Rationale:** Mirrors this project's own established precedent (`CSPIKE-01` v1.2, `COROUTINES-01` v2.0): measure before building. This directly closes Architecture's one flagged residual gap (direct-CLI probe vs. a real `./gradlew` build) and folds in Pitfall 3's Gradle multi-target/`jvmTest` wiring questions and Pitfall 4's metadata version-skew pre-flight check at near-zero extra cost, using the same fixture.
**Delivers:** A real, minimal `kotlin("multiplatform") { jvm() }` module (expect/actual class/fun/val/interface/annotation class/object/typealias), built with Kettle's real unmodified compiler-plugin and consumed via the real unmodified consumer pipeline, confirming zero production code changes are needed for the core scenario — or, if it finds a gap (e.g. a module also declaring a non-JVM target routes differently), surfacing that gap with a real measured trigger before any fix is written.
**Addresses:** Table-stakes feature confirmation (FEATURES.md); Architecture Findings 1-3 generalization.
**Avoids:** Pitfall 1's framing risk (treating "resolves away" as one monolithic claim instead of two falsifiable, front-end-specific ones) — already resolved by this session's direct measurement, but Phase 0 is the final confirmation step Architecture itself calls for.

### Phase 1: Default-value fidelity fix (construct-specific)
**Rationale:** The one real, already-located code-level gap (`IrModuleExtractor.kt:622`), independent of Phase 0's outcome but logically sequenced after it so the fix is written against a confirmed-correct extraction baseline.
**Delivers:** `hasDefault` correctly threads through the actual-to-expect IR correspondence so Kettle's existing default-argument-bridge machinery (DEFARG-01..04, DEFAULTBRIDGE-01) fires correctly for `actual fun`/`actual val` whose default lives on the `expect` side.
**Addresses:** Pitfall 2.
**Avoids:** A silent fidelity regression (narrower Scala-callable surface than the real Kotlin API) that would otherwise ship with no crash to signal it.

### Phase 2: Regression fixtures per declaration kind + real-library validation sweep
**Rationale:** Converts "should already work" (per Phases 0-1's confirmation) into "measured to work" for every declaration shape, matching this project's own "measured, not assumed" discipline; this is also where real-library breadth closes the "proven once" → "proven general" gap for MULTIFILE-01/02.
**Delivers:** Fixtures for `actual class`/`fun`/`val`/`object`/`interface`/annotation class/`typealias`, each combined with already-supported constructs (value classes, suspend fns, generics) as composition-only proof; end-to-end validation against real libraries — `kotlinx-atomicfu` (generic-typealias shape, Pitfall 5), `okio-jvm` or `kotlinx-coroutines-core-jvm` (second multi-file-class-merge data point), `kotlinx-serialization-core` (highest-value companion/multi-plugin-ordering interaction per Pitfall 3's item 3), `ktor-client-core` (large expect/actual-heavy real API surface).
**Uses:** `kctfork` for compiler-plugin-path fixtures; existing consumer pipeline for metadata-frontend-path validation.

### Phase 3: Scope documentation + decision points
**Rationale:** Pure documentation/scoping work, but must land explicitly rather than be implied — prevents both under-claiming and over-claiming what "multiplatform support" means.
**Delivers:** A written scope statement (`docs/` + `PROJECT.md`) stating Kettle reads the already-resolved JVM-target artifact with no `expect`/`actual`-aware code path of its own; explicit requirements-level decisions (not research-level) on the two open items: (a) whether `expect class` companion-object interaction needs its own dedicated fixture beyond "resolves automatically" (Pitfall 3/KT-59644), and (b) whether `actual typealias`-to-generic-platform-class should preserve the Kotlin alias name for Scala callers (Pitfall 5) or accept the expanded JDK name for free.

### Phase Ordering Rationale

- Phase 0 must come first because it is the one remaining empirical gap between "directly measured" and "fully confirmed to generalize" — every other phase's "zero new code" expectation rests on its outcome.
- Phase 1 is sequenced right after Phase 0, not folded into it, because it is a real, already-located code change (not a spike) and benefits from a confirmed-correct extraction baseline to fix against.
- Phase 2 comes after both because real-library validation is most informative once the core mechanism and the one known gap are both settled — testing against `kotlinx-serialization`/`ktor-client-core` before Phase 1's fix would conflate "default-value loss" noise with any genuinely new finding.
- Phase 3 is last because scope language and open decision-points are best written once the actual residual engineering surface (Phases 0-2) is known, not guessed in advance.

### Research Flags

Needs deeper research/spike during phase planning:
- **Phase 0:** the multi-target-module shape (`jvm()` + a non-JVM target in the same module) is explicitly unmeasured by this research round — if Phase 0's real Gradle build surfaces this routing differently, that sub-question needs its own follow-up research before a fix is designed.
- **Phase 3's companion-object decision:** KT-59644 is a real, filed JetBrains issue but not yet reproduced against Kettle's own COMPANION-01/02 code — if the roadmap decides this needs a dedicated fixture, treat it as construct-specific research, not assumed-safe.

Phases with standard, well-documented patterns (skip deep research-phase):
- **Phase 1:** the actual-to-expect IR correspondence mechanism is a documented, standard part of FIR/IR's own expect/actual-matching machinery; this is a scoped, single-call-site change extending DEFAULTBRIDGE-01's existing mechanism, not new ground.
- **Phase 2:** fixture composition (expect/actual × value classes/suspend/generics) rides entirely on already-shipped, already-documented Kettle mechanisms (VALCLASS-01..08, kettle-runtime suspend bridge, DEFAULTBRIDGE-01) — no new pattern to research.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Every load-bearing claim grounded in a real, reproduced measurement against Kettle's own pinned toolchain versions (real `kotlinc` compile + IR dump + `javap`/ASM decode), not training-data recall. |
| Features | MEDIUM-HIGH | Structural/architectural claims (what resolves away, what reuses existing machinery) are HIGH, corroborated by Kettle's own already-shipped v1.4 history; specific doc wording is MEDIUM (WebFetch summarization rather than verbatim quoting in most cases). |
| Architecture | HIGH for the two settled questions (Q1/Q2, both backed by real probe-plugin + `javap` measurement); MEDIUM for Gradle variant-resolution (Q3, backed by documented mechanism, not a live multi-variant-publish rehearsal); LOW/flagged for the adjacent sbt/Mill Coursier-resolution risk, explicitly out of this milestone's scope. |
| Pitfalls | HIGH for findings grounded in Kettle's own source code (the default-value gap, the existing `isApplicable` gate, the existing `readLenient` mechanism) and documented compiler behavior; MEDIUM-HIGH for the companion-object/KT-59644 and version-skew risk patterns (real precedent, not Kettle-specific reproduction yet); explicitly corrected to MEDIUM-HIGH→superseded on the one compiler-plugin-visibility claim (Pitfall 1), per the resolution above. |

**Overall confidence:** HIGH. The core technical question — does either front-end need new code to handle `expect`/`actual` — is now settled by two independent, directly-measured, mutually-corroborating findings (Stack, Architecture), with Features' real-library precedent (`kotlinx-datetime-jvm`, `kotlinx-coroutines-core-jvm`) as a third independent corroboration. The one place confidence is still MEDIUM rather than HIGH (Gradle multi-target wiring, companion-object interaction) is explicitly scoped into Phase 0 and Phase 3 above, not left ambiguous.

### Gaps to Address

- **Real Gradle-build confirmation (Architecture's own flagged gap):** the direct-CLI `-Xfragments` probe is a faithful reproduction of the real compilation scheme but was not run through an actual `./gradlew` build with Kettle's real Gradle plugin applied. Addressed by Phase 0.
- **Multi-jvm-target / `jvmTest` Gradle wiring (Pitfall 3):** never exercised against a real module with 2+ jvm-platformType compilations sharing a `commonMain`. Addressed by Phase 0's fixture.
- **Current-release metadata version-skew (Pitfall 4):** EXTRACT-04's tolerance measurement is several Kotlin minor versions old and was measured against a non-multiplatform library (Arrow). Addressed by Phase 0's pre-flight check.
- **`expect class` companion-object interaction (Pitfall 3, KT-59644):** a real, named risk pattern, not yet reproduced against Kettle's own COMPANION-01/02. Left as an explicit roadmap/requirements decision point (Phase 3), not pre-closed.
- **`actual typealias`-to-generic-class alias-name preservation (Pitfall 5):** a real scope question (expanded JDK name vs. Kotlin-facing alias name for Scala callers) with no default answer assumed. Left as an explicit roadmap/requirements decision point (Phase 3).
- **Second real-library proof point for MULTIFILE-01/02's generality:** proven once (`kotlinx-datetime-jvm`); Phase 2's real-library sweep is what converts "proven for one library" into "proven as a general mechanism."

## Sources

### Primary (HIGH confidence — direct measurement or direct source reads)
- Real `kotlinc` 2.4.0-toolchain compilation with `-Xphases-to-dump-before=ExpectDeclarationsRemoving`, real `javap -v` disassembly, and a real ASM+`kotlin-metadata-jvm:2.4.0` decoder (STACK.md Appendix)
- A hand-written `IrGenerationExtension` probe plugin compiled against Kettle's own pinned `kotlin-compiler:2.4.0`, invoked via real `K2JVMCompiler -Xfragments`/`-Xfragment-sources`/`-Xfragment-refines`, plus real `javap -v` on the compiled output (ARCHITECTURE.md Method/Findings 1-2)
- Kettle's own source, read directly: `IrModuleExtractor.kt` (including line 622's `hasDefault` bug and the confirmed absence of `isExpect`/`isActual` filtering), `KettleGradlePlugin.kt` (`isApplicable` gate, lines 38-39), `MetadataReader.kt` (`readMetadataLenient`, lines 49-56), `KettleDerivedJarTransform.kt`, `KotlinJarClassifier.kt`
- Kettle's own project history (`.planning/PROJECT.md`): real, already-shipped consumption of `kotlinx-datetime-jvm` (v1.4 Phase 33, MULTIFILE-01/02) and `kotlinx-coroutines-core-jvm` (v2.0 Phases 64-69)
- Real upstream source: `kotlinx-datetime` `core/jvm/src/Instant.kt` (v0.6.1), verbatim-quoted `actual class` declaration
- Kotlin compiler sources: `Flags.java`/`Attributes.kt`, `convertToIr.kt`, `JvmFir2IrPipelinePhase.kt`, `IrTypeAlias.kt`

### Secondary (MEDIUM confidence)
- [A More Reliable Compilation Scheme for Kotlin Multiplatform Modules — JetBrains Blog, Sept 2026](https://blog.jetbrains.com/kotlin/2026/09/a-more-reliable-compilation-scheme-for-kotlin-multiplatform-modules/) — confirms JVM-target single-module common+platform compilation scheme
- [Expected and actual declarations — kotlinlang.org](https://kotlinlang.org/docs/multiplatform/multiplatform-expect-actual.html) — official docs, default-value and companion-matching language rules
- [KT-59644 — K2 expect-class companion requires explicit definition](https://youtrack.jetbrains.com/issue/KT-59644) — real filed JetBrains issue corroborating Pitfall 3
- [Don't apply Compose compiler plugin to JS and Native compilations — compose-multiplatform@76cccb9](https://github.com/JetBrains/compose-multiplatform/commit/76cccb93b92f9e9ad311d2d5322091f333ec017c) — real precedent of the Gradle-wiring mistake Pitfall 3 warns against
- [Kotlin Usages of Gradle Variant-Aware Dependency Management (h0tk3y)](https://gist.github.com/h0tk3y/41c73d1f822378f52f1e6cce8dcf56aa) — Gradle Module Metadata variant mechanics underlying Architecture Finding 3

### Tertiary (LOW confidence — needs validation)
- [Resolving Kotlin Multiplatform via Gradle Metadata — bazel-contrib/rules_jvm_external#864](https://github.com/bazelbuild/rules_jvm_external/issues/864) — adjacent, explicitly out-of-scope non-Gradle-resolver (Coursier/sbt/Mill) risk, flagged not investigated
- Community typealias/variance discussion threads — used only to corroborate well-documented official rules, not as a primary technical claim

---
*Research completed: 2026-10-05*
*Ready for roadmap: yes*
