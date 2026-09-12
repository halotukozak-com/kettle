# Phase 32: RequestBody Fidelity — ByteArray Overloads & Abstract/Concrete Flags - Research

**Researched:** 2026-09-10
**Domain:** Kettle's own consumer-side derivation pipeline (`kettle-mapper` type mapping, `kettle-model`
Scala-side tree shape, `kettle-tasty-emitter` TASTY pickling) vs. real dotc 3.3.8/3.8.4 unpickler semantics
**Confidence:** HIGH — both root causes are backed by real dotc source (`TreeUnpickler.scala`,
`Flags.scala`), real `javap` output against the real `okhttp-jvm:5.5.0` jar, and REAL rung-3 experiments:
synthetic Kotlin fixtures compiled with real `kotlinc`, derived through Kettle's real, unmodified,
already-compiled production classes (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-metadata-frontend`/`kettle-consumer`, HEAD-fresh per `./gradlew ...:compileKotlin` UP-TO-DATE
checks), and round-tripped through real `scala3-compiler_3:3.3.8` (+ real `scala3-library_3:3.3.8`,
`scala-library:2.13.18`) — both compile-time (`dotty.tools.dotc.Main`) and real JVM execution
(`java -cp ...`). Two temporary, uncommitted `kettle-mapper`/`kettle-tasty-emitter` patches were applied,
measured, and `git checkout`-reverted (repo is clean; verify with `git status --short`) — this file is the
only artifact this research phase adds.

## Summary

BYTEARRAY-01/02 and ABSTRACT-01/02 are genuinely independent bugs (different root cause, different fix
module(s), different mechanism) that happen to share one real triggering shape — `okhttp3.RequestBody`'s
companion `create(...)` cluster (several `byte[]`-taking overloads) plus `RequestBody`'s own instance
methods (`contentLength()`/`isDuplex()`/`isOneShot()` open-with-body, `sha256()` final). Both are now fully
root-caused with real evidence and both fixes were empirically validated end-to-end (real scalac compile +
real JVM execution) via temporary, reverted patches.

**BYTEARRAY-01/02** is a ONE-FILE, ONE-MODULE fix: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/
Scala3TypeMapping.kt`'s `BUILTINS` table has no entry for any of Kotlin's 8 JVM-primitive-array types
(`kotlin.ByteArray`, `IntArray`, `LongArray`, `ShortArray`, `FloatArray`, `DoubleArray`, `CharArray`,
`BooleanArray`) — nor for generic `kotlin.Array<T>` (see Open Questions). `toScala3` falls through to the
generic "unknown class" path and emits a TYPEREF to a nonexistent `kotlin.ByteArray` class (dotc's own real
`.class`/`.tasty`-backed resolution has no such symbol — this is a pure Kotlin-compiler "magic" type, like
`kotlin.FunctionN` was before FIDELITY-07). The everything-else-in-the-pipeline needed for the CORRECT
target shape (`scala.Array[Byte]`) already exists and is already proven working (`Scala3TypeRef.array(...)`
in `kettle-model`, the `Array`-aware erasure in both `kettle-mapper/JvmErasure.kt` and
`kettle-tasty-emitter/classfile/JvmDescriptors.kt`, and `Scala3TreePickler.appliedType()`'s generic
`APPLIEDtpt` writer — all ALREADY exercised today by `EnumSynthesis.companionMembers`'s `values(): Array[T]`
member). The overload-poisoning mechanism is CONFIRMED to be **real dotc overload-resolution semantics, not
Kettle-side refusal**: Kettle emits every overload (poisoned or not) — dotc's own `TreeUnpickler` must
complete every alternative of a same-named overload group to do overload resolution, and one alternative's
unresolvable reference throws for the WHOLE group. Once every candidate resolves, the whole group works
with zero other change.

**ABSTRACT-01/02** is a THREE-MODULE fix (`kettle-model` + `kettle-mapper` + `kettle-tasty-emitter`) and is
**NOT** what Phase 30's incidental note suggested. `Scala3TreePickler.defDef`'s flags block only ever
writing `EXTENSION` (never `ABSTRACT`/`Deferred`) is a real gap but adding that write alone would be a
**no-op for the false-abstract direction** — real dotc's `TreeUnpickler.normalizeFlags` computes `Deferred`
from **rhs (body) absence**, not from the explicit flags byte, for any term member outside a narrow
`Param|ParamAccessor` exemption. Kettle's own `defDef`/`valDef` NEVER write a body tree for ANY method or
class-body property (a deliberate, project-wide "BODY-01" convention — bodies dispatch via runtime-backing
bytecode patches, never via the pickled TASTY tree) — so **every** Kettle-derived method/property looks
abstract to dotc's unpickler today, regardless of the never-written flag. `Scala3DefDef`/`Scala3ValDef`
(`kettle-model`) carry no `isAbstract` fact at all, even though `KFunctionDecl.isAbstract`/
`KPropertyDecl.isAbstract` (`kettle-model`'s OWN Kotlin-side intermediate) already capture it correctly at
BOTH extraction front-ends (`kettle-metadata-frontend/MetadataMemberExtractor.kt` — the real triggering
path — AND `kettle-compiler-plugin/IrModuleExtractor.kt`). `kettle-mapper` already READS `fn.isAbstract` (to
gate default-argument-overload synthesis) but never threads it into the `Scala3DefDef`/`Scala3ValDef` it
constructs. The empirically-validated fix: give `Scala3DefDef`/`Scala3ValDef` a new `isAbstract: Boolean`
field (`kettle-model`), populate it in `mapFunction`/`mapProperty` (`kettle-mapper`), and have
`defDef()`/`valDef()` (`kettle-tasty-emitter`) emit a minimal non-empty placeholder rhs term (a single
`UNITconst` byte, tag `2`) whenever `!isAbstract`, leaving genuinely-abstract members' rhs untouched (empty,
exactly as today) — confirmed with a real subclass of a real-Kotlin-shaped fixture going from "3 wrongly
unimplemented members" to a clean compile with zero errors and correct real-JVM execution. Kotlin `data
class`/case-class constructor accessors are NOT affected — they already use the TASTY `PARAM` tag (not
`VALDEF`), which is structurally exempt from this bug regardless of flags (`tag != PARAM` in dotc's own
`normalizeFlags`).

**Primary recommendation:** Fix BYTEARRAY-01/02 with a single new lookup table in
`Scala3TypeMapping.toScala3` (kettle-mapper only). Fix ABSTRACT-01/02 by threading `isAbstract` from
`KFunctionDecl`/`KPropertyDecl` through `Scala3DefDef`/`Scala3ValDef` (kettle-model) into `defDef()`/
`valDef()`'s body-presence decision (kettle-mapper + kettle-tasty-emitter) — a minimal non-empty placeholder
rhs for every non-abstract member, an untouched empty rhs for every genuinely-abstract one.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| BYTEARRAY-01 | A `kotlin.ByteArray`-typed parameter no longer produces an unresolvable `kotlin.type.ByteArray` reference, and a broken reference on one overload no longer poisons the whole overload group | § Bug 1 root cause + fix shape; § Bug 1 overload-poisoning mechanism (confirmed real-dotc semantics, not Kettle refusal) — both confirmed by a real, reverted `kettle-mapper` patch + real scalac 3.3.8 compile/execute |
| BYTEARRAY-02 | Real `okhttp-jvm`'s `RequestBody` companion (15 overloaded `create(...)` factories, 7 taking `byte[]`) resolves and is callable end-to-end | § Real Library Investigation (javap of real `RequestBody`/`RequestBody$Companion`); § Wave 0 Gaps (`RequestBodyConsumerProofTest`, reuses `okhttpProbe` verbatim per 32-CONTEXT.md) |
| ABSTRACT-01 | Concrete methods with real bodies, and `final` methods, are non-abstract in derived TASTY, matching real bytecode | § Bug 2 root cause (real dotc `TreeUnpickler.normalizeFlags` source); § Bug 2 fix shape (confirmed by a real, reverted `kettle-tasty-emitter` patch: a synthetic subclass went from "3 unimplemented members" to a clean compile + correct real-JVM execution) |
| ABSTRACT-02 | Real `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` (open, real bodies) and `.sha256()` (final) are non-abstract, matching real `javap` | § Real Library Investigation (javap confirms the exact REQUIREMENTS.md claim verbatim); § Wave 0 Gaps |
</phase_requirements>

<user_constraints>
## User Constraints (from 32-CONTEXT.md)

32-CONTEXT.md does not use the standard `## Decisions` / `## Claude's Discretion` / `## Deferred Ideas`
three-way split (no `/gsd:discuss-phase` run recorded for this phase); its own structure is copied verbatim
below under the closest-matching headings.

### Locked Decisions (from "Phase Boundary" + "Implementation Decisions")

- Ground truth: `project_kettle_engine_gaps_from_examples` memory + `examples/consumer-showcase/README.md`
  § "What this found" findings #3/#4 — two independently-diagnosed bugs sharing one real triggering shape
  (`okhttp3.RequestBody`'s overloaded `create(...)` cluster), combined into one phase per the milestone's
  own scoping decision.
- What Phase 32 owes — ROADMAP.md's 4 success criteria verbatim (reproduced in this file's Summary /
  requirements table; do not re-derive).
- Frozen boundary: `kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` are near-certain.
  `kettle-metadata-frontend/src/main` is IN SCOPE ONLY IF research shows the fact is missing at extraction
  time — **research shows it is NOT missing; `kettle-metadata-frontend/src/main` needs no change.**
  `kettle-model/src/main` "unlikely to need a change... but confirm rather than assume" — **research shows
  it DOES need a change** (a new `isAbstract` field on `Scala3DefDef`/`Scala3ValDef`; `KFunctionDecl`/
  `KPropertyDecl` already carry the fact and need no change). All 5 delivery-layer modules stay frozen.
- Two independent bugs, ONE combined phase (already locked). BYTEARRAY and ABSTRACT are unrelated in
  mechanism (confirmed by this research) but share the same real triggering shape.
- Investigation-first, no premature fix commitment — Wave 0 = real ground truth (this file discharges that
  for the planner; Wave 0 of the PLAN still needs its own committed, re-runnable fixtures/tests, not just
  this file's throwaway `/tmp` experiments).
- Regression fixture shape: BOTH a synthetic/minimal fixture AND the real `okhttp-jvm` end-to-end re-run —
  do not substitute one for the other.
- Where tests run: reuse `kettle-testkit`'s established consumer-proof pattern; reuse the existing
  `okhttpProbe` Gradle configuration verbatim (confirmed present and reusable as-is — see § Real Library
  Investigation); add a NEW sibling test file (`RequestBodyConsumerProofTest.kt`), do not touch
  `OkHttpConsumerProofTest.kt` (Phase 30's own closed regression guard).
- Dependency-scoped gate applies to this phase's closing plan (user decision 2026-09-09, ROADMAP.md/
  PROJECT.md § Constraints) — see § Validation Architecture for the exact rule text and how it applies given
  this phase touches `kettle-model` (which nearly every module reverse-depends on).

### Claude's Discretion (from "Specific Ideas")

- Start the ByteArray investigation with a real TASTY dump/comparison — done (§ Bug 1, name-table diff via
  raw byte inspection, `strings`-style).
- For the overload-poisoning mechanism: write a minimal two-overload fixture and confirm with real scalac
  whether the WHOLE name becomes uncallable — done, confirmed real dotc semantics (§ Bug 1).
- For ABSTRACT-01: check whether `kettle-metadata-frontend`'s extraction captures the abstract/body-presence
  fact per-method, or whether it's captured in `KFunctionDecl` and just never read by the emitter — done;
  it's captured correctly at extraction AND read by the mapper (for an unrelated purpose) but never threaded
  into the Scala-side model (§ Bug 2).
- Confirm whether extending `OkHttpConsumerProofTest` or adding `RequestBodyConsumerProofTest` is cleaner —
  **adding a sibling `RequestBodyConsumerProofTest.kt` is confirmed cleaner and is what 32-CONTEXT.md itself
  already leans toward**; keeps Phase 30's own closed regression guard untouched.

### Deferred Ideas (OUT OF SCOPE)

- MULTIFILE-01/02 (Phase 33), EXAMPLE-01 (Phase 34), SCALA39-01/02 (Phase 35) — not this phase.
- The A1 `APPLIEDtpt`/162 generics family (Phase 30 `Handshake`, Phase 31 `Lens`+`Wildcard`) — a v1.5
  candidate; unrelated to ByteArray/abstract-flags (confirmed by this research — genuinely different
  mechanism, different TASTY tag, different code path).
- `examples/consumer-showcase/` reverting to real okhttp-jvm — Phase 34's concern.
- Any delivery-layer change — out of v1.4's whole scope.
</user_constraints>

## Bug 1 — BYTEARRAY-01/02: Root Cause & Fix

### Exact root cause

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`'s `BUILTINS` map (lines 66-93) has NO
entry for any of Kotlin's 8 JVM-primitive-array types. `toScala3(ref)` (lines 333-359) falls through every
special case (type-parameter, dotted/nested, `kotlin.FunctionN`, nullable-primitive-box, `BUILTINS`) to the
generic tail:

```kotlin
return Scala3TypeRef(packageName = ref.packageName, simpleName = ref.simpleName, typeArguments = mappedArguments)
```

For a `kotlin.ByteArray` parameter, `ref.packageName == "kotlin"`, `ref.simpleName == "ByteArray"` — this
literally pickles as `TYPEREF ByteArray -> TERMREFpkg kotlin`, a reference to a class that has **no physical
`.class` file on any real classpath** (confirmed: `kettle-metadata-frontend/src/main/kotlin/dev/kettle/
metadata/MetadataTypeMapper.kt`'s `KOTLIN_BUILTIN_CLASSIFIERS` set, lines 39-58, already lists
`kotlin/ByteArray`, `kotlin/IntArray`, `kotlin/LongArray`, `kotlin/ShortArray`, `kotlin/FloatArray`,
`kotlin/DoubleArray`, `kotlin/CharArray`, `kotlin/BooleanArray` — and `kotlin/Array` — as "known unbacked
builtins", exactly the same class of "Kotlin-compiler-magic, no `.class` file" type
`isKotlinFunctionType`'s KDoc already documents for `kotlin.FunctionN` pre-FIDELITY-07). This is the SAME
bug SHAPE FIDELITY-07 already fixed for `kotlin.FunctionN` — a missing rename/re-target in
`Scala3TypeMapping`, not a metadata-extraction defect (extraction already correctly reports
`packageName="kotlin", simpleName="ByteArray"`, which is the exact input the mapper needs).

**Extraction-layer confirmation (both paths, no change needed):**
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:180-181` — for a
  known-unbacked builtin, `index.resolve(...)` is skipped and no diagnostic fires; the returned `KTypeRef`
  carries the correct `packageName`/`simpleName` from the raw metadata `ClassName` alone.
- (Compiler-plugin path, not this phase's trigger but checked for completeness) `kettle-compiler-plugin/
  src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` reads the same shape via IR `ClassId`.

**Real measured evidence (rung-3, reverted, `git status --short` clean):**

1. Built a minimal Kotlin fixture (`testlib.RequestBodyLike`, mirroring `RequestBody.create`'s real shape —
   an `open class` with a companion `create(String)` / `create(ByteArray)` / `create(IntArray)` cluster),
   compiled with real `kotlinc` (homebrew 2.0.21, `-Xskip-metadata-version-check` to bridge the
   metadata-version gap against the project's pinned `kotlin-metadata-jvm:2.4.0`/`kotlin-stdlib:2.4.0`).
2. Derived it through the REAL, already-compiled, HEAD-fresh production pipeline
   (`dev.kettle.consumer.DerivedJarAssembler.assemble`, invoked directly via a throwaway driver against
   `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer`'s
   compiled `build/classes/kotlin/main`, not a fixture-only unit test).
3. **Pre-fix derived TASTY name table** (raw byte string extraction of `testlib/RequestBodyLike.tasty`):
   contains `kotlin`, `ByteArray`, `IntArray` literally. Deriving-time itself does NOT fail (no diagnostic) —
   the bug is a `MissingType` thrown only when a CONSUMER forces completion.
4. **Real scalac 3.3.8, calling ONLY the clean `create(String)` overload:**
   ```
   -- Error: TryClean.scala:5:36 --
   val r = testlib.RequestBodyLike.create("hello")
                                    ^
     Cannot resolve reference to type kotlin.type.IntArray.
     The classfile defining the type might be missing from the classpath.
   ```
   (Exact `MissingType` wording FIDELITY-07's own KDoc already documents for the analogous `FunctionN` bug —
   confirmed the SAME dotc mechanism, not a new one.)
5. **Control: the identical `create(String)` call against a sibling fixture with NO `ByteArray`/`IntArray`
   overloads at all** compiles with `COMPILE_EXIT=0` — proves the failure is caused by the broken SIBLINGS,
   not by anything else in the environment.
6. **Fix applied** (temporary, reverted): added a `PRIMITIVE_ARRAY_ELEMENTS` table to `Scala3TypeMapping`
   (`"kotlin.ByteArray" -> Scala3TypeRef("scala","Byte")`, ..., all 8 primitive-array names) and one lookup
   line in `toScala3`, before the generic tail: `PRIMITIVE_ARRAY_ELEMENTS[ref.dottedName]?.let { return
   Scala3TypeRef.array(it) }` — reusing the EXISTING `Scala3TypeRef.array(element)` factory
   (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:107`, already used unchanged by
   `EnumSynthesis.companionMembers`'s `values(): Array[EnumType]` member since Phase 4/v1.0) — **zero
   `kettle-model` or `kettle-tasty-emitter` change needed.**
7. Rebuilt `kettle-mapper` (+ `kettle-tasty-emitter`/`kettle-consumer` for classpath freshness — their own
   source is unchanged), re-derived: `skipped=[]` (previously `skipped=[2 entries]` — the runtime-backing
   `TastyAttributionPass` had ALSO been failing to match the emitted method against the real compiled
   `create([B)`/`create([I)` bytecode, because the mapper's own erasure — `kettle-mapper/JvmErasure.kt:72-78`
   and its `kettle-tasty-emitter/classfile/JvmDescriptors.kt:106` mirror — already correctly special-cases
   `scala.Array[T]` to erase to `[<T>`, but was never being HANDED an `Array` shape before this fix. **One
   root cause, two symptoms, one fix.**
8. **Post-fix TASTY name table:** contains `Array`, `Byte`, `Int` — **zero** occurrences of `kotlin`,
   `ByteArray`, `IntArray` (verified programmatically, not just visually).
9. **Post-fix real scalac 3.3.8 + real JVM execution**, calling ALL THREE overloads
   (`create("hello")`, `create(Array[Byte](1,2,3))`, `create(Array[Int](1,2,3))`):
   `COMPILE_EXIT=0`, executed output `true|true|true` (all three calls returned non-null).
10. Reverted with `git checkout -- kettle-mapper/src/main/...`; `git status --short` clean.

### Overload-poisoning mechanism: CONFIRMED real dotc semantics, not Kettle refusal

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` does NOT drop or refuse a
ByteArray-taking overload — `Scala3TypeMapping.unrepresentableReason(ref)` returns `null` for
`kotlin.ByteArray` today (it is not on the refusal list), so the broken overload is emitted into TASTY
exactly like every other overload, unconditionally. The measured evidence above (step 4: calling ONLY the
clean overload still fails; step 5 control: the same call with the broken siblings absent succeeds) proves
poisoning happens ENTIRELY inside real dotc's own overload-resolution/symbol-completion machinery — to
resolve `create("hello")` against an overloaded `create` name, dotc must complete every alternative's
signature to rank them, and completing the `ByteArray`-typed alternative throws before ranking can finish.
This means the fix is PURELY "make every candidate's reference resolvable" — no additional "don't let one
broken overload take down its siblings" logic needs to be built in Kettle; once the type-mapping fix lands,
dotc's own real semantics already do the right thing (confirmed empirically, step 9).

### Real Library Investigation — `okhttp3.RequestBody` (real, unmodified, `okhttp-jvm:5.5.0`, already
resolved in `~/.gradle/caches` via the project's own `okhttpProbe` configuration)

`javap -p okhttp3/RequestBody$Companion.class` (real, unmodified jar):

```
public final class okhttp3.RequestBody$Companion {
  public final okhttp3.RequestBody create(java.lang.String, okhttp3.MediaType);
  public final okhttp3.RequestBody create(okio.ByteString, okhttp3.MediaType);
  public final okhttp3.RequestBody create(java.io.FileDescriptor, okhttp3.MediaType);
  public final okhttp3.RequestBody create(byte[], okhttp3.MediaType, int, int);
  public final okhttp3.RequestBody create(java.io.File, okhttp3.MediaType);
  public final okhttp3.RequestBody create(okio.Path, okio.FileSystem, okhttp3.MediaType);
  public final okhttp3.RequestBody create(okhttp3.MediaType, java.lang.String);
  public final okhttp3.RequestBody create(okhttp3.MediaType, okio.ByteString);
  public final okhttp3.RequestBody create(okhttp3.MediaType, byte[], int, int);
  public final okhttp3.RequestBody create(okhttp3.MediaType, java.io.File);
  public final okhttp3.RequestBody create(byte[], okhttp3.MediaType, int);
  public final okhttp3.RequestBody create(byte[], okhttp3.MediaType);
  public final okhttp3.RequestBody create(byte[]);
  public final okhttp3.RequestBody create(okhttp3.MediaType, byte[], int);
  public final okhttp3.RequestBody create(okhttp3.MediaType, byte[]);
  // + one create$default(...) bridge per defaulted-parameter overload (6 of them)
}
```

**15 total `create` overloads**, **7 take `byte[]`** (matches REQUIREMENTS.md's "a dozen-plus... several
taking `byte[]`" verbatim — now measured exactly: 15 / 7). Others take `okio.ByteString` (Okio's own real
class, unaffected by this bug), `File`/`FileDescriptor`/`Path`/`FileSystem` (real JDK/Okio classes,
unaffected). This is the real-world confirmation that fixing `kotlin.ByteArray` unblocks the WHOLE cluster,
not just the `byte[]`-taking members — every overload shares the same dotc-side completion group.

## Bug 2 — ABSTRACT-01/02: Root Cause & Fix

### Exact root cause (real dotc source, `scala3-compiler_3:3.3.8` sources jar,
`dotty/tools/dotc/core/tasty/TreeUnpickler.scala`)

`TreeUnpickler.createMemberSymbol` (~line 597-614) reads a member definition in this exact byte order:
name → params → **tpt (return/declared type)** → **rhs (body, MAY be empty)** → modifiers/flags. The
`rhsIsEmpty` check (line 610) is `nothingButMods(end)` — true when the NEXT byte after `tpt` is already a
modifier tag (i.e., there is no body tree at all). This is then fed into `normalizeFlags`
(lines 515-521, quoted verbatim):

```scala
private def normalizeFlags(tag: Int, givenFlags: FlagSet, name: Name, isAbsType: Boolean, rhsIsEmpty: Boolean)(using Context): FlagSet = {
  val lacksDefinition =
    rhsIsEmpty &&
      name.isTermName && !name.isConstructorName && !givenFlags.isOneOf(TermParamOrAccessor) ||
    isAbsType
  var flags = givenFlags
  if (lacksDefinition && tag != PARAM) flags |= Deferred
  ...
}
```

`Deferred` (Scala's internal "this member is abstract" flag) is added **purely from body-tree absence** for
any term member that is not a constructor, not a `PARAM`-tagged node, and does not already carry
`TermParamOrAccessor` (`Param | ParamAccessor`, `Flags.scala:612`) — **completely independent of whatever
explicit flags byte Kettle itself writes.** `Scala3TreePickler.defDef`'s flags block
(`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:539-544`) writing only
`EXTENSION` (Phase 30's incidental finding) is real, but **adding an explicit `ABSTRACT`/`Deferred` write
there would be a no-op for the false-abstract direction** — `flags |= Deferred` only ever ADDS the flag; it
cannot be explicitly "un-set" by an absent write, and dotc's unpickler computes `Deferred` itself from
`rhsIsEmpty` regardless.

Kettle's `defDef()` and `valDef()` (same file) NEVER write a body/rhs term for ANY method or class-body
property — confirmed by reading the whole file: there is no `Literal`/`CONSTANT`/rhs-writing code anywhere
in `Scala3TreePickler.kt`. This is a deliberate, project-wide architecture ("BODY-01" convention noted in
several KDocs): actual method dispatch happens via runtime-backing bytecode patches into the derived
`.class` file, never via a translated TASTY tree. This means **every** Kettle-derived method/property is
`rhsIsEmpty == true` today, so real dotc marks ALL of them `Deferred`, regardless of the real Kotlin
source's own concrete/open/final/abstract status.

### Real measured evidence (rung-3, reverted, `git status --short` clean)

1. Built a Kotlin fixture (`testabs.OpenBase(val tag: String)`) with THREE method shapes matching
   `RequestBody`'s real ones: `open fun withBody(): String = "impl"` (open, real body),
   `fun finalMethod(): String = "final-impl"` (final, real body — Kotlin methods are final by default),
   `abstract fun trulyAbstract(): String` (genuinely abstract, no body). `javap -p` confirms real bytecode:
   `withBody()` ordinary, `finalMethod()` final, `trulyAbstract()` abstract — none of these ever carry an
   explicit source-level "non-abstract" marker; Kotlin/JVM abstractness is purely body-presence too, which
   is exactly what makes this bug easy to introduce.
2. Derived through the real production pipeline (same driver as Bug 1). Real Scala subclass, overriding
   ONLY `trulyAbstract()`:
   ```
   class Sub needs to be abstract, since:
   it has 3 unimplemented members.
     def finalMethod(): String = ???
     val tag: String = ???
     def withBody(): String = ???
   ```
   `trulyAbstract()` — correctly NOT listed (the override satisfied it). `finalMethod()`/`withBody()`/`tag`
   (a constructor-`val` property) — WRONGLY listed as unimplemented.
3. **Control A — a NON-abstract Kotlin class** (`open class ConcreteBase(val tag: String)`, same
   `withBody`/`finalMethod`, no abstract member at all, class-level `ABSTRACT` flag correctly NOT written by
   `pickleClass` since `cls.isAbstract` is false): a Scala subclass overriding NOTHING still gets the
   identical "needs to be abstract... 3 unimplemented members" error. **Proves the bug is member-level
   (rhs-absence), not inherited from the class's own (correctly-emitted) ABSTRACT flag.**
4. **Control B — direct instantiation/use, no subclassing:** `new testconc.ConcreteBase("hi")` then calling
   `.withBody()`/`.finalMethod()` directly (NOT subclassing) compiles AND executes correctly
   (`impl|final-impl`, real JVM). **Proves the symptom is specifically triggered by SUBCLASSING** — matches
   ABSTRACT-01's own wording ("forcing unnecessary reimplementation when a Scala subclass overrides only the
   methods it actually needs to") and matches `RequestBody`'s real consumer pattern (a Scala subclass
   implementing a custom request body).
5. **Fix applied** (temporary, reverted, unconditional for this probe — the real fix conditions on
   `isAbstract`): patched `defDef()` to insert a single `UNITconst` byte (TASTY tag `2`, the absolute
   minimal legal non-empty rhs term — `dotty/tools/tasty/TastyFormat.scala:433`, a "simple tree tag" needing
   no length-framing) between the return-type `tpt` and the flags block; patched `valDef()` identically.
6. Rebuilt `kettle-tasty-emitter`, re-derived `ConcreteBase`, re-tried the SAME no-override subclass:
   ```
   class SubNoOverride2 needs to be abstract, since val tag: String ... is not defined
   ```
   `withBody()`/`finalMethod()` **no longer listed** (the `defDef` half of the patch alone fixed both
   methods) — only `tag` (the `valDef` case) remained, since that half of the patch hadn't been rebuilt yet
   in this intermediate step.
7. Rebuilt with BOTH patches active, re-derived, re-tried: **`COMPILE_EXIT=0`, zero errors.** Real JVM
   execution of the subclass: `impl|final-impl` (dispatches correctly to the real Kotlin bytecode via
   runtime backing, exactly as today for direct use — the placeholder rhs is compile-time-only scaffolding,
   never executed).
8. Reverted both files with `git checkout`; `git status --short` clean.

This is airtight, real, rung-3 confirmation that a minimal non-empty placeholder rhs is sufficient and that
it does not disturb runtime execution.

### Why case-class/data-class constructor accessors are NOT affected

`Scala3ClassDef.caseAccessors` (only populated when `decl.isData`,
`kettle-mapper/KotlinToScala3Mapper.kt:914-917` `caseAccessors = if (decl.isData) mappedCtorParams.map {...}
else emptyList()`) is pickled via `caseAccessor()` (`Scala3TreePickler.kt:371-380`) using the TASTY **`PARAM`**
tag, not `VALDEF`. `normalizeFlags`'s own guard — `if (lacksDefinition && tag != PARAM) flags |= Deferred` —
structurally EXEMPTS anything tagged `PARAM`, regardless of its OWN flags (`CASEaccessor`/`TastyFormat.kt:436`
maps to dotc's `CaseAccessor` flag, a DIFFERENT flag from `ParamAccessor`/`TermParamOrAccessor` — irrelevant
here because the tag-level exemption already applies first). This is WHY case classes have always worked
correctly (proven throughout v1.0-v1.3) and is NOT itself part of this bug. A PLAIN (non-`data`) Kotlin
class's constructor `val` (e.g. this research's own `tag: String` fixture, and potentially real
`RequestBody`-adjacent types) instead routes through the ordinary `mapProperty` → `Scala3ValDef` → `valDef()`
`VALDEF`-tagged path, which IS affected. `okhttp3.RequestBody` itself declares **zero properties** (`javap
-p` confirms — only methods, all inherited via a plain constructor with no properties) — so the `valDef()`
half of the fix is not strictly required to satisfy ABSTRACT-02's own real-library bar, but is the identical
mechanism/fix and is recommended to land in the same wave (see Open Questions).

### Real Library Investigation — `okhttp3.RequestBody`'s own methods (real, unmodified `okhttp-jvm:5.5.0`)

`javap -p okhttp3/RequestBody.class` (real, unmodified jar) — **verbatim, confirms REQUIREMENTS.md's claim
exactly, not just trusted from the requirement text:**

```
public abstract class okhttp3.RequestBody {
  public abstract okhttp3.MediaType contentType();              // genuinely abstract — must STAY abstract
  public long contentLength() throws java.io.IOException;       // open, real body — must be NON-abstract
  public abstract void writeTo(okio.BufferedSink) throws ...;   // genuinely abstract — must STAY abstract
  public boolean isDuplex();                                    // open, real body — must be NON-abstract
  public boolean isOneShot();                                   // open, real body — must be NON-abstract
  public final okio.ByteString sha256() throws java.io.IOException;  // FINAL, real body — must be NON-abstract
}
```

`contentType()` and `writeTo(...)` are the two GENUINELY abstract members a real Scala subclass must
implement — confirming the fix must NOT make everything non-abstract, only the concrete/final ones. This
gives `RequestBodyConsumerProofTest` its exact assertion shape: a Scala subclass overriding ONLY
`contentType()`/`writeTo(...)` must compile without being forced to also stub `contentLength()`/
`isDuplex()`/`isOneShot()`/`sha256()`.

### Fix shape (all three modules)

- **`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`**: add `isAbstract: Boolean = false`
  to `Scala3DefDef` and to `Scala3ValDef`. (`KFunctionDecl`/`KPropertyDecl`, kettle-model's OWN Kotlin-side
  types, already carry `isAbstract` — `KotlinDecls.kt:190`/`:249` — and need NO change.)
- **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`**: `mapFunction` already reads
  `fn.isAbstract` (line ~1417, to gate default-argument-overload synthesis) — thread it into the
  `Scala3DefDef(...)` constructor call too (currently NOT passed — confirmed by reading the whole
  constructor call site). `mapProperty` (lines 1503-1521) currently never reads `prop.isAbstract` at
  all — add `isAbstract = prop.isAbstract` to its `Scala3ValDef(...)` construction.
- **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`**: `defDef()`
  (~line 539) and `valDef()` (~line 576) emit a minimal non-empty rhs term (proven: a single `UNITconst`
  byte, tag `2`, is legal and sufficient — confirmed by real scalac accepting it and real JVM executing
  correctly) when `!def.isAbstract`/`!value.isAbstract`; leave rhs empty (current, unchanged behavior) when
  `isAbstract` is true. Optionally ALSO write the explicit `ABSTRACT` flag byte for the genuinely-abstract
  case (symmetry with `pickleClass`'s own already-correct class-level `ABSTRACT` write) — redundant given
  dotc's own auto-inference already handles it, but improves TASTY self-consistency; the planner should
  decide whether this is worth the extra surface. `mutableSetterDefDef` (the synthetic `x_=` setter for a
  mutable class-body `var`) is ALWAYS concrete by construction (Kettle-synthesized, never abstract in
  source) and should unconditionally get the placeholder too, matching every other synthesized-forwarder
  DEFDEF in this file.
- Companion/object methods (`obj.methods.map { defDef(it, owner = null) }`, `Scala3TreePickler.kt:727`)
  reuse the exact same `defDef()` function — **no separate object-specific code path is needed**; the same
  fix automatically covers `RequestBody.Companion.create(...)`.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Scala 3 `byte[]`/primitive-array TASTY reference shape | A new bespoke array-type TASTY writer | `Scala3TypeRef.array(element)` (`kettle-model/Scala3Tree.kt:107`) + the EXISTING `Scala3TreePickler.appliedType()` generic `APPLIEDtpt` writer | Already proven correct end-to-end for `Array[EnumType]` since Phase 4/v1.0; primitive element types (`scala.Byte`/`scala.Int`) go through the SAME already-proven `typeRef()` path used for every other `BUILTINS` primitive |
| JVM erasure of `scala.Array[T]` for overload-collision/runtime-backing matching | A second erasure special-case | `kettle-mapper/JvmErasure.kt:71-78` + its `kettle-tasty-emitter/classfile/JvmDescriptors.kt:106` mirror | Already correctly special-cases `Array` → `[<elementDescriptor>`; confirmed it was simply never fed an `Array`-shaped `Scala3TypeRef` before this fix — re-verify, don't rewrite |
| "does dotc treat this member as abstract" | Guessing / trusting REQUIREMENTS.md's wording alone | `javap -p` against the real derived classfile is necessary but NOT sufficient (classfile bytecode is IGNORED by dotc once a `TASTY` attribute is present) — the real oracle is a REAL scalac subclass-compile probe, exactly like `RequestBodyConsumerProofTest` must do | `javap` alone would have missed this bug entirely, since the real compiled `.class` bytecode is completely correct (real kotlinc output) — the corruption is TASTY-only, invisible to `javap` |

**Key insight:** Both bugs are instances of a broader pattern this project has hit before (FIDELITY-07's
`kotlin.FunctionN`, Phase 30's `KettlePadding`): Kettle emits SOMETHING for every construct (never refuses
silently), but the something is occasionally an unresolvable placeholder (Bug 1) or an accidentally-wrong
default (Bug 2) rather than the semantically-correct shape — the fix is almost always "point at the already
existing, already-proven-correct machinery" rather than inventing something new.

## Common Pitfalls

### Pitfall 1: Assuming "add the missing flag write" fixes ABSTRACT-01
**What goes wrong:** Phase 30's incidental note ("`defDef`'s flags block never writes `ABSTRACT`") reads as
a complete diagnosis, tempting a one-line fix (`if (def.isAbstract) it.writeByte(TastyFormat.ABSTRACT())`)
that would be a no-op for the actual reported symptom.
**Why it happens:** Real dotc's `Deferred` inference is driven by rhs-presence, not by the explicit flags
byte, for ordinary term members — a non-obvious fact only visible by reading `TreeUnpickler.scala`'s real
source, not by reading Kettle's own code or `TastyFormat`'s tag table.
**How to avoid:** Always pair an "explicit flag missing" finding with "what does the REAL unpickler infer
when the flag is absent" — checked directly against `TreeUnpickler.normalizeFlags`.
**Warning signs:** A fix that only adds a flag-write, with no corresponding rhs/body change, and no real
subclass-compile test (a `javap`-only or a direct-instantiation-only test would have passed a broken fix).

### Pitfall 2: Trusting `javap` alone for abstractness
**What goes wrong:** `javap -p` on the derived `.class` shows the REAL, correct Kotlin-compiled bytecode
(never abstract for a concrete method) — a test that only checks `javap` output would pass even with the
TASTY-level bug fully present, because dotc ignores the classfile's own `ACC_ABSTRACT` once a `TASTY`
attribute exists.
**Why it happens:** `.class` and `.tasty` are two independent sources of truth Kettle emits together; dotc
picks ONE (TASTY, when present) and never cross-checks against the other.
**How to avoid:** The regression bar MUST include a real scalac subclass-compile probe (a Scala class
extending the derived type, overriding only the genuinely-abstract members), not just a `javap` diff.
**Warning signs:** ABSTRACT-02's own wording ("confirmed via `javap`... PLUS a real Scala subclass
compiling") already names this — do not drop the subclass half.

### Pitfall 3: Fixing only `kotlin.ByteArray`, leaving 7 identical latent bugs
**What goes wrong:** `IntArray`/`LongArray`/`ShortArray`/`FloatArray`/`DoubleArray`/`CharArray`/
`BooleanArray` (and possibly generic `kotlin.Array<T>` — see Open Questions) share the EXACT same missing
`BUILTINS` entry defect; a fix scoped to literally only `ByteArray` leaves 7+ near-identical bugs
undiscovered until the next real library trips over one.
**Why it happens:** BYTEARRAY-01/02's own naming focuses attention on the one type the real trigger uses.
**How to avoid:** Fix the whole table (all 8 primitive-array names) in one pass — it is the identical
one-line-per-entry change, already measured to work for both `ByteArray` and `IntArray` in this research.
**Warning signs:** A `BUILTINS`/lookup-table diff with only one new entry instead of eight.

## Code Examples

### The correct target Scala-side shape for a Kotlin `ByteArray` parameter (verified end-to-end)

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt — inside toScala3(), before the
// generic tail, mirroring the existing BUILTINS/NULLABLE_PRIMITIVE_BOXES lookup shape:
private val PRIMITIVE_ARRAY_ELEMENTS: Map<String, Scala3TypeRef> = mapOf(
    "kotlin.ByteArray" to Scala3TypeRef("scala", "Byte"),
    "kotlin.IntArray" to Scala3TypeRef("scala", "Int"),
    "kotlin.LongArray" to Scala3TypeRef("scala", "Long"),
    "kotlin.ShortArray" to Scala3TypeRef("scala", "Short"),
    "kotlin.FloatArray" to Scala3TypeRef("scala", "Float"),
    "kotlin.DoubleArray" to Scala3TypeRef("scala", "Double"),
    "kotlin.CharArray" to Scala3TypeRef("scala", "Char"),
    "kotlin.BooleanArray" to Scala3TypeRef("scala", "Boolean"),
)
// ... in toScala3(ref), before the final `return Scala3TypeRef(packageName = ref.packageName, ...)`:
PRIMITIVE_ARRAY_ELEMENTS[ref.dottedName]?.let { return Scala3TypeRef.array(it) }
```

### The minimal non-empty placeholder rhs (verified: legal, sufficient, harmless at runtime)

```kotlin
// kettle-tasty-emitter/.../Scala3TreePickler.kt — defDef()'s content list, between the return-type tpt
// and the flags block (valDef() takes the identical single extra buffer, between tpt and the MUTABLE byte):
selfAwareTpt(def.returnType, owner, methodTypeParamLabels),
plain(
    if (!def.isAbstract) {
        buffer { it.writeByte(2) } // TastyFormat.UNITconst — dotty/tools/tasty/TastyFormat.scala:433
    } else {
        ByteArray(0) // genuinely abstract: leave rhs empty, exactly as today — dotc's own Deferred
                     // inference (TreeUnpickler.normalizeFlags) then correctly still applies.
    },
),
flags,
```

Real dotc source citation for the exact byte-order contract this shape must satisfy
(`dotty/tools/dotc/core/tasty/TreeUnpickler.scala:597-614`, `scala3-compiler_3:3.3.8` sources jar):

```scala
def createMemberSymbol()(using Context): Symbol = {
  ...
  skipParams()
  ...
  skipTree() // tpt
  val rhsStart = currentAddr
  val rhsIsEmpty = nothingButMods(end)   // true iff the NEXT byte is already a modifier tag
  if (!rhsIsEmpty) skipTree()
  val (givenFlags, annotFns, privateWithin) = readModifiers(end)
  ...
  val flags = normalizeFlags(tag, givenFlags, name, isAbsType, rhsIsEmpty)
```

```scala
// dotty/tools/dotc/core/tasty/TreeUnpickler.scala:515-521
private def normalizeFlags(tag: Int, givenFlags: FlagSet, name: Name, isAbsType: Boolean, rhsIsEmpty: Boolean)(using Context): FlagSet = {
  val lacksDefinition =
    rhsIsEmpty &&
      name.isTermName && !name.isConstructorName && !givenFlags.isOneOf(TermParamOrAccessor) ||
    isAbsType
  var flags = givenFlags
  if (lacksDefinition && tag != PARAM) flags |= Deferred
  ...
}
```

## State of the Art

| Old Approach (this project's own prior state) | Current/Needed Approach | When Changed | Impact |
|---|---|---|---|
| `Scala3TypeMapping.BUILTINS` covers scalars/String/collections/`FunctionN`, silently omits all 8 primitive-array types | Add the 8 primitive-array entries, reusing the existing `Scala3TypeRef.array` factory | This phase (not yet landed — researched only) | Unblocks not just `ByteArray` but the whole primitive-array family in one pass |
| `defDef`/`valDef` never write any rhs, for any member | Conditionally write a minimal placeholder rhs for non-abstract members | This phase (not yet landed — researched only) | Every Kettle-derived class becomes genuinely subclassable in Scala without spurious "must implement" errors — a correctness fix with broad (not just `RequestBody`-scoped) impact |

**Not deprecated, still correct as-is:** `Scala3TreePickler.pickleClass`'s own class-level `ABSTRACT` write
(the "contrast case" Phase 30 noted) — confirmed correct and unrelated to this bug; no change needed there.
Case-class/data-class `PARAM`-tagged constructor accessors — confirmed already correct, no change needed.

## Open Questions

1. **Does generic `kotlin.Array<T>` (not one of the 8 primitive specializations) hit the identical bug?**
   - What we know: `kettle-metadata-frontend`'s `KOTLIN_BUILTIN_CLASSIFIERS` set ALSO lists `kotlin/Array`
     (line 43) as a known-unbacked builtin, and `Scala3TypeMapping.BUILTINS` has no `"kotlin.Array"` entry
     either — the identical missing-table-row shape.
   - What's unclear: not independently re-measured in this session (time-boxed); `RequestBody` itself does
     not reference `kotlin.Array<T>` directly (only `byte[]`/primitive arrays and reference types), so it is
     not required by THIS phase's own named success criteria.
   - Recommendation: the planner should decide whether to fold a `"kotlin.Array" -> ???` fix in (the fix
     shape is IDENTICAL — one more table row — the only open design question is what element-type mapping to
     use, since generic `Array<T>`'s element is itself a full `KTypeRef`, not a fixed primitive). Flagging
     rather than silently fixing per this milestone's "no speculative gap-hunting" rule, since it is not
     literally named by BYTEARRAY-01/02 — but noting it is nearly zero extra cost given the mechanism is
     already fully understood.

2. **Should the explicit `ABSTRACT`/`Deferred` TASTY flag ALSO be written for genuinely-abstract members?**
   - What we know: real dotc's own auto-inference (rhs-absence) already correctly marks a genuinely-abstract
     member `Deferred` with ZERO explicit flag needed — confirmed by this research's own Control fixtures
     (the `trulyAbstract()` member was NEVER in the "unimplemented" list's absence, i.e. correctly required,
     even with today's flags-block writing only `EXTENSION`).
   - What's unclear: whether omitting the explicit flag has any OTHER downstream consequence (e.g. IDE
     tooling, `-Ycheck:all`, or a future dotc version tightening the inference) that this session's
     real-scalac-compile-only testing wouldn't surface.
   - Recommendation: write it anyway for symmetry/self-consistency with `pickleClass`'s own precedent — low
     cost, no measured downside, and it removes any future doubt about which mechanism is load-bearing.

3. **Should `valDef()`'s fix land in THIS phase even though `RequestBody` itself has zero properties?**
   - What we know: it's the identical mechanism, identical fix shape (confirmed empirically in this
     research), and `KPropertyDecl.isAbstract` is already captured correctly at extraction — the only cost
     is one more field + one more conditional write, essentially free once `defDef()`'s fix is already being
     made.
   - What's unclear: whether ANY of the OTHER four v1.4-target libraries (http4k-core, kotlinx-datetime-jvm)
     have a plain (non-data) class with a concrete constructor-`val`/class-body property that would
     currently hit this exact bug — not checked in this session (out of this phase's own library scope).
   - Recommendation: fix it in this phase (trivial marginal cost, same root cause, same three modules
     already unfrozen) rather than leaving a known, understood, near-zero-cost latent bug for a future phase
     to rediscover from scratch.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` — unchanged from Phase 30/31 |
| Config file | `kettle-testkit/build.gradle.kts` (test-task wiring; `-D` resolved-file-list injection, e.g. `kettle.okhttpJvm.files`, `kettle.requestBodyFixture.jar`) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.RequestBodyFixtureTest"` (synthetic half, new file — Wave 0) and `--tests "dev.kettle.testkit.consumer.RequestBodyConsumerProofTest"` (real-okhttp half, new file — Wave 0) |
| Mapper/emitter quick run | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` (ByteArray table); `./gradlew :kettle-tasty-emitter:test --tests "*Abstract*"` or similar golden-byte test naming, TBD by planner |
| Full suite command | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` then the same with `-PscalaTestVersion=3.3.8` — **strictly sequential, never concurrent** |
| Phase gate | Full engine suite green on BOTH matrix legs before `/gsd:verify-work`, SCOPED per the dependency-scoped-gate rule below |

### Dependency-scoped gate — how it applies to THIS phase specifically

Per ROADMAP.md/PROJECT.md § Constraints (user decision 2026-09-09): module scope = every module this phase's
`src/main` changes touch + their build-graph reverse-dependencies + `kettle-testkit`; matrix scope =
scalac-invoking suites (`kettle-testkit`, `kettle-consumer`) run BOTH legs, pure Kettle-output unit suites
(`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` golden-byte/tree-shape tests) run ONCE on the default
leg.

**Important for this phase's closing plan:** because `kettle-model/src/main` is touched (the new
`isAbstract` field), its reverse-dependency set is nearly the WHOLE project (`kettle-mapper`,
`kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-support`,
`kettle-compiler-plugin`, all delivery plugins) — matching the user decision's own stated rationale
("`kettle-model`/`kettle-tasty-emitter` centrality makes a full both-legs gate ≈ running everything twice").
The genuine savings here come from the MATRIX-scope half of the rule (pure-output unit suites run ONCE, not
on both legs), not from skipping modules — `GATE-EVIDENCE.md` must still say so explicitly, listing exactly
which suites ran once vs. both legs and why, per the rule's own requirement.

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| BYTEARRAY-01 | `kotlin.ByteArray` (+ 7 sibling primitive-array types) maps to `scala.Array[<primitive>]`, not the unresolvable `kotlin.ByteArray` | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMappingTest*"` | ❌ Wave 0 (new/extended test) |
| BYTEARRAY-01 | A synthetic 3-overload cluster (String/ByteArray/IntArray) all resolve and are callable | integration (real `DerivedJarAssembler` + real scalac) | `./gradlew :kettle-testkit:test --tests "*RequestBodyFixtureTest*bytearray*"` | ❌ Wave 0 (new fixture source set + test) |
| BYTEARRAY-02 | Real `okhttp-jvm`'s full 15-overload `create(...)` cluster resolves and is callable, incl. `byte[]`-taking ones | integration (mirrors `OkHttpConsumerProofTest`) | `./gradlew :kettle-testkit:test --tests "*RequestBodyConsumerProofTest*create*"` | ❌ Wave 0 — reuses `okhttpProbe` verbatim |
| ABSTRACT-01 | `Scala3DefDef`/`Scala3ValDef.isAbstract` threads from `KFunctionDecl`/`KPropertyDecl` through the mapper | unit | `./gradlew :kettle-mapper:test --tests "*KotlinToScala3MapperTest*"` | ❌ Wave 0 (extend existing suite) |
| ABSTRACT-01 | `defDef()`/`valDef()` emit a placeholder rhs iff `!isAbstract`; golden-byte pin of both shapes | unit | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*"` or a new `AbstractFlagGroundTruthTest`-style file (mirrors `EnumGroundTruthTest`/`CaseClassGroundTruthTest`) | ❌ Wave 0 (new test) |
| ABSTRACT-01 | A synthetic open/final/abstract cluster: subclass overriding ONLY the genuinely-abstract member compiles clean, executes correctly | integration | `./gradlew :kettle-testkit:test --tests "*RequestBodyFixtureTest*abstract*"` | ❌ Wave 0 (same new fixture source set) |
| ABSTRACT-02 | Real `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()`/`.sha256()` non-abstract, `javap`-matching; a Scala subclass overriding only `contentType()`/`writeTo(...)` compiles + executes | integration | `./gradlew :kettle-testkit:test --tests "*RequestBodyConsumerProofTest*abstract*"` | ❌ Wave 0 — reuses `okhttpProbe` verbatim |

### Sampling Rate
- **Per task commit:** the specific new test method(s) via `--tests`.
- **Per wave merge:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (default leg).
- **Phase gate:** both matrix legs (`3.8.4` default + `-PscalaTestVersion=3.3.8`), strictly sequential, scoped per the rule above with the scope reasoning documented in `32-GATE-EVIDENCE.md`.

### Wave 0 Gaps
- [ ] `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — add `isAbstract: Boolean =
  false` to `Scala3DefDef` and `Scala3ValDef`.
- [ ] `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — add the 8-entry
  `PRIMITIVE_ARRAY_ELEMENTS` table + one lookup line in `toScala3` (verified fix, § Bug 1 step 6).
- [ ] `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — thread `fn.isAbstract`
  into `mapFunction`'s `Scala3DefDef(...)` construction (already reads the field, just doesn't pass it
  through); thread `prop.isAbstract` into `mapProperty`'s `Scala3ValDef(...)` construction (doesn't
  currently read it at all).
- [ ] `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `defDef()`/
  `valDef()` conditional placeholder-rhs write (verified fix shape, § Bug 2 steps 5-7); decide on the
  explicit-`ABSTRACT`-flag-too question (Open Question 2).
- [ ] `kettle-testkit/build.gradle.kts` — a NEW `requestBodyFixture` plain-kotlinc `SourceSet` + Jar task +
  `requestBodyFixtureElements` configuration + `-Dkettle.requestBodyFixture.jar=...` wiring, mirroring
  `corruptFixture`/`dataObjectFixture` verbatim (lines ~458-503 pattern). Package suggestion:
  `kettle.requestbody`, distinct from every prior fixture package. Do NOT add a second `okhttpProbe`-like
  configuration — reuse the existing one verbatim per 32-CONTEXT.md.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyFixtureTest.kt` — new file, the
  SYNTHETIC half (mirrors `CorruptedClassfileFixtureTest`/`DataObjectFixtureTest`): a 3-overload
  String/ByteArray/IntArray cluster (BYTEARRAY-01) + an open/final/abstract method cluster
  (ABSTRACT-01), each proven via real scalac compile + real JVM execution.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` — new
  file, the REAL-LIBRARY half (mirrors `OkHttpConsumerProofTest`/`Http4kConsumerProofTest`): reuses
  `okhttpProbe` verbatim (already resolves `okhttp-jvm-5.5.0.jar` + `okio-jvm` + `kotlin-stdlib`, confirmed
  sufficient — `RequestBody` needs no additional dependency beyond what `okhttpProbe` already resolves).
  Asserts the full `create(...)` cluster (BYTEARRAY-02) and the `contentType()`/`writeTo(...)`-only subclass
  (ABSTRACT-02). Does NOT touch `OkHttpConsumerProofTest.kt` (Phase 30's own closed regression guard).
- [ ] A new evidence dir `.planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence/` +
  corresponding `-Dkettle.requestBodyEvidence.dir=...` wiring + a new `RequestBodyEvidence.kt` recorder
  object (mirrors `CorruptEvidence.kt`/`DataObjectEvidence.kt` verbatim — do NOT reuse Phase 30's own
  `CorruptEvidence`, which is scoped to Phase 30's own evidence dir by its own KDoc).
- [ ] `kettle-model` unit test(s) pinning the new `Scala3DefDef.isAbstract`/`Scala3ValDef.isAbstract` default
  (`false`) and equality/copy semantics, matching this file's existing `init{}`-block test conventions.
- [ ] `kettle-mapper` unit test(s) pinning: (a) all 8 primitive-array `KTypeRef`s map to `scala.Array[<T>]`;
  (b) `fn.isAbstract`/`prop.isAbstract` correctly thread into the constructed `Scala3DefDef`/`Scala3ValDef`.
- [ ] `kettle-tasty-emitter` golden-byte/shape test(s) pinning: a non-abstract `defDef`/`valDef` now carries
  a non-empty rhs (the `UNITconst` byte or whatever final shape the planner picks); a genuinely-abstract one
  is byte-identical to today (empty rhs, unchanged).

*(No gaps in the underlying harness infrastructure itself — `DerivedJarAssembler`, `ConsumerJarOracle`,
`ScalaOracle`, `DerivedTastyInspector` are all frozen, already-proven, reused verbatim.)*

## Sources

### Primary (HIGH confidence — real, rung-3, measured this session)
- Real, unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` (`~/.gradle/caches`, the project's own
  `okhttpProbe`-resolved jar) — `javap -p` of `RequestBody.class` and `RequestBody$Companion.class`.
- Real, already-compiled, HEAD-fresh Kettle production classes (`kettle-model`/`kettle-mapper`/
  `kettle-tasty-emitter`/`kettle-metadata-frontend`/`kettle-consumer` `build/classes/kotlin/main`, verified
  UP-TO-DATE against current `HEAD` via `./gradlew ...:compileKotlin`), driven directly via a throwaway
  `DerivedJarAssembler.assemble` caller — never a hand-built stand-in.
- Real `org.scala-lang:scala3-compiler_3:3.3.8` + `scala3-library_3:3.3.8` + `scala-library:2.13.18` +
  `tasty-core_3:3.3.8` (Gradle/Coursier caches) — real `dotty.tools.dotc.Main` compiles, real `java -cp` JVM
  executions.
- Real `scala3-compiler_3:3.3.8` SOURCES jar (`dotty/tools/dotc/core/tasty/TreeUnpickler.scala`,
  `dotty/tools/dotc/core/Flags.scala`) and real `tasty-core_3:3.3.8` SOURCES jar
  (`dotty/tools/tasty/TastyFormat.scala`) — the exact `normalizeFlags`/`createMemberSymbol` mechanism and
  the `UNITconst`/`PARAMsetter`/`CASEaccessor` tag definitions, quoted verbatim above.
- This repo's own source, read in full: `kettle-mapper/Scala3TypeMapping.kt`, `kettle-mapper/
  KotlinToScala3Mapper.kt` (mapFunction/mapProperty/resolveDefaultOverloadCollisions regions),
  `kettle-mapper/JvmErasure.kt`, `kettle-tasty-emitter/pickle/Scala3TreePickler.kt` (whole file),
  `kettle-tasty-emitter/classfile/JvmDescriptors.kt`, `kettle-model/intermediate/KotlinDecls.kt`,
  `kettle-model/scala3/Scala3Tree.kt`, `kettle-metadata-frontend/MetadataTypeMapper.kt`,
  `kettle-metadata-frontend/MetadataMemberExtractor.kt`, `kettle-metadata-frontend/MetadataClassExtractor.kt`
  (isAbstract lines), `kettle-compiler-plugin/ir/IrModuleExtractor.kt` (isAbstract lines),
  `kettle-testkit/build.gradle.kts` (fixture-sourceSet + `okhttpProbe` wiring),
  `kettle-testkit/.../consumer/OkHttpConsumerProofTest.kt`, `CorruptEvidence.kt`, `DataObjectEvidence.kt`.
- `.planning/phases/30-corrupted-classfile-root-cause-fix/30-GATE-EVIDENCE.md` § "Out-of-scope findings
  routed forward" #2 (the incidental `defDef` flags-block finding — confirmed real but re-scoped by this
  research, not a complete diagnosis, as that section itself already warned).
- `.planning/ROADMAP.md` § "Phase 32" (4 success criteria, verbatim) and § "Dependency-scoped closing gate
  for Phases 32-33"; `.planning/PROJECT.md` § Constraints (identical rule, second copy); `.planning/
  REQUIREMENTS.md` (BYTEARRAY-01/02, ABSTRACT-01/02 exact wording).

### Secondary (MEDIUM confidence)
- None — every claim in this file is either read directly from this repo's own current source, or measured
  directly against a real compiler/real library in this session.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Bug 1 (BYTEARRAY) root cause + fix: HIGH — real rung-3 fix-and-revert, byte-level TASTY diff, real scalac
  compile + real JVM execution, both broken and fixed states independently confirmed.
- Bug 2 (ABSTRACT) root cause + fix: HIGH — real dotc source citation PLUS real rung-3 fix-and-revert with
  4 distinct fixture states (broken class, broken open class, direct-use control, fixed) all independently
  confirmed by real scalac + real JVM.
- Real-library surface (`RequestBody`'s exact overload count/shape, exact method-abstractness table): HIGH —
  direct `javap -p` against the real, unmodified, already-resolved jar.
- Wave 0 test-infrastructure gap list: HIGH — directly modeled on Phase 30/31's own already-shipped,
  already-proven fixture/test/evidence pattern, read in full.
- Open Question 1 (`kotlin.Array<T>` generic): MEDIUM — same code-path reasoning as the primitive-array
  finding, but not independently re-measured with its own fixture in this session (time-boxed).

**Research date:** 2026-09-10
**Valid until:** Until this phase's fix lands (this research is fix-shape-prescriptive, not merely
exploratory) — no natural staleness window beyond that; if Phase 30/31's own already-shipped code changes
underneath this phase before planning completes, re-verify the exact line numbers cited above.
