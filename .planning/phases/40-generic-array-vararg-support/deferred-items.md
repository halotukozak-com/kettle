# Deferred Items -- Phase 40 (Generic-Array Vararg Support)

Residual, carried-forward findings logged per this project's own deviation-tracking convention rather than
silently absorbed into or expanded past this phase's own scope.

## The `routes`-overload Seq-descriptor collision leaves `T*` syntax unable to LINK (VARARG-01-owned)

**Found during:** plan 40-06's own Step 0 measurement (Task 1), against the REAL, unmodified
`http4k-core:6.58.0.0` jar -- the first time plan 40-05's overload-collision fallback was exercised against
a real-world trigger rather than a synthetic fixture.

**Issue:** real http4k's `org.http4k.routing.HttpKt` declares two same-named, same-return-typed vararg
overloads -- `routes(RoutingHttpHandler...)` (`([Lorg/http4k/routing/RoutingHttpHandler;)L...;`) and
`routes(Pair<Method, HttpHandler>...)` (`([Lkotlin/Pair;)L...;`) -- that both Seq-shape to the IDENTICAL
facade descriptor `(Lscala/collection/immutable/Seq;)Lorg/http4k/routing/RoutingHttpHandler;`. Plan 40-05's
`RuntimeBackingSpec.resolveVarargDescriptorCollisions` correctly detects this and reverts BOTH forwarders on
the derived `org/http4k/routing/Http$package$` module facade back to their real array descriptors (a
located diagnostic surfaces through `d.skipped`). What plan 40-05 did NOT anticipate: plan 40-04's mapper
marks each Kotlin `vararg` parameter `isVararg = true` from the SOURCE shape alone, entirely independent of
the emitter's LATER, downstream collision decision -- so the pickler still emits `scala.<repeated>[T]` in
TASTY for BOTH overloads regardless of the revert. A Scala 3 consumer's `T*` call therefore still COMPILES
(dotc trusts the `.tasty` signature, never the real classfile) and erases the call site to
`Lscala/collection/immutable/Seq;` exactly as `VERDICT: C` (40-01) measured -- but the facade's own REAL
bytecode `routes` method is array-shaped (the collision revert), so real JVM execution throws
`NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler org.http4k.routing.Http$package$.routes
(scala.collection.immutable.Seq)'`. Measured identically for both the `RoutingHttpHandler` and `Pair`
overloads, on both Scala 3 matrix legs. Full evidence:
`evidence/40-06-sc1-routes-vararg-scala-*.txt`, `evidence/40-06-sc2-routes-pair-vararg-scala-*.txt`.

**Why not fixed here:** plan 40-06's own scope is to MEASURE SC1/SC2 against real http4k, not to design a
new disambiguation mechanism -- a genuinely different, larger fix (the TASTY pickler would need to either
(a) learn about the collision BEFORE pickling, so it never marks a colliding overload `isVararg` in the
first place -- but the mapper does not have emission-time visibility into sibling overloads' facade
descriptors -- or (b) both overloads would need a real, distinct JVM name via `@targetName`-style
disambiguation, so they never collide once Seq-shaped). Either direction is a real architectural change
(Rule 4), not an auto-fixable bug/missing-functionality/blocking-issue (Rules 1-3) within this plan's own
task scope.

**Suggested follow-up (not actioned):** `@targetName`-based JVM-name disambiguation of same-erasure
repeated-parameter overloads -- give each collision-losing overload a distinct real JVM name at emission
time (mirroring the alternate-`@JvmName`-member mechanism COMPANION-02/38-04 already built), so a Scala
consumer can still reach BOTH overloads via `T*` syntax, just under two different real method names, or
investigate coordinating the collision decision earlier (mapper-time, not emitter-time) so a colliding
vararg parameter never pickles as `<repeated>[T]` in the first place and instead falls back to the
already-representable plain `Array[T]` shape (compiles, explicit-array-argument only, no `T*` sugar, but
LINKS). Route to a future v1.5/v2 phase; no requirement ID currently names it (VARARG-01's own PARTIAL
verdict, rendered by plan 40-06, is the tracking anchor until then).

## The `kettle.dataObjectEvidence.dir` stale-property hazard (pre-existing, first logged 37-03) -- worked
## around, not fixed, for this plan's own two new tests

**Found during:** plan 40-06's own Task 1, first test run -- `Http4kConsumerProofTest`'s own
`DataObjectEvidence.record(...)` calls (used by all of this file's PRE-EXISTING tests) write into
`.planning/phases/31-data-object-derivation/evidence/` (an ARCHIVED v1.4 path, gitignored, confirmed via
`git check-ignore`), not this phase's own `.planning/phases/40-generic-array-vararg-support/evidence/` --
the exact hazard `deferred-items.md` files for phases 37/38/39 already logged and left unfixed.

**Issue:** `kettle-testkit/build.gradle.kts`'s `tasks.test` still wires `kettle.dataObjectEvidence.dir` to
the pre-archival phase-31 path, unchanged since v1.4's own milestone archival moved that phase directory.

**Why not fixed here (for the shared property itself):** `Http4kConsumerProofTest`'s ~10 PRE-EXISTING tests
all call `DataObjectEvidence.record(...)`; repointing the shared Gradle property would silently move ALL of
their evidence output too -- out of scope for a two-test addition, and risks an unreviewed side effect this
plan's own frozen boundary does not cover.

**What WAS done:** this plan's own two new tests (`a Scala 3 consumer calls real http4k routes with real
Scala varargs syntax`, `... over Method-to-handler pairs ...`) use `VarargEvidence.record(...)` instead --
plan 40-05's own SEPARATE recorder, already correctly wired (via `kettle.varargEvidence.dir`) to THIS
phase's own `evidence/` directory. Both new tests' evidence lands at the plan-mandated path
(`evidence/40-06-sc1-routes-vararg-scala-*.txt`, `evidence/40-06-sc2-routes-pair-vararg-scala-*.txt`);
`DataObjectEvidence` itself is untouched, so every pre-existing test's evidence path is unaffected.

**Suggested follow-up (not actioned):** still open -- a future plan could point every one of these
`*Evidence.dir` Gradle properties at a build-output path copied into the committed `evidence/` directory
only by an explicit, deliberate step (per prior phases' own repeated recommendation).

## Fully type-parameter-erased generic varargs (`fun <T> f(vararg items: T)`)

**Found during:** 40-CONTEXT.md's own planning-stage scope lock, reconfirmed unchanged at this phase's close.

**Issue:** a Kotlin `vararg` parameter whose element type is itself an unbound generic type parameter (not a
concrete type or a Kotlin-source-resolvable applied type like `kotlin.Array<T>` with `T` fixed at the call
site) is out of this phase's own scope entirely -- VARARG-01's own literal wording names only
`kotlin.Array<T>` against http4k's two concrete `routes(...)` overloads.

**Why not fixed here:** 40-CONTEXT.md's own locked scope decision, made before any plan in this phase
executed -- not a shortfall discovered mid-phase.

**Suggested follow-up (not actioned):** no requirement ID; route to v2 / a future milestone if a real
consumer library surfaces this shape.

## JVM-primitive-element varargs (`fun sum(vararg xs: Int)`, whose array is `[I`)

**Found during:** plan 40-04's own Task 3 (mapper marking), confirmed still refused at this phase's close
(`grep -n "primitive-element vararg" kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`).

**Issue:** `KotlinToScala3Mapper.mapFunction` explicitly refuses a vararg whose mapped element is a
JVM-primitive (`kotlin.IntArray`, `kotlin.DoubleArray`, etc.) -- plan 40-05's forwarder adapter rebuilds the
trailing array via `ANEWARRAY`, which can only construct REFERENCE-type arrays, never a primitive array.

**Why not fixed here:** plan 40-04's own explicit, plan-time decision (named in its own `<behavior>` bullets)
-- a primitive-array vararg needs a structurally different bridge (e.g. `NEWARRAY` with the correct
primitive-type operand, plus per-primitive unboxing from the Seq's boxed elements), not a variant of the
reference-array bridge this phase built. No ROADMAP success criterion needs it (http4k's own two SC1/SC2
targets are both reference-element).

**Suggested follow-up (not actioned):** no requirement ID; route to v2 / a future milestone.

## Vararg forwarding on a CASE-CLASS runtime backing

**Found during:** plan 40-05's own Task 2, confirmed still skipped at this phase's close (`grep -n -i vararg
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt`).

**Issue:** `CaseClassRuntimeBacking` explicitly skips any vararg forwarder with a located reason
(`"kettle: $module.${forwarder.name} has a repeated (vararg) parameter; ..."`) -- the Seq-to-array bridge
this phase built targets `ModuleFacadeRuntimeBacking` only.

**Why not fixed here:** plan 40-05's own explicit, plan-time decision -- no ROADMAP success criterion
requires a case-class constructor or member function with a vararg parameter (http4k's own `routes(...)` is
a top-level/module-facade function). A case-class vararg would need its own forwarder-body wiring, unmeasured
here.

**Suggested follow-up (not actioned):** no requirement ID; route to v2 / a future milestone if a real
consumer library surfaces this shape.

## Constructor vararg parameters

**Found during:** plan 40-04's own Task 3, confirmed still untouched at this phase's close (the two
primary-constructor-parameter `Scala3Param(name, type.toScala3())` construction sites in `mapClassDef`/
`mapEnumClass` carry no `isVararg` threading, unlike the ordinary-function-parameter site).

**Issue:** a Kotlin primary constructor with a trailing `vararg` parameter is legal Kotlin but was never
measured or wired through this phase's mapper/pickler/forwarder chain.

**Why not fixed here:** plan 40-04's own explicit, plan-time decision -- unmeasured, and no ROADMAP success
criterion needs it.

**Suggested follow-up (not actioned):** no requirement ID; route to v2 / a future milestone.

## Vararg on a reduced-arity `$default` overload / operator alias

**Found during:** plan 40-05's own planning stage, reconfirmed unchanged at this phase's close.

**Issue:** DEFAULTBRIDGE-01's (Phase 39) `LOAD_LEADING_PARAM`-style receiver threading and this phase's own
vararg Seq->Array bridge were never exercised TOGETHER -- a function that is BOTH a reduced-arity
`$default`/`OverloadMarker` bridge target AND carries a trailing vararg parameter is unmeasured.

**Why not fixed here:** plan 40-05's own explicit, plan-time decision -- no real consumer library shape
measured this phase combines both mechanisms on one function; out of VARARG-01's own literal scope.

**Suggested follow-up (not actioned):** no requirement ID; route to v2 / a future milestone if a real
consumer library surfaces this shape.

## `ACC_VARARGS` is deliberately never set by Kettle's own emitted forwarders

**Found during:** spike Arm D (plan 40-01), reconfirmed unchanged at this phase's close (`grep -rn
"ACC_VARARGS" kettle-tasty-emitter/src/main` is empty).

**Issue:** a future reader might expect Kettle's own module-facade forwarder to carry the `ACC_VARARGS`
access flag on its emitted classfile, mirroring kotlinc's own convention for a real vararg method.

**Why not "fixed" (i.e. why this is not a gap at all):** spike Arm D MEASURED that adding `ACC_VARARGS` to
Kettle's own forwarder classfile makes ZERO difference to dotc's own call-site erasure decision (byte-identical
`NoSuchMethodError` with or without the flag) -- dotc's `T*` erasure is driven entirely by the TASTY-declared
repeated-parameter type, never by any bytecode-level flag on the callee's own real classfile. Setting it would
also be semantically WRONG on the facade's own real method, whose last parameter is a `Seq`, not an array.

**Suggested follow-up:** none needed -- recorded here so a future maintainer does not "fix" this absence
under a mistaken assumption that it is load-bearing.

## Recurrence check: the stale `kettle.*Evidence.dir` Gradle-property regeneration hazard (STATE.md carried-forward item 5)

**Found during:** this closing plan's own Task 1 (40-07), checking whether the hazard 39-04 found recurred
this phase.

**Result:** it did NOT recur this phase. `git status --porcelain --ignored -- .planning/milestones
.planning/phases` shows no stray regenerated evidence directory under any archived phase path at this
plan's own execution point. The ONE untracked file present in the working tree at this session's start
(`.planning/phases/39-default-parameter-bridge-exposure/39-VERIFICATION.md`) is unrelated to this hazard and
unrelated to this phase -- left untouched, out of this plan's own scope.

**Why still logged:** the underlying root cause (`kettle.dataObjectEvidence.dir`/`kettle.companionEvidence.dir`
-class Gradle properties still pointing at pre-archival paths) is unchanged and unfixed -- this phase's own
two new tests worked around it via `VarargEvidence` (see the dedicated entry above), the same mitigation
strategy 37/38/39 each used. The underlying hazard itself remains open for a future plan.

---

This file is COMPLETE as of Phase 40's close (plan 40-07, 2026-09-16). Nine entries above are carried
forward, named, and routed to their respective future phases/milestones; none are fixed by Phase 40. The
first entry (the `routes`-overload Seq-descriptor collision) is VARARG-01's own PARTIAL verdict's tracking
anchor -- see `40-GATE-EVIDENCE.md`'s "Bookkeeping call" section for why VARARG-01 stays Pending rather than
ticked. No further entries are expected to be added to this file -- a future phase that discovers a NEW
deferred item should create its own `deferred-items.md` under its own phase directory, per this project's
own per-phase-scoped convention.
