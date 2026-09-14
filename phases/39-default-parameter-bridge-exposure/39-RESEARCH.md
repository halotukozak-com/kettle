# Phase 39: Default-Parameter Bridge Exposure - Research

**Researched:** 2026-09-14
**Domain:** Kettle's Kotlin default-parameter (`$default`) derivation for EXTENSION functions
(`kettle-mapper` + `kettle-tasty-emitter`'s `*RuntimeBacking.kt` family)
**Confidence:** HIGH (root cause pinpointed to one exact gate, one exact line, in `KotlinToScala3Mapper.kt`,
cross-validated three independent ways: real `javap` measurement of the real target jar, direct reading of
Kettle's own mapper/emitter source, and an ALREADY-COMMITTED Kettle test file — `KotlinxDatetimeConsumerProofTest.kt`,
landed in Phase 33 — whose own KDoc documents the exact compile-time symptom this phase must fix, reproduced
against the real jar in an earlier session). No new Gradle/build run was needed or performed this session (the
Phase 38 gate was running concurrently) — every claim below is either read directly from source or measured via
`javap`/`unzip`/`jar tf` against real, already-downloaded jars in `~/.gradle/caches`.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- Primary acceptance target: real `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant`
  (`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`, the exact version already pinned in
  `kettle-testkit/build.gradle.kts`'s `kotlinxDatetimeProbe` configuration since Phase 33). SC1-3 name this
  specifically; it stays the hard bar.
- Two http4k-adjacent residuals from Phase 38 are BONUS-IF-GENERALIZABLE, not hard requirements — carried
  forward by name if this phase's fix mechanism doesn't naturally cover them, never silently absorbed nor
  silently dropped:
  1. Residual `invoke$default(...)` skips on `Response$Companion`/`Request$Companion` (38-05-SUMMARY.md).
  2. The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload (38-RESEARCH.md Pitfall 3).
- No regression to DEFARG-01/02/03 (ROADMAP Phase 39 SC4) — the existing, already-working plain-int-mask
  `$default` mechanism (`DefaultForwarderRuntimeBacking`/`CtorDefaultForwarderRuntimeBacking`/
  `RuntimeBackingSpec.DefaultForwarder`/`CaseClassSynthesis`/`KotlinToScala3Mapper`'s DEFARG-02 logic) must
  not be weakened or replaced — only generalized alongside it.
- Regression proof shape: real derive → real scalac compile → real JVM execution, both Scala 3 matrix legs,
  against real `kotlinx-datetime-jvm:0.8.0`, matching this project's Phase 36/37/38 closing-plan convention
  (full blanket gate + `*-GATE-EVIDENCE.md` + a permanent hard-asserted rung-3 test).
- This research pass was READ-ONLY (Phase 38's closing gate ran concurrent Gradle builds against the same
  checkout) — no `./gradlew`/`sbt`/`scala-cli` command was run. Everything below was obtained via `javap`,
  `unzip -p`/`jar tf` against already-downloaded jars in `~/.gradle/caches`, and direct source reading —
  exactly the tool set this pass was authorized to use.

### Claude's Discretion

- Exact fix shape: whether to reuse/extend `RuntimeBackingKind.DEFAULT_FORWARD`/`DefaultForwarderRuntimeBacking`
  or add a new sibling kind. **RESULT: extend the existing mechanism** — see Architecture Patterns below; no new
  `RuntimeBackingKind` is needed, only a new `DefaultReceiverSource` variant plus two small, narrow
  `RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt` changes.
- Whether new `kettle-model` IR fields are needed. **RESULT: no.** `KFunctionDecl`/`KValueParam.hasDefault`
  (`param.declaresDefaultValue`) and `Scala3DefDef.receiverParam`/`.contextParams`/`.defaultForward` already
  carry every fact needed — see Summary.
- Whether `kettle-metadata-frontend` needs new `OverloadMarker`-specific detection. **RESULT: no.**
  `OverloadMarker` is not a special construct at the metadata level at all — see Summary; the gap is a plain
  mapper-side scope gate, not a missing detection mechanism.
- Whether the two http4k residuals get dedicated regression tests this phase. **RESULT (partial): residual 1
  (`invoke$default`/COMPANION-02-adjacent) is very likely a natural, low-risk side effect of this phase's own
  `jvmMethodName`-threading fix into `DefaultForwarder`/`buildDefaultForwarder` — recommended IN scope, see
  Common Pitfalls/Open Questions. Residual 2 (`create(Status)` 1-arg `@JvmOverloads`) needs a STRUCTURALLY
  DIFFERENT, ASM-bytecode-level detection mechanism (no shared Kotlin-metadata declaration exists for it at
  all) — recommended OUT of this phase's scope, re-deferred by name to Phase 41/future, exactly as 38-RESEARCH.md
  Pitfall 3 already recommended for COMPANION-02.

### Deferred Ideas (OUT OF SCOPE)

None new. VARARG-01 (Phase 40) and EXAMPLE-02 (Phase 41) remain untouched. The `create(Status)` 1-arg
`@JvmOverloads` residual (see above) is explicitly NOT to be absorbed into this phase.

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEFAULTBRIDGE-01 | A Kotlin function using the compiler's internal `$default`/`OverloadMarker` default-parameter overload-bridging convention derives a Scala-callable form instead of requiring an uncallable internal sentinel parameter — confirmed against real `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant` | Root cause pinpointed via real `javap` measurement + direct source reading: `KotlinToScala3Mapper.mapFunction`'s FIDELITY-01/DEFARG-02 default-overload-synthesis block is gated `if (receiverParam == null)` (line 1389) — extension functions NEVER get a reduced-arity overload synthesized, regardless of parameter type. `atStartOfDayIn`/`toInstant` are extension functions (`fun LocalDate.atStartOfDayIn(timeZone: TimeZone, marker: OverloadMarker = ...)`), so only their uncallable full-arity form is ever derived. Fix direction: relax the gate (mirroring Phase 22-02's identical relaxation for `OPERATOR_ALIAS`) plus a bounded `RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt` generalization to thread the receiver through the forwarder's own descriptor and the `$default` reconstruction. See Architecture Patterns, Code Examples, Common Pitfalls. |

</phase_requirements>

## Summary

**The `$default`/`OverloadMarker` "bridging convention" is, at the JVM-ABI level, structurally IDENTICAL to
the ordinary Kotlin default-parameter `$default` mechanism Kettle already implements (DEFARG-01/02/03, v1.1
Phase 14) — it is simply an ordinary trailing default-valued parameter whose TYPE happens to be an
uninstantiable-from-outside "phantom" marker class.** Measured fresh this session via `javap` against real
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` (the exact version already pinned in
`kettle-testkit/build.gradle.kts`):

```
public static final kotlin.time.Instant atStartOfDayIn(LocalDate, TimeZone, OverloadMarker);
public static kotlin.time.Instant atStartOfDayIn$default(LocalDate, TimeZone, OverloadMarker, int, Object);
```

This is kotlinc's own, completely ordinary `<name>$default(<all original value-parameter types>, int mask,
java.lang.Object marker)` convention — the EXACT shape `DefaultForwarderRuntimeBacking`'s own KDoc already
documents and `DefaultArgumentGroundTruthTest` already measured in v1.1 Phase 14. Disassembling the REAL
`$default` worker body confirms it too:

```
iload_3; iconst_2; iand; ifeq 13
  getstatic OverloadMarker.Companion
  invokevirtual OverloadMarker$Companion.getINSTANCE$kotlinx_datetime()Lkotlinx/datetime/OverloadMarker;
  astore_2
[13:] aload_0; aload_1; aload_2
  invokestatic TimeZoneKt.atStartOfDayIn(LocalDate,TimeZone,OverloadMarker)Instant
```

`mask & 2` (bit 1) gates recomputing the THIRD argument — bit 1, not bit 2, because kotlinc's own mask
indexing counts ONLY value parameters, excluding the extension receiver entirely (`timeZone`=bit 0,
`marker`=bit 1) — proving `marker: OverloadMarker = OverloadMarker.Companion.INSTANCE` is an utterly ordinary
Kotlin default parameter on an extension function. The dropped value pushed for a reference-typed dropped
parameter is `ACONST_NULL` in Kettle's own existing convention (`DefaultForwarderRuntimeBacking.pushDummy`) —
exactly what `$default`'s own body tolerates (it ignores the incoming value whenever the mask bit is set).

**So why is this broken today?** Root-caused by direct reading of
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, lines 1374-1428
(`mapFunction`'s FIDELITY-01/DEFARG-02 block):

```kotlin
// FIDELITY-01's default-value overloads stay scoped as before: non-abstract, no extension
// receiver, no context parameter (kept simple deliberately -- see that block's own comment,
// gated below on receiverParam == null). ...
if (fn.isAbstract || contextParams.isNotEmpty()) {
    return listOf(primary)
}
val forwarders = mutableListOf<Scala3DefDef>()

if (receiverParam == null) {
    // FIDELITY-01 (default-value half): a strict TRAILING run of Kotlin default-valued value
    // parameters gets one extra Scala-callable overload per dropped suffix length.
    ...
    // DEFARG-02: a single defaulted parameter that is NOT part of the trailing default run gets one
    // extra overload dropping only itself. ...
}
```

**This `if (receiverParam == null)` gate is the WHOLE root cause.** It is a documented, DELIBERATE v1.1
Phase 14 scope limitation ("kept simple deliberately") that was never revisited — even though Phase 22-02
(`extensionOperatorAliasForwarders`/the `OPERATOR_ALIAS` relaxation) already lifted the analogous restriction
for operator aliases, the KDoc explicitly notes the default-value block was NOT similarly relaxed:
"FIDELITY-02's operator alias (below) is RELAXED as of 22-02: an extension receiver no longer blocks it —
only `isAbstract`/a context parameter still do." Since `atStartOfDayIn`/`toInstant` are extension functions
(`receiverParam != null`), NOTHING inside this `if` block ever runs for them — Kettle derives ONLY the
uncallable full-arity `Scala3DefDef` (3 params including the unconstructible `marker: OverloadMarker`), never
a reduced-arity overload dropping it.

**Independent confirmation, no build needed:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/
KotlinxDatetimeConsumerProofTest.kt` (already committed, landed Phase 33, 33-03/33-04) documents this EXACT
symptom as a "found, not fixed, routed to v1.5" residual in its own class KDoc — reproduced against the REAL
derived jar in an earlier session:
> "calling with 2 args fails ('missing argument for parameter youShallNotPass', no `$default`-bridge
> translation to a Scala default parameter); calling with the marker supplied explicitly fails on a type
> mismatch (`Found: OverloadMarker.type, Required: OverloadMarker`)"

("`youShallNotPass`" is kotlinx-datetime's own real, deliberately intimidating Kotlin source parameter name
for the marker — not a Kettle synthesis — proving the derived primary member IS the real 3-arg signature with
its real parameter name, and that dotc's "missing argument" error is exactly what a Scala caller sees when
trying the 2-arg call: no reduced-arity overload exists to resolve against.)

`OverloadMarker` itself is architecturally, deliberately un-obtainable from outside kotlinx-datetime — its
constructor is `private`, its `INSTANCE` field is `private`, and the ONLY way to fetch a real instance
(`OverloadMarker.Companion.getINSTANCE$kotlinx_datetime()`) carries Kotlin's own `$<module-name>`
internal-visibility ABI mangle (confirmed via `javap` on `OverloadMarker.class`/`OverloadMarker$Companion.class`
this session). There is no legitimate fix that "exposes" `OverloadMarker` construction — the only correct fix
is what DEFARG-02 already does for every other trailing default parameter: synthesize the reduced-arity
overload that drops it entirely.

**Primary recommendation:** Relax `KotlinToScala3Mapper.mapFunction`'s `if (receiverParam == null)` gate to
also cover `receiverParam != null` (mirroring the Phase 22-02 precedent for `OPERATOR_ALIAS`), and generalize
`RuntimeBackingSpec.buildDefaultForwarder`/`DefaultForwarderRuntimeBacking.emitBody` to thread the extension
receiver through as an ADDITIONAL, non-droppable leading parameter of the new forwarder's own descriptor and
of the `$default` argument reconstruction — via ONE new `DefaultReceiverSource` variant, not a new
`RuntimeBackingKind`. `Scala3TreePickler` needs NO changes: `primary.copy(params = ..., defaultForward = ...)`
already inherits `receiverParam` unchanged, so the synthesized reduced-arity `Scala3DefDef` is structurally
identical (just fewer `params`) to every other extension-function `DefDef` the pickler already emits today.

## Architecture Patterns

### Recommended approach: relax the mapper gate, generalize the emitter's receiver-handling

```
KotlinToScala3Mapper.mapFunction (line ~1389)
   |  CHANGE: relax `if (receiverParam == null)` to also run for receiverParam != null.
   |  The trailing-run loop and the DEFARG-02 single-non-trailing loop need NO other change --
   |  `primary.copy(params = ..., defaultForward = ...)` already carries receiverParam through
   |  unchanged (untouched .copy() field). mask/droppedParams indexing is ALREADY relative to
   |  fn.valueParameters only (excludes receiver), matching kotlinc's own measured bit numbering
   |  exactly (bit 1 = marker, receiver excluded) -- no re-indexing needed.
   v
RuntimeBackingSpec.buildDefaultForwarder (line ~915)
   |  CHANGE: thread def.receiverParam into (a) the NEW forwarder's own `descriptor`
   |  (prepend receiver type, mirroring facadeForwarders' methodForwarders' own
   |  `contextParams + receiverParam + params` convention) and (b) `fullParamDescriptors`
   |  (prepend the receiver's REAL type descriptor -- NOT the hardcoded "L$host;", which is
   |  only correct for a CLASS-MEMBER instance receiver, never an extension receiver whose
   |  type generally differs from `host`).
   |  ADD: a new DefaultReceiverSource variant (e.g. LOAD_LEADING_PARAM) meaning "this new
   |  method's OWN first declared parameter IS the receiver -- load it from a local slot,
   |  don't fetch it via this/GETSTATIC".
   v
DefaultForwarderRuntimeBacking.emitBody (line ~124)
   |  CHANGE: handle the new DefaultReceiverSource case by loading the receiver from local
   |  slot 1 (ALOAD/opcode-per-type) instead of pushing nothing (today's NONE) or this/GETSTATIC
   |  (today's other three cases) -- and advance the subsequent "supplied param" slot counter
   |  by the receiver's own JVM size (ASM `Type.size`, not a hardcoded 1) before the existing
   |  mask-driven position-walk loop, which is otherwise UNCHANGED (see Common Pitfall 1 for the
   |  exact alignment reasoning this depends on).
   v
RuntimeBackingSpec's sidecar serialize/parse (lines ~1063-1312)
   |  CHANGE: add the new DefaultReceiverSource literal to both the serialize and parse switches
   |  (an easy-to-forget integration point -- every existing DefaultReceiverSource case appears
   |  in FOUR places in this file: the enum itself, TWO serialize call sites (DefaultForwarder's
   |  own + presumably OperatorAlias's, if ever reused there), and the parse switch).
   v
Real, executable JVM bytecode (a new reduced-arity forwarder method, patched onto the SAME
Kettle-authored module-facade class TimeZoneKt's ordinary (non-default) forwarders already land on)
+ a Scala3DefDef the (unchanged) Scala3TreePickler already knows how to pickle.
```

This mirrors this project's own established "generalize an existing family where the shape matches, narrow
never delete" convention (Phase 37 FBOUND-01's narrowing, Phase 38's `*RuntimeBacking.kt` sibling-file
convention) — here the better fit is "extend one existing enum with one new case" rather than either a new
sibling file or a new `RuntimeBackingKind`, because `DefaultForwarderRuntimeBacking`'s body-emission shape
(mask-driven position walk, dummy pushing, `$default` invocation) is otherwise 100% reusable verbatim.

### Pattern: the receiver-position/mask-alignment invariant this fix must preserve

kotlinc's own mask bit numbering (measured: bit 1 = `marker`, the SECOND value parameter) EXCLUDES the
extension receiver from its indexing entirely — the receiver is always the leading, always-supplied,
never-droppable argument. Kettle's OWN mask computation in `KotlinToScala3Mapper` (`1 shl index` over
`fn.valueParameters`, which — per `MetadataTypeMapper.toKValueParam`/`KFunctionDecl` — already excludes the
receiver as a SEPARATE field) already matches this indexing exactly, with zero change needed there. The
`DefaultForwarderRuntimeBacking.emitBody`'s existing `receiverCount`/`defaultArgTypes[receiverCount + i]`
offset mechanism was ALREADY purpose-built for exactly this "receiver occupies a leading descriptor position
but is separate from the mask-indexed value-parameter walk" pattern (it exists today for the
`ALOAD_THIS`/`GETSTATIC_*` cases) — the new `LOAD_LEADING_PARAM` variant is a fourth way to OBTAIN that
receiver, not a change to the offset math itself. See Common Pitfall 1 below for the exact failure mode of
getting this wrong.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Does this parameter have a real Kotlin default value?" | A name/type heuristic (e.g. "any parameter typed `*Marker`/`*OverloadMarker` is a bridge sentinel") | `KValueParam.hasDefault` (already wired: `MetadataTypeMapper.kt:272`, `param.declaresDefaultValue`) | The metadata flag is exactly, and only, "this parameter has a Kotlin default value" — `OverloadMarker` is not special at the metadata level at all; treating it as a name/type pattern would silently mis-generalize (a real user type accidentally named `*Marker` would false-positive) and miss the actual, general fix. |
| "What's the real `$default` bridge ABI shape?" | Re-deriving the mask/marker convention from scratch for this "new" case | The EXISTING `DefaultForwarderRuntimeBacking`/`RuntimeBackingSpec.DefaultForwarder`/`buildDefaultForwarder` mechanism (v1.1 Phase 14, `DefaultArgumentGroundTruthTest`) | Confirmed BYTE-IDENTICAL this session via fresh `javap` — same `int mask, Object marker` trailing pair, same `ACONST_NULL`-safe dummy-push semantics for a dropped reference-typed parameter. Building a second, parallel `$default`-handling mechanism would duplicate logic this project already has, tested, and trusts. |
| "How do I know the extension receiver's real type for the new forwarder's leading parameter?" | Assume it's always `host` (the module-facade's own internal name) | `def.receiverParam.type`, run through `JvmDescriptors.descriptorOf` — exactly what `facadeForwarders`' ordinary `methodForwarders` already do for the SAME function's PRIMARY (non-default) forwarder | `buildDefaultForwarder`'s existing `receiverDescriptor = if (...) "" else "L$host;"` is CORRECT ONLY for a class-member instance receiver (whose type genuinely IS the declaring/host class) — reusing that same hardcoded shape for an extension receiver would silently emit a WRONG descriptor (`LocalDate` is not `TimeZoneKt`), a real, reproducible `VerifyError`/compile mismatch, not a "safe to skip" outcome. |

**Key insight:** This is not a new feature needing new infrastructure — it is a bounded, well-understood
generalization of a mechanism this project has trusted since v1.1 Phase 14, blocked by exactly one scope gate
that a prior phase (22-02) already set precedent for lifting on a structurally adjacent code path.

## Common Pitfalls

### Pitfall 1: Prepending the receiver to `def.params` directly, breaking mask-bit alignment
**What goes wrong:** If `buildDefaultForwarder`'s position-walk array is built by naively prepending the
receiver to the SAME list `def.params`/`forward.droppedParams` occupy (rather than using the EXISTING
`receiverCount`-offset mechanism `emitBody` already has), the mask-bit-to-position mapping shifts by one:
walk-position 0 (the receiver) would consume mask bit 0's check, walk-position 1 (`timeZone`) would
incorrectly consume mask bit 1 (which is really `marker`'s bit), and so on — a silent OFF-BY-ONE that emits
bytecode calling `$default` with a garbage/misaligned argument at runtime (a wrong result, or a `VerifyError`
whenever the misaligned types happen to differ).
**Why it happens:** It looks natural to just "add the receiver as parameter -1" by list-prepending; the
`receiverCount`/`defaultArgTypes[receiverCount + i]` split that already exists in `emitBody` is easy to miss
since it currently only ever fires for the `this`/`GETSTATIC_*` cases (which push the receiver onto the
OPERAND STACK, never occupying a position in the mask-indexed walk at all).
**How to avoid:** Keep the receiver OUT of the mask-indexed walk entirely — model it via a NEW
`DefaultReceiverSource` case (this doc recommends `LOAD_LEADING_PARAM`) exactly the way the three existing
cases already do, just with a different acquisition mechanism (load from local slot 1, not `this`/`GETSTATIC`).
`receiverCount` becomes 1 for this new case (unchanged mechanism), and the mask/`originalParamCount` walk
needs ZERO changes.
**Warning signs:** A diff that adds `def.receiverParam` to the SAME list expression `def.params.map{it.type}`
feeds into `fullParamDescriptors`/`defaultArgTypes` without also touching `receiverCount`'s computation.

### Pitfall 2: Assuming `RuntimeBackingKind.DEFAULT_FORWARD` (the class-member/root-class path) needs this fix too
**What goes wrong:** Spending time generalizing `DEFAULT_FORWARD`'s own `apply`/`defaultForwardSpec`
(`classDef.methods`-driven — patches a REAL root class directly) for extension-receiver handling.
**Why it happens:** `DEFAULT_FORWARD` and the facade path (`MODULE_FACADE`'s `facadeForwarders`) share the
SAME `buildDefaultForwarder`/`DefaultForwarderRuntimeBacking` body-emission code.
**How to avoid:** A Kotlin class's OWN member methods (`classDef.methods`, `DEFAULT_FORWARD`'s domain) can
NEVER have an extension receiver in Kettle's model — `receiverParam` is a property of TOP-LEVEL/facade
functions only in this codebase's existing shape (an extension function is always modeled as an
`objectDef.methods` entry, landing on `facadeForwarders`, never on `classDef.methods`). The fix only needs to
touch the CALL SITES that build `DefaultForwarder` for a facade function (`facadeForwarders`' own
`defaultForwarders` val) — `defaultForwardSpec`'s `classDef?.methods` call site needs no change (its
`def.receiverParam` is always null there already).
**Warning signs:** A plan task proposing to touch `RuntimeBackingSpec.allFor`'s `defaultForwardSpec` computation.

### Pitfall 3: Missing the sidecar serialize/parse update
**What goes wrong:** Adding a new `DefaultReceiverSource` case to the enum and to `emitBody`'s `when`, but
forgetting the TEXT-based `.kettle-backing` sidecar format (`RuntimeBackingSpec.kt` lines ~1063-1312) that
persists a `RuntimeBackingSpec` from IR-generation time to post-compile-patching time — the new case would
serialize as an unrecognized literal (or crash the `when` at parse time) the first time it's actually produced.
**Why it happens:** The sidecar round-trip is a separate, easy-to-miss mechanism from the in-memory data class
— every existing `DefaultReceiverSource` case is threaded through FOUR places (the enum, the `DefaultForwarder`
serialize call site, and the parse `when`), not just one.
**How to avoid:** `grep -n "DefaultReceiverSource\." kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/
classfile/RuntimeBackingSpec.kt` before considering the change complete — every existing case should appear in
the enum, both serialize sites, and the parse `when`; the new case must appear the same number of times.
**Warning signs:** A `when` expression (Kotlin, exhaustive over the enum) that does NOT fail to compile after
adding the new case — if `RuntimeBackingSpec.kt`'s serialize/parse `when`s are written non-exhaustively (with
an `else` branch) rather than exhaustively, a missed case will not be caught by the compiler at all.

### Pitfall 4: Conflating this fix with the `create(Status)` 1-arg `@JvmOverloads` residual
**What goes wrong:** Assuming the SAME fix mechanism (mask+marker `$default` bridge recognition) also makes
`Response$Companion.create(Status)` (the metadata-invisible 1-arg overload, 38-RESEARCH.md Pitfall 3) reachable.
**Why it happens:** Both are "Kotlin default-parameter convenience overloads not yet exposed by Kettle,"
inviting an assumption of a shared mechanism.
**How to avoid:** `@JvmOverloads` generates MULTIPLE, genuinely separate, real JVM methods (one per
defaulted-parameter-suffix drop) with NO shared `KmFunction`/metadata declaration linking them — confirmed by
38-RESEARCH.md's own direct `KmClass.functions` inspection (`create(Status)` is invisible at the metadata
level entirely). This is a STRUCTURALLY DIFFERENT ABI convention from `$default`'s single-declaration
mask/marker bridge (which IS fully metadata-visible via `declaresDefaultValue`) — reaching `@JvmOverloads`-only
overloads needs an ASM-bytecode-level detection mechanism this phase's fix does not build.
**How to avoid, cont'd:** Scope this phase's fix to the metadata-visible `declaresDefaultValue` mechanism only
(exactly what `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant` are); re-flag `create(Status)` (1-arg)
as a named, still-open residual for Phase 41/future, per 38-RESEARCH.md's own precedent.
**Warning signs:** A plan task that reads `@JvmOverloads` annotation presence via ASM, or that claims this
phase's fix also closes the `create(Status)` residual without independent bytecode-level evidence.

### Pitfall 5 (bonus-scope guidance): the `invoke$default` residual is LIKELY a natural side effect — verify, don't assume
**What's known:** `38-05-SUMMARY.md` found three residual `invoke$default(...)` skips on `Response$Companion`/
`Request$Companion` AFTER COMPANION-02's own fix landed — because COMPANION-02's `jvmMethodName`-threading fix
only touched the ORDINARY (full-arity) forwarder path (`facadeForwarders`' `methodForwarders`'s `hostName =
def.jvmMethodName ?: def.name`, and the new `forwarders += primary.copy(name = realJvmName)` line), NOT the
DEFAULT-forwarder path. Confirmed by direct reading of `DefaultForwarderRuntimeBacking.verify`/`emitBody` this
session: BOTH hardcode `"${forwarder.name}\$default"` as the target `$default` method name — `forwarder.name`
traces back to `def.name` (the Kotlin SOURCE name, e.g. `"invoke"`), never `def.jvmMethodName` (the real
compiled name, e.g. `"create"`). The real `Response$Companion.create$default(...)` exists (confirmed
`javap`-visible in 38-RESEARCH.md's own Code Examples), but Kettle looks for the wrong name (`invoke$default`),
so the verify step always skips.
**Recommended fix, IF taken in this phase:** thread `def.jvmMethodName` into `DefaultForwarder`'s own target
name computation (a new field, e.g. `hostName: String = name`, mirroring `Forwarder.hostName`'s existing
split between "this new method's own Scala-visible name" and "the real host name it targets") — a small,
bounded, narrow addition to the SAME `buildDefaultForwarder`/`DefaultForwarderRuntimeBacking` files this
phase's primary fix already touches. Land it as its own commit/task, with its own regression test, not folded
silently into the receiver-threading fix — they are two independent gaps in the same mechanism.
**Recommendation:** land as a bonus fix in this phase if time/risk allows (the code-reading above already
locates the exact two hardcoded-name sites); otherwise re-flag explicitly by name for Phase 41, per this
project's carry-forward discipline. Either way, do NOT claim it is fixed without its own dedicated regression
test against real `Response$Companion.create$default(...)` OR `Request$Companion`'s own equivalent — Phase 39's
UNVERIFIED note applies here specifically: this session could not run a derivation to CONFIRM the residual
still reproduces exactly as 38-05-SUMMARY.md described (concurrent-Gradle constraint); treat 38-05-SUMMARY.md's
own finding as trustworthy (an already-completed, committed phase's own measurement) but re-verify fresh at
plan/execution time before claiming it fixed.

## Code Examples

### Real ABI ground truth (fresh `javap`, this session, real `kotlinx-datetime-jvm:0.8.0`)
```
public final class kotlinx.datetime.TimeZoneKt {
  public static final kotlin.time.Instant atStartOfDayIn(LocalDate, TimeZone, OverloadMarker);
  public static kotlin.time.Instant atStartOfDayIn$default(LocalDate, TimeZone, OverloadMarker, int, Object);

  public static final kotlin.time.Instant toInstant(LocalDateTime, TimeZone, OverloadMarker);
  public static kotlin.time.Instant toInstant$default(LocalDateTime, TimeZone, OverloadMarker, int, Object);

  public static final kotlin.time.Instant toInstant(LocalDateTime, UtcOffset, OverloadMarker);
  public static kotlin.time.Instant toInstant$default(LocalDateTime, UtcOffset, OverloadMarker, int, Object);
}
```
No plain 2-arg `atStartOfDayIn(LocalDate, TimeZone)` JVM method exists at all — the Kotlin-source-level
convenience call is `inline`d at every Kotlin call site, meaning it is NEVER emitted as a callable JVM method;
external (non-Kotlin-compiler) callers have exactly two legitimate paths in, both of which route through the
mask/marker `$default` bridge: (a) supply a real `OverloadMarker` (impossible — private ctor, private/
internal-mangled instance accessor), or (b) call the reduced-arity form Kettle must synthesize.

### The `$default` worker body — proves the mask/marker convention is the ordinary one
```
public static kotlin.time.Instant atStartOfDayIn$default(LocalDate, TimeZone, OverloadMarker, int, Object);
  0: iload_3; 1: iconst_2; 2: iand; 3: ifeq 13
  6: getstatic  OverloadMarker.Companion
  9: invokevirtual OverloadMarker$Companion.getINSTANCE$kotlinx_datetime()Lkotlinx/datetime/OverloadMarker;
 12: astore_2
 13: aload_0; 14: aload_1; 15: aload_2
 16: invokestatic TimeZoneKt.atStartOfDayIn(LocalDate,TimeZone,OverloadMarker)Lkotlin/time/Instant;
 19: areturn
```
`getINSTANCE$kotlinx_datetime()`'s `$kotlinx_datetime` module-name mangle is Kotlin's own real ABI marker for
an `internal`-visibility member (confirmed by `KotlinxDatetimeConsumerProofTest.kt`'s own already-committed
KDoc) — proving `OverloadMarker.Companion.INSTANCE` is genuinely, architecturally unreachable from outside the
kotlinx-datetime module, not merely undocumented.

### `OverloadMarker` itself — an intentionally uninstantiable phantom type
```
public final class kotlinx.datetime.OverloadMarker {
  public static final OverloadMarker$Companion Companion;
  private static final OverloadMarker INSTANCE;
  private kotlinx.datetime.OverloadMarker();   // private constructor
  public static final OverloadMarker access$getINSTANCE$cp();  // synthetic, private-field accessor
}
```

### The exact root-cause gate (verbatim, current code)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1374-1389
// FIDELITY-01's default-value overloads stay scoped as before: non-abstract, no extension
// receiver, no context parameter (kept simple deliberately -- see that block's own comment,
// gated below on receiverParam == null). FIDELITY-02's operator alias (below) is RELAXED as of
// 22-02: an extension receiver no longer blocks it -- only isAbstract/a context parameter still
// do ...
if (fn.isAbstract || contextParams.isNotEmpty()) {
    return listOf(primary)
}
val forwarders = mutableListOf<Scala3DefDef>()

if (receiverParam == null) {          // <-- THE root cause: extension functions never enter this block
    // ... FIDELITY-01 trailing-run logic ...
    // ... DEFARG-02 single-non-trailing-parameter logic ...
}
```

### The emitter-side gap this exposes (verbatim, current code)
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:915-945
private fun buildDefaultForwarder(def: Scala3DefDef, host: String, receiverSource: DefaultReceiverSource, ...): DefaultForwarder? {
    val forward = def.defaultForward ?: return null
    return runCatching {
        val descriptor = JvmDescriptors.methodDescriptor(def.params.map { it.type }, def.returnType)
        //                                                 ^-- def.receiverParam is NEVER consulted here
        val receiverDescriptor = if (receiverSource == DefaultReceiverSource.NONE) "" else "L$host;"
        //                                                                                  ^-- WRONG for an
        //                                                                                      extension receiver
        //                                                                                      (host != receiver type)
        ...
    }.getOrNull()
}
```

## Open Questions

1. **Should the `invoke$default`/`jvmMethodName` residual (Pitfall 5) land in THIS phase or be deferred?**
   - What we know: the exact two hardcoded-name sites are located (`DefaultForwarderRuntimeBacking.verify`/
     `emitBody`, both use `"${forwarder.name}\$default"` verbatim); the fix shape (`DefaultForwarder.hostName`,
     mirroring `Forwarder.hostName`) is a small, narrow, well-precedented addition.
   - What's unclear: whether it's genuinely risk-free to bundle with the receiver-threading fix in one phase,
     or whether it deserves its own isolated commit/regression test to keep each fix independently
     attributable (this project's own convention, per 38-CONTEXT.md's "landing as two separate, narrow
     consuming changes" decision for COMPANION-01/02's own shared-root-cause fix).
   - Recommendation: land it as ITS OWN task/commit within this phase if planning has room (both fixes touch
     the SAME two files), with its OWN dedicated regression test against real
     `Response$Companion.create$default`/`Request$Companion`'s equivalent — otherwise re-flag by name for
     Phase 41, never silently claim it fixed without a fresh, dedicated proof.

2. **Does `Scala3TreePickler` genuinely need zero changes, confirmed at plan time?**
   - What we know: `primary.copy(params = ..., defaultForward = ...)` preserves `receiverParam`/`contextParams`
     unchanged (ordinary Kotlin data-class `.copy()` semantics); the resulting `Scala3DefDef` for the new
     reduced-arity overload has the SAME shape (receiver + fewer params) as every other extension-function
     `DefDef` `Scala3TreePickler` already picks today (CTXREC-01's own "Context, then ExtensionReceiver, then
     Regular" clause ordering, unchanged).
   - What's unclear: this claim was verified by reading `RuntimeBackingSpec.kt`'s consuming code, not by
     tracing `Scala3TreePickler.defDef` itself line-by-line this session (time-boxed) — worth a quick
     confirmatory read at planning time, though nothing found this session contradicts it.
   - Recommendation: planner should do a quick `defDef`-path read to confirm before committing to "zero
     `Scala3TreePickler` changes" as a hard plan constraint; if wrong, it is a small correction, not a
     redesign (the `Scala3DefDef` shape itself is unchanged either way).

3. **Is there any OTHER extension function (beyond `atStartOfDayIn`/`toInstant`/`localDateTimeToInstant`) with
   a default parameter in kotlinx-datetime-jvm:0.8.0 worth a broader regression sweep?**
   - What we know: `TimeZoneKt`'s own worker class (`TimeZoneKt__TimeZoneJvmKt`) shows the SAME pattern on at
     least three functions (`toInstant` x2 overloads, `atStartOfDayIn`, `localDateTimeToInstant` — all with
     `$default` siblings taking an `OverloadMarker`/similar trailing-default parameter).
   - What's unclear: whether a broader jar-wide sweep (grep every `$default` method whose value-parameter list
     includes a reference type with no other obvious use) would surface additional extension-function default
     parameters elsewhere in kotlinx-datetime or in http4k, beyond what's already named.
   - Recommendation: not required to satisfy DEFAULTBRIDGE-01's own SC1-3 (which name `atStartOfDayIn`/
     `toInstant` specifically) — but a cheap, valuable widening for the phase's OWN regression fixture/rung-3
     test to also exercise `localDateTimeToInstant` (same mechanism, already measured this session), since the
     fix is general and it costs little extra to assert it holds for all three, not just two.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Quick run command | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test` (unit-level, no network needed for a synthetic-fixture regression) |
| Full suite command | `./gradlew check` (root sweep) plus `./gradlew :kettle-testkit:test --tests '*KotlinxDatetimeConsumerProofTest*'` (real `kotlinx-datetime-jvm:0.8.0`, already-wired `kotlinxDatetimeProbe` configuration, no new Gradle config needed) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEFAULTBRIDGE-01 | `atStartOfDayIn`/`toInstant` callable from Scala without constructing `OverloadMarker`, real derive → compile → JVM execution, both matrix legs | integration (real-jar rung-3) | `./gradlew :kettle-testkit:test --tests 'dev.kettle.testkit.consumer.KotlinxDatetimeConsumerProofTest'` (extend the EXISTING file — it already documents this exact gap as a residual in its own KDoc; flipping that residual finding into a hard-asserted passing test, and updating the KDoc's own "Finding 2/3" narrative, is the natural home, not a new file) | ⚠️ Partial — the file exists and already reproduces the symptom (documented, not asserted); no method yet HARD-ASSERTS the fixed behavior |
| DEFAULTBRIDGE-01 | Synthetic extension-function-with-default-parameter fixture (fast, no network) exercises the same mapper/backing code path | unit | `./gradlew :kettle-mapper:test --tests '*Default*'` / `./gradlew :kettle-tasty-emitter:test --tests '*Default*'` (new fixture + test) | ❌ Wave 0 — no existing fixture combines an extension receiver with a default-valued trailing parameter (existing `DefaultArgumentGroundTruthTest`/`DefaultForwarderRuntimeBackingTest` fixtures are all non-extension per the `receiverParam == null` gate's own history) |
| DEFAULTBRIDGE-01 SC4 (no regression) | Existing DEFARG-01/02/03 fixtures/tests still pass unchanged | unit + integration | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-consumer:test` (existing suites) | ✅ exists — must stay green, zero assertion changes expected in these files |

### Sampling Rate
- **Per task commit:** the relevant module's own `./gradlew :<module>:test`
- **Per wave merge:** `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-testkit:test` together
- **Phase gate:** full blanket gate (`./gradlew check` root sweep, both Scala 3 matrix legs), matching Phase
  36/37/38's own established closing-plan convention, before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] A synthetic fixture exercising an extension function with a trailing default-valued parameter (mirrors
  this project's established synthetic-fixture convention — a real `.jar` compiled by real `kotlinc`, not
  in-repo IR/compiler-plugin source, per Phase 38's own Open Question 2 recommendation, so the regression
  coverage tests the actual metadata-frontend code path being fixed) — covers DEFAULTBRIDGE-01 without a
  network dependency on Maven Central.
- [ ] `kettle-mapper` unit test(s) for the relaxed `receiverParam == null` gate (`KotlinToScala3MapperTest`-
  adjacent or a new dedicated test file — no existing test names an extension-function default-parameter
  scenario, confirmed by this session's `grep` for `OverloadMarker`/similar across `kettle-mapper`'s test tree).
- [ ] `kettle-tasty-emitter` unit test(s) for the new `DefaultReceiverSource` case (`DefaultForwarderRuntimeBackingTest`-
  adjacent, following its own established shape: build a `RuntimeBackingSpec`/`DefaultForwarder` by hand, feed
  fake host class bytes via ASM, assert the emitted bytecode).
- [ ] Extend `KotlinxDatetimeConsumerProofTest.kt` with a dedicated, HARD-asserted test method (or extend
  Method 6's `BroaderSurfaceConsumer`) calling `atStartOfDayIn`/`toInstant` with the receiver-only 2-arg form,
  asserting a real, correct `Instant` result — real derive → real scalac compile → real JVM execution, both
  Scala 3 matrix legs, per 39-CONTEXT.md's own "Regression proof shape" decision. Update the file's own KDoc
  "Finding 2" narrative from "found, not fixed" to reflect the fix once landed (do not leave stale
  found-not-fixed prose next to a now-passing assertion).
- [ ] IF Pitfall 5's `invoke$default`/`jvmMethodName` bonus fix is taken this phase: extend
  `Http4kConsumerProofTest.kt` (COMPANION-02's own real-http4k proof file, Phase 38) with a dedicated assertion
  that `Response`/`Request`'s own reduced-arity default-parameter overload(s), if any exist and are
  metadata-visible, execute correctly too — confirm first whether `Response`/`Request` actually HAVE a
  metadata-visible (not `@JvmOverloads`-only) defaulted parameter to exercise; if not, the fix is still correct
  but this specific real-library proof may not be reachable through `Response`/`Request` and a synthetic
  fixture becomes the only real-world-shaped proof available.

## Sources

### Primary (HIGH confidence — measured directly this session)
- `javap -p -c` on `kotlinx/datetime/TimeZoneKt.class`, `TimeZoneKt__TimeZoneJvmKt.class`, `OverloadMarker.class`
  extracted directly (via `unzip`) from the real, unmodified
  `~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-datetime-jvm/0.8.0/.../kotlinx-datetime-jvm-0.8.0.jar`
  — the exact version already pinned in `kettle-testkit/build.gradle.kts`'s `kotlinxDatetimeProbe` (confirmed
  via `grep`).
- Direct source reading of `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines
  1290-1478, the full `mapFunction` default-overload-synthesis block) and
  `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` (lines 220-299,
  `toKValueParam`'s `hasDefault = param.declaresDefaultValue`).
- Direct source reading of `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/
  {RuntimeBackingSpec,RuntimeBackingPass,DefaultForwarderRuntimeBacking}.kt` in full (all three files read
  completely this session, including the sidecar serialize/parse switches).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` (already
  committed, Phase 33) — its own class KDoc documents the exact compile-time symptom
  ("missing argument for parameter youShallNotPass" / "Found: OverloadMarker.type, Required: OverloadMarker")
  reproduced against the real derived jar in an EARLIER session (33-04), independently corroborating this
  session's source-reading-derived root cause without needing a build this session.

### Secondary (MEDIUM confidence)
- `.planning/research/post-v1.4-candidates.md` § Thread 6b and `.planning/research/unsupported-construct-
  triage.md` § B6 — the original, symptom-level finding (per 39-CONTEXT.md's own characterization: "shallower"
  than Phase 38's pre-existing research). This RESEARCH.md supersedes those for root-cause depth; their
  symptom description matches this session's fresh findings exactly.
- `.planning/phases/38-companion-surface-backing/38-05-SUMMARY.md` and `38-RESEARCH.md` (Pitfall 3) — the
  two carried-forward residuals (Pitfall 5 / Open Question 1's `invoke$default` finding, and the `create(Status)`
  1-arg `@JvmOverloads` residual explicitly kept out of scope here).

### Tertiary (LOW confidence)
None — every claim in this document was either read directly from this repo's own source, measured fresh this
session via `javap`/`unzip` against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar, or drawn from an
already-committed Kettle test file's own documented, previously-measured finding.

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — internal engine code only, no external library selection.
- Root cause: HIGH — pinpointed to one exact gate (`KotlinToScala3Mapper.kt` line 1389), cross-validated by
  real `javap` ABI measurement AND an independent, already-committed test file's own prior finding.
- Fix-mechanism recommendation (relax the mapper gate; generalize `DefaultForwarderRuntimeBacking` via one new
  `DefaultReceiverSource` case): HIGH on the SHAPE (confirmed by full reading of the consuming code and the
  exact mask/position-alignment mechanics); MEDIUM-HIGH on completeness (the `Scala3TreePickler`-needs-no-change
  claim is inferred from `.copy()` semantics, not traced through the pickler itself this session — flagged as
  Open Question 2 for a quick planning-time confirmation).
- Bonus residual (Pitfall 5, `invoke$default`/`jvmMethodName`): HIGH on the root cause (two exact hardcoded-name
  sites located and read), MEDIUM on whether it's safely in-scope for this phase without its own dedicated
  build-verified regression run (this session could not run one).
- Validation architecture: MEDIUM-HIGH — test framework/commands confirmed from real `build.gradle.kts`
  wiring (`kotlinxDatetimeProbe` already exists, no new Gradle config needed); exact new fixture-module wiring
  (Wave 0 gaps) is a planning-time task, not yet designed.

**Research date:** 2026-09-14
**Valid until:** ~30 days (stable internal-engine research) — re-verify the `kotlinx-datetime-jvm:0.8.0` pin is
unchanged if planning/execution is delayed past that window.

---

*Phase: 39-default-parameter-bridge-exposure*
*Research completed: 2026-09-14*
*Ready for planning: yes*
