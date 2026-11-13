# Post-v0.17 Repo Audit

**Date:** 2026-10-27
**Scope:** Read-only, 3-pass audit per `kettle-gsd-phase-workflow`'s "Post-milestone audit" pattern, run at
the user's explicit request immediately after v0.17 shipped (not gated on a major-version trigger). Audited
against the real on-disk state, including the in-flight `MetadataTypeMapper` → `MetadataTypeMapperImpl`
interface/impl split that was uncommitted at audit time (one real compile error found and fixed as part of
getting the tree to a buildable baseline before auditing — see Appendix).

---

## Pass 1 — Cleanup and refactor candidates

1. **`KotlinToScala3Mapper.kt` — 2504 lines, one class, 30 members.**
   `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`. Decomposition by cohesive
   group (line ranges as of this audit):
   - `mergeCrossFileToplevelCollisions` (170-387) + `relocateCompanionNamedFactories` (387-503) →
     `CrossFileMerge.kt`
   - `innerRefusalReason`/`promoteOuterTypeParams`/`withCompanionHandle`/`mapTopLevelClass`/
     `mapEnumClass`/`mapDataClassCompanion`/`mapValueClassCompanion`/`nestedCaseCompanion`/`mapClassDef`/
     `sealedChildMappingFailureReason`/`mapObjectDef` (611-1637, ~1000 lines) → `ClassMapping.kt`
   - `resolveOperatorAliasCollisions`/`resolveDefaultOverloadCollisions`/`defaultOverloadDroppedIndexSets`
     (1598-1701) → `OverloadCollisions.kt`
   - `KFunctionDecl.map` (1782-2302) — **520 lines in one function**, the single worst offender; needs
     internal decomposition before (or independent of) file-splitting → candidate own file
     `FunctionMapping.kt`
   - `KPropertyDecl.map`/`KTypeParam.map`/variance+bound helpers (2302-2459) →
     `PropertyAndTypeParamMapping.kt`
   - `refuse`/`refuseAndAbort`/`refuseAndAbortIfUnrepresentable` (2459-2504) → shared `Refusals.kt` or kept
     as a trait
   Comment density checked (~700/2504 lines, ~28%) — already disciplined, no WHAT-not-WHY slop found; this
   file needs structural splitting only, not a comment pass.

2. **`RuntimeBackingSpec.kt` — 2459 lines, the repo's largest file, three unrelated jobs in one file.**
   `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`. Structure:
   lines 1-160 imports/docs (note: imports its own companion's members via fully-qualified
   `RuntimeBackingSpec.Companion.X`, lines 4-15 — harmless but odd, low-value cleanup); 107-160 two enums;
   161-589 the data class + ~11 nested data classes (vocabulary only); 591-2459 one giant `companion object`
   doing three distinct jobs:
   - spec derivation: `allFor` (612-1078, **466 lines**), `standaloneNestedModuleSpecsFor`/
     `plainAccessorsSpec`/`nestedSpecsFor`/`resolveVarargDescriptorCollisions` (1092-1277)
   - forwarder building: `facadeForwarders` (1277-1661, 384 lines) + `buildDefaultForwarder`/
     `buildOperatorAlias`/`buildValueClassMemberBridge` (x2)/`buildDirectBoxBridge`/
     `classMemberSuspendForwarder`/`buildCtorDefaultForwarder` (1661-1939)
   - text-format serialization: `render` (2000-2166, 166 lines), `parse` (2166-2459, 293 lines)
   Split candidate: keep `RuntimeBackingSpec.kt` as the data-class vocabulary only; move derivation to
   `RuntimeBackingSpecDerivation.kt`, forwarder-building to `RuntimeBackingForwarderBuilders.kt`,
   render/parse to `RuntimeBackingSidecarCodec.kt` — check for overlap with the existing, much smaller
   `RuntimeBackingSidecarFormat.kt` (219 lines) before naming, it may already own part of this job.

3. **Other oversized files** (flagged by size alone, not individually read for decomposition shape — behind
   #1/#2 in priority): `Scala3TreePickler.kt` (1651 lines), `ModuleFacadeRuntimeBacking.kt` (980),
   `Scala3Tree.kt` (865, kettle-model), `IrModuleExtractor.kt` (736), `CaseClassRuntimeBacking.kt` (626).

4. **`ClassVisitor` anonymous-subclass boilerplate — RESOLVED 2026-10-27.** The read-only subset (every
   site that only visits fields/methods/permitted-subclasses to collect facts, never a `ClassWriter`
   patching pass) is now consolidated behind one shared `internal fun readDeclaredMembers(reader,
   onField, onMethod, onPermittedSubclass)` in `ClassMemberTable.kt`. Migrated: `ClassMemberTable.read`,
   `CaseClassRuntimeBacking.readHostShape`/`readRootShape`, `ModuleFacadeRuntimeBacking.readHostShape`/
   `declaresInstanceField`/`resolveSuperInit`/`getterSourcedSuperInit` (both scans), `ClassFileEditor
   .declaredMembersOf`/`addPermittedSubclass`, `CompanionFieldRuntimeBacking.readFields`,
   `EnumRuntimeBacking.readEntryFieldNames`, `InlineBodyTransplantRuntimeBacking.isPublicMember`,
   `ValueClassErasureBridgeRuntimeBacking.methodAccessFlags`, `DirectBoxBridgeRuntimeBacking
   .readStaticMembers`/`isPublicTarget`/`isAbstractMember`, `OperatorAliasRuntimeBacking.readStaticMembers`,
   `DefaultForwarderRuntimeBacking.readStaticMembers`, `CtorDefaultForwarderRuntimeBacking
   .readInstanceInitDescriptors`, `SuspendRuntimeBacking.readMembers` — 19 call sites across 11 files. The
   prior "deliberate duplicate, not a visibility widening" KDoc rationale no longer applies: the shared
   walker lives in the SAME file/visibility tier (`internal`) every caller already sits in, so there was no
   widening to avoid. Full suite re-run green (751/751, `kettle-tasty-emitter:test`) after the sweep.
   Patch/`ClassWriter` sites (the OTHER sub-shape, e.g. `ClassFileEditor.augment`/`stripMethods`/
   `widenToPublic`) were deliberately left untouched — different concern, not read-only.

5. **Gradle citation slop — already RESOLVED, zero remaining in live scripts.** A grep for `Phase N` /
   `NN-RESEARCH` / `ABC-NN`-shaped citations across every `*.gradle.kts`/`*.gradle` (excluding `.planning/`)
   returns zero matches. The only hits are inside archived `.planning/milestones/v0.7-phases/.../harness/
   *.init.gradle.kts` measurement-harness scripts — correctly out of scope per this project's own
   citation-cleanup convention. **No action needed.**

6. **Gradle probe-configuration boilerplate — real, low-risk extraction opportunity.**
   `kettle-testkit/build.gradle.kts` (lines 879-968, and more at 303, 388, 489, 494): the exact 3-line body
   `{ isCanBeResolved = true; isCanBeConsumed = false }` is repeated verbatim in ~17 separate
   `configurations.create("xProbe")` calls. A tiny factory helper
   (`fun NamedDomainObjectContainer<Configuration>.resolvableProbe(name: String) = create(name) {
   isCanBeResolved = true; isCanBeConsumed = false }`) collapses each 4-line block to 1, with zero
   configuration-cache risk (pure configuration-time API, no captured closures). Does **not** touch the
   separate "wire into tasks.test" 3-line-per-probe pattern the `kettle-gradle-build-hygiene` skill already
   documents as necessary (that part must stay per-probe to keep captured `val`s cache-safe) — this finding
   is scoped to the configuration-creation boilerplate only.

7. **"verify/emitBody pair" structural pattern** — RESOLVED 2026-10-27, not actionable.
   Read the actual `verify()` bodies across `CompanionFieldRuntimeBacking.kt`,
   `OperatorAliasRuntimeBacking.kt`, `DefaultForwarderRuntimeBacking.kt`, and
   `CtorDefaultForwarderRuntimeBacking.kt` (the 4 files the recurring KDoc cross-reference points at,
   out of 6 total with both a `verify` and `emitBody`-related member: also `DirectBoxBridgeRuntimeBacking.kt`
   and `SuspendRuntimeBacking.kt`). Unlike the ASM read-back idiom (#4, identical boilerplate everywhere),
   each `verify()` body genuinely differs: different field/method key to look up (`fieldName` vs.
   `realMethodName` vs. `$default`-suffixed descriptor vs. a ctor descriptor), different `assume`/`abort`
   diagnostic messages, different downstream `when` branches specific to that backing's own bytecode shape.
   This is a deliberate architectural *convention* (same "verify the host, then emit" two-step discipline
   applied per backing-kind) with no shared logic to extract, not accidental duplication. No code change
   needed.

8. **`kettle-runtime` module audited — source is clean; its build script duplicates `kettle-coroutines-runtime`'s
   derivation task verbatim.** `kettle-runtime/src/main/scala/dev/kettle/runtime/` is 5 files, 92 lines total
   (`CoroutineSuspended.scala`, `FutureContinuation.scala`, `conversions.scala`, `extractors.scala`,
   `suspend.scala`) — read in full. No duplication, no dead code, comment density already disciplined
   (terse "why", no WHAT-slop). One apparent dead-code candidate was checked and ruled out: `conversions.scala`'s
   three `implicit def`s (`kotlinUnitToScala`/`scalaUnitToKotlin`/`scalaUnitValueToKotlin`) have zero explicit
   call sites anywhere in the repo outside their own `ConversionsTest.scala`, but they're genuine production
   machinery — Scala inserts them automatically at any consumer call site needing to bridge `kotlin.Unit.type`
   across a `T | CoroutineSuspended`-shaped union (`suspend.scala`'s `R <: AnyRef` inference depends on them
   being in implicit scope); an unused-code grep alone would have been a false positive here.
   The real finding is in `kettle-runtime/build.gradle.kts` vs. `kettle-coroutines-runtime/build.gradle.kts`:
   the `kettleConsumerTool` configuration block (attributes for resolving `:kettle-consumer`'s runtime jar,
   ~15 lines) and the entire `abstract class DeriveKettleJar` task type (the `ConsumerMain`-invoking
   `ExecOperations.javaexec` wrapper, ~45 lines) are byte-for-byte identical between the two files — confirmed
   with `diff`, zero output. Same shape as the already-fixed `resolvableProbe` finding (#6 below): a
   buildSrc extraction (`KettleGradleHelpers.kt` already hosts `detachedJarProbe`/`resolvableProbe`/
   `registerPurityGate` for exactly this kind of cross-module Gradle boilerplate) would collapse ~60 duplicated
   lines to one shared definition. Not yet acted on — flagged for the same batch-cleanup treatment as #6.

**Not investigated** (too close to in-flight work to safely judge without risking duplicate/conflicting
suggestions): `MetadataTypeMapperImpl.kt` (485 lines) and `MetadataClassExtractor.kt`'s diff, both part of
the in-progress interface/impl split.

---

## Pass 2 — Bugs and non-working things

All confirmed current on disk (`docs/FEATURE_PARITY.md`'s "Known gaps and limitations", `.planning/
PROJECT.md`'s "### Active" section) at audit time; none overlap v0.17's own closed scope.

**Genuine Kettle-side bugs (unfixed, confirmed by a named test/fixture):**
1. A `Nothing`-typed **class or interface member** (not package-facade) has no forwarder —
   `NoSuchMethodError` calling e.g. Arrow's `Raise.raise` interface member directly. **INVESTIGATED
   2026-10-27, root cause isolated, NOT fixed — bigger than a single-sitting change, left for its own
   scoped plan.** Measured directly: Kettle's own derived `Raise.class` stub (ASM-written classfile,
   inspected via `javap` on a cached derivation) already carries the EXACT real host descriptor —
   `public abstract java.lang.Void raise(Error);` — byte-identical to real `arrow-core-jvm`'s own
   compiled interface. The classfile is not the problem. The TASTY signature Kettle emits for the SAME
   method declares the Scala-native type `Nothing`, which real dotc unconditionally erases to
   `scala.runtime.Nothing$` at every call site that reads this TASTY back — producing an
   `invokeinterface raise(Ljava/lang/Object;)Lscala/runtime/Nothing$;` call site that matches NO real
   method on ANY actual `Raise` implementation (every one of them, Kettle's own stub included, is
   `)Ljava/lang/Void;`). So the TASTY and the classfile for the exact same method physically disagree on
   this one position — the same shape as the already-fixed package-facade case (`ERASURE-02`), but
   with no forwarder layer available to bridge it: `raise` is abstract, so there is no Kettle-controlled
   method *body* to patch the way `ModuleFacadeRuntimeBacking.castNothingArg`/`castNothingReturn` patches
   a facade forwarder's body.
   The override DIRECTION (a Scala subclass implementing `Raise` with a `Nothing`-typed override) is very
   likely unaffected already — `Nothing` is Scala's bottom type, a subtype of `java.lang.Void` like every
   other reference type, so dotc's ordinary covariant-return bridge generation should synthesize the
   right Void-returning bridge automatically for a real subclass override, with zero Kettle involvement.
   NOT independently re-measured with a real `scalac` compile in this pass — flagged as the first thing
   to confirm before planning a fix, since the whole fix shape depends on whether this direction is
   really already fine.
   The one coherent fix shape found: type `Raise.raise`'s TASTY return as `java.lang.Void` instead of
   Scala `Nothing` specifically for a class/interface member position (leaving the already-working
   package-facade/forwarder case as `Nothing`, since that one IS bridged). This fixes the direct call
   site but gives up `Nothing`'s "flows into any expected type" ergonomics at exactly this call shape —
   `val x: Int = someRaise.raise(err)` would stop typechecking, since `java.lang.Void` is not a subtype
   of `Int`. That tradeoff needs a real decision (and a real `scalac` measurement of the override
   direction) before implementation, not a mechanical patch — scoping it as its own small plan is the
   right next step, not folding it into a bigger milestone unexamined.
2. A companion handle's own static type exposes **none** of the companion's members
   (`Json.Default.configuration` fails to typecheck without an explicit cast) — affects every relocated
   companion, not just `Json.Default`. Test: `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`.
3. A value-class-mangled or vararg top-level factory relocated onto a companion **loses runtime backing**:
   4/8 `JsonPrimitive` factories silently skipped; http4k-core's `PriorityList` vararg factory silently
   skipped too (two `kettle-tasty-emitter` host-resolution defects both key off emitted name `apply` instead
   of the real Kotlin name). **Not exercised by any committed test** — a real gap in test coverage too.
4. A delegated primitive-bound generic `var` setter throws `NoSuchMethodError` (getter box-flag leaks into
   setter's unboxed descriptor). Test: `InterfaceDelegationMetadataPathAcceptanceTest.kt`.
5. A `Nothing?` Kotlin parameter types as Scala `Nothing` not `Null` — only reflectively reachable, no
   direct `null` pass-through.
6. **Unmeasured** (same bug family as #4, not confirmed): a directly-declared (non-delegated) override of a
   primitive-bound generic return on a classfile-less built-in supertype likely hits the same boxed-
   descriptor blind spot, never tested.

**Disclosed-not-fixed, lower severity / narrower:**
7. `html`/FIDELITY-01's harder two-curried-list shape (explicit arg + braced block, e.g.
   `h.body(null) { ... }`) stays unfixed by design — needs a genuine multi-clause `Scala3DefDef`/pickler
   change (v0.17 Phase 106 deliberately narrowed).
8. v0.17's own audit tech-debt, confirmed still real and unaddressed: no test exercises a declaration that is
   both Phase 106's trailing-block overload shape AND participates in Phase 105's cross-file merge.
9. Phase 106's declared-first collision precedence fix broke `KoinCoreRealLibraryConsumerProofTest` as a
   disclosed non-defective test failure — deferred to "a future narrow test-maintenance plan" per
   `106-VALIDATION.md`, not yet filed as its own tracked item anywhere else.
10. `ResultKt.flatMap` genuinely runtime-backed but not independently callable — blocked by a Scala
    3/Dotty cross-file toplevel-name collision (Arrow `Either.kt`/`Result.kt` both declaring `flatMap`).
11. Exposed-core's class-level F-bound shape (`AbstractQuery<T: AbstractQuery<T>>`'s `withDistinct$default`)
    still erases to `Object` — explicitly disclosed by v0.17 Phase 103 as a DIFFERENT, unfixed shape from the
    method-level bound it did fix.
12. `kotlin.time.Instant`'s mangled operator members (backtick `` `plus-LRDsOJo` ``) throw
    `NoSuchMethodError` at JVM link time — confirmed a `scalac` backend hyphen-re-encoding limitation on a
    real underived stdlib classfile, NOT a Kettle gap.

**Permanent boundaries (not actionable, for completeness):**
13. jackson-module-kotlin's entire reified-generics family (19 overloads) — permanent
    `REIFIED_TYPE_PARAMETER` boundary.
14. koin-core's 7 reified call sites — same boundary; `Module.single`/`Module.factory` registration has no
    non-reified public twin at all, meaning any real registration DSL usage must be compiled by real
    kotlinc, never derived — a harder limit than most reified cases (no workaround exists).
15. Exposed-core: `ForUpdateOption` sealed hierarchy unemittable nested children; several `NESTED_CLASS`-
    refused declarations (`TableEngine`, `Dual`, `CharsetOption`, etc.) with no other live carrier;
    delegated-property DSL (`var name by Users.name`) excluded by explicit locked scope.
16. `kotlin.CharSequence`/`kotlin.Function1` remain a separate, still-open dropped-supertype-classifier
    residual (both axes) — the seven-name fix doesn't cover these two.
17. sbt/Mill Arrow validation tests blocked by a pre-existing, unrelated `kotlin-stdlib-2.4.0.jar`
    byte-identity mismatch (Gradle-resolved vs. live Maven Central fetch) — confirmed pre-existing, real
    delivery mechanism works regardless.
18. Stale sbt-plugin derived-jar cache can mask an already-landed fix (keyed on constant
    `0.1.0-SNAPSHOT` during dev) — maintenance hazard, not a defect.
19. `kettle-sbt-plugin/build.sbt`'s `kettleVersion` literal must be hand-synced with root Gradle version —
    no automated single source of truth.

---

## Pass 3 — Parity ideas surfaced by v0.17's own work

1. **Sweep for more libraries hitting Phase 103's exact method-level bounded-receiver/parameter shape.**
   The fix reached exposed-core/koin-core/kotlin-logging as an *unplanned* bonus, not a deliberate sweep. A
   deliberate sweep of other popular builder-style Kotlin APIs (the kotlinx-html DSL shape is common) could
   find more free wins the same way.
2. **Fix the class-level F-bound residual Phase 103 explicitly disclosed-but-left** (Pass 2 item #11) — a
   precisely-named, already-root-cause-adjacent gap (`buildDefaultForwarder` doesn't thread a bound carried
   by the *enclosing class's* own type parameter, only method-level bounds). Natural next fix given Phase
   103 just fixed the sibling method-level case.
3. **Re-measure Phase 104's star-projection residuals against real libraries.** The 37-suite sweep found
   *zero new* skip/diagnostic changes — meaning no currently-tested real library hits the still-dropped
   cases (invariant star, `out` with a real upper bound, any `kotlin`/`kotlin.*` target type). Worth a
   deliberate search for a real library that DOES hit one of these — the negative result only proves "not
   exercised by existing tests," not "doesn't exist in the wild."
4. **Sweep more libraries for Phase 105's cross-file property/function name-split shape.** Reached
   ktor-client-core's `SSE` and kotlinx-serialization-core's `EmptySerializersModule` as measured bonuses —
   kotlinx-html itself had zero instances. A targeted sweep of other libraries already in the test fixture
   pool (Arrow, http4k, koin-core, moshi-kotlin) could find more real-world hits.
5. **File Phase 106's koin-core test-maintenance item** (Pass 2 item #9) as its own tracked follow-up rather
   than leaving it only as a line in `106-VALIDATION.md` — it's a real, currently-non-green test needing an
   update, not merely a disclosed residual.
6. **Prove Phase 107's `HttpClient` engine-factory overload on a real JVM**, not just compile-time — no real
   engine implementation ships with ktor-client-core itself, so no real-JVM run was possible at Phase 107
   close. Adding `ktor-client-cio` or `ktor-client-okhttp` (a real engine) as a probe dependency would let
   this go from compile-time-only to a full rung-3 proof, closing the one remaining asterisk on an
   otherwise-confirmed-non-defect finding.
7. **The genuinely harder two-curried-list shape** (Pass 2 item #7) is the natural "next fidelity
   milestone" candidate if the user wants to keep pushing kotlinx-html fidelity further — explicitly scoped
   out of v0.17 as needing a real multi-clause `Scala3DefDef`/pickler model change, a materially bigger
   engine change than anything in v0.17.

8. **TO RESEARCH — Scala 3 context functions as an alternative representation for `T.() -> R` receiver-style
   lambda parameters** (surfaced 2026-10-27, not yet measured, candidate for whatever milestone eventually
   tackles item #7 above). Instead of (or alongside) a literal multi-clause curried shape, represent a
   Kotlin receiver-lambda parameter as a Scala 3 context function type (`HTML ?=> R`) rather than a plain
   `Function1`. This alone does not reproduce Kotlin's implicit-`this` ergonomics — Scala's `given`/`using`
   resolution injects a contextual VALUE into scope, it does not make that value's own members callable
   unqualified. Closing that gap would additionally require Kettle to emit, for every function whose
   receiver type matches an in-scope context parameter, a parallel top-level `using`-based forwarder (e.g.
   `def body(using h: HTML)(classes: String?)(block: BODY ?=> Unit): Unit = h.body(classes)(block)`) so
   that a bare, unqualified `body(null) { ... }` resolves inside an `html { ... }` block. Promising structural
   fit: kotlinx-html's own real Kotlin source is already written as top-level extension functions on
   `HTML`/`BODY`/etc. (not instance methods), which is exactly the shape a `using`-forwarder needs to mirror
   — this isn't inventing a new source shape, just a new EMITTED Scala-side shape. Compatibility note:
   writing an explicit named lambda (`{ h => h.body(...) }`) against a context-function-typed parameter
   still compiles and still binds `h` as an ordinary name in Scala 3, so this would be additive (bare-name
   DSL style becomes possible) rather than breaking the already-working explicit-receiver call shape. Open
   questions before this becomes a real plan: (a) does nested scoping (body's own `BODY` context value
   correctly shadowing/stacking under `html`'s `HTML` one) hold for kotlinx-html's real nesting depth without
   collision; (b) how many existing default-argument-overload/trailing-block mechanisms (Phase 106) would
   need to cooperate with a context-function-typed last parameter instead of a plain one; (c) real measured
   compile of a hand-written target Scala shape against the real `kotlinx-html-jvm:0.12.0` jar, not just a
   synthetic fixture, before estimating blast radius. Needs a dedicated research spike, not a planning
   assumption, per this project's standing measurement-first discipline.

---

## Appendix: baseline fix applied before auditing

The in-flight `MetadataTypeMapper` → `MetadataTypeMapperImpl` interface/impl split
(`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/`) left one real compile error on disk:
`MetadataModuleExtractor.kt` still imported `expandsToPlatformClass` as a top-level function
(`import dev.kettle.metadata.MetadataTypeMapper.expandsToPlatformClass`), but it had become an instance
member of the new `MetadataTypeConversions` interface, no longer statically importable. Fixed by removing
the dead import and routing the one real call site (`localAliasesOf`'s nested `registerAliasesOf`) through
the function's own existing `throwaway: MetadataTypeMapperImpl` instance via `with(throwaway) { ... }`. This
is a mechanical fix to get the tree to a buildable baseline, not itself an audit finding.
