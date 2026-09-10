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

**A1. The `APPLIEDtpt` (tree tag 162) vs `APPLIEDtype` (semantic tag 161) confusion + method-type-param-bound `owner = null`.** This single root-cause family underlies:
- `CLASS_LEVEL_APPLIED_FBOUND` (BOUNDS-02 residual) — `class Sorter<T : Comparable<T>>` → `scala.MatchError: 162` in a real consumer's unpickler. `classLevelTypeParam`'s bound-writing path writes tag 162 where scalac's class-level `TYPEBOUNDS` hi-slot expects 161. Root-caused in `16-PROTOTYPE-FINDINGS.md`. **General to ANY applied class-level upper bound**, not just f-bounds — blocks a large fraction of real generic Kotlin.
- `FBOUNDED_METHOD_TYPE_PARAMETER` (BOUNDS-02 residual) — `fun <T : Comparable<T>> maxOf(...)` → `JvmErasure.descriptorOf` erases the bounded method type-param to `Object` in the module-facade forwarder, descriptor mismatch, `RuntimeBackingSpec` skips the forwarder, consumer call fails. Root-caused in `15-02-SUMMARY.md`.
- **The `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError`** found in v1.4 Phase 30 (routed forward) — same tag family, in a type-reference position.
- **The `fun <R : ClassTypeParam>` crash** found in v1.4 Phase 31 (`org.http4k.lens.LensExtractor`/`LensInjector`/`BiDiLens`) — `defDef` calls `selfAwareConstructorLevelTypeParam` with `owner = null`, so a method type-param bound that references the enclosing class type-param has no enclosing class to qualify against → `IllegalArgumentException` at `Scala3TreePickler.typeRef:~1035`. v1.4 Phase 31 only *refuses* it; the real fix (thread `owner`, + a per-unit `try/catch` in `DerivedJarAssembler.assembleFromModule`'s emit loop) is here.
- **A NEW manifestation found in v1.4 Phase 31** (same session, `Http4kConsumerProofTest`'s `Wildcard` probe): the 162-vs-161 tag confusion also occurs at a class's *PARENT-type position*, not just a type-parameter bound. Real `org.http4k.routing.Wildcard` (`javap`-confirmed: `public final class Wildcard implements SimpleRange<Object>`, from Kotlin's `object Wildcard : SimpleRange<*>` star-projection) crashes real scalac with `scala.MatchError: 162` reading `Wildcard`'s own definition — `SimpleRange<T>`'s own bound is ordinary/non-applied, so this is genuinely a different emission site than `CLASS_LEVEL_APPLIED_FBOUND`'s type-parameter-bound case, same tag bug. Kettle refused nothing here — it emitted a genuinely malformed tag; the crash is recorded-not-asserted in `Http4kConsumerProofTest`, routed to v1.5 (not fixed in Phase 31 — out of that plan's authorized `kettle-mapper`-only scope). This confirms A1's "General to ANY applied class-level upper bound" framing was still too narrow — it's general to *any applied-type position at class-definition scope*, parents included, not just type-parameter bounds.
- **A THIRD manifestation found in v1.4 Phase 32** (`RequestBodyConsumerProofTest`): `okhttp3.MediaType` crashes real scalac with `scala.MatchError: 162` (`APPLIEDtpt`) on read. ANY Scala subclass of the real derived `okhttp3.RequestBody` fails here — `RequestBody`'s genuinely-abstract `contentType(): MediaType` forces dotc to read `MediaType.tasty` first. Another previously-unmeasured A1 emission site; engine byte-identical to Phases 30/31, unambiguously pre-existing. Recorded-not-asserted in Phase 32 (methods 5/6 pin it exactly); ABSTRACT-02's real-library proof carried by ASM measurement + a synthetic subclass instead. So A1's known real emission sites: `Handshake` (type-ref position), `Wildcard` (applied-type parent), `Lens*` (method type-param bound → enclosing class param), `MediaType` — one v1.5 fix family.

**A1 is the single highest-leverage item.** One coherent piece of `kettle-tasty-emitter` generics work (correct tag selection for applied bounds in every position; thread `owner` into `defDef` bound pickling; stop erasing bounded method type-params to `Object` in forwarder descriptors) plausibly closes 2 enum entries + 2 real-library bugs + unblocks a lot of generic Kotlin. Needs its own research pass to confirm the pieces are as connected as they look. RISK: touches the pickler's tag/erasure paths — golden-byte movement, needs the full both-legs differential-equivalence gate (v1.2 Phase 24 precedent).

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

1. **A2 (per-unit `try/catch` in the emit loop)** — small, de-risks everything, turns future surprises into skips. Could even be a fast first phase of whatever milestone comes next.
2. **A1 (the `APPLIEDtpt`/162 + `owner=null` generics family)** — highest leverage; closes `CLASS_LEVEL_APPLIED_FBOUND` + `FBOUNDED_METHOD_TYPE_PARAMETER` + the Phase 30 `Handshake` + the Phase 31 `Lens` findings. Its own milestone or a big multi-phase chunk. Full both-legs differential gate.
3. **A3 (`MULTIPLE_UPPER_BOUNDS`) + B2 (`DELEGATED_PROPERTY`) + B3 (`DEFAULT_ARGUMENT` residual)** — contained, low-risk, batch them.
4. **C4 (general `NESTED_CLASS` hosting) + B4 (`INNER_CLASS` beyond single-level)** — real capability work, medium effort.
5. **B1 (`VALUE_CLASS` deep cuts)** — hard, high impact, its own milestone.
6. **C1 (`reified` curated helpers)** + **D1 (`kettle-runtime` for `suspend`)** — the `kettle-consumer-support` / `kettle-runtime` helper-library thread, can run in parallel with the above.
7. **C2 (HKT), D2 (`Raise`), E (niche)** — only if a concrete target library forces the issue.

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
- v1.4 `.planning/phases/30-*/30-GATE-EVIDENCE.md` §7 and `31-*/31-RESEARCH.md` — the two new findings that
  belong to family A1.
