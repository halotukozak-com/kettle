# Feature Research — v3.0 TASTy Generation

**Domain:** Kotlin-to-Scala 3 extension generator — replace Scala source emission with direct TASTy + classfile emission
**Researched:** 2026-05-04
**Confidence:** HIGH for parity-matrix and anti-feature surface (anchored to existing v2.6 generated output verified by `find` + `wc` against `example/target/.../kotlin-interop/`); MEDIUM for "TASTy enables" speculation (Scala 3 docs confirm capabilities but no production precedent of *external* TASTy emitters exists — see Adjacent Libraries §); HIGH for volume estimate (1574 def emissions counted in current build output, not projected).

---

## Scope Recap (vs Prior Milestones)

This is a **subsequent milestone** on top of a working v2.6 baseline. v1.0..v2.6 already shipped:

- ≥2003 generated extension methods across 5 production jars (kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io, kotlinx-collections-immutable). Verified count via `grep -E "^\s+def " example/target/scala-3.8.3/src_managed/main/kotlin-interop/*.scala | wc -l` = **1574 unique `  def` emissions** in current build (≥2003 includes runtime shims + KCI alias variants). Use 1574 as the *source-emission baseline def count* for parity audit; use 2003 as the *milestone gate floor*.
- Function0..Function22 lambda bridges (`adaptFunctionArg` + `functionNWrapper` at CodeGenerator.scala lines 902 / 1215).
- InlineDecompiler with 5 patterns (Constructor, Delegation, ChainedCall, ComparisonConditional, ConditionalSelf, InlineBody) + sumOf hand-template.
- WrapperGenerator opaque-receiver relay (Duration, UInt/ULong/UByte/UShort + UArrays, Arrow Memoization caches, ULongRange/UIntRange runtime relay).
- `KotlinScalaConversion[Scala, Kotlin]` typeclass + companion-derived bidirectional `Conversion[*]` givens.
- `ArrayContentEqualsSyntax` + `ULongRangeSyntax` runtime shims (hand-written, NOT generator output).
- CompileTestHarness via Dotty Driver API (Pass 1 wrappers → Pass 2 extensions, auto-strips failing defs).
- Skip reasons fully categorized; **avoidable == 0** hard invariant across 5 production jars.

v3.0 **replaces the source-emission step** with TASTy bytecode emission. Source generator moves to a `legacy` module/marker, **kept reusable**. Output distribution = TASTy + classfile pair (Scala 3 + Java interop).

This file answers FEATURES questions only — STACK (driver/library choice), PITFALLS (TASTy-version churn, Dotty internal API breakage), ARCHITECTURE (TASTy emission pipeline component map) are separate research files.

---

## 1. Public API for TASTy Emission Users

### What kettle users actually see

| Surface | v2.6 Today (Source emission) | v3.0 Target (TASTy emission) | Delta |
|---------|------------------------------|------------------------------|-------|
| **sbt build setup** | `sourceGenerators in Compile += generateKotlinExtensions.taskValue` (build.sbt:81-129); produces `*.scala` files in `target/scala-3.8.3/src_managed/`; downstream `Compile/compile` re-compiles them. | `sourceGenerators` step replaced with `Compile/products`-side-effecting task that writes `*.tasty` + `*.class` directly into `target/scala-3.8.3/classes/`. No Scala source files appear in `src_managed/` for the primary path. (Dual-emit during transition: BOTH paths active.) | New task name (e.g. `generateKotlinExtensionsTasty`) + classpath-output instead of source-output |
| **Downstream `import`** | `import kotlin.interop.*` resolves via compiled `*.scala` → `*.class` + `*.tasty` round-trip | `import kotlin.interop.*` resolves directly against pre-compiled `*.tasty` + `*.class` (same end state — Scala 3 always emits TASTy alongside classfiles, so consumer view is invariant) | **ZERO consumer-visible change.** This is the headline guarantee. |
| **Generated method call site** | `mySeq.foldIndexed(0)((i, acc, x) => ...)` — extension resolution via TASTy attribute on classfile | Identical | **ZERO.** TASTy was already the consumer-side resolution mechanism for Scala 3-emitted source; this milestone removes the Scala source intermediary, not the TASTy. |
| **Inline expansion at call site** | Source emits `inline def`; downstream callsite-rewrites the inlined body during *consumer* compilation | TASTy emits `inline def` with full body preserved in TASTy (per scala-lang.org TASTy overview); downstream callsite-rewrites identically | **ZERO consumer-visible change for correctly-emitted inlines.** Risk: emitting an `inline def` whose TASTy body fails the consumer-side typer. See Pitfall §1.1 in PITFALLS.md. |
| **Compile-time error attribution** | Errors point to `target/scala-3.8.3/src_managed/main/kotlin-interop/<file>.scala:line:col` — debuggable | Errors point to `kotlin-interop/<file>.tasty` with synthetic position info — **less debuggable** unless TASTy `Position` section carries source-name attribution. | **DEGRADATION.** Mitigation: keep source emission alive via dual-emit + `--print-trees` flag for local debugging; investigate TASTy synthetic position semantics (research deferred to v3.0 phase 2). |
| **IDE jump-to-definition** | IntelliJ + Metals follow source via SemanticDB sidecar files (Scala-source-aware) | IntelliJ / Metals follow TASTy directly (this is *already* how they navigate compiled libraries today — e.g. cats-core has no source on classpath, navigation works) | **ZERO consumer-visible change** for IDE navigation; LIKELY DEGRADATION for source-of-truth viewing (no .scala to scroll). Mitigation: ship sources jar alongside compiled artifacts. |
| **Runtime shim API surface** | `KotlinScalaConversion[S,K]`, `ULongRangeSyntax`, `ArrayContentEqualsSyntax`, `DurationSyntax`, `SequenceForComprehension` — hand-written Scala source in `runtime/` | **UNCHANGED.** Runtime module remains source-emitted (it is hand-written, not generator output). v3.0 only changes the *generated* output path. | **ZERO.** |
| **sbt plugin task user invokes** | `sbt example/compile` → triggers source-gen as part of `Compile/compile` dependency chain | Identical task wiring; only the underlying step shifts | **ZERO** for the user; substantial for the build script |
| **publishLocal artifact contents** | jar contains `*.class` + `*.tasty` (+ optional `*.scala` source) for generated extensions | Identical jar layout — the `*.tasty` was already there in v2.6, just produced via source-compile rather than direct emit | **ZERO** — this is the goal: **compiled artifact is byte-equivalent shape** |

**Verdict:** End-user experience is **functionally identical**. The pitch isn't UX — it's pipeline simplicity, faster generation (no Scala typer round-trip), and access to TASTy-only Scala 3 features (§3 below).

### Build configuration delta (concrete)

```scala
// v2.6 (current)
example / Compile / sourceGenerators += Def.task {
  generateKotlinExtensions.value  // produces target/.../src_managed/*.scala
}

// v3.0 (new — illustrative; STACK.md will lock library choice)
example / Compile / compile := (example / Compile / compile)
  .dependsOn(generateKotlinExtensionsTasty)  // produces target/.../classes/*.tasty + *.class
  .value

// Dual-emit transition flag
example / kotlinInteropEmitMode := EmitMode.Tasty   // or EmitMode.Source / EmitMode.Both
```

The `EmitMode.Both` toggle is the **transition deliverable** — both pipelines produce output side-by-side; user picks via setting; default flips from `Source` to `Tasty` once cutover criteria are met.

---

## 2. Feature Parity Matrix

Every feature shipping on the source-emission path **must** work on TASTy emission. This is the regression bar. Confidence ratings reflect: HIGH = TASTy spec explicitly covers; MEDIUM = should work but no precedent; LOW = unknown until prototype.

| # | Feature | v2.6 Source-emission shape | TASTy-emission requirement | Complexity | Confidence | Reuses |
|---|---------|-----------------------------|----------------------------|------------|------------|--------|
| 1 | **Extension methods on regular receivers** (e.g. `extension [T](self: Iterable[T]) def foldIndexed(...)`) | `Defn.Def` inside `Defn.ExtensionGroup`, scalameta-emitted at CodeGenerator.scala:~1100 | Emit TASTy `EXTENSION` + `DEFDEF` nodes with `EXTENSIONMETHOD` flag (per Dotty `TastyFormat.scala`); receiver is the leading parameter | MEDIUM | HIGH — TASTy format specifies `EXTENSIONMETHOD` flag explicitly | CodeGenerator dedup, TypeMapper, BytecodeVerifier (all reusable as IR providers) |
| 2 | **Extension methods on opaque-type receivers** (`extension (self: Long) def isFinite(): Boolean = _DurationRelay.\`isFinite-impl\`(self)` from Duration relay) | `extension (self: Long)` block in `_durationInterop` companion, `_root_`-prefixed reflective dispatch via `_DurationRelay` proxy | TASTy: opaque type alias is `TYPEDEF` with `OPAQUE` flag + bounds; companion module `MODULEDEF` carries the relay; extension is `DEFDEF` with `EXTENSIONMETHOD` flag receiving `Long` (the underlying type, since opaque is transparent inside its companion) | HIGH | MEDIUM — TASTy supports OPAQUE flag (verified in TastyFormat.scala) but encoding the *companion-relay pattern* (extension declared on Long globally, not inside opaque companion) is a non-trivial pickling exercise. Pre-existing pattern uses `package kotlin.interop` namespace + `_root_.kotlin.time.DurationKt$.foo-impl(self)` reflection — generator must emit the same shape in TASTy. | WrapperGenerator's structural decisions (which classes get opaque, alias-fallback, conflicting-class relays) are reusable as **policy module**; emission becomes IR construction |
| 3 | **Extension methods on `T \| Null` receivers** (e.g. `extension [T](self: java.lang.Iterable[T] \| Null) def firstOrNull(): T \| Null`) | Source: `Type.ApplyInfix` with `\|` operator, emitted with `-Yexplicit-nulls` tolerance | TASTy: `OR` type tag (opcode 95, per `TastyFormat.scala`) wrapping `T` and `Null`. Explicit-nulls flag must be encoded in compilation unit attributes. | MEDIUM | HIGH — Scala 3 docs confirm union types are TASTy-native (`OR` type tag) | TypeMapper's nullability annotation reading; CodeGenerator.partition for nullable-with-args |
| 4 | **Inline `def` with decompiled bodies** (sumOf hand-template, takeIf, let, run, with, mutate, inputStream, elementAt, ConditionalSelf, ChainedCall, ComparisonConditional, InlineBody) | `inline def` modifier + scalameta `Term.Block` body containing the decompiled expression tree. Currently 5+ pattern decompilers in InlineDecompiler. | TASTy: `INLINE` flag (opcode 9) on DEFDEF, body pickled as a normal RHS expression tree. The tree is an **untyped structure that gets typed by consumer's typer** at expansion time — same as source-emitted inlines. | **HIGH–RESEARCH** | MEDIUM — TASTy's INLINE flag is documented; what's untested is whether kettle's *synthesized* inline body trees (built from JVM bytecode disassembly, not from typed Scala source) survive the consumer typer. Source emission has the typer's blessing because `*.scala` is type-checked during gen; TASTy emission must construct a tree the consumer typer accepts. **This is the highest-risk feature in the matrix.** | InlineDecompiler's bytecode-pattern recognition is reusable; the AST produced must shift from scalameta `Term` to Dotty `tpd.Tree` (typed) |
| 5 | **Operator symbols** (`+`, `-`, `*`, `/`, `%`, `==`, `!=`, `<`, `>`, `&&`, `\|\|`, unary `-`, `compareTo`-derived `Ordering[T]`) | Twin emission: `def plus(other)` + `def +(other)` for non-relay receivers (Phase 16 verdict); `compareTo` triggers `given Ordering[T]` at package level (v2.1) | TASTy: identical — emit two DEFDEFs with NAME entries `plus` and `+` (TASTy operator name encoding is just a NAME with operator chars; no special tag). `Ordering[T]` given is a regular VALDEF with `IMPLICIT` flag and synthetic body. | MEDIUM | HIGH — operator names are just NAME table entries in TASTy | CodeGenerator's Phase-16 emit-rule policy (twin emission for non-relay only); MetadataReader's `kotlinOperatorMethods` set |
| 6 | **Function0..Function22 lambda bridges** (Phase 33/35 widening; non-inline arity 3..22 admitted) | scalameta emits `new kotlin.jvm.functions.Function$arity[Any...] { def invoke(_a0: Any, ...): Any = paramName(_a0.asInstanceOf, ...) }` at CodeGenerator.scala:~1215 | TASTy: anonymous class → `TYPEDEF` (anon class symbol) with `SUPERCALL` to `kotlin.jvm.functions.Function$arity`; inner `DEFDEF` for `invoke`. The name-mangled cast (`asInstanceOf`) is `TYPEAPPLY(SELECT(p, "asInstanceOf"), Any)` — vanilla. | HIGH | MEDIUM-HIGH — the bytecode shape currently emitted is straightforward Scala. TASTy must emit the *typed* form, not the source form; anonymous-class symbol allocation via Dotty's NameKind is the unknown. | functionNWrapper string template becomes IR template; arity dispatch via case-class is identical |
| 7 | **Type-parameter threading** (Result[T] generic opaque, KCI generics like `PersistentList[T]` extending `kotlin.collections.List[T]`, raw-generic guards via `hasUnboundTypeParams`) | Source emits `extension [T](self: Result[T]) def isSuccess: Boolean = ResultKt.isSuccess-impl(self)` — type params declared on extension group | TASTy: TYPEDEF for opaque alias with TYPEPARAMS; extension's DEFDEF carries TYPEPARAMS bound list; receiver type is `APPLIEDtype(Result, [T])`. Standard. | MEDIUM | HIGH — TASTy's TYPEPARAM handling is the same shape used by every Scala 3 library on Maven Central | TypeMapper's `usesTypeParam` recursion; WrapperGenerator's generic-receiver handling for Result[T]/NEL[T] |
| 8 | **WrapperGenerator opaque-type wrappers** (UArray, UByte, UInt, ULong, UShort, Result, NEL, NES, AtomicMemoizationCache, ConcurrentMapMemoizationCache, ValueTimeMark) | Source emits `opaque type X = Underlying` + `inline def X(raw: Underlying) = raw` factory + companion methods; type-alias fallback if opaque fails compile | TASTy: TYPEDEF with `OPAQUE` flag pointing to underlying; companion MODULEDEF with factory DEFDEF marked `INLINE`. Type-alias fallback is just emitting TYPEDEF without OPAQUE flag. | HIGH | MEDIUM — the structure is well-understood TASTy; the **two-pass compile-test** that decides between opaque-vs-alias must continue to work, which is awkward when there's no source for the consumer to compile. **See PITFALLS.md** for the harness-replacement question. | WrapperGenerator's policy decisions reusable; **CompileTestHarness fate is OPEN** (STATE.md decision: TBD via research) |
| 9 | **Opaque-relay objects** (`_durationInterop`, `_uByteInterop`, `_uIntInterop`, `_uLongInterop`, `_uShortInterop`, `_uByteArrayOpsInterop`, etc. — 12 relay files in current output) | Source emits `package kotlin.interop` with `object _xxxInterop:` containing `extension (self: Underlying) { def methodA(): T = _XxxRelay.\`methodA-impl\`(self); ... }`. The relay object inside contains private reflective dispatch via `setAccessible(true)`. | TASTy: PACKAGEDEF for `kotlin.interop`; nested MODULEDEF for `_xxxInterop`; nested EXTENSION block; reflection invocation tree is `APPLY(SELECT(_XxxRelay, "isFinite-impl"), [self])`. The `\`name-impl\`` backtick-quoted method names are NAME entries with the literal hyphen — **NAME table allows arbitrary UTF-8** (verified in TastyFormat: NAME = LongInt + UTF8). | HIGH | MEDIUM — backtick-quoted hyphenated names work in Scala source via parsing; in TASTy they're just NAME entries. **Untested:** does the consumer's TASTy reader accept an EXTENSIONMETHOD whose name contains `-`? Per format spec yes; per Dotty implementation needs verification. | WrapperGenerator's relay generation policy reusable wholesale |
| 10 | **`@deprecated` redirects** (DeprecatedRemoved + FacadeReplacedByOrNull paths emit redirector with `@deprecated` annotation; v2.1 emits Kotlin @Deprecated as Scala @deprecated) | Source emits `@deprecated("msg", "since") def foo(): T = ...redirect...` | TASTy: ANNOTATION on DEFDEF, body is APPLY referencing `scala.deprecated` constructor. Standard. | LOW | HIGH — TASTy ANNOTATIONS section is well-documented | Annotation reader unchanged; emission is structural |
| 11 | **Companion-name relay** (`_durationInterop`, `_uByteInterop`, etc. providing namespace shelter) | Just a regular `object` Defn.Object in scalameta | TASTy: MODULEDEF with proper module-class symbol (every Scala object emits both a MODULE class and a VAL of that class type) | LOW | HIGH | Existing emission policy reusable |
| 12 | **`given Ordering[T]`** (companion-level synthetic, derived from compareTo when present — v2.1) | Source emits `given Ordering[T] = Ordering.fromLessThan((a, b) => a.compareTo(b) < 0)` (or similar) | TASTy: VALDEF with `GIVEN`+`IMPLICIT` flags, RHS is APPLY chain to `Ordering.fromLessThan`. Standard. | LOW | HIGH | CompareToDetector + emission policy reusable |
| 13 | **Boxed type mapping for primitive arrays** (Boolean → java.lang.Boolean in container positions) | TypeMapper.javaContainerPrimitiveBoxing rule | TASTy types directly use `java.lang.Boolean` ClassRef — no syntactic distinction needed | LOW | HIGH | Wholesale reuse |
| 14 | **JVM overload resolution** (BytecodeVerifier disambiguates same-name static methods by signature) | Filter + select highest-arity match before emission | Same — verifier informs IR construction; doesn't affect TASTy semantics | LOW | HIGH | Wholesale reuse |
| 15 | **Inline class -impl static dispatch** (`def toIsoString(): String = DurationKt.\`toIsoString-impl\`(self)`) | Source: SELECT on `kotlin.time.DurationKt` companion → method whose name contains `-impl` | TASTy: APPLY(SELECT(NamedRef(DurationKt$, "toIsoString-impl"), self)). NAME entry contains literal `-impl`. | LOW | HIGH | TypeMapper + BytecodeVerifier registries reusable |
| 16 | **`KotlinScalaConversion[S,K]` typeclass + companion-derived givens** | Hand-written runtime in `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala`; NOT generator output | **UNCHANGED — out of v3.0 scope.** Runtime module continues source emission. | N/A | N/A | N/A |
| 17 | **`ULongRangeSyntax` / `DurationSyntax` / `ArrayContentEqualsSyntax` / `SequenceForComprehension`** | Hand-written runtime shims in `runtime/src/main/scala/kotlin/interop/` | **UNCHANGED.** | N/A | N/A | N/A |
| 18 | **CompileTestHarness Pass-1 (wrappers) → Pass-2 (extensions)** with auto-strip-failing-defs | Driver API loop: try compile, on failure remove the def from source, retry | TBD per STATE.md decision. Options: (a) preserve source-driver harness (run on legacy path only); (b) round-trip TASTy reader-writer (emit, read back via tasty-query, compare); (c) typer-only validation (typecheck IR before pickling); (d) hybrid with source-mode fallback for ambiguous cases. **OPEN — see ARCHITECTURE.md.** | RESEARCH | LOW | Source-driver harness reusable for option (a); option (c) is new code |
| 19 | **Skip-reason categorization + avoidable == 0 invariant** | Per-method classification in CodeGenerator + WrapperGenerator; emitted to skip-report and gated by SkipReductionTest | TASTy emission must classify the same skip reasons (avoidable vs inherent). The bytecode-verification, metadata-availability, and wrapper-compile-failure decisions are unchanged. | LOW | HIGH | Wholesale reuse — it's a policy layer above emission |
| 20 | **Two-section skip report (avoidable / inherent), generated method count assertions** | Stderr stream from GeneratorMain + MilestoneGateTest assertions | Identical — these are reporter outputs, not emission concerns | LOW | HIGH | Wholesale reuse |

### Parity hard-bar (regression check, MUST hold)

- Every test in `KotlinFunction2BridgeTest.scala`, `KotlinFunction3BridgeTest.scala`, `DurationSyntaxTest.scala`, `ArrayContentEqualsSyntaxTest.scala`, `KotlinKciSmokeTest.scala`, plus the 643 example tests, **must pass against the TASTy-emitted artifact** unchanged.
- `MilestoneGateTest` GATE-03 floor `≥2000` generated methods must hold (currently 2003; budget no regression).
- 5-jar `avoidable skip count == 0` invariant must hold.
- 0 compile errors on clean build of `example` against TASTy artifact.

---

## 3. What TASTy Enables (vs Source)

### Newly possible

| Feature | Why source emission can't do it (or does it badly) | Why TASTy can | Complexity to actually adopt | Yield |
|---------|---------------------------------------------------|---------------|------------------------------|-------|
| **`inline transparent def`** with type-refinement at call site | Source CAN emit `transparent inline def` syntactically. The blocker is constructing the *body* such that the consumer typer derives a more-specific return type than the declared one. From bytecode metadata alone, the generator can't reason about which bodies will narrow types — the safe declaration is always the broadest. So today kettle emits non-transparent `inline def` and the consumer sees the declared return type. | TASTy carries the typed body. If kettle constructs a typed RHS where the inferred type is narrower than the declared (e.g. a literal-singleton type), the TRANSPARENT flag in TASTy lets the consumer's typer use the narrower type. | RESEARCH — kettle has no machinery to construct typed bodies that benefit from this. **Likely yields ZERO new methods in practice** without infrastructure that doesn't exist yet (a Kotlin-bytecode-to-typed-tree elaborator). | **0 in MVP.** Defer indefinitely; possible v3.x research topic |
| **Match types** (`type Foo[X] = X match { case Int => String; case _ => Int }`) | Source CAN emit match types. Kettle has no use case in the v2.6 Kotlin extension surface — Kotlin's type system has no equivalent to discriminate. | Same — TASTy is the *encoding* not the *generator*. | N/A | **0.** Out of scope. |
| **Implicit function types `(=> T)`** | Source CAN emit them. Kotlin has nothing equivalent. | Same. | N/A | **0.** Out of scope. |
| **Compile-time `summon[X]` resolution captured in TASTy** | Source: `inline def foo() = summon[X].method` — works fine, `summon` is a Scala 3 builtin. TASTy preserves the call. Source emission is fully capable. | Identical capability. | N/A | **0.** Not a TASTy-only feature. |
| **Whitebox macros** (return type depends on argument values at compile time) | Macros require quasiquote interpreters and typed tree manipulation at consumer-side; generator-side macro emission would need the entire scala3-staging toolchain and is a different project | TASTy has macro-expansion machinery in METHOD\_OF\_INLINING / ARGSEQ but kettle doesn't construct macro bodies | HIGH-RESEARCH | **0.** Out of scope per STATE.md. |
| **Smaller distributed artifact** (no Scala source) | v2.6 publishes both `*.scala` AND compiled `*.tasty` + `*.class`; jar size dominated by classfiles, source is small | TASTy-only path skips writing source files; saves disk on `target/` (~30-50% of `src_managed/` size — measure in phase) but published-jar size is ~unchanged (jars don't ship `*.scala`) | LOW | **MARGINAL.** Build-time disk savings only; no runtime/distribution benefit. |
| **Faster downstream compilation** | Each consumer recompiles Scala source generated by kettle — ~1574 method emissions × Dotty typer cost. On `example/test`, `Compile/compile` runs full Dotty against generated source (~5-10s of ~30s wall clock). | TASTy-emitted code skips consumer-side typer for kettle's contributions — Dotty reads pre-pickled TASTy directly. **Estimated savings: 3-7s per consumer compile** based on `example/test` 7s baseline. | RESEARCH-confirm | **MEDIUM-HIGH UTILITY** — the actual win for end users. Quantify in phase 0 spike. |
| **Pipeline simplicity** (no Scala typer round-trip in generator) | v2.6 generator pipeline = MetadataReader → TypeMapper → CodeGenerator (string emit) → Dotty Driver typer (compile-test) → fix → repeat. The compile-test step is ~30% of generator wall time per `MilestoneGateTest` profiling. | TASTy emission can typecheck IR directly via Dotty's typer-as-library (`TyperPhase` or `Typer` symbol) without going through the file-roundtrip. **Estimated savings in plugin/test: 2-3s on baseline 5-7s.** | RESEARCH | **MEDIUM UTILITY** for developers iterating on the generator. |
| **Reaching extension methods for Java-only consumers** | Source emission produces `*.scala`; Java consumers can't import Scala extensions directly (require companion-object-method syntax `kotlin.interop.package$.MODULE$.foldIndexed(self, ...)` which Java can call). TASTy doesn't change this — it's a Scala 3 language feature, not a TASTy feature. | Identical limitation. | N/A | **0.** TASTy doesn't help Java consumers — that requires an extra `*$package` companion emission, orthogonal. |
| **Cross-compile to Scala 2** | Source emission CAN backport-emit Scala 2 syntax (`implicit class` instead of extension). Kettle doesn't, by design (Scala 3 only). | TASTy has a Scala 2 reader (`tasty-reader-for-scala-2`) but it's lossy and Scala 2.13.x feature — not a generation pathway. | N/A | **0.** Out of scope. Scala 2 is not a target. |

### Verdict on TASTy advantages

The pitch for v3.0 is **NOT** access to TASTy-only Scala 3 features (transparent inlines, match types, etc.) — kettle has no machinery to take advantage of them, and Kotlin's type system doesn't surface them as opportunities anyway.

The **real** pitch is **pipeline simplicity + faster generation/consumer compile**:
- Eliminating the source → typer → file roundtrip step in the generator
- Eliminating typer cost for kettle's ~1574 generated methods on every consumer compile
- Reducing reliance on the source-string emission's brittleness (whitespace, formatting bugs in scalameta printing for edge cases)
- Closing the door to source-emission bugs (scalameta printer issues, formatting, escaping) by shifting to direct IR construction

These are **real but modest** gains. The milestone's strategic justification rests on (a) demonstrating kettle can emit TASTy at all (knowledge gap closure for the Scala/Kotlin interop space), (b) freeing future milestones from source-emission limitations, and (c) the source generator becoming a *legacy reference* rather than primary path.

---

## 4. Anti-Features (Must NOT Add)

| # | Anti-Feature | Why It's Tempting | Why Avoid | Detection |
|---|--------------|-------------------|-----------|-----------|
| A1 | **User-facing TASTy editing API** (allow consumers to mutate kettle's emitted TASTy) | "It's just an IR — let users patch it" | TASTy is **binary** and version-locked to Scala 3.X. Any user-facing edit API becomes a maintenance contract that breaks on every Dotty internal change. The right level of customization is the **input side** (Kotlin metadata filters, generator config) not the output. | If the milestone scope adds an `EmittedTasty.modify(_)` API, reject. |
| A2 | **Bytecode-level optimization in TASTy** (constant folding, dead-code elimination, peephole) | "While we're at it, optimize" | Dotty's backend already does this on its way from TASTy → bytecode. Duplicating in kettle = re-implementing the Scala 3 compiler. | Reject any phase that adds an "optimize" step between IR construction and pickling. |
| A3 | **Cross-version TASTy emission** (emit TASTy compatible with multiple Scala 3 minor versions simultaneously) | "Support Scala 3.6, 3.7, 3.8 from one build" | Each Scala 3 minor version uses a distinct TASTy minor version (3.0.0 → 28.0; 3.4.0 → 28.4; 3.8.x → 28.8 per scala-lang.org). Forwards compatibility is **not guaranteed** — a TASTy file from Scala 3.4 may not be readable by 3.3. Trying to emit "compatible TASTy" requires understanding the full TASTy version-divergence matrix per opcode, which is a maintenance trap. **Choose ONE Scala 3 minor as target.** | Reject any phase plan that targets multiple TASTy version emit. |
| A4 | **Dual TASTy output for old + new Scala 3** (publish artifacts compiled against multiple Scala 3 versions in same jar) | "MiMa-style cross-version safety" | Adds a publish-time matrix multiplication of artifacts. The consumer-side tooling already handles this via cross-build (`crossScalaVersions`). Don't bake into kettle. | Reject any milestone scope that publishes more than one TASTy version per artifact jar. |
| A5 | **TASTy-only distribution** (drop classfiles, ship only `*.tasty`) | "Smaller artifact size" | Java interop **requires** classfiles (Java doesn't read TASTy). Kettle's downstream surface includes Java consumers (Scala 3 + Java mixed projects). Per STATE.md decision: distribution = **TASTy + classfile**, NOT TASTy-only. | Reject any phase plan that proposes classfile-free distribution. |
| A6 | **Source-redundant features** (re-implement features that source emission already does fine, just to "have a TASTy version") | "TASTy-native means TASTy implementation" | Source emission is the **regression bar**; if a feature works in source emission and consumer behavior is identical for TASTy, the work is *re-implementation*, not new feature. Anti-pattern: pretending re-implementation is "new feature work." | All v3.0 phase plans must distinguish: "regenerate this feature on TASTy path" (parity work) from "new feature only TASTy supports" (additive work). The latter list is **EMPTY** per §3 above. Be honest about that. |
| A7 | **Whitebox macro emission** | "TASTy enables macros" | Macros require typed-tree manipulation at consumer compile time. Kettle has zero macro infrastructure. Adding it is a separate multi-milestone project, not a v3.0 deliverable. | Reject any plan that adds quasiquote interpretation. |
| A8 | **Direct edit of consumer's TASTy** (emit TASTy that overrides existing library symbols) | "Override stdlib for X reason" | TASTy union: if multiple libraries claim the same fully-qualified name, the consumer typer picks one (typically classpath order). Any deliberate override pattern is fragile and surfaces as runtime conflict. **Never emit TASTy whose fully-qualified symbol path collides with kotlin-stdlib or any production-scope jar.** | Same v2.x invariant — `internalPackages` filter + `unsupportedReceiverTypes` already enforce. Reject any plan that loosens these for "reason X". |
| A9 | **Replace InlineDecompiler with "just emit reflective dispatch"** | "Inline bodies are hard to construct as typed trees — punt" | Inline-decompiled bodies are a major v2.0/v2.5 feature (5+ patterns, ~25+ verified-inline methods including sumOf, takeIf, let, run, with, mutate). Reverting to reflective dispatch = REGRESSION. | Per parity matrix #4 (HIGH–RESEARCH): the InlineDecompiler IR target must shift from scalameta to typed Dotty trees, NOT removed. |
| A10 | **Eliminate the runtime module** | "TASTy can replace KotlinScalaConversion typeclass + ULongRangeSyntax shims" | Runtime is HAND-WRITTEN Scala that uses Scala 3 typeclass derivation + cyclic-ref bypass tricks. Replicating in TASTy emission would re-encode hand-tuned solutions to Dotty bugs. **Out of v3.0 scope per parity matrix #16-17.** | Reject any plan that proposes removing runtime/. |
| A11 | **Dual maintenance forever** (keep both source-emission and TASTy-emission as primary paths indefinitely) | "Why pick one?" | Doubles the test surface, doubles the bug count, doubles the doc burden. Per STATE.md: **dual-emit is TRANSITION, not steady state.** Cutover criteria + sunset timeline must be in v3.0 success gate. | If milestone close-out fails to define cutover criteria, the milestone is incomplete. |
| A12 | **Best-effort TASTy emission for failing cases** (emit TASTy with `?` for types we can't infer) | "Dotty has a 'best effort compilation' mode for IDE use" | Best-effort TASTy is an IDE feature for representing partially-typed code during user editing — it's NOT a publishing format. Consumer compilation against best-effort TASTy fails. | Reject any plan that proposes emitting unverified/incomplete TASTy. The avoidable-skip == 0 invariant remains: a method either generates correctly OR is skipped, never partially. |

---

## 5. Volume Estimates

### Baseline (v2.6 source emission, verified)

| Source | Count | Method |
|--------|-------|--------|
| `^\s+def ` lines in `example/target/.../kotlin-interop/*.scala` | **1574** | `find … -name "*.scala" -exec grep -E "^\s+def " {} + \| wc -l` |
| MilestoneGateTest GATE-03 floor (production count + headroom) | **≥2000** | Locked in v2.6 GATE-03 ratchet |
| Distinct generated extension methods + relay defs + wrapper companion methods | **2003 (current shipped)** | Per v2.6 close-out PROJECT.md line 102 |

### Post-TASTy projection

| Path | Expected count change | Rationale | Confidence |
|------|----------------------|-----------|------------|
| **Pure parity** (every v2.6 method also in TASTy artifact) | **0 net change** in MVP | This is the regression bar. Anything below is a parity bug. | HIGH |
| **Removed source-emission corner cases** (methods that compiled-then-stripped via CompileTestHarness fail-strip behavior) | **0** new exposures | The fail-strip behavior is a function of *consumer-side* type checking, which is identical between source-and-TASTy paths. If a method can't be typed by the consumer typer, it can't be pickled successfully either. | HIGH — same typer downstream |
| **Newly enabled by TASTy** (operations source can't express) | **0–small** in MVP | §3 above — kettle has no machinery to exploit transparent inlines, match types, etc. | HIGH |
| **Coverage that source pipeline blocked due to compile-test stripping** | **POSSIBLE small unlock** | Some v2.6 methods may have been stripped by Pass-2 due to scalameta source-emission idiosyncrasies (formatting that confuses Dotty's parser). If TASTy emission bypasses source parsing entirely, these *might* unlock. | LOW — speculative; phase 1 spike will measure |
| **Methods stripped due to scalameta printer bugs / quoting issues** | **POSSIBLE small unlock** | Backtick-quoted `-impl` names, anonymous-class syntax in functionNWrapper — anywhere scalameta source-printing has imperfect round-trip, TASTy direct emission skips the printer. | LOW — speculative |
| **NEL.apply via WrapperGenerator full-pipeline integration** (deferred from v1.1, kept as v3 candidate per PROJECT.md OOS line 128) | **+1–3 methods** | The Phase 29-06 Branch A diagnostic showed NEL.apply emits at generator level but `WrapperCompileFailed("Not found: type E")` strips at full-pipeline. TASTy direct emission may sidestep this if the underlying issue was a source-form artifact. | LOW — investigate in v3.0 phase 0 spike |
| **Operator symbols on relay-type inline class receivers** (deferred per PROJECT.md OOS line 129 — Phase 16 diagnostic shows source-form collides with built-in `Long.+`/`Int.+`) | **+0** likely | This is a *Scala language* collision (extension-method resolution rules), not a source-emission artifact. TASTy emission has the same resolution rules. NOT unlockable by TASTy. | HIGH — confirmed structural |

### Final volume target for v3.0 success gate

| Metric | v2.6 floor | v3.0 floor | Rationale |
|--------|-----------|-----------|-----------|
| Generated method count from TASTy path | N/A | **≥2000** (matches v2.6 GATE-03) | Hard parity invariant |
| Generated method count from source path (during dual-emit) | 2003 | **≥2000** unchanged | Source path remains until cutover |
| Avoidable skip count across 5 jars | 0 | **0** | v2.5 hard invariant carries forward; per STATE.md decision |
| Compile errors on clean build of `example` against TASTy output | 0 | **0** | Hard invariant |

**Important caveat:** the 1574 `def ` count is a *lower bound* — extension blocks consolidate `def`s under one `extension (self: T)` block, and some methods (relay-impls in object body, package-level functions) don't appear with the leading-spaces pattern. The 2003 number from PROJECT.md is the authoritative shipped count.

---

## 6. Adjacent Libraries — Has Anyone Done This Before?

Honest answer: **no production precedent for external direct TASTy emission of bridge libraries**. Search across GitHub, Scala Center, VirtusLab, Twitter/rsc, scalapy yielded:

| Project | What they do | Did they emit TASTy directly? | Lesson for kettle |
|---------|--------------|-------------------------------|-------------------|
| [scala/scala3 (Dotty itself)](https://github.com/scala/scala3) | Reference TASTy producer — emits TASTy as final phase of normal compilation | YES — internally via `TastyPickler` + `TreePickler` (compiler/src/dotty/tools/dotc/core/tasty/). NOT a public API. | The internal API is the only viable production path. Stability is **NOT guaranteed across Dotty minor versions** — STACK.md must lock the binding. |
| [scalacenter/tasty-query](https://github.com/scalacenter/tasty-query) | TASTy READER (compiler-independent semantic analyzer for TASTy files) | NO emission, only reading. | Useful for **round-trip validation** of kettle's TASTy output (alternative to compile-test harness — STATE.md decision option (b)). |
| [scala-center/tasty-mima](https://github.com/scalacenter/tasty-mima) | Binary-compatibility checker over TASTy | NO emission, only reading + comparing. Built atop tasty-query. | Same — useful for verification, not generation. |
| [scala/scala (Scala 2.13 TASTy reader)](https://github.com/scala/scala/blob/2.13.x/doc/internal/tastyreader.md) | Allows Scala 2.13 to read TASTy from Scala 3 libraries — no emission, partial reading | Read-only; deprecated/being-deemphasized post-Scala-3.8 (per scala-lang.org Feb 2026 blog). | Confirms direction of travel: Scala 2.13 ↔ Scala 3 bridging shifts to ABI compat at the binary level, not TASTy translation. |
| [twitter/rsc](https://github.com/twitter/rsc) (Issue #21 "Consider making a TASTY backend") | Fast Scala 2 reference compiler — proposed but never built TASTy emission | No — issue still open, never implemented. | Even Twitter's compiler infrastructure team didn't ship external TASTy emission. **Reflects difficulty.** |
| [scala-js/scala-js Scala 3 support](https://www.scala-lang.org/2020/11/03/scalajs-for-scala-3.html) | Scala.js linker for Scala 3 — translates TASTy and SJSIR (parallel IRs) | Scala.js linker READS TASTy via Dotty's pickling format; it does NOT emit TASTy. Its own IR is sjsir, a separate format. | Even Scala.js — the most TASTy-adjacent production project — chose to NOT do direct TASTy emission. They added a pickler-side hook into Dotty rather than a standalone emitter. **Significant signal.** |
| [scalapy/scalapy](https://github.com/scalapy/scalapy) | Python ↔ Scala 3 bridge, Facade typeclass derivation | NO — uses regular Scala 3 source emission for bridge facades; no TASTy direct. | Production Scala 3 bridge libraries use source emission. Kettle would be the **first** to direct-emit. |
| [Mark Hammons' "Metadata types with Scala 3"](https://mhammons.hashnode.dev/metadata-types-with-scala-3) | Hashnode post; uses Scala 3 macros for compile-time metadata | Macro-based, not generator-based; reads TASTy via reflection API | Different problem domain (compile-time metadata reflection, not bridge-library generation). |
| [VirtusLab "Mine Scala 3 compiler metadata via TASTy"](https://virtuslab.com/blog/mine-scala-3-compiler-metadata-tasty-files/) | Read TASTy of compiled Scala libraries to extract API surface | Read-only. | Useful as inspiration for tooling around v3.0 output verification; not a direct precedent. |
| [lampepfl/dotty-macro-examples](https://github.com/lampepfl/dotty-macro-examples) | Examples of low-level reflection API for compile-time tree construction | Macro-time tree construction; trees pickled by the standard pipeline. NOT external TASTy emission. | Demonstrates that typed-tree construction is feasible inside a Quotes context; outside a Quotes context (which is kettle's situation — generator runs as standalone JVM, not as a macro inside a Scala compile) is significantly harder. |
| [Pickler PR #4955 lampepfl/dotty](https://github.com/lampepfl/dotty/pull/4955) | "Output .tasty files in Pickler phase" | Internal compiler PR — adds emission of `.tasty` files alongside `.class` for normal compilation | Confirms `.tasty` files are first-class output of Dotty's standard pipeline. **External emission would replicate this pipeline-ending step.** |
| [Best Effort Compilation (Dotty docs)](https://dotty.epfl.ch/docs/internals/best-effort-compilation.html) | IDE feature: emit TASTy-like files even on type errors | Internal IDE feature; produces files in `META-INF/best-effort/` | Anti-pattern marker (per A12) — best-effort TASTy is NOT a publish path. |

### Synthesis

- **Direct external TASTy emission is unprecedented** among production libraries. Even Scala.js — which has parallel-IR experience and direct compiler-team participation — chose to add a Dotty-pickler hook rather than emit TASTy externally.
- The **only viable approach** is binding to Dotty's internal `TastyPickler` + `TreePickler` API. This is **not a stable public API** — it ships in `dotty.tools.dotc.core.tasty.*` and may break on every Scala 3 minor version. STACK.md must lock the binding strategy and version target.
- **Round-trip verification** via tasty-query is the most production-ready validation alternative (option (b) in STATE.md compile-test-harness fate). Tasty-query is compiler-independent and stable.
- **Kettle is the first attempt** at this. Risk: HIGH; novelty: HIGH; potential payoff: pipeline simplicity + speed (§3) + groundbreaking position in the Scala/Kotlin interop space.

---

## 7. Feature Categorization Summary

| Feature | Category | Complexity | Yield (delta vs v2.6) | TASTy-IR-specific? |
|---------|----------|------------|----------------------|--------------------|
| Parity: extension methods on regular receivers | TABLE STAKES | MEDIUM | 0 (parity) | No — same shape |
| Parity: extension methods on opaque-type receivers | TABLE STAKES | HIGH | 0 (parity) | No — same shape |
| Parity: extension methods on `T \| Null` receivers | TABLE STAKES | MEDIUM | 0 (parity) | No — TASTy native union |
| Parity: inline def with decompiled bodies | TABLE STAKES | **HIGH–RESEARCH** | 0 (parity); risk of regression | **YES** — bytecode-pattern → typed Dotty tree (not scalameta) |
| Parity: operator symbols (`+`, `-`, etc.) | TABLE STAKES | MEDIUM | 0 (parity) | No — names are just NAME entries |
| Parity: Function0..22 lambda bridges | TABLE STAKES | HIGH | 0 (parity) | Mostly — anon-class symbol allocation in TASTy is the unknown |
| Parity: type-parameter threading (Result[T], generics) | TABLE STAKES | MEDIUM | 0 (parity) | No |
| Parity: WrapperGenerator opaque types + alias-fallback | TABLE STAKES | HIGH | 0 (parity) | Partial — alias-fallback decision currently uses CompileTestHarness; replacement is open question |
| Parity: opaque-relay objects (`_durationInterop`, etc.) | TABLE STAKES | HIGH | 0 (parity) | No |
| Parity: `@deprecated` redirects | TABLE STAKES | LOW | 0 (parity) | No |
| Parity: companion-name relay namespace shelter | TABLE STAKES | LOW | 0 (parity) | No |
| Parity: `given Ordering[T]` from compareTo | TABLE STAKES | LOW | 0 (parity) | No |
| Parity: skip-reason categorization + avoidable == 0 invariant | TABLE STAKES | LOW | 0 (parity) | No — policy layer above emission |
| **CompileTestHarness fate** (preserve / replace / hybrid) | **TABLE STAKES — DECISION** | RESEARCH | varies | **YES — TASTy-IR-specific decision** |
| Faster generation (no Dotty Driver round-trip in plugin pipeline) | DIFFERENTIATOR | MEDIUM | savings: 2-3s per generator run | **YES** |
| Faster downstream consumer compilation | DIFFERENTIATOR | LOW (consequence of TASTy-direct emit) | savings: 3-7s per consumer compile | **YES** |
| Source emission preserved as legacy module / fallback | TABLE STAKES (per STATE.md) | LOW | 0 — no new code; just module reorganization | No — pure refactor |
| Dual-emit transition mode | TABLE STAKES (per STATE.md) | MEDIUM | 0 — toggle infrastructure | No |
| Cutover criteria + success gate | TABLE STAKES (per STATE.md) | LOW | N/A — milestone close requirement | No |
| Inline transparent def | ANTI-FEATURE for MVP (no machinery) | RESEARCH | 0 | yes-but-not-helpful |
| Match types | ANTI-FEATURE | N/A | 0 | yes-but-not-applicable |
| Whitebox macro emission | ANTI-FEATURE (A7) | RESEARCH | N/A | yes-but-out-of-scope |
| User-facing TASTy editing API | ANTI-FEATURE (A1) | N/A | N/A | n/a |
| Bytecode-level optimization | ANTI-FEATURE (A2) | N/A | N/A | n/a |
| Cross-version TASTy emission | ANTI-FEATURE (A3) | N/A | N/A | yes-trap |
| Multi-target output (TASTy for multiple Scala 3 versions) | ANTI-FEATURE (A4) | N/A | N/A | yes-trap |
| TASTy-only distribution (no classfiles) | ANTI-FEATURE (A5) | N/A | N/A | n/a |
| Best-effort partial TASTy emission | ANTI-FEATURE (A12) | N/A | N/A | yes-trap |

---

## 8. MVP Definition

### Launch With (v3.0)

- [ ] **Parity matrix #1-15, #19-20** — every v2.6 generated-method category emits via TASTy with byte-equivalent consumer behavior (regression bar).
- [ ] **Parity matrix #18 — CompileTestHarness fate decided.** One of: (a) preserve source-driver harness, run on legacy path; (b) round-trip TASTy validator via tasty-query; (c) typer-only validation; (d) hybrid. Decision in v3.0 phase 0.
- [ ] **Source emission preserved** as legacy module, reachable via `EmitMode.Source` setting. Not deleted.
- [ ] **Dual-emit infrastructure** — both paths active, toggle-controlled, output-equivalent verification step.
- [ ] **Cutover criteria** documented in v3.0 success gate. Examples: 100% parity test pass rate; TASTy output passes `tasty-mima` check vs source-emitted prior version; downstream compile time delta measured and acceptable.
- [ ] **Volume invariant:** ≥2000 generated methods (parity).
- [ ] **Avoidable-skip == 0 invariant** preserved across 5 production jars.
- [ ] **0 compile errors** on clean build of `example` against TASTy artifact.
- [ ] **Function0..22 bridges** verified end-to-end against `KotlinFunction2BridgeTest` + `KotlinFunction3BridgeTest` (reuse existing tests; they should pass against TASTy output unchanged).
- [ ] **Inline-decompiled bodies** verified via DurationSyntax + KotlinKciSmokeTest + `takeIf`/`let`/`run`/`with`/`mutate`/`sumOf` runtime tests (reuse).
- [ ] **5-jar `MilestoneGateTest`** — same shape as v2.6 GATE-01..06; assertions point at TASTy-output classpath instead of source-output classpath.

### Add After Validation (v3.1+)

- [ ] **Sunset source-emission path** once cutover criteria are met for ≥2 release cycles; legacy module deleted (or kept-as-frozen reference).
- [ ] **Performance optimizations** (caching the pickled TASTy across generator runs; parallel emission per receiver class).
- [ ] **Source-mode debug emission** — emit `*.scala` alongside `*.tasty` in dev mode for human readability, controlled by an opt-in flag (debugability on; production off).

### Future Consideration (v3.2+)

- [ ] **Transparent inline def** opportunities — where Kotlin metadata gives us narrowed types we could surface (research; possibly never applicable).
- [ ] **Reach-out to Scala Center / Dotty team** about stabilizing a TASTy emission API given kettle's experience report.
- [ ] **NEL.apply full-pipeline integration** (PROJECT.md OOS line 128) — investigate whether TASTy direct emission unlocks the Phase 29-06 Branch A blocker.
- [ ] **Suspend-function bridge** (PROJECT.md OOS line 124) — orthogonal to v3.0; stays out.

---

## 9. Feature Prioritization Matrix

| Feature | User Value | Implementation Cost | Priority |
|---------|------------|---------------------|----------|
| Pure parity matrix (every v2.6 feature works) | HIGH (regression bar — without this, milestone fails) | HIGH (every feature × TASTy IR re-encoding) | **P1** |
| Inline-decompiled body re-encoding to typed Dotty trees | HIGH (5+ existing patterns; sumOf hand-template) | **HIGHEST in milestone** (HIGH–RESEARCH) | **P1** |
| Function0..22 bridge re-encoding (anonymous-class TASTy emission) | HIGH (FUNCN-01 v2.6 unlocked 53 methods; same surface required) | HIGH | **P1** |
| WrapperGenerator opaque + alias-fallback re-encoding | HIGH (10+ wrappers including Result, NEL, Duration, UArrays) | HIGH | **P1** |
| Opaque-relay object emission (12 relay files in current output) | HIGH (Duration et al. depend on this) | HIGH (extension dispatch through relay needs typed-tree construction) | **P1** |
| CompileTestHarness fate decision | HIGH (gating: without it, no parity verification mechanism) | RESEARCH | **P1** (do first, in phase 0) |
| Source-emission as legacy module | HIGH (per STATE.md: NOT deleted) | LOW (refactor + module marker) | **P1** |
| Dual-emit infrastructure | HIGH (transition path to ship safely) | MEDIUM | **P1** |
| Faster generation pipeline (eliminate source-Driver round-trip in compile-test) | MEDIUM (developer iteration speed) | LOW (consequence of harness replacement) | **P2** |
| Faster consumer compilation | MEDIUM (real user benefit, but small absolute) | LOW (consequence of TASTy-direct emit) | **P2** |
| Cutover criteria + sunset timeline | HIGH (milestone close-out incomplete without) | LOW (documentation) | **P1** |
| TASTy-only Scala 3 features (transparent inlines etc.) | LOW (no Kotlin-metadata path to exploit them) | RESEARCH-HIGH | **P3 — DEFER to v3.x** |
| Cross-version TASTy emission | NEGATIVE (anti-feature A3) | N/A | **NEVER** |
| Transparent inline def for narrowed return types | LOW (no machinery exists) | RESEARCH | **P3 — speculative** |

---

## 10. Open Questions for Phase 0 (Pre-Implementation Spike)

These must be answered before any TASTy emission code is written. They feed STACK.md (driver/library binding) and ARCHITECTURE.md (pipeline component map).

1. **Driver/library choice** — which API surface does kettle bind against?
   - (a) Dotty internal `dotty.tools.dotc.core.tasty.TastyPickler` + `TreePickler` (matches Dotty's own pickling phase; **not stable**)
   - (b) `tasty-query` (READ-ONLY library; useful for verification, NOT emission)
   - (c) `scala3-tasty-inspector` (READ-ONLY; macro-time tooling; not a generator)
   - (d) `scala3-presentation-compiler` (IDE driver; over-scoped; carries presentation infrastructure)
   - (e) Custom pickler (implement TASTy format spec directly per scala-lang.org TASTy overview; **HIGHEST risk**, full control)
   - **Phase-0 spike requirement:** prototype emission of ONE extension method (`Iterable.foldIndexed`) via each candidate; measure DX, version-stability, error attribution.

2. **CompileTestHarness fate** — which validation mechanism replaces / supplements the current Pass-1 / Pass-2 source-driver harness?
   - (a) Keep source-driver harness; run on legacy path only; TASTy path unvalidated (RISKY)
   - (b) Round-trip TASTy reader-writer using tasty-query; emit, read back, compare to expected; fail-strip if comparison fails
   - (c) Typer-only validation: typecheck the IR before pickling, never write disk; fastest but doesn't verify pickled bytes
   - (d) Hybrid: typer-only fast path + opt-in tasty-query roundtrip slow path for releases
   - **Phase-0 spike requirement:** verify each option against the current 5+ failing-def-strip behaviors (e.g. WrapperCompileFailed, BytecodeVerifier mismatch).

3. **Inline-body IR construction strategy** — how does InlineDecompiler's bytecode-pattern recognition produce typed Dotty trees instead of scalameta `Term.Block`?
   - Use `tpd.TypedSplice` to embed already-typed sub-expressions?
   - Use untyped `untpd.Tree` and let the consumer-side typer handle it?
   - **Phase-0 spike requirement:** prototype sumOf hand-template + ConditionalSelf (takeIf body) emission via both routes; measure consumer-typer success rate.

4. **Anonymous-class symbol allocation in functionNWrapper** — how does TASTy emit a synthetic anonymous class with a unique name?
   - NameKind for synthetic classes
   - Owner-symbol relationship (which package / class owns the anon class?)
   - **Phase-0 spike requirement:** emit one Function2 wrapper as TASTy and verify consumer can call it.

5. **Opaque-type companion-relay encoding** — the current source pattern declares the extension globally on `Long` (the underlying type) inside a `_durationInterop` namespace, NOT inside the opaque type's companion. Does TASTy emission need to follow the same pattern, or can the opaque companion carry the extensions?
   - This affects parity matrix #2 + #9.
   - **Phase-0 spike requirement:** emit Duration's `isFinite` extension via TASTy; verify consumer can call `someLong.isFinite` from inside `kotlin.interop._durationInterop`.

6. **TASTy version target** — which Scala 3 minor version does v3.0 target?
   - Current: Scala 3.8.3 → TASTy 28.8 (per scala-lang.org TASTy version mapping)
   - Forward compat is NOT guaranteed; backward compat IS (TASTy from 3.5 readable by 3.8)
   - **Decision: target 3.8.x (matches kettle's current Scala compiler version).** Lock this in STACK.md.

7. **Error attribution / debugability** — when a generated extension fails compilation in a downstream consumer, the error references the TASTy file. How does the user trace back to the Kotlin metadata source?
   - TASTy supports source-Position attributes; kettle must emit synthetic positions referencing original Kotlin classfile + method signature
   - Without this, debugging is significantly degraded vs source-emission
   - **Phase-0 spike requirement:** verify Position section of pickled TASTy carries human-readable attribution for at least one emitted method.

---

## 11. Sources

### Primary (HIGH confidence)

- `.planning/PROJECT.md` — v3.0 milestone definition, OOS list, completed v2.x features (lines 96-194)
- `.planning/STATE.md` — locked v3.0 scope decisions (lines 33-46): legacy preservation, dual-emit, distribution = TASTy + classfile, hard constraints carrying forward
- `.planning/MILESTONES.md` — v2.6 close-out: 2003 generated methods, 1266 tests, 5-jar MilestoneGateTest, avoidable == 0 across 5 jars (lines 1-23)
- `.planning/research/STACK.md` (v2.6 version) — verifies kotlin-metadata-jvm 2.1.20, scalameta 4.15.2, ASM 9.7.1, Scala 3.8.3 anchors
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/*.scala` — direct file inspection: 1574 unique `def ` emissions across 76 generated source files
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_time_Duration_wrapper.scala` — opaque type wrapper shape (lines 1-42)
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlin_interop_duration_relay.scala` — relay pattern shape (lines 1-46)
- `example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_collections_immutable_extensions.scala` — KCI extension emission shape (lines 1-50)
- `runtime/src/main/scala/kotlin/interop/KotlinScalaConversion.scala` — typeclass shape (out of scope for v3.0 generator)
- `runtime/src/main/scala/kotlin/interop/SequenceForComprehension.scala` — runtime shim shape (out of scope)
- `.planning/milestones/v2.6-phases/35-function3-bridge/35-CONTEXT.md` — Function3+ bridge inline-preserving emission reference (lines 35-78)

### Secondary — TASTy format and capabilities (HIGH confidence)

- [An Overview of TASTy | Scala Documentation](https://docs.scala-lang.org/scala3/guides/tasty-overview.html) — TASTy contains complete typed AST + positions + docs; preserves type info erased in classfiles; expresses union/intersection types, parameterized traits
- [TASTy Reader For Scala 2 (scala/scala 2.13.x docs)](https://github.com/scala/scala/blob/2.13.x/doc/internal/tastyreader.md) — partial-read tooling; NOT an emission path
- [State of the TASTy Reader and Scala 2.13 ↔ Scala 3 compatibility (scala-lang.org Feb 2026)](https://www.scala-lang.org/blog/state-of-tasty-reader.html) — direction of travel: post-3.8 shifts to direct stdlib backward compat over TASTy translation
- [Binary Compatibility (Scala 3 docs)](https://docs.scala-lang.org/scala3/reference/language-versions/binary-compatibility.html) — TASTy version format `28.X-Y`; backward compat across 3.x guaranteed; forward compat NOT guaranteed

### Secondary — Dotty internal API (MEDIUM confidence — internal API not stable)

- [scala3/compiler/src/dotty/tools/dotc/core/tasty (GitHub)](https://github.com/scala/scala3/tree/main/compiler/src/dotty/tools/dotc/core/tasty) — TastyPickler.scala, TreePickler.scala source
- [scala3/compiler/src/dotty/tools/dotc/transform/Pickler.scala (GitHub)](https://github.com/scala/scala3/blob/main/compiler/src/dotty/tools/dotc/transform/Pickler.scala) — Pickler phase invocation
- [Dotty PR #4955 "Output .tasty files in Pickler phase" (lampepfl/dotty)](https://github.com/lampepfl/dotty/pull/4955) — confirms .tasty files are first-class output of standard pipeline
- [Dotty PR #5325 "Allow tasty files to be the input of -from-tasty"](https://github.com/lampepfl/dotty/pull/5325/files) — TASTy files can be the input to a Dotty compilation (from-tasty mode)
- [Dotty PR #394 "Add/unpickling" (odersky)](https://github.com/lampepfl/dotty/pull/394) — TastyPickler structure: NAME table + sections (ASTs, Positions, etc.)

### Secondary — Adjacent libraries / precedent (HIGH confidence on existence; MEDIUM on applicability to kettle)

- [scalacenter/tasty-query (GitHub)](https://github.com/scalacenter/tasty-query) — compiler-independent TASTy semantic analyzer; READ ONLY; used by tasty-mima
- [Twitter/rsc Issue #21 "Consider making a TASTY backend"](https://github.com/twitter/rsc/issues/21) — open-since-2018; never implemented; signal that external TASTy emission is hard
- [Implementing Scala.js Support for Scala 3 (scala-lang.org Nov 2020)](https://www.scala-lang.org/2020/11/03/scalajs-for-scala-3.html) — Scala.js linker reads TASTy via Dotty's pickling format; chose to NOT direct-emit TASTy; significant signal
- [Best Effort Compilation (Dotty docs)](https://dotty.epfl.ch/docs/internals/best-effort-compilation.html) — IDE-only partial TASTy emission; explicitly NOT a publish path

### Secondary — Inline / transparent / TASTy semantics (HIGH confidence)

- [Inline (Scala 3 docs)](https://docs.scala-lang.org/scala3/reference/metaprogramming/inline.html) — `inline def`, `transparent inline def`, type-narrowing semantics
- [Inline Macros guide (Scala 3 docs)](https://docs.scala-lang.org/scala3/guides/macros/inline.html) — inline expansion semantics
- [Scala 3 inline: macro-like superpowers (scalac.io)](https://scalac.io/blog/scala-3-inline-macro-like-superpowers/) — transparent inline behavior

### Tertiary (LOW–MEDIUM confidence; supplemental)

- [How to mine Scala 3 compiler metadata using TASTy files (VirtusLab)](https://www.virtuslab.com/blog/mine-scala-3-compiler-metadata-tasty-files/)
- [TASTy Files in Scala 3 (Baeldung)](https://www.baeldung.com/scala/scala-3-tasty)
- [TASTy way of (re)writing macros in Scala 3 (VirtusLab Medium)](https://medium.com/virtuslab/tasty-way-of-re-writing-macros-in-scala-3-3ce704a2c37c)

---

*Feature research for: Kettle v3.0 TASTy Generation milestone*
*Researched: 2026-05-04*
*Confidence: HIGH on parity matrix; MEDIUM on TASTy-enables claims; HIGH on volume estimates anchored to current shipped output; HIGH on adjacent-library survey (no production precedent for external direct TASTy emission)*
