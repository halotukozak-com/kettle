# Phase 37: Lens & F-Bound Erasure Fixes - Research

**Researched:** 2026-09-12
**Domain:** Kettle's own Kotlin→Scala3/TASTY pipeline internals (`kettle-mapper` refuse guards,
`kettle-tasty-emitter`'s `Scala3TreePickler`/`RuntimeBackingSpec`/`JvmDescriptors`) — not an external library.
No Context7/WebSearch applies; every finding below is grounded by direct source reading and one real
`kotlinc`+`javap` measurement.
**Confidence:** HIGH (both fixes traced to exact call sites with existing, reusable mechanisms; erasure claim
independently re-measured, not just cited)

## Summary

Both LENS-01 and FBOUND-01 are narrow, already-diagnosed, mechanically well-understood fixes that reuse
machinery already present in the codebase — neither requires a new writer, a new model field, or new
plumbing invented from scratch.

**LENS-01** is a pure "thread an already-computed value one level deeper" fix. `Scala3TreePickler.defDef`
already receives the correct enclosing `Scala3ClassDef` as its own `owner` parameter (passed by
`pickleClass`'s `cls.methods.map { defDef(it, cls) }`), but its call to
`selfAwareConstructorLevelTypeParam(param, methodTypeParamLabels)` (used to pickle a method's own type
parameters and their bounds) drops that owner entirely — the function doesn't even accept an `owner`
parameter, and every bound-writer it calls (`upperBoundTreePicked`, `andTypePicked`, the lowerBound call)
hardcodes `owner = null`. That `null` is exactly what reaches `typeRef`'s `requireNotNull(owner)` throw
(line ~1146) when a bound is a bare type-parameter reference that isn't one of the method's own type
parameters (i.e. it names an ENCLOSING class's type parameter, http4k's `fun <R : OUT>` shape). Adding an
`owner: Scala3ClassDef?` parameter to `selfAwareConstructorLevelTypeParam`/`upperBoundTreePicked`/
`andTypePicked`, threading `defDef`'s own `owner` through, and passing it (instead of `null`) to the
lowerBound/upperBound `selfAwareTypeRef` calls is the complete pickler-side fix — `typeRef`'s own existing
`enclosing`-qualification branch (the exact mechanism `identTpt`/`ownerReference` already use for an
ordinary enclosing-class-type-parameter reference) then does the rest, unchanged. This is byte-identical for
every currently-working shape: the `owner` parameter is provably unreachable in `descriptorOf`/`typeRef`'s
non-type-param branches, so nothing except the exact previously-throwing case changes.

**FBOUND-01** requires bound information to reach `JvmDescriptors.descriptorOf`/`JvmErasure.descriptorOf`,
which today erase ANY bare type-parameter reference to `Ljava/lang/Object;` unconditionally — the bound
lives on `Scala3TypeParam`, not on the `Scala3TypeRef` `descriptorOf` receives, so the ref alone cannot know
its own bound. A real, fresh measurement (`kotlinc` + `javap`, this session) confirms `fun <T :
Comparable<T>> maxOf(a: T, b: T): T` erases to
`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` — i.e. a bounded type parameter erases
to its (first) bound's own raw erasure, exactly what `descriptorOf`'s existing applied-type-erasure branch
already produces for `Comparable<T>` once type arguments are dropped (no new erasure rule needed, only a
name→bound lookup). The minimal fix threads a `typeParamBounds: Map<String, Scala3TypeRef>` (built from
`def.typeParams.associate { it.name to it.upperBound }`) into `descriptorOf`/`methodDescriptor`, used ONLY
when `ref.isTypeParamRef` and the name is found in the map. `RuntimeBackingSpec.kt`'s method-forwarder call
site (~line 691-699, `objectDef.methods`'s facade forwarder descriptor) is the one call site that needs to
pass this map for FBOUND-01's stated scope (a bounded METHOD type parameter); every other `descriptorOf`
caller (ctor descriptors, `kettle-mapper`'s DEFARG-02 collision guard) can keep the default (empty map,
unchanged `Object` erasure) since the ROADMAP wording and the existing regression fixture both scope this to
the method-forwarder case only.

**Both mapper refuses that currently intercept these constructs (`ENCLOSING_CLASS_TYPE_PARAM_BOUND` for
LENS-01, `FBOUNDED_METHOD_TYPE_PARAMETER` for FBOUND-01) are narrowly-scoped `if` blocks in
`KotlinToScala3Mapper.mapTypeParam` that can be deleted cleanly once their respective fix lands** — but
FBOUND-01's refuse must be narrowed, not deleted outright: it fires for ANY self-referencing bound
(single-bound `Comparable<T>` AND multi-bound `where T : Comparable<T>, T : Serializable`), while the real
fix (first-bound-only erasure) only covers the single-bound case — the multi-bound `erasedGlb`
divergence between Kotlin (picks the first bound) and Scala (`TypeErasure.erasedGlb`, lexicographic
tie-break) is a SEPARATE, still-unfixed problem (`15-02-SUMMARY.md` "Problem A"), explicitly out of this
phase's scope. The refuse must keep firing when `remainingBounds.size > 1`.

**Primary recommendation:** Fix LENS-01 first (pickler owner-threading, zero interaction with erasure); then
FBOUND-01 (erasure map-threading, independent files); flip the existing pinned negative tests
(`EnclosingClassTypeParamBoundRefusalTest.kt`, `FBoundAcceptanceTest.kt`'s `MaxOf` test,
`Http4kConsumerProofTest.kt`'s exact-three-refusals assertion) to positive in the same commits that remove
each refuse, per this project's own Phase-15 "flip, don't delete" convention; run the golden-byte-movement
gate (`./gradlew :kettle-tasty-emitter:test --rerun-tasks`, `UNEXPECTED: 0`) immediately after the pickler
change, before touching anything else.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**LENS-01's real target has shifted since v1.5 was scoped — IMPORTANT correction**
- Phase 36 (2026-09-12) discovered LENS-01 no longer throws at emission time. v1.4 Phase 31 already added a
  `kettle-mapper` `refuse(UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND, ...)` at
  `KotlinToScala3Mapper.kt:1620-1644` that silently intercepts this exact construct BEFORE it ever reaches
  `Scala3TreePickler`. REQUIREMENTS.md's LENS-01 wording ("no longer throws `IllegalArgumentException` at
  Kettle's emission time") is now already-trivially-true and NOT the actual goal. The real fix for this
  phase is: (a) thread the real enclosing-class `owner` into `defDef`'s type-param-bound pickling (the
  `requireNotNull(owner)` throw site is `Scala3TreePickler.kt:1146`, reached via `typeRef`'s
  `isTypeParamRef` branch when `owner` is hardcoded `null` in the `selfAwareConstructorLevelTypeParam` /
  `upperBoundTree` call chain — see `Scala3TreePickler.kt:987`, `997`, `1057`, `1079-1100`), so the
  construct actually EMITS a correct `TYPEREF <param> -> THIS -> TYPEREF <owner> -> ...` chain per the
  existing `identTpt`/`ownerReference` pattern already used for ordinary enclosing-class references
  (`Scala3TreePickler.kt:1149-1165`'s own comment describes exactly this mechanism for a DIFFERENT case —
  reuse it); and (b) remove or narrow the Phase 31 `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse at
  `KotlinToScala3Mapper.kt:1620-1644` so the construct is no longer silently skipped once it actually works.

**FBOUND-01's real target**
- `fun <T : Comparable<T>> maxOf(...)` erases the bounded method type param to `Object` in the module-facade
  forwarder's descriptor (`JvmErasure`-adjacent — see `kettle-mapper/src/main/kotlin/dev/kettle/mapper/
  JvmErasure.kt:64-79`'s `descriptorOf`, which returns `OBJECT_DESCRIPTOR` unconditionally for
  `ref.isTypeParamRef` at line 97, AND its documented byte-for-byte-duplicate sibling
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` — both must be kept
  in sync per `JvmErasure.kt`'s own KDoc). Root-caused in `.planning/milestones/v1.1-*/15-02-SUMMARY.md`
  (referenced by `unsupported-construct-triage.md` bucket A7). Research must determine: does real kotlinc
  erase a bounded method type parameter to the BOUND's own erasure (e.g. `Comparable`) rather than `Object`
  — measure against real compiled Kotlin bytecode (`javap`) before changing either `descriptorOf`.
- `KotlinToScala3Mapper.kt:1608-1616`'s existing `FBOUNDED_METHOD_TYPE_PARAMETER` refuse (adjacent to the
  LENS-01 refuse in the same function) also needs removing/narrowing once the erasure fix lands — same
  "refuse became obsolete once the real capability shipped" pattern as LENS-01.

**Fix ordering within the phase**
- Claude's discretion — research should determine whether LENS-01 (pickler owner-threading) or FBOUND-01
  (erasure/descriptor fix) is more independent/lower-risk to land first; they touch different files
  (`kettle-tasty-emitter`'s pickler vs `kettle-mapper`'s erasure + both `JvmErasure.kt`/`JvmDescriptors.kt`
  duplicate-pair) so likely no strict ordering constraint, but confirm during planning.

**Regression proof shape**
- Real `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}` (LENS-01) and a real bounded-method-
  type-parameter construct (FBOUND-01, e.g. Kotlin's own stdlib `maxOf`/`Comparable`-bounded generics, or a
  synthetic fixture matching real Kotlin's compiled shape if no clean real-library trigger exists) — rung-3:
  real derive → real scalac compile → real JVM execution, both Scala 3 matrix legs.
- Phase 36's own regression fixture (`PerUnitEmissionRobustnessTest.kt`, forged-`@kotlin.Metadata` trigger
  reaching the SAME `Scala3TreePickler.typeRef` `requireNotNull(owner)` throw site) documents an explicit
  "STALENESS MARKER" instructing Phase 37 to RE-POINT its trigger once this fix lands (never delete the
  `skipped.isNotEmpty()` assertions — Phase 36's per-unit-catch mechanism must still be exercised by SOME
  trigger after this phase removes the one it currently uses).

### Claude's Discretion
- Exact form of the pickler's owner-threading change (whether `defDef` itself gains a parameter, or the
  enclosing `Scala3ClassDef` is captured via existing pickler state)
- Whether `KotlinToScala3Mapper.kt`'s two refuses (lines ~1608-1616 and ~1620-1644) are deleted outright or
  narrowed to a smaller residual (e.g. keep a refuse for some deeper sub-case research doesn't cover)
- Exact regression fixture construction details for FBOUND-01

### Deferred Ideas (OUT OF SCOPE)
None new — the other five v1.5 requirements (COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02) are
already scoped to Phases 38-41; the broader fidelity-completeness backlog (A8/A9/A10, METALS-01,
kettle-runtime, comment de-slop) is already scoped OUT of v1.5.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| LENS-01 | A method/constructor type parameter whose bound references an enclosing class type parameter is supported end-to-end (real `org.http4k.lens.{LensExtractor,LensInjector,BiDiLens}`) | See "LENS-01 Mechanics" below: exact 4 call sites to change in `Scala3TreePickler.kt`, exact `owner` value each already has in scope, exact `KotlinToScala3Mapper.kt` refuse block (1620-1644) to remove, exact tests to flip (`EnclosingClassTypeParamBoundRefusalTest.kt`, `Http4kConsumerProofTest.kt`'s `expectedEnclosingBoundRefusals` assertion) |
| FBOUND-01 | A bounded method type parameter (`fun <T : Comparable<T>> maxOf(...)`) is no longer erased to `Object` in the module-facade forwarder's descriptor | See "FBOUND-01 Mechanics" below: real `javap`-measured target descriptor, exact `JvmDescriptors.kt`/`JvmErasure.kt`/`RuntimeBackingSpec.kt` call sites, exact `KotlinToScala3Mapper.kt` refuse block (1608-1618) to narrow (NOT delete — multi-bound case must stay refused), exact test to flip (`FBoundAcceptanceTest.kt`'s `MaxOf` test) |
</phase_requirements>

## LENS-01 Mechanics

### The throw site and why it fires

`Scala3TreePickler.kt:1123-1166`'s `typeRef` function:

```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:1123
private fun typeRef(ref: Scala3TypeRef, owner: Scala3ClassDef?, semantic: Boolean = false): ByteArray {
    requireSupportedReference(ref)
    if (ref.isApplied) return appliedType(ref, owner, semantic)
    val refOwner = ref.owner
    if (refOwner != null) { /* Scala3TypeRef's OWN owner chain -- never set for isTypeParamRef, see below */ }
    if (!ref.isTypeParamRef) { /* ordinary top-level/package-qualified type -- unaffected */ }
    val enclosing = requireNotNull(owner) {
        "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it"
    }
    // ... builds TYPEREF <ref> -> THIS -> TYPEREF <enclosing> -> ... (the SAME mechanism identTpt/
    // ownerReference already use for an ordinary enclosing-class type-parameter reference)
}
```

`Scala3TypeRef`'s own `init` block (`kettle-model/.../Scala3Tree.kt:53-69`) proves `ref.owner` (the
`Scala3TypeRef`'s OWN field, distinct from `typeRef`'s `owner: Scala3ClassDef?` PARAMETER) can NEVER be
non-null when `ref.isTypeParamRef` is true (`require(!(isTypeParamRef && owner != null))`). So for a bare
type-parameter reference, `typeRef` ALWAYS falls to the `requireNotNull(owner)` branch — the ONLY way to
avoid the throw is to pass a real `owner: Scala3ClassDef?` parameter into `typeRef` itself.

### `selfAwareTypeRef` already has the `owner` parameter — it's just fed `null`

`Scala3TreePickler.kt:1387-1396`:

```kotlin
private fun selfAwareTypeRef(
    ref: Scala3TypeRef, owner: Scala3ClassDef?, methodTypeParamLabels: Map<String, String>, semantic: Boolean = false,
): Picked {
    if (ref.isTypeParamRef) methodTypeParamLabels[ref.simpleName]?.let { label -> return selfReference(ref, label, wrapInIdentTpt = false) }
    if (ref.isApplied) return selfAwareApplied(ref, owner, methodTypeParamLabels, semantic)
    return plain(typeRef(ref, owner, semantic))  // <-- owner reaches typeRef HERE
}
```

If `ref.isTypeParamRef` is true but the name is NOT one of the current DEFDEF's own type parameters (i.e.
it's the enclosing class's `OUT`, not the method's own `R`), execution falls through to
`plain(typeRef(ref, owner, semantic))`. Threading a real `owner` here is the ENTIRE fix — `selfAwareTypeRef`
needs no other change.

### The four hardcoded-`null` call sites that need the real owner threaded in

All four are in `Scala3TreePickler.kt`, all reachable only via `defDef`'s type-parameter-bound pickling path:

```kotlin
// upperBoundTreePicked (line ~982-990)
private fun upperBoundTreePicked(param: Scala3TypeParam, methodTypeParamLabels: Map<String, String>): Picked =
    if (param.additionalUpperBounds.isEmpty()) {
        selfAwareTypeRef(param.upperBound, owner = null, methodTypeParamLabels)          // <- line 987
    } else {
        andTypePicked(listOf(param.upperBound) + param.additionalUpperBounds, methodTypeParamLabels)
    }

// andTypePicked (line ~993-1002)
private fun andTypePicked(refs: List<Scala3TypeRef>, methodTypeParamLabels: Map<String, String>): Picked =
    refs.drop(1).fold(selfAwareTypeRef(refs.first(), owner = null, methodTypeParamLabels)) { acc, r ->  // <- line 997
        lengthFramedPicked(TastyFormat.ANDtype(), concatPicked(listOf(acc, selfAwareTypeRef(r, owner = null, methodTypeParamLabels))))  // <- line 1000
    }

// selfAwareConstructorLevelTypeParam (line ~1079-1097)
private fun selfAwareConstructorLevelTypeParam(param: Scala3TypeParam, methodTypeParamLabels: Map<String, String>): Picked {
    val bounds = lengthFramedPicked(TastyFormat.TYPEBOUNDStpt(), concatPicked(listOf(
        selfAwareTypeRef(param.lowerBound, owner = null, methodTypeParamLabels),   // <- line 1088
        upperBoundTreePicked(param, methodTypeParamLabels),
    )))
    // ...
}
```

**Recommended fix shape:** add `owner: Scala3ClassDef?` as a parameter to `selfAwareConstructorLevelTypeParam`,
`upperBoundTreePicked`, and `andTypePicked` (threading it through each), and replace the four `owner = null`
literals with the threaded `owner`.

### `defDef` already has the correct value in scope — no new plumbing needed

`Scala3TreePickler.kt:464-467` (`defDef`'s own signature) already receives `owner: Scala3ClassDef?` as a
parameter, and `pickleClass` (line 155) calls `cls.methods.map { defDef(it, cls) }` — i.e. `defDef`'s `owner`
parameter IS the real enclosing `Scala3ClassDef` for every ordinary class method. `defDef` already uses this
exact `owner` value for `selfAwareTpt(cp.type, owner, ...)` (context params, line 491), `selfAwareTpt(rp.type,
owner, ...)` (receiver, line 518), `selfAwareTpt(param.type, owner, ...)` (own params, line 541), and
`selfAwareTpt(def.returnType, owner, ...)` (return type, line 630) — every OTHER position in `defDef` already
threads `owner` correctly. Only line 616's call, `selfAwareConstructorLevelTypeParam(param,
methodTypeParamLabels)`, drops it:

```kotlin
// Scala3TreePickler.kt:614-618 — the ONE defDef call site that needs to change
val typeParams =
    def.typeParams.map { param ->
        val picked = selfAwareConstructorLevelTypeParam(param, owner, methodTypeParamLabels)  // ADD `owner`
        picked.copy(labels = picked.labels + (methodTypeParamLabels.getValue(param.name) to 0))
    }
```

Note: `obj.methods.map { defDef(it, owner = null) }` (line 819, for plain-object/module methods) is
UNCHANGED — module methods have no enclosing class type parameters to reference, so `null` stays correct
there; this call site does not need to change and its behavior is not part of LENS-01's scope.

`primaryConstructor` (line 341-382) ALSO calls `selfAwareConstructorLevelTypeParam(param,
ctorTypeParamLabels)` (line 346) for a class's own constructor-level type parameters. **This call site should
keep passing `owner = null`** (once the signature changes) — `ctorTypeParamLabels` already covers every name
in `cls.typeParams`, so any bound referencing one of the class's OWN type parameters is already resolved via
the self-reference match inside `selfAwareTypeRef` before the `owner`-dependent branch is ever reached; a
class's primary constructor has no concept of an "outer, enclosing-beyond-itself" class in this pickler's
model (`pickleClass`/`primaryConstructor` take only `cls`, never an outer owner), so passing anything other
than `null` there would be semantically wrong. This asymmetry (defDef gets the real owner, primaryConstructor
keeps `null`) is intentional and low-risk — it is also exactly what Phase 37's regression-fixture
re-pointing (see below) should exploit.

### Byte-identity argument (why this is provably a zero-regression change for every existing shape)

Tracing `descriptorOf`... no, tracing `typeRef`'s OWN branches: the `owner: Scala3ClassDef?` parameter is
read in exactly ONE place — the `requireNotNull(owner)` branch, reached ONLY when `ref.isTypeParamRef` is
true AND (for `selfAwareTypeRef`'s callers) the name is NOT in `methodTypeParamLabels`. Every other branch
(`ref.isApplied`, `ref.owner != null`, `!ref.isTypeParamRef`) either never reads `owner` or reads a
DIFFERENT field (`ref.owner`, the `Scala3TypeRef`'s own field). Before Phase 37, this exact branch was
UNREACHABLE from `defDef`'s type-parameter bounds in production — the mapper's own `ENCLOSING_CLASS_TYPE_
PARAM_BOUND` refuse (see below) intercepts every real Kotlin source that would reach it. So threading a real
`owner` through changes behavior ONLY for the previously-mapper-refused shape; every currently-shipping
generic method (unbounded, or bounded by an ordinary non-enclosing type, or self-referencing its own type
parameter) is provably unaffected. This is the exact evidence the golden-byte-movement gate (see
"Validation Architecture") will re-confirm empirically.

### The mapper refuse to remove (`ENCLOSING_CLASS_TYPE_PARAM_BOUND`)

`KotlinToScala3Mapper.kt:1620-1644` — a self-contained `if` block:

```kotlin
if (ownerIsMethod && enclosingClassTypeParamNames.isNotEmpty()) {
    val offending = remainingBounds.firstNotNullOfOrNull { referencedEnclosingClassTypeParam(it, enclosingClassTypeParamNames) }
    if (offending != null) {
        refuse(UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND, "type parameter", "$ownerFullName.${param.name}", ..., ownerLocation)
        return null
    }
}
```

This block can be deleted cleanly — nothing downstream in `mapTypeParam` depends on it running. **However,
deleting it makes an entire upstream threading mechanism dead code**, which should also be removed for
cleanliness (Claude's Discretion: "deleted outright or narrowed"; full deletion is RECOMMENDED since
CONTEXT.md's own framing is "this refuse became obsolete, not merely narrower"):

- `KotlinToScala3Mapper.kt:772`: `val enclosingTypeParamNames = decl.typeParameters.map { it.name }.toSet()`
  (computed per-class, passed into `mapFunction`)
- `mapFunction`'s `enclosingClassTypeParamNames: Set<String> = emptySet()` parameter (line 1195) and its
  `ownEnclosingClassTypeParamNames` subtraction (line 1203, the same-name-shadowing guard)
- `mapTypeParam`'s `enclosingClassTypeParamNames: Set<String> = emptySet()` parameter (line 1540)
- The `referencedEnclosingClassTypeParam` helper function (lines 1670-1678)

`ownerIsMethod` (line 1539) is ALSO used by the FBOUND-01 refuse (line 1608) — do not remove it unless BOTH
refuses are removed/narrowed in the same pass and it becomes provably unused.

### Tests that MUST be flipped, not just left green

1. **`kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt`** — every
   "POSITIVE" test (asserts `encRefusals(result).size == 1`, e.g. `` `a class method type parameter bounded
   by the enclosing class's own type parameter is refused` ``, `` `an interface method type parameter bounded
   by the enclosing interface's own type parameter is refused -- the real LensInjector shape` ``, the
   nested-type-argument variant, and the shadow-but-still-references-a-different-param variant) must flip to
   assert the method NOW SURVIVES into `classDef.methods`/`traitDef.methods` and produces a `Scala3TypeParam`
   with the correct `upperBound`. The five "NEGATIVE" tests (guard must never fire) are already correct and
   need no change — they will continue to pass once the guard is deleted (an absent guard fires on nothing).
2. **`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt`** — the real,
   currently-GREEN, hard `assertEquals` at line 204-210 pins the refusal set to EXACTLY
   `setOf("org.http4k.lens.LensExtractor", "org.http4k.lens.LensInjector", "org.http4k.lens.BiDiLens")`. Once
   the refuse is removed, `actualEnclosingBoundRefusals` becomes EMPTY and this assertion goes RED by design
   — it MUST be updated (assert the set is now empty, or replace the check with a positive one: those three
   types now emit real `.tasty` and their generic methods survive). This is the most natural home for
   LENS-01's "confirmed fixed against real `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}`"
   acceptance evidence — consider strengthening this test (or a sibling test in the same file) with an actual
   compile/typecheck probe against one of these three real classes' now-generic method, mirroring this file's
   own `Http4kDataObjectConsumer`/`RoutingHttpHandlerProbe` pattern (real derive → `ConsumerJarOracle.compileAgainst`
   → optionally `ConsumerJarOracle.run`).
3. Two purely-descriptive, non-assertion "PRESENT/ABSENT marker" comment blocks
   (`RequestBodyConsumerProofTest.kt:167-188`, `KotlinxDatetimeConsumerProofTest.kt:233-249`) will silently
   flip their printed marker from PRESENT to ABSENT once the refuse is gone — these are NOT hard assertions
   and require no code change, only awareness that the printed evidence text will differ (harmless).

## FBOUND-01 Mechanics

### Real measurement (this session, `kotlinc` + `javap`, not assumed)

```kotlin
object Probe {
    fun <T : Comparable<T>> maxOf(a: T, b: T): T = if (a > b) a else b
}
```

Compiled with local `kotlinc` (`/opt/homebrew/bin/kotlinc`), then `javap -p -s` on the extracted
`Probe.class`:

```
public final <T extends java.lang.Comparable<? super T>> T maxOf(T, T);
  descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;
```

**Confirmed: a bounded method type parameter erases to its (first) bound's OWN raw erasure**
(`Ljava/lang/Comparable;`), not `Ljava/lang/Object;`. This matches `15-02-SUMMARY.md`'s own prior finding
verbatim ("kotlinc's real method is `maxOf(LComparable;LComparable;)LComparable;`"). No infinite recursion
risk: `Comparable<T>` is an APPLIED ref whose head (`Comparable`) is NOT itself a type-parameter ref, so
`descriptorOf`'s existing "drop type arguments" applied-type branch (already present, unchanged) terminates
after exactly one recursive step.

### Where the mismatch originates — `descriptorOf` cannot see the bound

`JvmDescriptors.kt:96-97` / `JvmErasure.kt:64-65` (byte-for-byte duplicates, per both files' own KDoc):

```kotlin
fun descriptorOf(ref: Scala3TypeRef): String {
    if (ref.isTypeParamRef) return OBJECT_DESCRIPTOR   // <-- unconditional, no bound lookup possible
    ...
}
```

`Scala3TypeRef` (the type USE) never carries its own bound — the bound lives on `Scala3TypeParam` (the type
PARAMETER DECLARATION), which is only visible where the surrounding `Scala3DefDef.typeParams` list is in
scope. `descriptorOf` must be given that context explicitly; it cannot derive it from `ref` alone.

### The actual forwarder-descriptor call site (where the real bug bites)

`RuntimeBackingSpec.kt:652-715`'s `facadeForwarders`, method-forwarder branch (lines 691-699):

```kotlin
val descriptor =
    runCatching {
        JvmDescriptors.methodDescriptor(
            def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type) + def.params.map { it.type },
            def.returnType,
        )
    }.getOrNull() ?: return@mapNotNull null
```

`def` here is a `Scala3DefDef`, which DOES carry `def.typeParams: List<Scala3TypeParam>` (each with its own
`upperBound`). **This is the one call site that needs a bound map threaded in for FBOUND-01's stated scope.**
Recommended minimal signature change (mirrored identically in `JvmDescriptors.kt` AND `JvmErasure.kt`, per
their own "kept in sync by hand" KDoc contract):

```kotlin
fun descriptorOf(ref: Scala3TypeRef, typeParamBounds: Map<String, Scala3TypeRef> = emptyMap()): String {
    if (ref.isTypeParamRef) return typeParamBounds[ref.simpleName]?.let { descriptorOf(it, typeParamBounds) } ?: OBJECT_DESCRIPTOR
    ...
}
fun methodDescriptor(params: List<Scala3TypeRef>, returnType: Scala3TypeRef, typeParamBounds: Map<String, Scala3TypeRef> = emptyMap()): String =
    params.joinToString("", "(", ")") { descriptorOf(it, typeParamBounds) } + descriptorOf(returnType, typeParamBounds)
```

At the `RuntimeBackingSpec.kt` call site, build `val typeParamBounds = def.typeParams.associate { it.name to
it.upperBound }` (FIRST bound only — see "Multi-bound scoping" below) and pass it through. Every OTHER
`descriptorOf`/`methodDescriptor` call site (constructor descriptors at `RuntimeBackingSpec.kt:853/894/922`,
`kettle-mapper`'s `overloadKey`/DEFARG-02 collision guard) can keep the default empty map — this matches
FBOUND-01's explicit "method type parameter" / "module-facade forwarder" scope and keeps the change minimal.
Whether to widen this to constructor descriptors too (a class-level bounded type parameter used in a ctor
value parameter could have the SAME latent bug) is an **Open Question** below — likely moot in practice
because `CLASS_LEVEL_APPLIED_FBOUND` (a separate, pre-existing, unrelated guard) already refuses any
class-level type parameter with an APPLIED bound (which `Comparable<T>`-shaped self-reference requires)
outright, so the ctor-descriptor variant of this exact bug is not currently reachable from any class-level
generic.

### Multi-bound scoping — the refuse must be NARROWED, not deleted

`KotlinToScala3Mapper.kt:1608-1618`:

```kotlin
if (ownerIsMethod && remainingBounds.any { boundReferencesTypeParam(it, param.name) }) {
    refuse(UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER, ...)
    return null
}
```

This fires for ANY self-referencing bound, whether `remainingBounds.size == 1` (`Comparable<T>`, FBOUND-01's
exact target, now fixable) or `remainingBounds.size > 1` (`where T : Comparable<T>, T : Serializable`, STILL
broken — `15-02-SUMMARY.md`'s "Problem A": Kotlin erases a multi-bound to its FIRST bound, but Scala's own
`TypeErasure.erasedGlb` is commutative with a lexicographic tie-break, so `Comparable & Serializable` erases
to `Serializable` in Scala but `Comparable` in Kotlin — a genuine, harder, still-unaddressed erasure
divergence, explicitly out of this phase's scope per ROADMAP's single-bound `maxOf` wording). **The fix must
add a `remainingBounds.size == 1` (or equivalent "first-bound-only, no multi-bound erasedGlb needed") guard so
the refuse KEEPS firing for the multi-bound self-referencing case** while allowing the single-bound case
through. Confirm this exact scoping decision during planning — it is the single most important nuance in
this phase's mapper-side change.

Also note: `boundReferencesTypeParam` only refuses SELF-referencing bounds. A method type parameter bounded
by an ordinary NON-self-referencing type (e.g. `fun <T : Named> greet(t: T): String`) is NOT refused today
and would ALSO hit `descriptorOf`'s unconditional `Object` erasure if it reaches a module-facade forwarder —
this is a pre-existing, currently-unguarded latent gap outside FBOUND-01's named example, but the general
`typeParamBounds`-threading fix recommended above fixes it too, as a side effect, with no extra work. Worth
a one-line mention in the plan/summary, not a blocking concern.

### Test that MUST be flipped

**`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt`** already contains the
exact real fixture:

```kotlin
object MaxOf {
    fun <T : Comparable<T>> maxOf(a: T, b: T): T = if (a >= b) a else b
}
```

The test `` `a method-level f-bounded type parameter is refused with a located diagnostic (BOUNDS-02
method-level deferred to v2)` `` (lines 155-194) currently asserts EXACTLY ONE `MaxOf`-naming warning AND
that a Scala consumer's `kettle.sample.MaxOf.maxOf[Int](3, 7)` call FAILS to compile
(`assertFalse(compiled.success, ...)`). This must flip to: zero `MaxOf` warnings, and the Scala consumer call
COMPILES AND EXECUTES (real rung-3: `ScalaOracle.compile` + a JVM-execution assertion, e.g. `maxOf[Int](3,
7) == 7`). The KDoc above it (lines 139-153) already documents the EXACT pre-fix measured skip message —
useful for confirming the post-fix forwarder now matches:
`"kettle/sample/MaxOf$.maxOf expected kettle/sample/MaxOf.maxOf(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;, but that host declares under 'maxOf': [maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;]"`.
The SIBLING `Sorter`/`Ranked`/`PlainMultiBound` tests (class-level, `CLASS_LEVEL_APPLIED_FBOUND`) and the
existing `ArrowExtensionFunctionAcceptanceTest`/`ArrowModuleCompileSmokeTest` (sibling-bound, non-self-
referencing `Atomic.update<V, U: V, R>`) are UNRELATED and must NOT change.

## Architecture Patterns

### Fix ordering (resolves CONTEXT.md's "Claude's Discretion" item)

LENS-01 (pickler) and FBOUND-01 (erasure) are genuinely independent — different files, different mechanisms,
no shared code path (a bound reaching `typeRef`'s throw site never touches `descriptorOf`, and vice versa).
**Recommend LENS-01 first**: it is the simpler, more mechanically obvious change (parameter threading only,
no new erasure semantics to get right), it has the stricter, more precedented verification gate (golden-byte
movement against `Scala3TreePickler.kt`, exactly like Phase 34.1), and landing it first means FBOUND-01's own
plan can be scoped and verified without any pickler-side uncertainty still open. There is no dependency
requiring one before the other; this is a risk-sequencing recommendation only.

### The "flip, don't delete" precedent (Phase 15, BOUNDS-01)

`15-02-SUMMARY.md` documents this project's own established convention: when a refuse becomes obsolete
because the underlying capability ships, existing refusal tests are FLIPPED to positive assertions (not
deleted), and the `UnsupportedConstruct` enum entry itself is left in place, unused, per
`UnsupportedFeature.kt`'s own "retained-but-unused" convention (do not delete `ENCLOSING_CLASS_TYPE_PARAM_
BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER` from the enum, even once their guards are removed/narrowed).

### Golden-byte-movement gate (Phase 34.1's own precedent, exact commands)

Any `Scala3TreePickler.kt` change (LENS-01's fix) requires this exact gate, per
`34.1-02-golden-movement-scala-3.8.4.txt` and `34.1-02-PLAN.md`:

1. Run `./gradlew :kettle-tasty-emitter:test --rerun-tasks` BEFORE the fix (or reuse Phase 36's/an earlier
   baseline if uncontaminated) and AFTER the fix.
2. Read counts from the REAL JUnit XML under `kettle-tasty-emitter/build/test-results/test/` (never console
   grep) — test classes, tests, failures, errors, skipped.
3. Side-by-side table: pre-fix vs post-fix, all four numeric columns, delta column. Every delta must be `0`
   EXCEPT for this plan's own deliberately-added tests (accounted for explicitly by name/count).
4. Confirm by name that `Scala3TreePicklerTest`'s `GOLDEN_BOX_ASTS`/`GOLDEN_GENERIC_CTOR_ASTS`,
   `AppliedGenericShapeAcceptanceTest`, `IntersectionBoundShapeAcceptanceTest`, and every `*GroundTruthTest`
   are still green (0 failures/errors) in this same run.
5. Write an evidence file (pattern: `.planning/phases/37-.../evidence/37-0X-golden-movement-scala-3.8.4.txt`)
   ending with an explicit `UNEXPECTED: 0` line. If `UNEXPECTED` is ever non-zero: STOP, do not "adjust" a
   golden array to match — investigate and report.

### Anti-Patterns to Avoid
- **Do not attempt the multi-bound `erasedGlb` divergence in this phase.** It is a separate, harder, already
  user-descoped-to-v2 problem (`15-02-SUMMARY.md` "Problem A"). Narrowing (not deleting) the
  `FBOUNDED_METHOD_TYPE_PARAMETER` refuse to `remainingBounds.size == 1` keeps this boundary intact.
- **Do not delete the `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_
  PARAMETER` enum entries.** Established project convention leaves obsolete-but-historically-meaningful
  `UnsupportedConstruct` entries in place, unused.
- **Do not pass `owner = cls` into `primaryConstructor`'s `selfAwareConstructorLevelTypeParam` call.** It is
  semantically wrong (a class is not its own "enclosing" class) and unnecessary (constructor-level type-param
  self-references are already resolved via `ctorTypeParamLabels` before the `owner` branch is ever reached).
- **Do not widen `descriptorOf`'s new `typeParamBounds` parameter to every call site "for consistency."**
  Threading it into the constructor-descriptor and DEFARG-02 collision-guard call sites is unnecessary for
  FBOUND-01's stated scope and is currently unreachable in practice (see "Multi-bound scoping" above);
  keep the change minimal and match the ROADMAP wording.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Qualifying a type-parameter reference by its enclosing class | A new "enclosing owner" writer/tag | `typeRef`'s EXISTING `enclosing`/`TYPEREF -> THIS -> TYPEREF <owner> -> ...` branch (already used by `identTpt`) | It is the exact mechanism the pickler already ships and real scalac/tasty-query already accept; only the `owner` parameter needs threading, not a new shape |
| Bound-aware method-parameter erasure | A new type-erasure engine, or hand-computed JVM signatures | `descriptorOf`'s EXISTING applied-type "drop type arguments" branch, fed the bound via a name→bound map | The erasure RULE (drop type args from an applied bound) already exists and is already correct for `Comparable<T>` — only the LOOKUP (which bound does `T` have) is missing |
| Real-library regression fixture for either fix | A brand-new fixture from scratch | `FBoundAcceptanceTest.kt`'s existing `MaxOf` fixture (FBOUND-01) and `Http4kConsumerProofTest.kt`'s existing real `http4k-core` derivation + `EnclosingClassTypeParamBoundRefusalTest.kt`'s existing shape matrix (LENS-01) | Both already exist, are already wired to real compile/derive harnesses, and only need their assertions flipped from negative to positive |

**Key insight:** every piece of machinery both fixes need (the enclosing-owner TYPEREF chain, the
applied-type erasure drop-args rule, the real regression fixtures) already exists in the tree — this phase is
pure "connect the wires," not new capability design.

## Common Pitfalls

### Pitfall 1: Forgetting `primaryConstructor`'s call site when changing `selfAwareConstructorLevelTypeParam`'s signature
**What goes wrong:** Adding a required `owner: Scala3ClassDef?` parameter to `selfAwareConstructorLevelTypeParam` breaks compilation at BOTH call sites (`defDef` line 616 AND `primaryConstructor` line 346) — it is easy to fix only `defDef`'s call and forget `primaryConstructor` needs an explicit (correct) `owner = null` argument too.
**Why it happens:** The two call sites are ~270 lines apart in a 1497-line file.
**How to avoid:** Grep for `selfAwareConstructorLevelTypeParam(` after the signature change; there must be exactly two call sites, each with an explicit `owner` argument.
**Warning signs:** Kotlin compile error citing a missing/mismatched argument at `primaryConstructor`.

### Pitfall 2: Deleting instead of narrowing `FBOUNDED_METHOD_TYPE_PARAMETER`
**What goes wrong:** A full deletion of the refuse (mirroring LENS-01's clean deletion) silently un-refuses the STILL-BROKEN multi-bound self-referencing case (`where T : Comparable<T>, T : Serializable`), which will then emit a forwarder with a descriptor that STILL mismatches kotlinc's real erasure (Scala's `erasedGlb` picks a different bound than Kotlin's "always first bound" rule) — a regression from "refused with a diagnostic" to "silently broken at runtime."
**Why it happens:** LENS-01's refuse IS a clean full deletion, creating a false pattern-match temptation to treat FBOUND-01 the same way.
**How to avoid:** Keep the refuse's `if` condition but add `&& remainingBounds.size == 1` (or invert: only skip the refuse when there's exactly one bound); explicitly test the two-bound case still refuses.
**Warning signs:** A previously-passing "multi-bound self-reference must still be refused" test (if the plan adds one) goes green when it should have stayed red, or a real multi-bound fixture compiles+executes with silently wrong results (e.g. `NoSuchMethodError` at the consumer's first real call).

### Pitfall 3: Phase 36's regression fixture silently stops exercising ROBUST-01 once LENS-01's throw site is fixed
**What goes wrong:** `PerUnitEmissionRobustnessTest.kt`'s forged `@kotlin.Metadata` trigger targets `LensInjector.inject`'s METHOD type parameter `R`'s dangling bound — reached via `defDef`'s call to `selfAwareConstructorLevelTypeParam`. Once THAT call site threads the real `owner` through, `requireNotNull(owner)` no longer throws for ANY method-level type-parameter bound reference (dangling placeholder name or not) — the throw disappears, `skipped.isNotEmpty()` (ROBUST-01's own regression assertion) goes from true to false, and the test fails silently-wrong (or worse, passes vacuously if the assertion is loosely written).
**Why it happens:** The forged trigger and LENS-01's real target share the exact same throw site by design (documented in the test's own "RE-SCOPE NOTE" and "STALENESS MARKER" KDoc).
**How to avoid:** Re-point the trigger to a call site Phase 37 deliberately does NOT fix: forge the dangling bound onto one of `LensInjector`'s own CLASS-level type parameters (e.g. `IN`) instead of the method's. `pickleClass`'s `classLevelTypeParam(it, cls)` (line 150) already passes the real `cls` as owner (unaffected, still won't throw for a dangling name reaching THAT path) — but `primaryConstructor`'s OWN re-pickling of the SAME class type parameters via `selfAwareConstructorLevelTypeParam(param, ctorTypeParamLabels)` (line 346) is being LEFT passing `owner = null` by this phase's own recommended design (see "LENS-01 Mechanics" above) — a dangling/unresolvable bound name that doesn't match `ctorTypeParamLabels` will still fall through to `typeRef`'s `requireNotNull(owner)` throw via THIS path, unaffected by Phase 37's fix. Forge the metadata trigger onto a CLASS type parameter's bound (not a method type parameter's) to keep exercising the exact same throw shape through `primaryConstructor` instead of `defDef`.
**Warning signs:** `PerUnitEmissionRobustnessTest` goes green for the wrong reason (no exception thrown at all) instead of red-then-fixed; `skipped.isEmpty()` where the test expects `isNotEmpty()`.

### Pitfall 4: Trusting the `Http4kConsumerProofTest.kt` exact-three-refusals assertion to "just still pass"
**What goes wrong:** This is a REAL, currently-green test against a REAL, unmodified http4k-core-6.58.0.0.jar. It is easy to only look at the SYNTHETIC mapper-unit-test (`EnclosingClassTypeParamBoundRefusalTest.kt`) and miss that this real-library test has a hard `assertEquals` pinning the exact refusal set, which WILL fail once the refuse is removed.
**Why it happens:** The synthetic test lives in `kettle-mapper`; the real-library test lives in `kettle-testkit` — easy to miss if searching only within the "frozen boundary" modules (`kettle-mapper`/`kettle-tasty-emitter`).
**How to avoid:** Explicitly search across ALL modules (not just the frozen-boundary ones) for `ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER`/`enclosingBoundRefusals` before considering either fix "done." (This research already did that search — see the reference list under "Sources" and the four files listed in "LENS-01 Mechanics"/"FBOUND-01 Mechanics" test sections.)
**Warning signs:** `:kettle-testkit:test` (a module OUTSIDE the stated frozen boundary but very much affected) goes red after the mapper change.

## Code Examples

### The reusable enclosing-owner TYPEREF chain (`typeRef`, unchanged by this phase — just needs `owner` supplied)
```kotlin
// Source: kettle-tasty-emitter/.../Scala3TreePickler.kt:1145-1166
val enclosing = requireNotNull(owner) { "type-parameter reference '${ref.simpleName}' has no enclosing class to qualify it" }
val enclosingRef =
    if (enclosing.owner != null) {
        Scala3TypeRef("", enclosing.simpleName, owner = enclosing.owner)
    } else {
        Scala3TypeRef(enclosing.packageName, enclosing.simpleName)
    }
return buffer {
    it.writeByte(TastyFormat.TYPEREF())
    it.writeNat(names.utf8(ref.simpleName))
} + buffer { it.writeByte(TastyFormat.THIS()) } + typeRef(enclosingRef, owner = null)
```

### The applied-type erasure "drop type arguments" branch (`descriptorOf`, unchanged by this phase — just needs a bound fed in)
```kotlin
// Source: kettle-tasty-emitter/.../classfile/JvmDescriptors.kt:105-118 (byte-for-byte mirrored in kettle-mapper/.../JvmErasure.kt:71-80)
if (ref.isApplied) {
    if (ref.simpleName == "Array") { /* ... */ }
    return descriptorOf(ref.copy(typeArguments = emptyList()))  // Comparable<T> -> Comparable -> Ljava/lang/Comparable;
}
```

### Real measured target descriptor (this session)
```
$ kotlinc Probe.kt -d out.jar   # object Probe { fun <T : Comparable<T>> maxOf(a: T, b: T): T = ... }
$ javap -p -s Probe.class
public final <T extends java.lang.Comparable<? super T>> T maxOf(T, T);
  descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (silently skip the member) | Real enclosing-owner threading through `defDef`'s type-parameter-bound pickling | This phase (37) | http4k's real `LensExtractor`/`LensInjector`/`BiDiLens` generic methods survive derivation and are callable from Scala |
| `FBOUNDED_METHOD_TYPE_PARAMETER` refuse for ANY self-referencing bound | Narrowed refuse (single-bound only); single-bound case erases to its real bound via a threaded `typeParamBounds` map | This phase (37) | A single-bound f-bounded method (`fun <T : Comparable<T>> maxOf`) gets a correctly-erased, callable module-facade forwarder |
| Multi-bound self-referencing erasure (`where T : Comparable<T>, T : Serializable`) | UNCHANGED — still refused | Not this phase; still v2/"Problem A" | Deliberately out of scope; Kotlin/Scala `erasedGlb` divergence remains unaddressed |

**Deprecated/outdated:** None — both refuses stay in the codebase as enum entries (`UnsupportedFeature.kt`'s
"retained-but-unused" convention), only their trigger conditions narrow or disappear.

## Open Questions

1. **Should `descriptorOf`'s new `typeParamBounds` threading extend to constructor descriptors too?**
   - What we know: `RuntimeBackingSpec.kt`'s ctor-descriptor call sites (lines 853/894/922) use the same
     `descriptorOf`/`methodDescriptor` functions and would have the identical latent bug for a bounded
     CLASS-level type parameter used in a constructor value parameter.
   - What's unclear: Whether this is currently reachable at all — `CLASS_LEVEL_APPLIED_FBOUND` already
     refuses any class-level type parameter with an APPLIED bound outright (which self-referencing bounds
     like `Comparable<T>` require), so it may be provably unreachable today.
   - Recommendation: Scope this phase's fix to the method-forwarder call site only (matches ROADMAP wording
     exactly); leave ctor descriptors on the default (empty map, `Object` erasure) unless the plan finds a
     reachable counter-example. Do not expand scope speculatively.

2. **Exact re-pointed trigger for `PerUnitEmissionRobustnessTest.kt` — verify before committing.**
   - What we know: Forging the dangling type-parameter-id bound onto one of `LensInjector`'s own CLASS-level
     type parameters (reaching `primaryConstructor`'s `selfAwareConstructorLevelTypeParam` call, which this
     phase deliberately leaves at `owner = null`) should still throw the identical `IllegalArgumentException`
     shape after Phase 37 lands (see Pitfall 3).
   - What's unclear: Whether `kettle-metadata-frontend`'s real, unmodified metadata-forging technique
     (`injectDanglingTypeParameterBound`-style) can target a CLASS type parameter's bound as cleanly as it
     currently targets a method's — this needs a small measurement spike at the start of implementation
     (mirroring 36-01's own "measure before committing to a trigger" discipline), not blind trust in this
     research's reasoning alone.
   - Recommendation: Treat this as a small, explicit addendum task with its own red-before-fix measurement
     step, exactly as CONTEXT.md instructs ("a small addendum task in this phase's plan, not a full Phase-36
     replan").

3. **Should `Http4kConsumerProofTest.kt`'s flip include a genuine functional call-through, or only "refusal
   set is now empty + tasty entries load"?**
   - What we know: The file already has the harness (`ConsumerJarOracle.compileAgainst`/`.run`) and precedent
     (`Http4kDataObjectConsumer`, `RoutingHttpHandlerProbe`) for a real compile+execute probe against a named
     http4k type.
   - What's unclear: Whether `LensInjector`/`BiDiLens`/`LensExtractor`'s OTHER (non-generic) surface is fully
     derivable today (i.e. whether a real functional call is achievable without first needing some other,
     still-open v1.5 gap) — this needs a quick real-derivation spike before committing to a specific call
     shape in the plan.
   - Recommendation: At minimum, flip the `assertEquals` to expect an empty refusal set (required, mechanical).
     As a stretch goal within this phase, add a real compile-time reference to one of the three types' newly-
     unblocked generic method, following this file's own established pattern — but don't block phase
     completion on finding a fully executable end-to-end Lens call if the surface has other, unrelated gaps.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`./gradlew :module:test`) |
| Config file | none — see per-module `build.gradle.kts`, unchanged by this phase |
| Quick run command | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.EnclosingClassTypeParamBoundRefusalTest' --rerun-tasks` (LENS-01 mapper) / `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.FBoundAcceptanceTest' --rerun-tasks` (FBOUND-01) |
| Full suite command | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (LENS-01 golden-byte gate) then `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks` (full sweep, both fixes, real-library proofs) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| LENS-01 | method type param bounded by enclosing class type param maps + pickles + emits correctly | unit (mapper) | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.EnclosingClassTypeParamBoundRefusalTest' --rerun-tasks` | ✅ (flip existing) |
| LENS-01 | `Scala3TreePickler.kt` change causes zero byte movement elsewhere | golden-byte | `./gradlew :kettle-tasty-emitter:test --rerun-tasks` (read JUnit XML counts, confirm `UNEXPECTED: 0`) | ✅ (existing suite; gate is a comparison, not a new file) |
| LENS-01 | real `org.http4k.lens.{LensExtractor,LensInjector,BiDiLens}` now emit end-to-end | real-library rung-3 | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest' --rerun-tasks` | ✅ (flip existing `assertEquals`, optionally add a compile/execute probe) |
| FBOUND-01 | `fun <T : Comparable<T>> maxOf(...)` no longer refused, forwarder descriptor matches, real Scala call compiles+executes | acceptance (compiler-plugin) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.FBoundAcceptanceTest' --rerun-tasks` | ✅ (flip existing test) |
| FBOUND-01 | multi-bound self-referencing case STILL refused (regression guard for the narrowing) | unit (mapper) | new test in `KotlinToScala3MapperTest.kt` or a sibling asserting `where T : Comparable<T>, T : Serializable` still produces `FBOUNDED_METHOD_TYPE_PARAMETER` | ❌ Wave 0 — add alongside the narrowing change |

### Sampling Rate
- **Per task commit:** the single most relevant test class for the file just touched (e.g.
  `EnclosingClassTypeParamBoundRefusalTest` after a mapper change, `:kettle-tasty-emitter:test` after a
  pickler change).
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks`.
- **Phase gate:** full `:kettle-testkit:test` (real-library proofs) green, golden-byte `UNEXPECTED: 0`
  recorded in an evidence file, before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] A new mapper unit test pinning that a MULTI-bound self-referencing method type parameter (`where T :
      Comparable<T>, T : Serializable`) is STILL refused after FBOUND-01's narrowing — covers the regression
      guard for Pitfall 2. No existing test currently proves this negative case in isolation (the closest,
      `FBoundAcceptanceTest.kt`'s `Ranked`, is a CLASS-level test, a different guard).
- [ ] A small, isolated measurement spike (not a full test file yet) confirming the CLASS-level-type-param
      dangling-bound re-pointing for `PerUnitEmissionRobustnessTest.kt` (Open Question 2 / Pitfall 3) still
      throws the expected shape BEFORE committing the addendum task's final fixture code.

*(Framework and most test files already exist and only need targeted flips/additions — this is not a
from-scratch Wave 0.)*

## Sources

### Primary (HIGH confidence — direct source reading, this session)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (full read of lines
  125-200, 300-700, 950-1420) — `pickleClass`, `primaryConstructor`, `defDef`, `typeRef`, `selfAwareTypeRef`,
  `selfAwareConstructorLevelTypeParam`, `upperBoundTreePicked`, `andTypePicked`, `Picked`/patch machinery
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 740-800, 1160-1260,
  1470-1690) — `mapTypeParam`, both refuse blocks, `enclosingClassTypeParamNames` threading, `mapFunction`
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt` (full read) — `descriptorOf`, `overloadKey`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (full read) —
  confirmed byte-for-byte duplicate per its own KDoc
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (lines 610-930) —
  `facadeForwarders`, the method-forwarder descriptor call site
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines 53-137, 252-270, 607-625) —
  `Scala3TypeRef`, `Scala3TypeParam`, `Scala3DefDef`, `Scala3ObjectDef`
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/EnclosingClassTypeParamBoundRefusalTest.kt` (full read)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/FBoundAcceptanceTest.kt` (full read)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (full read)
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt` (lines 1-100)
- `.planning/milestones/v1.1-phases/15-complex-type-parameter-bounds/15-02-SUMMARY.md` (full read) —
  original FBOUND-01/"Problem B" root cause, and "Problem A" multi-bound erasedGlb divergence
- `.planning/milestones/v1.4-phases/34.1-a1-tag-confusion-family-fix/evidence/34.1-02-golden-movement-scala-3.8.4.txt`
  and `34.1-02-PLAN.md` (grepped) — exact golden-byte-movement gate convention and commands
- Real `kotlinc`/`javap` measurement, this session (`/tmp/fbound_probe/Probe.kt`) — confirmed
  `maxOf(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`

### Secondary (MEDIUM confidence)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/RequestBodyConsumerProofTest.kt` and
  `KotlinxDatetimeConsumerProofTest.kt` (grepped, not fully read) — descriptive PRESENT/ABSENT marker
  comments referencing `ENCLOSING_CLASS_TYPE_PARAM_BOUND`, non-assertion, will silently flip text

### Tertiary (LOW confidence)
None — this phase's domain is entirely internal codebase mechanics; no external library claims were made
that required WebSearch/Context7 verification.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no external library involved; this is Kettle's own internal pipeline
- Architecture (LENS-01 fix mechanics): HIGH — exact call sites traced, byte-identity argument constructed
  from direct source reading, not inference
- Architecture (FBOUND-01 fix mechanics): HIGH — exact call site traced; erasure target independently
  re-measured with real `kotlinc`+`javap`, matching the prior `15-02-SUMMARY.md` finding
- Pitfalls: HIGH — each pitfall grounded in a specific, named, currently-existing test file and its exact
  assertions (not speculative)

**Research date:** 2026-09-12
**Valid until:** Effectively unbounded for the mechanics described (internal source, not a moving external
dependency) — re-verify only if `Scala3TreePickler.kt`, `KotlinToScala3Mapper.kt`, `JvmErasure.kt`/
`JvmDescriptors.kt`, or `RuntimeBackingSpec.kt` change materially before this phase is planned/executed.
