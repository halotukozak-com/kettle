# Phase 8: Arrow Real-World Validation - Research

**Researched:** 2026-08-27
**Domain:** Real-world Kotlin library ingestion (Arrow) through the existing Kettle pipeline; JVM module/companion
runtime-backing (`MODULE$`); unsupported-construct degradation at whole-library scale
**Confidence:** MEDIUM-HIGH on everything grounded in this repo's own code (the `MODULE$` fix mechanism, the
compile-real-source harness path) — this is HIGH confidence, verified directly against source. MEDIUM on live Arrow
ecosystem facts (current `arrow-core` release/version, exact package layout) — web-fetched data during this research
was internally inconsistent on dates/versions (see Open Question 1) and MUST be re-confirmed with a direct,
un-cached check (`git ls-remote`, Maven Central API) at planning/execution time, not trusted from this document alone.

<user_constraints>
## User Constraints (from 08-CONTEXT.md)

### Locked Decisions

- **Target module: `arrow-core` only.** Matches ARROW-02 exactly. Excludes `arrow-fx-coroutines` and
  `Raise`/context-receiver APIs (both explicitly out of v1 scope). 08-CONTEXT.md itself flags this needs
  re-confirmation at implementation time — see Open Question 1 below; this research did NOT fully resolve it and
  planning must budget time to re-check.
- **The `Ext$package$`/module-facade `MODULE$` runtime gap must be fixed in this phase**, using Phase 4's
  `RuntimeBackingPass`/`ClassFileEditor` as the reference pattern. This research fully traced the concrete mechanism
  — see Architecture Patterns below. It is a smaller lift than it sounds: the general-purpose "build a
  `MODULE$`-backed module class from scratch" primitive (`ClassFileEditor.moduleClass()`) already exists and is
  already used for `Point$`/`Color$`. The gap is narrower than "build the mechanism" — it's "wire the mechanism to
  the facade path, with forwarding method bodies instead of field-based accessors."
- **Build a real, reusable "skip with warning" unsupported-feature registry** (not Arrow-specific), per
  ARCHITECTURE.md's scaling table. No such registry exists anywhere in the codebase today (verified by grep — zero
  hits for "unsupported" as a first-class concept in `kettle-compiler-plugin`/`kettle-mapper`). This is new
  production code, not a refactor of an existing partial mechanism.
- **Curated real Arrow call-site tests at tier-3** (real scalac compile + real JVM execution with runtime-value
  assertions), covering Either/Option/Ior pattern matching + execution, Arrow extension-function calls + execution,
  generics-with-variance — each with a positive AND a negative/edge case where meaningful.

### Claude's Discretion

- Exact curated Arrow call sites (concrete function/type names — see "Arrow's Actual API Surface" below for a
  starting list, informed by fetched Arrow docs).
- Exact shape of the unsupported-feature registry (data structure, where warnings surface).
- Whether the `MODULE$` fix is scoped narrowly (just Arrow's actual facade shapes) or generally (all module/companion
  facades) — this research recommends **general**, since the fix is a natural generalization of an
  already-general primitive (`ClassFileEditor.moduleClass()`), not extra scope.

### Deferred Ideas (OUT OF SCOPE)

- `arrow-fx-coroutines` and any Arrow module beyond `arrow-core`.
- `Raise`/context-receiver APIs — **but see Open Question 2**: this research found evidence that Arrow's `Raise` DSL
  (`arrow.core.raise` package — `either { }`, `Raise<E>`, `.bind()`, `ensure`) now ships **inside** the `arrow-core`
  artifact itself (part of Arrow's 1.2+/2.x typed-errors redesign), not as a separate module. If confirmed, "target
  `arrow-core` only, excluding Raise" is not simply a module-selection decision — it requires either (a) filtering
  specific files/packages out of arrow-core's source tree before compiling, or (b) relying entirely on the
  unsupported-feature registry to skip Raise-using declarations gracefully while still compiling the surrounding
  module. Planning must pick one explicitly; 08-CONTEXT.md's framing does not yet distinguish these.
- General Scala/Kotlin version configurability — Phase 9, except Phase 8 must still re-confirm Arrow's compatibility
  with the pinned Kotlin 2.4.0 toolchain (see Open Question 1).

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| ARROW-01 | A real Scala 3 project can add a Kotlin library built with Kettle as a dependency, and `scalac` resolves/typechecks it via generated TASTY with no Java-interop fallback | Infrastructure (`kettle-testkit`'s `ScalaOracle`, `KettleEmittedClasspath`) already proves this pattern for every prior phase's synthetic fixtures; Phase 8's job is to point the same tier-3 harness at real Arrow declarations instead of hand-written ones. No new mechanism needed here beyond what already exists — this requirement is satisfied by the SAME infrastructure Phases 2-7 already built and proved, exercised against real Arrow call sites. |
| ARROW-02 | Kettle successfully processes Arrow's stable core surface (`Either`, `Option`, `Ior`, extension functions, generics-with-variance), excluding `Raise`/context-receiver APIs | Requires (a) real Arrow source procurement (see "Obtaining Arrow Source" below), (b) the `MODULE$` runtime-backing fix (extension functions are Arrow's primary delivery mechanism — without the fix, ARROW-02's *runtime execution* half cannot be proven, only typechecking), and (c) the unsupported-feature registry so non-Raise constructs elsewhere in arrow-core don't abort the whole module. |
| ARROW-03 | Comprehensive automated test suite covers each supported Kotlin feature individually, not just happy-path cases | Directly served by the existing `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/*AcceptanceTest.kt` pattern (one test class per feature area, `KettleCompilation.compile` + `ScalaOracle`) — reused verbatim for Arrow-sourced fixtures instead of hand-written ones. |

</phase_requirements>

## Summary

Three findings dominate this phase's planning risk, in descending order of how surprising they are relative to
08-CONTEXT.md's framing:

1. **The `MODULE$` fix is smaller than it looks, and the reference pattern is more literal than "similar
   approach" — it's the SAME primitive.** `ClassFileEditor.moduleClass()` (`kettle-tasty-emitter/.../classfile/ClassFileEditor.kt`)
   already builds a real, from-scratch, `MODULE$`-backed module class (public static final `MODULE$` field, private
   `<init>`, `<clinit>` assigning it) and is already used by `CaseClassRuntimeBacking.moduleClass()` /
   `EnumRuntimeBacking.moduleClass()` to produce real `Point$`/`Color$` bytecode. The facade gap exists purely
   because `Scala3TastyEmitter.writeTo()` calls `KettleClassFileWriter.emptyClass()` (truly empty: no fields, no
   methods, no `<clinit>`) for the module-class half of every `Scala3ObjectDef`, and `RuntimeBackingSpec.of()`
   explicitly returns `null` for "a plain object, or the `$package` facade" (its own KDoc's words) — meaning
   `RuntimeBackingPass` never even attempts to back these classes today. The fix is: give facade module classes
   (`$package$`, and by generalization every Kotlin `object`) a `RuntimeBackingSpec`-equivalent, and build their
   module class with `ClassFileEditor.moduleClass()` using **forwarding** method bodies (`INVOKESTATIC` into
   kotlinc's real `FooKt.class`) instead of the field-based accessor bodies case classes use. See Architecture
   Pattern 1 for the concrete bytecode shape.

2. **No test in this codebase has ever executed a generated extension function or top-level function — only
   typechecked it.** `ExtensionAcceptanceTest.kt` (Phase 6) asserts `ok.success` from a `scalac` compile only; it
   never calls `ScalaOracle.invokeObjectMethod` the way `MethodBodyAcceptanceTest`/`WhenOverSealedAcceptanceTest`
   (Phase 7) do for instance methods. This means EXT-01/EXT-02 are "closed" at typecheck-tier only — the `MODULE$`
   gap has been silently unexercised by CI this whole time because nothing tried to run the generated code. Phase 8
   is the first phase where extension-function *execution* is tested at all, which is exactly why the fix cannot be
   deferred again (08-CONTEXT.md's framing is correct; this research just makes the "why nobody caught it yet"
   concrete).

3. **No infrastructure exists to compile a real external Kotlin source tree — but the existing harness likely
   extends to it with a one-line change, not a new subsystem.** Every prior phase's real-pipeline acceptance test
   (`KettleCompilation.compile` in `kettle-compiler-plugin/src/test/.../support/KettleCompilation.kt`) feeds kctfork
   `SourceFile.kotlin(name, text)` — inline hand-written strings. kctfork's `SourceFile` type also exposes
   `SourceFile.fromPath(file: Path)` (confirmed API shape from the upstream `kotlin-compile-testing` library this
   forked from; **re-verify the exact factory-method name against the pinned kctfork 0.13.0** — `KettleCompilation.kt`'s
   own comment already records that this project bumped past the 0.12.1 STACK.md originally recommended, and kctfork
   has changed method names across versions before). If that holds, obtaining Arrow's real `.kt` files (via a
   pinned git ref, vendored into a fixtures directory, or a resolved sources jar) and pointing `SourceFile.fromPath`
   at each one lets the SAME in-process `KotlinCompilation()` + `KettlePluginRegistrar` harness compile a whole real
   module — no new Gradle-based build integration, no `kettle-gradle-plugin` changes required for the acceptance
   tests themselves. `kettle-gradle-plugin`'s existing wiring (a standard `KotlinCompilerPluginSupportPlugin`,
   already applicable to any `kotlin("jvm")` compilation) is what ARROW-01's stated end-to-end criterion ("a real
   Scala 3 project can add a Kotlin library built with Kettle as a dependency") independently needs proven at least
   once too, but that is a smaller, separate concern from "how do we feed Arrow source into the existing test
   harness."

A fourth, lower-risk finding: **Arrow's live release/version data could not be pinned down with full confidence
during this research** — see Open Question 1. The one clean signal obtained is `git`-fetched: Arrow's own
`gradle/libs.versions.toml` on its default branch currently pins `kotlin = "2.4.10"`, one patch version ahead of
Kettle's pinned `2.4.0`. Given Pitfall 8 (Kotlin plugin-API instability across even minor bumps) is already a known
project risk, a one-patch gap is unlikely to matter for source-level compilation (Kettle only reads resolved IR, not
compiler-internal APIs), but this must be an explicit, written-down risk-acceptance in the plan, not a silent
assumption.

## Architecture Patterns

### Pattern 1: The `MODULE$` fix — concrete mechanism, traced end to end

**What exists today (the gap):**

```
Scala3TastyEmitter.writeTo()  [kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt:98-108]
  unit.moduleClassPath?.let { relative ->
      ...
      Files.write(path, KettleClassFileWriter.emptyClass(...))   // <-- zero fields, zero methods, zero <clinit>
  }
```

`KettleClassFileWriter.emptyClass()` is explicitly documented as producing "a public, extends java.lang.Object, no
fields, no methods, no attributes" class — by design, for the case where "Scala 3 takes the entire signature from
the `.tasty`; the class file is only the carrier." That design assumption is TRUE for the root class (TASTY drives
typechecking; only the JVM-loadable carrier needs to exist) but FALSE for a module class the JVM actually
dereferences a static field on at runtime (`GETSTATIC Foo$.MODULE$`) and then calls an instance method on
(`INVOKEVIRTUAL Foo$.bar(...)`) — that's exactly what a Scala 3 caller's compiled bytecode does for
`import kettle.emitted.Ext$package$.foo` / any extension-method or top-level-function call. `RuntimeBackingSpec.of()`
[`kettle-tasty-emitter/.../classfile/RuntimeBackingSpec.kt:46-79`] returns `null` for exactly this case ("a plain
object, or the `$package` facade"), so `RuntimeBackingPass` [`.../classfile/RuntimeBackingPass.kt`] — the post-compile
step that already backs `Point$`/`Color$` — never even runs against it.

**What already exists as the reusable primitive:**

`ClassFileEditor.moduleClass(internalName, interfaces, build)`
[`kettle-tasty-emitter/.../classfile/ClassFileEditor.kt:198-250`] builds, from scratch, in this exact order:
1. `public final class <internalName> extends java.lang.Object` (`ACC_PUBLIC | ACC_FINAL | ACC_SUPER`)
2. `public static final <internalName> MODULE$` field
3. `private <init>()V` calling `super()`
4. Caller-supplied members via the `build: Emitter.() -> Unit` lambda (an `Emitter` exposes `.method(name, descriptor) { ...bytecode... }`, `.field(...)`, and `.appendToClinit { ... }`)
5. `static <clinit>()V` that does `NEW <internalName>; DUP; INVOKESPECIAL <init>; PUTSTATIC MODULE$`, then runs any registered `appendToClinit` bodies, then `RETURN`

This is verified (not merely structurally, but by real JVM reflective execution — `DataClassRuntimeBackingTest`,
`EnumRuntimeBackingTest`) already used for `Point$`/`Color$`. `CaseClassRuntimeBacking.moduleClass()`
[`.../classfile/CaseClassRuntimeBacking.kt:132-199`] is the closest real precedent for "how a caller uses
`ClassFileEditor.moduleClass()`'s `Emitter` to add real behavior" — e.g.:

```kotlin
method("apply", applyDescriptor) {
    constructAndReturn(root, ctorDescriptor, paramDescriptors)   // NEW root; DUP; <load args>; INVOKESPECIAL <init>; ARETURN
}
```

**What the facade fix needs that's genuinely new — forwarding bodies, not field-based accessor bodies:**

Case-class/enum module methods construct/read the ROOT class's own fields (`Point$.apply` does `NEW Point; ...`).
A facade module method instead needs to **forward** to a real, already-compiled Kotlin static method that already
contains the correct logic — e.g. Kotlin `fun foo(x: Int): String = ...` in file `Tops.kt` compiles (by Kotlin's
own well-established JVM file-facade convention — capitalize the file base name, strip `.kt`, append `Kt`,
overridable per-file via `@file:JvmName("...")`) to `public static final String foo(int)` on `TopsKt.class`. The
Scala-visible module method `Tops$package$.foo(int): String` needs a body that is simply:

```
ALOAD each param in order (matching the real static method's descriptor)
INVOKESTATIC TopsKt.foo(I)Ljava/lang/String;
ARETURN (or IRETURN/etc. per return type)
```

This is a strict SUBSET of what `CaseClassRuntimeBacking`/`EnumRuntimeBacking` already do (no field reads, no
switch statements, no boxing/unboxing beyond what the descriptor already requires) — a "thin forwarder," the
simplest of the three runtime-backing shapes built so far. Extension functions forward identically, except the
receiver becomes the real static method's first parameter (this is already how Kotlin itself compiles extension
functions — `fun Either<L,R>.orNull(): R? = ...` becomes `static R orNull(Either)` on the file facade class) —
Kettle's mapper already models this via `Scala3DefDef.receiverParam` (Phase 6), so the forwarding-body generator has
the exact parameter list it needs already available from the Scala3 tree model.

**What's genuinely new and needs building (not present anywhere in the codebase today):**

- A way to know, for a given top-level/extension declaration, the REAL Kotlin-compiled JVM host class + method
  descriptor to forward to. Nothing in `kettle-compiler-plugin`'s IR extraction currently computes or records
  Kotlin's file-facade class name (verified by grep — no `fileClassName`/`JvmFileClassUtil`/`packagePartClassName`
  hits anywhere in `kettle-compiler-plugin/src/main`). This must be added: either (a) read it directly from IR at
  extraction time (`IrFunction.parent` for a top-level/extension function is an `IrFile`; Kotlin's own
  `JvmFileClassUtil`/`fileClassInfo` APIs — already resolved, on the compiler's own classpath since Kettle already
  depends on `kotlin-compiler` — expose the exact facade name including `@JvmName` overrides), or (b) apply the
  descriptor-safety-rule discipline of Phase 4 and derive it post-compile by reading the real emitted `.class`
  directory for a class matching the expected naming convention, falling back to `Skipped(reason)` on mismatch —
  mirroring `CaseClassRuntimeBacking.apply()`'s "never trust the sidecar over the real class file" rule. Given this
  project's established ground-truth-measurement discipline, (a) should still be verified against real kotlinc
  output (including a file using `@file:JvmName` and a file whose name isn't a legal Kotlin identifier once
  capitalized) before being trusted, but is likely the lower-risk path since it reuses signature information Kettle
  already extracts rather than re-deriving it from bytecode a second time.
- A `RuntimeBackingKind` (or equivalent) for "module facade with forwarding methods," extending `RuntimeBackingSpec`
  (currently a two-case `enum class RuntimeBackingKind { CASE_CLASS, ENUM }`) — additive, following the exact
  pattern Phase 4 already established for adding `ENUM` alongside `CASE_CLASS`.
- Whether this needs the post-compile sidecar mechanism at all, or can be built directly at `IrGenerationExtension`
  time inside `Scala3TastyEmitter.writeTo()` (unlike case classes/enums, a facade forwarding method doesn't need to
  read kotlinc's real class file's field layout — it only needs the target method's descriptor, which Kettle
  already computed to build the `Scala3DefDef` in the first place). Building it at emission time would be simpler
  (no sidecar round trip) but breaks the "never trust computed descriptors over the real compiled artifact" safety
  discipline Phase 4 established. **This is a real design decision for planning, not resolved by this research** —
  recommend keeping the post-compile sidecar path for consistency and safety, accepting the extra plumbing.

**Ground-truth note on `MODULE$` vs `INSTANCE` naming (already measured, not new):** `KettleClassFileWriter`'s own
KDoc already records the measured distinction — "Kotlin `object Solo` -> `Solo.class` with an `INSTANCE` field,
never `Solo$.class`" — and Phase 4's `CaseClassRuntimeBacking`/`EnumRuntimeBacking` already build real `Point$`/
`Color$` module classes using `MODULE$` (matching real scalac's own convention, per `ClassFileEditor.moduleClass()`).
This fact does not need re-measuring for Phase 8 — it's already ground-truthed and load-bearing in shipped code.
Planning should still budget a quick `javap -p` sanity check as part of TDD setup (per this project's standing
discipline), but should not treat this as an open question.

### Pattern 2: Obtaining and feeding real Arrow source into the existing harness

Every real-pipeline acceptance test in this codebase (`KettleCompilation.compile`,
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`) works the same way: build a
kctfork `KotlinCompilation()`, attach `KettlePluginRegistrar` as a `compilerPluginRegistrars` entry, set
`inheritClassPath = true`, and supply `sources` as a list of kctfork `SourceFile` values. Today every caller uses
`SourceFile.kotlin(name, text)` with an inline string. The kctfork/kotlin-compile-testing `SourceFile` sealed type
also supports constructing a source from an existing file on disk (the upstream library's long-standing
`SourceFile.fromPath`-shaped API) — if the pinned kctfork `0.13.0` (per `KettleCompilation.kt`'s own comment; note
this has already drifted from STACK.md's original `0.12.1` recommendation) still exposes this, real Arrow `.kt`
files vendored into a fixtures directory (or resolved from a pinned git ref/tag) can be fed through the identical
harness used by every other phase, with no `kettle-gradle-plugin` involvement needed for the acceptance-test suite
itself. **This must be verified directly against the pinned kctfork version early in planning** (a five-minute spike:
point one `SourceFile.fromPath` call at a real `.kt` file on disk and confirm `KettleCompilation.compile` accepts
it) — this is the single biggest unknown flagged in the task brief, and this research narrows it to "confirm one API
surface still exists," not "design a new build-integration subsystem."

Two ways to obtain Arrow's real source, in order of recommended simplicity:
1. **Vendor a pinned subset** — `git clone`/sparse-checkout `arrow-kt/arrow` at a specific tag, copy the
   `arrow-libs/core/arrow-core/src/commonMain/kotlin` (or equivalent JVM source set — Arrow is Kotlin Multiplatform,
   so the real source lives under a KMP source-set path, not a flat directory; confirm the exact path at planning
   time since it moves between Arrow versions) subtree into a `kettle-compiler-plugin/src/test/resources/arrow/` (or
   similar) fixtures directory, checked into this repo, pinned to one commit. This makes the test suite fully
   reproducible and avoids a network dependency in CI.
2. **Resolve `arrow-core`'s published `-sources.jar`** from Maven Central at build/test time and unpack it. Simpler
   to wire (no manual vendoring step) but couples CI to Maven Central availability and to whatever version is
   currently published, which drifts — less reproducible than (1).

Recommend (1): this project's own established discipline (pinned Kotlin/Scala versions, `-PscalaTestVersion` matrix,
frozen golden-byte fixtures) strongly favors reproducibility over convenience, and a pinned vendored subset is a
direct continuation of that pattern.

Because Arrow is Kotlin Multiplatform (`commonMain`/`jvmMain` source sets, `expect`/`actual` declarations — the
latter explicitly Out of Scope per REQUIREMENTS.md's Out-of-Scope table), the vendored subset needs to specifically
target Arrow's JVM-resolvable source set, not the whole multiplatform module tree, and any `expect`/`actual` pairs
that leak into `commonMain` need the actual-JVM implementation, not the expect-only declaration. This is a concrete,
previously-unflagged risk this research surfaces: **08-CONTEXT.md and the original project research did not mention
Arrow being KMP**, and it changes "grab arrow-core's source" from "copy one directory" to "identify and merge the
right source-set combination for a JVM-only compile."

### Pattern 3: Unsupported-feature registry — where it plugs in

No such registry exists today (confirmed by grep across `kettle-compiler-plugin` and `kettle-mapper` — no
"unsupported," "skip," or "diagnostic registry" concept). The natural integration point, following this project's
existing architecture (ARCHITECTURE.md's own "per-declaration try/catch isolation in the mapper/emitter" principle,
already the stated design intent though not yet built):

- **Where:** `kettle-mapper`'s `KotlinToScala3Mapper` is the natural home — it already makes per-declaration
  mapping decisions (e.g. `SealedHierarchySynthesis.unrepresentableReason()`, which ALREADY exists as a
  per-declaration "why this can't be mapped, structured as a reason string" pattern for sealed hierarchies). The
  registry should generalize this existing `unrepresentableReason`-style mechanism into a named, reusable construct
  (e.g. a sealed `MappingOutcome` / `UnsupportedConstruct` type) rather than inventing a parallel mechanism.
- **What triggers it:** constructs explicitly out of v1 scope and likely to appear somewhere in arrow-core's real
  source even if the curated call sites avoid them directly — reified generics (Arrow uses these in some inline
  helper functions), delegated properties, coroutines/suspend (should not appear in arrow-core itself, since
  coroutines live in `arrow-fx-coroutines`, but verify), and — pending Open Question 2's resolution — possibly
  `Raise`-DSL declarations if they're not otherwise filtered out at the source level.
- **How the decision surfaces:** per ARCHITECTURE.md's explicit recommendation, "skip with warning, not abort the
  module" — the IR extraction / mapping pass must catch a per-declaration failure, log a diagnosable message (naming
  the construct and its source location — Kotlin IR elements carry `IrElement.startOffset`/`fileEntry` for this),
  and continue processing the rest of the module. This is architecturally consistent with the project's own
  Anti-Pattern-avoidance principle already documented in ARCHITECTURE.md ("nothing Kettle does can or should alter
  `.class` output... failure must be isolated to that declaration").

## Arrow's Actual API Surface (for curated call-site selection)

Fetched from Arrow's own current documentation (`arrow-kt.io/learn`) during this research — concrete, real names to
target, not placeholders:

- **`Either<E, A>`** (`Left`/`Right`): `.map`, `.flatMap`, `.mapLeft`, `.fold(ifLeft, ifRight)`, `.getOrElse`,
  `Either.catch { }` (wraps a throwing computation), `.left()`/`.right()` (extension functions building an `Either`
  from a bare value — good extension-function-execution targets). The `either { }` builder / `.bind()` belongs to
  the `Raise` DSL family (Open Question 2 territory) — avoid for the curated non-Raise suite.
- **`Option<A>`** (`Some`/`None`): `.map`, `.fold(ifEmpty, ifSome)`, `.getOrElse`; `Option.fromNullable`,
  `.some()`/`none()` extension-style constructors.
- **`Ior<A, B>`** (`Left`/`Right`/`Both` — a genuine three-branch sealed hierarchy, the best available real-world
  test of Phase 5's nested/exhaustive sealed-hierarchy work beyond `Either`'s two branches): `.fold(ifLeft, ifRight,
  ifBoth)` is the idiomatic three-way pattern-match entry point — an excellent literal test of "when over a 3-case
  sealed hierarchy, translated and exhaustiveness-checked," directly exercising BODY-02/SEALED-03 at real-world
  scale. `.crosswalk`/`.traverse` (seen in fetched docs) are good secondary extension-function targets.
- **Generics-with-variance**: `Either<out E, out A>`/`Option<out A>` themselves are covariant in their type
  parameters — every one of the above call sites already exercises TYPE-03 (declaration-site variance) "for free"
  at real-world volume, satisfying part of ARROW-02's "generics-with-variance" clause without needing a separately
  contrived fixture.

Recommend the curated suite structure: one acceptance test class per targeted feature area (mirroring the existing
`*AcceptanceTest.kt` one-class-per-feature convention), each with the same positive/negative-case pattern already
used elsewhere in this codebase (e.g. `Either.Right` executed AND `Either.Left` executed and pattern-matched, not
just the happy path — directly satisfying ARROW-03's explicit "not just happy-path" wording).

## Anti-Patterns to Avoid

### Anti-Pattern 1: Treating "compile Arrow" as a binary pass/fail sweep

Already flagged by PITFALLS.md (Pitfall 10) and explicitly locked in 08-CONTEXT.md — restated here because it's the
single easiest thing to accidentally regress to under real-world-library time pressure. A whole-module compile that
merely "doesn't crash" proves nothing about the curated call sites actually executing correctly at runtime. Keep the
binary whole-module compile (useful as a smoke test / unsupported-construct-registry exercise) strictly separate
from, and subordinate to, the curated tier-3 call-site suite.

### Anti-Pattern 2: Fixing the `MODULE$` gap only for the exact shapes Arrow happens to need

Given the fix is a natural generalization of `ClassFileEditor.moduleClass()` (already general-purpose), narrowly
scoping it to only `$package$`/`Ext$package$` shapes (and not plain Kotlin `object`s, which today ALSO get
`KettleClassFileWriter.emptyClass()` per `Scala3TastyEmitter.writeTo()`'s own comment: "A module class file...
exists in real scalac output... and no Kotlin compiler emits one" — this applies uniformly to `Solo$`, `Pair$`
(companion), and `Tops$package$`) would leave a known-identical gap unfixed for plain objects with real (non-data,
non-enum) methods, which Arrow's own source likely also contains (companion objects with factory functions, e.g.
`Either.Companion` methods beyond what data-class backing already covers). Recommend the general fix per
08-CONTEXT.md's own "Claude's Discretion" note.

### Anti-Pattern 3: Skipping the KMP-source-set investigation because "it's just Kotlin files"

Arrow being Kotlin Multiplatform is a genuinely new fact this research surfaces (see Pattern 2) — treating Arrow's
GitHub source tree as a flat pile of `.kt` files without checking which source set they live under risks vendoring
`expect` declarations without their `actual` JVM counterparts, producing compile failures that look like Kettle bugs
but are actually a source-selection mistake.

## Open Questions

### Open Question 1: Arrow's exact current version and Kotlin-compatibility floor — NOT resolved by this research

WebSearch/WebFetch results gathered during this research were internally inconsistent: one query reported
`arrow-core` latest stable as `2.2.2.1`, another (from a GitHub releases page fetch) reported `2.2.3` as latest
stable with `2.3.0-alpha.4` in prerelease, and a direct Maven Central Solr API query returned `2.1.2` as the newest
indexed version (timestamp corresponding to roughly mid-2025). These do not agree, and none could be cross-verified
against a live, authoritative source within this research's tool access. The one fact obtained via a direct
raw-file fetch (higher confidence than search-summarized results): Arrow's own `gradle/libs.versions.toml` on its
default branch currently pins `kotlin = "2.4.10"`. **Planning MUST re-run a direct, current check** — e.g.
`curl -s https://search.maven.org/solrsearch/select?q=g:io.arrow-kt+AND+a:arrow-core-jvm&core=gav&rows=5&wt=json` (
note: confirm whether the JVM-specific artifact is `arrow-core` or `arrow-core-jvm` for the KMP-published
coordinates — another thing this research could not fully pin down) and `git ls-remote --tags
https://github.com/arrow-kt/arrow` — before locking the target version in a plan. Do not carry this document's
version numbers into planning as fact.

### Open Question 2: Does `Raise` living inside `arrow-core` change the exclusion mechanism?

See "Deferred Ideas" above. This research found (via fetched Arrow docs, `arrow-kt.io/learn/typed-errors/...`)
that the `Raise` DSL is documented as part of Arrow's core typed-errors story, with `Either`/`Ior` described as
"wrappers" around the same underlying `Raise` machinery in the SAME `arrow-core` artifact — not a separate module.
If true, planning needs to decide between source-level filtering (exclude `arrow.core.raise`-package files from the
vendored subset) and registry-level skipping (compile everything, let unsupported constructs degrade to
skip-with-warning). This research recommends verifying the actual package/module boundary directly (inspect a real
`arrow-core` sources jar or the vendored source tree once obtained) as an early planning task, since it changes
which mechanism the "excluding Raise" locked decision actually rests on.

### Open Question 3: Does `SourceFile.fromPath` (or equivalent) still exist on kctfork 0.13.0?

Flagged above (Pattern 2) as the load-bearing unknown for "how do we feed real Arrow source into the existing
harness." Not verified directly during this research (would have required inspecting the actual kctfork 0.13.0 jar,
out of this research's scope) — recommend this be literally the first thing planning/execution verifies, since the
whole "reuse the existing harness with no new subsystem" recommendation depends on it. If it does NOT exist, the
fallback is reading each vendored `.kt` file's text and constructing `SourceFile.kotlin(name, text)` per file — a
trivial workaround (`File(path).readText()`), not a design problem, so this is a low-severity risk even in the
worst case.

## Don't Hand-Roll

- **Module-class-from-scratch construction** — `ClassFileEditor.moduleClass()` already exists and is proven; do not
  write a second ASM-based module-class builder for the facade case.
- **The forwarding-descriptor computation** — reuse whatever `Scala3DefDef`/`KFunction` signature information
  Kettle's mapper already computed to emit the TASTY signature; do not re-derive parameter types from scratch for
  the forwarding call.
- **The unsupported-declaration reason-string pattern** — `SealedHierarchySynthesis.unrepresentableReason()`
  already establishes this project's idiom for "a per-declaration reason this can't be mapped"; generalize it,
  don't invent a parallel convention.
- **The tier-3 acceptance-test harness** — `KettleCompilation.compile` + `ScalaOracle` + `KettleEmittedClasspath`;
  every prior phase's acceptance tests are the direct template.

## Code Examples

### The exact forwarding shape a facade `MODULE$` fix needs to emit

Reference shape (illustrative — exact opcodes depend on the real target descriptor, following
`CaseClassRuntimeBacking`'s existing `loadArgs`/box/unbox helpers in `ClassFileEditor`-adjacent code):

```
// Tops$package$.foo(I)Ljava/lang/String;  forwarding to TopsKt.foo(I)Ljava/lang/String;
ILOAD 1                                        // load the one int parameter
INVOKESTATIC dev/kettle/emitted/TopsKt.foo (I)Ljava/lang/String;
ARETURN
```

For an extension function `fun Either<L,R>.orNull(): R?` (Kotlin compiles the receiver as the first static
parameter):

```
// Ext$package$.orNull(Lkettle/emitted/Either;)Ljava/lang/Object;  forwarding to EitherKt.orNull(Either)
ALOAD 1                                        // the receiver, passed as parameter 1 of the Scala extension method
INVOKESTATIC dev/kettle/emitted/EitherKt.orNull (Lkettle/emitted/Either;)Ljava/lang/Object;
ARETURN
```

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), via Gradle `test` tasks per module — unchanged from every prior phase |
| Config file | none — Gradle's default JUnit Platform wiring, established Phase 1 |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "dev.kettle.plugin.<TestClass>" -PscalaTestVersion=3.3.8` |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-gradle-plugin:test -PscalaTestVersion=3.3.8` (repeat `-PscalaTestVersion=3.8.4`) |
| New fixture asset | a pinned, vendored subset of real Arrow `.kt` source files (location TBD by planning — e.g. `kettle-compiler-plugin/src/test/resources/arrow/`), checked into the repo at a fixed commit/tag, JVM-source-set-only (KMP `commonMain`+`jvmMain`, no `expect`-only files without their `actual`) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| ARROW-01 | A real Scala 3 consumer file resolves/typechecks against Kettle-emitted TASTY for a real Kotlin library dependency, no Java-interop fallback | real-pipeline acceptance (rung 3) — likely reuses `ScalaOracle`/`KettleEmittedClasspath` against the Arrow-derived output, plus at least one genuine Gradle-based "add as a dependency" smoke test per the literal wording | new test class, e.g. `ArrowDependencyAcceptanceTest` (`kettle-compiler-plugin` or a new integration module) | ❌ Wave 0 — does not exist |
| ARROW-02 | Kettle processes Arrow's stable core surface (Either/Option/Ior/extension functions/generics-variance), excluding Raise/context-receivers, without aborting on unsupported constructs elsewhere in the module | real-pipeline acceptance (rung 3) per curated call site, PLUS a whole-module compile-with-registry smoke test (Anti-Pattern 1: keep these separate) | new test classes, e.g. `ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`, `ArrowModuleCompileSmokeTest` | ❌ Wave 0 — does not exist |
| ARROW-03 | Comprehensive per-feature suite, not just happy-path | same test classes as ARROW-02, each with an explicit negative/edge case (e.g. `Either.Left` executed and pattern-matched, not just `Right`) | same as above | ❌ Wave 0 — does not exist |
| (prerequisite, no ARROW-ID but load-bearing) `MODULE$` runtime-backing fix | A generated module/companion facade class executes correctly when a Scala 3 caller invokes a forwarded top-level/extension function | real-pipeline acceptance (rung 3) — this should land BEFORE the Arrow-specific tests per 08-CONTEXT.md's own sequencing note ("early plan... not bolted on at the end") | new test class, e.g. `ModuleFacadeRuntimeBackingTest` (`kettle-tasty-emitter` or `kettle-compiler-plugin`, mirroring `DataClassRuntimeBackingTest`/`EnumRuntimeBackingTest`'s pattern) | ❌ Wave 0 — does not exist; existing `ExtensionAcceptanceTest`/`TopLevelAndObjectAcceptanceTest` cover typecheck-only, never execution |
| (prerequisite) unsupported-feature registry | An out-of-v1-scope construct encountered during whole-module compilation degrades to skip+diagnostic, not module-abort | integration test over a small multi-declaration fixture (one supported decl + one deliberately-unsupported decl in the same file/module), asserting the supported one still emits correctly and the unsupported one produces a diagnosable message | new test class, e.g. `UnsupportedFeatureRegistryTest` (`kettle-mapper` or `kettle-compiler-plugin`) | ❌ Wave 0 — does not exist |

### Sampling Rate
- **Per task commit:** targeted `--tests` run of the new/changed acceptance test class, one matrix leg (3.3.8)
- **Per wave merge:** whole-module `:kettle-compiler-plugin:test` (and `:kettle-tasty-emitter:test` for the
  `MODULE$` fix waves) on both matrix legs (3.3.8 and 3.8.4)
- **Phase gate:** Full downstream gate (`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test
  :kettle-compiler-plugin:test :kettle-gradle-plugin:test`) green on both legs before `/gsd:verify-work`, matching
  every prior phase's closing discipline (04-13/05-06/06-06/07-02)

### Wave 0 Gaps
- [ ] `ModuleFacadeRuntimeBackingTest` (or equivalent) — permanent, real-pipeline proof that a Kettle-synthesized
  module/facade class (`$package$`, or a plain `object` with non-data/non-enum methods) EXECUTES correctly for a
  real Scala 3 caller — the load-bearing prerequisite for everything else in this phase. Should land first per
  08-CONTEXT.md's own sequencing note.
- [ ] `UnsupportedFeatureRegistryTest` (or equivalent) — permanent proof the "skip with warning, don't abort" registry
  works on a small deliberate fixture before it's trusted against Arrow's real, larger source tree.
- [ ] `ArrowEitherAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowIorAcceptanceTest`,
  `ArrowExtensionFunctionAcceptanceTest` (naming illustrative) — the curated ARROW-02/ARROW-03 call-site suite,
  each with positive + negative/edge cases, reusing `KettleCompilation`/`ScalaOracle`/`KettleEmittedClasspath`
  verbatim but pointed at real vendored Arrow source instead of inline fixtures.
- [ ] `ArrowDependencyAcceptanceTest` (or a small standalone Gradle integration-test project under
  `kettle-testkit` or a new fixtures module) — the literal ARROW-01 end-to-end criterion: a real Scala 3 project
  depending on a Kettle-built jar. No existing test in this codebase does this against a real Gradle-published
  artifact (existing tests all work in-process against `KotlinCompilation`'s in-memory output) — this is new
  test-infrastructure territory, not just a new test class, and should be scoped carefully in planning (may reuse
  `kettle-gradle-plugin`'s own existing `GradleRunner`-based tests, if any exist, as a starting template — verify
  during planning).
- [ ] A vendored, pinned subset of real Arrow `.kt` source under version control — the concrete fixture asset every
  test above depends on; obtaining and correctly scoping this (JVM source set only, Raise-question resolved) is
  itself a Wave 0 task, likely the first one, since every other test in this phase depends on it existing.

*(No existing Phase 1-7 test infrastructure changes are needed beyond what's listed — `KettleCompilation`,
`ScalaOracle`, `KettleEmittedClasspath`, `AstDecoder`/`TastyDump` are all reused verbatim.)*

## Sources

### Primary (HIGH confidence — verified directly against this repo's own source)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` — the existing
  `moduleClass()`/`augment()` primitives, already proven for `Point$`/`Color$`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt` — the `emptyClass()`
  currently used (wrongly, for module classes) for every facade
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` — confirms `of()`
  returns `null` for the `$package` facade case, explaining why `RuntimeBackingPass` never touches it
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`,
  `CaseClassRuntimeBacking.kt` — the exact post-compile sidecar mechanism and forwarding-adjacent bytecode patterns
  to reuse
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` — where `emptyClass()` is called
  for the module-class path (lines ~93-108)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3DefDef`'s corrected KDoc (07-02),
  naming the `Ext$package$`/`MODULE$` gap explicitly as a carried-forward Phase 8 risk
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt` — confirms the existing
  harness feeds inline `SourceFile.kotlin(name, text)`, and records the pinned kctfork version as `0.13.0`
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionAcceptanceTest.kt` — confirms extension-function
  tests today assert `scalac` typecheck success only, never runtime execution
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` — confirms the Gradle plugin is a
  standard `KotlinCompilerPluginSupportPlugin` with no existing "attach a real external library" test pattern
- `.planning/phases/07-method-body-ir-translation/07-02-SUMMARY.md`,
  `.planning/phases/07-method-body-ir-translation/07-RESEARCH.md` — the carried-forward risk statement and its
  original discovery context
- `gradle/libs.versions.toml` — confirms Kotlin `2.4.0` is this project's currently pinned version

### Secondary (MEDIUM confidence — fetched during this research, some internally inconsistent, flagged as Open Questions)
- `arrow-kt.io/learn` (via Context7, library ID `/websites/arrow-kt_io_learn`) — Either/Option/Ior API surface
  (`.map`, `.flatMap`, `.mapLeft`, `.fold`, `.getOrElse`, `Either.catch`, `.left()`/`.right()`, Ior's three-way
  `.fold`) — MEDIUM-HIGH confidence, official docs source, but Context7's indexed snapshot freshness relative to
  "today" (2026-08-27) is unverified
- `github.com/arrow-kt/arrow` raw `gradle/libs.versions.toml` fetch — confirms `kotlin = "2.4.10"` on Arrow's default
  branch — MEDIUM-HIGH confidence (direct raw-file fetch, but branch/tag pinning at Arrow's end wasn't cross-checked)
- WebSearch/WebFetch results for arrow-core's current release version — LOW-MEDIUM confidence, internally
  inconsistent across three separate queries (see Open Question 1); do not treat as settled
- Maven Central Solr API query for `arrow-core` version history — MEDIUM confidence (structured API response, but
  incomplete/possibly stale relative to "now")
- Kotlin JVM file-facade naming convention (`FooKt`, `@file:JvmName` override) — HIGH confidence, well-established
  Kotlin language behavior, not independently re-verified via `javap` during this research (recommend a quick
  ground-truth check during planning per this project's standing discipline)

---
*Research completed: 2026-08-27*
*Ready for planning: yes, with three explicit Open Questions (Arrow version/compat, Raise packaging, kctfork
`SourceFile.fromPath` availability) that planning must resolve before locking scope — none of them block STARTING
planning, since each has a clear, bounded verification step and a low-severity fallback if the optimistic answer
doesn't hold*
