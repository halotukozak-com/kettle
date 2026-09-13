# Phase 38: Companion-Surface Backing - Research

**Researched:** 2026-09-13
**Domain:** Kettle's Kotlin-companion-surface derivation and classfile runtime backing (`kettle-mapper` +
`kettle-metadata-frontend` + `kettle-tasty-emitter`)
**Confidence:** HIGH (both bugs re-reproduced fresh this session against real `http4k-core:6.58.0.0`; root
causes confirmed via direct Kotlin-metadata inspection, not inferred from symptoms alone)

## Summary

COMPANION-01 and COMPANION-02 share **one root cause**, freshly confirmed this session by reading the real
Kotlin `@Metadata` off `Status$Companion`/`Response$Companion` directly (via `kotlin-metadata-jvm`'s own
`KmProperty`/`KmFunction` APIs, the same library `kettle-metadata-frontend` already depends on):

**Kettle's companion-surface derivation computes the expected real JVM host member name/shape purely from
Kotlin's *source-level* name and declaration kind, never from the real compiled JVM ABI ground truth that
`kotlin-metadata-jvm` already exposes per-member (`KmFunction.signature`, `KmProperty.getterSignature` /
`.fieldSignature`).** Two real Kotlin JVM-ABI conventions diverge from that naive source-name assumption:

1. **`@JvmField` on a companion property** (`Status.OK`, `.CREATED`, ...): compiles to a real **static field
   hoisted onto the enclosing class** (`Status.OK` the field), never a getter method on `Status$Companion`.
   Measured directly: `KmProperty.getterSignature` is `null`, `KmProperty.fieldSignature` is
   `OK:Lorg/http4k/core/Status;`. Kettle's mapper nonetheless models `OK` as a companion getter-shaped
   member, and the emitter's runtime-backing pass looks for `Status$Companion.getOK()` — a method that has
   never existed in the compiled bytecode (`javap` on the real jar confirms zero getters on
   `Status$Companion` for any of the 62 constants). Compiles clean (TASTY says it's a method); throws
   `NoSuchMethodError` at runtime.
2. **`@JvmName("create")` on `operator fun invoke`** (`Response`/`Request`'s companion factory): Kotlin's
   metadata `KmFunction.name` stays the *source-level* operator name `"invoke"` forever (needed for Kotlin's
   own `Response(status, version)` call-site sugar), but the *real compiled* method name is `"create"` —
   captured correctly in `KmFunction.signature.name` (`kotlin.metadata.jvm.signature`), which Kettle already
   has a thin wrapper for (`JvmSignatureFacts.jvmName`) but **never calls from any production code path**
   (confirmed by `grep`: `JvmSignatureFacts` is referenced only in KDoc comments and its own unit test,
   `AsmFactTest`/none — it is dead, unwired infrastructure, scaffolded in Phase 20 plan 20-02 *anticipating*
   exactly this need, per its own KDoc: "when a future runtime-backing-forwarder caller needs them"). Two
   consequences, confirmed by fresh measurement:
   - Kettle's runtime-backing pass looks for `Response$Companion.invoke(Status,String)` — a method that has
     never existed (the real, only companion method is named `create`) — so the mapper-declared `apply(...)`
     TASTY member compiles clean but throws `NoSuchMethodError` at runtime.
   - **`create` itself is never modeled as a Scala-callable member at all** — not skipped-with-a-diagnostic,
     genuinely absent from the mapper's output and from the derived `.tasty`'s own names table (confirmed
     by extracting the derived jar and grepping `Response.tasty`'s raw bytes: `containsNameCreate=false`).
     This is why `Response.create(...)`/`Response.Companion.create(...)` both fail to **compile** ("not a
     member of object") rather than merely throw at runtime — the mapper has literally one source-level
     Kotlin declaration here (`operator fun invoke`) and models it under exactly one name (`apply`, via
     FIDELITY-02's `"invoke" -> "apply"` operator-alias convention); it has no mechanism today for exposing
     an `@JvmName`-real-name alternate entry point for the SAME declaration.

**The `Query$` module-facade `super_class` defect Phase 37 found (37-04) is a DIFFERENT root cause, NOT part
of this shared pattern** — confirmed by direct measurement (see Open Questions / Item 4 below): it is a
separate architectural gap in `ModuleFacadeRuntimeBacking.resolveSuperInit`'s silent Object-fallback, not a
source-name-vs-real-ABI mismatch. It should stay routed to Phase 41/a future phase, per 38-CONTEXT.md.

**Primary recommendation:** Wire the already-built-but-dead `JvmSignatureFacts` (getter/field/JVM-name facts)
through `kettle-model`'s `KFunctionDecl`/`KPropertyDecl` into `KotlinToScala3Mapper`'s companion-surface
derivation and `RuntimeBackingSpec`'s forwarder-target-name computation — one shared mechanism fixes both
COMPANION-01 (route a getter-less, field-backed property to a `GETSTATIC <owner>.<field>` accessor instead of
an `INVOKE Companion.get<Name>()`) and COMPANION-02 (expose the `@JvmName`-real name as an additional
Scala-callable member, and target runtime-backing forwarders at the real bytecode name, not the Kotlin source
name).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- Research MUST investigate COMPANION-01 and COMPANION-02 together as ONE research pass before deciding
  whether they need one unified fix or two separate ones — per `post-v1.4-candidates.md` Thread 7's own
  explicit suggestion ("worth investigating together as one research pass rather than two separate
  point-fixes"). Do not assume a shared fix; measure first.
  **RESULT: measured. They share one root cause** (see Summary above) — a single "consult the real JVM ABI,
  not the Kotlin source name" fix addresses both, though the concrete code changes differ per construct
  (field-vs-getter routing for COMPANION-01, an-additional-alternate-name-member for COMPANION-02).
- The likely-needed fix shape (to be confirmed by research): before Kettle emits a companion-surface member
  as a Scala-callable name, verify real classfile backing exists for it (via ASM on the real, already-derived
  bytecode) rather than trusting the Kotlin metadata's own declared shape. `@JvmField` members need to be
  exposed as real static-field-backed accessors (or the field itself), not synthesized companion getters.
  Invoke-style `apply` needs either real backing synthesized to match, or the refusal redirected toward the
  REAL backed name (`create`) instead of the fictitious unbacked one.
  **RESULT: confirmed correct framing, refined by measurement** — the ground truth needed is not a
  post-hoc ASM scan of the *derived* bytecode (the derived bytecode does not yet exist at mapping time in a
  useful form for this); it is the *pre-existing* `kotlin-metadata-jvm` `KmFunction.signature`/
  `KmProperty.getterSignature`/`.fieldSignature` facts, already wrapped in `JvmSignatureFacts.kt` but never
  consulted. The emitter-side `hostClassBytes` ASM read (`ModuleFacadeRuntimeBacking.readHostShape`) already
  exists and already verifies a forwarder's target member exists on the real host before emitting bytecode
  that calls it (this is *why* the bugs degrade safely to `NoSuchMethodError`-free skips or informative
  compile errors instead of crashing) — the missing piece is computing the *correct target name* to check
  in the first place, which is a metadata-frontend/mapper-side fix, not an emitter-side one.
- `Response.create(...)`/`Response.Companion.create(...)` currently fails to COMPILE (not just throw at
  runtime) — this is a DIFFERENT, more severe symptom than the `apply` case (which at least compiles).
  Research must root-cause why the real, correctly-backed `create` factory isn't reachable under any name
  Kettle currently exposes.
  **RESULT: root-caused** — see Summary point 2. `create` is never modeled as a TASTY member at all because
  the mapper only ever sees ONE Kotlin declaration (`operator fun invoke`) and only ever emits it under the
  Kotlin-operator-derived name `apply`; there is no `@JvmName`-awareness anywhere in the mapper today.

### Claude's Discretion

- Exact mechanism for exposing `@JvmField` constants (static-field-backed Scala `val` vs. a real getter with
  real backing) — **research recommendation: a real getter with real backing**, i.e. keep the *TASTY shape*
  unchanged (a normal zero-arg `DefDef`/`val`, exactly what `mapObjectDef` already emits for an ordinary
  companion property — no new pickler shape needed), and change only the *runtime-backing* mechanism: emit a
  `GETSTATIC <outer-internal-name>.<field-name> <descriptor>` body instead of an
  `INVOKE(VIRTUAL|STATIC) Companion.get<Name>()` body. This is the minimal change: no new `Scala3TreePickler`
  work, confined to `RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking` (or a new sibling
  `*RuntimeBacking.kt` file following that family's established pattern) plus the mapper/metadata-frontend
  plumbing needed to know (a) this property has no real getter and (b) which class the real field lives on
  (the companion's own enclosing/outer class — a fact `KClassDecl`/`MetadataClassExtractor` already computes
  for the *class itself* via `ownerInternalName`/nesting, just not yet threaded onto the property).
- Whether COMPANION-01/COMPANION-02 end up as one shared fix or two, once research determines the actual root
  cause(s) — **research recommendation: one shared plumbing change** (JVM-ABI facts threaded from
  metadata-frontend through the model into the mapper and RuntimeBackingSpec), **landing as two separate,
  narrow consuming changes** (one for the field-routing case, one for the `@JvmName`-alternate-member case) —
  mirrors this project's own "narrow, never delete" convention and keeps each change's own regression test
  focused and attributable.
- Whether any existing `kettle-mapper` refuse needs narrowing/removal (same pattern as Phase 37's
  `ENCLOSING_CLASS_TYPE_PARAM_BOUND`/`FBOUNDED_METHOD_TYPE_PARAMETER`) or this is purely an emitter-side
  backing fix with no mapper-side refuse currently in place — **research result: there is no existing
  mapper-side refuse for either construct today.** `@JvmField` companion constants and `@JvmName`-renamed
  operator functions are *not* refused anywhere in `KotlinToScala3Mapper.kt` (confirmed: zero
  `mapperUnsupported` entries name `Status`'s constants or `Response`/`Request`'s `create`, in a fresh
  derivation this session). Both bugs are pure MODELING gaps (the mapper produces a wrong-shaped or
  incomplete member set) plus a BACKING gap (the emitter targets the wrong real name) — no refuse-narrowing
  work is needed, unlike Phase 37.

### Deferred Ideas (OUT OF SCOPE)

None new — the other four v1.5 requirements (DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02, plus the already-closed
ROBUST-01/LENS-01/FBOUND-01) are already scoped to their own phases in ROADMAP.md. The new, unnamed `Query$`
module-facade supertype-backing defect found during Phase 37's rung-3 measurement is **confirmed NOT the same
root cause as COMPANION-01/02** (see Open Questions, Item 4) — it stays routed to Phase 41/a future milestone,
per Phase 37's own GATE-EVIDENCE routing, and must NOT be pulled into this phase's scope.

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMPANION-01 | `@JvmField`-hoisted static constants on a Kotlin class (`Status.OK`, `Status.CREATED`) are modeled with real classfile backing reachable from Scala, not as unbacked companion getter methods — confirmed against real `org.http4k.core.Status` | Root cause confirmed via direct `KmProperty.getterSignature`/`.fieldSignature` inspection (Summary point 1). Fix direction: thread the field-vs-getter fact from metadata-frontend through the mapper into a new/extended runtime-backing mechanism that emits `GETSTATIC <outer>.<field>` instead of `INVOKE Companion.get<Name>()`. See Code Examples and Architecture Patterns below. |
| COMPANION-02 | Kotlin invoke-style companion factories (`operator fun invoke`) and their real, correctly-backed companion factory siblings (`Response.create(...)`) are both callable from Scala under their real names — confirmed against real `org.http4k.core.Response` | Root cause confirmed via direct `KmFunction.signature.name` inspection (Summary point 2): `create` and `invoke` are the SAME Kotlin declaration, reachable under two real JVM names (`@JvmName`). Fix direction: (a) target the real bytecode name (`create`) in `RuntimeBackingSpec`'s forwarder for the existing `apply`-named TASTY member instead of the fictitious `invoke`; (b) additionally expose a second Scala-callable member under the real `@JvmName` name (`create`) pointing at the SAME real method. See Open Questions Item 3 for the residual `create(Status)` 1-arg-overload nuance (likely out of this phase's minimal-fix scope, overlaps DEFAULTBRIDGE-01). |

</phase_requirements>

## Fresh Reproduction (this session, 2026-09-13)

Per 38-CONTEXT.md's explicit instruction, all three symptoms were re-derived from scratch against real
`org.http4k:http4k-core:6.58.0.0` this session (not trusted from historical evidence alone), using a
temporary scratch test in `kettle-testkit` (added, measured, then reverted — no test/production files are
left modified by this research pass; `git status` is clean except one pre-existing, unrelated formatting-only
diff in `MetadataModuleExtractor.kt` that predates this session and was not touched).

**Symptom 1 (COMPANION-01):** `Status.OK` compiles (`result.success = true`), then throws at real JVM
execution:
```
java.lang.NoSuchMethodError: 'org.http4k.core.Status org.http4k.core.Status$.OK()'
```
Matches the historical derivation-log skip verbatim (fresh this session):
```
kettle: org/http4k/core/Status$.OK expected org/http4k/core/Status$Companion.getOK(), but that host declares
under 'getOK': []
```
(Confirmed for all 62 `Status` constants, not just `OK` — every single one skips identically.)

**Symptom 2 (COMPANION-02, `apply`/`invoke` half):** `Response(status, version)` compiles
(`result.success = true`), then throws at real JVM execution:
```
java.lang.NoSuchMethodError: 'org.http4k.core.Response org.http4k.core.Response$.apply(org.http4k.core.Status,
java.lang.String)'
```
Matches the historical skip verbatim:
```
kettle: org/http4k/core/Response$.invoke expected org/http4k/core/Response$Companion.invoke(Status,String),
but that host declares under 'invoke': []
```

**Symptom 3 (COMPANION-02, `create` half):** both fail to COMPILE:
```scala
org.http4k.core.Response.create(status, "HTTP/1.1")
// -- [E008] Not Found Error: value create is not a member of object org.http4k.core.Response

org.http4k.core.Response.Companion.create(status, "HTTP/1.1")
// -- [E008] Not Found Error: value Companion is not a member of object org.http4k.core.Response
```
(The second form's error is worth noting precisely: Kettle's merge model has no separate `.Companion`
accessor at all on the merged object — `Response`/`Request`'s companion members are merged directly into the
object literally named `Response`/`Request`, matching real Scala 3's own companion-object convention. This is
intentional/correct per the mapper's own documented design (see `mapObjectDef`'s KDoc on companion naming) —
`Response.Companion.create(...)` will never be the right target shape to fix toward; only
`Response.create(...)` is.)

**Root-cause confirmation (direct metadata inspection, this session):**
```
Status$Companion kind=COMPANION_OBJECT properties=62 functions=1
OK property found: name=OK kind=DECLARATION
  getterName=null
  fieldName=OK
  fieldDescriptor=Lorg/http4k/core/Status;

Response$Companion kind=COMPANION_OBJECT functions (1):
  name=invoke kind=DECLARATION visibility=PUBLIC valueParams=[status, version]
  jvmSignature=create erasedDescriptor=(Lorg/http4k/core/Status;Ljava/lang/String;)Lorg/http4k/core/Response;
```
(Read via `dev.kettle.metadata.ClasspathIndex.kmClassOf(...)` + `dev.kettle.metadata.JvmSignatureFacts`,
Kettle's own existing, already-built, currently-unwired APIs — no external tooling needed.)

**TASTY-level confirmation** (derived jar, this session): `Response.tasty`/`Request.tasty` raw bytes contain
the ASCII names `apply`/`invoke` but **never** `create`; `Status.tasty` contains `OK` (the getter-shaped
member IS declared, it is simply unbacked).

## Architecture Patterns

### Recommended approach: thread JVM-ABI ground truth from metadata-frontend through the model

```
kotlin-metadata-jvm's KmProperty/KmFunction
        |  (already read by MetadataMemberExtractor -- ADD: also read via JvmSignatureFacts)
        v
kettle-model's KPropertyDecl/KFunctionDecl
        |  (ADD: a new field carrying "has no real getter, real field lives on <owner>" for a property;
        |   "real JVM name diverges from Kotlin source name" for a function)
        v
kettle-mapper's KotlinToScala3Mapper (mapObjectDef / mapFunction / mapProperty)
        |  (ADD: route a getter-less property to a NEW backing-kind marker instead of the ordinary
        |   companion-getter path; ADD: emit a SECOND Scala3DefDef under the real @JvmName name,
        |   alongside the existing operator-alias-named one, for the invoke/create case)
        v
kettle-tasty-emitter's RuntimeBackingSpec / a *RuntimeBacking.kt sibling
        |  (ADD: a GETSTATIC-on-outer-class forwarder shape for the field-backed case, following
        |   ModuleFacadeRuntimeBacking's own "verify against real host bytes before emitting" discipline;
        |   FIX: target the real JVM name, not the Kotlin source name, for the create/invoke forwarder)
        v
Real, executable JVM bytecode + a TASTY member that resolves to it
```

This mirrors the existing `*RuntimeBacking.kt` family's own established pattern (`DefaultForwarderRuntimeBacking`,
`OperatorAliasRuntimeBacking`, `CaseClassRuntimeBacking`, `PlainAccessorRuntimeBacking`,
`ModuleFacadeRuntimeBacking`) — "verify a real host declares the exact name+descriptor+static-ness expected,
skip with a reason otherwise, never emit bytecode that lies." COMPANION-01's fix is most naturally a new
sibling in this family (e.g. `CompanionFieldRuntimeBacking.kt`) or an extension of `PlainAccessorRuntimeBacking`
(which already handles "TASTY says X is a member, real host has no such accessor method" for a *different*
construct — a plain class's own constructor `val`s — the same general shape, different host).

### Pattern: `JvmSignatureFacts` is the load-bearing, already-built ingredient

`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt` (built Phase 20, plan
20-02) already wraps exactly the facts this fix needs:
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/JvmSignatureFacts.kt
object JvmSignatureFacts {
    fun jvmName(fn: KmFunction): String? = fn.signature?.name
    fun erasedDescriptor(fn: KmFunction): String? = fn.signature?.descriptor
    fun getterName(p: KmProperty): String? = p.getterSignature?.name
    fun setterName(p: KmProperty): String? = p.setterSignature?.name
    fun fieldName(p: KmProperty): String? = p.fieldSignature?.name
    fun fieldDescriptor(p: KmProperty): String? = p.fieldSignature?.descriptor
}
```
It has a unit test (`AsmFactTest.kt` — note: despite the name, this file also covers `JvmSignatureFacts` per
its own module) but **zero production call sites** — confirmed by `grep -rln "JvmSignatureFacts"` across the
whole repo: only `MetadataMemberExtractor.kt`'s own KDoc (a forward-reference comment, not a call) and the
test file. This phase is very likely "when a future runtime-backing-forwarder caller needs them" arriving —
the file's own KDoc, written in Phase 20, names this exact scenario.

### `MetadataMemberExtractor.extractProperty`/`.extractFunction` currently discard this information

```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:126,174
// (verbatim, current code)
jvmOwnerInternalName = ownerInternalName,   // <- the caller-supplied class's own internal name,
                                              //    e.g. "org/http4k/core/Status$Companion" for a
                                              //    companion member -- ALWAYS this class, regardless of
                                              //    @JvmField hoisting or @JvmName renaming.
```
`KPropertyDecl`/`KFunctionDecl` (kettle-model) carry no field today for "real getter name" or "real field
owner" or "real JVM method name" — `JvmSignatureFacts`'s facts are computed and then thrown away at the
metadata-frontend boundary. This is the precise, minimal point where new fields need to be added and
threaded through.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Does this companion property have a real getter, or is it `@JvmField`-hoisted?" | A new ASM scan of the companion's `.class` bytes, or a name-heuristic (e.g. "all-caps name => probably `@JvmField`") | `JvmSignatureFacts.getterName(p)` / `.fieldName(p)` (already built, Phase 20) | The Kotlin-metadata-level signal is the authoritative, version-independent source — it is what kotlinc itself computed at compile time; an ASM re-scan would be redundant duplicate work reinventing a wheel already in the repo, and a name heuristic is unreliable (any all-caps `val` without `@JvmField` would false-positive). |
| "What is this function's real, `@JvmName`-aware JVM method name?" | Guessing from source name + a table of known Kotlin-operator-to-real-name mangling rules | `JvmSignatureFacts.jvmName(fn)` (already built, Phase 20) | Same reasoning — `@JvmName` is an arbitrary, unconstrained annotation value; there is no derivable pattern to hand-roll. The metadata already carries the ground truth. |
| "Which class does an `@JvmField` companion property's real field actually live on?" | A new heuristic ("assume the enclosing class, always") | The field genuinely, unconditionally always lives on the companion's immediate enclosing class per Kotlin's own stable JVM ABI spec for `@JvmField` inside `companion object` — this one IS safe to hard-code as a rule (it is not itself the unreliable part; only the *decision that a property needs this routing at all* needed the metadata fact) | This is a documented, stable Kotlin/JVM interop convention (not an implementation detail that could silently change) — treat it as a fact, not a guess, once `getterName == null && fieldName != null` has established that this property IS the `@JvmField` shape. |

**Key insight:** Both this phase's construct-shape gaps are less about the emitter (`RuntimeBackingSpec`'s
"verify before emitting" discipline is already correct and already exists) and entirely about the
*mapper/metadata-frontend boundary computing the wrong target in the first place* — the emitter faithfully,
correctly reports "the expected member does not exist"; it is being asked to verify the wrong expectation.

## Common Pitfalls

### Pitfall 1: Assuming the fix is purely emitter-side (`RuntimeBackingSpec`/`ModuleFacadeRuntimeBacking`)
**What goes wrong:** A fix that only changes `ModuleFacadeRuntimeBacking`'s forwarder-target-lookup logic
cannot make `create` reachable at all — `create` is missing from the *mapper's own model*, upstream of any
emitter concern. Emitter-only changes can fix the `apply`-throws-`NoSuchMethodError` half but never the
`create`-doesn't-compile half.
**Why it happens:** The two symptoms LOOK emitter-shaped (both manifest as "expected host method X, found
[]" in `RuntimeBackingSpec`'s own skip diagnostics) — but that skip line is a SYMPTOM of the mapper handing
the emitter a wrong expected name, not the emitter's own bug.
**How to avoid:** Confirmed this session (`JvmSignatureFacts` KDoc + `MetadataMemberExtractor`'s discarded
facts + the empty `mapperUnsupported`/populated-but-absent-from-TASTY `create` measurement) that the mapper
must change to emit an ADDITIONAL member under the real JVM name for the `create`/`invoke` case.
**Warning signs:** If a candidate fix plan touches only `kettle-tasty-emitter/src/main/kotlin/.../classfile/`
files and none of `kettle-mapper`/`kettle-metadata-frontend`/`kettle-model`, it cannot close COMPANION-02's
compile-time half.

### Pitfall 2: Conflating `Response.create(...)` with `Response.Companion.create(...)`
**What goes wrong:** Treating both as the same target and trying to make `.Companion` a real accessor.
**Why it happens:** REQUIREMENTS.md's own wording mentions both forms; naive reading suggests both need to
independently resolve.
**How to avoid:** Measured this session: Kettle's merge model has NO separate `.Companion` value at all —
companion members are merged directly into the object sharing the owner's name (`Response`), matching real
Scala 3 companion-object convention (verified: `mapObjectDef`'s own KDoc documents this rename-to-owner
design, Shape 5 from 03-01). `Response.Companion.create(...)` failing to compile with `"value Companion is
not a member"` is EXPECTED, CORRECT, unrelated-to-this-fix behavior — do not build a `.Companion` accessor.
Only `Response.create(...)` (no `.Companion` in the path) is the real target.
**Warning signs:** A plan task that proposes adding a `Companion` value/accessor to the merged object.

### Pitfall 3: Assuming the `create(Status)` 1-arg overload is in scope for the minimal fix
**What goes wrong:** `Response$Companion`'s real bytecode has THREE `create`-related members:
`create(Status,String)` (the real, full-arity method — the SAME declaration as `operator fun invoke`, just
under its `@JvmName`), `create$default(...)` (kotlinc's own default-parameter bridge, DEFAULTBRIDGE-01's own
named territory), and `create(Status)` (a genuinely separate, real, non-`$default` 1-arg overload). Measured
this session: Kotlin's own metadata (`KmClass.functions`) lists **exactly one** function for the whole
companion (`invoke`/`create`) — the 1-arg `create(Status)` overload is invisible at the metadata level
entirely; it exists ONLY as raw bytecode (very likely generated by `@JvmOverloads`, which produces
real-but-metadata-invisible overloads for each defaulted-parameter suffix, the same general shape
DEFAULTBRIDGE-01 investigates for `kotlinx-datetime`).
**Why it happens:** `javap` on the real jar shows all three methods with no visible distinction; it is easy
to assume all three are equally reachable via the same fix mechanism.
**How to avoid:** The MINIMAL COMPANION-02 fix (making the real, metadata-visible `create(Status,String)`
reachable under its real name) does not need `@JvmOverloads`/ASM-level bytecode scanning — it only needs
`JvmSignatureFacts.jvmName`. Making `create(Status)` (1-arg) ALSO reachable would need a bytecode-only
detection mechanism closer to DEFAULTBRIDGE-01's own scope. **Recommendation for planning:** scope this
phase's COMPANION-02 fix to the metadata-visible, full-arity `create(Status,String)` overload only, and
explicitly flag the 1-arg `create(Status)` overload as a residual, DEFAULTBRIDGE-01-adjacent gap for Phase 39
or a future phase to pick up — do not silently expand scope to close it here, per REQUIREMENTS.md's own
wording, which names `Response.create(...)` generically without committing to every overload.

### Pitfall 4: Assuming this phase must ALSO fix the `Query$` supertype-backing defect
**What goes wrong:** Both bugs live in adjacent code (`ModuleFacadeRuntimeBacking.kt`) and were both
discovered in the same Phase 37 rung-3 measurement, inviting an assumption they share a root cause.
**Why it happens:** Surface-level proximity (same file, same measurement session, both are "module facade
doesn't correctly reflect something real about the underlying Kotlin declaration").
**How to avoid:** Measured this session (see Open Questions Item 4): the `Query$` defect is
`ModuleFacadeRuntimeBacking.resolveSuperInit`'s own, structurally separate "silently degrade to
`java.lang.Object` when the real parent class has no accessible no-arg/`DefaultConstructorMarker`
constructor" fallback — `BiDiLensSpec`'s real (and only) constructor takes 4 required arguments, so neither
`hasMarkerCtor` nor `hasPlainCtor` is ever true, and the silent `OBJECT_INTERNAL_NAME` fallback fires. This
has NOTHING to do with `@JvmField`/`@JvmName` source-name-vs-real-ABI divergence — it is a "the module facade
synthesizer cannot express `super(<real-args>)` at all today" limitation, a different unimplemented mechanism
entirely.
**Warning signs:** A plan task that touches `resolveSuperInit` or claims to fix `Query$`'s `super_class` — out
of this phase's frozen-boundary intent per 38-CONTEXT.md; route it to Phase 41/future instead.

## Code Examples

### The exact skip diagnostics (verbatim, re-measured fresh this session)
```
kettle: org/http4k/core/Status$.OK expected org/http4k/core/Status$Companion.getOK(), but that host declares
under 'getOK': []
kettle: org/http4k/core/Response$.invoke expected org/http4k/core/Response$Companion.invoke(Status,String),
but that host declares under 'invoke': []
```

### The real host shapes, confirmed via `javap` on the real, unmodified jar (this session)
```
// org/http4k/core/Status$Companion.class -- NO getOK()/getCREATED()/... methods exist at all.
// org/http4k/core/Status.class -- OK etc. are real PUBLIC STATIC FIELDS (not shown here; confirmed via
// KmProperty.fieldSignature = "OK:Lorg/http4k/core/Status;", field genuinely hosted on Status itself).

public final class org.http4k.core.Response$Companion {
  public final org.http4k.core.Response create(org.http4k.core.Status, java.lang.String);
  public static org.http4k.core.Response create$default(Response$Companion, Status, String, int, Object);
  public final org.http4k.core.Response create(org.http4k.core.Status);
}
// Zero methods literally named "invoke" exist anywhere on Response$Companion.
```

### Reading the real JVM-ABI ground truth (already-built Kettle API, this session's probe)
```kotlin
// dev.kettle.metadata.ClasspathIndex + dev.kettle.metadata.JvmSignatureFacts -- BOTH already exist.
val index = ClasspathIndex.of(http4kFiles)
val companion = index.kmClassOf("org/http4k/core/Response\$Companion")!!
val invoke = companion.functions.single { it.name == "invoke" }
JvmSignatureFacts.jvmName(invoke)          // == "create" -- the REAL bytecode name
JvmSignatureFacts.erasedDescriptor(invoke) // == "(Lorg/http4k/core/Status;Ljava/lang/String;)Lorg/http4k/core/Response;"

val statusCompanion = index.kmClassOf("org/http4k/core/Status\$Companion")!!
val ok = statusCompanion.properties.single { it.name == "OK" }
JvmSignatureFacts.getterName(ok)  // == null  -- NO real getter exists
JvmSignatureFacts.fieldName(ok)   // == "OK"  -- real field name
JvmSignatureFacts.fieldDescriptor(ok) // == "Lorg/http4k/core/Status;"
```

### The relevant `ModuleFacadeRuntimeBacking` forwarder-emission discipline (already correct, reuse as-is)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt
// (existing code -- the "verify against real host bytes, skip with a reason, never lie" pattern this
// phase's own fix should follow for its new field-backed-accessor shape)
val key = "${forwarder.hostName}${forwarder.descriptor}"
val resolvedStatic = shape.members[key]
if (resolvedStatic == null) {
    skippedMembers += "kettle: ... expected ${forwarder.hostInternalName}.${forwarder.hostName}" +
        "${forwarder.descriptor}, but that host declares under '${forwarder.hostName}': " +
        shape.members.keys.filter { it.startsWith(forwarder.hostName) }
    return@forEach
}
```

## Open Questions

1. **Exact shape of the new "field-backed companion accessor" runtime-backing mechanism (COMPANION-01)**
   - What we know: TASTY shape stays unchanged (a normal zero-arg accessor member); the emitter needs a new
     `GETSTATIC <outer-internal-name>.<field-name> <descriptor>` body instead of an `INVOKE` one, following
     `ModuleFacadeRuntimeBacking`'s "verify against real host bytes first" discipline (check the outer class's
     `.class` really does declare that field, with the expected descriptor and `ACC_STATIC`, before emitting).
   - What's unclear: whether this belongs in `ModuleFacadeRuntimeBacking.kt` itself (a new forwarder variant)
     or a new sibling `*RuntimeBacking.kt` file (matching the family's one-concern-per-file convention, e.g.
     `CompanionFieldRuntimeBacking.kt`). `PlainAccessorRuntimeBacking.kt` (FIDELITY-11, "a plain class's own
     constructor val has no bare-named JVM method") is the closest existing precedent — worth reading in full
     during planning as the most structurally similar sibling.
   - Recommendation: planner should read `PlainAccessorRuntimeBacking.kt` and `RuntimeBackingSpec.kt`'s
     `Accessor`/`RuntimeBackingKind` enum in full before deciding whether to extend an existing kind or add a
     new `RuntimeBackingKind` entry — this research pass did not read those two files to full completion (time-
     boxed), only confirmed the `ModuleFacadeRuntimeBacking`/`RuntimeBackingSpec` mechanism this KDoc describes.

2. **Where exactly `KFunctionDecl`/`KPropertyDecl` should carry the new JVM-ABI facts**
   - What we know: `MetadataMemberExtractor.extractFunction`/`.extractProperty` are the single choke point
     where `JvmSignatureFacts` facts are available but discarded (both take the raw `KmFunction`/`KmProperty`
     already). The IR-side twin (`IrModuleExtractor.extractFunction`/`.extractProperty`, used for the
     compiler-plugin/in-repo-fixture path, NOT the real-jar-derivation path this phase's acceptance criteria
     target) has a DIFFERENT, IR-native way to discover the same facts (`IrProperty.getter`/`.backingField`,
     `@JvmName`-annotation reading via `IrAnnotationContainer`) — not investigated in depth this session since
     COMPANION-01/02's own acceptance criteria are explicitly scoped to the real-jar (metadata) path only.
   - What's unclear: whether this phase's fix needs BOTH paths updated for consistency (a future fixture-based
     regression test would need the IR path too), or whether the metadata-path-only fix is sufficient for
     this phase's own frozen-boundary/acceptance-criteria scope.
   - Recommendation: scope the production fix to the metadata-frontend path (matches REQUIREMENTS.md's own
     "confirmed fixed against real `org.http4k.core.Status`/`Response`" wording, which is a jar-derivation
     scenario); if the plan adds SYNTHETIC/fixture-based regression tests (recommended, for fast CI feedback
     independent of resolving http4k-core from Maven Central every run), those fixtures should be authored as
     real `.jar`s compiled by real `kotlinc` with `@JvmField`/`@JvmName` (going through the SAME metadata path
     as production), not as in-repo Kotlin source compiled via the IR/compiler-plugin path — this keeps the
     new regression coverage testing the actual code path being fixed.

3. **`create(Status)` 1-arg overload — is it in this phase's scope at all?**
   - What we know: it is invisible at the Kotlin-metadata level (see Pitfall 3); reaching it needs bytecode-
     level `@JvmOverloads` detection, structurally closer to DEFAULTBRIDGE-01's territory (Phase 39) than to
     this phase's `JvmSignatureFacts`-wiring fix.
   - What's unclear: whether REQUIREMENTS.md's COMPANION-02 wording ("Response.create(...) ... callable from
     Scala under their real names") is satisfied by making ONLY the full-arity `create(Status,String)`
     reachable, or whether a Scala consumer reasonably expecting `create(Status)` (1-arg, matching Kotlin's
     own default-parameter convenience) would consider the requirement incomplete.
   - Recommendation: land the full-arity overload as this phase's own COMPANION-02 proof (matches the
     REQUIREMENTS.md wording literally and is fully within this phase's frozen-boundary/mechanism), and
     explicitly log the 1-arg residual as a named, deferred finding for Phase 39 or Phase 41's own
     convergence — same discipline Phase 37 used for the `Query$`/COMPANION-02 findings it carried forward
     rather than silently absorbing.

4. **Does the `Query$` module-facade supertype-backing defect share a root cause with COMPANION-01/02?**
   - What we know (measured this session, NOT merely re-cited from Phase 37): **NO.** `BiDiLensSpec`'s real,
     only constructor is `BiDiLensSpec(String, ParamMeta, LensGet, LensSet)` — 4 required, non-defaultable
     arguments, no no-arg or `DefaultConstructorMarker`-shaped overload exists. `ModuleFacadeRuntimeBacking
     .resolveSuperInit` (the exact function computing `Query$.class`'s `super_class`) checks ONLY for those
     two specific accessible-`<init>` shapes on the real parent class bytes; finding neither, it silently
     falls back to `SuperInit(OBJECT_INTERNAL_NAME, PLAIN_NO_ARG_INIT_DESC)` — `java.lang.Object`, exactly
     the measured `VerifyError`. This is a structurally distinct problem (the module-facade synthesizer
     cannot express a real, multi-required-argument `super(...)` delegation call at all today) from
     COMPANION-01/02's "wrong target name computed from source-level info instead of real JVM-ABI info"
     pattern — no shared code path, no shared fix.
   - What's unclear: nothing further needed for THIS phase's own scoping decision; the "should Phase 38
     widen to also fix this" question is answered: no.
   - Recommendation: confirm in the plan's own scope statement that `Query$`'s supertype-backing defect
     remains explicitly OUT of Phase 38, matching 38-CONTEXT.md's Deferred Ideas note, and is NOT touched by
     any Phase 38 task even opportunistically — the two problems happen to share a source file
     (`ModuleFacadeRuntimeBacking.kt`) but are otherwise unrelated; a plan that "also fixes it since we're in
     the file anyway" would be unrequested scope creep per this project's `NEVER commit work not requested`
     discipline.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Config file | Each module's own `build.gradle.kts` (`testImplementation(libs.junit.jupiter)` +
`testRuntimeOnly(libs.junit.platform.launcher)`); no separate JUnit config file |
| Quick run command | `./gradlew :kettle-metadata-frontend:test :kettle-mapper:test :kettle-tasty-emitter:test` (all three, unit-level, no real-jar network resolution needed for the synthetic-fixture half of the regression suite) |
| Full suite command | `./gradlew check` (root, whole-build sweep across all nine subprojects, matches Phase 37's own gate convention) plus `./gradlew :kettle-testkit:test --tests '*Http4kConsumerProofTest*'` for the real-http4k-core rung-3 proof (network-resolves `org.http4k:http4k-core:6.58.0.0` from Maven Central via the `http4kProbe` Gradle configuration already wired in `kettle-testkit/build.gradle.kts`) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMPANION-01 | `Status.OK`/`.CREATED`/etc. reachable from Scala without `NoSuchMethodError` at runtime, real `org.http4k.core.Status`, real derive → compile → JVM execution | integration (real-jar rung-3) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest'` (new test method to be added) | ❌ Wave 0 — no existing test names `Status.OK`/companion-field backing |
| COMPANION-01 | Synthetic `@JvmField` companion-property fixture (fast, no network) exercises the same mapper/backing code path | unit | `./gradlew :kettle-mapper:test --tests '*Companion*'` / `./gradlew :kettle-tasty-emitter:test --tests '*Companion*'` (new fixture + test) | ❌ Wave 0 — `grep`-confirmed zero existing companion-focused test files in `kettle-mapper`/`kettle-metadata-frontend` |
| COMPANION-02 | `Response(status, version)` executes at runtime instead of throwing `NoSuchMethodError` | integration (real-jar rung-3) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.Http4kConsumerProofTest'` (new/extended test method) | ❌ Wave 0 |
| COMPANION-02 | `Response.create(...)` compiles and is callable under its real name | integration (real-jar rung-3) | same as above | ❌ Wave 0 |
| COMPANION-02 | Synthetic `@JvmName`-renamed-operator fixture exercises the same mapper/backing code path | unit | `./gradlew :kettle-mapper:test --tests '*Companion*'` / `./gradlew :kettle-tasty-emitter:test --tests '*Companion*'` (new fixture + test) | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** the relevant module's own `./gradlew :<module>:test` (unit-level, fast; avoid
  `--rerun-tasks` per this project's current testing-cadence convention unless confirming a fresh,
  cache-stale-suspicious result)
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-metadata-frontend:test :kettle-tasty-emitter:test
  :kettle-testkit:test` (all four affected modules together)
- **Phase gate:** full blanket gate (`./gradlew check` root sweep, both Scala 3 matrix legs — default
  `3.9.0`/nominal `"3.8.4"` label and the `3.3.8` LTS floor via `-PscalaTestVersion`), matching Phase 36/37's
  own established closing-plan convention, before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A synthetic fixture module/source exercising `@JvmField` on a companion property (mirrors this
  project's existing synthetic-fixture convention, e.g. `kettle-testkit`'s `coreFixture`/`dataObjectFixture`
  source sets) — covers COMPANION-01 without a network dependency on Maven Central.
- [ ] A synthetic fixture exercising `operator fun invoke` with an explicit `@JvmName` rename on a companion
  — covers COMPANION-02's `apply`/real-name-exposure half without a network dependency.
- [ ] `kettle-mapper`/`kettle-metadata-frontend` unit tests for the new `JvmSignatureFacts`-consuming code
  path once written (`MetadataMemberExtractorTest`-adjacent or a new dedicated test file — no existing test
  file names `JvmField`/`JvmName`/`Companion` backing behavior specifically, confirmed by `find`/`grep` this
  session).
- [ ] `kettle-tasty-emitter` unit test(s) for the new field-backed-accessor runtime-backing mechanism
  (`RuntimeBackingSpecTest.kt`/a new sibling test file, following `ModuleFacadeRuntimeBackingTest.kt`'s own
  established shape: build a `RuntimeBackingSpec` by hand, feed it fake host class bytes via ASM, assert the
  emitted bytecode/skip behavior).
- [ ] Extend `Http4kConsumerProofTest.kt` (real-jar rung-3 proof) with dedicated, HARD-asserted test
  method(s) for `Status.OK` and `Response(status, version)`/`Response.create(...)` — per 38-CONTEXT.md's own
  "Regression proof shape" decision (rung-3: real derive → real scalac compile → real JVM execution, both
  Scala 3 matrix legs). The existing `SCRATCH`-named probes used for THIS research session's own fresh
  reproduction were reverted (not committed) — the phase's own plan must author the permanent version.

## Sources

### Primary (HIGH confidence — measured directly this session)
- `dev.kettle.metadata.ClasspathIndex`/`JvmSignatureFacts` (this repo's own code) queried directly against
  the real, unmodified `org.http4k:http4k-core:6.58.0.0` jar (resolved via Maven Central, the same
  `http4kProbe` Gradle configuration `Http4kConsumerProofTest.kt` already uses) — `KmProperty.getterSignature`
  /`.fieldSignature` for `Status.OK`, `KmFunction.signature` for `Response`'s `invoke`/`create`.
  Evidence written this session (transient scratchpad-equivalent evidence files, at the project's own stale
  pre-archival evidence path per the already-logged `kettle.dataObjectEvidence.dir` bug — not committed, not
  part of this research pass's file output):
  `.planning/phases/31-data-object-derivation/evidence/38-scratch-{b,c,d,e}-*-scala-3.9.0.txt`
- `javap -p`/`javap -v` on the real, unmodified `Status.class`/`Status$Companion.class`/`Response.class`/
  `Response$Companion.class`/`Query.class`/`BiDiLensSpec.class` extracted directly from the Maven Central jar
  this session.
- `DerivedJarAssembler.assemble()` (real production code) run fresh this session, `--rerun-tasks`, against
  the same real jar — full `skipped`/`mapperUnsupported`/derived-`.tasty`-bytes measurement.
- Direct source reading of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`,
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/{MetadataMemberExtractor,MetadataClassExtractor,
  JvmSignatureFacts,AsmClassFacts}.kt`, `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/
  {ModuleFacadeRuntimeBacking,RuntimeBackingSpec}.kt`, `kettle-model/src/main/kotlin/dev/kettle/model/
  intermediate/KotlinDecls.kt`, `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/
  IrModuleExtractor.kt`.

### Secondary (MEDIUM confidence)
- `.planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md` and its
  `evidence/37-04-lens-rung3-scala-3.8.4.txt` — Phase 37's own independent re-confirmation of COMPANION-02
  (`Request.create`) and the `Query$` defect, cross-checked against (and consistent with) this session's own
  fresh measurement.
- `.planning/research/post-v1.4-candidates.md` § Thread 7 and `.planning/research/unsupported-construct-
  triage.md` § A5 — the original Phase 34 finding, symptom-level description matched exactly by this
  session's fresh re-derivation; the ROOT CAUSE analysis in those documents was NOT yet done to the
  `KmProperty`/`KmFunction`-signature level this session reached — this RESEARCH.md supersedes those for
  root-cause depth, not for symptom description (which was already accurate).

### Tertiary (LOW confidence)
None — every claim in this document was either read directly from this repo's own source, or measured fresh
this session against the real, unmodified http4k-core jar.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — this phase touches only this repo's own internal engine code, no external library
  selection involved.
- Root cause (COMPANION-01/02 shared mechanism): HIGH — confirmed via direct `KmProperty`/`KmFunction`
  metadata inspection against the real jar, not inferred.
- `Query$` non-shared-root-cause finding: HIGH — confirmed via direct `javap` measurement of
  `BiDiLensSpec`'s real constructor shape plus direct reading of `resolveSuperInit`'s fallback logic.
- Fix-mechanism recommendation (thread `JvmSignatureFacts` through the model into mapper + a new/extended
  runtime-backing pass): MEDIUM-HIGH — the ingredient (`JvmSignatureFacts`) and the target consuming
  functions are confirmed with certainty; the EXACT new `KFunctionDecl`/`KPropertyDecl` field shape and
  exact `RuntimeBackingKind` extension point are a planning-time design decision this research flags but
  does not prescribe (Open Question 1).
- Validation architecture: MEDIUM — test framework/commands confirmed from real `build.gradle.kts` files;
  the exact new fixture-module wiring (Wave 0 gaps) is a planning-time task, not yet designed.

**Research date:** 2026-09-13
**Valid until:** ~30 days (stable internal-engine research; not tied to any external library's own release
cadence) — but re-verify the `http4k-core:6.58.0.0` pin and the `kotlin-metadata-jvm` API surface
(`kotlin.metadata.jvm.*`) are unchanged if this phase's planning/execution is delayed past that window.
