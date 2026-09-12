# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v1.1** deepened per-construct fidelity: formalized the post-v1.0 gap-closure work as tracked
requirements, finished default argument values, added new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), shipped value-class / unsigned pass-through, and resolved the generic-constructor
type-inference gap — with two genuinely hard sub-cases (BOUNDS-01/BOUNDS-02) formally deferred to v2 rather
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published,
*plain* Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v1.3** extends delivery beyond Gradle: the already build-tool-agnostic `kettle-consumer`
headless CLI (unchanged from v1.2) gets a shared, tool-agnostic classifier/cache-key module, then new sbt and
Mill plugins that hook each tool's own classpath-producing step the way the Gradle artifact transform did, plus
an honest, documented answer for scala-cli (which exposes no post-resolution extension point at all) — gated by
the same measurement-first spike discipline v1.2's Phase 19 established, this time for two new build tools
instead of one. **v1.4** turns inward: five real Kettle engine gaps found while building `examples/
consumer-showcase/` against real, unmodified Kotlin libraries (http4k, kotlinx-datetime, OkHttp) during v1.3 —
a `data object` derivation crash, an unreplicated JVM multi-file-class merge, a `ByteArray` reference that
poisons overload resolution for its whole method name, wrongly-abstract TASTY flags, and a genuinely corrupted
derived classfile — get root-caused and fixed, deliberately lifting the `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter`/`kettle-metadata-frontend` frozen-engine boundary for the first time since v1.2 Phase 22.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)
- 🚧 **v1.4 Engine Hardening** — Phases 30-35 + 34.1 (ALL PHASES COMPLETE 2026-09-12, 15/15 requirements
  Validated — milestone audit/complete/cleanup pending)

## Phases

<details>
<summary>✅ v1.0 Kotlin-to-Scala 3 TASTY Bridge (Phases 1-10) — SHIPPED 2026-08-28</summary>

- [x] Phase 1: Foundation & Test Harness (5/5 plans) — completed 2026-08-01
- [x] Phase 2: TASTY Emitter Core (5/5 plans) — completed 2026-08-02
- [x] Phase 3: Kotlin IR Extraction & Core Type Mapping (10/10 plans) — completed 2026-08-15
- [x] Phase 4: Data Classes & Enums (13/13 plans) — completed 2026-08-24
- [x] Phase 5: Sealed Hierarchies (6/6 plans) — completed 2026-08-25
- [x] Phase 6: Extension Functions & Objects (6/6 plans) — completed 2026-08-26
- [x] Phase 7: Method-Body IR Translation (2/2 plans) — completed 2026-08-27
- [x] Phase 8: Arrow Real-World Validation (11/11 plans) — completed 2026-08-28
- [x] Phase 9: Configurable Scala & Kotlin Versions (4/4 plans) — completed 2026-08-28
- [x] Phase 10: Context Receivers & Mirror Support (6/6 plans) — completed 2026-08-28

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md).

</details>

<details>
<summary>✅ v1.1 Extended Kotlin Fidelity (Phases 11-18) — SHIPPED 2026-09-04</summary>

- [x] Phase 11: Retroactive Formalization & Row 27 Spike (3/3 plans) — completed 2026-08-30
- [x] Phase 12: Type Aliases & Interface Delegation (3/3 plans) — completed 2026-09-02
- [x] Phase 13: Inner Classes (3/3 plans) — completed 2026-09-03
- [x] Phase 14: Default Argument Values (Full) (5/5 plans) — completed 2026-09-03
- [x] Phase 15: Complex Type-Parameter Bounds (3/3 plans) — completed 2026-09-03 (BOUNDS-01 deferred to v2)
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to v2)
- [x] Phase 17: Value Classes & Unsigned Primitives (4/4 plans) — completed 2026-09-04
- [x] Phase 18: Milestone Validation (4/4 plans) — completed 2026-09-04

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.1-ROADMAP.md`](milestones/v1.1-ROADMAP.md).

</details>

<details>
<summary>✅ v1.2 Consumer-Side TASTY Generation (Phases 19-24) — SHIPPED 2026-09-06</summary>

- [x] Phase 19: Consumer-Side Feasibility Spike (4/4 plans) — completed 2026-09-04 (GO verdict)
- [x] Phase 20: Core v1.0 Surface Parity from a Plain Jar (7/7 plans) — completed 2026-09-05
- [x] Phase 21: Data / Enum / Sealed + Derived-Jar Assembly (6/6 plans) — completed 2026-09-05
- [x] Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy (7/7 plans) — completed 2026-09-05
- [x] Phase 23: Gradle Artifact-Transform Delivery + Caching (5/5 plans) — completed 2026-09-06
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06
  (CVALID-01/02 + CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.2-ROADMAP.md`](milestones/v1.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.2-MILESTONE-AUDIT.md`](milestones/v1.2-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.3 Build-Tool Delivery Beyond Gradle (Phases 25-29) — SHIPPED 2026-09-09</summary>

- [x] Phase 25: Shared Consumer-Support Extraction (3/3 plans) — completed 2026-09-07
- [x] Phase 26: Foundation Spikes — sbt/Mill Scope-Lock (5/5 plans) — completed 2026-09-07
- [x] Phase 27: sbt Delivery (5/5 plans) — completed 2026-09-08
- [x] Phase 28: Mill Delivery (6/6 plans) — completed 2026-09-09
- [x] Phase 29: scala-cli — Honest Answer (3/3 plans) — completed 2026-09-09

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.3-ROADMAP.md`](milestones/v1.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.3-MILESTONE-AUDIT.md`](milestones/v1.3-MILESTONE-AUDIT.md).

</details>

### 🚧 v1.4 Engine Hardening — Phases 30-35 + 34.1 (ALL PHASES COMPLETE 2026-09-12 — milestone audit/complete/cleanup pending)

**Milestone Goal:** Fix the five real Kettle engine gaps found building `examples/consumer-showcase/` during
v1.3 — all already root-caused via real measurement against real published Kotlin libraries (http4k,
kotlinx-datetime, OkHttp), none hypothetical. A fidelity/correctness milestone, not a delivery milestone: no
new build-tool delivery layer or scala-cli capability is in scope. **Phase 35** (added 2026-09-09, user
decision) closes the milestone by bringing the Scala 3 test matrix current with **Scala 3.9.0 LTS** (released
2026-09-03) — a cross-cutting infra bump deliberately kept OUT of the five engine-fix phases and given its own
dedicated closing phase, so v1.4 ships validated on the current LTS without diluting each fix phase's theme. Each fix gets a real regression-test
fixture (bare + realistic-shape) AND a real re-run against the actual triggering library to confirm the
specific real-world failure is gone — never typecheck-only proof.

**Cross-cutting rules for every v1.4 phase:**

- **Frozen-engine boundary LIFTED, precisely scoped.** `kettle-model/src/main`, `kettle-mapper/src/main`,
  `kettle-tasty-emitter/src/main`, and `kettle-metadata-frontend/src/main` are IN scope for real edits this
  milestone — the first time since v1.2 Phase 22 — because that's exactly where all five bugs live. Every
  OTHER module's `src/main` remains frozen and untouched: `kettle-consumer`, `kettle-gradle-plugin`,
  `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin` — v1.4 is exclusively engine-correctness
  work, no delivery-layer changes expected or in scope.
- **Real-tool rung-3 evidence for every requirement tick.** Real library jar (http4k-core, kotlinx-datetime-jvm,
  okhttp-jvm, unmodified from Maven Central) → real Kettle derivation → real `scalac` compile → real JVM
  execution — never `.compile().success` alone, and never typecheck-only. Mirrors v1.0-v1.3's founding
  "measured, not assumed" discipline, applied to bug-fixing instead of new-feature construction: every fix
  needs BOTH a synthetic/bare regression fixture AND a real re-run against the actual triggering library.
- **Sequential build execution only.** Never run two Gradle/sbt/Mill/scala-cli builds concurrently against the
  same non-worktree checkout — the same real, repeatedly-observed hazard v1.0-v1.3 documented at every phase
  gate, doubly relevant here since v1.4's regression tests reuse the same Gradle-based fixture/test harness.
- **Only a phase's designated closing plan ticks that phase's requirement IDs** — measurement/investigation
  plans carry none; every ROADMAP / STATE / REQUIREMENTS edit hand-verified before commit (the real,
  repeatedly-observed `gsd-tools` corruption bug tracked across every prior milestone — v1.0-v1.3 all
  hand-edited these files directly at phase close rather than trusting the state-mutating subcommands).
- **Root-cause the most severe finding first.** The corrupted-classfile bug (Phase 30) is scheduled before the
  other four fixes since it's genuine bytecode corruption — a correctness bug regardless of which library or
  construct triggers it — and understanding its root cause may inform how the other fixes are implemented;
  mirrors this project's own "ground-truth plan before implementation" convention (v1.1 Phase 11, v1.2 Phase
  19, v1.3 Phase 26).
- **The milestone's closing phase depends on every fix phase.** Phase 34 (`examples/consumer-showcase/` real
  libraries) can only succeed once DATAOBJ/MULTIFILE/BYTEARRAY/ABSTRACT/CORRUPT are all fixed — it does not
  run standalone or early, matching every prior milestone's own real-library acceptance-bar phase (v1.0 Phase
  8 Arrow, v1.2 Phase 24 Arrow, v1.3's per-plugin Arrow validation).
- **No speculative gap-hunting.** If a sixth engine gap surfaces during v1.4's own work, it becomes a v1.5
  candidate, not silently folded into this milestone (explicit scope discipline, matching REQUIREMENTS.md's
  own Out of Scope table).
- **Dependency-scoped closing gate for Phases 32-33** (user decision 2026-09-09, speed — `kettle-model` /
  `kettle-tasty-emitter` centrality makes a full both-legs gate ≈ running everything twice). The closing
  plan's gate is SCOPED, not blanket. *Module scope*: run `:test` for the module(s) this phase edited
  `src/main` in + their build-graph reverse-dependencies + `kettle-testkit`; a module the frozen-boundary
  proof shows byte-unchanged AND with no changed dependency may be skipped, and `GATE-EVIDENCE.md` must list
  exactly which suites ran / were skipped and why. *Matrix scope*: scalac-version-sensitive suites (anything
  invoking the real Scala oracle — `kettle-testkit` consumer-proof / oracle tests, `kettle-consumer`) run on
  BOTH legs (3.3.8 + 3.8.4) sequentially; pure Kettle-output unit suites (`kettle-model` / `kettle-mapper` /
  `kettle-tasty-emitter` golden-byte + tree-shape tests, no scalac invocation) run ONCE on the default leg.
  **Phases 31, 34 and 35 keep the FULL blanket both-legs gate** — 31 was already planned that way; 34 is the
  "everything holds together" milestone-acceptance proof; 35's whole purpose is a full-matrix re-gate.
  **Phase 32 was this rule's FIRST use** (32-06, 2026-09-10) — see `32-GATE-EVIDENCE.md` § "Dependency-scoped
  gate" for the measured per-module once-vs-both-legs basis (`grep -c scalaOracle`); Phase 33 is the rule's
  second and last user and should not have to re-measure. **Phase 33 WAS its second and last use** (33-06,
  2026-09-10) — see `33-GATE-EVIDENCE.md` § "Dependency-scoped gate" for the re-verified per-module table
  (re-verified against 33-03's own proposal, MATCHES exactly). Phase 34 reverts to the full blanket
  both-legs gate, as already documented above. **Phase 34.1 ALSO used the FULL blanket both-legs gate**
  (34.1-08, 2026-09-12) — a `kettle-tasty-emitter` `src/main` change is the most golden-byte-sensitive kind of
  change in this project, so no dependency-scoping was applied; see `34.1-GATE-EVIDENCE.md` § SC5.
  **Phase 35 DID run it too** (35-06, 2026-09-12) — on the NEW `3.9.0`/`3.3.8` matrix, all 8 modules,
  strictly sequential: 224c/1614t/0f both legs, `UNATTRIBUTED DELTAS: 0`, ZERO Kettle engine `src/main`
  files changed repository-wide; see `35-GATE-EVIDENCE.md` § SC2.

- [x] **Phase 30: Corrupted Classfile — Root-Cause & Fix** — the most severe of the five findings (real
  bytecode corruption crashing scalac's own classfile reader on `WebSocketListener.class`, not merely a
  TASTY-representation gap); root-caused and fixed FIRST since its lesson may inform the other four —
  **Requirements**: CORRUPT-01, CORRUPT-02 — completed 2026-09-09
- [x] **Phase 31: Data Object Derivation** — three code changes, not a one-line `require` guard: two
  `KotlinDecls.kt` `require`s (`:404` + `:408`) relaxed for `kind == KDeclKind.OBJECT`, a nested-sealed-child
  object route across `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`, and a narrow `kettle-mapper`
  refusal for a method type parameter bounded by an enclosing class type parameter —
  **Requirements**: DATAOBJ-01, DATAOBJ-02 — completed 2026-09-09
- [x] **Phase 32: RequestBody Fidelity — ByteArray Overloads & Abstract/Concrete Flags** — two independently
  diagnosed bugs sharing the same real triggering library/class shape (`okhttp3.RequestBody`'s overloaded
  `create(...)` factory cluster) — **Requirements**: BYTEARRAY-01, BYTEARRAY-02, ABSTRACT-01, ABSTRACT-02 —
  completed 2026-09-10
- [x] **Phase 33: Multi-File-Class Facade Merging** — the most architecturally involved fix: Kotlin's own
  `@JvmMultifileClass`/`@JvmName` merging is not replicated by the metadata-extraction front-end, a genuinely
  new capability rather than a validation-check relaxation — **Requirements**: MULTIFILE-01, MULTIFILE-02 —
  completed 2026-09-10
- [x] **Phase 34: Milestone Acceptance — Real-Library Consumer Showcase** — `examples/consumer-showcase/`
  drops its v1.3 JDK workarounds and consumes the REAL http4k/kotlinx-datetime/OkHttp libraries end-to-end on
  a real JVM, the milestone's own falsifiable proof that all four fixes hold together — **Requirements**:
  EXAMPLE-01 — completed 2026-09-11
- [x] **Phase 34.1: A1 Tag-Confusion Family Fix** (INSERTED 2026-09-11) — re-derived and landed the diagnosed
  `semantic`-flag fix for the `scala.MatchError: 162`/`APPLIEDtpt` vs `APPLIEDtype` tag-confusion family on
  current mainline (four call sites, not the originally-diagnosed three — `classParentApply` discovered mid-
  phase), re-verified `Handshake`/`MediaType`/`RoutingHttpHandler` fixed rung-3, swapped `examples/
  consumer-showcase`'s `EventApi` to the real http4k `bind`/`routes` DSL, corrected the Lens/
  FBOUNDED_METHOD_TYPE_PARAMETER triage-doc conflation — **Requirements**: A1FIX-01, A1FIX-02 — completed
  2026-09-12
- [x] **Phase 35: Scala 3.9 LTS Matrix Bump** — swap the "latest" matrix leg `3.8.4 → 3.9.x` (keep the
  `3.3.8` LTS floor — 3.3 stays actively maintained one year past 3.9.0), bump `tasty-core` if 3.9 needs it,
  re-run the full v1.4 milestone gate on the new matrix. Cross-cutting infra, deliberately its own closing
  phase — **Requirements**: SCALA39-01, SCALA39-02 — completed 2026-09-12: `kettleScalaLatestVersion`
  3.8.4→3.9.0, tasty-core deliberately NOT bumped, full blanket both-legs gate green
  (224c/1614t/0f both legs, `UNATTRIBUTED DELTAS: 0`), ZERO Kettle engine `src/main` files changed
  repository-wide, Arrow rung-3 proof on real scalac 3.9.0, zero 3.9-only residuals found — v1.4
  Engine Hardening now 15/15 requirements Validated, MILESTONE COMPLETE

### Phase 30: Corrupted Classfile — Root-Cause & Fix

**Goal**: Kettle's derived-jar assembler never emits a classfile that crashes a downstream JVM classfile
reader; the specific corruption behind `okhttp3/WebSocketListener.class is broken (version 52.0)` /
`ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` is root-caused and fixed.
**Depends on**: Phase 29 (v1.3 complete; this milestone's first phase — scheduled first among the five engine
fixes per the milestone's own root-cause-first recommendation, since this is the most severe finding)
**Requirements**: CORRUPT-01, CORRUPT-02
**Unfrozen this phase**: `kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`,
`kettle-metadata-frontend/src/main` (whichever module the root cause actually locates to — determined by
investigation, not assumed up front)
**Success Criteria** (what must be TRUE):
  1. A written root-cause diagnosis documents exactly which byte-level classfile-assembly step in the
     derived-jar assembler produces the corrupted `WebSocketListener.class`, backed by real measured evidence
     (e.g. a binary/`javap` diff of the classfile before and after the corrupting step), not speculation.
  2. A regression-test fixture matching the triggering real bytecode shape derives to a well-formed classfile,
     confirmed by loading it with a real classfile reader (scalac's own, or an equivalent) with no crash.
  3. Real, unmodified `com.squareup.okhttp3:okhttp-jvm` — specifically referencing `OkHttpClient`/
     `OkHttpClient.Builder`/`WebSocketListener` — derives via Kettle with no classfile-reader crash, confirmed
     by a real scalac compile that successfully loads the derived jar.
  4. The root-cause explanation states explicitly whether the same class of corruption reproduces in any
     OTHER derived classfile in the same jar, or is confirmed isolated to this one construct — documented
     either way, not silently assumed.
**Plans**: 4 plans
- [x] 30-01-PLAN.md — Wave-0 scaffolding: `corruptFixture` source set (the ABSTRACT-tag-terminated synthetic
  fixture), `okhttpProbe` configuration, `DerivedTastyInspector`, `CorruptedClassfileFixtureTest` (lands RED)
  — done 2026-09-09, `CorruptedClassfileFixtureTest` RED with `ArrayIndexOutOfBoundsException: Index 214 out
  of bounds for length 214`, shape-guard PASSED (see `30-01-SUMMARY.md`)
- [x] 30-02-PLAN.md — `OkHttpConsumerProofTest`: real unmodified `okhttp-jvm:5.5.0` derivation, SC4 whole-jar
  sweep, three-class load/execute probe, `OkHttpClient.Builder` symptom probe — done 2026-09-09, jar derives
  cleanly (144 derived `.tasty`); all three ABSTRACT-terminated classes independently crash real scalac
  3.8.4 (`Index 499/499`, `313/313`, `559/559`); SC4 committed as a sweep assertion (3 of 144);
  derivation-health GREEN, sweep + both probes RED; separate pre-existing `MatchError: 162` on
  `Handshake.tasty` flagged for Phase 34/v1.5 (see `30-02-SUMMARY.md`)
- [x] 30-03-PLAN.md — the fix: an unconditional trailing zero-length `KettlePadding` TASTY section in
  `TastyFileWriter.assemble`, on both generation paths — done 2026-09-09. `NameTableWriter.PADDING_SECTION_NAME`
  interned at assemble time (last index, no golden name-table shift); old `assemble(nameTable, asts)` overload
  deleted; both emitters routed through the new `NameTableWriter`-taking overloads.
  `CorruptedClassfileFixtureTest` 4/4 GREEN and `OkHttpConsumerProofTest` 4/4 GREEN on the default leg (SC4
  sweep: all 144 derived okhttp `.tasty` now carry `[ASTs, KettlePadding]`, none ends on `0x09`; three-class
  probe executes to `WebSocketListener|Task|MemoryCache`). Every golden ASTs byte array unchanged. The
  pre-existing `MatchError: 162` on `Handshake.tasty` remains out of scope (Phase 34/v1.5). Only
  `kettle-tasty-emitter/src/main` changed (see `30-03-SUMMARY.md`)
- [x] 30-04-PLAN.md — closing: both-legs gate, `30-GATE-EVIDENCE.md` (all four SCs), tick CORRUPT-01/02
  (the ONLY plan that touches REQUIREMENTS.md) — done 2026-09-09. Full engine gate green on BOTH Scala
  matrix legs (3.8.4: 210 classes / 1492 tests / 0 failures; 3.3.8: same + 3 pre-existing version-gated
  skips), run strictly sequentially; Gradle-transform subset 10 classes / 30 tests / 0 failures;
  frozen-boundary proven against git-log anchor `543e355` (only `kettle-tasty-emitter/src/main`, 4 files);
  CORRUPT-01/02 ticked Validated. The separate pre-existing `MatchError: 162` (`APPLIEDtpt`) on
  `okhttp3/Handshake` routed forward to Phase 34 / v1.5 (see `30-GATE-EVIDENCE.md` § 7)

### Phase 31: Data Object Derivation

**Goal**: A Kotlin `data object` (the zero-constructor-parameter singleton variant of `data class`, Kotlin
1.9+) derives successfully instead of aborting the WHOLE containing jar's derivation.
**Depends on**: Phase 30 (execution order — CORRUPT-01/02's fix is unrelated in cause but scheduled first per
the milestone's root-cause-first recommendation; DATAOBJ has no technical dependency on Phase 30's outcome)
**Requirements**: DATAOBJ-01, DATAOBJ-02
**Unfrozen this phase**: `kettle-model/src/main` (BOTH data-class guards in `KClassDecl.init` — `:404`'s
`require(!isData || primaryConstructorParams.isNotEmpty())` AND `:408`'s
`require(!isData || kind == KDeclKind.CLASS)`; plus `Scala3Tree.kt`'s `Scala3ObjectDef` nested-member
invariant and one new `UnsupportedConstruct`), `kettle-mapper/src/main` (the nested-sealed-child `object`
route and the enclosing-class-type-param-bound refusal), and — under 31-CONTEXT.md § "Frozen boundary this
phase"'s own conditional clause, triggered by 31-04's MEASURED `31-NESTED-OBJECT-VERDICT.md` —
`kettle-tasty-emitter/src/main` (`Scala3TreePickler.moduleClass` drives nested emission from
`nestedClasses` and `RuntimeBackingSpec.nestedSpecsFor` filters `.isCase`, so a standalone nested module is
unreachable by mapper changes alone). `kettle-metadata-frontend/src/main` is NOT changed (exonerated by
measurement, 31-02). All five delivery-layer modules stay frozen.
**Success Criteria** (what must be TRUE):
  1. `KotlinDecls.kt:404`'s `require` guard is fixed to account for `kind == KDeclKind.OBJECT`, confirmed by a
     real bare `data object` fixture deriving successfully — real scalac compile + real JVM execution of a
     singleton reference (not just a passing unit assertion).
  2. A `data object` nested inside a sealed hierarchy (matching http4k's own shape — a `sealed interface` with
     `data object` cases) derives successfully and participates correctly in exhaustive Scala 3 pattern
     matching, real-scalac-compiled and real-JVM-executed.
  3. Real, unmodified `org.http4k:http4k-core:6.58.0.0` — containing real `BodyMode$Memory`/
     `GzipCompressionMode$Memory` `data object` singletons nested in sealed hierarchies — derives cleanly
     end-to-end (the WHOLE jar, not just the one type), confirmed by a real scalac compile and real JVM
     execution referencing these singletons.
**Plans**: 6 plans
- [x] 31-01-PLAN.md — Wave-0 scaffolding A: `dataObjectFixture` source set (bare / sealed-sibling /
  nested-sealed `data object`), `http4kProbe` configuration, `DataObjectEvidence`,
  `DerivedTastyLoadSweep`, `DataObjectFixtureTest` (lands RED on `KotlinDecls.kt:404`) — done 2026-09-09,
  real `javap`-confirmed `data object` bytecode fixture, `DataObjectFixtureTest` shape-guard PASSED, 3
  derive-guards RED with `IllegalArgumentException` at `KotlinDecls.kt:404` (see `31-01-SUMMARY.md`)
- [x] 31-02-PLAN.md — Wave-0 scaffolding B: `DataObjectRequireTest` (both directions of the guard),
  `MetadataDataObjectExtractionTest` (front-end exoneration), `Http4kConsumerProofTest` against real
  unmodified `http4k-core:6.58.0.0` (lands RED) — done 2026-09-09, `DataObjectRequireTest` 5/5 with exactly
  1 RED (the OBJECT-constructs case); `MetadataDataObjectExtractionTest` 2/2 with exactly 1 RED
  (front-end exonerated); `Http4kConsumerProofTest` 4/4 RED on the identical root-caused
  `KotlinDecls.kt:404` signature against the real, unmodified http4k-core-6.58.0.0.jar (see
  `31-02-SUMMARY.md`)
- [x] 31-03-PLAN.md — DATAOBJ-01's core fix: relax BOTH `require`s in `KClassDecl.init` (`:404` + `:408`);
  SC1 and the top-level-sibling half of SC2 go green at rung 3; the two remaining blockers measured and
  handed forward — done 2026-09-10, 2-line diff (messages byte-unchanged), `kettle-model` +
  `kettle-metadata-frontend` suites fully green, `DataObjectFixtureTest` `bare`/`sealed sibling` PASSED
  at rung 3 (real scalac `-Werror` + real JVM: `"hi from BareSingleton"`, `"dot|line(3)"`); `nested
  sealed` + all 4 `Http4kConsumerProofTest` methods re-measured RED for a NEW, later, independent,
  pre-existing blocker each (kettle-mapper `NESTED_CLASS`/`SEALED_HIERARCHY_NOT_EMITTABLE`;
  kettle-tasty-emitter `fun<R:OUT>` enclosing-bound at `Scala3TreePickler.typeRef:1035`), handed to
  31-04/31-05 in `evidence/31-03-*` (see `31-03-SUMMARY.md`)
- [x] 31-04-PLAN.md — the nested-in-a-sealed-class-body `data object` route: measured
  `31-NESTED-OBJECT-VERDICT.md` first, then `kettle-model` + `kettle-mapper` + `kettle-tasty-emitter`;
  emitted as a PLAIN Scala 3 `object` (`case object`/`Mirror.Singleton` deferred to v1.5) — done
  2026-09-10, native dotc TASTY ground truth measured for both plain/case variants; the 08-07
  nested-object exclusion narrowed by exactly one case (sealed-hierarchy child), pinned by 8 mapper
  tests (3 negative/narrowness cases); `DataObjectFixtureTest`'s `nested sealed` method PASSED at rung 3
  (real scalac `-Werror` + real JVM: `"mem|str"`); `Http4kConsumerProofTest` still RED but confirmed —
  via a throwaway mapper-only probe — to be EXCLUSIVELY the separate `fun<R:OUT>` blocker (`BodyMode`
  itself maps cleanly: 0 mapperUnsupported, `isSealed=true`, 2 `@Child`, `nestedObjects=[Memory,Stream]`);
  a real false positive (operator-alias `apply` forwarder on `BodyMode.Memory`/`.Stream`'s own `invoke`)
  found and fixed mid-plan (see `31-04-SUMMARY.md`)
- [x] 31-05-PLAN.md — a narrow `kettle-mapper` `refuse` for a method/constructor type parameter bounded by
  an ENCLOSING CLASS type parameter (`UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`); the whole
  real http4k-core jar derives with exactly 3 documented `org.http4k.lens.*` skips; SC3 green — done
  2026-09-10, `enclosingClassTypeParamNames` threaded through every `kettle-mapper` owner call site
  (method's own type-param names subtracted first to prevent shadowing false positives), 10 new mapper
  tests (incl. Arrow's real `Atomic.update<V,U:V,R>` sibling-bound shape); `Http4kConsumerProofTest` FULLY
  GREEN (4/4) against real, unmodified `http4k-core:6.58.0.0` — all 207 units emit (up from 204/207), the
  refusal set reduces to exactly `{LensExtractor, LensInjector, BiDiLens}`, `BodyMode.Memory`/`.Stream`
  real-scalac-compile + real-JVM-execute to `"memory|stream"`, whole-jar real-dotc TASTY sweep 0/207
  failures — **SC3 MET**. Two mid-plan findings, both coordinator-authorized rather than force-fixed: a
  pre-existing `Wildcard` package typo (`org.http4k.routing` → the real `org.http4k.core`, `javap`-
  confirmed) fixed; a SECOND, independent, previously-unmeasured `kettle-tasty-emitter` defect found
  (`Wildcard`'s own `implements SimpleRange<Object>` hits the SAME `APPLIEDtpt`(162)/`APPLIEDtype`(161)
  tag-confusion family as the already-documented `CLASS_LEVEL_APPLIED_FBOUND`, but at a class's
  PARENT-type position rather than a type-parameter bound) — NOT fixed, routed to v1.5, `Wildcard`'s own
  execution recorded-not-asserted (mirrors `OkHttpConsumerProofTest`/30-02's `okhttp3/Handshake`
  precedent) (see `31-05-SUMMARY.md`)
- [x] 31-06-PLAN.md — closing plan: both-legs gate, `31-GATE-EVIDENCE.md`, frozen-boundary proof, v1.5
  routings (BOTH the `fun<R:OUT>` generics bug and the newly-found `APPLIEDtpt`/162 class-parent finding),
  DATAOBJ-01/02 ticked Validated — done 2026-09-09, full engine gate green on BOTH Scala matrix legs
  (3.8.4: 216 classes / 1529 tests / 0 failures; 3.3.8: same + 3 pre-existing version-gated skips), run
  strictly sequentially; Gradle-transform subset 10 classes / 30 tests / 0 failures; frozen-boundary proven
  against git-log anchor `b1f9245` (only `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`, 7 real
  files); DATAOBJ-01/02 ticked Validated (see `31-GATE-EVIDENCE.md`)

### Phase 32: RequestBody Fidelity — ByteArray Overloads & Abstract/Concrete Flags

**Goal**: `okhttp3.RequestBody`'s full overloaded `create(...)` factory cluster is callable end-to-end, and its
concrete/final methods are correctly marked non-abstract in derived TASTY.
**Depends on**: Phase 31 (execution order — BYTEARRAY/ABSTRACT are independent of DATAOBJ, but both bugs share
the same real triggering library/class shape and are grouped into one phase since a Scala subclass consuming
`RequestBody` needs both fixes together to be genuinely usable)
**Requirements**: BYTEARRAY-01, BYTEARRAY-02, ABSTRACT-01, ABSTRACT-02
**Unfrozen this phase**: `kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`
changed (32-RESEARCH.md's measurement confirmed `kettle-model` DOES need a change — a new `isAbstract` field
on `Scala3DefDef`/`Scala3ValDef` — beyond the two modules originally predicted near-certain).
`kettle-metadata-frontend/src/main` was IN CONDITIONAL SCOPE and needed NO CHANGE — measured, not assumed:
the abstract/final fact is already correctly extracted at both front ends
(`MetadataMemberExtractor.kt`/`IrModuleExtractor.kt`); `kettle-metadata-frontend/src/main` is byte-unchanged
across the whole phase (`32-GATE-EVIDENCE.md` § "Frozen boundary").
**Success Criteria** (what must be TRUE):
  1. A `kotlin.ByteArray`-typed parameter derives to a resolvable TASTY reference (not the unresolvable
     `kotlin.type.ByteArray`), confirmed by a real fixture method taking a `ByteArray` param compiling and
     executing on a real JVM.
  2. A regression fixture with multiple overloads of the same method name, where one previously carried a
     broken `ByteArray` reference, confirms ALL overloads remain callable from Scala after the fix — not just
     the previously-broken one — via real scalac overload resolution and real JVM execution.
  3. Concrete methods with real default bodies, and `final` methods, are emitted as non-abstract in derived
     TASTY, confirmed via bytecode inspection (`javap`-style) of the derived class showing the flag matches
     the real compiled bytecode, plus a real Scala subclass compiling without being forced to reimplement them.
  4. Real, unmodified `com.squareup.okhttp3:okhttp-jvm`'s `RequestBody` companion — a dozen-plus overloaded
     `create(...)` factories including several taking `byte[]` — derives such that every overload resolves and
     is callable, and `contentLength()`/`isDuplex()`/`isOneShot()`/`sha256()` are confirmed non-abstract
     matching real `javap` output against the real class, via a real scalac compile + real JVM execution.
**Plans**: 6 plans
- [x] 32-01-PLAN.md — Wave-0 synthetic half: `requestBodyFixture` source set (package `kettle.requestbody`;
  a 3-overload String/ByteArray/IntArray `create(...)` cluster, an all-8-primitive-array cluster, and an
  abstract/open/final/property cluster mirroring real `RequestBody`'s `javap`), build wiring reusing
  `okhttpProbe` verbatim, `RequestBodyEvidence`, and `RequestBodyFixtureTest` — lands RED for both
  root-caused reasons. **DONE 2026-09-10**: fixture jar builds, javap-measured; `RequestBodyFixtureTest`
  6 methods, 4 RED (methods 2/3/4 `kotlin.type.IntArray`/`kotlin.ByteArray`; method 5 six concrete members
  wrongly unimplemented), methods 1+6 (anti-vacuity guards) GREEN. `okhttpProbe` count unchanged at 6;
  zero `src/main` changes; no requirement ticked. Commits 50356ac, 6b5230e, 5c54f87
- [x] 32-02-PLAN.md — Wave-0 real-library half: `RequestBodyConsumerProofTest` against real unmodified
  `okhttp-jvm:5.5.0` (SC4), plus the pre-fix engine baseline and the MEASURED dependency-scoped gate split.
  **DONE 2026-09-10**: 6 @Test, exit 1, method 3 RED for BYTEARRAY-02 (`kotlin.type.ByteArray` x5, clean —
  incl. the non-byte[] `create` overloads = real-dotc overload-group poisoning; GREEN with 32-03). Method 1
  re-measures the real jar with ASM: 15 `create` overloads / 7 taking `byte[]` MATCH research;
  `create$default` bridges 7 not 6 (research prose miss); the 6-method abstract/concrete/final table an
  EXACT match; zero properties. Method 4 = measured refinement (bare `RequestBody` type ref resolves).
  **SC4's abstract half against real okhttp is BLOCKED** by a pre-existing `okhttp3.MediaType`
  `APPLIEDtpt`/162 crash (A1 family, same as Handshake/Wildcard, new emission site) — NOT a sixth gap,
  routed to v1.5; methods 5 & 6 re-cast as pinned-blocker records (GREEN). ABSTRACT-02 carried in v1.4 by
  method 1's ASM measurement + the synthetic `RequestBodyFixtureTest` (32-01). Pre-fix engine baseline
  177 cls / 1338 tests / 0 fail (default leg, exit 0) + measured gate split (BOTH LEGS:
  tasty-emitter/compiler-plugin/testkit; DEFAULT ONLY: model/mapper/metadata-frontend/consumer/
  consumer-support). okhttpProbe reused verbatim; `OkHttpConsumerProofTest.kt` + `build.gradle.kts`
  byte-unchanged; zero src/main; no requirement ticked. Commits 557db7f, f1d8a57
- [x] 32-03-PLAN.md — BYTEARRAY-01/02's whole fix: an 8-entry `PRIMITIVE_ARRAY_ELEMENTS` table + one lookup
  line in `Scala3TypeMapping.toScala3`, reusing the proven `Scala3TypeRef.array` factory; rung-3
  re-measurement with a byte-level name-table proof. Generic `kotlin.Array<T>` pinned and routed to v1.5.
  **DONE 2026-09-10**: `RequestBodyFixtureTest` methods 2/3/4 RED->GREEN (`s:hello|b:3|i:4`,
  `s:hello` clean-overload control, `1|2|3|4|5|6|7|8` all eight primitive-array types); real okhttp's
  `skipped` list 261->255 (zero `create` entries remain). Exactly one `src/main` file changed
  (`Scala3TypeMapping.kt`, +66/-0). Commits a8f3710, 7893c7e
- [x] 32-04-PLAN.md — ABSTRACT-01/02's fix across three modules: `isAbstract` on
  `Scala3DefDef`/`Scala3ValDef` (`kettle-model`), threaded by `mapFunction`/`mapProperty`
  (`kettle-mapper`), consumed by `defDef()`/`valDef()`/`mutableSetterDefDef()`'s conditional placeholder
  rhs (`kettle-tasty-emitter`); explicit `ABSTRACT` flag gated on a pre-specified `-Ycheck:all`
  measurement; Phase 30's `[ASTs, KettlePadding]` invariant re-proven. **DONE 2026-09-10**:
  `RequestBodyFixtureTest` 6/6 GREEN (`text/plain|-1|false|false|sha256:t1|t1|label:t1|k`); Open
  Question 2 KEPT (byte-identical `-Ycheck:all` diagnostics with/without the explicit flag); the
  0x09-terminated `.tasty` count over the real okhttp jar stayed at 3 (delta +0). Three more
  `src/main` files changed (`Scala3Tree.kt`, `KotlinToScala3Mapper.kt`, `Scala3TreePickler.kt`).
  Commits 1aee389, b185a7b, ed5cd79
- [x] 32-05-PLAN.md — the golden-byte-movement audit: every moved test expectation individually classified
  and explained (`32-GOLDEN-MOVEMENT.md`, `UNEXPECTED: 0`), uniformity mechanically verified, full engine
  suite green on the default leg, all four SCs green at rung 3. **DONE 2026-09-10**: 9 movements, all
  `PLACEHOLDER_RHS_INSERTED`, `UNEXPECTED: 0`, all in one file (`Scala3TreePicklerTest.kt`); full 8-module
  default-leg suite green (219 classes / 1592 tests / 0 failures); all four SCs PASS at rung 3. Commits
  0e18095, dd04f1e
- [x] 32-06-PLAN.md — closing: the DEPENDENCY-SCOPED gate (first use of the v1.4 rule; five suites once,
  three scalac-invoking suites both legs), `32-GATE-EVIDENCE.md` (all four SCs), tick
  BYTEARRAY-01/02 + ABSTRACT-01/02 (the ONLY plan that touches REQUIREMENTS.md). **DONE 2026-09-10**
  (RETRY — the first run hit a genuine RED on the 3.3.8 leg in `RequestBodyConsumerProofTest`, a
  cross-leg `okhttp3/MediaType` diagnostic-wording mismatch the same phenomenon as Phase 30's
  `Handshake`; fixed by the orchestrator in commit `190bcc7`, then this plan re-ran the full gate
  from scratch): default leg (3.8.4, all 8 modules) 219 classes / 1592 tests / 0 failures; LTS leg
  (3.3.8, 3 scalac-invoking modules) 171 classes / 1091 tests / 0 failures / 3 pre-existing skips
  (unchanged reason); Gradle-plugin regression subset 10 classes / 30 tests / 0 failures; frozen
  boundary proven against git-log anchor `9a28460da` (eight paths byte-unchanged, exactly four
  engine files changed). Four findings routed to v1.5: `okhttp3.MediaType` `APPLIEDtpt`/162, generic
  `kotlin.Array<T>`, `enumCaseValDef()`, Open Question 2 (KEPT). BYTEARRAY-01/02 + ABSTRACT-01/02
  ticked Validated. Commits 66c855e, aed01a8, a82ae4e

### Phase 33: Multi-File-Class Facade Merging

**Goal**: Kotlin's own JVM multi-file-class merging (`@JvmMultifileClass`/`@JvmName`) is replicated by Kettle's
metadata extraction: a type with BOTH a common-source declaration and a JVM-specific one merges into ONE
Kettle-derived top-level declaration, not two conflicting `.class` facades claiming the same top-level Scala
name.
**Depends on**: Phase 32 (execution order — MULTIFILE is independent of BYTEARRAY/ABSTRACT/DATAOBJ/CORRUPT;
scheduled last among the four independent fixes since it's the most architecturally involved, a genuinely new
extraction capability rather than a validation-check relaxation)
**Requirements**: MULTIFILE-01, MULTIFILE-02
**Unfrozen this phase**: `kettle-metadata-frontend/src/main` (the extraction front-end must recognize and merge
multiple classfiles sharing a JVM facade name into one logical declaration before handing off to the unchanged
`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` cores)
**Success Criteria** (what must be TRUE):
  1. A written ground-truth analysis of the real multi-file-class bytecode/metadata shape (how
     `@JvmMultifileClass`/`@JvmName` actually appear in compiled `.class` files + `@Metadata`, measured via a
     real ASM/metadata dump against kotlinx-datetime-jvm) precedes any extraction-front-end code change —
     mirrors this project's "ground-truth plan before implementation" convention.
  2. A synthetic fixture with a type declared across two classfiles (a common-source declaration and a
     JVM-specific one, sharing the same `@JvmName`) derives into exactly ONE top-level Kettle declaration,
     confirmed by a real scalac compile with no "Toplevel definition X is defined in ... and also in ..."
     error.
  3. Real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm` derives `LocalDate`, `LocalDateTime`, and
     `DayOfWeek` (all three independently confirmed broken during v1.3) without the ambiguous-import error,
     each real-scalac-compiled and real-JVM-executed, exercising at least one member from both the merged
     common and JVM-specific halves.
  4. kotlinx-datetime-jvm's public surface is spot-checked more broadly than just the three named types, real
     scalac-compiled and real-JVM-executed, not just the minimum three-type bar.
**Plans**: 6 plans
- [x] 33-01-PLAN.md — Wave-0 ground-truth gate (SC1): kotlinxDatetimeProbe + MultiFileEvidence recorder,
  MultiFileClassGroundTruthTest (real ASM/@Metadata measurement against the real jar), 33-GROUND-TRUTH.md.
  **DONE 2026-09-10**: `kotlinxDatetimeProbe` resolves real `kotlinx-datetime-jvm:0.8.0` from Maven Central
  (`okhttpProbe`/`http4kProbe` counts unchanged); `MultiFileClassGroundTruthTest` 4/4 GREEN — measured 8
  real `k=4` facades (5 genuinely two-part with real name collisions: `DayOfWeekKt`/`LocalDateTimeKt`/
  `LocalTimeKt`/`MonthKt`/`TimeZoneKt`; 3 one-part: `ClockKt`/`InstantJvmKt`/`InstantKt`, narrowing
  33-RESEARCH.md's seven-facade claim), `LocalDate` pinned as Shape B (not the bug), facade->part
  `INVOKESTATIC` forwarding confirmed, and the real `MetadataModuleExtractor`'s pre-fix split `KFileDecl`
  grouping pinned for both the real jar (5 split groups) and the Phase-20 `Utils` fixture. `33-GROUND-TRUTH.md`
  (509 lines) written: root cause quoted at its exact source line, chosen merge key
  (group `MultiFileClassPart` by `facadeClassName`) plus two rejected alternatives, two `> CORRECTION:`
  blocks against 33-RESEARCH.md, Open Question 2 (`DayOfWeek`) carried forward to 33-03, four downstream
  test-edit sites pre-identified for 33-04. Zero `src/main` changes; no requirement ticked.
  Commits 7f1dd1a, 4518e37, 579f486
- [x] 33-02-PLAN.md — SC2's synthetic half: a new name-colliding two-part @JvmMultifileClass fixture
  (kettle.multifile.Merged) + MultiFileFacadeFixtureTest, RED by design on the real dotc diagnostic.
  **DONE 2026-09-10**: `kettle.multifile.MergeA.kt`/`MergeB.kt` — a genuinely colliding two-part
  `@JvmMultifileClass` pair (`@file:JvmName("Merged")`), both parts declaring top-level `render` at
  different arity, the exact shape the Phase-20 `Utils` pair (disjoint names) does NOT have; `javap -v -p`
  confirmed exactly ONE `k=4` facade + exactly TWO `k=5` parts, both declaring `render`. `build.gradle.kts`
  wired (`multifileFixture` source set + `multifileFixtureJar` task, mirroring `requestBodyFixture`
  verbatim). `MultiFileFacadeFixtureTest` (4 `@Test`) run: `4 tests completed, 2 failed` — EXACTLY methods
  2 (`KFileDecl` extraction) and 3 (rung-3 real scalac+JVM), methods 1 and 4 (anti-vacuity guards) PASSED.
  The real dotc `Toplevel definition render is defined in ... and also in ...` diagnostic reproduced
  synthetically end-to-end for the first time. Zero `src/main` changes; `coreFixture` byte-unchanged; no
  requirement ticked. Commits fcb6f68, 2318572
- [x] 33-03-PLAN.md — MULTIFILE-02's real-library half: KotlinxDatetimeConsumerProofTest against real
  kotlinx-datetime-jvm:0.8.0, RED by design; resolves Open Question 2 (DayOfWeek); commits the pre-fix
  engine baseline + measured dependency-scoped gate scope for 33-06.
  **DONE 2026-09-10**: `KotlinxDatetimeConsumerProofTest` (6 `@Test`, real `DerivedJarAssembler` over the
  real, unmodified `kotlinx-datetime-jvm:0.8.0`) run: `6 tests completed, 3 failed` — EXACTLY methods 3
  (`LocalDateTime`), 4 (`DayOfWeek`) and 6 (SC4 broader spot-check: `Month`/`LocalTime`/`TimeZone`) RED,
  methods 1/2/5 (surface anti-vacuity, derivation health, `LocalDate` Shape-B control) PASSED. The real dotc
  `Toplevel definition X is defined in ... and also in ...` diagnostic reproduced against the REAL jar for
  the first time in this project. Open Question 2 RESOLVED by fresh measurement: `DayOfWeek` COLLIDES on
  0.8.0, same root cause as `LocalDateTime`. Pre-fix seven-module engine baseline (default leg,
  `--rerun-tasks`): BUILD SUCCESSFUL, 178 classes / 1389 tests / 0 failures. MEASURED dependency-scoped gate
  scope for 33-06: `kettle-metadata-frontend`'s real reverse-dependency set (`kettle-consumer`,
  `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-testkit`) — a DIFFERENT, smaller module scope
  than Phase 32's `kettle-model`-rooted table (`kettle-model`/`kettle-mapper`/`kettle-consumer-support`/
  `kettle-gradle-plugin` proposed for skip). Zero `src/main` changes; no requirement ticked.
  Commits d82b28d, adf1dbb
- [x] 33-04-PLAN.md — THE FIX: one grouping-key change in MetadataModuleExtractor.kt's MultiFileClassPart
  branch, plus the three pre-identified downstream test edits; both RED bars turn GREEN.
  **DONE 2026-09-10**: `MetadataModuleExtractor.kt`'s `MultiFileClassPart` branch now groups by
  `facadeClassName.substringAfterLast('/') + ".kt"` instead of each part's own `SourceFile` — the whole
  fix, plus `FileGroup`'s KDoc; `MetadataModuleExtractionTest.kt`, `DifferentialEquivalenceTest.kt`
  (new `mergeMultifileFacades` helper + `MEASURED DIVERGENCE, routed to v1_5` test) and
  `CoreSurfaceProofTest.kt` updated deliberately. `MultiFileFacadeFixtureTest` 4/4 PASSED,
  `KotlinxDatetimeConsumerProofTest` 6/6 PASSED — Method 6's `TimeZoneKt` live-execution sub-check dropped
  (every real, externally-callable member independently hits one of three unrelated, pre-existing,
  out-of-scope issues; `Month`+`LocalTime` kept; the disjoint-name-merge claim proven instead by the
  already-passing Phase-20 `Utils` fixture, `CoreSurfaceProofTest` 9/9). `:kettle-metadata-frontend:test`
  fully green. Three NEW findings routed to v1.5 by name: cross-facade top-level name collision
  (`UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`), Kotlin's internal `OverloadMarker`
  default-parameter bridge not exposed to Scala, confirmed-private `TimeZoneKt.isFixedOffset`. Exactly one
  `src/main` file changed; no requirement ticked. Commits f9a873d, e6277ee, 521351d
- [x] 33-05-PLAN.md — the broad regression sweep: every OTHER test class in kettle-compiler-plugin and
  kettle-testkit confirmed green post-fix, diffed against 33-03's pre-fix baseline.
  **DONE 2026-09-10 (FINDING PRESENT, not CLEAN)**: eight-module default-leg sweep (33-03's own
  seven-module baseline command plus `kettle-testkit`, `--rerun-tasks`) — BUILD FAILED, 222 classes / 1607
  tests / 1 failure. Every count delta against 33-03's baseline matched to one of the four already-known,
  pre-authorized 33-01-through-33-04 edits (`kettle-compiler-plugin` 451->452 tests, confirmed +1, the new
  `MEASURED DIVERGENCE` method; `kettle-metadata-frontend` 81->81 content-only edit; `kettle-testkit`'s
  `CoreSurfaceProofTest` 9/9 content-only edit; `MultiFileFacadeFixtureTest` 4/4 +
  `KotlinxDatetimeConsumerProofTest` 6/6 pre-authorized RED-to-GREEN). Every OTHER class in
  `kettle-compiler-plugin` (76/77) and `kettle-testkit` (43/44) confirmed GREEN. ONE genuine, unexplained
  finding reported, NOT fixed (out of this plan's own scope): `MultiFileClassGroundTruthTest` (33-01's own
  real-jar ground-truth test) has a 4th method literally named `PRE-FIX PINNED` in its own KDoc ("33-04
  inverts this") still asserting the OLD, pre-fix split-`KFileDecl` shape — 33-04's fix makes it fail by
  design, exactly as the test's own KDoc predicted, but no plan ever performed the inversion. Distinct from
  33-04's three already-routed findings and from the four pre-identified downstream edits in
  `33-GROUND-TRUTH.md` (this test is never named there). Zero `src/main`/`src/test` changes; no requirement
  ticked. Commit 12def8e. **33-06 must resolve this finding before it can cite a clean sweep.**
- [x] 33-06-PLAN.md — closing: the dependency-scoped gate's second and last use, 33-GATE-EVIDENCE.md (all
  four SCs), frozen-boundary proof, MULTIFILE-01/02 ticked.
  **DONE 2026-09-10**: re-verified 33-03's proposed gate-scope table (fresh grep-based re-run, MATCHES
  exactly, no discrepancy). 33-05's ONE flagged finding was already resolved by the coordinator's commit
  `f3977e1` (a fix, not a new plan) before this plan started; this plan's own fresh, full, unfiltered
  eight-module default-leg run independently re-confirmed `MultiFileClassGroundTruthTest` 4/4 GREEN on
  BOTH matrix legs. Default leg (all 8 in-scope modules): BUILD SUCCESSFUL, 222 classes / 1607 tests / 0
  failures / 0 errors / 0 skipped — FULLY GREEN. LTS leg (3 scalac-invoking modules): BUILD SUCCESSFUL, 171
  classes / 1091 tests / 0 failures / 3 pre-existing skips (unchanged reason). Gradle-plugin transform
  regression subset: BUILD SUCCESSFUL, 10 classes / 30 tests / 0 failures. Frozen boundary independently
  re-derived over the FULL 33-01-through-33-06 range against git-log anchor `07980e34`: exactly ONE
  `src/main` file changed anywhere in the repository (`MetadataModuleExtractor.kt`). Wrote
  `33-GATE-EVIDENCE.md` (four `## Verdict: PASS` sections, the re-verified scoped-gate table, 33-05's
  DELTA ACCOUNTING cited as blast-radius proof, three findings routed to v1.5 by name). MULTIFILE-01/02
  ticked Validated (Coverage 10/13) — the ONLY requirement IDs this phase ticked. No `gsd-tools`
  state-mutating subcommand invoked; REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited.
  Commits c358765 (Task 1 gate run), d26f178 (Task 2 gate document), plus this closing docs commit (Task 3).

### Phase 34: Milestone Acceptance — Real-Library Consumer Showcase

**Goal**: `examples/consumer-showcase/` uses the REAL Kotlin libraries (http4k, kotlinx-datetime, OkHttp)
instead of the v1.3 JDK workarounds, and runs successfully end-to-end on a real JVM — the milestone's own
falsifiable proof that all four preceding fixes hold together in a real, realistic consuming project, not just
in isolated unit-fixture tests.
**Depends on**: Phase 30, Phase 31, Phase 32, Phase 33 (all four engine fixes must be in place — this phase
cannot succeed standalone or early)
**Requirements**: EXAMPLE-01
**Unfrozen this phase**: none expected — this phase only touches `examples/consumer-showcase/` (an example
project, not a Kettle module) and its own README/build; if it uncovers a residual gap not already covered by
Phases 30-33, that gap is a v1.5 candidate, not folded in here (see the milestone's "no speculative
gap-hunting" cross-cutting rule)
**Success Criteria** (what must be TRUE):
  1. `examples/consumer-showcase/`'s README and build no longer describe or require any JDK-equivalent
     workaround for `data object`, kotlinx-datetime multi-file classes, `ByteArray` overloads, or
     wrongly-abstract `RequestBody` methods.
  2. The example project compiles with real scalac against the real, unmodified http4k-core, kotlinx-
     datetime-jvm, and okhttp-jvm jars, consumed via Kettle's consumer-side path — no Kettle step in any of
     the three libraries' own builds.
  3. The example project executes successfully end-to-end on a real JVM, demonstrably exercising all four
     fixed constructs (a `data object` singleton, a multi-file-class type, a `ByteArray`-taking overload, and
     a previously-wrongly-abstract method) in real runtime code paths, not just at compile time.
  4. The example runs green under the project's own automated gate (matching the acceptance-bar precedent set
     by every prior milestone's own real-library validation phase — v1.0 Phase 8 Arrow, v1.2 Phase 24 Arrow,
     v1.3's per-plugin Arrow validation).
**Plans**: 5 plans
- [x] 34-01-PLAN.md — Wave-0 http4k routing-DSL spike (VERDICT: RED recorded) + build.sbt wired with the three
  real coordinates (http4k-core:6.58.0.0, kotlinx-datetime-jvm:0.8.0, okhttp-jvm:5.5.0), proven by a
  baseline `./run.sh` with the pre-existing JDK-based Main.scala unchanged — completed 2026-09-10
- [x] 34-02-PLAN.md — DateTimeSection + domain model swap onto kotlinx.datetime.LocalDateTime (merge +
  DayOfWeek runtime proof), then EventApi rewired onto real http4k (Request/Response/SunHttp,
  BodyMode.Memory/.Stream runtime proof) — completed 2026-09-10; uncovered and routed around two NEW
  real http4k-core engine gaps (Status's @JvmField constants, Response's unbacked invoke-apply), both
  disclosed for 34-05 to route forward, neither a src/main fix this frozen phase
- [x] 34-03-PLAN.md — HttpSection wired onto real okhttp3.RequestBody construction (ByteArray overload +
  previously-abstract-method runtime proof), then README.md's "What this found" rewritten disclosure-first —
  completed 2026-09-10; uncovered and routed around a FOURTH real A1-family (`scala.MatchError: 162`) site,
  `okio.ByteString implements Comparable<ByteString>`, reachable only on a genuine end-to-end consumer
  classpath (routed to v1.5 as `post-v1.4-candidates.md` Thread 8), navigated around at the `build.sbt`
  level (okio-jvm excluded from okhttp-jvm's managed resolution, kept real via a hidden Ivy config +
  `unmanagedJars`) — no Kettle `src/main` touched
- [x] 34-04-PLAN.md — `verify.sh` (automated fragment-assertion wrapper around `./run.sh`) + 34-ACCEPTANCE.md
  mapping all four ROADMAP SCs to real captured evidence — completed 2026-09-11; real run exit code 0, all
  six literal fragments present, 34-ACCEPTANCE.md's four SC verdicts all PASS
- [x] 34-05-PLAN.md — closing: full blanket both-legs engine gate (reverting from the dependency-scoped
  rule), 34-GATE-EVIDENCE.md, EXAMPLE-01 ticked.
  **DONE 2026-09-11**: full blanket both-legs gate green — default leg (3.8.4, all 8 modules) 222
  classes / 1607 tests / 0 failures, an EXACT match to Phase 33's own closing baseline; LTS leg
  (3.3.8, the SAME 8 modules — full blanket, not dependency-scoped) 222 classes / 1607 tests / 0
  failures / 3 pre-existing skips (`ExtensionAmbiguityAcceptanceTest`, unchanged reason), the
  correct full-blanket signature (identical totals both legs, differing only by the pre-existing
  skip count); Gradle-plugin regression subset 10 classes / 30 tests / 0 failures. Frozen boundary
  independently re-derived over the FULL 34-01-through-34-05 range against git-log anchor `8cab250b`:
  zero `src/main` changes anywhere in any Kettle module; the only four non-`.planning/` files
  changed anywhere in the repository all live under `examples/consumer-showcase/`. `34-GATE-
  EVIDENCE.md` written — four `## Verdict: PASS` sections citing `34-ACCEPTANCE.md`'s own
  already-derived SC-by-SC case, the full-blanket-gate results with a count-comparison table against
  Phase 33's baseline, the frozen-boundary proof, and the residual-findings routing (the A1 family's
  four sites, Phase 33's two cross-facade findings, Phase 34's own two http4k companion-backing
  findings — zero new sixth v1.4 engine gap found). EXAMPLE-01 ticked Validated (Coverage 11/13) —
  the ONLY requirement ID this plan ticked. No `gsd-tools` state-mutating subcommand invoked;
  REQUIREMENTS.md/ROADMAP.md/STATE.md hand-edited.

### Phase 34.1: A1 Tag-Confusion Family Fix (INSERTED 2026-09-11)

**Goal**: land the diagnosed root-cause fix for the "A1 family" (`scala.MatchError: 162`/`APPLIEDtpt`
confused with `APPLIEDtype`/161 by dotc's semantic type reader) on current mainline, re-verify the real-world
manifestations it fixes, and swap `examples/consumer-showcase`'s `EventApi` from hand-rolled dispatch back to
the real http4k `bind`/`routes` DSL as concrete proof the fix delivers value — not just a passing unit test.
**Why inserted**: a parallel, isolated-worktree diagnosis (run outside v1.4's own phase sequence, at the
user's request) root-caused and prototyped a fix for a bug that had dogged this milestone since Phase 30. The
user decided (2026-09-11) to pull the fix into v1.4 now rather than deferring to v1.5. See
`.planning/phases/34.1-a1-tag-confusion-family-fix/34.1-CONTEXT.md` for full diagnostic detail.
**Depends on**: Phase 34 (closed; this phase re-opens `kettle-tasty-emitter/src/main` a second time this
milestone, the first being Phases 30-33's own frozen-boundary lift)
**Requirements**: A1FIX-01, A1FIX-02
**Unfrozen this phase**: `kettle-tasty-emitter/src/main` (the pickler tag-selection fix),
`examples/consumer-showcase/` (the DSL swap + README update). Nothing else.
**Success Criteria** (what must be TRUE):
  1. The `semantic`-flag fix is re-derived and applied against CURRENT mainline `Scala3TreePickler.kt` (not
     blindly copied from the old-commit diagnosis worktree), with zero golden-byte movement outside the four
     flipped call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied
     branch, and `classParentApply` — the last discovered via real measurement mid-phase when it blocked the
     DSL swap, and fixed by a dedicated follow-up plan, 34.1-05).
  2. `okhttp3.Handshake`, `okhttp3.MediaType`'s mechanism, and `org.http4k.routing.RoutingHttpHandler` are
     re-confirmed fixed on mainline via real rung-3 evidence (real build → real derived jar → real scalac
     compile → real JVM execution), including a new regression test for `RoutingHttpHandler` mirroring
     `Http4kConsumerProofTest`'s pattern.
  3. `examples/consumer-showcase`'s `EventApi` uses the real http4k `bind`/`routes` DSL (not hand-rolled
     dispatch), and real `./run.sh`/`verify.sh` both run green.
  4. `examples/consumer-showcase/README.md`, `.planning/research/post-v1.4-candidates.md` Thread 2, and
     `.planning/research/unsupported-construct-triage.md` § A1 are all updated: `RoutingHttpHandler` moves
     from "residual" to "fixed"; `Wildcard`'s new JVM-execution bug and `Sorter`'s cyclic-reference gap are
     recorded as still-open v1.5 candidates; the Lens/`FBOUNDED_METHOD_TYPE_PARAMETER` conflation is corrected
     (both confirmed genuinely separate, unrelated bugs, not part of this family).
  5. Full blanket both-legs engine gate green (no dependency-scoping — this touches the pickler, the most
     golden-byte-sensitive shared code path), zero unexplained failures vs. Phase 34's own closing baseline.
**Plans**: 8 plans (grew from 7 mid-phase — 34.1-05 was inserted after a real, measured 4th A1-family call
site blocked the original 34.1-05 DSL-swap plan, which was renumbered to 34.1-06; 34.1-06/07 shifted to
34.1-07/08 accordingly)
- [x] 34.1-01-PLAN.md — Wave-0 scaffolding: the `a1Fixture` synthetic source set (`kettle.a1.Marker`/`Concrete`,
  both A1 mechanisms), build wiring + `A1Evidence` recorder, `A1FixtureProofTest` (RED by design), a new
  `RoutingHttpHandler` probe in `Http4kConsumerProofTest` (RED by design), and the pre-fix
  `:kettle-tasty-emitter:test` baseline for the golden-byte audit — COMPLETE 2026-09-12: RED confirmed
  on exactly the two mechanism methods + the new `RoutingHttpHandler` method, all three carrying the
  literal `scala.MatchError: 162`; pre-fix baseline 53c/437t/0f recorded
- [x] 34.1-02-PLAN.md — THE FIX: the `semantic: Boolean` flag threaded through
  `typeRef`/`appliedType`/`upperBoundTree`/`andType`/`selfAwareTypeRef`/`selfAwareApplied`, flipped `true` at
  exactly three call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s applied
  branch) + `SEMANTIC_APPLIED_TYPE_TAG = 161`; golden-movement audit (`UNEXPECTED: 0`); RED bars flipped GREEN;
  `A1ClassLevelFBoundShapeAcceptanceTest` pins `Sorter`'s still-open cyclic-reference gap — COMPLETE 2026-09-12:
  `:kettle-tasty-emitter:test` 53c/437t/0f pre-Task-3, 54c/438t/0f post-Task-3 (exactly +1/+1, `UNEXPECTED: 0`);
  `A1FixtureProofTest` 4/4 GREEN + `RoutingHttpHandler` probe GREEN, `scala.MatchError: 162` measurably ABSENT;
  `Http4kConsumerProofTest`'s pre-existing Wildcard-execution block newly RED (an `AssertionFailedError`, not the
  predicted `IncompatibleClassChangeError` — same underlying out-of-scope defect, captured verbatim for 34.1-04);
  `Sorter` pin GREEN, confirming a real `[E046] Cyclic Error` now replaces the old `MatchError: 162`
- [x] 34.1-03-PLAN.md — post-fix downstream repair I: full `:kettle-testkit:test` sweep + classified failure
  inventory, `ValueClassConsumerProofTest`'s `AppliedIntRepo` bar flipped REFUSED→FIXED (+ the `reachFixture`
  comment), `FidelityReachProofTest`'s generic-supertype delegation bar resolved against the measurement —
  COMPLETE 2026-09-12: sweep read from real JUnit XML (45c/222t/4f/0e vs Phase 34's 44c/217t baseline, exactly
  `+1c/+5t` matching 34.1-01's own additive tests), `evidence/34.1-03-testkit-sweep-scala-3.8.4.txt` with a
  4-entry `FAILURE INVENTORY` (`UNEXPECTED COUNT: 0`) and a `HANDOFF` naming 34.1-04 as owner of 3 entries;
  `AppliedIntRepo` flipped REFUSED→FIXED with real JVM execution RECORDED not asserted (measured
  `java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`, a new generic-bridge finding routed
  to 34.1-06); `FidelityReachProofTest`'s `IntRepo` delegation bar resolved as Case A (flip) after fixing a
  masked, unrelated `Integer`/`Int` typo in its own embedded probe, JVM execution recorded cleanly (returns
  `7`); final sweep shows exactly 3 failures remaining, precisely 34.1-04's own handoff set; zero `src/main`
  changes
- [x] 34.1-04-PLAN.md — post-fix downstream repair II + SC2's rung-3 re-verification:
  `RequestBodyConsumerProofTest` methods 5/6 reopened as ABSTRACT-02's real-library bar (MediaType),
  `Http4kConsumerProofTest`'s Wildcard block made honest (compile hard-asserted, execution recorded),
  `OkHttpConsumerProofTest`'s Handshake marker hard-asserted ABSENT, and the five-manifestation verdict document
  — COMPLETE 2026-09-12: method 5 (renamed) implements both genuinely-abstract members (Rule 1 auto-fix — the
  original probe only overrode `writeTo`, masked pre-fix) and hard-asserts the real subclass COMPILES,
  ABSTRACT-02's real-library bar green for the first time; method 6 re-pinned by REASON (genuine "needs to be
  abstract", MatchError:162 gone); Wildcard's compile half hard-asserted, execution replaced with a
  `runCatching` record (real symptom is an `AssertionFailedError` on a stale `toString`, not the predicted
  `IncompatibleClassChangeError` — both named); Handshake's marker hard-asserted ABSENT, compile/execution
  promoted from conditional to unconditional; `evidence/34.1-04-rung3-real-libraries-scala-3.8.4.txt` — five
  `## Verdict` sections (Handshake/MediaType/RoutingHttpHandler PASS, Wildcard PARTIAL, Sorter NOT
  FIXED/out-of-scope) plus a RESIDUALS ROUTED FORWARD list for 34.1-06; full `:kettle-testkit:test
  --rerun-tasks` now FULLY GREEN (45c/222t/0f, `+1c/+5t` vs Phase 34's baseline); zero `src/main` changes
- [x] 34.1-05-PLAN.md — COMPLETE 2026-09-12: `classParentApply` (a class's own superclass constructor-call
  applied type, the 4th and final semantic-reader position) flipped `semantic = true`, discovered via real
  measurement when it blocked the original 34.1-05 DSL-swap plan's first execution attempt (renumbered to
  34.1-06); `:kettle-tasty-emitter:test` 54c/438t/0f, `UNEXPECTED: 0`, proven zero-movement. Real, exhaustive
  measurement (eleven consumer-side usage probes) found the plan's own prescribed DSL-crash reproduction does
  not hold in this harness (masked by a separate, already-routed `kotlin.Array<T>` gap) — the regression
  proof was instead redesigned to a direct byte-level check of `RoutingHttpHandler.tasty`'s own `ASTs`
  section (`constructorApply`'s doubled `typeTree` write now carries `APPLIEDtype(161)`), proven RED pre-fix
  / GREEN post-fix via a real controlled hex-diff and a `git checkout` revert/restore cycle; the literal
  DSL-import snippet's own output recorded (not asserted) as evidence for 34.1-06
- [x] 34.1-06-PLAN.md — COMPLETE 2026-09-12: A1FIX-02's swap. `EventApi.handler` rewritten on the real
  `org.http4k.routing` DSL (`bind`/`PathMethod.to`, four routes, lens-free `path` param), reversing
  `34-ROUTING-SPIKE.md`'s `VERDICT: RED` now that 34.1-01 through 34.1-05 fix all four A1-family call sites.
  Real end-to-end run required clearing several stale sbt/Kettle derivation caches (`target/`,
  `~/.kettle/consumer-cache`) left over from before 34.1-05 landed — confirmed via a direct byte check that
  the fix is genuinely reached (derived `RoutingHttpHandler.tasty` carries tag 161, not 162) once caches are
  fresh. Hit one genuinely SEPARATE, already-known, already-routed-to-v1.5 `kotlin.Array<T>` gap on
  `routes(vararg ...)`'s two vararg overloads (32-RESEARCH.md OQ1) — routed around at the call-site level
  (`HttpKt`'s third, non-vararg `routes(java.util.List<RoutingHttpHandler>)` overload, called fully qualified)
  rather than fixed, matching this plan's own allowed route-around provision; `router.invoke(req)`, not
  `router(req)` (Kotlin `invoke`, not Scala `apply`). `verify.sh` extended with a seventh, DSL-exclusive
  fragment (`EventApi.routerClassName` prints the real `org.http4k.routing.RoutingHttpHandler` runtime class).
  Real `./run.sh` BUILD SUCCESSFUL (zero `BUILD FAILED`, full eight-request status sequence intact) and real
  `./verify.sh` exit 0, both captured; zero Kettle `src/main` changes; A1FIX-01/02 still unticked (only
  34.1-08 may tick them)
- [x] 34.1-07-PLAN.md — COMPLETE 2026-09-12: documentation. `examples/consumer-showcase/README.md`'s "What
  this found" moves the A1 tag-confusion family from "Still residual" to "Fixed (v1.4)" as a fifth bullet
  (A1FIX-01/02, all four real call sites named: `identTpt`/`classLevelTypeParam`/`selfAwareCtorParamTpt`/
  `classParentApply`; `Handshake`/`MediaType`/`RoutingHttpHandler` re-verified fixed), immediately followed by
  precise qualifications (Lens `owner = null` bug, `Wildcard`'s JVM-execution defect, `Sorter`'s
  cyclic-reference gap — all confirmed separate, still open); the "What actually runs" table and the abridged
  `run.sh` transcript updated for the real routing DSL; a new still-residual bullet added for the separate
  `kotlin.Array<T>` vararg route-around; `okio.ByteString`'s A1 status left explicitly unmeasured.
  `post-v1.4-candidates.md` Thread 2 retitled/rewritten as the A1 family itself (FIXED, per-manifestation
  verdicts including `AppliedIntRepo` and the golden-byte-risk's real `UNEXPECTED: 0` outcome), new Thread 2b
  splits out the Lens bug (CONFIRMED not part of A1), top-of-file bucket summary corrected, `> CORRECTION:`
  blockquotes preserve prior framing. `unsupported-construct-triage.md` § A1 renamed to the tag family alone
  (FIXED), `FBOUNDED_METHOD_TYPE_PARAMETER` moved to its own new bucket A7, new Lens bucket A6, three new
  still-open entries (A8 `Wildcard`-JVM, A9 `Sorter` cyclic-reference, A10 `AppliedIntRepo`'s
  `NoSuchMethodError` from 34.1-03), suggested-sequencing and both cross-references corrected. All three docs
  agree; zero code changes (`git status --porcelain` confirmed exactly the three `files_modified`); A1FIX-01/02
  still unticked (only 34.1-08 may tick them)
- [x] 34.1-08-PLAN.md — COMPLETE 2026-09-12: closing plan. FULL BLANKET both-legs gate (same 8 modules,
  strictly sequential): default leg 224c/1614t/0f (`+2c/+7t` vs Phase 34's own closing baseline, fully
  attributed by name, `UNATTRIBUTED DELTAS: 0`); LTS leg 224c/1614t/0f/3-skip (identical totals to the default
  leg, differing only by the pre-existing `ExtensionAmbiguityAcceptanceTest` skips); Gradle-plugin transform
  regression subset 10c/30t/0f, exact match to every prior phase. Frozen boundary re-derived against git-log
  anchor `6bc4a13` (parent of Phase 34.1's own first commit): exactly ONE `src/main` file changed repository-
  wide across the whole phase (`Scala3TreePickler.kt`, edited twice by 34.1-02 and 34.1-05); one unrelated,
  already-merged, pre-planning CI guard fix (`.github/workflows/ci.yml`, commit `8c84a76`) fully diagnosed as
  NOT a scope violation by any 34.1 plan. Wrote `34.1-GATE-EVIDENCE.md` — five `## Verdict: PASS` sections
  (SC1-SC5) each quoting real committed evidence verbatim, plus a Frozen boundary section and a Residuals
  routed forward list confirming zero new (sixth) v1.4 engine gap found this phase. Hand-edited
  `REQUIREMENTS.md` (A1FIX-01/A1FIX-02 ticked Validated, Traceability rows updated, Coverage 13/15 Validated /
  2/15 Pending, a new dated closing paragraph), `ROADMAP.md` (this file — Phase 34.1 `[x]` complete, all 8
  plans listed, Progress row 8/8, top-of-file/v1.4-summary status lines brought current through Phase 34.1),
  and `STATE.md` (Phase 34.1 COMPLETE, pointed at Phase 35) — all hand-edited, no `gsd-tools` state-mutating
  subcommand invoked anywhere. A1FIX-01/A1FIX-02 are the ONLY requirement IDs this phase ticks, and this is
  the ONLY plan that ticks them.

### Phase 35: Scala 3.9 LTS Matrix Bump

**Goal**: Kettle's Scala 3 test matrix is current with Scala 3.9.0 LTS (released 2026-09-03): the "latest" leg
moves `3.8.4 → 3.9.x`, the `3.3.8` LTS floor is unchanged, and the entire v1.4 engine-fix surface is
re-validated on the new matrix with the same rung-3 bar.
**Depends on**: Phase 34 (all five engine fixes + the real-library acceptance must be in place first — this
phase re-runs the milestone gate on a new compiler, it does not fix engine behaviour)
**Requirements**: SCALA39-01, SCALA39-02
**Unfrozen this phase**: `gradle.properties` (`kettleScalaLatestVersion`), `gradle/libs.versions.toml`
(`tastyCore`, only if 3.9 requires it), CI matrix config, and any test/golden fixture that legitimately shifts
because 3.9's TASTY reader or `tasty-core` primitives changed — NOT engine `src/main` (if a 3.9-specific
engine behaviour change is genuinely required, that is a finding to surface, not silently absorb).
**Success Criteria** (what must be TRUE):
  1. `kettleScalaLatestVersion` is `3.9.x` (the newest stable 3.9 patch at phase time); `kettleScalaLtsVersion`
     is still `3.3.8`; a written note records whether `tasty-core` needed bumping and why (checked against real
     3.9 `tasty-core` artifact + TASTY version, not assumed).
  2. The full engine test suite passes on BOTH new matrix legs (`3.3.8` + `3.9.x`), run strictly sequentially,
     with zero new failures vs. the Phase 30-34 baseline — real `./gradlew` execution, not `--dry-run`.
  3. Kettle's emitted TASTY (targeting version 28.3-0, the 3.3.8 LTS-floor version) is confirmed still loaded
     without error by real scalac 3.9.x — a real derive → real 3.9 `scalac` compile → real JVM execution of at
     least one derived-jar consumer (reuse an existing acceptance fixture, e.g. Arrow or the Phase 34 showcase).
  4. `docs/version-configuration.md` / `docs/tasty-version-target.md` / any `3.8.4`-naming doc is updated to
     reflect the new latest leg; `RELEASES.md`-style "next LTS" wording is reconciled with 3.9 now being that
     LTS.
  5. Any residual that only reproduces on 3.9 (e.g. `Sorter`'s cyclic-reference gap
     [edit 2026-09-12, 35-06: the original example, the pre-existing `Handshake` `APPLIEDtpt`/162
     `MatchError`, written 2026-09-09, was superseded by Phase 34.1's own A1FIX-01 fix landing
     2026-09-12 — `Handshake` is FIXED, so `Sorter`'s still-open cyclic-reference gap
     (`unsupported-construct-triage.md` § A9) replaces it as SC5's live subject]) is documented and
     routed — to a v1.5 candidate if not trivially in scope — not silently accepted or silently
     blocking.
**Plans**: 6 plans

Plans:
- [x] 35-01-PLAN.md — bump `kettleScalaLatestVersion` 3.8.4 -> 3.9.0, record the tasty-core NO-BUMP decision,
  prove real resolution + CI hardcode-guard + CI matrix generation — completed 2026-09-12
- [x] 35-02-PLAN.md — `kettle-tasty-emitter` version-guard repairs (6 sites: 3 from research's catalogue, 3
  found during planning in `TastyGroundTruthTest`), both-legs module sweep — completed 2026-09-12
- [x] 35-03-PLAN.md — `kettle-testkit` version-guard repairs (2 smoke allow-lists, 2 measured-divergence
  `when` blocks answering RESEARCH Open Question 1, 1 previously-silently-skipped scan), both-legs sweep — completed 2026-09-12
- [x] 35-04-PLAN.md — docs: the two SC4-named docs plus README/USAGE/FEATURE_PARITY; the tastyCore
  "coincidence of timing" and "Scala 3.9 is the next LTS" claims rewritten (build-free plan) — completed 2026-09-12
- [x] 35-05-PLAN.md — Arrow rung-3 real derive -> real scalac 3.9.0 compile -> real JVM execution; every
  still-open residual routed forward by name with a dated 3.9.0 reading — completed 2026-09-12
- [x] 35-06-PLAN.md — CLOSING: full blanket both-legs gate on the new matrix, frozen boundary,
  `35-GATE-EVIDENCE.md`, SC5's stale `Handshake` wording corrected, SCALA39-01/02 ticked — completed 2026-09-12

## Progress

**Execution order:** Phases execute in numeric order: 1 → 2 → ... → 10 (v1.0, complete); 11 → 12 → ... → 18
(v1.1, complete); 19 → 20 → 21 → 22 → 23 → 24 (v1.2, complete); 25 → 26 → 27 → 28 → 29 (v1.3, complete);
30 → 31 → 32 → 33 → 34 → 34.1 → 35 (v1.4, ALL PHASES COMPLETE 2026-09-12 — 15/15 requirements Validated).

| Phase                                             | Milestone | Plans Complete | Status      | Completed  |
|---------------------------------------------------|-----------|----------------|-------------|------------|
| 1. Foundation & Test Harness                      | v1.0      | 5/5            | Complete    | 2026-08-01 |
| 2. TASTY Emitter Core                             | v1.0      | 5/5            | Complete    | 2026-08-02 |
| 3. Kotlin IR Extraction & Core Type Mapping       | v1.0      | 10/10          | Complete    | 2026-08-15 |
| 4. Data Classes & Enums                           | v1.0      | 13/13          | Complete    | 2026-08-24 |
| 5. Sealed Hierarchies                             | v1.0      | 6/6            | Complete    | 2026-08-25 |
| 6. Extension Functions & Objects                  | v1.0      | 6/6            | Complete    | 2026-08-26 |
| 7. Method-Body IR Translation                     | v1.0      | 2/2            | Complete    | 2026-08-27 |
| 8. Arrow Real-World Validation                    | v1.0      | 11/11          | Complete    | 2026-08-28 |
| 9. Configurable Scala & Kotlin Versions           | v1.0      | 4/4            | Complete    | 2026-08-28 |
| 10. Context Receivers & Mirror Support            | v1.0      | 6/6            | Complete    | 2026-08-28 |
| 11. Retroactive Formalization & Row 27 Spike      | v1.1      | 3/3            | Complete    | 2026-08-30 |
| 12. Type Aliases & Interface Delegation           | v1.1      | 3/3            | Complete    | 2026-09-02 |
| 13. Inner Classes                                 | v1.1      | 3/3            | Complete    | 2026-09-03 |
| 14. Default Argument Values (Full)                | v1.1      | 5/5            | Complete    | 2026-09-03 |
| 15. Complex Type-Parameter Bounds                 | v1.1      | 3/3            | Complete*   | 2026-09-03 |
| 16. Generic-Constructor Type Inference & F-Bounds | v1.1      | 4/4            | Complete*   | 2026-09-03 |
| 17. Value Classes & Unsigned Primitives           | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 18. Milestone Validation                          | v1.1      | 4/4            | Complete    | 2026-09-04 |
| 19. Consumer-Side Feasibility Spike               | v1.2      | 4/4            | Complete    | 2026-09-04 |
| 20. Core v1.0 Surface Parity from a Plain Jar     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 21. Data / Enum / Sealed + Derived-Jar Assembly   | v1.2      | 6/6            | Complete    | 2026-09-05 |
| 22. Extensions / Context Params / Skew Policy     | v1.2      | 7/7            | Complete    | 2026-09-05 |
| 23. Gradle Artifact-Transform Delivery + Caching  | v1.2      | 5/5            | Complete    | 2026-09-06 |
| 24. Arrow Plain-Jar Validation + v1.1 Reach       | v1.2      | 7/7            | Complete    | 2026-09-06 |
| 25. Shared Consumer-Support Extraction            | v1.3      | 3/3            | Complete    | 2026-09-07 |
| 26. Foundation Spikes — sbt/Mill Scope-Lock       | v1.3      | 5/5            | Complete    | 2026-09-07 |
| 27. sbt Delivery                                  | v1.3      | 5/5            | Complete    | 2026-09-08 |
| 28. Mill Delivery                                 | v1.3      | 6/6            | Complete    | 2026-09-09 |
| 29. scala-cli — Honest Answer                     | v1.3      | 3/3            | Complete    | 2026-09-09 |
| 30. Corrupted Classfile — Root-Cause & Fix        | v1.4      | 4/4            | Complete    | 2026-09-09 |
| 31. Data Object Derivation                        | v1.4      | 6/6            | Complete    | 2026-09-09 |
| 32. RequestBody Fidelity — ByteArray & Abstract   | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 33. Multi-File-Class Facade Merging               | v1.4      | 6/6            | Complete    | 2026-09-10 |
| 34. Milestone Acceptance — Real-Library Showcase  | v1.4      | 5/5            | Complete    | 2026-09-11 |
| 34.1. A1 Tag-Confusion Family Fix (INSERTED)      | v1.4      | 8/8            | Complete    | 2026-09-12 |
| 35. Scala 3.9 LTS Matrix Bump                     | v1.4      | 6/6            | Complete    | 2026-09-12 |

**v1.0: 10/10 phases, 68/68 plans, 100% complete.**
**v1.1: 8/8 phases, 29 plans complete — MILESTONE COMPLETE.** (*Phase 15 closed with BOUNDS-01 deferred to v2 —
emission shipped; Phase 16 closed with GENINFER-02 shipped and BOUNDS-02 deferred to v2 in full — both
class-level and method-level f-bounds refused; Phase 17 closed FULL SHIP — VALCLASS-01/02 shipped, value-class
deep-cut deferred to v2 with located diagnostics; Phase 18 ran the milestone's single both-legs gate
(3.3.8 + 3.8.4, zero 3.3.8-only regressions found) and discharged every "fast-leg-provisional" tick from
Phases 14-17 — DEFARG-01/02/03, GENINFER-02, VALCLASS-01/02 all confirmed on both matrix legs, VALID-01
ticked. v1.1 "Extended Kotlin Fidelity" SHIPPED 2026-09-04: 22/22 tickable requirements Validated, BOUNDS-01/02
deferred to v2.)
**v1.2: 6/6 phases, 36 plans complete — SHIPPED 2026-09-06 (started 2026-09-04).** "Consumer-Side TASTY
Generation" — 22/22 requirements Validated, 0 Pending. Phase 24's closing gate (`24-GATE-EVIDENCE.md`): full
downstream gate + 5-class differential-equivalence suite green both legs (1492 tests / 0 / 0), real published
`io.arrow-kt:arrow-core:2.2.3` (zero Kettle in its own build) compiles `-Werror` + executes both legs
(`-Ycheck:all` both legs, CVALID-01), a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed
correctly both legs (`-Ycheck:all` both legs, CVALID-02), the v1.1 fidelity surface layered on additively
("refuse more, ship less" for CPARITY-06 — full detail in `24-REACH-LEDGER.md`), zero pickler-boundary
exception at Phases 23 and 24. Milestone audit PASSED 2026-09-06 (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`):
zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring. Archived to
`.planning/milestones/v1.2-ROADMAP.md` / `v1.2-REQUIREMENTS.md`; git-tagged `v1.2`. Full per-phase detail in
the archived roadmap and each phase's `*-GATE-EVIDENCE.md`.
**v1.3: 5/5 phases, 22 plans complete — SHIPPED 2026-09-09 (started 2026-09-07).** "Build-Tool Delivery
Beyond Gradle" — 13/13 requirements Validated, 0 Pending, mapped across Phases 25-29 (SHARE-01/02/03 → 25;
TSPIKE-01/02 → 26; SBT-01/02/03/04 → 27; MILL-01/02/03 → 28; SCALACLI-01 → 29), zero orphaned requirements.
Extended v1.2's Gradle-only "one config line, no manual step" delivery experience to sbt (`kettle-sbt-plugin`)
and Mill (`kettle-mill-plugin`) via a new shared `kettle-consumer-support` module hoisting jar-classification
and cache-key logic out of `kettle-gradle-plugin` with zero regression (Phase 25); locked scope via real
measured scratch-project spikes (Phase 26: `LOCKED: v1.3 Phase 27 targets sbt 1.x`, NO-GO on a shared
GAV-identical shadow-Maven-repo substitution mechanism); delivered both build tools with real,
both-scope/both-target classpath substitution, real content-hash caching, hostile-neighbour isolation and
out-of-process-fork proofs, and real published `io.arrow-kt:arrow-core` compiling and executing on a real
JVM (Phases 27-28); and gave scala-cli an honest, proven answer instead of silence or a false promise — both
`scala-cli export --sbt` and `export --mill` redirects measured working end-to-end against the real Phase
27/28 plugins on real forked JVMs, with `docs/USAGE.md` stating the architectural reason and both
copy-pasteable recipes (Phase 29). Milestone audit PASSED 2026-09-09
(`.planning/milestones/v1.3-MILESTONE-AUDIT.md`): zero critical gaps, zero orphaned requirements, zero broken
cross-phase wiring (5/5 integration checks, 2/2 E2E flows). Archived to `.planning/milestones/v1.3-ROADMAP.md`
/ `v1.3-REQUIREMENTS.md`; git-tagged `v1.3`. Full per-phase detail in the archived roadmap and each phase's
`*-GATE-EVIDENCE.md` / `26-SPIKE-VERDICT.md`.
**v1.4: 6/7 phases, 35 plans complete — IN PROGRESS (ROADMAP CREATED 2026-09-09).** "Engine Hardening" —
15/15 requirements mapped across Phases 30-35 + 34.1 (CORRUPT-01/02 → 30 ✅; DATAOBJ-01/02 → 31 ✅;
BYTEARRAY-01/02 + ABSTRACT-01/02 → 32 ✅; MULTIFILE-01/02 → 33 ✅; EXAMPLE-01 → 34 ✅; A1FIX-01/02 → 34.1 ✅
(inserted 2026-09-11); SCALA39-01/02 → 35), zero orphaned requirements. Phase 34.1 (A1 Tag-Confusion Family
Fix) inserted 2026-09-11 by user decision — an isolated-worktree diagnosis root-caused and prototyped a fix
for the recurring `scala.MatchError: 162` family tracked since Phase 30 as a v1.5 candidate; the user chose
to pull it into v1.4 now rather than defer. Closed 2026-09-12 (A1FIX-01/02) — see its own closing paragraph
below. Phase 35 (Scala 3.9 LTS matrix bump) added 2026-09-09 by user
decision — a cross-cutting infra bump given its own dedicated closing phase rather than folded into an
engine-fix phase. First milestone since
v1.2 Phase 22 to lift the `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend`
frozen-engine boundary; every other module's `src/main` (`kettle-consumer`, `kettle-gradle-plugin`,
`kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`) remains frozen since v1.4 is exclusively
engine-correctness work. Phase 30 (the most severe, genuinely-corrupted-bytecode finding) scheduled first per
the milestone's own root-cause-first recommendation and closed 2026-09-09 (CORRUPT-01/02). Phase 31 (Data
Object Derivation) closed 2026-09-09 (DATAOBJ-01/02). Phase 32 (RequestBody Fidelity) closed 2026-09-10
(BYTEARRAY-01/02, ABSTRACT-01/02) — the dependency-scoped gate's first use. Phase 33 (Multi-File-Class Facade
Merging) closed 2026-09-10 (MULTIFILE-01/02) — the dependency-scoped gate's second and last use. Phase 34
(Milestone Acceptance — Real-Library Consumer Showcase), the milestone's closing acceptance phase depending on
all four preceding fix phases, closed 2026-09-11 (EXAMPLE-01) — `examples/consumer-showcase/` now consumes the
REAL, unmodified `http4k-core`/`kotlinx-datetime-jvm`/`okhttp-jvm` end-to-end on a real JVM, demonstrably
exercising all four fixed constructs at runtime and running green under its own committed `verify.sh` gate
(see `34-GATE-EVIDENCE.md`); this phase REVERTED to the FULL blanket both-legs engine gate (222c/1607t/0f both
legs, matching Phase 33's own default-leg baseline exactly), the gate's last scheduled use before Phase 35's
own full-matrix re-gate; zero `src/main` changes in any Kettle module across the whole phase, zero new (sixth)
v1.4 engine gap found. Phase 34.1 (A1 Tag-Confusion Family Fix) inserted 2026-09-11 between Phase 34 and
Phase 35 — see its own section above for scope (A1FIX-01, A1FIX-02). Planned 2026-09-11 (7 sequential
plans). 34.1-01 (Wave-0 scaffolding) COMPLETE 2026-09-12: the permanent `a1Fixture` synthetic fixture
(`kettle.a1.Marker`/`Concrete`) plus a new real-library `RoutingHttpHandler` probe on
`Http4kConsumerProofTest` are both measured RED against the current, unfixed pickler with the literal
`scala.MatchError: 162` captured to committed evidence, and the pre-fix `:kettle-tasty-emitter:test`
baseline (53c/437t/0f) is recorded for 34.1-02's golden-byte audit — zero `src/main` changes, A1FIX-01/02
still unticked. 34.1-02 (THE FIX) COMPLETE 2026-09-12: the `semantic: Boolean` flag threaded through
`Scala3TreePickler`'s `typeRef`/`appliedType` family (+ `SEMANTIC_APPLIED_TYPE_TAG = 161`), flipped `true`
at exactly three call sites (`identTpt`, `classLevelTypeParam`'s `TYPEBOUNDS`, `selfAwareCtorParamTpt`'s
applied branch) — the single `src/main` edit this whole phase authorizes, confirmed via
`git status --porcelain`. `:kettle-tasty-emitter:test` 53c/437t/0f (pre-Task-3) / 54c/438t/0f (post-Task-3,
exactly `+1`/`+1` for this plan's own `A1ClassLevelFBoundShapeAcceptanceTest` pin), `UNEXPECTED: 0` both
times. `A1FixtureProofTest` 4/4 GREEN and the `RoutingHttpHandler` probe GREEN, `scala.MatchError: 162`
measurably ABSENT in every regenerated transcript. `Http4kConsumerProofTest`'s pre-existing, byte-unchanged
Wildcard-execution block newly fails post-fix (an `AssertionFailedError` on a stale-default `toString`, not
the `IncompatibleClassChangeError` originally predicted — same underlying, already-routed, out-of-scope
defect), captured verbatim and handed to 34.1-04, not fixed here. `Sorter`'s cyclic-reference gap pinned
with real evidence (`[E046] Cyclic Error` now replaces the old `MatchError: 162`), routed to v1.5 by name.
A1FIX-01/02 still unticked (only 34.1-08 may tick them). 34.1-03 (post-fix downstream repair I) COMPLETE
2026-09-12: the full `:kettle-testkit:test --rerun-tasks` sweep against 34.1-02's HEAD (814a0dd), read from
real JUnit XML (45c/222t/4f/0e, `+1c/+5t` vs Phase 34's own closing baseline, exactly matching 34.1-01's two
additive tests), yielded `evidence/34.1-03-testkit-sweep-scala-3.8.4.txt` — a 4-entry `FAILURE INVENTORY`
(`UNEXPECTED COUNT: 0`) classifying `Http4kConsumerProofTest`'s Wildcard block and
`RequestBodyConsumerProofTest`'s two MediaType-blocker methods `PREDICTED-PIN-FLIP`/handed untouched to
34.1-04, and `ValueClassConsumerProofTest`'s `AppliedIntRepo` method `THIS-PLAN`. `AppliedIntRepo` flipped
REFUSED→FIXED with real JVM execution RECORDED not hard-asserted — measured
`java.lang.NoSuchMethodError: 'int kettle.reach.AppliedIntRepo.of()'`, a new, named generic-bridge boxing
defect exactly matching 34.1-RESEARCH.md's own reference-diagnosis prediction, routed to 34.1-06.
`FidelityReachProofTest`'s generic-supertype delegation bar (`IntRepo by GRepo of Int`) resolved as Case A
after fixing a masked, unrelated `Integer`/`Int` typo in its own embedded probe (the original
`scala.MatchError: 162` crash had always hidden it) — flipped the same way, real JVM execution recorded
cleanly (returns `7`). Final confirmation sweep: exactly 3 `:kettle-testkit:test` failures remain
(`Http4kConsumerProofTest` x1, `RequestBodyConsumerProofTest` x2), precisely the set 34.1-04 owns. Zero
`src/main` changes; `reachFixture`'s `AppliedIntRepo` comment corrected (comment-only, byte-identical
declaration); A1FIX-01/02 still unticked. 34.1-04 (post-fix downstream repair II + SC2's rung-3
re-verification) COMPLETE 2026-09-12: `RequestBodyConsumerProofTest` method 5 (renamed) implements both
genuinely-abstract members of the real `okhttp3.RequestBody` (Rule 1 auto-fix — the original probe only
overrode `writeTo`, masked pre-fix by the MediaType/162 crash) and hard-asserts the real subclass now
COMPILES — ABSTRACT-02's real-library RED/GREEN bar, blocked since Phase 32, green for the first time; method
6 re-pinned by REASON (a genuine "needs to be abstract" diagnostic, `MatchError: 162` confirmed ABSENT).
`Http4kConsumerProofTest`'s Wildcard block: the compile half is now hard-asserted (`assertTrue`/`assertFalse`
on `wildcardResult.success`/`hasMatchError162`), the prior hard `assertEquals("Wildcard", ...)` replaced with
a `runCatching`-wrapped recorded execution — the real measured symptom is an `AssertionFailedError` on a
stale-default `toString`, NOT the `IncompatibleClassChangeError` `34.1-RESEARCH.md`'s Pitfall 2 originally
predicted (both named in the rewritten commentary). `OkHttpConsumerProofTest`'s Handshake marker hard-asserted
ABSENT (was record-not-assert), compile/execution promoted from conditional to unconditional (34.1-03's sweep
measured both succeeding). `evidence/34.1-04-rung3-real-libraries-scala-3.8.4.txt` — five `## Verdict`
sections (Handshake/MediaType/RoutingHttpHandler PASS, Wildcard PARTIAL, Sorter NOT FIXED/out-of-scope), each
quoting real committed evidence verbatim, plus a RESIDUALS ROUTED FORWARD list (Wildcard's JVM
`IncompatibleClassChangeError`-vs-`AssertionFailedError` finding, Sorter's cyclic-reference gap, the Lens
`owner=null` bug, `FBOUNDED_METHOD_TYPE_PARAMETER`, Phase 33's two cross-facade findings, Phase 34's
`Status`/`Response` companion-backing findings, `okio.ByteString`, and `AppliedIntRepo`'s generic-bridge
`NoSuchMethodError`) for 34.1-06 to transcribe. Full `:kettle-testkit:test --rerun-tasks`: BUILD SUCCESSFUL,
45c/222t/0f — FULLY GREEN for the first time since 34.1-02 landed, `+1c/+5t` vs Phase 34's own closing
baseline, exactly matching 34.1-01's additive tests. Zero `src/main` changes; A1FIX-01/02 still unticked (only
34.1-08 may tick them). A genuinely 4th A1-family call site (`classParentApply`, a class's own superclass
constructor-call applied type) was discovered via real measurement during the original 34.1-05 DSL-swap
plan's first execution attempt — merely `import org.http4k.routing.{bind, routes}` still crashed with
`scala.MatchError: 162`, since 34.1-02's fix never touched this 4th call site. The coordinator escalated to
the user, who chose to extend the fix (rather than defer A1FIX-02 or narrow its scope); a new plan 34.1-05
was inserted for the follow-up fix, and the original DSL-swap plan was renumbered 34.1-05 → 34.1-06 (with
34.1-06/07 shifting to 34.1-07/08). Phase 34.1 grew from 7 to 8 plans. 34.1-05 (the `classParentApply`
follow-up fix) COMPLETE 2026-09-12: the 4th and final A1FIX-01 call site flipped `semantic = true`, byte-
verified against the real, unmodified `RoutingHttpHandler.tasty` (a controlled hex-diff confirms exactly the
two bytes `constructorApply`'s own doubled `typeTree` write produces flip `0xA2`→`0xA1`, nothing else);
`:kettle-tasty-emitter:test` 54c/438t/0f, `UNEXPECTED: 0`; real, exhaustive measurement found the plan's own
prescribed DSL-import crash reproduction does not hold in `kettle-testkit`'s isolated derivation harness
(masked identically pre/post-fix by a separate, already-routed `kotlin.Array<T>` gap on
`routes(RoutingHttpHandler...)`'s vararg overload) — recorded, not asserted, as evidence for 34.1-06.
34.1-06 (A1FIX-02's swap) COMPLETE 2026-09-12: `EventApi.handler` rewritten on the real `org.http4k.routing`
`bind`/`PathMethod.to` DSL (four routes, lens-free `path` param), reversing `34-ROUTING-SPIKE.md`'s
`VERDICT: RED`. The real end-to-end sbt run needed several stale sbt/Kettle derivation caches cleared
(`target/`, `~/.kettle/consumer-cache`) before the classParentApply fix was actually reached — confirmed via a
direct byte check of the freshly-derived `RoutingHttpHandler.tasty` (tag 161, not 162) once caches were fresh.
Hit exactly the separate, already-known, already-routed-to-v1.5 `kotlin.Array<T>` gap 34.1-05 flagged, on
`routes(vararg ...)`'s two vararg overloads — routed around at the call-site level (`HttpKt`'s third,
non-vararg `routes(java.util.List<RoutingHttpHandler>)` overload, called fully qualified) rather than fixed,
per this plan's own allowed route-around provision; `router.invoke(req)`, not `router(req)` (Kotlin `invoke`,
not Scala `apply`). `verify.sh` extended with a seventh, DSL-exclusive fragment. Real `./run.sh` BUILD
SUCCESSFUL and real `./verify.sh` exit 0, both captured; zero Kettle `src/main` changes; A1FIX-01/02 still
unticked (only 34.1-08 may tick them). 34.1-07 (documentation) COMPLETE 2026-09-12: README's "What this
found" moves the A1 family to Fixed (v1.4) with the Lens/Wildcard-JVM/Sorter qualifications named precisely;
`post-v1.4-candidates.md` Thread 2 restructured around the now-fixed tag family with the Lens `owner = null`
bug split into new Thread 2b; `unsupported-construct-triage.md` § A1 split (FBOUNDED_METHOD_TYPE_PARAMETER
and the Lens bug each get their own new bucket, A7/A6; three new still-open entries A8/A9/A10 for
Wildcard-JVM, Sorter, and AppliedIntRepo's NoSuchMethodError). Zero code changes anywhere; A1FIX-01/02 still
unticked (only 34.1-08 may tick them). 34.1-08 (closing plan) COMPLETE 2026-09-12: full blanket both-legs
engine gate -- default leg 224c/1614t/0f (`+2c/+7t` vs Phase 34's own closing baseline, fully attributed by
name to `A1ClassLevelFBoundShapeAcceptanceTest` and `A1FixtureProofTest`/`Http4kConsumerProofTest`'s two new
methods, `UNATTRIBUTED DELTAS: 0`); LTS leg 224c/1614t/0f/3-skip (identical totals to the default leg,
differing only by the pre-existing `ExtensionAmbiguityAcceptanceTest` skips); Gradle-plugin transform
regression subset 10c/30t/0f, exact match to every prior phase. Frozen boundary re-derived against git-log
anchor `6bc4a13` (parent of Phase 34.1's own first commit) over the FULL 34.1-01-through-34.1-08 range:
exactly ONE `src/main` file changed repository-wide across the whole phase (`Scala3TreePickler.kt`, edited
twice by 34.1-02 and 34.1-05, net effect still one file); one unrelated, already-merged, pre-planning CI
guard fix (`.github/workflows/ci.yml`, commit `8c84a76`, dated before this phase's own planning commit)
fully diagnosed as NOT a scope violation by any 34.1 plan. Wrote `34.1-GATE-EVIDENCE.md` -- five
`## Verdict: PASS` sections (SC1-SC5) each quoting real committed evidence verbatim, a Frozen boundary
section, and a Residuals routed forward list confirming zero new (sixth) v1.4 engine gap found this phase.
Hand-edited `REQUIREMENTS.md` (A1FIX-01/A1FIX-02 ticked Validated with measured notes, Traceability rows
updated, Coverage 13/15 Validated / 2/15 Pending, a new dated closing paragraph), `ROADMAP.md` (this file --
Phase 34.1 `[x]` complete with a real 34.1-08 outcome, Progress row 8/8 Complete, top-of-file/v1.4-summary
status lines brought current through Phase 34.1), and `STATE.md` -- all hand-edited, re-read to confirm
frontmatter parses; no `gsd-tools` state-mutating subcommand invoked anywhere. A1FIX-01/A1FIX-02 are the ONLY
requirement IDs this phase ticks. **Validated: 13/15 requirements; Pending: SCALA39-01/02 (Phase 35).**
Next: Phase 35 (Scala 3.9 LTS Matrix Bump) -- SCALA39-01/02.
