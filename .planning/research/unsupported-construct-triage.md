# `UnsupportedConstruct` Triage — Post-v1.4 Fidelity-Completeness Planning

**Created:** 2026-09-09 (user request, during v1.4 Phase 31 execution:
*"chciałbym przeanalizować każdy case z `dev.kettle.model.intermediate.UnsupportedConstruct` i spróbować
jednak wspierać te rzeczy"* + the broader *"pozbyć się tych wszystkich gapów, błędów i unsupported rzeczy"*).

**Status:** first-pass planning triage, NOT phase research. Each "support it" item still needs its own
`gsd-phase-researcher` pass (real ground-truth) before implementation — exactly like v1.4 Phase 31 did for
`data object`. This document is the *inventory + bucketing + rough sequencing* input for `/gsd:new-milestone`
after v1.4 ships.

**Scope note:** v1.4's six phases (30-35) are LOCKED and in flight. Nothing here changes v1.4. This feeds
v1.5+.

---

## The source of truth

`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — the `UnsupportedConstruct`
enum. Refusals mostly flow through `kettle-mapper`'s `Scala3TypeMapping.unrepresentableReason` /
`unrepresentableConstruct` (type-reference position) and scattered `refuse(...)` calls in
`KotlinToScala3Mapper` (declaration position). The enum KDoc per-entry is unusually detailed and is the
first thing each phase-researcher should read.

---

## Key finding: MOST enum entries are already vestigial or already supported

Grepping `kettle-*/src/main` for live `UnsupportedConstruct.X` refusal sites + reading
`Scala3TypeMapping` shows the enum is a *historical registry*, not a list of current gaps. Already
resolved, enum name retained for test/source compat:

| Entry | Status | Where closed |
|-------|--------|--------------|
| `KOTLIN_FUNCTION_TYPE` | **Supported** — `(A) -> B` maps to Scala `A => B` | FIDELITY-07, 2026-08-28 (`Scala3TypeMapping` comments) |
| `OPERATOR_OVERLOAD` | **Supported** — `operator fun plus`/`get`/`invoke` → Scala `+`/`apply`/`update` via an `operatorAlias` mechanism | FIDELITY-02 (`KotlinToScala3Mapper` ~:93) — only a genuine alias *collision* still refuses |
| `METHOD_TYPE_PARAMETER` | **Supported** — method-level type params representable | 08-06 (`KotlinToScala3Mapper` ~:1130) |
| `NESTED_TYPE_REFERENCE` | **Mostly supported** — `Either.Left` etc. resolve via `ownerQualified`; only a dot chain with a non-identifier segment refuses | 08-07 |
| `NESTED_CLASS` | **Partly supported** — ordinary nested-class *references* work; the 08-07 exclusion is now only for *hosting* a nested class decl on the companion. v1.4 Phase 31 opens the sealed-child sub-case | 08-07 + v1.4 Phase 31 |
| `APPLIED_GENERIC_TYPE` | **Supported** — `Box<String>` emits `APPLIEDtpt`; no live refusal site | 04-01 / 08-03 |
| `TYPE_ALIAS` | **Supported** — Kotlin `typealias` representable | v1.1 Phase 12; 2 residual refusal sites for unrepresentable-aliased-type cases |
| `CONTEXT_RECEIVER_OR_RAISE` | **Mostly supported** — `context(x: T)` params done; only the `Raise` DSL surface + unmeasured context shapes still refuse | Phase 10 / CTXREC-01; residual = FUTURE-02 |
| `DEFAULT_ARGUMENT` | **Mostly supported** — trailing + non-trailing single-drop overloads synthesized | v1.1 Phase 14; residual below |

So the actual post-v1.4 target list is **much shorter than 28 entries**.

---

## The real open set — bucketed

### Bucket A — real fixable bugs (highest value, clearest path)

These crash or mis-emit rather than cleanly refuse, OR refuse only because of a known, root-caused defect.
**They cluster into ONE family** and should likely be one milestone / a few phases:

**A1. The `APPLIEDtpt` (tree tag 162) vs `APPLIEDtype` (semantic tag 161) confusion — FIXED (v1.4 Phase 34.1, A1FIX-01).**

> CORRECTION (v1.4 Phase 34.1): this bucket previously fused two now-confirmed-UNRELATED bugs under one `+`
> in its own heading (the tag confusion, joined with the method-type-param-bound `owner = null` gap as if one
> family). Real investigation established they are separate. The tag-confusion half is now FIXED, described
> here. The `owner = null` half (the `Lens` bug) has
> its own bucket, A6, below — CONFIRMED not part of this family. The bounded-method-type-parameter erasure
> bug (previously listed as one of this bucket's own bullets) also has its own bucket, A7, below — CONFIRMED
> unrelated to TASTY tag selection.

**The actual fix:** a `semantic: Boolean` flag threaded through `Scala3TreePickler`'s `typeRef`/`appliedType`
family, flipped `true` at all four real call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`,
`selfAwareCtorParamTpt`'s applied branch, `classParentApply`). Full root-cause + fix detail:
`.planning/research/post-v1.4-candidates.md` § Thread 2.

Per-manifestation verdicts (real rung-3 evidence: `.planning/phases/34.1-a1-tag-confusion-family-fix/
evidence/34.1-04-rung3-real-libraries-scala-3.8.4.txt`):
- `okhttp3.Handshake` (Phase 30's original finding, type-reference position) — **FIXED**, rung-3 re-verified.
- `okhttp3.MediaType` (Phase 32's finding, subclass-completion path) — **FIXED**, rung-3 re-verified.
- `org.http4k.routing.RoutingHttpHandler` (new manifestation, found and fixed this phase) — **FIXED**.
- `org.http4k.core.Wildcard` (applied-type parent, Phase 31's finding) — **COMPILE FIXED / EXECUTION STILL
  BROKEN** (see bucket A8 below).
- `class X : Interface<Concrete>` (`kettle.reach.AppliedIntRepo`, refused since v1.2 Phase 24) — **FIXED**
  (compile); a separate, newly-exposed execution-time `NoSuchMethodError` surfaced (see bucket A10 below).
- `CLASS_LEVEL_APPLIED_FBOUND` (`class Sorter<T : Comparable<T>>`) — **PARTIALLY**: the `scala.MatchError:
  162` is gone, but the construct still fails with a previously-masked cyclic-reference error; the bucket
  entry for this stays OPEN under its own name (see bucket A9 below).

**A1 was the single highest-leverage item, and its tag half is now done.** One coherent piece of
`kettle-tasty-emitter` generics work (correct tag selection for applied bounds in every position) closed the
`Handshake`/`MediaType`/`RoutingHttpHandler`/`Wildcard`(compile)/`AppliedIntRepo` real-library bugs and
`CLASS_LEVEL_APPLIED_FBOUND`'s own tag-confusion half. RISK, as flagged: this touched the pickler's tag paths
and needed the full both-legs differential-equivalence gate — the REAL outcome, not just the flagged risk: a
proven-zero golden-byte-movement result (`UNEXPECTED: 0`, `.planning/phases/34.1-a1-tag-confusion-family-fix/
evidence/34.1-02-golden-movement-scala-3.8.4.txt` and `34.1-05-golden-movement-scala-3.8.4.txt`) at every
step of this fix. What remains open belongs to two now-separated buckets: threading `owner` into `defDef`'s
bound pickling (A6, the `Lens` bug) and stopping the erasure of bounded method type-params to `Object`
(A7, the bounded-method-type-parameter erasure bug) — plus `CLASS_LEVEL_APPLIED_FBOUND`'s own remaining
cyclic-reference gap (A9).

**A2. The emit loop has no per-unit `try/catch`.** `DerivedJarAssembler.assembleFromModule` step 4 — one throwing unit aborts the whole jar (this is *why* the Phase 30 `Handshake` and Phase 31 `Lens` findings were whole-jar-fatal instead of 1-unit skips). A small, high-value robustness fix independent of A1: catch per-unit, record as a skip with a located diagnostic, keep deriving. Should probably land FIRST (it de-risks everything else and turns future "sixth gap" surprises into graceful skips).

**A3. `MULTIPLE_UPPER_BOUNDS`** — `fun <T> f() where T : A, T : B` → Scala 3 `T <: A & B` (intersection type). Scala 3 represents this natively. Likely a contained `kettle-mapper` + `kettle-tasty-emitter` addition (write an `AND`/intersection bound). Medium effort, low risk, real Kotlin uses it.

**A4. Cross-facade top-level name collision — found v1.4 Phase 33.** Distinct from A1's tag-confusion family and from MULTIFILE-01/02 (which is about ONE logical Kotlin declaration split into multiple JVM-specific parts sharing an explicit `@JvmMultifileClass`/`@JvmName`, fixed in Phase 33). This is TWO separate, unrelated Kotlin files/facades that each independently declare a real public top-level function/val sharing the same simple name — real Kotlin scopes each to its own file with no conflict, but Kettle emits each file-facade as its own Scala `$package` object, so the shared name collides once dotc resolves it. Confirmed twice on real `kotlinx-datetime-jvm:0.8.0`: `UtcOffsetKt`/`UtcOffsetJvmKt` (both declare `UtcOffset(...)`); `LocalDateTimeKt`/`TimeZoneKt` (both declare `toLocalDateTime`). Same `Toplevel definition X is defined in ... and also in ...` dotc diagnostic shape as MULTIFILE-01's bug, but a structurally different root cause — confirmed still present after Phase 33's fix landed (deliberately out of that phase's `MetadataModuleExtractor.kt`-only scope). Likely needs a real cross-file/cross-facade name-uniqueness check or merge/namespacing strategy, probably touching `kettle-tasty-emitter` — bigger and more architecturally involved than MULTIFILE-01 was. See `.planning/research/post-v1.4-candidates.md` Thread 6a for full detail.

**A5. Companion-surface backing gaps — found v1.4 Phase 34.** Two related real bugs on real
`http4k-core:6.58.0.0`: `@JvmField`-hoisted static constants (`Status.OK`/etc.) derive as companion GETTER
methods with no backing (`NoSuchMethodError` at runtime, compiles clean); Kotlin invoke-style companion
factories (`Response(status, version)`) derive as an `apply(...)` member with no backing (`NoSuchMethodError`
at runtime), while the REAL, correctly-backed companion factories (`Response.create(...)`) aren't reachable
under any name Kettle exposes (fails to COMPILE). Likely one broader pattern: Kettle's companion-surface
derivation doesn't always verify a member has real classfile backing reachable from Scala before exposing
it. See `.planning/research/post-v1.4-candidates.md` Thread 7 for full detail.

**A6. http4k's typed `Lens` API's `owner = null` emission bug — CONFIRMED NOT part of A1, still OPEN, v1.5.**
A method or constructor type parameter whose bound references an enclosing class type parameter (e.g.
`class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }`) throws `IllegalArgumentException` at EMISSION
time from an `owner = null` threading gap (`defDef` → `selfAwareConstructorLevelTypeParam` →
`upperBoundTreePicked` hardcoding `owner = null`) — never a `MatchError` at UNPICKLING time, the A1 family's
own distinctive signature. Confirmed found in exactly 3 real `http4k-core:6.58.0.0` units:
`org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}`. Real fix: thread `owner` into `defDef`'s
type-param-bound pickling. Full detail: `post-v1.4-candidates.md` § Thread 2b.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** N/A — this bug fires at Kettle's own EMISSION time (deriving
the jar), never at scalac UNPICKLING time, so it cannot depend on which Scala matrix leg later reads the
output. Not separately re-tested this phase (`kettle-mapper`/emission-side code is outside Phase 35's own
modified-file scope); 35-06's full blanket both-legs gate will be the first execution of this construct's
own test suite on the 3.9.0 leg.

**A7. `FBOUNDED_METHOD_TYPE_PARAMETER` — a `JvmErasure`/`RuntimeBackingSpec` descriptor-erasure mismatch,
CONFIRMED unrelated to TASTY tag selection, still OPEN, v1.5.** `fun <T : Comparable<T>> maxOf(...)` →
`JvmErasure.descriptorOf` erases the bounded method type-param to `Object` in the module-facade forwarder,
descriptor mismatch, `RuntimeBackingSpec` skips the forwarder, consumer call fails. Root-caused in
`15-02-SUMMARY.md`. Real fix: stop erasing bounded method type-params to `Object` in forwarder descriptors.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** N/A — this is a pure bytecode-descriptor mismatch in
Kettle's own module-facade forwarder, computed once at derivation time and never re-read by scalac at all
(the consumer call fails at the JVM/linkage level, not at TASTY-unpickling time). Compiler-version-insensitive
by construction; not separately re-tested this phase for the same reason as A6.

**A8. `org.http4k.core.Wildcard`'s JVM-execution defect — still OPEN, v1.5.** Compile-time is FIXED (A1,
above); real JVM execution instead shows `org.opentest4j.AssertionFailedError` on a stale-default
`Object.toString()` (`org.http4k.core.Wildcard$@...` instead of the real Kotlin `data object` singleton's own
`"Wildcard"` string) — NOT the `IncompatibleClassChangeError` originally predicted (34.1-RESEARCH.md
Pitfall 2). Quoted verbatim in `.planning/phases/34.1-a1-tag-confusion-family-fix/evidence/
34.1-04-rung3-real-libraries-scala-3.8.4.txt`.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** IDENTICAL to 3.8.4. Real `Http4kConsumerProofTest` re-run
against real scalac 3.9.0 (`:kettle-testkit:test`, default leg) prints
`MARKER: Wildcard JVM execution -> OK: org.http4k.core.Wildcard$@453ff774` — the same stale-default-toString
shape as before, RECORDED not hard-asserted, no new divergence. See
`.planning/phases/35-scala-3-9-lts-matrix-bump/evidence/35-03-measured-3.9.0-divergences.txt`.

**A9. `class Sorter<T : Comparable<T>>`'s self-referencing class-level f-bound cyclic-reference gap — still
OPEN, v1.5.** The `scala.MatchError: 162` this shape used to hit is gone (A1's fix reaches this class-level
`TYPEBOUNDS` hi-slot correctly), but the construct still fails to compile with a genuine, previously-masked
dotc `[E046] Cyclic Error` ("Cyclic reference while unpickling definition") — needs a `TYPEREFsymbol`+prefix
writer this pickler does not have. Pinned by `A1ClassLevelFBoundShapeAcceptanceTest`
(`.planning/phases/34.1-a1-tag-confusion-family-fix/evidence/34.1-02-sorter-known-gap-scala-3.8.4.txt`).

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** IDENTICAL to 3.8.4, WORDING UNCHANGED (Pitfall 4's predicted
diagnostic-wording-drift risk did NOT materialize here). Real `A1ClassLevelFBoundShapeAcceptanceTest`
re-run against real scalac 3.9.0 (`:kettle-tasty-emitter:test`, default leg) produces the verbatim same
diagnostic:
```
-- [E046] Cyclic Error: .../UseSorter.scala:8:46
   |                               Cyclic reference involving type T
java.lang.AssertionError: assertion failed: Cyclic reference while unpickling definition at address 9 ...
```
This is this phase's substitute for ROADMAP SC5's stale `Handshake` example (Handshake itself is FIXED,
see A1 above) — the most direct still-open, compiler-read-time residual this phase could measure.

**A10. `kettle.reach.AppliedIntRepo`'s real JVM-execution `NoSuchMethodError` — still OPEN, v1.5.** Once A1's
fix unblocked compilation, real JVM execution of the same construct surfaced
`java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'` — a generic-bridge boxing mismatch
between Kettle's emitted TASTY and real kotlinc's bytecode for an applied-parent generic method, distinct
from the A1 tag-confusion mechanism itself. Found by `.planning/phases/34.1-a1-tag-confusion-family-fix/
34.1-03-SUMMARY.md`.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** IDENTICAL to 3.8.4. Real `ValueClassConsumerProofTest`
re-run against real scalac 3.9.0 (`:kettle-testkit:test`, default leg) prints
`MARKER: AppliedIntRepo JVM execution -> THREW java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`
-- the exact same generic-bridge boxing mismatch, confirming this is a real kotlinc/Kettle bytecode
compatibility issue independent of which scalac later compiled the consumer.

**okio.ByteString implements Comparable<ByteString> — a FOURTH A1-family emission site, still UNMEASURED,
v1.5.** Same `identTpt` applied-parent mechanism as `Handshake`/`Wildcard`/`MediaType`, found in Phase 34's
`examples/consumer-showcase` real-`RequestBody` proof. Phase 34.1's A1FIX-01 fixed the mechanism this bug
depends on, so `ByteString` is EXPECTED to be fixed too — but Phase 34.1 never re-measured it directly, and
neither does Phase 35: measuring it would mean deriving a real `okio-jvm` jar and probing it, which is
outside this phase's own scope (a version-matrix bump, not new fidelity verification work). Full detail:
`post-v1.4-candidates.md` § Thread 8.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** UNMEASURED, deliberately. This finding's A1 status was
already UNMEASURED before this phase (Phase 34.1 left it explicitly unconfirmed) and Phase 35 does not
change that -- re-measuring it is out of this phase's scope (a matrix bump, not speculative gap-hunting).
Whoever picks this up for v1.5 should measure it against whichever Scala leg is current at that time.

**Phase 35 found 0 residual(s) that reproduce only on Scala 3.9.0.** Every finding this phase could measure
(A8 Wildcard, A9 Sorter, A10 AppliedIntRepo, plus `kettle-tasty-emitter`'s own three planning-found sites in
`TastyGroundTruthTest.kt` and `kettle-testkit`'s `ConsumerJarProofTest`/CSPIKE-01 sites) read IDENTICAL to
their prior 3.8.4 measurement, with zero diagnostic-wording drift. The one real divergence found (the TASTY
minor-version stamp itself, 8 -> 9) is the expected, intentional consequence of the LTS matrix bump, not a
residual defect. A6/A7 are emission-side and provably compiler-version-insensitive by construction.
`okio.ByteString`'s A1 status stays deliberately UNMEASURED, unchanged by this phase.

### Bucket B — deliberate tradeoffs, revisitable (medium value, medium effort)

**B1. `VALUE_CLASS` deep cuts (`FUTURE-05`).** Today: a narrow allowlist ships (VALCLASS-01/02 — primitive/String underlying in simple positions, + the 4 unsigned primitives). Refused: non-primitive underlying, nullable position, generic position, `Any` position, value class implementing an interface, `kotlin.Result<T>`. The blocker is reproducing kotlinc's undocumented parameter-position name-mangling + the box/unbox protocol for boxed cases. Scala 3 `opaque type` is the natural target. **Hard but doable** — needs real mangling-scheme reverse-engineering (partly done in v1.1 Phase 17's `17-VALUE-CLASS-VERDICT.md`). High real-world impact (value classes are common in modern Kotlin).

**B2. `DELEGATED_PROPERTY` (`FIDELITY-04`).** `val x by lazy { ... }`, `by Delegates.observable`, `by map`. The delegate is an implementation detail; the *property accessor* is real in the compiled bytecode (`getX()`/`setX()` calling `getValue`/`setValue` on the delegate instance). Kettle should be able to emit the accessor and ignore the delegation mechanism entirely — the consumer just sees a normal `val`/`var`. **Likely low effort** once researched (the metadata carries the property; the question is whether the current refusal is conservatism or a real extraction gap).

**B3. `DEFAULT_ARGUMENT` residual (`FIDELITY-01`).** Still refused/degraded: a secondary constructor with a defaulted param; an abstract member's defaults; an extension/contextual function's defaults (these last two degrade *silently* — worth making them loud first). Contained `kettle-mapper` work.

**B4. `INNER_CLASS` beyond single-level (`INNER-01`).** Phase 13 closed single-level `inner class`. Deferred: captures outer TYPE parameters, nests >1 level, lives inside a companion/`object`. Each is a distinct sub-case; medium effort, well-scoped.

**B5. `MULTIPLE_UPPER_BOUNDS` — see A3** (listed under A because the fix is mechanical, but it's arguably a "we didn't get to it" tradeoff).

**B6. Kotlin default-parameter bridge (`$default`/internal `OverloadMarker`) not exposed — found v1.4 Phase 33.** Related to B3 (`DEFAULT_ARGUMENT` residual) but distinct: this is about functions Kettle DOES derive, where the real Kotlin signature uses the compiler's internal default-parameter overload-bridging convention (an `@PublishedApi internal` sentinel parameter, e.g. real kotlinx-datetime's `TimeZoneKt.atStartOfDayIn`/`toInstant`/`localDateTimeToInstant`). Kettle derives the raw internal-marked signature as-is instead of recognizing the `$default` bridge and exposing a caller-usable form — the sentinel's own accessor is Kotlin-`internal` (name-mangled), so no legitimate external Scala caller can construct it; the derived member is present but uncallable. Not previously tracked. Possibly wide-reaching once surveyed (any Kotlin API using default parameters compiles to this ABI pattern), not kotlinx-datetime-specific. See `.planning/research/post-v1.4-candidates.md` Thread 6b.

### Bucket C — architectural, needs a design not just effort

**C1. `REIFIED_TYPE_PARAMETER` (`FUTURE-01`).** `inline fun <reified T> ...`. The separately-compiled JVM fallback method carries no runtime type info and throws when called directly (`inline` + `reified` is a kotlinc *source-inlining* feature; a Scala caller can never trigger it). **No automatic path exists.** Realistic options: (a) skip + document (status quo); (b) emit with a `using ClassTag[T]` / `Typeable[T]` context param + a hand-written Scala reimplementation per high-value stdlib function (`filterIsInstance`, `arrayOf`, `typeOf`, ...) in `kettle-consumer-support` — curated, not general. Analyzed in this session's conversation. **Low ROI for general support; medium ROI for a curated helper set.**

**C2. `HIGHER_KINDED_TYPE`.** `F<A>` where `F` is a type parameter. Scala 3 *has* HKT (`F[_]`), so it's representable in principle. But Kotlin has no first-class HKT — the only real usage was Arrow 1.x's `Kind<F, A>` emulation, which Arrow 2.x **removed**. **Very low real-world demand.** Probably leave refused with a clean diagnostic; revisit only if a real target library needs it.

**C3. `SEALED_HIERARCHY_NOT_EMITTABLE` (`SEALED-01`).** This is a *cascade* category — a sealed hierarchy is refused whole if any child is unemittable. It shrinks automatically as other buckets close (v1.4 Phase 31 already removes the nested-`data object`-child cause). Not a standalone target; track it as a metric that should trend to zero.

**C4. `NESTED_CLASS` (general, hosting a static nested decl on the companion).** Phase 31 opens the sealed-child sub-case with a tight scope. The general case (any nested class → companion-hosted) is a real capability, medium-high effort (naming, `Outer.Nested` references, generic outers). Worth it — nested types are extremely common in real Kotlin APIs.

### Bucket D — genuinely bounded by nature (be honest about the ceiling)

**D1. `SUSPEND_FUNCTION` (`FUTURE-03`) — LOCKED, permanently out of scope for *automatic* support.** No direct Scala 3 equivalent exists. This session's analysis: on the JVM a `suspend fun` desugars to `fun(..., Continuation<T>): Any` returning either the value or the `COROUTINE_SUSPENDED` sentinel. Kettle *could* emit that desugared signature (with a Scala 3 union return `T | KettleSuspended` to make the sentinel convention type-visible), but calling it correctly still needs a `kettle-runtime` bridge helper (supply a real `Continuation`, drive the state machine, adapt to `Future[T]`). Adopting even the desugared-signature emission means revisiting FUTURE-03 with the user first. **The realistic deliverable is `kettle-runtime` MANUAL interop helpers**, tracked separately in PROJECT.md.

**D2. `CONTEXT_RECEIVER_OR_RAISE` residual (`FUTURE-02`) — the `Raise` DSL.** Arrow's `Raise<E>` context is a coroutine-adjacent control-flow construct (`raise`/`bind` do non-local returns via exceptions/continuations). Partly bounded by the same reasons as D1. Needs its own design pass; some of it may be representable as an ordinary context param once measured.

### Bucket E — niche, low priority (clean diagnostic is probably enough)

- `UNNAMED_PACKAGE` — declaration in the default package. Scala 3 can't easily reference default-package types anyway. Rare in published libraries.
- `NON_IDENTIFIER_NAME` — `` `weird name` `` backtick identifiers. Scala 3 has backtick names too, so *representable*, but rare and low-value.
- `MEMBER_NAME_COLLISION` — a member colliding with a Kettle-synthesized member. Case-by-case; usually the right answer is a better synthesized-member naming scheme, not "support the collision".
- `OTHER` — the catch-all; no action.

---

## Suggested sequencing (for `/gsd:new-milestone` to refine)

**A1's own tag-confusion half already shipped in v1.4 Phase 34.1** (A1FIX-01/02) — it is no longer future work.
What remains for v1.5, in the same high-leverage space, is the split-out set below:

1. **A6 (the `Lens` `owner = null` bug) + A7 (`FBOUNDED_METHOD_TYPE_PARAMETER`)** — the two genuinely separate
   pieces A1 used to conflate; still highest leverage in this space, still needs the full both-legs
   differential-equivalence gate (the same pickler/erasure paths A1FIX-01 already proved can be touched with
   `UNEXPECTED: 0` golden-byte movement).
2. **A9 (`Sorter`'s cyclic-reference gap) + A8 (`Wildcard`'s JVM-execution defect) + A10
   (`AppliedIntRepo`'s `NoSuchMethodError`)** — three newer, smaller, independent findings surfaced only once
   A1FIX-01 unblocked far enough to reach them; each is its own contained investigation.
3. **A2 (per-unit `try/catch` in the emit loop)** — small, de-risks everything, turns future surprises into
   skips. Could even be a fast first phase of whatever milestone comes next.
4. **A3 (`MULTIPLE_UPPER_BOUNDS`) + B2 (`DELEGATED_PROPERTY`) + B3 (`DEFAULT_ARGUMENT` residual)** — contained, low-risk, batch them.
5. **C4 (general `NESTED_CLASS` hosting) + B4 (`INNER_CLASS` beyond single-level)** — real capability work, medium effort.
6. **B1 (`VALUE_CLASS` deep cuts)** — hard, high impact, its own milestone.
7. **C1 (`reified` curated helpers)** + **D1 (`kettle-runtime` for `suspend`)** — the `kettle-consumer-support` / `kettle-runtime` helper-library thread, can run in parallel with the above.
8. **C2 (HKT), D2 (`Raise`), E (niche)** — only if a concrete target library forces the issue.

`SEALED_HIERARCHY_NOT_EMITTABLE` is a derived metric — watch it trend to zero as the above land.

Interleaving with the other two recorded post-v1.4 threads (`METALS-01` BSP/IDE visibility;
`kettle-runtime`) is a `/gsd:new-milestone` sequencing decision — see PROJECT.md.

---

## Cross-references

- `kettle-model/src/main/.../UnsupportedFeature.kt` — the enum + per-entry KDoc (read first, per entry).
- `kettle-mapper/src/main/.../Scala3TypeMapping.kt` — `unrepresentableReason` / `unrepresentableConstruct`.
- `.planning/milestones/v1.1-*` — `15-02-SUMMARY.md`, `16-PROTOTYPE-FINDINGS.md`, `17-VALUE-CLASS-VERDICT.md`
  (the BOUNDS + value-class root-cause work).
- `.planning/PROJECT.md` — "Post-v1.4 strategic direction" + the `fun <R : ClassTypeParam>` v1.5-candidate note
  + the `suspend`/`Continuation` design note + `METALS-01` / `kettle-runtime` threads.
- v1.4 `.planning/phases/30-*/30-GATE-EVIDENCE.md` §7 and `31-*/31-RESEARCH.md` — the original `Handshake`/
  `Wildcard` findings that were once folded into family A1's own framing; A1's own tag-confusion half is now
  FIXED (v1.4 Phase 34.1) — see bucket A1 and `post-v1.4-candidates.md` § Thread 2 for the current, corrected
  status of every manifestation. The `Lens` `owner = null` bug and `FBOUNDED_METHOD_TYPE_PARAMETER` do NOT
  belong to family A1 — see buckets A6/A7.
