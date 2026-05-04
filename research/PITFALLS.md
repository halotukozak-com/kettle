# Pitfalls Research

**Domain:** Kettle v3.0 — TASTy direct-emission added to existing v2.6 Kotlin-to-Scala 3 source-emitting generator
**Researched:** 2026-05-04
**Confidence:** HIGH for TASTy versioning + compatibility (verified via official docs); MEDIUM for Dotty internal API stability (training-data + GitHub listing, no explicit `@internal` markers visible without source-file inspection); HIGH for kettle-architecture integration impacts (verified against current v2.6 ship state)

This file catalogs pitfalls SPECIFIC to v3.0's ship target: replacing/augmenting Scala source emission with direct TASTy bytecode emission, while keeping the existing v2.6 source generator reusable as legacy. **All v2.5/v2.6 pitfalls (kotlinx-collections-immutable Maven `-jvm` suffix, sealed-interface mirror collisions, `MissingFacadeMethod` reclassification, Function3+ arity ceilings, classloader-order regression, nested-class `$` handling) carry forward — see `.planning/milestones/v2.6-MILESTONE-AUDIT.md` and prior milestone PITFALLS history.** This document focuses ONLY on TASTy-specific surface and integration risks new in v3.0.

The v2.6 ship state is the regression bar: 1266 tests, ≥2003 generated methods, 0 compile errors across 5 jars, 3 deterministic parallel runs. Every pitfall below is sized against "what could break those numbers when TASTy emission lands."

## Critical Pitfalls (BLOCKER)

### Pitfall 1: TASTy version coupling — hardcoding bytes against one Scala 3 minor breaks downstream consumers

**Severity:** BLOCKER

**What goes wrong:**
TASTy version is `<major>.<minor>-<experimental>` (e.g. Scala 3.0 = `28.0-0`). Major version `28` is the Scala 3.x family marker; **minor version increments between Scala 3 minor releases**. A Scala 3.X1 compiler can read TASTy produced by 3.X2 only when X1 >= X2. If kettle's TASTy emitter pickles header version `28.8-0` (Scala 3.8.3 — current kettle build), generated extension `.tasty` files become **forward-incompatible** with downstream projects compiled by Scala 3.7 or older — those compilers reject the artifact with "TASTy file was produced by a more recent, forward-incompatible release."

**Why it happens:**
- Kettle is currently anchored to Scala 3.8.3 (`build.sbt` + PROJECT.md "Scala 3.8.3"). Direct-emit code is the natural place to grab the running compiler's TASTy version constant — `dotty.tools.tasty.TastyFormat.MajorVersion` / `.MinorVersion`.
- A naive author reads "TASTy is binary; we control the format" and hardcodes `MinorVersion = 8` (or accidentally pickles `28.7` from a stale dep). Any deviation from the running compiler's actual version → consumer rejection.
- Worse: the Scala 3.8 compatibility wall — Scala 3.8 became the first minor that publishes its own scala-library (no longer reusing Scala 2.13 stdlib), so 3.8-emitted TASTy is the start of a new compatibility regime. Consumers on 3.7 or older cannot read 3.8+ TASTy at all (and never will via `-Ytasty-reader` from Scala 2.13).

**Specific manifestation:**
- Downstream user runs `sbt compile` on a project that depends on kettle-generated artifacts: `error: TASTy signature has wrong version. expected: { 28.7-0 }, found: { 28.8-0 } in kotlin_stdlib_extensions.tasty`
- Or: kettle ships pinned to the Scala 3.8.3 it embeds, but a downstream user upgrades kettle to a build cross-published for Scala 3.9 — old generated `.tasty` files from cache mismatch the new compiler's classfile companion → unpickler ICE.
- CI greenlights kettle build (self-test passes) because both producer + consumer share the embedded compiler; problem surfaces only at downstream-user compile time.

**Prevention:**
- **NEVER hardcode TASTy major/minor version constants.** Always read from `dotty.tools.tasty.TastyFormat.MajorVersion` + `.MinorVersion` at runtime — coupled to the embedded compiler jar.
- **Cross-publish strategy:** kettle plugin must be cross-published for each supported Scala 3 minor. Treat Scala 3.X = its own kettle artifact (e.g. `kettle-plugin_3.7`, `kettle-plugin_3.8`). Same pattern as any Scala 3 library.
- **CI matrix:** add Scala 3.7 + 3.8 (+ 3.9 when released) builds. Each emits + consumes own TASTy. Fail CI if any cross-version round-trip succeeds erroneously (validates we're not accidentally emitting downward-compat bytes).
- **Header sanity check:** generated `.tasty` files start with `0x5CA1AB1F` magic + UUID + version bytes. Add a smoke test that reads back the header and asserts `(major, minor) == (TastyFormat.MajorVersion, TastyFormat.MinorVersion)` of the runtime compiler.
- **Document the cutover:** v3.0 ships as Scala 3.8-only initially. Cross-publish 3.9 as separate milestone. Do NOT attempt to support Scala 3.7 from a 3.8 emitter — would require running 3.7's pickler, which means embedding 3.7's compiler.

**Phase to address:**
**Phase A: TASTy Library Choice + Version Strategy** (milestone-start research output). Lock cross-publishing posture before any pickler skeleton work. CI matrix added in **Phase B: TastyEmitter Skeleton**.

---

### Pitfall 2: Writing a custom TASTy serializer from scratch — long-tail edge case trap

**Severity:** BLOCKER

**What goes wrong:**
Author reads "TASTy is documented in `dotty.tools.tasty.TastyFormat`" + sees the `.tasty` byte layout spec, decides "we'll write our own serializer in plugin/ so we don't depend on Dotty internals." Result: months of debugging edge cases (name encoding, type tag UULongs, `LENGTHS` recursion limits, interning strategies, NameBuffer cross-references), only to be invalidated by the next Scala 3 minor that bumps a tag opcode or adds a new `Type` AST node.

**Why it happens:**
- `dotty.tools.dotc.core.tasty.TastyPickler` and friends live under `dotty.tools.dotc.core.*` — these are NOT a stable API. There are no `@stable` / `@public` annotations; the dotty team explicitly reserves the right to change shapes between minor versions.
- The TASTy format spec at `dotty.tools.tasty.TastyFormat` is the closest thing to a spec, but it's the implementation, not a separately-maintained document. Spec docs lag.
- A custom serializer rebuilds the equivalent of `TreePickler` + `TastyPickler` + `NameBuffer` + `PositionPickler` + `AttributePickler` + `CommentPickler` + `TreeBuffer` — ~3000+ LOC of tree traversal that mirrors the compiler's internal symbol model.

**Specific manifestation:**
- Custom serializer emits valid bytes for simple defs but fails on inline-method bodies (which carry preserved AST trees with positions).
- Type-tag encoding for `T | Null` (union types) drifts between Scala 3.7 → 3.8 — custom serializer's hardcoded tag is wrong; downstream unpickler returns garbage `Type` for nullable receivers; Mongo-shaped error messages bury the root cause.
- 6 months later Scala 3.9 ships a new opcode; custom serializer must be patched + cross-published for every supported version simultaneously.

**Prevention:**
- **Use `dotty.tools.dotc.core.tasty.TastyPickler` directly via the embedded compiler jar.** It's "internal" but it's the actual production path the compiler uses. Coupling kettle to ONE Dotty version is the right tradeoff vs. maintaining a parallel serializer.
- **Or use `tasty-query` for analysis paths.** `tasty-query` (scalacenter) is read-only — useful for round-trip validation, not emission. Document this clearly: tasty-query is NOT an emission library.
- **Follow scala-js precedent.** Scala.js for Scala 3 uses Dotty's pickler API directly (per the scala-lang.org Scala.js + Scala 3 announcement). They cross-publish per-Scala-minor; same pattern applies here.
- **Hard rule for v3.0 anti-patterns list:** "We do NOT write a custom TASTy serializer from scratch. We use Dotty's internal `TastyPickler` even though it's unstable."

**Phase to address:**
**Phase A: TASTy Library Choice** — must explicitly enumerate this as a rejected option with rationale.

---

### Pitfall 3: Dotty internal API instability — `TastyPickler` signature changes between minors

**Severity:** BLOCKER

**What goes wrong:**
`dotty.tools.dotc.core.tasty.TastyPickler` constructor signature, member methods, and surrounding `TreePickler`/`PositionPickler` APIs change between Scala 3 minor versions without warning. Code that compiles cleanly on 3.8.3 fails to compile on 3.9.0 with "method `pickle` not found" or "wrong number of type arguments." The kettle plugin **source** breaks even when the **TASTy bytes** would have been compatible.

**Why it happens:**
- Per Scala docs: "Compiler plugins are similar to scalac plugins, despite minor changes in the API." That phrase covers Dotty's stance on internal APIs in general — `dotty.tools.dotc.*` is NOT public API.
- Historical pattern (training-data, MEDIUM confidence): Dotty has refactored `TreePickler` ~quarterly during 3.0 → 3.5 ramp. Even within 3.x stable, signatures have shifted (e.g. `Pickler#computeRootTrees`, `TreeUnpickler#unpickleTree`).
- Issue scala/scala3#22890 (build-tool binary breakage from `scala.caps`) confirms the dotty team treats experimental and internal APIs as fair game for version-to-version churn.

**Specific manifestation:**
- Kettle build matrix: Scala 3.7 row red, 3.8 row green; same source. Diff `TastyPickler.scala` between those compiler jars to see signature drift.
- Or: a security/bugfix patch release (3.8.4) silently changes an internal helper signature; kettle pipeline-build fails to compile against the patched compiler in CI.
- Downstream user upgrades to a new Scala 3 patch and finds kettle plugin doesn't compile against it — kettle release lag, user blocked.

**Prevention:**
- **Pin Dotty compiler dep to a single Scala 3 patch version per kettle release.** Cross-publish only against tested patches. Document supported Scala 3 versions in README.
- **Wrap all `dotty.tools.dotc.*` access behind a thin facade in plugin/.** `KettleTastyEmitter.pickle(symbols, classfile): Array[Byte]` — facade implementations live in version-specific source dirs (`src/main/scala-3.7/`, `src/main/scala-3.8/`, etc.) using sbt's `unmanagedSourceDirectories` per Scala minor. Dotty signature drift contained in one file per minor.
- **CI gate:** "compile against ALL supported Scala 3 minors on every PR." Fail fast on signature drift.
- **Avoid deeply chained calls into Dotty internals.** Each `TreePickler` method touched is a maintenance debt. Aim for the smallest possible surface: ideally only `(new TastyPickler(uuid)).addrOfTree(tree, classfile)` — 1-2 entry points, no helper-method chains.

**Phase to address:**
**Phase B: TastyEmitter Skeleton** — establish facade pattern from day 1. Cross-version source-dirs in **Phase E: Cross-Version Support** (or sooner if multi-target ships in v3.0).

---

### Pitfall 4: Type-mapping fidelity — Dotty `Type` objects required, not strings

**Severity:** BLOCKER

**What goes wrong:**
v2.6 `TypeMapper.toScala(KotlinType): String` produces Scala source strings (`"java.util.List[E]"`, `"kotlinx.collections.immutable.PersistentList[E]"`). TASTy emission requires fully-resolved Dotty `Type` objects (`AppliedType(TypeRef(JavaUtilList), List(TypeRef(E)))`). Strings don't pickle — TASTy stores semantic types, not text. Author can't simply "wire TypeMapper output into the pickler"; needs a parallel `TypeMapper.toDottyType(KotlinType, ctx: Context): Type` that builds Dotty AST nodes.

**Why it happens:**
- v1.0–v2.6 TypeMapper output flows directly into scalameta `Type` nodes via `parse[Type]` — scalameta Type ≠ Dotty Type. Scalameta is source-text-typed; Dotty Type is symbol-resolved.
- Building Dotty Types requires a `Context` (for symbol lookup), `requiredClass("java.util.List")`, `appliedTo(typeArgs)`. Each `KotlinType` → `Type` translation is symbol-resolution at AST construction time.
- TypeMapper currently has no `Context` dependency — it's a pure string transformation. Adding `Context` threading is invasive.

**Specific manifestation:**
- Phase B "TastyEmitter skeleton": author implements `pickleExtension(fn: KotlinExtensionFunction)` and discovers the `paramType: ParamType` field has only `className: String` + `arguments: List[KotlinType]` — no resolved Dotty `Type`. Stuck.
- Or: shortcut attempt — emit `TastyPickler` calls with placeholder `defn.AnyType` for everything. TASTy round-trip succeeds; downstream compile produces extensions with `Any` everywhere; user code doesn't type-check.
- Generic threading: `Iterable[E].mapNotNull(transform: E => R | Null): List[R]` — `E` and `R` need to be `TypeRef`s pointing to type-param symbols. If the emitter doesn't introduce + reuse param symbols correctly, TASTy unpickler creates fresh anonymous params and the call site can't resolve them.

**Prevention:**
- **New module: `KotlinTypeToDottyType` resolver.** Lives in `plugin/.../tasty/`, takes `(kt: KotlinType, paramSymbolMap: Map[String, Symbol])(using Context): Type`. Mirrors `TypeMapper.toScala` cases but builds Dotty types. Unit-tested per type family.
- **Phase B must include this resolver before any emit-skeleton work.** Without it the emitter has nothing to call.
- **Reuse v2.6 TypeMapper for legacy source emission only.** New TASTy path uses `KotlinTypeToDottyType`. Both share the same `KotlinType` ADT (no upstream change to MetadataReader output).
- **Validation strategy:** for every `KotlinType` family covered by TypeMapper unit tests, add a parallel test asserting `KotlinTypeToDottyType.resolve(kt).show == TypeMapper.toScala(kt)` (Dotty `Type.show` produces source-equivalent text). Catches divergence between source-emit and TASTy paths during transition.

**Phase to address:**
**Phase B: TastyEmitter Skeleton** — `KotlinTypeToDottyType` is a prerequisite, not a follow-on. Surface in Phase A research output as a required component.

---

### Pitfall 5: Inline expansion semantics divergence — TASTy preserves bodies, source-emit does not

**Severity:** BLOCKER (semantic-correctness invariant)

**What goes wrong:**
v2.6's `inline def takeIf(predicate: T => Boolean)` is emitted as Scala source, then compiled by Dotty Driver in CompileTestHarness. The compiler retains the inline body in TASTy because that's how `inline def` works — TASTy stores the full AST for inline expansion at downstream call sites. **In TASTy direct-emission, kettle becomes responsible for picking the body tree itself.** Subtle differences:

1. The body tree must be picked AFTER typer phase (with all implicit insertions, type ascriptions, overload resolution baked in). Picking pre-typer trees produces bodies that re-resolve at the downstream call site, picking up DIFFERENT overloads than the v2.6 source-emit baseline.
2. `transparent inline def` — only expressible in TASTy, not in surface syntax for source-emit cases. Kettle could now emit transparent inlines from KCI mutate (currently bug-blocked at v2.6 KCI-FOLLOWUP). But "could" ≠ "should" — transparent inlines cause downstream compile time blowup.
3. `InlineDecompiler.BodyPattern` enum (plugin/.../InlineDecompiler.scala:27-56) currently produces scalameta `Term` nodes via string-parse (`generateBody` → `s"if ($pName(self)) self else null".parse[Term]`). To pickle these as TASTy, they must be re-translated to Dotty AST nodes. Token-level fidelity may not survive (e.g. position info lost — affects debugger source maps).

**Why it happens:**
- TASTy is "semantics-preserving inlining" only if the picked trees are post-typer with precise types. Hand-built Dotty trees from `BodyPattern` interpretations are pre-typer (string + types) — must be re-typed, which requires running typer on synthetic trees inside the plugin.
- Hash-collision hazards (Phase 32 InlineDecompiler hand-template warnings, see v2.5 audit): even in source-emit world, hand-written inline bodies are fragile. TASTy makes them harder to validate because there's no human-readable text to eyeball.
- Kotlin's `mutate` semantic bug (v2.6 KCI-FOLLOWUP) is a current example: `InlineDecompiler` loses `.apply(mutator)` chain step in source. In TASTy form, the bug becomes invisible (no source to audit) until runtime tests fail.

**Specific manifestation:**
- Kettle TASTy-emits `takeIf` with predicate body. Downstream `list.takeIf(_.size > 0)` — at v2.6 baseline this expands to `if (list.size > 0) list else null`. After TASTy direct-emit, expansion produces `if (list.size > 0) list else null.asInstanceOf[List[Int]]` — extra cast inserted at typer time during pickling because the synthetic tree's overload resolution picked the explicit-null variant. Tests catch the discrepancy via brittle exact-string match. OR they don't catch it, and v2.6 callers see different runtime behavior.
- KCI `mutate` semantics bug already manifests at v2.6 source-level; in TASTy form it's harder to discover because the bug is now in pickled bytes, not in scrutinizable Scala source.
- Function2 bridge (`adaptFunctionArg` for arity 2..22): currently the bridge wrappers are written as anonymous-class source (`new kotlin.jvm.functions.FunctionN[...]`). TASTy must emit equivalent class-symbol + method-symbol structure. Mistakes here cascade across all 12+ Function3+ emissions (FUNCN-01..04 in v2.6).

**Prevention:**
- **Round-trip validation as primary gate.** For every TASTy-emitted method, the validation pass must:
  1. Read back the `.tasty` bytes via `tasty-query`.
  2. Render the inline body to a textual form.
  3. Diff against the v2.6 source-emit baseline (modulo expected differences — e.g. precise Type vs erased).
  4. Compile a synthetic call site against the TASTy artifact + assert behavioral equivalence.
- **Dual-emit during transition is mandatory, not optional.** Both source and TASTy emitted side-by-side; auto-strip-on-compile-failure (existing v2.5 pipeline) runs against BOTH; mismatches between source-strip and TASTy-strip are flagged for investigation. Cutover criterion: "for N consecutive runs (N ≥ 50 across the 5-jar matrix), source-emit and TASTy-emit produce semantically-equivalent extensions."
- **Defer `transparent inline def` to v3.1+.** Adds a new degree of freedom; v3.0 should match v2.6 inline expansion behavior exactly. Document in v3.0 anti-patterns.
- **Fix v2.6 KCI-FOLLOWUP `mutate` semantics bug BEFORE TASTy transition.** Bug-fix in source-emit world is auditable; bug-fix in TASTy world requires re-validating pickled bytes. v3.0 milestone-start should include a "v2.6 semantic-bug closure" phase.
- **Position info preservation:** TASTy carries source positions; debugger relies on them. New Dotty AST nodes built from `BodyPattern` must synthesize plausible positions (e.g. point to a virtual "kettle-generated" file) — otherwise debugger steps land on `<no source>`. Use `SourceFile.virtual("kettle-generated:" + className)`.

**Phase to address:**
**Phase C: Inline Body Pickler** (or whatever phase touches `InlineDecompiler` interop). Validation harness in **Phase D: Round-Trip Validator**. KCI-FOLLOWUP closure ideally in a dedicated bug-fix phase before TASTy emission lands.

---

### Pitfall 6: JVM classfile + TASTy pairing — orphan TASTy is unrunnable

**Severity:** BLOCKER

**What goes wrong:**
A `.tasty` file alone is not loadable by the JVM. Scala 3 requires:
1. A `.class` file (JVM classfile) carrying the actual bytecode + a `TASTY` classfile attribute (UUID matching the sibling `.tasty` file's header).
2. The `.tasty` file with matching UUID + same FQN path.

The classfile parser at unpickle time matches UUIDs (per Scala source `scala.tools.nsc.symtab.classfile.ClassfileParser` — Scala 2 reader) / equivalent in Dotty. **UUID mismatch** = unpickler refuses to load the TASTy or refuses to associate it with the classfile → "class file is broken" / "missing TASTy attribute" downstream errors.

JVM signatures encoded in the `.class` file MUST match the types declared in the `.tasty` file (modulo type erasure). Mismatch → ClassCastException at runtime when downstream code calls a generated extension and the JVM dispatches to a method with a different erased signature than TASTy claimed.

**Why it happens:**
- Source-emit world: Dotty Driver's `GenBCode` backend emits classfile + TASTy together as a paired unit. UUIDs match by construction. Kettle never thinks about it.
- TASTy direct-emit world: kettle is now responsible for both. Two emission paths must agree on UUID, method signatures, type erasure choices, generic signature attribute, parameter names, annotation retention.
- Kettle already uses ASM 9.7.1 (per v2.6 BytecodeVerifier). Tempting to roll a hand-emitted classfile in ASM — but ASM doesn't know about Scala-specific erasure rules (e.g. `Int` boxes to `java.lang.Integer` in generic position; `T | Null` erases to `Object` not `null`-aware).

**Specific manifestation:**
- Kettle emits TASTy declaring `def mutate(self: PersistentList[E], mutator: E => Unit): PersistentList[E]`. Hand-rolled ASM classfile emits a method with descriptor `(Lkotlinx/collections/immutable/PersistentList;Lkotlin/jvm/functions/Function1;)Lkotlinx/collections/immutable/PersistentList;` — but TASTy expected `Lscala/Function1;` for the lambda. Downstream call: `ClassCastException: class kotlin.jvm.functions.Function1 cannot be cast to class scala.Function1`.
- UUID generated from `java.util.UUID.randomUUID()` in TASTy header but written wrong byte-order to classfile attribute. Unpickler: `RuntimeException: TASTy file has wrong UUID; expected: ..., found: ...`. ALL kettle-generated extensions silently broken.
- Only TASTy emitted, classfile skipped: extension type-checks at compile time (downstream Scala 3 reads TASTy), but at runtime `NoClassDefFoundError` because there's no `.class` to load.

**Prevention:**
- **Use Dotty's `GenBCode` backend (or `PostProcessor`) for classfile emission.** Don't roll our own with ASM. The existing kettle ASM usage is for READING bytecode (BytecodeVerifier reads Kotlin classfiles); for WRITING Scala-targeted classfiles, use Dotty's machinery. Per Dotty backend internals docs: `codeGen.genUnit(...)` returns paired class + tasty bytes; that's the correct entry point.
- **OR if we must emit classfile via ASM (e.g. for Java-interop extension APIs):** generate the classfile FIRST, compute its UUID byte stream, then pickle TASTy with that UUID. Single source of truth. Add explicit cross-verification: read back classfile attribute + tasty header + assert UUIDs match.
- **Type erasure cross-validation.** For every TASTy-emitted method, run `BytecodeVerifier`-equivalent post-emit check: the JVM descriptor in the classfile must match the erasure of the TASTy declaration. Existing BytecodeVerifier (Kotlin-side) is the inspiration; need a Scala-side counterpart.
- **Inline def special case:** Pure `inline def` has no JVM classfile body needed — inline expansion happens at downstream compile time. But an inline method still has a synthetic JVM signature for the case where it's invoked via reflection or from Java. Verify: kettle's existing v2.6 `inline def` outputs DO emit JVM signatures (Dotty backend always does). TASTy direct-emit must replicate.

**Phase to address:**
**Phase B: TastyEmitter Skeleton** must include classfile emission strategy from day 1. **Phase D: Round-Trip Validator** verifies UUID + signature pairing. **Phase F: Java Interop Validation** confirms classfile signatures match JVM expectations from Java callers.

---

### Pitfall 7: Existing CompileTestHarness obsoletion strategy — don't drop it without a replacement

**Severity:** BLOCKER

**What goes wrong:**
v2.6 CompileTestHarness (plugin/.../CompileTestHarness.scala) is a 600-line two-pass Dotty Driver invocation that compiles emitted source files, captures errors, **strips failing defs from output via scalameta `removeFailingDefs`**, and returns cleaned files. This is the safety-net that delivered "0 compile errors across 5 jars" (v2.6 success gate). It catches:
- Wrong type signatures from KotlinExtensionFunction → Scala translation
- ICEs from Dotty internals (cyclic-ref blockers, classfile encoding bugs)
- Hash-mangled operator dispatch errors
- Generic-threading edge cases

**With TASTy direct-emit, source files no longer exist as the primary artifact.** "Strip failing defs from source via scalameta parse" doesn't translate to TASTy world. Naive replacement: "compile each emitted TASTy + classfile pair separately via Dotty Driver in TASTy-loading mode" — but Dotty Driver doesn't really support "compile against pre-pickled TASTy without re-typing the source." It does support reading TASTy via classpath, then compiling synthetic call sites against it.

Removing CompileTestHarness without replacement = losing the v1.0+ core invariant: "Generator NEVER produces code that doesn't compile."

**Why it happens:**
- TASTy world inverts the testing model. v2.6: emit source → Dotty compiles → on failure, strip & retry. v3.0: emit TASTy directly → no source-strip step possible → must validate before emitting OR validate by attempting to compile a downstream consumer.
- Two-pass harness specifically (wrappers compiled first, extensions compiled with wrappers on classpath) is intricate. v3.0's Pass-1 equivalent would be: emit wrapper TASTy + classfile, put on classpath, then emit extension TASTy (which references wrapper symbols). Dependency order is preserved but the "if pass 1 fails, fall back to type alias" heuristic at CompileTestHarness.scala:233 has no TASTy analogue.
- v2.5/v2.6 `CompileTestFailure` SkipReason path is currently the primary skip-tracking mechanism for last-mile errors. Without an equivalent, every TASTy emission must succeed first time — an unrealistic bar.

**Specific manifestation:**
- v3.0 ships, downstream `sbt example/compile` fails on a single broken extension that would have been auto-stripped by v2.6 harness. Generator output is now NOT self-healing.
- Wrapper-Pass-1 fallback (type alias substitution at CompileTestHarness.scala:233) is critical for v2.5 OPARROW-01 (NEL.apply WrapperCompileFailed pre-existing). Without a TASTy-side fallback, NEL emission breaks the build.
- Pass-2 "Dotty internal `duplicate type Error#21072` assertion under arity-2 admission" (v2.6 Phase 35 deviation #1) is a symptom of Dotty Driver under sbt single-pass compilation; in TASTy direct-emit it becomes a different shape of failure (no Driver invoked, but the same Dotty pickler internals are touched).

**Prevention:**
- **Keep CompileTestHarness as the source-emit legacy path's validator.** v3.0 milestone scope already declares: "Existing source-code generator preserved + reused" (PROJECT.md v3.0 Active scope). Treat CompileTestHarness as part of that legacy bundle.
- **New: TastyValidationHarness.** Mirrors CompileTestHarness shape but operates on TASTy + classfile pairs:
  - Pass 1: validate generated TASTy by re-loading via `tasty-query` or `Dotty.unpickleTrees`. If unpickle fails, the bytes are malformed. Strip the corresponding extension before output.
  - Pass 2: write TASTy + classfile to temp dir; spawn Dotty Driver on a synthetic call-site that touches every emitted symbol; capture errors; map errors back to extension methods; strip failing extensions; re-pickle.
  - Pass 3 (cutover gate): for the same generation, run BOTH source-emit + TASTy-emit; compile via two pipelines; assert both produce same `cleaned` extension count and same skip reasons.
- **Wrapper fallback equivalent.** When TASTy-Pass-1 (opaque type wrapper TASTy) fails, fall back to type-alias TASTy (just `type X = Underlying`) — NOT to source code (which would mix paths). Existing `WrapperGenerator.renderTypeAliasFallback` must get a TASTy-side counterpart.
- **Dual-emit mandatory during transition.** v3.0 DoD includes: "Both source-emit and TASTy-emit paths run; dual gate; cutover only when delta == 0 across N consecutive 5-jar runs."

**Phase to address:**
**Phase D: Round-Trip Validator** — design + implement TastyValidationHarness. **Phase G: Cutover Gate** — define and codify the source-vs-TASTy comparison criterion.

---

### Pitfall 8: WrapperGenerator two-pass dependency order — TASTy classpath ordering subtlety

**Severity:** BLOCKER

**What goes wrong:**
v1.1 introduced a two-pass compile-test: wrapper files (opaque type definitions) compile first; their classes are added to classpath; then extension files compile referencing those wrappers. This is critical for inline-class receivers (Duration, UInt, ULong, UByte, UShort, kotlin.Result\<T>, NEL, etc. — see PROJECT.md "Two-pass CompileTestHarness — v1.1").

With TASTy direct-emit, the equivalent is:
1. Emit wrapper TASTy + classfile.
2. Place output dir on classpath.
3. Emit extension TASTy + classfile that REFERENCE the wrapper TASTy symbols.

The Dotty pickler resolves references by `Symbol` lookup at pickle time. If the wrapper TASTy is not on classpath when the extension pickle is constructed, **the symbol lookup fails silently**, OR the extension TASTy pickles with a placeholder forward-reference that breaks at downstream-unpickle time.

**Why it happens:**
- Dotty's symbol resolution is `Context`-driven; the `Context` carries the classpath. If kettle constructs the emitter Context with only the input Kotlin jars on classpath (not the wrapper output), wrapper symbols are absent.
- Source-emit world: Driver re-resolves symbols every compile invocation; classpath additions between Pass 1 and Pass 2 are honored. TASTy-emit world: pickler is invoked once per "compilation unit" — easier to misconstruct the Context.
- Subtle: even if wrapper TASTy is loadable later, the extension TASTy pickled NOW captures the wrapper symbol's full identity at pickle time. If the wrapper is re-pickled later with a different UUID (e.g. dual-emit + full clean rebuild), the extension's reference breaks.

**Specific manifestation:**
- Phase B "TastyEmitter skeleton" works for kotlin-stdlib (no wrappers needed for plain extensions). Phase E adds Duration receiver — wrapper not on emitter Context's classpath — extension pickled with `TypeRef(<orphan>.Duration)`. Downstream compile: `error: cannot find symbol Duration in package kotlin.time` (because the orphan ref doesn't resolve).
- Two-pass extensions at v2.6 work via CompileTestHarness's deliberate Pass-1-output-on-Pass-2-classpath construction (see CompileTestHarness.scala:304: `extCp = effectiveCp + java.io.File.pathSeparator + tmpWrappersOut.toString`). Equivalent missing in v3.0 → silent breakage.
- Conflicting-class pre-filter (CompileTestHarness.scala:267-282 — Kotlin root-package conflicting classes UByte/UInt/UByteArray): in v3.0, the pre-filter logic must apply BEFORE TASTy emission decides what to pickle, otherwise extensions referencing conflicting types pickle and break downstream.

**Prevention:**
- **Explicit two-phase emit:** Phase 1 emits wrapper TASTy, writes to disk. Phase 2 constructs new emitter Context with wrapper output dir on classpath, then emits extensions. Like CompileTestHarness's two-pass — but at emission time, not at validation time.
- **Early symbol resolution check.** Before pickling each extension, resolve all referenced symbols against the Context. Any unresolved reference = abort & report, don't pickle.
- **Conflicting-class pre-filter at TASTy level.** Port `stripExtensionsReferencingTypes` (CompileTestHarness.scala:386) to a TASTy-equivalent: scan extension's referenced symbols, skip any in conflicting-class set BEFORE invoking pickler.
- **Test fixture:** synthetic two-package emit (one wrapper, one extension referencing the wrapper). Round-trip validate. Catches Context mis-construction immediately.

**Phase to address:**
**Phase E: Wrapper-Extension Two-Phase Emit** — design + implement two-phase TASTy emit with wrapper-first. Pre-filter port in same phase.

---

### Pitfall 9: Relay pattern (Duration / unsigned types) — must encode as type alias TASTy, not fresh class

**Severity:** BLOCKER

**What goes wrong:**
v1.1 + v2.3 relay pattern emits hand-written Scala source like:
```scala
package kotlin.interop
type Duration = Long  // type alias bypasses Dotty cyclic-ref blocker on kotlin.time.Duration.class
```
Plus extensions `def someMethod(self: Duration): Foo`. This is documented in PROJECT.md ("Relay pattern for conflicting classes — v1.1") and is the fix for the Scala 3 Dotty classfile reader cyclic-reference exception on `kotlin.time.Duration` and `kotlin/ranges/ULongProgression`.

In TASTy direct-emit world, the relay must encode as a `TypeAlias` TASTy node (not a fresh `ClassDef`). Dotty's `TypeAlias` is its own AST shape — `Defn.Type` in source maps to `TypeDef(rhs = TypeBoundsTree(lo, hi))` or `TypeDef(rhs = TypeTree(...))` depending on whether it's an opaque alias or transparent alias. Pickler must produce the exact tree shape the Dotty unpickler expects for "transparent type alias on Long."

If the emitter accidentally pickles a fresh `ClassDef Duration` instead of a type alias, the cyclic-ref blocker re-triggers at downstream compile time when Dotty tries to load `kotlin.interop.Duration` AND `kotlin.time.Duration` — now both exist as classes, not as aliases.

**Why it happens:**
- Relay pattern was designed at the source-text level (`type Duration = Long`). Author may not realize the underlying Dotty AST distinction between type alias and fresh class declaration.
- v2.3 ULongRangeSyntax.scala uses 26 hand-written extensions on Long-aliased ULong types — a lot of TASTy emissions to get exactly right.
- WrapperGenerator's `renderTypeAliasFallback` (referenced from CompileTestHarness.scala:235) currently emits source text for type alias substitution; needs TASTy-equivalent that pickles `TypeDef(TypeBoundsTree)` directly.

**Specific manifestation:**
- TASTy-emit Duration relay → downstream `sbt compile` re-triggers Dotty cyclic-ref ICE: "cyclic reference involving class Duration." All v1.1 Duration progress lost.
- Hand-template ULongRangeSyntax (26 methods, runtime/.../ULongRangeSyntax.scala) ports to TASTy and silently picks wrong opcode for `asInstanceOf[Long]` cast removal (v2.4 CLEAN-BOX simplification) — runtime ClassCastException on `300.milliseconds.asInstanceOf[Long]`.
- WrapperCompileFailed fallback path: v3.0 wrapper TASTy fails Pass 1, falls back to a plain `TypeDef(TypeBoundsTree)` — but the boundsTree is mis-constructed, so Pass 2 extensions referencing `Duration` see a different symbol than v2.6 baseline.

**Prevention:**
- **Hand-write the Dotty AST shape for type alias.** Reference: `dotty.tools.dotc.ast.tpd.TypeDef(sym, TypeBoundsTree(EmptyTree, TypeTree(longType), TypeTree(longType)))` (transparent alias) or `Trees.TypeDef(name, TypeTree(longType))` shape. Validate by pickling, unpickling via `tasty-query`, asserting the resulting shape is `TypeAlias`.
- **Round-trip test for Duration relay specifically.** Phase plan must include: "emit `kotlin.interop.Duration` as TASTy alias on Long; downstream compile + use in synthetic test; assert no cyclic-ref error."
- **Reuse v2.6 ULongRangeSyntax + DurationSyntax + ArrayContentEqualsSyntax as reference.** These are hand-written runtime shims, not generated. They stay as Scala source in v3.0 (compiled normally). TASTy direct-emit replaces only the GENERATED extensions, not the runtime shim layer.
- **Document explicitly in v3.0 anti-patterns:** "Don't pickle `class Duration`; pickle `type Duration = Long`. Different Dotty AST shapes."

**Phase to address:**
**Phase E: Wrapper-Extension Two-Phase Emit** + **Phase F: Java Interop Validation**. Type-alias-vs-class distinction codified in `KotlinTypeToDottyType` (Pitfall 4 cross-ref).

---

## Major Pitfalls (MAJOR)

### Pitfall 10: Dual-emit pitfalls — two error surfaces, ambiguous source of truth

**Severity:** MAJOR

**What goes wrong:**
v3.0 mandates dual-emit during transition (PROJECT.md v3.0 scope: "Both TASTy and source emitted side-by-side until cutover criteria met"). Two compilation paths produce two error surfaces:
- Source-emit + Dotty Driver compile → CompileTestHarness produces source errors → strip-and-retry
- TASTy-emit + classfile-pair → TastyValidationHarness produces unpickler/runtime errors → ?-and-retry

**Disagreements between the two paths are inevitable.** Examples:
- Source-emit succeeds, TASTy-emit fails: a typer-time normalization happened in source-emit Driver path that the manual TASTy emitter didn't replicate. Cutover blocked.
- TASTy-emit succeeds, source-emit fails: the source-emit `removeFailingDefs` stripped a method that TASTy-emit kept. Cutover risks shipping broken bytes.
- Both succeed but produce semantically different extensions (e.g. inline body differs by overload resolution): downstream user code behaves differently.

**Why it happens:**
- The two paths have different code-generation primitives. Source-emit relies on scalameta + Dotty Driver compilation. TASTy-emit relies on Dotty internal pickler + custom Type resolver. Drift is the default; agreement requires active cross-validation.
- "Which wins on disagreement?" — easy answer "source-emit wins because it's the v2.6 baseline" but this defers the cutover indefinitely.
- Test surface doubles: every existing test (1266 tests) validates source-emit. New tests validate TASTy-emit. Maintaining both is cost; reconciling failures is cost.

**Specific manifestation:**
- Phase G "Cutover Gate" stalls because of one consistent disagreement: TASTy-emit pickles `mutate` body correctly while source-emit has the v2.6 KCI-FOLLOWUP semantics bug. Author can't decide if cutover means "fix the source-emit bug" or "TASTy-emit becomes new baseline (de facto bug fix)."
- CI runtime balloons: every plugin/test run executes both paths against all 5 jars. 7s/5s/5s parallel runs become 14s/10s/10s. Determinism gate (3 deterministic runs) gets harder to satisfy.
- A new jar is added in v3.1. Author updates TASTy-emit path; forgets source-emit. Six months later somebody disables TASTy emission for a debugging session — the source-emit path has rotted.

**Prevention:**
- **Define cutover criterion EARLY (Phase A).** Concrete: "for the same input, both paths produce the same set of extension method names + same skip reason categorization across all 5 jars, for N=50 consecutive runs." If this is met, source-emit is decommissioned (moved to legacy module, no longer run by default).
- **TASTy-emit is the new source of truth post-cutover.** Source-emit becomes "fallback/Java interop/dual-emit-during-transition" only (per PROJECT.md v3.0 scope). Document this so the cutover criterion is decisive, not endlessly deferred.
- **Disagreement triage protocol:** when paths disagree, the convention is "investigate the discrepancy, don't paper over it." Add a `DualEmitDisagreement` SkipReason that triggers manual investigation, not auto-resolution.
- **Pre-cutover bug-fix sweep:** close v2.6 KCI-FOLLOWUP (mutate semantics bug) BEFORE comparing emissions. Otherwise the comparison is biased.
- **Auto-strip parity:** TastyValidationHarness must implement equivalent of source-emit's `removeFailingDefs`. Without it, dual-emit comparisons are invalid (one side strips, other doesn't).

**Phase to address:**
**Phase A: Library Choice + Cutover Criterion** — must define criterion. **Phase D: Round-Trip Validator** — implement TastyValidationHarness with strip-failing-extensions parity. **Phase G: Cutover Gate** — execute the comparison.

---

### Pitfall 11: TASTy + sbt incremental compile — cache invalidation is undocumented

**Severity:** MAJOR

**What goes wrong:**
sbt incremental compile (`zinc`) tracks classfile + TASTy timestamps + content hashes for change detection. When kettle plugin emits TASTy directly (vs. emitting source that sbt then compiles), zinc's file-watch may not detect kettle as the "compilation step" — kettle output appears as input that's somehow already-compiled. Edge cases:
- Kettle generates TASTy on every clean build; on incremental build, sbt sees TASTy as up-to-date and skips re-emission even when input Kotlin jars changed.
- Or: sbt sees TASTy as a classfile-equivalent and tries to re-compile its "source" (which doesn't exist) — error.
- Or: kettle emits both TASTy and source as separate artifacts; zinc tracks the source as the "input"; TASTy is treated as compile output; incremental works but dual artifacts grow stale (TASTy not regenerated when only the underlying Kotlin metadata changed).

**Why it happens:**
- sbt zinc was designed for source-in / classfile + TASTy-out compilation. "TASTy as output of a non-Scala source step" (kettle's case) is unconventional.
- Kettle currently runs as a forked JVM process producing source files (per PROJECT.md "sbt plugin: Generator runs as forked JVM process"). sbt then compiles those source files via standard Scala 3 compilation. Incremental works because zinc tracks the GENERATED source as input.
- TASTy direct-emit changes the contract: kettle becomes a producer of compile-output-shaped artifacts. Zinc's input/output tracking model doesn't natively express this.

**Specific manifestation:**
- Developer changes kotlin-stdlib version; runs `sbt example/compile`; nothing rebuilds because zinc thinks the existing `.tasty` files are fresh. Subtle bug: extensions are now stale relative to the new stdlib.
- Or: zinc rebuilds everything every time, defeating incremental. CI build time increases significantly.
- Cache invalidation across kettle plugin updates: kettle 3.0.0 → 3.0.1 ships a TASTy fix; user upgrades; zinc doesn't notice the kettle version bumped → stale TASTy persists.

**Prevention:**
- **Treat kettle's TASTy emission as a `compile` task at sbt level.** Use `Compile / sourceGenerators` OR a dedicated `kettleTasty` task with explicit `Compile / unmanagedClasspath` integration. Output dir is part of `(Compile / classDirectory)` augmentation — sbt then tracks it.
- **Or: emit source as primary, TASTy as auxiliary.** This is the dual-emit posture — sbt incremental works as before (tracks source), TASTy is a side-output. Simpler but defers the win of "skip Scala compile step."
- **Explicit cache invalidation key.** Kettle plugin defines a cache key derived from `(kotlinJars contentHash, kettleVersion, scala3Version)`. On any change, force regen. Built-in zinc invalidation cannot detect kotlin-jar-content changes (they're not on the Scala source path).
- **CI test: input perturbation.** Add a CI step that bumps a test-fixture Kotlin jar's content hash and asserts kettle regenerates output. Catches stale-cache bugs.

**Phase to address:**
**Phase H: sbt Plugin Integration** — incremental-compile contract. Test perturbation in **Phase I: Operational Validation**.

---

### Pitfall 12: IDE support — IntelliJ + Metals on generated TASTy without source

**Severity:** MAJOR

**What goes wrong:**
IntelliJ Scala plugin and Metals both READ TASTy for navigation, completion, and decompilation. If kettle emits TASTy without source files, downstream IDE users:
- See generated extensions in completion (good)
- Can navigate to "definition" — goes to TASTy-decompiled view (text reconstructed by IDE from TASTy)
- Cannot see actual generated source (because there isn't one)
- Debugger steps land on `<no source>` for synthesized inline expansions

Metals + IntelliJ have different TASTy-decompilation quality; Metals registers itself as an editor for `.class`/`.tasty`/`.semanticdb` (per Metals docs); IntelliJ has its own decompiler. Kettle-emitted TASTy may decompile awkwardly (lots of synthetic names, missing position info).

**Why it happens:**
- v2.6 generates Scala source files in `example/target/scala-3.8/src_managed/` (or similar) — IntelliJ + Metals see them naturally; navigation goes to readable source.
- v3.0 TASTy-only emission: source files no longer exist (or exist as side-output via dual-emit). IDE navigation degrades to TASTy decompilation.
- Sub-folders of target/ are excluded by default from sbt-managed sources unless explicitly marked (per Metals docs). Need to mark TASTy output dir as managed so IDE picks it up.

**Specific manifestation:**
- Developer using kettle-generated extensions: hovering on `myList.mutate(...)` in IntelliJ shows "Loaded from TASTy" with auto-decompiled body that's not the original Kotlin doc-comment.
- Debugger: stepping into `myDuration.toIsoString` lands on `<no source>` because synthesized position points to `kettle-generated:DurationSyntax` (virtual file).
- Documentation: kettle's "Look at the generated extensions for examples" advice no longer works post-cutover — there ARE no generated source files. Must point to TASTy decompiler view (different per IDE).

**Prevention:**
- **Keep source emission in dual-emit until v3.x stable.** Even after cutover, ship source as auxiliary "documentation artifact" alongside TASTy + classfile. Source goes to `target/scala-3.X/src_managed_kettle/` for IDE consumption; TASTy + classfile is the runtime/compile artifact.
- **Position info quality:** synthesized positions in TASTy MUST point to a virtual file with Kotlin-source path (`kettle-virtual:kotlin/Iterable.kt:42` or similar). IDE decompilation respects positions; Metals can resolve virtual files via `metals.semanticdb` integration.
- **Document in README / PROJECT.md:** "After cutover, generated source files are auxiliary. For runtime/compile use TASTy + classfile. For IDE navigation, both work; for debugger source maps, source-emit must be enabled (default: yes for now)."
- **Smoke test IDE integration:** manual checklist in v3.0 success gate. Open a kettle-using project in IntelliJ + Metals; navigate to a generated extension; verify navigation works; verify hover/completion populated; verify debugger steps into a synthesized inline body and lands on a sensible position.

**Phase to address:**
**Phase I: Operational Validation** — IDE smoke checklist. Documentation in **Phase J: Cutover Documentation**.

---

### Pitfall 13: `T | Null` union-type encoding in TASTy — explicit nulls landmine

**Severity:** MAJOR

**What goes wrong:**
v2.1 introduced nullable receiver extensions: `extension (self: T | Null)` blocks. v2.5 expanded with `Array[X] | Null` in ArrayContentEqualsSyntax.scala. Kettle relies on `-Yexplicit-nulls` (PROJECT.md "Explicit nulls enabled — v1.1"). At TASTy level, `T | Null` is encoded as `OrType(TypeRef(T), TypeRef(Null))` — a union AST node.

Pickling union types correctly requires:
- Both sides as proper `Type` nodes (not strings).
- Order may matter (some unpicklers normalize T | Null to Null | T or vice versa; mismatch could cause subtype check to fail).
- Erasure: `T | Null` erases to `T` (or to `Object` for unbounded T). The classfile descriptor must match this erasure; mismatch = ClassCastException at runtime.
- `Null` is no longer a subtype of AnyRef under explicit nulls (it's a direct subtype of Any); the type tag for Null in TASTy depends on the explicit-nulls compilation mode.

**Why it happens:**
- v2.6 source emission delegates to Dotty Driver — it handles all this. Direct TASTy emission must replicate.
- 16 NullableReceiver methods (v2.1 Phase 11 deferral) + 10 ArrayContentEquals nullable (v2.5 NULLSHIM-01..05) + 4 UArray + 2 CharSequence (v2.5 NULLARG-01..06) = ~32 nullable-receiver extensions in the production scope. Every one is a TASTy emit risk.
- Scala 3.8 standard-library compiled with explicit-nulls enabled — TASTy artifacts now carry union types as standard. Kettle inherits the encoding requirements.

**Specific manifestation:**
- Generated `extension (self: java.util.List[E] | Null) def myMethod` — TASTy emits `OrType(JavaUtilList[E], NullType)`. Downstream compile with `-Yexplicit-nulls` works. WITHOUT `-Yexplicit-nulls`, the OrType is unexpected — Dotty issues warning or error.
- Erasure descriptor: TASTy says `OrType(JavaUtilList[E], NullType)`; classfile descriptor says `Ljava/util/List;` (correct erasure). But generic signature attribute says `Ljava/util/List<TE;>;` — should it indicate nullability? Kotlin `@Nullable` annotation goes on the parameter; Scala has no equivalent at JVM level. Mismatch confuses Java callers using kettle-generated extensions.
- `T | Null` vs `Null | T` order normalization: Dotty 3.7 may emit one order, 3.8 may emit another; TASTy round-trip across versions sees subtype-check failures.

**Prevention:**
- **Use `defn.OrType.apply(T, defn.NullType)` consistently.** Don't roll union construction by hand; delegate to Dotty's `defn.OrType` factory.
- **Cross-version test:** emit nullable extension; round-trip via `tasty-query` on Scala 3.7 + 3.8 + 3.9 (when available); assert subtype check succeeds on all.
- **Explicit-nulls flag in CI:** kettle plugin tests already use `-Yexplicit-nulls` (per PROJECT.md). Downstream consumers may NOT use this flag. Test both consumer modes — kettle's TASTy must work for both.
- **Reuse v2.6 code path for nullability decisions.** `KotlinExtensionFunction.parameter.paramType.isNullable` already drives the v2.6 source emission; same predicate drives TASTy emission. Single source of truth.

**Phase to address:**
**Phase B: TastyEmitter Skeleton** — handle nullable receiver from skeleton onward. **Phase D: Round-Trip Validator** — cross-version test for OrType.

---

### Pitfall 14: Opaque types (Duration, UInt, ULong, UByte, UShort, NEL, Result\<T>) — companion-object reference encoding

**Severity:** MAJOR

**What goes wrong:**
v1.1 + v2.0 + v2.1 introduced opaque type wrappers with inline factory/unwrap living in companion objects. Examples:
- `kotlin.time.Duration`: `opaque type Duration = Long; object Duration { inline def apply(ns: Long): Duration = ns; inline def rawValue(d: Duration): Long = d }`
- Generic: `kotlin.Result[T] = opaque type Result[T] = Any | Null` (v2.0)

In TASTy, opaque types are encoded as `TypeAlias(rhs)` with an `Opaque` modifier flag on the symbol. The companion object references the opaque type via its symbol; inline factory/unwrap methods reference the opaque inside their bodies (where the alias is "transparent" by Scala 3 opaque-type semantics — `o.T = R` inside `object o`).

Pitfalls:
- Forgetting the `Opaque` modifier flag → emitted as transparent type alias → opaque-type semantics lost (callers can substitute `Long` for `Duration` directly, defeating the wrapper's purpose).
- Inline factory/unwrap body pickled with the OUTER (opaque) type rather than the INNER (transparent) type → downstream call site can't see the unwrapping.
- Generic opaque (`Result[T]`): type-param threading through the companion's inline methods. v2.0 NEL-04 confirmed `usesTypeParam` correct in source emission; TASTy needs same threading at AST node level.

**Why it happens:**
- v2.6 source emission: `opaque type Duration = Long` is a literal source string; Dotty parses + types it correctly. TASTy direct-emit: must produce exactly the right `TypeDef` + `Symbol.flags = Opaque` structure.
- Companion-object linkage: `Symbol.companionClass` / `Symbol.companionModule` relationships must be correct in TASTy or downstream symbol resolution returns the wrong companion.

**Specific manifestation:**
- Generated `Duration.apply(1_000_000L)` returns `Long`, not `Duration` (opaque flag missing). All Duration-receiver extensions become callable on plain `Long`, type-erasure confusion.
- `NEL[E].apply(...)` (v2.5 OPARROW-01 deferred to v3) — first opaque-companion extension via WrapperGenerator full-pipeline. v3.0 should close this; TASTy emission MUST get NEL.apply right or the deferral remains.
- Result\<T> companion's `success(t: T): Result[T]` body type-checks at pickle time but at downstream-unpickle, the type-param `T` resolves to a different symbol than expected → ClassCastException at first use.

**Prevention:**
- **Reuse v2.6 WrapperGenerator's wrapper-shape logic.** WrapperGenerator decides "which methods go in companion, which type params, which inline modifiers" — same logic feeds TASTy. Single source of truth.
- **Set `Opaque` flag explicitly.** `Symbol.setFlag(Flags.Opaque)` after creating the type symbol. Add unit test: round-trip emit + unpickle + assert flag present.
- **Companion linkage test:** for each emitted opaque, assert `tpe.classSymbol.companionModule.exists` and the module has the expected inline factory/unwrap members.
- **Defer NEL.apply closure to a dedicated phase.** v2.5 deferred this for a reason (`WrapperCompileFailed("Not found: type E")`); v3.0 must address it via TASTy path with explicit phase + tests, not assume TASTy "automatically fixes" the v2.6 issue.

**Phase to address:**
**Phase E: Wrapper-Extension Two-Phase Emit** — opaque shape pickling. **Phase F: Java Interop Validation** — companion module visibility from Java.

---

### Pitfall 15: kotlin.FunctionN ↔ scala.FunctionN — Dotty has synthetic `scala.Function22`; mapping non-trivial

**Severity:** MAJOR

**What goes wrong:**
v2.6 Function3+ bridge (FUNCN-01..04) generates wrappers like:
```scala
new kotlin.jvm.functions.Function3[A, B, C, R] {
  override def invoke(a: A, b: B, c: C): R = scalaFn(a, b, c)
}
```
This bridges Scala lambdas to Kotlin's FunctionN interfaces. Source-emit world: Dotty Driver compiles the anonymous-class body. TASTy-emit world: kettle emits the synthetic class as a TASTy + classfile pair.

For arity 0..22, both Scala (`scala.Function22`) and Kotlin (`kotlin.jvm.functions.Function22`) define interfaces. They're DIFFERENT types — no inheritance relationship. The bridge wrapper is a NEW class implementing the Kotlin interface, with body delegating to the Scala lambda.

For arity ≥ 23, Scala uses `TupleXXL` representation — there's no `Function23`. Kotlin uses up to `Function22` as concrete interfaces; arity 23+ would need a different mechanism (FunctionN with vararg). v2.6 Phase 35 capped at 22. v3.0 inherits the cap.

**Why it happens:**
- Synthetic class TASTy emission requires a full `ClassDef` AST node + `Template` + member methods + `parents = List(Function3-type)` + flags. Mistakes anywhere → broken bridge.
- Each FunctionN concrete type is an interface; bridge wrapper class must declare `parents` as `Function3` interface. Symbol-resolution at pickle time must find the Kotlin interface (which is on classpath via kotlin-stdlib).
- `invoke` method override: must match Kotlin interface signature exactly (return type, parameter types, generic erasure). Dotty's automatic SAM conversion doesn't apply because Kotlin Function interfaces are not SAMs in Scala's eyes.

**Specific manifestation:**
- Phase 35-equivalent in v3.0: TASTy-emit Function3 bridge fails at pickle time because `kotlin.jvm.functions.Function3` symbol not found in emitter Context (classpath construction error — see Pitfall 8).
- Or: TASTy unpickles cleanly but downstream `myList.foldWith(z, fn)` invocation fails at runtime: `AbstractMethodError: bridge method missing` — the `invoke` method's erasure doesn't match Kotlin's expected signature.
- Phase 35 deviation #1 (CompileTestHarness Pass-2 Dotty internal `duplicate type Error#21072` assertion under arity-2 admission) was a Driver-level ICE in source-emit. In TASTy-emit, the equivalent would be pickler ICE on duplicate-symbol — different surface, same root cause (arity-2 bridge is fragile).

**Prevention:**
- **Reuse v2.6 `functionNWrapper` infrastructure as the source-of-truth shape.** Translate the existing source template to Dotty AST node-by-node. Don't reinvent.
- **Per-arity round-trip test:** emit Function3 / Function5 / Function10 / Function22 bridge; pickle; unpickle via tasty-query; compile a synthetic call site; run; assert correct delegation. v2.6 Phase 35 tests are the regression bar.
- **Arity-2 inline-gate retention:** v2.6 reverted arity-2 widening (Phase 35 deviation #1). v3.0 INHERITS this constraint. Don't try to fix arity-2 in the same milestone — too many coupled risks.
- **Reuse `KotlinFunction3BridgeTest` / `KotlinFunction2BridgeTest` from v2.5/v2.6 example/test as TASTy-emit regression suite.**

**Phase to address:**
**Phase E: Wrapper-Extension Two-Phase Emit** (synthetic class shape + lambda bridge in same emit context). Regression tests stay in `example/src/test/scala/`.

---

### Pitfall 16: Inline body re-translation — `BodyPattern` → Dotty AST nodes

**Severity:** MAJOR

**What goes wrong:**
v2.6 InlineDecompiler.scala produces `BodyPattern` enum cases (Delegation, InvokeThenReturnSelf, InvokeThenReturnResult, ConditionalSelf, Constructor, FieldAccess, ChainedCall, ComparisonConditional). `generateBody` (line 95) renders each as a scalameta `Term` via string-parse:
```scala
s"if ($pName(self)) self else null".parse[Term]
```

For TASTy emission, each `BodyPattern` must become a Dotty AST `Term` (not scalameta) — which IS the AST node-construction work, not a string-parse. A new `InlineBodyToDottyTree(body: BodyPattern, fn: KotlinExtensionFunction)(using Context): Tree` module is required.

Specific edge cases:
- ConditionalSelf: produces `If(Apply(predicate, List(self)), self, Literal(NullConstant))`. Type of the whole expression is `T | Null`. Type ascription on Null literal must be correct.
- ChainedCall: links can have extraArgs (`StaticFieldArg`, `IntConstArg`, `StringConstArg`). Each translates to specific Dotty Tree shapes — `Select(Ident(owner), name)`, `Literal(IntConstant)`, `Literal(StringConstant)`.
- ComparisonConditional: opcode-driven — IF_ICMPEQ/NE/LT/GT/LE/GE → `==`/`!=`/`<`/`>`/`<=`/`>=`. Operator names map to Dotty `nme.EQ`, `nme.NE`, etc. Wrong name → unresolved selection.
- Constructor pattern (DECOMP-01..06 v2.5 — `inputStream`, `elementAt`, `sumOf BigDecimal/BigInteger hand-template`): `New(TypeTree(className), List(args))` — Dotty's New shape.

**Why it happens:**
- 5 BodyPattern variants × ~10 edge cases each = ~50 distinct Tree-shape translations. Each is a small failure surface.
- v2.5 Phase 32 InlineDecompiler hand-template warnings (per problem context) flagged hash-collision hazards — these were brittle in source-emit form; they're brittler in TASTy-emit because there's no source to inspect.
- Position info: scalameta source-emit gives Dotty Driver fresh positions on every parse. TASTy-emit position synthesis is manual; bad positions corrupt debugger source maps (Pitfall 12 cross-ref).

**Specific manifestation:**
- ConditionalSelf for `takeIf`: TASTy emits `If(...)` with `null` literal of type `Null` (not `T | Null`). Downstream user `list.takeIf(predicate).map(...)` fails because `map` not found on `Null`.
- ChainedCall for chained-call decompilation (v2.0 — 96 patterns, 73 verified-inline methods): one of the chain links uses an extraArg `StaticFieldArg` pointing to a Kotlin internal sentinel. TASTy reference can't be resolved → unpickler error at downstream compile.
- Hand-template for `sumOf BigDecimal/BigInteger` (v2.5 DECOMP-04): both overloads must produce distinct TASTy bodies. Dedup `typeKey` (mentioned in v2.5 milestone notes) currently includes type arguments to prevent collapse — same logic applies in TASTy world.

**Prevention:**
- **Mirror `generateBody` case-by-case** in a new `InlineBodyToDottyTree` module. One PR per BodyPattern variant for clean review.
- **Per-pattern unit test:** for every BodyPattern, emit + pickle + unpickle + assert shape. ~50 unit tests, but they catch drift early.
- **Position synthesis convention:** virtual file `kettle-generated:<className>:<methodName>` for every synthesized tree. Helps Pitfall 12 (debugger).
- **Defer ChainedCall + ComparisonConditional to a later phase.** These are the most complex BodyPatterns; v3.0 Phase B should ship Delegation + InvokeThen* + ConditionalSelf first; ChainedCall/ComparisonConditional in subsequent phase. Reduces surface for first TASTy ship.

**Phase to address:**
**Phase C: Inline Body Pickler** — primary work. Phased rollout per BodyPattern.

---

## Minor Pitfalls (MINOR)

### Pitfall 17: Build performance — TASTy emission speed vs source-emit + Dotty compile

**Severity:** MINOR

**What goes wrong:**
TASTy emission may be faster (no Dotty Driver invocation per file) OR slower (per-emission Type resolution + Dotty Context construction overhead) than source-emit + Dotty compile. v2.6 baseline: 3 deterministic plugin/test runs at 7s/5s/5s. Regression past 10s/10s/10s = noticeable; past 20s = blocks parallelExecution determinism gate.

**Why it happens:**
- TASTy-emit avoids Driver setup cost per generation, but adds per-emit Type resolution (which is what Driver does internally during typer).
- Construction of Dotty Context for each emission has overhead (symbol table init, classpath scan).
- Dual-emit during transition runs BOTH paths — at minimum 2x current runtime.

**Specific manifestation:**
- 3 deterministic runs gate (v2.5 v2.6 invariant) breaks because parallel runs become non-deterministic past 15s wall-clock under contention.
- CI build time increases; developer feedback loop suffers.

**Prevention:**
- **Profile early.** Phase B emit-skeleton must include perf measurement: emit one file via TASTy path, time it. Compare to source-emit baseline. If 2x+ slower per-file, investigate before committing to TASTy-only.
- **Single Context for all emissions.** Construct emitter Context once per generator run, reuse across all extension methods. Don't construct per-file.
- **Cache type resolutions.** `KotlinTypeToDottyType` should memoize.

**Phase to address:**
**Phase B: TastyEmitter Skeleton** — initial profile. **Phase I: Operational Validation** — final perf gate.

---

### Pitfall 18: Existing 1266 tests + ≥2003 generated methods — regression bar erodes silently

**Severity:** MINOR (silent erosion, not blocker)

**What goes wrong:**
v2.6 success gate codifies: 349 plugin + 274 runtime + 643 example = 1266 tests; ≥2003 generated methods (re-baselined to ≥2000); avoidable-skip == 0 across 5 jars; 0 compile errors clean build; 3 deterministic parallel runs. v3.0 inherits this bar and must NOT regress.

Risk: dual-emit during transition makes "compare against v2.6 baseline" non-trivial — TASTy-emit path may "skip" methods that source-emit would have kept (or vice versa); skip count drift hides real coverage loss.

**Why it happens:**
- Two emission paths, two skip-tracking surfaces. Sum of "TASTy skips" and "source skips" must be reconciled per method.
- Method-count metric (≥2000) is computed from final output. If TASTy-emit produces 2003 methods AND source-emit produces 2003 methods AND they're the SAME 2003 methods, count is preserved. If TASTy=1990, source=2003, they diverge → which is the new baseline?

**Specific manifestation:**
- Phase G "Cutover Gate" wants to flip primary path to TASTy; method count drops to 1990 (10 silent skips); v2.6 success-gate threshold breaks.
- Avoidable-skip count drifts: source-emit had 0 avoidable across 5 jars (v2.5 hard invariant); TASTy-emit may produce N>0 avoidable due to emission gaps. Cutover blocked until reconciled.

**Prevention:**
- **Per-method coverage parity test:** for every method in v2.6 output, assert presence (by name + signature) in TASTy output. Fail-fast on missing. Gate runs at every PR.
- **Skip-reason parity:** for every skip in v2.6 output, assert TASTy output has same skip with same reason category. Drift is investigation flag, not silent acceptance.
- **Rebaseline thresholds explicitly per phase.** v3.0 should NOT change the ≥2000 threshold downward without phase-level audit + PROJECT.md update.

**Phase to address:**
**Phase G: Cutover Gate** — codify parity tests. **All phases:** assert no method-count or skip-count regression at phase boundaries.

---

### Pitfall 19: Cross-version TASTy emission attempts — maintenance trap

**Severity:** MINOR (anti-pattern; flag explicitly)

**What goes wrong:**
Author tries to emit TASTy compatible with multiple Scala 3 minor versions from a single kettle build. E.g. "kettle-plugin compiles against Scala 3.8.3 but emits TASTy at version 28.7-0 so it works for 3.7+ users."

This is technically possible (TASTy is forward-compatible — newer compiler reads older TASTy) but operationally a trap: kettle now must avoid using ANY Type / Tree shape that's specific to 3.8 (e.g. context functions, named tuples, new opaque encodings introduced in 3.8). The set of "safe" shapes shrinks per minor; maintenance cost grows.

**Why it happens:**
- Reasonable-sounding optimization: "emit as old as possible to support most users." Backfires because every shape kettle emits must be checked for "is this 3.7-compatible?"

**Prevention:**
- **Anti-pattern in v3.0 doc.** "We do NOT attempt cross-Scala-version TASTy. We cross-publish kettle per Scala minor."
- **Use `TastyFormat.MajorVersion` + `.MinorVersion` from runtime — match the embedded compiler's version exactly.** No manual version constants.

**Phase to address:**
**Phase A: Library Choice + Cutover Criterion** — explicit anti-pattern entry.

---

### Pitfall 20: Bare-TASTy distribution (Scala 3 only) — Java interop breaks

**Severity:** MINOR (anti-pattern; v3.0 scope already excludes this)

**What goes wrong:**
Author proposes "kettle-generated artifacts are Scala-3-only; ship `.tasty` files without `.class` companions." Saves disk space; matches some Scala-3-pure libraries' distribution model.

**This breaks Java interop.** Java callers can't read `.tasty`; they expect `.class` files with method signatures. v2.6 Constraint (PROJECT.md): "Distribution: TASTy + classfile (Scala 3 + Java interop). Bare-TASTy distribution explicitly out of scope for v3.0."

**Why it happens:**
- Misreading Scala docs that mention Scala 3 libraries shipping TASTy as "the public API representation."
- Underestimating Java interop importance: kettle wraps Kotlin libraries (kotlin-stdlib, arrow, etc.), and downstream may consume from Java services.

**Prevention:**
- **Anti-pattern in v3.0 doc.** Explicit: "We always emit `.class` + `.tasty` paired. Bare-TASTy is not supported."
- **Test: Java consumer.** Phase F validates: Java code can call kettle-generated extension via JVM dispatch. If only `.tasty` exists, Java fails with NoClassDefFoundError.

**Phase to address:**
**Phase A: Library Choice + Distribution Model** — explicit constraint.

---

## Phase-Specific Warnings

| Phase Topic | Likely Pitfall | Mitigation |
|-------------|---------------|------------|
| Phase A: Library Choice + Cutover Criterion | Pitfalls 1, 2, 19, 20 — version coupling, custom serializer trap, cross-version trap, bare-TASTy trap | Lock posture: cross-publish per Scala minor; use Dotty internal pickler; TASTy + classfile always paired |
| Phase B: TastyEmitter Skeleton | Pitfalls 3, 4, 6, 13 — Dotty internal API instability, Type resolution, classfile pairing, T \| Null encoding | Facade pattern from day 1; `KotlinTypeToDottyType` as prerequisite; use `GenBCode` for classfile; reuse v2.6 nullable predicate |
| Phase C: Inline Body Pickler | Pitfalls 5, 16 — inline expansion semantics, BodyPattern → Dotty AST | Dual-emit + diff-against-baseline; per-BodyPattern unit tests; defer ChainedCall/ComparisonConditional to subsequent phase |
| Phase D: Round-Trip Validator | Pitfalls 7, 10, 18 — CompileTestHarness obsoletion, dual-emit disagreement, regression bar erosion | TastyValidationHarness mirrors v2.6 source-strip behavior; explicit cutover criterion; per-method parity test |
| Phase E: Wrapper-Extension Two-Phase Emit | Pitfalls 8, 9, 14, 15 — classpath ordering, relay pattern, opaque encoding, FunctionN bridge | Two-phase emit with wrapper-output-on-classpath; type-alias TASTy for relay; reuse v2.6 WrapperGenerator shape; per-arity round-trip tests |
| Phase F: Java Interop Validation | Pitfalls 6, 14 — classfile signatures, opaque companion visibility | Java-call smoke test against generated extensions; companion-module visibility check |
| Phase G: Cutover Gate | Pitfalls 5, 7, 10, 18 — semantic divergence, harness obsoletion, dual-emit disagreement, regression bar | Concrete criterion; pre-cutover bug-fix sweep (KCI-FOLLOWUP closure); parity gates |
| Phase H: sbt Plugin Integration | Pitfall 11 — incremental compile cache invalidation | Treat kettle as Compile task; explicit cache key; CI input-perturbation test |
| Phase I: Operational Validation | Pitfalls 11, 12, 17 — incremental, IDE, perf | IDE smoke checklist; perf measurement; cache invalidation test |
| Phase J: Cutover Documentation | Pitfalls 7, 12, 19, 20 — operational reality, IDE behavior, anti-patterns | README + PROJECT.md updates; explicit anti-pattern list |

## Anti-Pattern Registry (v3.0 Explicit DO-NOT-DO)

| Anti-Pattern | Why Avoid | What To Do Instead |
|--------------|-----------|---------------------|
| Custom TASTy serializer from scratch | Long-tail edge case trap; Dotty internal AST changes per minor | Use `dotty.tools.dotc.core.tasty.TastyPickler` directly; couple to one Scala 3 minor per kettle build (Pitfall 2) |
| Cross-Scala-version TASTy compatibility shim | Set of "safe" Type/Tree shapes shrinks per minor; maintenance cost grows | Cross-publish kettle per Scala 3 minor (Pitfall 19) |
| Bare-TASTy distribution (Scala 3 only, no `.class`) | Java interop breaks; runtime NoClassDefFoundError | Always emit `.class` + `.tasty` paired (Pitfall 20) |
| Replace scalameta usage entirely in legacy module | scalameta still useful for source-emit fallback path | Keep scalameta for legacy path; new TASTy path uses Dotty AST nodes (Pitfall 4) |
| Drop classfile companion | Java callers can't read `.tasty`; runtime NoClassDefFoundError | Pair TASTy + classfile via `GenBCode` or controlled UUID match (Pitfall 6) |
| Emit TASTy without ANY validation step | v2.6 invariant "Generator NEVER produces code that doesn't compile" lost | TastyValidationHarness with strip-failing-extensions parity to source-emit harness (Pitfall 7) |
| Hardcode TASTy major/minor version | Forward-incompat breaks on Scala 3 patch upgrade | Read from `TastyFormat.MajorVersion`/`.MinorVersion` at runtime (Pitfall 1) |
| Drop CompileTestHarness without replacement | Loses 600 lines of v1.0+ safety-net logic | Keep CompileTestHarness for legacy path; build TastyValidationHarness for new path (Pitfall 7) |
| Defer cutover criterion to "we'll know when we see it" | Cutover stalls indefinitely; dual-emit becomes permanent | Define concrete criterion in Phase A (Pitfall 10) |
| Fix v2.6 KCI-FOLLOWUP `mutate` semantics bug AFTER TASTy cutover | TASTy emission inherits the bug; bug-fix in pickled bytes is not auditable | Close KCI-FOLLOWUP BEFORE TASTy emission ships (Pitfall 5) |
| Use scalameta `Term` for TASTy emission | scalameta is source-text; Dotty pickler needs Dotty Type objects | Build `KotlinTypeToDottyType` resolver as prerequisite (Pitfall 4) |
| Roll classfile via ASM 9.7.1 (existing kettle dep) | ASM doesn't know Scala-specific erasure rules | Use Dotty's `GenBCode` backend (Pitfall 6) |
| Emit `transparent inline def` in v3.0 | Adds new degree of freedom; downstream compile-time blowup | Defer to v3.1+; v3.0 matches v2.6 expansion exactly (Pitfall 5) |
| Skip dual-emit phase | No way to verify TASTy parity with source-emit baseline | Mandatory dual-emit during transition; cutover gate as DoD (Pitfall 10) |

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| 1: TASTy version coupling | LOW (per kettle release) | Fix `TastyFormat.MajorVersion` reference; cross-publish per minor; CI matrix |
| 2: Custom serializer trap | HIGH | Discard custom code; pivot to Dotty internal `TastyPickler`; restart Phase B |
| 3: Dotty internal API drift | MEDIUM (per Scala 3 minor) | Add per-version source dir; rewrite facade; CI gate prevents regression |
| 4: TypeMapper string output | MEDIUM | Build `KotlinTypeToDottyType` resolver; thread `Context` through emitter |
| 5: Inline expansion divergence | HIGH | Bug-fix sweep; dual-emit + diff-against-baseline; per-pattern tests |
| 6: Classfile pairing | HIGH | Switch to Dotty `GenBCode`; UUID cross-validation; type-erasure post-emit check |
| 7: CompileTestHarness obsoletion | HIGH | Build TastyValidationHarness with strip-failing parity |
| 8: Wrapper classpath ordering | MEDIUM | Two-phase emit with explicit Context refresh between phases |
| 9: Relay pattern as fresh class | HIGH (re-triggers v1.1 cyclic-ref ICE) | Pickle `TypeDef` not `ClassDef`; round-trip Duration test |
| 10: Dual-emit disagreement | HIGH (cutover blocker) | Define cutover criterion; bug-fix sweep; auto-strip parity |
| 11: sbt incremental cache | MEDIUM | Explicit cache key; treat kettle as Compile task; CI perturbation test |
| 12: IDE TASTy support | LOW | Keep source as auxiliary; virtual-file positions |
| 13: T \| Null union encoding | MEDIUM | Use `defn.OrType.apply`; cross-version round-trip |
| 14: Opaque companion encoding | MEDIUM | Set `Opaque` flag; companion linkage tests; reuse WrapperGenerator shape |
| 15: FunctionN bridge | MEDIUM | Per-arity round-trip; reuse v2.6 functionNWrapper as template |
| 16: BodyPattern → Dotty AST | HIGH (50 distinct cases) | Per-pattern PRs; per-pattern unit tests; defer complex patterns |
| 17: Build perf regression | LOW | Single Context per run; cache Type resolutions |
| 18: Regression bar erosion | MEDIUM | Per-method parity test; per-skip-reason parity test; explicit thresholds |
| 19: Cross-version trap | LOW (anti-pattern; refuse it) | Cross-publish per minor (Pitfall 1) |
| 20: Bare-TASTy trap | LOW (anti-pattern; refuse it) | Always pair classfile + TASTy (Pitfall 6) |

## "Looks Done But Isn't" Checklist for v3.0

- [ ] **Cross-publish CI matrix:** Scala 3.7, 3.8, 3.9 (when avail) green per kettle release; each emits + consumes own TASTy with `TastyFormat.MajorVersion`/`.MinorVersion` of the embedded compiler (Pitfall 1)
- [ ] **No custom serializer:** all TASTy emission via `dotty.tools.dotc.core.tasty.TastyPickler` + `TreePickler`; facade pattern for version isolation (Pitfalls 2, 3)
- [ ] **`KotlinTypeToDottyType` resolver:** unit-tested for every type family covered by v2.6 TypeMapper (Pitfall 4)
- [ ] **Inline body re-translation:** `BodyPattern` → Dotty AST module exists; per-pattern unit tests pass; ChainedCall + ComparisonConditional explicitly deferred or covered (Pitfall 16)
- [ ] **Classfile + TASTy paired:** every emission produces both; UUID matches; type erasure verified post-emit (Pitfall 6)
- [ ] **TastyValidationHarness:** strip-failing parity with v2.6 CompileTestHarness; two-pass (wrapper-first) preserved (Pitfalls 7, 8)
- [ ] **Type alias TASTy for relay:** Duration / unsigned types pickle as `TypeDef`, NOT `ClassDef`; round-trip test (Pitfall 9)
- [ ] **`Opaque` flag set:** for every opaque type wrapper; companion linkage verified (Pitfall 14)
- [ ] **FunctionN bridge per-arity tested:** Function3, 5, 10, 22 round-trip; KotlinFunction3BridgeTest + KotlinFunction2BridgeTest still green (Pitfall 15)
- [ ] **`T | Null` encoding:** `defn.OrType.apply` used; cross-version test passes; explicit-nulls flag combo tested (Pitfall 13)
- [ ] **Dual-emit during transition:** both source + TASTy emit; cutover criterion defined and tested (Pitfall 10)
- [ ] **v2.6 KCI-FOLLOWUP `mutate` semantics bug closed BEFORE cutover:** otherwise TASTy inherits the bug invisibly (Pitfall 5)
- [ ] **Per-method coverage parity:** for every v2.6-emitted method, present in v3.0 TASTy output by name + signature (Pitfall 18)
- [ ] **Per-skip-reason parity:** TASTy skip categorization matches v2.6 source-emit categorization across 5 jars (Pitfall 18)
- [ ] **5-jar avoidable-skip == 0 invariant preserved:** TASTy emit doesn't introduce new avoidable skip categories (v2.5 hard invariant)
- [ ] **3 deterministic parallel runs:** both source-emit + TASTy-emit paths pass parallelExecution := true; perf within 2x v2.6 baseline (Pitfall 17)
- [ ] **IDE smoke test:** IntelliJ + Metals navigation works on v3.0 output; debugger steps land on sensible positions (Pitfall 12)
- [ ] **sbt incremental works:** input perturbation test passes; cache invalidation key includes Kotlin jar content hash (Pitfall 11)
- [ ] **Java interop preserved:** `.class` file present alongside every `.tasty`; Java caller invokes generated extension successfully (Pitfalls 6, 20)
- [ ] **No `transparent inline def` in v3.0:** all inline emissions match v2.6 expansion behavior (Pitfall 5)
- [ ] **Existing 1266 tests + ≥2003 method count preserved:** v3.0 success gate inherits v2.6 thresholds; explicit re-baseline if changed (Pitfall 18)

## Sources

- [Scala 3 Binary Compatibility (official docs)](https://docs.scala-lang.org/scala3/reference/language-versions/binary-compatibility.html) — TASTy version format `<major>.<minor>-<experimental>`; forward-compat rule `x1 >= x2` (HIGH confidence, official)
- [State of the TASTy reader and Scala 2.13 ↔ Scala 3 compatibility](https://www.scala-lang.org/blog/state-of-tasty-reader.html) — Scala 3.8 incompat wall; 2.13 reader stops at 3.7 (HIGH confidence, official)
- [scala-lang/_posts/2026-02-20-state-of-tasty-reader.md](https://github.com/scala/scala-lang/blob/main/_posts/2026-02-20-state-of-tasty-reader.md) — Scala 3.8 stdlib regime change (HIGH confidence)
- [TASTy Files in Scala 3 (Baeldung)](https://www.baeldung.com/scala/scala-3-tasty) — TASTy format overview, classfile + TASTy pairing rules (MEDIUM confidence, secondary source)
- [An Overview of TASTy (Scala docs)](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — Inspector API; tasty-query as analysis library (HIGH confidence, official)
- [scala/scala3 — dotty/tools/dotc/core/tasty directory](https://github.com/scala/scala3/tree/main/compiler/src/dotty/tools/dotc/core/tasty) — `TastyPickler.scala`, `TreePickler.scala`, `PositionPickler.scala`, `AttributePickler.scala`, `CommentPickler.scala`, `TastyUnpickler.scala`, etc. NO `@stable` / `@public` annotations visible — all internal (HIGH confidence on file list; MEDIUM on stability since explicit annotations not inspected)
- [tasty-query (scalacenter)](https://github.com/scalacenter/tasty-query) — read-only TASTy analysis; NOT an emission library (HIGH confidence, official)
- [Inline (Scala 3 metaprogramming reference)](https://docs.scala-lang.org/scala3/reference/metaprogramming/inline.html) — inline body preservation in TASTy; semantics-preserving inlining requirements (HIGH confidence, official)
- [Stucki — Semantics-Preserving Inlining for Metaprogramming (PDF)](https://biboudis.github.io/papers/inlining-scala20.pdf) — TASTy serialized AST + β-reduction at inline expansion time (HIGH confidence, peer-reviewed paper)
- [inline methods that use summonFrom/summonInline break TASTy compatibility (issue 16313)](https://github.com/scala/scala3/issues/16313) — concrete example of inline-body TASTy fragility (HIGH confidence)
- [Backend Internals (Scala 3)](https://dotty.epfl.ch/docs/internals/backend.html) — `GenBCode` workflow; `codeGen.genUnit(...)` returns paired class + tasty bytes (HIGH confidence, official)
- [Changes in Compiler Plugins (Scala 3)](https://docs.scala-lang.org/scala3/reference/changed-features/compiler-plugins.html) — research plugin scope; standard plugin runsAfter Pickler (HIGH confidence, official)
- [Build tools issues discovered by binary breakage changes (issue 22890)](https://github.com/scala/scala3/issues/22890) — concrete example of internal-API binary breakage (HIGH confidence)
- [Scala 3.4.0 and 3.3.3 LTS released](https://www.scala-lang.org/blog/2024/02/29/scala-3.4.0-and-3.3.3-released.html) — TASTy version compatibility error message improvements; 3.3.2 LTS-incompatibility bug as precedent (HIGH confidence)
- [Implementing Scala.js Support for Scala 3](https://www.scala-lang.org/2020/11/03/scalajs-for-scala-3.html) — scala-js precedent: uses Dotty internal pickler API; cross-publishes per Scala 3 minor (HIGH confidence)
- [Opaque Type Aliases: More Details (Scala 3)](https://docs.scala-lang.org/scala3/reference/other-new-features/opaques-details.html) — opaque companion module rules; transparency inside companion scope (HIGH confidence, official)
- [Explicit Nulls in Scala 3 (medium)](https://ayushm4489.medium.com/explicit-nulls-in-scala-3-9aa9cdb6b10c) — `T | Null` union encoding; Null no longer subtype of AnyRef (MEDIUM confidence, secondary)
- [Metals — IDE TASTy support (scalameta docs)](http://scalameta.org/metals/docs/editors/vscode/) — `.tasty`/`.class`/`.semanticdb` decompilation; IDE behavior on generated artifacts (HIGH confidence, official)
- [IntelliJ Scala Plugin 2021.3 — TASTy reader](https://blog.jetbrains.com/scala/2021/11/30/intellij-scala-plugin-2021-3/) — TASTy decompiler enhancements (HIGH confidence)
- [Scala 3 on Gradle: forward-incompat error message](https://lightrun.com/answers/scalapb-scalapb-scala-3-on-gradle-this-tasty-file-was-produced-by-a-more-recent-forwards-incompatible-release) — concrete forward-incompat error shape (MEDIUM confidence, secondary)
- Local verification: `plugin/src/main/scala/kotlininterop/CompileTestHarness.scala` (600+ lines, two-pass + auto-strip) — HIGH confidence
- Local verification: `plugin/src/main/scala/kotlininterop/InlineDecompiler.scala:27-200` (BodyPattern enum + generateBody using scalameta `Term.parse`) — HIGH confidence
- Local verification: `.planning/PROJECT.md` v1.1 + v2.5 + v2.6 constraints (Duration/ULongProgression Dotty cyclic-ref blockers; relay pattern; opaque types; FunctionN bridge) — HIGH confidence
- Local verification: `.planning/MILESTONES.md` v2.0 Scala 3.8.3 upgrade; v2.5 Phase 32 InlineDecompiler hand-template; v2.6 Phase 35 deviation arity-2 retention; v2.6 KCI-FOLLOWUP mutate semantics bug — HIGH confidence
- Local verification: `.planning/milestones/v2.6-MILESTONE-AUDIT.md` (KCI-FOLLOWUP, FUNCN-FOLLOWUP, arity-2 retention) — HIGH confidence

---
*Pitfalls research for: kettle v3.0 — TASTy direct-emission added to existing v2.6 source-emitting generator*
*Researched: 2026-05-04*
*Carries forward all v2.5/v2.6 pitfalls; this doc focuses on TASTy-specific surface*
