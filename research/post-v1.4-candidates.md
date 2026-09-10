# Post-v1.4 Milestone Candidates

Forward-looking notes captured during the v1.4 run (mostly 2026-09-09). Moved here out of `PROJECT.md` so
that file stays focused on the current milestone + locked decisions. Sequencing across these threads is a
`/gsd:new-milestone` decision, made after v1.4 ships (Phase 34's real-library acceptance may surface residuals
that reshape this).

---

## Thread 1 — Fidelity completeness ("eliminate the gaps")

User-stated 2026-09-09 (during Phase 31): *"chciałbym w kolejnych fazach spróbować pozbyć się tych wszystkich
gapów, błędów i unsupported rzeczy"* — systematically drive down the accumulated refusals / deferred items /
unsupported constructs, not just v1.4's five findings.

**Full inventory + bucketing:** `.planning/research/unsupported-construct-triage.md`. Key takeaway — most
`UnsupportedConstruct` enum entries are already vestigial or supported; the real open set is ~12 items:

- **(A) real fixable bugs** — highest leverage. They cluster into ONE family: the `APPLIEDtpt` (tree tag 162)
  vs `APPLIEDtype` (semantic tag 161) confusion + `defDef` calling `selfAwareConstructorLevelTypeParam` with
  `owner = null`. This one root-cause family underlies `CLASS_LEVEL_APPLIED_FBOUND`,
  `FBOUNDED_METHOD_TYPE_PARAMETER`, the Phase 30 `okhttp3/Handshake` `MatchError: 162`, AND the Phase 31
  `fun <R : ClassTypeParam>` crash (see Thread 2). Plus a separate small robustness fix: the emit loop in
  `DerivedJarAssembler.assembleFromModule` has no per-unit `try/catch`, so one throwing unit aborts the whole
  jar — this is *why* the Phase 30/31 findings were whole-jar-fatal. Land the `try/catch` first; it
  de-risks everything.
- **(B) deliberate tradeoffs, revisitable** — value-class deep cuts (`FUTURE-05`), delegated properties
  (`FIDELITY-04`), `DEFAULT_ARGUMENT` residuals, `INNER_CLASS` beyond single-level, `MULTIPLE_UPPER_BOUNDS`.
- **(C) architectural, needs a design** — `reified` (`FUTURE-01`; curated `ClassTag` helpers at best),
  general `NESTED_CLASS` companion-hosting, HKT (near-zero real demand — Arrow 2.x dropped `Kind`).
- **(D) genuinely bounded by nature** — `suspend`/coroutines (`FUTURE-03`, LOCKED), the `Raise` DSL
  (`FUTURE-02`). Honest ceiling; the realistic move is Thread 4 (`kettle-runtime` manual helpers).
- **(E) niche** — unnamed package, non-identifier names, member-name collisions. Clean diagnostic is enough.

Suggested sequencing is in the triage doc.

---

## Thread 2 — the `fun <R : ClassTypeParam>` generics bug (v1.5, user decision 2026-09-09)

A method or constructor type parameter whose bound references an enclosing class type parameter — e.g.
`class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }` — crashes `Scala3TreePickler.typeRef`
(`kettle-tasty-emitter`, ~`:1035`): `defDef` calls `selfAwareConstructorLevelTypeParam` with `owner = null`,
so the bound's `TYPEREF` for the class type-param has no enclosing class to qualify against. With no per-unit
`try/catch` in `DerivedJarAssembler.assembleFromModule`'s emit loop, one such member aborts the WHOLE jar.
Found in exactly 3 real `http4k-core:6.58.0.0` units (`org.http4k.lens.LensExtractor` / `LensInjector` /
`BiDiLens`).

Distinct generics gap, NOT one of v1.4's five findings — per the "no speculative gap-hunting" rule it is not
fixed in v1.4. **Phase 31 handles it by a `kettle-mapper` `refuse`** for that member shape (jar derives with
3 documented skips). **Known downstream cost:** Phase 34's real-http4k `examples/consumer-showcase/` demo
can't use http4k's typed `Lens` API (`Query.string().required(...)`, `Body.auto()`) — http4k's core routing /
`Request` / `Response` / `Status` / `Method` model is unaffected and still demonstrable. Real fix (thread
`owner` into `defDef`'s type-param-bound pickling + the per-unit `try/catch`) belongs with Thread 1's
family A.

### A sibling finding, same session — `Wildcard`'s applied-type PARENT position (v1.5, same decision)

While closing out DATAOBJ-02/SC3, `Http4kConsumerProofTest`'s bare-`data object` probe (`org.http4k.routing.Wildcard`,
`javap`-confirmed `public final class Wildcard implements SimpleRange<Object>` — Kotlin's `object Wildcard :
SimpleRange<*>` star-projection) hit real scalac crashing with `scala.MatchError: 162` reading `Wildcard`'s
own definition. `SimpleRange<T>`'s own bound is ordinary (non-applied), so this is the SAME 162-vs-161 tag
family as `CLASS_LEVEL_APPLIED_FBOUND`, but at a previously-unmeasured emission site: an applied-type
INTERFACE in a class's PARENT position, not a type-parameter bound. Same handling as Thread 2's main finding:
refused nothing, Kettle emitted a genuinely malformed tag; the crash is recorded-not-asserted in
`Http4kConsumerProofTest` (Phase 31 keeps `BodyMode.Memory`/`.Stream` as the hard-required SC3 proof, per
ROADMAP's own literal wording), routed to v1.5, folded into Thread 1's family A — it broadens A1's own framing
from "any applied class-level upper BOUND" to "any applied-type position at class-definition scope, parents
included." See `.planning/research/unsupported-construct-triage.md` § A1 for the updated framing.

**Third manifestation, found in v1.4 Phase 32** (`RequestBodyConsumerProofTest`, same session): `okhttp3.MediaType`
crashes real scalac with `scala.MatchError: 162` (`APPLIEDtpt`) on read — ANY Scala subclass of the real derived
`okhttp3.RequestBody` fails here, because `RequestBody`'s genuinely-abstract `contentType(): MediaType` forces
dotc to read `MediaType.tasty` before it even reaches the "needs to be abstract" check. `okhttp3.MediaType` is
another previously-unmeasured emission site in the SAME 162-vs-161 A1 family (engine byte-identical to what
Phases 30/31 shipped — unambiguously pre-existing, just never probed). Same handling as `Wildcard`: NOT a
sixth v1.4 gap, routed to v1.5; Phase 32 records-not-asserts it in `RequestBodyConsumerProofTest` methods 5/6
(they PASS by pinning the failure to *exactly* this blocker, with no `kotlin.type.*` / ByteArray conflation),
and ABSTRACT-02's real-library proof is instead carried by method 1's ASM measurement of the real jar's flags
plus `RequestBodyFixtureTest`'s synthetic-`RequestBody`-shaped subclass (no MediaType in its closure). `Handshake`
stayed absent from `RequestBody`'s reachable closure, as 32-CONTEXT.md predicted. So A1's known real emission
sites are now: `Handshake` (type-reference position), `Wildcard` (applied-type parent), `Lens*` (method
type-param bound referencing enclosing class param), `MediaType` (this) — one coherent fix family for v1.5.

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
relies on, without touching any Kettle module. A real engine-level fix belongs with Thread 1's family A (the
same `APPLIEDtpt`-vs-`APPLIEDtype` root cause); this fourth site broadens A1's own known real emission list
to: `Handshake` (type-reference position), `Wildcard` (applied-type parent), `Lens*` (method type-param bound
referencing enclosing class param), `MediaType` (subclass-completion path), `ByteString` (this — companion
overload-set completion path, reachable WITHOUT subclassing or naming the offending type at the call site).

## Also still deferred (from v1.1-v1.3, not re-scoped in v1.4)

`SCALACLI-02` (true scala-cli-native wrapper), `DOCTOR-01` (uniform `kettle doctor`/`--dry-run`), publishing
`kettle-sbt-plugin`/`kettle-mill-plugin` to a public registry, EXTRACT-02's `PermittedSubclasses` (captured,
unconsumed since v1.2), the frozen nested-plain-class `val` accessor-name gap (`Owner$Nested.name()` vs
kotlinc's `getName()`, v1.2 Phase 24), and the `ExternalLauncher.launch()` stream-read-before-`waitFor` hang
(Phase-26 test-harness code).
