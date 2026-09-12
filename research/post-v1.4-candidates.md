# Post-v1.4 Milestone Candidates

Forward-looking notes captured during the v1.4 run (mostly 2026-09-09). Moved here out of `PROJECT.md` so
that file stays focused on the current milestone + locked decisions. Sequencing across these threads is a
`/gsd:new-milestone` decision, made after v1.4 ships (Phase 34's real-library acceptance may surface residuals
that reshape this).

**Phase 35 update (2026-09-12):** the entire still-open v1.5 residual set above has now been read once
against real scalac 3.9.0 (the Scala 3.9.0 LTS matrix bump). **Phase 35 found 0 residual(s) that reproduce
only on Scala 3.9.0** -- every compiler-read-time/JVM-execution finding that could be measured (Wildcard,
Sorter, AppliedIntRepo) came back IDENTICAL to its prior 3.8.4 measurement with zero diagnostic-wording
drift; the emission-side findings (Lens `owner = null`, `FBOUNDED_METHOD_TYPE_PARAMETER`) are
compiler-version-insensitive by construction; `okio.ByteString`'s A1 status remains deliberately
UNMEASURED, unchanged by this phase. None of this changes v1.5's scope or sequencing. See
`.planning/research/unsupported-construct-triage.md` for the full per-bucket detail.

---

## Thread 1 — Fidelity completeness ("eliminate the gaps")

User-stated 2026-09-09 (during Phase 31): *"chciałbym w kolejnych fazach spróbować pozbyć się tych wszystkich
gapów, błędów i unsupported rzeczy"* — systematically drive down the accumulated refusals / deferred items /
unsupported constructs, not just v1.4's five findings.

**Full inventory + bucketing:** `.planning/research/unsupported-construct-triage.md`. Key takeaway — most
`UnsupportedConstruct` enum entries are already vestigial or supported; the real open set is ~12 items:

- **(A) real fixable bugs.** The `APPLIEDtpt` (tree tag 162) vs `APPLIEDtype` (semantic tag 161) confusion is
  **FIXED (v1.4 Phase 34.1, A1FIX-01/02)** — see Thread 2 for the full per-manifestation verdict list; it
  covered `Handshake`, `MediaType`, `RoutingHttpHandler`, `Wildcard` (compile half only), and
  `class X : Interface<Concrete>`. `defDef` calling `selfAwareConstructorLevelTypeParam` with `owner = null`
  (the `Lens` `owner = null` bug) is **CONFIRMED SEPARATE, unrelated, and still open** — see Thread 2b —
  as is `FBOUNDED_METHOD_TYPE_PARAMETER` (a `JvmErasure`/`RuntimeBackingSpec` descriptor-erasure mismatch,
  confirmed unrelated to TASTY tag selection; see `unsupported-construct-triage.md` for its own bucket).
  `CLASS_LEVEL_APPLIED_FBOUND` (`Sorter`) is only PARTIALLY addressed: the tag confusion that used to crash it
  is fixed, but a previously-masked cyclic-reference gap remains open (Thread 2). Plus a separate small
  robustness fix, still open: the emit loop in `DerivedJarAssembler.assembleFromModule` has no per-unit
  `try/catch`, so one throwing unit aborts the whole jar — this is *why* the Phase 30/31 findings were
  whole-jar-fatal before this phase's fix. Land the `try/catch`; it de-risks everything.
- **(B) deliberate tradeoffs, revisitable** — value-class deep cuts (`FUTURE-05`), delegated properties
  (`FIDELITY-04`), `DEFAULT_ARGUMENT` residuals, `INNER_CLASS` beyond single-level, `MULTIPLE_UPPER_BOUNDS`.
- **(C) architectural, needs a design** — `reified` (`FUTURE-01`; curated `ClassTag` helpers at best),
  general `NESTED_CLASS` companion-hosting, HKT (near-zero real demand — Arrow 2.x dropped `Kind`).
- **(D) genuinely bounded by nature** — `suspend`/coroutines (`FUTURE-03`, LOCKED), the `Raise` DSL
  (`FUTURE-02`). Honest ceiling; the realistic move is Thread 4 (`kettle-runtime` manual helpers).
- **(E) niche** — unnamed package, non-identifier names, member-name collisions. Clean diagnostic is enough.

Suggested sequencing is in the triage doc.

---

## Thread 2 — the `APPLIEDtpt`(162) vs `APPLIEDtype`(161) tag-confusion family (FIXED in v1.4 Phase 34.1)

> CORRECTION (v1.4 Phase 34.1, `A1FIX-01`/`A1FIX-02`): this thread previously tracked "the `fun <R :
> ClassTypeParam>` generics bug" (user decision 2026-09-09) as its MAIN finding, with the tag-confusion
> manifestations (`Handshake`/`Wildcard`/`MediaType`) folded in underneath as "sibling findings". Real
> investigation during Phase 34.1 established these are **two separate, unrelated bugs**, not one family.
> This thread is now re-titled and re-scoped to the tag-confusion family alone (now FIXED); the `Lens`
> `owner = null` bug (the old main finding) has its own thread below, Thread 2b, still open.

**Root cause:** real dotc reads a type-tree child in one of two ways depending on which reader is active —
`readTpt()`/`readTree()` (the SYNTACTIC reader), which has a `case APPLIEDtpt`, or `readType()` (the SEMANTIC
reader), which has a case for `APPLIEDtype` and **no case at all for 162**. Several genuinely semantic-reader
positions (an `identTpt`'s trailing type, a class-level `TYPEBOUNDS` lo/hi, an applied constructor-param upper
bound, a class's own superclass-applied parent type) nonetheless always had Kettle's pickler write tag 162
(`APPLIEDtpt`) — real dotc's semantic reader then throws `scala.MatchError: 162` reading that position back.

**The fix (34.1-02, 34.1-05):** a `semantic: Boolean = false` flag threaded through `Scala3TreePickler`'s
`typeRef`/`appliedType`/`upperBoundTree`/`andType`/`selfAwareTypeRef`/`selfAwareApplied` family, flipped
`true` at exactly the FOUR real call sites always read by dotc's semantic reader: `identTpt`'s own trailing
type, `classLevelTypeParam`'s plain `TYPEBOUNDS` lo/hi, `selfAwareCtorParamTpt`'s applied branch, and
`classParentApply` (a class's own superclass constructor-call applied type — found and fixed by 34.1-05, the
4th and final call site, needed to reach `org.http4k.routing.RoutingHttpHandler`'s real class definition). A
new `SEMANTIC_APPLIED_TYPE_TAG = 161` (`TastyFormat.APPLIEDtype()`) constant backs the flipped writes.
`upperBoundTreePicked`/`andTypePicked`/`selfAwareConstructorLevelTypeParam`/`selfAwareTpt` correctly KEEP the
default (`semantic = false`) — they write a genuine `TYPEBOUNDStpt` tree position real dotc still reads via
the syntactic `readTpt()`.

**Per-manifestation verdicts** (full rung-3 evidence: `.planning/phases/34.1-a1-tag-confusion-family-fix/
evidence/34.1-04-rung3-real-libraries-scala-3.8.4.txt`):

- **`okhttp3.Handshake`** (type-reference position, Phase 30's original finding) — **FIXED**, rung-3
  re-verified (real derive → real scalac → real JVM execution, all green).
- **`okhttp3.MediaType`** (subclass-completion path, Phase 32's finding) — **FIXED**, rung-3 re-verified; this
  also unblocked ABSTRACT-02's real-library real-scalac-SUBCLASS half, which Phase 32 could previously only
  carry via ASM measurement plus a synthetic fixture (now green for the first time against the real,
  unmodified `okhttp3.RequestBody`).
- **`org.http4k.routing.RoutingHttpHandler`** (applied-parent + superclass-applied-type positions, found
  34.1-01) — **FIXED**; this unblocked the real `bind`/`routes` DSL now used in `examples/consumer-showcase`
  (34.1-06), reversing `34-ROUTING-SPIKE.md`'s own measured `VERDICT: RED`.
- **`class X : Interface<Concrete>`** (`kettle.reach.AppliedIntRepo`, refused since v1.2 Phase 24) —
  **FIXED** (34.1-03): the construct now compiles and the located-diagnostic early-return branch is genuinely
  not taken. Real JVM execution, however, surfaces a SEPARATE, newly-exposed
  `java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'` generic-bridge boxing defect — NOT
  part of the A1 family itself, only surfaced once A1FIX-01 unblocked compilation far enough to execute the
  method. Tracked as its own new v1.5 finding below.
- **`org.http4k.core.Wildcard`** (applied-type parent, found 34.1-01/Phase 31 session) — COMPILE **FIXED**,
  hard-asserted; EXECUTION still broken with a separate, still-open bug (see "Still open, v1.5" below).
- **`okio.ByteString implements Comparable<ByteString>`** (Thread 8's own finding, companion
  overload-set-completion path) — same `identTpt` applied-parent mechanism this fix targets, so EXPECTED
  fixed by the same mechanism, but this phase did not re-measure it for real. **Unmeasured** — needs a real
  re-check against the fixed engine before Thread 8 is closed.
- **`class Sorter<T : Comparable<T>>`** / `CLASS_LEVEL_APPLIED_FBOUND` (class-level self-referencing f-bound)
  — **NOT fixed**. The original `scala.MatchError: 162` is confirmed GONE for this shape (34.1-02's
  `A1ClassLevelFBoundShapeAcceptanceTest` pin, `.planning/phases/34.1-a1-tag-confusion-family-fix/evidence/
  34.1-02-sorter-known-gap-scala-3.8.4.txt`), but the construct still fails to compile — the class-level
  bound's own self-referencing type parameter needs a `TYPEREFsymbol`+prefix writer this pickler does not
  have, a genuine completion cycle previously masked by the `MatchError: 162` crash, now surfacing as a real
  dotc `[E046] Cyclic Error` ("Cyclic reference while unpickling definition"). Tracked as its own new v1.5
  finding below.

**Still open, v1.5** (all confirmed genuinely separate from the now-fixed tag-confusion mechanism itself):

- `Wildcard`'s JVM-execution defect — real measurement (34.1-02/34.1-03) shows an
  `org.opentest4j.AssertionFailedError` on a stale-default `Object.toString()`
  (`org.http4k.core.Wildcard$@...` instead of the real Kotlin `data object` singleton's own `"Wildcard"`
  string), NOT the `IncompatibleClassChangeError` this thread originally predicted (34.1-RESEARCH.md
  Pitfall 2). Quoted verbatim in `34.1-04-rung3-real-libraries-scala-3.8.4.txt`.
- `Sorter`'s cyclic-reference gap (above) — needs a `TYPEREFsymbol`+prefix writer for self-referencing
  class-level bounds; its own ground-truth investigation.
- `AppliedIntRepo`'s `java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'` (34.1-03's own
  newly-exposed finding, above) — a generic-bridge boxing mismatch between Kettle's emitted TASTY and real
  kotlinc's bytecode for an applied-parent generic method.
- The `kotlin.Array<T>` vararg gap on `org.http4k.routing`'s `routes(vararg ...)` overloads
  (32-RESEARCH.md Open Question 1) — a genuinely separate, already-known, already-routed generic gap;
  confirmed unrelated to the A1 family by real measurement (34.1-05, 34.1-06). Routed around at the
  call-site level in `examples/consumer-showcase` (`HttpKt.routes(java.util.List<...>)`, fully qualified),
  not fixed.
- `FBOUNDED_METHOD_TYPE_PARAMETER` and the `Lens` `owner = null` bug — each confirmed a genuinely separate,
  unrelated bug; see Thread 2b immediately below and `unsupported-construct-triage.md` for
  `FBOUNDED_METHOD_TYPE_PARAMETER`'s own bucket.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** all three compiler-read-time/JVM-execution findings above
were re-measured against real scalac 3.9.0 and are IDENTICAL to their prior 3.8.4 measurement, with zero
diagnostic-wording drift: `Wildcard` still prints `org.http4k.core.Wildcard$@<hash>` (stale default
toString); `Sorter` still produces the verbatim `[E046] Cyclic Error`/"Cyclic reference while unpickling
definition"; `AppliedIntRepo` still throws `NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`. The
`kotlin.Array<T>` vararg gap was not re-measured this phase (it is routed around, not a compiler-read-time
question) but nothing in this phase's own work touches it either way. Full evidence:
`.planning/research/unsupported-construct-triage.md` §§ A8-A10 (real re-runs of
`Http4kConsumerProofTest`, `A1ClassLevelFBoundShapeAcceptanceTest`, and `ValueClassConsumerProofTest`
against real scalac 3.9.0, `:kettle-testkit:test`/`:kettle-tasty-emitter:test` default legs).

---

## Thread 2b — http4k's typed `Lens` API's `owner = null` emission bug (CONFIRMED NOT part of the A1 family; still open, v1.5)

A method or constructor type parameter whose bound references an enclosing class type parameter — e.g.
`class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }` — crashes `Scala3TreePickler.typeRef`
(`kettle-tasty-emitter`, ~`:1035`): `defDef` calls `selfAwareConstructorLevelTypeParam` with `owner = null`,
so the bound's `TYPEREF` for the class type-param has no enclosing class to qualify against. With no per-unit
`try/catch` in `DerivedJarAssembler.assembleFromModule`'s emit loop, one such member aborts the WHOLE jar.
Found in exactly 3 real `http4k-core:6.58.0.0` units (`org.http4k.lens.LensExtractor` / `LensInjector` /
`BiDiLens`).

> CORRECTION (v1.4 Phase 34.1): this bug (previously named "the `fun <R : ClassTypeParam>` generics bug" in
> this same document, user decision 2026-09-09) was previously folded into what is now Thread 2's A1
> tag-confusion family (see that thread's own correction note). Real investigation during Phase 34.1 CONFIRMS
> this bug is **NOT part of the A1 family** — it throws `IllegalArgumentException` at EMISSION time from this
> `owner = null` threading gap (`defDef` → `selfAwareConstructorLevelTypeParam` → `upperBoundTreePicked`
> hardcoding `owner = null`), never a `scala.MatchError` at UNPICKLING time (the A1 family's own distinctive
> signature). Genuinely separate root cause, genuinely separate fix. Still OPEN, still v1.5.

Distinct generics gap, NOT one of v1.4's five findings — per the "no speculative gap-hunting" rule it is not
fixed in v1.4. **Phase 31 handles it by a `kettle-mapper` `refuse`** for that member shape (jar derives with
3 documented skips). **Known downstream cost:** `examples/consumer-showcase/` now uses the real http4k
routing DSL (`bind`/`routes`, A1FIX-02, Phase 34.1) but STILL can't use http4k's typed `Lens` API
(`Query.string().required(...)`, `Body.auto()`) for this reason — http4k's core routing / `Request` /
`Response` / `Status` / `Method` model is unaffected and still demonstrable. Real fix (thread `owner` into
`defDef`'s type-param-bound pickling + the per-unit `try/catch`) is its own, separate v1.5 piece of work —
NOT part of the A1 tag-confusion family's own fix, and not scoped by A1FIX-01/02.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** N/A — this bug throws `IllegalArgumentException` at
Kettle's own EMISSION time (deriving the jar), before any scalac ever reads the output, so it cannot depend
on which Scala matrix leg is used downstream. Not separately re-tested this phase since `kettle-mapper`
(where this bug lives) is outside Phase 35's own modified-file scope; 35-06's full blanket both-legs gate
is the first time this construct's own tests run on the 3.9.0 leg.

### Historical note — how `Wildcard` and `MediaType` were originally found (both now FIXED, see Thread 2 above)

Preserved for measurement history, per this project's own convention of correcting rather than silently
rewriting: `Wildcard`'s applied-type PARENT-position crash was found while closing out DATAOBJ-02/SC3
(`Http4kConsumerProofTest`'s bare-`data object` probe, `javap`-confirmed `public final class Wildcard
implements SimpleRange<Object>` — Kotlin's `object Wildcard : SimpleRange<*>` star-projection), originally
routed to v1.5 and (at the time) folded into what this document called "Thread 1's family A" alongside the
`Lens` bug — a framing Thread 2's own correction note above now supersedes. `MediaType`'s crash was found the
same way during Phase 32 (`RequestBodyConsumerProofTest`): ANY Scala subclass of the real derived
`okhttp3.RequestBody` hit it, because `RequestBody`'s genuinely-abstract `contentType(): MediaType` forced
dotc to read `MediaType.tasty` before it even reached the "needs to be abstract" check; Phase 32
records-not-asserts it in methods 5/6, and ABSTRACT-02's real-library proof was carried instead by ASM
measurement plus a synthetic subclass. Both are now re-verified FIXED — see Thread 2's own per-manifestation
verdicts above, not this historical note, for their current status.

---

## Thread 3 — `METALS-01`: BSP/IDE visibility of derived symbols (was "the leading v1.5 candidate")

Trigger 2026-09-09: user opened `examples/consumer-showcase` in IntelliJ and the whole project highlighted
red. IJ's native sbt import (sbt-structure extractor) records the raw Maven-Central jar as the module library
and reads only the static `update` report — it never evaluates the plugin's substitution, which happens in
the downstream `config / managedClasspath` task (`KettlePlugin.scala:66`; derived jars land in
`<project>/target/kettle-derived/`).

**Refinement, user-verified same session:** **Metals already works fine** — it consumes sbt's built-in BSP
server, which computes the real classpath task and already carries the substituted TASTY-carrying derived
jars. The failure is specifically **IntelliJ's native sbt importer**. This shrinks the likely scope to:
(a) verify IJ-via-BSP import also resolves (very likely, since Metals-via-BSP does); (b) Mill BSP parity
check; (c) documentation steering IJ users to BSP import + whatever small smoothing a spike finds — NOT a
plugin rewrite. `METALS-01` has always been tagged "needs its own targeted spike"; confirm all this in the
`/gsd:new-milestone` questioning pass. Terminal `sbt compile` / `run.sh` was never affected.

---

## Thread 4 — `kettle-runtime`: manual coroutine-interop helpers (v1.5+, user-confirmed)

A new module providing MANUAL Kotlin↔Scala interop helpers for coroutine-shaped values — e.g.
`Deferred`/`Flow` → a Scala equivalent (`Future`, or similar) — invoked explicitly by the user's own code,
never automatic `suspend fun` → TASTY generation. User confirmed this does NOT reopen LOCKED `FUTURE-03`
("Coroutines/`suspend` functions — no direct Scala 3 equivalent exists; permanently out of scope") — it's a
separate additive utility library, not a TASTY-emission capability. Scope, exact conversion set, and whether
it lives in `kettle-consumer-support` or its own new module are all undecided.

### Design note — a `suspend` option to evaluate (NOT a decision; would need to revisit FUTURE-03 first)

Keyed off the kotlin-metadata `IS_SUSPEND` flag. On the JVM a `suspend fun foo(x: Int): String` is erased to
`java.lang.Object foo(int x, Continuation<? super String> $completion)` — `suspend` IS literally "one extra
trailing `Continuation<T>` parameter, return widened to `Object`", and the runtime `Object` is either the real
value or the singleton sentinel `kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED`. Kettle *could* emit the
desugared signature as `def foo(x: Int, $completion: Continuation[String]): String | KettleSuspended` — a
**Scala 3 union return type** making the sentinel convention type-visible and forcing the caller to branch,
instead of an opaque `: Any`. Wrinkles: (1) the sentinel's *type* `CoroutineSingletons` is Kotlin `internal`,
so Kettle synthesizes its own marker and `kettle-runtime` does the identity check against the public
`COROUTINE_SUSPENDED` value; (2) primitive/nullable/generic returns stay expressible as unions
(`Int | KettleSuspended`, etc.); (3) the union makes the *shape* honest but does not remove the need for a
`kettle-runtime` bridge that supplies a real `Continuation`, drives the state machine, and adapts to a Scala
`Future[T]` (the union return type does make that bridge's `match` type-check cleanly). Engine half + runtime
half. Because it IS automatic `suspend fun` → TASTY emission, adopting it means explicitly revisiting the
"manual helpers only" decision AND LOCKED FUTURE-03 with the user first.

---

## Thread 5 — codebase comment de-slop (post-fidelity, user chose "poczekam" 2026-09-09)

Its own phase / small milestone: run a "no AI slop" pass over the whole codebase — reduce comment volume and
make every remaining comment **GSD-agnostic** (drop phase-number tags like `08-06`, requirement IDs like
`VALCLASS-02`, planning-doc filenames like `16-PROTOTYPE-FINDINGS.md`). No behaviour change.

Measured 2026-09-09: ~776 lines carry GSD-leakage across 63 files; comment ratios are highest in the engine
core (`kettle-model` 51%, `kettle-compiler-plugin` 40%, `kettle-metadata-frontend` 36%, `kettle-mapper` 35%,
`kettle-tasty-emitter` 31% / 2099 lines) — exactly the modules Threads 1-2 will rewrite. The delivery layer
has far less (~350 comment lines total). **Do it LATE**, after the fidelity work stops churning the engine
core, or most of the effort is wasted. User agreed to wait. Design the `.planning/` cross-reference convention
that replaces the inline tags as part of scoping.

The `stop-slop` skill (`~/.claude/skills/stop-slop`) is a *prose* skill (AI-writing tells); useful as a
reference for comment style but its core target is documents, not per-line code comments.

---

## Thread 6 — cross-file top-level name collisions + unexposed Kotlin default-param bridge (v1.5, found Phase 33)

Two more real, measured gaps found building Phase 33 (Multi-File-Class Facade Merging) against real
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`, both deliberately left unfixed (out of Phase 33's scope,
routed by the executor + coordinator via checkpoint during `33-04-PLAN.md`'s Task 3):

**6a. Cross-facade top-level name collision** — broader than, and distinct from, MULTIFILE-01/02. MULTIFILE
is ONE logical Kotlin declaration the compiler splits into multiple JVM-specific parts sharing an explicit
`@JvmMultifileClass`/`@JvmName` (Phase 33's fix groups those correctly by `facadeClassName`). This is a
DIFFERENT shape: TWO separate, unrelated Kotlin files/facades that each independently declare a real public
top-level function/val sharing the same simple name — real Kotlin scopes each to its own file/facade with no
conflict, but Kettle emits each file-facade as its own Scala `$package` object, so referencing either
collides once dotc needs to resolve the shared name. Confirmed twice on the real jar:
- `UtcOffsetKt`/`UtcOffsetJvmKt` (two ordinary `k=2` FileFacades, `SourceFile`s `UtcOffset.kt`/
  `UtcOffsetJvm.kt`) both declare a top-level `UtcOffset(...)` factory.
- `LocalDateTimeKt`/`TimeZoneKt` both declare a real, legitimately-overloaded top-level `toLocalDateTime`.

Real dotc diagnostic (same `Toplevel definition X is defined in ... and also in ...` shape as MULTIFILE-01's
own bug, but a structurally different root cause — confirmed present in Phase 33's pre-fix evidence
(`33-03-broad-surface-scala-3.8.4.txt`) and STILL present after Phase 33's fix landed). Likely needs a real
cross-file/cross-facade name-uniqueness check or merge strategy at a different layer than
`MetadataModuleExtractor.kt`'s per-file grouping (possibly `kettle-tasty-emitter`, or a naming/namespacing
policy change) — bigger and more architecturally involved than MULTIFILE-01 was.

**6b. Kotlin's internal default-parameter bridge (`$default`/`OverloadMarker`) not exposed to Scala callers**
— functions using Kotlin's internal default-parameter overload-bridging convention (an `@PublishedApi
internal` sentinel parameter, e.g. real kotlinx-datetime's `TimeZoneKt.atStartOfDayIn`/`toInstant`/
`localDateTimeToInstant`) derive to a Scala signature requiring that internal sentinel value as a mandatory
argument — but the sentinel's own accessor is Kotlin-`internal` (name-mangled, e.g.
`OverloadMarker.getINSTANCE$kotlinx_datetime()`), so no legitimate external caller can construct it. Kettle
derives the raw internal-marked signature instead of recognizing the `$default` bridge convention and
exposing a caller-usable form (real default value, or a synthesized no-marker overload). Not previously
tracked anywhere in this project's gap-tracking; a genuinely new finding. Likely affects any Kotlin API using
default parameters compiled with the standard `-Xno-param-assertions`-style `$default`/marker ABI pattern —
possibly a wide-reaching gap once surveyed, not necessarily kotlinx-datetime-specific.

---

## Thread 7 — two `@JvmField`/companion-factory backing gaps (v1.5, found Phase 34)

Two more real, measured `http4k-core:6.58.0.0` gaps found building Phase 34's real-http4k rewrite of
`examples/consumer-showcase` — real Kettle engine bugs, compile clean but throw `NoSuchMethodError` at
runtime, both navigated around (not fixed, `src/main` frozen this phase):

**7a. `@JvmField`-hoisted static constants modeled as companion getters.** `org.http4k.core.Status`'s named
constants (`OK`/`CREATED`/`BAD_REQUEST`/`NOT_FOUND`/etc.) are `@JvmField`-hoisted PUBLIC STATIC FIELDS
declared directly on the `Status` class itself — no corresponding getter exists on `Status$Companion` for
any of them (confirmed via `javap` against both the real and Kettle-derived jars; the derivation log itself
records `Kettle: skipped kettle: org/http4k/core/Status$.OK expected org/http4k/core/Status$Companion.getOK()`).
Kettle's derived TASTY nonetheless models them as companion-object getter METHODS, so `Status.OK` etc.
compile cleanly but throw `java.lang.NoSuchMethodError` the first time a route actually executes. Routed
around via the genuinely-backed `Status.fromCode(Int)` instead.

**7b. Kotlin invoke-style companion `apply`/`create` factories not backed.** `Response(status, version)`
(Kotlin's `operator fun invoke` sugar) compiles — derived TASTY declares an `apply(status, version)` member
on the merged object — but throws `NoSuchMethodError` at runtime (no classfile backing generated; derivation
log: `Kettle: skipped kettle: org/http4k/core/Response$.invoke expected
org/http4k/core/Response$Companion.invoke(...)`). The REAL, correctly-backed companion factories
(`Response$Companion.create(Status, String)`/`create(Status)`, confirmed present via `javap`) are not
reachable under EITHER `Response.create(...)` nor `Response.Companion.create(...)` — both fail to COMPILE
("not a member of object"). Routed around via the concrete `MemoryResponse` data class's own real,
case-class-derived `apply(...)`.

Both are likely instances of the SAME broader pattern: Kettle's derivation of a Kotlin class's companion
surface doesn't always distinguish "this member has real classfile backing reachable from Scala" from "this
member exists in Kotlin metadata" — worth investigating together as one research pass rather than two
separate point-fixes. See `.planning/research/unsupported-construct-triage.md` Bucket A5 for the internal
tracking entry.

---

## Thread 8 — a FOURTH A1-family emission site: `okio.ByteString implements Comparable<ByteString>` (v1.5, found Phase 34)

A fourth real emission site in the SAME `APPLIEDtpt`/162 tag-confusion family as `okhttp3.Handshake`
(Phase 30), `org.http4k.routing.Wildcard` (Phase 31), and `okhttp3.MediaType` (Phase 32), found building
Phase 34's `examples/consumer-showcase` real-`RequestBody` proof (`34-03-PLAN.md` Task 1): real
`okio.ByteString` (a transitive dependency of `okhttp-jvm:5.5.0`) implements `Comparable<ByteString>` — an
applied-type interface in a class's own PARENT position, the exact same shape as `Wildcard`'s
`SimpleRange<*>`. Because `okio-jvm` independently carries real Kotlin metadata, `kettle-sbt-plugin`'s
classpath override derives it unconditionally alongside `okhttp-jvm` — and merely RESOLVING (never calling a
member of) any overload of the real, correctly-backed `okhttp3.RequestBody.Companion.create(...)` cluster
forces dotc to complete every candidate overload's parameter types (Scala overload resolution needs each
alternative's full parameter-type denotation to filter applicability), including the one 6-overload cluster
member typed `(MediaType, ByteString)` — crashing on the Kettle-derived `okio/ByteString.tasty` with
`scala.MatchError: 162` even though the call site never names `ByteString` and passes only a `String`/`byte[]`
argument. `RequestBodyConsumerProofTest`'s own isolated testkit harness (32-02) never measured this: it
derives ONLY the `okhttp-jvm` jar via `DerivedJarAssembler.assemble`, deliberately keeping `okio-jvm` as the
real, unmodified sibling jar on its probe classpath (`okhttpSiblingJars`) — a shape a real end-to-end
consumer build (which must derive EVERY Kotlin-metadata-carrying jar on its classpath, transitive or not)
cannot reproduce. Confirmed standalone via `scalac`/`scala` directly against the exact derived
`okhttp-jvm`/`okio-jvm` jar pair (compiles and crashes identically outside sbt).

Navigated around (not fixed — `src/main` frozen this phase) at the CONSUMER build level, not the Kettle
engine level: `examples/consumer-showcase/build.sbt` excludes `okio-jvm` from `okhttp-jvm`'s own managed Ivy
resolution and re-resolves it into a hidden `OkioReal` Ivy configuration, merged back into `unmanagedJars` —
`KettleClasspathOverride.substitute` only rewrites `externalDependencyClasspath`/`managedClasspath`, never
`unmanagedJars`, so this reproduces the exact real-`okio` shape `RequestBodyConsumerProofTest` already
relies on, without touching any Kettle module. This fourth site broadened A1's own known real emission list
to: `Handshake` (type-reference position), `Wildcard` (applied-type parent), `MediaType` (subclass-completion
path), `ByteString` (this — companion overload-set completion path, reachable WITHOUT subclassing or naming
the offending type at the call site). The `Lens*` method-type-param-bound gap is a SEPARATE, unrelated bug
(Thread 2b), never part of this emission-site list.

> CORRECTION (v1.4 Phase 34.1): the `APPLIEDtpt`-vs-`APPLIEDtype` root cause this thread names is now FIXED
> (Thread 2, A1FIX-01/02) for `Handshake`/`MediaType`/`Wildcard`'s compile half/`RoutingHttpHandler`/
> `AppliedIntRepo`. `ByteString` uses the SAME `identTpt` applied-parent mechanism, so it is EXPECTED fixed by
> the same mechanism — but Phase 34.1 did NOT re-measure it for real. This finding stays open (unmeasured)
> until a real re-check confirms it; see Thread 2's own per-manifestation verdict list for the authoritative
> current status of every A1 manifestation, this one included.

**Scala 3.9.0 reading (Phase 35, 2026-09-12):** UNMEASURED, deliberately -- unchanged by this phase.
Confirming `ByteString`'s A1 status (on ANY leg) requires deriving a real `okio-jvm` jar and probing it,
which is new fidelity-verification work outside a version-matrix bump's own scope (ROADMAP's "no
speculative gap-hunting" rule). See `.planning/research/unsupported-construct-triage.md`'s A1 section for
the same statement.

## Also still deferred (from v1.1-v1.3, not re-scoped in v1.4)

`SCALACLI-02` (true scala-cli-native wrapper), `DOCTOR-01` (uniform `kettle doctor`/`--dry-run`), publishing
`kettle-sbt-plugin`/`kettle-mill-plugin` to a public registry, EXTRACT-02's `PermittedSubclasses` (captured,
unconsumed since v1.2), the frozen nested-plain-class `val` accessor-name gap (`Owner$Nested.name()` vs
kotlinc's `getName()`, v1.2 Phase 24), and the `ExternalLauncher.launch()` stream-read-before-`waitFor` hang
(Phase-26 test-harness code).
