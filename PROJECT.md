# Kettle

## What This Is

Kettle generates TASTY — Scala 3's typed AST serialization format — from Kotlin JVM libraries, via THREE
architecturally distinct paths: (1) a **Kotlin compiler plugin** with full compiler/IR access, for libraries
built with Kettle in their own build (shipped v1.0/v1.1); (2) a **consumer-side extraction front-end** that
reads an already-published, plain Kotlin `.class`+`@Metadata` jar with NO cooperation from the library author
and NO Kettle step in that jar's own build, delivered as a Gradle artifact-transform pre-step, not a scalac
plugin (shipped v1.2); and (3) a still-deferred **Scala 2 → TASTY** path. As of v1.2, the compiler-plugin path
covers case classes, sealed hierarchies, extension functions, enums, generics-with-variance, top-level
defs/properties, `Mirror`-based `derives` derivation, context parameters, default argument values,
`typealias`, interface delegation, inner classes, `@JvmInline value class`/unsigned primitives, and
named-argument/operator/nullable/delegated-property/visibility fidelity; the consumer-side path reconstructs
the same `kettle-model` IR from ASM+`@Metadata` alone and reuses the unchanged `kettle-mapper`/
`kettle-tasty-emitter` cores, layering the v1.1 fidelity surface on additively as reach allows. Both paths are
proven against a real-world library (Arrow) and end-to-end, real-scalac-compiled and real-JVM-executed on
both the Scala 3 LTS and latest matrix legs. As of v1.3, the consumer-side path's "one config line, no
manual step" delivery experience is no longer Gradle-only: a shared `kettle-consumer-support` module backs
new `kettle-sbt-plugin` and `kettle-mill-plugin` delivery layers with the same automatic-substitution bar,
and scala-cli users get an honest, proven redirect (`scala-cli export --sbt`/`--mill`, then apply the
corresponding plugin) instead of a false promise of native integration. **v1.5** closed five real,
still-open engine gaps found while building `examples/consumer-showcase/` against real, unmodified Kotlin
libraries during v1.4, plus one urgently-inserted supertype fix — per-unit derivation robustness, Lens/
F-bound erasure, companion-object field/method backing, a default-parameter bridge, generic-array varargs,
and a module-facade supertype bug — then rewrote `examples/consumer-showcase` against the real API for
each, closing three end-to-end and honestly disclosing two still-blocked by real, out-of-scope engine
defects rather than forcing them. **v1.7** added a fourth architecturally distinct capability layered onto
the existing three generation paths: a real Scala 3 facade for any plain Kotlin `suspend fun`, matching the
compiled JVM's real CPS-transformed calling convention (`Continuation[T]` as a trailing `using` parameter,
`T | COROUTINE_SUSPENDED` return), plus a new `kettle-runtime` bridge module so Scala code can actually
invoke the derived facade — covering top-level/member functions, extension functions, class/interface
members (including interface default methods and open/override dispatch), and overloaded suspend/non-suspend
name pairs, proven end-to-end against a purpose-built fixture on both Scala 3 matrix legs. **v2.0** worked
through the entire "Deferred to v2" backlog accumulated across v1.1-v1.7 — generics/bounds residuals, the
value-class deep-cut, unsigned-arithmetic semantics, small mapper/consumer-path gaps, tooling-ergonomics
spikes, and the milestone's largest item, full `kotlinx-coroutines` primitive support (`kettle-coroutines-runtime`,
a new Scala-only module exposing real `Job`/`CoroutineScope`/`Deferred`/`Dispatchers`/`Flow`, a reverse CPS
bridge for `launch`/`async`, real `Flow`/`FlowCollector` collection and construction, and real
parent-cancels-child cancellation) — 20/24 requirements Validated, the remaining 4 blocked by an external
Maven Central rate-limit condition (engineering complete) and one genuinely open, deliberately-deferred scope
decision, not engine defects. **v2.1** reversed the standing "JVM-only" Out-of-Scope decision for Kotlin
Multiplatform constructs, scoped to the JVM `actual` target only: real measured `kotlinc` compiles (not
reasoned from docs) found `expect`/`actual` fully resolves away before either Kettle front-end observes it,
so this was overwhelmingly a validation milestone — one flagged gap (an `actual fun`'s expect-only default
value) measured FALSE (kotlinc's own `FunctionDefaultParametersActualizer` already backfills it), one was
real and fixed (an `actual typealias` to a generic platform class now preserves its own name,
`kettle-metadata-frontend`'s new `abbreviatedType` handling), and a real-library sweep across five published
KMP libraries found and fixed one masked general gap (dotted `X.common.kt` source-file facade names) with
zero `expect`/`actual`-specific defects. **v2.2** replaced the single pinned, overridable-but-only-ever-
single-valued `kettleKotlinVersion` with a genuine, three-real-Kotlin-line test matrix (`1.9.25`/`2.0.21`/
current `2.4.x`) crossed with the existing Scala 3 LTS/latest dimension — after a mid-milestone,
user-identified architecture correction separated "which `kotlinc` compiled the Kotlin **input** being
derived" (the real matrix question) from "which Kotlin Gradle Plugin version builds Kettle's own tool"
(irrelevant — Kettle's own modules always build with Kettle's own current/latest pin). A ground-truth spike
found the compiler-plugin path's own in-process kctfork differential suite genuinely NO-GO on both older
lines (a classpath/stdlib-metadata-ceiling problem), and the user chose to attempt a full fix rather than
quietly drop those legs — the fix succeeded on the first real attempt. The consumer-path's version-skew
mechanism was extended to all three lines via real out-of-process `kotlinc` invocations across all seven
major construct categories, and the finalized CI wiring ships with a designed-in Maven Central 429
mitigation and a live-enforced (CI-drift-guarded) `docs/COMPATIBILITY.md`. **v2.3** closed the one real, bounded
`kotlin-reflect` gap a dedicated feasibility spike found: `KFunctionN` (a Kotlin-compiler-only fictitious
source-level marker, no physical `.class` file for any arity) now collapses to the real, arity-less
`kotlin.reflect.KFunction<R>` via one general regex rule mirroring the existing `isKotlinFunctionType`
mechanism, fixed independently on both the compiler-plugin and consumer-metadata-frontend generation paths
(the latter an unplanned, mid-phase discovery — the same bug shape existed a second time, unanticipated by
the original research); permanent acceptance tests now confirm both the already-working
`KPropertyN`/`KMutablePropertyN`/`KClass`/`KCallable` fallthrough and the measured `kotlin-reflect.jar`
presence/absence boundary (rich introspection surface vs. `KotlinReflectionNotSupportedError`) as durable
regression tests, replacing the research's own deleted throwaway proofs; and `docs/USAGE.md`/
`docs/FEATURE_PARITY.md` now state the real per-operation boundary instead of a blanket "separate and
heavier mechanism" framing. **v2.4** closed 3 real, already-diagnosed engine bugs in the shared
runtime-backing mechanism that neither prior milestone had given an owning phase: `org.http4k.lens.Path.of(...)`'s
companion-factory construction, `json(WsMessage.Companion)`'s any-candidate-forces-completion crash, and
Arrow's `MemoizedDeepRecursiveFunction` package-facade overload-matching limit — each independently
root-caused and fixed with zero shared cause between them, closing out tech debt first surfaced by v1.4/
v1.5's http4k work and v1.3's Arrow/sbt-delivery validation. **v2.5** closed 8 of a corrected, re-verified
16-requirement candidate list of deferred fidelity gaps (the other 8 turned out already shipped, an
upstream-blocked non-defect, or not an engine gap at all) across value-class position/member/property/
ctor-param reach, bounded vararg element erasure, `Nothing`→`Void` host-descriptor erasure, arbitrary-subset
default-argument omission, and Arrow's `Raise` DSL plus its `kotlin.Result`-direct-position call sites —
each phase independently root-caused against real Arrow (`arrow-core-jvm:2.2.3`), with a final fresh,
cache-cleared re-derivation confirming the real Arrow skip list is EMPTY (all 8 pre-milestone skip entries
gone) and 22/22 `ArrowConsumerProofTest` methods passing together. **v2.6** swept 10 real, published,
popular Kotlin/JVM libraries beyond Arrow/http4k (8 genuinely new, 2 deliberate re-confirmations) through
the full derive → real-`scalac`-compile → real-JVM-execution bar, landing 2 FULL PASS, 7 honest PARTIAL,
and 1 BLOCKED verdict — none rounded up — and precisely disclosed 12 real engine gaps this measurement
found along the way (several flagged as likely general risks, not one-off library quirks) in
`docs/FEATURE_PARITY.md`, per an explicit, user-confirmed scope override deferring every fix to a dedicated
future milestone rather than chasing them inline mid-sweep. A fresh, milestone-wide, 2-source-independent
zero-engine-fix check (an independent `gsd-verifier` re-derived it, not just the executor's own claim)
confirmed that override held with zero exceptions across all 81 commits. **v2.7** closed 10 of the 12 real
engine gaps v2.6's sweep disclosed: the shared test-infra `kotlinStdlibJar` mis-resolution and the
derived-stdlib `ArrayDeque`/`AbstractMutableList` self-inconsistency it revealed; `kotlinx-serialization-json`'s
`Json.Default` collision and `JsonObject` interface-delegation member invisibility; `exposed-core`'s `Table`-
subclass and `ComparisonOp`-upcast compile failures; `moshi-kotlin`'s whole-jar derivation abort; `kotlinx-
collections-immutable`'s supertype-classifier member invisibility; `koin-core`'s static-only-object runtime-
backing gap; `kotlin-logging`'s `scalac` internal-compiler-assertion crash (root-caused and fixed, not an
upstream limitation after all); and `kotlinx-html`'s cross-file toplevel-merge collision plus hyphenated-
facade-name sanitization — 12/12 requirements satisfied, milestone audit `tech_debt` (zero blockers; one
disclosed Arrow ratchet-baseline staleness plus five already-scoped-out kotlinx-html residuals carried
forward).

## Current Milestone: v2.12 Community Build Round 2 & v2.11 Residual Cleanup

**Goal:** Three threads in one milestone, per explicit user direction 2026-11-06/07: (1) a second
community-build sweep — real, published, popular Kotlin/JVM libraries *not yet* validated by v2.6's own
10-library sweep — through the same real derive → real-`scalac`-compile → real-JVM-execution bar, honestly
disclosing any new engine gaps rather than fixing them inline; (2) close out the small, disclosed v2.11
tech-debt residuals that are genuinely actionable now (not blocked, not "by design"); and (3) a
user-initiated, mid-scoping addition — measure and migrate the 292 raw `ScalaOracle.compile(` test call
sites (127 files) into the `ConsumerFixture`/`TastyDumpFixture` folder pattern where they genuinely fit it.

**Target features (Thread A — Community Build Round 2, candidate list LOCKED 2026-11-07):**
- `ktor-server-core-jvm:3.6.1`, `kotest-assertions-core-jvm:6.2.6` (matcher DSL only), `mockk-jvm:1.14.11`,
  `okio-jvm:3.18.2`, `sqldelight:runtime-jvm:2.4.1` (DSL-construction-only), `arrow-fx-coroutines-jvm:2.3.0`,
  `kotlinx-io-core-jvm:0.9.2`, and `clikt-jvm:5.1.0` (swapped in for `jackson-module-kotlin`, confirmed a
  duplicate of v2.6 Phase 90's `COMMUNITY-04`), distinct from the 11 already real-library-validated
  (`arrow-core`, `http4k-core`, `kotlinx-serialization-json`, `exposed-core`, `moshi-kotlin`,
  `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`,
  `kotlinx-datetime`). MockK/Kotest were v2.6's own "Tier-2/3 stretch candidates" (test-scope, weaker
  consumer-dependency fit) — legitimately promoted this round, not a reversal.
- Reuse v2.6's shared per-library acceptance harness/template (archived at
  `.planning/milestones/v2.6-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`).
- Every finding disclosed in `docs/FEATURE_PARITY.md`'s Known Gaps per the project's standing
  diagnostic-only-this-round convention — fixing deferred to a future milestone unless trivial.

**Target features (Thread B — v2.11 residual cleanup):**
- `INVARIANT-06`: `KTypeRef` gets a sealed-hierarchy treatment — NOT a literal mirror of INVARIANT-01's
  full sealed-outer-class shape on `Scala3TypeRef` (research found `KTypeRef` has only 1 real invariant,
  not 4, and a much wider `.copy()` blast radius): a nested `sealed interface Shape` on an otherwise-flat
  `data class` is the measured-lower-risk design.
- Route the 6 remaining `URLClassLoader(` sites (3 test files) through `urlClassLoaderOf`.
- Consolidate the still-duplicated local `classNodeOf`/`metadataAnnotation()`-shaped helpers (6+5 real
  sites measured), plus the newly-found `reconstructMetadataAnnotation()` duplicate.
- `TESTUTIL-01` (added 2026-11-07, user-initiated): a new `assertThrows<T>` helper (relaxes JUnit5's own
  contract to accept `() -> Any`, annotated `@IgnorableReturnValue` for this repo's
  `-Xreturn-value-checker=full`) in `kettle-util`'s first `java-test-fixtures` source set.
- `COMMENT-02` (re-sweep for comment-citation residuals outside COMMENT-01's 15 cited sites) split out to
  its own phase — research measured ~67 files, not 15, too big to bundle with the mechanical items above.
- Explicitly OUT of this milestone (confirmed "by design", not a leftover): `Scala3TypeRef`'s kept
  flat-shape companion factory, and the two GSD-tooling-process artifacts (`skeleton_diff.py` backtick bug,
  gate-evidence step-ordering hazard) — both already fully disclosed in archived phase docs, not Kettle
  product defects.

**Target features (Thread C — ScalaOracle.compile fixture migration, added 2026-11-07, scope corrected
2026-11-07 by Phase 137's own triage research):**
- Triage found 6 structural clusters, not a simple fits/doesn't-fit split: Cluster 1 (56%, ~164 sites/81
  files, `kettle-compiler-plugin`) needs BRAND-NEW fixture infrastructure — no existing mechanism covers
  "derive a literal inline Kotlin string through the compiler-plugin pipeline." Cluster 3 (~27 files,
  typed-model `Scala3ClassDef`/`Scala3SourceUnit` construction) is OUT OF SCOPE, confirmed by a real prior
  revert (`62282ed0`). Cluster 4 already fits the existing `TastyDumpFixture` mechanism.
- User decision (2026-11-07): build the new infrastructure for Cluster 1 rather than descoping it — the
  single largest investment in this milestone.
- Migrate the classified sites into the new + existing folder families in validated batches, deleting each
  original `@Test` only once its folder fixture is green.
- Final repo-wide re-grep for `ScalaOracle.compile(` shows zero matches outside the disclosed Cluster
  3/5/6 exception lists.

**Previous state:** No milestone in progress 2026-11-06 → 2026-11-06 (same day). **v2.11** "Idiomatic-Kotlin
& Readability Refactor II" shipped 2026-11-06: 22/22 requirements, 8/8 phases, milestone audit `tech_debt`
(zero critical blockers; 6 of 8 phases carried disclosed, bounded deferred items — see Active below). Full
detail: `.planning/MILESTONES.md` and [`.planning/milestones/v2.11-ROADMAP.md`](milestones/v2.11-ROADMAP.md).

## Core Value

A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle (compiler-plugin path)
or simply published as a plain jar (consumer-side path, v1.2) — and `scalac` resolves and typechecks it
directly from Kettle-generated TASTY, with no Java-interop fallback needed. **Validated in v1.0** against
Arrow; **deepened in v1.1** — default arguments, value classes, generic-constructor inference, typealiases,
interface delegation, and inner classes now hold the same bar, on both Scala 3 matrix legs. **Extended in
v1.2** — the same bar now holds for a Kotlin library the user does NOT control the build of: one Gradle
plugin (`dev.kettle.consumer`) + one normal `implementation(...)` dependency is enough, validated against real
published `io.arrow-kt:arrow-core` with zero Kettle anywhere in Arrow's own build, plus a real two-kotlinc-
major version-skew slice (1.9.25 vs 2.4.0). **Extended again in v1.3** — the same one-line, no-manual-step
bar now holds for sbt (`kettle-sbt-plugin`) and Mill (`kettle-mill-plugin`) too, both validated against real
published Arrow on a real JVM; scala-cli's real architectural limit (no post-resolution extension point) is
documented plainly with a proven `export --sbt`/`--mill` redirect rather than left silent or half-asserted.
**Hardened in v1.4** — five real engine gaps found building `examples/consumer-showcase/` against real,
unmodified http4k/kotlinx-datetime/OkHttp jars (a corrupted derived classfile, `data object` derivation,
Kotlin JVM multi-file-class merging, a `ByteArray`-overload-poisoning bug, and wrongly-abstract derived
methods) are all fixed, plus the separately-discovered "A1" TASTY tag-confusion family
(`APPLIEDtpt`/162 vs `APPLIEDtype`/161) across all four real call sites — and the Scala 3 test matrix is
current with the newly-released **Scala 3.9.0 LTS**, with the entire engine-fix surface re-validated on
the new matrix, zero regressions. **Hardened further in v1.5** — `Status.OK`/`Response.create(...)`
(companion-surface backing) and real `routes(vararg ...)` `T*` dispatch now hold the same real-derive →
real-compile → real-JVM-execution bar directly in `examples/consumer-showcase`, both Scala matrix legs;
`Clock.System.now().toLocalDateTime(zone)` and the full typed `Lens` API (`Path.of()`, `Body.auto()`) do
NOT yet hold it, blocked by real, disclosed, out-of-milestone engine defects — an honest partial, not a
forced claim. **v1.6** touched no fidelity surface at all — a pure infrastructure/documentation milestone:
`docs/ARCHITECTURE.md`/`USAGE.md`/`MODULES.md`/`FEATURE_PARITY.md` brought current through v1.5, and the
milestone-end blanket gate made faster and more reliable (worktree-parallel legs, a root-cause flake fix,
a genuinely durable `configuration-cache` opt-in) without touching any engine module's fidelity behavior.
**v1.7** extended the bar to a fourth generation concern entirely — a Kotlin `suspend fun`'s real compiled
CPS ABI, not a TASTY-shape mapping — via the new `kettle-runtime` bridge module, proven end-to-end against a
purpose-built fixture. **v2.0** proved the bar holds for a real concurrency runtime built on top of that
foundation: `launch`/`async`/`Job`/`Deferred`/`Dispatchers` (a reverse-direction CPS bridge, Scala authoring
the suspend-shaped value Kotlin calls into), real `Flow`/`FlowCollector` collection AND construction from
Scala, and real parent-cancels-child cancellation with `CancellationException` correctly distinguished from
ordinary failure — all via the new `kettle-coroutines-runtime` module, composed from zero new bridge
mechanism after Phase 66. 20/24 v2.0 requirements Validated on a real JVM, both Scala matrix legs; the
remaining 4 (three coroutines-runtime gate ticks, one F-bounded method-level scope decision) are honestly
Pending, not forced. **v2.1** extended the bar to Kotlin Multiplatform libraries' JVM `actual` target: a
real multiplatform-compiled `actual typealias` to a generic platform class now resolves and executes on a
real JVM with the alias's own name preserved (not the expanded platform class name), and three new,
previously-unconsumed real published KMP libraries (`kotlinx-atomicfu`, `kotlinx-serialization-core`,
`ktor-client-core`) plus a re-check of two already-consumed ones (`kotlinx-datetime`,
`kotlinx-coroutines-core`) all derive and execute with zero `expect`/`actual`-specific defect — 7/7
requirements Validated, zero forced ticks. **v2.3** extended the bar to a Kettle-derived member's own
reflective type shape: a `KFunctionN`-typed member now resolves and compiles on a real Scala 3 consumer (the
fictitious per-arity type correctly collapsing to the real `kotlin.reflect.KFunction<R>`), and a genuinely
Kettle-derived class now proven callable through the full rich `kotlin-reflect` introspection surface when
the consumer adds `kotlin-reflect.jar` to their own classpath — 5/5 requirements Validated, zero forced
ticks. **v2.4** closed three real gaps in the bar itself rather than extending it to new constructs: a Scala
consumer constructing `org.http4k.lens.Path.of(...)`, calling `Jackson.json(WsMessage.Companion)`, and
calling Arrow's `MemoizedDeepRecursiveFunction` through its reduced-arity default overload now all resolve
and execute on a real JVM where they previously crashed — 3/3 requirements satisfied, zero forced ticks,
confirmed with zero regression across a combined real-JVM acceptance run spanning all three fix areas.
**v2.6** extended the bar to the broader Kotlin/JVM library ecosystem beyond Arrow/http4k: 10 real, published,
popular libraries (8 genuinely new, 2 deliberate re-confirmations) were swept through the same real-derive →
real-compile → real-JVM-execution bar, landing 2 FULL PASS, 7 honest PARTIAL, and 1 BLOCKED verdict — none
rounded up — and precisely disclosing 12 real engine gaps per the milestone's binding diagnostic-only scope
override (find and disclose, not fix in-milestone); a milestone-wide, 2-source-independent zero-engine-fix
check confirmed that override held with zero exceptions across all 81 commits. **v2.7** closed the bar's own
gaps rather than extending it to new constructs: all ten fixable v2.6-disclosed engine defects now resolve
and execute on a real JVM against their real published libraries — each independently root-caused, with
`kotlin-logging`'s `scalac` internal-compiler-assertion crash specifically gated behind research-first
before any fix was attempted, per this project's standing "measure before designing a fix" discipline —
12/12 requirements satisfied, zero forced ticks, confirmed by a milestone-wide integration check with zero
cross-phase regressions. **v2.8** closed the five real engine gap residuals Phase 102 itself disclosed but
deliberately did not fix: generic-receiver default-bridge erasure (reaching far beyond its originally-known
scope — all ~98 kotlinx-html tag builders plus exposed-core/koin-core/kotlin-logging), a directly-constructed
`HTML` receiver's star-projected constructor-parameter mismatch (measured across 581 substituted star slots
in 7 real libraries), the cross-file top-level property/function name-split refusal (now merged by erased
signature, reaching ktor-client-core and kotlinx-serialization-core too), the `html`/FIDELITY-01
curried-call-shape mechanism (trailing-block default overloads restore the library's own canonical call
shape), and kotlinx-datetime's `UtcOffset`/ktor-client-core's `HttpClient` reachability (measured and
confirmed non-defects, previously unmeasured) — 5/5 requirements satisfied, zero forced ticks, confirmed by
the milestone's first-ever independent `gsd-verifier` pass on every phase. **v2.9** extended the tested
Kotlin version matrix from 2 to 7 real lines (`1.9.25`/`2.0.21`/`2.1.21`/`2.2.21`/`2.3.21`/`2.4.21`/current
`2.5.0-Beta2`), collapsing three hand-duplicated Gradle blocks into one shared, parametrized
`registerKotlinLineTestTask` helper, making one `-Xcontext-parameters` opt-in-flag decision once (on 2.2.x)
and reusing it verbatim on 2.3.x rather than re-litigating it, and closing with CI grep gates and
`docs/COMPATIBILITY.md` uniformly enforcing/reflecting every line — including an honestly disclosed,
not-yet-fixable current-line kctfork/Kotlin skew (no kctfork release targets 2.5.x yet) — 9/9 requirements
satisfied, zero forced ticks, milestone audit `passed` with a fully independent cross-phase integration
re-verification. **v2.10** touched no fidelity surface at all — a pure code-quality refactor pass across
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, and `kettle-metadata-frontend`: every one
of the 9 phases proved the same real before/after test re-run bar holds byte-identical pass/fail/skip counts
despite the restructuring, except one explicitly disclosed, test-pinned behavior-change gap closure
(`JvmErasure.kt`'s missing `scala`-package check) — 19/19 requirements satisfied, milestone audit `passed`
with zero critical cross-phase gaps.

<details>
<summary>Previous milestone: v1.1 Extended Kotlin Fidelity (shipped 2026-09-04)</summary>

**Goal:** Deepen Kotlin→Scala 3 TASTY fidelity — finish the partial features, add genuinely new language
constructs, and fix the one architectural gap blocking generic-constructor type inference.

**Delivered:**
- Finished default argument *values* (DEFARG-01/02/03) — non-trailing defaults, constructor/`copy()`
  parameters (abstract-member defaults deferred to v2)
- Full `@JvmInline value class` / unsigned primitive support (VALCLASS-01/02) — erase-to-underlying + real
  mangled-name-forwarder mechanism; deep-cut sub-cases safely refused
- Generic-constructor type-argument inference (GENINFER-02) — `Box(x)` / `new Box(x)` now infer `T`, via the
  milestone's one deliberate, narrowly-scoped exception to the pickler's "Invariant 1" rule
- New constructs: `typealias` → Scala 3 `type` alias (TYPEALIAS-01/02); interface delegation
  (TYPEALIAS/DELEG-01, `class X : Y by z`); `inner class` with outer reference (INNER-01)
- Retroactively formalized the 2026-08-29 post-v1.0 gap-closure work (FIDELITY-02..06, FUTURE-07/10/11,
  mutable `var` properties) as tracked, Validated v1.1 requirements
- **Deferred to v2** (both explicit, documented user decisions, not oversights): BOUNDS-01 (all-interface
  intersection-bound runtime round-trip — a real Kotlin↔Scala JVM erasure divergence) and BOUNDS-02 (both
  class-level and method-level f-bounds — a `classLevelTypeParam` TASTY tag bug plus the same erasure
  residual)

See `.planning/milestones/v1.1-ROADMAP.md`, `.planning/milestones/v1.1-REQUIREMENTS.md`, and
`.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.2 Consumer-Side TASTY Generation (shipped 2026-09-06)</summary>

**Goal:** Generate Kettle-quality TASTY from an already-published, plain Kotlin JVM artifact — `.class`
bytecode + Kotlin `@Metadata` — with NO cooperation from the library author and NO Kettle step in the
Kotlin build. A third TASTY-generation path alongside the shipped compiler-plugin path and the still-deferred
Scala 2 path.

**Delivered:**
- A feasibility spike (Phase 19, CSPIKE-01) measured both foundation blockers ground-truth (standalone-TASTY/
  `.class` pairing; metadata-version skew) before any construct-specific work — verdict: GO
- `kettle-metadata-frontend` (EXTRACT-01/02/03/05/06): a new extraction front-end reading `kotlin-metadata-jvm`
  + ASM, reconstructing the same `kettle-model` IR the IR-based front-end produces, proven byte-for-byte
  equivalent via a differential-equivalence harness against that IR-plugin oracle. `PermittedSubclasses` is
  captured but not yet consumed (honest partial — real Arrow's Java-8 bytecode carries no such attribute, so
  nothing forces consumption)
- Real, production `kettle-consumer` derived-jar assembler (DJAR-01/02/03/04): data classes, enums, and
  sealed hierarchies (Mirror-derivable, exhaustive matching) consumed from a plain published jar,
  deterministically and substitution-safe; signed-jar + multi-release-jar hygiene
- Extension functions, context parameters, and metadata-version-skew tolerance shipped as first-class
  consumer-path features (CPARITY-04/05, EXTRACT-04)
- A single Gradle plugin `dev.kettle.consumer` (DELIVER-01/02/03): one configuration block + normal
  `implementation(...)` → derived jars substituted automatically via a `@CacheableTransform` artifact
  transform, cached by (jar hash, Kettle version, Scala version) — no manual step
- The milestone's falsifiable acceptance bar (CVALID-01/02): real published `io.arrow-kt:arrow-core:2.2.3`
  (zero Kettle in Arrow's own build) compiles `-Werror` and executes on both Scala 3 matrix legs,
  `-Ycheck:all` clean both legs; a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
  correctly, both legs
- The v1.1 fidelity surface layered onto the consumer path additively (CPARITY-06, "refuse more, ship less"):
  nullable types, operators, delegated properties, companion factories, default arguments, typealiases,
  interface delegation, inner classes (first real `$outer` synthesis on this path), value classes — every
  unreached construct a located skip-with-warning or IR-path-consistent refusal, never silent
- Zero pickler-boundary exception at Phases 23 and 24 (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged) — a stricter bar than v1.1's

See `.planning/milestones/v1.2-ROADMAP.md`, `.planning/milestones/v1.2-REQUIREMENTS.md`,
`.planning/v1.2-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.3 Build-Tool Delivery Beyond Gradle (shipped 2026-09-09)</summary>

**Goal:** Extend v1.2's "one config line, no manual step" consumer-side delivery experience beyond Gradle to
sbt and Mill, and give scala-cli users an honest, proven answer instead of silence or a false promise —
without re-validating Kotlin-fidelity coverage itself (already closed v1.0-v1.2); every new delivery layer a
thin adapter in front of the unchanged, already-shipped `kettle-consumer` headless CLI contract.

**Delivered:**
- `kettle-consumer-support` (SHARE-01/02/03): jar-classification (`KotlinJarClassifier`) and content-hash
  cache (`DerivedJarCache`) logic hoisted out of `kettle-gradle-plugin` into one new, tool-agnostic module —
  reused unchanged by every delivery layer instead of copy-pasted per tool; zero regression to the existing
  Gradle mechanism after the refactor (Phase 25)
- Real, measured scratch-project spikes — not documentation assumptions — locked sbt 1.x as the target major
  and confirmed the tool-classpath isolation pattern (TSPIKE-01); a real probe of the "GAV-identical shadow
  Maven repository" idea returned NO-GO, confirming three separate tool-native substitution mechanisms were
  needed rather than one shared one (TSPIKE-02) (Phase 26)
- `kettle-sbt-plugin` (SBT-01/02/03/04): one `addSbtPlugin(...)` line — Kotlin dependencies automatically
  substituted with Kettle-derived jars on BOTH `Compile` and `Runtime` classpaths, content-hash cached,
  isolated via a genuine forked subprocess (never sbt's in-process `run`-task shortcut), validated against
  real published `io.arrow-kt:arrow-core` on a real JVM (Phase 27)
- `kettle-mill-plugin` (MILL-01/02/03): the same bar via one trait mixin — BOTH `compileClasspath` and
  `runClasspath` targets substituted, `PathRef`-cached via Mill's own task-caching model (proven to hold even
  across Mill's persistent daemon, not just per-invocation), validated against real published Arrow (Phase 28)
- scala-cli honest answer (SCALACLI-01): `docs/USAGE.md` states plainly that no automatic in-process
  integration exists (scala-cli exposes no post-resolution extension point, per TSPIKE research) and gives
  the concrete, copy-pasteable redirect — `scala-cli export --sbt`/`--mill`, then apply the corresponding
  plugin — proven for REAL: both redirects measured end-to-end (real export → real plugin → real forked-JVM
  run, `KETTLE-SCALACLI-RUN=8`/`KETTLE-SCALACLI-MILL-RUN=8`) against the real Phase 27/28 artifacts, not a
  mock (Phase 29)
- Milestone audit PASSED: 13/13 requirements Validated, zero critical gaps, zero orphaned requirements, zero
  broken cross-phase wiring (5/5 integration checks, 2/2 E2E flows) — every shared-module export genuinely
  consumed where the design calls for it, no duplicate classifier/cache logic anywhere

See `.planning/milestones/v1.3-ROADMAP.md`, `.planning/milestones/v1.3-REQUIREMENTS.md`,
`.planning/milestones/v1.3-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.4 Engine Hardening (shipped 2026-09-12)</summary>

**Goal:** Fix the five real Kettle engine gaps found building `examples/consumer-showcase/` during v1.3 —
all genuine, already root-caused via real measurement against real published Kotlin libraries, none of them
hypothetical. This is a fidelity/correctness milestone, not a delivery milestone: it lifts v1.3's
frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
`src/main`) for the first time since v1.2 Phase 22, deliberately, because that's exactly where every one of
these bugs lives. User confirmed this as v1.4's direction 2026-09-09 ("naprawa błędów" — fix the bugs).

**Target features** (each already diagnosed to file/line or exact measured behavior — this is fix-and-
regression-test work, not exploratory feature work):
- **`data object` derivation crash** — Kotlin's zero-constructor-param singleton (1.9+) aborts deriving the
  WHOLE containing jar; root cause located at `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt:404`'s `require(!isData || primaryConstructorParams.isNotEmpty())`, which doesn't account
  for `kind == KDeclKind.OBJECT`. Found via real `org.http4k:http4k-core:6.58.0.0`
  (`org.http4k.core.BodyMode$Memory`, a real nested `data object`).
- **kotlinx-datetime JVM multi-file-class merge not handled** — Kotlin's own `@JvmMultifileClass`/`@JvmName`
  merging isn't replicated; every type with both a common-source declaration and a JVM-specific one derives
  into TWO conflicting top-level `.class` facades in the same jar, an ambiguous-import error. Confirmed for
  `DayOfWeek` and `LocalDateTime` independently (dropping one still failed on the other) via real
  `org.jetbrains.kotlinx:kotlinx-datetime-jvm`.
- **A `kotlin.ByteArray`-typed parameter poisons Scala overload resolution for its whole method name** — one
  unresolvable derived-TASTY `kotlin.type.ByteArray` reference blocks EVERY overload of that name, and even
  subclassing to avoid the companion entirely. Found via `okhttp3.RequestBody`'s `create(...)` cluster
  (real `com.squareup.okhttp3:okhttp-jvm`).
- **Concrete methods with real default bodies wrongly marked abstract in derived TASTY** — confirmed via
  `javap` against real bytecode: `RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()` (ordinary open,
  real default bodies) and `.sha256()` (`final`) all wrongly marked abstract in Kettle's derived TASTY.
- **A genuinely corrupted derived classfile** (the most severe finding) — merely referencing
  `okhttp3.OkHttpClient` (which transitively touches `WebSocketListener`) crashes scalac's own classfile
  reader with `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` on
  `okhttp3/WebSocketListener.class is broken (version 52.0)` — real bytecode corruption in the derived jar,
  not merely a TASTY-representation gap like the other four.

Each fix gets a real regression-test fixture (bare + realistic-shape, matching how the real library actually
uses the construct) AND a real re-run against the actual triggering library (`http4k-core`, `kotlinx-
datetime-jvm`, `okhttp-jvm`) to confirm the specific real-world failure is gone — this project's own
"measured, not assumed" rung-3 discipline applied to bug-fixing, not just new-feature construction.

**Plus one cross-cutting infra phase (Phase 35, added 2026-09-09 by user decision):** bring the Scala 3 test
matrix current with **Scala 3.9.0 LTS** (released 2026-09-03, 6 days after this milestone's roadmap). The
"latest" leg moves `3.8.4 → 3.9.x`; the `3.3.8` LTS floor is unchanged (Scala 3.3 LTS stays maintained one
year past 3.9.0). Deliberately its own dedicated closing phase — not folded into any of the five engine-fix
phases (keeps each fix single-themed) and not deferred to v1.5 (v1.4 should ship validated on the current
LTS). `SCALA39-01/02`. Milestone is now **6 phases (30-35), 13 requirements**. Progress so far: **Phase 30
CLOSED 2026-09-09** — the corrupted-classfile bug root-caused (dotc `TreeUnpickler.readModifiers` reads one
byte past physical EOF when a pickled tree ends on the `ABSTRACT` tag; Kettle's `TastyFileWriter.assemble`
emitted an `ASTs`-only `.tasty` with nothing after it) and fixed (unconditional trailing zero-length
`KettlePadding` TASTY section on every emitted unit); systemic-but-bounded (3 of 144 derived okhttp `.tasty`),
all fixed; both matrix legs green; only 4 files in `kettle-tasty-emitter/src/main` touched. Separate
pre-existing `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError` routed to Phase 34 / v1.5.

**Deliberately NOT in v1.4's scope** (real candidates surfaced alongside these, explicitly deferred, not
forgotten): `SCALACLI-02` (a true scala-cli-native wrapper), `METALS-01` (Metals/BSP-visible derived
symbols for sbt/Mill), `DOCTOR-01` (a uniform `kettle doctor`/`--dry-run` diagnostic), and publishing
`kettle-sbt-plugin`/`kettle-mill-plugin` to a public registry — all still v1.3's own deferred items, none
re-scoped here since v1.4 is deliberately single-themed (engine correctness, not new delivery capability).
EXTRACT-02's `PermittedSubclasses` (captured, unconsumed since v1.2) and the frozen nested-plain-class `val`
accessor-name gap (v1.2 Phase 24) remain open too, not part of this milestone either.

**Post-v1.4 milestone candidates live in `.planning/research/post-v1.4-candidates.md`** (moved out of here
2026-09-09 to keep this file current-milestone-focused). Five threads, sequencing TBD at `/gsd:new-milestone`
after v1.4 ships: (1) **fidelity completeness** — drive down the accumulated `UnsupportedConstruct` set
(full triage: `.planning/research/unsupported-construct-triage.md`; the highest-leverage item is one
`APPLIEDtpt`(162)/`APPLIEDtype`(161) + `owner=null` generics family that also underlies the Phase 30
`Handshake` and Phase 31 `Lens` findings); (2) the **`fun <R : ClassTypeParam>` generics bug** (v1.5 — Phase
31 only `refuse`s it; costs Phase 34's http4k demo its typed `Lens` API); (3) **`METALS-01`** — IDE/BSP
visibility of derived symbols (Metals already works; only IJ's native sbt importer is broken); (4)
**`kettle-runtime`** — manual coroutine-interop helpers + a `suspend`-as-desugared-`Continuation`-signature
design note (would need to revisit LOCKED FUTURE-03 first); (5) **comment de-slop** — GSD-agnostic, reduced
volume, deferred to post-fidelity (user: "poczekam").

**Delivered:**
- **Corrupted classfile root-caused and fixed** (CORRUPT-01/02, Phase 30) — dotc's `TreeUnpickler.
  readModifiers` reads one byte past physical EOF when a pickled tree ends on the `ABSTRACT` tag; fixed by
  emitting an unconditional trailing zero-length `KettlePadding` TASTY section on every unit. The most
  severe of the five findings (real bytecode corruption, not a TASTY-representation gap).
- **`data object` derivation** (DATAOBJ-01/02, Phase 31) — Kotlin's zero-constructor-param singleton now
  derives correctly; confirmed against real `org.http4k.core.BodyMode$Memory`.
- **`RequestBody` fidelity** (BYTEARRAY-01/02, ABSTRACT-01/02, Phase 32) — the full overloaded
  `okhttp3.RequestBody.create(...)` cluster is callable end-to-end (a `kotlin.ByteArray` parameter no
  longer poisons Scala overload resolution for its whole method name), and concrete open methods with real
  default bodies are no longer wrongly marked abstract in derived TASTY.
- **Multi-file-class facade merging** (MULTIFILE-01/02, Phase 33) — Kotlin's own `@JvmMultifileClass`/
  `@JvmName` merging is replicated; kotlinx-datetime's `LocalDateTime`/`DayOfWeek` (common + JVM-specific
  declarations) merge into one usable Scala type instead of an ambiguous-import crash.
- **Real-library milestone acceptance** (EXAMPLE-01, Phase 34) — `examples/consumer-showcase/` consumes
  FOUR real, unmodified, already-published Kotlin libraries (Arrow, http4k, kotlinx-datetime, OkHttp) via
  ONE `addSbtPlugin` line, zero Kettle involvement in any of their own builds, real derive → real scalac
  compile → real JVM execution.
- **The "A1" TASTY tag-confusion family fixed** (A1FIX-01/02, Phase 34.1, inserted mid-milestone) — a real
  `APPLIEDtpt`(162)/`APPLIEDtype`(161) tag-selection bug in `Scala3TreePickler`, root-caused and fixed via
  a `semantic: Boolean` flag threaded through all four real call sites (`identTpt`,
  `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied branch, `classParentApply`) —
  this fixed `okhttp3.Handshake`/`MediaType`, `org.http4k.routing.RoutingHttpHandler`, and
  `class X : Interface<Concrete>`, unblocking the real http4k `bind`/`routes` DSL in
  `examples/consumer-showcase`. Exactly ONE `src/main` file touched across the whole 8-plan phase.
- **Scala 3.9.0 LTS matrix bump** (SCALA39-01/02, Phase 35) — the "latest" test-matrix leg moved
  `3.8.4 → 3.9.0` (LTS floor `3.3.8` unchanged, `tasty-core` deliberately NOT bumped — TASTY's
  minor-version-monotonic readability contract means Kettle's 28.3-0 emission target needs no later tag),
  and the ENTIRE engine-fix surface above was re-validated on the new matrix: full blanket both-legs gate
  green (224c/1614t/0f both legs), ZERO Kettle engine `src/main` files changed repository-wide (stricter
  than Phase 34.1's own "exactly one"), a real Arrow rung-3 proof on real scalac 3.9.0, and zero residuals
  found that reproduce only on 3.9.0.
- **Milestone audit PASSED**: 15/15 requirements Validated, zero critical gaps, zero orphaned requirements,
  zero broken cross-phase wiring — every engine fix genuinely wired through to a real runtime proof in
  `examples/consumer-showcase`, confirmed at source level, not just by documentation claims. One phase
  (34.1) needed a retroactive independent verification during the audit itself (its own `gsd-verifier` run
  had been interrupted by a session rate limit in an earlier session and never retried) — closed before the
  audit completed, PASSED 5/5 on retry.

See `.planning/milestones/v1.4-ROADMAP.md`, `.planning/milestones/v1.4-REQUIREMENTS.md`,
`.planning/v1.4-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.5 Engine Gap Closure (shipped 2026-09-17)</summary>

**Goal:** Fix the five real, still-open Kettle engine gaps navigated around (not fixed) in
`examples/consumer-showcase` during v1.4, plus two closely-related, already-diagnosed items from the same
generics/erasure and robustness surface — then remove every workaround from `examples/consumer-showcase`
itself so its code is genuinely Kotlin-idiomatic end-to-end. User confirmed this scope 2026-09-12 (locked in
during v1.4's close-out, reconfirmed at `/gsd:new-milestone` time).

**Delivered:**
- **Per-unit derivation robustness** (ROBUST-01, Phase 36) — `DerivedJarAssembler.assembleFromModule`'s emit
  loop isolates each unit's derivation failure as a located skip instead of aborting the whole jar.
- **Lens & F-bound erasure fixes** (LENS-01/FBOUND-01, Phase 37) — http4k's typed `Lens` API's
  `owner = null` emission bug and the bounded-method-type-parameter forwarder-erasure mismatch both fixed.
- **Companion-surface backing** (COMPANION-01/COMPANION-02, Phase 38) — `Status`'s hoisted static constants
  and `Response`'s invoke-style/`create(...)` companion factories now get real, reachable classfile backing
  (field-backed accessors + alternate-name member emission), closing the shared root cause behind both.
- **Default-parameter bridge exposure** (DEFAULTBRIDGE-01, Phase 39) — Kotlin's internal
  `$default`/`OverloadMarker` default-parameter convention now derives a Scala-callable form; proven against
  real kotlinx-datetime `atStartOfDayIn`/`toInstant`.
- **Generic-array vararg support** (VARARG-01, Phase 40) — a `kotlin.Array<T>` vararg parameter is
  consumable from Scala using real `T*` varargs call syntax, via `@targetName`-disambiguated overloads
  (needed a 4-plan gap-closure wave after the first close measured PARTIAL on the collision case).
- **Query$ facade supertype fix** (QUERYFACADE-01, Phase 40.1, inserted) — a derived module-facade for a
  plain Kotlin `object X : SomeGenericSuperclass(...)` now carries the real supertype instead of
  `java.lang.Object`, fixing a real measured `VerifyError` and unblocking Phase 41's own Lens API target.
- **Milestone acceptance** (EXAMPLE-02, Phase 41) — `examples/consumer-showcase` rewritten against the
  milestone's own falsifiable acceptance bar: 3/5 ROADMAP success criteria fully closed end-to-end (real
  `Status.OK`, real `Response.create(...)`, real `routes(vararg ...)`), 2/5 honestly disclosed PARTIAL (a
  real, still-open dotc `toLocalDateTime` cross-facade collision blocks the literal Clock shape; a NEW
  `Path$.of(...)` `NoSuchMethodError` plus a permanent Kotlin reified-generics boundary block the full Lens
  API). EXAMPLE-02 left Pending — a measured, disclosed outcome, not a forced tick.
- **Milestone audit**: status `tech_debt` (no critical blockers) — 8/9 requirements Validated, zero broken
  cross-phase flows, zero undisclosed regressions across the whole 36→41 chain, one retroactive
  `VERIFICATION.md` backfill (Phase 38, which had shipped with only a `GATE-EVIDENCE.md`). Two new,
  unassigned engine findings (`Path$.of(...)`'s `NoSuchMethodError`, a `json(WsMessage$Companion)`
  overload-completion crash) surfaced for the next milestone's scoping rather than silently absorbed.

See `.planning/milestones/v1.5-ROADMAP.md`, `.planning/milestones/v1.5-REQUIREMENTS.md`,
`.planning/milestones/v1.5-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v1.6 Docs & Test Speed (shipped 2026-09-23)</summary>

**Goal:** Two independent tracks, run in parallel: (1) bring the user-facing `docs/` directory current with
everything shipped through v1.5 — architecture, usage, module inventory, and an honest, terse two-table
feature-parity view (supported + how; unsupported + why) — and (2) act on the test-suite-speed research
already done during v1.5's close, cutting the milestone-end blanket gate's own wall-clock cost. Neither
track touches the other's files, so both were planned/executed concurrently rather than sequenced.

**Delivered:**
- **Documentation current through v1.5** (DOCS-01/02/03, Phase 42) — `docs/ARCHITECTURE.md`/`USAGE.md`/
  `MODULES.md` rewritten to name all three generation paths and all 12 real modules, all four delivery
  layers with current copy-pasteable snippets, zero omissions against the real directory listing.
- **Grounded feature-parity tables** (DOCS-04/05, Phase 43) — `docs/FEATURE_PARITY.md` gained a 57-row
  supported-construct table and a 38-row unsupported/deferred table, every citation resolving to a real
  evidence file or source path, not planning prose.
- **Blanket gate consolidated** (SPEED-01/02, Phase 44) — 8 module commands + root `check` collapsed to one
  `check` per Scala leg, identical task-graph coverage; both legs run concurrently in separate git
  worktrees with isolated evidence-dir/derived-jar paths, zero collision.
- **`TargetNameSpikeTest` flake fixed at its root cause** (SPEED-03, Phase 45) — a lazy singleton reader
  scoped per test class instead of per JVM; 5/5 consecutive green runs, plus this project's first-ever
  both-legs-green blanket gate with that class never re-run.
- **`dotc` `Context`-reuse canary spike** (SPEED-06, Phase 46) — a real `ContextBase`-reuse driver measured
  5-6x faster per compile, but BOTH canaries went RED under reuse on both Scala legs (cross-compile
  symbol-table leakage) — verdict **NO-GO**, mechanism refused, nothing applied repo-wide. The gate firing
  correctly IS the requirement's own success condition.
- **JUnit5 parallel wall-clock gap closed** (SPEED-04, Phase 47, gap-closure) — Phase 45's own measured
  0.95x "slowdown" was proven conditional on JVM architecture (x86_64-under-Rosetta vs. native aarch64,
  COMBINED WITH Gradle's own project-level parallelism contending for cores); a real, honestly-scoped win
  exists (`NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143`) with zero repo diff — the fix is `JAVA_HOME`/`os.arch`
  selection, not code.
- **Configuration-cache fixed at its structural root** (SPEED-05, Phase 48, gap-closure) — `kettleConsumerTool`
  (a `Configuration` resolving a Maven coordinate from an execution-time-only published repo at
  configuration-cache STORE time) deleted entirely; the same coordinate now resolves at test-execution time
  via a GradleRunner-backed resolver. `org.gradle.configuration-cache=true` re-earned persistently in
  `gradle.properties`, proven via a real both-legs gate PASS and a genuine cache-reuse replay.
- **Milestone audit**: first pass returned `tech_debt` (SPEED-04/05 honestly Pending — Phase 45 fixed
  everything Gradle's own tooling originally flagged, but its own real full-gate run surfaced two deeper
  gaps neither plan had budgeted for). Per explicit user decision ("Zatrzymaj — najpierw dopłacaj dług" —
  stop, pay down the debt first), two dedicated gap-closure phases (47, 48) were created and closed before
  completing the milestone. Re-audit returned **`passed`** — 11/11 requirements Validated across three
  independent sources, 7/7 phases independently verified, 6/6 checked cross-phase mechanisms wired
  correctly, zero critical gaps.

Not in this milestone (deferred, tracked, not forgotten): the two NEW engine findings from Phase 41
(`Path$.of(...)`'s `NoSuchMethodError`, the `json(WsMessage$Companion)` completion crash) and Kotlin
`suspend` function support — see [[project_kettle_suspend_functions_deferred]] memory. Full docs scope
history: [[project_kettle_full_docs_request]] memory. Full test-speed research:
[[project_kettle_test_speed_research_findings]] memory.

See `.planning/milestones/v1.6-ROADMAP.md`, `.planning/milestones/v1.6-REQUIREMENTS.md`,
`.planning/milestones/v1.6-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v2.0 Deferred-to-v2 Closure (shipped 2026-10-01)</summary>

**Goal:** Work through the entire "Deferred to v2" backlog accumulated across v1.1-v1.7 (explicit user
decisions, not oversights) one item at a time, closing each with the same "measured, not assumed" discipline
as every prior milestone — including `COROUTINES-01` (full `kotlinx-coroutines` primitive support), despite
it being materially larger than every other item on the list (a meaningful slice of a concurrency runtime,
not a TASTY-mapping problem), per explicit user decision 2026-09-27.

**Delivered:**
- **v1.7 tech-debt paydown** (RUNTIME-01, ERASURE-01, Phase 56) — `Future.fromSuspend`'s Unit-boxing gap and
  `JvmErasure.overloadKey`'s suspend-`using`-param exclusion both fixed before `kettle-coroutines-runtime`
  builds on either.
- **Tooling-ergonomics spikes** (METALS-01, DELIVER-02, SCALACLI-02, DOCTOR-01, Phases 57-58) — sbt native
  BSP/Bloop GO, Mill BSP NO-GO; Zinc per-file incremental-recompile granularity GO; scala-cli re-confirmed
  NO-GO (no new extension point); a uniform `kettle doctor` diagnostic across all three delivery layers.
- **Generics & bounds** (BOUNDS-01, BOUNDS-02 class-level half, Phases 59-60) — all-interface intersection
  bounds round-trip correctly on a real JVM (one named residual: interface-order mismatches against dotc's
  lexicographic `erasedGlb`); the class-level F-bounded `[E046]` cyclic-reference crash fixed via a
  `TYPEREFsymbol`+prefix writer. Method-level F-bounds remain Pending — a genuinely open, deliberately
  undecided scope question (kotlin-stdlib's own top-level symbols stay structurally unreachable), not an
  engine defect.
- **Value-class deep-cut** (VALCLASS-03/04/06/07/08, Phases 61-62, 62.1) — generic/nullable/`Any` position,
  non-primitive underlying type, nested value classes, interface-implementing value classes (real
  `kotlin.time.Duration`), a value class in generic position, and a value class's own ordinary
  non-interface-override members (including one scope-widened mid-phase to also cover name-mangled instance
  forms) all work end-to-end on a real JVM, both legs.
- **`kotlin.Result` value-class support** (VALCLASS-05, Phase 62.2) — direct-position box/unbox bridging for
  ordinary and suspend functions; the async `resumeWith` path needed zero `kettle-runtime` change (research
  found it was already correct).
- **Unsigned-arithmetic semantics** (UNSIGNED-01, Phase 63) — `+`/`-`/comparison on all four unsigned types
  semantically correct at sign-bit/high-bit boundaries, not just raw pass-through.
- **Mapper/consumer-path residuals** (DEFARG-04, EXTRACT-07, FIDELITY-15, INNER-02, Phase 58, 61) — default
  arguments on abstract members, `PermittedSubclasses` sealed-exhaustiveness consumption, the nested-class
  `val`-accessor naming gap, and inner-class-of-generic-outer on the consumer path all closed.
- **Coroutines ground-truth spike** (COROUTINES-01, Phase 64) — real ABI/cross-build-tool/cancellation
  measurement before any implementation; GO verdict for a thin-facade-over-the-real-`Job`-tree architecture.
- **`kettle-coroutines-runtime` module & real type bindings** (COROUTINES-02, Phase 65) — a new Scala-only
  module exposing real `Job`/`CoroutineScope`/`Deferred<T>`/`Dispatchers`, derived via the existing
  kotlinc→Kettle→scalac pipeline; a real `@JvmStatic` object-member mapper gap found and fixed along the way.
  Engineering complete, both-legs targeted tests green; the full blanket-gate tick stayed Pending at
  milestone close, blocked by an intermittent external Maven Central rate-limit condition.
- **`launch`/`async` reverse bridge** (COROUTINES-03, Phase 66) — Scala authors the suspend-shaped
  `Function2` value Kotlin's CPS machinery calls into (mirroring v1.7's forward bridge in reverse), composed
  with Phase 39's existing default-argument-bridge convention reused, not reinvented. Same Pending-gate
  status as Phase 65.
- **`Flow`/`FlowCollector` support** (COROUTINES-04, Phase 67) — Scala directly implements `FlowCollector<T>`
  (simpler than the reverse-bridge pattern — `Flow.collect`/`FlowCollector.emit` are ordinary suspend
  interface methods, not `Function2`-shaped); a non-`reified` operator (`onEach`) proven callable, a
  `reified` operator (`filterIsInstance`) proven uncallable two independent ways. Same Pending-gate status.
- **Structured concurrency & cancellation** (COROUTINES-05, Phase 68) — real parent-cancels-child
  cancellation, `CancellationException` correctly distinguished from ordinary failure through both bridge
  directions, real dispatcher-hop thread-affinity proof — zero production code change anywhere (a
  CONTEXT.md-flagged `Try`/`NonFatal`-swallowing risk was refuted by real measurement, not fixed). The
  blanket gate ran clean on the FIRST attempt — the only milestone phase to avoid the Maven Central
  condition entirely.
- **Coroutines milestone acceptance** (COROUTINES-06, Phase 69, the milestone's last numbered phase) — a
  purpose-built, honestly-labeled fixture (no suitable real library found in a time-boxed search) composes
  `launch`+a Scala-constructed `Flow`+cancellation in ONE coherent scenario; constructing a new `Flow` from
  Scala (not just consuming one) composed for free via the existing Phase 67 `FlowOperatorBlock`, zero new
  engineering. Closing this phase closes the PHASE only, not the v2.0 milestone as a whole — explicitly
  documented at the time.
- **Milestone audit**: status `gaps_found` (the FAIL-gate rule correctly triggered by 4 genuinely unsatisfied
  requirements) — 20/24 requirements Validated, 16/16 phases engineering-complete, 4/5 integration checks
  clean (one real, previously-undisclosed finding: `kettle-coroutines-runtime` is absent from
  `publishableModules`, mirrored by `kettle-runtime`'s own same gap — an open question, not resolved either
  way), 1/1 E2E flow, Nyquist 16/16 compliant. Milestone completed anyway per the three unsatisfied
  coroutines requirements being purely environmental (Maven Central 429, zero code defect) and the fourth
  (`BOUNDS-02` method-level) being a pre-existing, deliberately open scope decision — not new engineering
  gaps a gap-closure phase could actually fix.

**Known gaps at completion (see MILESTONES.md):** `COROUTINES-02`/`COROUTINES-03`/`COROUTINES-04` — re-run
`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears; `BOUNDS-02`
method-level half — needs an explicit user scope decision (fix kotlin-stdlib reach vs. accept the residual).

See `.planning/milestones/v2.0-ROADMAP.md`, `.planning/milestones/v2.0-REQUIREMENTS.md`,
`.planning/milestones/v2.0-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

<details>
<summary>Previous milestone: v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (shipped 2026-10-08)</summary>

**Goal:** Reverse the standing "JVM-only" Out-of-Scope decision for Kotlin Multiplatform constructs, scoped
specifically to the JVM `actual` target: Kettle looks only at the already-resolved JVM output of a
multiplatform Kotlin library (ignoring JS/Native entirely) and does not become multiplatform-aware beyond
correctly handling that one jvm-target module/source-set (explicit user decision, 2026-10-05).

**Research verdict (measured via real kotlinc compiles + IR dumps, not reasoned from docs — see
`.planning/research/SUMMARY.md`):** overwhelmingly a validation milestone, not a new-engine milestone.
`expect`/`actual` fully resolves away before either Kettle front-end observes it; a compiled `actual`
declaration is structurally ordinary Kotlin/JVM IR/bytecode.

**Delivered:**
- **Ground-truth spike** (KMP-01, Phase 70) — a real, unmodified `./gradlew` build of a real
  `kotlin("multiplatform") { jvm() }` module (single-target and dual-target `jvm()`+`js()`/`linuxX64()`)
  confirmed zero `expect` IR nodes ever reach `IrModuleExtractor`, every `actual` declaration is
  structurally ordinary, `kettle-gradle-plugin`'s `isApplicable` gate correctly applies only to the `jvm()`
  compilation, and a metadata-version-skew pre-flight across 774 real `@Metadata` classes found zero
  tolerance violations.
- **Default-value fidelity, measured not fixed** (KMP-04, Phase 71) — the roadmap's own premise (an `actual
  fun`'s expect-side-only default parameter silently narrowing the derived facade) measured FALSE against
  the real pinned compiler: kotlinc's own `FunctionDefaultParametersActualizer` already backfills the
  default onto the `actual` parameter before Kettle's `IrGenerationExtension` hook ever runs. Closed with a
  9-shape differential regression test and a real scalac/JVM round trip, zero production code change.
- **Typealias alias-name preservation, a real fix** (KMP-05, Phase 71) — an `actual typealias` to a generic
  platform class (e.g. `AtomicRef<T> = AtomicReference<T>`) now preserves the alias's own name in the
  derived Scala facade instead of the expanded platform class name: new `KmType.abbreviatedType`-reading
  logic in `kettle-metadata-frontend`, scoped to `ResolvedClassifier.JavaOrMetadataless` expansion targets
  that are ALSO declared, public, and emittable in the jar being extracted (jar-local scoping) — the
  critical safety property that keeps kotlin-stdlib's own JVM `actual typealias`es (`ArrayList`, `HashMap`,
  `Exception`) safely expanding unrenamed. Required real new pickler work too: a generic `type` alias
  declaration (`LAMBDAtpt`-shaped) and name-based alias-reference pickling, since Kettle had never emitted
  either before. Proven end to end against a real multiplatform-compiled synthetic fixture (the real,
  published `kotlinx-atomicfu-jvm:0.33.0` no longer has this exact alias shape) — real scalac `-Werror`
  compile, real JVM execution, real tasty-query read-back confirming the alias name survived.
- **Regression fixtures & real-library sweep** (KMP-02/03/06, Phase 72) — one real-scalac/real-JVM
  regression fixture per `actual` declaration kind (class/fun/val/object/interface/annotation class); a
  monomorphic `actual typealias` fixture on both the compiler-plugin and consumer front-ends, `.tasty`-set
  byte-identical to a plain typealias control; three real, previously-unconsumed published KMP libraries
  (`kotlinx-atomicfu-jvm:0.33.0`, `kotlinx-serialization-core-jvm:1.11.0`, `ktor-client-core-jvm:3.6.0`)
  consumed end-to-end with zero `expect`/`actual`-specific defect; a re-check of two already-consumed
  libraries (`kotlinx-datetime-jvm`, `kotlinx-coroutines-core-jvm`) found and fixed one real, previously
  masked general gap along the way — `KFileDecl.facadeBaseName` produced an illegal JVM facade name for KMP
  common-source files named `X.common.kt` (e.g. `kotlinx.coroutines.CompletionHandler`), silently skipping
  the whole unit; fixed with a one-line dot-to-underscore normalization, re-derivation confirmed on the real
  coroutines jar (4 skips → 0). One genuine, general (non-`expect`/`actual`-specific) Kettle limitation
  found and routed forward, not fixed: `ktor-client-core`'s `ProxyConfig.type` extension property with a
  receiver type cannot be derived in any form.
- **Scope documentation** (KMP-07, Phase 73, docs-only) — `PROJECT.md`'s Out of Scope bullet rewritten to
  the measured JVM-actual-only statement (see Out of Scope below); `docs/FEATURE_PARITY.md` gained a
  test-cited Kotlin Multiplatform subsection; the `expect class` + companion-object collision risk
  (KT-59644) documented as investigated and cleared — scoped to the Native klib metadata frontend, fixed
  upstream in Kotlin 1.9.20, long before Kettle's pinned 2.4.0 (`.planning/research/COMPANION-SPIKE.md`'s
  real, measured zero-semantic-difference `javap -v` diff). Zero code files touched.
- **Milestone audit PASSED**: 7/7 requirements Validated, zero critical gaps, zero orphaned requirements,
  zero broken cross-phase wiring (5/5 integration checks) — every production fix (KMP-05, the dotted-facade
  fix) confirmed load-bearing and unregressed through to the milestone's own close, and Phase 73's
  documentation confirmed to accurately cite Phases 70-72's real measured evidence, zero drift.

See `.planning/milestones/v2.1-ROADMAP.md`, `.planning/milestones/v2.1-REQUIREMENTS.md`,
`.planning/milestones/v2.1-MILESTONE-AUDIT.md`, and `.planning/MILESTONES.md` for the full archived record.

</details>

## Requirements

### Validated

- ✓ Kotlin compiler plugin hooks into `kotlinc` compilation and emits a `.tasty` file alongside normal `.class`
  output — v1.0 (Phase 3)
- ✓ Generated TASTY represents regular Kotlin classes/interfaces and inheritance — v1.0 (Phase 3, TYPE-02)
- ✓ Generated TASTY represents Kotlin data classes as Scala 3 case classes — v1.0 (Phase 4, DATA-01)
- ✓ Generated TASTY represents Kotlin sealed classes/interfaces as Scala 3 sealed hierarchies usable in
  exhaustive pattern matching, including multi-file and nested hierarchies — v1.0 (Phase 5, SEALED-01/02/03)
- ✓ Generated TASTY represents Kotlin extension functions as Scala 3 extension methods, with cross-file
  same-name resolution on SIP-54-capable Scala versions — v1.0 (Phase 6, EXT-01/02)
- ✓ Generated TASTY represents Kotlin objects/companion objects as Scala objects — v1.0 (Phase 3, TYPE-05)
- ✓ Generated TASTY represents generics with correct variance (in/out) — v1.0 (Phase 3, TYPE-03)
- ✓ Generated TASTY represents Kotlin enum classes as Scala 3 enums — v1.0 (Phase 4, DATA-02)
- ✓ Generated TASTY represents top-level Kotlin functions and properties — v1.0 (Phase 3, TYPE-04)
- ✓ A real Scala 3 project can add a Kotlin library built with Kettle as a dependency and `scalac`
  resolves/typechecks it via generated TASTY (end-to-end acceptance test) — v1.0 (Phase 8, ARROW-01)
- ✓ Comprehensive automated test suite covering each supported Kotlin feature, not just happy-path — v1.0
  (every phase; 867 tests green across 5 modules at milestone close)
- ✓ Validation suite runs Kettle against a real-world Kotlin library (Arrow) rather than synthetic examples
  only — v1.0 (Phase 8, ARROW-02/03), including `examples/arrow-showcase`, a real Gradle-built jar consumed by
  a real `scala-cli` Scala 3 program
- ✓ Kotlin context parameters translate into a Scala 3 `using` clause, invocable via `given`/explicit `using`
  — v1.0 (Phase 10, CTXREC-01)
- ✓ Kettle-emitted data classes/sealed hierarchies get real `scala.deriving.Mirror` instances usable by
  `derives` — v1.0 (Phase 10, MIRROR-01) — proven to require ZERO dedicated Kettle-side Mirror code
- ✓ Scala 3 and Kotlin compiler versions are configurable Gradle properties, not hardcoded — v1.0 (Phase 9,
  VERSCFG-01..04)
- ✓ Named arguments resolve against Kettle-emitted TASTY parameter names — v1.1 (Phase 11, FIDELITY-01a)
- ✓ Operator overloading (`operator fun`) gets a real executable Scala-callable symbolic alias — v1.1
  (Phase 11, FIDELITY-02)
- ✓ Nullable types: reference types map to plain `T`, nullable primitives box to their real wrapper — v1.1
  (Phase 11, FIDELITY-03)
- ✓ Delegated properties (`by lazy`, custom delegate), `val` and `var` — v1.1 (Phase 11, FIDELITY-04)
- ✓ Companion factory patterns (`companion object { operator fun invoke }`) → factory call site — v1.1
  (Phase 11, FIDELITY-05)
- ✓ `internal` visibility excluded from the emitted TASTY surface — v1.1 (Phase 11, FIDELITY-06)
- ✓ Function literals with receiver — functional half (receiver as leading positional param) — v1.1
  (Phase 11, FUTURE-07)
- ✓ Callable/property references used as a function type — v1.1 (Phase 11, FUTURE-10 function-type half)
- ✓ Functional interfaces (`fun interface`, SAM) → automatic Scala 3 lambda conversion — v1.1 (Phase 11,
  FUTURE-11)
- ✓ Mutable class-body `var` properties readable and writable from Scala — v1.1 (Phase 11, FIDELITY-14)
- ✓ A written go/no-go verdict on generic-constructor type inference, backed by ground-truth measurement —
  v1.1 (Phase 11, GENINFER-01 — verdict: GO)
- ✓ Kotlin `typealias` (monomorphic and alias-to-function-type) emitted as a Scala 3 `type` alias — v1.1
  (Phase 12, TYPEALIAS-01/02) — zero new production code (Scala 3's own typer handles it)
- ✓ Interface delegation (`class X : Y by z`) exposes forwarding members callable from Scala — v1.1
  (Phase 12, DELEG-01) — zero new production code
- ✓ Single-level Kotlin `inner class` constructible from Scala with a correctly-wired outer instance —
  v1.1 (Phase 13, INNER-01) — outer folded into the inner class's primary constructor, no pickler change
- ✓ Data-class `copy()` with a partial argument set — v1.1 (Phase 14, DEFARG-01)
- ✓ Non-trailing Kotlin default parameters (`fun f(a, b = 1, c)`) — v1.1 (Phase 14, DEFARG-02)
- ✓ Constructor default parameters — v1.1 (Phase 14, DEFARG-03; secondary-ctor-with-default safely refused)
- ✓ Generic-constructor type-argument inference: `Box(x)` / `new Box(x)` infer `T` — v1.1 (Phase 16,
  GENINFER-02) — the milestone's one deliberate, narrowly-scoped exception to the pickler's Invariant-1
  address-bookkeeping rule
- ✓ `@JvmInline value class` over a primitive or `String`, table-stakes parameter/return position — v1.1
  (Phase 17, VALCLASS-01) — erase-to-underlying + real `.class`-scan mangled-name forwarder
- ✓ Kotlin unsigned primitives (`UInt`/`ULong`/`UByte`/`UShort`) as parameters/return types — v1.1
  (Phase 17, VALCLASS-02) — rides VALCLASS-01's mechanism unchanged
- ✓ `examples/feature-showcase` demonstrates every v1.1 construct end-to-end on both Scala 3 matrix legs,
  in CI — v1.1 (Phase 18, VALID-01) — the milestone's falsifiable acceptance bar, zero regressions found
- ✓ A written go/adjust-scope verdict for consumer-side TASTY generation, backed by ground-truth measurement
  of both foundation blockers — v1.2 (Phase 19, CSPIKE-01 — verdict: GO)
- ✓ Extraction front-end reconstructs the full core v1.0 declaration surface from `@Metadata` + ASM,
  proven byte-for-byte equivalent to the IR-plugin oracle via differential equivalence — v1.2 (Phase 20,
  EXTRACT-01/03/05/06)
- ✓ `.class` bytecode read (via ASM) for JVM-level facts `@Metadata` omits (erased descriptors, mangled
  names, `PermittedSubclasses`) — v1.2 (Phase 20, EXTRACT-02 — `PermittedSubclasses` captured, unconsumed;
  honest partial, see Current Milestone brief)
- ✓ Classes/interfaces/inheritance, generics-with-variance, objects/companions, top-level defs/properties
  consumed from a plain published jar, real scalac `-Werror` + real JVM execution, both legs — v1.2
  (Phase 20, CPARITY-01)
- ✓ Data classes, enums, sealed hierarchies consumed from a plain published jar as Scala 3 case
  classes/enums/exhaustive hierarchies — v1.2 (Phase 21, CPARITY-02/03)
- ✓ Derived-jar assembler: `.class` files copied out of the immutable dependency jar into a Kettle-owned
  work dir, driving the unchanged `RuntimeBackingPass`/`TastyAttributionPass`, deterministic and
  substitution-safe — v1.2 (Phase 21, DJAR-01/02/03)
- ✓ Metadata-version-skew tolerance (`readLenient`/`readStrict`) as a first-class feature — v1.2 (Phase 22,
  EXTRACT-04)
- ✓ Signed-jar and multi-release-jar hygiene in the derived-jar assembler — v1.2 (Phase 22, DJAR-04)
- ✓ Extension functions and context parameters consumed from a plain published jar resolve via Scala 3
  dot-syntax/`using` clauses and execute — v1.2 (Phase 22, CPARITY-04)
- ✓ `Mirror` derivation holds on the consumer path — v1.2 (Phase 22, CPARITY-05)
- ✓ A Scala 3 Gradle project adds Kettle with one configuration block and its Kotlin dependencies are
  automatically substituted with derived jars before `scalac` runs — v1.2 (Phase 23, DELIVER-01)
- ✓ Derived jars generated once per (jar content hash, Kettle version, Scala 3 version) and cached via
  Gradle's own transform cache — v1.2 (Phase 23, DELIVER-02)
- ✓ Headless `kettle-consumer` CLI invoked out-of-process by the Gradle transform with the right args and
  classpath — v1.2 (Phase 23, DELIVER-03)
- ✓ The v1.1 fidelity surface layered onto the consumer path additively; every unreached construct a
  located skip-with-warning + Java-interop fallback, never silent ("refuse more, ship less") — v1.2
  (Phase 24, CPARITY-06)
- ✓ Real published `io.arrow-kt:arrow-core:2.2.3`, zero Kettle in its own build, consumed as its own jars:
  compiles `-Werror`, executes `Either`/`Option`/`Ior`/extension-functions/variance, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-01)
- ✓ Two real kotlinc majors (1.9.25, 2.4.0) — version-skew slice consumed correctly, both legs,
  `-Ycheck:all` both legs — v1.2 (Phase 24, CVALID-02)
- ✓ Jar-classification and cache-key logic used by every build-tool integration lives in one new,
  tool-agnostic module, never copy-pasted per tool — v1.3 (Phase 25, SHARE-01)
- ✓ A shared, content-hash-addressed on-disk derived-jar cache, available to any build-tool integration
  lacking its own native cache-key equivalent — v1.3 (Phase 25, SHARE-02)
- ✓ The existing v1.2 Gradle delivery mechanism passes its full test suite unmodified after being refactored
  to consume the shared module — zero regression — v1.3 (Phase 25, SHARE-03)
- ✓ A written, REAL-measured scope-lock verdict on which sbt major(s) are in scope and how Kettle's own tool
  dependencies are isolated from the host build's classloader — v1.3 (Phase 26, TSPIKE-01 — `LOCKED: v1.3
  Phase 27 targets sbt 1.x`)
- ✓ The "GAV-identical shadow Maven repository" cross-tool substitution idea measured against a real
  scratch probe, written go/no-go verdict recorded — v1.3 (Phase 26, TSPIKE-02 — verdict: NO-GO)
- ✓ A Scala 3 sbt project adds a single `addSbtPlugin(...)` line and its plain Kotlin dependencies are
  automatically substituted with Kettle-derived jars on BOTH `Compile`- and `Runtime`-scoped classpaths —
  v1.3 (Phase 27, SBT-01)
- ✓ The derived jar for a given `(jar content hash, Kettle version, Scala version)` is generated once and
  cached — a second consecutive build is a no-op — v1.3 (Phase 27, SBT-02)
- ✓ Kettle's own tool dependencies never leak onto the host build's or a neighboring plugin's classpath;
  derivation runs via a genuine forked subprocess, never sbt's in-process `run`-task shortcut — v1.3
  (Phase 27, SBT-03)
- ✓ Real published `io.arrow-kt:arrow-core`, consumed via the sbt plugin, compiles and executes on a real
  JVM — v1.3 (Phase 27, SBT-04)
- ✓ A Scala 3 Mill module mixes in one trait and its plain Kotlin `mvnDeps` are automatically substituted
  with Kettle-derived jars on BOTH `compileClasspath` and `runClasspath` targets — v1.3 (Phase 28, MILL-01)
- ✓ The derived-jar-producing Mill target returns a `PathRef` and participates correctly in Mill's own
  content-hash task caching — v1.3 (Phase 28, MILL-02)
- ✓ Real published `io.arrow-kt:arrow-core`, consumed via the Mill plugin, compiles and executes on a real
  JVM — v1.3 (Phase 28, MILL-03)
- ✓ Kettle's documentation states the honest scala-cli answer — no automatic in-process integration exists
  (no post-resolution extension point), with the concrete `scala-cli export --sbt|--mill` redirect proven
  end-to-end against the real sbt/Mill plugins — v1.3 (Phase 29, SCALACLI-01)
- ✓ A genuinely corrupted derived classfile (`WebSocketListener.class`, real bytecode corruption crashing
  scalac's own classfile reader) is root-caused and fixed — v1.4 (Phase 30, CORRUPT-01/02)
- ✓ Kotlin `data object` (the zero-constructor-param singleton variant of `data class`) derives correctly
  — v1.4 (Phase 31, DATAOBJ-01/02)
- ✓ `okhttp3.RequestBody`'s full overloaded `create(...)` factory cluster is callable end-to-end (a
  `kotlin.ByteArray` parameter no longer poisons Scala overload resolution for its whole method name),
  and concrete open methods with real default bodies are no longer wrongly marked abstract in derived
  TASTY — v1.4 (Phase 32, BYTEARRAY-01/02, ABSTRACT-01/02)
- ✓ Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is replicated by Kettle's
  derivation — v1.4 (Phase 33, MULTIFILE-01/02)
- ✓ `examples/consumer-showcase/` uses FOUR real, unmodified Kotlin libraries (Arrow, http4k,
  kotlinx-datetime, OkHttp) end-to-end, zero Kettle involvement in their own builds — v1.4 (Phase 34,
  EXAMPLE-01)
- ✓ The "A1" TASTY tag-confusion family (`APPLIEDtpt`/162 vs `APPLIEDtype`/161) is fixed across all four
  real call sites in `Scala3TreePickler`, and `examples/consumer-showcase`'s http4k dispatch uses the real
  `bind`/`routes` DSL — v1.4 (Phase 34.1, A1FIX-01/02)
- ✓ The Scala 3 test matrix is current with Scala 3.9.0 LTS (`3.8.4 → 3.9.0` latest leg, `3.3.8` LTS floor
  unchanged), with the entire v1.4 engine-fix surface re-validated on the new matrix — v1.4 (Phase 35,
  SCALA39-01/02)
- ✓ `DerivedJarAssembler.assembleFromModule`'s emit loop isolates one throwing unit as a located skip
  instead of aborting the whole jar — v1.5 (Phase 36, ROBUST-01)
- ✓ http4k `Lens` API's `owner = null` emission bug fixed — v1.5 (Phase 37, LENS-01)
- ✓ `FBOUNDED_METHOD_TYPE_PARAMETER` module-facade forwarder erasure mismatch fixed — v1.5 (Phase 37,
  FBOUND-01)
- ✓ `@JvmField`-hoisted companion constants (`Status.OK` etc.) and invoke-style/`create(...)` companion
  factories (`Response`) get real, reachable classfile backing — v1.5 (Phase 38, COMPANION-01/02)
- ✓ Kotlin's internal `$default`/`OverloadMarker` default-parameter convention derives a Scala-callable
  form — v1.5 (Phase 39, DEFAULTBRIDGE-01) — proven against real kotlinx-datetime `atStartOfDayIn`/
  `toInstant`
- ✓ A `vararg` parameter of a generic array type (`kotlin.Array<T>`) is consumable from Scala using real
  `T*` varargs call syntax — v1.5 (Phase 40, VARARG-01) — via `@targetName`-disambiguated overloads
- ✓ A derived module-facade for `object X : SomeGenericSuperclass(...)` carries the real supertype instead
  of `java.lang.Object` — v1.5 (Phase 40.1, QUERYFACADE-01, inserted) — fixed a real measured `VerifyError`
- ✓ `docs/ARCHITECTURE.md`, `docs/USAGE.md`, `docs/MODULES.md` current through v1.5, naming all three
  generation paths, all four delivery layers, and all 12 real modules with zero omissions — v1.6 (Phase 42,
  DOCS-01/02/03)
- ✓ `docs/FEATURE_PARITY.md` gains a grounded two-table feature-parity view (57-row supported, 38-row
  unsupported/deferred), every citation resolving to a real evidence file or source path — v1.6 (Phase 43,
  DOCS-04/05)
- ✓ The milestone-end blanket gate runs as one `check` per Scala leg instead of 8 module commands + root
  `check`, both legs concurrent in isolated git worktrees — v1.6 (Phase 44, SPEED-01/02)
- ✓ The `TargetNameSpikeTest`/`DerivedTastyLoadSweep` flake fixed at its root cause (lazy-singleton reader
  scoped per test class, not per JVM) — v1.6 (Phase 45, SPEED-03)
- ✓ JUnit5 parallel test execution enabled for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`,
  a real win proven conditional on JVM architecture (native aarch64 vs. x86_64-under-Rosetta), zero repo
  diff — v1.6 (Phase 47, SPEED-04, gap-closure after Phase 45 left it honestly Pending)
- ✓ Gradle `configuration-cache` enabled and verified compatible project-wide — the deeper
  `kettleConsumerTool` store-time-resolution incompatibility fixed at its root (deleted, replaced by
  test-execution-time resolution), persistent opt-in proven via a real both-legs gate + genuine cache
  reuse — v1.6 (Phase 48, SPEED-05, gap-closure after Phase 45 left it honestly Pending)
- ✓ `dotc` `Context` reuse spiked for `ScalaOracle`, canary-gated, single test class scope — verdict
  **NO-GO** (both canaries RED under reuse on both Scala legs), mechanism not applied repo-wide — v1.6
  (Phase 46, SPEED-06) — the gate firing correctly is the requirement's own satisfaction condition
- ✓ Both front-ends detect Kotlin `suspend fun` via a new `KFunctionDecl.isSuspend` field instead of
  silently discarding the signal — v1.7 (Phase 49, SUSPEND-01)
- ✓ New `kettle-runtime` Scala 3 module provides real `Continuation[T]`/`COROUTINE_SUSPENDED` bindings (not
  reimplementations — bound to the real `kotlin.coroutines` types via `MethodHandles`), zero
  `kotlinx-coroutines` on any classpath — v1.7 (Phase 50, SUSPEND-06)
- ✓ `kettle-runtime`'s `Future.fromSuspend` adapter drives a raw CPS call to completion, correctly
  distinguishing "did not suspend" vs. "did suspend, resumed later," propagating failure on both the
  synchronous-throw and post-suspension `resumeWith(Result.failure(...))` paths — v1.7 (Phase 50, SUSPEND-07)
- ✓ A plain top-level/member `suspend fun` derives a Scala 3 facade matching the real compiled JVM ABI
  (`Continuation[T]` trailing `using` param, `T | COROUTINE_SUSPENDED` union return) — v1.7 (Phase 51,
  SUSPEND-02)
- ✓ Suspend extension functions compose EXT-01/02's receiver-as-leading-param with the trailing
  `Continuation` `using` param — v1.7 (Phase 52, SUSPEND-03)
- ✓ Suspend class/interface members (concrete, abstract, interface default methods, open/override virtual
  dispatch) work identically to the top-level case — v1.7 (Phase 53, SUSPEND-04)
- ✓ Overloaded suspend/non-suspend pairs sharing a declared name derive as two distinguishable,
  independently callable Scala members — v1.7 (Phase 54, SUSPEND-05)
- ✓ Real end-to-end proof: a purpose-built, honestly-labeled Kotlin fixture compiled, derived, and called
  from real Scala 3 code, executed on a real JVM, exercising the fast path, genuine `suspendCoroutine`
  suspend/resume, and cross-thread failure propagation, on both Scala 3 matrix legs — v1.7 (Phase 55,
  SUSPEND-08)
- ✓ `Future.fromSuspend[T]` correctly unboxes Kotlin's real `Unit` singleton on the "did not suspend" fast
  path — v2.0 (Phase 56, RUNTIME-01)
- ✓ `JvmErasure.overloadKey` accounts for `Scala3DefDef.trailingUsingParam`, closing the suspend/non-suspend
  overload-key collision trap — v2.0 (Phase 56, ERASURE-01)
- ✓ Multiple all-interface upper-bound type parameters round-trip correctly through a real JVM execution —
  v2.0 (Phase 59, BOUNDS-01) — one named residual: interface-order mismatches against dotc's own
  lexicographic `erasedGlb` choice still fail to link, a structural dotc/kotlinc divergence
- ✓ F-bounded type parameters, class-level half (`class Sorter<T : Comparable<T>>`'s own self-reference) — a
  genuine dotc `[E046]` cyclic-reference crash fixed via a `TYPEREFsymbol`+prefix writer — v2.0 (Phase 60,
  BOUNDS-02 class-level half) — method-level half (kotlin-stdlib's own top-level `sorted`/`maxOf`/`minOf`
  reach) stays Pending, a genuinely open scope decision, see Active below
- ✓ A value class in generic/nullable/`Any` position, non-primitive underlying type, or nested inside
  another value class — v2.0 (Phase 62, VALCLASS-03)
- ✓ A value class implementing an interface (real `kotlin.time.Duration.compareTo`) — v2.0 (Phase 62,
  VALCLASS-04)
- ✓ `kotlin.Result` as a value-class parameter/return position, including suspend-facade interaction — v2.0
  (Phase 62.2, VALCLASS-05)
- ✓ A value class in a generic position (`List<UserId>`) / `class X : Interface<Concrete>` — v2.0 (Phase 61,
  VALCLASS-06)
- ✓ A value class's own ordinary member function with no real instance-dispatchable twin (real stdlib
  `Duration` arithmetic operators) — v2.0 (Phase 62.1, VALCLASS-07) — scope widened mid-phase (user decision)
  to also cover a value-class member with a real but name-mangled instance form (`Duration.compareTo`)
- ✓ A class implementing a generic interface with a primitive type argument boxes correctly at the
  override's return position (the "A10" generic-bridge boxing defect) — v2.0 (Phase 61, VALCLASS-08)
- ✓ Unsigned arithmetic (`+`/`-`/comparison) on `UInt`/`ULong`/`UByte`/`UShort` is semantically correct at
  sign-bit/high-bit boundaries, not just raw pass-through — v2.0 (Phase 63, UNSIGNED-01) — one permanent,
  disclosed residual: a Scala consumer's own direct-position comparison of two separately-erased UInt values
- ✓ Default argument values on abstract members (interface/abstract-class methods) — v2.0 (Phase 58,
  DEFARG-04)
- ✓ `PermittedSubclasses` captured by the consumer-side extractor is actually consumed for sealed-hierarchy
  exhaustiveness — v2.0 (Phase 58, EXTRACT-07)
- ✓ A nested plain (non-`data`) class's `val` property accessor name matches kotlinc's real compiled getter
  convention — v2.0 (Phase 58, FIDELITY-15)
- ✓ An inner class of a generic outer class is constructible from Scala on the consumer path — v2.0
  (Phase 61, INNER-02)
- ✓ Metals/BSP-export propagation for Kettle-derived runtime-backing symbols measured and verdicted — v2.0
  (Phase 57, METALS-01 — sbt native BSP GO, sbt Bloop GO, Mill BSP NO-GO)
- ✓ A uniform `kettle doctor`/`--dry-run` diagnostic subcommand across Gradle/sbt/Mill — v2.0 (Phase 58,
  DOCTOR-01)
- ✓ A dependency-version bump invalidates exactly the right Zinc per-file incremental-compilation targets,
  not just transform-cache granularity — v2.0 (Phase 57, DELIVER-02)
- ✓ scala-cli re-confirmed to have gained no post-resolution extension point since v1.3 — v2.0 (Phase 57,
  SCALACLI-02 — still out of scope, no forced implementation)
- ✓ Real compiled ABI shape for a suspend-function-TYPE parameter (`launch`/`async`/`Flow` builders),
  cross-build-tool artifact resolution, and a real `Job`-cancellation round-trip, all measured before any
  coroutines implementation — v2.0 (Phase 64, COROUTINES-01 ground-truth spike — GO verdict)
- ✓ A new, standalone `kettle-coroutines-runtime` module exposes real `Job`/`CoroutineScope`/`Deferred<T>`/
  `Dispatchers` to Scala 3 code, zero `checkRuntimePurity` change — v2.0 (Phase 65, COROUTINES-02) —
  engineering complete, targeted tests green both legs; full blanket-gate tick Pending (external Maven
  Central rate-limit condition, not a code defect)
- ✓ Scala code calls `launch`/`async` with a Scala-constructed suspend-shaped value (the reverse CPS
  bridge direction) — v2.0 (Phase 66, COROUTINES-03) — same Pending-gate status as COROUTINES-02
- ✓ Scala code collects a real Kotlin `Flow<T>` by implementing `FlowCollector<T>`, with a non-`reified`
  operator proven callable and a `reified` operator proven uncallable two independent ways — v2.0 (Phase 67,
  COROUTINES-04) — same Pending-gate status
- ✓ Structured concurrency and cancellation propagate correctly end-to-end, `CancellationException` never
  silently swallowed — v2.0 (Phase 68, COROUTINES-05) — blanket gate PASSED clean, first attempt, zero
  production code change anywhere (a flagged `Try`/`NonFatal` risk was measured and refuted, not fixed)
- ✓ A real, honestly-labeled milestone-acceptance proof for coroutines support (a purpose-built fixture,
  composing `launch`+a Scala-constructed `Flow`+cancellation in one coherent scenario) — v2.0 (Phase 69,
  COROUTINES-06)
- ✓ A real, unmodified `./gradlew` build of a real `kotlin("multiplatform") { jvm() }` module confirms
  `expect`/`actual` resolves away before either Kettle front-end observes it, and `isApplicable` correctly
  gates the `jvm()` compilation only — v2.1 (Phase 70, KMP-01)
- ✓ `actual class`/`fun`/`val`/`object`/`interface`/`annotation class` each derive correctly through
  `kettle-compiler-plugin`, one regression fixture per kind — v2.1 (Phase 72, KMP-02) — `annotation class`
  proven as exact parity with a plain-JVM control (Kettle never derives `.tasty` for any annotation class)
- ✓ `actual typealias` derives correctly through both `kettle-metadata-frontend` and `kettle-compiler-plugin`
  (reuses the existing TYPEALIAS-01/02 mechanism verbatim) — v2.1 (Phase 72, KMP-03)
- ✓ An `actual fun`'s expect-side-only default parameter value is correctly reflected in the derived facade
  — v2.1 (Phase 71, KMP-04) — the requirement's own premise measured FALSE: kotlinc's own
  `FunctionDefaultParametersActualizer` already backfills it, zero Kettle code change
- ✓ An `actual typealias` to a generic platform class preserves the alias's own name in the derived Scala
  facade, not the expanded platform class's name — v2.1 (Phase 71, KMP-05) — new, jar-local-scoped
  `KmType.abbreviatedType` handling in `kettle-metadata-frontend`; proven against a synthetic fixture (the
  real published `kotlinx-atomicfu-jvm:0.33.0` no longer has this exact alias shape)
- ✓ Real published Kotlin Multiplatform libraries (`kotlinx-atomicfu`, `kotlinx-serialization-core`,
  `ktor-client-core`, plus a re-check of `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm`) consumed
  end-to-end with zero `expect`/`actual`-specific defect — v2.1 (Phase 72, KMP-06) — found and fixed one
  masked general gap (dotted `X.common.kt` source-file facade names)
- ✓ `PROJECT.md`'s Out of Scope KMP bullet replaced with the measured JVM-actual-only scope statement; the
  `expect class` + companion-object collision risk (KT-59644) documented as investigated and cleared — v2.1
  (Phase 73, KMP-07)
- ✓ A real, measured (not reasoned-from-docs) GO/NO-GO verdict on whether `kettle-compiler-plugin` compiles
  and its kctfork differential suite passes against real Kotlin `1.9.25`/`2.0.21` compiler coordinates — v2.2
  (Phase 74, KSPIKE-01..05 — verdict: NO-GO, scoping Phase 76's real required work precisely)
- ✓ `gradle.properties` carries representative Kotlin-line keys (`kettleKotlinLine19Version`/
  `kettleKotlinLine20Version`) driving only consumer-path skew-fixture production and kctfork pinning,
  leaving `kettleKotlinVersion` (Kettle's own build-time pin) untouched — v2.2 (Phase 75, KOTVER-01)
- ✓ `kettleKotlinVersion`/kctfork bumped to the current verified latest patch in lockstep — v2.2 (Phase 75,
  KOTVER-02)
- ✓ A CI/test mechanism drives, per Kotlin line, both the consumer-path skew-fixture tests and the
  compiler-plugin's kctfork-driven differential tests, crossed with the existing Scala LTS/latest dimension,
  zero hardcoded version literals — v2.2 (Phase 75/76, KOTVER-03)
- ✓ The anti-hardcode CI guard extended to every new Kotlin-version-list entry — v2.2 (Phase 75, KOTVER-04)
- ✓ Each Kotlin line's input-side tests run via the appropriate out-of-process/kctfork mechanism, never a
  `-PkotlinVersion`-parameterized full rebuild and never `blanket-gate.sh` — v2.2 (Phase 75/76, KOTVER-05)
- ✓ Each Kotlin line's test coverage includes a curated fixture per major construct category (data class,
  sealed hierarchy, generics, suspend fn, value class, KMP expect/actual) — v2.2 (Phase 75, KOTVER-06)
- ✓ `kettle-compiler-plugin`'s `gradle/libs.versions.toml` `kctfork` entry made matrix-indexed per Kotlin
  line (`kctfork-core-kt19`/`-kt20`), Kettle's own build still compiling against its single current pin
  — v2.2 (Phase 76, KPLUG-01)
- ✓ `kettle-compiler-plugin`'s IR-extraction logic made tolerant of each target embedded compiler's IR API
  shape via a one-file-per-symbol compat seam (`src/compatKt19`/`compatKt20`/`compatPre22`/`compatKt24`),
  scoped exactly to the measured symbol families — v2.2 (Phase 76, KPLUG-02)
- ✓ The compiler-plugin's acceptance/differential test suite runs and passes against all three target Kotlin
  lines, including a real fix for the classpath/stdlib-metadata-ceiling finding — v2.2 (Phase 76, KPLUG-03)
  — fixed on the first real attempt, zero escalation; disclosed-subset counts 601/601 (default),
  514/514 (`testKt19`), 528/528 (`testKt20`)
- ✓ `kettle-testkit`'s consumer-path skew-fixture mechanism extended from 2 to 3 real kotlinc versions via
  the existing out-of-process `JavaExec` invocation, zero kctfork dependency — v2.2 (Phase 75, KSKEW-01)
- ✓ The Kotlin-line × Scala-line test matrix runs with a documented Maven Central 429 mitigation (combined
  invocation, per-ref concurrency group, per-leg stagger), wired into the existing per-Scala-leg CI job rather
  than a new YAML matrix axis — v2.2 (Phase 77, KGATE-01) — real GitHub Actions run not yet observed (user
  chose local CI-equivalent evidence only at the closing checkpoint)
- ✓ GitHub Actions concurrent-job quota confirmed sufficient for the finalized job count (measured
  `PEAK_PER_RUN=1`/`WORST_CASE_PER_RUN=2` against the 20-job Free-tier floor) — v2.2 (Phase 77, KGATE-02)
- ✓ A documented, user-facing compatibility table (`docs/COMPATIBILITY.md`) states exactly which Kotlin/Scala
  combinations are tested, with a "representative line" definition that never calls `1.9.x`/`2.0.x`
  "currently maintained," enforced by a CI drift guard — v2.2 (Phase 77, KDOC-01)
- ✓ A Kettle-derived member typed `KFunction[0-9]+<...>` maps to a valid, resolvable TASTY type reference —
  collapsing to the real, arity-less `kotlin.reflect.KFunction<R>` via one general regex rule, mirroring the
  existing `isKotlinFunctionType` mechanism almost verbatim, proven on both the compiler-plugin and
  consumer-metadata-frontend paths — v2.3 (Phase 78, KREFLECT-01) — an unplanned but necessary second fix
  was required and delivered in `kettle-metadata-frontend/MetadataTypeMapper.kt` (the same bug shape on an
  independent generation path, not anticipated by the original research)
- ✓ A permanent acceptance test proves `KProperty0/1/2`/`KMutableProperty0/1/2`/`KClass`/`KCallable`-typed
  Kettle members already flow through the existing generic type-mapping fallthrough correctly on both
  generation paths, zero mapper code change needed — v2.3 (Phase 78, KREFLECT-02)
  — `KReflectTypeAcceptanceTest.kt`
- ✓ A permanent acceptance test proves a real Scala 3 consumer can call the full, rich `kotlin-reflect`
  introspection surface (`KClass.members`, `KCallable.parameters`/`.returnType`, `.call(...)`/`.callBy(...)`)
  against a genuinely Kettle-derived class when `kotlin-reflect.jar` is present, and that it throws
  `KotlinReflectionNotSupportedError` when absent — v2.3 (Phase 78, KREFLECT-03) —
  `KReflectRichSurfaceAcceptanceTest.kt` + a new `kotlinReflectProbe` Gradle detached configuration
- ✓ `docs/USAGE.md` documents the measured `kotlin-reflect` per-operation boundary and that a Scala consumer
  wanting the rich introspection surface must add `org.jetbrains.kotlin:kotlin-reflect` as an ordinary
  dependency — v2.3 (Phase 79, KREFLECT-04)
- ✓ `docs/FEATURE_PARITY.md`'s "Reflective callable and property references" row corrected to the measured
  per-operation boundary instead of a blanket "separate and heavier mechanism" framing, via a surgical
  `git update-index --cacheinfo` commit that preserved the project owner's unrelated pending edit to that
  file byte-identical — v2.3 (Phase 79, KREFLECT-05)
- ✓ `org.http4k.lens.Path.of(...)`'s companion-factory construction no longer throws `NoSuchMethodError` at
  real JVM execution — v2.4 (Phase 80, PATHOF-01) — a fourth, last-resort super-ctor-arg candidate tier
  (`ClassFileEditor.SuperCtorArg.HostPrivateField`, a reflective private-field read) wired into
  `ModuleFacadeRuntimeBacking.getterSourcedSuperInit`; `examples/consumer-showcase` now exercises a real,
  constructed, extracting `Path` lens end-to-end
- ✓ `json(WsMessage.Companion)` no longer crashes with an any-candidate-forces-completion failure — v2.4
  (Phase 81, JSONCOMPLETION-01) — `KotlinToScala3Mapper.withCompanionHandle` declares a member-less nested
  class plus a field-backed `val` for every top-level class/interface/data-class companion, so
  `Owner.Companion` resolves in both type and value position and erases to the real `Owner$Companion`;
  found and fixed two further runtime-backing bugs along the way (`CaseClassRuntimeBacking`'s missing
  `fieldForwarders` wiring, and two separate ctor-sibling shapes shadowing module-facade super-init)
- ✓ A Kotlin package-facade member whose signature default-argument-bridges to a
  `kotlin.jvm.functions.FunctionN` parameter resolves its real runtime-backing overload — v2.4 (Phase 82,
  ARROWFACADE-01) — `RuntimeBackingSpec.Companion.buildDefaultForwarder` now interleaves a non-trailing
  dropped default parameter at its true original position (the same mask-driven walk
  `DefaultForwarderRuntimeBacking.emitBody` already used), fixing Arrow's `MemoizedDeepRecursiveFunction`;
  the milestone's own scoping correctly narrowed this to ONE of four originally-grouped symptoms, the other
  three recorded as distinct, measured `docs/FEATURE_PARITY.md` gaps rather than folded in
- ✓ A `@JvmInline value class` in an `Any`-typed direct function position is consumable from a real Scala 3
  caller instead of refused, and a nullable value-class position is fully constructible — v2.5 (Phase 83,
  VALCLASS-09)
- ✓ A NESTED value-class chain with an interface-implementing intermediate level is consumable from a real
  Scala 3 caller instead of refused — v2.5 (Phase 83, VALCLASS-11)
- ✓ A value class in a class-member, property, or constructor-parameter position is consumable from a real
  Scala 3 caller — v2.5 (Phase 84, VALCLASS-13) — a new `VALUE_CLASS_ERASURE_BRIDGE` root-direct forwarder
  plus a `PlainAccessor` mangled getter/setter fallback; this was a genuine refusal, not just an
  unmeasured claim
- ✓ A bounded type parameter used as a `vararg` element type erases to its real bound instead of `Object`
  — v2.5 (Phase 85, VARARG-02) — unblocked Arrow's `Comparison.sort` family
- ✓ `Nothing` in a derived function's parameter or return forwards to kotlinc's real `java.lang.Void` host
  erasure while the Scala-facing facade keeps `scala.runtime.Nothing$`, bridged with a `CHECKCAST` — v2.5
  (Phase 86, ERASURE-02) — unblocked parts of Arrow's `Raise` DSL (`RaiseKt.getValue`/`RaiseContextualKt.raise`)
- ✓ Any non-empty subset of a method's or primary constructor's non-trailing default-valued parameters,
  optionally with a trailing suffix, can be omitted from a real Scala 3 caller by name or position — v2.5
  (Phase 87, DEFARG-06) — the mapper's overload-enumeration loops generalized under a 64-candidate budget;
  zero runtime-backing changes needed (already mask-generic)
- ✓ Arrow's `Raise` DSL (`either`/`ensure`/`raise`/`recover`) is usable end-to-end from a real Scala 3
  caller against real published Arrow — v2.5 (Phase 88, RAISE-01) — zero engine change; `either`/`recover`
  are plain extension functions, not context-parameter-based, needing only an un-annotated lambda literal
  and explicit type arguments for `recover`'s overload family from the Scala caller
- ✓ Arrow's `Raise`-DSL `kotlin.Result`-direct-position call sites (`result`/`toResult`/`bind`) are off the
  derivation skip list and execute correctly from a real Scala call — v2.5 (Phase 88, VALCLASS-12) — the
  direct box bridge (`RuntimeBackingSpec.buildDirectBoxBridge`) now covers a function's context parameters
  and extension receiver via a new `Scala3DefDef.directBridgeReceiver` marker, not only its own
  parameters/return
- ✓ The final 10-library v2.6 sweep candidate list is locked, cross-checked against every library already
  real-library-validated, each resolving to its correct `-jvm`/variant-selected artifact via a real Gradle
  resolution spike — v2.6 (Phase 89, COMMUNITY-01)
- ✓ A single shared per-library acceptance template (floor + construct-category scaling + 4-way failure
  taxonomy) is locked before any sweep wave starts, with the Rule-1/Rule-3 auto-fix override in place —
  v2.6 (Phase 89, COMMUNITY-02) — `89-ACCEPTANCE-TEMPLATE.md`
- ✓ `kotlinx-serialization-json` real-derives and passes 8/8 sealed-polymorphic-JSON value assertions, both
  Scala matrix legs — v2.6 (Phase 90, COMMUNITY-03) — measured PARTIAL: a `Json.Default` name collision and
  a `JsonObject.get` interface-delegation gap disclosed, neither blocking the 8 core assertions
- ✓ `jackson-module-kotlin` real-derives and passes 8/8 reflective default-aware construction assertions —
  v2.6 (Phase 90, COMMUNITY-04) — measured PARTIAL: the entire reified `readValue<T>` family disclosed as
  the permanent `REIFIED_TYPE_PARAMETER` boundary
- ✓ `moshi-kotlin`'s outcome is measured and honestly disclosed per the 4-way failure taxonomy — v2.6
  (Phase 90, COMMUNITY-05) — measured BLOCKED: `DerivedJarAssembler.assemble` itself throws before
  returning a report for this jar, a whole-jar derivation abort disclosed as a Known gap
- ✓ `exposed-core`'s delegated-property/receiver-lambda/operator-overloading DSL is measured and honestly
  disclosed — v2.6 (Phase 90, COMMUNITY-06) — measured PARTIAL: only the `QueryBuilder` receiver-lambda DSL
  call passes untouched; any `Table` subclass and any `ComparisonOp` upcast fail to compile, both disclosed
- ✓ `kotlinx-collections-immutable`'s persistent-collection builder DSLs are measured and honestly
  disclosed — v2.6 (Phase 91, COMMUNITY-07) — measured PARTIAL: 4/8 assertions pass; the other 4 trace to
  one systemic root cause (any member inherited ONLY via an unresolved `kotlin.collections.*` supertype
  classifier is invisible to a Scala consumer), disclosed, not fixed
- ✓ `kotlin-logging`'s reified-inline-function boundary is re-measured and honestly disclosed — v2.6
  (Phase 91, COMMUNITY-08) — measured PARTIAL: 6/6 planned assertions pass (the stale "reified" framing
  corrected — zero reified declarations exist in this jar's public API as of 8.0.4); the PARTIAL verdict is
  driven by one incidentally-found gap instead — assigning a derived `object`'s mutable `var` property from
  Scala 3 crashes `scalac` with an internal compiler assertion, disclosed, not fixed
- ✓ `kotlinx-html`'s canonical receiver-lambda DSL is measured and honestly disclosed — v2.6 (Phase 91,
  COMMUNITY-09) — measured PARTIAL: only 2/6 assertions pass by bypassing the library's own DSL entirely;
  that DSL is unreachable from Scala for three independent, precisely measured reasons, all disclosed
- ✓ `koin-core`'s expected reified-refusal outcome is measured and disclosed with exact refused call sites
  named — v2.6 (Phase 91, COMMUNITY-10) — measured PARTIAL: all seven expected reified refusals confirmed
  by name, 4/4 floor assertions pass via the real non-reified path; two further gaps found and disclosed
- ✓ `kotlinx-coroutines-core` re-measured under v2.6's harsher real-value-asserted bar through
  `kettle-coroutines-runtime` — v2.6 (Phase 92, COMMUNITY-11) — measured FULL PASS: version-catalog pin
  reconciled 1.8.0 → 1.11.0, existing 5-file/15-test suite re-ran identically, zero new skip/refuse/failure
- ✓ `kotlinx-datetime` re-measured against its current, API-drifted (`kotlin.time`-based) release — v2.6
  (Phase 92, COMMUNITY-12) — measured FULL PASS: the drifted `Instant`/`Clock` construction round trip
  passes cleanly; the one open question (mangled `Instant.plus`/`minus` reachability) is a disclosed
  Scala 3/dotty codegen limitation, not a Kettle gap
- ✓ Every COMMUNITY-03..12 finding disclosed in `docs/FEATURE_PARITY.md` as a Known gap, not fixed inline;
  a dedicated cross-library collision check and one reserved full blanket-gate run both confirm zero
  regression — v2.6 (Phase 93, COMMUNITY-13) — confirmed: all 12 disclosures re-confirmed present,
  `AllLibrariesCollisionTest.kt` found zero package-namespace collision across all 9 derivable libraries,
  the blanket gate held at exactly the 3 corrected pre-existing failure clusters, and a two-step
  zero-engine-fix verification across the whole milestone range found exactly 3 pre-existing-bug-fix
  commits and zero sweep-disclosure fixes
- ✓ `kettle-testkit`'s shared `ConsumerJarOracle.kotlinStdlibJar` helper resolves the real published stdlib
  jar instead of `kettle-runtime`'s own derived copy — v2.7 (Phase 94, TESTINFRA-01)
- ✓ `kettle-runtime`'s derived-stdlib `kotlin.collections.ArrayDeque`/`AbstractMutableList` self-consistency
  restored, closing the `IncompatibleClassChangeError` confirmed recurring across two v2.6 sweep waves —
  v2.7 (Phase 94, STDLIB-01)
- ✓ A bare, qualified, or explicitly-imported reference to `kotlinx.serialization.json.Json.Default` is
  reachable from a real Scala 3 caller — v2.7 (Phase 95, SERFIX-01)
- ✓ `JsonObject`'s Map-style element access (`get`/`containsKey`/`size`), inherited via Kotlin interface
  delegation (`by`), is reachable from a real Scala 3 caller — v2.7 (Phase 96, SERFIX-02)
- ✓ A Scala subclass of exposed-core's derived `Table` compiles (dangling `UuidVersion` reference fixed) —
  v2.7 (Phase 97, EXPOSED-01)
- ✓ Upcasting a real exposed-core `Op<Boolean>` result to `ComparisonOp` compiles (dangling `OpBoolean/T`
  reference fixed) — v2.7 (Phase 97, EXPOSED-02)
- ✓ A real published jar whose every class is plain (no constructor property, companion, enum, or
  default/operator member) derives without `DerivedJarAssembler.assemble` aborting — v2.7 (Phase 98,
  REFLECT-01) — fixed moshi-kotlin's whole-jar derivation abort
- ✓ A member a Kotlin interface inherits only through an unresolved `kotlin.collections.*` supertype
  classifier is visible to a Scala consumer — v2.7 (Phase 99, COLL-01) — fixed kotlinx-collections-
  immutable's persistent-collection builder DSL invisibility
- ✓ A Kotlin `object` whose own members compile static-only, with zero instance-dispatchable form at any
  arity, gets a working runtime-backing forwarder — v2.7 (Phase 100, DI-01) — fixed koin-core's
  `KoinJavaComponent` gap
- ✓ Assigning a mutable `var` property on a Kettle-derived Kotlin `object` from Scala 3 no longer crashes
  `scalac` with an internal compiler assertion — v2.7 (Phase 101, LOGCRASH-01) — research-gated before the
  fix was attempted; confirmed a genuine Kettle-side bug, not an upstream `scalac`/Dotty limitation
- ✓ `kotlinx-html`'s duplicate-toplevel-definition collision is resolved for nearly every generated tag
  name via a new `mergeCrossFileToplevelCollisions` mapper pass — v2.7 (Phase 102, HTMLDSL-01)
- ✓ A hyphenated Kotlin source-file name's derived package-object backing class is sanitized the same way
  kotlinc sanitizes it (hyphen to underscore) — v2.7 (Phase 102, HTMLDSL-02)
- ✓ `kotlinx-html`'s generic-receiver default bridges (`html`/`body`/`div`/`p`/`htmlObject`/`htmlVar`)
  resolve correctly against the real published jar — v2.8 (Phase 103, HTMLDSL-03) — measured reach far
  broader than previously known: all ~98 kotlinx-html tag-builder functions, plus exposed-core, koin-core,
  and kotlin-logging
- ✓ A directly-constructed `HTML` receiver reaches `body` — star-projected type arguments now kept as their
  sound substitute on both the metadata and IR producer paths — v2.8 (Phase 104, HTMLDSL-06) — measured
  across 581 substituted star slots in 11 outer classifiers across 7 real libraries
- ✓ A name colliding between a top-level property and a top-level function across files merges by erased
  signature instead of being refused — v2.8 (Phase 105, HTMLDSL-05) — reaches ktor-client-core's SSE and
  kotlinx-serialization-core's `EmptySerializersModule` beyond the synthetic fixture
- ✓ `kotlinx-html`'s `html` block overload (`FIDELITY-01`) and the curried-call-shape mechanism that
  generalizes it — Kettle's default-argument-overload derivation now generates trailing-block overloads
  with declared-first collision precedence — v2.8 (Phase 106, HTMLDSL-04, narrowed per its own pre-
  authorized scope note)
- ✓ `kotlinx-datetime`'s `UtcOffset` and `ktor-client-core`'s `HttpClient` co-located-name reachability,
  previously unmeasured — v2.8 (Phase 107, DATETIME-01) — measured and confirmed both non-defects, with
  permanent regression coverage pinning the result
- ✓ Kotlin 2.4.x tested as its own permanently frozen representative line (`testKt24`), independent of
  wherever the "current line" moves next — v2.9 (Phase 109, KTMATRIX-01)
- ✓ Kotlin 2.1.x tested as a new representative line (`2.1.21` + kctfork `0.7.1`) — v2.9 (Phase 110,
  KTMATRIX-02)
- ✓ Per-line Gradle wiring in `kettle-compiler-plugin/build.gradle.kts` collapsed from hand-duplicated blocks
  into one shared, parametrized `registerKotlinLineTestTask` function — v2.9 (Phase 110, KTMATRIX-05)
- ✓ Kotlin 2.2.x tested as a new representative line (`2.2.21` + kctfork `0.9.0`), with an explicit,
  documented decision on threading `-Xcontext-parameters` per line — v2.9 (Phase 111, KTMATRIX-03)
- ✓ Kotlin 2.3.x tested as a new representative line (`2.3.21` + kctfork `0.12.1`), reusing Phase 111's
  opt-in-flag decision verbatim rather than re-litigating it — v2.9 (Phase 112, KTMATRIX-04)
- ✓ CI's grep-assertion gates widened to enforce every tested Kotlin line (not just a subset) — v2.9
  (Phase 113, KTMATRIX-06)
- ✓ `docs/COMPATIBILITY.md`'s table reflects real, measured pass/exclude counts for all 7 lines — v2.9
  (Phase 113, KTMATRIX-07)
- ✓ Stale version references corrected (`docs/COMPATIBILITY.md`'s "current line" row,
  `printResolvedVersions` worked example) — v2.9 (Phase 108, KTMATRIX-08)
- ✓ The current-line kctfork/Kotlin version skew (kctfork `0.14.0`'s unforced `kotlin-compiler-embeddable
  2.4.20` alongside the pinned `kotlin-compiler 2.5.0-Beta2`) honestly disclosed — v2.9 (Phase 113,
  KTMATRIX-09)
- ✓ `KFunctionDecl.toScala3` and `resolveNameCollision` split into named cohesive helpers, zero behavior
  change — v2.10 (Phase 115, REFACTOR-01; Phase 117, REFACTOR-07)
- ✓ `KClassDecl.mapClassDef`/`mapTopLevelClass`'s CLASS/INTERFACE branch split into named helpers, and
  `ClassDefMapping.kt` (1126 lines) split into three files under ~390 lines each — v2.10 (Phase 116,
  REFACTOR-02/REFACTOR-03; Phase 118, REFACTOR-08)
- ✓ `Scala3ObjectDef.moduleClass`'s paired/standalone nested-object blocks unified, and `extractClass` split
  into named helpers on both the IR and metadata front ends — v2.10 (Phase 119, REFACTOR-04/05/06)
- ✓ `outerParamName`/`OUTER_BASE_NAME`, `splitClassName`, and the 6 duplicated `deriveRecording` test-harness
  sites unified into shared helpers; the Mirror-surface-synthesis and collision-merge companion blocks each
  extracted into one shared helper — v2.10 (Phase 114, DEDUP-01/02/05; Phase 116, DEDUP-03/04)
- ✓ `Scala3TypeRef.isScalaArray` replaces 3 raw structural "is this `scala.Array[_]`" checks, closing
  `JvmErasure.kt`'s latent missing-package-check gap as a disclosed side effect; named ASM access-flag
  predicates replace 7 raw bit-tests in `kettle-metadata-frontend` — v2.10 (Phase 120, HELPER-01/02/03)
- ✓ Refactor-history/version-citation comments rewritten to state only the current rule, and repetitive
  per-field/per-call-site KDoc volume trimmed — comment-only diffs, zero code/assertion-line changes — v2.10
  (Phase 121, COMMENT-01/02/03)
- ✓ Whole-milestone scope guard and full-module before/after re-run confirm the entire v2.10 diff is
  behavior-preserving, with a concurrent peer session's `f06e4903` ASM-wrapper migration disclosed and
  excluded by SHA — v2.10 (Phase 122)
- ✓ `AnnotationNode.value`/`annotationValue` extraction (9 sites/8 files), `METADATA_DESC` (11 files), and
  21 real `URLClassLoader(` construction sites/15 files (14 routed through a new `urlClassLoaderOf`
  factory; 6 in the concurrent ASM-migration zone deferred) each consolidated into one shared
  helper/constant/factory — v2.11 (Phase 123, DEDUP-01/02/04)
- ✓ `jvmOwnerIsStatic`'s contract declared once on a new sealed interface `Scala3JvmBackedMember`,
  `ModuleMapping.kt`'s 6 facade-name re-derivation sites switched to reuse `facade.fullName`, and the
  package/simple-name join logic consolidated into one shared helper — v2.11 (Phase 124, DEDUP-03/07/08)
- ✓ `Scala3TypeRef` remodeled from one flat data class with nullable fields and 4 `require()`s into a
  sealed hierarchy (`TopLevel`/`TypeParam`/`Nested`/`Alias`), structurally eliminating all 5
  `ref.packageName!!`/`owner.packageName!!` sites in `Scala3TreePickler.kt` — v2.11 (Phase 125,
  INVARIANT-01)
- ✓ 5 deeply-nested anonymous-object/lambda call chains in `ClassFileFacts.kt`, `KotlinJarClassifier.kt`,
  `DerivedJarAssembler.kt`, and `ModuleMapping.kt` decomposed into named helper functions, no single scope
  holding more than one anonymous-object override — v2.11 (Phase 126, CALLBACK-01-05)
- ✓ The 4 remaining independent modeling-gap `!!`/`requireNotNull` sites in `Scala3TastyEmitter.kt`,
  `NestedClassRouting.kt`, `VarargOverloadDisambiguation.kt`, and `Scala3TypeMapping.kt` closed via named
  reasons, captured values, or a merged `UnrepresentableInfo` helper — v2.11 (Phase 127, INVARIANT-02-05)
- ✓ 2 duplicated Gradle build-script blocks consolidated into shared `buildSrc` helpers,
  `DeriveKettleJar.kt` annotated `@CacheableTask` and FROM-CACHE-proven, `FunctionMapping.kt`'s
  `isUnaryAlias` raw check replaced by a named `isUnaryOperatorAliasName` extension, and comment
  count/length reduced at the 15 cited worst-offender sites — v2.11 (Phase 128,
  DEDUP-05/06/BUILD-01/HELPER-01/COMMENT-01)
- ✓ `RuntimeBackingPass.kt`'s single 385-line, 10-nesting-level `run()` decomposed into 12 named
  `private fun apply<Variant>` functions, one per sealed-subtype branch, no 10-level nesting surviving —
  v2.11 (Phase 129, DECOMP-01)
- ✓ Whole-milestone per-commit scope guard (128 commits, 0 unclassified) and 12-module + buildSrc
  before/after re-run confirm the entire v2.11 diff is behavior-preserving; 9 foreign/concurrent-session
  commits named by SHA, including the live session's own NES-literal-centralization refactor — v2.11
  (Phase 130)

### Active

<!-- v1.7's own target features are under "## Current Milestone: v1.7 Suspend Function Support" above. -->

**Surfaced by v2.9, not yet scoped to any milestone** (v2.9's own REQUIREMENTS.md "v2 Requirements"
section):
- [ ] KTMATRIX-10: grow the seven fixture construct categories themselves to cover 2.1.x-2.4.x's own new
  language/stdlib features (guard conditions, explicit backing fields, collection literals, the
  unused-return-value checker, etc.) — explicitly NOT version-matrix test-infra extension, new fidelity work
- [ ] KTMATRIX-11: pair a new kctfork release with Kotlin 2.5.x once one is published upstream, closing
  KTMATRIX-09's disclosed current-line skew for real — depends entirely on an external kctfork release, not
  Kettle's own work

**Resolved in v2.4**: the two companion-backing-family defects below were fixed — see Validated above
(PATHOF-01, Phase 80; JSONCOMPLETION-01, Phase 81).

**Not yet scoped to any milestone** — candidates surfaced from v1.5's own tech-debt review
(`.planning/milestones/v1.5-MILESTONE-AUDIT.md`), still open after v1.6/v2.4:
- [ ] EXAMPLE-02 itself (`Path.of()`/`Body.auto()`/the literal `toLocalDateTime` shape) — PARTIAL: the
  `Path.of()` half is resolved (PATHOF-01, Phase 80) and now exercised live in `examples/consumer-showcase`;
  the `json`/Jackson half's engine crash is independently fixed too (JSONCOMPLETION-01, Phase 81), but the
  showcase still does not adopt `http4k-format-jackson` — not because of the completion crash anymore, but
  because of a separate, disclosed package-object-per-jar collision between `http4k-core` and the
  transitively-resolved `http4k-realtime-core` (both contributing members to `org.http4k.routing`/
  `org.http4k.server`). Stays Pending for that reason alone
- [ ] QUERYFACADE-01's own fix constructed and proven (`lensProof`) but not wired into
  `examples/consumer-showcase`'s live request-dispatch path (`EventApi.handleList` still uses
  `Option(req.query(...))`) — a deliberate Phase 41 scope choice, worth revisiting if a future phase
  touches this example again

**Resolved in v2.0** (were surfaced by v1.7's own milestone audit, no longer Active): `kettle-runtime`'s
`Future.fromSuspend[T]` Unit-unboxing gap (RUNTIME-01, Phase 56) and `JvmErasure.overloadKey`'s suspend-
`using`-param exclusion (ERASURE-01, Phase 56) are both fixed — see Validated above.

**Not yet scoped to any milestone** — surfaced by v2.0's own milestone audit
(`.planning/milestones/v2.0-MILESTONE-AUDIT.md`):
- [ ] `BOUNDS-02` method-level F-bounds — scope decision revisited 2026-10-13 during v2.5 requirements
  review and corrected by direct verification: the real blocker is NOT a Kettle-side erasure bug (the
  "same erasure residual as BOUNDS-01" framing below this file previously carried was stale) — it's an
  upstream `scalac` limitation on inherited static members through a `@JvmMultifileClass` facade's
  package-private "part" classes, filed by the project owner at
  [scala/scala3#27176](https://github.com/scala/scala3/issues/27176), fixed upstream (PR #27178,
  merged 2026-09-30) but not yet in any released Scala version (milestoned `3.10.1`; confirmed the real
  repro still fails on the just-released `3.10.0` via a direct `scala-cli` compile). Per the user's own
  standing guidance (wait for upstream, don't build a workaround), stays Pending/Active until `3.10.1`
  ships — pulled back OUT of v2.5's scope (was briefly in it between this correction and the prior one)
- [ ] `COROUTINES-02`/`COROUTINES-03`/`COROUTINES-04` (Phases 65/66/67) — engineering complete, every
  SC-critical test green both Scala legs; blocked purely by an intermittent external Maven Central HTTP 429
  rate-limit condition on the full `blanket-gate.sh` regression script (`kettle-gradle-plugin:test`'s own
  nested build-tool subprocess tests specifically) — re-run `KETTLE_GATE_KEEP_WORKTREES=1
  ./scripts/blanket-gate.sh` once the condition clears to tick these
- [ ] `kettle-coroutines-runtime` is absent from `publishableModules` (found by v2.0's own integration
  checker) — mirrored by `kettle-runtime`'s own identical gap, so may be an intentional "bundled, not
  independently published" architecture rather than an oversight; not resolved either way, worth a deliberate
  decision before any external consumer needs the module standalone

**Not yet scoped to any milestone** — v2 requirements tracked in `.planning/milestones/v2.1-REQUIREMENTS.md`
(not carried into v2.1's own roadmap):
- [ ] `KMP-08`: `.klib` ingestion (reading JS/Native/metadata klibs to synthesize a Scala contract from the
  `expect` side directly) — a genuinely separate binary format/problem, architecturally a brand-new front-end
- [ ] `KMP-09`: Android (`.aar`) target support — a distinct KMP target with its own packaging and API-level
  desugaring wrinkles (e.g. real `java.time.Instant` desugaring below API 26), not named in v2.1's scope

**Not yet scoped to any milestone** — pre-existing documentation staleness, outside v2.1 Phase 73's own
narrow edit scope, explicitly flagged (not silently left) in `73-01-SUMMARY.md`:
- [ ] `docs/FEATURE_PARITY.md`'s "Deferred (explicit, with reasons)" table still calls Kotlin
  `suspend`/coroutines support "deferred" even though it shipped in v1.7/v2.0
- [ ] `docs/FEATURE_PARITY.md` cites a test file (`A1ClassLevelFBoundShapeAcceptanceTest.kt`) that does not
  exist in the repo, in an unrelated row outside the new Kotlin Multiplatform subsection

**Not yet scoped to any milestone** — surfaced/disclosed by v2.2's own phases, not fixed in-milestone:
- [ ] Production per-Kotlin-line compiler-plugin artifact delivery — a real external consumer building
  against Kotlin `1.9.x`/`2.0.x` does not yet get a matching published Kettle plugin jar; building/testing
  `mainKt19`/`mainKt20` inside this repo's own suite is not the same thing. Open user decision (Phase 76
  `deferred-items.md` item 2)
- [ ] `kettle-gradle-plugin:test`'s nested-subprocess Maven Central 429 hazard (bypasses `--offline`/cache
  entirely) — historically documented since v2.0, still unfixed; Phase 77's own mitigation targets only the
  new `testKt19`/`testKt20` ordinary-resolution path, a different mechanism
- [ ] A real GitHub Actions run of the finalized `testKt19`/`testKt20` CI wiring has not been observed — the
  user chose to close v2.2 on local CI-equivalent evidence only (local `master` was 376+ commits ahead of
  `origin/master`); push is user-controlled whenever observing the real run becomes worthwhile

**Not yet scoped to any milestone** — surfaced/disclosed by v2.3's own phases, not fixed in-milestone:
- [ ] `KTOOL-03`: a derivation-time or `kettle doctor` diagnostic hint when a derived class exposes a
  `KCallable`-family-typed member and the consumer's final runtime classpath is plausibly missing
  `kotlin-reflect` — research's own explicit recommendation was "a documentation note is sufficient"; stays
  deferred, not dropped, in case real user confusion ever surfaces it as worth building
- [ ] `examples/feature-showcase/README.md` line 43 still reads "separate, heavier mechanism" for the
  `KFunction`/`KProperty` row — the exact stale framing Phase 79 corrected in `docs/USAGE.md`/
  `FEATURE_PARITY.md`, but that file was outside KREFLECT-04/05's named scope; flagged by both
  `79-01-SUMMARY.md` and the v2.3 milestone audit's integration check

**Resolved in v2.5** (SHIPPED 2026-10-18, 8/8 requirements, 6/6 phases): `VALCLASS-09`/`11`/`13`,
`VARARG-02`, `ERASURE-02`, `DEFARG-06`, `RAISE-01`, `VALCLASS-12` — see Validated above. Full accounting of
what was already shipped vs. genuinely new: [`.planning/milestones/v2.5-REQUIREMENTS.md`](../.planning/milestones/v2.5-REQUIREMENTS.md)'s Scope Note.

**Not yet scoped to any milestone** — disclosed residuals from v2.5's own phases, not fixed in-milestone:
- [ ] A `Nothing`-typed Kotlin class/interface member (e.g. overriding Arrow's own `Raise<Error>.raise`)
  has no forwarder bridging the facade's `scala.runtime.Nothing$`-typed override descriptor to kotlinc's
  real `java.lang.Void`-typed host method — the package-facade `ERASURE-02` fix doesn't reach this shape
  (Phase 86/88 note)
- [ ] `ResultKt.flatMap` is genuinely runtime-backed (off the derivation skip list) but not independently
  callable from Scala — blocked by a Scala 3/Dotty cross-file toplevel-name collision between Arrow's
  `Either.kt` and `Result.kt` both declaring a top-level `flatMap` in package `arrow.core`, exposed by the
  `VALCLASS-12` fix and unrelated to Kettle's own runtime backing (Phase 88)
- [ ] `DEFARG-06`'s `copy()` partial-application path keeps its pre-existing narrower scope (trailing run +
  single non-trailing drop only) — the arbitrary-subset generalization only touched the mapper's function/
  constructor overload-enumeration loops, not `CaseClassSynthesis`
- [ ] A bounded vararg element + `Nothing`-typed parameter/return in the same signature, and a suspend
  forwarder with both a `Result`-direct-bridge parameter and a `Nothing`-typed parameter, are each
  confirmed structurally independent by code inspection but have no dedicated regression fixture
  (`v2.5-MILESTONE-AUDIT.md` tech debt)

**Not yet scoped to any milestone** — surfaced/disclosed by v2.4's own phases, not fixed in-milestone:
- [ ] sbt/Mill Arrow delivery-path validation (`SbtPluginArrowValidationTest`/`MillPluginArrowValidationTest`)
  blocked by a confirmed pre-existing, unrelated `kotlin-stdlib-2.4.0.jar` byte-identity mismatch between a
  Gradle-resolved probe and a live `repo1.maven.org` fetch inside the sbt/Mill subprocess — reproduces
  identically on the pre-Phase-82 base commit, so not a Phase 82 regression; the real sbt/Mill
  export/compile/run steps succeed before either test hits the unrelated assertion (Phase 82,
  `82-GATE-EVIDENCE.md`)
- [ ] No single compile unit / test exercises all three v2.4 fixes together (Path lens + JSON Companion +
  Arrow's `MemoizedDeepRecursiveFunction`) — flagged by the v2.4 milestone audit's integration check;
  non-trivial to add today without routing around the `http4k-format-jackson`/`http4k-realtime-core`
  package-merge collision above

**Resolved in v2.7** (SHIPPED 2026-10-24, 12/12 requirements, 9/9 phases): all the v2.6-disclosed items
below except the two permanent boundaries (`jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s
mangled-method reachability — see Out of Scope) — see Validated above for the full TESTINFRA-01/STDLIB-01/
SERFIX-01/02/EXPOSED-01/02/REFLECT-01/COLL-01/DI-01/LOGCRASH-01/HTMLDSL-01/02 accounting.

**Resolved post-v2.7** (2026-10-24, same day as close): `ArrowModuleCompileSmokeTest`'s Arrow coverage
ratchet baseline bump (34 → 33) — see Validated-adjacent fix below; not a milestone requirement, a direct
disclosed-tech-debt follow-up.
- ✓ `ARROW-COVERAGE-BASELINE.md`'s `emittedTastyCount` ratchet bumped from the stale 34 to the real measured
  33, re-confirmed via a fresh `ArrowModuleCompileSmokeTest` run (5/5 green) — Phase 102's cross-file merge
  fix correctly consolidated a genuine pre-existing collision in Arrow's own vendored `arrow.atomic` module
  (`AtomicBoolean$package.tasty` + `AtomicInt$package.tasty` → `Atomic$package.tasty`)

**Resolved in v2.8** (SHIPPED 2026-10-27, 5/5 requirements, 5/5 phases): all five v2.7-disclosed kotlinx-html/
kotlinx-datetime residuals below — see Validated above for the full HTMLDSL-03/04/05/06/DATETIME-01
accounting.

**Not yet scoped to any milestone** — disclosed residual from v2.8's own audit, not fixed in-milestone (full
detail: `.planning/milestones/v2.8-MILESTONE-AUDIT.md`):
- [ ] No test/fixture exercises a single declaration that is both reachable via Phase 106's trailing-block
  overload shape and participates in Phase 105's cross-file property/function or function/function merge.
  Mechanical code-path analysis (both the integration checker and the audit itself) shows the pipeline
  stages are strictly ordered and purely overload-key-driven, so the intersection should work correctly
  through existing machinery with no special-casing — but it is unverified by any real test. Low-risk,
  recommended as a regression test in a future phase

**Resolved in v2.11** (SHIPPED 2026-11-06, 22/22 requirements, 8/8 phases): all 8 target-feature groups —
see Validated above for the full DEDUP-01/02/03/04/05/06/07/08, COMMENT-01, CALLBACK-01-05,
INVARIANT-01-05, HELPER-01, BUILD-01, DECOMP-01 accounting.

**Now scoped to v2.12** (2026-11-06) — v2.11's own structural deferral, tracked in
`.planning/milestones/v2.11-REQUIREMENTS.md`'s "v2 Requirements" section:
- [ ] `INVARIANT-06`: `KTypeRef` (`kettle-model/.../KotlinDecls.kt`) carries the same nullable-field
  tagged-union shape as `Scala3TypeRef` did before INVARIANT-01, on a smaller scale — deferred pending
  INVARIANT-01's own validation (now validated); see current milestone's REQUIREMENTS.md

**Now scoped to v2.12** (2026-11-06) — disclosed, bounded, genuinely actionable tech debt from v2.11, full
detail in `.planning/milestones/v2.11-MILESTONE-AUDIT.md`'s `tech_debt` list:
- [ ] 6 `URLClassLoader(` construction sites across 3 test files (`ModuleFacadeRuntimeBackingTest.kt`,
  `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) still route around `urlClassLoaderOf` — deferred
  from Phase 123, still in active use by other concurrent work
- [ ] Still-duplicated local `classNodeOf`/`metadataAnnotation()` helpers observed outside Phase 123's
  declared scope — not changed, named as a follow-up candidate

**Confirmed permanently out of scope** (2026-11-06, NOT carried into v2.12 — see v2.12 REQUIREMENTS.md "Out
of Scope"): `Scala3TypeRef`'s kept flat-shape companion `invoke()` factory (a disclosed, sanctioned scope
decision from Phase 125, not a leftover), and the two GSD-tooling-process artifacts found during Phase 128
(`skeleton_diff.py` backtick-quoting bug, a gate-evidence step-ordering hazard) — both are GSD workflow
artifacts, not Kettle product defects, and are already fully recorded in the archived phase docs.

Comment-citation residuals outside the 15 cited COMMENT-01 sites (evidence-file basenames, `[TAG-NN]` log
tags, 3 "former 3.3.8" measurement-report strings in `ConsumerJarProofTest.kt`, disclosed by Phase 128) are
also now scoped to v2.12 as `COMMENT-02` — see current milestone's REQUIREMENTS.md.

**Gap pool for the next fix milestone** (2026-11-10, recorded by Phase 134, Scala 3.9.0 single leg): the ranked pool of
engine gaps disclosed (not fixed) by the eight COMMUNITY2 libraries plus the still-open v2.6 pool lives in
`.planning/phases/134-closing-disclosure-full-collision-check-blanket-gate/134-GATE-EVIDENCE.md`, section "Gap pool for the
next fix milestone" (top of the ranking: extension-property refusal, 5 libraries; then default-argument overload collision,
`vararg` not last, `@JvmInline value class` family and suspend-with-default, 4 each). Reified type parameters (FUTURE-01) and
BOUNDS-02 (scala/scala3#27176) are permanent boundaries, not candidates. MockK's 56 front-end diagnostics are still
unclassified. Not duplicated in `docs/FEATURE_PARITY.md`.

### Deferred beyond v2 (from v1.1/v1.2/v1.3, explicit user decisions — not oversights; v2.0 resolved most of
this section, see each item)

- ✓ Multiple upper-bound type parameters, all-interface bounds — RESOLVED v2.0 Phase 59 (BOUNDS-01, see
  Validated above); one permanent residual disclosed there (interface-order vs. dotc's `erasedGlb` choice)
- F-bounded type parameters — class-level half RESOLVED v2.0 Phase 60 (BOUNDS-02, see Validated above);
  method-level half still deferred, now tracked under Active above (an open scope decision, not an unaddressed gap)
- ✓ Value-class deep-cut (generic/nullable/`Any` position, non-primitive underlying type, nested value class,
  interface-implementing value class, `kotlin.Result`) — RESOLVED v2.0 Phases 61/62/62.1/62.2 (VALCLASS-03/
  04/05/06/07/08, see Validated above)
- ✓ Unsigned-arithmetic semantics (correct `+`/`-`/comparison, not just raw round-trip) — RESOLVED v2.0
  Phase 63 (UNSIGNED-01, see Validated above); one permanent residual disclosed there
- ✓ Default argument values on abstract members — RESOLVED v2.0 Phase 58 (DEFARG-04, see Validated above)
- ✓ EXTRACT-02's `PermittedSubclasses` captured-but-unconsumed — RESOLVED v2.0 Phase 58 (EXTRACT-07, see
  Validated above)
- ✓ The nested-plain-class `val` property accessor-name gap — RESOLVED v2.0 Phase 58 (FIDELITY-15, see
  Validated above)
- ✓ Inner class of a generic outer, consumer path — RESOLVED v2.0 Phase 61 (INNER-02, see Validated above)
- ✓ Value class in a generic position (`List<UserId>`), `class X : Interface<Concrete>`, consumer path —
  RESOLVED v2.0 Phase 61 (VALCLASS-06, see Validated above)
- ✓ DELIVER-02's Zinc per-file granularity proof — RESOLVED v2.0 Phase 57 (see Validated above)
- ✓ `COROUTINES-01` full `kotlinx-coroutines` primitive support — RESOLVED v2.0 Phases 64-69 (see Validated
  above and the v2.0 milestone details block for the full sub-sequence); three of its six sub-requirements
  (COROUTINES-02/03/04) stay gate-Pending on an external condition, tracked under Active above, not
  re-deferred here
- ✓ `SCALACLI-02`/`METALS-01`/`DOCTOR-01` — RESOLVED v2.0 Phase 57/58 (see Validated above)

### Out of Scope

- Scala 2 → TASTY generation (`.class` + Scala 2 pickled metadata reader, no compiler plugin) — still deferred
  until further Kotlin-path coverage lands; sequencing choice, not a rejection (unchanged from v1.0/v1.1/v1.2)
- `.klib` (Kotlin/Native / Multiplatform container format) as a v1.2 input — a genuinely separate binary
  format/problem; v1.2's committed scope was `.class` + `kotlin-metadata-jvm` (the JVM domain) only. Remains
  a stretch goal for a later milestone, not settled scope.
- A true scala-cli-native wrapper/launcher (`SCALACLI-02`) — scala-cli itself has no automatic in-process
  integration by design (v1.3, `26-SPIKE-VERDICT.md`/TSPIKE research); a native wrapper is a materially
  different control-flow shape, not pursued unless a future spike proves a substitution mechanism feasible
  AND there is demonstrated user demand
- A consumer-side Scala 3 **compiler plugin** reading Kotlin `@Metadata` directly (v1.2's own original,
  pre-research ask) — NOT a v1.3 candidate, a closed architectural door: v1.2's research measured that a
  dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols,
  so it physically cannot inject the Kotlin dep's TASTY at that point. This is why v1.2 built a Gradle
  artifact-transform pre-step instead; the same physical constraint applies to any Scala 3 compiler
  regardless of build tool, so this path stays closed unless dotc itself gains a different extension point.
- Kotlin Multiplatform beyond the JVM `actual` target. Since v2.1, Kettle reads only the already-resolved JVM
  `actual` target of a multiplatform library (the `-jvm` jar, or the `jvm()` compilation of a Gradle
  `kotlin("multiplatform")` build) and ignores JS, Native and `.klib` output entirely (`.klib` ingestion is
  KMP-08); the Android `.aar` target is also out (KMP-09). Kettle has no `expect`/`actual`-aware code path:
  an `expect` declaration never reaches a compiled JVM jar, and no `src/main` code reads `isExpect`/`isActual`.
  The milestone's production changes are general fixes that multiplatform layouts surfaced, not
  multiplatform-specific code: jar-local platform-class typealias name preservation on the consumer path
  (Phase 71, KMP-05) and legal facade names for dotted source files such as `CompletionHandler.common.kt`
  (Phase 72, plan 72-02). An `expect`-side-only default parameter value needed no change (KMP-04): kotlinc's
  own `FunctionDefaultParametersActualizer` copies it onto the `actual` parameter before Kettle's IR hook
  runs. The `expect class` + companion-object collision (KT-59644) was investigated and cleared, not carried
  as an open risk: it is a Native klib metadata-compile frontend error, fixed upstream in Kotlin 1.9.20, long
  before Kettle's pinned 2.4.0, and a real JVM-target compile of that exact shape produces companion bytecode
  with zero semantic `javap -v` differences from an ordinary companion
  (`.planning/research/COMPANION-SPIKE.md`). Evidence: `70-GATE-EVIDENCE.md`, `71-GATE-EVIDENCE.md`,
  `72-GATE-EVIDENCE.md` under `.planning/phases/`.
- Compiler contracts (`contracts { ... }`) — Deferred v2+, narrower than originally scoped (FUTURE-08)
- `@DslMarker` scope isolation, callable/property references (`::foo`) — Deferred v2+ (FUTURE-09/10)
- Reified generics (`inline fun <reified T>`) — re-typechecked at call sites, no direct TASTY analog; Deferred
  v2+ (FUTURE-01). Confirmed by two independent real-library findings against the permanent
  `REIFIED_TYPE_PARAMETER` boundary: `koin-core`'s 7 reified refusals (v2.6, COMMUNITY-10) and
  `jackson-module-kotlin`'s entire 19-overload reified `readValue<T>` family (v2.6, COMMUNITY-04) — neither
  scoped into v2.7, both permanent architectural doors, not future work items
- `Raise` DSL's own context-receiver-shaped surface — CTXREC-01 (v1.0) delivered the underlying context-
  parameter mechanism; `Raise`'s specific DSL usage of it remains unaddressed (FUTURE-02)
- `kotlin.time.Instant`'s mangled-method reachability — confirmed (v2.6, COMMUNITY-12) a Scala 3/Dotty
  codegen limitation, not a Kettle gap; documented for completeness only, not tracked as future work

## Context

- Repository: `kettle` (github.com/halotukozak/kettle)
- **v1.0 shipped 2026-08-28** — 10 phases, 68 plans, ~45,300 lines of Kotlin/Scala across `kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-gradle-plugin`, `kettle-testkit`.
- **v1.1 shipped 2026-09-04** — 8 phases (11-18), 29 plans, ~61,700 lines of Kotlin/Scala across the same
  6 modules (up from ~45,300 at v1.0 close); 222 files changed, +54,156/-1,842 lines, 192 commits since v1.0.
- **v1.2 shipped 2026-09-06** — 6 phases (19-24), 36 plans, ~86,500 lines of Kotlin/Scala across 8 modules
  (up from ~61,700 at v1.1 close) — two new production modules, `kettle-metadata-frontend` and
  `kettle-consumer`, plus consumer-path additions to `kettle-gradle-plugin`; 517 files changed,
  +50,799/-2,024 lines, 177 commits since v1.1. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
  `src/main` byte-unchanged the whole milestone except one pre-blessed exception (Phase 22, extension-
  operator-alias routing). See `.planning/MILESTONES.md` for the full shipped summary and
  `.planning/milestones/v1.0-ROADMAP.md`/`v1.0-REQUIREMENTS.md`/`v1.1-ROADMAP.md`/`v1.1-REQUIREMENTS.md`/
  `v1.2-ROADMAP.md`/`v1.2-REQUIREMENTS.md` for the archived phase-by-phase records.
- **v1.3 shipped 2026-09-09** — 5 phases (25-29), 22 plans, 56 tasks; 163 files changed, +62,428/-223 lines,
  102 commits since v1.2 (2026-09-06 → 2026-09-09). Two new sbt-native/Mill-native modules
  (`kettle-sbt-plugin`, `kettle-mill-plugin`) plus one new tool-agnostic `kettle-consumer-support` module —
  NO new TASTY-generation path; every delivery layer is a thin adapter in front of the unchanged
  `kettle-consumer` headless CLI. `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`/`kettle-consumer` `src/main` frozen byte-unchanged the WHOLE milestone, no
  exceptions (stricter than v1.2's one pre-blessed exception). See `.planning/MILESTONES.md` for the full
  shipped summary and `.planning/milestones/v1.3-ROADMAP.md`/`v1.3-REQUIREMENTS.md`/`v1.3-MILESTONE-AUDIT.md`
  for the archived record.
- **v1.4 shipped 2026-09-12** — 7 phases (30, 31, 32, 33, 34, 34.1 inserted, 35), 41 plans; 466 files
  changed, +69,593/-621 lines, timeline 2026-09-09 → 2026-09-12 (4 days) since v1.3. First milestone since
  v1.2 Phase 22 to lift the frozen-engine boundary (`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend` `src/main`), deliberately — every one of the five original bugs lived there.
  Phase 35 (Scala 3.9.0 LTS matrix bump) then re-proved ZERO Kettle engine `src/main` drift on the new
  matrix, a stricter bar than Phase 34.1's own "exactly one file" result. See `.planning/MILESTONES.md` for
  the full shipped summary and `.planning/milestones/v1.4-ROADMAP.md`/`v1.4-REQUIREMENTS.md`/
  `v1.4-MILESTONE-AUDIT.md` for the archived record.
- **v1.5 shipped 2026-09-17** — 7 phases (36, 37, 38, 39, 40, 40.1 inserted, 41), 39 plans; 273 commits,
  699 files changed, +80,598/-28,129 lines, timeline 2026-09-12 → 2026-09-17 (5 days) since v1.4. New
  production module `kettle-util` added (Phases 39/40's own concurrent cleanup wave). Milestone audit
  status `tech_debt` (no critical blockers): 8/9 requirements Validated, EXAMPLE-02 (Phase 41) left
  honestly Pending — its own measured 3/5 ROADMAP criteria, blocked by two real, disclosed, out-of-scope
  engine defects rather than forced. See `.planning/MILESTONES.md` for the full shipped summary and
  `.planning/milestones/v1.5-ROADMAP.md`/`v1.5-REQUIREMENTS.md`/`v1.5-MILESTONE-AUDIT.md` for the archived
  record.
- **v1.6 shipped 2026-09-23** — 7 phases (42-48), 25 plans; 148 commits, 149 files changed,
  +35,910/-378 lines, timeline 2026-09-17 → 2026-09-23 (6 days) since v1.5. Zero Kettle engine `src/main`
  files touched anywhere in the milestone — pure documentation currency (`docs/*.md`) and test-infra speed
  (`build.gradle.kts`/`gradle.properties`/test source). First milestone audit returned `tech_debt`
  (SPEED-04/05 honestly Pending); user chose to pay down the debt before shipping, two dedicated gap-closure
  phases (47, 48) closed it, re-audit returned `passed` — 11/11 requirements Validated. See
  `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v1.6-ROADMAP.md`/
  `v1.6-REQUIREMENTS.md`/`v1.6-MILESTONE-AUDIT.md` for the archived record.
- **The five original real Kettle engine gaps found via `examples/consumer-showcase/`** (built during v1.3,
  outside its own scope): `data object` derivation crash, kotlinx-datetime JVM multi-file-class merge, a
  `kotlin.ByteArray` parameter poisoning Scala overload resolution, concrete open methods wrongly marked
  abstract in derived TASTY, and a genuinely corrupted derived classfile — **all five fixed in v1.4**
  (Phases 30-33; see the archived v1.4 milestone brief above for per-gap detail). A separately-discovered
  sixth family (the "A1" TASTY tag-confusion bug touching `Handshake`/`Wildcard`/`MediaType`/
  `RoutingHttpHandler`) surfaced while fixing gap 5 and was fixed too, via Phase 34.1.
- Tech stack: Kotlin compiler plugin (IR-based extraction) for the compiler-plugin path; a new
  `kettle-metadata-frontend` (`kotlin-metadata-jvm` + ASM, no kotlinc dependency) for the consumer-side path
  as of v1.2 — both feed the same pure-Kotlin intermediate model (`kettle-model`, guarded by
  `checkModelPurity`), the same Scala3-tree mapper (`kettle-mapper`), and the same hand-built TASTY pickler
  (`kettle-tasty-emitter`, using `dotty.tools.tasty`'s format constants directly). Delivery: a Gradle plugin
  (`KotlinCompilerPluginSupportPlugin`, id `dev.kettle`) for the compiler-plugin path; a second Gradle plugin
  (`dev.kettle.consumer`, a `@CacheableTransform` artifact transform, NOT a scalac plugin) for the
  consumer-side path, both in `kettle-gradle-plugin`. Scala 3 versions 3.3.8 (LTS floor) and 3.8.4 (latest)
  are both tested in CI; Kotlin is pinned at 2.4.0 for the compiler-plugin path, with a real kotlinc 1.9.25
  also exercised for the consumer-side path's version-skew validation (v1.2 Phase 24) — all via configurable
  Gradle properties.
- Three distinct generation paths by design:
    - **Kotlin → TASTY, compiler-plugin path**: full compiler/IR access during compilation, for libraries
      built with Kettle in their own build — **shipped in v1.0/v1.1**
    - **Kotlin → TASTY, consumer-side path**: reads an already-published, plain `.class`+`@Metadata` jar, no
      cooperation from the library author, no Kettle step in that jar's build, delivered as a Gradle
      artifact-transform pre-step — **shipped in v1.2**
    - **Scala 2 → TASTY** (future): implemented as a post-hoc reader working only from `.class` files and
      Scala 2's pickled metadata — no compiler plugin involved — **not started**
- Real-world validation target: [Arrow](https://arrow-kt.io) — validated in Phase 8 (compiler-plugin path:
  `Either`, `Option`, `Ior`, extension functions, generics-with-variance) and again in v1.2 Phase 24
  (consumer-side path: the same core surface consumed from real published `io.arrow-kt:arrow-core:2.2.3`
  jars with zero Kettle in Arrow's own build). `Raise`/context-receiver APIs explicitly excluded from both
  validation passes. `examples/arrow-showcase` is a maintained, real end-to-end demo of the compiler-plugin
  path.
- **This project's founding evidentiary discipline** ("measured, not assumed"): every new TASTY/JVM shape is
  verified against real dotc/scalac/kotlinc output before being implemented, and every requirement's tick
  requires rung-3 evidence (real kotlinc/plain-jar → real Kettle mechanism → real scalac → real JVM
  execution), not typecheck-only success — held through v1.0-v1.4 (v1.4 applied it to bug-fixing rather than
  new-feature construction: every engine fix needed both a synthetic regression fixture AND a real re-run
  against the actual triggering library).
- **Multi-plan-requirements bookkeeping discipline** (a real past bug this project's own memory tracks): only
  a phase's designated CLOSING plan may mark that phase's requirement IDs `[x]` Complete — verified held
  across every multi-plan phase in v1.0 through v1.4 (`gsd-tools`' state-mutating subcommands — `phase
  complete`/`state advance-plan`/`roadmap update-plan-progress` — are confirmed to corrupt
  STATE.md/ROADMAP.md; v1.3 AND v1.4 both hand-edited these files directly at every phase close instead of
  calling those subcommands at all, avoiding the corruption rather than catching and reverting it).
- **Known non-blocking tech debt carried from v1.0** (see `.planning/milestones/v1.0-MILESTONE-AUDIT.md`):
  parameterized enum cases (`enum class Planet(val mass: Double)`) remain typecheck-only, not
  execution-proven (Phase 4); a documented pre-existing flaky multi-module parallel-test-execution race
  unrelated to Kettle's own code (Phase 3).
- **v1.1 speed decision** (user, 2026-09-03, "strasznie to wolno idzie"): Phases 14-17 verified on the FAST
  Scala 3 leg (3.8.4) only per phase, with the full both-legs gate batched into Phase 18. **Re-evaluated for
  v1.2: not carried forward** — every v1.2 phase ran the full both-legs gate at its own close (23-05,
  24-07), a stricter-than-v1.1 discipline that held without a speed complaint this milestone.
- **v1.1/v1.2 "refuse more, ship less" precedent**: v1.1 shipped BOUNDS-01/BOUNDS-02 and two constructor
  cases as safe, located refusals rather than forced implementations. v1.2 extended this explicitly to
  CPARITY-06 alone (the v1.1-fidelity-reach requirement) — a bounded set of REFUSED/LOCATED-SKIP cases, all
  matching the pre-existing IR-plugin path's own limits — while requiring CVALID-01's core Arrow surface to
  clear the bar in full, no exceptions. Confirmed an acceptable, precedented milestone-closing pattern when
  scoped this way — carry into v1.3 planning with the same care about which requirement it may apply to.
- **v1.1 milestone audit** (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`): PASSED, 22/22 tickable
  requirements Validated, zero critical integration gaps, zero broken E2E flows.
- **v1.2 milestone audit** (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`): PASSED, 22/22 requirements
  Validated, zero critical integration gaps, zero broken E2E flows, all 4 ROADMAP cross-cutting success
  criteria met with quoted per-leg evidence.
- **v1.3 milestone audit** (`.planning/milestones/v1.3-MILESTONE-AUDIT.md`): PASSED, 13/13 requirements
  Validated, zero critical integration gaps, zero orphaned requirements, zero broken E2E flows (5/5
  integration checks, 2/2 flows) — every shared-module export genuinely consumed where the design calls for
  it, no duplicate classifier/cache logic anywhere across the three delivery-layer plugins.
- **v1.4 milestone audit** (`.planning/v1.4-MILESTONE-AUDIT.md`): PASSED, 15/15 requirements Validated
  across 3 independent sources, 7/7 phases independently goal-backward verified, zero critical gaps, zero
  orphaned requirements, zero broken E2E flows (all 4 real-library integrations confirmed wired at the
  source level, not just documentation claims). One tech-debt item logged (non-blocking): SCALA39-02's
  rung-3 proof used Arrow rather than `examples/consumer-showcase` — deliberate, permitted by the
  requirement's own wording.
- **v1.5 milestone audit** (`.planning/milestones/v1.5-MILESTONE-AUDIT.md`): status `tech_debt` — no
  critical blockers, 8/9 requirements Validated (EXAMPLE-02 honestly Pending, classifies as "partial" not
  "unsatisfied" per the audit's own 3-source cross-reference matrix, does not trigger the FAIL gate), all
  7 phases independently verified passed (including a retroactive `VERIFICATION.md` backfill for Phase 38,
  the only phase that had shipped without one), zero broken cross-phase flows, zero undisclosed regressions
  across the whole 36→41 chain, frozen-boundary discipline held for Phase 41's own closing rewrite. Tech
  debt: two new unassigned engine findings, one deliberately-unwired-but-proven fix (QUERYFACADE-01), and
  two recurring test-infra hazards (stale `*Evidence.dir` regeneration, `TargetNameSpikeTest` flake) — all
  carried into the "Active" requirements section above for the next milestone's scoping.
- **v1.6 milestone audit** (`.planning/milestones/v1.6-MILESTONE-AUDIT.md`): first pass `tech_debt` (2026-
  09-22, 9/11 requirements Validated, SPEED-04/05 honestly Pending — Phase 45 fixed everything Gradle's own
  tooling originally flagged, but its own real full-gate run surfaced two deeper, structural gaps). Re-run
  after Phases 47/48 closed the gap: **`passed`** (2026-09-23) — 11/11 requirements Validated across three
  independent sources, 7/7 phases independently verified, 6/6 checked cross-phase mechanisms wired
  correctly, zero critical gaps. One disclosed, self-corrected process note (a Phase 44 commit incidentally
  absorbing two concurrently-staged Phase 42 doc edits via a git-index race — no wrong content landed).
  Remaining tech debt (pre-existing leftover archival directories from v1.3/v1.4/v1.5, `STATE.md`'s
  non-strict-YAML frontmatter, the stale evidence-dir regeneration hazard, two mechanical phases without
  `VALIDATION.md`) routed to `/gsd:cleanup`, none blocking.
- **v1.7 shipped 2026-09-25** — 7 phases (49-55), 21 plans; 125 commits, 139 files changed,
  +30,175/-148 lines, timeline 2026-09-23 → 2026-09-25 (2 days) since v1.6. New production module
  `kettle-runtime` added (Phase 50) — Kettle's first Scala-only module, deliberately kept minimal
  (kotlin-stdlib + Scala 3 library only, no `kotlinx-coroutines`, no dependency on any other Kettle module,
  enforced by a dedicated `checkRuntimePurity` Gradle guard) since it ships onto real consumers' runtime
  classpaths. Delivered plain `suspend fun` ABI mapping ("Level 1") across every shape: top-level/member,
  extension functions, class/interface members (including interface default methods and open/override
  virtual dispatch — scope explicitly widened during Phase 53's discuss-phase beyond the original ROADMAP
  wording), overloaded suspend/non-suspend name pairs, and a real end-to-end proof on both Scala 3 matrix
  legs. See `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v1.7-ROADMAP.md`/
  `v1.7-REQUIREMENTS.md`/`v1.7-MILESTONE-AUDIT.md` for the archived record.
- **v1.7 milestone audit** (`.planning/milestones/v1.7-MILESTONE-AUDIT.md`): status `tech_debt` (no
  critical blockers) — 8/8 requirements Validated across three independent sources, 7/7 phases independently
  verified (including a verification gap this audit found and closed for Phase 53, whose own
  `VERIFICATION.md` had been skipped earlier in the session), 8/8 checked cross-phase mechanisms wired
  correctly, zero broken flows. The milestone-end `scripts/blanket-gate.sh` (deferred here by every prior
  phase) surfaced one already-disclosed pre-existing finding (the Unit-boxing gap, unrelated to this
  milestone's own pipeline) plus one out-of-pipeline `kettle-gradle-plugin` network-outage-class failure on
  the LTS leg only (Maven Central/Gradle Plugin Portal HTTP 429s/DNS failures during sbt/mill/scala-cli
  fixture probes) — independently scrutinized by this audit and judged non-blocking, not a masked
  regression (clean on the other leg, zero assertion-style failures, module untouched by this milestone's
  diff). Tech debt carried forward: the Unit-boxing gap, a confirmed-harmless `JvmErasure.overloadKey`
  latent trap, and cosmetic documentation drift (`callSuspend` → renamed `Future.fromSuspend` mid-milestone).
- **v2.0 shipped 2026-10-01** — 16 phases (56, 57, 58, 59, 60, 61, 62, 62.1, 62.2, 63, 64, 65, 66, 67, 68, 69),
  61 plans; 288 commits, 413 files changed, +80,837/-2,866 lines, timeline 2026-09-28 → 2026-10-01 (3 days)
  since v1.7. New production module `kettle-coroutines-runtime` added (Phase 65) — the first module built on
  top of `kettle-runtime`'s own suspend-fn foundation, exposing real `kotlinx-coroutines-core` types and the
  reverse-direction CPS bridge Phases 66-69 compose into `launch`/`async`/`Flow`/cancellation support. See
  `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v2.0-ROADMAP.md`/
  `v2.0-REQUIREMENTS.md`/`v2.0-MILESTONE-AUDIT.md` for the archived record.
- **v2.0 milestone audit** (`.planning/milestones/v2.0-MILESTONE-AUDIT.md`): status `gaps_found` (the
  FAIL-gate rule correctly triggered, not a process error) — 20/24 requirements Validated across three
  independent sources, 16/16 phases engineering-complete, 4/5 integration checks clean, 1/1 E2E flow, Nyquist
  16/16 compliant. The 4 unsatisfied requirements: `COROUTINES-02`/`03`/`04` (Phases 65/66/67) — engineering
  100% complete, blocked purely by an intermittent external Maven Central 429 condition on the full blanket
  gate, zero code defect (a same-day re-attempt after Phase 68's own clean gate run hit the same condition
  again, confirming it's intermittent, not resolved); `BOUNDS-02` method-level half — a genuinely open,
  deliberately-deferred scope decision open since Phase 59, not an engineering gap. One real,
  previously-undisclosed integration finding: `kettle-coroutines-runtime` is absent from `publishableModules`
  (mirrored by `kettle-runtime`'s own identical gap — possibly an intentional "bundled" architecture, not
  independently resolved). Tech debt: 10 items across 6 phases, all already disclosed by their own phases
  (e.g. the whole-stdlib `unary_-` derivation crash, name-only `hasRealDispatchableTwin` imprecision, missing
  `filter`/`map`/`transform` Flow operators), none blocking. Milestone completed with these known gaps
  recorded rather than forcing a tick or spinning up a gap-closure phase that couldn't actually fix an
  external rate limit or resolve someone else's open scope question.
- **v2.1 shipped 2026-10-08** — 4 phases (70, 71, 72, 73), 17 plans; 86 commits, 108 files changed,
  +19,863/-786 lines, timeline 2026-10-05 → 2026-10-08 (3 days) since v2.0. No new production module — the
  milestone was overwhelmingly validation (measured, not assumed, via real `kotlinc` compiles) with two
  genuine engine gaps, one of which measured false (KMP-04) and one real fix (KMP-05, `kettle-metadata-
  frontend`'s new jar-local `abbreviatedType` handling) plus one general latent gap found and fixed along
  the way (KMP-06's own dotted-source-file-facade fix in `kettle-model`). See `.planning/MILESTONES.md` for
  the full shipped summary and `.planning/milestones/v2.1-ROADMAP.md`/`v2.1-REQUIREMENTS.md`/
  `v2.1-MILESTONE-AUDIT.md` for the archived record.
- **v2.1 milestone audit** (`.planning/milestones/v2.1-MILESTONE-AUDIT.md`): status `passed` — 7/7
  requirements Validated across three independent sources, 4/4 phases independently goal-backward verified,
  zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring (5/5 integration checks
  explicitly re-verified: KMP-05's scoping rule confirmed unmodified and load-bearing through Phase 72's
  real-library sweep; the dotted-facade fix confirmed as a REAL execution-time dependency of Phase 72's own
  coroutines re-check, not a coincidental ordering; Phase 73's docs confirmed to accurately cite Phases
  70-72's real measured evidence, zero drift). All tech debt either pre-existing (confirmed by direct
  reproduction against pre-v2.1 commits: the `kettle-runtime`/`kettle-testkit` gate failures first logged at
  v2.0's own close) or an honestly-disclosed measurement limit (KMP-05's generic-platform-alias scoping
  rule never exercised against a real published library, since the motivating `kotlinx-atomicfu` example
  changed shape upstream) — none a v2.1 regression, none blocking any of the 7 requirements.
- **v2.2 shipped 2026-10-09** — 4 phases (74-77), 19 plans; 80 commits, 124 files changed, +18,655/-399
  lines, timeline 2026-10-08 → 2026-10-09 (2 days) since v2.1. No new production module — a real,
  three-Kotlin-line (`1.9.25`/`2.0.21`/current `2.4.x`) test matrix: the consumer-path skew-fixture mechanism
  extended via real out-of-process `kotlinc` invocations (Phase 75), and the compiler-plugin's own in-process
  kctfork differential suite made to genuinely pass on all three lines after a real fix for the
  classpath/stdlib-metadata-ceiling problem Phase 74's spike found NO-GO (Phase 76) — reversing what was the
  single biggest scope-reduction risk of the milestone. One genuine pre-existing engine bug found and fixed
  along the way (`KotlinToScala3Mapper`'s redundant value-class alias forwarder). See `.planning/MILESTONES.md`
  for the full shipped summary and `.planning/milestones/v2.2-ROADMAP.md`/`v2.2-REQUIREMENTS.md`/
  `v2.2-MILESTONE-AUDIT.md` for the archived record.
- **v2.2 milestone audit** (`.planning/milestones/v2.2-MILESTONE-AUDIT.md`): status `passed` — 18/18
  requirements Validated across three independent sources, 4/4 phases independently goal-backward verified
  (including a genuinely fresh, cache-cleared re-run of Phase 77's heaviest check, not trusting the phase's
  own cached evidence), zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring
  (14/14 integration links wired — all three phase-to-phase hand-offs, including the corrected "task names,
  not `-P` flags" per-line selector, independently re-traced to real receiving files/commits). All tech debt
  either pre-existing (the three known `kettle-runtime`/`kettle-testkit`/`kettle-gradle-plugin` gate failures,
  reconfirmed byte-identical at every gate) or an explicitly disclosed, user-sanctioned scope boundary
  (production per-line artifact publishing; the pre-existing nested-subprocess 429 hazard; no real GitHub
  Actions run observed, by the user's own choice) — none a v2.2 regression, none blocking any of the 18
  requirements.
- **v2.5 shipped 2026-10-18** — 6 phases (83-88), 18 plans; 92 commits, 109 files changed, +21,038/-556
  lines, timeline 2026-10-13 → 2026-10-18 (5 days) since v2.4. No new production module — closed deferred
  fidelity gaps across value-class position/member/property/ctor-param reach, bounded vararg element
  erasure, `Nothing`→`Void` host-descriptor erasure, arbitrary-subset default-argument omission, and
  Arrow's `Raise` DSL plus `kotlin.Result`-direct-position reach. Scope was corrected before any phase
  started: an original 16-requirement/12-phase plan (built from a stale project memory and a stale
  `docs/FEATURE_PARITY.md` Deferred table) was verified down to 8 requirements/6 phases — 6 items were
  already shipped in v2.0, 1 (`BOUNDS-02`) is an upstream `scalac` blocker not a Kettle defect, 1 wasn't an
  engine gap at all. See `.planning/MILESTONES.md` for the full shipped summary and
  `.planning/milestones/v2.5-ROADMAP.md`/`v2.5-REQUIREMENTS.md`/`v2.5-MILESTONE-AUDIT.md` for the archived
  record.
- **v2.5 milestone audit** (`.planning/milestones/v2.5-MILESTONE-AUDIT.md`): status `passed` — 8/8
  requirements Validated across the 3-source cross-reference (VERIFICATION.md/SUMMARY frontmatter/
  REQUIREMENTS.md traceability table), 6/6 phases independently goal-backward verified, zero critical
  cross-phase gaps (vararg×Nothing erasure axes confirmed coexisting via one shared `JvmDescriptors.kt`
  call path; Nothing/Void×Result-box-bridge checks confirmed sequential and non-interfering in
  `ModuleFacadeRuntimeBacking.kt`; default-arg subset enumeration confirmed orthogonal to the Result
  bridge-index reindex). A fresh, cache-cleared end-to-end re-derivation of real `arrow-core-jvm:2.2.3`
  with all six phases' fixes together passed 22/22 `ArrowConsumerProofTest` methods, including an explicit
  "zero runtime-backing skips" assertion. Two disclosed test-coverage gaps (vararg+Nothing combo untested;
  suspend+Result+Nothing combo untested — both confirmed structurally independent by code inspection, not
  bugs) — neither blocking, Nyquist-compliant across all 6 phases.
- **v2.6 shipped 2026-10-20** — 5 phases (89-93), 18 plans; 81 commits since v2.5 (2026-10-18 → 2026-10-20).
  No new production module and, by binding scope override, zero engine fixes — a purely diagnostic
  milestone. Swept 10 real, published Kotlin/JVM libraries beyond Arrow/http4k (8 genuinely new:
  `kotlinx-serialization-json`, `jackson-module-kotlin`, `moshi-kotlin`, `exposed-core`,
  `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`, `koin-core`; 2 deliberate
  re-confirmations: `kotlinx-coroutines-core`, `kotlinx-datetime`) through the same real-derive →
  real-compile → real-JVM-execution bar, landing 2 FULL PASS / 7 honest PARTIAL / 1 BLOCKED verdict, none
  rounded up, and precisely disclosing 12 real engine gaps in `docs/FEATURE_PARITY.md`. A milestone-wide,
  2-source-independent zero-engine-fix check (`git log` across the whole `b95c2945..HEAD` range plus an
  independent integration-checker pass) confirmed the override held with zero exceptions. See
  `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v2.6-ROADMAP.md`/
  `v2.6-REQUIREMENTS.md`/`v2.6-MILESTONE-AUDIT.md` for the archived record.
- **v2.6 milestone audit** (`.planning/milestones/v2.6-MILESTONE-AUDIT.md`): status `passed` — 13/13
  requirements Validated across the 3-source cross-reference, 5/5 phases independently goal-backward
  verified, zero critical cross-phase gaps (template consistency confirmed across 3 spot-checked
  libraries from 3 different phases; the 3 per-wave collision tests and the final all-libraries collision
  test confirmed consistent and non-contradictory; `docs/FEATURE_PARITY.md` internally consistent — 13
  bullets reconciling to 12 distinct logical gaps; all Gradle probes and fixture source sets correctly
  consumed, zero orphaned wiring). Zero tech debt beyond the milestone's own 12 Known-gap disclosures
  (by design — finding and disclosing them WAS the deliverable), Nyquist-compliant across all 5 phases.
- **v2.7 shipped 2026-10-24** — 9 phases (94-102), 41 plans; 235 commits since v2.6 (2026-10-20 → 2026-10-24),
  768 files changed, +52,207/-10,623 lines. No new production module. Closed 10 of the 12 v2.6-disclosed
  engine gaps, root-causing each independently (shared test-infra, `kotlinx-serialization-json` x2,
  `exposed-core` x2, `moshi-kotlin`, `kotlinx-collections-immutable`, `koin-core`, `kotlin-logging`,
  `kotlinx-html` x2); the remaining two (`jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s
  mangled-method reachability) are confirmed permanent boundaries, not Kettle gaps. Phases 100-102 were
  executed via manual wave orchestration rather than the full `/gsd:execute-phase` skill, leaving them
  without a VERIFICATION.md at execution time — caught and retroactively filled by 3 parallel `gsd-verifier`
  agents during the milestone audit itself, all `passed`. See `.planning/MILESTONES.md` for the full shipped
  summary and `.planning/milestones/v2.7-ROADMAP.md`/`v2.7-REQUIREMENTS.md`/`v2.7-MILESTONE-AUDIT.md` for the
  archived record.
- **v2.7 milestone audit** (`.planning/milestones/v2.7-MILESTONE-AUDIT.md`): status `tech_debt` — 12/12
  requirements satisfied across the 3-source cross-reference, 9/9 phases independently goal-backward
  verified, zero critical cross-phase gaps, 9/9 phases Nyquist-compliant. One disclosed, non-blocking
  tech-debt item (`ArrowModuleCompileSmokeTest`'s Arrow coverage ratchet baseline stale by one after a
  correct consolidation) plus five kotlinx-html residuals Phase 102 itself had already scoped out — no new
  gap found by the audit beyond what the phases themselves disclosed.
- **v2.8 shipped 2026-10-27** — 5 phases (103-107), 15 plans; 88 commits since v2.7 (2026-10-24 → 2026-10-27),
  229 files changed, +16,583/-2,545 lines. No new production module. Closed all 5 real engine gap residuals
  Phase 102 itself disclosed but deliberately did not fix, each reaching far beyond its originally-measured
  scope once fixed (generic-receiver erasure: ~98 tag builders plus 3 other libraries; star-projection
  substitution: 581 slots across 7 libraries; cross-file name-split merge: 2 more libraries beyond the
  synthetic fixture). This milestone's own audit was the first time every one of its phases got an
  independent, fresh `gsd-verifier` pass rather than relying on self-reported gate evidence. See
  `.planning/MILESTONES.md` for the full shipped summary and `.planning/milestones/v2.8-ROADMAP.md`/
  `v2.8-REQUIREMENTS.md`/`v2.8-MILESTONE-AUDIT.md` for the archived record.
- **v2.8 milestone audit** (`.planning/milestones/v2.8-MILESTONE-AUDIT.md`): status `passed` — 5/5
  requirements satisfied across the 3-source cross-reference, 5/5 phases independently goal-backward
  verified, zero critical cross-phase gaps (Phases 105/106's shared edits to `KotlinToScala3Mapper.kt`
  traced at the code level — strictly ordered pipeline, no structural collision), 5/5 phases
  Nyquist-compliant. One disclosed, non-blocking tech-debt item (the Phase 105/106 intersection has no
  dedicated regression test) — no critical gap found.

## Constraints

- **Platform**: JVM only — both Kotlin and Scala compile to JVM bytecode
- **Kotlin generation, compiler-plugin path**: full compiler/IR access — chosen for richer type fidelity;
  validated correct through v1.0/v1.1
- **Kotlin generation, consumer-side path (v1.2)**: `.class` bytecode + `@Metadata` only, via ASM +
  `kotlin-metadata-jvm`, no kotlinc dependency — feeds the same `kettle-model` the IR path produces
- **Scala 2 generation approach (future)**: `.class` file + Scala 2 pickled metadata only, no compiler plugin
- **Testing**: heavy emphasis on automated test coverage, per-feature test suites, rung-3 (real-execution, not
  typecheck-only) evidence for every requirement tick — explicit user directive, held throughout v1.0/v1.1/v1.2
- **Sequencing**: Kotlin → TASTY (compiler-plugin path, then consumer-side path) ships before Scala 2 → TASTY
  (both Kotlin paths now shipped; Scala 2 path not started)
- **Concurrent-build-tool hazard**: never run two Gradle/sbt/Mill/scala-cli builds against the same
  non-worktree checkout concurrently — a real, repeatedly-observed hazard (documented at 08-05, 08-10, every
  v1.2 phase close, and every v1.3 phase gate) that shaped fully sequential plan-execution ordering within
  each phase, doubly important for phases whose own tests run nested `GradleRunner` builds (v1.2 Phases
  23-24) or spawn real sbt/Mill/scala-cli subprocesses (v1.3 Phases 26-29)
- **Build-tool delivery: hook the tool's own dependency-resolution/pre-step, never rebuild its resolver**
  (v1.3): every new delivery layer post-processes an already-resolved classpath/report — a Gradle artifact
  transform, an sbt `managedClasspath` task override, a Mill `compileClasspath`/`runClasspath` target
  override — never hooks the resolver itself, and never assumes one shared cross-tool mechanism without a
  real measured spike proving it feasible first (v1.3 Phase 26's TSPIKE-02 measured NO-GO on exactly that)
- **Dependency-scoped phase gate for v1.4 Phases 32-33** (user decision 2026-09-09, during Phase 31 — a
  speed measure, `kettle-model`/`kettle-tasty-emitter` centrality makes a full both-legs gate ≈ running
  everything twice): the closing plan's gate is SCOPED, not blanket. **Module scope** — run `:test` for the
  module(s) this phase edited `src/main` in + their build-graph reverse-dependencies + `kettle-testkit`; a
  module the frozen-boundary proof shows byte-unchanged AND with no changed dependency may be skipped (the
  proof is what justifies the skip, and GATE-EVIDENCE must list exactly which suites ran / were skipped and
  why). **Matrix scope** — the scalac-version-sensitive suites (anything invoking the real Scala oracle:
  `kettle-testkit` consumer-proof / oracle tests, `kettle-consumer`) run on BOTH legs (3.3.8 + 3.8.4),
  sequentially; pure Kettle-output unit suites (`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter`
  golden-byte + tree-shape tests, no scalac invocation) run ONCE on the default leg — their output bytes do
  not depend on the consumer's scalac version. **Phases 34 and 35 keep the FULL blanket both-legs gate** —
  Phase 34 is the "everything holds together" milestone-acceptance proof; Phase 35's whole purpose is a
  full-matrix re-gate on the new Scala. Phase 31 (already planned) keeps the full gate too.
- **`--rerun-tasks` cadence, v1.5+** (user decision 2026-09-13, during Phase 37 — a speed measure, found
  mid-milestone when Phase 37's own per-task RED/GREEN checks were taking as long as a phase-closing gate):
  Gradle's own incremental up-to-date checking (`org.gradle.caching=true`/`org.gradle.parallel=true`, both
  already on repo-wide) is trustworthy for ROUTINE intra-plan verification — a task's declared inputs
  correctly capture what it depends on, so a real code change always invalidates the cache; there is no
  known case in this project's history of a stale-cache false-green. Reserve `--rerun-tasks` (which bypasses
  the cache and forces a full re-execution) for the two places freshness actually matters: (1) a phase's
  CLOSING plan's full blanket gate (this project's own rung-3 evidentiary bar — the same discipline that
  caught real regressions in v1.4), and (2) any RED-first check whose whole point is confirming a genuinely
  fresh failure (a stale cached PASS there would silently invalidate the TDD step). Routine per-task
  quick-check commands (Wave 0 pins, single-file `--tests` runs during normal plan execution) should NOT add
  `--rerun-tasks` — let Gradle's cache do its job. Apply starting Phase 38 (Phase 37's own already-launched
  37-07 closing gate keeps its planned `--rerun-tasks` invocations to avoid disrupting in-flight work).
- **New-code style preferences, v1.5+** (user decision 2026-09-13, during Phase 38 — a general codebase
  observation, not tied to one file): less comment volume than this codebase's existing average (matches
  the already-deferred Thread 5 "no AI slop" comment pass, `.planning/research/post-v1.4-candidates.md`),
  and prefer recursion over `while` loops that use `continue`/`break` for control flow, reaching for `while`
  only when recursion would be genuinely awkward (deeply performance-sensitive hot loops, or a shape
  recursion can't express cleanly). A multi-step `filter`/`map`/etc. chain on a Kotlin `Collection` should
  use `.asSequence()` + a terminal `.toList()`/`.toSet()`/etc. rather than chaining directly on the eager
  collection type (avoids an intermediate list allocation per stage). Applies to NEW code written from
  Phase 38 onward — no retroactive refactor of existing code mid-milestone; all three preferences fold into
  Thread 5's eventual comment-de-slop pass, applied together in one sweep.

## Key Decisions

| Decision                                                                   | Rationale                                                                                                               | Outcome   |
|----------------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------------|-----------|
| Kotlin path ships before Scala 2 path                                      | Kotlin compiler plugin has full compiler access, likely faster to reach high fidelity and prove the TASTY emission core | ✓ Good — v1.0 shipped Kotlin path only, validated against Arrow |
| Kotlin generation via compiler plugin, not bytecode-only                   | Full compiler/IR access enables broader feature fidelity (generics, sealed hierarchies, extension functions)            | ✓ Good |
| Scala 2 generation via `.class` + metadata only, no compiler plugin        | User's explicit architectural choice                                                                                    | — Pending (not started through v1.2) |
| Previous planning history discarded, fresh start                          | User chose to reset rather than carry forward prior artifacts                                                           | ✓ Good |
| Success measured by real Scala 3 project compiling against generated TASTY | Concrete, falsifiable acceptance test rather than unit-test-only validation                                             | ✓ Good — extended in-flight to require real JVM *execution*, not just compile, after early gaps (e.g. `MODULE$`) were found surviving typecheck-only tests |
| Method bodies emitted as body-less `DEFDEF`, runtime dispatches to kotlinc's own compiled bytecode (Phase 7) | Satisfies BODY-01/02's observable success criteria without building an expression/statement IR-to-TASTY translator | ✓ Good — no regressions found through Phase 10 |
| Kotlin function types map to the real `kotlin.jvm.functions.FunctionN` class, not a bridging shim (FIDELITY-07, Phase 8) | The Kotlin IR type name (`kotlin.FunctionN`) is a fictional marker; the real compiled JVM class is a genuine SAM interface Scala 3's own SAM conversion already handles | ✓ Good — dropped 239 of 241 measured coverage-ratchet refusals in one fix |
| CTXREC-01 targets a Scala 3 `using`-clause encoding, not the literal `Foo ?=> R` context-function-VALUE encoding (Phase 10) | Both were measured to erase to the identical JVM descriptor and support identical caller syntax (`given` auto-supply and explicit `using`); the `using` clause reuses EXT-01's existing PARAM/SPLITCLAUSE pickler machinery at a fraction of the cost | ✓ Good — confirmed by `ContextParameterGroundTruthTest`/`ContextParameterAcceptanceTest`, zero regressions |
| MIRROR-01 required zero new production Kettle code (Phase 10) | Scala 3's own typer synthesizes `Mirror` instances purely from a type's symbol shape (`isCase` + companion `apply`/`unapply` arity), which Kettle's existing DATA-01/SEALED-01..03 encoding already produces | ✓ Good — proven for monomorphic and generic case classes, flat and nested sealed hierarchies |
| Only a phase's designated closing plan may tick that phase's requirement IDs | A real past bug: an executor previously marked multi-plan requirements complete too early | ✓ Good — held across every multi-plan phase in v1.0, v1.1, AND v1.2, verified at all milestone audits |
| Generic-constructor inference (GENINFER-02) pickles the primary constructor exactly like a generic method — a second, narrow exception to the pickler's Invariant-1 address-bookkeeping rule (Phase 16) | A Phase-11 measurement spike (GENINFER-01) produced a written GO verdict before any implementation; the exception is DEFDEF-local, structurally identical to an existing 08-06 exception | ✓ Good — zero golden-byte movement, zero regressions confirmed on both matrix legs at Phase 18 |
| Value classes erase to their underlying type everywhere in emitted TASTY ("erase-everywhere"), never surfaced as an `opaque type`/`AnyVal` (Phase 17) | Measured against a native Scala 3 `opaque type` comparison reference; erase-everywhere required zero pickler change and matched kotlinc's own real name-mangling behavior | ✓ Good — `Scala3TreePickler.kt` byte-identical across the whole phase, both matrix legs green |
| BOUNDS-01 (Phase 15) and BOUNDS-02 (Phase 16) deferred to v2 in full rather than fixed in-milestone | User explicitly chose refuse-and-defer over an in-scope fix for two separate, genuine architectural findings (a Kotlin↔Scala JVM erasure divergence; a TASTY tag-selection bug) — both against the default recommendation offered | ✓ Good — kept v1.1 shipping on schedule; both residuals are documented and located, not silent |
| Phases 14-17 verified fast-leg-only (Scala 3.8.4), both-legs (3.3.8+3.8.4) gate batched into Phase 18 | User's explicit "this is going too slowly" speed request; the milestone's one Invariant-1-adjacent change (GENINFER-02) was the main risk, and Phase 18's dedicated both-legs gate gives unambiguous regression attribution if anything broke | ✓ Good — zero 3.3.8-only regressions found, confirmed by real full-gate execution, not skipped |
| v1.2 delivery is a Gradle artifact transform, explicitly NOT a Scala 3 compiler plugin (locked scope, 2026-09-04 research) | A dotc `PluginPhase` runs after the frontend has already fixed the classpath and loaded dependency symbols — it physically cannot inject the Kotlin dep's TASTY at that point; a plugin would also drag `kotlin-metadata-jvm`/ASM into dotc and force a fragile per-binary-version dotc dependency | ✓ Good — `KettleDerivedJarTransform` + `dev.kettle.consumer` plugin proven end-to-end against real Arrow, both legs (Phase 23/24) |
| v1.2's extraction front-end reuses `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` unchanged, rather than building a parallel IR (locked scope, 2026-09-04) | The target-shape/erase decisions in the mapper are front-end-agnostic; reusing the pickler+backing cores meant only the extraction front-end (`kettle-metadata-frontend`) and delivery mechanism (`kettle-consumer`, Gradle transform) were genuinely new | ✓ Good — `src/main` in the three frozen modules byte-unchanged the whole milestone except one pre-blessed Phase-22 exception; a `DifferentialEquivalenceTest`-style harness proved structural equality against the IR-plugin oracle at every phase |
| v1.2 Phase 24's CPARITY-06 closed via "refuse more, ship less" while CVALID-01's core Arrow surface was required to clear in full, no exceptions | Distinguishing the milestone's falsifiable acceptance bar (Arrow, the real-world validation target) from the reach-as-allowed v1.1-fidelity layer let the milestone ship on schedule without softening its actual bar | ✓ Good — CVALID-01 exceeded its own bar (`-Ycheck:all` on both legs, not just the required one), while CPARITY-06's bounded refusals all matched pre-existing IR-path limits, introducing no new gap |
| `kettle-consumer-support` extracted BEFORE any sbt/Mill code was written (Phase 25, first phase of v1.3) | Prevents the exact anti-pattern v1.2 Phase 24 already found once (a denylist drifting between duplicated copies) — one shared module, never per-tool copies | ✓ Good — SHARE-01/02/03 Validated; confirmed by the milestone audit's integration check that no delivery-layer plugin reimplements classification/cache logic |
| sbt scope locked to 1.x only, NOT both 1.x and 2.x (Phase 26, TSPIKE-01) | A real measured probe confirmed sbt 1.x/2.x plugin artifacts are mutually incompatible (different Scala majors) — supporting both would mean two separate plugin builds for unproven demand | ✓ Good — kept Phase 27 tightly scoped; no user demand surfaced for sbt 2.x during the milestone |
| GAV-identical shadow-Maven-repo substitution mechanism rejected in favor of three separate tool-native overrides (Phase 26, TSPIKE-02) | A real scratch probe showed coursier's per-coordinate stickiness once warm-cached plus a hard checksum-mismatch failure — the shared mechanism would be fragile in exactly the case it exists to handle | ✓ Good — sbt (`managedClasspath`) and Mill (`compileClasspath`/`runClasspath`) each shipped independent, tool-native overrides without issue |
| scala-cli gets a documented, PROVEN manual redirect, not a native integration attempt (Phase 29, SCALACLI-01) | TSPIKE research established scala-cli has no post-resolution extension point at all — an architectural fact, not a gap closeable by more engineering; `SCALACLI-02` (a native wrapper) deferred to v2 pending demonstrated demand | ✓ Good — both `export --sbt`/`--mill` redirects measured working end-to-end against the real Phase 27/28 plugins, closing the loop honestly rather than leaving scala-cli users with silence |
| Frozen boundary widened to include `kettle-consumer`'s own `src/main` for the WHOLE of v1.3 (stricter than v1.2's one pre-blessed exception) | v1.3 is a delivery-only milestone — no Kotlin-fidelity work was in scope, so there was no reason to touch the engine at all | ✓ Good — byte-unchanged across all five phases, zero exceptions; five genuine engine gaps were found via `examples/consumer-showcase/` but correctly left untouched as out-of-milestone, tracked for v1.4 scoping instead |
| Scala 3.9.0 LTS matrix bump handled as v1.4 Phase 35 (a dedicated closing infra phase), not folded into an engine-fix phase and not deferred to v1.5 (user decision 2026-09-09, during Phase 30; 3.9.0 LTS shipped 2026-09-03, 6 days after the v1.4 roadmap was created) | Keeps each of the five engine-fix phases single-themed while still shipping v1.4 validated on the current LTS; the bump is a one-line `kettleScalaLatestVersion` change (VERSCFG-01) + a full both-legs re-gate + `tasty-core` check — discrete enough for its own phase, too cross-cutting to belong in a fix phase | ✓ Good — `3.8.4 → 3.9.0` latest leg, `3.3.8` LTS floor unchanged, `tasty-core` deliberately NOT bumped (written decision), zero Kettle engine `src/main` drift, zero 3.9-only residuals found |
| The "A1" tag-confusion family fix inserted as decimal Phase 34.1 mid-milestone rather than reopening Phase 30/31/32 (user decision 2026-09-11, during Phase 34) | The bug was discovered while building Phase 34's real-library showcase, AFTER Phases 30-33 had already closed and their own frozen-boundary claims were committed; re-opening a closed phase would break that project convention, while a fresh decimal phase preserves it and keeps the fix's own scope tight | ✓ Good — grew from a planned 7 plans to 8 mid-phase when a genuine 4th call site (`classParentApply`) was found by real measurement; escalated to the user, decided, integrated cleanly via the project's established plan-renumbering convention |
| Frozen boundary made STRICTER at each successive v1.4 phase (Phase 30: "the fix module only" → Phase 34.1: "exactly one `src/main` file, whole phase" → Phase 35: "ZERO `src/main` files, whole phase") | Each phase's own scope naturally narrowed as fixes landed — Phase 35 is pure infrastructure (a version bump + re-gate), so a zero-tolerance bar was both achievable and the right one to hold | ✓ Good — Phase 35 proved zero Kettle engine `src/main` drift across all 10 modules, its own closing gate's most rigorous frozen-boundary result yet |
| `--rerun-tasks` reserved for closing-plan blanket gates and RED-first checks only, NOT routine per-task verification (user decision 2026-09-13, during Phase 37) | Gradle's own caching/up-to-date checking is trustworthy for routine intra-plan checks — no known stale-cache false-green in this project's history; reserve the cache-busting cost for where freshness genuinely matters | ✓ Good — held from Phase 38 onward, no regression caught by the relaxation |
| Phase 41's EXAMPLE-02 left honestly `[ ]`/Pending rather than forced to `[x]`, given a measured 3/5 ROADMAP criteria (Phase 41, plan 41-05, mirroring plan 40-07's own VARARG-01 precedent) | Two of the five criteria are blocked by real, precisely root-caused engine defects outside Phase 41's own frozen boundary (examples-only) — no re-plan of Phase 41 itself could close them; a real, measured mechanism plus an honest blocker is more valuable than a tick that isn't true | ✓ Good — the milestone audit independently confirmed this as "partial," not "unsatisfied," and did not block calling v1.5 shippable |
| `gsd-tools`' `milestone complete`/`state`/`roadmap` write subcommands avoided in favor of direct hand-edits at every v1.5 phase AND milestone close (confirmed again at v1.5's own completion, 2026-09-17) | These subcommands are confirmed, repeatedly, to corrupt `STATE.md`'s history block and malform `ROADMAP.md`'s progress table via naive regex-based regeneration — first caught at plan 41-02, recurred at this milestone's own `complete-milestone` step | ✓ Good — caught immediately via `git diff` inspection each time, reverted, and hand-applied instead; zero corrupted content ever committed |
| Milestone audit's `tech_debt` verdict (SPEED-04/05 Pending) triggered two dedicated gap-closure phases (47, 48) rather than accepting the debt and shipping v1.6 as-is (user decision 2026-09-22, "Zatrzymaj — najpierw dopłacaj dług") | The user explicitly prioritized closing real, measured gaps over hitting a milestone-complete checkpoint with known debt outstanding | ✓ Good — both gaps closed with real root causes found and fixed (JVM-arch conditionality for SPEED-04, `kettleConsumerTool` store-time resolution for SPEED-05), re-audit returned `passed` |
| JUnit5 class-level parallelism's win/loss is JVM-architecture-conditional, not a fixed property of the config (Phase 47) | Phase 45's "0.95x slowdown" measurement was real but incomplete — it didn't control for the test JVM's `os.arch`/JDK selection or Gradle's own competing project-level parallelism; controlling both flipped the sign | ✓ Good — real win proven on native aarch64 with `--no-parallel`, real (smaller) win published for this repo's actual default config too, neither number hidden |
| Configuration-cache's structural fix REMOVES `kettleConsumerTool` entirely rather than wrapping/relocating its `Configuration` reference (Phase 48) | Three prior wrapping shapes (Phase 45) and two more (Phase 48 research) all measured failing — the `Configuration` itself is unserializable however it's referenced from cached task state; the real fix has to change WHAT gets resolved (moved to test-execution time), not how it's wrapped | ✓ Good — real both-legs gate PASS + genuine cache-reuse proof; fix (D), a project dependency, was measured working too but rejected on the FC-1.2 isolation constraint, not for failing |
| `dotc` `Context`-reuse spike (SPEED-06) canary-gated and scoped to a single test class, never a repo-wide default (Phase 46, per v1.5's own test-speed research recommendation) | A real, measured 5-6x per-compile speedup exists, but the canary going RED under reuse on both Scala legs (cross-compile symbol-table leakage) is a genuine correctness risk this project's own "measured, not forced" discipline requires refusing | ✓ Good — NO-GO recorded and respected; the gate firing correctly, not the speedup, is what the requirement asked for |
| v1.7 scoped to plain `suspend fun` ABI mapping only ("Level 1"), full `kotlinx-coroutines` support deferred to v2 (user decision, 2026-09-23) | Full coroutines support is a materially larger, separate effort (a meaningful slice of a concurrency runtime, not a TASTY-mapping problem); the ABI-mapping foundation is a coherent, shippable slice on its own | ✓ Good — 7 phases shipped cleanly in 2 days, 8/8 requirements Validated, zero scope creep back into coroutines primitives |
| `kettle-runtime` built as a new, deliberately minimal, Scala-only module with a dedicated `checkRuntimePurity` Gradle guard (Phase 50) | It ships onto real consumers' own runtime classpaths, unlike every other Kettle module (build-time only) — must never pull in `kotlinx-coroutines` or depend on any other Kettle module | ✓ Good — held through the whole milestone, guard never tripped by any of Phases 51-55 |
| Phase 53's scope explicitly widened beyond ROADMAP's literal SC1/SC2 wording to include interface default (concrete-bodied) methods and open/override virtual dispatch (user decision, during Phase 53 discuss-phase) | The narrower reading would have left the dominant real-world shape (Room/Retrofit-style DAO/service interfaces with default methods and overridable members) unproven | ✓ Good — both widened criteria (SC3/SC4) measured PASS via real JVM execution, zero new mapper/pickler code needed for SC4 (Kettle tracks no `isOpen`/modality field — every derived method is unconditionally non-final) |
| `kettle-runtime`'s own test suite rewritten from Kotlin (`MethodHandles` reflection) to direct Scala mid-milestone (user-initiated, during Phase 53 side-work) | Kotlin's suspend-call-site restriction is a front-end-only rule, not a bytecode restriction — a compiled `suspend fun` is an ordinary static method callable directly from Scala, so the reflection layer was unnecessary indirection Scala test code doesn't need | ✓ Good — same coverage, zero `MethodHandles` usage in kettle-runtime's own tests, `Continuation[-T]` contravariance and `Future.fromSuspend` naming adopted after real measurement against the full acceptance suite |
| The Unit-boxing gap (`kettle-runtime`'s `Future.fromSuspend` never unboxes Kotlin's real `Unit` singleton) disclosed and left unfixed across Phases 53/54/55 rather than patched ad hoc | It is a single, genuine, out-of-scope adapter-layer concern (Phase 50's module) — none of Phases 51-55's own `src/main` touches it; patching it inside an unrelated phase would violate that phase's own frozen boundary | ✓ Good — the milestone audit independently confirmed it's the SAME root cause recurring, not three bugs, and correctly classified it as non-blocking tech debt, not a requirement failure |
| `kettle-coroutines-runtime`'s new `VALUE_CLASS_MEMBER_BRIDGE`/`@JvmStatic`-detection gates widened mid-planning beyond CONTEXT.md's own locked scope, each time a real measured gap undermined the phase's own literal success criteria (62.1's `Duration.compareTo` name-mangling, 65's `Dispatchers.Default` object-member static dispatch) — both times presented to the user via AskUserQuestion rather than decided unilaterally | A locked CONTEXT.md decision is a starting hypothesis, not an unconditional contract — when real measurement finds it doesn't cover a case the phase's own ROADMAP wording implies should work, that's a genuine scope-widening decision only the user can make, distinct from a simpler non-expanding alternative Claude can apply directly | ✓ Good — both widenings, once approved, closed cleanly with zero regression; the alternative (ship a narrower fix and silently leave the gap) would have left `Dispatchers.Default`/`.IO` broken in practice |
| `kettle-coroutines-runtime`'s own closing gates (65/66/67) used the STRICT "whole blanket gate must pass" verdict rule, while 62.1/62.2/63/68/69 used a NARROWER rule (SC-critical tests green both legs + every other gate failure classified environmental/foreign) | The stricter three phases were building genuinely new, first-of-their-kind bridge mechanisms (the module itself, the reverse CPS bridge, Flow support) where full-gate confidence mattered more; the narrower-rule phases were surgical, single-themed changes with zero or near-zero production surface, matching 62.1/62.2/63's own already-established precedent | ✓ Good, but asymmetric — 65/66/67 remain honestly gate-Pending at v2.0's own close (three genuinely unsatisfied requirements), while every narrow-rule phase closed clean; worth deciding, at the next opportunity to re-run the gate, whether 65/66/67's own stricter bar should be relaxed to the same narrow rule rather than waiting indefinitely on an external rate limit |
| Phase 68's own CONTEXT.md-flagged risk (`SuspendChain`'s `Try`/`NonFatal` might swallow `CancellationException`) was investigated with a real, executed spike BEFORE any fix was planned, and found to be refuted, not confirmed | This milestone's own "measure before designing a fix" discipline applies equally to risks that turn out to be non-issues — building the fix first and discovering it was unnecessary would have been wasted, unreviewable work | ✓ Good — zero production code touched in Phase 68; the phase became test-authorship-only once research closed the question, and its own blanket gate passed clean on the first attempt, the only phase this milestone to do so |
| v2.0's milestone completion proceeded despite `gaps_found` (4 unsatisfied requirements), rather than spinning up a dedicated gap-closure phase first | Per the workflow's own documented "Proceed anyway" option: three gaps are purely environmental (an external Maven Central rate limit no amount of new engineering can fix) and the fourth is a pre-existing, already-deferred user scope decision (`BOUNDS-02` method-level) — a gap-closure phase cannot manufacture a decision only the user can make, nor force an external rate limit to clear | — Pending (re-run the blanket gate for Phases 65/66/67 when convenient; the `BOUNDS-02` scope decision remains genuinely open for the next milestone or a future ad hoc session) |
| KT-59644 (`expect class` + companion-object collision) investigated and resolved NOW via a dedicated real-measurement spike, rather than accepted as a documented-but-unresolved residual risk (user decision, 2026-10-05, "zbadać i rozstrzygnąć teraz") | A flagged risk left open costs ongoing uncertainty for every future phase that touches companion objects; a real fixture compile + `javap -v` diff settled it definitively in one spike | ✓ Good — cleared: scoped to the Native klib metadata frontend, fixed upstream in Kotlin 1.9.20, long before Kettle's pinned 2.4.0, zero semantic bytecode difference measured |
| KMP-04 treated as "prove it already works, widen coverage, add a regression test" rather than "write a fix" once Phase 71's own research measured the roadmap's premise FALSE against the real pinned compiler (Phase 71) | Building a fix for a bug that doesn't reproduce would be wasted, unreviewable work — the same "measure before designing a fix" discipline this project applied to Phase 68's refuted `Try`/`NonFatal` risk (v2.0) | ✓ Good — zero production code change, `ExpectActualDefaultExtractionTest`/`ExpectActualDefaultAcceptanceTest` both green against the completely unmodified codebase on the first attempt |
| KMP-05's `abbreviatedType`-preference scoping rule requires BOTH `ResolvedClassifier.JavaOrMetadataless` AND jar-local alias declaration, not `JavaOrMetadataless` alone (Phase 71 planning, confirmed necessary by the planner's own independent code read) | An unscoped `JavaOrMetadataless`-only rule would rename every ordinary consumed use of kotlin-stdlib's own JVM `actual typealias`es (`ArrayList`, `HashMap`, `Exception` → their Java equivalents) to a type with no Scala symbol, breaking every real library already consumed | ✓ Good — `AbbreviatedTypeAliasTest`'s own stdlib `ArrayList` negative control confirms it stays unrenamed; zero golden-byte movement on ordinary typealias fixtures |
| KMP-05's fixture built as a hand-written, multiplatform-compiled SYNTHETIC alias (`AtomicRef<T> = AtomicReference<T>`), not the real published `kotlinx-atomicfu-jvm` (Phase 71 research) | The real, currently-published `atomicfu-jvm:0.33.0` no longer exhibits this alias shape — `AtomicRef` became a genuine standalone class upstream, confirmed by direct jar disassembly — so the roadmap's own motivating example could not be proven against a real library at all | ✓ Good — the fixture still proves the mechanism end-to-end via real `kotlinc`→Kettle→`scalac`→JVM, just not against a real library; KMP-06's own real-library sweep (Phase 72) separately confirmed no real KMP library in this project's toolchain exhibits the shape either |
| Phase 72's dotted-source-file-facade fix (`KFileDecl.facadeBaseName`) accepted as an in-scope production change, despite Phase 71/72's own research predicting zero new engine mechanism was needed anywhere in this milestone | A real, measured latent gap (`kotlinx.coroutines.CompletionHandler` silently skipped from the derived jar) was found DURING the real-library sweep itself — KMP-06's own bar ("zero expect/actual-specific defect") could not honestly be claimed while a real masked gap sat unfixed, even though the gap itself is general, not expect/actual-specific | ✓ Good — one-line fix, re-derivation confirmed on the real coroutines jar (4 skips → 0), zero golden-byte movement on any other fixture |
| Mid-milestone architecture correction (2026-10-08, user-identified): separate "which `kotlinc` compiled the input" from "which KGP version builds Kettle's own tool," reverting two plans (75-02/75-03) executed under the wrong model | The original ROADMAP conflated these, causing two wasted plan executions before the user caught it — Kettle's own modules always build with Kettle's own current/latest Kotlin pin, full stop | ✓ Good — corrected scope shipped cleanly; this conflation pattern now tracked as a standing feedback memory for future version-matrix work |
| After Phase 74's NO-GO verdict on the classpath/stdlib-metadata-ceiling problem, attempt a full fix (Phase 76) rather than quietly dropping the `1.9.x`/`2.0.x` legs from the compiler-plugin's differential suite (user decision, 2026-10-08) | The user explicitly chose the harder, full-scope path over a softened disclosed-partial result | ✓ Good — fixed on the first real attempt, zero escalation; reversed what was the single biggest scope-reduction risk of the whole milestone |
| Distinct Gradle TASK NAMES (`testKt19`/`testKt20`), never a `-PkotlinVersion` flag, as the per-Kotlin-line selector (Phase 75's hand-off constraint to Phase 76) | A `-P` flag would re-introduce the exact "rebuild everything N times" model the architecture correction had just rejected | ✓ Good — honored exactly by Phase 76 and invoked by byte-for-byte-identical task names in Phase 77's `ci.yml`, confirmed by the milestone's own integration check |
| The new per-line test tasks wired into the EXISTING per-Scala-leg CI job, not a new YAML matrix axis (Phase 77) | Kettle's own module compilation happens once per Scala version regardless of Kotlin-line count — a naive 6-job matrix would have been needlessly expensive for no additional signal | ✓ Good — zero new CI job added; `testKt19`/`testKt20` run inside the existing `./gradlew build` invocation per leg |
| At Phase 77's closing checkpoint, close the milestone on local CI-equivalent evidence only rather than pushing 376+ unpushed commits to observe a real GitHub Actions run (user decision) | No outward-facing action (push/PR) was taken without the user explicitly choosing it — consistent with treating git push/publish as a checkpoint, not an autonomous step, even under a broader autonomy directive | ✓ Good — disclosed honestly in the gate verdict and REQUIREMENTS.md rather than hidden; push remains available whenever the user wants the real run |
| Skip the generic 4-parallel-researcher milestone-kickoff research pass for v2.3 | `kotlin-reflect-feasibility.md` was already HIGH-confidence, measurement-backed, both originally-open loops independently closed in a follow-up session before the milestone even started | ✓ Good — zero redundant research spent; Phase 78's own phase-level research still ran and found real, useful staleness the milestone-level spike had accumulated |
| Run phase-level research for Phase 78 anyway, despite the existing milestone-level research | Phase-level research found and corrected real staleness (`kettleKotlinVersion` 2.4.0 → 2.4.20) and surfaced an architectural constraint (`kettle-consumer` cannot depend on `kettle-testkit`) that materially shaped where the consumer-path acceptance test had to live | ✓ Good — the staleness/constraint would have caused real rework if only the milestone-level spike had been trusted |
| Fix the unplanned `kettle-metadata-frontend` classifier bug in-band during Phase 78 rather than deferring it to a new phase | Same conceptual bug as the planned `Scala3TypeMapping.kt` fix, found mid-plan while running the plan's own acceptance test — genuinely in scope per the project's "Rule 1: bug, in scope" convention, not scope creep | ✓ Good — fixed on the first attempt, both generation paths now consistent, caught by the plan's own test rather than shipping a silent gap |
| Sequence Phase 79 (docs) strictly after Phase 78 (engineering), never in parallel | Doc corrections should cite the confirmed, tested boundary Phase 78 establishes, not the research's own preliminary measurement | ✓ Good — Phase 79's `gsd-verifier` independently confirmed the docs matched Phase 78's measured facts word-for-word, zero drift |
| Use a surgical `git update-index --cacheinfo` technique for the `docs/FEATURE_PARITY.md` row fix instead of a plain file edit + `git add` | The project owner's pre-existing, unrelated, file-wide uncommitted edit to that same file would otherwise have been silently committed by a plain `git add` | ✓ Good — independently re-verified by the plan-checker, executor, phase-verifier, and milestone integration-checker; the owner's edit survived byte-identical at every checkpoint |
| Phase 82 scoped strictly to ARROWFACADE-01's literal `FunctionN`-parameter wording, not the ROADMAP's original four-symptom grouping (scope decision, `82-VALIDATION.md`) | Fresh measurement found only ONE of the four cited symptoms (`MemoizedDeepRecursiveFunction$default`) actually matched the literal requirement; the other three are distinct, unrelated root causes (vararg bound erasure, `kotlin.Result` box-bridge, `Nothing`/`Void` erasure), and a stale `NicheAPI`/`RedundantAPI` citation turned out not to exist in the pinned jar at all | ✓ Good — kept the phase single-themed and shippable in one closing plan; all three carved-out gaps recorded as distinct, measured `docs/FEATURE_PARITY.md` entries, not silently dropped |
| Phase 82's SC2 (both delivery paths) accepted as satisfied on Gradle-direct confirmation plus sbt/Mill's own successful compile+run, despite both sbt/Mill test assertions failing on an unrelated, pre-existing `kotlin-stdlib` jar-identity probe mismatch (orchestrator decision, reproduced on the pre-phase base before accepting) | The actual delivery mechanism (compile+run) demonstrably worked on all three tools; only an unrelated, already-pre-existing probe assertion blocked a direct skip-line count on two of the three legs — fixing that separate defect was out of ARROWFACADE-01's scope | ✓ Good — disclosed plainly in `82-GATE-EVIDENCE.md`/`docs/FEATURE_PARITY.md` as a caveat, not hidden; the probe mismatch itself tracked as a new Active item for a future milestone |
| v2.4's milestone archival performed entirely via hand-edit (ROADMAP/REQUIREMENTS/PROJECT/STATE), never `gsd-tools milestone complete`, reconfirming the v1.5-established precedent at every phase AND the milestone close itself | The same corruption risk documented at v1.5's close (naive regex-based regeneration truncating `STATE.md`/malforming `ROADMAP.md`) applies equally to the milestone-level archival subcommand — never exercised differently just because the operation is bigger | ✓ Good — `git diff --stat` confirmed only intended files changed at every checkpoint, zero corrupted content committed |
| ERASURE-02 fixed via a host/facade descriptor SPLIT (a new kotlinc-host-erasure mode), not a flip of the existing scalac-side `REFERENCE_ALIASES["scala.Nothing"]` tables (Phase 86, planner measurement) | Flipping the scalac-side tables alone removed the derivation skip but left the real Scala call site linking against `scala.runtime.Nothing$` via `javap`-confirmed real scalac 3.9.0 bytecode, throwing `NoSuchMethodError` — the tables were already correct; only the HOST descriptor needed to diverge | ✓ Good — a real kotlinc fixture proven on a real JVM; both scalac-side tables stayed byte-identical, a dedicated test pins their agreement |
| DEFARG-06's arbitrary-subset omission generalized the mapper's overload-ENUMERATION loops only, under a `MAX_DEFAULT_SUBSET_CANDIDATES = 64` budget cap, rather than building real Scala default-getters (Phase 87, planner measurement) | `RuntimeBackingSpec`/`DefaultForwarderRuntimeBacking` were already mask-generic — a real, reverted end-to-end measurement proved a non-adjacent multi-drop worked with zero runtime-backing changes; only the mapper's enumeration needed widening, with a budget cap to bound combinatorial blowup | ✓ Good — real kotlinc→Kettle→scalac(`-Werror`)→JVM proof for function/method/constructor; zero `kettle-tasty-emitter`/`CaseClassSynthesis`/`copy()` changes |
| RAISE-01/VALCLASS-12's real root cause redirected from the ROADMAP-named `CONTEXT_RECEIVER_OR_RAISE` gate to `RuntimeBackingSpec.buildDirectBoxBridge`'s `def.params`-only scope, after research found the gate unreachable on any real derivation path (Phase 88, research + planner source read) | `skippedParameterKinds` is populated for no kind by either front end — the gate is dead code; the real bridge-building code dropped a function's context parameters and extension receiver, explaining both `flatMap`'s skip and `toResult`'s "no such member" skip | ✓ Good — fixed via a new `Scala3DefDef.directBridgeReceiver` marker; fresh cache-cleared re-measurement found the real Arrow skip list EMPTY (0/8 pre-fix entries remain) |
| `ResultKt.flatMap`'s Scala 3/Dotty cross-file toplevel-name collision (Arrow's `Either.kt` and `Result.kt` both declaring a top-level `flatMap` in package `arrow.core`) accepted as a disclosed Known gap rather than chased further (Phase 88) | The collision is a genuine Dotty package-merge limitation exposed BY the VALCLASS-12 fix, not caused by it, and `flatMap` isn't named in VALCLASS-12's own literal wording — `flatMap` is confirmed genuinely runtime-backed (not skipped), just not independently callable | ✓ Good — disclosed in `docs/FEATURE_PARITY.md` Known gaps and the milestone audit; does not block VALCLASS-12's tick |
| v2.5's own requirements rescoped from 16/12 to 8/6 BEFORE any phase started, via direct code verification rather than trusting the originating project memory (2026-10-13) | The memory and `docs/FEATURE_PARITY.md`'s Deferred table it was built from were substantially stale — 6 items already shipped in v2.0, 1 (`BOUNDS-02`) blocked on an upstream fix not a Kettle defect, 1 not an engine gap at all; building fix phases for already-shipped or non-existent gaps would have been pure waste | ✓ Good — caught before any phase was planned, zero wasted phase-level work; the correction itself documented in `REQUIREMENTS.md`'s own Scope Note for future reference |
| v2.5's milestone archival performed entirely via hand-edit (ROADMAP/REQUIREMENTS/PROJECT/STATE/RETROSPECTIVE), never `gsd-tools milestone complete`, reconfirming the v1.5/v2.4-established precedent | Same standing corruption risk; never exercised differently regardless of milestone size | ✓ Good — `git diff --stat` confirmed only intended files changed, zero corrupted content committed |
| v2.6's binding Rule-1/Rule-3 scope override: any real Kettle engine gap found while sweeping real-world libraries is disclosed in `docs/FEATURE_PARITY.md`, NOT fixed inline, confirmed with the user before Phase 90 started (2026-10-18) | This milestone's entire purpose was finding and precisely disclosing gaps at 10-library breadth, not fixing them one at a time as found — fixing in-band would have turned a diagnostic sweep into an unbounded, unplannable fix milestone | ✓ Good — a milestone-wide, 2-source-independent zero-engine-fix check across the whole `b95c2945..HEAD` range (81 commits) found exactly 3 pre-existing-bug-fix commits and zero sweep-disclosure fixes |
| 10-library candidate split: 8 genuinely new libraries + 2 deliberate re-confirmations (`kotlinx-coroutines-core`, `kotlinx-datetime`) rather than 10 all-new libraries (Phase 89 lock) | `kotlinx-datetime`'s `Instant`/`Clock` surface had visibly drifted toward `kotlin.time` since Kettle's last measurement at v1.4/v1.5; re-confirming already-shipped coverage under v2.6's harsher real-value-asserted bar was worth a sweep slot, not wasted ground | ✓ Good — both re-confirmations landed FULL PASS; the coroutines-core reconfirmation also caught and fixed a stale version-catalog pin (1.8.0 → 1.11.0) with zero behavioral regression |
| Sweep waves (Phases 90-92) closed sequentially, each with its own independent `gsd-verifier` pass, rather than parallelizing all three waves at once | A phase's closing plan (collision test + FEATURE_PARITY disclosure + requirement ticks) depends on that wave's own findings being final; parallelizing waves risked a later wave's disclosure contradicting an earlier wave's already-closed one | ✓ Good — zero cross-wave disclosure contradiction found by Phase 93's own closing integration check |
| moshi-kotlin's whole-jar derivation abort (COMMUNITY-05) accepted as a measured BLOCKED verdict and disclosed as a Known gap, rather than chased to a fix within the sweep | Per the binding scope override, even a derivation-crash-level finding stays diagnostic-only in this milestone — the guard's "zero sidecars could mean either nothing-to-derive or a silent mapper failure" ambiguity is a real, non-trivial engine question, not a quick patch | ✓ Good — disclosed precisely (not a library-specific defect, a general risk for any similarly all-plain-class jar), zero scope creep into a fix |
| v2.6's milestone archival performed entirely via hand-edit (ROADMAP/REQUIREMENTS/PROJECT/STATE/RETROSPECTIVE), never `gsd-tools milestone complete`, reconfirming the v1.5/v2.4/v2.5-established precedent | Same standing corruption risk; never exercised differently regardless of milestone size or diagnostic-only scope | ✓ Good — `git diff --stat` confirmed only intended files changed at every checkpoint, zero corrupted content committed |
| HTMLDSL-04's fix narrowed to trailing-block default-overload generation with declared-first collision precedence, rather than a full flat-arity-to-two-curried-lists pickler/mapper rewrite (Phase 106, pre-authorized by REQUIREMENTS.md's own "hypothesis to verify, not a guaranteed fix" framing) | An explicit-argument-plus-braced-block call (`h.body(null) { ... }`) needs a genuine multi-clause `Scala3DefDef`/pickler model change — out of this milestone's measured scope; the narrower trailing-block mechanism restores the library's own canonical curried call shape for the dominant real-world case without that larger rewrite | ✓ Good — measured and disclosed, not forced; the remaining two-curried-list gap re-pinned as a tripwire, not silently dropped |
| HTMLDSL-03/HTMLDSL-06's cross-library reach measured via a disposable detached-worktree probe (temporary println instrumentation inside the shared mapper/metadata function) before trusting a "this library only" claim (Phases 103/104) | A shared-emitter-function fix's reach is routinely broader than its originally-named scope, per this project's standing measurement-first discipline | ✓ Good — found the fix reached ~98 kotlinx-html tag builders (not 13) plus exposed-core/koin-core/kotlin-logging (Phase 103), and 581 star-projection slots across 7 libraries beyond kotlinx-html (Phase 104) |
| Every one of v2.8's 5 phases got a fresh, independent `gsd-verifier` pass during the milestone audit itself, not just its own self-reported `GATE-EVIDENCE.md`/`VALIDATION.md` | This milestone had never had that independent step run before this audit — closing the same gap v2.7's audit found and retroactively filled for 3 of its phases | ✓ Good — all 5 independently confirmed `passed`, zero discrepancy against self-reported evidence |
| v2.8's milestone archival performed entirely via hand-edit for Key Decisions/Context/Active/Validated (ROADMAP/REQUIREMENTS/AUDIT archived via `gsd-tools milestone complete`, but PROJECT.md's own evolution review and STATE.md verification done by hand), reconfirming the v1.5/v2.4/v2.5/v2.6-established precedent | Same standing corruption risk for anything the CLI doesn't fully delegate — PROJECT.md's narrative evolution genuinely requires AI interpretation, not mechanical archival | ✓ Good — `git diff --stat` confirmed only intended files changed at every checkpoint, zero corrupted content committed |
| v2.9's three genuinely new lines (2.1.x/2.2.x/2.3.x) collapsed into one shared, parametrized `registerKotlinLineTestTask` Gradle helper (Phase 110) instead of a third/fourth hand-copied block | Two hand-duplicated blocks (`testKt19`/`testKt20`) was already the ceiling for that pattern; a third copy-paste would have made the per-line drift risk (KTMATRIX-05's own motivating complaint) worse, not better | ✓ Good — six call sites now share one definition, independently confirmed by the milestone's integration check (one `tasks.register<Test>`, one `resolutionStrategy.eachDependency`) |
| The `-Xcontext-parameters` opt-in-flag decision made ONCE on Kotlin 2.2.x (Phase 111) and reused verbatim on 2.3.x (Phase 112), not re-measured per line | The flag's need is a property of the Kotlin compiler version crossing a stability threshold (Preview at 2.2.0, Stable at 2.4.0), not of each individual line — re-litigating it per line would be pure repeated cost for an already-settled question | ✓ Good — Phase 112 smoke-measured `-Xallow-holdsin-contract` as a genuinely separate, line-specific question (found NOT NEEDED, diverging from the plan's own prediction) rather than assuming the reuse covered everything |
| KTMATRIX-09 (current-line kctfork/Kotlin skew) closed via disclosure in `docs/COMPATIBILITY.md`, not a forced version override (Phase 113) | No kctfork release targets Kotlin 2.5.x yet — there is nothing to pair with; forcing an override would either fail to resolve or silently pin a mismatched artifact | ✓ Good — the real measured classpath (`kotlin-compiler:2.5.0-Beta2` alongside kctfork 0.14.0's unforced `kotlin-compiler-embeddable:2.4.20`) quoted verbatim in the docs; tracked as KTMATRIX-11 for a future milestone once kctfork catches up |
| v2.9's milestone archival performed entirely via hand-edit (ROADMAP/REQUIREMENTS/PROJECT/STATE), never `gsd-tools milestone complete` or `gsd-tools commit --files` for any multi-file-sensitive commit, reconfirming the v1.5/v2.4-v2.8-established precedent — this time triggered by a NEW, concretely observed failure mode | `gsd-tools commit --files <path>` was found, mid-milestone, to commit the ENTIRE git index rather than scoping to `--files`'s pathspec — it swept 11 files of a concurrent peer session's uncommitted work (an `emitter`→`emitter/asm` restructure) into a Phase-113 verification commit; caught and fixed via `git reset --soft` to the pre-commit SHA (restores the index without touching any file's content) plus a plain `git commit -- <explicit path>` | ✓ Good — fixed within the same turn, zero content lost (confirmed `git status --short` byte-identical to pre-incident state for every non-owned path), recorded as a standing feedback memory (`gsd_tools_commit_files_not_scoped`) so no future session trusts that flag again |
| v2.11's milestone-wide `classfile`/`asm` exclusion (standing since v2.10) was lifted mid-milestone (2026-11-05) once the user confirmed that concurrent session was their own and no longer running, unblocking Phase 129's `RuntimeBackingPass.kt` decomposition on the spot rather than deferring it again | The blocker was real and external, not a standing architectural exclusion — once it genuinely cleared, re-litigating the deferral would have cost a whole milestone's worth of real decomposition work for no reason | ✓ Good — Phase 129 shipped cleanly, 12/12 sealed-subtype branches extracted, zero behavior change |
| Phase 130's whole-milestone scope guard classified every commit in the full `388d2b84..9dc1235b` range individually and attributed MIXED `src/main` files per-commit, rejecting a faster filename-set `comm -23` subtraction shortcut | Subtraction would have silently dropped files carrying both a legitimate phase commit and a foreign commit, understating the real MIXED count (demonstrated concretely on 6 named files) | ✓ Good — 0 unclassified commits across 128, every foreign episode named by SHA including the live session's own `9dc1235b` refactor |
| 7 of v2.11's 8 phases were missing their own `VERIFICATION.md` (closed via manual wave orchestration or `/gsd:plan-phase`+`/gsd:execute-phase` without a verifier step ever spawned) — closed retroactively via 7 parallel `gsd-verifier` dispatches during the milestone audit, each reusing Phase 130's own fresh gate evidence instead of re-running Gradle | A missing `VERIFICATION.md` is a hard blocker for `/gsd:audit-milestone`'s own step-2 rule; re-running ~2h+ of Gradle per phase retroactively would have been pure waste when Phase 130's whole-milestone gate already covers the same ground | ✓ Good — all 7 independently returned `passed`, zero discrepancy against self-reported phase evidence |
| v2.11's milestone audit classified as `tech_debt`, not `passed`, and the milestone was completed anyway rather than inserting an extra cleanup phase | 6 of 8 phases carry disclosed, bounded deferred items — none blocking any requirement, all pre-existing disclosures from each phase's own `deferred-items.md`, mostly blocked on a concurrent peer session's own in-progress work rather than anything actionable now | ✓ Good — tracked explicitly as Active backlog above rather than silently dropped or forced into a premature `passed` |
| v2.11's milestone archival performed entirely via hand-edit (ROADMAP/REQUIREMENTS/PROJECT/STATE/MILESTONES), never `gsd-tools milestone complete` or any `gsd-tools` state/roadmap-WRITE subcommand, reconfirming the v1.5-v2.10-established precedent | Same standing corruption/scoping risk documented at every prior milestone close; never exercised differently regardless of milestone size | ✓ Good — `git diff --stat` confirmed only intended files changed at every checkpoint, zero corrupted content committed |

---
*Last updated: 2026-11-07 — v2.12's roadmap created (phases 131-140) then corrected to 131-141 by its own
first research round: the roadmapper's own Phase 131 research re-verified all 8 COMMUNITY2 candidates
(jackson-module-kotlin confirmed a duplicate of v2.6 Phase 90, swapped for `clikt`; MockK/Kotest's v2.6
"Tier-2/3 stretch candidate" status disclosed, not a reversal); Phase 135 research found `KTypeRef`'s real
shape diverges from a literal Phase-125 mirror (1 invariant not 4, wider `.copy()` blast radius) and
recommended a lower-risk nested-`Shape` design instead; Phase 136 research found DEDUP-09 unblocked
(contrary to the requirement's own blocker framing), re-measured DEDUP-10's real site count, and found
COMMENT-02 far bigger than assumed (67 files, not 15) — split out to new Phase 141; Phase 137 research
found the 292 `ScalaOracle.compile(` sites split into 6 structural clusters, not a binary fits/doesn't-fit
call — 56% (Cluster 1) need brand-new fixture infrastructure the user then confirmed building (not
descoping), restructuring Phases 138-140 into build-infra → bulk-migrate → close. Two further
user-initiated additions landed mid-session: `TESTUTIL-01` (a new `assertThrows<T>` helper, placed in a
new `java-test-fixtures` source set on `kettle-util` — this repo's first use of that Gradle plugin) folded
into Phase 136. REQUIREMENTS.md grew from 17 to 19 requirements; ROADMAP.md's Phase Details fully rewritten
for Phases 131-141; this file's Thread A/B/C bullets corrected to match.
Previously: 2026-11-07 — v2.12 gained a third thread mid-scoping: the user noticed a large residual
`ScalaOracle.compile(` footprint and asked whether it could be folded into the existing `ConsumerFixture`
folder-fixture pattern "like before." A fresh repo-wide grep measured 292 call sites across 127 files —
far larger than any single v2.11 dedup item — so rather than silently absorbing it, AskUserQuestion
confirmed scope ("Dodać jako nowy wątek do v2.12", then "to jako dodatkowa faze" for phase placement).
Added `FIXTURE-01/02/03` (triage → batched migration → final zero-match re-grep) to REQUIREMENTS.md;
PROJECT.md's Goal and Target features extended with Thread C.
Previously: 2026-11-06 — v2.12 Community Build Round 2 & v2.11 Residual Cleanup started: scope confirmed
with the user across two exchanges the same day — first "kontynuuj tę listę" (build v2.12 from the v2.11
tech-debt residual list), then an unprompted follow-up asking whether to run a second community-build
sweep against popular Kotlin libraries, resolved via AskUserQuestion to "Połączyć oba" (combine both
threads in one milestone) rather than picking one. "Current State" replaced with "Current Milestone: v2.12
Community Build Round 2 & v2.11 Residual Cleanup"; the four now-actionable v2.11 residual Active items
(`INVARIANT-06`, the `URLClassLoader` sites, duplicated local helpers, comment-citation residuals)
re-labeled "Now scoped to v2.12"; the kept flat-shape factory and the two GSD-tooling artifacts explicitly
confirmed permanently out of scope (both disclosed-as-intentional, not leftovers) rather than carried
forward as open backlog. A tentative, not-yet-verified 8-library community-build-round-2 candidate list
(Ktor, Kotest, MockK, Okio, jackson-module-kotlin, SQLDelight, arrow-fx-coroutines, kotlinx-io) recorded for
Phase [N]'s own Foundation phase to re-measure and lock, per this project's standing measurement-first
discipline — not trusted as final here.
Previously: 2026-11-06 — v2.11 Idiomatic-Kotlin & Readability Refactor II shipped: 22/22 requirements,
8/8 phases, milestone audit `tech_debt` (zero critical blockers; 6 of 8 phases carry disclosed, bounded
deferred items — see `.planning/milestones/v2.11-MILESTONE-AUDIT.md`), archived to
`.planning/milestones/v2.11-*`. "Current Milestone: v2.11" section replaced with "Current State" (v2.11
closed, next milestone not yet scoped); 22 new ✓ Validated requirement lines added
(DEDUP-01/02/03/04/05/06/07/08, COMMENT-01, CALLBACK-01-05, INVARIANT-01-05, HELPER-01, BUILD-01,
DECOMP-01); the "v2.11 now scoped" placeholder replaced with a "Resolved in v2.11" note plus `INVARIANT-06`
and 5 new disclosed tech-debt Active items (the deferred `URLClassLoader` sites, the kept flat-shape
factory, comment-citation residuals, duplicated local helpers, two GSD-tooling artifacts); 6 new Key
Decisions rows added.
Previously: 2026-11-05 — v2.11 Idiomatic-Kotlin & Readability Refactor II started: scope confirmed with
the user (2026-11-05, both the original "new milestone after v2.10 closes" choice and the mid-closure
scope expansion to a 6-point, multi-agent refactor/cleanup sweep). "Current State" replaced with "Current
Milestone: v2.11"; the former "Reserved for v2.11" placeholder under Requirements → Active removed (now
redundant with the Current Milestone target-feature list).
Previously: 2026-11-05 — v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit shipped: 19/19
requirements satisfied, 9/9 phases, milestone audit `passed` (zero critical cross-phase gaps; a concurrent
peer session's `f06e4903` ASM-wrapper migration disclosed and excluded by SHA throughout, rather than hidden
or silently relied upon). Archived to `.planning/milestones/v2.10-*`.
Previously: 2026-11-04 — v2.9 Kotlin Version Matrix Extension shipped: 9/9 requirements satisfied, 6/6
phases, milestone audit `passed` (zero critical gaps, cross-phase integration independently re-verified
end-to-end: fresh `printResolvedVersions`/`testAllKotlinLines --dry-run`/CI-gate reruns, two fresh
detached-worktree test reruns matching baselines byte-for-byte). Archived to `.planning/milestones/v2.9-*`.
Previously: 2026-11-03 — v2.9 Kotlin Version Matrix Extension started: scope confirmed with the user after
a session that bumped `kettleKotlinVersion` to 2.5.0-Beta2 and fixed a real `jvmOwnerInternalName`/
`jvmFacadeInternalName` regression it exposed; "Current State" replaced with "Current Milestone: v2.9 Kotlin
Version Matrix Extension".
Previously: 2026-10-27 — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes shipped: 5/5 requirements
satisfied, milestone audit `passed` (zero cross-phase integration gaps, 5/5 phases independently
goal-backward verified — this milestone's first-ever independent `gsd-verifier` pass on every phase,
Nyquist-compliant), archived to `.planning/milestones/v2.8-*`. "Core Value" extended with the v2.8
accomplishment sentence; "Current Milestone" section replaced with "Current State" (v2.8 closed, no next
engine-gap milestone scoped yet — user's standing priority is a full repo-wide refactor/cleanup audit
first); 5 new ✓ Validated requirement lines added (HTMLDSL-03/04/05/06, DATETIME-01); the "Not yet scoped to
any milestone — disclosed residuals from v2.7's own phases" Active bullet list replaced with a "Resolved in
v2.8" note plus one new disclosed-residual Active item (the untested Phase 105/106 trailing-block +
cross-file-merge intersection, from the milestone audit's own tech debt).
Previously: 2026-10-24 — v2.7 Community Build Gap Fixes shipped: 12/12 requirements satisfied, milestone
audit `tech_debt` (zero critical cross-phase gaps, 9/9 phases independently goal-backward verified —
3 phases needed a retroactive `gsd-verifier` pass since they were executed via manual wave orchestration,
Nyquist-compliant), archived to `.planning/milestones/v2.7-*`. "Core Value" extended with the v2.7
accomplishment sentence; "Current Milestone" section replaced with "Current State" (v2.7 closed, next
milestone not yet scoped); 12 new ✓ Validated requirement lines added (TESTINFRA-01, STDLIB-01, SERFIX-01/02,
EXPOSED-01/02, REFLECT-01, COLL-01, DI-01, LOGCRASH-01, HTMLDSL-01/02); the "Not yet scoped to any
milestone — disclosed by v2.6's own sweep" Active bullet list replaced with a "Resolved in v2.7" note plus
5 new disclosed-residual Active items (the five kotlinx-html/kotlinx-datetime gaps that became v2.8's own
scope) and one post-close tech-debt fix (Arrow coverage ratchet baseline).
Previously: 2026-10-20 — v2.6 Community Build shipped: 13/13 requirements satisfied, milestone audit
`passed` (zero cross-phase integration gaps, 5/5 phases independently goal-backward verified,
Nyquist-compliant), archived to `.planning/milestones/v2.6-*`. "What This Is" and "Core Value" both
extended with the v2.6 accomplishment sentence; "Current Milestone" section replaced with "Current State"
(v2.6 closed, next milestone not yet scoped); 13 new ✓ Validated requirement lines added (COMMUNITY-01
through 13, including the honest PARTIAL/BLOCKED verdicts, none rounded up); a new "Not yet scoped to any
milestone — disclosed by v2.6's own sweep" Active bullet list added naming all 12 disclosed engine gaps
(full detail in `docs/FEATURE_PARITY.md`, tracked for next-milestone scoping in the
`project_kettle_v2_6_community_build_gap_candidates` memory); 6 new Key Decisions rows added. No next
milestone scoped yet — the user's standing intent is a dedicated fix milestone scoped from the disclosed
gap pool, via `/gsd:new-milestone` whenever the user is ready.
Previously: 2026-10-18 — v2.5 Fidelity Gap Closure shipped: 8/8 requirements Validated, milestone audit
`passed` (8/8 integration links wired across the 3-source cross-reference, 6/6 phases independently
goal-backward verified, zero critical cross-phase gaps, Nyquist-compliant), archived to
`.planning/milestones/v2.5-*`. "What This Is" extended with the v2.5 accomplishment sentence; "Current
Milestone" section replaced with "Current Milestone: Planning Next (Community Build)" (v2.5 closed, next
milestone not yet scoped); 8 new ✓ Validated requirement lines added; the "Resolved in v2.5 scoping" Active
note replaced with "Resolved in v2.5" plus 4 new disclosed-residual Active items (Nothing-typed
class/interface member gap, `flatMap` cross-file collision, `copy()`'s narrower DEFARG-06 scope, the two
untested-but-structurally-independent combo shapes from the milestone audit's tech debt); 7 new Key
Decisions rows added. User confirmed (2026-10-17, during Phase 88) that a "community build" milestone —
downloading popular real-world Kotlin libraries and measuring derivability — is next, ahead of
`kotlin.reflect`/version-matrix/test-speed candidates that all turned out to be already shipped when
checked during this audit.
Previously: 2026-10-13 — v2.5 full rescoping: direct verification against the real codebase (production
source, KDoc, and passing tests, not just `docs/FEATURE_PARITY.md`'s own wording) found most of the
`project_kettle_v2_5_fidelity_gap_candidates` memory's 16 requirements were stale. 6 were duplicates of
already-shipped v2.0 work (`VALCLASS-10`/`DEFARG-05`/`EXTRACT-08`/`FIDELITY-17`/`INNER-03`/`FIDELITY-18`
equivalents — `INNER-03`'s duplicate status confirmed via a real passing test whose own name ends "--
SHIPPED"), 3 needed narrowing to a real residual (`VALCLASS-09`/`11`/`12`), and 1
(function-literal-with-receiver DSL ergonomics) turned out not to be an engine gap at all (Scala 3 has no
matching syntax, already correctly documented). `docs/FEATURE_PARITY.md` corrected in the same pass — its
Deferred table had several rows directly contradicting this file's own Validated section. Down to 8
requirements across 6 phases (83-88), not 16/12; ROADMAP.md/REQUIREMENTS.md rebuilt accordingly; "Current
Milestone: v2.5" Goal/Target features and the Active section's Arrow-sub-gap note both corrected.
Previously: 2026-10-13 — v2.5 requirements review corrected `BOUNDS-02`'s scope: direct verification
(checking the real GitHub issue + a live `scala-cli` compile against the just-released Scala 3.10.0) found
its blocker is an unreleased upstream `scalac` fix (scala/scala3#27176/#27178, milestoned 3.10.1), not a
Kettle-side erasure bug as this file's own prior framing assumed. Pulled back out of v2.5; `BOUNDS-02`'s
Active bullet corrected with the real mechanism and tracking links, reverted from `[x]` to `[ ]`.
Previously: 2026-10-13 — v2.5 Fidelity Gap Closure started: scope drawn directly from the user-confirmed
`project_kettle_v2_5_fidelity_gap_candidates` memory (set during v2.4) plus one resolved open decision
(`BOUNDS-02`'s method-level half — user chose to fix the erasure divergence). "Current State" replaced with
"Current Milestone: v2.5 Fidelity Gap Closure"; the `BOUNDS-02` Active bullet and the 3 Arrow-sub-gap
Active bullets both marked resolved-into-scope rather than left duplicated across both sections.
Previously: 2026-10-13 — v2.4 Engine Bug Fixes shipped: 3/3 requirements satisfied, milestone audit
`tech_debt` (zero critical blockers; accumulated deferred items disclosed and already feeding the next
milestone's scope — see Active), archived to `.planning/milestones/v2.4-*`. "What This Is" and "Core Value"
both extended with the v2.4 accomplishment sentence; "Current Milestone" section replaced with "Current
State" (no milestone in progress); 3 new ✓ Validated requirement lines added; 2 resolved Active items
removed (and EXAMPLE-02's split status updated to reflect the partial resolution), 5 new Active items added
(3 newly-measured Arrow sub-gaps, the sbt/Mill probe-mismatch finding, the no-combined-test coverage gap)
plus the user-confirmed next-milestone candidate scope recorded explicitly; 4 new Key Decisions rows added.
Previously: 2026-10-10 — v2.3 Kotlin Reflect Support shipped: 5/5 requirements Validated, milestone audit
`passed` (5/5 integration links wired, zero broken cross-phase wiring, zero orphaned requirements), archived
to `.planning/milestones/v2.3-*`. "What This Is" and "Core Value" both extended with the v2.3 accomplishment
sentence (Core Value got one too — unlike v2.2, this milestone added a genuine new interop capability, not
just test-matrix infrastructure); "Current Milestone" section replaced with "Current State" (no milestone in
progress); 5 new ✓ Validated requirement lines added; 2 new Active tech-debt items (KTOOL-03 still deferred,
`examples/feature-showcase/README.md`'s stale wording); 6 new Key Decisions rows added.
Previously: 2026-10-09 — v2.3 Kotlin Reflect Support started: scope drawn directly from the completed
`kotlin-reflect-feasibility.md` spike (both open loops already closed with real measurements) rather than a
fresh questioning pass, since the feature was already deeply, specifically researched. "Current State"
replaced with "Current Milestone: v2.3 Kotlin Reflect Support".
Previously: 2026-10-09 — v2.2 Kotlin Version Matrix shipped: 18/18 requirements Validated, milestone audit
`passed` (14/14 integration links wired, zero broken cross-phase wiring), archived to
`.planning/milestones/v2.2-*`. "What This Is" extended with the v2.2 accomplishment sentence; "Current
Milestone" section replaced with "Current State" (no milestone in progress); 18 new ✓ Validated requirement
lines added; 3 new Active tech-debt items (production per-line artifact delivery, the pre-existing
`kettle-gradle-plugin:test` 429 hazard, no real GitHub Actions run observed); 6 new Key Decisions rows added.
Previously: 2026-10-08 — v2.2 Kotlin Version Matrix started: user-confirmed scope (1.9.x/2.0.x/2.4.x crossed
with the full Scala LTS/latest matrix, full representative test package per leg), Current Milestone section
added.*
