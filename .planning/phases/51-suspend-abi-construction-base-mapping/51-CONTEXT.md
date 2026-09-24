# Phase 51: Suspend ABI Construction — Base Mapping - Context

**Gathered:** 2026-09-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A plain top-level or member `suspend fun` (varying arity, genericity, `Unit`/reference/primitive return)
derives a Scala 3 facade matching its real compiled JVM ABI end-to-end: new union-return-type and trailing-
`using`-clause TASTY emission, a new `RuntimeBackingPass` `SUSPEND_FORWARD` kind that verifies the real
post-lowering method descriptor via ASM (fails loud on any mismatch), and explicit measurement (pass or named
refusal) of suspend composed with context-params, default-args, and value-class parameters. No extension
functions (Phase 52), no class/interface members (Phase 53), no overloaded suspend/non-suspend pairs (Phase
54) — those are separate phases. Third phase of v1.7 (Suspend Function Support).

</domain>

<decisions>
## Implementation Decisions

### `Continuation[T]` type reference in emitted signatures
- The derived facade's trailing `using` parameter references **`kotlin.coroutines.Continuation[T]`
  directly**, not `dev.kettle.runtime.Continuation[T]`.
- Reasoning (user approved the recommended option, 2026-09-24): `kettle-runtime`'s `Continuation[T]` is a
  bare type alias (`type Continuation[T] = kotlin.coroutines.Continuation[T]`) — both spellings erase
  identically in TASTY/bytecode. Referencing the real kotlin-stdlib type directly means a Scala consumer does
  NOT need `kettle-runtime` on their classpath just to declare/call a derived suspend signature; it only
  becomes relevant when they want the convenience of `kettle-runtime`'s `FutureContinuation` adapter.
- This does NOT change how `CoroutineSuspended` is referenced — that type is NOT a bare alias (it's a real
  `opaque type` Kettle owns), so the union return type `T | CoroutineSuspended` still references
  `dev.kettle.runtime.CoroutineSuspended` by name (mirroring the existing `Scala3TypeRef.MIRROR` pattern).
  Confirm the exact spelling/reachability of this reference during planning — `CoroutineSuspended`'s
  companion compiles to a mangled name (`CoroutineSuspended$package$CoroutineSuspended$`, per
  `50-GATE-EVIDENCE.md` finding 4), but that mangling affects VALUE-level access to the companion (e.g.
  `.unapply`), not the TYPE-level reference this phase needs in a type position — verify this distinction
  holds before assuming it's a non-issue.

### SC4 compounding-scenario priority (suspend + context-param / default-arg / value-class)
- All three combinations are weighted equally. User explicitly declined to prioritize any one combination
  over the others (2026-09-24): "measure honestly, report whatever comes out" for each.
- A named, located refusal is a fully acceptable outcome for ANY of the three (per ROADMAP SC4's own
  wording) — there is no user expectation that extra effort be spent pushing any particular combination past
  a refusal into a working state. Do not treat suspend+value-class or suspend+default-arg as needing to
  "work" more than the others.
- Directly relevant existing constraint (found during codebase scouting): value-class-mangled-host +
  default-valued-parameter is ALREADY refused outright today (`KotlinToScala3Mapper.kt` lines ~1281-1289,
  pre-existing, not part of this phase's scope to fix). This phase's suspend+value-class measurement should
  interact with that existing refusal honestly, not attempt to lift it.

### Claude's Discretion
Everything else — this remains a pure infrastructure/mechanical-ABI-mapping phase, matching Phases 44-50's
own treatment. Every ROADMAP success criterion (SC1-SC4) is a technical, mechanically-verifiable outcome
already fully specified by ROADMAP.md. Specifically at Claude's discretion:
- Exact shape of the new trailing-`using`-clause TASTY pickler mechanism (modeled on, but NOT reusing, the
  existing leading-only `contextClause`/`contextSplitClause` mechanism in `Scala3TreePickler.defDef()`).
- Exact shape of the new union-type (`T | CoroutineSuspended`) representation in `Scala3TypeRef`/the model,
  and its TASTY `ORtype` emission — genuinely new territory, zero existing precedent to follow.
- New `RuntimeBackingKind.SUSPEND_FORWARD` implementation details (new `SuspendRuntimeBacking.kt` sibling to
  the existing `DefaultForwarderRuntimeBacking.kt`/`OperatorAliasRuntimeBacking.kt` family) and exactly how
  it reads back the real post-lowering descriptor via ASM to fail loud on mismatch.
  Cross-reference against Phase 50's `kettle-runtime` module (`49-VERDICT.md`, `50-GATE-EVIDENCE.md`), not
  re-derived from scratch.
- Which specific arity/genericity/return-type fixture combinations constitute adequate coverage for SC1 and
  SC3 (the primitive-return regression class) — planner's call, informed by this project's own bug history
  (forced-boxing/erasure-descriptor mismatches are explicitly named in ROADMAP as the highest-probability
  regression class).
- Whether/how `isSuspend`-gating interacts with the existing default-overload-synthesis early-return guard
  (`KotlinToScala3Mapper.kt` line ~1351, `if (isAbstract || contextParams.isNotEmpty()) return listOf(primary)`).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### This milestone's own domain research (2026-09-23, real decompilation/source-reading)
- `.planning/research/SUMMARY.md`, `.planning/research/STACK.md`, `.planning/research/ARCHITECTURE.md`,
  `.planning/research/PITFALLS.md` — the milestone-level ABI/TASTY/union-type/runtime-backing research

### Phase 49's real, committed measurements (direct prerequisite)
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-VERDICT.md` — real suspend descriptor shape
  `(...Lkotlin/coroutines/Continuation;)Ljava/lang/Object;`, invariant across sync/suspending/primitive-return
  fixtures — the exact real post-lowering shape `SUSPEND_FORWARD`'s ASM readback must verify against
- `.planning/phases/49-ground-truth-spike-suspend-detection/49-GATE-EVIDENCE.md` — full SC1-SC4 detail

### Phase 50's real, committed measurements (direct prerequisite — kettle-runtime's real type names)
- `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/50-GATE-EVIDENCE.md` — confirms
  `Continuation[T]` is a bare type alias (informs this phase's "reference kotlin.coroutines.Continuation
  directly" decision above), `CoroutineSuspended`'s real opaque-type/mangled-companion shape (finding 4),
  and the real `kotlin.coroutines.intrinsics.IntrinsicsKt.getCOROUTINE_SUSPENDED()` accessor form
- `kettle-runtime/src/main/scala/dev/kettle/runtime/Continuation.scala`,
  `kettle-runtime/src/main/scala/dev/kettle/runtime/CoroutineSuspended.scala`,
  `kettle-runtime/src/main/scala/dev/kettle/runtime/FutureContinuation.scala` — the real, committed source
  this phase's emitted facades and runtime backing must interoperate with

### Prior project context
- `.planning/PROJECT.md` §"Current Milestone: v1.7 Suspend Function Support" — Level-1-only scope statement
- `.planning/REQUIREMENTS.md` — SUSPEND-02 (this phase's requirement), full wording and acceptance bar
- `.planning/ROADMAP.md` §"Phase 51: Suspend ABI Construction — Base Mapping" — the four authoritative
  success criteria, quoted verbatim by whatever validation/gate-evidence doc this phase produces

</canonical_refs>

<code_context>
## Existing Code Insights

*(From this session's own codebase scout, 2026-09-24 — full detail in the scout agent's report; summarized
here for planning/research to build on directly rather than re-deriving.)*

### Reusable Assets
- **Context-parameter mapping (CTXREC-01)** — `kettle-mapper/.../KotlinToScala3Mapper.kt` (`KFunctionDecl.map`,
  ~line 1126) builds `contextParams` (~lines 1192-1203); `kettle-tasty-emitter/.../Scala3TreePickler.kt`
  `defDef()` (~lines 386-578) emits `contextClause`/`contextSplitClause` BEFORE `receiverClause`/`clause`,
  one `PARAM` node per context param with a trailing `GIVEN` flag. Kotlin context params are LEADING in the
  JVM descriptor — NOT literally reusable for suspend's trailing `Continuation`, but the closest structural
  analog (`PARAM(GIVEN)` node shape) to model a NEW trailing-clause slot on.
- **`RuntimeBackingPass`** (`kettle-tasty-emitter/.../classfile/RuntimeBackingPass.kt`) — already fully
  implemented, sidecar-driven (`.kettle-backing` files), ASM-based post-compile `.class` patching mechanism.
  `RuntimeBackingKind` enum (`RuntimeBackingSpec.kt` line 56) already has `DEFAULT_FORWARD`,
  `CTOR_DEFAULT_FORWARD`, `OPERATOR_ALIAS`, etc. — adding `SUSPEND_FORWARD` is additive, not a new mechanism.
  Sibling backing classes to model after: `DefaultForwarderRuntimeBacking.kt`, `OperatorAliasRuntimeBacking.kt`.
- **`Scala3TypeRef.MIRROR` pattern** (`kettle-model/.../Scala3Tree.kt` companion, lines 64-95) — the exact
  template for referencing `kettle-runtime`'s types by dotted name only, zero build dependency:
  `Scala3TypeRef("dev.kettle.runtime", "CoroutineSuspended")`. Currently zero suspend-specific stubs exist.
- **ASM-based ground-truth test idiom** — `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/
  ContextParameterGroundTruthTest.kt` is the direct analog to model a new suspend ground-truth test after;
  `libs.asm.util`'s `CheckClassAdapter` already a test dependency in `kettle-tasty-emitter/build.gradle.kts`.
- **Default-argument overload synthesis** (`KotlinToScala3Mapper.kt` ~lines 1338-1450) and **value-class
  erasure** (`Scala3TypeMapping.tableStakesValueClassUnderlying`, `kettle-mapper/.../Scala3TypeMapping.kt`
  line 394) — existing machinery Phase 51's SC4 compounding scenarios must interoperate with, not reinvent.
  Known existing exclusion: value-class-mangled-host + default-arg is already refused
  (`KotlinToScala3Mapper.kt` lines ~1281-1289) — pre-existing, out of this phase's scope to lift.

### Established Patterns
- `KFunctionDecl.map` (~line 1126) is "the single shared mapping point for all three routings" (top-level
  facade, class member, object member) per its own KDoc — this phase's suspend branch integrates here.
- `isSuspend` (added Phase 49, `KotlinDecls.kt` line 182) is read by both front-ends but confirmed
  **completely unconsumed** by `kettle-mapper`/`kettle-tasty-emitter` — zero grep hits. This phase is where
  it first gets read.
- "Measured, not forced": ROADMAP SC2-SC4 all require real ASM/JVM-execution proof, not typechecking alone —
  consistent with every phase this milestone.

### Integration Points
- Return-type mapping: `erasedReturn`/`refuseAndAbortIfUnrepresentable` (~lines 1180-1183) and
  `returnType = erasedReturn ?: returnType.toScala3()` (~line 1325) — suspend's real logical return `T`
  becomes `T | CoroutineSuspended` here.
- `Scala3DefDef` construction (~lines 1323-1336) — where a new trailing-context field (mirroring
  `contextParams` but trailing) threads through.
- Pickler assembly order in `defDef()` (~lines 558-572) is currently hardcoded:
  `contextClause, contextSplitClause, receiverClause, splitClause, clause, returnType, rhs, flags,
  annotations` — the new trailing `using` clause inserts between `clause` and `returnType`.

</code_context>

<specifics>
## Specific Ideas

No specific requirements beyond the two locked decisions above (Continuation reference form, SC4 priority
weighting) — open to standard approaches for everything else. ROADMAP's own SC1-SC4 wording is already
highly prescriptive; research/planning should build directly on the codebase scout findings above rather than
re-deriving them from scratch.

</specifics>

<deferred>
## Deferred Ideas

- Extension functions (SUSPEND-03) — Phase 52
- Class/interface members (SUSPEND-04) — Phase 53
- Overloaded suspend/non-suspend pairs (SUSPEND-05) — Phase 54
- End-to-end real-fixture proof (SUSPEND-08) — Phase 55
- Full `kotlinx-coroutines` primitives, suspend-lambda-as-parameter — already out of this milestone's scope,
  not re-deferred here

</deferred>

---

*Phase: 51-suspend-abi-construction-base-mapping*
*Context gathered: 2026-09-24*
