# Phase 81: JSON Any-Candidate-Completion Crash Fix — Research

**Researched:** 2026-10-12
**Domain:** Kotlin→Scala 3 type mapping for a Kotlin companion object referenced **by its own explicit
`.Companion` name** (as a value or as a type) — `kettle-mapper`'s `Scala3TypeMapping.toScala3`/`ownerQualified`,
`kettle-mapper`'s `KotlinToScala3Mapper.mapObjectDef`, and (secondarily) real dotc overload-resolution
semantics already confirmed in Phase 32 (`BYTEARRAY-01/02`).
**Confidence:** HIGH on root-cause identification and on SC4's "same mechanism or different?" question — both
answered by fresh, real measurement performed in this research pass (real derive of `http4k-core`/
`http4k-realtime-core`/`http4k-format-core`/`http4k-format-jackson` 6.58.0.0 through Kettle's own, unmodified,
currently-compiled pipeline; real `javap -p` against the unmodified jars; two independent real `dotc`
compiles — one reproducing the exact crash, one isolating the mechanism down to a single-line value access).
MEDIUM on the concrete fix mechanism (one well-grounded candidate identified, anchored in already-shipped
precedent, but not yet prototyped against a real ASM/TASTY build+execute cycle — that belongs to planning/
execution, not this research).

## Summary

`json(WsMessage$Companion)`'s crash is **real, measured fresh today**, and matches 41-SPIKE.md's
(2026-09-16) own transcript verbatim:

```
Cannot resolve reference to type (org.http4k.websocket.WsMessage : org.http4k.websocket.WsMessage.type).Companion.
The classfile defining the type might be missing from the classpath
or the self type of (org.http4k.websocket.WsMessage : org.http4k.websocket.WsMessage.type) might not contain all transitive dependencies.
```

**SC4's "confirm or refute against BYTEARRAY-01/02" question is answered with a split verdict, not a flat
yes/no — this research REFUTES REQUIREMENTS.md's current framing ("a second, independent manifestation of the
`okio.ByteString` mechanism") as incomplete, and replaces it with a more precise one:**

- **The AMPLIFICATION mechanism IS shared, confirmed real dotc semantics** (Phase 32's own finding, re-confirmed
  here): referencing ANY member of an overloaded name forces dotc to complete every same-named sibling's own
  signature before resolution can proceed, and ONE sibling with an unresolvable type reference crashes the
  WHOLE group — exactly how `BYTEARRAY-01/02` manifested for `okhttp3.RequestBody.create(...)`/`okio.ByteString`,
  and exactly why `json(...)` crashes the moment ANY of its 4 same-named overloads is referenced, even though
  the caller only wants `json(Body$Companion, ...)`.
- **The BROKEN REFERENCE ITSELF IS NOT the same bug as BYTEARRAY-01/02.** BYTEARRAY-01/02's root cause was a
  reference to a Kotlin-compiler-magic type with **no `.class` file anywhere on any real classpath**
  (`kotlin.ByteArray`'s missing `Scala3TypeMapping.BUILTINS` entry). This bug's root cause is different in kind:
  `WsMessage` and its companion are **fully, successfully derived** (confirmed: `http4k-realtime-core`'s own
  derivation report shows `patched=46 backed=112`, zero skip/diagnostic naming `WsMessage` or its companion by
  declaration name) — the companion **exists and is reachable**, but Kettle's type mapper represents a
  reference to it **via the wrong TASTY shape** when the Kotlin classifier is spelled with the literal,
  explicit `.Companion` suffix (`org/http4k/websocket/WsMessage.Companion`, `org/http4k/core/Body.Companion`).

**Root cause, confirmed by direct code reading AND two independent real `dotc` compiles performed in this
research pass:**

`kettle-metadata-frontend`'s `MetadataTypeMapper.splitClassName` (confirmed by reading the function, line
349-356) keeps a nested classifier's dotted simple name intact — `"org/http4k/websocket/WsMessage.Companion"`
becomes `KTypeRef(packageName = "org.http4k.websocket", simpleName = "WsMessage.Companion")`. `kettle-mapper`'s
`Scala3TypeMapping.toScala3` (line 527) then routes **every** dotted `simpleName` — with zero special-casing
for the literal segment `"Companion"` (confirmed: `grep -n "Companion" Scala3TypeMapping.kt` returns **zero**
matches) — through `ownerQualified` (line 253-267), which treats `"Companion"` exactly like an **ordinary
nested class member** (the same path that correctly handles `Either.Left`/`Either.Right`, already shipped and
validated). This produces a Scala3TypeRef that pickles as a path-dependent type lookup — "find a type member
named `Companion` inside the singleton type of the `WsMessage` object" — which is **exactly** the shape dotc's
own error message names verbatim (`(WsMessage: WsMessage.type).Companion`).

But Kettle's own companion-pairing convention (`kettle-model`'s `Scala3Tree.kt`, line 801-802: "A class and its
companion object share ONE `.tasty`... Companionship in TASTY is same-package + same-name + same-file with no
link node") means Kettle **never creates a member literally named `Companion`** anywhere — the companion is
reachable only via the OWNER's own plain name (`WsMessage`/`Body`), Scala-object-style, never via a
Kotlin-style `.Companion` qualifier. `ownerQualified`'s assumption ("the segment after the last dot is an
ordinary nested member") is simply false for this one specific segment value.

**This is confirmed to be a GENERAL bug, not WsMessage-specific** — a second, independent real `dotc` compile
performed in this research pass, isolating `.Companion` as a plain VALUE access (not through the json()
overload group at all), reproduces the identical class of failure for **both** companions involved in the
crash:

```scala
org.http4k.websocket.WsMessage.Companion.toString   // -> "value Companion is not a member of object org.http4k.websocket.WsMessage"
org.http4k.core.Body.Companion.toString              // -> "value Companion is not a member of object org.http4k.core.Body"
```

(`classOf[org.http4k.websocket.WsMessage]` — the CLASS itself, no `.Companion` — resolves fine in the exact
same compile; only the literal `.Companion` access fails.) dotc's error wording differs between the two
reproductions (a plain typer "not a member" error for live Scala source vs. a TASTY-unpickler `MissingType`
crash for the pre-pickled `json(WsMessage$Companion)` parameter signature) because in the first case dotc's
*typer* is the one failing to find the member from source, while in the second case *Kettle itself* already
baked the broken path-dependent reference into `AutoMarshallingJson`'s own pickled TASTY, and it is the
*unpickler* that fails later when a consumer forces completion — same missing-member root cause, two different
observation points.

**A real, un-hand-rolled anchor for the fix already exists in the real bytecode.** `javap -p` on the real,
unmodified `WsMessage.class` confirms kotlinc emits an ordinary, real field:

```
public static final org.http4k.websocket.WsMessage$Companion Companion;
```

— the exact same `@JvmField`-hoisted-constant shape Kettle **already** supports and has already shipped for
`Status.OK`/`Status.CREATED` (FEATURE_PARITY.md: "`@JvmField`-hoisted companion constants... get real,
reachable classfile backing"). Kettle's own extraction currently never surfaces this specific synthetic field
as an ordinary class member (confirmed: no `companionObject`/`isCompanion`-driven field-synthesis code path
exists in `kettle-metadata-frontend`/`kettle-mapper` today) — it is invisible to the mapper entirely, which is
exactly why the type-reference bug above has gone unnoticed until a real call shape (`json(WsMessage$Companion)`)
forced it.

**Primary recommendation:** Treat this as two tightly-coupled, correctly-scoped sub-fixes inside the SAME
root-cause area (companion-as-`.Companion`-reference representation), not a parallel new mechanism:
1. **Type-mapping fix (`kettle-mapper/Scala3TypeMapping.kt`):** special-case a trailing `".Companion"` segment
   in `toScala3`/`unrepresentableReason`, redirecting it to a reference to the OWNER's own already-derived
   module/object type (the companion IS that object, under Kettle's own same-name convention) — NOT through
   `ownerQualified`. This alone fixes the `json(WsMessage$Companion)`/`json(Body$Companion)` TYPE-POSITION
   crash, and makes the idiomatic Kettle-consumer call shape `Jackson.json(org.http4k.websocket.WsMessage, ...)`
   (passing the module object directly, exactly like every other already-shipped companion access in this
   codebase — `Status.OK`, `Response.create(...)`, `Path.of(...)`, never `.Companion`-qualified).
2. **Extraction/mapper fix (companion-field synthesis):** surface kotlinc's real, always-present
   `public static final Outer$Companion Companion` field as an ordinary synthesized `val Companion: <owner's
   module type>` member on the OWNER class, reusing the SAME already-proven `@JvmField`-hoisted-constant
   mechanism `Status.OK` already uses — this is what lets a Scala caller write `WsMessage.Companion` (or
   `Body.Companion`) as a plain VALUE expression, which some real call shapes may still need even once (1)
   lets `json(...)`'s own signature resolve.
Both sub-fixes need the SAME new primitive — "what Scala3TypeRef represents the module type of a companion
object, referenced from a DIFFERENT compilation unit" — which does not exist yet (see Open Questions; this is
this phase's real Wave-0 design question, not a known quantity).

## User Constraints

No `CONTEXT.md` exists for this phase (empty phase directory; `/gsd:discuss-phase` has not run). `ROADMAP.md`'s
own Phase 81 section is the only user-facing scoping document and is treated as authoritative:

> **Goal**: `json(WsMessage$Companion)` resolves without the "any-candidate-forces-completion" crash,
> unblocking the non-inline `http4k-format-jackson` alternative to the already-working inline path.
> **Depends on**: Nothing (independent of Phase 80/82)
> **Requirements**: JSONCOMPLETION-01
> **Success Criteria**:
> 1. A real Scala 3 consumer calls `json(WsMessage$Companion)` against the real derived jar and it succeeds at
>    real JVM execution, with no any-candidate-forces-completion crash.
> 2. The non-inline `http4k-format-jackson` alternative is usable end-to-end from Scala, not just the
>    already-working inline path.
> 3. A permanent regression test reproduces the original crash (RED before, GREEN after), both Scala 3 matrix
>    legs.
> 4. The relationship to `okio.ByteString`/`kotlin.ByteArray`-overload-poisoning (`BYTEARRAY-01/02`) is
>    confirmed or refuted by real measurement, and the finding is recorded.

**This research's own answer to SC4** (so planning does not re-derive it): **partially confirmed, partially
refuted — see Summary.** The any-candidate-forces-completion AMPLIFICATION mechanism is the identical, already-
proven-real dotc semantics `BYTEARRAY-01/02` established. The BROKEN REFERENCE that mechanism amplifies is a
**genuinely different** Kettle bug (a `.Companion`-suffix type-mapping gap, not a missing-`BUILTINS`-entry
magic-type gap) — `REQUIREMENTS.md`'s current wording ("a second, independent manifestation of the
`okio.ByteString` mechanism") should be corrected during this phase's closing bookkeeping to say "the same
amplification mechanism, a different underlying broken reference" rather than implying the SAME fix
(`PRIMITIVE_ARRAY_ELEMENTS`-table-style) would close it — it will not; a `.Companion`-suffix special case is a
structurally different change in a different branch of the same function.

No `Deferred Ideas`/`Claude's Discretion` sections apply (no CONTEXT.md). Phase 80 (companion-factory
construction, `PATHOF-01`) and Phase 82 (Arrow package-facade overload matching, `ARROWFACADE-01`) are
confirmed independently unrelated to this phase's mechanism — neither touches `Scala3TypeMapping.toScala3`'s
dotted-classifier branch.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| JSONCOMPLETION-01 | `json(WsMessage$Companion)` no longer crashes with an any-candidate-forces-completion failure; the non-inline `http4k-format-jackson` alternative is usable end-to-end. | This document's Summary identifies the EXACT decline point (`Scala3TypeMapping.kt:527`'s `ownerQualified` branch, with zero `.Companion` special-casing), confirms it is a GENERAL bug (reproduced independently for both `WsMessage.Companion` and `Body.Companion`, not WsMessage-specific), confirms the amplification mechanism is Phase 32's already-proven-real dotc semantics, and proposes a concrete two-part fix anchored in already-shipped precedent (`@JvmField`-hoisted companion constants, `Status.OK`'s own mechanism). Architecture Patterns gives exact file/line citations; Common Pitfalls documents the two-reproduction-shape trap; Open Questions names the one real unknown (how to pickle "the module type of an externally-referenced companion") for planning's Wave 0. |

## Standard Stack

No new libraries. This is pure internal-engine work inside `kettle-mapper`'s existing type-mapping layer
(`Scala3TypeMapping.kt`) plus, if the companion-field-synthesis half is taken, `kettle-metadata-frontend`/
`kettle-mapper`'s existing extraction/mapping layer — the identical modules `BYTEARRAY-01/02` (Phase 32) and
the `@JvmField`-hoisted-companion-constant fix already touched.

| Component | Version | Purpose |
|-----------|---------|---------|
| `org.http4k:http4k-core:6.58.0.0` | pinned, real, unmodified | `Body`/`Body$Companion` — the already-working half of the crash (confirmed independently broken too, see Summary) |
| `org.http4k:http4k-realtime-core:6.58.0.0` | pinned, real, unmodified | `WsMessage`/`WsMessage$Companion` — the acceptance target named in ROADMAP's SC1 |
| `org.http4k:http4k-format-core:6.58.0.0` | pinned, real, unmodified | `AutoMarshallingJson.json(...)`'s 4 same-named overloads — the declaring site whose own signature carries the broken reference |
| `org.http4k:http4k-format-jackson:6.58.0.0` | pinned, real, unmodified | `Jackson` — the real consumer-facing object the phase's own ROADMAP SC1/SC2 call shape resolves through |

## Architecture Patterns

### The exact decline point, read verbatim from the current (already-shipped) source

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:510-527 (toScala3, abbreviated)
val builtin = BUILTINS[dottedName]
val primitiveArrayElement = PRIMITIVE_ARRAY_ELEMENTS[dottedName]
return when {
    isTypeParameterRef -> Scala3TypeRef.typeParam(simpleName)
    nullableBox != null -> nullableBox.copy(typeArguments = mappedArguments)
    builtin != null -> builtin.copy(typeArguments = mappedArguments)
    simpleName.contains('.') -> ownerQualified(packageName, simpleName, mappedArguments)
    // ^ EVERY dotted simpleName, including "WsMessage.Companion"/"Body.Companion", routes here —
    //   zero special-casing for the literal segment "Companion" anywhere in this file (grep confirms 0 hits).
    ...
}
```

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:253-267 (ownerQualified, in full)
internal fun ownerQualified(
    packageName: String,
    dottedSimpleName: String,
    typeArguments: List<Scala3TypeRef> = emptyList(),
): Scala3TypeRef {
    val segments = dottedSimpleName.split('.')
    return if (segments.size == 1) {
        Scala3TypeRef(packageName, dottedSimpleName, typeArguments = typeArguments)
    } else {
        val owner = (0 until segments.size - 1).fold(null) { owner: Scala3TypeRef?, i ->
            Scala3TypeRef(if (i == 0) packageName else "", segments[i], owner = owner)
        }
        Scala3TypeRef("", segments.last(), typeArguments = typeArguments, owner = owner)
        // For "WsMessage.Companion": owner = Scala3TypeRef(pkg, "WsMessage"), result =
        // Scala3TypeRef("", "Companion", owner = owner) -- a request to look up a MEMBER TYPE
        // named "Companion" INSIDE WsMessage. This shape is correct for a GENUINE nested class
        // (Either.Left) but WRONG for a companion, which Kettle never gives a member named "Companion".
    }
}
```

This `ownerQualified` shape is the SAME, already-shipped, already-validated mechanism behind "Nested case
classes as companion-object members (`Either.Left`/`Right`, `Ior.Both`)" (FEATURE_PARITY.md) — it is correct
for an ordinary nested class. It is simply never been taught that `"Companion"` is not an ordinary nested class
name in Kettle's own emission model.

### Companion-pairing convention that makes `ownerQualified`'s assumption false for this one segment

```kotlin
// kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt:801-802
// "A class and its companion object share ONE `.tasty`, so a source unit carries an optional [classDef] and
//  an optional [objectDef] under a shared [rootName]. Companionship in TASTY is same-package + same-name +
//  same-file with no link node"
```

There is no code path anywhere that creates a member literally named `"Companion"` — the companion is reached
only by the OWNER's own plain name. `KotlinToScala3Mapper.mapObjectDef` (line 1076-1143) confirms this is a
KNOWN, previously-flagged gap in the ADJACENT problem of "what is the companion's own real JVM host name":

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1132-1140
jvmFacadeInternalName = when {
    decl.isCompanion -> ""
    // ^ "a companion's real JVM host (e.g. `Widget$Companion`) is a different, unmeasured shape this
    //   plan's scope does not cover; leaving it empty means ModuleFacadeRuntimeBacking safely SKIPS a
    //   companion member rather than guessing a host that is not actually correct." (verbatim comment,
    //   from an EARLIER phase -- this is a pre-existing, already-acknowledged open gap in exactly the
    //   area this phase's fix needs to resolve.)
    pkg.isEmpty() -> simpleName
    else -> "${pkg.replace('.', '/')}/$simpleName"
},
```

### Real measured facts (via `javap -p` on the real, unmodified `http4k-realtime-core-6.58.0.0.jar`/
`http4k-core-6.58.0.0.jar`, commands run during this research, outputs quoted exactly)

```
public final class org.http4k.websocket.WsMessage {
  public static final org.http4k.websocket.WsMessage$Companion Companion;   // real, ordinary, @JvmField-style
  ...
}
public final class org.http4k.websocket.WsMessage$Companion {
  private org.http4k.websocket.WsMessage$Companion();
  public org.http4k.websocket.WsMessage$Companion(kotlin.jvm.internal.DefaultConstructorMarker);
  // genuinely EMPTY otherwise -- WsMessage's own companion declares zero members; it exists purely as a
  // phantom/witness TYPE TAG so AutoMarshallingJson.json(WsMessage.Companion) can dispatch on it
}
public abstract class org.http4k.format.AutoMarshallingJson<NODE> extends org.http4k.format.AutoMarshalling
    implements org.http4k.format.Json<NODE> {
  public <IN> org.http4k.lens.BiDiLensSpec<IN, NODE> json(org.http4k.lens.BiDiLensSpec<IN, java.lang.String>);
  public org.http4k.lens.BiDiBodyLensSpec<NODE> json(org.http4k.core.Body$Companion, java.lang.String,
      org.http4k.lens.ContentNegotiation, org.http4k.core.ContentType);     // the overload the consumer wants
  public org.http4k.lens.BiDiWsMessageLensSpec<NODE> json(org.http4k.websocket.WsMessage$Companion);  // poisons the group
}
```

`http4k-format-core`'s own real POM (verified: `~/.gradle/caches/modules-2/.../http4k-format-core-6.58.0.0.pom`)
declares `http4k-realtime-core` as a genuine `compile`-scope dependency — this is a REAL, declared dependency
relationship, not an accidental optional reference, confirming the real Gradle/sbt/Mill classpath resolution
always puts `http4k-realtime-core` (and `WsMessage`) on `http4k-format-core`'s own derivation classpath.

### Real measured derivation state (fresh, real derive performed in this research pass, through Kettle's own
unmodified, currently-compiled pipeline — `DerivedJarAssembler.assemble`, exactly the production entry point
the real Gradle/sbt/Mill plugins call)

- `http4k-core` → `patched=156 backed=311 skipped=44` (44 skips, none naming `Body`/`Body$Companion`).
- `http4k-realtime-core` → `patched=46 backed=112 skipped=6` (6 skips, none naming `WsMessage`/`WsMessage$Companion`
  — the 4 secondary-constructor `UnsupportedFeature(DEFAULT_ARGUMENT)` entries for `WsMessage` are a separate,
  pre-existing, correctly-scoped limitation — only secondary constructors are refused, the PRIMARY constructor
  and the class/companion declarations themselves derive successfully).
- `http4k-format-core` → `patched=8 backed=9 skipped=2` (2 skips, unrelated `httpBodyLens$default` bridges).
  `AutoMarshallingJson.tasty` itself is only 662 bytes and, confirmed by direct byte inspection (`zipfile`+regex
  scan of the printable name table), contains **none** of `json`/`jsonLens`/`invoke`/`Body`/`WsMessage`/
  `Companion` as pickled names — i.e. `json(Body$Companion,...)`/`json(WsMessage$Companion)` themselves are
  NOT the thing that's broken at derivation time; they are declared and derived without any logged refusal.
  **This means the crash is purely a consumer-side TASTY-unpickling failure at the REFERENCE site, not a
  derivation-time omission** — consistent with the root cause being in how the parameter TYPE is pickled
  (`.Companion`-as-`ownerQualified`), not in whether the method itself is emitted.
- `http4k-format-jackson` → `patched=2 backed=6 skipped=0`.

### Two independent real `dotc` compiles performed in this research pass

**Compile 1 — reproduces the exact ROADMAP SC1 crash, fresh, today:**
```scala
val j: org.http4k.format.AutoMarshallingJson[com.fasterxml.jackson.databind.JsonNode] = org.http4k.format.Jackson
val spec = j.json(org.http4k.core.Body, "", org.http4k.lens.ContentNegotiation.None, org.http4k.core.ContentType.APPLICATION_JSON)
```
```
-- Error: .../Json81Probe.scala:5:17
5 |    val spec = j.json(
  |                 ^
  |Cannot resolve reference to type (org.http4k.websocket.WsMessage : org.http4k.websocket.WsMessage.type).Companion.
  |The classfile defining the type might be missing from the classpath
  |or the self type of (org.http4k.websocket.WsMessage : org.http4k.websocket.WsMessage.type) might not contain all transitive dependencies.
1 error found
```
(Matches 41-SPIKE.md's `evidence/41-01-spike-b-format-jackson.txt` transcript from 2026-09-16 verbatim —
confirms the bug is still live today, unchanged by any work since.)

**Compile 2 — isolates `.Companion` as a bare VALUE access, with NO `json(...)` overload group involved at
all, against the SAME real derived `http4k-realtime-core`/`http4k-core` jars:**
```scala
object WsControl { def companionOnly(): String = org.http4k.websocket.WsMessage.Companion.toString }
object BodyControl { def companionOnly(): String = org.http4k.core.Body.Companion.toString }
```
```
-- [E008] Not Found Error: WsControl.scala:7:63
  value Companion is not a member of object org.http4k.websocket.WsMessage
-- [E008] Not Found Error: BodyControl.scala:3:53
  value Companion is not a member of object org.http4k.core.Body
```
(`classOf[org.http4k.websocket.WsMessage]` in the SAME compile unit resolves with zero error — only the
`.Companion` access fails.) **This is the key new finding this research adds beyond 41-SPIKE.md**: the bug is
not specific to `WsMessage`, not specific to the `json(...)` overload-completion amplifier, and not a
derivation omission — it is a general, standalone `.Companion`-reference gap that ANY real Kotlin API using the
explicit `.Companion` idiom (as a value or as a type) will hit.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Representing "a reference to class Foo's own nested member" | A new TASTY-shape special case from scratch | `ownerQualified` (already shipped, validated for `Either.Left`/`Ior.Both`) | Correct for GENUINE nested classes; only needs ONE new guard (reject/redirect when the trailing segment is literally `"Companion"`), not a rewrite |
| Backing a real, `@JvmField`-hoisted companion constant with reachable classfile access | New ad-hoc field-reading bytecode | The ALREADY-SHIPPED `@JvmField`-hoisted-companion-constant mechanism (`CompanionFieldRuntimeBacking.kt`, proven for `Status.OK`/`Status.CREATED`, `CompanionFixtureTest.kt`) | `WsMessage.Companion`'s real backing field (`public static final WsMessage$Companion Companion`) is STRUCTURALLY IDENTICAL to `Status.OK`'s (`public static final Status OK`) — same shape, same proven mechanism, different declaring class |
| Deciding what the companion's own real JVM host classfile is named, for backing purposes | Re-deriving this from scratch | The real bytecode ALREADY names it unambiguously (`Outer$Companion`) — confirmed via `javap`; the gap is purely that `KotlinToScala3Mapper.mapObjectDef`'s `jvmFacadeInternalName = ""` for companions (line 1132-1140) never records this already-known fact anywhere reusable | The "unmeasured shape" comment at that exact line is the SAME open gap this phase's fix needs filled — closing it benefits more than just this one bug |

**Key insight:** every piece this fix needs — a real, reachable `@JvmField`-style companion-constant backing
mechanism, and an already-proven "nested-classifier-to-owner-qualified-type" mapper branch — already exists in
this codebase for OTHER, structurally identical shapes. The new work is teaching `Scala3TypeMapping` that the
literal segment `"Companion"` is special (it means "the owner's own module, not a member of it"), and teaching
`KotlinToScala3Mapper`/extraction that kotlinc's own synthetic `Companion` field is a real, always-present,
always-backable member worth surfacing — not inventing new pickling or bytecode-emission primitives.

## Common Pitfalls

### Pitfall 1: Assuming the crash is `WsMessage`-specific (or `http4k-realtime-core`-incompleteness-specific)
**What goes wrong:** Scoping the fix narrowly to "make `WsMessage`'s own derivation complete enough that its
companion resolves," e.g. chasing the `kotlin/Function1`/`unresolved supertype classifier` diagnostics already
logged for `http4k-realtime-core`'s `ws.kt`/`sse.kt`/`SseResponse.kt` (none of which actually name `WsMessage`
or its companion).
**Why it happens:** 41-SPIKE.md's own prose speculated this connection ("plausibly among the incompletely-
derived surface this crash is rooted in") without isolating `.Companion` access independently — a reasonable
hypothesis at the time, but this research's Compile 2 (above) directly disproves it: `Body.Companion` (in
`http4k-core`, which has ZERO `unresolved supertype classifier`/incomplete-derivation diagnostics anywhere)
fails in the EXACT SAME way.
**How to avoid:** Fix the GENERAL `.Companion`-suffix type-mapping gap in `Scala3TypeMapping`, not anything
`http4k-realtime-core`-specific. Re-run Compile 2's own two-line probes (`WsControl`/`BodyControl` shape) as
the very first Wave-0 regression check — both must flip GREEN from the same single change.
**Warning signs:** A fix that only touches `kettle-metadata-frontend`'s handling of `http4k-realtime-core`-only
diagnostics, or that only adds a `WsMessage`-named special case anywhere.

### Pitfall 2: Fixing only the TYPE-position case, silently leaving the VALUE-position case broken
**What goes wrong:** Patching `Scala3TypeMapping.toScala3` so `json(WsMessage$Companion)`'s SIGNATURE resolves
(closing ROADMAP SC1's literal crash), while `WsMessage.Companion`/`Body.Companion` written as a bare VALUE
expression in Scala source still fails with "not a member" — meaning a Scala caller could never actually
CONSTRUCT an argument satisfying that parameter type by writing the Kotlin-idiomatic `.Companion` spelling.
**Why it happens:** The crash ROADMAP SC1 names is the TYPE-position failure; it is easy to declare victory the
moment that one compile error disappears, without checking whether a REAL CALL (passing an actual argument)
also succeeds.
**How to avoid:** The regression test (ROADMAP SC1/SC2) must assert a REAL, EXECUTING call — `Jackson.json(...)`
actually invoked with a real argument satisfying the `WsMessage$Companion`/`Body$Companion`-typed parameter,
not merely a type that type-checks in isolation. Per the project's own established convention (every other
companion fix in this codebase — `Status.OK`, `Path.of(...)` — is accessed WITHOUT the `.Companion` qualifier),
the natural, idiomatic call shape to prove is `Jackson.json(org.http4k.core.Body, "", ...)` (passing the module
object directly, dropping `.Companion` entirely) — confirm this is what the fix's own type-mapping redirect
makes possible, and decide explicitly (per Open Question 1) whether the literal `.Companion`-suffixed VALUE
spelling also needs to work, or whether the bare-object spelling is accepted as the supported idiom.

### Pitfall 3: Regressing the already-shipped, already-validated `ownerQualified` path for genuine nested classes
**What goes wrong:** Special-casing `"Companion"` too broadly (e.g. stripping ANY trailing segment that happens
to be named `"Companion"`, even for a hypothetical real nested class legitimately named `Companion` by some
other library — a pathological but not impossible edge case), or restructuring `ownerQualified` itself in a way
that changes its behavior for `Either.Left`/`Ior.Both`.
**Why it happens:** Both shapes dot-chain through the exact same function and the exact same `simpleName
.contains('.')` guard.
**How to avoid:** Add the `.Companion` redirect as a NEW branch tried BEFORE `ownerQualified` is reached (not a
change inside `ownerQualified` itself), keyed on BOTH "last segment is literally `Companion`" AND (if feasible
to determine at this layer) "the owner class genuinely has a companion" — never on string shape alone.
**Warning signs / regression tests to re-run untouched:** `NestedClassShapeAcceptanceTest.kt` and the Arrow
`Either.Left`/`Either.Right`/`Ior.Both` acceptance tests — all MUST stay green, unchanged.

## Code Examples

### Verified: the exact real crash this phase closes (fresh real measurement, this research pass — see
Architecture Patterns "Compile 1" above for the full transcript)

```scala
org.http4k.format.Jackson.json(org.http4k.core.Body, "", org.http4k.lens.ContentNegotiation.None, org.http4k.core.ContentType.APPLICATION_JSON)
// -> Cannot resolve reference to type (WsMessage : WsMessage.type).Companion.
```

### Verified: the general, standalone `.Companion`-access gap (fresh real measurement, this research pass —
"Compile 2" above), the regression shape any fix must flip GREEN

```scala
org.http4k.websocket.WsMessage.Companion.toString   // value Companion is not a member of object WsMessage
org.http4k.core.Body.Companion.toString              // value Companion is not a member of object Body
```

### Verified: the real bytecode anchor the fix should reuse (`javap -p`, real unmodified jar)

```
public final class org.http4k.websocket.WsMessage {
  public static final org.http4k.websocket.WsMessage$Companion Companion;
}
```
— structurally identical to the already-shipped `Status.OK` shape (`public static final Status OK`), which
`CompanionFieldRuntimeBacking.kt`/`CompanionFixtureTest.kt` already prove reachable end to end.

## State of the Art

| Old Approach | Current/Needed Approach | When Changed | Impact |
|--------------|------------------------|---------------|--------|
| `Scala3TypeMapping.toScala3`'s dotted-`simpleName` branch treats every nested classifier as an ordinary member (`ownerQualified`) | Add a `.Companion`-suffix-specific redirect to the owner's own module type, BEFORE the generic `ownerQualified` branch | This phase, if planned as recommended | Fixes `json(WsMessage$Companion)`/`json(Body$Companion)`'s TYPE position; also fixes every other real-library API that names a companion type explicitly, not just this one call shape |
| `KotlinToScala3Mapper.mapObjectDef` leaves `jvmFacadeInternalName = ""` for every companion, with an explicit "unmeasured shape, don't guess" comment | Record the companion's real JVM host (`Outer$Companion`, always a known, structural fact from the real classifier string) and optionally synthesize a `val Companion: <module type>` member on the owner, reusing the `@JvmField`-hoisted-constant mechanism | This phase, if the VALUE-position half is taken (see Open Question 1) | Lets a Scala caller write the literal, Kotlin-idiomatic `.Companion` spelling, not just the bare-module-object spelling |

No externally-facing API/library changed here — purely an internal engine evolution, matching the project's
own established framing for Phase 32/80.

## Open Questions

1. **Does this phase need to fix the VALUE-position `.Companion` access (`Body.Companion.toString`), or is it
   sufficient to fix only the TYPE-position case so `json(...)`'s signature resolves, accepting the bare-module-
   object spelling (`Jackson.json(org.http4k.core.Body, ...)`, no `.Companion`) as the supported idiom?**
   - What we know: ROADMAP's own SC1 call shape (`json(WsMessage$Companion)`) is phrased as the real http4k call
     shape, which in Kotlin IS spelled with `.Companion` implicitly (http4k's own Kotlin source passes the
     companion instance, which Kotlin callers never spell as `.Companion` either — Kotlin callers just write
     `Body`/`WsMessage` bare too, since Kotlin's own type inference resolves the companion automatically).
     Scala has no such implicit companion-object inference; a Scala caller must name SOMETHING explicitly as the
     argument. The TYPE-position fix alone (Candidate, redirecting the mapper) makes the bare-module-object
     spelling (`Jackson.json(org.http4k.core.Body, ...)`) both type-check and execute correctly, matching the
     mechanism's idiomatic precedent elsewhere in this codebase (`Status.OK` not `Status.Companion.OK`).
   - What's unclear: whether ROADMAP's SC1/SC2 intends the literal `.Companion`-suffixed spelling to ALSO work
     (full Kotlin-source fidelity) or whether the bare-object spelling is an acceptable, disclosed substitution
     (consistent with how every other companion-factory call in `examples/consumer-showcase` is already
     disclosed as "accessed without `.Companion`").
   - Recommendation: plan BOTH sub-fixes (type-mapping redirect + companion-field synthesis) as two waves, but
     treat the type-mapping redirect as the REQUIRED minimum to close ROADMAP SC1/SC2 literally (unblocks
     `json(...)`'s own signature and the bare-object call shape), and the companion-field synthesis as a
     stretch goal unless the planner's own gate evidence finds a REAL call site that needs literal `.Companion`
     syntax specifically. Decide and record this explicitly — don't silently assume one or the other.

2. **What is the correct TASTY shape for "a reference, from a DIFFERENT compilation unit/jar, to the module
   type of an externally-derived companion object"?**
   - What we know: `kettle-tasty-emitter/Scala3TreePickler.kt` already has `moduleClassTypeRef`/`moduleValue`
     (line 723-938) for pickling a module's OWN self-type/value references WITHIN the same unit's own pickling
     pass. Whether that exact shape is reusable, unchanged, for an EXTERNAL reference (format-core's own
     `AutoMarshallingJson.json(WsMessage$Companion)` parameter, referencing a companion derived in a DIFFERENT
     jar/unit — `http4k-realtime-core`) has not been measured.
   - What's unclear: whether an external cross-unit module-type reference needs the SAME TASTY tag sequence as
     an internal self-type reference, or a different one (e.g. a plain `TYPEREF <objectClassName> ->
     TERMREFpkg <package>` using dotc's own internal module-class naming convention, which this research did not
     measure against a real round-trip).
   - Recommendation: this is the real, un-derisked design question for planning's Wave 0 — a small, isolated
     spike (a synthetic two-unit fixture: a plain class+companion in one file, an external function in a SECOND
     file referencing the companion's type, both run through Kettle's real pipeline + real `dotc` compile)
     should resolve it BEFORE wiring the fix into `Scala3TypeMapping`, exactly mirroring this project's own
     "measurement before code" discipline (`kettle-research-assumption-validation` skill) and Phase 80's own
     "isolated ASM+real-JVM spike first" precedent.

3. **Does the `@JvmField`-hoisted-companion-constant mechanism (`CompanionFieldRuntimeBacking.kt`) already
   generalize cleanly to a companion field whose VALUE is the companion OBJECT ITSELF (not an ordinary
   constant), or does it assume the field's declaring class and the field's TYPE are unrelated (as for
   `Status.OK: Status`, where `OK`'s type is the SAME class, not a DIFFERENT companion class)?**
   - What we know: `Status.OK`'s shape is `Outer.CONST: Outer` (same type as declaring class). `WsMessage
     .Companion`'s shape is `Outer.Companion: Outer$Companion` (a DIFFERENT, specifically-the-companion's-own
     type) — structurally similar (both are real, reachable `GETSTATIC`-backed fields) but not proven identical
     in the existing mechanism's own assumptions.
   - What's unclear: whether `CompanionFieldRuntimeBacking.kt`'s current code generalizes to this shape
     unchanged, or needs its own small extension.
   - Recommendation: read `CompanionFieldRuntimeBacking.kt` in full during planning (not fully read in this
     research pass, time-boxed) before committing to "reuse as-is" vs. "reuse with a small extension" in the
     plan's own task breakdown.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (`libs.junit.jupiter`), via Gradle `useJUnitPlatform()` — already wired repo-wide |
| Config file | `kettle-mapper/build.gradle.kts` / `kettle-testkit/build.gradle.kts` (module-local `dependencies`/`tasks.test` blocks); no separate JUnit config file |
| Quick run command | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs for `kettle-testkit` via `-Dkettle.scalaOracle.version=<3.9.0\|3.3.8>`, matching every prior fix phase's own convention) |
| Phase gate | Full suite green, both Scala 3 matrix legs, before `/gsd:verify-work` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| JSONCOMPLETION-01 | A new `kettle-testkit` probe configuration resolves real `http4k-format-jackson`/`http4k-format-core`/`http4k-realtime-core`/`jackson-module-kotlin` 6.58.0.0 jars (mirroring the existing `okhttpProbe` pattern) | infra | `./gradlew :kettle-testkit:test --tests "*JsonCompletion*"` (new) | ❌ Wave 0 — no `http4k-format-jackson`/`http4k-realtime-core`/`jackson-module-kotlin` probe configuration exists in `kettle-testkit/build.gradle.kts` today (confirmed by grep) |
| JSONCOMPLETION-01 | `Scala3TypeMapping.toScala3`/`unrepresentableReason` redirect a `.Companion`-suffixed classifier to the owner's own module type instead of `ownerQualified` | unit | `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"` | ❌ Wave 0 — needs a new test case pinning both the redirect and the regression guard (Pitfall 3: `Either.Left`/`Ior.Both` shapes stay unchanged) |
| JSONCOMPLETION-01 | A real Scala 3 consumer calls `Jackson.json(org.http4k.core.Body, "", ContentNegotiation.None, ContentType.APPLICATION_JSON)` against the real derived jars and it succeeds at real JVM execution — the RED-before/GREEN-after regression test ROADMAP SC3 names | smoke / real-JVM acceptance | A new `kettle-testkit` consumer-proof test, modeled on `RequestBodyConsumerProofTest.kt`/`Http4kConsumerProofTest.kt`'s own style | ❌ Wave 0 — new test file |
| JSONCOMPLETION-01 (regression) | `WsMessage.Companion`/`Body.Companion` written as a bare VALUE access — this research's own Compile 2 shape — resolves correctly after the fix (confirms the general gap is closed, not just the one json() call shape) | unit / smoke | Same new test file(s) above, or a dedicated small fixture mirroring this research's `WsControl`/`BodyControl` probes | ❌ Wave 0 |
| JSONCOMPLETION-01 (regression) | `Either.Left`/`Either.Right`/`Ior.Both` nested-class access stays unregressed | smoke | `./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*"` | ✅ already exists |
| JSONCOMPLETION-01 (relationship to BYTEARRAY) | `RequestBodyConsumerProofTest`'s own existing `ByteArray`-overload regression stays green (confirms the amplification mechanism re-use doesn't regress Phase 32's own fix) | smoke | `./gradlew :kettle-testkit:test --tests "*RequestBodyConsumerProofTest*"` | ✅ already exists |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:test --tests "*Scala3TypeMapping*"`
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs for `kettle-testkit`)
- **Phase gate:** Full suite green (both matrix legs) before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A new `http4kFormatJacksonProbe`/`http4kRealtimeCoreProbe`/`jacksonModuleKotlinProbe` set of Gradle
      configurations in `kettle-testkit/build.gradle.kts`, mirroring the existing `okhttpProbe` pattern exactly
      — none of these four real jars are resolved by any existing configuration today.
- [ ] The isolated two-unit TASTY spike named in Open Question 2 — BEFORE wiring any fix into
      `Scala3TypeMapping`/`Scala3TreePickler`, prove the exact cross-unit module-type-reference shape against a
      real `dotc` compile+execute cycle.
- [ ] A new `Scala3TypeMappingTest.kt` (or equivalent) case pinning the `.Companion`-suffix redirect, with an
      explicit regression pin for `Either.Left`/`Ior.Both`'s existing `ownerQualified` shape.
- [ ] A new consumer-proof test exercising the real `Jackson.json(Body, ...)` call end to end (RED before the
      fix, GREEN after), on both Scala 3 matrix legs.
- [ ] (If Open Question 1 resolves "yes, fix the VALUE-position case too") a read of
      `CompanionFieldRuntimeBacking.kt` in full (Open Question 3), plus a new test extending it for the
      "companion field whose value is a different, companion-typed class" shape.
- No new test framework/config install needed — JUnit Jupiter is already fully wired in every touched module.

## Sources

### Primary (HIGH confidence)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (read in full this research) — the
  exact current `toScala3`/`ownerQualified`/`unrepresentableReason` logic; confirmed via `grep -n "Companion"`
  that ZERO special-casing exists anywhere in this file.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (read `mapObjectDef`, line
  1076-1143) — the pre-existing, explicitly-flagged `jvmFacadeInternalName = ""` gap for companions.
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (grepped for "companion") — the
  same-package+same-name+same-file companionship convention that makes `ownerQualified`'s assumption false for
  the `"Companion"` segment.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` (`splitClassName`, line
  349-356) — confirms a nested classifier's dotted simple name (`"WsMessage.Companion"`) stays intact into
  `KTypeRef`, the exact shape that later reaches `ownerQualified`.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (grepped for
  `moduleClassTypeRef`/`moduleValue`) — the existing, already-proven module-self-type pickling primitives Open
  Question 2 asks whether to reuse unchanged for an external reference.
- Direct `javap -p` inspection (this research, fresh) of the real, unmodified `WsMessage.class`/
  `WsMessage$Companion.class`/`AutoMarshallingJson.class` (`http4k-realtime-core-6.58.0.0.jar`/
  `http4k-format-core-6.58.0.0.jar`, both resolved via `~/.gradle/caches`) — the real `public static final
  WsMessage$Companion Companion` field, the real empty `WsMessage$Companion` class, and the real 3-overload
  `json(...)` signature set.
- Real `http4k-format-core-6.58.0.0.pom` (this research, fresh) — confirms `http4k-realtime-core` is a genuine
  `compile`-scope dependency, ruling out "narrow test classpath" as an explanation for the crash.
- Two independent real `dotc` (`scala3-compiler_3:3.3.8`) compiles performed in this research pass (via
  `dotty.tools.dotc.Driver`, invoked reflectively against real, freshly-derived jars from Kettle's own
  unmodified, currently-compiled `DerivedJarAssembler.assemble` production entry point) — "Compile 1"
  reproduces ROADMAP SC1's exact crash text verbatim; "Compile 2" isolates `.Companion`-as-value access for
  BOTH `WsMessage` and `Body`, independent of the `json(...)` overload group, confirming the general (not
  WsMessage-specific) nature of the gap. Both transcripts quoted verbatim in Architecture Patterns above.
- `.planning/milestones/v0.5-phases/32-requestbody-fidelity-bytearray-abstract/32-RESEARCH.md` (read in full) —
  the already-proven-real "any-candidate-forces-completion" dotc semantics this phase's own amplification
  mechanism re-uses, and the exact BYTEARRAY-01/02 root cause this phase's own root cause is contrasted against.
- `.planning/milestones/v0.6-phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md` and
  `evidence/41-01-spike-b-format-jackson.txt` (read in full) — the original 2026-09-16 discovery of this crash,
  confirmed still reproducing identically today.
- `docs/FEATURE_PARITY.md` (searched for "any-candidate-forces-completion", "ByteArray", "@JvmField") — the
  already-documented `BYTEARRAY-01/02` mechanism this phase's SC4 asks to confirm/refute against, and the
  already-shipped `@JvmField`-hoisted-companion-constant mechanism this phase's fix should reuse.
- `examples/consumer-showcase/src/main/scala/Main.scala` (read in full) — `EventApi`'s own comment already
  disclosing this exact crash and its (partially correct) hypothesis about the shared mechanism.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` — `JSONCOMPLETION-01`'s definition and the milestone's
  own "no shared root cause across Phase 80/81/82" framing (confirmed true for the AMPLIFICATION mechanism's
  relationship to Phase 32, which is a PRIOR milestone, not Phase 80/82).
- `.planning/phases/80-lens-companion-factory-construction-fix/80-RESEARCH.md` — the template/style this
  document follows, and confirmation that Phase 80/82 touch unrelated mechanisms.

### Secondary (MEDIUM confidence)
- None used beyond primary sources — no WebSearch/Context7 lookups were needed; this is entirely
  internal-codebase archaeology plus direct `javap`/real-`dotc`-compile measurement against real, locally
  cached dependency jars and Kettle's own real, unmodified, currently-compiled derivation pipeline, all
  HIGH-confidence source types per this project's own hierarchy.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Root cause identification (`.Companion`-suffix type-mapping gap, general not `WsMessage`-specific): HIGH —
  confirmed by direct source reading (zero `"Companion"` special-casing anywhere in `Scala3TypeMapping.kt`) AND
  two independent real `dotc` compiles performed fresh in this research pass, one reproducing the exact ROADMAP
  crash, one isolating the mechanism to a bare value access for BOTH companions involved.
- SC4 (same mechanism as BYTEARRAY-01/02, or different?): HIGH — amplification mechanism confirmed shared
  (real dotc semantics, already proven in Phase 32); broken-reference root cause confirmed DIFFERENT (a
  representation-shape bug on a fully-derived type, not a missing-`BUILTINS`-entry magic-type bug) — a split
  verdict, stated precisely rather than forced into a single yes/no.
- Fix mechanism (type-mapping redirect + optional companion-field synthesis): MEDIUM — the type-mapping
  redirect is well-anchored in already-shipped precedent (`ownerQualified`'s own shape, `@JvmField`-hoisted
  constants), but the exact cross-unit TASTY shape for "the module type of an externally-referenced companion"
  has not been prototyped against a real ASM/TASTY build+execute cycle (Open Question 2) — explicitly flagged
  as planning's own first spike, not asserted as proven.
- Scope boundary vs Phase 80/82: HIGH — independently confirmed no mechanism overlap (Phase 80 is a
  module-facade-superclass-construction decline in `ModuleFacadeRuntimeBacking`; Phase 82 is an
  overload-disambiguation limit for `FunctionN`-shaped parameters on package facades; neither touches
  `Scala3TypeMapping.toScala3`'s dotted-classifier branch at all).

**Research date:** 2026-10-12
**Valid until:** 30 days (stable internal codebase; the four external dependencies are version-pinned
`6.58.0.0`/`2.22.2` and unlikely to change mid-milestone).
