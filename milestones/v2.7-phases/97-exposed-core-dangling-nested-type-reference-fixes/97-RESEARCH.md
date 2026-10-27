# Phase 97: exposed-core — Dangling Nested-Type Reference Fixes - Research

**Researched:** 2026-10-22
**Domain:** Kettle mapper/metadata-frontend — nested-classifier visibility and representability gating
**Confidence:** HIGH (both root causes independently reproduced against the real jar, by source-reading
AND by running Kettle's own production code against the real `exposed-core-1.6.0.jar`, in this research
session — not carried over from Phase 90's hypothesis unverified)

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXPOSED-01 | A Scala subclass of exposed-core's derived `Table` (`object X extends Table("...")` or any class-based subclass) compiles, resolving the dangling reference to `Table`'s own refused nested `enum class UuidVersion` that currently blocks Scala 3's self-type completion for any `Table` subclass. | Root cause CONFIRMED (see "Root Cause 1" below): `Table.autoGenerate(Column<Uuid>, UuidVersion)` — a real public member function, unrelated to the `UuidVersion` refusal itself — still maps and emits a parameter-type reference to the already-refused `UuidVersion`, because `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct` treats any syntactically-clean dotted nested reference as representable without checking whether the referenced classifier was independently refused as `NESTED_CLASS`. |
| EXPOSED-02 | Upcasting a real exposed-core `Op<Boolean>` result to `ComparisonOp` compiles, resolving the dangling reference to `Op`'s nested `OpBoolean` marker-interface type parameter in the derived `ComparisonOp.tasty`. | Root cause CONFIRMED, and the REQUIREMENTS.md/ROADMAP.md premise is WRONG — see "Premise correction" below. `OpBoolean` is not a "type parameter"; it is declared `internal` in exposed-core's own Kotlin source, so Kettle's nested-declaration visibility filter (`KotlinToScala3Mapper.kt:521`) silently excludes it before any mapping is attempted, with zero diagnostic. `ComparisonOp` (a PUBLIC class) still implements it, so `ComparisonOp.tasty`'s trait-parent list references a type that was never emitted anywhere. |

</phase_requirements>

## Summary

Both of exposed-core's two measured compile failures were already pinned to the exact error text, jar
version, and test file by Phase 90's sweep (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
ExposedCoreRealLibraryConsumerProofTest.kt`, evidence in `.planning/phases/90-sweep-wave-1-json-reflective-
construction/90-EVIDENCE-exposed-core.md`). This phase's research went from that measured *symptom* to a
*confirmed, file:line-level root cause* for each, by (1) re-reading the relevant mapper/metadata-frontend
source, and (2) actually running Kettle's own production `DerivedJarAssembler.assemble(...)` against the
real, unmodified `exposed-core-1.6.0.jar` in this research session (built jars already exist under each
module's `build/libs/`; no source was changed), then inspecting the derived `.tasty` files' own name tables
and the extracted `KModule`'s raw declaration tree.

**The two failures are two independent, unrelated mechanisms. One shared "patch a dangling reference"
fix does NOT close both — confirmed by measurement, not assumed.**

- **`UuidVersion` (Table self-type completion failure):** `UuidVersion` IS correctly refused (recorded in
  `mapperUnsupported`, category `NESTED_CLASS`) as a `enum class` nested in a class body. The dangling
  reference comes from a **different, otherwise-unrelated declaration**: `Table.autoGenerate(Column<Uuid>,
  UuidVersion): Column<Uuid>`, a real public member function that takes the refused type as a *parameter*.
  That function's own parameter-type representability check (`Scala3TypeMapping.unrepresentableReason`)
  does not know `UuidVersion` was structurally refused, so `autoGenerate` maps and emits successfully, and
  `Table.tasty`'s own signature for it carries a reference to a type (`UuidVersion`) that was never written
  anywhere in the derived jar.
- **`OpBoolean` (ComparisonOp upcast failure):** `OpBoolean` is NOT refused at all — it generates **zero**
  diagnostic anywhere (`mapperUnsupported`/`skipped`/`frontEndDiagnostics` all confirmed empty of it, by
  running the real derivation). It is **silently excluded** from the nested-declaration candidate list
  because exposed-core declares it `internal` (`KVisibility.INTERNAL`, confirmed directly from the
  extracted `KModule`), while its real JVM bytecode is `public interface Op$OpBoolean` (Kotlin's `internal`
  provides no JVM-level type hiding — only JVM-level member-name mangling). `ComparisonOp` is a PUBLIC class
  that implements this internal interface, and Kettle's superinterface-reference mapping for `ComparisonOp`
  does not check whether its own supertype's declaration actually got emitted before writing a reference to
  it. `Op.tasty` never declares `OpBoolean` (confirmed: a full string dump of the real derived `Op.tasty`
  contains no occurrence of "OpBoolean" at all), while `ComparisonOp.tasty` references it by name.

**Primary recommendation:** Two independent, narrowly-scoped fixes, in two different files, each gated by its
own regression fixture:

1. **UuidVersion fix** — teach `Scala3TypeMapping`'s type-reference representability gate to recognize a
   dotted nested-type reference whose target is a structurally-refused `enum class`/`object` nested in a
   class body, and refuse the REFERENCING declaration (here, specifically the `autoGenerate(Column<Uuid>,
   UuidVersion)` overload) instead of silently letting the reference through.
2. **OpBoolean fix** — stop filtering a nested `CLASS`/`INTERFACE` out of nested-declaration candidacy purely
   because its own Kotlin-level visibility is `internal`; map it the same way a `PUBLIC` nested class/
   interface is mapped (member-level visibility filtering inside it is unaffected and already correct).

## Premise Correction (dated 2026-10-22, this research)

`REQUIREMENTS.md`'s EXPOSED-02 wording and `ROADMAP.md`'s Phase 97 section both describe the failure as "the
dangling reference to `Op`'s nested `OpBoolean` **marker-interface type parameter**." This phrasing is
**measured to be imprecise**: `OpBoolean` has **zero type parameters** of its own (confirmed via
`kotlinx-metadata-jvm` read directly against the real class file: `interface Op$OpBoolean` declares no
`typeParameters`, and its JVM signature is the bare, non-generic `Lorg/jetbrains/exposed/v1/core/
Op$OpBoolean;`). The actual mechanism is a **visibility-based silent exclusion** of the whole `OpBoolean`
declaration (see Root Cause 2 below), not a type-parameter-shaped TASTY encoding bug. The planner should use
this corrected framing; the dotty error text's own "OpBoolean/T" fragment is dotty's own unpickler
disambiguation-suffix rendering for a failed member lookup inside `Op`'s companion object (`Op$`) — it is not
evidence that Kettle wrote a generic/applied reference. No byte-level TASTY decoding was needed to find the
root cause once the real `KModule` extraction was inspected directly; this is recorded so a future reader
does not re-chase the "type parameter" framing.

## Root Cause 1: `Table`/`UuidVersion` (EXPOSED-01)

### Measured failure (carried over from Phase 90, re-confirmed in this session)

Against the real, unmodified `exposed-core-1.6.0.jar` (sha256-identified Maven Central artifact, resolved via
the `exposedCoreProbe` Gradle configuration in `kettle-testkit/build.gradle.kts:969-970,1103-1104`), declaring
ANY Scala subclass of the real derived `Table` — `object X extends Table("users")`, or a bare `class`
subclass — fails to compile under Scala 3.9.0 `-Werror` with:

```
Cannot resolve reference to type (org.jetbrains.exposed.v1.core.Table : org.jetbrains.exposed.v1.core.Table.type).UuidVersion.
The classfile defining the type might be missing from the classpath
or the self type of (org.jetbrains.exposed.v1.core.Table : org.jetbrains.exposed.v1.core.Table.type) might not contain all transitive dependencies.
```

Pinned as a tripwire test: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
ExposedCoreRealLibraryConsumerProofTest.kt`'s `` `a Scala object extending the real Table does not compile -- pinned gap` `` and
`` `the real plus operator overload builds a PlusOp, but the Table subclass does not compile -- pinned gap` ``
(same root cause, both currently assert the compile FAILS with this exact text).

### Confirmed carrier declaration (new in this research — not in Phase 90's evidence)

Running Kettle's own production `DerivedJarAssembler.assemble(plainJar = exposed-core-1.6.0.jar, ...)` in
this session and reading the real derived `Table.tasty`'s own name table directly shows `UuidVersion` is
referenced **only** via one declaration: the real, public member function

```
public final org.jetbrains.exposed.v1.core.Column<kotlin.uuid.Uuid> autoGenerate(
    org.jetbrains.exposed.v1.core.Column<kotlin.uuid.Uuid>,
    org.jetbrains.exposed.v1.core.Table$UuidVersion
);
```

(confirmed independently via `javap -p` on the real jar's `Table.class`, and via a direct `KModule`
extraction: `Table.functions` contains three `autoGenerate` overloads, and the extracted `KValueParam` for
the middle one is `uuidVersion: org.jetbrains.exposed.v1.core.Table.UuidVersion`). This function, and ONLY
this function among the three `autoGenerate` overloads, carries the dangling reference. `UuidVersion` itself
never gets a `TypeDef` anywhere in the derived jar (correctly refused), yet `Table.tasty`'s signature for
`autoGenerate` still names it as a parameter type — this is the literal dangling reference dotc trips on the
moment it must complete `Table`'s own self-type for subclass-checking purposes (which requires resolving
every member's signature, including `autoGenerate`'s).

### Exact file:line citations

- **Where `UuidVersion` is refused (correctly, with a diagnostic):**
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:571-586` (inside
  `KClassDecl.mapTopLevelClass`) — the branch that refuses a nested `OBJECT`/`ENUM_CLASS` kind as
  `UnsupportedConstruct.NESTED_CLASS`, "a Kotlin enum class nested in a class body is not representable;
  only a nested (non-inner) class/interface is, via the outer's companion object."
- **Where the dangling reference leaks through (the actual bug):**
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1668-1671` (inside
  `KFunctionDecl.map`'s value-parameter mapping loop) calls
  `vp.type.refuseAndAbortIfUnrepresentable("function", fullName)` (defined at
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:2218-2229`), which in turn calls
  `Scala3TypeMapping.unrepresentableReason`/`unrepresentableConstruct`.
- **Why that check passes `UuidVersion` through:**
  `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:293-297` (inside
  `unrepresentableConstruct`) and the parallel branch at `kettle-mapper/src/main/kotlin/dev/kettle/mapper/
  Scala3TypeMapping.kt:342-345` (inside `unrepresentableReason`):
  ```kotlin
  // An ORDINARY dotted nested-class reference (`Either.Left`) is representable via ownerQualified;
  // only a dot chain with a non-identifier segment stays refused.
  ref.simpleName.contains('.') && !isPlainDotChain(ref.simpleName) -> {
      UnsupportedConstruct.NESTED_TYPE_REFERENCE
  }
  ```
  `"Table.UuidVersion"` has two clean identifier segments (`isPlainDotChain` returns true), so this branch
  does NOT fire, and no other branch in `unrepresentableConstruct`/`unrepresentableReason` ever consults
  the `NESTED_CLASS` structural refusal recorded elsewhere. `KTypeRef` carries no field describing the
  declaration KIND (`CLASS`/`INTERFACE` vs `ENUM_CLASS`/`OBJECT`) of the classifier it points at, so this
  shape-only check cannot currently distinguish "a representable nested class" from "a structurally-refused
  nested enum/object" — that is the actual gap.

### Confirmed-clean: this is NOT a self-type-emission bug

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`'s `pickleClass` (an
ordinary, non-module class — `Table`'s own shape) writes **no `SELFDEF` node at all** (confirmed by reading
the function, lines 103-153); only `moduleClass` (the companion/object shape, lines 759-819) writes a
`SELFDEF`. The "self type of Table.type" wording in dotc's own error is dotc's own internal terminology for
completing the synthetic Java/Kotlin static-member companion it builds when a Scala caller selects a nested
type off a plain class — it is not something Kettle explicitly emits or could "fix" by omitting a self-type
node. The fix belongs entirely on the production side (stop emitting the dangling reference), not the
emission-mechanics side.

## Root Cause 2: `Op`/`OpBoolean`/`ComparisonOp` (EXPOSED-02)

### Measured failure (carried over from Phase 90, re-confirmed in this session)

Upcasting a real `Op<Boolean>` result (`Users.id eq 5`) to `ComparisonOp` fails to compile under Scala 3.9.0
`-Werror` with:

```
Bad symbolic reference. A signature in .../exposed-core-derived.jar(org/jetbrains/exposed/v1/core/ComparisonOp.tasty)
refers to OpBoolean/T in object org.jetbrains.exposed.v1.core.Op which is not available.
```

Pinned as a tripwire test in the same file:
`` `the real top-level eq builds an EqOp, but upcasting to ComparisonOp does not compile -- pinned gap` ``.

### Confirmed root cause (new in this research)

Extracting the real `KModule` for exposed-core (via `MetadataModuleExtractor.extractFrom`, Kettle's own
production entry point, run directly in this session) and reading `Op`'s own `KClassDecl.nested` list shows:

```
nested: org.jetbrains.exposed.v1.core.Companion  kind=OBJECT    visibility=PUBLIC   isCompanion=true
nested: org.jetbrains.exposed.v1.core.OpBoolean  kind=INTERFACE visibility=INTERNAL isCompanion=false
nested: org.jetbrains.exposed.v1.core.TRUE       kind=OBJECT    visibility=PUBLIC   superInterfaces=[Op.OpBoolean]
nested: org.jetbrains.exposed.v1.core.FALSE      kind=OBJECT    visibility=PUBLIC   superInterfaces=[Op.OpBoolean]
nested: org.jetbrains.exposed.v1.core.NULL       kind=OBJECT    visibility=INTERNAL
```

`OpBoolean` is declared `internal` in exposed-core's own Kotlin source (`KVisibility.INTERNAL`), while its
real compiled JVM bytecode is `public interface org.jetbrains.exposed.v1.core.Op$OpBoolean` with zero
members and zero type parameters (confirmed via `javap -p`: Kotlin's `internal` visibility has no JVM-level
representation for a TYPE itself — only MEMBER names get the module-scoped mangling that actually enforces
`internal`; the class file itself is always emitted `public` so other JVM languages/modules can still link
against it structurally, e.g. by implementing it). `ComparisonOp` is a PUBLIC class that implements this
nested interface (confirmed via `javap`: `class ComparisonOp extends Op<Boolean> implements
ComplexExpression, Op$OpBoolean`), so `Op.OpBoolean`'s real bytecode shape is unavoidably part of
`ComparisonOp`'s own public ABI, regardless of its Kotlin-source-level `internal` modifier.

Confirmed directly by running the real derivation and reading the derived jar's own `.tasty` files:
- `Op.tasty`'s complete name table (dumped in full, not merely grepped) contains **no occurrence of
  "OpBoolean" at all** — `OpBoolean` never gets emitted anywhere in the companion `Op$`'s own TASTY structure.
- `ComparisonOp.tasty`'s name table DOES contain "OpBoolean" — it is written as one of `ComparisonOp`'s
  trait parents.
- The real derivation's `mapperUnsupported`/`skipped`/`frontEndDiagnostics` lists (76 + 25 + 22 entries,
  confirmed exhaustively) contain **zero** mentions of `OpBoolean` anywhere — unlike `UuidVersion`, this
  declaration is not refused WITH a diagnostic; it is excluded from candidacy before any refusal/mapping
  logic ever sees it.

### Exact file:line citation

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:518-521`, inside
`KClassDecl.mapTopLevelClass`'s `CLASS, INTERFACE ->` branch:

```kotlin
val nestedDecls = nested
    .asSequence()
    .filterNot { it.isCompanion }
    .filter { it.visibility == KVisibility.PUBLIC }   // <-- line 521: silently drops OpBoolean
```

This filter runs BEFORE the refusal pass below it (lines 540-586) ever executes, and before `mapClassDef`
is ever called on `OpBoolean` — there is no `refuse()` call anywhere in this function for a
visibility-excluded `CLASS`/`INTERFACE` kind nested declaration (only `isInner` exclusions and
`OBJECT`/`ENUM_CLASS` kind exclusions are recorded with a diagnostic; a plain `INTERFACE`/`CLASS` excluded
purely by visibility is dropped with zero trace). Separately, `ComparisonOp`'s own superinterface mapping
(`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1004-1007`) maps
`superInterfaces.map { ref -> ref.refuseAndAbortIfUnrepresentable("class", fullName); ref.toScala3() }` —
this check (the SAME `Scala3TypeMapping.unrepresentableReason` gate as Root Cause 1) also does not know that
`Op.OpBoolean`'s own declaration never got emitted, so it passes `OpBoolean` through as a representable
reference.

### Why `mapClassDef(OpBoolean)` would succeed if it were ever called

Confirmed by reading `mapClassDef` (`KotlinToScala3Mapper.kt:962-1051`): for a trait with zero own type
parameters, no superclass, no declared superinterfaces of its own, zero functions, and zero properties
(exactly `OpBoolean`'s shape, confirmed via the `KModule` extraction above: `functions=0 properties=0
superInterfaces=[]`), every branch in `mapClassDef` either no-ops or produces an empty collection — no
`refuse`/`refuseAndAbort` call would ever fire. If `OpBoolean` were not filtered out at line 521, it would
map cleanly to an empty `Scala3ClassDef` (an empty trait, `extends Object`) and get attached to `Op`'s
companion (`Op$`) via the existing `nestedClasses`/`moduleClass` nested-pickling machinery
(`Scala3TreePickler.kt:776-785`) — the SAME machinery Arrow's `Either.Left` already uses, frozen by
`ArrowShapeGroundTruthTest`. No new TASTY-emission mechanism is needed for this fix; only the upstream
visibility filter needs to change.

## Shared mechanism or two independent fixes? — Explicit, measured answer

**Two independent fixes.** This is not a guess; it follows directly from the two confirmed root causes
above, which fire in different code paths under different conditions:

| | UuidVersion (EXPOSED-01) | OpBoolean (EXPOSED-02) |
|---|---|---|
| Is the nested declaration itself refused? | YES — `NESTED_CLASS`, with a diagnostic (line 571-586) | NO — never reaches the refusal pass at all; silently excluded by a visibility filter (line 521) |
| Why is the reference to it still emitted? | A DIFFERENT declaration (`Table.autoGenerate`'s parameter type) passes the generic dotted-reference representability check (`Scala3TypeMapping.kt:293-297/342-345`) | `ComparisonOp`'s OWN superinterface-reference mapping (`KotlinToScala3Mapper.kt:1004-1007`) passes the SAME generic check — but the type it references was never attempted at all, let alone refused |
| What is `UuidVersion`/`OpBoolean`'s own kind? | `ENUM_CLASS` (JVM enum) | `INTERFACE` (plain trait, zero members) |
| Fix location | `Scala3TypeMapping.kt` (teach the representability gate about structurally-refused nested types) | `KotlinToScala3Mapper.kt:521` (stop excluding internal-visibility nested classes/interfaces from mapping) |
| Shares a single new mechanism with the other? | No — this is "a reference exists to a type that WAS refused" | No — this is "a reference exists to a type that was never even considered for mapping" |

The project's own framing in `ROADMAP.md` ("both are shaped identically — a derived TASTY signature
dangling-references a nested type that Kettle's own representability check already refused elsewhere") is
only half right for EXPOSED-01 and does not hold at all for EXPOSED-02: `OpBoolean` was never run through
"Kettle's own representability check" in the first place. The two fixes touch different functions in
different ways and can be implemented, tested, and landed independently (and in parallel, in separate
worktrees, if the planner chooses — their `files_modified` sets do not overlap: Root Cause 1's fix touches
`Scala3TypeMapping.kt` [+ possibly a small threading change in `KotlinToScala3Mapper.kt`'s `KFunctionDecl.map`
/`KPropertyDecl.map` call sites]; Root Cause 2's fix touches only the `nestedDecls` filter at line 521 and,
if needed, a companion check that an admitted internal nested class's OWN members still filter correctly —
already true today, confirmed by `mapClassDef`'s existing per-member visibility filters at lines 1040-1051).

## Concrete Fix Mechanism Proposals

### Fix 1 (EXPOSED-01): make the type-reference representability gate aware of structural `NESTED_CLASS` refusals

**Problem:** `Scala3TypeMapping.unrepresentableConstruct`/`unrepresentableReason` validate a dotted nested
reference by SHAPE only (clean identifier segments = representable), with no way to know the referenced
classifier's own declaration KIND or refusal status.

**Proposed mechanism** (planner's call on exact shape; both are consistent with
`kettle-derivation-model-rules`' "Model fields: additive only" discipline):

- **Option A (preferred — narrowest, most targeted):** Build a `Set<String>` of refused nested-type full
  names (e.g. `"org.jetbrains.exposed.v1.core.Table.UuidVersion"`) as a SIDE EFFECT of the existing
  `NESTED_CLASS` refusal loop at `KotlinToScala3Mapper.kt:571-586` (this loop already knows exactly which
  nested enum/object declarations it just refused, for which outer class). Store it as instance state on
  `KotlinToScala3Mapper` (which already owns `unsupported`, a mutable list, and the `refuse`/`refuseAndAbort`
  methods — there is existing precedent for mapper-instance-level state). Thread it into a new overload of
  `refuseAndAbortIfUnrepresentable` (or a new check alongside it) at every call site that maps a parameter/
  return/property type (`KFunctionDecl.map` lines 1605, 1624, 1671; `KPropertyDecl.map` line 2046) so a type
  reference whose `dottedName` matches a refused nested name also refuses the REFERENCING declaration (the
  whole `autoGenerate(Column<Uuid>, UuidVersion)` overload gets skipped — the other two `autoGenerate`
  overloads, which don't reference `UuidVersion`, must stay unaffected — this is the regression fixture's
  core assertion).
  - **Ordering constraint:** the `NESTED_CLASS` refusal pass (which populates this registry) runs as part of
    `mapTopLevelClass` for `Table`. The registry must be populated BEFORE `Table.autoGenerate` itself is
    mapped — confirm the actual execution order in `mapClassDef`'s `methods = functions...map { it.map(...) }`
    (line 1040) relative to where `Table`'s own `nestedDecls`/refusal computation happens (lines 503-586,
    which run inside `mapTopLevelClass`, the CALLER of `mapClassDef` at line 624) — `mapTopLevelClass`
    computes nested-refusals BEFORE calling `mapClassDef(pkg, childIsEmittable)` at line 624, so ordering is
    already correct for a same-class case. Cross-class references (a type refused while mapping class A,
    referenced from class B mapped later in the same module) need the registry to persist across the WHOLE
    module mapping pass, not just one class — confirm this against `KModule.map()`'s own file/class
    iteration order before relying on it.
- **Option B (more general, more invasive):** Add a nullable `classifierKind: KDeclKind?` field to
  `KTypeRef` (additive, default `null`), populated by the metadata/IR extractor whenever it resolves a
  classifier it already knows the declaration kind of. Then `unrepresentableConstruct`/`unrepresentableReason`
  add a direct branch: a dotted nested reference whose `classifierKind` is `ENUM_CLASS` or `OBJECT` (and
  whose owner is a class, not a companion) is unrepresentable, mirroring the EXACT same predicate
  `KotlinToScala3Mapper.kt:567-574` already uses structurally. This is more general (works even for a
  classifier referenced from a DIFFERENT module/file than the one that would refuse it) but requires
  threading a new field through the metadata-frontend's `classifierRef` (`MetadataTypeMapper.kt:246-281`)
  and the IR extraction path too — a larger surface than Option A for this specific, narrowly-scoped bug.

**Recommendation:** Option A is sufficient for exposed-core's own measured shape (same-class, same-module
reference) and is the narrower, lower-risk change consistent with "narrowest genuine root-cause boundary."
Record Option B as a Scope Decision if the Wave-0 generality probe (below) finds a cross-class/cross-file
case Option A cannot reach.

### Fix 2 (EXPOSED-02): stop excluding internal-visibility nested `CLASS`/`INTERFACE` from mapping

**Proposed mechanism:** At `KotlinToScala3Mapper.kt:518-521`, narrow the visibility filter so it still
excludes `OBJECT`/`ENUM_CLASS` kind internal nested declarations (unaffected — those hit the separate
structural `NESTED_CLASS` refusal regardless of visibility) but ADMITS an internal-visibility `CLASS`/
`INTERFACE` into `nestedDecls` the same way a public one is admitted:

```kotlin
val nestedDecls = nested
    .asSequence()
    .filterNot { it.isCompanion }
    .filter {
        it.visibility == KVisibility.PUBLIC ||
            (it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE)
    }
```

(Exact boolean shape is the planner's/executor's call — the measured constraint is: a nested `CLASS`/
`INTERFACE` must be admitted regardless of its own Kotlin-level visibility; a nested `OBJECT`/`ENUM_CLASS`
should keep today's behavior unchanged, since that is an orthogonal, already-correctly-handled refusal.)

Once admitted, `OpBoolean` flows through the EXISTING `mapClassDef`/nested-companion-pickling path with no
further change needed (confirmed above: every branch in `mapClassDef` for `OpBoolean`'s own zero-member
shape is a no-op). `mapClassDef`'s own MEMBER-level visibility filters (`functions.filter { it.visibility ==
KVisibility.PUBLIC }` at line 1042, and the equivalent for `properties`) are UNCHANGED by this fix and
already correctly keep any genuinely-internal MEMBER of a newly-admitted internal class out of the emitted
surface — so an internal nested class with internal members does not leak those members, only its own
(already fully public-at-JVM-level) type declaration.

**Regression/negative-control requirement:** `Op`'s OWN sibling nested declaration `NULL` (`kind=OBJECT,
visibility=INTERNAL`) must be measured to confirm it STAYS excluded after this fix (it is `OBJECT` kind, so
the proposed narrowed filter above should not admit it — pin this as an explicit negative-control assertion,
not an assumption).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Nested-class/companion TASTY emission for a newly-admitted `OpBoolean` | A new TASTY node-writing path for "internal nested interface" | The EXISTING `nestedClasses`/`moduleClass` nested-pickling machinery (`Scala3TreePickler.kt:776-785`), already frozen/proven by `ArrowShapeGroundTruthTest` for `Either.Left` | `OpBoolean`'s shape (zero members, zero type params, owner is a companion-hosting class) is IDENTICAL in every representability-relevant way to an ordinary public nested class/interface already supported since v1.0 — the only thing blocking it is the visibility filter, not any emission gap |
| Detecting "does this type reference point at a refused declaration" | A general cross-module symbol-resolution pass | A scoped `Set<String>` built as a side effect of the existing per-class `NESTED_CLASS` refusal loop (Fix 1, Option A) | The measured shape only needs same-module, same-mapping-pass visibility; a general resolver is unproven scope expansion for a two-case fix |

## Common Pitfalls

### Pitfall 1: Trusting the ROADMAP's "marker-interface type parameter" framing for `OpBoolean`
**What goes wrong:** Chasing a TASTY-byte-level "applied type with a bogus type argument T" bug that does
not exist — `OpBoolean` has zero type parameters in both Kotlin metadata and real bytecode.
**Why it happens:** dotc's own error text ("refers to OpBoolean/T...") looks like a type-parameter
disambiguator but is dotty's own unpickler-failure rendering, unrelated to Kettle's emission.
**How to avoid:** Trust the `KModule` extraction (`visibility=INTERNAL`) and the real bytecode (`javap`),
confirmed in this research, over the ROADMAP's prose.
**Warning signs:** Any plan task that proposes changing `Scala3TreePickler.kt`'s applied-type-argument
writing code for this bug is working from the disproven premise.

### Pitfall 2: Fixing EXPOSED-01's gate at the wrong layer
**What goes wrong:** Attempting to "stop writing a self-type" or otherwise change TASTY emission mechanics
for `Table`'s own class shape.
**Why it happens:** dotc's error literally says "self type of Table.type," which sounds emitter-shaped.
**How to avoid:** `pickleClass` (ordinary class shape) writes no self-type node at all — confirmed by
reading the emitter source. The fix is entirely upstream, in which declarations get mapped/refused, not in
how a class's own shape is pickled.

### Pitfall 3: Assuming the `autoGenerate` overload set is a one-off
**What goes wrong:** Hard-coding a refusal for the literal name `autoGenerate` instead of fixing the general
type-reference gate.
**Why it happens:** It is the only carrier found in exposed-core's own measured shape.
**How to avoid:** Fix 1 must be general (any parameter/return/property type referencing a structurally-
refused nested enum/object), proven by a bare synthetic regression fixture independent of exposed-core (per
`kettle-test-authoring`'s generality-probe discipline) — e.g. a small Kotlin fixture: `class Outer { enum
class E { A, B }; fun f(e: E): Int = 0 }`, asserting `f`'s whole declaration is refused (not silently mapped
with a dangling reference), alongside a sibling function on the same class that does NOT reference `E`,
which must stay mapped.

### Pitfall 4: Assuming Fix 2 widens scope to ALL internal declarations
**What goes wrong:** Removing the visibility filter entirely, accidentally exposing internal top-level
classes/functions (a much larger, unintended scope change) or internal MEMBERS of a newly-admitted class.
**Why it happens:** The fix target ("stop filtering internal nested classes/interfaces") sounds similar to a
broader "stop respecting `internal` visibility" change.
**How to avoid:** Scope the fix EXACTLY to the `nestedDecls` filter inside `mapTopLevelClass`'s
`CLASS, INTERFACE ->` branch, kind-restricted to `CLASS`/`INTERFACE` (not `OBJECT`/`ENUM_CLASS`, not
top-level declarations, not members). Pin `Op.NULL` (internal `OBJECT`) and any internal top-level/member
declaration elsewhere in the test suite as negative controls that must stay excluded.

## Code Examples

### Confirmed measured bytecode shapes (from real `javap -p` against `exposed-core-1.6.0.jar`)

```
// Op$OpBoolean.class — zero type parameters, zero members, JVM-public despite Kotlin `internal` source visibility
public interface org.jetbrains.exposed.v1.core.Op$OpBoolean
  flags: ACC_PUBLIC, ACC_INTERFACE, ACC_ABSTRACT
  interfaces: 0, fields: 0, methods: 0

// ComparisonOp.class's class-level generic Signature — OpBoolean referenced BARE, no type argument
Signature: Lorg/jetbrains/exposed/v1/core/Op<Ljava/lang/Boolean;>;Lorg/jetbrains/exposed/v1/core/ComplexExpression;Lorg/jetbrains/exposed/v1/core/Op$OpBoolean;

// Table.class — the carrier of the UuidVersion dangling reference
public final org.jetbrains.exposed.v1.core.Column<kotlin.uuid.Uuid> autoGenerate(
    org.jetbrains.exposed.v1.core.Column<kotlin.uuid.Uuid>,
    org.jetbrains.exposed.v1.core.Table$UuidVersion
);
```

### Confirmed extracted `KModule` shape (from `MetadataModuleExtractor.extractFrom`, run directly in this research session)

```
Op.nested:
  Companion  kind=OBJECT    visibility=PUBLIC   isCompanion=true  functions=2
  OpBoolean  kind=INTERFACE visibility=INTERNAL isCompanion=false functions=0 properties=0 superInterfaces=[]
  TRUE       kind=OBJECT    visibility=PUBLIC   superInterfaces=[Op.OpBoolean]
  FALSE      kind=OBJECT    visibility=PUBLIC   superInterfaces=[Op.OpBoolean]
  NULL       kind=OBJECT    visibility=INTERNAL

Table.autoGenerate overloads (functions filtered by name):
  autoGenerate()                                    -- 0 value params
  autoGenerate(uuidVersion: Table.UuidVersion)       -- THE carrier of the dangling reference
  autoGenerate()                                    -- 0 value params (a third overload, different receiver/column type)
```

### Confirmed derived `.tasty` name-table contents (from a real `DerivedJarAssembler.assemble` run against the real jar, this session)

```
Op.tasty strings: Kettle 0.1.0 (TASTY 28.3-0), ASTs, jetbrains, exposed, core, Nothing, scala, <init>,
  Expression, Unit, java, lang, Object, Companion, Function0, kotlin, functions, build, nullOp, KettlePadding
  -- NO "OpBoolean" anywhere.

ComparisonOp.tasty strings: ..., ComparisonOp, <init>, Boolean, scala, ComplexExpression, OpBoolean,
  expr1, Expression, expr2, opSign, String, ... -- "OpBoolean" referenced but never declared anywhere.

Table.tasty strings (relevant excerpt): ..., autoGenerate, autoGenerateKotlinUuid, uuidVersion, UuidVersion, ...
  -- "UuidVersion" referenced (as autoGenerate's parameter type) but never declared anywhere.
```

## Open Questions

1. **Does Fix 1's registry need to persist across the whole module, or just within one class's own mapping?**
   - What we know: exposed-core's own measured shape is same-class (the refused `UuidVersion` and its
     carrier `autoGenerate` are both declared inside `Table` itself).
   - What's unclear: whether some OTHER real-or-synthetic shape needs a cross-class registry (type A refused
     while mapping class X, referenced from class Y mapped later in the same module).
   - Recommendation: implement Option A scoped to "within one class's own `mapTopLevelClass` call" first
     (matches the measured shape exactly); if the Wave-0 synthetic generality probe (a cross-class variant)
     fails, widen the registry's lifetime to the whole module-mapping pass before landing the fix.

2. **Is there a third, as-yet-unmeasured nested-internal-interface case in exposed-core itself that Fix 2 would also touch?**
   - What we know: `Op.nested` has exactly one `INTERFACE`-kind entry (`OpBoolean`); every other non-companion
     nested declaration in both `Op` and `Table` is `OBJECT`/`ENUM_CLASS` kind (unaffected by Fix 2).
   - What's unclear: whether some other class in exposed-core (not exercised by this phase's own smoke tests)
     has a similar internal-interface-implemented-by-a-public-class shape.
   - Recommendation: out of scope for this phase's literal requirement (EXPOSED-02 names only the
     `ComparisonOp`/`OpBoolean` pair); if the closing plan's fresh full-suite gate surfaces a new real-library
     occurrence elsewhere, record it as a disclosed generality finding in `docs/FEATURE_PARITY.md`, not a
     silent scope expansion.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; kctfork in-process kotlinc for synthetic mapper/metadata-frontend fixtures; `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the exposed-core real-library proof |
| Config file | None dedicated; `configureKettlePluginTest()` in `kettle-compiler-plugin/build.gradle.kts:293`; the `exposedCoreProbe` configuration in `kettle-testkit/build.gradle.kts:969-970,1103-1104` |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*" --tests "*NestedClass*" --rerun` (Fix 1) / `./gradlew :kettle-mapper:test --tests "*NestedClass*" --tests "*Visibility*" --rerun` (Fix 2) / `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` (both, real-jar proof) |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| Estimated runtime | Quick commands: a few minutes each. Full suite: comparable to Phase 95/96's measured ~15 minutes (no coroutines/suspend-ABI surface touched by this phase's fix, so `:kettle-coroutines-runtime:test`/`:kettle-gradle-plugin:test` are not expected to be newly affected, but the closing plan's own blanket gate should still include them per standing convention). |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EXPOSED-01 | A same-class synthetic fixture (public enum nested in a class body, referenced by one sibling member function's parameter) is refused WHOLE (the referencing function), while an unrelated sibling function without the reference still maps | unit | `./gradlew :kettle-mapper:test --tests "*NestedClassReferenceRefusal*" -x` | ❌ Wave 0 — new test class in `kettle-mapper/src/test` |
| EXPOSED-01 | `Table.autoGenerate`'s `UuidVersion`-taking overload is in `mapperUnsupported` after the fix; the other two `autoGenerate` overloads still map | integration | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists (flip the pinned-gap test to a value assertion per `kettle-test-authoring`) |
| EXPOSED-01 | A real `object X extends Table("users")` with column declarations and `eq`/`+` DSL calls compiles under `-Werror` and executes correctly on a real JVM | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists (restore the 3 value assertions the pinned-gap test's KDoc names) |
| EXPOSED-02 | A synthetic fixture (internal nested interface implemented by a public sibling class) maps cleanly with no diagnostic, and the public class's member referencing it compiles | unit | `./gradlew :kettle-mapper:test --tests "*InternalNestedInterface*" -x` | ❌ Wave 0 — new test class in `kettle-mapper/src/test` |
| EXPOSED-02 | `Op`'s internal `NULL` (`OBJECT` kind) stays excluded after Fix 2 (negative control) | unit | `./gradlew :kettle-mapper:test --tests "*InternalNestedInterface*" -x` | ❌ Wave 0 — same new test class, additional case |
| EXPOSED-02 | Upcasting a real `Op<Boolean>` to `ComparisonOp` compiles under `-Werror`; `expr1`/`expr2`/`opSign` read correctly on a real JVM | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` | ✅ exists (restore the 3 value assertions the pinned-gap test's KDoc names) |
| EXPOSED-01 + EXPOSED-02 | Both call shapes together in the same compile unit, both Scala matrix legs, zero interaction regression | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*ExposedCoreRealLibraryConsumerProofTest*" --rerun` (single leg; `kettleScalaLtsVersion`==`kettleScalaLatestVersion`==3.9.0, confirmed in `gradle.properties:19-20`) | ✅ exists (the `the real jar derives and none of the DSL smoke call sites is skipped or refused` test already exercises every call site in one combined compile) |

### Sampling Rate

- **Per task commit:** the quick run command for the fix the task touches.
- **Per wave merge:** both quick commands, plus `:kettle-mapper:test` in full.
- **Phase gate:** the full suite command above, fresh/cache-cleared (`~/.kettle/consumer-cache` cleared
  before the gate, per standing convention — Root Cause 2's fix in particular changes what the mapper
  produces for `Op`, so a stale cached derived jar would mask a RED→GREEN flip), green before
  `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] A new `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (exact name is the planner's call,
  e.g. `NestedTypeReferenceRefusalAcceptanceTest.kt`) covering Fix 1's RED-first contract: a same-class
  synthetic fixture with a refused nested enum referenced by one sibling function's parameter, asserting
  the whole referencing function is refused while an unrelated sibling function stays mapped.
- [ ] A new `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` test class (e.g.
  `InternalNestedInterfaceAcceptanceTest.kt`) covering Fix 2's RED-first contract: an internal nested
  interface implemented by a public sibling class maps cleanly (positive case), while an internal nested
  `object` stays excluded (negative control, mirroring `Op.NULL`).
- [ ] `ExposedCoreRealLibraryConsumerProofTest.kt`'s two pinned-gap tests (`` `a Scala object extending the
  real Table does not compile -- pinned gap` ``, `` `the real top-level eq builds an EqOp, but upcasting to
  ComparisonOp does not compile -- pinned gap` ``) and the one shared-gap test (`` `the real plus operator
  overload builds a PlusOp, but the Table subclass does not compile -- pinned gap` ``) need to be flipped
  from tripwire assertions to the real value assertions their own KDoc already names, once both fixes land
  — this is a plan-time edit to an EXISTING file, not a new file.

## Scope Guards

This phase must NOT touch:

- **The 5 pre-existing untracked phase directories** left by earlier phases: `.planning/phases/
  38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
  `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
  `57-ergonomics-ground-truth-spikes-verdicts/`. Never stage them; never run `git add -A`/`git add .`.
- **Any other real-library proof test** besides `ExposedCoreRealLibraryConsumerProofTest.kt` — in
  particular, do not touch `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (Phases 95/96),
  `KoinCoreRealLibraryConsumerProofTest.kt`/`MoshiKotlinRealLibraryConsumerProofTest.kt`/
  `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`/`KotlinLoggingRealLibraryConsumerProofTest.kt`/
  `KotlinxHtmlRealLibraryConsumerProofTest.kt` (Phases 98-102, not yet planned).
- **Other phases' `docs/FEATURE_PARITY.md` entries** — only the exposed-core `Table`/`UuidVersion` and
  `ComparisonOp`/`OpBoolean` rows (and any directly-adjacent exposed-core residual this phase's own closing
  plan measures, per the Open Questions above) are in scope for disclosure edits.
- **The already-tracked, unrelated exposed-core gaps** this phase's own measured derivation report
  surfaced but which are explicitly OUT of EXPOSED-01/EXPOSED-02's literal wording — see Scope Decisions
  below.
- **`REIFIED_TYPE_PARAMETER`/`BOUNDS-02` residuals** already present in exposed-core's own `mapperUnsupported`
  list (e.g. `Table.enumeration`'s reified type parameter, `OpBuilder.rem`/`mod`'s multi-bound erasure
  mismatch) — these are pre-existing, already-categorized, out-of-this-milestone's-scope-note items (see
  `REQUIREMENTS.md`'s Out of Scope table), not new findings this phase introduces.

## Scope Decisions (measured, not silently expanded)

The real derivation run performed in this research surfaced several OTHER exposed-core gaps, already visible
in Phase 90's own evidence file and NOT part of EXPOSED-01/EXPOSED-02's literal wording. Named explicitly so
the planner does not silently fold them in:

1. **`ForUpdateOption`'s sealed hierarchy with unemittable nested children** (`vendors/ForUpdateOption.kt`,
   already tagged `SEALED-01` in the derivation report) — a DIFFERENT "nested type inside a class body"
   shape (sealed subclasses of an enum-like hierarchy), unrelated to either `Table`/`UuidVersion` or
   `Op`/`OpBoolean`. Not touched by this phase.
2. **The delegated-property DSL** (`var name by Users.name`, requiring `exposed-dao`/a live transaction) —
   already recorded as an explicit, locked-scope-note exclusion in Phase 90's own evidence
   (`90-EVIDENCE-exposed-core.md`'s "Scope note: delegated-property DSL"). Still out of scope; this phase's
   own success criteria (SC1-SC3 in `ROADMAP.md`) do not require it.
3. **Other `nested` `OBJECT`/`ENUM_CLASS` kind declarations on `Table`/`Op`/`vendors.ForUpdateOption`/`H2`**
   (`TableEngine`, `Dual`, `CharsetOption`, `TRUE`, `FALSE`, `MySQL`, `MariaDB`, `PostgreSQL`, `Oracle`,
   `H2MajorVersion`, `H2CompatibilityMode`, etc.) — all already correctly refused as `NESTED_CLASS` with a
   diagnostic (the same v1 representability limit `UuidVersion` hits). None of them is referenced by any
   OTHER public member's signature the way `UuidVersion` is by `autoGenerate` (confirmed: `Table.tasty`'s
   full name-table dump shows no other dangling nested-type name besides `UuidVersion`) — so Fix 1, even
   though general, has no OTHER live carrier to fix within this phase's own smoke-tested surface. If the
   closing plan's full derivation run finds a second carrier among these, record it as a generality
   confirmation (a positive finding), not new scope.

## Sources

### Primary (HIGH confidence — direct measurement in this research session)

- Real `exposed-core-1.6.0.jar` (Maven Central, resolved via `kettle-testkit`'s `exposedCoreProbe`
  configuration) — `javap -p -v` against `Table.class`, `Table$UuidVersion.class`, `Op.class`,
  `Op$OpBoolean.class`, `ComparisonOp.class`.
- `kotlinx-metadata-jvm:2.4.0` (the exact version `kettle-metadata-frontend` depends on, per
  `gradle/libs.versions.toml`'s `kotlinMetadataJvm` alias) read directly against the real classfiles'
  `@kotlin.Metadata` annotations — confirmed `OpBoolean`'s zero type parameters, zero supertype arguments,
  null `outerType`.
- Kettle's own production `dev.kettle.consumer.DerivedJarAssembler.assemble(...)` and
  `dev.kettle.metadata.MetadataModuleExtractor.extractFrom(...)`, invoked directly against the real jar in
  this session (using the project's own already-built module jars under each `build/libs/`, unmodified) —
  confirmed `Op.nested`'s visibility list, `Table.autoGenerate`'s three overloads, and the derived `.tasty`
  files' own name-table contents.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (read in full around lines
  500-651, 962-1051, 1538-1690, 2200-2230).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (read in full around lines 240-350).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (read in full around
  lines 100-350, 700-820, 1200-1360).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` and `UnsupportedFeature.kt`.
- `.planning/phases/90-sweep-wave-1-json-reflective-construction/90-EVIDENCE-exposed-core.md` and
  `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ExposedCoreRealLibraryConsumerProofTest.kt`
  (the prior measured evidence this research started from and re-confirmed).
- `gradle.properties:19-20` (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`).

### Secondary (MEDIUM confidence)

- None — every claim in this document was verified against primary sources in this session; no claim rests
  on an un-reconfirmed carry-over from Phase 90 alone.

### Tertiary (LOW confidence)

- None.

## Metadata

**Confidence breakdown:**
- Root cause 1 (UuidVersion): HIGH — confirmed via real derivation + real bytecode + source reading; exact
  carrier declaration (`autoGenerate`) identified, not merely hypothesized.
- Root cause 2 (OpBoolean): HIGH — confirmed via real `KModule` extraction showing `KVisibility.INTERNAL`,
  real bytecode showing JVM-public, and a full-string dump of the real derived `Op.tasty` showing zero trace
  of `OpBoolean` anywhere; the ROADMAP/REQUIREMENTS "type parameter" premise is explicitly corrected.
- Shared-vs-separate mechanism: HIGH — decided by the two confirmed root causes being structurally distinct
  (refused-with-diagnostic-but-still-referenced vs. never-attempted-at-all), not by assumption.
- Fix mechanism specificity: MEDIUM-HIGH — exact file:line targets are confirmed; the precise shape of the
  new registry (Fix 1, Option A vs B) and the exact boolean predicate (Fix 2) are left as planner/executor
  implementation choices, consistent with research providing the "where" and "why," not writing the diff.

**Research date:** 2026-10-22
**Valid until:** Should remain valid until the next `exposed-core` version bump (library-specific, not
engine-wide) or any future change to `KotlinToScala3Mapper.kt`'s nested-declaration handling / visibility
filtering (`VARARG`/`BOUNDS`-class engine work elsewhere does not invalidate this).

## RESEARCH COMPLETE
