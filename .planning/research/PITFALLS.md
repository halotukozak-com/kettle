# Pitfalls Research

**Domain:** Consumer-side Kotlin `@Metadata` + `.class` bytecode → Scala 3 TASTY generation, bolted onto a
codebase that so far only had a Kotlin-compiler-plugin path (Kettle v1.2 "Consumer-Side TASTY Generation")
**Researched:** 2026-09-04
**Confidence:** HIGH for the pipeline-coupling facts (read directly from `RuntimeBackingPass`,
`TastyAttributionPass`, `ClassFileEditor`, `KettleGradlePlugin`, `KotlinDecls.kt`, `ScalaOracle`,
`kettle-model/build.gradle.kts`) and for the two blocker questions (dotty `ClassfileParser` current-`main`
source confirms the `.class`↔`.tasty` pairing rule; `kotlin-metadata-jvm` docs confirm the `LATEST_STABLE +
1` version ceiling). MEDIUM for the exact JVM/metadata byte shapes each construct needs — deliberately
unverified here because this project's discipline is to measure those against real kotlinc/scalac output
inside the owning phase, not trust a research doc.

This file is Kettle-pipeline-specific. It does not repeat generic "read an artifact carefully" advice.
Every pitfall names the Kettle component that breaks and the phase practice that prevents it. Phase
numbering continues from **19** (STATE.md); phases are referred to by role until the roadmap exists.

---

## The two foundation-phase blockers (measure before any construct-coverage work)

Both of these decide whether the committed v1.2 architecture (reuse `kettle-mapper` + `kettle-tasty-emitter`
unchanged; only a new extraction front-end) is even viable. Neither can be answered from training data or
from v1.0's notes alone — v1.0's `.class`↔`.tasty` ground truth (02-01) was measured on **scalac 3.3.8
only**, and the metadata-version question never came up because the compiler plugin always ran inside the
library author's own pinned kotlinc.

### BLOCKER A — a standalone `.tasty` is silently ignored; Kettle MUST rewrite the dependency's `.class` files

**What goes wrong:**
The naive v1.2 mental model — "resolve the Kotlin jar, drop a `Foo.tasty` next to it on the classpath,
scalac picks it up" — does not work. Current dotty `ClassfileParser` (main branch, ~3.8.x) only reaches a
`.tasty` file via its **sibling `.class` file's `TASTY` attribute** (16 UUID bytes). The scan logic:

- `.class` has a `TASTY` attribute + sibling `.tasty` present → load from TASTY, UUID-checked.
- `.class` has a `TASTY` attribute + **no** sibling `.tasty` → hard error: *"Loading Scala 3 binary from
  $classfile. It should have been loaded from `.tasty` file. This `.tasty` file is missing. Try cleaning
  the project."*
- `.class` has **no** `TASTY` attribute (every untouched Kotlin classfile) → parsed as a plain
  Java/Scala-2 classfile. Any `.tasty` sitting beside it is **never opened** — no error, no warning. This
  is exactly v1.0's 02-01 finding, still true on current `main`.

So Kettle v1.2 must produce a **derived jar** for every Kotlin dependency: the original `.class` files
patched with a `TASTY` attribute whose UUID matches, plus the `.tasty` files, plus every runtime-backing
`.class` (`Foo$`, forwarders — see Blocker-adjacent Pitfall 4). There is no "standalone TASTY" or
`-Ytasty-only` classpath mode as of Scala 3.8.x. `-from-tasty` is a *compile mode* (`.tasty`/`.jar`
arguments), not a library-resolution mechanism, and it recompiles rather than typechecks-against.

**Why it happens:**
v1.0's Gradle plugin hides this: `TastyAttributionPass` already patches kotlinc's fresh `.class` output
in place (`CompanionClassWriter.addTastyAttributes`). A developer reading only the `kettle-tasty-emitter`
public surface sees ".tasty emission" and assumes that is the deliverable. The classfile-patching half is
the load-bearing part and it is the part that becomes hard when the `.class` files live in a dependency
you don't own.

**How to avoid:**
- **Foundation-phase spike, measurement only, no production code:** on BOTH matrix legs (3.3.8 and 3.8.4,
  plus check whatever the newest CI leg is by then), take a real published Kotlin jar (a 2-class toy, then
  Arrow), hand-produce a derived jar (patched `.class` + `.tasty`), point real `ScalaOracle.compile` at it
  as `extraClasspath`, and confirm resolution + a rung-3 execution. Confirm the UUID check fires (feed a
  deliberately mismatched pair, assert the loud error).
- Decide the derived-artifact packaging in the same spike: a real jar with a content-hash-derived version
  (see Pitfall 9), not a loose directory, so downstream build tools treat it as an ordinary binary dep.
- Explicitly answer: does the derived jar **replace** the original Kotlin jar on both the compile and the
  runtime classpath, or sit in front of it? (It must replace — see Pitfall 3, classpath ordering.)

**Warning signs:**
- scalac compiles but every Kotlin type resolves to its Java-interop shape (no extension methods, no
  case-class `unapply`, `Option` is `java.lang.Object`-ish) → the `.tasty` was ignored, `.class` not
  attributed.
- *"It should have been loaded from `.tasty` file … This `.tasty` file is missing"* → attribute written,
  sibling `.tasty` not placed in the same package path inside the jar.
- *"TASTY UUID … does not match"* → stale `.tasty` paired with a freshly re-patched `.class` (or vice
  versa); the two must be produced and packaged atomically.

**Phase to address:** Foundation phase (first spike). A "no-go / needs a different mechanism" outcome here
changes the whole milestone shape, so it gates everything.

---

### BLOCKER B — metadata version skew: a published jar can be compiled with ANY kotlinc

**What goes wrong:**
Kettle is pinned to Kotlin 2.4.0, so it will depend on `kotlin-metadata-jvm` ~2.4.x. That library reads
`@Metadata` only up to **`JvmMetadataVersion.LATEST_STABLE_SUPPORTED + 1`** — i.e. the pinned version and
exactly one minor beyond (per the docs: "Kotlin compiler 2.1 can read metadata from 2.2, but not 2.3").
A jar published by Kotlin 2.6+ (inevitable within this milestone's lifetime):

- `KotlinClassMetadata.readStrict(...)` **throws** on the too-new `mv`. If the front-end calls `readStrict`
  unguarded, extraction aborts for the whole jar — violating the project's "skip with warning, never abort"
  contract.
- `KotlinClassMetadata.readLenient(...)` best-efforts it: returns a partial model, **silently dropping any
  construct encoded in a proto field the older reader doesn't know** (a new modifier, a new type-parameter
  shape, a new callable kind). This is the exact "typechecks but is subtly wrong / incomplete" failure mode
  this project fears — a Scala consumer sees a Kotlin class that's *missing members* with no diagnostic.
- Metadata read with `readLenient` **cannot be `write`-n back** — irrelevant for reading, but it means the
  front-end can never round-trip/normalise metadata; it must consume the lenient model as-is.
- Older jars (Kotlin 1.6 … 2.3) are the easy direction — backward compatibility is generally fine — but the
  `@Metadata(mv = ...)` shape has changed across 1.4→1.6→1.9→2.x (the `mv` array went 2-int vs 3-int; the
  `bytecodeVersion`/`bv` field was removed). The reader must not assume a fixed `mv` arity.

**Why it happens:**
The compiler-plugin path never had this problem — the plugin runs *inside* the exact kotlinc the library
author is using, so IR is always version-matched. A developer carries the "metadata is metadata" assumption
across and calls `readStrict` because the docs say it's "the strict, correct one."

**How to avoid:**
- **Foundation-phase spike:** produce the same toy library with several kotlinc versions (an old one, the
  pinned 2.4.0, and — via a nightly or a manually-bumped `mv` byte — a synthetic "too new" one). Feed each
  to the front-end. Pin the observed behaviour of `readStrict` vs `readLenient` at each skew in a permanent
  `MetadataVersionGroundTruthTest`.
- **Policy (decide in the spike, implement in the foundation phase):** read with `readLenient` always;
  inspect `KotlinClassMetadata` for the version and, when `mv > pinnedReaderCeiling`, emit **one
  module-level `UnsupportedFeature` diagnostic** ("this jar was compiled with Kotlin X, newer than Kettle's
  reader; some declarations may be incomplete") rather than either aborting or staying silent. When
  `mv` is wildly newer or `readLenient` itself throws (the docs note it still throws "if metadata is
  changed in an unpredictable way"), refuse the whole class with a located diagnostic.
- Track the reader-ceiling version in one named constant next to Kettle's Kotlin pin, so a future Kotlin
  bump is a one-line change with a test that fails loudly if the two drift.

**Warning signs:**
- An exception with `JvmMetadataVersion` / "unsupported metadata version" in the stack → `readStrict` on a
  too-new jar, or `readLenient`'s hard-fail path.
- Arrow (or any dep) extracts far fewer declarations than its metadata's own member count → lenient read
  silently dropped an unrecognised field.
- CI green today, a dependency minor-bumps its Kotlin, CI still green but the showcase loses a method.

**Phase to address:** Foundation phase (second spike), same phase as Blocker A.

---

## Critical Pitfalls

### Pitfall 1: Delivery as a Scala 3 compiler plugin cannot inject the TASTY — it must be a pre-step

**What goes wrong:**
A `dotty.tools.dotc.plugins.StandardPlugin` contributes `PluginPhase`s that run **inside** a compiler run,
after the frontend has already created the `Context`, fixed the classpath, and loaded/resolved the symbols
for every dependency. A plugin phase can rewrite trees; it **cannot** add a classpath entry or change how
the Kotlin dependency's symbols were loaded — that decision is already made by the time any phase runs. So
"a Scala 3 compiler plugin that emits `.tasty` for a resolved Kotlin dep before typechecking" is not
achievable with the stable plugin API. Research plugins (`-Yplugin`, earlier hook) are nightly-only and
their API is not stable across the 3.3.8 → 3.8.4 range Kettle must support.

**Why it happens:**
PROJECT.md's own milestone text offers "Scala 3 compiler plugin **or** a pre-compile step" as if
equivalent. The compiler-plugin framing is attractive because v1.0/v1.1 shipped a *Kotlin* compiler plugin,
so "write the Scala side as a compiler plugin too" feels symmetric.

**How to avoid:**
- Commit early (foundation phase) to a **pre-compilation artifact-production step**: an sbt task / Gradle
  artifact-transform / standalone CLI that takes the resolved Kotlin jar and produces the derived jar
  (Blocker A), which then enters dependency resolution as an ordinary binary. This is also what makes
  incremental compilation safe (Pitfall 8).
- If a plugin-shaped *entry point* is still wanted for ergonomics, it must be a build-tool plugin (sbt
  `AutoPlugin` / Gradle `Plugin<Project>`) that registers the transform — never a `scalac` `-Xplugin`.
- Keep the transform engine (metadata+bytecode → derived jar) as a plain library with a `main`, exactly
  like `TastyAttributionMain` is today, so it is testable without any build tool.

**Warning signs:**
- Prototype plugin's phase never sees the Kotlin symbols it wants, or sees them already resolved to Java
  shapes.
- Needing `runsBefore := Set("typer")` / `Set("parser")` and still being too late.

**Phase to address:** Foundation phase — the delivery-mechanism decision is part of the same spike as
Blocker A.

---

### Pitfall 2: The runtime-backing subsystem assumes a writable directory of fresh kotlinc `.class` files

**What goes wrong:**
`RuntimeBackingPass.run(rootDir)` walks a directory, reads each `.class`, and **overwrites it in place**
via `Files.write`. `CaseClassRuntimeBacking`, `EnumRuntimeBacking`, `ModuleFacadeRuntimeBacking`,
`ModuleFacadeRuntimeBacking`'s `PermittedSubclasses` patch, `DefaultForwarderRuntimeBacking`,
`CtorDefaultForwarderRuntimeBacking`, `OperatorAliasRuntimeBacking`, `PlainAccessorRuntimeBacking` — every
one is driven by "here is `rootDir`, read host `.class` bytes with this lambda, hand me back new bytes I
will write to disk." `TastyAttributionPass` is the same shape. This entire subsystem — the machinery that
makes rung-3 execution actually work (`MODULE$`, `apply`/`unapply`, mangled-name forwarders, sealed
`PermittedSubclasses`) — is architecturally coupled to "I own this output directory and it was just
written by kotlinc." In v1.2 that directory is the exploded contents of a **published dependency jar**.

Also: `RuntimeBackingPass` consumes `.kettle-backing` sidecar files that the *compiler plugin* writes
during compilation. In v1.2 there is no compiler-plugin pass writing sidecars — the front-end must produce
the equivalent `RuntimeBackingSpec` objects directly and drive the pass in-process, or the sidecar
round-trip has to be re-plumbed.

**Why it happens:**
The reuse-`kettle-tasty-emitter`-unchanged scope decision is read as "the emitter is a pure function
model → bytes." Most of it is. But `RuntimeBackingPass`/`TastyAttributionPass` are filesystem-mutating
orchestrators living in the same module, and they are exactly the parts v1.2 needs and cannot reuse
verbatim.

**How to avoid:**
- Foundation phase: audit every file in `kettle-tasty-emitter/.../classfile/` and classify each as
  (a) pure `bytes → bytes` (reusable unchanged), (b) filesystem orchestrator (needs a v1.2 driver). The
  `apply(spec, hostBytes) { host -> bytes? }` cores are almost all category (a); `RuntimeBackingPass` and
  `TastyAttributionPass` are category (b).
- Build the v1.2 driver to assemble a **new jar in a Kettle-owned working directory** (never touch the
  resolved artifact — Pitfall 3), reading original `.class` bytes from the source jar and writing patched
  + synthesised entries into the derived jar.
- Treat "reuse `kettle-tasty-emitter` unchanged" as true for the *pickler and the backing cores* and
  explicitly false for the *two passes* — write that into the milestone scope so it is not discovered mid-
  execution.

**Warning signs:**
- `RuntimeBackingPass.run` pointed at `~/.gradle/caches/...` (see Pitfall 3).
- The front-end has no `.kettle-backing` producer and `RuntimeBackingPass` silently no-ops (0 sidecars
  found) → every case class ships without `apply`/`unapply`, typechecks, throws `NoSuchMethodError` at
  rung-3.

**Phase to address:** Foundation phase (the emitter-reuse audit), then the first construct phase builds the
driver.

---

### Pitfall 3: Patching a dependency jar you don't own — caches, checksums, signing, sealing, MRJARs, classpath order

**What goes wrong:**
The derived-jar step reads from and (if done carelessly) writes near an artifact resolved by Gradle / sbt /
Coursier. Every one of these is a landmine:

- **Read-only shared caches.** Gradle's `modules-2`, Ivy's `cache`, the Coursier cache are shared across
  every project on the machine and are checksum-verified. Modifying a jar in place corrupts it for
  everything and trips `verification-metadata.xml` / checksum checks. The derived jar must live in a
  project-local, Kettle-owned location with its own coordinate.
- **Classpath ordering.** Scala's classpath is first-wins. If the original Kotlin jar is still resolved
  (transitively) and appears before the derived jar, the un-attributed `.class` files win and the `.tasty`
  is ignored (Blocker A) — and at runtime the synthesised `Foo$`/forwarders are absent → `NoSuchMethodError`.
  The derived jar must **replace** the original in the resolution graph (dependency substitution /
  module replacement), not be prepended.
- **Signed jars.** `META-INF/*.SF` + `*.RSA/DSA`; editing any class invalidates the signature →
  `SecurityException: SHA-256 digest error` at class load. The derived jar must drop the signature files
  (and the `Manifest` digest lines).
- **Sealed jars/packages.** `Sealed: true` in the manifest binds a package to one jar; a second provider
  of that package (the derived jar) throws `SecurityException`. Must strip/rewrite the sealing manifest
  entry.
- **Multi-release jars.** `Multi-Release: true` + `META-INF/versions/N/...`. The class you patch at the
  jar root can be shadowed at runtime (and at compile time on a new enough JDK) by a version-specific copy.
  All copies must be patched, or the JVM loads the unpatched one. (Kotlin stdlib itself is an MRJAR; a
  target library may be too.)
- **Reproducible-build / dependency-verification.** The consumer's own build may have
  `dependency-verification` enabled; a jar with a coordinate Kettle invented needs either a verification
  entry or an exclusion, which Kettle's build-tool integration has to document.

**Why it happens:**
"Resolve the jar and process it" sounds like reading a file. The resolved `File` handle points into a
sacred shared cache, and the JVM's jar-security and MRJAR machinery is invisible until it fires.

**How to avoid:**
- Foundation phase: enumerate these cases in the spike and decide the derived-jar identity + placement
  once. Prefer a real Maven-style coordinate like `<group>:<artifact>-kettle:<origVersion>+kt<hash>` and
  use the build tool's **dependency substitution** to swap it in.
- Always copy source `.class` bytes out of the resolved jar into a Kettle working dir before touching them;
  never open the resolved artifact for write.
- Carry a small "jar hygiene" checklist into the packaging code: strip `*.SF`/`*.RSA`, neutralise
  `Sealed`, handle `META-INF/versions/*`, regenerate the manifest.
- Test against at least one signed jar and one MRJAR in the construct phases, not just Arrow.

**Warning signs:**
- `SecurityException` / `digest error` at rung-3 class load.
- Gradle "dependency verification failed for <derived coord>".
- A build that works locally and fails in CI (or vice versa) depending on cache warmth / JDK version
  (MRJAR shadowing).
- Two copies of the same class on the classpath; `javap` of the loaded one shows no `TASTY` attribute.

**Phase to address:** Foundation phase (identity + placement decision); revisited in the real-world
validation phase (signed/MRJAR deps).

---

### Pitfall 4: `@JvmMultifileClass` facades and parts — `KFileDecl` reconstruction and forwarder targets

**What goes wrong:**
`kettle-model`'s `KFileDecl` is **per source file** (`fileName`, `jvmFacadeInternalName`, per-decl
`KSourceLocation`). Metadata has no source files. `@file:JvmMultifileClass` produces a
`KotlinClassMetadata.MultiFileClassFacade` (the `FooKt` name the user references, carrying only the list of
part names) plus N `MultiFileClassPart` (`FooKt__ABC123`), each carrying the real top-level declarations
and a `facadeClassName`. To rebuild one `KFileDecl` the front-end must **merge all parts of a facade**.
Crucially, the real JVM methods live in the **part** class, while the facade holds only synthetic
forwarding bridges. Kettle's runtime-backing forwarders key on `jvmOwnerInternalName` — if that is set to
the facade, the forwarder calls a bridge (works, mostly) or, for members the facade doesn't re-export
(internal/`@JvmSynthetic`), calls a method that isn't there → `NoSuchMethodError`.

Similarly: `FileFacade` (single-file `FooKt`), plain `Class`, `SyntheticClass` (lambdas, `$DefaultImpls`,
`$WhenMappings`), and `Unknown` are all distinct `KotlinClassMetadata` subtypes. The reader must `when` over
them and skip `SyntheticClass`/`Unknown` and `IS_LOCAL` classes — a switch that has no analogue in the IR
front-end (kotlinc's frontend already resolved all of this).

**Why it happens:**
The IR extractor got clean `IrFile` groupings for free. A metadata reader starts from a flat set of
`.class` files and has to re-derive "which classes form one logical file," a problem kotlinc's frontend
hid.

**How to avoid:**
- Foundation phase: measure the metadata shape of a `@JvmMultifileClass` library (Arrow has these —
  `arrow.core.*` predef functions) and pin facade↔part linkage + which class really hosts each method in a
  ground-truth test.
- Front-end: reconstruct `KFileDecl` from `(FileFacade | merged MultiFileClassParts)`; set
  `jvmFacadeInternalName` to the facade but set each `KFunctionDecl.jvmOwnerInternalName` to the **part**
  that really declares it.
- Explicitly skip `SyntheticClass`/`Unknown`/local classes with a debug log, not silently.

**Warning signs:**
- `RuntimeBackingPass` skip report names a top-level function forwarder with "method not found on host."
- Top-level helpers from a multifile facade are missing from the emitted TASTY.
- Two `KFileDecl`s produced for what should be one file (parts not merged) → duplicate `$package` module.

**Phase to address:** Foundation phase (measurement) + the top-level-defs/properties construct phase.

---

### Pitfall 5: Metadata vs bytecode disagreement — shaded jars, `@JvmName`, bridges; which is source of truth

**What goes wrong:**
Metadata and `.class` can describe different worlds:

- **Shaded/relocated jars.** A Shadow/`maven-shade` relocation rewrites bytecode package names but old
  versions do **not** rewrite the UTF-8 strings inside `@Metadata` (`d1`/`d2` proto arrays). Result:
  metadata says `arrow.core.Either`, the class is at `shaded.arrow.core.Either`. Every type reference the
  front-end builds from metadata is then wrong.
- **`@JvmName`.** Metadata carries the Kotlin name; the `kotlin.metadata.jvm.signature` extension carries
  the real JVM descriptor + name. They legitimately diverge (`@JvmName`, property accessors, value-class
  mangling). Using the metadata name for the forwarder target → `NoSuchMethodError`.
- **Synthetic bridges / covariant-override bridges.** Bytecode has methods with no metadata entry. A
  bytecode-first reader double-counts them; a metadata-first reader ignores them (correct) but must still
  find the *real* target when emitting a forwarder.
- **A method in metadata with no bytecode match** (or vice versa): `expect`/`actual` leftovers,
  `@JvmSynthetic`, `internal` mangled with a module-name suffix, `$default` synthetics.

**Source-of-truth rule (decide and document in the foundation phase):**
- **Declaration surface, names, types, nullability, variance, defaults, sealed-ness, data-ness, visibility,
  operator/inline/inner flags → metadata.** This is what metadata is *for*.
- **Erased descriptors, real JVM method names, mangled names, which host class actually declares the impl,
  presence of a synthetic `$default`/`DefaultImpls` → the `signature` extension first, ASM bytecode
  second** (for things the extension doesn't carry, e.g. bridges, `PermittedSubclasses`, `@JvmField` fields).
- **Cross-check:** if metadata's self class-id ≠ the ASM class name → shaded jar; refuse the jar (or the
  class) with a clear diagnostic rather than emitting wrong references.

**Why it happens:**
Two independent descriptions of the same thing invite "just use whichever is handy." The compiler plugin
had one source (IR) that was internally consistent by construction.

**How to avoid:**
- Write the source-of-truth matrix as a doc in the foundation phase; make the front-end's type/name
  resolution funnel through one helper per fact so the rule is enforced in one place.
- Add a `metadata self-name == bytecode name` assertion as an early, cheap jar-level sanity gate.
- Use `kotlin.metadata.jvm.signature` / `getterSignature` / `setterSignature` / `fieldSignature`
  everywhere a forwarder target is computed.

**Warning signs:**
- Emitted TASTY references a package that doesn't exist on the runtime classpath.
- `NoSuchMethodError` where the method clearly exists in `javap` but under a different name.
- Coverage counts that swing when you change read order between metadata and bytecode.

**Phase to address:** Foundation phase (the matrix) + every construct phase (uses the helper).

---

### Pitfall 6: Flexible/platform types, `@JvmStatic`/`@JvmField`/`@JvmOverloads`, local/anonymous classes

**What goes wrong:**
Metadata encodes constructs the IR front-end normalised away:

- **Flexible types (`String!`).** Encoded as `Type.flexibleTypeUpperBound` with
  `typeFlexibilityId == "kotlin.jvm.PlatformType"`. The reader must pick a bound. Kettle v1.0's nullable
  rule (reference types → plain `T`) implies picking the **non-null lower bound** for `String!` → `String`,
  but `(Mutable)List<T>!` loses the mutability distinction and `Array<String>!` needs care. Unmeasured.
- **`@JvmStatic`.** Metadata doesn't flag it directly; the real method is duplicated as `static` on the
  outer class *and* as an instance method on the companion. Kettle's companion mapping must know the static
  copy exists (or a Scala call routed through `Companion.MODULE$` still works — measure).
- **`@JvmOverloads`.** Generates extra JVM overloads that are **not in metadata**. A metadata-first reader
  won't see them (good — Kettle synthesises its own default-forwarders), but a bytecode-scanning fallback
  must not pick them up as separate `KFunctionDecl`s.
- **`@JvmField`.** A property with no accessors, just a public field. Metadata property flags carry it;
  bytecode shows a field. Kettle's property→accessor emission must produce a field-backed `val`, not a
  getter call that doesn't exist.
- **Local/anonymous classes.** Appear as `SyntheticClass` or `IS_LOCAL`; must be skipped, not emitted.

**Why it happens:**
Each of these was invisible in IR (kotlinc's frontend had already lowered platform types, resolved
`@JvmStatic` dispatch, etc.). They resurface at the metadata layer.

**How to avoid:**
- Foundation-phase measurement fixture covering all five, each pinned in a ground-truth test with the
  real `javap` + metadata dump.
- Decide the flexible-type rule explicitly (recommend: upper-bound-nullability collapsed the same way v1.0
  collapses nullable reference types) and document it as a known fidelity limitation.
- `@JvmField` and `@JvmStatic` handling folded into the classes / top-level-properties construct phases.

**Warning signs:**
- `ClassCastException` / `NullPointerException` at rung-3 on a value that came from a Java-origin API.
- A getter forwarder skipped ("method not found") for a `@JvmField` property.
- Anonymous `Foo$bar$1` classes showing up as emitted `.tasty`.

**Phase to address:** Foundation phase (measurement) + classes phase + top-level-defs phase.

---

### Pitfall 7: `kettle-mapper`/`kettle-tasty-emitter` "unchanged" — the IR-shaped assumptions that leak

**What goes wrong:**
"Reuse unchanged" is mostly realistic (the mapper depends only on `kettle-model`, is pure Kotlin, and its
input is the language-neutral `KModule`). But several `KotlinDecls` fields were shaped by what IR made easy,
and a metadata reader can only fill them partially:

- **`KSourceLocation`.** Every `UnsupportedFeature` diagnostic is *located* ("in `Foo.kt` line 42"). Metadata
  has no positions. Diagnostics degrade to class-FQN-only. Not blocking, but the project's "located
  refusal, never silent" discipline is weaker; the mapper's messages and every test that asserts on a
  location string need a v1.2 mode. Consider a `KSourceLocation.fromClassFile(fqn)` sentinel.
- **`sealedSubclasses` with `isObject` / `isTopLevel` / `isCompanion`.** IR handed these over from a
  whole-module analysis. Metadata gives only the subclass **class-ids**; the front-end must load each
  subclass's own metadata to classify it (object vs class, nested vs top-level). A missing subclass jar
  entry (separate-compilation, subclass in another module) means the hierarchy can't be safely sealed —
  same "refuse to seal rather than emit a dangling `@Child`" rule as v1.0, now triggered far more often.
- **Context parameters.** `KFunctionDecl.contextParameters` assumes Kotlin 2.4 stable `context(name: Type)`.
  Metadata's encoding of context receivers/parameters changed across versions (`contextReceiverTypes` →
  named context parameters); an older jar carries the old shape.
- **Supertype type arguments.** The mapper in places expects fully-resolved applied supertypes (the Phase 12
  `class X : SomeInterface<Concrete>` pickler gap is already known). Metadata `supertypes` carry arguments,
  but projection/variance encoding must be mapped carefully; partially-resolved generics will hit the same
  latent `APPLIEDtpt`/`162` pickler bug that is *already* documented as unfixed.
- **`primaryConstructorParams` / `hasDefault`.** Metadata `ValueParameter.declaresDefaultValue` covers this
  — likely fine, but note metadata does not carry the default *expression*, only the flag (Kettle already
  only needs the flag).

**Why it happens:**
The seam is genuinely clean, which makes it tempting to assume *every* field populates identically from
either source. The gaps are in the fields added late in v1.0/v1.1 for diagnostics and for cross-declaration
analysis.

**How to avoid:**
- Foundation phase: field-by-field walk of `KotlinDecls.kt`, marking each "populates fully from metadata",
  "partial", or "needs a v1.2 fallback." Feed the "partial/fallback" list into the roadmap as per-construct
  risk flags.
- Accept up front that `kettle-mapper` may need a *small* additive change (e.g. tolerating
  `KSourceLocation.UNKNOWN` gracefully in messages) even though the scope says "unchanged" — flag it as a
  known likely exception, the way v1.1 pre-blessed "refuse more, ship less."
- Do **not** re-open the risky pickler surface: if metadata-sourced generics hit the known
  `class X : Interface<Concrete>` gap, refuse with the existing diagnostic, exactly as Phase 12 chose to.

**Warning signs:**
- Mapper NPE / `UNKNOWN`-location message crashes a test that greps for a filename.
- Sealed hierarchy emitted with a `@Child` pointing at a class not in the jar → consumer `MatchError`.
- `scala.MatchError: 162` at consumer unpickle → the known applied-supertype pickler gap, now reached via
  metadata.

**Phase to address:** Foundation phase (the field walk) + each construct phase inherits its flags.

---

### Pitfall 8: Incremental compilation (Zinc / Bloop / Metals) sees a `.tasty` with no Scala source

**What goes wrong:**
Zinc tracks every class it compiles and every binary dependency by hash, and invalidates downstream on
change. A Kettle-derived jar full of `.tasty` that has **no corresponding Scala source** is a binary
dependency — fine *if* it enters via normal dependency resolution with a stable coordinate+version. If
instead Kettle writes `.tasty`/`.class` into the compile output directory or regenerates on every build
with a volatile identity:

- Zinc sees the classpath contents change every build → over-invalidation, full recompiles.
- Or Kettle caches aggressively and the Kotlin dependency upgrades underneath → **stale `.tasty` silently
  used**, consumer typechecks against the old API.
- Metals/Bloop run their own compilation server; a build step that mutates artifacts mid-session confuses
  the build-target model and the presentation compiler shows phantom errors.

**Why it happens:**
The compiler-plugin path never produced free-standing `.tasty` for Zinc to trip over. "Generate TASTY for
the dependency" sounds like a compile input, not a resolved artifact.

**How to avoid:**
- Derived-jar **version = f(original jar content hash, Kettle version, TASTY target version)**. Identical
  inputs → identical coordinate → Zinc/Coursier cache hit, no work, no invalidation. Changed Kotlin dep →
  new coordinate → clean re-resolve.
- Make the derived jar a first-class resolved dependency (substitution), never a loose file in `target/` or
  the compile `-d` directory.
- Test the incremental story explicitly: build twice (no-op second build), then bump the Kotlin dep and
  confirm exactly-the-right invalidation, under both sbt/Zinc and a Bloop run if feasible.

**Warning signs:**
- Second consecutive build recompiles everything.
- Consumer compiles against an API version that doesn't match the jar actually on the runtime classpath.
- Metals red squiggles that vanish on "restart build server."

**Phase to address:** Foundation phase (identity scheme) + a dedicated build-integration phase.

---

### Pitfall 9: `checkModelPurity` and the language-neutral seam — the new front-end must be its own module

**What goes wrong:**
`kettle-model/build.gradle.kts` `checkModelPurity` fails if `:kettle-model`'s four classpaths resolve any
artifact matching `kotlin-compiler`, `kotlin-scripting`, `scala3-`, `scala-library`, `scala-reflect`,
`tasty-`, `kctfork`. `kotlin-metadata-jvm` is **not** on that list, and it is genuinely compiler-free (it
depends on `kotlin-stdlib` + a shaded protobuf-lite, not `kotlin-compiler`). So:

- If the new front-end code is put **into `kettle-model`**, `checkModelPurity` will *not* catch the
  `kotlin-metadata-jvm` dependency — the guard passes, but the "language-neutral seam" intent is quietly
  violated (the model now knows how to read Kotlin).
- ASM is already a `kettle-tasty-emitter` dependency (`ClassFileEditor`); pulling it into the front-end is
  fine, but again not into `kettle-model`.

**Why it happens:**
The guard is a name-match denylist, not a semantic check. `kotlin-metadata-jvm`'s name doesn't trip it, so
a developer assumes "the guard would tell me if this were wrong."

**How to avoid:**
- New module, e.g. `kettle-metadata-frontend`, depending on `:kettle-model` (produces `KModule`) + on
  `kotlin-metadata-jvm` + `asm`. `kettle-model` stays a pure sink.
- **Add `kotlin-metadata` (and `asm`) to `forbiddenModelArtifacts`** as a tripwire, so a future accidental
  collapse of the seam fails loudly — the guard should encode the intent, not just today's known offenders.
- The mapper and emitter keep depending only on `:kettle-model`; the front-end and the mapper never depend
  on each other (both flow into `kettle-model` types).

**Warning signs:**
- `kettle-model`'s `build.gradle.kts` gains a non-test dependency.
- `checkModelPurity` passes but `kettle-model` classes now `import kotlin.metadata.*`.

**Phase to address:** Foundation phase (module topology) — get this right before writing front-end code.

---

### Pitfall 10: Consumer-side TASTY version skew — emitting for a scalac that may be older than Kettle's tasty-core

**What goes wrong:**
Kettle pickles using `dotty.tools.tasty` format constants from a pinned `tasty-core_3`. The **consumer's**
scalac may be newer or older than that pin:

- Consumer scalac newer than Kettle's TASTY version → fine (TASTY is backward-compatible within a major).
- Consumer scalac **older** than the TASTY minor Kettle emitted → *"TASTy file was produced by a more
  recent, forwards-incompatible release"* — a hard failure (documented repeatedly, e.g. ScalaPB #1152).
- `-Ycheck`, `-Yno-experimental`, `-Werror`, `-explain` on the consumer side surface any latent
  malformation or experimental-tag use in Kettle's output that a plain compile tolerated.

v1.0/v1.1 already navigate this by testing 3.3.8 (LTS floor) and 3.8.4. v1.2 adds the wrinkle that the
Kotlin-library author's toolchain and the consumer's scalac are now **fully decoupled** — there is no
shared build to pin them together.

**Why it happens:**
In the compiler-plugin world the library author picked one Kettle version and one TASTY target. Consumers
mostly matched. In the consumer-side world, the consumer runs Kettle, so the consumer's scalac and Kettle's
tasty-core pin must be reconciled by Kettle at derive time.

**How to avoid:**
- Emit the **lowest** TASTY version that expresses the constructs in play; target the LTS floor by default.
- The derive step should know the consumer's scalac version (it runs in the consumer's build) and either
  pick a compatible TASTY target or fail early with a clear message, rather than emitting a too-new file.
- Keep the both-legs rung-3 gate (3.3.8 + current latest), and add `-Ycheck:all` to at least one leg — the
  consumer-side story has more surface for malformed TASTY to hide in.

**Warning signs:**
- "produced by a more recent release" on the LTS leg.
- `-Ycheck` failures that a bare compile didn't show.

**Phase to address:** Foundation phase (TASTY-target policy) + milestone-validation phase (both legs +
`-Ycheck`).

---

### Pitfall 11: Stripped / obfuscated metadata (R8 / ProGuard) — detect and fail cleanly

**What goes wrong:**
An app or a repackaged library may have been through R8/ProGuard:

- `@Metadata` **removed entirely** (no `-keep` for it) → the `.class` looks like a plain Java class. The
  front-end should treat it as Java-interop (emit nothing / let Scala's normal Java reading handle it), not
  crash and not pretend it's a rich Kotlin class.
- `@Metadata` **kept but stale** — members renamed in bytecode, metadata not updated (ProGuard's Kotlin
  adapter not run). Names in metadata don't match `javap`. Emitting from metadata → `NoSuchMethodError`.
- Partial obfuscation — some classes rich, some stripped, in one jar.

**Why it happens:**
The target of v1.2 is "an already-published plain Kotlin jar," but users will inevitably point it at
shaded/minified things. Assuming every `.class` in scope has clean, current `@Metadata` is optimistic.

**How to avoid:**
- No `@Metadata` on a class → skip it (debug log), don't fabricate.
- `@Metadata` present but the `signature`-extension names don't resolve in the bytecode → refuse that class
  with a located `UnsupportedFeature` ("metadata appears stale or obfuscated"), module still compiles.
- A jar-level heuristic: if >X% of classes fail the metadata↔bytecode name cross-check, emit one loud
  "this jar looks obfuscated/shaded; Kettle is not designed for it" diagnostic.

**Warning signs:**
- `readLenient` returns a model whose every member name is `a`, `b`, `c`.
- High front-end refusal rate on a jar that should be clean.

**Phase to address:** Foundation phase (detection strategy) + real-world validation phase.

---

### Pitfall 12: The rung-3 harness (`ScalaOracle`) has no "consume a real published jar" mode

**What goes wrong:**
`ScalaOracle.compile(sources, outDir, extraClasspath, options)` compiles Scala **source strings** against
a classpath, and `invokeObjectMethod` loads an object from a classpath dir and calls a method. There is no
harness for "resolve/point at a real Kotlin jar, run the v1.2 derive step on it, then compile+execute a
consumer against the derived jar." Without that, v1.2 requirements can't get rung-3 evidence and the
project's non-negotiable bar (real kotlinc → real Kettle → real scalac → real JVM) is unmet.

Additionally, two documented project hazards apply directly:
- **Concurrent-Gradle-build hazard** (08-05, 08-10, and bit Phase 13-03): the derive step + a Gradle build
  + a `ScalaOracle` run must be strictly sequential, never parallel, against one checkout. v1.2's spikes
  ("run the whole suite on both legs") are exactly the tempting-to-parallelise work.
- **`gsd-tools` STATE/ROADMAP corruption** (project memory, hit on nearly every Phase 11-18 invocation):
  every automated bookkeeping call must be hand-verified before commit; this project's hand-maintained
  format diverges enough that the tool is a net liability.

**Why it happens:**
Every v1.0/v1.1 acceptance test built its Kotlin fixture *with the Kettle plugin in the build*. v1.2's
whole premise is "no Kettle in the Kotlin build," which the harness has never done.

**How to avoid:**
- Foundation phase: build a `ConsumerJarOracle` (or extend `ScalaOracle`) that: (1) takes a plain Kotlin
  jar built by real kotlinc with **no Kettle plugin**, (2) runs the v1.2 derive step, (3) compiles a Scala
  consumer against the derived jar via the existing isolated-classloader `compile`, (4) executes via
  `invokeObjectMethod`. Prove it end-to-end on a 2-class toy before any construct work.
- Reuse `kettle-testkit`'s existing isolation (the `URLClassLoader` with platform parent is already correct
  for this).
- Bake "plans execute strictly sequentially; no background Gradle" into every v1.2 phase's plan structure,
  and "hand-verify every gsd-tools bookkeeping edit" into every closing plan.

**Warning signs:**
- Acceptance tests that build their Kotlin fixture with `id("dev.kettle")` applied → not testing the v1.2
  path at all.
- `ScalaOracle` output permanently empty / flaky under parallel Gradle.

**Phase to address:** Foundation phase (harness) — no construct phase can produce rung-3 evidence without it.

---

## Technical Debt Patterns

| Shortcut | Immediate benefit | Long-term cost | When acceptable |
|---|---|---|---|
| Emit `.tasty` next to the untouched Kotlin jar, skip `.class` patching | "Feature works" in a REPL demo | scalac silently ignores every `.tasty` (Blocker A); nothing actually resolves from TASTY | **Never** — this is the core mechanism, not an optimisation |
| Call `KotlinClassMetadata.readStrict` because docs call it "the correct one" | Simpler API, allows `write` | Throws on any jar newer than Kettle's Kotlin pin+1 → aborts extraction, violates "never abort" | Never — use `readLenient` + a version diagnostic |
| Point `RuntimeBackingPass.run` / the derive step at the resolved artifact's directory | No copy step | Corrupts the shared Gradle/Coursier cache, trips checksum verification, breaks other projects | Never — always copy `.class` bytes into a Kettle-owned working dir first |
| Deliver as a `scalac -Xplugin` | Symmetric with the Kotlin compiler plugin | `PluginPhase` runs after symbol loading — physically cannot inject the dependency's TASTY | Never — must be a build-tool pre-step / artifact transform |
| Put the metadata front-end code in `kettle-model` | One fewer module | Silently breaks the language-neutral seam; `checkModelPurity` won't catch `kotlin-metadata` | Never — new module; also add `kotlin-metadata` to the denylist |
| Derived-jar version = timestamp / always-fresh | No cache-key logic | Zinc over-invalidates every build; or stale TASTY silently used after a dep bump | Never — version must be `f(jar content hash, Kettle version, TASTY target)` |
| Use the metadata (Kotlin) name for runtime-backing forwarder targets | One field, no `signature` extension | `@JvmName` / value-class mangling / multifile parts → `NoSuchMethodError` at rung-3 | Never — always resolve via `kotlin.metadata.jvm.signature` |
| Assume every `KotlinDecls` field populates identically from metadata as from IR | "Reuse mapper unchanged" stays literally true | `KSourceLocation`, cross-class sealed classification, context-param shape leak; discovered mid-execution | Only after the foundation-phase field-by-field walk classifies each field |
| Trust `gsd-tools` bookkeeping output | Faster plan close | Documented to corrupt this project's ROADMAP/STATE on nearly every call | Never without hand-verification (project memory) |
| Skip signed-jar / MRJAR handling ("Arrow isn't signed") | Less packaging code | First real-world dep that is signed/MRJAR fails at class load with `SecurityException` / loads the unpatched class | Only for the earliest toy spikes; must be done before real-world validation |

---

## Integration Gotchas

| Integration | Common mistake | Correct approach |
|---|---|---|
| `kotlin-metadata-jvm` | `readStrict`, unguarded | `readLenient`; check version; module-level diagnostic when `mv` exceeds reader ceiling; refuse class if lenient read itself throws |
| `kotlin-metadata-jvm` | Assuming `@Metadata.mv` is always a 3-int array | Handle 2-int (pre-1.4) and 3-int; don't read the removed `bv`/`bytecodeVersion` |
| `KotlinClassMetadata` subtypes | Only handling `Class` | `when` over `Class`, `FileFacade`, `MultiFileClassFacade`, `MultiFileClassPart`, `SyntheticClass`, `Unknown`; merge parts; skip synthetic/local |
| Scala 3 `ClassfileParser` | Expecting a bare `.tasty` on the classpath to be read | Patch the sibling `.class` with a `TASTY` attribute + matching UUID (v1.0 `CompanionClassWriter.addTastyAttributes` mechanism), package both atomically |
| Scala 3 compiler plugin API | `-Xplugin` `PluginPhase` to add classpath TASTY | Build-tool plugin / artifact transform running before scalac; engine is a plain library with a `main` |
| Gradle / sbt / Coursier caches | Reading/writing the resolved `File` in place | Copy bytes out; publish a derived coordinate; use dependency substitution to replace the original |
| Zinc / Bloop / Metals | Writing `.tasty` into the compile output dir or with a volatile identity | Content-hash-derived coordinate, resolved as an ordinary binary dependency |
| Jar security | Editing classes inside a signed/sealed/MRJAR and repackaging as-is | Strip `META-INF/*.SF|*.RSA|*.DSA`, neutralise `Sealed:`, patch every `META-INF/versions/N/` copy, regenerate manifest |
| Shaded/relocated deps | Building type refs from `@Metadata` strings without checking the class name | Cross-check metadata self-id vs ASM class name; refuse on mismatch |
| `dotty.tools.tasty` pin vs consumer scalac | Emitting whatever TASTY version Kettle's tasty-core produces | Emit the minimum/ LTS-floor TASTY version; know the consumer's scalac version at derive time |

---

## "Looks Done But Isn't" Checklist

- [ ] **TASTY resolution:** the Scala consumer actually resolves the Kotlin type *from TASTY* (extension
  methods, `unapply`, `Mirror`) — not from its Java-interop shape. Verify with a negative control +
  `TastyInspector`, on both legs.
- [ ] **`.class` patching:** `javap -v` the derived jar's Kotlin classes → `TASTY` attribute present, UUID
  matches the sibling `.tasty` byte-for-byte.
- [ ] **Runtime backing:** rung-3 `invokeObjectMethod` executes and returns a concrete value — case-class
  `apply`/`unapply`, enum `fromOrdinal`, object `MODULE$`, mangled-name forwarders all present in the
  derived jar, not just typechecked.
- [ ] **Metadata version:** feed a jar compiled with a *newer* kotlinc than Kettle's pin → one clear
  module-level diagnostic, module still compiles, no exception in the log.
- [ ] **Multifile facade:** a top-level helper from a `@JvmMultifileClass` file is callable and executes —
  forwarder targets the part class, not the facade.
- [ ] **`@JvmName` / `@JvmField` / `@JvmStatic`:** each has a rung-3 execution test, not a typecheck.
- [ ] **Cache safety:** run the derive step twice and against a warm Gradle cache → the resolved artifact
  in `~/.gradle`/Coursier is byte-unchanged afterwards.
- [ ] **Classpath replacement:** with the original Kotlin jar *also* transitively present, the derived jar
  wins (dependency substitution, not prepend) — verify the loaded class has the `TASTY` attribute.
- [ ] **Incremental:** second consecutive consumer build is a no-op; bumping the Kotlin dep invalidates
  exactly the right targets.
- [ ] **Signed / MRJAR:** at least one such dependency processed and executed without `SecurityException`
  or loading an unpatched class.
- [ ] **Seam purity:** `kettle-model`'s `build.gradle.kts` has no new non-test dependency;
  `checkModelPurity` denylist includes `kotlin-metadata`.
- [ ] **Diagnostics:** every refusal is still located (class FQN at minimum) — `KSourceLocation.UNKNOWN`
  doesn't crash any message path or location-asserting test.
- [ ] **Both legs + `-Ycheck`:** milestone validation runs 3.3.8 + current latest, with `-Ycheck:all` on at
  least one leg.
- [ ] **No Kettle in the Kotlin build:** the acceptance fixture jar is built by plain kotlinc — grep the
  fixture build for `dev.kettle` / `id("dev.kettle")` and assert absent.

---

## Recovery Strategies

| Pitfall | Recovery cost | Recovery steps |
|---|---|---|
| Discovered a `scalac -Xplugin` can't inject TASTY (Pitfall 1) after building one | HIGH if built first, LOW if spiked | Foundation spike settles delivery mechanism before any plugin code; if hit later, port the engine (already a plain library) behind a build-tool plugin |
| `readStrict` aborting on a real dependency | LOW | Switch to `readLenient` + version diagnostic (localised change in the front-end's metadata entry point) |
| Corrupted Gradle/Coursier cache from in-place patching | MEDIUM | `./gradlew --refresh-dependencies` / clear Coursier cache; add the copy-first rule + a test asserting the resolved artifact is unmodified |
| Stale derived jar used after a Kotlin dep bump | MEDIUM | Switch derived-jar version to content-hash scheme; invalidate/republish; add the incremental test |
| Emitted TASTY too new for the consumer's LTS scalac | LOW–MEDIUM | Lower the TASTY target to the LTS floor; re-derive; both-legs gate would have caught it |
| Sealed hierarchy emitted with a `@Child` to a class not in the jar | MEDIUM | Apply v1.0's "refuse to seal rather than dangle" rule; requires loading every subclass's metadata first — front-end change |
| Runtime-backing pass no-op'd (no sidecars) → case classes ship without `apply` | MEDIUM | The v1.2 driver must construct `RuntimeBackingSpec`s directly; catch in rung-3 (never typecheck-only) |

---

## Pitfall-to-Phase Mapping

| Pitfall | Prevention phase | Verification |
|---|---|---|
| **Blocker A** — standalone `.tasty` ignored | Foundation (spike 1) | Hand-built derived jar resolves + executes on both legs; mismatched UUID → loud error |
| **Blocker B** — metadata version skew | Foundation (spike 2) | `MetadataVersionGroundTruthTest` pins `readStrict`/`readLenient` at old/pinned/too-new; too-new jar → one diagnostic, no abort |
| 1 — compiler plugin can't inject TASTY | Foundation (delivery decision) | Prototype build-tool pre-step produces a resolvable derived jar |
| 2 — runtime-backing assumes writable fresh dir | Foundation (emitter-reuse audit) + first construct phase | Every `classfile/` file classified pure vs orchestrator; v1.2 driver writes a new jar, never the source |
| 3 — patching a jar you don't own | Foundation (identity/placement) + real-world validation | Cache-unchanged test; signed-jar + MRJAR test; classpath-substitution test |
| 4 — multifile facade/parts | Foundation (measurement) + top-level-defs phase | Facade↔part linkage pinned; multifile helper executes at rung-3 |
| 5 — metadata vs bytecode source of truth | Foundation (the matrix) + every construct phase | Self-name cross-check gate; forwarders via `signature` extension; `NoSuchMethodError`-free rung-3 |
| 6 — flexible types / `@Jvm*` / local classes | Foundation (measurement) + classes + top-level-defs phases | Ground-truth fixture for all five; rung-3 execution per case |
| 7 — mapper/emitter "unchanged" leaks | Foundation (field-by-field walk) + each construct phase | Field classification doc; known-exception list pre-blessed; no pickler re-open |
| 8 — incremental compilation staleness | Foundation (identity scheme) + build-integration phase | Double-build no-op; dep-bump invalidation test under Zinc |
| 9 — `checkModelPurity` / seam | Foundation (module topology) | New `kettle-metadata-frontend` module; `kotlin-metadata` added to denylist; `kettle-model` deps unchanged |
| 10 — consumer TASTY version skew | Foundation (TASTY-target policy) + milestone validation | Both legs + `-Ycheck:all` on one leg; LTS-floor target |
| 11 — stripped/obfuscated metadata | Foundation (detection) + real-world validation | No-`@Metadata` skipped cleanly; stale-metadata class refused with a diagnostic |
| 12 — rung-3 harness gap | Foundation (build `ConsumerJarOracle`) | 2-class toy: plain kotlinc → derive → scalac → JVM execution, green, no `dev.kettle` in the fixture build |
| Concurrent-Gradle-build hazard | Every phase's plan structure | Plans marked strictly sequential; no background `./gradlew` |
| `gsd-tools` bookkeeping corruption | Every closing plan | Hand-verify every ROADMAP/STATE/REQUIREMENTS edit before commit (project memory) |
| Multi-plan requirements bookkeeping | Every multi-plan phase | Only the closing plan ticks requirement IDs; diff REQUIREMENTS.md after each plan |

---

## Recommended phase ordering (pitfall-driven)

1. **Foundation phase — measurement + prototype only, minimal production code.** Answers Blocker A
   (`.class`↔`.tasty` pairing, derived-jar packaging, delivery mechanism), Blocker B (metadata version
   skew policy), the emitter-reuse audit (Pitfall 2), the `KotlinDecls` field-by-field walk (Pitfall 7),
   the metadata-vs-bytecode source-of-truth matrix (Pitfall 5), module topology (Pitfall 9), and stands up
   the `ConsumerJarOracle` (Pitfall 12). Ends with a written go / adjust-scope verdict. **Nothing
   construct-specific is built until this lands** — the same discipline as v1.1's Row-27 spike.
2. **Core-surface parity phase(s)** — classes/interfaces/inheritance, generics-with-variance,
   objects/companions, top-level defs/properties (Pitfalls 4, 5, 6), then data classes + `Mirror`, sealed
   hierarchies (Pitfall 7's cross-class sealed classification), enums, extension functions. Each rides the
   foundation's harness and source-of-truth helper; each produces rung-3 evidence via `ConsumerJarOracle`.
3. **Build-integration phase** — the real Gradle/sbt pre-step, dependency substitution, incremental-safe
   derived-jar identity (Pitfalls 3, 8), signed/MRJAR hygiene.
4. **Real-world validation phase** — Arrow consumed as a plain published jar, no Kettle in its build
   (Pitfalls 3, 4, 11); both Scala 3 matrix legs + `-Ycheck` (Pitfall 10); the milestone's falsifiable
   acceptance bar.
5. **v1.1-fidelity reach** (default args, value classes, inner classes, typealiases, delegation) — only as
   reach allows, each inheriting its foundation-phase risk flag; "refuse more, ship less" pre-blessed.

**Ordering rationale:** the two blockers are existential to the committed architecture, so they are a
pure spike first (a "no-go" reshapes the milestone). The emitter-reuse and field-walk audits are cheap and
prevent the "reuse unchanged" assumption from failing mid-execution. Build integration and real-world
validation come after core-surface parity because they need something real to package and consume.

---

## Sources

- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt`,
  `TastyAttributionPass.kt`, `ClassFileEditor.kt` — the filesystem-mutating passes; `.class`-patching
  mechanism; the `apply(spec, hostBytes){host->bytes?}` core shape; 02-01 "standalone `.tasty` is silently
  ignored" ground truth restated in `TastyAttributionPass` KDoc (HIGH)
- `kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/KettleGradlePlugin.kt` — the two-halves
  (during-compile plugin / after-compile attribution) design; why attribution is a separate out-of-process
  step (HIGH)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — the language-neutral seam;
  every field's IR provenance; `KSourceLocation`, `sealedSubclasses` classification, `contextParameters`,
  `jvmOwnerInternalName`, `isValueClass`/`valueClassUnderlying` (HIGH)
- `kettle-model/build.gradle.kts` — `checkModelPurity` / `forbiddenModelArtifacts` denylist (HIGH)
- `kettle-mapper/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`,
  `kettle-compiler-plugin/build.gradle.kts` — module dependency topology; mapper depends only on
  `:kettle-model`; emitter has `asm` + `tasty-core` + `tasty-query` (HIGH)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt` — the rung-3 harness: `compile`
  (source strings + classpath) vs `invokeObjectMethod`; isolated `URLClassLoader`; matrix-leg version
  property; no "consume a real jar" mode (HIGH)
- `.planning/PROJECT.md`, `.planning/STATE.md`, `.planning/MILESTONES.md`, `.planning/RETROSPECTIVE.md` —
  v1.2 locked scope; "measured, not assumed"; rung-3 bar; concurrent-Gradle-build hazard; `gsd-tools`
  bookkeeping-corruption pattern; "refuse more, ship less" precedent; v1.1 fast-leg speed lever (HIGH)
- `.planning/milestones/v1.1-research/PITFALLS.md` — the ground-truth-plan-first discipline, the
  regression-guard list, the "typechecked so it works" meta-pitfall (HIGH)
- dotty `compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala` (main branch) — the `TASTY`
  attribute scan, `hasSiblingTasty`, the "*It should have been loaded from `.tasty` file … This `.tasty`
  file is missing*" error; no standalone-`.tasty` classpath path (HIGH —
  https://github.com/scala/scala3/blob/main/compiler/src/dotty/tools/dotc/core/classfile/ClassfileParser.scala)
- `kotlin-metadata-jvm` docs — `readStrict` throws above `LATEST_STABLE_SUPPORTED + 1`; `readLenient`
  best-effort, cannot `write` back; `MultiFileClassFacade`/`MultiFileClassPart` subtypes
  (HIGH — https://kotlinlang.org/docs/metadata-jvm.html,
  https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata.jvm/-kotlin-class-metadata/-companion/read-strict.html,
  https://kotlinlang.org/api/kotlinx-metadata-jvm/kotlin-metadata-jvm/kotlin.metadata.jvm/-kotlin-class-metadata/-companion/read-lenient.html,
  https://github.com/JetBrains/kotlin/blob/master/libraries/kotlinx-metadata/jvm/ReadMe.md)
- Scala 3 compiler-plugin docs + community write-ups — `PluginPhase` `runsAfter`/`runsBefore`; plugin
  phases run after frontend symbol loading, cannot alter the classpath (MEDIUM —
  https://docs.scala-lang.org/scala3/reference/changed-features/compiler-plugins.html,
  https://xebia.com/blog/notes-on-writing-a-scala-3-compiler-plugin/)
- TASTY forward-incompatibility reports — "produced by a more recent, forwards incompatible release"
  (MEDIUM — https://github.com/scalapb/ScalaPB/issues/1152, https://github.com/scala/bug/issues/12374)
- TASTY overview (magic `0x5CA1AB1F`, version, UUID header)
  (MEDIUM — https://docs.scala-lang.org/scala3/guides/tasty-overview.html)

---
*Pitfalls research for: Kettle v1.2 Consumer-Side TASTY Generation*
*Researched: 2026-09-04*
