# Phase 2: TASTY Emitter Core - Research

**Researched:** 2026-08-01 **Domain:** Hand-written TASTY binary pickler (Scala 3 typed-AST serialization format) built
on `tasty-core`'s buffer/tag primitives, verified via `tasty-query` and a real `scala3-compiler`
**Confidence:** MEDIUM-HIGH (binary format mechanics and version numbers verified directly against `scala/scala3` source
at the exact pinned tags; tasty-query's read-side API verified directly against its GitHub source; a few mechanics —
e.g. whether the Positions section can be omitted entirely — are reasoned from source structure, not empirically
executed, and are flagged as Wave-0 validation items, not assumed facts)

<user_constraints>

## User Constraints (from CONTEXT.md)

### Locked Decisions

None locked as hard requirements beyond REQUIREMENTS.md (EMIT-01..03) and the project-level research docs
(STACK.md/ARCHITECTURE.md/PITFALLS.md), which `02-CONTEXT.md` explicitly designates as binding guidance.

### Claude's Discretion

This is a pure infrastructure phase — no user-facing behavior, only the TASTY-writing mechanism and its proof. All
implementation choices (exact pickler internals, tree-model shape for this phase's minimal fixtures, section-write
ordering) are at Claude's discretion, guided by:

- `.planning/research/STACK.md` (`org.scala-lang:tasty-core_3` for buffer/tag primitives,
  `ch.epfl.scala:tasty-query_3:1.8.0` for read-only stdlib symbol lookup, target a low/LTS-aligned TASTY minor version)
- `.planning/research/ARCHITECTURE.md` (Pattern 2: reference-implementation-not-dependency — use dotc's `TreePickler`/
  `TastyPickler` source as a design reference, never a dependency; Pattern 3: external stdlib references resolved by
  `tasty-query` lookup, not hand-encoded)
- `.planning/research/PITFALLS.md` (Pitfall 1: no TASTY writer library exists, budget for a bespoke pickler as core
  architecture; Pitfall 2: target a documented minimum Scala 3 version, e.g. the LTS floor, for maximum downstream
  `scalac` compatibility)
- Phase 1's `01-RESEARCH.md` and its concrete version pins (Kotlin 2.4.0, `tasty-core_3`/`scala3-compiler_3` 3.8.4,
  Scala 3 LTS floor 3.3.8, `tasty-query_3` 1.8.0) — this phase reuses those same pins, not re-derives them
- Phase 1's `kettle-testkit` verification harness (`ScalaOracle`, `TastyInspector`, `RealCompilerRoundTripTest`
  infrastructure) — this phase's proof uses that harness against the new emitter's output, not parallel verification
  tooling

### Deferred Ideas (OUT OF SCOPE)

- Full `kettle-model.intermediate`/`kettle-model.scala3tree` general-purpose model — deferred to Phase 3+. This phase
  uses only the minimal tree-model shape needed to prove the pickler works.

</user_constraints>

<phase_requirements>

## Phase Requirements

| ID      | Description                                                                                                                                                             | Research Support                                                                                                                                                                                                                                                                                                                      |
|---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| EMIT-01 | Pickle a hand-built minimal class tree model into valid TASTY bytes a real Scala 3 compiler accepts as a classpath dependency                                           | See "Minimal Valid TASTY Structure", "Architecture Patterns" Pattern 1/2, "Code Examples" — concrete section list (Header, Names, ASTs at minimum), concrete tag sequence for `class Foo extends Any` (TYPEDEF→TEMPLATE→parents→constructor DEFDEF), and the version-header hardcoding requirement                                    |
| EMIT-02 | Resolve external stdlib references (`scala.Any`, `scala.Product`, etc.) via read-only `tasty-query` lookup against a real `scala3-library` jar, not hand-encoded shapes | See "External Stdlib Reference Resolution Mechanics" — confirmed `TYPEREFpkg`/`TERMREFpkg` + qualified-name encoding for package members (no Symbol-identity needed at write time), confirmed `ctx.defn.{AnyClass, ObjectClass, ProductClass, Function0Class, ...}` and `ctx.findSymbolFromRoot`/`getDecl` as the concrete lookup API |
| EMIT-03 | Target a documented, fixed minimum Scala 3 TASTY minor version                                                                                                          | See "Concrete TASTY Minor Version to Target" — confirmed TASTY 28.3-0 for Scala 3.3.8 (LTS floor) vs 28.8-0 for Scala 3.8.4, and the concrete hardcoding pitfall this creates against the already-pinned `tasty-core_3:3.8.4` artifact                                                                                                |

</phase_requirements>

## Summary

Building a TASTY writer is building against an internal-but-stable, well-specified binary format, not against a
documented public writer API — this was already established at the project level (PITFALLS.md Pitfall 1). What this
phase-level research adds is the concrete mechanics needed to actually write executable tasks: the exact `TastyBuffer`/
`TastyFormat`/`NameBuffer` API surface (verified directly against `scala/scala3` source at tags `3.3.8` and `3.8.4`),
the exact section-assembly order `TastyPickler.assembleParts()` uses (header → name table → named sections, each
length-framed), the concrete tag sequence `TreePickler` emits for a class definition (`TYPEDEF` wrapping a `TEMPLATE`
with parents/constructor/body), and — critically — the concrete encoding for external stdlib references: package-owned
symbols like `scala.Any` are pickled as `TYPEREFpkg`/`TERMREFpkg` plus a `QUALIFIED` name-table entry, **not** via
Symbol-identity or address. This means Kettle's emitter never needs a dotc `Symbol` object to reference `scala.Any` — it
only needs the correct fully-qualified dotted name string, which `tasty-query`'s `ctx.defn` (a `Definitions` object
exposing `AnyClass`, `ObjectClass`, `ProductClass`, `Function0Class`, etc., plus a general `findSymbolFromRoot`/
`getDecl` API) is used to confirm/derive at emitter-build or test time, precisely matching Pattern 3 in ARCHITECTURE.md.

The second major finding is a concrete, previously-unflagged pitfall: Phase 1 already pinned `tasty-core_3` to `3.8.4`
(the "latest" leg) as `kettle-tasty-emitter`'s single dependency in `gradle/libs.versions.toml`. That artifact's
`TastyFormat.MajorVersion`/`MinorVersion`/`ExperimentalVersion` constants are baked at `28`/`8`/`0` (Scala 3.8.4's own
TASTY version) — but EMIT-03 requires targeting the LTS floor, which is TASTY `28.3-0` (verified directly against Scala
3.3.8's `TastyFormat.scala`). If the emitter naively delegates header-writing to `TastyFormat.MajorVersion`/
`MinorVersion` from the `3.8.4` artifact, it will silently emit `28.8-0` instead of the intended `28.3-0` floor,
defeating EMIT-03 entirely. The correct fix — consistent with reusing Phase 1's pins rather than re-deriving them — is
for the emitter to hardcode its own `(28, 3, 0)` version-header literals rather than referencing the library's version
constants; this is safe because TASTY's minor-version compatibility contract *requires* that tag values/semantics used
at minor 3 remain valid and unchanged through minor 8 (backward compatibility is the entire point of the minor-version
scheme), so using `tasty-core_3:3.8.4`'s tag constants (`TastyFormat.TEMPLATE`, `.VALDEF`, etc.) while declaring the
file as version `28.3-0` in the header is internally consistent, as long as the emitter never uses a tag/feature
introduced after minor 3 (none of the foundational tags needed for this phase's minimal fixtures were introduced after
minor 3 — they are among the format's oldest, most basic constructs).

Third, the minimal viable "hello world" TASTY file needs at least three things beyond the tag sequence: (1) the file
header (magic `0x5CA1AB1F` + hardcoded version triple + version string + 16-byte UUID derived by XOR-hashing the name
buffer and section buffers with `TastyHash.pjwHash64`), (2) a name-table section holding at minimum the class's simple
name and a `QUALIFIED` entry for each external reference (`scala.Any`), and (3) one named section, `"ASTs"`, containing
the actual `TreePickler`-equivalent output (`PACKAGE` wrapping a `TYPEDEF` wrapping a `TEMPLATE`). The `"Positions"` and
`"Comments"` sections that real `dotc` output always includes are added by separate, structurally optional picklers
(`PositionPickler`, `CommentPickler`) gated on `tree.span.exists` / `-Ydrop-comments` respectively in dotc's own
`Pickler` phase — this suggests they are not intrinsically required for a reader to accept the file, but this is
reasoned from dotc's own phase structure, not independently confirmed by reading the unpickler's validation code; it is
listed below as a Wave-0 empirical check (compile the minimal fixture with and without a synthetic Positions section,
confirm both work, or discover it doesn't and pickle a trivial fixed-position record for every node instead).

**Primary recommendation:** Build `kettle-tasty-emitter` as a small tree-walking pickler over a local, phase-scoped
minimal tree model (e.g. `MinimalClassDef(name, parents: List[QualifiedRef])`), using `tasty-core_3:3.8.4`'s
`TastyBuffer`/`TastyFormat`/`NameBuffer` primitives directly, hardcoding the version header to `(28, 3, 0)`, encoding
external stdlib references as `TYPEREFpkg` + `QUALIFIED` name-table entries resolved/verified via `tasty-query`'s
`ctx.defn`/`findSymbolFromRoot`, and validating output through Phase 1's existing `TastyInspector`/`ScalaOracle`
/round-trip harness rather than new verification infrastructure.

## Standard Stack

### Core

| Library                                                                          | Version                                                                                                                                                                        | Purpose                                                                                                                                                                                                    | Why Standard                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                 |
|----------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `org.scala-lang:tasty-core_3`                                                    | **3.8.4** (already pinned in `gradle/libs.versions.toml` as `libs.tasty.core`, already an `implementation` dependency of `kettle-tasty-emitter` per Phase 1's `01-01-PLAN.md`) | Provides `TastyBuffer` (byte/varint writer + address patching), `TastyFormat` (all tag constants), `NameBuffer`/`Names` (name-table encoding incl. `QUALIFIED`/`SIGNED` names), `TastyHash` (UUID hashing) | Confirmed by direct source inspection at both `3.3.8` and `3.8.4` tags: this is a small, standalone module with no `Symbols`/`Contexts`/`Denotations` dependency — exactly the "buffer/format primitives only" role established in STACK.md/ARCHITECTURE.md. Reuse Phase 1's existing pin; do not add a second, differently-versioned `tasty-core_3` alias (see Common Pitfalls).                                                                                                                                                                                                                                                                                                                                                                            |
| `ch.epfl.scala:tasty-query_3`                                                    | **1.8.0** (already pinned, already a `testImplementation` of `kettle-tasty-emitter`)                                                                                           | Read-only semantic model for verifying emitted TASTY (Phase 1's `TastyInspector` role) and for resolving external stdlib symbol shapes (this phase's `EMIT-02` requirement)                                | `Context.initialize(classpath)` exposes `ctx.defn: Definitions` with concrete predefined symbols (`AnyClass`, `ObjectClass`, `AnyValClass`, `UnitClass`, `BooleanClass`, `IntClass`, `Function0Class`, `ProductClass`, ...) plus general lookup via `ctx.findSymbolFromRoot(fullyQualifiedName)` and `DeclaringSymbol.getDecl(name)`/`.declarations`. Confirmed directly against `tastyquery/Definitions.scala` and `tastyquery/Contexts.scala` source on the `main` branch (no version-tagged release branch found for `1.8.0` specifically; the `defn` API shape is stable across the project's history and not flagged as changed in the `v1.8.0` release notes — MEDIUM confidence on exact `1.8.0` method names, HIGH confidence on the overall shape). |
| Phase 1's `kettle-testkit` (`ScalaOracle`, `TastyInspector`, round-trip harness) | n/a (in-repo module, built concurrently by Phase 1)                                                                                                                            | Acceptance-test harness this phase's emitter output is run through — do not build parallel verification tooling                                                                                            | Per `02-CONTEXT.md`: "this phase's proof should use that harness against the new emitter's output, not build parallel verification tooling." As of this research pass, only `kettle-testkit/build.gradle.kts` and empty `.gitkeep`-marked source dirs exist (Phase 1's plans 02-05 add the actual `ScalaOracle`/`TastyInspector` classes concurrently) — confirm those classes exist and their exact package/method names before writing Phase 2 tasks that call them.                                                                                                                                                                                                                                                                                       |

### Supporting

No new supporting libraries beyond what Phase 1 already pinned. This phase adds no new Maven coordinates to
`gradle/libs.versions.toml` — see Common Pitfalls for why a second `tasty-core` alias should NOT be added.

### Alternatives Considered

| Instead of                                                                     | Could Use                                                                                             | Tradeoff                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                  |
|--------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Hardcode version header `(28, 3, 0)` in the emitter, keep `tasty-core_3:3.8.4` | Add a second version-catalog alias `tasty-core-lts = "3.3.8"` and build against that artifact instead | Re-pinning would deviate from `02-CONTEXT.md`'s explicit instruction to reuse Phase 1's pins, not re-derive them, and buys nothing: the tag *values* needed for this phase's minimal fixtures are foundational and guaranteed stable across 28.3→28.8 by TASTY's own backward-compatibility contract. Only reconsider if a later phase needs a tag/feature that was demonstrably introduced after minor 3 (verify per-feature against `TastyFormat.scala`'s own version-introduction comments, which exist per-tag in the source, when that need arises). |
| Local, phase-scoped minimal tree model (`MinimalClassDef`, `QualifiedRef`)     | Start building `kettle-model.scala3tree` general-purpose model now                                    | `02-CONTEXT.md`'s Deferred Ideas section explicitly defers the general-purpose model to Phase 3+; over-building it now risks locking in a shape before the Kotlin-reading side's real needs are known.                                                                                                                                                                                                                                                                                                                                                    |
| Omit Positions/Comments sections entirely for the minimal fixture              | Emit a trivial fixed-position `Positions` section for every node to match real `dotc` output shape    | Positions/Comments are gated as optional even in dotc's own `Pickler.scala` phase (`if tree.span.exists`, `if !ctx.settings.YdropComments.value`) — reasoned as likely non-essential for a reader to accept the file, but not independently confirmed against the unpickler's validation path. Treat as a Wave-0 empirical check, not an assumption baked into task design without a fallback.                                                                                                                                                            |

**Installation:** No changes — reuse existing `kettle-tasty-emitter/build.gradle.kts` dependencies (`libs.tasty.core`,
`libs.tasty.query` as test dep) and existing catalog entries.

**Version verification:** Re-confirmed live during this research pass (2026-08-01) by fetching `TastyFormat.scala`
directly at both pinned Git tags:

- `github.com/scala/scala3` tag `3.3.8` → `tasty/src/dotty/tools/tasty/TastyFormat.scala`: `MajorVersion = 28`,
  `MinorVersion = 3`, `ExperimentalVersion = 0`
- `github.com/scala/scala3` tag `3.8.4` → same file: `MajorVersion = 28`, `MinorVersion = 8`, `ExperimentalVersion = 0`

Both confirm HIGH confidence directly from source (not registry metadata, since these are constants embedded in code,
not POM versions).

## Architecture Patterns

### Recommended Project Structure (within `kettle-tasty-emitter`, per Phase 1's already-scaffolded module)

```
kettle-tasty-emitter/
├── src/main/kotlin/dev/kettle/emitter/
│   ├── model/              # This phase's LOCAL minimal tree model (not kettle-model — deferred per CONTEXT.md)
│   │   ├── MinimalClassDef.kt     # name, parents: List<QualifiedRef>, members: List<MinimalMemberDef> (as needed)
│   │   └── QualifiedRef.kt        # fully-qualified dotted name, e.g. "scala.Any" — the shape stdlib lookups resolve into
│   ├── pickle/              # The pickler itself, modeled on (not depending on) dotc's TreePickler/TastyPickler
│   │   ├── TastyVersion.kt        # hardcoded (28, 3, 0) constants — see Common Pitfalls
│   │   ├── NameTableWriter.kt     # wraps tasty-core's NameBuffer: UTF8 + QUALIFIED name entries
│   │   ├── ClassPickler.kt        # PACKAGE -> TYPEDEF -> TEMPLATE -> parents/constructor tag sequence
│   │   └── TastyFileWriter.kt     # header + name table + "ASTs" section assembly, mirrors TastyPickler.assembleParts()
│   └── stdlib/              # Read-only tasty-query wrapper (EMIT-02)
│       └── StdlibSymbols.kt       # wraps ctx.defn + findSymbolFromRoot to resolve QualifiedRef -> verified shape
└── src/test/kotlin/dev/kettle/emitter/
    └── ClassPicklerTest.kt        # feeds MinimalClassDef fixtures through the pickler, verifies via kettle-testkit's TastyInspector/ScalaOracle
```

### Pattern 1: Minimal tag sequence for `class Foo extends Any` (concrete, executable-task-level detail)

**What:** Per `TreePickler.scala` (verified directly at `3.3.8`), a top-level class compiles to (at minimum):

```
PACKAGE                          // wraps the compilation unit's package (empty package if unqualified)
  IMPORT (optional, omit for minimal fixture)
  TYPEDEF <name-ref "Foo">       // length-framed; the class's own TYPEDEF entry
    TEMPLATE                     // length-framed
      pickleParams(Nil)          // no type/term params for a minimal class
      pickleTree(parentTypeTree) // one parent tree per supertype, e.g. TYPEREFpkg("scala.Any")
      // SELFDEF omitted if tree.self.isEmpty
      pickleStats(constructorDefDef :: Nil)  // at minimum, a trivial DEFDEF for the primary constructor
```

**When to use:** This IS the minimal fixture for EMIT-01 — `class Foo extends Any` (or, more realistically,
`class Foo extends AnyRef`/`Object` since a real classfile needs a JVM-representable supertype; `extends Any` alone may
not be legal/idiomatic outside `AnyVal`/universal-trait contexts — verify against a real `dotc`-compiled reference
`.tasty` during Wave 0, see Open Questions). **Source:** `github.com/scala/scala3`
`compiler/src/dotty/tools/dotc/core/tasty/TreePickler.scala` at tag `3.3.8`, method `pickleTree` case
`tree: Template =>` and `pickle(trees: List[Tree])`.

```scala
// Shape confirmed directly from TreePickler.scala (3.3.8) — read as design reference, not a dependency
case tree: Template =>
  registerDef(tree.symbol)
  writeByte(TEMPLATE)
  val (params, rest) = decomposeTemplateBody(tree.body)
  withLength {
    pickleParams(params)
    tree.parents.foreach(pickleTree)
    if (!tree.self.isEmpty) {
      writeByte(SELFDEF)
      pickleName(tree.self.name)
      // ... self-type tree ...
    }
    pickleStats(tree.constr :: rest)
  }
```

### Pattern 2: External stdlib reference encoding — the concrete mechanic behind EMIT-02

**What:** For a `NamedType` whose underlying symbol IS a package (e.g. pickling the prefix `scala` of `scala.Any`),
`TreePickler.pickleType` writes:

```scala
if (sym.is(Flags.Package)) {
  writeByte(if (tpe.isType) TYPEREFpkg else TERMREFpkg)
  pickleName(sym.fullName)   // the FULL qualified name, e.g. "scala.Any" — not just "scala"
}
```

This means a reference to a package-owned member like `scala.Any`, `scala.Product`, `scala.AnyRef`, or
`java.lang.Object` collapses to a single `TYPEREFpkg`/`TERMREFpkg` tag plus one name-table entry for the complete dotted
name — **no Symbol address, no owner-chain traversal, no arity encoding is needed at the byte level for a simple (
non-generic, non-overloaded) package member.** This is the concrete reason ARCHITECTURE.md's Pattern 3 works: Kettle's
emitter does not need dotc's Symbol graph to reference `scala.Any` correctly — it only needs the correct dotted name
string. **When to use:** Every reference to a stdlib type/class directly owned by a package (`scala.Any`,
`scala.AnyRef`, `scala.Product`, `scala.Unit`, `scala.Function0..N`, `scala.Tuple*`). For members *inside* a class (e.g.
a specific overloaded method on `Product`), the pickler additionally needs `SIGNED`/`TARGETSIGNED` name encoding (see
Pattern 3) — likely out of scope for this phase's minimal fixture but relevant context for `EMIT-02`'s general
mechanism. **tasty-query's role:** `ctx.defn.AnyClass`/`ProductClass`/`ObjectClass`/`Function0Class` (and
`ctx.findSymbolFromRoot(...)`/`DeclaringSymbol.getDecl(...)` for anything not predefined) are used to **confirm the
correct fully-qualified name and arity** before hand-writing the `TYPEREFpkg` + `QUALIFIED` name-table bytes — this is
verification/lookup, not runtime wiring; the emitted bytes themselves contain only a name string, resolved by the
consuming `scalac`'s own classpath at unpickling time (confirmed: TASTY external references resolve by name+shape at
classpath-load time, matching ARCHITECTURE.md Pattern 3's description). **Source:** `TreePickler.scala` at `3.3.8`,
method `pickleType`, package-symbol branch (quoted above, fetched directly); `tastyquery/Definitions.scala` and
`tastyquery/Contexts.scala` on `scalacenter/tasty-query` `main` branch (fetched directly 2026-08-01).

```kotlin
// Shape for kettle-tasty-emitter/src/main/kotlin/.../stdlib/StdlibSymbols.kt
fun resolveQualifiedRef(ctx: Context, ref: QualifiedRef): ResolvedStdlibSymbol {
    // ref.dottedName e.g. "scala.Any" -- prefer ctx.defn's predefined accessor when one exists
    val symbol = when (ref.dottedName) {
        "scala.Any" -> ctx.defn.AnyClass
        "scala.AnyRef", "java.lang.Object" -> ctx.defn.ObjectClass
        "scala.Product" -> ctx.defn.ProductClass
        else -> ctx.findSymbolFromRoot(ref.dottedName) // general fallback
    }
    return ResolvedStdlibSymbol(
        owner = symbol.owner,       // used to confirm the reference IS package-owned (TYPEREFpkg path)
        fullName = symbol.fullName, // the exact dotted string to write into the TASTY name table
        // arity/typeParams checked here for generic stdlib refs (Function0..N, Tuple*) if/when needed
    )
}
```

### Pattern 3: Section assembly order (`TastyPickler.assembleParts()`)

**What:** Confirmed directly from `TastyPickler.scala` at `3.3.8`:

1. Header: magic byte (s) → `writeNat(MajorVersion)` → `writeNat(MinorVersion)` → `writeNat(ExperimentalVersion)` →
   version-string length + UTF8 bytes → `writeUncompressedLong(uuidLow)` → `writeUncompressedLong(uuidHi)`
2. Name buffer: `writeNat(nameBuffer.length)` then the raw name-buffer bytes
3. Each registered named section (order = registration order, "ASTs" registered first by `Pickler.scala`'s
   `TreePickler`, then optionally "Positions", then optionally "Comments"): `writeNat(nameRef.index)` (the section's own
   name, itself stored in the name table) → `writeNat(buf.length)` → raw section bytes
4. UUID computed as `uuidLow = nameBufferHash ^ treeSectionHash`, `uuidHi = XOR of all other section hashes`, each hash
   via `TastyHash.pjwHash64(bytes, length)` — **the emitter must replicate this hashing exactly if the goal is a
   byte-identical-shape file**, but a functionally-correct file only needs *some* stable 16-byte value here since (per
   the TASTY header spec) the UUID's role is provenance/staleness-detection, not structural validation — confirm this
   against the unpickler during Wave 0 rather than assuming it's unchecked. **Source:** `TastyPickler.scala` at `3.3.8`,
   method `assembleParts` and `newSection` (fetched directly).

### Anti-Patterns to Avoid

- **Depending on `TastyFormat.MajorVersion`/`MinorVersion` from the `3.8.4` artifact for the header write:** Silently
  emits TASTY `28.8-0` instead of the intended LTS-floor `28.3-0`, defeating EMIT-03. Hardcode `(28, 3, 0)` as
  emitter-owned constants instead (see Common Pitfalls).
- **Constructing dotc `Symbol`/`Context`/`Denotation` objects to drive the real `TreePickler`/`TastyPickler` classes
  from `scala3-compiler`:** Confirmed anti-pattern in ARCHITECTURE.md Anti-Pattern 1 — that object graph assumes a live
  compilation run. Use `tasty-core`'s buffer/tag primitives directly instead, treating `TreePickler.scala`/
  `TastyPickler.scala` source as a reference to read only.
- **Building `kettle-model.scala3tree` as a general-purpose model now:** Explicitly deferred per `02-CONTEXT.md`. Use a
  small, local, phase-scoped model instead.
- **Assuming `Option[T]`-shaped or nullable-type mapping questions are in scope here:** Out of scope — this phase's
  fixtures are minimal class shapes (parents, trivial members), not full Kotlin-type-mapping fidelity, which is Phase
  3+'s concern.

## Don't Hand-Roll

| Problem                                                                             | Don't Build                                                                              | Use Instead                                                                                                                                                       | Why                                                                                                                                                                                                                                     |
|-------------------------------------------------------------------------------------|------------------------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Varint/nat encoding, address patching for forward references                        | A custom byte-buffer writer implementing TASTY's base-128 nat/int encoding from the spec | `tasty-core_3`'s `TastyBuffer` (`writeNat`, `writeInt`, `writeLongNat`, `reserveAddr`/`fillAddr`, `putNat`)                                                       | Already published, version-matched, exercised by every real Scala 3 compile — reimplementing risks subtle encoding bugs that only surface as corrupt-file errors deep in a real `scalac` invocation (PITFALLS.md Pitfall 1)             |
| Name-table encoding (UTF8, `QUALIFIED`, `SIGNED` names)                             | A custom name-interning/dotted-name encoder                                              | `tasty-core_3`'s `NameBuffer`/`Names` (`nameIndex`, tag constants `UTF8`, `QUALIFIED`, `SIGNED`, `TARGETSIGNED`)                                                  | Same rationale — this is the exact mechanism `dotc` itself uses; confirmed directly from `NameBuffer.scala` source at `3.3.8`                                                                                                           |
| Resolving `scala.Any`/`scala.Product`/etc.'s correct fully-qualified name and arity | Hand-typing dotted-name string literals from memory/training data                        | `tasty-query`'s `ctx.defn.{AnyClass, ObjectClass, ProductClass, Function0Class, ...}` / `ctx.findSymbolFromRoot(...)` against a real bundled `scala3-library` jar | Hand-encoding these shapes is exactly the correctness trap ARCHITECTURE.md Pattern 3 and PITFALLS.md warn about — arities/owner packages/signatures are subtly wrong from memory and only fail at consumer-side `scalac` typecheck time |
| Verifying emitted TASTY structurally/semantically                                   | A hand-rolled `.tasty` byte parser or ad hoc byte-diffing                                | Phase 1's `TastyInspector` (`tasty-query`-based) and `ScalaOracle`/round-trip harness                                                                             | Reuse per `02-CONTEXT.md`; this is also PITFALLS.md Pitfall 10's three-tier verification pyramid, already established at the project level                                                                                              |

**Key insight:** Every "don't hand-roll" item in this phase maps to something `tasty-core`/`tasty-query`/Phase 1's
harness already provides at the exact right abstraction level — the only genuinely new code this phase writes is the
tree-walking/section-assembly *logic* that decides which tags/names to write in which order for Kettle's own (currently
minimal) tree model, mirroring `TreePickler`'s shape without depending on it.

## Common Pitfalls

### Pitfall 1: Header version drift — using the library's own TASTY version instead of the documented target floor

**What goes wrong:** `tasty-core_3:3.8.4` (Phase 1's pinned dependency) bakes `TastyFormat.MajorVersion=28`,
`MinorVersion=8`, `ExperimentalVersion=0` as its own constants. If the emitter's header-writing code does
`writeNat(TastyFormat.MajorVersion); writeNat(TastyFormat.MinorVersion)` directly, it emits TASTY `28.8-0`, not the
LTS-floor `28.3-0` that EMIT-03 requires and that Scala 3.3.8 (already CI-matrixed by Phase 1) actually corresponds to.
**Why it happens:** `TastyFormat.MajorVersion`/`MinorVersion` look like exactly the right constants to reach for — they
have the right names and live in the right file — but they describe the *artifact's own* format version, not an
emitter-chosen target version. **How to avoid:** Define the emitter's own
`object TastyVersionTarget { const val MAJOR = 28; const val MINOR = 3; const val EXPERIMENTAL = 0 }` (or Kotlin
equivalent) sourced from this research's direct confirmation against Scala 3.3.8's `TastyFormat.scala`, and write those
literals in the header instead of the library's constants. Only use `TastyFormat`'s own tag constants (`TEMPLATE`,
`VALDEF`, etc.) — those are safe to reuse across the 28.3→28.8 range because TASTY's backward-compatibility contract
requires their meaning to be stable. **Warning signs:** A round-trip test against Scala 3.3.8's `scala3-compiler` (the
LTS leg already in Phase 1's CI matrix) reports a "TASTy signature has changed since
compilation"/forward-incompatible-version error, while the 3.8.4 leg passes — this is the specific symptom of
accidentally emitting 28.8 instead of 28.3.

### Pitfall 2: Minimal fixture omits a supertype that's actually required for a legal/JVM-representable class

**What goes wrong:** `class Foo extends Any` is not necessarily legal/idiomatic as a top-level reference-type class
definition outside universal-trait or `AnyVal`-adjacent contexts (`Any` has no JVM representation on its own; ordinary
classes extend `AnyRef`/`Object`). A minimal fixture literally modeled as "extends Any" may fail to compile as a
*consumer* dependency for reasons unrelated to the pickler's correctness. **Why it happens:** The phase's own success
criteria text says "class Foo extends Any" as a simplification; the actual minimal legal Scala 3 class is closer to
`class Foo extends AnyRef` (implicit default, so `class Foo {}` alone already extends `AnyRef`/`Object`). **How to
avoid:** During Wave 0, compile a real trivial `class Foo` (no explicit `extends`) with the pinned `dotc.Driver`
(already available via Phase 1's harness pattern), inspect its actual emitted parents (likely `scala.AnyRef`/
`java.lang.Object` and possibly `java.io.Serializable`/`scala.Product`-style synthetic traits depending on context) with
`tasty-query`, and use that as the reference shape for the hand-built minimal fixture, rather than assuming "extends
Any" alone is the right target. **Warning signs:** The real-compiler round trip fails with an error about `Any` not
being a valid class parent, or about a missing default constructor/`Object` linkage.

### Pitfall 3: Assuming the Positions/Comments sections are either strictly required or safely omittable without checking

**What goes wrong:** Real `dotc` output essentially always includes a "Positions" section (gated on `tree.span.exists`,
true for any real source-derived tree) and often a "Comments" section. A hand-built minimal fixture with a synthetic
tree has no real source span — reasoned to make the Positions section legitimately omittable — but this is inferred from
`Pickler.scala`'s phase structure, not confirmed against the unpickler's read-side validation logic. **How to avoid:**
Treat this as an explicit Wave-0 validation step: emit the ASTs section alone (no Positions/Comments), attempt the
`tasty-query` read-back and the real-`scalac` round trip, and only add a trivial synthetic Positions section if either
read path errors on its absence. **Warning signs:** `tasty-query`'s `Context.initialize` or `scalac`'s TASTY unpickler
throws an error mentioning missing/expected sections rather than a semantic/type error — that specific failure mode
indicates Positions (or another section) is load-bearing, not optional.

### Pitfall 4: Treating `tasty-query`'s exact `1.8.0` method names as verified from this research alone

**What goes wrong:** This research confirms the `Definitions`/`Context` API *shape* (`ctx.defn.AnyClass`,
`ctx.findSymbolFromRoot`, `DeclaringSymbol.getDecl`/`.declarations`) directly from `scalacenter/tasty-query`'s `main`
-branch source, but did not diff that source specifically against the `v1.8.0` git tag method-by-method (the
tag/release-notes fetch did not surface a body diff, only a changelog line "Upgrade to Scala 3.8.3"). **How to avoid:**
Spot-check the actual resolved `tasty-query_3:1.8.0` jar's public API (via `javap` or IDE navigation) before writing
tasks that call specific method names verbatim — this mirrors Phase 1's own Open Question #1, now inherited by this
phase since Phase 2 is the first to actually call the write-adjacent lookup API in anger. **Warning signs:** Compile
errors referencing `ctx.defn.AnyClass`/`findSymbolFromRoot` as unresolved members — treat as an API-shape mismatch to
resolve via direct jar inspection, not a sign the whole approach is wrong.

## Code Examples

### Minimal `TastyBuffer`-level assembly (shape, not exact Kotlin — verify import paths against actually-resolved

`tasty-core_3:3.8.4` classes)

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt
import dotty.tools.tasty.TastyBuffer
import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyHash

// EMIT-03: hardcode the target version — do NOT reference TastyFormat.MajorVersion/MinorVersion,
// which reflect tasty-core_3's OWN build version (28.8-0), not Kettle's chosen floor (28.3-0).
object TastyVersionTarget {
    const val MAJOR = 28
    const val MINOR = 3          // Scala 3.3.8 LTS floor — verified directly against TastyFormat.scala @ tag 3.3.8
    const val EXPERIMENTAL = 0
}

fun assembleMinimalTasty(nameBuffer: TastyBuffer, astsSection: TastyBuffer): ByteArray {
    val header = TastyBuffer(64)
    header.writeNat(TastyVersionTarget.MAJOR)
    header.writeNat(TastyVersionTarget.MINOR)
    header.writeNat(TastyVersionTarget.EXPERIMENTAL)
    // ... version string, UUID via TastyHash.pjwHash64(nameBuffer.bytes, nameBuffer.length) XOR astsSection hash ...
    // ... then: name-buffer length + bytes, then "ASTs" name-ref + astsSection length + bytes ...
    TODO("Exact assembly shape mirrors TastyPickler.assembleParts(); confirm exact Kotlin-callable signatures against the resolved 3.8.4 jar during task execution.")
}
```

### External stdlib reference resolution against a real `scala3-library` jar

```kotlin
// kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/stdlib/StdlibSymbolsTest.kt
// Shape: reuse Phase 1's ClasspathLoaders.read(...) + Context.initialize(...) pattern (01-RESEARCH.md Pattern 3)
val classpath = ClasspathLoaders.read(listOf(scala3LibraryJar, jrtPath))
val ctx = Context.initialize(classpath)
val anySymbol = ctx.defn.AnyClass         // confirmed accessor per Definitions.scala source
assert(anySymbol.fullName.toString() == "scala.Any")
```

## State of the Art

| Old Approach                         | Current Approach                             | When Changed | Impact |
|--------------------------------------|----------------------------------------------|--------------|--------|
| n/a — no prior Kettle emitter exists | This phase establishes the emitter from zero | Greenfield   | N/A    |

**Deprecated/outdated:** None newly discovered in this pass. Project-level research (STACK.md) already correctly
identified that `scala3-tasty-inspector`/`TastyInspector` (compiler-dependent) is heavier than `tasty-query` for this
phase's purposes; that finding still holds.

## Open Questions

1. **Is `class Foo extends Any` actually the right minimal fixture shape, or should it be `class Foo` (implicit
   `AnyRef`)?**
    - What we know: `Any` is Scala's universal root type with no direct JVM representation; ordinary reference classes
      extend `AnyRef`/`java.lang.Object` by default.
    - What's unclear: Whether the phase's stated success-criteria wording ("class Foo extends Any") is illustrative
      shorthand or a literal requirement; whether `extends Any` alone is even legal Scala 3 syntax for a concrete class
      (vs. `AnyVal`/trait contexts).
    - Recommendation: Wave 0 should compile a real trivial Scala 3 class with `dotc.Driver` and inspect its actual
      parents via `tasty-query` before locking in the exact minimal-fixture parent list; treat "Any" in the success
      criteria as "the universal/simplest possible parent," not a literal syntactic requirement.

2. **Are the Positions/Comments TASTY sections required for a reader (scalac's unpickler, tasty-query) to accept a file,
   or safely omittable?**
    - What we know: dotc's own `Pickler.scala` phase gates both sections conditionally (span-exists /
      `-Ydrop-comments`), suggesting they're not universally mandatory.
    - What's unclear: Whether the unpickler's read-side code has an unconditional expectation of a Positions section
      specifically (not independently confirmed by reading `TreeUnpickler`/`PositionUnpickler` source in this pass).
    - Recommendation: Empirical Wave-0 check — emit ASTs-section-only output first; only add synthetic
      Positions/Comments sections if either `tasty-query` read-back or the real-`scalac` round trip fails without them.

3. **Exact resolved public API surface of `tasty-query_3:1.8.0`'s `Definitions`/`Context`/`Symbols` classes**
    - What we know: The general shape (`ctx.defn.AnyClass`/`ObjectClass`/`ProductClass`, `ctx.findSymbolFromRoot`,
      `ClassSymbol.parents`/`.typeParams`/`.declarations`/`.getDecl`) is confirmed directly from `main`-branch source.
    - What's unclear: Whether `1.8.0` specifically (tagged release, not `main` HEAD) has any renamed/removed members
      relative to what was fetched.
    - Recommendation: `javap`/IDE-inspect the resolved `1.8.0` jar during the first task that calls this API, exactly as
      Phase 1's own Open Question #1 recommended for its read-back tests — this phase inherits and re-uses that same
      verification step, now for the write-side's stdlib-lookup usage too.

4. **Whether `kettle-testkit`'s `ScalaOracle`/`TastyInspector` classes (Phase 1, executing concurrently) exist yet and
   their exact call signatures**
    - What we know: As of this research pass, `kettle-testkit` only has a `build.gradle.kts` and empty `.gitkeep`-marked
      source directories — the actual harness classes are added by Phase 1's plans 02-05, running concurrently with this
      research.
    - What's unclear: The exact class/method names (`ScalaOracle.compile(...)`, `TastyInspector.read(...)`, etc.) this
      phase's plan should reference.
    - Recommendation: Before finalizing Phase 2 task actions that call into `kettle-testkit`, re-check
      `kettle-testkit/src/main` and `kettle-testkit/src/test` for the actual classes Phase 1 lands, since this research
      was conducted while Phase 1 was still in progress per the phase context note.

## Validation Architecture

### Test Framework

| Property           | Value                                                                                                                                 |
|--------------------|---------------------------------------------------------------------------------------------------------------------------------------|
| Framework          | JUnit 5 (Jupiter) 5.14.4, via Gradle `useJUnitPlatform()` — same as Phase 1, already wired in `kettle-tasty-emitter/build.gradle.kts` |
| Config file        | `kettle-tasty-emitter/build.gradle.kts` (exists; `tasks.test { useJUnitPlatform() }` already present)                                 |
| Quick run command  | `./gradlew :kettle-tasty-emitter:test --tests "*ClassPicklerTest*"`                                                                   |
| Full suite command | `./gradlew build --continue`                                                                                                          |

### Phase Requirements → Test Map

| Req ID  | Behavior                                                                                                         | Test Type                                                                                                                        | Automated Command                                                            | File Exists? |
|---------|------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------------------------|--------------|
| EMIT-01 | Hand-built minimal class model pickles to TASTY bytes a real `scala3-compiler` accepts as a classpath dependency | integration (real-compiler round trip, reusing Phase 1's harness)                                                                | `./gradlew :kettle-tasty-emitter:test --tests "*MinimalClassRoundTripTest*"` | ❌ Wave 0    |
| EMIT-02 | External stdlib refs (`scala.Any`, `scala.Product`) resolved via `tasty-query` lookup, not hand-encoded          | unit (tasty-query lookup assertions) + integration (emitted ref resolves against real `scala3-library` at consumer compile time) | `./gradlew :kettle-tasty-emitter:test --tests "*StdlibSymbolsTest*"`         | ❌ Wave 0    |
| EMIT-03 | Emitter targets one documented, fixed minimum TASTY minor version (28.3-0, Scala 3.3.8 LTS floor)                | unit (header-byte assertion) + integration (round trip specifically against the pinned 3.3.8 leg, not just 3.8.4)                | `./gradlew :kettle-tasty-emitter:test --tests "*TastyHeaderVersionTest*"`    | ❌ Wave 0    |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-tasty-emitter:test` (fast leg)
- **Per wave merge:** `./gradlew build --continue` (full suite, all modules, both Scala 3 matrix legs if CI wiring from
  Phase 1 supports local `-PscalaTestVersion` override)
- **Phase gate:** Full suite green, AND explicitly run the round-trip test against **both** the 3.3.8 LTS leg and the
  3.8.4 latest leg before `/gsd:verify-work` — EMIT-03 is specifically about the LTS floor, so the 3.3.8 leg passing is
  the actual acceptance bar, not just whichever leg is the local default.

### Wave 0 Gaps

- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt` — hardcoded `(28, 3, 0)`
  constants, covers EMIT-03
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/model/MinimalClassDef.kt` + `QualifiedRef.kt` — local
  phase-scoped tree model, covers EMIT-01
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt` + `TastyFileWriter.kt` — the
  actual pickler, covers EMIT-01
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/stdlib/StdlibSymbols.kt` — `tasty-query`-backed lookup
  wrapper, covers EMIT-02
- [ ] Empirical check (not a file, a task step): compile a real trivial `class Foo` via `dotc.Driver`, inspect actual
  parents via `tasty-query`, to ground the "minimal fixture" shape (Open Question 1)
- [ ] Empirical check: confirm whether Positions/Comments sections can be omitted (Open Question 2)
- [ ] Confirm `kettle-testkit`'s actual `ScalaOracle`/`TastyInspector` class names once Phase 1 lands (Open Question 4)
  before writing Phase 2 task actions that call them by name

## Sources

### Primary (HIGH confidence)

- `github.com/scala/scala3` at tag `3.3.8`, direct fetch: `tasty/src/dotty/tools/tasty/TastyFormat.scala` (version
  constants 28/3/0, full tag catalog), `tasty/src/dotty/tools/tasty/TastyBuffer.scala` (full `TastyBuffer`/`Addr`/
  `NameRef` API), `compiler/src/dotty/tools/dotc/core/tasty/TastyPickler.scala` (`assembleParts`, `newSection`, UUID
  hashing), `compiler/src/dotty/tools/dotc/core/tasty/TreePickler.scala` (`pickle`, `Template` case, `pickleType`
  package-symbol branch, `pickleSymRef`, `SignedName` encoding),
  `compiler/src/dotty/tools/dotc/core/tasty/NameBuffer.scala` (UTF8/QUALIFIED/SIGNED name encoding),
  `compiler/src/dotty/tools/dotc/transform/Pickler.scala` (section registration sequence, conditional
  Positions/Comments)
- `github.com/scala/scala3` at tag `3.8.4`, direct fetch: `tasty/src/dotty/tools/tasty/TastyFormat.scala` (version
  constants 28/8/0 — confirms the header-drift pitfall)
- `github.com/scalacenter/tasty-query`, `main` branch, direct fetch:
  `tasty-query/shared/src/main/scala/tastyquery/Definitions.scala` (concrete `defn` accessors: `AnyClass`,
  `ObjectClass`, `ProductClass`, `Function0Class`, etc.), `tasty-query/shared/src/main/scala/tastyquery/Contexts.scala`
  (`Context.initialize`, `ctx.defn`, `findSymbolFromRoot`), `tasty-query/shared/src/main/scala/tastyquery/Symbols.scala`
  (`ClassSymbol.parents`, `.typeParams`, `.declarations`, `.getDecl`)
- This project's own `.planning/phases/01-foundation-test-harness/01-RESEARCH.md` and `01-01-PLAN.md` — already-locked
  module layout, version pins, and current on-disk state (`gradle/libs.versions.toml`,
  `kettle-tasty-emitter/build.gradle.kts`) directly re-read during this research pass (2026-08-01)

### Secondary (MEDIUM confidence)

- `github.com/scalacenter/tasty-query` release notes for `v1.8.0` (WebFetch) — confirms "Upgrade to Scala 3.8.3" but
  does not itself confirm the `Definitions`/`Context` API shape is unchanged since `main`; shape corroborated instead by
  direct `main`-branch source inspection above
- WebFetch summaries of `TreePickler.scala`/`TastyPickler.scala`/`NameBuffer.scala` (AI-summarized quotes of fetched
  source, cross-checked against each other for consistency, not independently re-verified line-by-line by a second
  fetch)

### Tertiary (LOW confidence)

- None used as load-bearing claims; the two open items with residual uncertainty (Positions/Comments optionality, exact
  `1.8.0`-tagged method names) are explicitly flagged in Open Questions and Common Pitfalls rather than stated as fact.

## Metadata

**Confidence breakdown:**

- Standard stack (tasty-core/tasty-query versions and roles): HIGH — directly re-confirmed against Phase 1's
  already-committed `libs.versions.toml` and against live `scala/scala3` source at both pinned tags
- Architecture / binary format mechanics (section order, tag sequence for a class, external-ref encoding): HIGH-MEDIUM —
  core claims (assembleParts order, package-ref encoding, name-table QUALIFIED encoding) directly quoted from source; a
  few mechanics (UUID's exact validation role on read, Positions-section necessity) reasoned from adjacent code, not
  exhaustively confirmed against unpickler read-path source
- Pitfalls (version-header drift, minimal-fixture parent shape): HIGH for the version-drift pitfall (directly
  demonstrated by comparing the two fetched `TastyFormat.scala` versions against Phase 1's actual pinned catalog);
  MEDIUM for the "extends Any" fixture-shape concern (reasoned from general Scala 3 type-system knowledge, recommended
  as an empirical Wave-0 check rather than asserted as fact)

**Research date:** 2026-08-01 **Valid until:** 30 days for the binary-format mechanics (TASTY major/minor versioning
changes slowly, tied to Scala 3 releases); re-verify `tasty-query_3:1.8.0`'s exact resolved API surface immediately at
task-execution time regardless of elapsed time, since that was never confirmed at the exact tagged release in this pass.

---
*Phase research for: Phase 2 — TASTY Emitter Core (Kettle)*
*Researched: 2026-08-01*
