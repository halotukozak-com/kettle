
# Requirements: Kettle v1.5 Engine Gap Closure

**Defined:** 2026-09-12
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it directly
from Kettle-generated TASTY, no Java-interop fallback needed.

## v1 Requirements

Fixes for the five real, still-open Kettle engine gaps navigated around (not fixed) in
`examples/consumer-showcase` during v1.4, plus two closely-related already-diagnosed items from the same
generics/erasure and robustness surface. Each requirement is already root-caused (see
`.planning/research/post-v1.4-candidates.md` and `.planning/research/unsupported-construct-triage.md`) —
this is fix-and-regression-test work, not exploratory feature work, matching v1.4's own precedent.

### Robustness

- [x] **ROBUST-01**: `DerivedJarAssembler.assembleFromModule`'s emit loop isolates each unit's derivation
  failure with a per-unit `try/catch` — one throwing unit is recorded as a located skip and derivation of
  the rest of the jar continues, instead of aborting the whole jar

### Generics & Erasure

- [x] **LENS-01**: A method/constructor type parameter whose bound references an enclosing class type
  parameter (e.g. `class LensInjector<IN, OUT> { fun <R : OUT> invoke(...): R }`) no longer throws
  `IllegalArgumentException` at Kettle's emission time — confirmed fixed against real
  `org.http4k.lens.{LensExtractor, LensInjector, BiDiLens}`. Validated:
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` (SC1, PASS). Note: SC2's real-JVM
  execution rung is separately blocked by an unnamed `Query$` module-facade supertype-backing defect and by
  COMPANION-02 (Phase 38) — LENS-01's OWN criterion (SC1) is fully Validated; those two blockers are a
  DIFFERENT, already-scoped-elsewhere gap, tracked for convergence at Phase 41 (EXAMPLE-02), not a LENS-01
  shortfall.
- [x] **FBOUND-01**: A bounded method type parameter (`fun <T : Comparable<T>> maxOf(...)`) is no longer
  erased to `Object` in the module-facade forwarder's descriptor, so the consumer call succeeds instead of
  failing with a descriptor mismatch. Validated:
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` (SC3 + SC4, both PASS).

### Companion-Surface Backing

- [x] **COMPANION-01**: `@JvmField`-hoisted static constants on a Kotlin class (e.g. `Status.OK`,
  `Status.CREATED`) are modeled with real classfile backing reachable from Scala, not as unbacked companion
  getter methods — confirmed fixed against real `org.http4k.core.Status`. Validated:
  `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` (SC1, PASS).
- [x] **COMPANION-02**: Kotlin invoke-style companion factories (`operator fun invoke`, e.g.
  `Response(status, version)`) and their real, correctly-backed companion factory siblings (e.g.
  `Response.create(...)`) are both callable from Scala under their real names — confirmed fixed against
  real `org.http4k.core.Response`. Validated:
  `.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` (SC2 + SC3, both PASS).

### Default-Parameter Bridging

- [x] **DEFAULTBRIDGE-01**: A Kotlin function using the compiler's internal `$default`/`OverloadMarker`
  default-parameter overload-bridging convention derives a Scala-callable form (a real default value, or a
  synthesized no-marker overload) instead of requiring an uncallable internal sentinel parameter — confirmed
  fixed against real `kotlinx.datetime.TimeZoneKt.atStartOfDayIn`/`toInstant`. Validated:
  `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md` (SC1-SC4, all PASS). Note: the
  phase's own full blanket gate was deferred to a milestone-end v1.5 full rerun per explicit user direction —
  DEFAULTBRIDGE-01's own acceptance bar (real kotlinx-datetime-jvm, both Scala 3 matrix legs) is independently
  proven via plans 39-02/39-03's own already-committed rung-3 evidence, cited in full in the gate document.

### Generic Arrays

- [x] **VARARG-01**: A Kotlin `vararg` parameter of a generic type (`kotlin.Array<T>`) is consumable from
  Scala — confirmed fixed against real `org.http4k.routing.routes(vararg RoutingHttpHandler)` and
  `routes(vararg Pair<Method, HttpHandler>)`. Validated:
  `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` (Gap closure section, SC1/SC2 both
  PASS). Measured PARTIAL at Phase 40's first close (plans 40-01..40-07); closed by the gap-closure wave
  (plans 40-08..40-11) via `@targetName`-based JVM-name disambiguation of same-erasure repeated-parameter
  overloads.

### Module-Facade Supertype Backing

- [x] **QUERYFACADE-01**: A Kettle-derived module-facade for a plain Kotlin `object X : SomeGenericSuperclass(...)`
  (not a companion object) propagates that object's real supertype onto the emitted facade class, so a value
  typed via that object is JVM-assignable wherever its declared supertype is statically required — confirmed
  fixed against real `org.http4k.lens.Query` (currently throws `VerifyError` on real JVM execution). Newly
  minted for Phase 40.1 (37-04's finding, previously untracked by any requirement ID). Validated:
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` (SC1/SC2/SC3 all PASS) — the
  derived `org/http4k/lens/Query$` declares `super_class org/http4k/lens/BiDiLensSpec` (not
  `java.lang.Object`), and a real Scala 3 consumer executes `LensSpecKt.string(Query).required(...).meta.
  location` on a real JVM, returning the real, kotlinc-baked `"query"` string, both Scala 3 matrix legs, zero
  regression to COMPANION-01/COMPANION-02 or the Arrow marker-ctor path.

### Milestone Acceptance

- [ ] **EXAMPLE-02**: `examples/consumer-showcase` is rewritten to use the real, idiomatic Kotlin API for all
  five original gaps once fixed — real `Status.OK`, real `Response.create(...)`, real
  `routes(vararg ...)`, real `Clock.System.now().toLocalDateTime(zone)`, real typed `Lens` API
  (`Query.string()`, `Path.of()`, `Body.auto()`) — zero workarounds remaining, real derive → real scalac
  compile → real JVM execution on both Scala 3 matrix legs

## v2 Requirements

Deferred to a future milestone. Tracked but not in this roadmap.

### Fidelity Completeness (residual findings)

- **A8**: `org.http4k.core.Wildcard`'s stale-default `Object.toString()` (real Kotlin `data object`
  singleton's own `toString` not respected)
- **A9**: `class Sorter<T : Comparable<T>>`'s self-referencing class-level f-bound cyclic-reference gap
  (dotc `[E046]` error, needs a `TYPEREFsymbol`+prefix writer)
- **A10**: `kettle.reach.AppliedIntRepo`'s `NoSuchMethodError` (generic-bridge boxing mismatch)
- The broader `unsupported-construct-triage.md` backlog (Buckets B/C/D — value-class deep cuts, delegated
  properties, general nested-class hosting, `reified` curated helpers, `Raise` DSL, HKT)

### Delivery & Tooling

- **METALS-01**: IntelliJ's native sbt importer not resolving Kettle's classpath substitution (Metals/BSP
  already works)
- **`kettle-runtime`**: manual coroutine-interop helpers (`Deferred`/`Flow` → Scala equivalents)
- Codebase comment de-slop (GSD-agnostic comment pass) — user chose to wait until fidelity work stops
  churning the engine core

## Out of Scope

| Feature | Reason |
|---------|--------|
| A8/A9/A10 (Wildcard toString, Sorter cyclic-reference, AppliedIntRepo NoSuchMethodError) | Newer, smaller, independent findings surfaced only once v1.4's A1 fix unblocked far enough to reach them — each its own contained investigation, not part of this milestone's already-diagnosed five-gap scope |
| `METALS-01`, `kettle-runtime`, comment de-slop | Explicit prior user decisions to defer/wait, unchanged by this scoping pass |
| General fidelity-completeness backlog (Buckets B/C/D) | Bigger, less-diagnosed surface than this milestone's seven already-root-caused items; its own future milestone |
| A true scala-cli-native wrapper (`SCALACLI-02`), `DOCTOR-01`, Scala 2 → TASTY | Unchanged from prior milestones' own explicit deferrals |

## Traceability

Which phases cover which requirements. Filled during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| ROBUST-01 | Phase 36 | Validated |
| LENS-01 | Phase 37 | Validated |
| FBOUND-01 | Phase 37 | Validated |
| COMPANION-01 | Phase 38 | Validated |
| COMPANION-02 | Phase 38 | Validated |
| DEFAULTBRIDGE-01 | Phase 39 | Validated |
| VARARG-01 | Phase 40 | Validated |
| QUERYFACADE-01 | Phase 40.1 | Validated |
| EXAMPLE-02 | Phase 41 | Pending |

**Coverage:**
- v1 requirements: 9 total (8 original + QUERYFACADE-01, minted 2026-09-16 for inserted Phase 40.1)
- Mapped to phases: 9/9 ✓
- Unmapped: 0 ✓

---
*Requirements defined: 2026-09-12*
*Last updated: 2026-09-17 — Phase 41 closed (41-05, CLOSING): EXAMPLE-02 left `[ ]`/Pending in
`REQUIREMENTS.md`, NOT ticked. Real measurement
(`.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md`) renders three of
ROADMAP Phase 41's five success criteria `PASS` — SC1 (`Status.OK`/sibling constants replace
`Status.fromCode(Int)`), SC2 (`Response.create(...)` replaces `MemoryResponse`), SC3 (real `routes(vararg
...)` `T*` dispatch replaces the fully-qualified non-vararg overload) — and two `PARTIAL`: SC4 (a real,
still-open dotc cross-facade `toLocalDateTime` collision in the real, unmodified `kotlinx-datetime-jvm:0.8.0`
jar keeps ROADMAP's own literal `Clock.System.now().toLocalDateTime(zone)` shape unreachable; a substituted
`describeClockPath()` demonstration proves the real, already-Validated DEFAULTBRIDGE-01 mechanism instead,
but is not rounded up to PASS) and SC5 (the real `Query.string()` lens is constructed and independently
proven via `lensProof`, but never swapped into the router's own live request-handling dispatch; `Path.of()`
stays unconstructed behind a NEW, still-open companion-backing `NoSuchMethodError` on `Path$.of`'s own
factory; `Body.auto()` stays permanently blocked by Kotlin's own reified-generics language boundary plus a
second, independent `json(WsMessage$Companion)` any-overload-completion crash). Per this project's own
established discipline (plan 40-07's own precedent for VARARG-01), EXAMPLE-02 gets `[x]`/Validated only if
all five criteria render `PASS` — three of five is a real, measured mechanism plus two precisely
root-caused, disclosed blockers, not a tick that is not true. Both matrix legs (3.9.0, 3.3.8) confirmed
identical on all five criteria — no version-gated divergence. The milestone-end v1.5 full blanket
both-legs gate, twice deferred (Phase 39, Phase 40) to this closing plan, is now discharged: 268 classes /
1800 tests / 0 failures / 0 errors on both legs (3.3.8 leg carrying 3 pre-existing, version-gated skips
matching Phase 37's own recorded baseline exactly). Frozen boundary held: the ONLY `src/main` file touched
across this whole five-plan phase is `examples/consumer-showcase/src/main/scala/Main.scala` — zero Kettle
engine `src/main` files. Two NEW, still-open findings named and routed forward, neither silently absorbed:
(1) `org.http4k.lens.Path$.of(...)`'s own CONSTRUCTION throws `NoSuchMethodError` at real JVM execution (a
companion-backing-family defect, first measured by this phase's own Wave-0 spike, no requirement ID, no
assigned phase); (2) `json(WsMessage$Companion)`'s own any-candidate-forces-completion crash blocks
`http4k-format-jackson`'s non-inline alternative (a new manifestation of the already-tracked `okio.ByteString`
mechanism, no requirement ID, no assigned phase). 8/9 requirements Validated, 1 Pending (EXAMPLE-02, Phase
41 — final, measured disposition, not "not yet planned").*
*Prior: 2026-09-16 — Phase 40.1 closed (40.1-04, CLOSING): QUERYFACADE-01 ticked Validated, evidence
`.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md` (three PASS verdicts, one per
ROADMAP Phase 40.1 success criterion — no PARTIAL to gate against). The derived `org/http4k/lens/Query$`
module facade now carries `super_class org/http4k/lens/BiDiLensSpec` (37-04's own pre-fix baseline was
`java/lang/Object`), and a real Scala 3 consumer's `LensSpecKt.string(Query).required(...).meta.location`
executes on a real JVM returning the real, kotlinc-baked `"query"` string, both Scala 3 matrix legs, zero
regression to COMPANION-01/COMPANION-02 or the real Arrow `None`/`Option` marker-ctor path. Frozen boundary:
exactly TWO `src/main` files (`ClassFileEditor.kt`, `ModuleFacadeRuntimeBacking.kt`) — one beyond ROADMAP's
own one-file planning-time expectation, named explicitly with its reason (`ClassFileEditor.moduleClass`
structurally could not emit a multi-argument `super(...)` call; `40.1-RESEARCH.md` predicted this correction
before any code was written). This is the requirement Phase 40.1 was inserted specifically to close — Phase
41's own SC5 Lens-API dependency on the `Query$` supertype defect is now discharged (`Body.auto()` remains
untested, out of this phase's own artifact scope; `Path.of()` was already reachable per 37-04). 8/9
requirements Validated, 1 Pending (EXAMPLE-02, Phase 41, not yet planned).*
*Prior: 2026-09-16 — Phase 40's gap-closure wave (plan 40-11, CLOSING) ticked VARARG-01 Validated.
Real re-measurement (`.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`'s Gap closure
section) against real, unmodified `http4k-core:6.58.0.0` shows both `routes(vararg RoutingHttpHandler)` and
`routes(vararg Pair<Method, HttpHandler>)` now LINK and EXECUTE with real Scala `T*` syntax, both Scala 3
matrix legs — the derived `org/http4k/routing/Http$package$` facade now declares the two colliding
overloads under distinct, `@targetName`-disambiguated real JVM names (`routes$vararg$RoutingHttpHandler`/
`routes$vararg$Pair`) instead of reverting both to array descriptors, closing the collision plan 40-06/40-07
measured and left Pending. History preserved, not erased: SC1/SC2 were measured PARTIAL at Phase 40's first
close (plans 40-01..40-07, evidence unchanged) and closed by the four-plan gap-closure wave (40-08 SPIKE,
40-09 TASTY-emission half, 40-10 runtime-backing half, 40-11 real-http4k re-measurement + this bookkeeping
call). 7/8 requirements Validated, 1 Pending.*
*Prior: 2026-09-16 — Phase 40 closed (40-07): VARARG-01 stays `[ ]` Pending, NOT ticked. Real
measurement (`.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`, SC1/SC2 both PARTIAL)
shows real `org.http4k.routing.routes(vararg RoutingHttpHandler)` and `routes(vararg Pair<Method,
HttpHandler>)` collide on an identical Seq-shaped facade descriptor — plan 40-05's collision fallback
correctly reverts both to their array descriptors, but plan 40-04's TASTY pickler is not coordinated with
that later decision, so a real Scala `T*` call COMPILES but throws `NoSuchMethodError` at real JVM execution,
for both overloads, both Scala 3 matrix legs. This defeats VARARG-01's own literal acceptance bar ("confirmed
fixed against real `routes(vararg ...)`"). The phase's own real, measured mechanism (the Seq→Array forwarder
bridge) IS proven working end-to-end for the non-colliding case (SC3/SC4 both PASS, plan 40-05's synthetic
rung-3 GREEN proof); only the same-erasure overload-collision shape remains open, named and routed
(`@targetName`-based disambiguation) in `.planning/phases/40-generic-array-vararg-support/deferred-items.md`.
Frozen boundary: 11 `src/main` files carry VARARG-01's own semantic logic (10 beyond ROADMAP's own
single-file planning-time expectation, all individually named in `40-GATE-EVIDENCE.md`), plus one
`kettle-testkit` test-infrastructure file disclosed separately. This is the first v1.5 closing plan to leave
its own requirement unticked given a measured, honest PARTIAL, per this plan's own explicit instruction not
to force a tick to make the phase look complete. 6/8 requirements Validated, 2 Pending.*
*Prior: 2026-09-16 — Phase 39 closed (39-04): DEFAULTBRIDGE-01 ticked Validated, evidence
`.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md` (four PASS verdicts, one for
each ROADMAP Phase 39 success criterion, citing plans 39-01/39-02/39-03's own already-committed task-level
evidence — a fresh full blanket-gate sweep was explicitly deferred to a milestone-end v1.5 full rerun per
user direction, logged in `.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md`). Frozen
boundary: FOUR `src/main` files carry DEFAULTBRIDGE-01's own semantic logic
(`KotlinToScala3Mapper.kt`/`RuntimeBackingSpec.kt`/`DefaultForwarderRuntimeBacking.kt`, the plan's own
three-file expectation, plus `OperatorAliasRuntimeBacking.kt`, an exhaustiveness-only auto-fix beyond it) —
attributed via commit-level inspection rather than a literal `git diff --name-only` emptiness, since a large,
unrelated, concurrent repo-wide cleanup wave landed dozens of other `src/main` commits during this phase's
own execution window (already disclosed by 39-02/39-03-SUMMARY.md at the time, re-confirmed at this closing
plan). Two carried-forward findings named and routed to Phase 41/future (the class/object-member
extension-function-with-default shape; the `invoke$default`/`jvmMethodName` bonus fix). 6/8 requirements
Validated, 2 Pending.*
*Prior: 2026-09-14 — Phase 38 closed (38-06): COMPANION-01 / COMPANION-02 ticked Validated, evidence
`.planning/phases/38-companion-surface-backing/38-GATE-EVIDENCE.md` (four PASS verdicts, one for each
ROADMAP Phase 38 success criterion; full blanket gate green on both Scala 3 matrix legs — default leg
resolved 3.9.0: 260 classes/1724 tests/0 failures; LTS floor 3.3.8: 260 classes/1724 tests/0 failures/3
pre-existing version-gated skips matching Phase 37's own recorded baseline exactly; frozen boundary held —
seven `src/main` files, identical to the plan's own pre-stated expected shape, four carried-forward
findings named and routed to Phase 39/41/unscoped-future-work, none silently dropped). One of Phase 37's own
two named SC2 Rung-D blockers (COMPANION-02) is now discharged; the other (the `Query$` module-facade
`super_class` defect) remains open, still routed to Phase 41 — `37-GATE-EVIDENCE.md` itself left untouched.
5/8 requirements Validated, 3 Pending.*
*Prior: 2026-09-13 — Phase 37 closed (37-07): LENS-01 / FBOUND-01 ticked Validated, evidence
`.planning/phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md` (four PASS verdicts + one honest
PARTIAL for SC2's real-JVM-execution rung, blocked by an unnamed Query$ defect + COMPANION-02, both
carried forward to Phase 38/41; full blanket gate green on both Scala 3 matrix legs; six `src/main` files
changed — the five expected plus 37-06's own plan-authorized `Scala3TypeMapping.kt` BUILTINS row). 3/8
requirements Validated, 5 Pending.*
*Prior: 2026-09-12 — ROADMAP.md created by `/gsd:new-milestone`'s roadmapper: 6 phases (36-41),
8/8 requirements mapped, zero orphaned requirements. Sequencing: Phase 36 (ROBUST-01, lands first to
de-risk everything downstream) -> Phase 37 (LENS-01 + FBOUND-01, batched generics/erasure fix) ->
Phase 38 (COMPANION-01 + COMPANION-02, batched companion-surface backing fix) -> Phase 39
(DEFAULTBRIDGE-01, independent) -> Phase 40 (VARARG-01, independent) -> Phase 41 (EXAMPLE-02, closing
milestone-acceptance phase depending on Phases 37-40).*
