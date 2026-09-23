# Architecture Research: Suspend-Function ABI Mapping in Kettle

**Domain:** Kotlin-to-Scala-3-TASTY compiler/toolchain — adding `suspend fun` support to an existing
two-front-end, shared-IR pipeline
**Researched:** 2026-09-23
**Confidence:** HIGH for integration points and the IR-vs-bytecode asymmetry (grounded in real file:line
citations and the official Kotlin language spec); MEDIUM for the trailing-`using`-clause TASTY shape and
long-term CPS-ABI stability (flagged explicitly below, needs phase-specific spike).

## Standard Architecture

### System Overview (suspend-relevant slice only)

```
┌────────────────────────────┐   ┌───────────────────────────────────┐
│ kettle-compiler-plugin      │   │ kettle-metadata-frontend            │
│ IrGenerationExtension       │   │ (@Metadata + ASM, no source)        │
│ runs AFTER Fir2Ir, BEFORE   │   │ KmFunction (logical/declared shape) │
│ JVM lowering — sees the     │   │  + ClassNode/ASM (real compiled     │
│ ORIGINAL logical signature, │   │    bytecode, available separately)  │
│ no Continuation param yet   │   │                                     │
│ IrModuleExtractor           │   │ MetadataMemberExtractor             │
│  .extractFunction()         │   │  .extractFunction()                 │
│  L368-407                   │   │  L70-124                            │
└──────────────┬───────────────┘   └───────────────┬─────────────────────┘
               │  isSuspend flag read here            │  isSuspend flag read here
               └─────────────────┬─────────────────────┘
                                  ▼
                     KFunctionDecl (kettle-model)
                     NEW: isSuspend: Boolean = false
                     returnType stays the LOGICAL T (unchanged)
                                  ▼
                     KotlinToScala3Mapper (kettle-mapper)
                     NEW branch: when isSuspend, synthesize
                       - trailing using-param Continuation[T]
                       - union return type T | COROUTINE_SUSPENDED
                                  ▼
                     Scala3DefDef (kettle-model, scala3 shapes)
                     NEW: Scala3TypeRef union-type shape (does not exist yet)
                     contextParams reused, BUT positioned trailing (new)
                                  ▼
                     Scala3TreePickler (kettle-tasty-emitter)
                     NEW pickler branch: ORtype-shaped return,
                     trailing-clause using param
                                  ▼
                ┌─────────────────┴─────────────────┐
                ▼                                     ▼
   TastyAttributionPass (post-compile,          kettle-runtime (NEW module)
   real .class files exist for BOTH paths)      Continuation[T] bound to real
   RuntimeBackingPass: NEW forwarder kind         kotlin.coroutines.Continuation,
   places Continuation arg in the REAL LAST      real COROUTINE_SUSPENDED sentinel,
   JVM parameter slot kotlinc's own backend      Future-based convenience adapter
   actually produced (verified via ASM here,
   not assumed)
```

### Component Responsibilities

| Component | Responsibility (suspend-relevant) | Real location |
|-----------|-----------------------------------|----------------|
| `IrModuleExtractor.extractFunction` | Read `IrSimpleFunction.isSuspend` off the PRE-lowering IR; everything else (params/return type) is already the logical, non-CPS shape | `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:368-407` |
| `MetadataMemberExtractor.extractFunction` | Read `KmFunction.isSuspend` off metadata; already imports the sibling `kotlin.metadata.isOperator` at L12/L118 for the exact same pattern | `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:70-124` |
| `JvmSignatureFacts.kt` | Already exposes `KmFunction.erasedDescriptor()` off `KmFunction.signature` — the REAL, post-CPS-transform JVM descriptor, unused today for suspend but structurally the metadata path's existing bridge to ground truth | `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt:16-18` |
| `KFunctionDecl` | Carries the shared IR; needs exactly ONE new field, `isSuspend: Boolean = false` | `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:141-211` |
| `KotlinToScala3Mapper` (function-mapping region) | Decides the SCALA-FACING shape: synthesizes the `Continuation[T]` context param and the union return type from `isSuspend` + the already-extracted logical `returnType` — no new source fact needed beyond the flag | `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:~1140-1230` (existing `contextParams` construction) |
| `Scala3DefDef.contextParams` | Existing leading-`using`-clause mechanism (CTXREC-01); reusable for the PARAM shape but NOT for position — see Asymmetry section | `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:228-376` |
| `Scala3TypeRef` | Has NO union/`OrType` representation today — confirmed by reading the whole type: only named-ref, type-param-ref, or owner-qualified nested ref | `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:33-96` |
| `Scala3TreePickler` | Existing GIVEN-flagged-PARAM machinery for `using` clauses is real but structurally LEADING-only per its own doc comment (`[<contextParams> [SPLITCLAUSE]] [<receiverParam>]`) | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:353-419` |
| `RuntimeBackingPass` / `.kettle-backing` sidecar mechanism | Already bridges divergence between Kettle's pickled/Scala-facing parameter order and the REAL JVM call order for other constructs (`DEFAULT_FORWARD`, `CASE_CLASS`, `OPERATOR_ALIAS`, vararg disambiguation) — the natural home for a new suspend forwarder kind | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt:1-120+` |
| `TastyAttributionPass` | Confirms in its own doc comment that it runs AFTER full kotlinc compilation — "the compiler plugin's `IrGenerationExtension` fires before bytecode generation, so a class file kotlinc is about to write cannot be patched from there" — meaning real post-CPS-transform bytecode IS available to Kettle later, on BOTH paths, just not at extraction time | `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt:1-29` |
| `kettle-runtime` (NEW) | Bridge library the FINAL Scala consumer links against at compile+run time — real `Continuation[T]`/`COROUTINE_SUSPENDED` bound to the real Kotlin stdlib types, plus a `Future`-based adapter | does not exist yet — see below |

## Where `isSuspend` Detection Belongs

- **Compiler-plugin path:** add `isSuspend = function.isSuspend` to the `KFunctionDecl(...)` construction
  in `IrModuleExtractor.extractFunction` (`kettle-compiler-plugin/.../IrModuleExtractor.kt:385-406`). One
  line. `IrSimpleFunction.isSuspend` is a real property on the pre-lowering IR node; nothing else in that
  function needs to change — `returnType`/`valueParameters` are already read from the logical, non-CPS
  shape and that is exactly what Kettle wants to keep as the "T" in `Continuation[T]`.
- **Metadata path:** add `isSuspend = fn.isSuspend` to the `KFunctionDecl(...)` construction in
  `MetadataMemberExtractor.extractFunction` (`kettle-metadata-frontend/.../MetadataMemberExtractor.kt:96-120`).
  `kotlin.metadata.isSuspend` is a real extension property on `KmFunction`, confirmed by reading
  `kotlin/metadata/Attributes.kt:272` inside the project's own pinned
  `kotlin-metadata-jvm-2.4.0-sources.jar` (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/
  kotlin-metadata-jvm/2.4.0/.../kotlin-metadata-jvm-2.4.0-sources.jar`) — structurally identical to the
  `isOperator` extension already imported and used one line below it in the same file (`isOperator =
  fn.isOperator`, L118). Same one-line pattern.

Both extractors need NO other structural change — no new parameter-kind handling, no descriptor reading.
`KFunctionDecl.returnType` for a suspend function is ALREADY the correct logical `T` on both paths today
(neither front-end currently reads the CPS-transformed descriptor at all — confirmed: `IrModuleExtractor`
never touches ASM/bytecode by construction, and `MetadataMemberExtractor` never calls
`JvmSignatureFacts.erasedDescriptor()`).

## `KFunctionDecl` Needs Exactly One New Field

```kotlin
data class KFunctionDecl(
    ...
    val isSuspend: Boolean = false,   // NEW
)
```

Defaulted `false` so every existing call site (hand-built fixtures, both extractors before this milestone's
patch) compiles unchanged — matching the project's own established convention for every other additive flag
on this type (`isOperator`, `hasDefault`, etc.).

**Do NOT** add a `Continuation` parameter or a union-return-type field to `KFunctionDecl` itself. The
source-model IR should stay a language-neutral FACT ("this Kotlin declaration is suspend"), not a
Scala-target SHAPE decision. The shape decision — "represent as a trailing `using Continuation[T]` param and
a `T | COROUTINE_SUSPENDED` return" — is exactly the kind of decision the mapper already owns for every
comparable case (value-class erasure, default-argument bridging, vararg `T*` translation all live in
`KotlinToScala3Mapper`/`Scala3TypeMapping`, never in the extractors or in `KFunctionDecl` itself).

## Does This Reuse CTXREC-01's Context-Parameter Machinery? Partially — With One Real Gap

**What reuses cleanly:** the GIVEN-flagged-`PARAM` shape itself. `Scala3Param(name, type)` plus a `GIVEN`
flag byte is exactly what `Continuation[T]` needs — `Scala3TreePickler.kt:401-409` already writes
`buffer { it.writeByte(TastyFormat.GIVEN()) }` generically for every entry in `contextParams`, with zero
awareness of what the parameter's TYPE is. A `Scala3TypeRef` for `Continuation` applied to `T` (an ordinary
generic type reference) is representable today with no new `Scala3TypeRef` capability — `typeArguments` is
already a plain `List<Scala3TypeRef>`.

**What does NOT reuse cleanly — position.** Two independently-confirmed facts collide:

1. Kotlin's real CPS transform (confirmed against the official Kotlin language spec,
   `kotlinlang.org/spec/asynchronous-programming-with-coroutines.html`, HIGH confidence) appends
   `Continuation<T>` as the LAST parameter of the compiled method, after every ordinary value parameter, and
   changes the compiled return type to `kotlin.Any?` with `COROUTINE_SUSPENDED` as a possible runtime value.
2. Kettle's existing context-parameter machinery is structurally LEADING-only. Both the extractor's own
   ordering comment ("They precede `extensionReceiver` and `valueParameters` in both IR order and the
   compiled JVM method descriptor", `KotlinDecls.kt:154`) and the pickler's own documented DEFDEF shape
   (`DEFDEF <name> <typeParams> [<contextParams> [SPLITCLAUSE]] [<receiverParam>] ...`,
   `Scala3TreePickler.kt:353-359`) put `contextParams` FIRST, unconditionally.

So "just add `Continuation[T]` to `contextParameters`" is not a correct description of the reuse: it would
put the `using` clause in the WRONG position relative to Kotlin's real ABI if that same clause list were
also used to drive the real JVM call. The resolution this research found (see next section) is that Kettle
does not need the PICKLED clause position and the REAL JVM call order to be the same list at all — it
already has a proven mechanism for exactly this kind of divergence.

**Concretely for a plan/phase:** either (a) add a genuinely new `Scala3DefDef.trailingContextParam:
Scala3Param?` (or similar) plus a new, narrow pickler branch that emits a using clause AFTER the ordinary
`params` clause — new emitter work, small in scope since GIVEN is a per-PARAM flag already, not a
per-clause-position one, so the existing byte-level encoding likely generalizes; this needs a direct spike
against real scalac output before locking it in (MEDIUM confidence only) — or (b) keep the `using` clause
LEADING (zero pickler change, pure CTXREC-01 reuse) and rely entirely on the runtime-backing forwarder to
reorder the argument at the real call site. Option (b) is lower-risk for the pickler but means the derived
Scala signature reads `def f(using c: Continuation[Int])(x: String): Int | Suspended` instead of the more
idiomatic `def f(x: String)(using c: Continuation[Int]): ...` — a real, disclosable UX tradeoff, not a
technical blocker either way. This is the single highest-value item to spike early (see Build Order).

## The Union Return Type Is Genuinely New Work, Not Reuse

`Scala3TypeRef` (`kettle-model/.../Scala3Tree.kt:33-96`) has exactly three shapes today: a named top-level
reference, a type-parameter reference, and an owner-qualified nested reference. There is no union/`OrType`
variant anywhere in the type. A repo-wide search for `ORtype`/`OrType`/union in `kettle-tasty-emitter`
returned zero hits. This means:

- `Scala3TypeRef` (or a new sibling type, e.g. `Scala3OrType(left, right)`) needs a new shape.
- `Scala3TreePickler` needs a new branch writing whatever TASTY tag Scala 3 uses for a union type at a
  return-type position — this project's own convention (per the A1 tag-confusion fix in v1.4, Phase 34.1)
  is to verify the exact tag against real scalac output before committing, not assume from training data.
  This is a real "needs deeper research" flag for whichever phase implements the return-type half.
- `COROUTINE_SUSPENDED` itself needs a concrete Scala 3 type to appear on the right side of the union — the
  natural candidate is a type exposed by the new `kettle-runtime` module (e.g.
  `dev.kettle.runtime.Suspended` or a re-export of the real sentinel's type), so `kettle-model`/
  `kettle-mapper` can reference it as an ordinary `Scala3TypeRef` without kettle-model itself depending on
  `kettle-runtime` — probably via a synthesized `Scala3TypeRef("dev.kettle.runtime", "Suspended")` constant,
  mirroring how `Scala3TypeRef.MIRROR`/`.PRODUCT` are already hardcoded well-known-type constants in the
  same file.

## Resolving the IR-vs-Bytecode Asymmetry (evidence-based, not hand-waved)

The milestone brief's framing is correct that an asymmetry exists, but the evidence gathered here narrows
WHERE it actually lives — it is NOT present at the final "does Kettle ever see the real ABI" question, only
at the EXTRACTION-TIME "what does Kettle assume when building the pickled Scala signature" question.

**Confirmed facts:**

1. `IrModuleExtractor` runs inside `IrGenerationExtension.generate`, which fires "after Fir2Ir and BEFORE
   any JVM lowering" (`KettleIrGenerationExtension.kt:10-13`, the project's own explicit, load-bearing
   comment). At this point no `.class` file exists at all for this compilation unit — `IrModuleExtractor`
   has categorically no way to read a real descriptor, confirmed structurally (zero ASM import anywhere in
   `kettle-compiler-plugin`'s extraction code).
2. `MetadataMemberExtractor` reads `KmFunction.returnType`/`valueParameters` — Kotlin metadata's own
   DECLARED/logical surface, which is the SAME pre-transform logical shape the IR path sees (this is
   `kotlin-metadata-jvm`'s documented contract, not something Kettle controls). So on the "declaration
   surface" the two front-ends are actually SYMMETRIC, not asymmetric — both see the logical, non-CPS
   signature.
3. Where they diverge: the metadata front-end ALSO has `AsmClassFacts`/`ClassNode` (real ASM-parsed
   bytecode) available in the same pipeline, PLUS `JvmSignatureFacts.erasedDescriptor()` — already reading
   `KmFunction.signature?.descriptor`, the real compiled descriptor kotlinc's `JvmMethodSignature` records —
   currently unused for suspend detection but architecturally live and proven (it already backs
   `jvmMethodName`/`@JvmName` divergence detection at `MetadataMemberExtractor.kt:119`). The IR path has NO
   equivalent read available at `IrGenerationExtension.generate` time.
4. **The asymmetry is real, but scoped to extraction time only.** Confirmed by
   `TastyAttributionPass.kt:16-18`'s own doc comment: "This runs AFTER compilation, which is the whole
   reason it is a separate component... the compiler plugin's `IrGenerationExtension` fires before bytecode
   generation, so a class file kotlinc is about to write cannot be patched from there." And
   `KettleGradlePlugin.kt`'s documented task graph: `compileKotlin -> kettleAttachTastyMain -> classes ->
   jar` — `TastyAttributionPass` (which runs `RuntimeBackingPass` first, per its own ordering comment) fires
   strictly AFTER `compileKotlin`, i.e. after kotlinc's OWN JVM backend has already performed the real CPS
   lowering and written the real, post-transform `.class` file to disk — for BOTH front-ends, since
   `TastyAttributionPass`/`RuntimeBackingPass` are shared, front-end-agnostic post-compile ASM passes in
   `kettle-tasty-emitter`.

**Conclusion — does the compiler-plugin path need to SYNTHESIZE the post-transform shape?**

Yes, but only for the PICKLED TASTY SIGNATURE (built by the mapper from the extracted `isSuspend` flag,
at a moment before real bytecode exists) — Kettle must hardcode the known, spec-documented CPS rule
(`Continuation<T>` last param, `Any?` return, `COROUTINE_SUSPENDED` sentinel) at mapping time on BOTH paths,
because the mapper always runs before RuntimeBackingPass/TastyAttributionPass regardless of front-end.

No, for the RUNTIME-BACKING FORWARDER that actually issues the real JVM call — this can and should VERIFY
against the real compiled descriptor via ASM at `RuntimeBackingPass` time, uniformly on both paths, exactly
the same way `DEFAULT_FORWARD`/`CASE_CLASS`/`OPERATOR_ALIAS` forwarders already do today. This is the
concrete mitigation for drift risk: a new `SUSPEND_FORWARD` (or similarly named) `RuntimeBackingKind` should
read the REAL post-lowering method descriptor off the real `.class` file (via ASM, the same mechanism
`AsmClassFacts` already uses) rather than trusting the mapper's hardcoded assumption blindly, and should
FAIL LOUD (a located skip, this project's established convention — "refuse more, ship less") if the real
descriptor doesn't match the assumed shape (e.g. a future Kotlin version changes the ABI). This converts an
assumption into a checked invariant with a real, measurable failure mode instead of a silent miscompile —
consistent with how this project already treats every other backend-assumption risk (the VALCLASS-01
mangled-name-forwarder mechanism is exactly this same pattern: assume the rule, then verify it against a
real `.class` scan).

**Drift risk assessment:** the CPS transform rule (append `Continuation<T>` last, erase return to `Any?`,
`COROUTINE_SUSPENDED` sentinel) has been stable and documented in the official Kotlin language spec since
Kotlin's coroutines went stable (1.3) through the current K2 backend — MEDIUM-HIGH confidence this is a
durable contract, not an implementation accident, because it is part of the public, cross-implementation
ABI (`kotlinx-coroutines` itself, and every JVM-interop caller, depends on this exact shape). One forward
risk surfaced during this research and worth flagging for later, NOT in Level-1 scope: KEEP-0443 proposes a
`CoroutineContext` context parameter addition to suspend functions in a future Kotlin version — if adopted,
it would add a second synthesized parameter alongside `Continuation<T>`, which the checked-forwarder design
above would catch (a descriptor mismatch) rather than silently miscompile.

## `kettle-runtime`: Shape, Location, and Dependency Graph

**It is NOT like `kettle-consumer-support`.** Read in full: `kettle-consumer-support` is explicitly designed
to have "ZERO project-internal dependencies and, critically, ZERO build-tool API dependencies" (its own
`build.gradle.kts` comment) — it is pure `java.util.zip`/`java.nio.file`/`java.security` code, consumed by
Kettle's OWN delivery-layer BUILD PLUGINS (`kettle-gradle-plugin`, `kettle-sbt-plugin`, `kettle-mill-plugin`)
at BUILD TIME, never by end-user application code, and never depends on Kotlin or Scala runtime types at
all. `kettle-runtime` is architecturally the opposite: it must be a library the FINAL SCALA 3 APPLICATION
links against and calls at RUNTIME, and it must depend on the real `kotlin-stdlib` (for the real
`kotlin.coroutines.Continuation`/`COROUTINE_SUSPENDED`) and be itself compiled/published for Scala 3
consumption (Scala sources, or a thin Scala facade over the Kotlin stdlib types, needs to be resolvable from
`scalac`/sbt/Mill/Gradle the same way any ordinary library dependency is).

The closer real precedent in this codebase is NOT any existing module — none of the 10 current modules
(`kettle-util`, `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`,
`kettle-compiler-plugin`, `kettle-consumer`, `kettle-consumer-support`, `kettle-gradle-plugin`,
`kettle-testkit`, per `settings.gradle.kts:35-46`) ships code meant to be LINKED BY THE GENERATED OUTPUT
ITSELF. Every existing module operates on Kettle's own build/derivation pipeline; none is a runtime
dependency of the Scala code Kettle emits. `kettle-runtime` is a new architectural category for this
project: a genuine "shim/adapter library" published as an ordinary Maven/ivy artifact that a downstream
Scala 3 project must add as `libraryDependencies += ...` (or Gradle/Mill equivalent) alongside the derived
jar — closer in spirit to how `kotlinx-coroutines-core` itself is an ordinary runtime dependency, not a
build-tool integration.

**Recommended module contents (kettle-runtime):**
- A thin type binding `Continuation[T]` — very likely NOT a fresh Scala trait but a direct type alias/import
  of `kotlin.coroutines.Continuation` (Kotlin stdlib classes are directly usable from Scala 3 — Kettle's
  whole reason to exist is that a derived facade already assumes Kotlin JVM classes are callable from
  Scala). This keeps the runtime module from re-implementing anything; it exists to give Scala callers an
  ergonomic import path and possibly a Scala-idiomatic constructor (`Continuation.apply(onResult: Try[T] =>
  Unit)` or similar), not to reimplement the interface.
- `COROUTINE_SUSPENDED` bound to the real `kotlin.coroutines.intrinsics.CoroutineSingletons.COROUTINE_SUSPENDED`
  (or the equivalent public accessor Kotlin stdlib exposes) — needs a real verification spike (see Build
  Order) to confirm the exact public JVM-visible accessor for this sentinel, since it is normally reached
  in Kotlin source via a compiler intrinsic, not a plain field read.
- A `Future`-based convenience adapter: `def callSuspend[T](f: Continuation[T] => (T | Suspended)): Future[T]`
  or similar — implements a real `Continuation[T]` whose `resumeWith` completes a `Promise[T]`, letting a
  Scala caller invoke a derived suspend facade without hand-writing a `Continuation` themselves. This is
  pure new Scala (or cross-compiled) code with no existing precedent in the codebase to reuse.
- Build shape: a normal `kettle-runtime` Gradle module added to `settings.gradle.kts`, BUT unlike every
  other module it should be built as SCALA 3 source (or built with the Kotlin plugin and cross-published —
  less idiomatic since its public API is meant to be ergonomic Scala 3, e.g. using union types itself for
  `COROUTINE_SUSPENDED` matching). Recommend a `scala` (not `kotlin`) Gradle plugin for this one module,
  depending on `kotlin-stdlib` as an ordinary `implementation`/`api` dependency — this is a real precedent
  break from every other module (all 10 are Kotlin), and should be called out explicitly as a new build
  pattern in whichever phase creates it.
- It must NOT depend on `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` — it is consumed by END-USER
  Scala code, never by Kettle's own derivation pipeline. The dependency direction is: derived TASTY
  (produced by Kettle) REFERENCES `dev.kettle.runtime.*` type names (via `Scala3TypeRef`), and the end
  user's own build resolves `kettle-runtime` as an ordinary library dependency alongside the derived jar —
  Kettle itself (the `kettle-mapper`/`kettle-tasty-emitter` modules) only needs to know the PACKAGE/CLASS
  NAMES of `kettle-runtime`'s public types (to build `Scala3TypeRef` constants pointing at them), not an
  actual Gradle `implementation(project(":kettle-runtime"))` dependency. This mirrors how `Scala3TypeRef.MIRROR`
  etc. already reference `scala.deriving.Mirror` by name only, with zero build dependency on that Scala
  stdlib class.

## Suggested Build Order

1. **Spike: verify the real compiled ABI shape and the `COROUTINE_SUSPENDED` accessor** against a real,
   minimal `suspend fun` compiled with the project's pinned kotlinc, read via `javap`/ASM — exactly the
   project's own established "measured, not assumed" discipline (used for VALCLASS-01, the A1 TASTY tag
   fix, GENINFER-01, etc.). This settles: (a) is `Continuation<T>` really always the trailing JVM param for
   every suspend shape Level-1 cares about (plain function, extension function, member function,
   suspend-with-default-params); (b) what is the real, stable, public JVM accessor for
   `COROUTINE_SUSPENDED`; (c) confirm `KmFunction.isSuspend`/`erasedDescriptor()` actually report what's
   expected on the metadata path, differentially against the same fixture. This should run BEFORE writing
   any extractor/mapper code — it de-risks steps 2-5 rather than discovering a wrong assumption after they're
   built.
2. **`KFunctionDecl.isSuspend` + both extractors** (the two one-line changes above) — trivially testable in
   isolation via each front-end's own existing extraction unit tests, no dependency on anything else in this
   list. Differential-equivalence testing (the project's own existing EXTRACT-01 harness, which already
   proves the two front-ends converge on the same `KModule`) is the natural place to also assert both paths
   now agree on `isSuspend`.
3. **`kettle-runtime` module skeleton** — can be built and unit-tested completely independently of the
   mapper/pickler work (it's a standalone library with no Kettle-pipeline dependency), so it does not block
   step 2 and can run in parallel. Needs step 1's `COROUTINE_SUSPENDED`-accessor finding first, though — a
   real dependency, not merely a nice-to-have order.
4. **Mapper: union return type + `Scala3TypeRef` union shape** — this is the highest-uncertainty new work
   (no existing TASTY tag precedent in this codebase) and should be spiked with a hand-written `.tasty` +
   real scalac round-trip BEFORE wiring it into `KotlinToScala3Mapper`, exactly like the A1 tag-confusion fix
   was diagnosed via direct TASTY-byte inspection in v1.4. Depends on step 3 only for the `Suspended`
   right-hand type's fully-qualified name (a string constant), not a build dependency.
5. **Mapper + pickler: `Continuation[T]` using-clause positioning** — depends on step 4's `Scala3TypeRef`
   shape work being settled (need a concrete way to reference `kettle-runtime`'s `Continuation` type) and on
   resolving the leading-vs-trailing clause question above. This is the second highest-uncertainty item;
   consider spiking positioning independently of the union-return-type spike since they are orthogonal
   TASTY questions (param-clause shape vs. return-type shape).
6. **`RuntimeBackingPass`: new suspend forwarder kind** — depends on steps 4 and 5 being locked (needs to
   know the exact pickled signature it's bridging FROM) and on step 1's real-descriptor findings (needs to
   know the exact real signature it's bridging TO). This is where the IR-vs-bytecode asymmetry gets its
   concrete mitigation: read the real post-lowering descriptor via ASM here and fail loud on mismatch,
   rather than trust the mapper's assumption blindly.
7. **End-to-end proof** — a real `suspend fun` (or small vendored set) derived, compiled, and called from
   real Scala 3 code via `kettle-runtime`, on a real JVM, exercising both the "did not suspend" and "did
   suspend, resumed later" paths — this is the milestone's own stated acceptance bar and necessarily last,
   since it depends on every prior step.

Steps 2 and 3 can run in parallel with each other. Step 1 blocks everything else and should be a short,
dedicated spike phase, not folded into a construction phase — consistent with this project's own established
pattern (CSPIKE-01, TSPIKE-01/02, GENINFER-01 were all separately-scoped measurement phases before
construction).

## Anti-Patterns to Avoid

### Anti-Pattern 1: Reading the real compiled descriptor at extraction time on the compiler-plugin path

**What people might do:** try to make `IrModuleExtractor` somehow "peek ahead" at what the JVM backend will
produce, or delay extraction until after compilation.
**Why it's wrong:** `IrGenerationExtension.generate` runs inside a single kotlinc invocation, strictly before
JVM lowering — there is no file to peek at, and restructuring the compiler-plugin hook timing is far outside
this milestone's scope (and would break the "runs after Fir2Ir and BEFORE any JVM lowering" contract every
other Kettle feature already depends on).
**Instead:** hardcode the known, spec-verified CPS rule in the mapper (extraction-time synthesis), and
verify it post-compile in `RuntimeBackingPass` via ASM, exactly as this research concludes above.

### Anti-Pattern 2: Putting `Continuation[T]`/union-return synthesis logic in `KFunctionDecl` or the extractors

**What people might do:** add `continuationParam`/`unionReturnType` fields directly to `KFunctionDecl`,
computed at extraction time.
**Why it's wrong:** breaks the project's own established layering — `KFunctionDecl` is meant to be a
language-neutral FACT record ("this function is suspend"), and every comparable target-shape decision
(value-class erasure, vararg `T*`, default-argument bridging) already lives in `KotlinToScala3Mapper`/
`Scala3TypeMapping`, not in the extractors. Doing it in the extractor would also mean duplicating the
Continuation-synthesis logic on BOTH front-ends instead of once in the shared mapper.
**Instead:** one flag (`isSuspend`) on `KFunctionDecl`, computed identically and trivially on both paths; all
shape decisions in the mapper, which already runs once, downstream of both front-ends.

### Anti-Pattern 3: Building any part of kotlinx-coroutines (`CoroutineScope`, `launch`, `Flow`, dispatchers)

Explicitly out of scope per the milestone brief and reconfirmed here: none of the integration points above
require it. `kettle-runtime`'s job is ONLY to make the raw CPS ABI callable from Scala, not to provide a
concurrency framework.

## Sources

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/KettleIrGenerationExtension.kt` (repo, read in full)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (repo, read in full)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (repo, read in full)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt` (repo, read in full)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` (repo, read in full)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (repo, read in full)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (repo, read lines 1-135)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (repo, read relevant regions
  ~600-670, ~1140-1260)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (repo, grepped for
  `contextParams`/`GIVEN`, lines 353-419)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` (repo, read
  lines 1-120)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt` (repo, read
  lines 1-40)
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` (repo, grepped for task
  ordering)
- `kettle-consumer-support/build.gradle.kts` (repo, read in full)
- `settings.gradle.kts` (repo, read in full)
- `.planning/PROJECT.md`, "Current Milestone: v1.7" section (repo)
- `kotlin/metadata/Attributes.kt` inside the project's own pinned `kotlin-metadata-jvm-2.4.0-sources.jar`
  (`~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-metadata-jvm/2.4.0/...`), confirming
  `KmFunction.isSuspend` exists at line 272 — HIGH confidence, read directly from the pinned dependency, not
  training data
- [Kotlin language specification — Asynchronous programming with coroutines](https://kotlinlang.org/spec/asynchronous-programming-with-coroutines.html)
  — official source confirming the CPS transform rule (`Continuation<T>` appended last,
  return type erased to `kotlin.Any?`, `COROUTINE_SUSPENDED` marker) — HIGH confidence
- [KEEP-0443: suspend + CoroutineContext context parameter](https://github.com/Kotlin/KEEP/blob/main/proposals/KEEP-0443-suspend-CoroutineContext-context-parameter.md)
  — a proposed future Kotlin ABI change flagged as a forward drift risk, NOT in Level-1 scope — MEDIUM
  confidence (a proposal, not a shipped feature, as of this research)

---
*Architecture research for: Kettle v1.7 Suspend Function Support*
*Researched: 2026-09-23*
