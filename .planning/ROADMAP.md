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
than forced. **v1.2** added a third TASTY-generation path: a consumer points Kettle at an already-published, *plain*
Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v1.3** extends delivery beyond Gradle. **v1.4** turns inward, fixing five real Kettle engine gaps.
**v1.5** closes five further engine gaps. **v1.6** is docs/test-speed only. **v1.7** adds Kotlin `suspend fun` support.
**v2.0** closes the entire deferred-to-v2 backlog, including full `kotlinx-coroutines` primitives. **v2.1** extends to
Kotlin Multiplatform's JVM `actual` target. **v2.2** builds a genuine 3-line Kotlin version test matrix. **v2.3** closes
a `kotlin-reflect` gap. **v2.4** fixes three real runtime-backing bugs. **v2.5** closes 8 deferred fidelity gaps against
real Arrow. **v2.6** sweeps 10 real published Kotlin/JVM libraries, disclosing 12 real engine gaps without fixing them
in-milestone. **v2.7** closes 10 of those 12 gaps. **v2.8** closes the remaining 5 kotlinx-html/kotlinx-datetime
residuals. **v2.9** extends the tested Kotlin version matrix from 2 to 7 real lines. **v2.10** is a pure code-quality
refactor pass — no new Kotlin construct support, no new tested version, no new engine behavior — seeded by a
fresh Pass-1 cleanup audit finding oversized functions/files, duplication, missing semantic helpers, and
comment slop across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, and `kettle-testkit`, with every phase's success criteria requiring a real
before/after test re-run proving byte-identical pass/fail/skip counts per touched module. **v2.11** continues
that refactor line with multiple parallel agents: deduplicating `AnnotationNode`/`METADATA_DESC`/
`URLClassLoader`/package-join/facade-name sites across `kettle-model`, `kettle-mapper`,
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, and 5 Gradle build scripts; remodeling
`Scala3TypeRef` into a sealed hierarchy to structurally eliminate 5 `!!` pickler sites; reducing
callback-hell nesting in 5 named functions across `kettle-testkit`/`kettle-consumer-support`/
`kettle-consumer`/`kettle-mapper`; closing 4 further `requireNotNull`/`!!` modeling gaps; and trimming one
missing `@CacheableTask`, one semantic-helper gap, and comment volume/length at 15 worst-offender sites —
explicitly excluding the concurrent peer session's uncommitted `classfile`/`asm` ASM-library migration
throughout. **v2.12** runs three threads in one milestone, per explicit user direction 2026-11-06/07: a second
real-library community-build sweep extending v2.6's "measure, disclose, don't fix" bar to 8 candidates
v2.6 didn't cover (Ktor, Kotest, MockK, Okio, `jackson-module-kotlin`, SQLDelight, `arrow-fx-coroutines`,
`kotlinx-io` — re-verified, and swapped where already covered, at kickoff, since `jackson-module-kotlin`
already derived in v2.6 Phase 90); the genuinely-actionable subset of v2.11's disclosed tech-debt residuals
(`KTypeRef`'s sealed-hierarchy remodel, the last `URLClassLoader` sites, a duplicated-helper consolidation,
and a comment-citation re-sweep); and a user-initiated migration of 292 raw `ScalaOracle.compile(` call
sites across 127 files into the `ConsumerFixture`/`TastyDumpFixture` folder pattern, measured and triaged
before any batch is migrated.

**Scope override (Thread A) — restated 2026-11-07 from this milestone's REQUIREMENTS.md Out of Scope row (scoped 2026-11-06); it governs every COMMUNITY2 sweep phase below:** this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for Phases 132, 133, and 134. Any real Kettle engine gap found while deriving, compiling, or smoke-testing a swept COMMUNITY2 library in Phases 132 or 133 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, classified by the 4-way failure taxonomy locked in `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md`, and left for a dedicated future fix milestone. Phase 134 discloses those findings and confirms zero engine fix in Thread A's diff; it fixes nothing either. Test-harness authoring (smoke-test code, Scala fixtures, probe wiring) is not an engine fix and stays in scope. This matches v2.6's own user-confirmed override (archived in `.planning/milestones/v2.6-ROADMAP.md`) and does not govern Threads B or C (Phases 135-141), where the standing conventions apply. A plan-checker or executor meeting a real engine gap in Phases 132-134 must not fall back to the standing auto-fix convention.

## Milestones

- ✅ **v1.0 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v1.0-ROADMAP.md`](milestones/v1.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v1.1 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v1.2 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v1.3 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)
- ✅ **v1.4 Engine Hardening** — Phases 30-35 + 34.1 (SHIPPED 2026-09-12)
- ✅ **v1.5 Engine Gap Closure** — Phases 36-41 + 40.1 inserted (SHIPPED 2026-09-17)
- ✅ **v1.6 Docs & Test Speed** — Phases 42-48 (SHIPPED 2026-09-23)
- ✅ **v1.7 Suspend Function Support** — Phases 49-55 (SHIPPED 2026-09-25)
- ✅ **v2.0 Deferred-to-v2 Closure** — Phases 56-69 (SHIPPED 2026-10-01) — see
  [`.planning/milestones/v2.0-ROADMAP.md`](milestones/v2.0-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only)** — Phases 70-73 (SHIPPED 2026-10-08) —
  see [`.planning/milestones/v2.1-ROADMAP.md`](milestones/v2.1-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.2 Kotlin Version Matrix** — Phases 74-77 (SHIPPED 2026-10-09) — see
  [`.planning/milestones/v2.2-ROADMAP.md`](milestones/v2.2-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.3 Kotlin Reflect Support** — Phases 78-79 (SHIPPED 2026-10-10) — see
  [`.planning/milestones/v2.3-ROADMAP.md`](milestones/v2.3-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.4 Engine Bug Fixes** — Phases 80-82 (SHIPPED 2026-10-13) — see
  [`.planning/milestones/v2.4-ROADMAP.md`](milestones/v2.4-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.5 Fidelity Gap Closure** — Phases 83-88 (SHIPPED 2026-10-18) — see
  [`.planning/milestones/v2.5-ROADMAP.md`](milestones/v2.5-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.6 Community Build** — Phases 89-93 (SHIPPED 2026-10-20) — see
  [`.planning/milestones/v2.6-ROADMAP.md`](milestones/v2.6-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.7 Community Build Gap Fixes** — Phases 94-102 (SHIPPED 2026-10-24) — see
  [`.planning/milestones/v2.7-ROADMAP.md`](milestones/v2.7-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes** — Phases 103-107 (SHIPPED 2026-10-27) — see
  [`.planning/milestones/v2.8-ROADMAP.md`](milestones/v2.8-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v2.9 Kotlin Version Matrix Extension** — Phases 108-113 (SHIPPED 2026-11-04) — see
  [`.planning/milestones/v2.9-ROADMAP.md`](milestones/v2.9-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit** — Phases 114-122 (SHIPPED 2026-11-05) —
  see [`.planning/milestones/v2.10-ROADMAP.md`](milestones/v2.10-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v2.11 Idiomatic-Kotlin & Readability Refactor II** — Phases 123-130 (SHIPPED 2026-11-06) — see
  [`.planning/milestones/v2.11-ROADMAP.md`](milestones/v2.11-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- 🚧 **v2.12 Community Build Round 2 & v2.11 Residual Cleanup** — Phases 131-150 except 145 and 148, plus 153-154 (in progress;
  user decisions 2026-11-13: Phase 151 moved to v2.14, Phases 148 and 152 to v2.13, Phases 145, 999.8, 999.9 and 999.10 to v2.15).
  Nothing else is open: next are the milestone audit, complete and cleanup.
  <!-- phases: 131-144, 146-147, 149-150, 153-154 -->
- 📋 **v2.13 Repository Move, Rename & Tooling (PLANNED, scope not yet approved; drafted 2026-11-13)** — starts only after v2.12 closes
  (audit, complete, cleanup, green CI). Draft scope, in this order, all taken from the Backlog section below and
  all still BACKLOG (nothing is planned, numbered or started, except Phase 148, which is planned and mostly executed): 148 LINT-01 closure (plans 148-01..06 done; 148-07 and the CI proof remain; moved from v2.12 by the user 2026-11-13); 152 CI wall-clock time (moved from v2.12 by the user 2026-11-13); 999.1 transfer to `halotukozak-com`; 999.6 package
  and group rename to `halotukozak.kettle` / `com.halotukozak`; 999.7 move `.planning` to its own branch and purge it from master's
  history (always last). The user approves the final scope before
  `/gsd:new-milestone` runs.
  <!-- phases: 148, 152, 999.1, 999.6, 999.7 -->
- 📋 **v2.14 Unsupported Constructs to Zero (PLANNED, scope not yet approved; drafted 2026-11-13)** — user decision
  2026-11-13: Phase 151 (UNSUP-ZERO-01) leaves v2.12 and becomes the core of its own milestone, where all
  unsupported features are worked on together. Starts after v2.13. Phase 151 keeps its number and its 58 plans:
  46 have a SUMMARY (the lifted features are already on master), 12 remain (151-36, 151-38 optional, 151-50 and the
  closings 151-10, 13, 20, 23, 27, 31, 35, 37, 39). Because v2.13 renames the packages (999.6) and moves `.planning`
  (999.7) first, the remaining plans' file paths (`dev/kettle`) and their `.planning` references must be re-pointed
  before they run. The user approves the final scope before `/gsd:new-milestone` runs.
  <!-- phases: 151 -->
- 📋 **v2.15 Public-Ready Documentation & Repository (PLANNED, scope not yet approved; drafted 2026-11-13)** — user
  request 2026-11-13: human-readable docs, a proper README, and the repository prepared to become public. Starts
  after v2.14. Measured 2026-11-13 as the starting point: `halotukozak/kettle` is private; `README.md` has 190 lines;
  `docs/` already holds ARCHITECTURE, MODULES, USAGE, COMPATIBILITY, FEATURE_PARITY, UNSUPPORTED_CONSTRUCTS,
  version-configuration, tasty-version-target, TEST_PINS, SUPPORT and CI (written for contributors and agents rather
  than first-time readers); the repository root has no `LICENSE`, `CONTRIBUTING`, `SECURITY` or `CODE_OF_CONDUCT`.
  Phase 145 (SCALA-NIGHTLY-01, three push Scala legs and the manual nightlies; moved here from v2.12 by the user 2026-11-13) is finished in this milestone: the nightly run proof and the bookkeeping. Tooling phases moved here from v2.13 by the user 2026-11-13, in this order: 999.8 stop requiring experimental Kotlin compiler flags in published modules; 999.9 scalafmt; 999.10 ktlint 2.0 bump and empty unparseable list (late, so the alpha can settle; they run after the v2.13 rename and `.planning` purge, so the mass format touches the renamed tree once). Draft scope for the docs part: (1) a reader-first README (what Kettle is, a 5-minute example, install coordinates under the new
  `com.halotukozak` group, supported Kotlin and Scala versions, status and limits); (2) rewrite or split `docs/` into a
  guide for users versus internals for contributors, with the full Kotlin-feature list and what does not work and why
  (the earlier full-docs request); (3) licence choice and headers, `CONTRIBUTING`, `SECURITY`, `CODE_OF_CONDUCT`,
  issue and PR templates; (4) public-readiness audit: secrets and personal data in the tree and in history, internal
  paths and runner names in `ci.yml` and docs, third-party licence compatibility, a clean-clone build from scratch;
  (5) publishing plan (Maven Central coordinates, Gradle plugin portal id `com.halotukozak.kettle`, release
  workflow). Flipping the repository to public is the user's own action and happens only after 999.7 (history purge)
  and 999.1 (transfer) from v2.13, so `.planning/` and old hashes are never exposed. The user approves the final
  scope before `/gsd:new-milestone` runs.
  <!-- phases: 145, 999.8, 999.9, 999.10 -->
- 📋 **v2.16 Pins to Zero (PLANNED, scope not yet approved; drafted 2026-11-13)** — user request 2026-11-13: bring the
  number of pinned known gaps down to zero. Starts after v2.15 (the milestone order is the user's; it can be
  swapped). A pin is a test that locks behaviour which is not the target (convention in `docs/TEST_PINS.md`,
  marker `KNOWN-GAP: <reason>; flips when <condition>`). Measured 2026-11-13: 25 `KNOWN-GAP:` markers in Kotlin and
  Scala test sources plus 35 `knownGapReason=` keys in fixture `setup.properties` (60 greppable pins), and 18
  `@Disabled` tests (the Deep tests of 999.2, the sbt, Mill and scala-cli spikes of 999.4, and others) that are a
  second kind of open gap. Draft scope: (1) a fresh census that ties every pin and every `@Disabled` to its flip
  condition and to the unsupported construct or engine gap behind it; (2) group them by condition, since many flip
  with the same fix and most overlap with v2.14 (the unsupported constructs), so v2.14 should land first or the
  overlap be taken out of this milestone; (3) fix or delete each pin one by one, test-first: lift the gap and
  flip the assertion, or rule the case out as a documented intended negative (then it stops being a pin);
  (4) a guard that fails the build when a new pin or `@Disabled` appears without a marker, and a counter that
  reaches zero; (5) re-enable or replace the `@Disabled` tests (999.2, 999.4). The user approves the final scope
  before `/gsd:new-milestone` runs.
  <!-- phases: 999.2, 999.4 -->
- 📋 **v2.17 Refactor, Cleanup & Idiomatic Kotlin III (PLANNED, scope not yet approved; drafted 2026-11-13)** — user
  request 2026-11-13: a future milestone for refactoring, code cleanup, removing duplicates, IntelliJ IDEA code
  inspection, idiomatic Kotlin, and removing reinvented wheels. Starts after v2.16; the order is the user's and can
  be swapped. Draft scope, building on the earlier sweeps (v2.10 production-ready audit, v2.11 refactor II) and on
  the items they left open: (1) a fresh IDEA inspection run over every module (the IDE integration was not
  reachable when this was drafted, so the inspection profile and the way to run it headless, for example
  `idea inspect`, are to be settled first) with findings triaged by severity and by module; (2) duplicate
  removal: the open code-duplication list (constants, type literals, `jvmOwnerIsStatic`, `URLClassLoader` use,
  fixture descriptions, Gradle probes) plus `AnnotationNode.value` deduplication and the `RuntimeBackingPass.kt`
  decomposition once the classfile/asm blocker clears; (3) reinvented wheels: hand-rolled helpers that the Kotlin
  stdlib, kotlinx libraries or JDK already provide, found by a census and replaced one by one; (4) idiomatic Kotlin:
  the standing lens (plain constructs, one idiom across similar functions, `for`+`if` over `filter`/`forEach`
  chains where `continue`/`break` were removed) and the open sealed-hierarchy items (`requireNotNull`/`!!`);
  (5) smaller functions and files, for example splitting `Scala3TreePickler.defDef`, and trimming comment prose;
  (6) the type-driven migration queue (14 core-model fields still on `String`/`List`, about 3400 sites) as an
  optional last slice. Each slice is behaviour-preserving, proven the way 148-03..05 proved the ktlint format
  (javap parity and per-module test counts before and after). The user approves the final scope before
  `/gsd:new-milestone` runs.
  <!-- phases:  -->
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
- [x] Phase 16: Generic-Constructor Type Inference & F-Bounds (4/4 plans) — completed 2026-09-03 (BOUNDS-02 deferred to
  v2)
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
- [x] Phase 24: Arrow Plain-Jar Validation + v1.1 Fidelity Reach (7/7 plans) — completed 2026-09-06 (CVALID-01/02 +
  CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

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

<details>
<summary>✅ v1.4 Engine Hardening (Phases 30-35 + 34.1) — SHIPPED 2026-09-12</summary>

- [x] Phase 30: Corrupted Classfile — Root-Cause & Fix (4/4 plans) — completed 2026-09-09
- [x] Phase 31: Data Object Derivation (6/6 plans) — completed 2026-09-09
- [x] Phase 32: RequestBody Fidelity — ByteArray & Abstract (6/6 plans) — completed 2026-09-10
- [x] Phase 33: Multi-File-Class Facade Merging (6/6 plans) — completed 2026-09-10
- [x] Phase 34: Milestone Acceptance — Real-Library Showcase (5/5 plans) — completed 2026-09-11
- [x] Phase 34.1: A1 Tag-Confusion Family Fix (INSERTED) (8/8 plans) — completed 2026-09-12
- [x] Phase 35: Scala 3.9 LTS Matrix Bump (6/6 plans) — completed 2026-09-12

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.4-ROADMAP.md`](milestones/v1.4-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.4-MILESTONE-AUDIT.md`](milestones/v1.4-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v1.5 Engine Gap Closure (Phases 36-41 + 40.1 inserted) — SHIPPED 2026-09-17</summary>

- [x] Phase 36: Per-Unit Derivation Robustness (2/2 plans) — completed 2026-09-12
- [x] Phase 37: Lens & F-Bound Erasure Fixes (7/7 plans) — completed 2026-09-13
- [x] Phase 38: Companion-Surface Backing (6/6 plans) — completed 2026-09-14
- [x] Phase 39: Default-Parameter Bridge Exposure (4/4 plans) — completed 2026-09-16
- [x] Phase 40: Generic-Array Vararg Support (11/11 plans) — completed 2026-09-16
- [x] Phase 40.1: Query$ Facade Supertype Fix (INSERTED) (4/4 plans) — completed 2026-09-16
- [x] Phase 41: Milestone Acceptance — Consumer-Showcase Rewrite (5/5 plans) — completed 2026-09-17 (SC1-3 PASS / SC4-5
  PARTIAL, EXAMPLE-02 left honestly Pending — the milestone's own falsifiable
  acceptance bar, measured not forced)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.5-ROADMAP.md`](milestones/v1.5-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.5-MILESTONE-AUDIT.md`](milestones/v1.5-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — two new, unassigned engine findings surfaced for the next milestone's scoping).

</details>

<details>
<summary>✅ v1.6 Docs & Test Speed (Phases 42-48) — SHIPPED 2026-09-23</summary>

- [x] Phase 42: Core Docs Refresh (ARCHITECTURE/USAGE/MODULES) (4/4 plans) — completed 2026-09-17,
  DOCS-01/02/03 Validated
- [x] Phase 43: Feature Parity Tables (Grounded Audit) (4/4 plans) — completed 2026-09-18, DOCS-04/05
  Validated
- [x] Phase 44: Blanket Gate Consolidation & Worktree Parallelism (3/3 plans) — completed 2026-09-17,
  SPEED-01/02 Validated
- [x] Phase 45: Test Execution Speedups (Flake Fix, JUnit5 Parallel, Config Cache) (4/4 plans) — completed
  2026-09-22, SPEED-03 Validated — SPEED-04/05 left honestly Pending, closed by Phases 47/48
- [x] Phase 46: dotc Context-Reuse Canary Spike (High-Risk, Canary-Gated) (3/3 plans) — completed
  2026-09-22, SPEED-06 Validated (spike verdict **NO-GO**, mechanism not applied repo-wide)
- [x] Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04) (3/3 plans) — completed 2026-09-22,
  SPEED-04 Validated (real, honestly-scoped win found conditional on JVM architecture, zero repo diff)
- [x] Phase 48: Configuration-Cache Full-Gate Fix (SPEED-05) (4/4 plans) — completed 2026-09-23, SPEED-05
  Validated (`kettleConsumerTool` deleted and replaced with test-execution-time resolution; persistent
  configuration-cache opt-in re-earned and proven both-legs)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.6-ROADMAP.md`](milestones/v1.6-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.6-MILESTONE-AUDIT.md`](milestones/v1.6-MILESTONE-AUDIT.md) (status: passed, 11/11
requirements Validated — the tech-debt-driven SPEED-04/05 gap the first audit found honestly Pending was
closed by Phases 47/48 before this milestone shipped).

</details>

<details>
<summary>✅ v1.7 Suspend Function Support (Phases 49-55) — SHIPPED 2026-09-25</summary>

- [x] Phase 49: Ground-Truth Spike & Suspend Detection (3/3 plans) — completed 2026-09-23,
  SUSPEND-01 Validated
- [x] Phase 50: kettle-runtime — Real Type Bindings & Future Adapter (4/4 plans) — completed 2026-09-24,
  SUSPEND-06/07 Validated
- [x] Phase 51: Suspend ABI Construction — Base Mapping (4/4 plans) — completed 2026-09-24,
  SUSPEND-02 Validated
- [x] Phase 52: Suspend Extension Functions (2/2 plans) — completed 2026-09-24, SUSPEND-03 Validated
- [x] Phase 53: Suspend Class/Interface Members (3/3 plans) — completed 2026-09-24, SUSPEND-04 Validated (scope widened
  during discuss-phase to include interface default methods and open/override dispatch)
- [x] Phase 54: Overloaded Suspend/Non-Suspend Pairs (3/3 plans) — completed 2026-09-24,
  SUSPEND-05 Validated
- [x] Phase 55: Milestone Acceptance — Real End-to-End Proof (2/2 plans) — completed 2026-09-25,
  SUSPEND-08 Validated

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v1.7-ROADMAP.md`](milestones/v1.7-ROADMAP.md). Milestone audit: [
`.planning/milestones/v1.7-MILESTONE-AUDIT.md`](milestones/v1.7-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — 8/8 requirements Validated; tech debt carried forward: a disclosed out-of-scope
`kettle-runtime` Unit-boxing gap, a confirmed-harmless `JvmErasure.overloadKey` latent trap, and an
out-of-pipeline network-outage-class gate finding on the LTS leg).

</details>

<details>
<summary>✅ v2.0 Deferred-to-v2 Closure (Phases 56-69, with 62.1/62.2 inserted) — SHIPPED 2026-10-01</summary>

- [x] Phase 56: Tech-Debt Paydown (kettle-runtime + JvmErasure) (2/2 plans) — completed 2026-09-28,
  RUNTIME-01/ERASURE-01 Validated
- [x] Phase 57: Ergonomics Ground-Truth Spikes & Verdicts (4/4 plans) — completed 2026-09-28, METALS-01/
  DELIVER-02/SCALACLI-02 Validated
- [x] Phase 58: Contained Mapper & Consumer-Path Fixes (7/7 plans) — completed 2026-09-28, DEFARG-04/
  EXTRACT-07/FIDELITY-15/DOCTOR-01 Validated
- [x] Phase 59: Bounds & Intersection-Type Erasure Fix (5/5 plans) — completed 2026-09-28, BOUNDS-01
  Validated
- [x] Phase 60: F-Bounded Class-Level Type Parameter Pickler Fix (4/4 plans) — completed 2026-09-29,
  BOUNDS-02 class-level half closed (method-level half stays Pending, an open scope decision)
- [x] Phase 61: Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position (7/7 plans) — completed
  2026-09-29, INNER-02/VALCLASS-06/VALCLASS-08 Validated
- [x] Phase 62: Value-Class Deep-Cut (7/7 plans) — completed 2026-09-29, VALCLASS-03/04 Validated
- [x] Phase 62.1: Value-Class Operator/Member Bridging (INSERTED) (4/4 plans) — completed 2026-09-30,
  VALCLASS-07 Validated
- [x] Phase 62.2: kotlin.Result Suspend Continuation (INSERTED) (4/4 plans) — completed 2026-10-01,
  VALCLASS-05 Validated
- [x] Phase 63: Unsigned Arithmetic Semantics (2/2 plans) — completed 2026-10-01, UNSIGNED-01 Validated
- [x] Phase 64: Coroutines Ground-Truth Spike (1/1 plan) — completed 2026-09-29, GO verdict recorded
- [x] Phase 65: kettle-coroutines-runtime Module & Real Type Bindings (4/4 plans) — completed 2026-09-30,
  COROUTINES-02 engineering complete, gate Pending (environmental: Maven Central 429)
- [x] Phase 66: launch/async Reverse Bridge (3/3 plans) — completed 2026-09-30, COROUTINES-03 engineering
  complete, gate Pending (environmental)
- [x] Phase 67: Flow/FlowCollector Support (3/3 plans) — completed 2026-10-01, COROUTINES-04 engineering
  complete, gate Pending (environmental)
- [x] Phase 68: Structured Concurrency & Cancellation (2/2 plans) — completed 2026-10-01, COROUTINES-05
  Validated, blanket gate PASSED clean on the first attempt
- [x] Phase 69: Coroutines Milestone Acceptance (2/2 plans) — completed 2026-10-01, COROUTINES-06 Validated
  (closed the PHASE only, not the milestone — see milestone audit)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.0-ROADMAP.md`](milestones/v2.0-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.0-MILESTONE-AUDIT.md`](milestones/v2.0-MILESTONE-AUDIT.md) (status: gaps_found,
20/24 requirements Validated — `COROUTINES-02/03/04` engineering-complete but gate-Pending on an external
Maven Central rate-limit condition, `BOUNDS-02` method-level half a pre-existing open scope decision; neither
is a new engineering gap, so the milestone completed with both recorded as known gaps rather than forcing a
tick or a gap-closure phase).

</details>

<details>
<summary>✅ v2.1 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (Phases 70-73) — SHIPPED 2026-10-08</summary>

- [x] Phase 70: Ground-Truth Spike — Real Gradle KMP Build (4/4 plans) — completed 2026-10-07, KMP-01
  Validated (zero `expect` IR nodes reach `IrModuleExtractor`, confirmed via a real `./gradlew` build)
- [x] Phase 71: Engine Fixes — Default-Value Fidelity & Typealias Alias-Name Preservation (6/6 plans) —
  completed 2026-10-07, KMP-04 (premise measured false, zero code change) and KMP-05 (real fix: jar-local
  `abbreviatedType` handling) both Validated
- [x] Phase 72: Regression Fixtures & Real-Library Validation Sweep (6/6 plans) — completed 2026-10-08,
  KMP-02/KMP-03/KMP-06 all Validated (found and fixed one masked dotted-source-file-facade gap along the way)
- [x] Phase 73: Scope Documentation (1/1 plan) — completed 2026-10-08, KMP-07 Validated (docs-only, zero
  code files)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.1-ROADMAP.md`](milestones/v2.1-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.1-MILESTONE-AUDIT.md`](milestones/v2.1-MILESTONE-AUDIT.md) (status: passed, 7/7
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v2.2 Kotlin Version Matrix (Phases 74-77) — SHIPPED 2026-10-09</summary>

- [x] Phase 74: Ground-Truth Spike — Kotlin Version Compatibility (5/5 plans) — completed 2026-10-08,
  KSPIKE-01..05 Validated, verdict `KSPIKE-VERDICT: NO-GO` (see `74-VERDICT.md`)
- [x] Phase 75: Version Matrix Core & Consumer-Path Skew Extension (4/4 plans) — completed 2026-10-09,
  KOTVER-01/02/04/06 + KSKEW-01 Validated (KOTVER-03/05 split with Phase 76, both halves Validated)
- [x] Phase 76: Compiler-Plugin Multi-Version Support (6/6 plans) — completed 2026-10-09, KPLUG-01..03
  Validated (classpath/stdlib-metadata-ceiling fix succeeded on the first real attempt)
- [x] Phase 77: CI/Gate Matrix Finalization & Compatibility Docs (4/4 plans) — completed 2026-10-09,
  KGATE-01/02 + KDOC-01 Validated, `PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real Actions
  run not yet observed)`

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.2-ROADMAP.md`](milestones/v2.2-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.2-MILESTONE-AUDIT.md`](milestones/v2.2-MILESTONE-AUDIT.md) (status: passed, 18/18
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v2.3 Kotlin Reflect Support (Phases 78-79) — SHIPPED 2026-10-10</summary>

- [x] Phase 78: KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation (2/2 plans) — completed
  2026-10-09, KREFLECT-01/02/03 Complete (mapper fix mirrored on a second, independently-discovered
  generation-path layer; both-path and present/absent-jar boundary acceptance tests)
- [x] Phase 79: Documentation Corrections (1/1 plan) — completed 2026-10-10, KREFLECT-04/05 Complete
  (docs/USAGE.md kotlin-reflect section; docs/FEATURE_PARITY.md row corrected via surgical git-blob commit
  preserving the project owner's unrelated uncommitted edit)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.3-ROADMAP.md`](milestones/v2.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.3-MILESTONE-AUDIT.md`](milestones/v2.3-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v2.4 Engine Bug Fixes (Phases 80-82) — SHIPPED 2026-10-13</summary>

- [x] Phase 80: Lens Companion-Factory Construction Fix (3/3 plans) — completed 2026-10-11, PATHOF-01 Complete
- [x] Phase 81: JSON Any-Candidate-Completion Crash Fix (4/4 plans) — completed 2026-10-12, JSONCOMPLETION-01 Complete
- [x] Phase 82: Arrow Package-Facade Overload-Matching Fix (4/4 plans) — completed 2026-10-13, ARROWFACADE-01 Complete (SC1 original four-symptom wording corrected to the one confirmed match; the other three recorded as distinct, measured `docs/FEATURE_PARITY.md` gaps)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.4-ROADMAP.md`](milestones/v2.4-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.4-MILESTONE-AUDIT.md`](milestones/v2.4-MILESTONE-AUDIT.md) (status: tech_debt, 3/3
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring — a
combined real-JVM acceptance run across all three phases' own suites confirmed no cross-phase interaction
regression).

</details>


<details>
<summary>✅ v2.5 Fidelity Gap Closure (Phases 83-88) — SHIPPED 2026-10-18</summary>

- [x] Phase 83: Value-Class Position Reach (3/3 plans) — completed 2026-10-16, VALCLASS-09/VALCLASS-11 Complete
- [x] Phase 84: Value-Class Member/Property/Ctor-Param Reach (4/4 plans) — completed 2026-10-16, VALCLASS-13 Complete
- [x] Phase 85: Bounded Vararg Element Erasure (2/2 plans) — completed 2026-10-16, VARARG-02 Complete
- [x] Phase 86: Nothing-to-Void Erasure (2/2 plans) — completed 2026-10-17, ERASURE-02 Complete
- [x] Phase 87: Default-Argument Arbitrary-Subset Omission (3/3 plans) — completed 2026-10-17, DEFARG-06 Complete
- [x] Phase 88: Raise DSL & kotlin.Result Direct-Position Reach (4/4 plans) — completed 2026-10-18, RAISE-01/VALCLASS-12 Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.5-ROADMAP.md`](milestones/v2.5-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.5-MILESTONE-AUDIT.md`](milestones/v2.5-MILESTONE-AUDIT.md) (status: passed, 8/8
requirements satisfied, 6/6 phases, zero critical cross-phase gaps, Nyquist-compliant — a real, cache-cleared
end-to-end re-derivation of `arrow-core-jvm:2.2.3` with all six phases' fixes together passes 22/22
`ArrowConsumerProofTest` methods, including an explicit "zero runtime-backing skips" assertion).

</details>

<details>
<summary>✅ v2.6 Community Build (Phases 89-93) — SHIPPED 2026-10-20</summary>

- [x] Phase 89: Foundation, Candidate Lock & Harness (2/2 plans) — completed 2026-10-18, COMMUNITY-01/02 Complete
- [x] Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity (6/6 plans) — completed 2026-10-19, COMMUNITY-03/04/05/06 Complete (PARTIAL/PARTIAL/BLOCKED/PARTIAL)
- [x] Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary (5/5 plans) — completed 2026-10-19, COMMUNITY-07/08/09/10 Complete (PARTIAL/PARTIAL/PARTIAL/PARTIAL)
- [x] Phase 92: Sweep Wave 3 — Coroutines & Datetime Re-confirmation (3/3 plans) — completed 2026-10-20, COMMUNITY-11/12 Complete (FULL PASS/FULL PASS)
- [x] Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate (2/2 plans) — completed 2026-10-20, COMMUNITY-13 Complete (CONFIRMED)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.6-ROADMAP.md`](milestones/v2.6-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.6-MILESTONE-AUDIT.md`](milestones/v2.6-MILESTONE-AUDIT.md) (status: passed, 13/13
requirements satisfied, 5/5 phases, zero critical cross-phase gaps, Nyquist-compliant — a milestone-wide,
2-source-independent zero-engine-fix check across the whole `b95c2945..HEAD` range found exactly 3
pre-existing-bug-fix commits and zero sweep-disclosure fixes). 12 real Kettle engine gaps disclosed in
`docs/FEATURE_PARITY.md` per the milestone's binding Rule-1/Rule-3 scope override — not fixed in-milestone,
by design.

</details>

<details>
<summary>✅ v2.7 Community Build Gap Fixes (Phases 94-102) — SHIPPED 2026-10-24</summary>

- [x] Phase 94: Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency (3/3 plans) — completed 2026-10-21, TESTINFRA-01/STDLIB-01 Complete
- [x] Phase 95: kotlinx-serialization-json — Json.Default Name-Collision Fix (4/4 plans) — completed 2026-10-22, SERFIX-01 Complete
- [x] Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure (4/4 plans) — completed 2026-10-22, SERFIX-02 Complete
- [x] Phase 97: exposed-core — Dangling Nested-Type Reference Fixes (7/7 plans) — completed 2026-10-22, EXPOSED-01/02 Complete
- [x] Phase 98: moshi-kotlin — Whole-Jar Derivation Robustness (4/4 plans) — completed 2026-10-23, REFLECT-01 Complete
- [x] Phase 99: kotlinx-collections-immutable — Supertype-Classifier Member Visibility (4/4 plans) — completed 2026-10-23, COLL-01 Complete
- [x] Phase 100: koin-core — Static-Only Object Runtime-Backing Forwarder (7/7 plans) — completed 2026-10-23, DI-01 Complete
- [x] Phase 101: kotlin-logging — scalac Compiler-Crash Research & Fix/Disclosure (4/4 plans) — completed 2026-10-23, LOGCRASH-01 Complete
- [x] Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization (4/4 plans) — completed 2026-10-24, HTMLDSL-01/02 Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.7-ROADMAP.md`](milestones/v2.7-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.7-MILESTONE-AUDIT.md`](milestones/v2.7-MILESTONE-AUDIT.md) (status: tech_debt,
12/12 requirements satisfied, 9/9 phases verified, zero critical cross-phase gaps, 9/9 Nyquist-compliant —
one disclosed, non-blocking tech-debt item, `ArrowModuleCompileSmokeTest`'s Arrow coverage ratchet baseline
stale by one (34 vs. measured 33) after Phase 102's merge fix correctly consolidated a genuine pre-existing
collision in Arrow's own vendored `arrow.atomic` module, plus five kotlinx-html residuals explicitly scoped
out of Phase 102 itself). Closed 10 of the 12 real Kettle engine gaps v2.6's Community Build sweep disclosed
in Phases 90-92; the remaining two (`jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s
mangled-method reachability) are permanent boundaries, not Kettle gaps, per `REQUIREMENTS.md`'s own Scope
Note.

</details>

<details>
<summary>✅ v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes (Phases 103-107) — SHIPPED 2026-10-27</summary>

- [x] Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix (3/3 plans) — completed 2026-10-24, HTMLDSL-03 Complete
- [x] Phase 104: kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix (4/4 plans) — completed 2026-10-24, HTMLDSL-06 Complete
- [x] Phase 105: kotlinx-html — Property/Function Name-Split Resolution or Disclosure (2/2 plans) — completed 2026-10-25, HTMLDSL-05 Complete
- [x] Phase 106: kotlinx-html — html/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) (4/4 plans) — completed 2026-10-26, HTMLDSL-04 Complete (narrowed, pre-authorized)
- [x] Phase 107: kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) (2/2 plans) — completed 2026-10-26, DATETIME-01 Complete (confirmed non-defect)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.8-ROADMAP.md`](milestones/v2.8-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.8-MILESTONE-AUDIT.md`](milestones/v2.8-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, 5/5 phases independently verified — this milestone's first-ever fresh `gsd-verifier`
pass on every phase — zero critical cross-phase gaps, 5/5 Nyquist-compliant. One disclosed, non-blocking
tech-debt item: no test exercises the specific intersection of Phase 106's trailing-block overload shape and
Phase 105's cross-file merge). Closed all 5 real Kettle engine gap residuals Phase 102 itself disclosed but
deliberately did not fix in v2.7, each reaching far beyond its originally-measured scope once fixed.

</details>

<details>
<summary>✅ v2.9 Kotlin Version Matrix Extension (Phases 108-113) — SHIPPED 2026-11-04</summary>

- [x] Phase 108: Stale-Docs Correctness Fix (1/1 plans) — completed 2026-11-03, KTMATRIX-08 Validated
- [x] Phase 109: Kotlin 2.4.x Freeze (1/1 plans) — completed 2026-11-04, KTMATRIX-01 Validated
- [x] Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization (4/4 plans) — completed 2026-11-04, KTMATRIX-02/05 Validated
- [x] Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision (3/3 plans) — completed 2026-11-04, KTMATRIX-03 Validated
- [x] Phase 112: Kotlin 2.3.x Line (4/4 plans) — completed 2026-11-04, KTMATRIX-04 Validated
- [x] Phase 113: CI + Docs Wrap-Up (3/3 plans) — completed 2026-11-04, KTMATRIX-06/07/09 Validated

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.9-ROADMAP.md`](milestones/v2.9-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.9-MILESTONE-AUDIT.md`](milestones/v2.9-MILESTONE-AUDIT.md) (status: passed, 9/9
requirements satisfied, 6/6 phases independently verified, zero critical cross-phase gaps, 6/6
Nyquist-compliant — a fully independent cross-phase integration re-verification confirmed all 7 Kotlin
lines wired end-to-end with zero drift between code and docs). Extended the tested Kotlin version matrix
from 2 to 7 real lines (1.9.25/2.0.21/2.1.21/2.2.21/2.3.21/2.4.21/current 2.5.0-Beta2), collapsed three
hand-duplicated Gradle blocks into one shared `registerKotlinLineTestTask` helper, made the
`-Xcontext-parameters` opt-in-flag decision once (2.2.x) and reused it verbatim (2.3.x), and closed with
CI gates and `docs/COMPATIBILITY.md` uniformly covering every line, including an honestly disclosed
current-line kctfork/Kotlin skew (KTMATRIX-09, tracked for a future milestone as KTMATRIX-11).

</details>

<details>
<summary>✅ v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit (Phases 114-122) — SHIPPED 2026-11-05</summary>

- [x] Phase 114: Early Low-Risk Deduplication (4/4 plans) — completed 2026-11-04, DEDUP-01/DEDUP-02/DEDUP-05 Validated
- [x] Phase 115: FunctionMapping.kt Decomposition (5/5 plans) — completed 2026-11-05, REFACTOR-01 Complete
- [x] Phase 116: ClassDefMapping.kt Decomposition + Companion Dedup (6/6 plans) — completed 2026-11-05, REFACTOR-02/REFACTOR-03/DEDUP-03/DEDUP-04 Complete
- [x] Phase 117: ModuleMapping.kt Decomposition (4/4 plans) — completed 2026-11-05, REFACTOR-07 Complete
- [x] Phase 118: ClassDefMapping.kt File Split (3/3 plans) — completed 2026-11-05, REFACTOR-08 Complete
- [x] Phase 119: Front-End Extractor & Pickler Decomposition (6/6 plans) — completed 2026-11-05, REFACTOR-04/REFACTOR-05/REFACTOR-06 Complete
- [x] Phase 120: Semantic Helpers (4/4 plans) — completed 2026-11-05, HELPER-01/HELPER-02/HELPER-03 Complete
- [x] Phase 121: Comment Cleanup (5/5 plans) — completed 2026-11-05, COMMENT-01/COMMENT-02/COMMENT-03 Complete
- [x] Phase 122: Milestone Closure (2/2 plans) — completed 2026-11-05, whole-milestone gate zero regressions, 19/19 requirements Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.10-ROADMAP.md`](milestones/v2.10-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.10-MILESTONE-AUDIT.md`](milestones/v2.10-MILESTONE-AUDIT.md) (status: passed, 19/19
requirements satisfied, 9/9 phases independently verified, zero critical cross-phase gaps). A pure
code-quality refactor pass across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, and `kettle-testkit`: decomposed the largest functions/files, eliminated 5
duplication findings, added 3 semantic-helper requirements (closing one latent `JvmErasure.kt` gap as a
disclosed side effect), and stripped refactor-history/version-citation comment volume — every phase proven
behavior-preserving by a real before/after test re-run, not just a successful compile. Disclosed and
excluded a concurrent peer session's `f06e4903` ASM-wrapper migration as a foreign, non-phase commit
throughout.

</details>

<details>
<summary>✅ v2.11 Idiomatic-Kotlin & Readability Refactor II (Phases 123-130) — SHIPPED 2026-11-06</summary>

- [x] Phase 123: Test-Fixture & Production Duplication Cleanup (4/4 plans) — completed 2026-11-05, DEDUP-01/DEDUP-02/DEDUP-04 Complete
- [x] Phase 124: Model & Mapper Core Duplication Cleanup (3/3 plans) — completed 2026-11-05, DEDUP-03/DEDUP-07/DEDUP-08 Complete
- [x] Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel (4/4 plans) — completed 2026-11-05, INVARIANT-01 Complete
- [x] Phase 126: Callback-Hell Reduction (5/5 plans) — completed 2026-11-06, CALLBACK-01/02/03/04/05 Complete
- [x] Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes (5/5 plans) — completed 2026-11-06, INVARIANT-02/03/04/05 Complete
- [x] Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup (4/4 plans) — completed 2026-11-06, DEDUP-05/DEDUP-06/BUILD-01/HELPER-01/COMMENT-01 Complete
- [x] Phase 129: RuntimeBackingPass.kt Decomposition (3/3 plans) — completed 2026-11-06, DECOMP-01 Complete
- [x] Phase 130: Milestone Closure — Scope Guard & Validation (2/2 plans) — completed 2026-11-06, whole-milestone gate zero regressions, 22/22 requirements Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v2.11-ROADMAP.md`](milestones/v2.11-ROADMAP.md). Milestone audit: [
`.planning/milestones/v2.11-MILESTONE-AUDIT.md`](milestones/v2.11-MILESTONE-AUDIT.md) (status: tech_debt,
22/22 requirements satisfied, 8/8 phases independently verified via retroactive `gsd-verifier` passes, zero
critical cross-phase gaps). A continuation of v2.10's refactor line run with multiple parallel agents:
deduplicated `AnnotationNode`/`METADATA_DESC`/`URLClassLoader`/package-join/facade-name sites, remodeled
`Scala3TypeRef` into a sealed hierarchy eliminating 5 `!!` pickler sites, reduced callback-hell nesting in 5
named functions, closed 4 further `requireNotNull`/`!!` modeling gaps, and trimmed a missing
`@CacheableTask`, one semantic-helper gap, and comment volume/length at 15 worst-offender sites — closed
with its own whole-milestone per-commit scope guard and 12-module before/after gate (Phase 130), naming 9
foreign/concurrent-session commits by SHA rather than silently absorbing them, including the live session's
own mid-milestone NES-literal-centralization refactor. 6 of 8 phases carry disclosed, bounded tech debt
(mostly blocked on a concurrent peer session's own `classfile`/`asm` migration), tracked for the next
milestone's scoping.

</details>

- [x] **Phase 131: Foundation, Candidate Lock & Harness** - Lock the final COMMUNITY2 candidate list.
  **Research complete 2026-11-07**: 8 coordinates verified (Ktor, Kotest, MockK, Okio, SQLDelight,
  arrow-fx-coroutines, kotlinx-io, and `clikt` swapped in for the duplicate `jackson-module-kotlin`); MockK
  and Kotest's v2.6 "Tier-2/3 stretch candidate" status disclosed, not a contradiction.
- [x] **Phase 132: Sweep Wave 1 — Reflection & Suspend-Heavy Cluster** - Ktor, MockK, `clikt`, and
  `arrow-fx-coroutines` each derive and get a real smoke test, or an honest disclosure.
- [x] **Phase 133: Sweep Wave 2 — I/O & Structural-DSL Cluster** - Kotest, Okio, SQLDelight, and kotlinx-io
  each derive and get a real smoke test, or an honest disclosure.
- [x] **Phase 134: Closing — Disclosure, Full Collision Check & Blanket Gate** - Every Wave 1/2 finding
  lands in `docs/FEATURE_PARITY.md`, a full 8-library collision check runs, one blanket gate confirms zero
  regression. **Closed 2026-11-10** (4/4 plans, COMMUNITY2-10 Complete, Scala 3.9.0 single leg):
  PHASE134-GATE PASS (ZERO COLLISION across 8 libraries; BLANKET-GATE zero regression vs frozen baseline
  `664e2eea`; zero engine fix across 69 Thread A commits). See 134-GATE-EVIDENCE.md.
- [x] **Phase 135: KTypeRef Sealed-Hierarchy Remodel** - Remodel `KTypeRef`. **Research complete
  2026-11-07**: diverges from a literal Phase-125 mirror — `KTypeRef` stays one `data class`, with only its
  one real invariant moved into a nested `sealed interface Shape`, keeping 19 non-invariant `.copy()` sites
  across 3 modules compiling unchanged. **Closed 2026-11-08**: INVARIANT-06 Complete, PHASE_HEAD `3095dee6`
  gate byte-identical across all 10 `GATE_MODULES` (both real producers included) apart from the 3 allowed
  new Shape tests; see 135-GATE-EVIDENCE.md.
- [x] **Phase 136: v2.11 Residual Mechanical Cleanup & assertThrows Test Util** - Route the 6 remaining
  `URLClassLoader(` sites through `urlClassLoaderOf`, consolidate duplicated `classNodeOf`/
  `metadataAnnotation()` helpers (plus the newly-found `reconstructMetadataAnnotation()` duplicate), and add
  a new `assertThrows<T>` helper (TESTUTIL-01, user-initiated 2026-11-07) via `kettle-util`'s first
  `java-test-fixtures` source set. **Reopened 2026-11-10:** plans 136-04 (DEDUP-09) and 136-05 (DEDUP-10) close
  the 6 URLClassLoader sites and the 12 testkit helper declarations plus `MetadataFixtures.kt`'s `classNodeOf`.
- [x] **Phase 137: FIXTURE-01 — ScalaOracle.compile Call-Site Triage** - Classify all 292
  `ScalaOracle.compile(` call sites across 127 files. **Research complete 2026-11-07**: 6 structural
  clusters found, not a simple fits/doesn't-fit split — Cluster 1 (56%, 164 sites/81 files,
  `kettle-compiler-plugin`) has NO existing folder mechanism; Cluster 3 (~27 files, typed-model inputs) is
  confirmed out of scope by a real prior revert (`62282ed0`). User decision 2026-11-07: build new
  infrastructure for Cluster 1 rather than leaving it out of scope.
- [x] **Phase 138: FIXTURE-02a — Build & Prove New Compiler-Plugin-Derive Fixture Infrastructure** - A new
  `ConsumerFixture`-family folder mechanism for Cluster 1's shape (derive a literal inline Kotlin source
  string through the real compiler-plugin pipeline), proven on a pilot batch before the bulk wave commits
  to the design. **Closed 2026-11-10** (6/6 plans, FIXTURE-02a Complete, Scala 3.9.0 single leg):
  PHASE138-GATE PASS (kettle-compiler-plugin 666 -> 683 cases, 517 -> 537 PASS, 149 -> 146 FAIL; kettle-testkit
  diff empty). See 138-GATE-EVIDENCE.md.
- [x] **Phase 139: FIXTURE-02b — Bulk Migration Wave** - Migrate Cluster 1 (via Phase 138's new mechanism)
  and Clusters 2/4 (via the existing `ConsumerFixture`/`TastyDumpFixture` folders) in batches.
- [x] **Phase 140: FIXTURE-02b Closing & Final Re-grep** (done 2026-11-10: 139 live sites, all in the named exception list) - Close out any remaining migration batch, then
  re-grep the whole repo confirming zero `ScalaOracle.compile(` matches outside the disclosed Cluster
  3/5/6 exception lists.
- [x] **Phase 141: COMMENT-02 — Comment-Citation Re-sweep (NEW, split out 2026-11-07; REOPENED 2026-11-10 for residue, plan 141-04)** - Strip comment
  citations outside COMMENT-01's 15 sites across the real measured ~67 files (not the originally-assumed
  "small" scope), excluding the 2 assertion-message string literals the hygiene skill's own rule protects.
  Executed 2026-11-07: 69 files across 141-01/141-02, 1 deferred (live foreign writer); zero unexplained
  residual on 141-03's closing re-grep; phase-wide gate byte-identical on all 6 Gradle-buildable modules.
  Reopened 2026-11-10: the phase audit found residue (deferred `KettleConsumerSampleProject.kt`, 5 evidence-path
  pointers, ~103 plan-ID comment lines in kettle-compiler-plugin tests); plan 141-04 removes it.
- [x] **Phase 142: DEDUP-11 — Repo-Wide Helper Deduplication (NEW, added 2026-11-09)** - Consolidate the
  124 measured groups of byte-identical helper functions (254 redundant copies, mostly test sources) into
  shared helpers, or keep each with a recorded reason.
- [x] **Phase 143: TESTUTIL-02 — Kotest Matchers Instead of assertTrue/assertFalse (NEW, added
  2026-11-09)** - Replace the 3609 measured `assertTrue`/`assertFalse` calls across 370 files with named
  Kotest matchers, with Power Assert covering residual boolean conditions.
- [x] **Phase 144: TESTUTIL-03 — Uniform Null Unwrapping & Preconditions in Tests (NEW, added 2026-11-09)** -
  One convention instead of the mix of `!!`/`requireNotNull`/`check`/`require`/`error`/`?: error` in test code
  (measured 649/198/228/27/310/289 calls); `shouldNotBeNull()`/`shouldBeInstanceOf<T>()` where it fits.
- [ ] **Phase 145: SCALA-NIGHTLY-01 — Scala Test Legs: 3.3 Floor, 3.9 LTS, 3-next, Manual Nightlies (second revision,
  user-decided 2026-11-10)** - Push/PR run the suite on the newest 3.3.x (TASTY floor), 3.9 LTS and 3-next
  (non-blocking); 3.3/3.9/main nightlies only by manual dispatch.
- [x] **Phase 146: TESTFMT-01 — Braces Syntax for Scala Embedded in Test Strings (NEW, LAST by user decision,
  added 2026-11-09)** - Fix IntelliJ-collapsed Scala fixtures and move embedded Scala to `{}` syntax.
- [x] **Phase 147: CI-PAR-01 — Split the Single CI Job into Parallel Jobs (NEW, added 2026-11-10)** - `lint`,
  `build`, a `test-kt` matrix (testKt19..24, one job each), `test-default` and `showcase` run in parallel; a
  `collect-reports` job keeps the `test-reports-scala-<ver>` artifact the Phase 139/140 gate scripts read.
- [ ] **Phase 148: LINT-01 — Real ktlint in CI (NEW, added 2026-11-10)** - A Gradle `ktlintCheck` on the existing
  `.editorconfig`, run by the `lint` job; measure the violation count before changing any source.
- [x] **Phase 149: DEEPREC-01 — Every Recursive Method on DeepRecursiveFunction (NEW, added 2026-11-10)** - Census every
  self-recursive function in Kettle, convert each to `DeepRecursiveFunction` with the `kettle-util` `DeepRecursive.kt`
  helpers, and prove behavior unchanged.
- [x] **Phase 150: TESTUTIL-03 — Remaining JUnit Assertions to Kotest Matchers (NEW, added 2026-11-10)** - Every
  remaining `org.junit.jupiter.api` assertion moves to a Kotest matcher, infix where the matcher is `infix`.
- [ ] **Phase 151 (MOVED to milestone v2.14 by user decision 2026-11-13; not part of the v2.12 close): UNSUP-ZERO-01 — Minimize the UnsupportedConstruct Registry to Zero (NEW, added 2026-11-12)** - Census,
  classify (a)/(b)/(c) and lift every liftable `UnsupportedConstruct` test-first with real-library evidence.

**Grouping rationale:** Thread A (Phases 131-134) mirrors v2.6's own Foundation → sweep-waves → Closing
shape verbatim — Phase 131 locks the candidate list and reuses the harness before any wave starts, the 8
surviving candidates split into two 4-library waves by construct-category diversity (Phase 132: the
reflection/suspend-heavy cluster — Ktor's routing DSL, MockK's reflective proxying, `clikt`'s
delegated-property CLI DSL, `arrow-fx-coroutines`' Arrow+coroutines combination — the highest-defect-finding
picks, proving the template works first; Phase 133: the I/O/structural-DSL cluster — Kotest's matcher DSL,
Okio's buffer/operator surface, SQLDelight's DSL-construction-only surface, `kotlinx-io`'s I/O primitives),
and Phase 134 closes with disclosure + a full 8-library collision check + the one blanket gate reserved for
this thread. Threads B (Phases 135-136, 141) and C (Phases 137-140) are independent of Thread A and of each
other, and are sequenced to run as parallel waves alongside it, matching this project's established
Phase-90/91-style parallel structure.

**Roadmap corrections from research (2026-11-07):** All four independent-thread phases (131, 135, 136, 137)
completed research before planning, and three produced real corrections to this roadmap's original
assumptions, each disclosed rather than silently absorbed:
- **Phase 131**: `jackson-module-kotlin` confirmed a duplicate of v2.6 Phase 90, swapped for `clikt`.
- **Phase 135**: the literal "mirror Phase 125" framing was wrong — `KTypeRef`'s real shape only has 1
  invariant (not 4), and a nested-`Shape` design beats a full sealed-outer-class rewrite on measured risk.
- **Phase 137**: FIXTURE-02's original 3-wave "migrate everything classified (a)" framing undersold the real
  complexity. The 292 sites split into 6 clusters, not a binary fits/doesn't-fit call — 56% of all sites
  (Cluster 1) need brand-new fixture infrastructure, not just migration effort, which the user confirmed
  building (2026-11-07) rather than descoping. Phases 138-140 are rewritten accordingly: 138 builds+proves
  the new mechanism, 139 does the bulk migration, 140 closes. A further FIXTURE-02 wave split within 139 may
  still be needed once its own execution measures the real Cluster-1/2/4 batch sizes — this roadmap does
  not commit to 139 being exactly one phase if that real count implies otherwise.
- **Phase 136**: COMMENT-02 measured at ~67 files (not 15/"small"), too large to bundle with DEDUP-09/10 —
  split out into its own Phase 141. TESTUTIL-01 (a new user-initiated `assertThrows<T>` test helper) folded
  into Phase 136 instead, since it's small and mechanical like DEDUP-09/10.

## Phase Details

### Phase 131: Foundation, Candidate Lock & Harness

**Goal**: The final COMMUNITY2 candidate list is locked — every candidate's correct Maven Central
coordinate confirmed resolvable, any already-covered candidate swapped for a genuinely new one — and v2.6's
shared per-library acceptance template/harness is confirmed reusable verbatim, before any sweep-wave phase
starts.
**Depends on**: Nothing (first phase of the milestone)
**Requirements**: COMMUNITY2-01
**Success Criteria** (what must be TRUE):
  1. The final 8-library list is locked: `io.ktor:ktor-server-core-jvm:3.6.1` (+
     `ktor-server-test-host-jvm:3.6.1` for an in-process smoke test), `io.kotest:kotest-assertions-core-jvm:
     6.2.6`, `io.mockk:mockk-jvm:1.14.11`, `com.squareup.okio:okio-jvm:3.18.2`,
     `app.cash.sqldelight:runtime-jvm:2.4.1`, `io.arrow-kt:arrow-fx-coroutines-jvm:2.3.0`,
     `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2`, `com.github.ajalt.clikt:clikt-jvm:5.1.0` (swapped in
     for `jackson-module-kotlin`, confirmed a duplicate of v2.6 Phase 90's `COMMUNITY-04`). Cross-checked
     against all 11 already-validated libraries with zero accidental overlap. MockK/Kotest's v2.6 "Tier-2/3
     stretch candidate" status (test-scope, weaker consumer-dependency fit) is disclosed in this phase's own
     evidence, not silently promoted.
  2. Each of the 8 candidates' real Maven Central coordinate is confirmed resolvable (done — see RESEARCH.md
     for the live repo1.maven.org verification), with scope decisions recorded for the non-trivial ones:
     SQLDelight DSL-construction-only (hand-written `SqlDriver` stub, no live DB), Kotest narrowed to
     `kotest-assertions-core-jvm` only (not `Spec`-class hierarchies, which are JUnit5-`TestEngine`-
     discovered, not `ConsumerJarOracle`-callable), MockK's smoke-test entry point set to `MockKDsl`'s
     non-reified fallback methods (`internalMockk`/`internalEvery`/`internalVerify`, mirroring the
     `koin-core` reified-boundary precedent).
  3. v2.6's shared acceptance template (floor assertions, construct-category scaling rule, 4-way failure
     taxonomy: derivation crash / skip-at-call-site / compiles-but-throws-at-runtime / transitive-dependency
     failure) is confirmed reused verbatim from the archived
     `.planning/milestones/v2.6-phases/89-foundation-candidate-lock-harness/89-ACCEPTANCE-TEMPLATE.md`
     (note: NOT the old `.planning/phases/89-.../` path — that milestone is archived).
  4. The Maven Central 429 mitigation (combined invocation + concurrency group + per-leg stagger) is
     confirmed reused verbatim; the harness mechanics themselves have moved since v2.6 — a `buildSrc` dedup
     pass collapsed the old 4-line resolvable-configuration block into a one-line `Project.resolvableProbe(
     name: String)` helper (`buildSrc/src/main/kotlin/KettleGradleHelpers.kt:62-65`) — use that helper, not
     the old 4-line block.
  5. v2.6's Rule-1/Rule-3 scope override (any real engine gap found while sweeping is disclosed, never fixed
     inline) is AUTHORED FRESH for v2.12 (not merely cited — only a one-line mention survives in
     REQUIREMENTS.md's Out of Scope table) and confirmed in place before Phase 132's plans are drafted.
**Plans**: 2 plans
- [x] 131-01-PLAN.md — probes + resolution spike (9 kept resolvableProbe configurations, 131-RESOLUTION-EVIDENCE.md)
- [x] 131-02-PLAN.md — acceptance template, v2.12 scope override, phase close

### Phase 132: Sweep Wave 1 — Reflection & Suspend-Heavy Cluster

**Goal**: Ktor, MockK, `clikt`, and `arrow-fx-coroutines` each derive through the real production pipeline
and get a real, value-asserted JVM smoke test on both Scala 3 matrix legs, or an honest Partial/Blocked
disclosure per the 4-way failure taxonomy.
**Depends on**: Phase 131 (needs the locked candidate list, template, and harness)
**Requirements**: COMMUNITY2-02, COMMUNITY2-04, COMMUNITY2-06, COMMUNITY2-08
**Scope note**: per this milestone's restated Rule-1/Rule-3 override, any real engine gap found while
deriving/smoke-testing any of this wave's four libraries is disclosed as a Known gap in
`docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT in scope to fix inline.
**Success Criteria** (what must be TRUE):
  1. Ktor's routing DSL (`ktor-server-core-jvm:3.6.1`) derives via the real `DerivedJarAssembler` and a
     real, value-asserted in-process smoke test (via `ktor-server-test-host-jvm`, avoiding a live socket
     bind) passes against the real published jar on both Scala 3 matrix legs, or is disclosed
     Partial/Blocked.
  2. MockK's reflective proxying/mocking DSL derives and passes the same real smoke-test bar via
     `MockKDsl`'s non-reified fallback entry points (`internalMockk`/`internalEvery`/`internalVerify`), or
     is disclosed the same way.
  3. `clikt-jvm:5.1.0`'s delegated-property CLI DSL derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  4. `arrow-fx-coroutines-jvm:2.3.0`'s Arrow+coroutines combination surface derives and passes the same
     real smoke-test bar, or is disclosed the same way. (Pulls `arrow-core-jvm:2.3.0`, newer than the
     `2.2.3` already validated at v2.5 — classpath-only coverage, not a new library on its own.)
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: 5 plans
Plans:
- [x] 132-01-PLAN.md — sweep Ktor's routing DSL via a new `ktorGlueFixture` source set + in-process smoke test
- [x] 132-02-PLAN.md — sweep MockK's non-reified `MockKDsl.internal*` construct/stub/verify DSL
- [x] 132-03-PLAN.md — sweep clikt's `CliktCommand`/`argument()`/`option()` delegated-property CLI DSL
- [x] 132-04-PLAN.md — sweep arrow-fx-coroutines' `ExitCase`/`parZip`/`CountDownLatch` suspend surface
- [x] 132-05-PLAN.md — closing: cross-library collision check, gate evidence, FEATURE_PARITY disclosures, REQUIREMENTS/ROADMAP/STATE bookkeeping

### Phase 133: Sweep Wave 2 — I/O & Structural-DSL Cluster

**Goal**: Kotest, Okio, SQLDelight, and `kotlinx-io` each derive and get a real smoke test on both Scala 3
matrix legs, or an honest disclosure per the 4-way failure taxonomy.
**Depends on**: Phase 131 (needs the locked candidate list, template, and harness); independent of Phase 132
**Requirements**: COMMUNITY2-03, COMMUNITY2-05, COMMUNITY2-07, COMMUNITY2-09
**Scope note**: per this milestone's restated Rule-1/Rule-3 override, any real engine gap found while
deriving/smoke-testing any of this wave's four libraries is disclosed as a Known gap in
`docs/FEATURE_PARITY.md` and this phase's own closing evidence — it is NOT in scope to fix inline.
**Success Criteria** (what must be TRUE):
  1. Kotest's matcher DSL (`kotest-assertions-core-jvm:6.2.6` ONLY — not `Spec`-class hierarchies, which
     are JUnit5-`TestEngine`-discovered, not `ConsumerJarOracle`-callable) derives via the real
     `DerivedJarAssembler` and a real, value-asserted JVM smoke test passes on both Scala 3 matrix legs, or
     is disclosed Partial/Blocked.
  2. Okio's buffer/operator-overload surface derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  3. SQLDelight's `runtime-jvm` DSL-construction-only surface (a hand-written `SqlDriver` stub, no live DB,
     no generated-code Gradle plugin invocation) derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  4. `kotlinx-io-core-jvm`'s I/O primitive surface derives and passes the same real smoke-test bar, or is
     disclosed the same way.
  5. A cross-library integration/collision check across this wave's four derived jars confirms zero
     package-namespace collision, or finds and discloses one.
**Plans**: 5 plans
Plans:
- [x] 133-01-PLAN.md — sweep kotest-assertions-core-jvm's non-reified matcher DSL, confirm the reified no-arg boundary
- [x] 133-02-PLAN.md — sweep okio-jvm's buffer/byte-string construction DSL and generic use extension
- [x] 133-03-PLAN.md — sweep sqldelight runtime-jvm's EnumColumnAdapter/QueryResult.Value floor and the SqlDriver/SqlCursor/Query interface-stub direction
- [x] 133-04-PLAN.md — sweep kotlinx-io-core-jvm's Buffer/operator-overload/Utf8Kt surface
- [x] 133-05-PLAN.md — closing: cross-library collision check, gate evidence, FEATURE_PARITY disclosures, REQUIREMENTS/ROADMAP/STATE bookkeeping

### Phase 134: Closing — Disclosure, Full Collision Check & Blanket Gate

**Goal**: Every per-library finding from both sweep waves lands in `docs/FEATURE_PARITY.md` as a Known gap,
a full cross-sweep collision check runs across all 8 derived libraries together, and the one blanket gate
reserved for this thread confirms zero regression.
**Depends on**: Phases 132, 133 (needs both waves' findings)
**Requirements**: COMMUNITY2-10
**Success Criteria** (what must be TRUE):
  1. Every skip, Partial, or Blocked outcome from COMMUNITY2-02 through COMMUNITY2-09 is disclosed in
     `docs/FEATURE_PARITY.md` as a Known gap row — none fixed inline, per the restated scope override.
  2. A dedicated cross-library integration/collision check spanning all 8 of this milestone's derived
     libraries together (not just within a single wave) confirms zero package-namespace collision, or finds
     and discloses one.
  3. One full blanket-gate run, reserved for this phase only, confirms zero regression across Thread A's
     whole diff.
  4. Zero Kettle engine fix exists anywhere in Thread A's diff for any gap found during Phases 132-133 —
     every finding is disclosure-only, confirmed by inspection of this thread's own commit range.

  **Correction note (2026-11-10, Phase 134 close):** the Success Criteria above are verdicts on a single Scala
  leg (3.9.0); no "both Scala 3 matrix legs" claim is made (a nightly leg is Phase 145). Criterion 3 was met as
  a before/after blanket gate against a frozen baseline (`664e2eea`; zero new failures), not as an all-green
  build: 170 baseline failures exist at base and 204 at head, all attributed. Criterion 4 was proven with a
  path-keyed commit set (69 Thread A commits), because Thread B/C sweep commits `b2c754a6`, `c20e4708`,
  `c3bfa24b` interleave and also touch four non-test files; they are listed as not attributed to this phase.
**Plans**: 4 plans
Plans:
- [x] 134-01-PLAN.md — complete the FEATURE_PARITY.md Known-gaps disclosure (coverage-matrix gaps, dangling cross-references, clikt count) with grep re-confirmation
- [x] 134-02-PLAN.md — add the 8-library Community2AllEightCollisionTest and make the kotlinx-io mapperUnsupported gate non-vacuous
- [x] 134-03-PLAN.md — freeze the 10-failure baseline, run the one blanket gate at final HEAD, attribute every failure
- [x] 134-04-PLAN.md — closing: path-keyed zero-engine-fix proof, GATE-EVIDENCE + ranked gap pool, VALIDATION, hand-closed bookkeeping

### Phase 135: KTypeRef Sealed-Hierarchy Remodel

**Goal**: `KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`) is
remodeled from its current nullable-field tagged-union shape into a sealed hierarchy of mutually exclusive
variants, matching the pattern INVARIANT-01 already validated on the larger `Scala3TypeRef`, with zero
behavior change.
**Depends on**: Nothing (independent of Thread A and Thread C)
**Requirements**: INVARIANT-06
**Success Criteria** (what must be TRUE):
  1. `KTypeRef`'s real field shape and call-site count are re-measured fresh at kickoff rather than trusted
     from v2.11's description of `Scala3TypeRef`'s own (now-resolved) shape — the two types are not assumed
     identical. **Research complete 2026-11-07**: 11 constructor fields, only ONE `require()`
     (`isTypeParameterRef == (packageName == null)`), not four; `isNullable`/`typeArguments` are genuinely
     shared across both shapes, not variant-owned (confirmed by live call sites, e.g.
     `FBoundedMethodTypeParamNarrowingTest.kt:157`).
  2. `KTypeRef` adopts the research's recommended design: stays a single `data class`, with only the one
     real invariant moved into a nested `sealed interface Shape` (`Named(packageName)` / `data object
     TypeParam`), `packageName`/`isTypeParameterRef` becoming computed properties over `shape`. This is a
     deliberate divergence from literally mirroring Phase 125's full sealed-outer-class shape — Phase 125's
     own `.copy()` blast radius was 1 field/5 sites/2 modules, while `KTypeRef`'s is 6 fields/19 sites/3
     modules (8 in MAIN source, in `kettle-compiler-plugin`/`kettle-metadata-frontend`/`kettle-mapper`,
     neither touched by Phase 125) — a literal mirror would force 6 new `withX` helpers instead of 1. The
     flat 11-arg construction shape survives as a companion `operator fun invoke` bridge for existing call
     sites. *(Corrected 2026-11-07: the fresh count from census item b is 19 non-invariant `.copy()` sites
     across 6 fields, 8 of them in MAIN source across 3 modules — including `MetadataMemberExtractor.kt`,
     which the research did not list — not the "17 sites/6 in MAIN source" this criterion originally named.
     Confirmed Done 2026-11-08: shipped exactly as described, companion `operator fun invoke` verbatim.)*
  3. Every call site that pattern-matched or null-checked the old flat shape is migrated to exhaustive
     variant matching or smart-cast access over `shape`; a grep for the old nullable-field access pattern
     outside the type's own definition returns zero matches. The 19 non-invariant `.copy()` sites across 3
     modules are NOT touched — they keep compiling unchanged against the flat shape. *(Corrected 2026-11-07:
     the old-nullable-field-access grep is scoped to `src/main` only; 2 test-side KTypeRef
     `packageName` null-checks live in foreign-dirty files (`KotlinDeclsTest.kt`,
     `PermittedSubclassesExtractionTest.kt`) and are deferred, not migrated — see deferred-items.md (b).
     Confirmed Done 2026-11-08: `SealedHierarchySynthesis.kt`'s one main-source null-check migrated to an
     exhaustive `when (shape)`; zero other KTypeRef-receiver main-source null-checks exist; all 19
     `.copy()` sites proven byte-identical PHASE_BASE vs PHASE_HEAD.)*
  4. A real before/after test re-run for `kettle-model` AND both of `KTypeRef`'s two independent real
     producers — `IrModuleExtractor.kt` (kettle-compiler-plugin, Kotlin IR path) and
     `MetadataClassExtractor.kt`/`MetadataTypeMapperImpl.kt` (kettle-metadata-frontend, `.kotlin_metadata`
     path) — produces identical pass/fail/skip counts to the pre-change baseline. (Unlike `Scala3TypeRef`'s
     single producer in kettle-mapper, `KTypeRef` has two, each needing its own full re-run, not
     compile-only.) *(Corrected 2026-11-07: the gate covers the full 10-module `GATE_MODULES` closure
     derived from the real `build.gradle.kts` dependency graph, not only the 3 modules this criterion
     names. Confirmed Done 2026-11-08: PHASE_BASE `025f811e` vs PHASE_HEAD `3095dee6`, all 10 modules
     byte-identical per testcase apart from the 3 allowed new Shape tests in `kettle-model`, both producers
     explicitly called out; derived kotlin-stdlib/kotlinx-coroutines jars identical in names and CRC32s;
     `w:` counts unchanged for `kettle-model`/`kettle-mapper`. See 135-GATE-EVIDENCE.md.)*
**Plans**: 4 plans
- [x] 135-01-PLAN.md — census, gate closure, flat-shape pins
- [x] 135-02-PLAN.md — pre-remodel per-testcase baseline
- [x] 135-03-PLAN.md — nested Shape remodel + jvmInternalName migration
- [x] 135-04-PLAN.md — before/after gate, close INVARIANT-06

### Phase 136: v2.11 Residual Mechanical Cleanup & assertThrows Test Util

**Goal**: The two remaining small, independent v2.11 tech-debt residuals — the deferred `URLClassLoader`
sites and the duplicated `classNodeOf`/`metadataAnnotation()` helpers — are closed with zero behavior
change, and a new user-initiated `assertThrows<T>` test helper is added via `kettle-util`'s first
`java-test-fixtures` source set. (COMMENT-02 was split out to its own Phase 141 given its real ~67-file
scope — see Phase 141.)
**Depends on**: Nothing (independent of Phase 135). **Research complete 2026-11-07**: DEDUP-09 is NOT
blocked by the migration the requirement text names (that landed at `f06e4903`/`9f3fe0e7`+); the 6 target
sites are themselves clean in `git status`. A separate, orthogonal, currently-dirty idiom-cleanup pass
touches sibling files in the same package but doesn't rename anything these sites depend on — re-check
`git status --short` immediately before editing anyway, per `shared-worktree-foreign-dirty-files`.
**Requirements**: DEDUP-09, DEDUP-10, TESTUTIL-01
**Success Criteria** (what must be TRUE):
  1. The 6 remaining `URLClassLoader(` construction sites across the 3 cited test files
     (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) are routed
     through kettle-util's `urlClassLoaderOf` factory; grep for raw `URLClassLoader(` construction in those
     files outside `urlClassLoaderOf`'s own definition returns zero matches.
  2. The real, re-measured duplicates are consolidated: 6 duplicate `classNodeOf` definitions (already
     public on `MetadataReader`, just delete the dupes and route through it) and 5 duplicate
     `metadataAnnotation()` definitions (widen from `private` to public on `MetadataReader.kt`, mirroring
     DEDUP-01's `METADATA_DESC` move), across `kettle-testkit` (5 files) + `kettle-consumer` (1 file,
     `classNodeOf` only). The related `reconstructMetadataAnnotation()` duplicate (5 identical copies, same
     5 files, found alongside but not literally named by DEDUP-10) is folded in as a disclosed scope
     extension, named explicitly in this phase's SUMMARY, not silently merged.
  3. A new `assertThrows<T : Throwable>(noinline executable: () -> Any): T` helper (matching JUnit5's own
     `assertThrows` contract — fails if nothing/the wrong type is thrown — but relaxing the lambda's return
     type to `Any`, discarding it via `val _ = executable()`, annotated `@IgnorableReturnValue` to satisfy
     this repo's `-Xreturn-value-checker=full`) is added to a NEW `java-test-fixtures` source set on
     `kettle-util` (confirmed via grep: this repo's first use of that Gradle plugin). Consumed via
     `testImplementation(testFixtures(project(":kettle-util")))` from at least `kettle-consumer`'s test
     sources (which cannot depend on `kettle-testkit` per that module's own build-file comment).
  4. A real before/after test re-run for every touched module produces identical pass/fail/skip counts to
     the pre-change baseline.
**Plans**: 4 plans (136-01 withdrawn; 136-04, 136-05 added 2026-11-10)
- [—] 136-01-PLAN.md — WITHDRAWN: all 6 DEDUP-09 sites sit in live-writer files (ModuleFacadeRuntimeBackingTest.kt, RuntimeBackingPassTest.kt, ClassFileEditorTest.kt); deferred, see deferred-items.md
- [x] 136-02-PLAN.md — DEDUP-10: widen metadataAnnotation/toKotlinMetadata, delete the clean dupes in PerUnitEmissionRobustnessTest.kt + ActualTypeAliasFixtureHygieneTest.kt (4 live-writer testkit files deferred); records PHASE_BASE
- [x] 136-03-PLAN.md — TESTUTIL-01 test-fixtures assertThrows (TDD) + phase-wide parity gate + closing bookkeeping
- [ ] 136-04-PLAN.md — reopened 2026-11-10, DEDUP-09: route the 6 `URLClassLoader(` sites in kettle-tasty-emitter tests (ClassFileEditorTest, ModuleFacadeRuntimeBackingTest, RuntimeBackingPassTest) through `urlClassLoaderOf`; must land before Phase 142's closing scan
- [ ] 136-05-PLAN.md — reopened 2026-11-10, DEDUP-10: delete the 12 private `classNodeOf`/`metadataAnnotation()`/`reconstructMetadataAnnotation()` declarations in 4 kettle-testkit consumer tests, reduce `MetadataFixtures.classNodeOf` to a delegate, close DEDUP-09/10 bookkeeping; must land before Phase 142's closing scan
**Status**: Executed 2026-11-07, REOPENED 2026-11-10 (plans 136-04/136-05 for the orphaned DEDUP-09/DEDUP-10 sites) — TESTUTIL-01 complete; DEDUP-09/DEDUP-10 PARTIAL (7 deferred files with live foreign writers: 3 for DEDUP-09, 4 for DEDUP-10; 136-01 withdrawn; see deferred-items.md)

### Phase 137: FIXTURE-01 — ScalaOracle.compile Call-Site Triage

**Goal**: Every one of the 292 `ScalaOracle.compile(` call sites across 127 files is classified, with zero
site left unclassified, producing the real scope FIXTURE-02a/02b will be sized from.
**Depends on**: Nothing (independent of Threads A and B)
**Requirements**: FIXTURE-01
**Research complete 2026-11-07** — re-confirmed 292/127 exactly; found 6 structural clusters, not a
fits/doesn't-fit binary. Full detail in `137-RESEARCH.md`; this phase's own execution still needs to
produce the exhaustive per-file enumeration (research gave the methodology + worked samples, not every one
of 127 files individually).
**Success Criteria** (what must be TRUE):
  1. Every one of the 292 call sites is triaged into exactly one of 6 clusters: (1) inline Kotlin derived
     live through the compiler-plugin pipeline — no existing folder mechanism (research measured ~164
     sites/81 files, mostly `kettle-compiler-plugin`); (2) a smaller set already resolvable with care
     (exact count TBD by this phase's full enumeration); (3) hand-built typed `Scala3ClassDef`/
     `Scala3SourceUnit` model objects — OUT OF SCOPE, confirmed by the `62282ed0` revert precedent
     (research measured ~27 of 36 `kettle-tasty-emitter` files); (4) plain-Scala-only ground-truth tests —
     fits the EXISTING `TastyDumpFixture`/`ScalaExecFixture` mechanism already; (5) the fixture-runner
     plumbing's own call sites — excluded, these ARE the mechanism; (6) one dead historical evidence file —
     excluded.
  2. The triage is written down as a document with per-file counts for each of the 6 clusters, zero sites
     left unclassified, verified by arithmetic (row count = 127, summed call-site count = 292).
  3. The real per-cluster counts — especially Cluster 1's size, which determines how much new fixture
     infrastructure Phase 138 actually needs to support — are stated explicitly, correcting Phase 138's own
     scope if the real number implies a different design than assumed.

This phase's own execution measured 2026-11-07 the real per-cluster counts, per SC1 (137-TRIAGE.md):
C1=79 files/156 file-primary sites/154 site-level sites, C2=12 files/27 sites (29 site-level) — redefined
as the HAND-RESOLVED RESIDUE (every file not in C1/C3/C4/C5/C6, no default verdict, each hand-read to its
own (a)/(b)/(c) verdict), C3=24 files/91 sites, C4=8 files/11 sites, C5=3 files/4 sites, C6=1 file/3 sites
(verdict totals a=88f/168s, b=35f/117s, c=4f/7s). See 137-TRIAGE.md's Premise Corrections for the full
dated text.
**Plans**: 3/3 plans complete
- [x] 137-01-PLAN.md — Freeze the call-site snapshot; ordered-rule classifier, hand-read queue, RED completeness checker. **Result:** 127 files/292 sites snapshot frozen at `025f811e`; draft classifier + RED checker committed (`87fcec5b`/`50ecfdbe`/`385b5913`).
- [x] 137-02-PLAN.md — Hand-read every queued file; render the exhaustive per-file 137-TRIAGE.md; checker GREEN. **Result:** 37 queued files hand-read; exhaustive 127-file/292-site triage rendered, checker GREEN (`98bc750b`/`33b45617`/`e788e3a4`/`22768246`).
- [x] 137-03-PLAN.md — Closing gate + zero-src scope guard; tick FIXTURE-01; dated premise corrections (Cluster 2, Phase 138 scope). **Result:** gate independently re-verified (TRIAGE COMPLETE), zero source/test edits confirmed, FIXTURE-01 ticked Complete, dated corrections applied.
**Status**: Phase 137 fully closed 2026-11-07 — FIXTURE-01 Complete. See 137-TRIAGE.md, 137-01/02/03-SUMMARY.md for full detail.

### Phase 138: FIXTURE-02a — Build & Prove New Compiler-Plugin-Derive Fixture Infrastructure

**Goal**: A new `ConsumerFixture`-family folder mechanism exists and is proven for Cluster 1's shape —
deriving a literal inline Kotlin source string through the real compiler-plugin pipeline (not a pre-built
Gradle jar, which is all the existing `ConsumerFixture`'s `library=` key resolves) — with the same
`setup.properties` + real-source + `expected.check` contract the existing families use, before the bulk
migration wave (Phase 139) commits to the design.
**User decision (2026-11-07):** build this new infrastructure rather than leaving Cluster 1 (56% of all
292 sites) out of scope — the single biggest investment in Thread C.
**Depends on**: Phase 137 (needs the real Cluster 1 count and sample call shapes to design against)
**Requirements**: FIXTURE-02a
**Success Criteria** (what must be TRUE):
  1. A new fixture folder family (e.g. `PluginDeriveFixture`) is designed and implemented, reusing the
     `setup.properties`/`expected.check` contract conventions from `ConsumerFixture`/`TastyDumpFixture`
     where they fit, diverging only where Cluster 1's shape genuinely requires it (deriving from a literal
     `.kt` source string via the real compiler-plugin pipeline, not resolving a pre-built jar property).
  2. The new mechanism is proven on a pilot batch of real Cluster 1 sites (not all 164 — enough to validate
     the design handles the real shape variety found in Phase 137's samples) before Phase 139 commits to
     migrating the rest with it.

     Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md), per SC2: the assumed "~164 sites/81 files" is now
     measured exactly: 79 files / 156 file-primary sites / 154 site-level sites. The 2-file/8-10-site delta
     is fully explained by one file (`ValueClassMemberBridgeAcceptanceTest.kt`) whose majority shape is a
     metadata-path Duration-slice derivation, not the IR-plugin-derive shape — no other file moved out of
     Cluster 1. Also corrected: the new fixture family needs two modes from the first pilot, not one added
     later — `new-plugin-derive` (the real compiler-plugin pipeline) and
     `new-plugin-derive(derived-jar-mode)` (a plain fixture jar run through the production
     `DerivedJarAssembler`, the consumer-side/plain-jar path). 4 real files
     (`InterfaceDelegationMetadataPathAcceptanceTest.kt`, `JvmStaticObjectMemberAcceptanceTest.kt`,
     `KReflectTypeAcceptanceTest.kt`, `NothingErasureAcceptanceTest.kt`) depend on the second mode.
  3. The pilot batch's original `@Test`s are deleted only once their folder fixtures are green, committed
     with a real validation count.
  4. A real before/after test re-run for every touched module (at minimum `kettle-compiler-plugin`,
     `kettle-testkit`) produces identical pass/fail/skip counts to the pre-change baseline, aside from the
     intentionally-migrated tests' new location.
  **Correction note (2026-11-10, Phase 138 close):** the pilot measured 42 migrated `@Test` methods becoming 48
  fixture folders (ActualDeclarationKind 6, DataClassUnapply 2, JvmStatic 2, ConstructorDefault 12, ArrowEither 5,
  ValueClass 21) plus one runtime-error proof folder, not the "~20 sites" research cited. Exclusions beyond the 3
  in 138-RESEARCH.md: 4 DataClassUnapply compile-success-only methods and 2 ArrowEither runtime-conditional
  methods. Modes proven by committed fixtures: `new-plugin-derive`, `new-plugin-derive(derived-jar-mode)`,
  `expect=compile-error`, `expect=runtime-error`, blank `scalaOptions=`, emit-time check keys. `expect=crash` is
  implemented but unproven (no real scalac internal-assertion test exists to migrate). SC4 is met as a
  before/after gate on a single Scala leg, not as an all-green build: the 146 remaining plugin failures and 10
  testkit failures are the frozen pre-existing baseline.
**Plans**: 6/6 plans complete
Plans:
- [x] 138-01-PLAN.md — Build PluginDeriveFixture.kt/PluginDeriveFixtureFactoryTest.kt/README.md (both derive modes, all 4 Expect outcomes), capture the BEFORE baseline, migrate ActualDeclarationKindAcceptanceTest.kt (6 sites). **Result:** `66c3adf1` baseline, `3d321804` infra + 6 folders.
- [x] 138-02-PLAN.md — Migrate DataClassUnapplyAcceptanceTest.kt (2 genuine compile-error sites; its other 4 compile-success-only methods excluded) and JvmStaticObjectMemberAcceptanceTest.kt (2 sites, proves derived-jar-mode). **Result:** `db37d83b`, `4d561b99`; 10 folders cumulative.
- [x] 138-03-PLAN.md — Migrate ConstructorDefaultAcceptanceTest.kt (12 folders from 8 methods) and ArrowEitherAcceptanceTest.kt (5 folders, arrowCore=true). **Result:** `132b2a86`, `e2863208`; 27 folders cumulative.
- [x] 138-04-PLAN.md — Migrate ValueClassAcceptanceTest.kt (21 folders from 20 methods) — the pilot's scale proof. **Result:** `e86bcddb`, `fba35847`; 48 folders cumulative.
- [x] 138-05-PLAN.md — Closing: real AFTER baseline + before/after diff gate (SC4), runtime-error fixture, tick FIXTURE-02a. **Result:** `c4cd5080` runtime-error fixture; PHASE138-GATE PASS, zero unexplained diff lines.
- [x] 138-06-PLAN.md — Gap closure: opt-in emit-time checks (emitChecks, runtimeBackingSkipScope, noWarningsMentioning, expectClassWithoutTasty, expected.warnings) backfilled on 38 fixtures. **Result:** `b5456afe`, `0e2f8d41`, `3136de1f`; 10 runner tests.

### Phase 139: FIXTURE-02b — Bulk Migration Wave

**Goal**: The remaining Cluster 1 sites are migrated using Phase 138's proven new mechanism, and Cluster
2/4 sites are migrated into the existing `ConsumerFixture`/`TastyDumpFixture` folders, in batches.
*Note: this phase's own real batch count/split may need adjustment once its execution measures the real
remaining-site count after Phase 138's pilot — this roadmap does not commit to exactly one phase here if
that count implies otherwise (same "measure, don't invent" discipline as the rest of this milestone).*
**Depends on**: Phase 138 (needs the proven new mechanism for Cluster 1); sequential with Phase 140, not
parallel, to avoid two batches colliding on the same source files mid-migration
**Requirements**: FIXTURE-02b (partial — may close across this phase and Phase 140 together)
**Success Criteria** (what must be TRUE):
  1. Every remaining Cluster 1 site (after Phase 138's pilot) is migrated via the new mechanism; every
     Cluster 2/4 site is migrated via the existing folder families.
  2. Each batch is committed with its own validation count (e.g. "N/N passed"), and no original `@Test` is
     deleted while its folder fixture is red or unverified.
  3. A cumulative re-grep after this phase confirms the running total of migrated sites matches Phase 137's
     real triage count so far, with any drift disclosed rather than silently absorbed.

Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): the allowed exception list for the final re-grep is Cluster 3 + every b-verdict file named in 137-TRIAGE.md (35 files / 117 sites, listed there) + Cluster 5 + Cluster 6, not only C3/C5/C6. Cluster 2 files with an a-verdict whose target is a new mode (for example derived-jar-mode) use FIXTURE-02a's new family, not an existing folder family.
Split corrected 2026-11-10 by Phase 139 planning (139-RESEARCH.md, re-measured at HEAD 46b65c25: 123 files / 266 sites; 84 a-verdict files / 141 sites remain, ~360-420 fixtures): Phase 139 = one runner-capabilities plan (compile-success, kotlincArgs/jvmTarget, classpath tokens, emitted-file and bounded-warning checks) + six migration plans over 45 test classes (~214 fixtures) + the phase gate; it does not close FIXTURE-02b. The remaining ~39 classes (extensions, properties/value classes, Arrow/interop/derived-jar, suspend, C4) belong to Phase 140.
**Plans**: 8 plans
- [x] 139-01-PLAN.md -- runner capabilities (R1-R6) with runner tests and the BEFORE baseline (wave 1)
- [x] 139-02-PLAN.md -- defaults / named args / applied-parent migration (wave 2)
- [x] 139-03-PLAN.md -- copy / companion / kmp / callable-ref / abstract-member defaults migration (wave 2)
- [x] 139-04-PLAN.md -- data class / enum migration (wave 2)
- [x] 139-05-PLAN.md -- sealed hierarchy migration (wave 3)
- [x] 139-06-PLAN.md -- generics migration (wave 3)
- [x] 139-07-PLAN.md -- functions / types migration (wave 3)
- [x] 139-08-PLAN.md -- phase gate: full-suite case parity, re-grep reconciliation, Phase 140 hand-off (wave 4)

### Phase 140: FIXTURE-02b Closing & Final Re-grep

**Goal**: Any remaining migration batch is closed out, FIXTURE-02b is confirmed complete, and a final
repo-wide re-grep confirms FIXTURE-03's zero-residual bar.
**Depends on**: Phase 139 (final wave, after all prior batches have landed)
**Requirements**: FIXTURE-02b (closing, if not already closed by Phase 139), FIXTURE-03
**Success Criteria** (what must be TRUE):
  1. Every Cluster 1/2/4 site from Phase 137's triage document has a corresponding folder fixture, with
     zero silently dropped — confirmed complete across Phases 138-140 together.
  2. A final repo-wide re-grep for `ScalaOracle.compile(` shows zero matches outside the Cluster 3
     (typed-model, out of scope), Cluster 5 (fixture-runner plumbing's own call sites), and Cluster 6 (dead
     file) exception lists — each named explicitly (file + reason), not left as a silent residual.

Corrected 2026-11-07 by Phase 137 (137-TRIAGE.md): the allowed exception list for the final re-grep is Cluster 3 + every b-verdict file named in 137-TRIAGE.md (35 files / 117 sites, listed there) + Cluster 5 + Cluster 6, not only C3/C5/C6. Cluster 2 files with an a-verdict whose target is a new mode (for example derived-jar-mode) use FIXTURE-02a's new family, not an existing folder family.
Split corrected 2026-11-10 by Phase 139 planning (139-RESEARCH.md): Phase 140 is not only a closing batch. It carries the remaining ~39 plugin test classes (~160 fixtures: extensions/operators, properties/value classes incl. the ValueClassMemberBridge pure-IR site, Arrow/KReflect/derived-jar, suspend A/B), the migratable Cluster 4 files (ArrowShapeGroundTruth, AuxConstructorGroundTruth) and the closing gate with the FIXTURE-03 re-grep. The exception list grows with the named residue found by Phase 139/140 (consumer-output or determinism assertions that need a compile site; the six oracle-comparison Cluster 4 files proposed for b) and with Cluster 5's new fixture/PluginDeriveFixture.kt; 140's closing plan amends the REQUIREMENTS wording accordingly. Plans are written when Phase 140 is planned.
**Plans**: 10 plans (planned 2026-11-10 at HEAD 62133f95: 32 plugin classes / 51 sites + 2 emitter C4 classes / 3 sites; the earlier "~39 classes" estimate predates the 139-05/06/07 landings)
- [x] 140-01-PLAN.md -- Extension, ExtensionAmbiguity, ExtensionRuntimeRoundTrip, ContextParameter migration (wave 1) -- done: 26 rows, 22 folders, 21 Kotlin cases removed
- [x] 140-02-PLAN.md -- OperatorOverload, DelegatedProperty, MutableProperty, InterfaceDelegation migration (wave 1) -- done: 21 rows, 22 folders, 21 removed
- [x] 140-03-PLAN.md -- PropertyAndAccessorRuntimeBacking, NestedPlainClassProperty, UnsignedArithmetic, UnsignedPrimitive migration (wave 1) -- done: 12 rows, 11 folders, 11 removed
- [x] 140-04-PLAN.md -- value-class family incl. ValueClassMemberBridge's pure-IR site (wave 2) -- done: 35 rows, 13 folders, 13 removed
- [x] 140-05-PLAN.md -- Arrow Either/ExtensionFunction/Ior/Option migration, arrowCore (wave 2) -- done: 21 rows, 17 folders, 16 removed
- [x] 140-06-PLAN.md -- KReflectRichSurface, KReflectType, NothingErasure, InterfaceDelegationMetadataPath (derived-jar mode) migration (wave 2) -- done: 21 rows, 19 folders, 17 removed
- [x] 140-07-PLAN.md -- suspend A: SuspendClassMember, SuspendAbiConstruction, SuspendMilestone (wave 3) -- done: 32 rows, 32 folders, 29 removed
- [x] 140-08-PLAN.md -- suspend B: SuspendExtension, SuspendOverload, SuspendResult, RuntimeContractGroundTruth (wave 3) -- done: 29 rows, 20 folders, 17 removed
- [x] 140-09-PLAN.md -- kettle-tasty-emitter C4: ArrowShapeGroundTruth, AuxConstructorGroundTruth to tasty dump fixtures, emitter baseline (wave 3) -- done: 3 rows, 4 emitter fixtures, 2 removed
- [x] 140-10-PLAN.md -- closing gate: full-suite parity, FIXTURE-03 re-grep, exception-list amendment in REQUIREMENTS, ticks (wave 4) -- done: CI gate 42853684303: plugin 732->746, emitter 746->748 PASS; FIXTURE-03 OK, 139 sites all in exception list

### Phase 141: COMMENT-02 — Comment-Citation Re-sweep

**Goal**: Comment-citation residuals outside v2.11 COMMENT-01's 15 cited sites are stripped per
`kettle-code-comment-hygiene`, across the real measured scope.
**Split out 2026-11-07** from the original Phase 136 bundling — research found this is far bigger than
"small" (~103 genuine comment/KDoc requirement-ID citations across 67 files, not 15), warranting its own
dedicated phase rather than a quick third item alongside DEDUP-09/10.
**Depends on**: Nothing (independent of every other v2.12 phase)
**Requirements**: COMMENT-02
**Success Criteria** (what must be TRUE):
  1. All ~103 real citations across ~67 files (re-confirmed fresh at execution time, not trusted from this
     research estimate) are classified per `kettle-code-comment-hygiene`'s own rules: real comments/KDoc
     get the citation stripped (keeping only the non-obvious "why"); string literals (assertion messages,
     etc.) are left untouched, since that skill's rule 4 treats them as code, not comments.
  2. Of `ConsumerJarProofTest.kt`'s cited "3 former 3.3.8 strings" (lines 259/287/316), only line 287 (the
     real comment) is edited — lines 259 and 316 are assertion-message string literals and are explicitly
     left alone, per the research's own correction.
  3. A fresh repo-wide re-grep for the residual shapes (evidence-file basenames, `[TAG-NN]` log tags,
     requirement-ID citations in KDoc/assertion messages, evidence-path pointers) outside the protected
     string-literal set and outside COMMENT-01's original 15 sites returns zero matches.
  4. A real before/after test re-run for every touched module produces identical pass/fail/skip counts
     (comment-only edits).
**Plans**: 4 plans
- [x] 141-01-PLAN.md — kettle-compiler-plugin comment-citation sweep (35 files, 133 diff lines)
- [x] 141-02-PLAN.md — remaining 7 modules' comment-citation sweep (34 files committed, 1 deferred:
  `KettleConsumerSampleProject.kt`, live foreign writer)
- [x] 141-03-PLAN.md — closing re-grep (211 hits, zero unexplained residual), phase-wide before/after
  parity gate, and closing bookkeeping
- [ ] 141-04-PLAN.md — reopened 2026-11-10: strip the deferred `KettleConsumerSampleProject.kt` citations and the 5
  evidence-path pointers; measured census and strip of plan-ID comment lines in kettle-compiler-plugin tests
  (Tasks 2-3 run only after Phase 140 is closed); re-ticks COMMENT-02 itself
**Status**: Executed 2026-11-07, REOPENED 2026-11-10 (residue, plan 141-04) — COMMENT-02 was ticked complete; 69 files stripped across 141-01/141-02; one file
  (`KettleConsumerSampleProject.kt`) stays deferred under a live foreign writer; phase-wide gate
  byte-identical across all 6 Gradle-buildable touched modules, zero regressions; `kettle-gradle-plugin`'s
  own test task and `kettle-sbt-plugin`/`kettle-mill-plugin` are blocked identically on both trees by a
  pre-existing, unrelated environment/tooling gap (named in `141-GATE-EVIDENCE.md`, not a regression from
  this phase)

### Phase 142: DEDUP-11 — Repo-Wide Helper Deduplication

**Goal**: Copy-pasted helper functions across the repo (mostly test sources) are consolidated into one
shared definition each, or kept with a recorded reason.
**Added 2026-11-09** on user request ("w testach jest mnóstwo powtórzeń ... zaplanujmy porządną
deduplikację w całym repo"). Initial body-hash measurement: 124 byte-identical groups across 2+ files, 254
redundant copies (largest: `compiledMembers` 1475 chars ×2, `compareStructure` ×2, `instructionsOf` ×2,
`fileWith` ×13 in `kettle-mapper`, `assertClassesEqual` ×5, `standard`/`format` ×8, `declarationNameOf`
×8+×3, `artifactKey`/`dedupeByHighestVersion` ×4, `writeJarDeterministically` across `kettle-consumer` and
`kettle-testkit`). Near-duplicates are not yet measured.
**Depends on**: Phase 136 (owns DEDUP-10's `classNodeOf`/`metadataAnnotation()` sites; reopened 2026-11-10, its plans 136-04 and 136-05 must land BEFORE 142's closing scan 142-13, so the KEEP-OWNED (Phase 136) rows are empty by then) and Phase 140 (the
FIXTURE migration deletes the `consumerResult`/`compileConsumer` wrappers in `kettle-compiler-plugin` and
rewrites the same test files; running both at once would edit the same files concurrently)
**Requirements**: DEDUP-11
**Success Criteria** (what must be TRUE):
  1. Research re-measures exact and near duplicates fresh (not trusting the 124/254 snapshot), and assigns
     each group a verdict: consolidate (with its target location) or keep (with a reason, such as two
     copies that only look alike but must diverge).
  2. Every shared helper lives where each caller can reach it without a forbidden module dependency
     (`kettle-consumer` cannot depend on `kettle-testkit`); test-only helpers use a test-fixtures or
     testkit location, never a module's production API.
  3. A closing re-scan with the same body-hash tool shows zero unexplained duplicate groups.
  4. Every touched module's test pass/fail/skip counts are unchanged before and after.
**Plans**: 13 plans
Plans:
- [ ] 142-01-PLAN.md
- [ ] 142-02-PLAN.md
- [ ] 142-03-PLAN.md
- [ ] 142-04-PLAN.md
- [ ] 142-05-PLAN.md
- [ ] 142-06-PLAN.md
- [ ] 142-07-PLAN.md
- [ ] 142-08-PLAN.md
- [ ] 142-09-PLAN.md
- [ ] 142-10-PLAN.md
- [ ] 142-11-PLAN.md
- [ ] 142-12-PLAN.md
- [ ] 142-13-PLAN.md

### Phase 143: TESTUTIL-02 — Kotest Matchers Instead of assertTrue/assertFalse

**Goal**: Test assertions use named Kotest matchers with readable failure messages instead of bare
`assertTrue`/`assertFalse` plus hand-written messages.
**Added 2026-11-09** on user request; user decision (2026-11-09): Kotest matchers over hand-rolled
helpers or Power-Assert-only. Already in place: Power Assert wired into `kettle-util` tests (`ddadee8d`).
**Depends on**: Phase 142 for files Phase 142 touches, and Phase 140 for `kettle-compiler-plugin`/
`kettle-testkit` test files the FIXTURE migration rewrites. Modules no other open phase touches (for
example `kettle-util`, `kettle-model`) can migrate earlier; the planner splits waves by
module accordingly. User decision 2026-11-10: the kettle-mapper batches (143-07..09) wait only for plan 142-01,
which rewrites the same 17 mapper test files, not for the rest of Phase 142.
**Requirements**: TESTUTIL-02
**Success Criteria** (what must be TRUE):
  1. `io.kotest:kotest-assertions-core` is in `gradle/libs.versions.toml` and on every migrated module's
     test classpath, and compiles under `kettleKotlinVersion` (2.5.0-Beta2) with
     `-Xreturn-value-checker=full`.
  2. The hand-rolled `assertIs`/`assertContains`/`assertSameElementsAs` fixtures in `kettle-util` are
     deleted, their callers moved to Kotest; `kettle-testkit`'s `ClassFacts` reflect checks either become a
     Kotest `Matcher` or stay a thin helper with a recorded reason.
  3. A closing repo-wide re-grep for `assertTrue(`/`assertFalse(` returns zero unexplained matches (each
     kept site carries a recorded reason).
  4. Every touched module's test pass/fail/skip counts are unchanged before and after.
**Plans**: 25 plans
Plans:
- [ ] 143-01-PLAN.md — pilot on kettle-util: catalog entries, Power Assert compilationFilter, migrate, delete assertIs/assertContains/assertSameElementsAs
- [ ] 143-02-PLAN.md — kettle-model migration (own baseline + parity gate)
- [ ] 143-03-PLAN.md — kettle-metadata-frontend migration (own baseline + parity gate)
- [ ] 143-04-PLAN.md — kettle-consumer-support migration (own baseline + parity gate)
- [ ] 143-05-PLAN.md — kettle-testkit Kotest ClassFacts matchers, testkit-consumer wiring, pre-change baselines and leak guard
- [ ] 143-06-PLAN.md — kettle-consumer migration (own baseline + parity gate; gated on Phase 142)
- [ ] 143-07-PLAN.md — kettle-mapper batch 1 of 3 (+ baseline, kotest line)
- [ ] 143-08-PLAN.md — kettle-mapper batch 2 of 3
- [ ] 143-09-PLAN.md — kettle-mapper batch 3 of 3 + module parity gate
- [ ] 143-10-PLAN.md — kettle-tasty-emitter batch 1 of 3
- [ ] 143-11-PLAN.md — kettle-tasty-emitter batch 2 of 3
- [ ] 143-12-PLAN.md — kettle-tasty-emitter batch 3 of 3 + module parity gate
- [ ] 143-13-PLAN.md — kettle-testkit tests batch 1 of 4
- [ ] 143-14-PLAN.md — kettle-testkit tests batch 2 of 4
- [ ] 143-15-PLAN.md — kettle-testkit tests batch 3 of 4
- [ ] 143-16-PLAN.md — kettle-testkit tests batch 4 of 4 + module parity gate
- [ ] 143-17-PLAN.md — kettle-compiler-plugin batch 1 of 6
- [ ] 143-18-PLAN.md — kettle-compiler-plugin batch 2 of 6
- [ ] 143-19-PLAN.md — kettle-compiler-plugin batch 3 of 6
- [ ] 143-20-PLAN.md — kettle-compiler-plugin batch 4 of 6
- [ ] 143-21-PLAN.md — kettle-compiler-plugin batch 5 of 6
- [ ] 143-22-PLAN.md — kettle-compiler-plugin batch 6 of 6 + module parity gate
- [ ] 143-23-PLAN.md — kettle-gradle-plugin batch 1 of 2
- [ ] 143-24-PLAN.md — kettle-gradle-plugin batch 2 of 2 + module parity gate
- [ ] 143-25-PLAN.md — closing: repo-wide re-grep and kept-sites ledger, parity table, coroutines pin check, bookkeeping

### Phase 144: TESTUTIL-03 — Uniform Null Unwrapping & Preconditions in Tests

**Goal**: Test code states "this is non-null / this holds" one way, not five.
**Added 2026-11-09** on user request ("czasami jest requireNotNull/check/require/assume a czasami !!").
**Depends on**: Phase 143 (same files, same Kotest dependency; run per module after that module's 143 batch)
**Requirements**: TESTUTIL-03
**Success Criteria** (what must be TRUE):
  1. Research confirms the target convention from a fresh measurement (initial: `!!` 649, `requireNotNull` 198,
     `check` 228, `require` 27, `error` 310, `?: error` 289, `assume*` 20 across 468 files) and rules out sites
     where the construct is not an assertion (production helpers in testkit main). Amended 2026-11-11: `error()` in
     tests is also replaced (Kotest matcher, own domain matcher with a failure-message test, or
     `io.kotest.assertions.fail`/`withClue`); only sites that observe the exception type stay.
  2. Each construct maps to a documented replacement; `assume*` stays JUnit `Assumptions` (skips, not fails).
  3. A closing re-grep per construct shows zero unexplained matches in test sources.
  4. Every touched module's test pass/fail/skip counts are unchanged before and after.
**Plans**: 19 plans (census 01, domain matchers 02, per-module batches 03-18, closing 19; scheduled per module after that module's Phase 150 batches, at most 3 plans per wave across 150 and 144)

### Phase 145: SCALA-NIGHTLY-01 — Scala Test Legs: 3.3 Floor, 3.9 LTS, 3-next, Manual Nightlies

**Milestone**: moved from v2.12 to v2.15 on 2026-11-13 (user decision); plans 145-01..04 are done and proven on master, 145-05 task 3 (recorded nightly run) is open.
**Goal**: CI exercises Kettle on three Scala legs on every push and pull request, and offers three nightly legs by
manual trigger only.
**Added 2026-11-09**; second revision by the user 2026-11-10 (supersedes both the first nightly-matrix idea and the
"single newest-LTS leg, no matrix" text). Push/PR legs: (a) newest Scala 3.3.x (Kettle emits TASTY 28.3-0, Scala
3.3.8's stamp, so this leg is the only CI check of "accepted from 3.3.8 up"), (b) Scala 3.9 LTS (3.9.0 today),
(c) Scala 3-next (newest Maven Central release above the LTS, 3.10.1 today, resolved at run time). Manual only
(`workflow_dispatch`, never scheduled, never on push): 3.3-nightly, 3.9-nightly, 3-nightly (main).
**Depends on**: Phase 147-02 verified in CI (both edit `.github/workflows/ci.yml`); 147-03's single-leg timing
baseline should be recorded before 145-04 lands. Run after Phases 138-140 so test-source churn is not measured twice.
**Requirements**: SCALA-NIGHTLY-01
**Success Criteria** (what must be TRUE):
  1. A push or PR runs test-default, showcase and collect-reports on the legs listed in `gradle.properties`
     (`kettleScalaPushLegs`, first leg the required 3.3.x floor); 3-next is `continue-on-error` per
     `kettleScalaNonBlockingLegs`; the `matrix` job fails with a clear message if the leg list is malformed.
  2. `lint`, `build` and the six `test-kt` jobs run once, on the LTS leg; they do not multiply by the Scala legs.
  3. A CI measurement run recorded the real failing task/test lists for 3.3.x and 3-next BEFORE any guard, ledger
     entry or assert change; every exclusion lives in `scala-line-exclusions/scala-3.3.txt` with category and
     reason (measured failures only); no test hardcodes the oracle version as 3.9.0; zero unexplained failures
     on the blocking legs and unchanged 3.9.0 test counts.
  4. A separate `workflow_dispatch`-only workflow resolves the newest 3.3.x, lts-3.9 and main nightly versions
     at run time from repo.scala-lang.org (maven-nightlies) and runs the suite informationally; a real dispatch run
     is recorded.
  5. README, COMPATIBILITY, FEATURE_PARITY, version-configuration and tasty-version-target describe exactly these
     legs; nothing is claimed on the basis of 3-next or a nightly; the lint literal and table assertions cover
     every leg version.
**Plans**: 5 plans
Plans:
- [x] 145-01-PLAN.md -- wave 1: CI-only measurement of the unchanged suite on 3.3.9 and 3-next (throwaway workflow, failing-test extractor, 145-MEASUREMENT.md)
- [x] 145-02-PLAN.md -- wave 2: `kettleScalaPushLegs`/`kettleScalaNonBlockingLegs` keys, unit-tested `scala_legs.py` (validate/matrix/resolve), property-gated nightly repository in settings
- [x] 145-03-PLAN.md -- wave 2: measured fixes only: leg-aware version asserts, `scala-line-exclusions/scala-3.3.txt` ledger plus reader, tastyQuery decision, CI gate on the measure branch
- [x] 145-04-PLAN.md -- wave 3: ci.yml three-leg matrix (lint/build/test-kt on the LTS leg only, next non-blocking), docs and lint assertions, first-master-run gate
- [ ] 145-05-PLAN.md -- wave 4: manual-only `scala-nightly.yml`, delete the measurement workflow, docs, first recorded dispatch run (tasks 1-2 done locally 2026-11-13; the recorded dispatch run is open: needs the workflow on master)

### Phase 146: TESTFMT-01 — Braces Syntax for Scala Embedded in Test Strings

**Goal**: Embedded Scala in Kotlin test strings survives IntelliJ formatting.
**Added 2026-11-09**; the user put this LAST in the order of work.
**Depends on**: Phases 138-140 (they move inline Scala out of strings) and Phase 143/144 (same test files)
**Requirements**: TESTFMT-01
**Success Criteria** (what must be TRUE):
  1. 0 collapsed lines remain; 281 indentation-significant openers in 48 files converted to braces (the older "176 lines in ~67 files" bound was stale).
  2. Converted with script-assisted rewrites (diffs read in full, disclosed in batch SUMMARYs), verified by `check-braces.py`: 0 residual outside 2 NOT-SCALA ledger rows.
  3. No `kettle-testkit` class fails with `[E018]` at HEAD (0 E018 hits in 468 tests, 2026-11-12); the 13 failures in 3 classes are Phase 151 behaviour changes; per-testcase outcomes identical before and after the rewrite. External-tool strings (sbt/mill/scala-cli) and the Sqldelight strings sit in `@Disabled` tests (backlog 999.3, 999.4) and stay unproven until those are re-enabled.
  4. Per-module test counts are otherwise unchanged.
**Plans**: 6 plans (4 waves; executes last, after Phases 138-144 and 150)

### Phase 147: CI-PAR-01 — Split the Single CI Job into Parallel Jobs

**Goal**: One CI run finishes in roughly the time of its slowest job instead of the sum of all of them, with the
same test coverage and the same `test-reports-scala-<ver>` artifact.
**Added 2026-11-10**; design approved by the user (jobs `lint`, `build`, `test-default`, `test-kt` matrix,
`showcase`). First wave (lint + build + test-kt matrix + collect-reports) first, second wave (test-default and
showcase split) after.
**Depends on**: The current green-CI gate. Recommended to run BEFORE Phase 140's CI-evidence plans (140-09/10) and
before Phase 145 plan 01, which also edits `.github/workflows/ci.yml` (see 147-RESEARCH.md, Ordering).
**Requirements**: CI-PAR-01
**Success Criteria** (what must be TRUE):
  1. A push produces separate `lint`, `build`, `test-kt` (six legs), `test-default` and `showcase` jobs that run
     concurrently; none of the previous checks is dropped (every old step maps to a job, listed in 147-RESEARCH.md).
  2. A merged artifact named `test-reports-scala-<ver>` still exists with the `<module>/build/reports/tests/<task>/`
     layout, and `html_cases.py` renders the same `test` case list from it as from the pre-change artifact.
  3. `GRADLE_OPTS`, the concurrency group, `--continue`, the Scala matrix generated from `gradle.properties` and
     the matrix-driven job structure are unchanged (Phase 145 later widens the matrix to three legs; lint/build/test-kt keep running on the LTS leg only).
  4. Per-job timings of the new layout are recorded from a real GitHub run, with a decision on the optional
     test-fork lever (`maxParallelForks`).
  5. (test-default speedup, added 2026-11-10) The `test-default` job's wall time is measured against a same-window
     baseline for module split, gradle-plugin halves, heap/worker tuning, larger runner (if available) and fixture
     sharding, each over >= 3 runs, and a variant is adopted only if the median whole-run wall drops >= 20 percent,
     billable minutes rise < 30 percent (or the user accepts more), the rendered `test` case list is identical and
     the `test-reports-scala-<ver>` contract holds; otherwise the negative result is recorded in 147-EXPERIMENTS.md
     and ci.yml is unchanged. The job count per Scala leg (Phase 145) is stated for any adopted layout.
     Outcome 2026-11-12 (docs-only closing, see 147-EXPERIMENTS.md and 147-VERIFICATION.md): no variant was adopted
     through this rule and further splits are not adopted (Actions minutes); the 147-07 split and a later
     `test-gradle-plugin` job (3fca855b) are in ci.yml without the 3-run measurement.
**Plans**: 7 plans (147-04 optional; 147-05 superseded and 147-06 deferred by 147-07)
Plans:
- [x] 147-01-PLAN.md -- wave 1: lint + build + test-kt matrix + collect-reports (old job shrinks to test-default)
- [x] 147-02-PLAN.md -- wave 2: split showcase out of test-default
- [x] 147-03-PLAN.md -- measure from CI, document the layout (its fork-lever trial is superseded by 147-04..06)
- [ ] 147-04-PLAN.md -- wave 4 (optional/deferred): dispatch-only experiment harness (ci-experiments.yml, scripts/ci_timing.py, runbook) (closed deferred 2026-11-12)
- [ ] 147-05-PLAN.md -- wave 5 (superseded by 147-07 for the module split): 147-EXPERIMENTS.md, rule-based decision, conditional ci.yml split, confirmation runs (closed superseded 2026-11-12)
- [ ] 147-06-PLAN.md -- wave 6 (deferred): kettle.fixtureShard flag, E5 measurement, conditional sharding (closed deferred 2026-11-12)
- [x] 147-07-PLAN.md -- wave 4: split test-default into test-plugin (`:kettle-compiler-plugin:test`) and test-rest (rest of `build`), artifact contract + case-list parity vs run 42853684303 + per-job timing gate

### Phase 148: LINT-01 — Real ktlint in CI

**Milestone**: moved from v2.12 to v2.13 on 2026-11-13 (user decision). Plans 148-01..06 are done; 148-07 (whole-repo parity and closing document) and the green CI run for 148-04/148-06 remain.
**Goal**: The `lint` CI job runs an actual Kotlin style check (ktlint) instead of only version/doc assertions.
**Added 2026-11-10** on user request ("tak, dopisz"); no ktlint Gradle task exists today, only `.editorconfig`.
**Depends on**: Phase 147 (the `lint` job exists after 147-01); run after Phases 140-143 so the test-source churn
there is not reformatted twice.
**Requirements**: LINT-01
**Success Criteria** (what must be TRUE):
  1. Research measures the violation count per module with the repo's `.editorconfig` before any source change,
     and picks the ktlint integration (Gradle plugin or CLI) compatible with the Kotlin lines Kettle builds on.
     Measured by 148-01: ktlint 1.8.0 parses only about 75 percent of the non-resource sources (189 of 741 files do
     not parse: companion blocks, collection and name-based destructuring), so coverage is PARTIAL by design and the
     exclusion list is GENERATED (`ktlintUnparseableList`), not hand-kept; `pluginDeriveFixtures` resources (3867 of
     5505 violations) are excluded from ktlint; the formatting proof is a normalising javap parity, not literal identity.
  2. A `ktlintCheck` task exists and the `lint` job runs it; it is green on master, either because the tree is
     clean or because the existing violations are fixed/baselined with a recorded reason (no mass reformat
     mixed into feature commits).
  3. IDE format-on-save settings no longer disagree with the checked rules (documented in `docs/CI.md` or the
     contributor notes).
**Plans**: 7 plans (5 waves; mass format plans 03-05 run after Phases 144, 146, 149, 150, baseline fallback otherwise)

### Phase 149: DEEPREC-01 — Every Recursive Method on DeepRecursiveFunction

**Goal**: No Kettle function recurses on the JVM call stack; every self-recursive function runs as a
`DeepRecursiveFunction` built on the `kettle-util` `DeepRecursive.kt` helpers, so no input shape can overflow the stack.
**Added 2026-11-10** by user decision, reversing c7e303e4 (which had replaced five `DeepRecursiveFunction` sites with
plain recursion on the evidence of one 2000-deep test). `DeepRecursive.kt` stays and is the only helper source
(`DeepRecursiveFunction2/3`, `callRecursive` overloads, `asExtension`); do not add a second copy.
**Depends on**: none (independent of Phases 140-148; touches production code in kettle-model, kettle-mapper,
kettle-tasty-emitter, kettle-metadata-frontend, kettle-compiler-plugin, kettle-consumer).
**Requirements**: DEEPREC-01
**Success Criteria** (what must be TRUE):
  1. A census lists every directly or mutually recursive function in `src/main` (and shared test support), with
     its recursion axis (type arguments, owner chain, dotted name, tree children) and a keep/convert verdict;
     mutual recursion and recursion through lambdas are named explicitly, nothing is found by grep alone.
  2. Every converted function keeps its public call syntax (`ref.toScala3()`, `JvmErasure.internalNameOf(ref)`,
     `names.qualified(n)`) through `asExtension` or a thin wrapper; extra arguments use the 2/3-arity aliases,
     not hand-rolled `Pair`/`Triple`.
  3. Tests first: each converted axis gets a depth test at a nesting that overflows plain recursion on the
     test thread's stack; it is RED against the plain version and GREEN after conversion.
  4. Zero behavior change: the per-testcase before/after comparison of the touched modules is identical apart
     from the added depth tests, and CI is green.
  5. A function the census marks "keep" (e.g. recursion that is provably bounded and not on a Kettle-controlled
     axis) carries a one-line reason in the phase evidence, not a code comment.
**Plans**: TBD

### Phase 150: TESTUTIL-03 — Remaining JUnit Assertions to Kotest Matchers

**Goal**: No Kettle test calls a JUnit assertion; every `Assertions.*` call and `assertThrows`/`assertInstanceOf`/
`assertDoesNotThrow`/`fail` becomes a Kotest matcher from `kotest-assertions-core`, written infix wherever the matcher
is declared `infix` (`a shouldBe b`, `xs shouldContain x`, `xs shouldHaveSize n`) and with a dot only for zero-argument
or vararg matchers (`xs.shouldBeEmpty()`, `x.shouldBeInstanceOf<T>()`).
**Added 2026-11-10** by user decision, widening TESTUTIL-02 (Phase 143), which covers only `assertTrue`/`assertFalse`.
Annotations and runner utilities (`@Test`, `@TempDir`, `@BeforeAll`, `@TestInstance`, `@Timeout`, `@Order`,
`Assumptions`, `DynamicTest`/`@TestFactory`, `@EnabledIfSystemProperty`) stay: they are not assertions and the JUnit 5
runner stays.
**Depends on**: Phase 143 (same files, same Kotest dependency, same per-module before/after parity method).
**Requirements**: TESTUTIL-03
**Success Criteria** (what must be TRUE):
  1. A measured census (calls per assertion kind and per module) precedes any edit; initial grep shows ~254 files
     importing `assertEquals`, ~43 `assertNull`, ~35 `assertNotNull`, ~32+2 `assertThrows`, ~20 `assertArrayEquals`,
     ~17 `assertNotEquals`, ~11 `assertSame`, ~6 `assertInstanceOf`, plus `fail`/`assertDoesNotThrow`.
  2. A closing repo-wide re-grep for `import org.junit.jupiter.api.Assertions`, `assertThrows`, `assertInstanceOf`,
     `assertDoesNotThrow` and `fail(` in `src/test` and `src/testFixtures` returns zero unexplained matches; the
     expected/actual argument order is preserved (`assertEquals(expected, actual)` becomes `actual shouldBe expected`).
  3. Every matcher declared `infix` is used infix; a closing grep for dotted `.shouldBe(`, `.shouldContain(` with one
     argument returns zero matches outside fixture source strings that compile Kotest's own API as input.
  4. Per-module pass/fail/skip counts are unchanged (same per-testcase before/after method as Phase 143).
  5. Added 2026-11-10 (user): domain matchers (`Matcher<T>` + `infix shouldHaveX`) for recurring Kettle shapes (class
     facts, member refs, KModule/Scala3 tree structure, diagnostics) replace repeated hand-written assertion blocks;
     each new matcher has its own test, including the failure message. Phase 143's `ClassFactsMatchers` is the model.
**Plans**: 34 plans (14 waves, at most 3 per wave; declared `wave:` fields stagger plans 10-21 to honour the executor limit; plans 23-33 prune withClue messages per module (user decision 2026-11-12, 150-RULES section 8) and precede the closing plan 22)

## Progress

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 131. Foundation, Candidate Lock & Harness | 2/2 | Complete | 2026-11-07 |
| 132. Sweep Wave 1 -- Reflection & Suspend-Heavy Cluster | 5/5 | Complete | 2026-11-09 |
| 133. Sweep Wave 2 -- I/O & Structural-DSL Cluster | 5/5 | Complete | 2026-11-09 |
| 134. Closing -- Disclosure, Full Collision Check & Blanket Gate | 4/4 | Complete | 2026-11-10 |
| 135. KTypeRef Sealed-Hierarchy Remodel | 4/4 | Complete | 2026-11-08 |
| 136. v2.11 Residual Mechanical Cleanup & assertThrows Test Util | 4/4 | Complete | 2026-11-10 |
| 137. FIXTURE-01 -- ScalaOracle.compile Call-Site Triage | 3/3 | Complete | 2026-11-07 |
| 138. FIXTURE-02a -- Build & Prove New Compiler-Plugin-Derive Fixture Infra | 6/6 | Complete | 2026-11-10 |
| 139. FIXTURE-02b -- Bulk Migration Wave | 0/8 | Planned | - |
| 140. FIXTURE-02b Closing & Final Re-grep | 10/10 | Complete | 2026-11-10 |
| 141. COMMENT-02 -- Comment-Citation Re-sweep | 4/4 | Complete | 2026-11-10 |
| 142. DEDUP-11 -- Repo-Wide Helper Deduplication | 13/13 | Complete | 2026-11-11 |
| 143. TESTUTIL-02 -- Kotest Matchers Instead of assertTrue/assertFalse | 25/25 | Complete | 2026-11-11 |
| 144. TESTUTIL-03 -- Uniform Null Unwrapping & Preconditions in Tests | 0/? | Not started | - |
| 145. SCALA-NIGHTLY-01 -- Scala Test Legs (3.3 floor, 3.9 LTS, 3-next, manual nightlies) | 0/5 | Planned | - |
| 146. TESTFMT-01 -- Braces Syntax for Scala Embedded in Test Strings | 0/? | Not started | - |
| 147. CI-PAR-01 -- Split the Single CI Job into Parallel Jobs | 4/7 | Closed (docs-only), CI-PAR-01 pending | 2026-11-12 |
| 148. LINT-01 -- Real ktlint in CI | 0/? | Not started | - |
| 149. DEEPREC-01 -- Every Recursive Method on DeepRecursiveFunction | 0/? | Not started | - |
| 150. TESTUTIL-03 -- Remaining JUnit Assertions to Kotest Matchers | 0/? | Not started | - |

### Phase 151: UNSUP-ZERO-01 — Minimize the UnsupportedConstruct Registry to Zero

**Goal**: Every refusal Kettle declares today (the `UnsupportedConstruct` enum in `kettle-model`, `docs/UNSUPPORTED_CONSTRUCTS.md`, the refusals in `docs/FEATURE_PARITY.md`) is censused and classified as (a) liftable now, (b) liftable with a named mechanism (for example context-function DSL forwarders for `T.() -> R`, reified type parameters via inline-site analysis), or (c) fundamentally impossible with a documented proof; every (a) and (b) entry is then lifted one at a time, test-first, with real-library evidence, until the registry holds only proven (c) entries.
**Milestone**: moved from v2.12 to v2.14 on 2026-11-13 (user decision); v2.12 closes without it.
**Added 2026-11-12** (user decision).
**Requirements**: UNSUP-ZERO-01
**Depends on**: Phase 150 (test conventions); independent of 144-149 otherwise
**Plans**: 58 plans (25 waves, at most 3 per wave except wave 8 with 5, pre-existing; added plans 45-48 sit in waves 10-12, plans 49-52 in waves 19-21, plans 53 and 54 in waves 20 and 21, plan 55 in wave 22 and plan 56 in wave 14, plans 57 and 58 (empty-package reference in the models, then the UNNAMED_PACKAGE lift, after plan 47 landed only its pickler half) in waves 15 and 16, closing plans 31, 37, 20, 23, 13, 27, 39 moved to waves 14, 21, 22, 23, 24, 18, 25; waves 1-2 are evidence-only census/spike plans, lift plans are test-first, lane closing plans 10/13/20/23/27/31/35/37 retire enum constants, plan 39 alone ticks UNSUP-ZERO-01)

Plans:
- [ ] 151-01-PLAN.md — census and frozen per-library baselines (evidence only)
- [ ] 151-02-PLAN.md — spike A: suspend/alias/Array[?]/@targetName/enum probes
- [ ] 151-03-PLAN.md — spike B: value-class (incl. (c) deciders) and vararg probes
- [ ] 151-04-PLAN.md — spike C: nested/inner/sealed/bounds/naming/(c) proofs
- [ ] 151-05-PLAN.md — reified marker census
- [ ] 151-06-PLAN.md — lift TYPE_ALIAS (generic aliases)
- [ ] 151-07-PLAN.md — lift suspend + default arguments
- [ ] 151-08-PLAN.md — lift Array<*> (wildcard)
- [ ] 151-09-PLAN.md — reified route (a) go/no-go checkpoint
- [ ] 151-10-PLAN.md — closing: retire TYPE_ALIAS, APPLIED_GENERIC_TYPE
- [ ] 151-11-PLAN.md — lift suspend + value class
- [ ] 151-12-PLAN.md — lift secondary-constructor defaults
- [ ] 151-13-PLAN.md — closing: suspend lane
- [ ] 151-14-PLAN.md — non-last vararg call-shape decision checkpoint
- [ ] 151-15-PLAN.md — lift NON_IDENTIFIER_NAME via @targetName
- [ ] 151-16-PLAN.md — lift non-last and interface vararg
- [ ] 151-17-PLAN.md — lift empty enum and enum-entry-body diagnostic
- [ ] 151-18-PLAN.md — lift primitive-element vararg
- [ ] 151-19-PLAN.md — lift nested object and nested enum hosting
- [ ] 151-20-PLAN.md — closing: OTHER, NON_IDENTIFIER_NAME
- [ ] 151-21-PLAN.md — lift inner class shapes
- [ ] 151-22-PLAN.md — lift sealed non-public child
- [ ] 151-23-PLAN.md — closing: nested, inner, sealed
- [ ] 151-24-PLAN.md — lift name collisions (FunctionMapping causes)
- [ ] 151-25-PLAN.md — lift name collisions (module, companion, overload causes)
- [ ] 151-26-PLAN.md — lift value-class function with defaults
- [ ] 151-27-PLAN.md — closing: collisions, UNNAMED_PACKAGE proof
- [ ] 151-28-PLAN.md — value-class vararg: kotlinc rejection proof and unreachable-guard note (evidence only)
- [ ] 151-29-PLAN.md — lift value-class member bridges
- [ ] 151-30-PLAN.md — generic value class (measured lift or proof)
- [ ] 151-31-PLAN.md — closing: value-class lane
- [ ] 151-32-PLAN.md — lift class-level multi-bound and sibling bounds
- [ ] 151-33-PLAN.md — lift method-level multi-bound bridge
- [ ] 151-34-PLAN.md — lift default-argument erasure collision
- [ ] 151-35-PLAN.md — closing: bounds and default-argument lanes
- [ ] 151-36-PLAN.md — reified route (a) prototype (gated on plan 09)
- [ ] 151-37-PLAN.md — closing: reified lane
- [ ] 151-38-PLAN.md — OPTIONAL context-function DSL for T.() -> R
- [ ] 151-39-PLAN.md — closing: registry audit, follow-ups, requirement bookkeeping
- [ ] 151-40-PLAN.md — lift class/object/interface member and case-class companion member with a last vararg (Array encoding plus companion extension)
- [ ] 151-41-PLAN.md — lift parameterised-enum property accessors
- [ ] 151-42-PLAN.md — update 13 kettle-testkit expectations to Phase 151 behaviour
- [ ] 151-43-PLAN.md — fix plan-15 regression: no encoded-name alias for value-class -impl names
- [ ] 151-44-PLAN.md — remove UnsupportedConstruct entries with no production references (APPLIED_GENERIC_TYPE, TYPE_ALIAS, SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING)
- [ ] 151-45-PLAN.md — lift non-public object, data object, enum and sealed children of a sealed type (wave 11, after 22 and 46)
- [ ] 151-46-PLAN.md — lift object/enum nested in a hosted nested class and static nested class in a static nested class (wave 10, after 21)
- [ ] 151-47-PLAN.md — lift UNNAMED_PACKAGE (empty-package TASTY shape) and delete its enum entry (wave 12, after 25 and 45)
- [ ] 151-48-PLAN.md — lift value class with a bare type-parameter return (wave 11, after 03 and 26)
- [ ] 151-49-PLAN.md — lift suspend functions that return a value class, delete SUSPEND_VALUE_CLASS_COMPOUNDING (wave 19, after 11 and 48)
- [ ] 151-50-PLAN.md — lift reified type parameters the body never uses (marker scan; user un-deferred) (wave 20, after 09 and 36)
- [ ] 151-51-PLAN.md — lift non-identifier-name functions with vararg, value-class or direct Result signatures (wave 21, after 15, 16, 18, 29)
- [ ] 151-52-PLAN.md — measure and lift (or prove) nested class with a non-identifier name (wave 19, after 21 and 46)
- [ ] 151-53-PLAN.md — lift object/data object inside a hosted nested class (finishes 46; owner threading in pickler and spec builders) (wave 20, after 40 and 46)
- [ ] 151-54-PLAN.md — lift enums and static classes nested in an object, data object or companion (measurement first) (wave 21, after 19, 41, 53)
- [ ] 151-55-PLAN.md — lift suspend + value class + default-valued parameter (wave 22, after 26, 11, 51)
- [ ] 151-56-PLAN.md — measure and lift (or prove) the residual companion-apply relocation, getter-less property and value-class companion collision cells (wave 14, after 25, 26, 30, 47)
- [ ] 151-57-PLAN.md — empty-package type reference in both models, both front ends, erasure and the pickler type-reference writers (wave 15, after 47, 45, 30, 12, 8, 56)
- [ ] 151-58-PLAN.md — resume plan 47: lift the UNNAMED_PACKAGE mapper refusal, delete the entry, update baseline and docs (wave 16, after 57 and 47)

### Phase 152: CI-COST-01 — Cut CI Wall-Clock Time: Self-Hosted Runner Variable, Wider paths-ignore (goal revised 2026-11-13)

**Milestone**: moved from v2.12 to v2.13 on 2026-11-13 (user decision).
**Goal**: The whole CI workflow finishes faster, measured as wall-clock time of a run (revised 2026-11-13, user:
the earlier goal of cutting billable job minutes no longer applies, all jobs run on self-hosted runners). The three
push Scala legs stay (user 2026-11-13, supersedes the "one Scala leg on push" decision), and docs-only commits cost
nothing. See `152-DECISIONS.md` for the revised decisions and the one open question.
**Added 2026-11-12**; decisions approved by the user: (1) push/PR runs one Kotlin leg (the default pin) and one Scala
leg (the default pin); `test-kt` legs 19 to 24, extra Scala legs and `test-gradle-plugin` (12.6 job minutes) run from a
nightly `schedule` cron and `workflow_dispatch`, regressions on older lines surface next day, the `build` gate and
`collect-reports` keep working; (2) FIRST, and already in place: the user moved every job to `runs-on: self-hosted`
and added the `.github/actions/maven-mirror` composite action, so plan 01 verifies and documents that, keeps
`self-hosted` as the default and makes it overridable by repository variable `CI_RUNNER` (self-hosted jobs are not
billed; results are not from the clean hosted image); (3) wider `paths-ignore` only after a per-directory audit
(`examples/feature-showcase` is read by the showcase job and stays unignored); (4) path-filtering of `test-rest` or
`test-gradle-plugin` was rejected by the user and is not planned.
**Depends on**: Phase 147 (required: both edit `.github/workflows/ci.yml`). Phases 145 (widens the Scala matrix to
three push legs, which this phase reduces to one on push, superseding 145 criterion 1 on the push path while its
manual nightlies stay) and 148 also edit ci.yml: run 152 after them, or re-read ci.yml and adapt (plan 03 reads
whatever matrix generation exists).
**Requirements**: CI-COST-01
**Success Criteria** (what must be TRUE):
  1. `runs-on` of every job comes from repository variable `CI_RUNNER` with default `self-hosted` (the user's setup is
     not undone), the maven-mirror and runner setup are documented in docs/CI.md, and `showcase` no longer needs
     `JAVA_HOME_21_X64`.
  2. A push/PR run starts one Scala leg and the default Kotlin line only; `schedule` and `workflow_dispatch` start the
     full matrix (`scripts/ci_matrix.py`, unit-tested); `build` still gates and `collect-reports` still publishes
     `test-reports-scala-<ver>` in both modes.
  3. `paths-ignore` contains only audit-proven unread paths and a unit-tested guard script keeps it so.
  4. Job minutes before and after come from `gh run view` data (`scripts/ci_job_minutes.py compare`, runner type
     recorded per run) and are in 152-RESULT.md, or the phase records CI-PENDING; workflow YAML passes `actionlint`.
**Plans**: 5 plans (4 waves: 01 and 02 in wave 1, then 03, 04, 05; plans 01, 03, 04 serialise on ci.yml)
Plans:
- [ ] 152-01-PLAN.md -- wave 1: verify and document the existing self-hosted runner and maven mirror, `CI_RUNNER` override (default self-hosted), JDK capture, runner note
- [ ] 152-02-PLAN.md -- wave 1: job-minute tool with tests, baseline table of run 43198161861, per-directory paths-ignore audit
- [ ] 152-03-PLAN.md -- wave 2: `scripts/ci_matrix.py`, reduced push matrix, nightly schedule and dispatch full matrix, docs
- [ ] 152-04-PLAN.md -- wave 3: audit-proven `paths-ignore` widening with a guard script
- [ ] 152-05-PLAN.md -- wave 4: before/after job-minute comparison from CI data, final docs

### Phase 153: WARN-ZERO-01 — Zero compiler warnings and Kotest in place of JUnit Assumptions

**Goal:** Compiling the repo prints no compiler warnings (user report 2026-11-12: a very large number during compilation; a full-run log counted 121 Kotlin warnings, all in test sources: ~95 ignored return values under the return-value checker, 15 supertype parameter-name mismatches in kettle-tasty-emitter tests, one unresolved `ExperimentalCompilerApi` opt-in marker, one KSP deprecation, one unused expression), fixed at the root without `-nowarn` or blanket `@Suppress`. Tests are never skipped (user decision 2026-11-12): every `org.junit.jupiter.api.Assumptions` use (7 test files) is removed; a missing launcher, a failed bootstrap or an unmet precondition fails loudly through Kotest, fixtures that do not apply to a Kotlin line are filtered out before a test is created, and a property-disabled probe is not run at all. A guard (warnings as errors where feasible, otherwise a warning-count check in CI) keeps the count at zero. Two executors were started ad hoc on 2026-11-12 (Assumptions to Kotest in the 7 files; warnings sweep in all other test files); planning records their commits and covers leftovers, Scala and Gradle warnings, and the guard.
**Requirements**: WARN-ZERO-01
**Depends on:** Phase 152
**Plans:** 2 plans (153-01 executed, 153-02 open; the Assumptions removal and the warning sweep predate it, see 153-01-SUMMARY.md)
Plans:
- [x] 153-01-PLAN.md -- guard: allWarningsAsErrors for Kotlin, -Werror for Scala; green CI run 43290835120
- [x] 153-02-PLAN.md -- (executed 2026-11-12; WARN-ZERO-01 stays open: ktlint blocked on Phase 148, Scala 3.3.x/3-next legs on Phase 145) leftovers found 2026-11-12 after 153-01: (1) `IrCompat.kt:23` isNullable deprecation in compileMainKt21/22/23 (currently exempt from the guard); (2) Scala warnings on the 3.3.x and 3-next legs (measure with 145-01, then fix or ledger); (3) kettle-mill-plugin, kettle-sbt-plugin and examples/ compiled outside Gradle: measure and guard; (4) CI infrastructure warnings: setup-java v4 and Node 20 actions, punycode, JVM CDS notice in test forks; (5) re-tick WARN-ZERO-01 only when 1-4 are zero or explicitly accepted

### Phase 154: PR-TRIAGE-01 — Analyse and merge the open pull requests

**Goal:** Clear the open pull-request queue (user decision 2026-11-12). On 2026-11-12 there were 22 open PRs, all Renovate dependency bumps (#2-#24: gradle 9.9.1, gradle/actions v6, actions/checkout v7, actions/setup-java v6, kotest 6.2.7, ktor 3.6.1, http4k 6.61, kctfork 0.14.0, kotlinx-serialization 1.13.0, kotlinx-datetime 0.8.0, exposed 1.6.1, mockk 1.14.12, okhttp 5.5.1, kotlin-logging 8.0.7, plus `scala` v2.12.21 / v2.13.18 / v3 and `sbt/sbt` v1.13.1 / v2 bumps whose names suggest tool versions the CI matrix pins on purpose). For each PR: read the diff and the changelog, decide merge / defer / close, and record the decision with its reason in a table (`154-TRIAGE.md`). Merge the safe ones one at a time, each only after its own CI run is green on a branch rebased on current master (a bump that changes behaviour, such as Kotest, Kotlin-adjacent libraries, http4k or ktor whose derivation fixtures depend on exact signatures, gets a local targeted run first). Bumps that collide with a deliberate pin (the Scala 3.9.0 matrix leg, the Kotlin compiler lines 19-24, the sbt/Mill versions the spike tests probe) are not merged; instead Renovate gets an explicit `ignoreDeps` / `allowedVersions` rule in `renovate.json` so they stop reappearing, and the PR is closed with the reason noted in the triage table, not left open. GitHub comments are never posted on the user's behalf (draft the text for approval). The dashboard tab "Otwarte PR-y" tracks the queue; the phase is done when it shows zero open PRs or only deliberately deferred ones with a recorded reason.
**Requirements**: PR-TRIAGE-01
**Depends on:** Phase 153
**Plans:** 1 plan

Plans:
- [x] 154-01: Execute the triage decisions (COMPLETE 2026-11-13): 0 open pull requests; Gradle 9.9.1, `actions/checkout` v7 and `actions/setup-java` v6 are in; Renovate rules defer the deliberate pins (setup-gradle v6 pending its terms, Kotest 6.2.7 unavailable, Scala/Kotlin/sbt/Mill probe pins, frozen kctfork pins, tasty bumps handled by hand); the last open PRs (#15 and the later Renovate bumps) were autoclosed by Renovate after the rules landed. Decisions and reasons are in `154-TRIAGE.md`.

## Backlog

### Phase 999.1: Migrate the kettle repository to the halotukozak-com GitHub organization (BACKLOG)

**Goal:** Transfer `halotukozak/kettle` to the `halotukozak-com` organization (user decision 2026-11-12, after CI is green): repo transfer, then every hard-coded URL and integration that names the old owner (README and docs links and badges, POM `scm`/`url`, `ci.yml`, Renovate config), re-registration of the self-hosted runners at repo or org level, secrets and variables (`MAVEN_MIRROR_URL`, `CI_RUNNER`), branch protection, Actions and Renovate app permissions, and a verification CI run on the new owner.
**Measured 2026-11-13:** `halotukozak/kettle` is a private user repository (`owner.type=User`); no tracked file outside `.planning/` contains `halotukozak` (no README badge, POM `scm`, `ci.yml` or Renovate reference), so the in-repo change is small (planning docs and the `origin` remote only). `master` has no branch protection (API returns 404). The workflows read one repository variable, `vars.MAVEN_MIRROR_URL`, and nothing else from `vars`/`secrets`. The organization `halotukozak-com` exists. GitHub redirects the old URL after a transfer, but Actions runner registrations, Renovate app access and repository variables must be checked on the new owner.
**Requirements:** TBD
**Plans:** 3 plans (all user-gated; the transfer itself runs only on the user's explicit command)

Plans:
- [ ] 999.1-01: Pre-flight (no changes to the repository): confirm CI green on master; list runner registrations (ubuntu-1..3, repo or user level) and their labels; record repository variables (`MAVEN_MIRROR_URL`), webhooks, deploy keys, the Renovate app installation and Actions settings; check that the user has owner rights in `halotukozak-com`, that the org allows self-hosted runners for this repo, and that a repository named `kettle` does not already exist there; write the checklist and rollback note (transfer back to the user account) into the phase directory
- [ ] 999.1-02: Transfer (user runs it, or gives an explicit go for `gh api -X POST repos/halotukozak/kettle/transfer -f new_owner=halotukozak-com`): then re-register or re-attach the self-hosted runners at repository or organization level, recreate `MAVEN_MIRROR_URL` (and any other variable) on the new owner, re-grant the Renovate app and Actions permissions, set branch protection if wanted
- [ ] 999.1-03: Post-transfer repository changes and verification: `git remote set-url origin` in the main clone and every worktree, replace the old owner in `.planning/` docs, push a trivial commit, confirm a full CI run on the new owner is green (including `test-gradle-plugin` and the `next` leg) and that Renovate opens or updates PRs under the new owner

### Phase 999.2: Fix the quadratic cost of 20000-deep nested-object chains in RuntimeBackingSpec.allFor and Scala3TreePickler.ownerReference, then re-enable the two Deep tests (PARTIAL 2026-11-13: constants cut; the two Deep tests stay @Disabled at 20000 deep, output is Theta(depth^2))

**Goal:** `DeepRuntimeBackingSpecTest` (kettle-tasty-emitter) builds a 20000-deep nested-object chain on a 256 KiB stack; the first case measured 2764 s locally (the rest of the module runs in seconds) and dominated `test-rest` in CI. The class is `@Disabled` (user decision 2026-11-12) so CI is not bound by it. A second case of the same shape, `DeepTreePicklerTest` "pickles standalone nested objects 20000 deep", ran for over 13 minutes locally and is the call that kept CI `test-rest` silent after `:kettle-testkit:test FAILED`; a thread dump put it in `Scala3TreePickler.ownerReference` -> `ownerModuleTypeRefFunction` (the owner chain is re-walked per nested object); that single test is `@Disabled` too. Both must be re-enabled by this phase. Locate the superlinear step in `RuntimeBackingSpec.allFor` / `RuntimeBackingSpecBuilders` (suspects: Phase 151 commits that added object-in-object and hosted-nested-class backing), fix it, measure scaling at reduced depths, remove `@Disabled`, and confirm the class finishes in seconds.
**Requirements:** TBD
**Plans:** 0 plans

**Partially done 2026-11-13:** the 20000-deep standalone-object case cannot finish in seconds because the output itself is Theta(depth^2): every nested object spells its full owner chain, so the pickle is about 6*d^2 bytes (6.1 MB at 1000, 24 MB at 2000, about 2.4 GB at 20000, past the 2 GiB `ByteArray` limit), and `allFor` retains two depth-long internal names per object (about 2.8 GB at 20000). The `ownerReference` -> `ownerModuleTypeRef` walk named in the goal was NOT the hot spot (rewriting it as a single loop changed nothing, so that change was dropped). Measured on a depth sweep (before -> after): pickle 1000 3.9 s -> 3.0 s, 2000 27.8 s -> 18.6 s (still cubic: `concatPicked`/`lengthFramedPicked` re-copy the whole subtree at every nesting level, about 8x per doubling); `allFor` 1000 0.3-0.5 s, 2000 1.4-2.4 s, 4000 7 s (quadratic, inherent). Fixes kept: `NameTableWriter.qualified` returns the interned entry instead of re-walking every dotted prefix, and `Scala3TypeRef.dottedName` joins a `Nested` chain in one pass instead of one string copy per level. The Deep tests were NOT changed and stay `@Disabled` at 20000 by user decision 2026-11-13 (a reduced-depth variant ran `allFor` 2000 in 1.2 s and the pickler 1000 in 12 s, but weakens the tests, so it was reverted). The 20000 case would need either a shared-prefix owner encoding (changes emitted bytes) or a rope-based `Picked` (removes the cubic copy but not the 2.4 GB output); neither done.

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.3: Fix the 17 kettle-testkit tests disabled after Phase 151 (RESOLVED 2026-11-12)


**Resolved 2026-11-12:** all 17 re-enabled. Arrow x8 was a real regression (commit 261ffb70: value-class ctor-default overloads, `-impl` operator aliases, Void-typed accessors). Sqldelight x6 (893d706d) and Http4k x3 (stale pins from Phase 151 plans 30/32) were stale; open gap: no companion `apply` for the nested generic value class `QueryResult.Value<T>`. Stale-vs-regression was judged from history and current behaviour, not reproduced on the pre-151 base.
**Goal:** `:kettle-testkit:test` ran 468 tests with 17 failures; user decision 2026-11-12: disable them (`@Disabled`, reason cites this item) and plan the fix. Each is either a pin made stale by a Phase 151 lift or a genuine regression, to be decided per cluster, then the test re-enabled (or rewritten to the new truth) and its `@Disabled` removed:
- `ArrowConsumerProofTest` x8 (runtime-backing skips on arrow-core-jvm `<init>(AtomicReference;I;DefaultConstructorMarker)`: "the real arrow-core-jvm derivation has no runtime-backing skips", Raise DSL either/recover, context-parameter raise, result builders, EagerEffect toResult, context bind on Result, ResultRaise member bind).
- `SqldelightRuntimeRealLibraryConsumerProofTest` x6 (scalac E112 "Cannot extend sealed trait QueryResult in a different source file" in the generated stub; also the real-jar smoke test, SqlDriver currentTransaction/addListener/notifyListeners, Query of String subclass, QueryResult Value of T).
- `Http4kConsumerProofTest` x1 ("real http4k's class-level f-bounded EnumParam derives..."): the pin expects `RoutingHandler.Self` to stay refused, which no longer holds after Phase 151 plan 32.
- `ConsumerFixtureFactoryTest` x2, excluded via `KNOWN_BROKEN_FIXTURES`: `http4k-routes-pair-vararg-handler-count` (`getRoutes` is not a member of `RoutingHttpHandler`) and `http4k-routes-vararg-handler-count`.
Reproduce each cluster on the pre-Phase-151 base in a detached worktree before classifying it as stale versus regression; fix regressions in the engine, update stale pins, and refresh `ARROW-COVERAGE-BASELINE.md` if counts move.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.4: Re-enable the sbt, Mill and scala-cli spike tests and the Kotlin/Native probe in CI (BACKLOG)

**Goal:** To get CI green quickly so the older phases could be verified (user decision 2026-11-12), 16 test classes in `kettle-gradle-plugin` are `@Disabled` and the `kotlin-native` tag is excluded unless `-PkmpNativeProbe=true`. Cause: the self-hosted Linux runner has none of the launchers the tests resolve by default (`/opt/homebrew/bin/{sbt,mill,scala-cli}`), nor the Kotlin/Native toolchain. Disabled classes: KettleDoctorCrossToolTest, MillClasspathOverrideProbeTest, SbtBspExportProbeTest, SbtHostileNeighborProbeTest, SbtMajorVersionSplitProbeTest, SbtPluginArrowValidationTest, SbtPluginCacheNoOpTest, SbtPluginHostileNeighborTest, SbtPluginPurityTest, SbtPluginSubstitutionTest, SbtToolClasspathIsolationProbeTest, SbtZincRecompileSetProbeTest, ScalaCliExportMillTest, ScalaCliExportSbtTest, ShadowMavenRepoProbeTest, SpikeHarnessSmokeTest. Fix: install sbt, Mill (installed by the user on 2026-11-12) and scala-cli (`/usr/local/bin/scala-cli`) on the runner, pass `-PsbtLauncher`/`-PmillLauncher`/`-PscalaCliLauncher` in the `Test Gradle plugin` step of ci.yml, decide on a Kotlin/Native toolchain cache for `-PkmpNativeProbe=true`, then remove every `@Disabled` and restore the loud-failure behaviour.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.5: Clean up local git worktrees: merge or delete (MOSTLY DONE 2026-11-12)

**Goal:** Dozens of local worktrees have piled up from agent and verification runs (user request 2026-11-12): detached verification trees under the session scratchpads (`wt-*`, `lt-*`, `base-*`) and `.claude/worktrees/agent-*` (some locked, some on `worktree-agent-*` branches such as `worktree-agent-afd06af28abad26f1`). For each one decide: merge its commits into master (when they hold work not yet on master, checked with `git branch --contains` / `git log master..<head>`), or remove it (`git worktree remove`, then delete the leftover `worktree-agent-*` branch, then `git worktree prune`). Locked trees need `git worktree unlock` first, and only when no agent still runs in them. Produce a table (path, head, ahead-of-master commits, dirty or clean, decision) for approval before deleting anything with unmerged or uncommitted work; trees whose head is already an ancestor of master can go without asking.
**Done 2026-11-12:** 37 of 44 trees removed. Seven clean merged trees went first; the dirty or unmerged ones were backed up (tracked diff, untracked files as tgz, in ~/kettle-worktree-backup-2026-11-12, one directory per tree) and their heads kept as refs/backup/worktrees/<name> before removal. Remaining: the locked agent trees agent-a02efcd328e879291 and agent-a6a7b729e2eb49fd8 (unlock once sure no agent runs there), the three trees of the agents still running, leftover worktree-agent-* branches, and deleting the backup refs and backup directory after a retention period.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.6: Rename the Kotlin/Scala package and Maven group from dev.kettle to the halotukozak convention (BACKLOG)

**Goal:** Align kettle's namespaces with the owner's other projects (user decision 2026-11-13). Measured on the sibling repos `made` and `mcodec` (both under `halotukozak-com`): source packages are `halotukozak.<project>` (`halotukozak.made`, `halotukozak.mcodec`, `halotukozak.mcodec.annotation`) and the published Maven organization is `com.halotukozak`. For kettle that means the package root `dev.kettle` becomes `halotukozak.kettle`, the Maven group `dev.kettle` becomes `com.halotukozak` (artifacts keep their names, e.g. `kettle-consumer-support`), and the Gradle plugin id `dev.kettle` and the sbt `organization` follow. Measured size on 2026-11-13: 2344 tracked files and about 91600 occurrences of `dev.kettle`, 128 `dev/kettle` source directories, plus fixture expectations (`expected.check`, TASTy dump goldens), the `kettle-sbt-plugin` and mill plugin coordinates, `kettle-consumer-support`, docs and README coordinates, and the `examples/` builds. **Decided 2026-11-13 (user): the Scala-library convention** (as in `made`, `mcodec`, `regex`): package root `halotukozak.kettle`, Maven group `com.halotukozak`; the Kotlin-library variant of `sure` (package `sure`, group `io.github.halotukozak`) was considered and not chosen. **Further decisions 2026-11-13 (user):** the Gradle plugin id becomes `com.halotukozak.kettle`; no alias and no relocation POM for `dev.kettle` (the project is still in development, nothing published depends on it). Fixtures decided 2026-11-13 (user approved): the rename covers every reference to Kettle's own `dev.kettle` namespace, including expectations that mention it; sample code inside fixtures that merely uses an unrelated package such as `kettle.sample` stays as is. No decision on 999.6 remains open. Ordering: after Phase 148 (ktlint mass format, so formatting and rename diffs are not mixed), before or after 999.1 (org transfer) as convenient, and always before 999.7 (the `.planning` history purge, which stays last). The `sure` repo exists on GitHub under `halotukozak-com` (not cloned locally) and uses the Kotlin variant noted above.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.7: Move .planning to its own branch and purge it from master's history (BACKLOG, LAST STEP)

**Goal:** Keep the GSD planning artefacts tracked, but out of master (user decision 2026-11-11, restated 2026-11-13): `.planning/` lives on a dedicated branch (for example `planning`) that keeps its own commit trail, while on master `.planning/` is listed in `.gitignore` and absent from every commit. Runs as the LAST step, after milestone v2.12 fully closes (audit, complete, cleanup, green CI) and after 999.6; it is not part of any phase's execution.
**Method:** (1) back up first (mirror clone and a tag; the rewrite is irreversible on the remote); (2) build the `planning` branch from a `git filter-repo --path .planning` copy of the history so planning keeps its own commit trail; (3) on master run `git filter-repo --path .planning --invert-paths`, add `.planning/` to `.gitignore`, force-push master, check CI; (4) keep `.planning/` in the local working tree (ignored on master, tracked on the `planning` branch via a second worktree or a separate clone) so GSD keeps working.
**Consequences to handle:** every master hash changes (other clones must re-sync; stale worktrees and branches such as `wip/main-tree-dirty-2026-11-10`, `stash@{0}`, `probe/data-class-strip` and the `refs/backup/worktrees/*` refs need handling); PR and commit references inside docs and the roadmap stop matching; Renovate and CI must be re-verified after the force-push; a repository transferred to `halotukozak-com` (999.1) should be purged after the transfer so the redirect and the rewritten history do not interact.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

---

### Phase 999.8: Stop requiring experimental Kotlin compiler flags in the library's published artifacts (BACKLOG)

**Goal:** Kettle's published modules should not depend on experimental or unstable compiler features (user decision 2026-11-13: having them in the library is probably a bad idea). Measured 2026-11-13: 12 module build files pass `-Xcollection-literals` (the `[...]` literals), `-Xcompanion-blocks-and-extensions` (`companion { }` blocks) and `-Xreturn-value-checker=full`, and the compiler-plugin and consumer modules add opt-in markers (`ExperimentalCompilerApi`, `UnsafeDuringIrConstruction`, compiler-configuration internals). Source built with the first two flags cannot be compiled by a stock Kotlin toolchain, and the language features may change or be removed before they stabilise, so every Kotlin line in the version matrix is exposed to their churn. They also force the ktlint `unparseable.txt` list (190 files: 136 on companion blocks, 56 on collection destructuring).
**Method (to scope when promoted):** (1) split flags by kind: syntax features (`-Xcollection-literals`, `-Xcompanion-blocks-and-extensions`) versus checker flags (`-Xreturn-value-checker=full`, which changes no emitted API and may stay if confined to Kettle's own build) versus opt-ins for compiler-plugin APIs (unavoidable while the plugin SPI is experimental, kept to the plugin modules); (2) decide per syntax feature whether to revert the affected files (362 collection-literal files, 136 companion-block files) to stable syntax (`listOf`, `companion object`) or to keep the flags only in modules that are not published; (3) a guard that fails the build when a published module's `freeCompilerArgs` contain an `-X` syntax flag; (4) shrink `config/ktlint/unparseable.txt` as a side effect. Ordering: not before Phase 148 closes; relates to the ktlint 2.0.0-ALPHA-4 probe (a newer ktlint removes the formatting cost, but not the toolchain exposure); touches the same files as 999.6, so schedule them apart.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

---

### Phase 999.9: Run scalafmt on the hand-written Scala sources and check it in CI (BACKLOG)

**Goal:** Scala sources are not formatted today: `.scalafmt.conf` (scalafmt 3.11.5, dialect scala3, 120 columns, a `scala212` override for `kettle-sbt-plugin`) is run by nothing, and `docs/CI.md` says so (user observation 2026-11-13). Measured 2026-11-13: 888 tracked `.scala` files, of which 813 are `src/test/resources` fixtures and expected outputs whose text tests compare (must be excluded, as for ktlint), 50 sit in `.planning`, and only 25 are hand-written: `kettle-runtime` (12), `kettle-coroutines-runtime` (5), `kettle-sbt-plugin` (2), `kettle-mill-plugin` (2) and `examples` (4).
**Method (to scope when promoted):** (1) a `scalafmtCheck` / `scalafmtFormat` pair in `buildSrc`, next to `KettleKtlint.kt`, that excludes `src/test/resources` and `.planning` and honours the `fileOverride` for the Scala 2.12 plugin (decide between a Gradle scalafmt plugin and the scalafmt CLI fetched like ktlint); (2) format the 25 files with a no-behaviour-change proof: compile the touched Scala modules with `-Werror` and run their tests before and after, as in 148-03..05; (3) a step in the `lint` job running `scalafmtCheck` once (not per Scala leg); (4) replace the "not formatted" sentence in `docs/CI.md` and update the build-hygiene skill. Ordering: after the ktlint rollout (Phase 148 and the ktlint 2.0.0 bump) lands, so two formatter sweeps are not mixed; independent of 999.6.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

---

### Phase 999.10: Bump ktlint to 2.0 and empty the unparseable-file list (BACKLOG, promote right after Phase 148)

**Goal:** Move the pinned ktlint from 1.8.0 to 2.0.0-ALPHA-4 (or the stable 2.0.0 once released) and delete `config/ktlint/unparseable.txt`, so every Kotlin file is checked (user decision 2026-11-13). Measured 2026-11-13: ktlint 2.0.0-ALPHA-4 parses all 190 files that 1.8.0 cannot (136 with companion blocks, 56 with collection destructuring; zero parse errors in a run over the whole list). Running 2.0.0-ALPHA-4 over the whole repository gives 381 findings in 83 files (a probe over only the 190 formerly unparseable files showed 1488, so the rule set differs; recount with `ktlintCheck` after the bump). The main class moved to `io.github.ktlint.core.Main` in 2.x, and the CLI is fetched from GitHub Releases (`8d64f0a7`, because Maven Central rate-limits the runners with 429 and does not carry the prerelease); the version is still 1.8.0 in `gradle/libs.versions.toml`.
**Method:** (1) set `ktlint = "2.0.0-ALPHA-4"` in `gradle/libs.versions.toml`; (2) `./gradlew ktlintFormat` over the whole repository, excluding `src/test/resources` and fixtures as before; (3) empty `config/ktlint/unparseable.txt` and drop the guard that requires its entries to stay unparseable (or keep the guard with an empty list); (4) regenerate `config/ktlint/baseline.xml` (17 line-keyed entries in `RegistrarCompat.kt` and `LookupMatchers.kt` will move) or fix those findings; (5) prove no behaviour change as in 148-03..05: `148-tools/javap-parity.py` and `test-counts.py compare` per module, including the 190 files nobody has formatted yet; (6) `ktlintCheck` green with the configuration cache stored and reused; (7) update `docs/CI.md` and the build-hygiene skill. Risk: 2.0.0-ALPHA-4 is a prerelease; rules may shift before 2.0.0, so decide whether to wait for the stable release. Done by a separate agent on a branch (`ktlint-2-alpha4`) in a worktree. Relates to 999.8 (removing experimental flags would also remove the syntax ktlint 1.8.0 could not parse).
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

