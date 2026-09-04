# Phase 19: Consumer-Side Feasibility Spike - Research

**Researched:** 2026-09-04
**Domain:** Measurement + throwaway-prototype spike — hand-build ONE Kettle "derived jar" from a plain-kotlinc Kotlin jar and prove a real Scala 3 consumer rung-3-executes against it, on both matrix legs; pin `kotlin-metadata-jvm` version-skew behaviour; three source audits; module-topology scaffolding. Ends in a written go / adjust-scope / no-go verdict.
**Confidence:** HIGH on the derived-jar mechanism (Kettle already has every byte-level primitive: `CompanionClassWriter.addTastyAttributes`, `TastyAttributionPass`, `RuntimeBackingPass`, `ClassFileEditor`), HIGH on `kotlin-metadata-jvm` API shape (Context7 + kotlinlang docs), HIGH on module topology (mirrors the shipped `checkModelPurity`). MEDIUM on exactly how much adaptation `RuntimeBackingPass` / `TastyAttributionPass` need for an exploded-published-jar work dir (that is precisely what the spike measures), MEDIUM on the "older kotlinc" toolchain mechanics for the version-skew matrix.

---

<user_constraints>
## User Constraints (from 19-CONTEXT.md)

> All decisions below were made autonomously (standing autonomy grant + Auto Mode). Phase 19 is a
> measurement + prototype spike whose architecture was already resolved by `.planning/research/`.

### Locked Decisions

**Phase boundary — near-zero production code.** No shippable consumer-side feature. The v1.2 analogue of v1.1's Phase 11 Row-27 spike. Produces: (1) a written go / adjust-scope / no-go verdict (`19-SPIKE-VERDICT.md`); (2) Blocker A resolved by measurement — a hand-built derived jar resolves + rung-3-executes through a new `ConsumerJarOracle` on BOTH Scala 3 legs (3.3.8 LTS + 3.8.4), a mismatched TASTY UUID produces the loud dotty error, the newest leg is checked for any standalone-`.tasty` classpath mode; (3) Blocker B resolved by measurement — a permanent `MetadataVersionGroundTruthTest`; (4) three audits feeding the verdict; (5) module topology settled.

**Out of this phase:** any real `@Metadata` → `KModule` extraction logic; any change to `kettle-mapper` / `kettle-tasty-emitter` beyond adding new *callers*; the real derived-jar assembler as a production class (the spike hand-builds ONE via a throwaway test helper); the Gradle artifact transform; anything construct-specific (Phases 20-24). A "no-go / adjust-scope" verdict reshapes the milestone before any Phase 20 work begins.

**Toy fixture library:** hand-written minimal Kotlin toy, NOT a slice of a real published library. Two classes minimum — one plain class with a field/method (e.g. `Point(val x: Int, val y: Int)`) and one generic class (`Box<T>(val value: T)`) — enough to exercise a non-trivial `.tasty` and a runtime-backing case (the generic/plain-accessor path). Built by plain `kotlinc` in a fixture source set with NO `dev.kettle` dependency — the fixture's build is grep-asserted free of `dev.kettle`. Lives under `kettle-testkit` test fixtures (co-located with `ConsumerJarOracle`).

**Version-skew matrix (Blocker B / `MetadataVersionGroundTruthTest`):** three metadata-version points, all against the SAME toy source:
1. **Older** — earliest kotlinc whose `@Metadata` the pinned `kotlin-metadata-jvm` `2.4.0` still reads cleanly (target a 2.0.x-era metadata version; exact kotlinc chosen by the researcher against what the build toolchain can run).
2. **Pinned** — the toy's normal build (kotlinc matching Kettle's current pin, `2.4.0`).
3. **Synthetic too-new** — ASM-patch the `mv` (metadata-version) array in the `@Metadata` annotation of point 2's `.class` to `reader-ceiling + 1`. No real future kotlinc needed.

Plus a **`@Metadata`-stripped** class (ASM-remove the annotation) → must be *detected and refused with a clear message*, not silently skipped. Pinned expectations: too-new reads **leniently** with **exactly one** module-level diagnostic and **never aborts**; a lenient read that itself throws → a **located refusal**; stripped → refusal. This test is **permanent** (ships, runs in CI).

**Verdict document:** path `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` (mirrors `11-ROW-27-VERDICT.md`). Must contain, each as a resolved answer with evidence: Blocker A mechanism (derived-jar packaging + invented-coordinate identity + classpath **substitution**, delivery = build-tool pre-step, NOT a scalac plugin — restate the research conclusion with the measured proof); Blocker B policy + the reader-ceiling constant; the `KotlinDecls.kt` field-by-field table; the metadata-vs-bytecode source-of-truth matrix; the `classfile/` pure-vs-orchestrator table with a per-file "reusable as-is / needs a v1.2 caller / needs adaptation" verdict; and whether `kettle-mapper` survives unchanged or needs the pre-blessed `KSourceLocation.UNKNOWN` tolerance. Concrete enough that Phase 20's planner scopes `kettle-metadata-frontend` from it alone.

**Go / adjust-scope / no-go semantics:**
- **GO** — the derived jar resolves + rung-3-executes on BOTH legs with the plain "patched `.class` + `.tasty` + backing classes" packaging; `readLenient` + one module diagnostic is a workable policy; the `KotlinDecls.kt` walk shows every field fillable from `@Metadata` + ASM (or the losses are diagnostic-cosmetic only, e.g. source line positions); `kettle-mapper` survives unchanged or with only the pre-blessed `KSourceLocation.UNKNOWN` tolerance.
- **ADJUST SCOPE** — the derived jar works but needs a materially more complex mechanism than the plain packaging (e.g. per-construct patching); OR specific `KotlinDecls` fields need fallbacks that shrink construct coverage; OR an emitter orchestrator pass needs more than a new caller. The verdict names exactly which requirements/phases move and how.
- **NO-GO** — Scala 3 fundamentally rejects a jar carrying an externally-added `TASTY` attribute on one or both legs (research says unlikely — dotty's `ClassfileParser` explicitly reads it — but this spike exists to prove it). On no-go: v1.2 is reshaped or paused; the verdict says what a viable alternative would need.
- **A "no-go" or "adjust-scope" outcome is an acceptable, non-failing result of this phase** (v1.1 Phase 11 precedent — the spike succeeds by producing a trustworthy verdict, whatever it says).

**Production-code boundary (what scaffolding IS allowed):**
- **Allowed:** the `kettle-metadata-frontend` module skeleton (`build.gradle.kts` with the three deps `kettle-model` + `kotlin-metadata-jvm` + `asm`, an empty package, NO kotlinc); the `checkFrontendPurity` task (mirror of `checkModelPurity`, forbidding `kotlin-compiler` / `dotc` / `scala`); the `forbiddenModelArtifacts` denylist additions (`kotlin-metadata`, `asm`); `ConsumerJarOracle` in `kettle-testkit/src/main`; the permanent `MetadataVersionGroundTruthTest`; the toy fixture module/source set.
- **NOT allowed:** any `KotlinClassMetadata` → `KModule` mapping logic; the classifier resolver; the real derived-jar assembler; any edit to `kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` `src/main` (denylist additions to `kettle-model/build.gradle.kts` are config, not `src/main` — OK).
- The one hand-built derived jar may be assembled by a **throwaway test helper** (an ASM script in the spike's test source set), explicitly marked as not-the-real-assembler.

**`ConsumerJarOracle` (the new rung-3 harness):** lives in `kettle-testkit/src/main` alongside `ScalaOracle`; the published-jar analogue of `ScalaOracle`. Contract: given a plain-kotlinc toy jar + a Kettle-derived jar, put the **derived jar** on `scalac`'s classpath (substituting the original), compile a Scala 3 source string `-Werror`, run it on a **real JVM**, assert a concrete returned value — never `.compile(...).success` alone. Honors the matrix-leg switch exactly as `ScalaOracle` does (`-PscalaTestVersion=3.3.8` / `3.8.4`). Exposes the `attribution.runtimeBacking.skipped` list so acceptance tests can assert it empty.

**Both legs from the start:** the v1.1 "fast-leg-only" speed lever does NOT carry into v1.2. Every Phase 19 measurement that has a leg dimension runs on **both** 3.3.8 and 3.8.4.

**Bookkeeping discipline:** Phase 19 has exactly one requirement ID: **CSPIKE-01**. Measurement/spike plans carry `requirements: []`; only the phase's designated **closing plan** ticks CSPIKE-01, and only once the verdict document exists and both blockers are resolved with evidence. Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every plan (gsd-tools corruption). Plans execute strictly sequentially (concurrent-Gradle-build hazard); no background `./gradlew`.

### Claude's Discretion

- Plan decomposition (how many plans; how the derived-jar spike / metadata-skew test / the three audits / module scaffolding are grouped).
- Exact kotlinc version chosen for the "older" metadata point (pick against what the toolchain runs).
- Exact toy class shapes beyond the `Point` + `Box<T>` minimum.
- Verdict document wording and internal structure.
- Whether the `KotlinDecls.kt` walk, the source-of-truth matrix, and the `classfile/` audit are one plan or three.

### Deferred Ideas (OUT OF SCOPE)

- The real `kettle-metadata-frontend` extraction logic (`@Metadata` → `KModule`) — Phase 20.
- The classpath-wide classifier resolver — Phase 20.
- The real derived-jar assembler + `kettle-consumer` module — Phase 21.
- The Gradle artifact-transform delivery plugin — Phase 23.
- Differential equivalence test harness (IR path as oracle) — stood up in Phase 20, used from construct one.
- `.klib` input, Scala 2 → TASTY, full transitive emit — v1.3+.
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| **CSPIKE-01** | A written **go / adjust-scope verdict** for consumer-side generation, backed by ground-truth measurement of: **(a)** how Scala 3 (both legs) loads a jar whose `.class` files carry an added `TASTY` attribute alongside generated `.tasty` — is a derived jar sufficient, does a standalone-`.tasty` classpath mode exist on the newest leg; **(b)** `kotlin-metadata-jvm` `readStrict` vs `readLenient` across a kotlinc-version-skew matrix; **(c)** a field-by-field walk of `kettle-model` (`KotlinDecls.kt`) confirming every field is fillable from `@Metadata` + ASM or documenting the loss; **(d)** the metadata-vs-bytecode source-of-truth matrix; **(e)** whether `kettle-mapper` survives with zero changes or needs the pre-blessed `KSourceLocation.UNKNOWN` tolerance. Near-zero production code. | **(a)** "Standard Stack" + "The Hand-Built Derived Jar" + "Blocker A" pitfall — every byte-level primitive already exists in `kettle-tasty-emitter/classfile/`; the spike wires them into a throwaway assembler and proves rung-3. **(b)** "Blocker B" pitfall + "Code Examples" — `KotlinClassMetadata.readLenient` / `readStrict` semantics + the synthetic-`mv`-patch recipe are pinned from Context7/kotlinlang. **(c)** "The `KotlinDecls.kt` Field-by-Field Walk" — first-pass verdicts for every data class/field from `.planning/research/ARCHITECTURE.md` Q2 + `STACK.md`; the spike formalises + probes the uncertain ones. **(d)** "The Metadata-vs-Bytecode Source-of-Truth Matrix". **(e)** "Does `kettle-mapper` Survive?" — `KSourceLocation.UNKNOWN` already exists as the model default. |

**Only the closing plan ticks CSPIKE-01**, and only once `19-SPIKE-VERDICT.md` exists AND both blockers are resolved with evidence on both legs. Measurement/scaffolding plans carry `requirements: []`.
</phase_requirements>

---

## Summary

This spike answers one existential question — *can Kettle produce a jar that a real Scala 3 compiler typechecks from generated TASTY, when the Kotlin library's author never ran Kettle?* — by hand-building exactly one such "derived jar" and executing a Scala consumer against it on both matrix legs. Everything needed to build that jar **already exists in `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/`**: `CompanionClassWriter.addTastyAttributes(classBytes, uuid16)` welds the `TASTY` (16 UUID bytes) + `Scala` (empty) attributes onto a `.class`; `TastyAttributionPass.uuidOf(tastyBytes)` parses the UUID out of a `.tasty` header; `RuntimeBackingPass.run(dir)` applies `.kettle-backing` sidecars; `TastyAttributionPass.run(dir)` orchestrates both. The compiler-plugin path (`TastyAttributionMain`) already runs this over kotlinc's fresh output directory. The spike's job is to point the **same** machinery at a work dir that is an *exploded published jar* instead, and measure what breaks.

The throwaway assembler hand-constructs a `KModule` for the 2-class toy (no metadata front-end — that is Phase 20), runs it through the **unchanged** `KotlinToScala3Mapper` + `Scala3TastyEmitter` to get `.tasty` + `.kettle-backing` sidecars + placeholder root `.class` files, drops those into an exploded copy of the plain-kotlinc toy jar, runs `TastyAttributionPass.run(workDir)`, and re-jars. A new `ConsumerJarOracle` (production, `kettle-testkit/src/main`, sibling of `ScalaOracle`) then compiles a `-Werror` Scala 3 consumer against **only** that derived jar and executes it via `invokeObjectMethod`, asserting a concrete value and an empty `attribution.runtimeBacking.skipped` list.

Blocker B is a separate, permanent `MetadataVersionGroundTruthTest` pinning `kotlin-metadata-jvm 2.4.0` behaviour at three skew points (older / pinned / synthetic-too-new via an ASM `mv`-array patch) plus a `@Metadata`-stripped class. The reader ceiling is `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` (+1 for `readStrict`; `readLenient` reads beyond, silently dropping unknown proto fields). Three paper audits (the `KotlinDecls.kt` field walk, the metadata-vs-bytecode source-of-truth matrix, the `classfile/` pure-vs-orchestrator classification) round out the verdict.

**Primary recommendation:** Build the throwaway assembler by *reusing `TastyAttributionPass.run` verbatim* over an exploded-jar work dir — do not write a parallel patcher. Prove the derived jar first (it is the single load-bearing measurement); then the metadata-skew test; then the three audits as paper deliverables into `19-SPIKE-VERDICT.md`. Expect a **GO** verdict — research confidence is HIGH that dotty's `ClassfileParser` reads an externally-added `TASTY` attribute identically to a kotlinc-fresh one — but the spike exists to prove it, and NO-GO / ADJUST-SCOPE are acceptable, non-failing outcomes.

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | `2.4.0` | Parse `@kotlin.Metadata` → `KmClass`/`KmPackage`/`KmFunction`/`KmProperty`/`KmType`. Blocker B's subject. | Official, JetBrains-maintained, **compiler-free** reader (its only real transitive dep is `kotlin-stdlib` + shaded protobuf — it does **not** pull `kotlin-compiler`). Stable public API, package `kotlin.metadata`, since Kotlin 2.0. Version is lock-stepped to the Kotlin release train, so `2.4.0` exists iff `kettleKotlinVersion=2.4.0` does (it does). |
| `org.ow2.asm:asm` | `9.10.1` (`libs.asm`, **already pinned**) | `@Metadata` annotation extraction from `.class` bytes; the `mv`-array patch and annotation-strip for `MetadataVersionGroundTruthTest`; re-emitting patched `.class` bytes. | Already Kettle's bytecode tool (`ClassFileEditor`, `CaseClassRuntimeBacking`, `kettle-testkit/ClassFileFacts`). **Reuse the exact `libs.versions.toml` pin — no second ASM version.** |
| `org.ow2.asm:asm-tree` | `9.10.1` (**new alias, same version**) | `ClassNode` / `AnnotationNode` for reading + rewriting the `@Metadata` annotation's `mv`/`k`/`d1`/`d2` array values. | The **official kotlinlang recipe** for "extract `@Metadata` from bytecode via ASM" uses `org.objectweb.asm.tree`. `.planning/research/STACK.md` argued the core visitor API suffices; reading annotation array values through the raw visitor API is fiddly and error-prone. **Decision point for the spike** — if the throwaway assembler + `MetadataVersionGroundTruthTest` can do it with the core API cleanly, skip `asm-tree`; otherwise add it (trivial, same pin). Lean: add it. |

**Reused unchanged (already `kettle-tasty-emitter` deps):** `org.scala-lang:tasty-core_3` (`3.8.4`, `libs.tastyCore` — Kettle's OWN pinned production dep, independent of the test-matrix Scala version), `ch.epfl.scala:tasty-query_3` (`1.8.0`). The emitter side needs **nothing added**.

### Supporting
| Need | Mechanism | When |
|------|-----------|------|
| Compile the toy fixture with plain kotlinc (pinned `2.4.0`) | `dev.zacsweers.kctfork:core` `0.13.0` (`libs.kctfork.core`, test scope), as every v1.0/v1.1 acceptance fixture does — OR a dedicated fixture source set compiled by the Kotlin Gradle Plugin already applied to every module. Grep-assert the fixture build has no `dev.kettle`. | Blocker A toy jar; Blocker B "pinned" point |
| Compile the toy with an **older** kotlinc (2.0.x-era metadata) | **Open decision (see Open Questions §1).** kctfork `0.13.0` supports one `kotlin-compiler-embeddable` at a time (`gradle.properties` VERSCFG-02 ceiling note), so the older point needs an out-of-process compile: a dedicated Gradle `Configuration` resolving `org.jetbrains.kotlin:kotlin-compiler-embeddable:<older>` invoked via `JavaExec` on `K2JVMCompiler`, OR a small checked-in prebuilt jar, OR `kotlinc -Xmetadata-version=2.0.0` on the pinned compiler (needs verification that it actually stamps `mv`). | Blocker B "older" point |
| Standalone-`.tasty` classpath-mode check on 3.8.4 | Drop a bare `Foo.tasty` (no `TASTY` attr on its sibling `.class`) onto `ScalaOracle`/`ConsumerJarOracle`'s `-classpath`; assert scalac resolves the Java-interop shape and never opens the `.tasty`. Cross-check the 3.8.4 `scalac -help` / release notes for any `-Yfrom-tasty` / `-Ytasty-*` **resolution** flag (research: `-from-tasty` is a compile *mode*, not a library-resolution mechanism). | Blocker A success criterion |

### Alternatives Considered
| Instead of | Could Use | Why Not (this phase) |
|------------|-----------|---------------------|
| Reusing `TastyAttributionPass.run` over an exploded jar | A fresh consumer-side patcher class | Out of scope (no new `src/main` beyond the allowed list) and the whole point of the audit is to measure whether the *existing* pass is reusable. Write the throwaway assembler as a thin caller. |
| `kotlin-metadata-jvm` static read | `kotlin-reflect` | Needs the classes *loaded* with a live classloader; the front-end analyses jars it never loads. Wrong tool. |
| Hand-written toy | A slice of real Arrow | Explicitly deferred to Phase 24; the spike needs a controlled, deterministic 2-class shape. |
| Scala 3 compiler plugin as delivery | — | **Research-rejected and requirement-out-of-scope.** A `PluginPhase` runs after the frontend fixed the classpath and loaded dependency symbols — it physically cannot inject the Kotlin dep's TASTY; also drags `kotlin-metadata-jvm`/ASM into dotc. The verdict must *restate* this with the measured derived-jar proof attached. |

**Installation (module skeleton — the allowed scaffolding):**
```kotlin
// gradle/libs.versions.toml  [versions]
kotlinMetadataJvm = "2.4.0"     // NOT wired to the test-matrix Kotlin knob; a real runtime dep, may float
// [libraries]
kotlin-metadata-jvm = { module = "org.jetbrains.kotlin:kotlin-metadata-jvm", version.ref = "kotlinMetadataJvm" }
asm-tree            = { module = "org.ow2.asm:asm-tree", version.ref = "asm" }   // iff needed

// settings.gradle.kts  include(...) gains:  "kettle-metadata-frontend"

// kettle-metadata-frontend/build.gradle.kts
dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.kotlin.metadata.jvm)
    implementation(libs.asm)
    // implementation(libs.asm.tree)          // iff the spike confirms it's needed
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}
```

**Version verification (do at plan time):** `./gradlew :kettle-metadata-frontend:dependencies --configuration compileClasspath` — confirm `kotlin-metadata-jvm:2.4.0` resolves and pulls **no** `kotlin-compiler*`. Then run `checkFrontendPurity` (below) as the mechanical guard.

## Architecture Patterns

### The Hand-Built Derived Jar (Blocker A) — concrete mechanism

**What a derived jar is:** the plain-kotlinc toy's own `.class` files, each patched with a `TASTY` class attribute whose 16 bytes match a sibling `.tasty` header UUID, PLUS the generated `.tasty` files, PLUS every runtime-backing `.class` Kettle synthesises (`Box$`, `$package` facades, forwarders). Delivered by **replacing** the original jar in the resolution graph (dependency substitution at its own invented coordinate), never prepended.

**The exact TASTY attribute format** (`CompanionClassWriter.addTastyAttributes`, read in full):
- Two new UTF-8 constant-pool entries: `"TASTY"` and `"Scala"`.
- One `TASTY` class attribute: `attribute_name_index` → `"TASTY"`, `attribute_length` = `16`, payload = the 16 UUID bytes.
- One `Scala` class attribute: `attribute_length` = `0`, empty payload.
- Real scalac output for `class Foo` carries exactly this: `SourceFile`, `TASTY` (16 bytes), `Scala` (0 bytes).
- The UUID **pairing rule**: the 16 bytes MUST equal the UUID in the sibling `.tasty` header. `TastyAttributionPass.uuidOf` extracts it by parsing the header: 4 magic bytes, then `nat` major / minor / experimental / toolingLength, then `toolingLength` raw bytes, then the 16 UUID bytes (parsed, not fixed-offset, because the tooling string length varies).

**How dotty decides to load the sibling `.tasty`** (02-01 ground truth, restated in `TastyAttributionPass` KDoc; confirmed against current dotty `main` `ClassfileParser.scala` in `.planning/research/PITFALLS.md` §Blocker A — **re-confirm on the 3.8.4 leg in the spike**):
1. `.class` has a `TASTY` attribute + sibling `.tasty` present → **load from TASTY**, UUID-checked. A mismatch → loud error (`"TASTY UUID ... does not match"`).
2. `.class` has a `TASTY` attribute + **no** sibling `.tasty` → hard error: *"Loading Scala 3 binary from $classfile. It should have been loaded from `.tasty` file. This `.tasty` file is missing. Try cleaning the project."*
3. `.class` has **no** `TASTY` attribute (every untouched Kotlin classfile) → parsed as a plain Java classfile; any `.tasty` beside it is **never opened**, no error, no warning. → **there is no standalone-`.tasty` classpath mode.**

**How the spike reuses Kettle's machinery** (the throwaway assembler is a thin caller):
```
1. hand-build a KModule for the toy      (KFileDecl/KClassDecl/... constructed by hand — NO metadata front-end)
2. KotlinToScala3Mapper().map(kmodule)   (UNCHANGED)
3. Scala3TastyEmitter().writeTo(unit, workDir, createRootClassFile)   (UNCHANGED — writes .tasty + .kettle-backing sidecars + placeholder root .class)
4. explode the plain-kotlinc toy jar into the SAME workDir   (copy-first: workDir is Kettle-owned, the resolved artifact is never touched)
5. TastyAttributionPass.run(workDir)     (UNCHANGED — runs RuntimeBackingPass first (applies sidecars, deletes them),
                                          then for every .tasty finds the sibling .class and CompanionClassWriter-patches it with the matching UUID)
6. re-jar workDir  →  the derived jar
```
The `TastyAttributionPass.Report` from step 5 carries `runtimeBacking.skipped` (list of human-readable skip reasons) — this is what `ConsumerJarOracle` must expose so acceptance tests assert it empty.

**Mismatched-UUID test:** after step 5, overwrite `Point.class`'s 16 TASTY bytes with a different UUID (or pair `Point.class` with a stale `Point.tasty`); assert `ConsumerJarOracle.compile` fails with the dotty UUID-mismatch error.

### Pattern: `ConsumerJarOracle` as a close sibling of `ScalaOracle`

`ScalaOracle` (`kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`, read in full) today:
- `object`, loads `dotty.tools.dotc.Driver` in an **isolated `URLClassLoader`** whose parent is the platform classloader (mandatory — tasty-query drags `scala3-library 3.8.x` onto the test runtime, so isolation is what makes the `-PscalaTestVersion=3.3.8` leg real).
- Classpath + version come from system properties `kettle.scalaOracle.classpath` / `kettle.scalaOracle.version`, set by the `scalaOracle` Gradle `Configuration` in `build.gradle.kts` (`add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")` + `scala3-library_3`). The matrix leg is `-PscalaTestVersion=3.3.8` / `3.8.4` (default `kettleScalaLatestVersion` from `gradle.properties`).
- `compile(sources: Map<String,String>, outDir, extraClasspath: List<Path> = [], options: List<String> = [])` → `ScalaCompileResult(success, errorCount, output, outDir)`. `extraClasspath` is *appended* to the oracle's own jars — "this is how a consumer file is compiled against previously emitted TASTY."
- `invokeObjectMethod(classpath, objectFqn, methodName)` → loads `"$objectFqn$"`, gets `MODULE$`, invokes a zero-arg method. The "execute" half.

**`ConsumerJarOracle` design** (production, `kettle-testkit/src/main`, honoring the same system properties + matrix switch):
- Input: a plain-kotlinc toy jar + a Kettle-derived jar + the `TastyAttributionPass.Report` (or a slimmer `DerivedJarResult(jar, skipped: List<String>)`) produced by whatever built the derived jar. In Phase 19 that producer is the throwaway assembler; from Phase 21 it is the real assembler. Keep the harness decoupled from the producer.
- `compile(consumerSources, outDir, derivedJar, options = ["-Werror"])` → delegates to `ScalaOracle.compile(consumerSources, outDir, extraClasspath = listOf(derivedJar), options)`. **The derived jar is the ONLY Kotlin classpath entry — the original toy jar is NOT added (substitution, not fronting).**
- `run(derivedJar, outDir, objectFqn, method)` → `ScalaOracle.invokeObjectMethod(listOf(outDir, derivedJar), objectFqn, method)`.
- `val skipped: List<String>` — pass-through of `runtimeBacking.skipped`; acceptance tests assert `.isEmpty()`.
- A convenience `assertRoundTrips(...)` that compiles `-Werror`, asserts `success`, executes, asserts the returned value, and asserts `skipped.isEmpty()` — the rung-3 bar in one call.

### Pattern: `MetadataVersionGroundTruthTest` (Blocker B) — permanent, ships

Three metadata points against the **same toy source** + one stripped class. All read with `KotlinClassMetadata.readLenient` (never `readStrict` — see "Don't Hand-Roll"). Pin, per point:

| Point | How produced | Pinned expectation |
|-------|--------------|--------------------|
| **Older** (2.0.x-era `mv`) | older kotlinc (Open Q §1) | `readLenient` reads it **cleanly**, no diagnostic, all declarations present |
| **Pinned** (`mv` = 2.4.0's) | normal toy build | `readLenient` reads it cleanly, identical model to "older" |
| **Synthetic too-new** (`mv` = `reader-ceiling + 1`, e.g. `[99,0,0]`) | ASM-patch the `mv` `List<Int>` in point 2's `@Metadata` annotation | `readLenient` **succeeds leniently**, model is usable; the front-end emits **exactly one** module-level diagnostic (`"jar compiled with Kotlin newer than Kettle's reader; some declarations may be incomplete"`); **never aborts**. If `readLenient` *itself* throws → a **located refusal** for that class, module still compiles. |
| **`@Metadata`-stripped** | ASM-remove the `kotlin/Metadata` annotation from a class | the front-end **detects and refuses** with a clear message (`"class has no @Metadata — stripped/obfuscated or not Kotlin"`), NOT a silent skip |

**The reader-ceiling constant:** `kotlin.metadata.jvm.JvmMetadataVersion.LATEST_STABLE_SUPPORTED`. `readStrict` accepts formats up to `LATEST_STABLE_SUPPORTED + 1`; `readLenient` reads *beyond* that, silently dropping proto fields the reader doesn't know. The verdict names the concrete value observed for `kotlin-metadata-jvm 2.4.0` (measure — likely the 2.4.0 metadata version array; do NOT assume). Track it in one named constant next to `kettleKotlinVersion`, with a test that fails loudly if the two drift.

*(This test carries `requirements: []`; it is ground-truth infrastructure, not the CSPIKE-01 tick.)*

### Pattern: module topology (`checkFrontendPurity` mirrors `checkModelPurity`)

`kettle-model/build.gradle.kts` today (`checkModelPurity`, read in full): a `doLast` task that resolves `compileClasspath` + `runtimeClasspath` + `testCompileClasspath` + `testRuntimeClasspath`, collects file names matching any of `forbiddenModelArtifacts` = `["kotlin-compiler", "kotlin-scripting", "scala3-", "scala-library", "scala-reflect", "tasty-", "kctfork"]`, throws `GradleException` if non-empty, wired into `check` via `dependsOn`.

**`kettle-metadata-frontend/build.gradle.kts` gets a symmetric `checkFrontendPurity`:**
- Same 4-classpath scan, same `doLast`/`GradleException`/`dependsOn(check)` shape.
- Denylist: `["kotlin-compiler", "kotlin-scripting", "scala3-", "scala-library", "scala-reflect", "tasty-", "dotty", "kctfork"]`.
- It must **NOT** forbid `kotlin-metadata`, `asm`, or `kotlin-stdlib` — those are the front-end's legitimate deps. (`kctfork` only if the toy compile lives elsewhere; the frontend module itself has no test-fixture compile.)

**`kettle-model`'s `forbiddenModelArtifacts` gains `"kotlin-metadata"` and `"asm"`** as tripwires — so a future accidental collapse of the seam (someone adds a metadata read to `kettle-model`) fails loudly. Safe today: `kettle-model` resolves only `junit` + `junit-platform-launcher`; neither `kotlin-metadata` nor `asm` is anywhere on its 4 classpaths. Verify with `./gradlew :kettle-model:checkModelPurity` after the edit.

**Skeleton contents:** `build.gradle.kts` (three deps), one empty package (e.g. `dev.kettle.metadata`), a `package-info`-style placeholder or a single `internal object` stub, NO kotlinc, `checkFrontendPurity` wired to `check`. Registered in `settings.gradle.kts` `include(...)`.

### The Three Audits (paper deliverables into `19-SPIKE-VERDICT.md`)

#### Audit 1 — `KotlinDecls.kt` field-by-field walk

Deliverable: a table with every `kettle-model` data class + field, marked **full** (`@Metadata` alone) / **partial** (needs an ASM read) / **needs-v1.2-fallback** (degraded or refused). `.planning/research/ARCHITECTURE.md` Q2 and `.planning/research/STACK.md` "the crux" already did ~90% of this against the API; the spike **formalises it into the verdict and probes the genuinely-uncertain rows** against the toy jar (and optionally one real Arrow jar). First-pass verdicts:

| Type / field | Verdict | Source |
|---|---|---|
| `KModule.files` | full | trivial |
| `KFileDecl.packageName / fileName / jvmFacadeInternalName` | partial | `fileName` ← ASM `SourceFile` attr; facade name ← the `FileFacade`/`MultiFileClassFacade` `.class` you're reading; package ← class internal name |
| `KFileDecl` "which classes form one file" grouping | needs-fallback (reconstruct) | jar enumeration + `SourceFile` attr; `@JvmMultifileClass` → merge `MultiFileClassPart`s |
| `KFileDecl.topLevelFunctions / Properties / topLevelTypeAliases` | full | `KotlinClassMetadata.FileFacade` → `KmPackage.{functions,properties,typeAliases}` |
| `KClassDecl.kind / visibility / isData / isSealed / isCompanion / isInner / isValueClass / isAbstract` | full | `KmClass.{kind, visibility, isData, modality==SEALED, kind==COMPANION_OBJECT, isInner, isValue, modality}` |
| `KClassDecl.superClass / superInterfaces` | partial (needs classifier resolver — Phase 20) | `KmClass.supertypes` is flat; partition by resolving each classifier to `kind==INTERFACE` or ASM `ACC_INTERFACE` |
| `KClassDecl.typeParameters` (`KTypeParam.name/variance/upperBounds/isReified`) | full | `KmClass.typeParameters` — **declaration-site variance carried verbatim** (better than a Java `.class`) |
| `KClassDecl.primaryConstructorParams` (`KValueParam.name/type/hasDefault`) | full | `KmClass.constructors.first{!isSecondary}.valueParameters`; `hasDefault` ← `declaresDefaultValue` |
| `KClassDecl` inner-class `$outer` leading param | full | `KmClass.isInner` + enclosing name → synthesize identically (`OUTER_BASE_NAME`), same as IR |
| `KClassDecl.secondaryConstructors` | full | `KmClass.constructors.filter{isSecondary}`; `location` → `UNKNOWN` |
| `KClassDecl.isOuterGeneric` | partial (resolve enclosing `KmClass.typeParameters`) | |
| `KClassDecl.enumEntries` (`KEnumEntry.name`) | full | `KmClass.kmEnumEntries` / `enumEntries` |
| `KEnumEntry.hasBodyOverride` | needs-fallback (≈ ASM nested-class scan) | already diagnose-only in v1.0 (Decision A) — a false negative degrades identically |
| `KClassDecl.sealedSubclasses` (`type`) | full | `KmClass.sealedSubclasses: List<ClassName>` — **the Kotlin frontend's own computed list**, identical to `IrClass.sealedSubclasses` |
| `KSealedSubclass.isObject / isTopLevel` | partial (resolve each subclass `kind`; nesting from name) | missing subclass jar entry → refuse-to-seal, same as v1.0 (triggered more often here) |
| `KClassDecl.nested` | partial (resolve each `KmClass.nestedClasses` entry + recurse) | |
| `KClassDecl.functions` (`KFunctionDecl`) | full (metadata cleaner than IR) | `KmClass.functions`; eligibility filters map to free metadata behaviour (only *declared* members listed); `isSynthesizedDataClassMember` → **≈ name filter when `isData`** (measure: are `copy`/`componentN` in `KmClass.functions`?) |
| `KFunctionDecl.extensionReceiver / contextParameters` | full (MEDIUM on old jars) | `KmFunction.receiverParameterType` (first-class field), `.contextParameters` (named, Kotlin 2.2+) — older jars carry `contextReceiverTypes` (unnamed); read both |
| `KFunctionDecl.jvmOwnerInternalName` | partial/full | the class's own JVM internal name; `KmFunction.signature` (JVM ext) gives the real erased descriptor + possibly-mangled name **for free** |
| `KFunctionDecl.isOperator` | full | `KmFunction.isOperator` |
| `KPropertyDecl` (`name/type/isMutable/isAbstract/visibility`) | full | `KmClass.properties`; `getterSignature`/`setterSignature`/`fieldSignature` give real accessor names |
| `KTypeRef.packageName / simpleName` | full | `KmType.classifier` → `KmClassifier.Class(name)` split on last `/` |
| `KTypeRef.isTypeParameterRef` + `simpleName` for a tparam | partial (bookkeeping) | metadata identifies tparams by numeric **`id`**, not name → thread a resolution-scope stack (class tparams + enclosing method tparams). **The one genuine bookkeeping difference from the IR path.** |
| `KTypeRef.typeArguments` | full | `KmType.arguments`; `STAR` → drop, same as IR dropping `typeOrNull==null` |
| `KTypeRef.isNullable` | full | `KmType.isNullable` — first-class, per-position, lossless |
| `KTypeRef.isValueClass / valueClassUnderlying / valueClassHasExtraSupertype` | partial (resolve classifier's `KmClass`) | `isValue`, `inlineClassUnderlyingType`, `supertypes` minus `Any` |
| `KTypeAliasDecl` (`name/target/typeParameterNames`) | full (as good as / better than IR) | `KmTypeAlias{name, typeParameters, underlyingType, expandedType}` — metadata carries the alias natively; IR had to un-drop it |
| **`KSourceLocation.line` (every `location` field)** | **needs-fallback — NOT RECOVERABLE** | `@Metadata` carries no source positions; `SourceFile` gives the file name only → `KSourceLocation(fileName, 0)` (a legal value). **Diagnostic cosmetics only** — no construct becomes unrepresentable. |

**Probe list for the spike** (measure against the toy, not trust the doc): are `copy`/`componentN` in `KmClass.functions` for a `data class`? does `KmType.classifier` fully expand chained typealiases (vs `.abbreviatedType`)? does `KmClass.kmEnumEntries` distinguish a bodied entry?

#### Audit 2 — metadata-vs-bytecode source-of-truth matrix

| Fact | Source of truth | Fallback |
|------|-----------------|----------|
| Declaration surface, names, Kotlin types, nullability, variance, defaults, sealed-ness, data-ness, visibility, `operator`/`inline`/`inner` flags | **`@Metadata`** (this is what it's *for*) | — |
| Erased descriptors, real JVM method names, `@JvmName` renames, value-class mangled names, which host class declares the impl | **`kotlin.metadata.jvm.signature` / `getterSignature` / `setterSignature` / `fieldSignature`** | ASM bytecode scan |
| `SourceFile`, `InnerClasses` nesting + static-ness, `PermittedSubclasses`, `ACC_SYNTHETIC`/`ACC_BRIDGE`/`ACC_STATIC` screening | **ASM** (not in `@Metadata` at all) | — |
| metadata self class-id ≠ ASM class name | → **shaded jar → refuse** the jar/class with a diagnostic | — |

Funnel every type/name resolution through one helper per fact so the rule is enforced in one place (Phase 20 concern; the spike just writes the matrix).

#### Audit 3 — `kettle-tasty-emitter/.../classfile/` pure-vs-orchestrator classification

Every file in the directory + first-pass verdict (**b→b** = pure `bytes→bytes`, reusable in the consumer path as-is; **FS** = filesystem orchestrator, needs a v1.2 caller / adaptation):

| File | Class | First-pass verdict |
|------|-------|-------------------|
| `ClassFileEditor.kt` | b→b | reusable as-is (`augment`, `moduleClass`, `addPermittedSubclass` — all `ByteArray`-in/`ByteArray`-out; `NonLoadingClassWriter` never classloads) |
| `CompanionClassWriter.kt` | b→b | reusable as-is (`addTastyAttributes(classBytes, uuid16)` — pure) |
| `KettleClassFileWriter.kt` | b→b | reusable as-is (`emptyClass(internalName)`) |
| `JvmDescriptors.kt` | b→b | reusable as-is (pure descriptor helpers, no ASM import) |
| `CaseClassRuntimeBacking.kt` | b→b | reusable as-is (`apply(spec, hostBytes){host->bytes?}` core) |
| `EnumRuntimeBacking.kt` | b→b | reusable as-is (same `apply` shape) |
| `ModuleFacadeRuntimeBacking.kt` | b→b | reusable as-is (`apply(spec){host->bytes?}`) |
| `PlainAccessorRuntimeBacking.kt` | b→b | reusable as-is (`apply(spec, rootBytes)`) — **this is the `Box<T>` toy's runtime-backing path** |
| `DefaultForwarderRuntimeBacking.kt` | b→b | reusable as-is |
| `CtorDefaultForwarderRuntimeBacking.kt` | b→b | reusable as-is |
| `OperatorAliasRuntimeBacking.kt` | b→b | reusable as-is |
| `RuntimeBackingSpec.kt` | b→b | reusable as-is (pure data + `parse`/`serialize` sidecar text; `SIDECAR_EXTENSION = "kettle-backing"`, `FORMAT_HEADER = "kettle-backing 1"`) |
| `RuntimeBackingPass.kt` | **FS** | `run(rootDir)` walks a dir, `Files.readAllBytes`/`Files.write` each `.class` **in place**, deletes `.kettle-backing` sidecars. **Spike measures:** does it work unchanged when `rootDir` is an exploded published jar (copy-first satisfied)? First-pass: **yes, unchanged** — it already resolves `rootInternalName` relative to the dir it's handed; the only requirement is that the emitter wrote the sidecars into that same dir (which step 3 does). Verdict likely: *"reusable as-is; the new work is the caller assembling the work dir."* |
| `TastyAttributionPass.kt` | **FS** | `run(rootDir)` = `RuntimeBackingPass.run` then walk `.tasty` → patch sibling `.class`. Same question, same first-pass answer: **reusable as-is over an exploded-jar work dir.** |
| `TastyAttributionMain.kt` | FS (CLI) | `main(args = classesDirs)`. Reusable as-is for a CLI, or superseded by a future `kettle-consumer` main. |

**The verdict's job:** confirm or correct these first-pass guesses with the spike's actual run. `.planning/research/SUMMARY.md` pre-states the expected correction: *"the pickler + runtime-backing **cores** reuse unchanged; the two orchestrator passes need new consumer-side **callers**"* — i.e. the answer is expected to be "reusable as-is, wrapped in a new caller," not "needs internal changes."

### Does `kettle-mapper` Survive Unchanged?

**First-pass: yes, or with only the pre-blessed `KSourceLocation.UNKNOWN` tolerance.** `KSourceLocation.UNKNOWN` is *already* the model default for `location` on `KClassDecl`/`KFunctionDecl`/`KPropertyDecl`/`KTypeAliasDecl`/`KSecondaryConstructor` (read in `KotlinDecls.kt`). The mapper already consumes it structurally. The residual risk is: (a) mapper *messages* that format `fileName:line` and read poorly with `line == 0`; (b) mapper unit tests that assert on a location string. Neither is a `src/main` behaviour change. The verdict records: unchanged, OR one additive message-formatting tolerance (pre-blessed, the way v1.1 pre-blessed "refuse more, ship less"). The hard boundary: if metadata-sourced generics hit the known `class X : Interface<Concrete>` `APPLIEDtpt`/`162` pickler gap, **refuse with the existing diagnostic — do not re-open the pickler** (Phase 12 precedent).

### Recommended Plan Decomposition (Claude's discretion — a suggestion)

1. **Plan 19-01 — module topology + toy fixture + `ConsumerJarOracle` skeleton.** `kettle-metadata-frontend` skeleton + `checkFrontendPurity`; `kotlin-metadata`/`asm` added to `forbiddenModelArtifacts`; `libs.versions.toml` entries; `settings.gradle.kts` include; the 2-class `Point`/`Box<T>` toy built by plain kotlinc, grep-asserted `dev.kettle`-free; `ConsumerJarOracle` in `kettle-testkit/src/main` (compiles + executes, exposes `skipped`). Full `./gradlew build` green both legs. `requirements: []`.
2. **Plan 19-02 — Blocker A: the hand-built derived jar.** Throwaway assembler (spike test source set): hand `KModule` → mapper → emitter → `TastyAttributionPass.run(explodedJarWorkDir)` → re-jar. `ConsumerJarProofTest`: `ConsumerJarOracle` compiles a `-Werror` Scala 3 consumer against the derived jar and executes it, asserting a concrete value + empty `skipped`, on **both** legs. Mismatched-UUID → loud dotty error. 3.8.4 standalone-`.tasty` check. `requirements: []`.
3. **Plan 19-03 — Blocker B: `MetadataVersionGroundTruthTest`** (permanent). Three skew points + stripped class; the reader-ceiling constant. `requirements: []`.
4. **Plan 19-04 (closing) — the three audits + `19-SPIKE-VERDICT.md` + tick CSPIKE-01.** Writes the verdict from 19-02/03 evidence + the three audit tables; hand-verifies `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md`; ticks CSPIKE-01 iff GO/ADJUST-SCOPE evidence is complete on both legs. `requirements: [CSPIKE-01]`.

(19-02 and 19-03 are independent and could merge; the audits could be their own plan. Plans run strictly sequentially regardless — concurrent-Gradle-build hazard.)

### Anti-Patterns to Avoid

- **Writing a parallel `.class` patcher** instead of reusing `TastyAttributionPass.run` — defeats the audit's purpose and adds forbidden `src/main`.
- **`readStrict` anywhere** — throws on a jar newer than reader+1, aborting extraction. `readLenient` always.
- **Pointing `RuntimeBackingPass.run` / the assembler at the resolved artifact's directory** — corrupts the shared Gradle/Coursier cache. Always explode into a Kettle-owned work dir first.
- **Prepending the derived jar instead of substituting** — if the original toy jar is still on the classpath first, its un-attributed `.class` files win and the `.tasty` is ignored (Blocker A). `ConsumerJarOracle` must put *only* the derived jar on the Kotlin classpath.
- **Building the toy fixture with `id("dev.kettle")` applied** — then you're not testing the v1.2 path. Grep-assert absent.
- **Trusting `gsd-tools` bookkeeping output** — hand-verify every `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edit (documented to corrupt this project's format on nearly every call).
- **Background `./gradlew`** — plans run strictly sequentially.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Add a `TASTY` attribute to a `.class` | A constant-pool editor | `CompanionClassWriter.addTastyAttributes(classBytes, uuid16)` | Already exists, load-bearing since EMIT-01, hand-rolled constant-pool patcher, measured against real scalac output |
| Extract the UUID from a `.tasty` header | Fixed-offset byte read | `TastyAttributionPass.uuidOf(tastyBytes)` | The tooling-string length is variable; the existing parser handles it |
| Apply runtime backing / attribute `.tasty` over a directory | A new orchestrator | `TastyAttributionPass.run(dir)` (which calls `RuntimeBackingPass.run(dir)` first) | The exact ordering (backing before attribution) is mandatory — an ASM round-trip drops the non-standard `TASTY`/`Scala` attrs, so attributing first silently un-attributes |
| Build a `Foo$` / `$package` module class with a working `MODULE$` | ASM by hand | `ClassFileEditor.moduleClass(...)` / `.augment(...)` | `NonLoadingClassWriter` avoids classloading during frame computation — a class like `kettle/sample/Point` isn't on Kettle's classpath |
| Read `@Metadata` into a declaration model | A protobuf parser | `KotlinClassMetadata.readLenient(metadata)` | The wire format is an internal protobuf JetBrains reserves the right to evolve; `kotlin-metadata-jvm` is the supported abstraction over exactly that churn |
| Compile + execute a Scala 3 consumer in-process, matrix-leg-aware | A new dotc driver wrapper | `ScalaOracle.compile` / `.invokeObjectMethod`, wrapped by `ConsumerJarOracle` | Isolated `URLClassLoader` + the `ConsoleReporter` workaround for captured output are already solved and subtle |
| Detect metadata-version skew | A version-number heuristic | `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` + `readLenient`'s own behaviour | The library *hands you* the version-skew problem as an explicit API surface |

**Key insight:** Phase 19 writes almost no new logic. The derived-jar mechanism is a *composition* of five existing `kettle-tasty-emitter` primitives plus one existing `kettle-testkit` harness. The genuinely new artifacts are: `ConsumerJarOracle` (a thin `ScalaOracle` wrapper), `MetadataVersionGroundTruthTest` (a permanent measurement), the module skeleton, and the verdict document.

## Common Pitfalls

### Pitfall 1: `RuntimeBackingPass` silently no-ops when no sidecars are found
**What goes wrong:** the throwaway assembler forgets to run `Scala3TastyEmitter.writeTo` into the *same* work dir the pass then walks → 0 `.kettle-backing` sidecars found → every runtime-backed construct ships without its `apply`/accessors → the consumer typechecks fine, then throws `NoSuchMethodError` at rung-3 execution.
**How to avoid:** assert the emitter wrote ≥1 sidecar before calling `TastyAttributionPass.run`; assert `ConsumerJarOracle` *executes* and returns a concrete value (never `.compile(...).success` alone); assert `skipped.isEmpty()`.
**Warning sign:** `ConsumerJarOracle.compile` green but `invokeObjectMethod` throws.

### Pitfall 2: the `.tasty` sits at the wrong package path inside the derived jar
**What goes wrong:** `TastyAttributionPass` resolves the sibling `.class` by `tasty.resolveSibling(nameWithoutExtension + ".class")` — if the emitter wrote `Point.tasty` at the jar root but kotlinc's `Point.class` is at `kettle/sample/Point.class`, the pass creates a *new* empty `Point.class` at the root and the real one stays un-attributed.
**How to avoid:** the emitter's `createRootClassFile` callback and the exploded jar layout must agree on package paths; verify with `javap -v` that the derived jar's `kettle/sample/Point.class` carries the `TASTY` attribute.
**Warning sign:** *"It should have been loaded from `.tasty` file … This `.tasty` file is missing"* or the consumer resolving the Java-interop shape.

### Pitfall 3: the 3.3.8 leg regresses but the 3.8.4 leg passes (or vice versa)
**What goes wrong:** dotty's `ClassfileParser` TASTY-attribute handling could differ between 3.3.8 (LTS floor) and 3.8.4. v1.0's 02-01 ground truth was measured on **3.3.8 only**; `.planning/research/PITFALLS.md` cites current dotty `main` (~3.8.x).
**How to avoid:** run the full derived-jar proof + the standalone-`.tasty` check on **both** legs, sequentially (`-PscalaTestVersion=3.3.8` then `3.8.4`). A per-leg divergence is itself an ADJUST-SCOPE finding the verdict must name.

### Pitfall 4: the "older kotlinc" point can't actually be produced
**What goes wrong:** kctfork `0.13.0` supports one `kotlin-compiler-embeddable` at a time; `-PkotlinVersion` is global for the invocation; `-Xmetadata-version` may not reliably stamp `mv`.
**How to avoid:** decide the mechanism *first* (Open Q §1). Fallback: if no clean older-kotlinc path exists, the verdict documents the "older" point as *covered by the synthetic-`mv` patch in the other direction* (patch point 2's `mv` *down* to `[2,0,0]`) + a note that a real older-jar test lands in Phase 22 (EXTRACT-04). This is an acceptable narrowing.

### Pitfall 5: adding `asm` to `forbiddenModelArtifacts` breaks an unrelated resolve
**What goes wrong:** a transitive `asm` somewhere on `kettle-model`'s `testRuntimeClasspath` (e.g. via a future JUnit upgrade) trips the new tripwire.
**How to avoid:** run `./gradlew :kettle-model:checkModelPurity` immediately after the edit; today `kettle-model` resolves only `junit` + `junit-platform-launcher` (verified in `build.gradle.kts`), so it is clean — but confirm, don't assume.

### Pitfall 6: `ConsumerJarOracle` accidentally keeps the original toy jar on the classpath
**What goes wrong:** first-wins classpath resolution — if both the toy jar and the derived jar are present and the toy is first, the un-attributed `.class` files win.
**How to avoid:** `ConsumerJarOracle` puts **only** the derived jar on the Kotlin classpath. Add an assertion/negative-control: with the toy jar *also* present and first, the consumer resolves the Java shape (proves substitution matters).

### Pitfall 7: the verdict isn't concrete enough for Phase 20
**What goes wrong:** `19-SPIKE-VERDICT.md` says "GO" without the field-walk table / source-of-truth matrix / classfile audit filled in → Phase 20's planner has to re-measure.
**How to avoid:** mirror `11-ROW-27-VERDICT.md`'s discipline — every claim has measured evidence attached, every audit is a completed table, and there's an explicit "What Phase 20 must do" section.

## Code Examples

### Extract `@Metadata` from `.class` bytes and read it leniently (official kotlinlang recipe)
```kotlin
// Source: https://kotlinlang.org/docs/metadata-jvm.html  (Context7 /websites/kotlinlang)
import kotlin.metadata.jvm.*
import kotlin.metadata.*
import org.objectweb.asm.tree.*
import org.objectweb.asm.ClassReader

fun ClassNode.readMetadataLenient(): KotlinClassMetadata? {
    val ann = (visibleAnnotations ?: emptyList())
        .firstOrNull { it.desc == "Lkotlin/Metadata;" } ?: return null   // no @Metadata → stripped / not Kotlin
    fun <T> v(key: String): T? {
        val vs = ann.values ?: return null
        for (i in 0 until vs.size / 2) if (vs[i * 2] == key) @Suppress("UNCHECKED_CAST") return vs[i * 2 + 1] as T?
        return null
    }
    val metadata = Metadata(
        kind = v<Int>("k"),
        metadataVersion = v<List<Int>>("mv")?.toIntArray(),
        data1 = v<List<String>>("d1")?.toTypedArray(),
        data2 = v<List<String>>("d2")?.toTypedArray(),
        extraString = v<String>("xs"),
        packageName = v<String>("pn"),
        extraInt = v<Int>("xi"),
    )
    return KotlinClassMetadata.readLenient(metadata)   // reads even newer-compiler metadata; never write() it back
}

fun classNodeOf(bytes: ByteArray): ClassNode =
    ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }
```

### Synthesize a "too-new" `@Metadata` by patching the `mv` array (for `MetadataVersionGroundTruthTest`)
```kotlin
// Rewrite the @Metadata annotation's mv value in-place, then ClassWriter the node back to bytes.
fun patchMetadataVersion(classBytes: ByteArray, newMv: List<Int>): ByteArray {
    val node = classNodeOf(classBytes)
    val ann = node.visibleAnnotations.first { it.desc == "Lkotlin/Metadata;" }
    val vs = ann.values
    for (i in 0 until vs.size / 2) if (vs[i * 2] == "mv") vs[i * 2 + 1] = newMv
    val cw = org.objectweb.asm.ClassWriter(0)
    node.accept(cw)
    return cw.toByteArray()
}
// too-new:  patchMetadataVersion(pinnedBytes, listOf(99, 0, 0))
// stripped: remove the "Lkotlin/Metadata;" entry from node.visibleAnnotations, then ClassWriter back
```

### The reader ceiling
```kotlin
// Source: https://kotlinlang.org/docs/metadata-jvm.html
// readStrict()  — formats up to  JvmMetadataVersion.LATEST_STABLE_SUPPORTED + 1 ; use only to modify+write().
// readLenient() — reads beyond that, dropping unknown proto fields silently ; cannot write() back.
val ceiling = kotlin.metadata.jvm.JvmMetadataVersion.LATEST_STABLE_SUPPORTED   // measure the concrete value for 2.4.0; pin next to kettleKotlinVersion
```

### Derived-jar assembly (throwaway helper — the shape, not a production class)
```kotlin
// Source: composition of kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/*
//         + kettle-mapper KotlinToScala3Mapper + kettle-emitter Scala3TastyEmitter (all UNCHANGED)
fun assembleDerivedJar(plainToyJar: Path, handBuiltModule: KModule, outJar: Path): TastyAttributionPass.Report {
    val work = Files.createTempDirectory("kettle-derived")
    val mapped = KotlinToScala3Mapper().map(handBuiltModule)
    Scala3TastyEmitter().writeTo(mapped.unit, work) { internalName -> /* createRootClassFile */ }
    unzipInto(plainToyJar, work)                       // copy-first: never touch the resolved artifact
    val report = TastyAttributionPass.run(work)        // RuntimeBackingPass then TASTY attribution — UNCHANGED
    zipFrom(work, outJar)
    return report                                      // report.runtimeBacking.skipped  →  ConsumerJarOracle.skipped
}
```

### `ScalaOracle` compile+execute contract (what `ConsumerJarOracle` wraps)
```kotlin
// Source: kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt
val res = ScalaOracle.compile(
    sources = mapOf("Consumer.scala" to consumerSrc),
    outDir = out,
    extraClasspath = listOf(derivedJar),     // ONLY the derived jar — substitution, not fronting
    options = listOf("-Werror"),
)
check(res.success) { res.output }
val value = ScalaOracle.invokeObjectMethod(listOf(out, derivedJar), "kettle.consumer.Consumer", "run")
```

## State of the Art

| Old framing | Current framing | Why |
|-------------|-----------------|-----|
| PROJECT.md: delivery is "a Scala 3 compiler plugin **or** a pre-compile step" | **Build-tool pre-step only** (Gradle artifact transform). A scalac `PluginPhase` runs after the classpath is fixed + dependency symbols loaded — it physically cannot inject the Kotlin dep's TASTY. | `.planning/research/PITFALLS.md` §1, `STACK.md` §rejected; the verdict must **restate this with the measured derived-jar proof attached** |
| "reuse `kettle-tasty-emitter` unchanged" | reuse the **pickler + runtime-backing cores** unchanged; the two orchestrator passes (`RuntimeBackingPass`, `TastyAttributionPass`) get new consumer-side **callers** (first-pass: no internal changes) | `.planning/research/SUMMARY.md` correction; Audit 3 confirms/refines |
| `org.jetbrains.kotlinx:kotlinx-metadata-jvm` (package `kotlinx.metadata`) | `org.jetbrains.kotlin:kotlin-metadata-jvm` (package `kotlin.metadata`), renamed + stabilised at Kotlin 2.0 | never use the old artifact for new code |
| `KotlinClassMetadata.read(header)` (single entry) | `readStrict(...)` (modify+write, ceiling `LATEST_STABLE_SUPPORTED + 1`) vs `readLenient(...)` (read-only, reads beyond, drops unknowns) | the API now hands you the version-skew decision explicitly — Blocker B is "pick `readLenient` + a diagnostic" |
| v1.1 "fast-leg-only" speed lever | **both legs at every v1.2 phase close** | the derived-jar mechanism is new surface where malformed TASTY can hide (`.planning/STATE.md` v1.2 re-evaluation) |

**Deprecated/outdated for this phase:** the `kettle-consumer` / `kettle-consumer-gradle-plugin` modules named in `.planning/research/ARCHITECTURE.md` — those are Phase 21/23, NOT Phase 19. Phase 19 scaffolds only `kettle-metadata-frontend` (skeleton, no logic) + `ConsumerJarOracle` (in `kettle-testkit`).

## Open Questions

1. **Which older kotlinc for the version-skew matrix's "older" point?**
   - What we know: target a 2.0.x-era metadata version; `kettle-metadata-jvm 2.4.0` reads it cleanly (backward compat is the easy direction). kctfork `0.13.0` supports one compiler at a time; `-PkotlinVersion` is global.
   - What's unclear: the cleanest mechanism — (a) a dedicated `Configuration` resolving `kotlin-compiler-embeddable:2.0.21` + `JavaExec` on `K2JVMCompiler`, (b) a checked-in prebuilt toy jar, (c) `kotlinc -Xmetadata-version=2.0.0` on the pinned compiler (unverified it stamps `mv`), (d) patch the pinned toy's `mv` *down* to `[2,0,0]` with the same ASM helper used for "too-new".
   - Recommendation: try (c), fall back to (d) with a verdict note that a real older-*jar* test lands in Phase 22 (EXTRACT-04). Don't let this block the spike.

2. **Does `RuntimeBackingPass` / `TastyAttributionPass` truly work unchanged over an exploded published jar?**
   - What we know: they resolve `rootInternalName` relative to the dir handed in; copy-first is satisfied by exploding into a Kettle-owned work dir; the emitter writes sidecars into that dir.
   - What's unclear: MRJAR entries (`META-INF/versions/N/`), a `module-info.class`, signed-jar `META-INF/*.SF` — the toy has none of these, so the spike won't hit them, but the verdict should note they're deferred to Phase 22 (DJAR-04).
   - Recommendation: measure with the toy; the verdict's Audit-3 row for these two files says "reusable as-is for a clean jar; MRJAR/signed/module-info hygiene is Phase 22."

3. **`asm-tree` — needed or not?**
   - What we know: the official kotlinlang `@Metadata`-extraction recipe uses `ClassNode`/`AnnotationNode`; `.planning/research/STACK.md` argued the core visitor API suffices.
   - What's unclear: whether reading/patching the `mv` array via the raw visitor API is clean enough to avoid the dep.
   - Recommendation: the spike's `MetadataVersionGroundTruthTest` is the natural place to settle it. Adding `asm-tree` (same pin) is trivial; lean toward adding it.

4. **Standalone-`.tasty` mode on 3.8.4 — any new flag?**
   - What we know: research (dotty `main`) says no resolution mode exists; `-from-tasty` is a compile mode.
   - What's unclear: whether 3.8.4 added anything since the research snapshot.
   - Recommendation: `scalac -help` / `-Y` dump on the 3.8.4 oracle + the bare-`.tasty`-ignored negative control. If a mode *does* exist, that's a GO-with-a-bonus finding, not a blocker.

## Validation Architecture

> `.planning/config.json` → `workflow.nyquist_validation: true` — this section is included.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter` `5.14.4`, `libs.junit.jupiter`) + `junit-platform-launcher` `1.14.4` |
| Config file | none — per-module `tasks.test { useJUnitPlatform() }` in each `build.gradle.kts` (`kettle-metadata-frontend/build.gradle.kts` adds the same block, Wave 0) |
| Quick run command | `./gradlew :kettle-metadata-frontend:test` · `./gradlew :kettle-testkit:test -PscalaTestVersion=3.8.4` |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (strictly sequential — concurrent-Gradle-build hazard) |
| Rung-3 oracle | `ScalaOracle` (existing) → wrapped by `ConsumerJarOracle` (Wave 0). Matrix leg via `-PscalaTestVersion`; classpath/version injected as `-Dkettle.scalaOracle.classpath` / `.version` by the `scalaOracle` `Configuration`. |

### Phase Requirements → Test Map
CSPIKE-01 is a **verdict**, not runtime behaviour — its "tests" are the measurements that back the verdict. All leg-dimensioned rows run on **both** 3.3.8 and 3.8.4.

| Sub-deliverable | Behaviour measured | Test type | Automated command | File Exists? |
|-----------------|--------------------|-----------|-------------------|--------------|
| CSPIKE-01(a) | hand-built derived jar resolves + a `-Werror` Scala 3 consumer **executes** a concrete value against it | rung-3 acceptance, both legs | `./gradlew :kettle-testkit:test --tests '*ConsumerJarProofTest' -PscalaTestVersion=3.3.8` (+`3.8.4`) | ❌ Wave 0 — `ConsumerJarProofTest` (spike test source set) + `ConsumerJarOracle` (`kettle-testkit/src/main`) + throwaway assembler |
| CSPIKE-01(a) | mismatched TASTY UUID → the loud dotty error | negative control | same test class, a `@Test` asserting the error string | ❌ Wave 0 |
| CSPIKE-01(a) | 3.8.4 has no standalone-`.tasty` classpath mode (bare `.tasty` ignored) | negative control | same test class, 3.8.4 only | ❌ Wave 0 |
| CSPIKE-01(a) | `attribution.runtimeBacking.skipped` is empty for the toy | acceptance assertion | `assertTrue(oracle.skipped.isEmpty())` inside `ConsumerJarProofTest` | ❌ Wave 0 |
| CSPIKE-01(b) | `readLenient` on older / pinned / synthetic-too-new `mv` + `@Metadata`-stripped class → one diagnostic on too-new, located refusal on stripped, never abort | permanent ground-truth (ships, CI) | `./gradlew :kettle-metadata-frontend:test --tests '*MetadataVersionGroundTruthTest'` | ❌ Wave 0 — `MetadataVersionGroundTruthTest` + toy metadata fixtures |
| CSPIKE-01(c/d/e) | the three audit tables | paper deliverable | n/a — reviewed as `19-SPIKE-VERDICT.md` content | ❌ Wave 0 (the doc) |
| module topology | `kettle-metadata-frontend` resolves no compiler/Scala artifact | mechanical guard | `./gradlew :kettle-metadata-frontend:checkFrontendPurity` | ❌ Wave 0 |
| module topology | `kettle-model` still resolves nothing on the extended denylist | mechanical guard | `./gradlew :kettle-model:checkModelPurity` | ✅ exists — denylist extended Wave 0 |
| fixture hygiene | the toy fixture build has no `dev.kettle` | grep assertion | a `@Test` grepping the fixture `build.gradle.kts` / build output | ❌ Wave 0 |
| regression | nothing in the shipped pipeline moved (0 `src/main` changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`) | full gate + `git status --porcelain -- '*/src/main/*'` | `./gradlew build --continue` both legs | ✅ existing suites |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test -PscalaTestVersion=3.8.4` + the relevant `check*Purity` task.
- **Per plan close:** full `./gradlew build --continue` on **both** legs (3.3.8 then 3.8.4, sequential); `git status --porcelain -- '*/src/main/*'` empty for the three frozen modules.
- **Phase gate (closing plan):** both-legs full gate green; `ConsumerJarProofTest` + `MetadataVersionGroundTruthTest` re-run `--rerun` green on both legs; `19-SPIKE-VERDICT.md` complete; `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` hand-verified before commit.

### Wave 0 Gaps
- [ ] `kettle-metadata-frontend/build.gradle.kts` — three deps, `useJUnitPlatform()`, `checkFrontendPurity` wired to `check`; `settings.gradle.kts` `include`
- [ ] `gradle/libs.versions.toml` — `kotlinMetadataJvm = "2.4.0"` + `kotlin-metadata-jvm` alias (+ `asm-tree` alias iff needed)
- [ ] `kettle-model/build.gradle.kts` — `"kotlin-metadata"` + `"asm"` appended to `forbiddenModelArtifacts`
- [ ] `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ConsumerJarOracle.kt` — the rung-3 harness (wraps `ScalaOracle`, exposes `skipped`)
- [ ] Toy fixture: `Point(val x: Int, val y: Int)` + `Box<T>(val value: T)` in a plain-kotlinc source set under `kettle-testkit` test fixtures, grep-asserted `dev.kettle`-free
- [ ] `kettle-testkit` (or `kettle-metadata-frontend`) spike test source set — throwaway derived-jar assembler + `ConsumerJarProofTest`
- [ ] `kettle-metadata-frontend/src/test/.../MetadataVersionGroundTruthTest.kt` + the older/pinned/too-new/stripped metadata fixtures + the older-kotlinc mechanism (Open Q §1)
- [ ] `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`
- [ ] Reader-ceiling constant (a named `const val` next to `kettleKotlinVersion` usage, or in `kettle-metadata-frontend`)

## Sources

### Primary (HIGH confidence)
- **Kettle source, read in full 2026-09-04:**
  - `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` — `CompanionClassWriter.kt` (TASTY/Scala attribute format), `TastyAttributionPass.kt` (`uuidOf`, `run`, RuntimeBackingPass-then-attribution ordering), `RuntimeBackingPass.kt` (sidecar-driven, in-place `Files.write`, the 7 `RuntimeBackingKind` branches), `ClassFileEditor.kt` (`augment`/`moduleClass`/`addPermittedSubclass`, `NonLoadingClassWriter`), `RuntimeBackingSpec.kt` (head — `RuntimeBackingKind` enum, `SIDECAR_EXTENSION`, `FORMAT_HEADER`), `TastyAttributionMain.kt` (CLI shape)
  - `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` (isolated `URLClassLoader`, `compile`/`invokeObjectMethod`, the system-property/matrix-leg wiring), `ScalaFixtures.kt` + `ConsumerFixtures.kt` (fixture-source pattern)
  - `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (every `K*` data class + field + `init{}` invariant; `KSourceLocation.UNKNOWN` is the default)
  - `kettle-model/build.gradle.kts` (`checkModelPurity` / `forbiddenModelArtifacts` — the `checkFrontendPurity` template), `kettle-testkit/build.gradle.kts` + `kettle-tasty-emitter/build.gradle.kts` (the `scalaOracle` `Configuration` pattern), `settings.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties` (VERSCFG-01/02, `kettleKotlinVersion=2.4.0`, kctfork ceiling note)
- **Context7 `/websites/kotlinlang`** (`https://kotlinlang.org/docs/metadata-jvm.html`) — `KotlinClassMetadata.readStrict` vs `readLenient` (ceiling `LATEST_STABLE_SUPPORTED + 1` for strict; lenient reads beyond, no `write()` back), `@Metadata` extraction from bytecode via ASM `ClassNode`/`AnnotationNode` (the `k`/`mv`/`d1`/`d2`/`xs`/`pn`/`xi` field names), `JvmMetadataVersion.LATEST_STABLE_SUPPORTED`, `Metadata(...)` synthesis
- `.planning/research/` — `SUMMARY.md` (Blocker A/B statements, the "reuse cores; passes need callers" correction, delivery = pre-step not plugin), `PITFALLS.md` §Blocker A (dotty `ClassfileParser` `.class`↔`.tasty` pairing, no standalone mode), §Blocker B (metadata skew), §1-3/5/9/12, `ARCHITECTURE.md` Q2 (the `IrModuleExtractor` fact inventory / `KmClass`→`KClassDecl` map, file:line-cited), Q5 (module graph), `STACK.md` ("the crux" `KmClass`-surface table, `kotlin-metadata-jvm 2.4.0` compiler-free positioning, `asm 9.10.1` reuse), `FEATURES.md` (~31/35 construct reachability, the one NOT-RECOVERABLE item = source positions)
- `.planning/milestones/v1.1-phases/11-retroactive-formalization-row-27-spike/` — `11-CONTEXT.md` + `11-ROW-27-VERDICT.md` (the spike format + discipline to mirror: measurement + throwaway prototype + written verdict, "no-go is acceptable", spike plan ticks no requirement ID)
- `.planning/REQUIREMENTS.md` (CSPIKE-01 sub-deliverables a-e; v1.2 cross-cutting rung-3 / both-legs rules), `.planning/STATE.md` (v1.2 cross-cutting rules, `gsd-tools` corruption + concurrent-build hazard, Phase 11 spike precedent)

### Secondary (MEDIUM confidence)
- dotty `compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala` (`main` branch, cited in `.planning/research/PITFALLS.md`) — the `TASTY` attribute scan / `hasSiblingTasty` / "should have been loaded from `.tasty`" error / no standalone-`.tasty` path. **Re-confirm on the 3.8.4 leg in the spike** (research snapshot ~3.8.x `main`; 3.3.8 unverified since v1.0's 02-01).
- `kotlin-metadata-jvm` behaviour on a genuinely-too-new jar (exact number of diagnostics, exact throw conditions of `readLenient`) — **the reason `MetadataVersionGroundTruthTest` exists**; do not trust the doc, pin the observed behaviour.

### Tertiary (LOW confidence — measure in the spike)
- Whether `RuntimeBackingPass` / `TastyAttributionPass` need any adaptation for an exploded-published-jar work dir (first-pass: no; Audit 3 confirms)
- The concrete value of `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` for `kotlin-metadata-jvm 2.4.0`
- The "older kotlinc" production mechanism (Open Q §1)
- Whether `asm-tree` is required (Open Q §3)

## Metadata

**Confidence breakdown:**
- Derived-jar mechanism (Blocker A): **HIGH** — every primitive already exists and is measured against real scalac; the spike is composition + a both-legs proof.
- Metadata version-skew (Blocker B): **HIGH** on the API, **MEDIUM** on exact too-new behaviour (that's what the permanent test pins).
- `KotlinDecls.kt` field walk: **MEDIUM-HIGH** — ~90% resolved against the API in prior research; a handful of "measure first" probes remain.
- Module topology / `checkFrontendPurity`: **HIGH** — direct mirror of the shipped `checkModelPurity`.
- `classfile/` audit: **MEDIUM-HIGH** — first-pass verdicts are confident (`b→b` cores are pure by construction); the two FS passes need the spike's actual run to confirm "reusable as-is."

**Research date:** 2026-09-04
**Valid until:** ~2026-10-04 for the Kettle-internal findings (stable codebase); ~2026-09-18 for the `kotlin-metadata-jvm` / dotty external facts (re-confirm if the spike slips or a Kotlin/Scala pin bumps).
