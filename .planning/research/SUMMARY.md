# Project Research Summary

**Project:** Kettle
**Milestone:** v1.2 "Consumer-Side TASTY Generation"
**Domain:** Post-hoc binary-artifact analysis — Kotlin `@Metadata` + `.class` bytecode → Scala 3 TASTY, with no compiler and no cooperation from the library author
**Researched:** 2026-09-04
**Confidence:** HIGH on the core architecture (front-end swap at a verified pure-data seam); MEDIUM on two specific, spike-able blockers and a handful of metadata-shape edges

## Executive Summary

Kettle v1.2 adds a third TASTY-generation path: instead of a Kotlin compiler plugin cooperating inside the library author's build (v1.0/v1.1), the consumer points Kettle at an *already-published, plain* Kotlin jar and gets Kettle-quality TASTY out. The four research streams — stack, features, architecture, pitfalls — **strongly and independently agree** on the shape of the work. At its core this is a **low-architectural-risk milestone**: `kettle-model` is verified genuinely front-end-agnostic (`checkModelPurity` + zero non-`dev.kettle` imports in `kettle-mapper/src/main`); roughly 31 of ~35 tracked v1.0/v1.1 constructs are recoverable from `@Metadata` alone (2 more are already diagnose-only today, 1 is diagnostic cosmetics); and the pickler + runtime-backing *cores* of `kettle-tasty-emitter` reuse unchanged. Metadata is in several places *richer* than Kotlin IR (native `typealias`, declaration-site variance, precise `internal` visibility, real mangled JVM signatures).

The risk is **not spread across the feature surface — it is concentrated in two specific, spike-able foundation blockers**. **Blocker A:** Scala 3 has no standalone-TASTY classpath mode; a bare `.tasty` next to an unpatched `.class` is silently ignored. Kettle must produce a **"derived jar"** = the dependency's `.class` files patched with a `TASTY` attribute (matching UUID) + the `.tasty` files + every runtime-backing `.class`, delivered by *replacing* the original jar in the resolution graph. **Blocker B:** a published jar can be compiled by *any* kotlinc; `kotlin-metadata-jvm` reads only up to its own version + 1. Policy: `readLenient` always, plus a module-level diagnostic when the metadata version exceeds the reader ceiling, and a located refusal when the lenient read itself throws — never abort, never silently drop.

The recommended approach mirrors v1.1's Phase 11 Row-27 spike precedent exactly: **a foundation phase that is measurement + prototype only, near-zero production code, ending in a written go/adjust-scope verdict.** All four researchers converged on this independently. The foundation phase resolves both blockers plus five supporting prerequisites (a `ConsumerJarOracle` test harness, a field-by-field walk of `KotlinDecls.kt`, the metadata-vs-bytecode source-of-truth matrix, module topology, the emitter-reuse audit). Delivery is a **build-tool pre-step only** (a Gradle artifact transform, possibly sbt later) — explicitly **not** a scalac compiler plugin, which physically cannot inject a dependency's TASTY (plugin phases run after symbol loading). The PROJECT.md framings "compiler plugin *or* pre-step" and "reuse `kettle-tasty-emitter` unchanged" should be corrected to **"build-tool pre-step only"** and **"reuse the pickler + runtime-backing cores; the two orchestrator passes (`RuntimeBackingPass`, `TastyAttributionPass`) need new consumer-side callers/adaptation."**

## Key Findings

### Recommended Stack

The new work is concentrated in one new front-end module needing exactly three third-party dependencies, none of which is a compiler. `kotlin-metadata-jvm` is the official, JetBrains-maintained, compiler-free reader for `@Metadata` — its only real transitive dep is `kotlin-stdlib` + shaded protobuf; it does **not** pull `kotlin-compiler`. ASM is already Kettle's pinned bytecode tool (reuse the exact `libs.versions.toml` pin, core visitor API only). Coursier `interface` (fully shaded, zero-dependency Java API) is needed only for the standalone-CLI resolution path — inside a Gradle build, the build's own resolver supplies the jars.

**Core technologies:**
- `org.jetbrains.kotlin:kotlin-metadata-jvm` `2.4.0` — read `@Metadata` into `KmClass`/`KmPackage`/`KmFunction`/`KmProperty`/`KmType` — the only supported compiler-free reader; stable public API since Kotlin 2.0; version floats independently of Kettle's `kotlin-compiler` pin via a `gradle.properties` knob
- `org.ow2.asm:asm` `9.10.1` (reused pin) — JVM facts `@Metadata` can't carry: `SourceFile`, `InnerClasses`, `PermittedSubclasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE` screening, and re-emitting patched `.class` bytes via the existing `ClassFileEditor.augment`
- `io.get-coursier:interface` `1.0.29-M3` (new, CLI-only) — resolve `group:artifact:version` + transitive deps to local files for the non-Gradle standalone path; shaded so it cannot clash with `tasty-query`'s `scala3-library`
- **Reused unchanged:** `tasty-core_3` / `tasty-query_3` (already `kettle-tasty-emitter` deps) — the emitter side needs nothing added

**Rejected:** a Scala 3 compiler plugin as the delivery substrate (hard per-binary-version `scala3-compiler_3` dependency with unstable internals; `StandardPlugin` entry API changed between the two supported legs; breaks Kettle's founding "no dotc dependency" architecture; and phases run after `Pickler` so they cannot inject symbols anyway).

### Expected Features

Kotlin `@Metadata` is a declaration-surface serialization format that exists precisely to let post-hoc tools reconstruct a Kotlin API without the compiler. Because Kettle's IR front-end already discards expression-level bodies (Phase 7's body-less `DEFDEF` + dispatch to real kotlinc bytecode), and in the consumer path that bytecode *is literally the runtime dependency the consumer already resolved*, per-construct fidelity is largely a solved problem. The genuinely new work is three pieces of shared infrastructure.

**Must have (table stakes):**
- Core v1.0 surface parity from a plain jar — classes/interfaces/inheritance, data classes, sealed hierarchies, enums, generics-with-variance, extension functions, top-level defs/properties, objects/companions
- **Classpath-wide classifier resolver** — the compiler gave the IR front-end resolved types; metadata gives `ClassName` strings that must be resolved across the whole compile classpath (incl. `kotlin-stdlib`, transitive Kotlin deps) to partition supertypes, classify sealed subclasses, detect value classes. This is the critical path.
- **`.class`-overlay / derived-jar emitter** — the upstream jar is immutable; `RuntimeBackingPass` can no longer patch `.class` files in place. Emit replacement `.class` files in a Kettle-owned artifact that *replaces* the original in resolution.
- **Version-skew tolerance** — first-class feature, not an edge case; skip-with-warning at the coarsest safe granularity, never crash
- **Delivery as one build-tool setting** — Gradle artifact transform, cached on `(jar content hash, Kettle version, Scala version)`, generate once per dependency-version
- **Validation against Arrow's official published jars** — no Kettle in Arrow's build

**Should have (competitive):**
- Full v1.1 fidelity depth without the compiler — nullable-primitive boxing, operator aliases, delegated/mutable properties, value classes + unsigned primitives, default arguments, `typealias`, interface delegation, inner classes, context parameters, SAM — every one RECOVERABLE, mapper/emitter logic already written
- **Differential equivalence testing** — run the shipped IR-plugin path and the metadata path on the same Kotlin source, diff emitted `kettle-model` / `.tasty`; the plugin path is the oracle. The single most powerful new acceptance lever, and it comes nearly for free.

**Defer (v1.3+):**
- Transitive-closure TASTY generation for the whole reachable Kotlin dependency graph (MVP: direct deps + resolve-only for transitive supertypes)
- `.klib` input (explicitly out of v1.2 scope)
- `KmType.abbreviatedType` alias-at-use-site fidelity (a place the metadata path can *exceed* the plugin path)
- A transparent scalac-plugin delivery mode

**Anti-features (tempting, wrong):** reconstructing expression-level bodies into TASTY; reproducing kotlinc's value-class mangling hash (read `KmFunction.signature` instead); a transparent scalac plugin synthesizing symbols in-memory; patching the upstream jar in place; best-effort guessing an unresolved supertype or unknown metadata version.

### Architecture Approach

v1.1 already proved the pipeline is a five-layer seam (Extraction → Model → Mapping → Pickler → Runtime backing). v1.2 replaces **only the Extraction layer** and adds a **delivery wrapper**, with **zero changes to `kettle-model`**. `kettle-mapper` likely needs one small pre-blessable additive change (graceful `KSourceLocation.UNKNOWN` tolerance in diagnostic messages). `kettle-tasty-emitter`'s pickler and runtime-backing cores reuse unchanged; its two filesystem-orchestrating passes get new consumer-side callers.

**Major components (3 new modules):**
1. **`kettle-metadata-frontend`** (NEW) — `@Metadata` + bytecode → `KModule`; mirror image of `IrModuleExtractor`; deps `kettle-model` + `kotlin-metadata-jvm` + ASM, **NO kotlinc**. Guard with a `checkFrontendPurity` task and add `kotlin-metadata` + `asm` to the `checkModelPurity` denylist as a tripwire.
2. **`kettle-consumer`** (NEW) — orchestrator: frontend → mapper → emitter → derived-jar assembler (copies sidecar-referenced real classes out of the jar into a work dir, runs the unchanged `RuntimeBackingPass`, re-jars); ships a `main()` for JavaExec/CLI
3. **`kettle-consumer-gradle-plugin`** (NEW) — registers the artifact transform keyed on `(jar hash, Kettle version, Scala binary version)`; wires the transformed classpath into Scala compile tasks; references `kettle-consumer` by Maven coordinate + `JavaExec` (keeps tasty-core off the buildscript classpath)
4. `kettle-testkit` — extended with a "plain jar → derived jar → scalac → JVM" harness (`ConsumerJarOracle`)

The genuinely new components all four researchers agree on: (a) the `kotlin-metadata-jvm` + ASM extraction front-end producing the existing `kettle-model` IR; (b) the classpath-wide classifier resolver; (c) the `.class`-overlay / derived-jar emitter; (d) the Gradle artifact-transform delivery mechanism with content-hash caching.

### Critical Pitfalls

1. **Blocker A — standalone `.tasty` is silently ignored.** dotty's `ClassfileParser` only reaches a `.tasty` via its sibling `.class`'s `TASTY` attribute. Kettle must produce a derived jar (patched `.class` + `.tasty` + backing classes) that *replaces* the original on both compile and runtime classpath. Foundation-phase spike on both matrix legs, measurement only.
2. **Blocker B — metadata version skew.** `readStrict` throws on a jar newer than reader+1; `readLenient` silently drops unrecognised proto fields. Policy: `readLenient` always + module-level diagnostic when `mv` exceeds the ceiling + located refusal if lenient read itself throws. Pin behaviour in a `MetadataVersionGroundTruthTest`.
3. **The runtime-backing passes assume a writable dir of fresh kotlinc `.class` files.** `RuntimeBackingPass`/`TastyAttributionPass` mutate files in place and consume `.kettle-backing` sidecars the compiler plugin writes. Foundation-phase emitter-reuse audit: classify every `classfile/` file as pure `bytes→bytes` (reusable) vs filesystem orchestrator (needs a v1.2 driver). Never point the pass at a resolved artifact's directory — always copy bytes into a Kettle-owned work dir first.
4. **Patching a jar you don't own — cache/checksum/signing/sealing/MRJAR/classpath-order landmines.** Derived jar must live at its own invented coordinate (`<group>:<artifact>-kettle:<ver>+kt<hash>`), enter via dependency *substitution* (not prepend), strip `*.SF`/`*.RSA`, neutralise `Sealed:`, patch every `META-INF/versions/N/` copy, regenerate the manifest. Test one signed jar and one MRJAR before real-world validation.
5. **Metadata vs bytecode disagreement — shaded jars, `@JvmName`, bridges, `@JvmMultifileClass` parts.** Source-of-truth rule: declaration surface/names/types/nullability/variance/visibility → metadata; erased descriptors/real JVM names/mangled names/which host declares the impl → `kotlin.metadata.jvm.signature` first, ASM second. Cross-check metadata self-id vs ASM class name as a cheap jar-level gate (mismatch → shaded → refuse). Multifile: merge parts, set each `jvmOwnerInternalName` to the *part* that really declares the method, not the facade.
6. **The rung-3 harness has no "consume a real published jar" mode.** `ScalaOracle` compiles source strings; there's no "plain kotlinc jar → derive → scalac → JVM execute" flow. Foundation phase builds `ConsumerJarOracle` and proves it on a 2-class toy before any construct work. Every v1.2 acceptance fixture must be built by plain kotlinc — grep the fixture build for `dev.kettle` and assert absent.
7. **Consumer-side TASTY version skew.** The library author's toolchain and the consumer's scalac are now fully decoupled. Emit the lowest TASTY version that expresses the constructs; target the LTS floor; know the consumer's scalac version at derive time; keep the both-legs gate + `-Ycheck:all` on one leg.
8. **`gsd-tools` bookkeeping corruption + concurrent-Gradle-build hazard** (carried from v1.0/v1.1) — hand-verify every ROADMAP/STATE/REQUIREMENTS edit before commit; plans execute strictly sequentially, no background `./gradlew`; only the closing plan of a multi-plan phase ticks requirement IDs.

## Implications for Roadmap

Phase numbering continues from **19** (per STATE.md). Suggested shape: **~6 phases.**

### Phase 19: Foundation — measurement + prototype spike
**Rationale:** The two blockers are existential to the committed architecture — a "no-go" reshapes the whole milestone. All four research streams independently converged on "foundation phase = measurement + prototype, near-zero production code, ends with a written go/adjust-scope verdict," mirroring v1.1's Phase 11 Row-27 spike precedent.
**Delivers:** resolved answers to Blocker A (`.class`↔`.tasty` pairing, derived-jar packaging + identity + classpath-replacement mechanism, delivery = build-tool pre-step) and Blocker B (metadata version-skew policy + `MetadataVersionGroundTruthTest`); the `ConsumerJarOracle` harness proven on a 2-class toy end-to-end on both legs; the emitter-reuse audit (classify every `kettle-tasty-emitter/classfile/` file pure vs orchestrator); the field-by-field walk of `KotlinDecls.kt` (each field: full / partial / needs-v1.2-fallback); the metadata-vs-bytecode source-of-truth matrix; module topology (`kettle-metadata-frontend` + `checkFrontendPurity` + denylist tripwire).
**Addresses:** the infra prerequisites for every table-stakes feature.
**Avoids:** Blockers A & B, Pitfalls 1, 2, 3, 6, 9.
**Ends with:** a written go / adjust-scope verdict. Nothing construct-specific is built until this lands.

### Phase 20: Core v1.0 surface parity
**Rationale:** Foundation before coverage — the resolver, jar enumeration, `id→name` scope, and the harness must exist before any construct is worth adding.
**Delivers:** `KModule` builder from `KotlinClassMetadata` + ASM; the classpath classifier resolver; classes/interfaces/inheritance, declaration-site generics + variance + bounds, objects/companions, top-level defs/properties (file facades, `@JvmMultifileClass` merge), static nested classes; `ConsumerJarOracle` wired for rung-3 evidence; differential equivalence test harness from day one.
**Addresses:** FEATURES core v1.0 surface (constructs #1–4, #8–10 minus data/enum/sealed).
**Uses:** `kotlin-metadata-jvm`, ASM (reused pin), `kettle-mapper` (unchanged).
**Avoids:** Pitfalls 4, 5, 6.

### Phase 21: Data classes / enums / sealed hierarchies + derived-jar assembly
**Rationale:** **Pulled early deliberately.** These are the first constructs that force the derived-jar / `.class`-overlay assembly — the single riskiest new integration point. Better to hit it early with well-understood shapes than late with Arrow.
**Delivers:** `isData` / `enumEntries` / `sealedSubclasses` → `KClassDecl`; synthesized-member name approximation; `hasBodyOverride` bytecode scan; cross-class sealed classification (load each subclass's metadata; refuse-to-seal if a subclass jar entry is missing); `kettle-consumer` driving `RuntimeBackingPass` over a copied work dir; overlay-jar classpath shadowing/substitution proven.
**Addresses:** DATA-01/02, SEALED-01/02/03, MIRROR-01 (zero code), BODY-02.
**Avoids:** Pitfalls 2, 3, 7.

### Phase 22: Context parameters / Mirror / remaining v1.0 fidelity
**Rationale:** Rides the resolver + derived-jar assembly once both are proven.
**Delivers:** `KmFunction.receiverParameterType` → `extensionReceiver`; context parameters → `contextParameters` (handle both `contextParameters` and legacy `contextReceiverTypes`); operator aliases routed to Kettle-authored Scala-3 `extension` operators to avoid dependency mutation; the remaining v1.0 core-surface fidelity.
**Addresses:** CTXREC-01, EXT-01/02, FIDELITY-02.
**Avoids:** Pitfall 7 (context-param shape leak).

### Phase 23: Delivery mechanism — Gradle artifact transform + caching
**Rationale:** After the pipeline works headless (19–22) — debugging the transform on top of a broken pipeline conflates two failure domains. `kettle-consumer` runs from a plain `main()` / testkit until here.
**Delivers:** the `dev.kettle.consumer` Gradle plugin; artifact transform keyed on `(jar hash, Kettle version, Scala binary version)`; out-of-process `kettle-consumer` invocation via JavaExec; classpath wiring into `compileScala`/`compileScala3`; dependency substitution; signed-jar / sealed / MRJAR hygiene; incremental-compilation safety (double-build no-op; dep-bump invalidation).
**Addresses:** the "one build-tool setting, per-version cache" ergonomic contract.
**Avoids:** Pitfalls 1, 3, 8.

### Phase 24: Arrow-as-a-plain-published-jar validation + v1.1 fidelity reach
**Rationale:** Same discipline as v1.0 Phase 8 / v1.1 Phase 18 — the real-library pass is the falsifiable gate, run once against a stable pipeline, not a moving target.
**Delivers:** consume real published `io.arrow-kt:arrow-core` (no Kettle in its build) through the full pipeline; `examples/arrow-showcase` re-pointed at Maven Central + the derived jar; both Scala 3 matrix legs under `-Werror` + `-Ycheck:all` on one leg; real JVM execution; v1.1-surface coverage measured and layered in as additive field population where budget allows — value classes, default arguments, typealiases, interface delegation, inner classes, nullable depth — with **"refuse more, ship less" pre-blessed** for anything that doesn't clear the rung-3 bar.
**Addresses:** the milestone acceptance bar; v1.1 fidelity surface as reach allows.
**Avoids:** Pitfalls 4 (signed/MRJAR real deps), 10, 11.

### Phase Ordering Rationale

- **Blockers first as a pure spike** — a "no-go" reshapes the milestone; the emitter-reuse and field-walk audits are cheap and prevent the "reuse unchanged" assumption from failing mid-execution.
- **Data/enum/sealed pulled forward** (Phase 21, not last) — they force the riskiest new integration (derived-jar assembly); hit it early with known shapes.
- **Delivery after the pipeline works headless** — the transform is a thin wrapper; isolate its failure domain.
- **Arrow last** — the falsifiable gate against a stable pipeline.
- **Acceptance discipline carries forward:** rung-3 (real plain-kotlinc jar published WITHOUT Kettle → generate derived jar → real scalac both legs `-Werror` → real JVM execution) PLUS the differential test using the shipped IR-plugin path as an oracle. The "measured, not assumed" spike-first discipline is mandatory for the version-skew and TASTY-pairing questions.
- **Re-evaluate the v1.1 fast-leg speed lever** for v1.2 rather than assuming it carries forward — the derived-jar mechanism is new surface where malformed TASTY can hide, arguing for both-legs at more phase closes.

### Research Flags

Phases likely needing `/gsd:research-phase` during planning:
- **Phase 19 (Foundation):** already the research-heavy phase by design — but its sub-spikes (derived-jar packaging semantics, Gradle artifact-transform API surface + version floor, `readLenient` behaviour across kotlinc majors, `@JvmMultifileClass` facade↔part linkage in a real Arrow jar) each warrant a ground-truth plan.
- **Phase 21:** cross-class sealed classification + the `CTOR_DEFAULT_FORWARD` / `OPERATOR_ALIAS` re-route (companion `apply` / Scala-3 `extension`) vs in-place patch — needs a fidelity measurement (`new Box(1)` / `a + b` preserved?).
- **Phase 23:** Gradle dependency-substitution + artifact-transform caching interaction with Zinc/Bloop incremental compilation — well-documented but not prototyped.

Phases with standard patterns (lighter research):
- **Phase 20:** `KmClass` → `KClassDecl` field mapping is well-enumerated in ARCHITECTURE.md Q2; mapper reused.
- **Phase 22:** extension receiver / operator alias mechanics are v1.1-established; only the metadata sourcing is new.

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | Context7 / official kotlinlang API docs / Maven Central; `kotlin-metadata-jvm` compiler-free positioning confirmed; ASM pin reused verbatim |
| Features | HIGH | Reachability table grounded in the current `kotlin-metadata-jvm` API reference and `kettle-model` source; ~31/35 constructs RECOVERABLE; MEDIUM only on `contextParameters` population for older kotlinc jars |
| Architecture | HIGH | `kettle-model` agnosticism and `IrModuleExtractor` fact inventory read in full, every claim file:line-cited; MEDIUM on metadata field-by-field availability (not yet probed against a real Arrow jar) and the artifact-transform (documented, not prototyped) |
| Pitfalls | HIGH | Pipeline-coupling facts read directly from `RuntimeBackingPass` / `TastyAttributionPass` / `ClassFileEditor` / `KettleGradlePlugin`; Blocker A confirmed against current dotty `ClassfileParser` main; Blocker B against `kotlin-metadata-jvm` docs. MEDIUM (deliberately) on exact per-construct JVM/metadata byte shapes — measured inside the owning phase |

**Overall confidence:** HIGH on the milestone being viable and low-architectural-risk at its core; MEDIUM on the two foundation blockers, which is exactly why the foundation phase is a measurement spike with a go/adjust verdict.

### Gaps to Address

- **Blocker A resolution** — does a hand-built derived jar (patched `.class` + `.tasty`) resolve + rung-3-execute on both 3.3.8 and 3.8.4? Does the derived jar replace or front the original? → Foundation spike 1.
- **Blocker B resolution** — pin `readStrict`/`readLenient` behaviour at old / pinned / synthetic-too-new metadata versions → Foundation spike 2 + permanent ground-truth test.
- **`KmType.classifier` vs `.abbreviatedType`** on chained typealiases and alias-to-function-type — confirm the front-end reproduces IR's transparent expansion → Foundation probe.
- **Context-parameter representation in Kotlin 2.4.0 metadata** — `contextParameters` (named) vs legacy `contextReceiverTypes` (unnamed); front-end reads both → Phase 22 ground-truth.
- **`@JvmMultifileClass` facade↔part linkage** — which class really hosts each method (Arrow has these) → Foundation measurement + Phase 20.
- **`CTOR_DEFAULT_FORWARD` / `OPERATOR_ALIAS` re-route fidelity** — companion `apply` / Scala-3 `extension` vs in-place patch → Phase 21 measurement.
- **Which real classes a sidecar transitively references** (`spec.rootInternalName` + every `Forwarder.hostInternalName` + `parentInternalName`) so `kettle-consumer` copies the right set → Phase 21.
- **Gradle version floor** for the artifact-transform API and Scala-plugin classpath attribute wiring → Phase 23.
- **`kettle-mapper` additive change** — pre-bless graceful `KSourceLocation.UNKNOWN` tolerance in messages and location-asserting tests, the way v1.1 pre-blessed "refuse more, ship less."

## Sources

### Primary (HIGH confidence)
- Context7 `/jetbrains/kotlin` + `/websites/kotlinlang` — `kotlin-metadata-jvm` `ReadMe.md` / `Migration.md` / API reference: `KotlinClassMetadata.readStrict`/`readLenient`, `KmClass`/`KmFunction`/`KmProperty`/`KmType` surface, JVM signature extensions, `MultiFileClassFacade`/`MultiFileClassPart`
- https://kotlinlang.org/docs/metadata-jvm.html + per-type API pages (`KmClass`, `KmType`, `KmValueParameter.declaresDefaultValue`) — compiler-free positioning; field availability
- https://central.sonatype.com / mvnrepository — `kotlin-metadata-jvm` `2.4.0`, ASM `9.10.1`
- dotty `compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala` (main branch) — the `TASTY` attribute scan, `hasSiblingTasty`, "should have been loaded from `.tasty` file" error; no standalone-`.tasty` classpath path
- https://docs.scala-lang.org/scala3/reference/changed-features/compiler-plugins.html + scala/scala3 #20185 — `StandardPlugin` phases run after `Pickler`; `init` → `initialize(...)(using Context)` change at 3.5.0
- Kettle v1.0/v1.1 source read directly 2026-09-04: `kettle-model/.../KotlinDecls.kt` + `build.gradle.kts` (`checkModelPurity`); `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` (full, 706 lines); `kettle-mapper/src/main` import audit; `kettle-tasty-emitter/.../classfile/RuntimeBackingPass.kt` / `RuntimeBackingSpec.kt` / `TastyAttributionPass.kt` / `ClassFileEditor.kt`; `kettle-gradle-plugin/.../KettleGradlePlugin.kt`; `kettle-testkit/.../ScalaOracle.kt`; `gradle/libs.versions.toml`, `gradle.properties`
- `.planning/PROJECT.md`, `.planning/STATE.md`, `.planning/MILESTONES.md`, `.planning/FEATURE-PARITY.md`, `.planning/milestones/v1.1-research/*`

### Secondary (MEDIUM confidence)
- https://github.com/coursier/interface + https://get-coursier.io/docs/api — `io.get-coursier:interface` shaded Java API; latest `1.0.29-M3`
- https://docs.scala-lang.org/overviews/core/binary-compatibility-of-scala-releases.html + VirtusLab community-build notes — Scala 3 backward-compat covers library TASTY, not compiler internals
- Gradle artifact-transform documentation — caching keyed on input-artifact hash + parameter hash; Gradle 7+
- TASTY forward-incompatibility reports — ScalaPB #1152, scala/bug #12374 ("produced by a more recent, forwards-incompatible release")
- https://xebia.com/blog/notes-on-writing-a-scala-3-compiler-plugin/ — plugin phases run after frontend symbol loading

### Tertiary (LOW confidence — validate in the foundation spike)
- Exact `KmClass`-surface edge cases flagged "measure first" in STACK.md (data-class `copy`/`componentN` presence in `KmClass.functions`; `kmEnumEntries` body-override distinction; `readLenient` drop behaviour on a newer-Kotlin jar)
- The `CTOR_DEFAULT_FORWARD` / `OPERATOR_ALIAS` re-route being fidelity-equivalent to in-place patching

---
*Research completed: 2026-09-04*
*Ready for roadmap: yes*
