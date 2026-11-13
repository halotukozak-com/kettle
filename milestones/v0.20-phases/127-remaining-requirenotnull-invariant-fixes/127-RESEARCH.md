# Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes - Research

**Researched:** 2026-11-06
**Domain:** Kotlin internal refactor (kettle-mapper, kettle-tasty-emitter) — nullable-unwrap modeling-gap closure
**Confidence:** HIGH (all 4 sites read at current HEAD; line numbers re-measured, not trusted from ROADMAP.md)

## Summary

This phase closes 4 small, independent `requireNotNull`/`!!` sites, each a genuine instance of the
"recompute-after-filter" or "unenforced sibling-function agreement" anti-pattern named in
`kotlin-invariant-sealed-hierarchy`. None of the 4 sites touches the same file as any other — they are
fully file-disjoint across two modules (`kettle-mapper`: `NestedClassRouting.kt`, `Scala3TypeMapping.kt`,
`FunctionMapping.kt`, `KotlinToScala3Mapper.kt`; `kettle-tasty-emitter`: `Scala3TastyEmitter.kt`,
`VarargOverloadDisambiguation.kt`) — so this phase can run as 4 parallel wave-1 plans (one per
INVARIANT-0{2,3,4,5}) plus one closing gate plan, exactly mirroring Phase 126's 4-parallel-plans-plus-gate
shape. All 4 are pure refactors with a documented zero-behavior-change discipline
(`kotlin-extract-helper-zero-behavior-change`): move/restructure, never change what a caller observes.

Three of the four ROADMAP-cited line numbers are exact at current HEAD (`Scala3TastyEmitter.kt:99`,
`NestedClassRouting.kt:187`, `FunctionMapping.kt:226`, `KotlinToScala3Mapper.kt:163` all verified verbatim).
One has drifted by exactly one line: `VarargOverloadDisambiguation.kt`'s `!!` is now at **line 110**, not
the ROADMAP's cited `:109` (which is the line above it, `val proposed = varargs.associate { [def, d] ->`).

INVARIANT-05 is the one site needing real design work, not just a mechanical capture: `Scala3TypeMapping`'s
`unrepresentableReason`/`unrepresentableConstruct` have ~30 existing test call sites across 4 test files
plus 3 production call sites that consume only the reason (no `!!` risk there). The research recommends
merging into a single `unrepresentableInfo: DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?>` as the
new source of truth, then keeping thin delegating `unrepresentableReason`/`unrepresentableConstruct`
functions so none of those ~30 pre-existing green tests need touching — matching this milestone's own
Phase 125 precedent (keeping `Scala3TypeRef`'s flat-shape compatibility factory for ~300 existing callers
rather than forcing a site-by-site rewrite).

**Primary recommendation:** Run INVARIANT-02..05 as 4 independent, parallel, single-file (or
single-feature-cluster) plans, each proven by its own targeted test, followed by one closing-gate plan that
re-runs the full 7-module downstream closure (`kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`,
`kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`) in two
detached worktrees, per `kettle-gradle-build-hygiene`'s standard before/after protocol. Single Scala leg
confirmed (`kettleScalaLtsVersion`/`kettleScalaLatestVersion` both `3.9.0`).

## User Constraints

No CONTEXT.md exists for this phase (`has_context: false` per `gsd-tools init`). This section is
intentionally empty; the ROADMAP.md phase detail and REQUIREMENTS.md entries below are the only binding
scope documents.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| INVARIANT-02 | `Scala3TastyEmitter.kt`'s bare `requireNotNull(unit.objectDef)` (line 99, confirmed, no drift) given a named reason or a small documenting helper. | Site 1 analysis below: exact code read, the underlying invariant traced to `Scala3SourceUnit.moduleClassPath`'s own `get()` definition, two concrete fix designs compared, a same-pattern sibling site in test-support code disclosed. |
| INVARIANT-03 | `NestedClassRouting.kt:187`'s `innerRefusalReason(this, bad)!!` recompute-after-filter replaced by a single captured value. | Site 2 analysis below: exact code read (lines 180-191), confirmed genuine recompute-after-filter, exact `.mapNotNull` replacement designed against the real surrounding `emittableNestedDecls()` function. |
| INVARIANT-04 | `VarargOverloadDisambiguation.kt`'s `d.varargElementInternalName!!` replaced by a captured non-null value. | Site 3 analysis below: exact code read (lines 93-119), line-number drift flagged (`:110` not `:109`), confirmed genuine recompute-after-filter, exact `.mapNotNull`-based restructuring designed. |
| INVARIANT-05 | `unrepresentableReason`/`unrepresentableConstruct` merged into one `UnrepresentableInfo`-shaped function, removing both bare `!!` sites. | Site 4 analysis below: both function bodies read in full (`Scala3TypeMapping.kt:222-300`), both `!!` call sites read in full context, all ~30 test call sites and all production call sites enumerated, an open question about a documented-but-possibly-stale nullness-mismatch edge case raised for the planner/executor to verify before finalizing the merged type's nullability. |

## Standard Stack

Not applicable in the usual sense — this is a pure internal Kotlin refactor with no new library/dependency.
The relevant "stack" is the project's own established idiom set, all already in-repo:

| Tool/Idiom | Purpose | Why Standard Here |
|------------|---------|--------------------|
| `DeepRecursiveFunction<T, R>` (`kotlin.DeepRecursiveFunction`, stdlib) | Stack-safe recursive `val` already used by both `unrepresentableReason` and `unrepresentableConstruct` | Both existing functions are already this shape; the merge must preserve it, not replace it with an ordinary recursive `fun` (risk of real stack overflow on deep generic nesting, the exact reason this shape was chosen originally). |
| `.mapNotNull { }` | Capture a filtered value and its proof-of-non-null payload in one pass | Named explicitly in ROADMAP criteria 2 and 3 as the intended replacement shape for the recompute-after-filter sites. |
| Square-bracket lambda-parameter destructuring (`{ [def, d] -> ... }`) | House style for destructuring a `Pair`/`Triple` inside a lambda parameter list in this exact file (`VarargOverloadDisambiguation.kt` already uses it twice) | Match existing house style exactly; do not introduce parenthesized `(a, b) ->` destructuring into a file that already uses bracket form, and do not introduce bracket form into a file using parens. |
| `requireNotNull(x) { "named reason" }` | Replace a *bare* `!!`/`requireNotNull()` with one carrying an explanatory message | Matches this file's own 6 other `requireNotNull` call sites (per the v0.20 cleanup audit), all of which already carry a message — `Scala3TastyEmitter.kt:99` was the one outlier. |

No installation step; no version to verify (nothing new is added to the dependency graph).

## Architecture Patterns

### Site 1 — `Scala3TastyEmitter.kt:99` (INVARIANT-02)

Current code (verified at HEAD, zero drift):

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt:98-99
unit.moduleClassPath?.let { relative ->
    val moduleName = requireNotNull(unit.objectDef).moduleClassName
```

The invariant's real source is `Scala3SourceUnit.moduleClassPath`'s own definition
(`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:927`):

```kotlin
val moduleClassPath: String? get() = objectDef?.let { "$dir${it.moduleClassName}.class" }
```

`moduleClassPath` is LITERALLY derived from `objectDef` — `moduleClassPath != null` iff `objectDef != null`,
by construction. This is a genuinely SOUND invariant, not a modeling gap in the sense of "two things that
happen to agree by convention" (contrast with Site 4 below) — but the caller's two properties
(`unit.moduleClassPath` and `unit.objectDef`) are two independently-read `val`s with no Kotlin smart-cast
relationship between them, so the compiler cannot see the connection and a bare assertion is needed either
way.

Two fix designs, both satisfying ROADMAP criterion 1's explicit either/or wording:

**Option A — named reason (minimal footprint, single file):**
```kotlin
val moduleName = requireNotNull(unit.objectDef) {
    "unit.moduleClassPath is non-null only when unit.objectDef is non-null, per " +
        "Scala3SourceUnit.moduleClassPath's own definition"
}.moduleClassName
```
Stays entirely inside `Scala3TastyEmitter.kt`. Zero cross-module touch.

**Option B — small documenting helper (the project's own v0.20-cleanup-audit-B.md explicitly calls this
"better"):** add a bundling accessor on `Scala3SourceUnit` itself so the two facts travel together:
```kotlin
// kettle-model/.../Scala3Tree.kt, beside moduleClassPath
/** [objectDef] paired with its module-class relative path, non-null together or not at all — the same
 *  underlying fact [moduleClassPath] already encodes, exposed so a caller needing both never has to
 *  re-derive the connection with an assertion. */
val moduleClassFile: Pair<Scala3ObjectDef, String>? get() = objectDef?.let { it to "$dir${it.moduleClassName}.class" }
```
then at the call site:
```kotlin
unit.moduleClassFile?.let { (objectDef, relative) ->
    val path = outDir.resolve(relative)
    Files.write(path, KettleClassFileWriter.emptyClass(KettleClassFileWriter.internalName(unit.packageName, objectDef.moduleClassName)))
    add(path)
}
```
This option touches `kettle-model`'s `Scala3Tree.kt` (a file heavily churned by Phases 124/125 this same
milestone, now settled) in addition to `kettle-tasty-emitter`. It is the more structurally honest fix (no
assertion anywhere) but widens the file footprint and the gate's touched-module set to include
`kettle-model` itself (currently NOT in ROADMAP's Site-1 success-criterion module list, which names only
`kettle-tasty-emitter`/`kettle-mapper`).

**Recommendation:** Option A, for footprint/risk reasons stated above — it satisfies the literal
success criterion ("a named reason message") with a one-line, one-file change, and ROADMAP's own
criterion-5 module list (`kettle-tasty-emitter`, `kettle-mapper`, downstream) does not include
`kettle-model`, suggesting the roadmapper assumed a same-module fix. Leave Option B in this research as a
documented alternative in case the planner judges the cross-module helper worth the wider footprint.

**Disclosed sibling site (not cited by INVARIANT-02, same pattern, optional):**
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt:42` has the exact
same shape in test-support code:
```kotlin
unit.moduleClassPath?.let { modulePath ->
    val moduleName = unit.objectDef!!.moduleClassName
```
This is a bare `!!`, not even a `requireNotNull`. Not in scope per ROADMAP's literal citation (which names
only the production site), but trivial and zero-risk to fix identically in the same plan if the executor
wants full symmetry — or disclose-and-defer in `deferred-items.md` per this milestone's established
pattern. Flagged here so it is not rediscovered as a surprise mid-plan.

### Site 2 — `NestedClassRouting.kt:187` (INVARIANT-03)

Current code (verified at HEAD, zero drift — matches ROADMAP exactly):

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt:180-191
val refusedInner = nestedDecls.filter { it.isInner && innerRefusalReason(this, it) != null }
for (bad in refusedInner) {
    context(bad.location) {
        mapper.refuse(
            UnsupportedConstruct.INNER_CLASS,
            "inner class",
            bad.fullName,
            innerRefusalReason(this, bad)!!,
        )
    }
}
return nestedDecls - refusedInner.toSet()
```
(the `return` is the next line, `:192`, in `emittableNestedDecls()`; `innerRefusalReason` itself is a pure,
deterministic top-level function defined at lines 29-55 of the same file).

This is a textbook recompute-after-filter: `innerRefusalReason(this, it)` is called once in the `filter`
predicate (line 180) to decide membership, then called AGAIN with the same two arguments on line 187 to
obtain the (already proven non-null) refusal string. Confirmed genuine — `innerRefusalReason` has no side
effects and is deterministic over its two `KClassDecl` arguments, so the two calls are provably redundant,
not merely stylistically awkward.

**Recommended fix** — capture `(KClassDecl, String)` pairs in one `.mapNotNull` pass, matching this file's
own square-bracket destructuring style used elsewhere in the module:
```kotlin
val refusedInner: List<Pair<KClassDecl, String>> = nestedDecls
    .filter { it.isInner }
    .mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }
for ((bad, reason) in refusedInner) {
    context(bad.location) {
        mapper.refuse(UnsupportedConstruct.INNER_CLASS, "inner class", bad.fullName, reason)
    }
}
return nestedDecls - refusedInner.map { it.first }.toSet()
```
The trailing `return nestedDecls - refusedInner.toSet()` (currently line 191, a `List<KClassDecl>` set
difference) must change to `refusedInner.map { it.first }.toSet()` since `refusedInner`'s element type
changes from `KClassDecl` to `Pair<KClassDecl, String>`. This is the one place outside the cited line that
the fix's type change ripples to — a one-line, same-function change, not a second site.

### Site 3 — `VarargOverloadDisambiguation.kt` (INVARIANT-04)

**Line-number drift confirmed:** ROADMAP cites `:109`; the actual `!!` is on **line 110** at current HEAD.
Line 109 is `val proposed = varargs.associate { [def, d] ->` — the line immediately above the `!!` site.

Current code (verified at HEAD, lines 93-119 of `targetNames`):
```kotlin
fun targetNames(methods: List<Scala3DefDef>): Map<String, String> {
    val withDescriptors = methods.mapNotNull { def ->
        catchToNull { descriptorsOf(def) }?.let { def to it }
    }
    val existingNames = methods.map { it.name.toString() }.toSet()
    val result = mutableMapOf<String, String>()
    withDescriptors
        .groupBy { [def, d] -> def.name to d.facade }
        .values
        .filter { group -> group.size > 1 && group.any { it.second.varargElementInternalName != null } }
        .forEach { group ->
            val varargs = group.filter { it.second.varargElementInternalName != null }
            val proposed = varargs.associate { [def, d] ->
                keyOf(def) to $$"$${def.name}$vararg$$${simpleElementName(d.varargElementInternalName!!)}"
            }
            val values = proposed.values.toList()
            val safe = values.size == values.toSet().size &&
                values.none { it in existingNames } &&
                proposed.size == varargs.size
            if (safe) result += proposed
        }
    return result
}
```
Same recompute-after-filter shape as Site 2: `varargs` is filtered to entries whose
`varargElementInternalName != null` (line 108), then the non-null value is re-derived with `!!` two lines
later (line 110) instead of being captured at filter time. Confirmed by reading `ForwarderDescriptors`'
definition (lines 26-30) — `d` (the `ForwarderDescriptors` half of each pair) is used in the `associate`
body ONLY to read `varargElementInternalName`, so `varargs`/the `associate` lambda can carry the already-
non-null element name directly instead of the whole `ForwarderDescriptors`.

**Recommended fix** — capture `(Scala3DefDef, NonEmptyString)` pairs directly in the filter step:
```kotlin
val varargs: List<Pair<Scala3DefDef, NonEmptyString>> = group.mapNotNull { [def, d] ->
    d.varargElementInternalName?.let { def to it }
}
...
val proposed = varargs.associate { [def, elementName] ->
    keyOf(def) to $$"$${def.name}$vararg$$${simpleElementName(elementName)}"
}
```
`values`/`safe`/`proposed.size == varargs.size` below are unaffected — `varargs` stays the same length and
shape (a `List`), only its element type narrows from `Pair<Scala3DefDef, ForwarderDescriptors>` to
`Pair<Scala3DefDef, NonEmptyString>`. The outer `.filter { group.size > 1 && group.any { ... } }` guard
(line 106) is untouched — it is a legitimate early-exit optimization over `group`, not itself a
recompute-after-filter bug, and it is cheap to leave as-is since the real fix is scoped only to the inner
`varargs`/`proposed` pair.

### Site 4 — `unrepresentableReason`/`unrepresentableConstruct` merge (INVARIANT-05)

Both functions live in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt`, as
`DeepRecursiveFunction<KTypeRef, X?>` **vals** (not plain `fun`s) — `unrepresentableConstruct` at lines
217-253, `unrepresentableReason` at lines 255-300. Verified: their branch structure is **structurally
identical**, branch-for-branch, condition-for-condition — only the returned payload differs
(`UnsupportedConstruct` category vs. `String` message), including the recursive `else` branch, which
recurses into `ref.typeArguments` then `ref.abbreviation?.typeArguments` identically in both.

The two real bare-`!!` call sites, both confirmed exact (zero drift):
```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:223-230
val receiverReason = Scala3TypeMapping.unrepresentableReason(receiver.type)
if (receiverReason != null) {
    mapper.refuseAndAbort(
        Scala3TypeMapping.unrepresentableConstruct(receiver.type)!!,
        "extension function",
        fullName,
        receiverReason,
    )
}
```
```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:160-164
when (val reason = Scala3TypeMapping.unrepresentableReason(ref)) {
    is String -> {
        val construct = Scala3TypeMapping.unrepresentableConstruct(ref) ?: fallbackConstruct
        refuseAndAbort(construct!!, kind, fullName, reason)
    }
    ...
```

**Design: merge into one `UnrepresentableInfo`-shaped `DeepRecursiveFunction`.** Add, in
`Scala3TypeMapping.kt`:
```kotlin
data class UnrepresentableInfo(val construct: UnsupportedConstruct?, val reason: String)

val unrepresentableInfo = DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?> { ref ->
    when {
        ref.isValueClass && ref.dottedName != NES("kotlin.Result") && ref.typeArguments.isNotEmpty() ->
            UnrepresentableInfo(UnsupportedConstruct.VALUE_CLASS, "${ref.dottedName} is a @JvmInline value class declaring its own type parameter(s); its box/unbox ABI is not yet representable")
        ref.isTypeParameterRef && ref.typeArguments.isNotEmpty() ->
            UnrepresentableInfo(UnsupportedConstruct.HIGHER_KINDED_TYPE, "higher-kinded type ${ref.dottedName} is not representable; an applied type-parameter reference has no measured TASTY form")
        ref.dottedName == GENERIC_ARRAY && ref.typeArguments.size != 1 ->
            UnrepresentableInfo(UnsupportedConstruct.APPLIED_GENERIC_TYPE, "kotlin.Array must carry exactly one type argument to map to scala.Array; got ${ref.typeArguments.size}")
        '.' in ref.simpleName && !isPlainDotChain(ref.simpleName) ->
            UnrepresentableInfo(UnsupportedConstruct.NESTED_TYPE_REFERENCE, "nested-class reference ${ref.dottedName} has a non-identifier path segment and is not representable")
        else ->
            ref.typeArguments.firstNotNullOfOrNull { callRecursive(it) }
                ?: ref.abbreviation?.typeArguments.orEmpty().firstNotNullOfOrNull { callRecursive(it) }
    }
}

/** Thin compatibility accessor — kept so the ~30 pre-existing test call sites and the 3 production
 *  reason-only call sites need no edits; [unrepresentableInfo] is the one real implementation now. */
fun unrepresentableReason(ref: KTypeRef): String? = unrepresentableInfo(ref)?.reason
fun unrepresentableConstruct(ref: KTypeRef): UnsupportedConstruct? = unrepresentableInfo(ref)?.construct
```
Then fix the two real call sites to capture `unrepresentableInfo` ONCE instead of calling two separate
functions:
```kotlin
// FunctionMapping.kt
val receiverInfo = Scala3TypeMapping.unrepresentableInfo(receiver.type)
if (receiverInfo != null) {
    mapper.refuseAndAbort(
        requireNotNull(receiverInfo.construct) {
            "no single offending construct identified for ${fullName}'s receiver, despite a non-null reason"
        },
        "extension function",
        fullName,
        receiverInfo.reason,
    )
}
```
```kotlin
// KotlinToScala3Mapper.kt
when (val info = Scala3TypeMapping.unrepresentableInfo(ref)) {
    is UnrepresentableInfo -> {
        val construct = requireNotNull(info.construct ?: fallbackConstruct) {
            "no single offending construct identified for $fullName and no fallbackConstruct supplied"
        }
        refuseAndAbort(construct, kind, fullName, info.reason)
    }
    else -> { ... unchanged ... }
}
```
Both bare `!!` sites are gone, replaced by `requireNotNull(...) { "named reason" }` — satisfying success
criterion 4 literally. `ClassDefMapping.kt:372`, `:387`, and `CompanionSynthesis.kt:50` (the three
production call sites that consume only `unrepresentableReason`, never `unrepresentableConstruct`) need no
change at all — they keep compiling against the thin `unrepresentableReason` delegate.

**Alternative (more invasive, NOT recommended):** sweep all ~30 test call sites in
`Scala3TypeMappingTest.kt`, `TypeAliasMappingTest.kt`, `AppliedGenericMappingTest.kt`, and
`PlatformTypeAliasMappingTest.kt` to call `unrepresentableInfo(x)?.reason`/`?.construct` directly and
delete the thin delegates entirely. This is a larger, pure-mechanical diff with no behavior change either
way; it is NOT required by the literal success criteria (which name only the two `!!` call sites and the
merge itself, not test-file cleanup) and the thin-delegate approach is the established precedent from
Phase 125. Mention this alternative to the planner as a scope decision, not a silent default.

### Project-established pattern: `DeepRecursiveFunction` vals, not ordinary recursive `fun`s

Both the existing functions and the merged replacement use `kotlin.DeepRecursiveFunction`. This stdlib type
trampolines deep recursion through coroutines internally but is called synchronously from the outside
(`unrepresentableInfo(ref)` reads as an ordinary function call via its `operator fun invoke`).
`callRecursive(it)` is the correct way to recurse *within* the lambda body — do not call
`unrepresentableInfo(it)` recursively from inside its own lambda (that would not get the stack-safety
benefit and is the documented anti-pattern `DeepRecursiveFunction`'s own KDoc warns against).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Capturing a filtered value alongside its filter's own proof of non-null-ness | A manual two-pass filter+map, or a `!!`/`requireNotNull` re-assertion after a separate `.filter` | `.mapNotNull { x -> predicate(x)?.let { x to it } }` | One pass, one call, the type system (not a runtime assertion) carries the non-null guarantee forward — exactly the `kotlin-invariant-sealed-hierarchy` skill's own guidance. |
| Two independently-computed nullable values whose agreement is "by convention" | A KDoc comment plus a `!!` at every call site asserting the convention holds | One function returning a single nullable struct bundling both payloads | Removes the possibility of the two ever silently disagreeing at a new call site that forgets the convention — the whole point of INVARIANT-05. |

**Key insight:** every one of these 4 sites is a case where a non-null fact was already established
earlier in the same function (by a `filter`, by a type's own `get()` derivation, or by a sibling function
sharing identical branch logic) but the code re-derives or re-asserts it with a bang instead of carrying the
proof forward as a captured value. The fix pattern is uniform across all 4: capture once, consume
everywhere downstream.

## Common Pitfalls

### Pitfall 1: Treating the `ForwarderDescriptors`/`Pair<KClassDecl, String>` type-change as isolated to the cited line
**What goes wrong:** Fixing only the `!!` line without updating the line(s) below it that consume the
now-differently-typed collection (`nestedDecls - refusedInner.toSet()` at NestedClassRouting.kt:~191;
`proposed.size == varargs.size` at VarargOverloadDisambiguation.kt:~115) produces a compile error, not a
silent bug — but it is easy to stop editing right after removing the `!!` and miss the ripple.
**Why it happens:** The ROADMAP's own citation is a single line number; the fix's type change naturally
touches 1-2 more lines in the same function.
**How to avoid:** Read the WHOLE enclosing function (not just the cited line) before editing, as this
research did; the ripple in both cases is confined to the same function, never crosses a file boundary.
**Warning signs:** `error: type mismatch` on the very next statement after the edited line.

### Pitfall 2: Assuming the `unrepresentableReason`/`unrepresentableConstruct` nullness-mismatch KDoc describes a reachable case today
**What goes wrong:** `Scala3TypeMapping.kt:219-220`'s KDoc and `KotlinToScala3Mapper.kt:151-152`'s KDoc both
describe a scenario where `unrepresentableConstruct(ref)` can be null while `unrepresentableReason(ref)` is
not, specifically "for the type-alias site". By close reading, both functions' branch conditions are
byte-for-byte identical and their recursive `else` branches recurse over the exact same list with the exact
same per-element function — by structural induction this makes the two outputs' nullness provably agree for
every `ref`, with no case found where they disagree. The one call site the KDoc attributes this to
(`ModuleMapping.kt:508`, the type-alias target check) was traced and does NOT appear to exercise this
disagreement either: its "generic alias" refusal (the one existing test case, asserting a "type lambda"
message) comes from an EARLIER, unrelated check (`ModuleMapping.kt:500-506`), not from
`unrepresentableReason`/`unrepresentableConstruct` at all.
**Why it happens:** Likely stale documentation from before some refactor made the two functions'
implementations symmetric, OR there is a real asymmetry this research did not find by static reading alone.
**How to avoid:** Before finalizing whether `UnrepresentableInfo.construct` must stay nullable (defensive)
or can be tightened to non-null-when-the-whole-thing-is-non-null (simpler), the planner/executor should
write one quick probe test exercising `ModuleMapping.kt:508`'s `fallbackConstruct` path with a target `ref`
designed so `unrepresentableReason(ref) != null` — if `unrepresentableConstruct(ref)` is ALSO always
non-null in that probe, the mismatch is confirmed stale and `fallbackConstruct`'s existence becomes a
historical artifact (still fine to keep defensively, but the KDoc claiming it as load-bearing should be
corrected in the same change). This research deliberately does NOT assert either way — this is flagged as
an open question, not a fact, consistent with this skill-set's "verify negative claims" discipline.
**Warning signs:** A test asserting `fallbackConstruct` is actually consumed (not just passed and unused)
for a non-alias-structural reason.

### Pitfall 3: Forgetting the `DeepRecursiveFunction` val shape when merging
**What goes wrong:** Rewriting the merged `unrepresentableInfo` as an ordinary recursive `fun` instead of a
`DeepRecursiveFunction` val removes the stack-safety the original authors deliberately chose (both existing
functions use this shape, and nothing in the surrounding code suggests it was accidental — deeply nested
generic type arguments are exactly the case `DeepRecursiveFunction` protects against).
**Why it happens:** `DeepRecursiveFunction` is a less common stdlib type; an editor not recognizing it might
"simplify" it away.
**How to avoid:** Keep the `val ... = DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?> { ref -> ... }`
shape, call via `callRecursive(it)` inside the lambda, call via plain `unrepresentableInfo(ref)` from outside.

### Pitfall 4: Running the before/after gate only on the two directly-touched modules
**What goes wrong:** Reporting "zero regressions" from only `kettle-mapper`/`kettle-tasty-emitter`'s own
test suites misses a real regression surfaced only by a downstream consumer's test (this exact thing
happened during Phase 125: a `ModuleFacadeRuntimeBacking.kt` regression was caught only by a downstream
compile/test sweep, not by the directly-touched modules' own suites).
**Why it happens:** The two touched modules "look" self-contained, but `unrepresentableReason`/
`innerRefusalReason`/`varargElementInternalName`-driven refusal paths are exercised transitively by
higher-level consumer-proof tests in `kettle-testkit`/`kettle-compiler-plugin`.
**How to avoid:** Gate the full 7-module downstream closure (see Validation Architecture below), not just
the 2 directly-touched modules.

## Code Examples

### `.mapNotNull`-based capture (the uniform fix shape for Sites 2 and 3)
```kotlin
// Site 2 — NestedClassRouting.kt's emittableNestedDecls()
val refusedInner: List<Pair<KClassDecl, String>> = nestedDecls
    .filter { it.isInner }
    .mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }
```
```kotlin
// Site 3 — VarargOverloadDisambiguation.kt's targetNames()
val varargs: List<Pair<Scala3DefDef, NonEmptyString>> = group.mapNotNull { [def, d] ->
    d.varargElementInternalName?.let { def to it }
}
```

### Single-struct merge (the fix shape for Site 4)
```kotlin
// Scala3TypeMapping.kt — the new single source of truth
data class UnrepresentableInfo(val construct: UnsupportedConstruct?, val reason: String)
val unrepresentableInfo = DeepRecursiveFunction<KTypeRef, UnrepresentableInfo?> { ref -> /* merged branches */ }
```

## State of the Art

Not applicable — no external library/API is involved. The "state of the art" here is strictly this
project's own established idiom (set by Phase 125/126's precedent in the same milestone), which this
research follows: thin compatibility delegates over a restructured core, `.mapNotNull` over
filter-then-reassert, `requireNotNull(x) { "reason" }` over bare `!!`/`requireNotNull()`.

## Open Questions

1. **Is the `unrepresentableReason`/`unrepresentableConstruct` nullness-mismatch KDoc still accurate?**
   - What we know: the two functions' current implementations are branch-for-branch structurally
     identical; the one call site the KDoc attributes the mismatch to does not appear (by static reading)
     to exercise it, because the actual test case for that call site is satisfied by an earlier, unrelated
     check.
   - What's unclear: whether some other `ref` shape (not covered by the one existing test) can still
     produce a genuine nullness mismatch — static reading cannot rule this out with certainty, only make it
     look unlikely.
   - Recommendation: have the executor write one quick ad-hoc probe (not necessarily a permanent test)
     before finalizing `UnrepresentableInfo.construct`'s nullability contract; if no mismatch is found, note
     the correction in the plan's SUMMARY and consider fixing the stale KDoc in the same change (small,
     comment-only, zero behavior risk). Keep `UnrepresentableInfo.construct` nullable regardless (defensive,
     costs nothing, and `fallbackConstruct`'s existence suggests the original authors believed the mismatch
     was real at some point) — this question is about documentation accuracy, not about the merge's safety.

2. **Should Site 1's fix include the `EmittedDependency.kt:42` sibling site?**
   - What we know: it is the exact same pattern (`unit.moduleClassPath?.let { ... unit.objectDef!!... }`),
     in test-support code, not cited by INVARIANT-02's literal scope.
   - What's unclear: whether the planner wants full symmetry in one plan or a disclosed deferral.
   - Recommendation: fix it in the same plan (trivial, same message, zero risk) unless the planner
     prefers strict literal-citation scope — either choice is defensible; just don't let it be rediscovered
     as a surprise.

3. **Should the ~30 test call sites of `unrepresentableReason`/`unrepresentableConstruct` be swept to call
   `unrepresentableInfo` directly, or kept on the thin delegates?**
   - What we know: the thin-delegate approach satisfies every literal success criterion with the smallest
     diff and matches Phase 125's own precedent for a similar surface-compatibility problem.
   - What's unclear: whether "merged into one function" implies the two old names should disappear
     entirely as a matter of cleanliness, beyond the literal criteria.
   - Recommendation: keep the thin delegates (default), but record this as an explicit scope decision in
     the plan rather than leaving it implicit.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Gradle `test` task per module) |
| Config file | each module's own `build.gradle.kts` (no central JUnit config file) |
| Quick run command | `./gradlew :MODULE:test --tests '<FullyQualifiedTestClass>' --rerun` |
| Full suite command | `./gradlew :MODULE:test --rerun` (per module; see `kettle-gradle-build-hygiene` for the two-detached-worktree before/after protocol) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| INVARIANT-02 | `writeTo` on an object/companion-pair unit still writes exactly the module class file with the correct name | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TastyEmitterTest' --rerun` | ✅ |
| INVARIANT-03 | Inner-class refusal still reports the same reason string, no duplicate computation | unit | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.InnerClassMappingTest' --rerun` | ✅ |
| INVARIANT-04 | Vararg-overload-collision disambiguation still proposes the same target names | unit | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.VarargOverloadDisambiguationTest' --rerun` | ✅ |
| INVARIANT-05 | Extension-function/type-alias unrepresentable-receiver refusal still reports the same construct+reason | unit | `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.ExtensionMappingTest' --rerun` (covers `FunctionMapping.kt:226`'s site via `` `an unrepresentable-receiver extension function is reported and skipped, not emitted` ``); `./gradlew :kettle-mapper:test --tests 'dev.kettle.mapper.Scala3TypeMappingTest'` and `'dev.kettle.mapper.TypeAliasMappingTest'` and `'dev.kettle.mapper.AppliedGenericMappingTest'` and `'dev.kettle.mapper.PlatformTypeAliasMappingTest'` and `'dev.kettle.mapper.KotlinToScala3MapperTest'` (cover the ~30 direct `unrepresentableReason`/`unrepresentableConstruct` call sites that must stay green through the thin-delegate layer) | ✅ (all 6 files exist) |

### Sampling Rate
- **Per task commit:** the targeted `--tests` run for that site's own test class (table above).
- **Per wave merge (all 4 sites landed):** full `:kettle-mapper:test --rerun` and
  `:kettle-tasty-emitter:test --rerun`.
- **Phase gate:** two-detached-worktree before/after proof across the full 7-module downstream closure
  (below) before `/gsd:verify-work`.

### Downstream-dependent-module closure (for the phase-gate before/after proof)
Computed by grepping every `build.gradle.kts`'s `project(":kettle-...")` declarations (verified at HEAD,
12-module `settings.gradle.kts`, single Scala leg confirmed — `kettleScalaLtsVersion`/
`kettleScalaLatestVersion` both `3.9.0`):

| Module | Relationship to this phase |
|--------|------------------------------|
| `kettle-mapper` | Directly touched (Sites 2, 4) |
| `kettle-tasty-emitter` | Directly touched (Sites 1, 3); also depends on `kettle-mapper` |
| `kettle-consumer` | Depends on `kettle-mapper` AND `kettle-tasty-emitter` directly |
| `kettle-testkit` | Depends on `kettle-mapper` AND `kettle-tasty-emitter` directly |
| `kettle-compiler-plugin` | Depends on `kettle-consumer` and `kettle-testkit` (transitive) |
| `kettle-coroutines-runtime` | Depends on `kettle-testkit` (transitive) |
| `kettle-gradle-plugin` | Depends on `kettle-testkit` (transitive) |

This is the same 7-of-8 set Phase 126 used (minus `kettle-consumer-support`, which this phase's 4 sites
never reach — `kettle-consumer-support` has zero `project(":kettle-mapper")`/`project(":kettle-tasty-emitter")`
declarations). Re-verify this closure fresh at gate time in case a build-script edit between now and then
changed any `project(":...")` declaration.

### Wave 0 Gaps
None — existing test infrastructure (all 6 cited test classes already exist and already exercise each of
the 4 sites) covers every phase requirement. No new test file or fixture is needed before implementation;
each plan's own fix is proven by its already-existing targeted test class plus (for Site 2/3/4) the
`verify_verbatim_move.py`-style before/after JUnit-XML count comparison this milestone's every prior phase
has used.

## Sources

### Primary (HIGH confidence — direct file reads at current HEAD, 2026-11-06)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/Scala3TastyEmitter.kt` (lines 1-126, full file)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines 895-930, `Scala3SourceUnit`)
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/EmittedDependency.kt` (lines 25-51)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt` (lines 1-210, full relevant span)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/VarargOverloadDisambiguation.kt` (full file, 124
  lines)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (lines 1-70, 150-350)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` (lines 195-240)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 140-179)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` (lines 475-511, `toScala3` type-alias
  mapping, traces the `fallbackConstruct` call site)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` (lines 310-388, the 3 reason-only
  call sites and the unrelated `SealedHierarchySynthesis.unrepresentableReason`)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` (lines 70-108, confirms this
  is a distinct, unrelated function with no `unrepresentableConstruct` sibling)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/TypeAliasMappingTest.kt` (lines 75-134, confirms the
  "generic alias" refusal test does NOT exercise the documented nullness-mismatch edge case)
- `kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt` (confirms `.nn()`/`assume()` require a
  `BreakContext`, not usable in `Scala3TastyEmitter.writeTo`'s non-`nullable{}` control flow)
- `gradle.properties` (lines 15-19, confirms single Scala leg — `kettleScalaLtsVersion`/
  `kettleScalaLatestVersion` both `3.9.0`)
- `settings.gradle.kts` (lines 35-48, the 12-module list)
- every module's `build.gradle.kts` `project(":kettle-...")` declarations (full repo sweep)
- `.planning/REQUIREMENTS.md` (INVARIANT-01..06 section, traceability table)
- `.planning/ROADMAP.md` (Phase 125/126/127 detail sections, lines 605-754)
- `.planning/STATE.md` (`## Current Position` section, Phase 126 closure entry through Phase 123's own
  roadmap-creation entry)
- `.planning/research/v0.20-cleanup-audit-B.md` (lines 55-152 — this milestone's own prior measurement
  pass already analyzed all 4 sites and proposed the same fix shapes this research independently derived;
  cross-verified, not merely copied)
- `.claude/skills/kotlin-invariant-sealed-hierarchy/SKILL.md` (full)
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` (full)
- `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md` (full)
- `.claude/skills/` directory listing (confirms no other skill directly relevant; `kettle-finding-triage`/
  `kettle-measurement-first-planning` exist but were not in the mandatory-read list and were not consulted
  beyond their general "measure, don't assume" ethos already reflected in Open Question 1)

### Secondary (MEDIUM confidence)
None — every finding in this research is a direct file read at current HEAD, not a web/community source.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Site identification/line numbers: HIGH — every one of the 4 cited files read in full at current HEAD;
  3 of 4 line citations exact, 1 drifted by exactly one line (flagged, not silently corrected).
- Fix designs for Sites 2/3: HIGH — mechanical `.mapNotNull` captures, directly modeled on the project's own
  prior-audit text and this milestone's established `.mapNotNull`-replaces-recompute-after-filter pattern.
- Fix design for Site 1: HIGH on the two options; MEDIUM on which option the planner should pick (a genuine
  scope-tradeoff, not a knowledge gap) — recommendation given, alternative preserved.
- Fix design for Site 4: HIGH on the merge mechanics (branch-for-branch structural identity directly
  verified by reading both function bodies in full); MEDIUM on whether the documented nullness-mismatch
  edge case is still reachable (Open Question 1 — flagged explicitly rather than asserted either way).
- Downstream module closure: HIGH — computed by direct grep of every `build.gradle.kts` in the repo, not
  assumed from a prior phase's citation.
- Validation architecture / test-class mapping: HIGH — every cited test file and test method confirmed to
  exist and to exercise the relevant code path by direct read.

**Research date:** 2026-11-06
**Valid until:** This is an internal-refactor phase researched immediately before planning, on the current
HEAD of an actively-churning repo (prior phases in this same milestone drifted cited line numbers by 1-6
lines within a day of roadmap authorship). Treat this research as valid only until the planner's own
PLAN.md is authored; re-grep each site's exact line numbers again at plan-authoring time if more than a few
hours elapse, and definitely re-grep at execution time if any other concurrent work touches
`kettle-mapper`/`kettle-tasty-emitter`.
