# Architecture Research — v3.0 TASTy Generation

**Domain:** Kotlin-to-Scala 3 code generator — replace Scala source emission with direct TASTy + classfile bytecode generation
**Researched:** 2026-05-04
**Confidence:**
- HIGH for existing-pipeline integration points (direct source inspection of `GeneratorMain.scala`, `CompileTestHarness.scala`, `WrapperGenerator.scala`, `InlineDecompiler.scala`, `Model.scala`, `build.sbt` — line refs cited inline)
- HIGH for "no public TASTy-writer library exists" (verified across docs.scala-lang.org, scalacenter/tasty-query, scalacenter/tasty-mima, scala3 repo — all read-only or compiler-internal)
- MEDIUM for the **synthesize-source-then-typecheck** approach being the lowest-risk driver (it's the path Dotty itself uses; Driver class is public API; CompileTestHarness already uses it — but emitting `.tasty` from a Driver run requires a non-default flag and capturing the pickled bytes from the backend, which is a Phase-0 spike)
- LOW (EXPERIMENTAL) for bypassing the typer and feeding hand-built `tpd` trees into a partial pipeline run — `dotty.tools.dotc.transform.Pickler` is internal, tightly coupled to phase ordering and `Context`, and not designed for external invocation

---

## Top-Line Findings

1. **There is NO standalone "TASTy writer" library.** Every readable artifact in the ecosystem (`tasty-query`, `tasty-mima`, `scala3-tasty-inspector`) is **read-only**. `dotty.tools.dotc.core.tasty.{TastyPickler, TreePickler, PositionPickler}` exist but are compiler-internal — they require an active dotc `Context`, a `ClassSymbol` rooted in dotc's symbol table, and run inside a specific phase. Per WebFetch of `compiler/src/dotty/tools/dotc/transform/Pickler.scala`: *"This implementation is tightly coupled to the dotc compiler context. … No public API exists for standalone library usage."* This is the single most important finding for v3.0 architecture.

2. **The realistic v3.0 driver is the existing Dotty `Driver` class — but invoked twice per run (or once with output capture).** Same component already used by `CompileTestHarness.scala:80,186,253,313`. To produce `.tasty` + `.class` we feed source strings (or scalameta-rendered Scala 3 source) through `Driver.process(...)` with `-d <outDir>`; Dotty writes both the classfile AND the `.tasty` file to `<outDir>/<package>/<ClassName>.{class,tasty}` automatically (TASTy is part of every Scala 3 compile by default — there is no opt-in needed). **This means "TASTy direct-emission" in v3.0 = "we already have it, but we're throwing the .class/.tasty away and only consuming the source."** The architectural change is **stop discarding the compiler output**, not "build TASTy from scratch."

3. **The current legacy pipeline already runs the Scala 3 compiler in-process (CompileTestHarness).** Look at `CompileTestHarness.scala:75-80` — it invokes `new Driver().process(args, reporter, null)` with `-d tmpOutDir`. The output dir gets `.class` + `.tasty` files **today**, then they're discarded (deleted in `finally` block at line 366-369). v3.0 architecture is fundamentally: **keep that output, route it to sbt's `classDirectory`, drop sbt's source-compile pass for those files.** This is dramatically simpler than building a TASTy emitter from scratch.

4. **The shared `Model.scala` layer (KotlinExtensionFunction / KmType / InlineClassInfo / KotlinTypeParam) is correctly factored for both paths today.** It is purely descriptive — a Kotlin-side facts model. It is consumed by `CodeGenerator` (source emission) and `WrapperGenerator` (source emission for opaque types) without any source-specific contamination. The TASTy path can reuse Model.scala unmodified. **No shared-model refactor is needed.**

5. **The `BodyPattern` enum (InlineDecompiler.scala:27-56) is also shared-clean.** Each variant (Delegation, InvokeThenReturnSelf, ConditionalSelf, Constructor, FieldAccess, ChainedCall, ComparisonConditional) is a structural description. The current `generateBody` (line 95-105) maps each variant to a `scala.meta.Term`. The TASTy path needs an analogous `bodyPatternToTpd` (returns `dotty.tools.dotc.ast.tpd.Tree`). **Not shared but structurally parallel** — same number of cases, same descriptions, different output AST.

6. **The compile-test harness CAN be repurposed essentially unchanged.** Current responsibilities: (a) compile generated source, (b) detect failing defs, (c) strip them from output. The TASTy path inverts this: (a) compile is the **emission**, not the validation; (b) detection is the same `Diagnostic` mechanism; (c) "stripping" becomes "don't include this def in the next compile run." Architecturally: legacy harness is "compile then strip text"; TASTy path is "build source candidate set, compile, retry without failing defs, persist .class/.tasty." Same Driver invocation, different post-processing.

7. **Module split should be SAME-MODULE with package marker, not separate sbt sub-module.** Reasoning detailed below — short version: the two paths share `Model`, `MetadataReader`, `TypeMapper`, `BytecodeVerifier`, `InlineDecompiler` (all stable v2.x infrastructure). A separate sub-module forces either duplication or a third "shared" sub-module with downstream classpath complexity. The marginal benefit (clean deprecation surface) does not justify the structural cost given the v3.0 goal is "TASTy is primary, source is fallback" — not "delete source path."

---

## Existing System (post-v2.6 ship state — verified by direct source read)

### Pipeline (ASCII)

```
                           ┌──────────────────────────────┐
                           │  example/build.sbt           │
                           │  generateKotlinExtensions    │  build.sbt:74,94-132
                           │  Compile / sourceGenerators  │
                           └──────────────┬───────────────┘
                                          │ Fork.java + 5 jar paths
                                          ▼
┌─────────────────────────────────────────────────────────────────┐
│  GeneratorMain.main(args)                  GeneratorMain.scala  │
│  ┌──────────────────────────────────────────────────────────┐   │
│  │ 1. Cache check (sha256 of jar paths × mtimes × sizes)    │   │  :19-25
│  │ 2. MetadataReader.scanJarFull(jar) × N                   │   │  :30-37
│  │    → ScanResult(functions, properties,                   │   │
│  │                 topLevelFunctions, inlineClasses)        │   │
│  │ 3. TypeMapper.registerInlineClasses(...)                 │   │  :44-48
│  │    BytecodeVerifier.registerInlineClasses(...)           │   │
│  │ 4. WrapperGenerator.generate(inlineClasses, implMethods) │   │  :73-76
│  │    → WrapperResult(wrapperFiles, conflictingProxies, …)  │   │
│  │ 5. BytecodeVerifier.collectStaticMethods(jar) × N        │   │  :81-89
│  │ 6. InlineDecompiler.decompileJar(jar) × N                │   │  :92-103
│  │    → Map[(class,name,paramCount), BodyPattern]           │   │
│  │ 7. BytecodeVerifier.verify(extensions, statics)          │   │  :106-110
│  │ 8. CodeGenerator.generateFilesFull(verified, …)          │   │  :171-180
│  │    → GenerationResult(files: Map[String,String], skips)  │   │
│  │ 9. CompileTestHarness.validate{,WithWrappers}(...)       │   │  :184-198
│  │    → CompileTestResult(cleanedFiles, failures, warning)  │   │
│  │10. Write .scala files to outputDir                       │   │  :200-201
│  │11. DataClassGenerator + SealedClassGenerator             │   │  :222-243
│  │12. Relay file generation × 2                             │   │  :249-270
│  │13. kotlin_interop_all.scala (re-export aggregator)       │   │  :273-293
│  │14. Skip report + cache write                             │   │  :295-301
│  └──────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                                          │ writes .scala files
                                          ▼
                           ┌──────────────────────────────┐
                           │  example/Compile run         │
                           │  sbt sees src_managed/*.scala│
                           │  → compiles to .class+.tasty │
                           └──────────────────────────────┘
```

### Component Roles & TASTy-Path Reuse Posture

| Component | LOC | Current role | v3.0 TASTy posture | Reusable? |
|-----------|-----|--------------|---------------------|-----------|
| `Model.scala` | 97 | Pure data model (KotlinExtensionFunction / KmType / InlineClassInfo / KotlinTypeParam) | No change | YES, verbatim |
| `MetadataReader.scala` | 407 | Reads Kotlin `@Metadata` via kotlin-metadata-jvm | No change | YES, verbatim |
| `TypeMapper.scala` | 215 | Kotlin → Scala type mapping (returns `String`, e.g. `"java.util.List[Int]"`) | **Needs companion** that returns `dotty.tools.dotc.core.Types.Type` (or returns `String` parseable to Type via Driver) | EXTENDED |
| `BytecodeVerifier.scala` | 282 | ASM-based JVM signature verification | No change | YES, verbatim |
| `InlineDecompiler.scala` | 563 | Bytecode → BodyPattern (7 cases) + `generateBody` returns `Term` | **`generateBody` needs TASTy sibling** that returns `tpd.Tree`. Decompiler logic itself unchanged. | EXTENDED |
| `WrapperGenerator.scala` | 795 | Renders Scala source for opaque types + relay objects | **Two options**: (a) keep emitting source for wrappers (compile-test produces .tasty); (b) rebuild as tpd. **Recommend (a)** — see Q2 below. | REUSED via legacy path |
| `CodeGenerator.scala` | 1636 | Renders Scala source for extension methods | **Stays as legacy fallback**; TASTy path bypasses entirely | LEGACY (preserved) |
| `CompileTestHarness.scala` | 601 | Compiles emitted source, strips failing defs | **Becomes the emitter**: same Driver.process(), but its output is the deliverable | TRANSFORMED |
| `DataClassGenerator.scala` | 271 | Source emission for data class extractors | Same as CodeGenerator — legacy fallback | LEGACY |
| `SealedClassGenerator.scala` | 343 | Source emission for sealed class mirrors | Same — legacy fallback | LEGACY |
| `SkipReason.scala` | 125 | Skip taxonomy (avoidable / inherent) | **Add TastyEmissionFailed** SkipReason (parallel to `CompileTestFailure`) | EXTENDED (1-line) |

### Key Invariants (carry forward from v2.x — must hold in v3.0)

1. **0 compile errors invariant** (PROJECT.md line 9, all v2.x KSAs). Any def the TASTy path emits MUST compile with the user's Scala 3 compiler. The driver-based emission satisfies this trivially: if Dotty wrote the .tasty/.class, it compiles.
2. **`avoidable == 0` across 5 production jars** (v2.5 milestone gate). New skip categories (e.g. `TastyEmissionFailed`) must be classified avoidable or inherent up front; bulk avoidable additions break gate.
3. **`parallelExecution := true` deterministic** (Phase 20). The TASTy path must not introduce shared mutable state. Existing `WrapperResult/GenerationResult/VerificationResult` already carry per-invocation state — pattern works for new components.
4. **Legacy hard constraints unchanged** (PROJECT.md line 138): never add ULongProgression/UIntProgression to `unsupportedReceiverTypes`; OverloadConflict (28) stays inherent.

---

## Q1: Module Structure — Recommendation: Same-Module + Package Marker

### Trade-offs Compared

| Approach | Build complexity | Coupling risk | Deprecation surface | Effort |
|----------|-----------------|---------------|---------------------|--------|
| **A. Same module, `kotlininterop.legacy.*` package** | Lowest — no sbt config change | LOW — package boundary + scalafmt rule + 1 lint check | Implicit (path) | Half-day |
| B. New `legacy-source` sub-module | High — new sbt project, new publish artifact, dependency reshape on Model/MetadataReader/TypeMapper/InlineDecompiler (must move to a third "shared" module or duplicate) | LOW — physical separation | Explicit (artifact removable) | 2-3 days, plus impact on `plugin/assembly` and `Compile/packageBin := assembly.value` (build.sbt:16) |
| C. Marker comments only, files stay co-located | Lowest | HIGH — accidental cross-import | None | Hours |

### Recommendation: **A (same module + package marker)**

**Rationale:**

1. **The shared layer is large and stable.** Model (97 LOC), MetadataReader (407), TypeMapper (215), BytecodeVerifier (282), InlineDecompiler (563), SkipReason (125) — total **1689 LOC** that must be reachable from BOTH paths. Option B requires either (a) moving these to a third module (`plugin-shared` or similar), forcing 2 new project declarations and renumbering downstream `dependsOn`; or (b) cyclic-dependency-prone duplication. Neither is justified by the marginal isolation gain.

2. **The legacy CodeGenerator/WrapperGenerator/DataClassGenerator/SealedClassGenerator (3045 LOC) genuinely depend on the shared layer's stable API.** Splitting them out exports the shared layer as a public API surface, which raises maintenance posture (semver constraints, internal-vs-public marking) for zero ecosystem benefit (kettle is not a published-as-libraries-from-multiple-modules project per `build.sbt:16` — plugin is published as a single fat jar).

3. **The `Compile / packageBin := assembly.value` (build.sbt:16) is a single-jar contract.** Splitting the module forces either: (i) updating sbt-assembly to merge multiple modules' classes into one fat jar (manageable but adds a settings layer); or (ii) shipping two jars — which breaks the existing sbt-plugin consumer pattern (`crossPaths := false` line 13) and would force coordinated version bumps.

4. **Deprecation pressure is non-existent in v3.0.** Per STATE.md line 39: *"Existing CodeGenerator + CompileTestHarness moved to legacy module, kept reusable for fallback / Java interop / dual-emit."* The legacy path STAYS reachable — there is no removal milestone planned. Option B's primary benefit (clean removal) is therefore unrealized.

5. **Package marker is automatable.** A simple test (`src/test/scala/.../NoLegacyImportsFromTastyTest.scala`) can scan the `kotlininterop.tasty.*` package source files and assert no `import kotlininterop.legacy.*` lines exist (other than explicit fallback bridges). This catches accidental coupling at CI time without sbt-level boundary cost.

### Concrete Layout

```
plugin/src/main/scala/kotlininterop/
  // Shared model + readers (UNCHANGED)
  Model.scala
  MetadataReader.scala
  TypeMapper.scala            ← extended in v3.0 with toDottyType companion
  BytecodeVerifier.scala
  InlineDecompiler.scala      ← extended in v3.0 with bodyPatternToTpd
  SkipReason.scala            ← +1 case TastyEmissionFailed

  GeneratorMain.scala         ← orchestrator extended to invoke both paths

  // ── Legacy source-emission path (preserved, marked) ──
  legacy/
    CodeGenerator.scala       ← was kotlininterop.CodeGenerator; package change only
    WrapperGenerator.scala
    DataClassGenerator.scala
    SealedClassGenerator.scala
    CompileTestHarness.scala  ← legacy-path validation harness

  // ── New TASTy direct-emission path ──
  tasty/
    TastyEmitter.scala        ← entry point; takes verified extensions, returns Map[String, EmittedArtifact]
    DottyTreeBuilder.scala    ← KotlinExtensionFunction → tpd.DefDef tree synthesis
    DottyTypeMapper.scala     ← KotlinType → tpd.Type (or via Driver re-typing)
    DriverEmissionHarness.scala  ← Wraps Driver.process for emission (vs. validation)
    EmittedArtifact.scala     ← case class for (relativePath, classfileBytes, tastyBytes)
```

**Migration impact:** ~10 file moves (legacy/), 4 new files (tasty/), one package edit per legacy file (`package kotlininterop` → `package kotlininterop.legacy`), import updates in the test suite. **No file-content rewrites** for the legacy path — pure relocation.

---

## Q2: New TASTy Emitter Shape — Recommendation: Synthesize-Source + Driver

### Options Evaluated

| Option | Description | Risk | Effort |
|--------|-------------|------|--------|
| **2.1** Synthesize Scala 3 source via scalameta → Driver compiles → capture .class + .tasty | Same as legacy, but **don't discard the compiler output** | LOW | LOW (mostly code already present in CompileTestHarness) |
| 2.2 Hand-build `tpd.Tree`s + invoke a partial Dotty pipeline (skip parsing/typing) | Bypass typer; feed pre-typed trees to `Pickler` phase | EXPERIMENTAL | HIGH (dotc-internal API; phase ordering coupling) |
| 2.3 Hand-build TASTy bytes directly (custom serializer using `dotty.tools.tasty.TastyFormat` constants) | Skip dotc entirely | EXPERIMENTAL | VERY HIGH (binary format spec churn; no upstream API guarantee) |
| 2.4 Use `tasty-query` writer side | Doesn't exist — tasty-query is read-only (verified) | N/A | N/A |

### Recommendation: **Option 2.1 — Synthesize source, Driver compiles, capture output**

**Rationale (HIGH confidence, sources cited):**

1. **No public TASTy-writer API exists.** Per WebFetch of `compiler/src/dotty/tools/dotc/transform/Pickler.scala` and the Scala docs guide on TASTy: TastyPickler is internal; tasty-query is read-only; tasty-mima is compatibility-checking-only. Building a custom serializer (Option 2.3) means depending on the internal binary format constants in `dotty.tools.tasty.TastyFormat` and tracking version drift across every Scala 3 minor release. Per the Scala 2026-02-20 announcement, the TASTy reader is no longer supported for Scala 3.8+ → custom writer would be a perpetual maintenance liability.

2. **The Dotty Driver IS already public API.** It has a 5+ year track record in tooling (sbt-zinc, Metals, scalafix, Bloop, sbt's own incremental compiler, and **kettle's own CompileTestHarness**). Per Scala docs (`docs.scala-lang.org/scala3/guides/tasty-overview.html`): the standard compilation flow is *Source → TASTy → Class*. By feeding source through Driver, kettle gets standards-compliant TASTy + classfiles **for free**, with version compatibility maintained by the Scala 3 team.

3. **The cost delta from "compile-test then discard" to "compile-emit and persist" is marginal.** CompileTestHarness already runs `new Driver().process(args, reporter, null)` with `-d tmpOutDir` (line 75-80). The output dir already contains `.tasty + .class` per package. Currently the temp dir is `deleteDirRecursive` at line 366-369. **Architecturally, v3.0 is: (a) move the output dir from temp to a real path; (b) copy/rename to sbt's `classDirectory`; (c) drop the source-compilation step in the downstream consumer.** That's it. The "TASTy generation" phrasing in PROJECT.md is technically accurate but obscures that the mechanism is already in place.

4. **Hand-building tpd trees (Option 2.2) is technically possible BUT decomposes to "synthesize untpd → run typer → call Pickler manually."** The typer is the hard part; once you've gone through the typer, you have a fully-typed CompilationUnit and can let Dotty run its standard backend, which IS Option 2.1. Skipping the typer requires hand-resolving every symbol against the user's classpath — i.e. reimplementing typing in kettle-domain logic. This is a large effort with real parity risk against the legacy source-compile path.

### Architecture (Option 2.1 detailed)

```
┌─────────────────────────────────────────────────────────────────┐
│  TastyEmitter (kotlininterop.tasty.TastyEmitter)               │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ INPUT: same as CodeGenerator.generateFilesFull            │  │
│  │   - verified: List[KotlinExtensionFunction]               │  │
│  │   - properties, topLevelFns, wrapperResult, inlineBodies  │  │
│  │                                                           │  │
│  │ STEP A: Synthesize Scala 3 source (reuse CodeGenerator's  │  │
│  │         existing scalameta path — no rewrite needed!)     │  │
│  │   → Map[String, String] (path → content)                  │  │
│  │                                                           │  │
│  │ STEP B: DriverEmissionHarness.emit(sources, classpath)    │  │
│  │   - Materialize sources to tmp src dir                    │  │
│  │   - new Driver().process(["-d", outClassDir, ...])        │  │
│  │   - Capture stderr Diagnostics for failure analysis       │  │
│  │   - On clean compile: outClassDir contains .class+.tasty  │  │
│  │   - On per-def failure: same removeFailingDefs logic from │  │
│  │     legacy CompileTestHarness — strip and recompile       │  │
│  │                                                           │  │
│  │ STEP C: Persistence                                        │  │
│  │   - Walk outClassDir; for each (foo/Bar.class, foo/Bar.tasty)│
│  │     create EmittedArtifact(foo/Bar, classBytes, tastyBytes)│ │
│  │   - Return Map[fqn, EmittedArtifact]                      │  │
│  └──────────────────────────────────────────────────────────┘  │
└─────────────────────────────────────────────────────────────────┘
```

**Key insight:** The "source synthesis" step is **already implemented** in `CodeGenerator.scala`. v3.0 doesn't replace source synthesis — it **stops throwing it away**. The "TASTy emission" is the same Driver invocation that CompileTestHarness already runs.

### Why NOT Option 2.2 / 2.3 for v3.0

- **2.2** (tpd hand-build): The `Pickler` phase in `dotty.tools.dotc.transform.Pickler` requires `(using Context)`, an active `Run`, and CompilationUnits with already-typed trees. Per WebFetch: *"requires active `Context` with compilation settings and error reporting; integration with dotc's phase system and symbol table."* Reachable only if you set up a Run — and once you have a Run set up, you might as well let it parse + type your synthesized source.

- **2.3** (custom serializer): TASTy binary format is versioned (`MajorVersion`, `MinorVersion`, `ExperimentalVersion` in `dotty.tools.tasty.TastyFormat`). Each Scala 3 release potentially bumps Experimental; producers must match consumers. Custom writer = perpetual catch-up. Discarded.

### What v3.0 should NOT promise

The phrasing "skip Scala source emission step" (STATE.md line 41) is **technically misleading** at the architecture level. The recommended implementation **still synthesizes source intermediates** — it's just that those intermediates never leave the generator process and the deliverable is `.tasty + .class`. If the milestone demands actually removing source synthesis, **that's Option 2.2 territory**, with attendant 5-10× cost.

---

## Q3: Shared Model Layer — Invariants Required

### TypeMapper (`TypeMapper.scala`)

**Current contract:** `toScala(t: KotlinType): String` returns Scala source-text strings (e.g. `"java.util.List[Int]"`).

**Required for TASTy path:**
- The strings produced today are already valid Scala 3 source — when fed back through Driver they parse to correct `tpd.Type`s. Per Option 2.1, **no companion API needed** if we synthesize source first.
- IF Option 2.2 is ever explored: a `toDottyType(t: KotlinType)(using Context): tpd.Type` companion would be needed. Implementation would symbol-resolve via `Symbols.requiredClass(fqn)` plus type-arg recursion. Out of scope for v3.0 baseline.

**Invariant to maintain:** `TypeMapper.toScala(t).parse[Type].nonEmpty for all t ∈ verified-extensions-corpus`. **This is implicitly already enforced** — the corpus is verified by CompileTestHarness today; any unparseable type would already fail via `removeFailingDefs`.

### InlineDecompiler.BodyPattern (`InlineDecompiler.scala:27-56`)

**Current contract:** `generateBody(body: BodyPattern, fn: KotlinExtensionFunction): Option[Term]` produces scalameta `Term`s.

**Required for TASTy path (Option 2.1):** unchanged — Term → source string → Driver.

**Translatability per case (verified by reading lines 95-105 + cases at 178-219):**

| BodyPattern | Generates | Source-clean? |
|-------------|-----------|---------------|
| `Delegation(target, method, isStatic, extraArgs, count)` | `self.method(args)` or `Target.method(self, args)` | YES |
| `InvokeThenReturnSelf` | `block(self); self` | YES |
| `InvokeThenReturnResult` | `block(self)` | YES |
| `ConditionalSelf(negated)` | `if (pred(self)) self else null` | YES |
| `Constructor(className, count)` | `new Target(self, args)` | YES (already filters `$` lambda classes) |
| `FieldAccess(name)` | `self.field` | YES |
| `ChainedCall(links)` | `link1(self).link2().link3()` | YES |
| `ComparisonConditional(opcode, thenIsParam)` | `if (self OP param) then else` | YES |

**Conclusion: every BodyPattern is source-emittable today, so every BodyPattern is TASTy-emittable via Option 2.1.** No BodyPattern requires architectural extension for v3.0.

### WrapperGenerator (relay objects, opaque-type wrappers)

**Current output:** Scala source files (renderWrapper, renderConflictingWrapper, relay file content via `generateConflictingRelays`, `generateOpaqueOperatorRelays`).

**Required for TASTy path:** **No parallel construction needed.** Wrapper output goes through the same Driver-emission harness as everything else. The two-pass logic (wrappers compile first, then extensions with wrapper output on classpath) maps directly to two-pass Driver emission with intermediate classpath augmentation — and that's already what `CompileTestHarness.validateWithWrappers` does at lines 142-369.

**Invariant:** Wrapper compilation must succeed BEFORE extension compilation, because extensions reference opaque-type wrappers. Two-pass Driver invocation in DriverEmissionHarness must preserve this ordering (already preserved in legacy harness).

### Model.scala invariants

**Already invariant-clean.** No source-vs-tasty contamination. Verbatim reuse.

---

## Q4: Compile-Test Harness Fate — Recommendation: (a) Hybrid

### Options Evaluated

| Option | Approach | Pros | Cons |
|--------|----------|------|------|
| (a) Legacy harness for legacy path; TASTy path uses round-trip validator | Two harnesses, both Driver-based | Symmetry; preserves v2.5 invariant | Two codebases |
| (b) Replace harness with TASTy round-trip (emit, read back via tasty-query, verify) | Single round-trip check | Validates via the deliverable artifact | tasty-query API mismatch with hand-generated TASTy version possibility; round-trip != compilability |
| (c) Classfile-only verification (ASM load, member signature check) | Lightweight | Fast | **Misses type-erasure-hidden bugs that Scala 3 typer catches** — e.g. opaque type misuse, given-resolution failures, inline misuse. v2.x has empirical evidence (NEL.apply WrapperCompileFailed) that typer catches things classfile-only would miss. |
| **(d) Hybrid: Driver-emit IS the validator** | TASTy path's Driver invocation **is** the harness — failures are caught at emission time | Single mechanism; legacy path unchanged | Requires conceptually folding "validate" and "emit" into one operation |

### Recommendation: **Option (d) — Driver-emit IS the validator**

**Rationale:**

1. **The legacy harness's three responsibilities — (1) compile-test, (2) failure detection, (3) failing-def stripping — fold cleanly into the TASTy emit pipeline.** Driver.process either succeeds (emit complete) or returns Diagnostics; on Diagnostics, removeFailingDefs (already implemented at line 425-492) strips failing defs from source synthesis input; recompile. Identical mechanism, but the "successful path" becomes the **emission**, not just validation.

2. **This satisfies the v2.5 `avoidable == 0` invariant trivially.** Anything that Driver rejects becomes a `TastyEmissionFailed` SkipReason (parallel to `CompileTestFailure`), classified using the same avoidable/inherent rules CompileTestFailure uses today.

3. **It eliminates the duplicate-harness drift risk in Option (a).** Two harnesses = two truth sources for "what's a failure"; eventually they diverge. One harness = one truth.

4. **It avoids the round-trip validation antipattern of Option (b).** TASTy round-trip ("emit X, read X back, verify it's X") only catches encoding bugs — and the encoding is Dotty's, not kettle's. Round-tripping kettle-emitted TASTy through tasty-query proves the encoding is correct, not that the code compiles in the user's project. Compilability is what we care about.

5. **It preserves Option (a)'s symmetry naturally.** Legacy path keeps `legacy/CompileTestHarness` unchanged (it's the legacy path's emit-and-validate). TASTy path uses `tasty/DriverEmissionHarness`, which is a refactor of the same Driver-invocation mechanics with persistence-of-output instead of deletion-of-output. Both paths satisfy `avoidable == 0` independently.

### Why (a) is also acceptable but inferior

(a) explicitly says "keep harness for legacy only; TASTy uses parallel TASTy-validator." The TASTy-validator IS Driver — so (a) is the same as (d) modulo nomenclature. (d) is just the explicit recognition that "validator" and "emitter" are the same Driver invocation viewed from different angles.

### What CANNOT be option (c)

Classfile-only verification: rejected because ScalaSignature/TASTy-encoded inline metadata is not visible at the classfile level. The `inline` keyword's semantic effect (callsite expansion) is checked by Scala 3 typer using TASTy. If we skip the typer, we miss inline-misuse bugs that the legacy harness catches today (CompileTestHarness's value over heuristics-only is documented in PROJECT.md decision table — "Heuristics + compile-test").

---

## Q5: Dual-Emit Branch Point — Recommendation: Post-Verification, Pre-Source-Synthesis

### Options Evaluated

| Branch point | Where in pipeline | Pros | Cons |
|--------------|-------------------|------|------|
| Pre-decompile | Each path runs MetadataReader + InlineDecompiler independently | Maximal isolation | 2× InlineDecompiler runtime cost (decompile is one of the slower steps); duplicated state; no benefit |
| **Post-verification, pre-emission** | Both paths share Steps 1–7 (GeneratorMain.scala lines 30-160), branch at Step 8 | Maximum reuse; both paths see identical verified corpus | Need a shared verified-corpus output type (already exists: `verified ++ verifiedInline ++ verifiedReified ++ verifiedHandTemplate ++ verifiedFunction2Bridge`) |
| Post-emission | Both paths produce output, harness picks one | Simple coordination | Doubles wall-clock cost of every run; "harness picks" is unclear (which is canonical?) |

### Recommendation: **Post-verification, pre-emission** (Step 7 → Step 8 boundary)

**Concrete:**

```
GeneratorMain.scala:160-161 currently produces:
  val verified = verifiedNonInline ++ verifiedInline ++ verifiedReified
                 ++ verifiedHandTemplate ++ verifiedFunction2Bridge

In v3.0 dual-emit mode:
  // Path A: Legacy source emission (unchanged)
  val legacyResult: GenerationResult =
    legacy.CodeGenerator.generateFilesFull(verified, properties, topLevelFns, ...)
  val legacyValidated: CompileTestResult =
    legacy.CompileTestHarness.validateWithWrappers(...)

  // Path B: TASTy emission (new)
  val tastyResult: TastyEmissionResult =
    tasty.TastyEmitter.emit(verified, properties, topLevelFns, wrapperResult, inlineBodies, ...)

  // Cutover decision (configurable; v3.0 ships dual-emit)
  val artifactsToWrite = if (System.getProperty("kettle.tastyEmit", "false") == "true") {
    tastyResult.artifacts  // .class + .tasty bytes
  } else {
    legacyValidated.cleanedFiles  // .scala source files
  }
```

**Rationale:**

1. **Steps 1–7 are pure functions of the input jars.** No emission-pathway-specific behavior. Reusing them costs zero correctness and saves the dominant runtime (metadata read + bytecode scan + decompile).

2. **The `verified` corpus IS the canonical "what to generate" specification.** Both paths must agree on what to emit; sharing the verified set ensures emission divergence is the only source of dual-emit drift (and that's the bug-detection point of dual-emit).

3. **Reduces test surface.** The `MilestoneGateTest` invariants on metadata count, verified count, etc. apply to both paths because both consume the same `verified`.

4. **Aligns with sbt task model.** sbt's `generateKotlinExtensions` task either produces source files (`Compile / sourceGenerators`) OR class/tasty files (a new `Compile / managedClasses`-like task) — but the **decision** of which to produce is made post-verification, not earlier.

---

## Q6: Build-Tooling Integration — Recommendation: Add `generateKotlinTastyArtifacts` task feeding `Compile / unmanagedClasspath`

### Options Evaluated

| Option | Mechanism | Pros | Cons |
|--------|-----------|------|------|
| 6.1 Single sbt task, mode flag selects source vs tasty output | One task, two modes | Simple | Mode coupling; cache-invalidation entanglement |
| **6.2 Two tasks: keep `generateKotlinExtensions` (source); add `generateKotlinTastyArtifacts` (tasty+class); dual-emit runs both** | Parallel tasks, both register their outputs | Clean separation; sbt incremental rebuild works correctly per task | More sbt config |
| 6.3 Custom sbt plugin (`sbt-kettle`) wrapping both tasks | Plugin entry point | Discoverable; named API | Overengineering for v3.0 |

### Recommendation: **Option 6.2 — two parallel tasks**

**Mechanism:**

```scala
// build.sbt — preserved exactly as today
lazy val generateKotlinExtensions = taskKey[Seq[File]]("Generate Scala extension methods (legacy source)")
generateKotlinExtensions := { /* unchanged from build.sbt:94-131 */ }
Compile / sourceGenerators += generateKotlinExtensions.taskValue

// NEW in v3.0
lazy val generateKotlinTastyArtifacts = taskKey[File]("Generate Kotlin extension TASTy + classfiles directly")
generateKotlinTastyArtifacts := {
  val outDir = (Compile / classDirectory).value / "kotlin-interop-tasty"
  // ... same Fork.java + classpath setup as generateKotlinExtensions ...
  // GeneratorMain --tasty-output outDir <jars>
  outDir
}

// Wire TASTy output dir into compile classpath
Compile / unmanagedClasspath += Attributed.blank(generateKotlinTastyArtifacts.value)
// (Or use Compile / products to ensure incremental tracking)
```

**Rationale:**

1. **`Compile / sourceGenerators` is the wrong sbt extension point for class+tasty bytes.** sourceGenerator outputs are .scala/.java that sbt then compiles. Bytes-out-of-the-gate need `unmanagedClasspath` augmentation OR `Compile / products` registration so sbt's incremental compile sees them as already-compiled artifacts. Per the SBT classpath docs (sbt 1.x reference), `unmanagedClasspath` accepts `Attributed[File]` directories.

2. **Two tasks let sbt's incremental rebuild work correctly per output type.** A single task that switches modes confuses sbt's caching: changes that only affect the source path would invalidate the tasty path and vice versa. Two tasks = two cache buckets.

3. **Cutover path is clean.** When TASTy is sufficient (v3.0 success gate met), simply remove the `Compile / sourceGenerators += generateKotlinExtensions.taskValue` line. The legacy task remains callable manually (e.g. for Java interop ad-hoc generation).

4. **Custom plugin (6.3) deferred.** A `sbt-kettle` plugin makes sense once the API stabilizes (v3.1+). v3.0 should ship as raw sbt tasks — one less moving part to debug if something fails in the wild.

### Cache strategy

Both tasks must hash on jar inputs identically (`GeneratorMain.computeHash` at line 343-352 already does this). Outputs differ:
- `generateKotlinExtensions` cache file: `.kotlin-interop-cache` in outputDir (current behavior, line 19-25)
- `generateKotlinTastyArtifacts` cache file: `.kotlin-interop-tasty-cache` in classDirectory subdirectory

---

## Q7: Downstream Consumer (`example/`) — Import Paths + IDE Visibility

### Import paths

**No change needed.** TASTy + classfile paired output produces `kotlin._ktInterop` exactly as the source-compiled output does (because the Driver-compiled source IS the same source). The package structure and aggregate file (`kotlin_interop_all.scala` line 273-293) re-export model is identical because **the synthesized source is identical**; only the artifact format differs.

**Verified by reading `GeneratorMain.scala:273-292`:** the auto-import file references `kotlin._ktInterop`, `kotlin.text._ktInterop`, etc. — these names come from `package kotlin._ktInterop` declarations in the synthesized source files. Whether sbt sees those declarations as .scala (sourceGenerator) or as .class+.tasty (unmanagedClasspath) is invisible to user code.

### IDE visibility

| IDE | Source-emitted (legacy) | TASTy-emitted (v3.0) | Concern |
|-----|------------------------|---------------------|---------|
| IntelliJ Scala plugin (2022.2+) | Native .scala parsing | TASTy decompilation supported | Per WebSearch (jetbrains.com/scala blog 2022-07): Scala plugin reads .tasty files for hyperlinking, completion, find-references, rename, type display. **Functional parity expected.** |
| Metals | sourceGenerator semantic DB | TASTy reading via tasty-query (Metals dependency) | Metals already consumes .tasty for cross-project references. **Functional parity expected.** |
| sbt-zinc incremental compile | `*.scala` source tracked | `*.class+*.tasty` in classDirectory | Zinc tracks class outputs by default; should be transparent. **Phase-0 spike recommended.** |

**Risk flag (MEDIUM):** Metals "go-to-source" expects an associated `.scala` source file when navigating from a TASTy artifact. With TASTy-emit, there is NO .scala source — only the synthesized intermediate, which we don't persist. **Mitigation:** keep dual-emit on by default for v3.0; persist the synthesized source as a "sources" artifact alongside .class/.tasty (akin to maven `sources.jar`). This costs near-zero (the source is already synthesized for Driver consumption) and preserves IDE source navigation.

### Phase-0 spike required

A 1-day spike on the example module: emit ONE trivial extension via TASTy, route to classDirectory, verify (a) sbt example/compile succeeds, (b) sbt example/test exercises the extension, (c) IntelliJ + Metals show the extension in code completion. If any of (a/b/c) fails, surfaces the specific blocker before main TASTy work begins.

---

## Q8: Phase Decomposition — Suggested Order with Dependencies and Risk

### Phase Structure (8 phases recommended)

```
PHASE A — Module Split + Marker (Risk: LOW, Effort: 0.5 day)
├── A1: Move CodeGenerator/WrapperGenerator/Data*/Sealed*/CompileTestHarness to package kotlininterop.legacy
├── A2: Update internal imports in plugin tests
├── A3: Add NoLegacyImportsFromTastyTest (lint)
└── GATE: All v2.6 tests still pass; package re-org has zero behavioral diff

PHASE B — Phase-0 Spike: Driver-emit one extension (Risk: HIGH, Effort: 1 day)
├── B1: Manual experiment: take ONE generated extension file (e.g. kotlin_text_extensions.scala),
│       run Driver.process(["-d", spike-out, sourceFile]) outside CompileTestHarness wrapper,
│       confirm spike-out contains both .class and .tasty
├── B2: Wire spike-out as unmanagedClasspath in example, drop the .scala file from sourceGenerator
│       output, verify sbt example/compile succeeds
├── B3: Verify IntelliJ + Metals see the extensions
├── B4: Document blocker discoveries (if any)
└── GATE: Phase B passes OR phase plan revises with new constraints surfaced

PHASE C — TastyEmitter skeleton (Risk: MEDIUM, Effort: 1-2 days)
├── C1: tasty/EmittedArtifact.scala (data class)
├── C2: tasty/DriverEmissionHarness.scala (refactor of legacy/CompileTestHarness — preserves
│       removeFailingDefs, two-pass logic, classpath construction; NEW: walks output dir to
│       collect (class, tasty) pairs instead of deleting)
├── C3: tasty/TastyEmitter.scala — accepts the same inputs as CodeGenerator.generateFilesFull,
│       internally calls CodeGenerator (legacy) for source synthesis, then DriverEmissionHarness
│       for emission + capture
├── C4: SkipReason.TastyEmissionFailed case (1-line)
└── GATE: TastyEmitter produces valid .class+.tasty for the trivial-extension-set passed in
        Phase B; SkipReductionTest still passes

PHASE D — Dual-Emit wiring in GeneratorMain (Risk: LOW, Effort: 0.5 day)
├── D1: Branch at Step 7→8: invoke both CodeGenerator (legacy) AND TastyEmitter (new)
├── D2: kettle.tastyEmit system property selects which output is canonical for the run
├── D3: New sbt task `generateKotlinTastyArtifacts` in build.sbt
├── D4: Wire to Compile / unmanagedClasspath
└── GATE: Both paths run on full 5-jar corpus; outputs are independently validated; old GATE
        criteria still hold for source path; new GATE criteria for tasty path defined

PHASE E — TASTy-path coverage parity (Risk: MEDIUM, Effort: 2-3 days)
├── E1: Run dual-emit on all 5 jars; compare emitted-method counts (TASTy vs source)
├── E2: For any TASTy-path skips that aren't source-path skips: classify (avoidable: fix; inherent: document)
├── E3: Verify wrapper file 2-pass works in TASTy path (it should — DriverEmissionHarness preserves
│       legacy/CompileTestHarness's 2-pass mechanics)
├── E4: Verify relay file emission (kotlin.interop._durationInterop, _uByteArrayOpsInterop)
└── GATE: TASTy path emit count == source path emit count ± documented delta; avoidable_skip == 0

PHASE F — Sources-jar companion (Risk: LOW, Effort: 0.5 day)
├── F1: Persist the synthesized intermediate .scala alongside .class + .tasty in classDirectory/sources/
├── F2: Verify Metals "go-to-source" works
└── GATE: IDE source navigation works for TASTy-emitted extensions

PHASE G — IDE/IntelliJ smoke + downstream verification (Risk: MEDIUM, Effort: 1 day)
├── G1: Verify IntelliJ Scala plugin shows generated extensions on TASTy-only output
├── G2: Verify Metals diagnostics on TASTy-only output
├── G3: example/test runs unchanged on TASTy-only output
└── GATE: Downstream parity confirmed

PHASE H — Cutover criteria + ship (Risk: LOW, Effort: 0.5 day)
├── H1: Define cutover criteria (e.g. "TASTy path generates 100% of source path methods for 2 consecutive runs")
├── H2: Default `kettle.tastyEmit` to `true` (TASTy primary, source fallback via flag)
├── H3: PROJECT.md update — TASTy-primary, source-legacy
└── GATE: 5-jar MilestoneGate passes; example tests pass; v3.0 ships
```

### Dependency Graph

```
A ──► B ──► C ──► D ──► E ──► F ──► G ──► H
                       (E and F could parallelize but F is small)
```

### Risk Distribution

- **HIGH-risk phase B is FIRST.** This is intentional: Phase B is the "does this approach even work" spike. If B reveals an unexpected Driver-emission blocker (e.g. classpath incompatibility, IDE scan rejection), the plan revises before substantial investment in C-H.
- **MEDIUM-risk C and E sandwich the parity work.** C delivers the new component; E delivers parity.
- **LOW-risk A, D, F, H are mechanical.** Module rearrangement (A), sbt wiring (D, F, G partial), milestone admin (H).

### Risk Mitigation Notes

- **Phase B is ALSO a no-regret experiment.** Even if B succeeds, all the legacy infrastructure is untouched. If B's Driver-emission output works for one extension, the architecture is validated; if not, kettle ships v3.0 as something else (e.g. "TASTy emission via persisting CompileTestHarness output verbatim" — a less ambitious framing of the same outcome).
- **Phase E's main hidden risk: type inference differences between sbt-incremental-recompile and Driver-batch-compile.** Mitigation: dual-emit lets us A/B test; if a TASTy-path emit fails but source-path emit succeeds, we have a concrete reproducer for Driver-mode debugging.
- **Phase G's hidden risk: IntelliJ TASTy parser version mismatch.** IntelliJ Scala plugin versions advance independently of Scala 3 versions. Mitigation: pin a known-working IntelliJ Scala plugin version in CONTRIBUTING (or document compatible matrix).

### Estimated Total: 7-9 days

For comparison: v2.5 was ~2 days for 6 phases (16 plans). v3.0 is 8 phases with higher per-phase complexity due to the EXPERIMENTAL TASTy-direct-emission territory. The ~2-day legacy-cycle multiplier is conservative and accommodates Phase B blocker discovery.

---

## Sources

- [Pickler.scala — Scala 3 compiler source](https://github.com/scala/scala3/blob/main/compiler/src/dotty/tools/dotc/transform/Pickler.scala) — verified Pickler/TastyPickler/TreePickler are dotc-internal, not standalone
- [tasty package — Scala 3 compiler source](https://github.com/scala/scala3/tree/main/compiler/src/dotty/tools/dotc/core/tasty) — TastyPickler, TreePickler, TreeUnpickler, PositionPickler, CommentPickler all live here
- [tasty-query (scalacenter)](https://github.com/scalacenter/tasty-query) — read-only library; no writer surface
- [tasty-mima (scalacenter)](https://github.com/scalacenter/tasty-mima) — TASTy migration manager; compatibility-checking only
- [TASTy Overview (Scala docs)](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — Source → TASTy → Class is the canonical pipeline; .tasty contains complete AST + types
- [State of TASTy reader (Scala blog 2026-02-20)](https://github.com/scala/scala-lang/blob/main/_posts/2026-02-20-state-of-tasty-reader.md) — TASTy reader for Scala 2.13 dropped for Scala 3.8+ artifacts; reinforces "use Driver, don't roll your own"
- [Compiler lifecycle (Scala 3)](https://nightly.scala-lang.org/docs/contributing/architecture/lifecycle.html) — phase ordering: Parser → Typer → Erasure → GenBCode; TASTy written by Pickler phase, classfiles by GenBCode
- [Scala 3 Driver — Driver.scala](https://github.com/scala/scala3/blob/main/compiler/src/dotty/tools/dotc/Driver.scala) — public Driver class is the recommended programmatic entry point
- [sbt classpath docs](https://www.scala-sbt.org/1.x/docs/Classpaths.html) — `unmanagedClasspath` is the right extension point for pre-compiled bytes
- [IntelliJ Scala plugin TASTy support (blog 2022-07)](https://blog.jetbrains.com/scala/2022/07/26/intellij-scala-plugin-2022-2-is-out/) — TASTy reading for hyperlinking/completion/rename/types
- [SCL-22989 — IntelliJ TASTy source navigation](https://youtrack.jetbrains.com/projects/SCL/issues/SCL-22989/ability-to-manually-choose-sources-for-.tasty-files) — confirms sources-jar pattern is the standard mitigation
