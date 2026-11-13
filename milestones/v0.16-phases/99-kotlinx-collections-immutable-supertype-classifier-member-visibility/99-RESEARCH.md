# Phase 99: kotlinx-collections-immutable — Supertype-Classifier Member Visibility - Research

**Researched:** 2026-10-23
**Domain:** Kettle's own metadata front-end (`kettle-metadata-frontend`) supertype-classifier resolution — an internal engine-fidelity bug, no external library/ecosystem research in scope
**Confidence:** HIGH

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COLL-01 | A member a Kotlin interface inherits ONLY through an unresolved `kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` supertype classifier is visible to a real Scala 3 consumer, matching the real JVM bytecode which already implements the equivalent `java.util.*` interface directly. | Exact bug location identified (`MetadataClassExtractor.kt:147-158`'s supertype-candidate loop calling `ClasspathIndex.resolve` on a classifier that, by construction, never has a physical `.class` file); exact minimal fix mechanism proposed, reusing an existing sibling table (`MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`) already proven correct for the identical names at the ordinary-type-reference layer; confirmed live on current HEAD via a real Gradle run; two regression-fixture designs proposed for SC2/SC3. |
</phase_requirements>

## Summary

This is a single, already fully-diagnosed, narrowly-scoped front-end bug with a small, well-understood fix.
Phase 91 (the v0.15 "sweep wave 2" real-library measurement pass) already ran the real published
`kotlinx-collections-immutable-jvm:0.5.2` jar through the real production `DerivedJarAssembler`, reproduced
the exact symptom (`value add is not a member of ...PersistentList.Builder`, `value size is not a member
of ...PersistentList`, `value containsKey/get is not a member of ...PersistentMap`), and named the exact
mechanism in its own evidence file and in `docs/FEATURE_PARITY.md`. Phase 96 — fixing a *different*,
adjacent bug (interface-delegation member exposure) — independently re-confirmed this same mechanism is
still open and explicitly deferred it to "Phase 99 / COLL-01" by name, three separate times, in its own
plan/validation/gate-evidence files. This research re-confirms the gap is still live on current HEAD
(Phases 92, 94–98 all closed since; none of them touched the file in question), locates the exact faulty
code, and designs a minimal, surgical fix plus the regression fixtures SC2/SC3 require.

**The mechanism, precisely:** `kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,
MutableSet}` (and their siblings `Iterable`/`MutableIterable`/`Iterator`/`MutableIterator`/
`ListIterator`/`MutableListIterator`/`Map.Entry`/`MutableMap.MutableEntry`) are Kotlin compiler "magic"
types with **no physical `.class` file on any real classpath at all** — the compiler maps them directly to
`java.util.*` at compile time. `MetadataClassExtractor.extractClass`'s own supertype-candidate loop does
not know this: for every supertype classifier except the two it special-cases by literal name
(`kotlin/Any`, `kotlin/Enum`), it unconditionally calls `ClasspathIndex.resolve(...)`, which — for exactly
this classifier family — can **never** succeed, on any classpath, by construction. The call fails, emits an
"unresolved supertype classifier on the classpath" diagnostic, and the supertype candidate is **dropped
entirely** — it never becomes a `KTypeRef` at all, so it never reaches `superInterfaces`, so the emitted
Scala 3 TASTY signature never declares `extends java.util.List[E]`/`java.util.Map[K,V]`/etc. Scala's own
type checker then has no fact asserting the type is a `java.util.List`, so every member sourced *only*
from that dropped supertype (never redeclared locally) is unreachable — even though the real compiled
bytecode already `implements java.util.List` directly (confirmed via `javap -p` in Phase 91's own
evidence).

Crucially, **this exact classifier family is already a known, named, correctly-handled special case one
file over**: `MetadataTypeMapper.kt`'s `KOTLIN_BUILTIN_CLASSIFIERS`/`KOTLIN_BUILTIN_INTERFACES` sets
(used by `classifierRef`, the function that maps an *ordinary* type reference — a method parameter, a
return type, a generic argument) already list every one of these names, under both their short
(`kotlin/List`) and long (`kotlin/collections/List`) metadata spellings, and already skip the
`ClasspathIndex.resolve` call entirely for them, with zero diagnostic. This is *why* an ordinary method
whose parameter or return type is `List<T>`/`Map<K,V>` already works fine today — the bug is narrowly
scoped to the **separate, parallel supertype-candidate-admission loop** inside `MetadataClassExtractor`,
which never reuses that sibling table at all.

**Primary recommendation:** Widen `KOTLIN_BUILTIN_INTERFACES`'s visibility from `private` to `internal`
(one-line change, same module, same package `dev.kettle.metadata`), then add one new `when` branch to
`MetadataClassExtractor.extractClass`'s supertype-candidate loop — mirroring the existing `kotlin/Enum`
special case immediately above it — that recognizes any classifier in a new, small, explicitly-scoped
constant (`KOTLIN_BUILTIN_INTERFACES` minus the three non-`kotlin.collections` entries it also carries:
`CharSequence`/`Comparable`/`Annotation`, which stay out of this phase's named scope) by name alone,
admitting it as a resolved `SupertypeCandidate(isInterface = true)` without ever calling
`ClasspathIndex.resolve` or emitting a diagnostic. Once the candidate is admitted, the *existing*,
already-correct downstream pipeline (`it.type.toKotlin()` → `KotlinToScala3Mapper`'s
`superInterfaces.map { ref.toScala3() }` → `Scala3TypeMapping.BUILTINS`, which **already** maps every one
of these exact names to the correct `java.util.*` `Scala3TypeRef`) needs zero further change — it already
handles this family correctly for every *other* supertype, and already handles this family correctly for
every *ordinary* type reference. This phase's entire job is admitting the candidate at one gate it
currently never passes.

## Existing Disclosure (found, not re-discovered)

Per the task's own instruction to find prior disclosure before re-deriving anything — exact citations:

1. **`.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-collections-immutable.md`**
   — the original measurement (Phase 91, plan 91-01). Lines 73-82 and 93-98 carry the raw
   `MetadataDiagnostic(subject=kotlin/collections/{Collection,List,Map,Set,MutableCollection,MutableList,
   MutableMap,MutableSet}, reason=unresolved supertype classifier on the classpath, location=...)` entries
   from a real derivation run. Lines 150-186 ("Gaps found") name the exact mechanism, the exact four failing
   call sites, and the exact `javap -p`-confirmed fact that the real bytecode already implements
   `java.util.List`/`Map`/`Collection` directly. Line 199 records the measured verdict: `PARTIAL`, `8/4`
   planned/passed assertions.
2. **`docs/FEATURE_PARITY.md:390-413`** — the committed, user-facing disclosure (added by Phase 91's own
   closing plan, extended by Phase 96's own closing plan with a residual note). States the mechanism,
   the four exact failures, that an explicitly-declared member (`PersistentList.add(E)`, `PersistentMap.put`)
   is unaffected, and explicitly flags it as "likely a general risk for any library whose Kotlin source
   implements `kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` directly."
   Line 412-413 (added by Phase 96) additionally notes that `kotlin.CharSequence` and `kotlin.Function1` are
   dropped the same way but are a **separate, out-of-scope residual** — see "Scope Guards" below.
3. **`.planning/REQUIREMENTS.md:56-60`** — `COLL-01`'s exact wording, this phase's single requirement.
4. **Phase 96's own three-fold explicit deferral**, found by this research, confirming Phase 96's authors
   already looked at the exact same code and consciously left it for this phase, not a different one:
   - `.planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-01-PLAN.md:76`:
     "...(`MetadataClassExtractor.kt:140-150`), owned by Phase 99 (COLL-01)."
   - `96-03-PLAN.md:66-67,75`: "...dropped as an 'unresolved supertype classifier' (`MetadataClassExtractor.kt:140-150`).
     That is Phase 99's COLL-01 mechanism. `kotlin/CharSequence` and `kotlin/Function1` are dropped the same
     way, and they are not [in Phase 99's named classifier list]."
   - `96-VALIDATION.md:77-80`, `96-GATE-EVIDENCE.md:206-208`, `96-03-SUMMARY.md:132`, `96-04-SUMMARY.md:21,187`
     all repeat the same attribution: the member-visibility mechanism is Phase 99's (COLL-01); the *separate*
     "is the type itself assignable to `java.util.Map`/`List`/`CharSequence`/`Function1` from Scala" upcast
     question is explicitly named as a DIFFERENT, still-unowned residual, NOT part of COLL-01's named scope
     (`96-RESEARCH.md:310`: "Making `JsonObject` a `java.util.Map` from Scala ... is a different mechanism
     with a different requirement. Mixing them hides which fix closed which symptom.").
   - (Line numbers above were `140-150` in Phase 96's own research — current HEAD has since shifted this
     exact block to `147-158`, confirmed by this session's own fresh read; same code, same mechanism, no
     semantic drift.)
5. **The real-library proof test already exists and is already committed, as a pinned-gap test**:
   `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`
   — written by Phase 91. Two of its five `@Test` methods are pinned-gap tests
   (`` `BuilderProbe gap -- Builder add and PersistentList size are unreachable...` `` and
   `` `MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable...` ``), each
   asserting `assertFalse(result.success, ...)` plus the exact measured `scalac` error text. Each test's own
   KDoc comment states, verbatim, exactly what to restore once this phase's fix lands (quoted in "Code
   Examples" below).

**Important scope clarification, found and worth restating precisely**: Phase 96 drew a clean line between
two *related but distinct* mechanisms sharing the same root diagnostic:
  (a) **member visibility** — can a Scala caller call a member the Kotlin interface inherits only through
      the dropped supertype at all? (THIS phase, COLL-01.)
  (b) **assignability/upcast** — is the derived type itself assignable to `java.util.List`/`Map`/
      `CharSequence`/`Function1` as a *type*, from Scala code that holds the Kettle-derived type and wants
      to pass it somewhere expecting the real Java interface type?
Measured directly in this research session (see "Mechanism" below): fixing (a) via the recommended
mechanism (admitting the supertype candidate into `superInterfaces`, which IS a real Scala 3 `extends`
clause once mapped) **also fixes (b) as a side effect**, for exactly the six-or-seven `kotlin.collections.*`
names in COLL-01's own scope — because `superInterfaces` is not a separate "member visibility" fact from
"assignability" at the TASTY level; an `extends java.util.List[E]` clause is simultaneously both. Phase 96's
own residual note about `CharSequence`/`Function1` staying broken is consistent with this: those two names
are not part of this phase's classifier list (see "Scope Guards"), so they are unaffected either way, by
either axis.

## Live Reproduction (confirmed on current HEAD, this session)

Ran the existing pinned-gap tests directly against current HEAD (after Phase 98 closed):

```
$ ./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*"

KotlinxCollectionsImmutableRealLibraryConsumerProofTest > MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable via the same unresolved supertype gap PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > BuilderProbe gap -- Builder add and PersistentList size are unreachable via an unresolved kotlin-collections supertype classifier PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > BuilderProbe -- persistentListOf vararg and PersistentList's own immutable add grow a copy without mutating the original PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > MutateProbe -- mutate batch-mutates a persistent list in one call without touching the original PASSED
KotlinxCollectionsImmutableRealLibraryConsumerProofTest > the real jar derives and none of the DSL smoke call sites is skipped or refused PASSED

BUILD SUCCESSFUL in 20s
```

All 5 tests PASS as currently written — the two "gap" tests PASS *because* they assert
`assertFalse(result.success, ...)` plus the exact measured `scalac` "is not a member of" error text, i.e.
the gap is confirmed still live. Nothing between Phase 91 and Phase 98 touched
`MetadataClassExtractor.kt`'s supertype-candidate loop in a way that fixed this — confirmed both by `git
log` (last touch: `864fe43c`, predating Phase 91 entirely; the one touch since, `aba4d270` from Phase
96-03, modified only DELEGATION-return/property-type boxing logic, a disjoint code path) and by this live
run.

## The Exact Bug Location

`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:123-159`
(`extractClass`'s supertype-candidate-building loop):

```kotlin
// Source: MetadataClassExtractor.kt:123-159, current HEAD, verbatim
val candidates = kmClass.supertypes.mapNotNull { supertype ->
    when (val name = (supertype.classifier as? KmClassifier.Class)?.name) {
        null -> {
            diagnostics.skip(
                "supertype of ${kmClass.name}",
                "classifier is not a resolvable Class reference (${supertype.classifier})",
            )
        }

        // kotlin/Any is recognized by NAME alone ...
        KOTLIN_ANY_CLASS_NAME -> {
            SupertypeCandidate(supertype, isInterface = false, isAny = true)
        }

        // Every `enum class` really does extend `kotlin.Enum<T>` at the metadata level, but
        // `kotlin/Enum` -- like every other Kotlin compiler built-in -- has no physical `.class`
        // file in `kotlin-stdlib`. Recognized by name alone here too ...
        "kotlin/Enum" -> {
            SupertypeCandidate(supertype, isInterface = false, isAny = false)
        }

        else -> {
            val resolved = index.resolve(name.toAsmInternalName())
            if (resolved == null) {
                diagnostics.skip(
                    name,
                    "unresolved supertype classifier on the classpath",
                )
            } else {
                SupertypeCandidate(supertype, isInterface = resolved.isInterface, isAny = false)
            }
        }
    }
}
```

The `"kotlin/Enum"` branch's own comment already states the exact root cause that applies equally to the
collections family: "like every other Kotlin compiler built-in, has no physical `.class` file in
`kotlin-stdlib`." The bug is that this file's own precedent — name-based recognition, zero `index.resolve`
call, zero diagnostic — was applied to exactly one other built-in (`kotlin/Enum`) and never generalized to
the much larger, already-named-elsewhere family this phase is about.

`candidates` then flows, unchanged by this phase's fix, into:
```kotlin
// Source: MetadataClassExtractor.kt:166
val superInterfaces = candidates.filter { !it.isAny && it.isInterface }.map { it.type.toKotlin() }
```
— so a dropped candidate (today) never becomes a `KTypeRef`, never reaches `KClassDecl.superInterfaces`,
and therefore never reaches the mapper or emitter at all. An *admitted* candidate (after this phase's fix)
flows through `it.type.toKotlin()` exactly like any other already-working interface supertype.

## Why The Sibling Table Already Proves The Downstream Path Works

`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:41-153`:

```kotlin
// Source: MetadataTypeMapper.kt:41-98 (abridged) -- used for ORDINARY type references (classifierRef),
// NOT for supertype-candidate admission, which is the separate, broken loop above.
private val KOTLIN_BUILTIN_CLASSIFIERS: Set<ClassName> = setOf(
    KOTLIN_ANY_CLASS_NAME, "kotlin/Nothing", /* ...8 primitives, String, CharSequence, Comparable,
    Number, Throwable, Array, Enum, Annotation... */,
    "kotlin/Iterable", "kotlin/Collection", "kotlin/List", "kotlin/Set", "kotlin/Map",
    "kotlin/MutableIterable", "kotlin/MutableCollection", "kotlin/MutableList", "kotlin/MutableSet",
    "kotlin/MutableMap", /* ...8 primitive array types... */,
    // The long "kotlin/collections/..." spelling, measured to also appear at real call sites:
    "kotlin/collections/Iterable", "kotlin/collections/Collection", "kotlin/collections/List",
    "kotlin/collections/Set", "kotlin/collections/Map", "kotlin/collections/Map.Entry",
    "kotlin/collections/Iterator", "kotlin/collections/MutableIterator", "kotlin/collections/ListIterator",
    "kotlin/collections/MutableListIterator", "kotlin/collections/MutableIterable",
    "kotlin/collections/MutableCollection", "kotlin/collections/MutableList",
    "kotlin/collections/MutableSet", "kotlin/collections/MutableMap",
)

/** Members of [KOTLIN_BUILTIN_CLASSIFIERS] that are interfaces; they never resolve, so their kind is known
 *  by name. */
private val KOTLIN_BUILTIN_INTERFACES: Set<ClassName> = setOf(
    "kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation",
    "kotlin/Iterable", "kotlin/Collection", "kotlin/List", "kotlin/Set", "kotlin/Map",
    "kotlin/MutableIterable", "kotlin/MutableCollection", "kotlin/MutableList", "kotlin/MutableSet",
    "kotlin/MutableMap",
    "kotlin/collections/Iterable", "kotlin/collections/Collection", "kotlin/collections/List",
    "kotlin/collections/Set", "kotlin/collections/Map", "kotlin/collections/Map.Entry",
    "kotlin/collections/Iterator", "kotlin/collections/MutableIterator", "kotlin/collections/ListIterator",
    "kotlin/collections/MutableListIterator", "kotlin/collections/MutableIterable",
    "kotlin/collections/MutableCollection", "kotlin/collections/MutableList",
    "kotlin/collections/MutableSet", "kotlin/collections/MutableMap",
)
```

`classifierRef` (`MetadataTypeMapper.kt:246-293`), the function `KmType.toKotlin()` delegates to for every
*ordinary* type reference, already short-circuits `index.resolve` entirely for anything in
`KOTLIN_BUILTIN_CLASSIFIERS` (`name.isKnownUnbackedBuiltin()`, line 260), with zero diagnostic, and already
sets `isInterface = name in KOTLIN_BUILTIN_INTERFACES` for the unresolved case (line 274) — i.e. this exact
problem is **already solved, correctly, for every other use of these same names** (a method parameter typed
`List<T>`, a property typed `Map<K, V>`, a generic argument). This is direct, HIGH-confidence proof that
once a `kotlin.collections.List` supertype candidate is admitted into `superInterfaces` at all, the
*rest* of the pipeline (the very same `it.type.toKotlin()` call) needs zero further change.

The mapper layer (`KotlinToScala3Mapper.kt`) confirms the final leg, uniformly across every declaration
shape that has a `superInterfaces` list (verified by direct read — `mapClassDef` at line 1028,
`mapEnumClass` at line 708, `mapObjectDef` at line 1309):
```kotlin
// Source: KotlinToScala3Mapper.kt:1028-1031 (mapClassDef; mapEnumClass/mapObjectDef are identical in shape)
val mappedInterfaces = superInterfaces.map { ref ->
    ref.refuseAndAbortIfUnrepresentable("class", fullName)
    ref.toScala3()
}
```
`ref.toScala3()` is `Scala3TypeMapping.toScala3`, keyed by the SAME `BUILTINS` table
(`kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:69-106`) which **already contains**
every one of COLL-01's named classifiers, mapped to the correct `java.util.*` `Scala3TypeRef`:
```kotlin
// Source: Scala3TypeMapping.kt:93-105 (the exact entries this phase's fix needs, already present)
"kotlin.collections.Collection" to Scala3TypeRef("java.util", "Collection"),
"kotlin.collections.MutableCollection" to Scala3TypeRef("java.util", "Collection"),
"kotlin.collections.List" to Scala3TypeRef("java.util", "List"),
"kotlin.collections.MutableList" to Scala3TypeRef("java.util", "List"),
"kotlin.collections.Set" to Scala3TypeRef("java.util", "Set"),
"kotlin.collections.MutableSet" to Scala3TypeRef("java.util", "Set"),
"kotlin.collections.Map" to Scala3TypeRef("java.util", "Map"),
"kotlin.collections.MutableMap" to Scala3TypeRef("java.util", "Map"),
```
`unrepresentableReason` (the function `refuseAndAbortIfUnrepresentable` consults) already returns `null`
(representable) for every `BUILTINS` entry — proven today by the fact that an ordinary `List<T>` parameter
already compiles correctly. **No new entry, in any of these three tables, is needed.** This directly
answers the task's own question: the fix does NOT need a new hardcoded mapping table — it needs to *reuse*
`MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`, a sibling table in the SAME module that already names every
one of these classifiers correctly, one level up from where `Scala3TypeMapping.BUILTINS` consumes them.

(Note: a THIRD, independent, already-correctly-working table for this exact classifier family exists —
`InheritedPropertyNames.BUILTIN_JVM_CLASSES`, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt:53-84`
— used only for ABSTRACT-PROPERTY-OVERRIDE detection (deciding `KPropertyDecl.isOverride`), a different,
already-unaffected mechanism; see "Common Pitfalls" and "Regression Fixture Design" below for why this
means the SC3 negative control is already safe by construction, not something this phase needs to newly
guarantee.)

## Concrete Fix Mechanism Proposal

### Fix (COLL-01): recognize the `kotlin.collections.*` built-in-interface family by name, mirroring the existing `kotlin/Enum` precedent

**File 1:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt`
**Exact target:** line 124, `private val KOTLIN_BUILTIN_INTERFACES` → widen to `internal val`
(zero other change to this file; the set's own contents are already complete and correct).

**File 2:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`
**Exact target:** the supertype-candidate `when` block, lines 123-159 (quoted above in full).

**Mechanism:**
```kotlin
// New file-level constant, placed near PRIMITIVE_BOX_DESCRIPTORS at the top of MetadataClassExtractor.kt.
// Deliberately NOT all of KOTLIN_BUILTIN_INTERFACES: this phase's own named scope (COLL-01,
// ROADMAP/REQUIREMENTS.md) is kotlin.collections.* only. kotlin/CharSequence, kotlin/Comparable, and
// kotlin/Annotation are the three KOTLIN_BUILTIN_INTERFACES entries OUTSIDE that family -- excluded here
// on purpose (see docs/FEATURE_PARITY.md's kotlinx-collections-immutable bullet, which names
// kotlin.CharSequence as the SAME dropped-supertype mechanism but an explicitly separate, still-open
// residual Phase 96 deferred, not this phase's COLL-01 list). A future generalization phase could widen
// this to the full KOTLIN_BUILTIN_INTERFACES set with no other change needed.
private val COLLECTION_SUPERTYPE_CLASSIFIERS: Set<ClassName> =
    KOTLIN_BUILTIN_INTERFACES - setOf("kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation")
```
```kotlin
// MetadataClassExtractor.kt's existing `when (val name = ...)` block -- ONE new branch inserted
// immediately after the existing "kotlin/Enum" branch, same shape, same precedent:
in COLLECTION_SUPERTYPE_CLASSIFIERS -> {
    // Same treatment as kotlin/Any and kotlin/Enum above: recognized by name alone, never resolved
    // through the classpath index, which can never succeed for one of these on any classpath, by
    // construction (COLL-01) -- see KOTLIN_BUILTIN_INTERFACES' own KDoc one file over.
    SupertypeCandidate(supertype, isInterface = true, isAny = false)
}

else -> {
    // unchanged
    ...
}
```

**Why this is the right signal, not a weaker/stronger alternative considered and rejected:**
- *Rejected: a brand-new hardcoded `kotlin.collections.* -> java.util.*` table local to
  `MetadataClassExtractor.kt`.* Would be the THIRD or FOURTH near-duplicate of a table that already exists
  twice in this exact module (`MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`,
  `InheritedPropertyNames.BUILTIN_JVM_CLASSES`) plus once more in `kettle-mapper`
  (`Scala3TypeMapping.BUILTINS`) — exactly the kind of drift the `project_kettle_builtins_table_incomplete`
  precedent warns about. Reusing `KOTLIN_BUILTIN_INTERFACES` (one visibility widening, zero new literal
  names) is the single-source-of-truth choice; the actual `-> java.util.*` mapping itself is never needed
  inside `MetadataClassExtractor` at all — `isInterface = true` is the only fact this call site needs, and
  `Scala3TypeMapping.BUILTINS` (unmodified) already does the java.util.* translation downstream.
- *Rejected: blanket-admit the FULL `KOTLIN_BUILTIN_INTERFACES` set (including `CharSequence`/`Comparable`/
  `Annotation`) as supertype candidates too.* Would silently fix a second, adjacent, but explicitly
  out-of-scope mechanism Phase 96 already named as a *separate* residual with no requirement ID of its own
  yet — scope creep this phase's own ROADMAP goal text does not authorize (the goal names
  `kotlin.collections.*` specifically). The excluded three names stay routed through the EXISTING (also
  unchanged) `else` branch, i.e. their current (broken, but out-of-scope) behavior is preserved exactly.
- *Rejected: call `MetadataTypeMapper.isKnownUnbackedBuiltin()` directly instead of reusing
  `KOTLIN_BUILTIN_INTERFACES`.* `isKnownUnbackedBuiltin()` answers "never resolvable at all" (true for
  primitives, arrays, `String`, etc. too) — admitting a primitive or `String` as an interface SUPERTYPE
  candidate would be nonsensical (Kotlin syntactically cannot declare `class Foo : Int`) and risks an
  unintended, unreviewed behavior change for names this phase never measured as a real supertype shape.
  `KOTLIN_BUILTIN_INTERFACES` is the narrower, already-correct "and specifically an interface" subset this
  call site actually needs.

**No new module dependency needed:** `MetadataClassExtractor.kt` and `MetadataTypeMapper.kt` are already in
the same package (`dev.kettle.metadata`) and same module (`kettle-metadata-frontend`); only the one
visibility widening is needed for cross-file access (Kotlin's `private` top-level declarations are
file-scoped, not package-scoped — same-package access across files requires `internal`, which is also
exactly the visibility `toAsmInternalName()` already uses for the identical cross-file reason, per that
function's own KDoc in `MetadataClassExtractor.kt:490-493`).

**Flip the 2 existing pinned-gap tests:** Once the fix lands,
`KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`'s two gap tests must be changed per each test's
own KDoc:
- `` `BuilderProbe gap -- Builder add and PersistentList size are unreachable...` ``: per its own KDoc
  ("When this tripwire fails the gap is fixed: restore `base.builder().apply { add(4) }.build()` as the
  probe's own growth mechanism ... and restore a direct `grown.size()` value assertion (expected `4`)"),
  restore `builder().add(4).build()` as the real growth idiom (this ALSO means `BuilderProbe`'s own earlier
  adapted assertion, which fell back to `PersistentList.add(E)` because the plan's originally-named
  `builder()`/`add()`/`build()` idiom was unreachable, can be restored to its originally-intended mechanism
  too — the planner should re-read `91-01-SUMMARY.md`'s own note on this before deciding whether to keep
  both probes or consolidate).
- `` `MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable...` ``: per its own
  KDoc ("restore `m.containsKey(\"y\").toString() + \"|\" + m2.get(\"x\").toString() + \"|\" +
  m2.get(\"y\").toString()` as a direct value assertion (expected `\"false|1|2\"`)"), restore that exact
  value assertion.

Both flips need the test methods renamed away from "gap"/"unreachable" naming (mirroring Phase 95/97/98's
own precedent of renaming a flipped pinned-gap test) and the `assertFalse(result.success, ...)` /
error-text assertions replaced with the normal `assertTrue(result.success, ...)` + `ConsumerJarOracle.run`
value-assertion shape every other probe in this same file already uses (`BuilderProbe`, `MutateProbe`).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Deciding whether a supertype classifier is a known, `.class`-less Kotlin built-in interface | A new literal name list / new `kotlin.collections.* -> java.util.*` table inside `MetadataClassExtractor` | `MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES` (widened to `internal`), filtered to exclude the 3 non-collections entries | Already exists, already correct, already proven for the identical names at the ordinary-type-reference layer; a fourth hand-rolled near-duplicate across this module+`kettle-mapper` is exactly the drift `project_kettle_builtins_table_incomplete` already flags as a standing concern. |
| Translating an admitted `kotlin.collections.List` supertype candidate to its real `java.util.List` Scala type | A new translation step inside `MetadataClassExtractor`/the mapper | The EXISTING, unmodified `Scala3TypeMapping.BUILTINS` table, already consulted by `superInterfaces.map { ref.toScala3() }` for every class/enum/object shape | Already correctly contains every one of COLL-01's named classifiers; this phase needs the candidate to simply REACH that existing call, not a new one. |

**Key insight:** This phase's entire fix is "admit a supertype candidate at a gate it currently never
passes, using a name-recognition precedent (`kotlin/Enum`) and a sibling table
(`KOTLIN_BUILTIN_INTERFACES`) that already exist in this exact file/module" — not "invent new
classification or translation logic." Any task that proposes a new `-> java.util.*` mapping table, anywhere,
is duplicating work three other tables in this codebase already do correctly.

## Common Pitfalls

### Pitfall 1: Assuming the abstract-property-override-detection path (`isOverride`) also needs this fix
**What goes wrong:** It is tempting to assume `InheritedPropertyNames` (which decides whether a locally
declared property genuinely overrides an inherited one, feeding `KClassDecl`'s own `isOverride` flag) shares
the same bug, since it also walks `kmClass.supertypes` and could plausibly hit the same
unresolved-classifier wall.
**Why it happens:** Same superficial shape (`kmClass.supertypes.forEach { ... }`), same classifier names.
**How to avoid:** Read `InheritedPropertyNames.kt:53-84,98-106` directly (done in this research) — it
already maps every `kotlin.collections.*` built-in name (short AND long form) to its real backing
`java.util.*`/`java.lang.*` JVM class via its own, THIRD, independent `BUILTIN_JVM_CLASSES` table, then
resolves and walks THAT real class's real no-arg methods via `index.resolve` (which succeeds, because
`java.util.List` genuinely does have a physical `.class` file, unlike `kotlin.collections.List`). This path
is **already correct today** and is completely independent of `MetadataClassExtractor`'s broken
supertype-candidate loop. This phase's fix changes nothing about it, and nothing about it needs changing.
**Warning signs:** A task that proposes touching `InheritedPropertyNames.kt` for COLL-01 is solving an
already-solved problem and risks introducing a regression in a currently-correct, differently-tested path.

### Pitfall 2: Widening the fix beyond `kotlin.collections.*` and silently fixing the CharSequence/Function1 residual too
**What goes wrong:** Since `KOTLIN_BUILTIN_INTERFACES` conveniently also contains `kotlin/CharSequence`,
`kotlin/Comparable`, and `kotlin/Annotation`, it is tempting to just reuse the WHOLE set directly as the new
branch's condition (no filtering), which would also silently start fixing the `CharSequence`/`Function1`
upcast residual Phase 96 explicitly flagged as separate and un-owned.
**Why it happens:** Filtering out 3 names feels like unnecessary extra code when the unfiltered set would
"just work" for COLL-01's own named cases too.
**How to avoid:** Explicitly subtract the 3 non-collections names (`COLLECTION_SUPERTYPE_CLASSIFIERS` above)
and cite why in a comment — keeps this phase's diff auditable against its own named requirement, and keeps
`CharSequence`/`kotlin.Function1` (which is NOT even in `KOTLIN_BUILTIN_INTERFACES` at all — it is a
`KmClassifier.Class` named `kotlin/Function1`, not generalized by this fix either way) available as a
clean, separately-scoped future fix rather than an undocumented side effect of this one.
**Warning signs:** A diff that references `KOTLIN_BUILTIN_INTERFACES` with no `- setOf(...)` subtraction, or
a FEATURE_PARITY.md edit in this phase that also closes the `CharSequence`/`Function1` bullet.

### Pitfall 3: Forgetting `primitiveBoundOverridePositions`'s own cross-class read degrades gracefully, not silently wrong
**What goes wrong:** `MetadataClassExtractor.kt:175-182` ALSO iterates `candidates.filter { !it.isAny &&
it.isInterface }` and calls `index.kmClassOf(name.toAsmInternalName())` per candidate to detect
primitive-bound generic-return overrides. For a newly-admitted `kotlin.collections.List` candidate, this
call will return `null` (there genuinely is no Kotlin-authored `KmClass` for it to find), which the
existing code already treats as "no signal" (`emptySet()`), not a crash or a wrong answer.
**Why it happens:** Easy to assume any new candidate needs new handling everywhere it is consumed.
**How to avoid:** No action needed — this is the one place the existing code's own comment
(`MetadataClassExtractor.kt:172-174`: "A non-Kotlin-authored or genuinely unresolvable interface
(`kmClassOf == null`) yields no signal for that interface — not a refusal") already documents the exact
degrade-gracefully behavior this phase's new candidates will also hit. Confirm with a regression assertion
(no crash, no spurious primitive-bound-override flag) rather than adding new logic.
**Warning signs:** A task that adds a new branch inside `primitiveBoundOverridePositions` or its caller for
"the built-in collection case" is solving a problem that does not exist.

## Regression Fixture Design (SC2/SC3)

SC2 requires a bare regression fixture generalizing the fix across at least two of the six-or-seven named
classifiers `kotlinx-collections-immutable` itself does not exercise. SC3 requires a negative control
proving an explicitly, directly declared member on the same type stays correctly visible, with zero
shadowing/double-counting.

**What the real library already exercises** (confirmed via `91-EVIDENCE-kotlinx-collections-immutable.md`'s
own measured diagnostics plus the real-library proof's own call sites): `kotlin.collections.MutableList`
(`PersistentList.Builder.add`), `kotlin.collections.Collection` (`PersistentList.size`), and
`kotlin.collections.Map` (`PersistentMap.containsKey`/`.get`). **Not exercised by any value-asserted call
site today**: `kotlin.collections.List`, `kotlin.collections.Set`, `kotlin.collections.MutableMap`,
`kotlin.collections.MutableSet` — any two of these four satisfy SC2's "at least two... this library does
NOT itself exercise."

**Recommended fixture shape — mirrors the REAL bug's own real shape exactly**: in real
`kotlinx-collections-immutable`, `PersistentList.Builder` is itself an **interface** extending
`kotlin.collections.MutableList<E>` with zero local redeclaration of most `MutableList` members — this is
*why* the bug manifests (a concrete *class* implementing `List` directly would be rejected by `kotlinc`
itself unless every abstract member is implemented, which would route around this bug, not exercise it). A
synthetic regression fixture must therefore ALSO be an interface, not a class:

```kotlin
// New fixture source -- recommended home: extend the EXISTING kettle-testkit `coreFixture` Kotlin source
// set (kettle-testkit/src/coreFixture/kotlin/kettle/core/), already consumed by
// MetadataClassExtractionTest.kt via `coreFixtureJar`/`ClasspathIndex.of(listOf(coreFixtureJar,
// kotlinStdlibJar))` -- lowest-cost option, zero new Gradle sourceSet/configuration/Jar-task wiring needed
// (contrast Phase 98's own "new plainOnlyFixture sourceSet" Wave 0 gap, which was needed there because NO
// existing fixture had the right shape at all; here, coreFixture's existing wiring is already sufficient).
package kettle.core

/** Zero local members -- every member (isEmpty/contains/get/size/...) is inherited SOLELY through the
 *  unresolved `kotlin.collections.List` supertype classifier (COLL-01 regression fixture, generalizing
 *  beyond kotlinx-collections-immutable's own exercised List/MutableList/Collection/Map). */
interface BareListSupertype<E> : List<E>

/** Same shape, a DIFFERENT one of the six named classifiers -- kotlinx-collections-immutable itself never
 *  exercises Set/MutableSet. */
interface BareSetSupertype<E> : Set<E>

/** Negative control (SC3): an explicitly, directly declared member on the SAME supertype shape must stay
 *  visible, correctly flagged as a genuine override, and not duplicated/shadowed by the fix above. */
interface ExplicitOverrideOnBareListSupertype<E> : List<E> {
    override val size: Int
}
```

**Unit-level assertions** (new test class or new methods in `MetadataClassExtractionTest.kt`, same pattern
as its own existing `` `EnglishGreeter partitions Greeter as a superInterface...` `` test):
1. `BareListSupertype`'s `decl.superInterfaces` contains exactly one entry:
   `KTypeRef(packageName = "kotlin.collections", simpleName = "List", isInterface = true, typeArguments =
   [typeParameter("E")])` (exact shape to confirm by a real extraction run, not assumed — `List`'s metadata
   spelling may surface as `kotlin/collections/List` or the short `kotlin/List` form; `classifierRef`
   already handles both identically, per `splitClassName`, so the resulting `KTypeRef.packageName` should be
   `"kotlin.collections"` either way per that function's own split logic — confirm directly).
2. Same assertion for `BareSetSupertype` → `Set`.
3. `diagnostics` (the shared `MetadataDiagnostics` instance) carries **zero** "unresolved supertype
   classifier" entries whose subject is `List` or `Set` for these two classes (today, before the fix, this
   assertion would fail — exactly the RED half of a RED/GREEN pair).
4. `ExplicitOverrideOnBareListSupertype`'s `decl.properties` contains **exactly one** `size` property
   (`decl.properties.count { it.name == "size" } == 1`), and that property's `isOverride` is `true` — this
   assertion should ALREADY pass even before the fix (per Pitfall 1 above, `InheritedPropertyNames` is
   independent), so it functions as a pre-existing-correctness control, not a RED/GREEN pair; it must stay
   green across the fix, proving zero regression/double-counting.

**End-to-end generalization proof**: the REAL end-to-end (real `scalac -Werror` + real JVM execution) proof
for the fix's generality already exists at the real-library layer — flipping the two pinned-gap tests in
`KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt` (SC1/SC4) already proves THREE of the six named
classifiers end-to-end (`MutableList`, `Collection`, `Map`). The unit-level fixture above, covering `List`
and `Set`, closes SC2's own "at least two classifiers the real library does not exercise" requirement
without needing a second real-published-jar sweep or a new scalac-level fixture — consistent with this
phase's own narrow scope (one bug, one mechanism, reuse existing test infrastructure wherever it already
fits).

## Code Examples

### The exact bug, current HEAD (verbatim, confirmed by this session's read)
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:147-158
else -> {
    val resolved = index.resolve(name.toAsmInternalName())
    if (resolved == null) {
        diagnostics.skip(
            name,
            "unresolved supertype classifier on the classpath",
        )
    } else {
        SupertypeCandidate(supertype, isInterface = resolved.isInterface, isAny = false)
    }
}
```

### The sibling table this fix reuses (already correct, already proven, zero change to its contents)
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt:124-153
// (widen `private val` to `internal val` -- the only change to this file)
private val KOTLIN_BUILTIN_INTERFACES: Set<ClassName> = setOf(
    "kotlin/CharSequence", "kotlin/Comparable", "kotlin/Annotation",
    "kotlin/Iterable", "kotlin/Collection", "kotlin/List", "kotlin/Set", "kotlin/Map",
    "kotlin/MutableIterable", "kotlin/MutableCollection", "kotlin/MutableList", "kotlin/MutableSet",
    "kotlin/MutableMap",
    "kotlin/collections/Iterable", "kotlin/collections/Collection", "kotlin/collections/List",
    "kotlin/collections/Set", "kotlin/collections/Map", "kotlin/collections/Map.Entry",
    "kotlin/collections/Iterator", "kotlin/collections/MutableIterator", "kotlin/collections/ListIterator",
    "kotlin/collections/MutableListIterator", "kotlin/collections/MutableIterable",
    "kotlin/collections/MutableCollection", "kotlin/collections/MutableList",
    "kotlin/collections/MutableSet", "kotlin/collections/MutableMap",
)
```

### The two pinned-gap tests' own restoration targets (measured, Phase 91, verbatim from their own KDoc)
```
// Source: KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt:200-202 (BuilderProbe gap)
restore `base.builder().apply { add(4) }.build()` as the probe's own growth mechanism
restore a direct `grown.size()` value assertion (expected `4`)

// Source: KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt:291-293 (MapProbe gap)
restore `m.containsKey("y").toString() + "|" + m2.get("x").toString() + "|" + m2.get("y").toString()`
as a direct value assertion (expected `"false|1|2"`)
```

### The downstream translation this fix needs zero change to (already correct, already present)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:93-100
"kotlin.collections.Collection" to Scala3TypeRef("java.util", "Collection"),
"kotlin.collections.MutableCollection" to Scala3TypeRef("java.util", "Collection"),
"kotlin.collections.List" to Scala3TypeRef("java.util", "List"),
"kotlin.collections.MutableList" to Scala3TypeRef("java.util", "List"),
"kotlin.collections.Set" to Scala3TypeRef("java.util", "Set"),
"kotlin.collections.MutableSet" to Scala3TypeRef("java.util", "Set"),
"kotlin.collections.Map" to Scala3TypeRef("java.util", "Map"),
"kotlin.collections.MutableMap" to Scala3TypeRef("java.util", "Map"),
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Supertype-candidate admission: every classifier except `kotlin/Any`/`kotlin/Enum` must resolve via `ClasspathIndex.resolve`, or is silently dropped (negative-only, classpath-presence signal) | Supertype-candidate admission additionally recognizes the `kotlin.collections.*` built-in-interface family by name (reusing `MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`), admitting it without ever attempting a resolve that can never succeed | This phase (proposed) | A member a Kotlin interface inherits only through one of these supertypes becomes visible and correctly callable from a real Scala 3 consumer, matching the real JVM bytecode, which already implements the equivalent `java.util.*` interface directly. |

No external library/ecosystem "state of the art" applies — this is Kettle's own internal metadata front-end,
not a third-party API surface. The one genuinely external fact this research leaned on (verified via
`javap -p` in Phase 91's own evidence, re-confirmed by this session's read of the mapper's existing
`BUILTINS` table and `InheritedPropertyNames`' independent corroboration) is that `kotlin.collections.*`'s
compiler-built-in-to-`java.util.*` mapping is a fixed, stable, long-standing Kotlin/JVM compilation fact,
not something that drifts across Kotlin compiler versions.

## Open Questions

1. **Does the ROADMAP/REQUIREMENTS "six" vs. "seven" classifier-count mismatch need resolving before
   planning?**
   - What we know: `ROADMAP.md`'s own Phase 99 Goal text and `REQUIREMENTS.md:56-57`'s COLL-01 wording both
     literally enumerate SEVEN names (`Collection, List, Map, Set, MutableList, MutableMap, MutableSet`),
     but SC2's own wording says "all **six** named `kotlin.collections.*` classifiers." Separately, Phase
     91's own measured diagnostics additionally show `MutableCollection` (an EIGHTH name) as unresolved for
     this exact library, though neither ROADMAP nor REQUIREMENTS names it.
   - What's unclear: Whether "six" is a drafting slip (most likely, since the enumerated list is clearly
     seven items) or whether one of the seven was meant to be excluded from SC2's generalization claim.
   - Recommendation: Immaterial to the fix mechanism itself — the recommended `COLLECTION_SUPERTYPE_
     CLASSIFIERS` constant (`KOTLIN_BUILTIN_INTERFACES` minus the 3 non-collections entries) is a STRICT
     SUPERSET of all eight names (it also includes `Iterable`/`MutableIterable`/`Iterator`/`MutableIterator`/
     `ListIterator`/`MutableListIterator`/`Map.Entry`/`MutableMap.MutableEntry` for free, at zero extra
     cost), so the fix satisfies every count anyone might have meant. The planner should simply not block on
     this and may note the drafting slip in passing when closing the phase.

2. **Should `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`'s `BuilderProbe` (the currently-
   passing test that fell back to `PersistentList.add(E)` because `builder().add()` was unreachable) be
   restored to the ORIGINALLY-named `builder()`/`add()`/`build()` idiom once this fix lands, consolidated
   with the flipped gap test, or left alongside it as a second, now-redundant-but-harmless probe?**
   - What we know: `91-01-SUMMARY.md` explicitly documents the fallback was itself a deliberate, disclosed
     adaptation ("adapt passing assertions to an EQUALLY real... alternate member... rather than silently
     failing the whole suite") made ONLY because the originally-named mechanism was unreachable. Once it
     becomes reachable, the original reason for the adaptation disappears.
   - What's unclear: Whether removing/consolidating counts as "touching" a test this phase's own scope
     guard (below) says not to touch unnecessarily, versus whether restoring the ORIGINALLY-intended idiom
     is itself part of satisfying SC1 (which explicitly names `PersistentList.Builder.add` — the exact
     member `BuilderProbe`'s fallback currently avoids calling at all).
   - Recommendation: The planner should treat SC1's four named call sites as the hard requirement (all four
     must become real, value-asserted calls) and treat the EXISTING `BuilderProbe`/`MutateProbe` tests
     (currently passing, not pinned-gap) as free to keep unchanged, OR to additionally exercise
     `builder().add()` now that it works — whichever the planner judges cheaper — but the two PINNED-GAP
     tests' own flips are the non-negotiable minimum for SC1/SC4.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 via Gradle; direct JVM-side assertions for `kettle-metadata-frontend`'s own unit-level regression fixture (no scalac needed there — mirrors `MetadataClassExtractionTest.kt`'s existing pattern); `ScalaOracle`/`ConsumerJarOracle` real scalac 3.9.0 (`-Werror`) + real JVM execution for the kotlinx-collections-immutable real-library proof (flipping the 2 pinned-gap tests) |
| Config file | None dedicated for the fix itself. The new synthetic fixture (`BareListSupertype`/`BareSetSupertype`/`ExplicitOverrideOnBareListSupertype`) is recommended to live in the EXISTING `kettle-testkit/src/coreFixture/kotlin/kettle/core/` source set (already wired into `kettle-metadata-frontend`'s tests via `coreFixtureJar`, zero new Gradle configuration needed — see `MetadataClassExtractionTest.kt`'s own existing constructor-level wiring) |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*" --rerun` (the fix + the new unit-level fixture/assertions) / `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` (the real-jar proof, flipped gap tests, single Scala leg currently per `gradle.properties:19-20`) |
| Full suite command | `./gradlew :kettle-model:test :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-consumer:test :kettle-compiler-plugin:test :kettle-testkit:test --continue` |
| Estimated runtime | Quick commands: well under 5 minutes each (no new real-library resolution; `kotlinxCollectionsImmutableProbe`'s classpath is already fully resolved/wired since Phase 89). Full suite: comparable to Phase 98's measured baseline — this fix touches only `kettle-metadata-frontend`'s own class-extraction layer, a narrower blast radius than a mapper/emitter change, so no wider regression surface is expected beyond the module's own existing suite plus every `*RealLibraryConsumerProofTest` that implements a `kotlin.collections.*` interface directly (checked below under Scope Guards). |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COLL-01 | `BareListSupertype`/`BareSetSupertype` (new synthetic fixture, 2 of the classifiers kotlinx-collections-immutable itself does not exercise) extract with `List`/`Set` present in `superInterfaces`, zero "unresolved supertype classifier" diagnostic for them (SC2) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*"` (new assertions) | ❌ Wave 0 — new fixture source + new test methods |
| COLL-01 | `ExplicitOverrideOnBareListSupertype`'s explicitly-declared `size` stays a single, correctly-overriding property — zero regression/double-counting (SC3) | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*"` (new assertion) | ❌ Wave 0 — new fixture source + new test method (expected to pass even pre-fix, per Pitfall 1 — a stability control, not a RED/GREEN pair) |
| COLL-01 | `PersistentList.Builder.add`, `PersistentList.size`, `PersistentMap.containsKey`, `PersistentMap.get` all visible and correctly callable from a real Scala 3 consumer against the real published jar, real JVM (SC1) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` | ✅ exists (flip the two pinned-gap `@Test` methods per their own KDoc restoration targets, quoted above) |
| COLL-01 | `PersistentList.add(E)`/`PersistentMap.put` (explicitly declared, not inherited) remain unaffected — zero regression (part of SC3) | real-library consumer proof | `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun` | ✅ exists (`BuilderProbe`/the `put` call inside the flipped `MapProbe` test already assert this; no new file needed) |
| COLL-01 | Both Scala 3 matrix legs pass the real, value-asserted proof touching all four named call sites (SC4) | real-library consumer proof | same command as SC1; `-PscalaTestVersion=` override once the matrix diverges (currently both legs are `3.9.0`, per `gradle.properties:19-20`) | ✅ exists (same flipped test file; no second-leg-specific work needed today) |

### Sampling Rate

- **Per task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtraction*"` for
  the fix + unit fixture; `./gradlew :kettle-testkit:test --tests "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*" --rerun`
  for the real-jar flip.
- **Per wave merge:** both quick commands above together, plus
  `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` (confirm `BUILTINS`/`unrepresentableReason`
  genuinely untouched — this phase should produce a zero-diff on that file).
- **Phase gate:** the full suite command above, green before `/gsd:verify-work`. Clear
  `~/.kettle/consumer-cache` before the gate (a stale cached derived jar for kotlinx-collections-immutable
  from a PRE-fix run would mask a RED→GREEN flip — the same caution Phase 97/98's own research already name
  for other real-library jars).

### Wave 0 Gaps

- [ ] The new synthetic fixture source itself —
  `kettle-testkit/src/coreFixture/kotlin/kettle/core/` (a new file, e.g. `CollectionSupertypes.kt`):
  `BareListSupertype<E> : List<E>`, `BareSetSupertype<E> : Set<E>`,
  `ExplicitOverrideOnBareListSupertype<E> : List<E> { override val size: Int }` — zero new Gradle
  sourceSet/configuration/Jar-task wiring needed (reuses `coreFixtureJar`, already wired into
  `kettle-metadata-frontend`'s test classpath).
- [ ] New test methods in `MetadataClassExtractionTest.kt` (or a new sibling test class in the same package)
  asserting the 4 unit-level facts in "Regression Fixture Design" above (2 RED/GREEN generalization
  assertions for `List`/`Set`, 1 zero-diagnostic assertion, 1 stability-control assertion for the explicit
  override).
- [ ] `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`'s 2 existing pinned-gap `@Test` methods
  need to be flipped from tripwire assertions to the real value assertions each one's own KDoc already
  names — a plan-time edit to an EXISTING file (same precedent as Phase 95/97/98's own flips of their
  respective real-library proof tests), not a new file.
- [ ] `docs/FEATURE_PARITY.md`'s existing kotlinx-collections-immutable Known-gap bullet (lines ~390-413)
  needs a closing edit once the fix lands — from "Measured, not yet fixed" framing to a closed/fixed
  framing, while PRESERVING the still-separate, still-open `CharSequence`/`Function1` residual note
  (out of this phase's scope — do not close that part of the bullet).

## Scope Guards

This phase must NOT touch:

- **The 5 pre-existing untracked phase directories** left by earlier phases: `.planning/phases/
  38-companion-surface-backing/`, `39-default-parameter-bridge-exposure/`,
  `40-generic-array-vararg-support/`, `40.1-query-facade-supertype-fix/`,
  `57-ergonomics-ground-truth-spikes-verdicts/`. Never stage them; never run `git add -A`/`git add .`.
- **Any other real-library proof test** besides `KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`
  — in particular, do not touch `ExposedCoreRealLibraryConsumerProofTest.kt` (Phase 97, closed),
  `MoshiKotlinRealLibraryConsumerProofTest.kt` (Phase 98, closed),
  `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (Phases 95/96, closed), or
  `KoinCoreRealLibraryConsumerProofTest.kt`/`KotlinLoggingRealLibraryConsumerProofTest.kt`/
  `KotlinxHtmlRealLibraryConsumerProofTest.kt` (Phases 100-102, not yet planned, independent per the
  ROADMAP's own "independent of Phases 95-98 and 100-102" framing). **Caveat worth flagging to the
  planner:** because this fix is a general front-end change (not a kotlinx-collections-immutable-specific
  patch), it may ALSO silently change behavior for any OTHER real-library proof test whose library directly
  implements one of the `kotlin.collections.*` built-in interfaces — the full-suite gate (above) is the
  safety net for this, and any such change found must be disclosed, not silently absorbed into this phase's
  own commit without comment.
- **Other `docs/FEATURE_PARITY.md` rows** — only the kotlinx-collections-immutable row is in scope for a
  disclosure edit, and only its member-visibility framing (not the separate `CharSequence`/`Function1`
  upcast-residual sentence Phase 96 added, which stays as-is).
- **`kotlin.CharSequence`/`kotlin.Function1`'s own dropped-supertype/upcast residual** — explicitly named by
  Phase 96 as the same mechanism family but NOT part of COLL-01's own classifier list; fixing it is scope
  creep for this phase (see Pitfall 2 and Open Question 1).
- **`InheritedPropertyNames.kt`** — already correct for this exact classifier family (see Pitfall 1); no
  change needed or wanted.
- **`Scala3TypeMapping.BUILTINS`/`unrepresentableReason`** (`kettle-mapper`) — already correct and already
  contains every needed entry; this phase's fix should produce a zero-diff on this file. A diff here is a
  signal the fix has drifted from the recommended mechanism.

## Sources

### Primary (HIGH confidence — direct measurement in this research session)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` — read in full;
  exact bug location confirmed (supertype-candidate loop, lines 123-159; the specific broken branch at
  147-158; the existing `kotlin/Any`/`kotlin/Enum` name-recognition precedent at 134-145;
  `primitiveBoundOverridePositions`' own graceful-degradation comment at 172-174, confirming Pitfall 3).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` — read in full;
  confirmed `KOTLIN_BUILTIN_CLASSIFIERS`/`KOTLIN_BUILTIN_INTERFACES` (lines 41-153) already correctly list
  every needed name, and `classifierRef` (lines 246-293) already correctly skips `index.resolve` and sets
  `isInterface` for them at the ordinary-type-reference layer — direct proof the downstream path needs no
  change.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt` — read in full;
  confirmed its own, third, independent `BUILTIN_JVM_CLASSES` table already correctly maps and resolves
  this classifier family via the real `java.util.*` class file, proving the abstract-property-override path
  is unaffected either way (Pitfall 1).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` — read lines 1-150; confirmed
  `BUILTINS` (lines 69-106) already contains every needed `kotlin.collections.* -> java.util.*` entry.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — grepped + read around lines
  690-730, 990-1045, 1295-1330; confirmed `superInterfaces.map { ref.toScala3() }` is applied uniformly
  across `mapClassDef`/`mapEnumClass`/`mapObjectDef`, so one fix point (the extractor) suffices for every
  declaration shape.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxCollectionsImmutableRealLibraryConsumerProofTest.kt`
  — read in full; confirmed the 2 current pinned-gap assertions and each one's own exact restoration-target
  KDoc.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataClassExtractionTest.kt` — read; confirmed
  the existing `coreFixtureJar`-driven unit-test pattern this phase's new fixture/assertions should follow,
  and confirmed `coreFixture`'s own existing wiring needs no new Gradle plumbing.
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/ClassifierRefNormalizationTest.kt` — read;
  confirmed this module's own stated precedent/convention ("drives the REAL... extractor... never a
  hand-built `KmClass`, except for... one isolating control") — the basis for recommending a real
  kotlinc-compiled fixture over a hand-built `KmClass`.
- Live Gradle run, this session: `./gradlew :kettle-testkit:test --tests
  "*KotlinxCollectionsImmutableRealLibraryConsumerProofTest*"` — BUILD SUCCESSFUL, all 5 tests PASS
  (confirming the 2 gap tests still reproduce the exact measured failure on current HEAD, after Phase 98).
- `git log --oneline -- .../MetadataClassExtractor.kt` — confirmed the file's last substantive touch
  (`864fe43c`) predates Phase 91 entirely; the one touch since (`aba4d270`, Phase 96-03) modified only
  DELEGATION-return/property-type boxing, a disjoint code path, not the supertype loop.
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-collections-immutable.md`,
  `91-01-SUMMARY.md`, `91-RESEARCH.md`, `91-VERIFICATION.md`, `91-GATE-EVIDENCE.md` — read/grepped in full;
  original measurement, exact diagnostic entries, exact failing call sites, exact verdict.
- `.planning/phases/96-kotlinx-serialization-json-interface-delegation-member-exposure/96-01-PLAN.md`,
  `96-03-PLAN.md`, `96-VALIDATION.md`, `96-GATE-EVIDENCE.md`, `96-03-SUMMARY.md`, `96-04-SUMMARY.md`,
  `96-RESEARCH.md` — grepped/read; confirmed Phase 96's own three-fold explicit deferral to "Phase 99 /
  COLL-01" and the explicit member-visibility-vs-upcast scope distinction.
- `docs/FEATURE_PARITY.md:390-413` — read; confirmed the committed disclosure, including Phase 96's own
  added residual note.
- `.planning/REQUIREMENTS.md:54-63`, `.planning/ROADMAP.md`'s Phase 99 section (read via `awk` range) — read;
  exact requirement/SC wording, including the six-vs-seven discrepancy (Open Question 1).
- `.planning/config.json` — confirmed `workflow.nyquist_validation: true`, so this Validation Architecture
  section is required.
- `gradle.properties:16-20` — confirmed both Scala matrix legs (`kettleScalaLtsVersion`,
  `kettleScalaLatestVersion`) are currently both `3.9.0`.
- `kettle-testkit/build.gradle.kts` (grepped `coreFixture`) — confirmed `coreFixture`'s existing
  sourceSet/configuration wiring and that it is already consumed by `kettle-metadata-frontend`'s tests with
  zero `kettle-metadata-frontend`-side Gradle change needed.

### Secondary (MEDIUM confidence)
- None needed — every claim in this research was directly verified against the repository's own source, a
  live test run, or the project's own prior-phase planning documents; no external/ecosystem research was in
  scope for this internal front-end bug.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Standard stack / architecture: HIGH — this is Kettle's own internal code; every claim is a direct file
  read or a live Gradle run, not an external-ecosystem judgment call.
- Fix mechanism: HIGH — reuses an already-existing, already-correct sibling table
  (`MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES`) proven correct for the identical names at a sibling call
  site, and an already-proven downstream pipeline (`Scala3TypeMapping.BUILTINS` + the uniform
  `superInterfaces.map { ref.toScala3() }` across every mapper entry point) with zero other change required.
- Regression fixture design: HIGH — the generalization fixture mirrors the real bug's own real shape
  (interface extending a built-in collection interface, zero local redeclaration) and reuses an existing,
  already-wired fixture source set (`coreFixture`) with zero new Gradle plumbing; the negative control is
  additionally corroborated as already-safe by an independent, already-correct, already-tested mechanism
  (`InheritedPropertyNames`), not merely assumed.
- Pitfalls: HIGH — all three are directly grounded in this session's own full reads of the relevant files'
  existing comments/logic, not speculation.

**Research date:** 2026-10-23
**Valid until:** 30 days (stable, internal-only engine-fidelity surface; no external library version drift
risk) — but invalidate immediately if any phase between now and planning touches
`MetadataClassExtractor.kt`, `MetadataTypeMapper.kt`, `InheritedPropertyNames.kt`, or
`Scala3TypeMapping.kt`.

## RESEARCH COMPLETE
