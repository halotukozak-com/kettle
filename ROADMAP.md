# Roadmap: Kettle

## Overview

Kettle builds a Kotlin compiler plugin that emits Scala 3 TASTY, letting a Scala 3 project depend on a Kotlin library
with native fidelity. Because no public TASTY writer exists, the journey started by proving a verification harness and a
standalone emitter could each be trusted in isolation, then built a Kotlin IR pipeline through progressively harder
mappings (core types, data classes, sealed hierarchies, extension functions, method bodies), closed with a real-world
stress test against Arrow, made the Scala/Kotlin version matrix configurable, and finished with context parameters and
`Mirror` support. **v0.2** deepened per-construct fidelity: formalized the post-v0.1 gap-closure work as tracked
requirements, finished default argument values, added new constructs (`typealias`, interface delegation, `inner class`,
complex type bounds), shipped value-class / unsigned pass-through, and resolved the generic-constructor
type-inference gap — with two genuinely hard sub-cases (BOUNDS-01/BOUNDS-02) formally deferred to v2 rather
than forced. **v0.3** added a third TASTY-generation path: a consumer points Kettle at an already-published, *plain*
Kotlin jar (`.class` + `kotlin-metadata-jvm`, no cooperation from the library author) and gets
Kettle-quality TASTY out — a new `@Metadata`+bytecode extraction front-end feeding the unchanged
`kettle-mapper` / `kettle-tasty-emitter` cores, a derived-jar emitter (the dependency's `.class` files patched
with a `TASTY` attribute + the generated `.tasty` + runtime-backing classes), and a Gradle artifact-transform
delivery step — gated by a measurement-first feasibility spike and validated against Arrow consumed as its own
published jars. **v0.4** extends delivery beyond Gradle. **v0.5** turns inward, fixing five real Kettle engine gaps.
**v0.6** closes five further engine gaps. **v0.7** is docs/test-speed only. **v0.8** adds Kotlin `suspend fun` support.
**v0.9** closes the entire deferred-to-v2 backlog, including full `kotlinx-coroutines` primitives. **v0.10** extends to
Kotlin Multiplatform's JVM `actual` target. **v0.11** builds a genuine 3-line Kotlin version test matrix. **v0.12** closes
a `kotlin-reflect` gap. **v0.13** fixes three real runtime-backing bugs. **v0.14** closes 8 deferred fidelity gaps against
real Arrow. **v0.15** sweeps 10 real published Kotlin/JVM libraries, disclosing 12 real engine gaps without fixing them
in-milestone. **v0.16** closes 10 of those 12 gaps. **v0.17** closes the remaining 5 kotlinx-html/kotlinx-datetime
residuals. **v0.18** extends the tested Kotlin version matrix from 2 to 7 real lines. **v0.19** is a pure code-quality
refactor pass — no new Kotlin construct support, no new tested version, no new engine behavior — seeded by a
fresh Pass-1 cleanup audit finding oversized functions/files, duplication, missing semantic helpers, and
comment slop across `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, and `kettle-testkit`, with every phase's success criteria requiring a real
before/after test re-run proving byte-identical pass/fail/skip counts per touched module. **v0.20** continues
that refactor line with multiple parallel agents: deduplicating `AnnotationNode`/`METADATA_DESC`/
`URLClassLoader`/package-join/facade-name sites across `kettle-model`, `kettle-mapper`,
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, and 5 Gradle build scripts; remodeling
`Scala3TypeRef` into a sealed hierarchy to structurally eliminate 5 `!!` pickler sites; reducing
callback-hell nesting in 5 named functions across `kettle-testkit`/`kettle-consumer-support`/
`kettle-consumer`/`kettle-mapper`; closing 4 further `requireNotNull`/`!!` modeling gaps; and trimming one
missing `@CacheableTask`, one semantic-helper gap, and comment volume/length at 15 worst-offender sites —
explicitly excluding the concurrent peer session's uncommitted `classfile`/`asm` ASM-library migration
throughout. **v0.21** runs three threads in one milestone, per explicit user direction 2026-11-06/07: a second
real-library community-build sweep extending v0.15's "measure, disclose, don't fix" bar to 8 candidates
v0.15 didn't cover (Ktor, Kotest, MockK, Okio, `jackson-module-kotlin`, SQLDelight, `arrow-fx-coroutines`,
`kotlinx-io` — re-verified, and swapped where already covered, at kickoff, since `jackson-module-kotlin`
already derived in v0.15 Phase 90); the genuinely-actionable subset of v0.20's disclosed tech-debt residuals
(`KTypeRef`'s sealed-hierarchy remodel, the last `URLClassLoader` sites, a duplicated-helper consolidation,
and a comment-citation re-sweep); and a user-initiated migration of 292 raw `ScalaOracle.compile(` call
sites across 127 files into the `ConsumerFixture`/`TastyDumpFixture` folder pattern, measured and triaged
before any batch is migrated.

**Scope override (Thread A) — restated 2026-11-07 from this milestone's REQUIREMENTS.md Out of Scope row (scoped 2026-11-06); it governs every COMMUNITY2 sweep phase below:** this project's standing executor conventions (Rule 1, "a bug found mid-plan is in scope, fix it"; Rule 3, "a blocking issue gets an auto-fix") are explicitly OVERRIDDEN for Phases 132, 133, and 134. Any real Kettle engine gap found while deriving, compiling, or smoke-testing a swept COMMUNITY2 library in Phases 132 or 133 is NOT in scope to fix under Rule 1 or Rule 3 — it gets disclosed as a Known gap in `docs/FEATURE_PARITY.md` and recorded in the owning phase's own closing evidence, classified by the 4-way failure taxonomy locked in `.planning/phases/131-foundation-candidate-lock-harness/131-ACCEPTANCE-TEMPLATE.md`, and left for a dedicated future fix milestone. Phase 134 discloses those findings and confirms zero engine fix in Thread A's diff; it fixes nothing either. Test-harness authoring (smoke-test code, Scala fixtures, probe wiring) is not an engine fix and stays in scope. This matches v0.15's own user-confirmed override (archived in `.planning/milestones/v0.15-ROADMAP.md`) and does not govern Threads B or C (Phases 135-141), where the standing conventions apply. A plan-checker or executor meeting a real engine gap in Phases 132-134 must not fall back to the standing auto-fix convention.

## Milestones

- ✅ **v0.1 Kotlin-to-Scala 3 TASTY Bridge** — Phases 1-10 (shipped 2026-08-28) — see
  [`.planning/milestones/v0.1-ROADMAP.md`](milestones/v0.1-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v0.2 Extended Kotlin Fidelity** — Phases 11-18 (SHIPPED 2026-09-04)
- ✅ **v0.3 Consumer-Side TASTY Generation** — Phases 19-24 (SHIPPED 2026-09-06)
- ✅ **v0.4 Build-Tool Delivery Beyond Gradle** — Phases 25-29 (SHIPPED 2026-09-09)
- ✅ **v0.5 Engine Hardening** — Phases 30-35 + 34.1 (SHIPPED 2026-09-12)
- ✅ **v0.6 Engine Gap Closure** — Phases 36-41 + 40.1 inserted (SHIPPED 2026-09-17)
- ✅ **v0.7 Docs & Test Speed** — Phases 42-48 (SHIPPED 2026-09-23)
- ✅ **v0.8 Suspend Function Support** — Phases 49-55 (SHIPPED 2026-09-25)
- ✅ **v0.9 Deferred-to-v2 Closure** — Phases 56-69 (SHIPPED 2026-10-01) — see
  [`.planning/milestones/v0.9-ROADMAP.md`](milestones/v0.9-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.10 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only)** — Phases 70-73 (SHIPPED 2026-10-08) —
  see [`.planning/milestones/v0.10-ROADMAP.md`](milestones/v0.10-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.11 Kotlin Version Matrix** — Phases 74-77 (SHIPPED 2026-10-09) — see
  [`.planning/milestones/v0.11-ROADMAP.md`](milestones/v0.11-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.12 Kotlin Reflect Support** — Phases 78-79 (SHIPPED 2026-10-10) — see
  [`.planning/milestones/v0.12-ROADMAP.md`](milestones/v0.12-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.13 Engine Bug Fixes** — Phases 80-82 (SHIPPED 2026-10-13) — see
  [`.planning/milestones/v0.13-ROADMAP.md`](milestones/v0.13-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.14 Fidelity Gap Closure** — Phases 83-88 (SHIPPED 2026-10-18) — see
  [`.planning/milestones/v0.14-ROADMAP.md`](milestones/v0.14-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.15 Community Build** — Phases 89-93 (SHIPPED 2026-10-20) — see
  [`.planning/milestones/v0.15-ROADMAP.md`](milestones/v0.15-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.16 Community Build Gap Fixes** — Phases 94-102 (SHIPPED 2026-10-24) — see
  [`.planning/milestones/v0.16-ROADMAP.md`](milestones/v0.16-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes** — Phases 103-107 (SHIPPED 2026-10-27) — see
  [`.planning/milestones/v0.17-ROADMAP.md`](milestones/v0.17-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary
- ✅ **v0.18 Kotlin Version Matrix Extension** — Phases 108-113 (SHIPPED 2026-11-04) — see
  [`.planning/milestones/v0.18-ROADMAP.md`](milestones/v0.18-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit** — Phases 114-122 (SHIPPED 2026-11-05) —
  see [`.planning/milestones/v0.19-ROADMAP.md`](milestones/v0.19-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v0.20 Idiomatic-Kotlin & Readability Refactor II** — Phases 123-130 (SHIPPED 2026-11-06) — see
  [`.planning/milestones/v0.20-ROADMAP.md`](milestones/v0.20-ROADMAP.md) for full phase details, and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary.
- ✅ **v0.21 Community Build Round 2 & v0.20 Residual Cleanup** — Phases 131-144, 146-147, 149-150, 153-154 (SHIPPED 2026-11-13) — see
  [`.planning/milestones/v0.21-ROADMAP.md`](milestones/v0.21-ROADMAP.md) for full phase details and
  [`.planning/MILESTONES.md`](MILESTONES.md) for the shipped summary. Moved out by user decision: Phase 151 to v0.23;
  Phases 145, 148, 152, 999.8, 999.9 and 999.10 to v0.24.
  <!-- phases: 131-144, 146-147, 149-150, 153-154 -->
- ✅ **v0.22 Repository Move & Rename** — Phases 155-158 (SHIPPED 2026-11-13; Phase 158 PARTIAL: ruleset, protection and
  scanning deferred to v1.0.0) — see [`.planning/milestones/v0.22-ROADMAP.md`](milestones/v0.22-ROADMAP.md) and
  [`.planning/MILESTONES.md`](MILESTONES.md).
  <!-- phases: 155-158 -->
- ✅ **v0.23 Unsupported Constructs to Zero** — Phase 151 (CLOSED PARTIAL 2026-11-17 by user decision `close-partial`; 9 of 18
  registry entries retired, 9 remain; UNSUP-ZERO-01 NOT ticked, carried forward as pending) — see
  [`.planning/milestones/v0.23-ROADMAP.md`](milestones/v0.23-ROADMAP.md) and [`.planning/MILESTONES.md`](MILESTONES.md).
  <!-- phases: 151 -->
- 📋 **v0.24 Public-Ready Documentation & Repository (PLANNED, scope approved 2026-11-14 by the user; phases 165-170 drafted 2026-11-14, no plans yet; drafted 2026-11-13)** — user
  request 2026-11-13: human-readable docs, a proper README, and the repository prepared to become public. Starts
  after v0.23. Measured 2026-11-13 as the starting point: `halotukozak/kettle` is private; `README.md` has 190 lines;
  `docs/` already holds ARCHITECTURE, MODULES, USAGE, COMPATIBILITY, FEATURE_PARITY, UNSUPPORTED_CONSTRUCTS,
  version-configuration, tasty-version-target, TEST_PINS, SUPPORT and CI (written for contributors and agents rather
  than first-time readers); the repository root has no `LICENSE`, `CONTRIBUTING`, `SECURITY` or `CODE_OF_CONDUCT`.
  Phase 145 (SCALA-NIGHTLY-01, three push Scala legs and the manual nightlies; moved here from v0.21 by the user 2026-11-13) is finished in this milestone: the nightly run proof and the bookkeeping. Phases moved here by the user 2026-11-13, in this order: 148 LINT-01 closure (plans 148-01..06 done; 148-07 and the CI proof remain, moved from v0.21); (152 CI wall-clock time moved on to milestone v0.29 CI Speed-Up, user decision 2026-11-13); then the tooling backlog items 999.8 stop requiring experimental Kotlin compiler flags in published modules; 999.9 scalafmt; 999.10 ktlint 2.0 bump (the earlier text said "1550", a typo for 999.10; Phase 155 is the v0.22 transfer and is already shipped) and empty unparseable list (late, so the alpha can settle; they run after the v0.22 rename and `.planning` purge, so the mass format touches the renamed tree once). Draft scope for the docs part: (1) a reader-first README (what Kettle is, a 5-minute example, install coordinates under the new
  `com.halotukozak` group, supported Kotlin and Scala versions, status and limits); (2) rewrite or split `docs/` into a
  guide for users versus internals for contributors, with the full Kotlin-feature list and what does not work and why
  (the earlier full-docs request); (3) licence choice and headers, `CONTRIBUTING`, `SECURITY`, `CODE_OF_CONDUCT`,
  issue and PR templates; (4) public-readiness audit: secrets and personal data in the tree and in history, internal
  paths and runner names in `ci.yml` and docs, third-party licence compatibility, a clean-clone build from scratch;
  (5) publishing coordinates only (Maven Central group `com.halotukozak`, Gradle plugin portal id
  `com.halotukozak.kettle`); the publishing CI itself is milestone v0.28 (user decision 2026-11-13). Flipping the repository to public is NOT part of this milestone: it is milestone v1.0.0 (user decision 2026-11-13). It happens only after 157 (history purge)
  and 155 (transfer) from v0.22, so `.planning/` and old hashes are never exposed. The user approves the final
  scope before `/gsd:new-milestone` runs.
  **Drafted phases (2026-11-14):** 165 README-01, 166 DOCS-SPLIT-01, 167 DOCS-FEATURES-01 (blocked on Phase 151), 168 REPO-FILES-01 (licence decided by the user 2026-11-15: Apache-2.0, so the licence blocker is cleared), 169 PUBLIC-AUDIT-01, 170 COORDS-01; requirements DOCS-01..DOCS-07 are listed under "v0.24 Requirements" before the Backlog. The order and blockers are in Phase Details.
  <!-- phases: 145, 148, 165, 166, 167, 168, 169, 170, 226, 999.8, 999.9, 999.10 -->
- 📋 **v0.25 Pins to Zero (PLANNED, scope approved to plan by the user 2026-11-14; drafted 2026-11-13)** — user request 2026-11-13: bring the
  number of pinned known gaps down to zero. Starts after v0.24 (the milestone order is the user's; it can be
  swapped). A pin is a test that locks behaviour which is not the target (convention in `docs/TEST_PINS.md`,
  marker `KNOWN-GAP: <reason>; flips when <condition>`). Measured 2026-11-13: 25 `KNOWN-GAP:` markers in Kotlin and
  Scala test sources plus 35 `knownGapReason=` keys in fixture `setup.properties` (60 greppable pins), and 18
  `@Disabled` tests (the Deep tests of 999.2, the sbt, Mill and scala-cli spikes of 999.4, and others) that are a
  second kind of open gap. Draft scope: (1) a fresh census that ties every pin and every `@Disabled` to its flip
  condition and to the unsupported construct or engine gap behind it; (2) group them by condition, since many flip
  with the same fix and most overlap with v0.23 (the unsupported constructs), so v0.23 should land first or the
  overlap be taken out of this milestone; (3) fix or delete each pin one by one, test-first: lift the gap and
  flip the assertion, or rule the case out as a documented intended negative (then it stops being a pin);
  (4) a guard that fails the build when a new pin or `@Disabled` appears without a marker, and a counter that
  reaches zero; (5) re-enable or replace the `@Disabled` tests of 999.2 (the Deep tests: design the fix early, implement after Phase 151 because it touches `RuntimeBackingSpec` and `Scala3TreePickler`; 999.4 moved to v0.29 by the user 2026-11-13). User decisions 2026-11-14 (DECISIONS-2026-11-14.md): "never" pins become documented intended negatives; upstream-blocked pins (scala/scala3#27176) get a separate counter; only small single-place mapper gaps get a fix phase (178-180), larger gaps go to a next-milestone list and the own-work budget is 0; Deep tests get both the pickler fix and a reduced depth with a growth-rate assertion; the `Weird name` case is refused early with a diagnostic. Phases 178-182 depend on Phase 177 (PR #64, the guard and budget file). The user approves the final scope
  before `/gsd:new-milestone` runs.
  <!-- phases: 999.2 -->
- 📋 **v0.26 Refactor, Cleanup & Idiomatic Kotlin III (PLANNED, scope approved to plan by the user 2026-11-14; drafted 2026-11-13)** — user
  request 2026-11-13: a future milestone for refactoring, code cleanup, removing duplicates, IntelliJ IDEA code
  inspection, idiomatic Kotlin, and removing reinvented wheels. Starts after v0.25; the order is the user's and can
  be swapped. Draft scope, building on the earlier sweeps (v0.19 production-ready audit, v0.20 refactor II) and on
  the items they left open: (1) a fresh IDEA inspection run over every module (the IDE integration was not
  reachable when this was drafted, so the inspection profile and the way to run it headless, for example
  `idea inspect`, are to be settled first) with findings triaged by severity and by module; (2) duplicate
  removal: the open code-duplication list (constants, type literals, `jvmOwnerIsStatic`, `URLClassLoader` use,
  fixture descriptions, Gradle probes) plus `AnnotationNode.value` deduplication and the `RuntimeBackingPass.kt`
  decomposition once the classfile/asm blocker clears; (3) reinvented wheels: hand-rolled helpers that the Kotlin
  stdlib, kotlinx libraries or JDK already provide, found by a census and replaced one by one; (4) idiomatic Kotlin: MOVED to milestone v0.30 (user
  decision 2026-11-13);
  (5) smaller functions and files, for example splitting `Scala3TreePickler.defDef`, and trimming comment prose;
  (6) the type-driven migration queue: MOVED to milestone v0.30 (value-class slice). Each slice is behaviour-preserving, proven the way 148-03..05 proved the ktlint format
  (javap parity and per-module test counts before and after). The user approves the final scope before
  `/gsd:new-milestone` runs.
  <!-- phases: 185, 186, 187, 188, 192 -->

- 📋 **v0.27 Repository Cleanup (PLANNED, scope approved to plan by the user 2026-11-14; drafted 2026-11-13)** — user request 2026-11-13: a
  thorough general cleanup of the repository: files that are not needed, and comments that refer to GSD, milestones,
  phases or rule IDs. Ordering note: it only pays off if it lands before the repository is made public (v0.24
  ships the public-ready docs and the user's go-public step), so the user may want to move it ahead of v0.24 or
  split a pre-public slice out; the order is the user's. Draft scope: (1) a census of tracked files with no
  consumer (stray `.gitkeep`, scratch and measurement artefacts, generated or duplicated fixtures, dead scripts,
  unused docs, orphaned resources) and removal one group at a time, each proven by a clean build and equal test
  counts; (2) GSD and planning residue in code, tests, docs, skills, `.gitignore`, CI and build scripts: phase
  numbers, requirement and rule IDs, `.planning/` paths, milestone labels (old v1.x/v2.x and new v0.x), "per
  Phase NN" citations, planning-doc links; the old-label rewrite from 157-04 is the first slice and the comment
  trimming of the earlier cleanup (item B of the refactor/naming audit) is folded in; (3) comment hygiene: keep
  only comments that explain a non-obvious why, drop narration and history; (4) repo hygiene: `.gitignore`
  audit, README/docs links, skills under `.claude/` that cite removed things, leftover branches, tags and
  worktrees, and a final grep gate that fails CI on `Phase \d+`, `.planning/` and milestone labels outside the
  allowed places. Behaviour-preserving; proven by javap parity and per-module test counts where code is touched.
  The user approves the final scope before `/gsd:new-milestone` runs.
  <!-- phases:  -->

- 📋 **v0.28 Publishing CI (PLANNED, scope approved to plan by the user 2026-11-14; drafted 2026-11-13)** — user request 2026-11-13: add CI
  publishing to the repository before v1.0.0, so the first public release is produced by a workflow, not by hand.
  Starts after v0.27 and ends before v1.0.0. Draft scope: (1) decide what is published and where: Maven Central for
  the library modules (`com.halotukozak:kettle-*`), the Gradle plugin portal for `com.halotukozak.kettle`, and which
  modules stay unpublished (consumer, testkit, showcase); (2) POM and plugin metadata (name, description, licence,
  SCM `halotukozak-com/kettle`, developers), sources and javadoc jars, signing; (3) a release workflow triggered by
  a `v*` tag (and a manual dispatch): version taken from the tag, full CI gate first, publish, then a GitHub
  release with notes; (4) a snapshot or dry-run path (`publishToMavenLocal`, staging repository, or a
  non-publishing rehearsal on a pull request) so the workflow is proven without a real release; (5) secrets and
  runners: signing key and portal credentials as repository or environment secrets, environment protection with a
  manual approval, and a decision on whether publishing runs on the self-hosted runners or on GitHub-hosted ones
  (credentials must never reach a runner that untrusted pull requests can use); (6) the tag policy: tags stay local
  until v1.0.0 and the first published tag is `v1.0.0`; rehearsals use pre-release or staging versions only. The
  user approves the final scope before `/gsd:new-milestone` runs. Reference, measured 2026-11-13 (user request: follow
  how the sibling repositories release): `made`, `mcodec`, `alpaca`, `commons`, `mrpc` and `regex` in `halotukozak-com`
  each carry `.github/workflows/publish.yml` triggered by `push: tags: ['v*']` plus `workflow_dispatch`, running on
  GitHub-hosted `ubuntu-latest` with `permissions: contents: read`, `actions/checkout` with `fetch-depth: 0` (the
  version comes from the tag) and a Temurin 21 setup. They publish to the Central Portal with the shared org secrets
  `SONATYPE_USERNAME`, `SONATYPE_PASSWORD`, `PGP_PRIVATE_KEY` and `PGP_PASSPHRASE` (Mill: `SonatypeCentralPublishModule`
  with the armoured key base64-encoded at run time and masked; `made`: `scala-cli publish`, plus a hand-made Central
  Portal bundle upload for Scala.js). The org `.github` repository holds `release.yml` (changelog config), `shared/`
  templates (`publish-mill.yml`, `ci.yml`, `mima.yml`, `docs.yaml`) and `sync-shared-config.yml`, so a Kettle
  `publish.yml` should start from `shared/` and be synced, not hand-written; `mima.yml` (binary compatibility) is a
  candidate companion once there is a published baseline. Kettle differences to settle: it is a Gradle build (the
  siblings are Mill or scala-cli), so the publishing plugin (the Central Portal-aware Gradle publish plugin, signing)
  is a Context7-checked choice; and the org secrets show `visibility: all` while the Kettle repo itself has none, so
  whether org secrets reach a private free-plan repo must be tested, and the publish job must run only on GitHub-hosted
  runners and only from tag or dispatch, never on a self-hosted runner or a pull request.
  <!-- phases:  -->

- 📋 **Parallel work rule (user, 2026-11-13)** — after v0.29, v0.23 (engine, Phase 151) runs in parallel with the CI and docs parts of v0.24 (145, 148-07, docs); the mass format (ktlint 2.0, scalafmt) and Phase 153 (zero warnings) wait for a window with no open engine PRs; the idiomatic-Kotlin, inline and value-class work (v0.26, v0.30) goes module by module after Phase 151, because it touches the same files; only isolated cleanups and analysis run alongside it.

- 📋 **v0.29 CI Speed-Up (PLANNED, scope APPROVED by the user 2026-11-15; drafted 2026-11-13)** — user request 2026-11-13: schedule
  it early, and make CI faster, possibly by not running every test on every change. Execution order: right after
  v0.22 and ahead of v0.23 (the number is only a label, assigned last so the 0.x tags and labels stay stable; the
  order is the user's). Phase 152 CI-COST-01 (self-hosted runner variable, reduced push matrix with a nightly full
  matrix, audited `paths-ignore`, job-minute tool; 5 plans, none executed) moves here from v0.24 as its first slice.
  Measured starting point: a full run is about 22 jobs (lint, build, `test-kt` for Kotlin 1.9 to 2.4, `test-plugin`,
  `test-rest`, `test-gradle-plugin`, `showcase`, three push Scala legs); the full local suite takes 50 to 60 minutes
  and `test-gradle-plugin` is about 13 minutes of summed test time. Draft scope: (1) wall-clock baseline from `gh run
  view` data per job and per run, so every later claim is measured; (2) selective test execution: map changed paths
  to the modules and test sets they can affect (Gradle's module dependency graph or affected-module detection, and a
  hand-written override table for non-obvious edges such as `kettle-testkit` and consumer fixtures), run the full
  matrix on `main`, on a nightly schedule and on `workflow_dispatch`, and only the affected subset on a pull request;
  a safety rule that anything touching `buildSrc`, `gradle/`, `ci.yml`, version pins or an unmapped path runs
  everything, and a periodic full run that proves the selection never hid a failure (the earlier rejection of
  path-filtering `test-rest` and `test-gradle-plugin`, recorded in Phase 152, is superseded only where the user
  confirms it when scoping); (3) the Phase 152 slices: the default Kotlin line per push or PR with all Kotlin lines nightly (the
  three push Scala legs stay: user decision 2026-11-13, recorded in Phase 152), docs-only changes costing nothing, `CI_RUNNER` override; (4) caching and parallelism: the Gradle
  build cache and the compile entries restored by the `build` gate, test sharding for the longest suites
  (`test-plugin`, `test-gradle-plugin`), JVM and fork settings, and the cost of the Maven mirror; (5) queue control (GitHub Actions has no job priority and the queue is only roughly FIFO; measured 2026-11-13: three self-hosted
  runners, three runs queued 36 jobs behind long `test-gradle-plugin` jobs): runner labels, for example one runner
  labelled `ci-fast` that takes only lint, `build`, `collect-reports` and pull-request jobs while the long suites
  use the rest, so a short job never waits behind a 13-minute one (labels work on the free plan, runner groups need a
  paid plan); `max-parallel` on matrices so one run cannot take every runner; `concurrency` with `cancel-in-progress`
  for work branches (kept off for `main`); and a decision on whether a scheduler such as actions-runner-controller
  is worth it; (6) fail-fast
  ordering (cheap lint and compile first, longest suites started as early as possible) and flaky-test handling
  (retry policy that does not hide real failures); (7) a CI-time guard in the docs (`docs/CI.md`) with the
  before and after numbers. Success is measured as median PR wall-clock and p90 main wall-clock before and after.
  **Decided 2026-11-15:** the scope above is approved in full, ordered in two stages: first the queue control (point 5), the wall-clock baseline (point 1) and the docs-only rule (part of point 3); then selective test execution (point 2), caching and sharding (point 4) and the rest, each only after the baseline exists. Zero skipped tests and the full matrix are counted on `main` and the nightly run; pull requests keep the reduced matrix.
  Phase 999.4 (re-enable the sbt, Mill and scala-cli spike tests and the Kotlin/Native probe in CI) joins this milestone by user decision 2026-11-13: launchers on the runners, the probe flag, and the slow suites as a nightly or labelled-runner job rather than every pull request.
  <!-- phases: 152, 160-163 -->

- 📋 **v0.30 Idiomatic Kotlin, Inline & Value Classes (PLANNED, scope approved to plan by the user 2026-11-14; drafted 2026-11-13)** — user
  request 2026-11-13: analyse and fix idiomatic Kotlin (the user left the definition and the list of fixes to the
  assistant), audit the use of `inline` and add more where it pays, audit the use of value classes and add more. Takes
  over item (4) idiomatic Kotlin and item (6) the type-driven migration queue from v0.26. Ordering note: value
  classes change JVM signatures (name mangling of functions that take them) and the published API, so this should land
  before v1.0.0 freezes the API; the order is the user's. Measured starting point 2026-11-13 over the 140 `src/main`
  Kotlin files (grep counts, comments and tests not separated, to be redone as a proper census in the first slice):
  `!!` 3; `requireNotNull`/`checkNotNull` 36; safe casts `as?` 33 and plain `as T` 24; `mutableListOf`/`mutableMapOf`/
  `mutableSetOf` 92 against `buildList`/`buildMap`/`buildSet` 17; `.let {` 106; `.forEach` 10; `else null` 8; `Pair<`/`to`
  60; `inline fun` 38; real value-class declarations 13 (8 ASM wrapper types in `AsmCode.kt`, `ParsingOptions`, `Type`,
  `QualifiedRef`, `NonEmptyString`, `ZipFile`); about 100 `String` parameters named name/owner/descriptor/internalName.
  Draft scope. Idiomatic Kotlin, assessed through these lenses, each with a census and a behaviour-preserving fix list:
  (a) nullability: `!!` and `requireNotNull` become smart casts, `?:` early returns or a sealed hierarchy where a
  field is set in only one variant (the open sealed-hierarchy items), `as?` chains become `when` with `is`, unchecked
  `as T` gets a refined type; (b) collections: manual `mutableListOf`+`add` loops become `map`/`flatMap`/`buildList` where
  that is plainer and stay a `for`+`if` where `continue`/`break` were removed (the standing style, not a blanket
  rewrite); (c) scope functions: `.let` only for null handling or a real scope, not as a local rename, `apply`/`also` only
  for configuration and side effects; (d) data modelling: `Pair`/`Triple` become named data classes, anonymous `object :`
  and `companion object` reviewed, exhaustive `when` over sealed types without a catch-all `else` (the `else -> error`
  sites checked one by one); (e) API shape: default and named arguments over overload families, one extension per
  concept, `internal` by default, explicit-API mode for the published modules, semantic helpers instead of raw flag
  tests (`isConstructor`-style, `AccessFlag` helpers); (f) immutability: `val` and read-only collections in signatures,
  no leaked `MutableList`; (g) tooling that keeps it: an IDEA inspection profile run headless, ktlint rules where they
  exist, and the compiler's own warnings (overlap with the test hygiene phase). Inline: an audit of the 38 `inline fun`s
  and of every non-inline higher-order function, with the rule that a function is inlined when it takes lambda parameters
  on a hot or allocation-sensitive path or needs `reified`, keeps a small body, marks `crossinline`/`noinline`
  correctly and puts `@PublishedApi` on what a public inline function touches; `inline` is removed where it only bloats
  bytecode (large body, no lambda parameter); each added or removed `inline` is justified by a bytecode-size or
  allocation measurement (`javap`, an allocation counter on the derivation path), not taste. Value classes: an audit of
  the 13 existing ones and a census of primitive and `String` parameters and fields that stand for a domain concept (JVM
  internal names, descriptors, method and field names, package names, qualified names, access flags, indices, ids,
  versions), folded together with the type-driven migration queue (14 core-model fields on `String`/`List`, about 3400
  sites, `Name`/`NonEmptyList`) into one ranked list; each candidate is judged for boxing (generics, nullable,
  collections and interface implementations box a value class), JVM name mangling of functions that take it, Java and
  reflection callers, and Kettle's own derivation of value classes; then added in small behaviour-preserving slices
  with javap parity and per-module test counts before and after (the 148-03..05 method). The user approves the final
  scope before `/gsd:new-milestone` runs.
  <!-- phases:  -->

- 📋 **v0.31 Documentation Site (PLANNED, scope approved 2026-11-14 by the user; phases 171-175 drafted 2026-11-14, 11 plans written)** — user request 2026-11-14: a pretty landing page and user-friendly documentation, built from `docs/guide/`. Decisions (user): generator Astro Starlight; hosting: CI builds the site and uploads a preview artifact now, deploy to GitHub Pages only after the repository goes public in v1.0.0 (the repository is private and Pages is unavailable on the Free plan for private repositories; nothing may be exposed meanwhile); licence Apache-2.0. Design: `site/` at the repository root, `docs/guide/` stays the single prose source (a tested sync script turns it into Starlight content, no committed copy), links validated at build time, a text scan keeps planning identifiers and private details out of the site, Lighthouse thresholds measured then enforced, a guarded `if: false` deploy job plus `site/DEPLOY.md` make the v1.0.0 switch-on mechanical. The README (Phase 165 plan 03) becomes short and links to the guide, and later to the site. Blockers: PR #60 (docs split) must be merged before 171-02; Phase 167 content joins the site by one table row once Phase 151 closes; Phase 165-03 and Phase 170 for the final README; the actual deploy is v1.0.0. Decided: contributor pages are NOT on the site; the docs job runs on `ubuntu-latest`. Starts after v0.24 closes its docs part (166), parallel to the engine milestones.
  **Drafted phases (2026-11-14):** 171 SITE-SCAFFOLD-01, 172 SITE-CONTENT-01, 173 SITE-LANDING-01, 174 SITE-CI-01, 175 SITE-QUALITY-01; requirements SITE-01..SITE-06 are listed under "v0.31 Requirements".
  Logo chosen 2026-11-16 (DECISIONS-2026-11-16-logo.md); it still has to land in the site (`kettle-logo.svg`, favicon, Open Graph image) and the README.
  <!-- phases: 171, 172, 173, 174, 175 -->

- 📋 **v0.32 Full Arrow Support (PLANNED, scope APPROVED by the user 2026-11-15; drafted 2026-11-15)** — user request 2026-11-15: Kettle supports Arrow 100%, meaning every Kotlin construct in the `io.arrow-kt` libraries derives to Scala 3 that compiles and runs. Measurement first: the 2026-11-15 census (`~/gsd-dashboard/arrow-failures.json`, `origin/main` f62c58ee1) covers only `arrow-core` and `arrow-fx-coroutines`, with 30 proof tests green. The current counts live in `~/gsd-dashboard/arrow-failures.json` (lane summaries and causes per lane; it is remeasured after PR #149 merges), not here, because numbers copied into this file go stale. Known causes (see the snapshot for counts): value class in direct position (plans 151-62, 151-64 exist), default-argument JVM collision (151-34), reified (151-65..69; 4 ClassTag variants throw at runtime, fix is PR #79), Kotlin annotation classes skipped (no plan), non-public value-class constructor (151-63, decided 2026-11-15), sealed child inside another class (151-22/45 nearest), extension property `errorOrNull` (no plan). NOT measured: the other `io.arrow-kt` modules (optics, resilience, fx-stm, suspendapp and others), scalac over the whole derived surface, Gradle/sbt/Mill on Arrow; unknown causes will appear there, so Phase 214 and the later plan lists are placeholders until Phases 205-206 report. Starts after the Phase 151 plans it references have run (v0.23); the order against other milestones is the user's. Phases 205-215 drafted 2026-11-15, plans written only for Phase 205 (205-01..04); requirements ARROW-01..ARROW-11 are under "v0.32 Requirements".
  **What "100% support" means (measurable):** (1) for every in-scope `io.arrow-kt` module at the pinned release, in the consumer lane and the plugin-source lane, refused = 0 and failed = 0, except declarations on one committed intended-negatives list that the user approved entry by entry; (2) `scalac -Werror` compiles the whole derived surface of each module, not only the members the tests exercise; (3) a real-JVM smoke call per module passes; (4) Gradle, sbt and Mill each derive Arrow; (5) the known-gap guard budget is unchanged; (6) a CI ratchet reads one JSON source and fails if any count rises.
  **Decided 2026-11-15:** (a) an `internal` Kotlin value-class constructor is mapped to `private[pkg]`, where `pkg` is the package of the declaring module (plan 151-63, Phase 211); (e) ONE Arrow release for every `io.arrow-kt` module, aligned (Phase 205 pin; Maven Central metadata of 2026-11-15 gives `2.3.0`, published 2026-10-26).
  **Pending user decisions:** (b) the in-scope module list and which artifacts are excluded (BOM, KSP and compiler plugins, Gradle plugin) after Phase 205; (c) the representation of Kotlin annotation classes in Scala 3 (Phase 210 plan 01); (d) the intended-negatives list, entry by entry; The user approved the milestone scope on 2026-11-15; the pending decisions below stay open until each phase needs them. Do not edit plans 151-65..69, 189-03, 200-06 from this milestone (the 2026-11-15 amendments to 189-03 and 151-63 were requested by the user outside it).
  **Drafted phases (2026-11-15):** 205 ARROW-MEASURE-01, 206 ARROW-MEASURE-02, 207 ARROW-VALUE-01, 208 ARROW-DEFAULT-01, 209 ARROW-REIFIED-01, 210 ARROW-ANNOT-01, 211 ARROW-CTOR-01, 212 ARROW-SEALED-01, 213 ARROW-EXTPROP-01, 214 ARROW-NEW-01 (placeholder), 215 ARROW-CLOSE-01. Order: measure, then clusters by count and dependency (207 before 211), then closure. Fix phases 207-213 can run in parallel with each other once 206 exists.
  <!-- phases: 205, 206, 207, 208, 209, 210, 211, 212, 213, 214, 215 -->

- 📋 **v0.33 Performance and Algorithmic Analysis (PLANNED, drafted 2026-11-16; scope approved by the user 2026-11-18)** — user request 2026-11-16: analyse performance and algorithms across Kettle as a whole, not only `DeepRecursiveFunction`. The trigger was the quadratic/cubic re-copy in `Scala3TreePickler.ownerReference` and `JvmErasure.internalNameOf` (backlog 999.2); reading `origin/main` on 2026-11-16 found the same per-level copy shape in a few other recursive sites (`RuntimeBackingSpecBuilders.kt` nested specs, `Scala3TreePickler.kt` type-parameter qualifier and wildcard bounds, `Scala3Tree.kt`), but those are bounded by nesting depth in real code, so recursion is one category among several. **Scope (areas to census):** (1) recursive sites (`DeepRecursiveFunction`, per-level copies); (2) collection and string algorithms in loops (list `+`, `toList`/`distinct`/`contains` in loops, `+=` on strings, repeated sorting); (3) data structures and lookups (linear scans where a map or index belongs, repeated symbol or name resolution); (4) I/O and metadata (repeated class-file, metadata or zip reads, classpath scanning, the derived-jar cache hit rate); (5) memory (retained model objects, peak heap on large inputs); (6) parallelism (per-unit emission, shared state, idle workers); (7) tool overhead (Gradle plugin configuration and task time, sbt and Mill plugin start-up, derivation start-up cost); (8) the runtime cost of the emitted Scala (extra boxing, forwarders, allocation per call) against the Kotlin original. **Principles:** measure first (growth-rate and allocation tests against input size, no committed timing tool; Phase 159 stays dropped); fix only what a measurement shows is superlinear or wasteful; every fix is test-first and keeps emitted bytes identical (SHA-256 pins, javap parity); a guard test keeps each fixed site from regressing.
  <!-- phases: 216, 217, 218, 219 -->
- 📋 **v0.34 kettle-runtime Expansion (PLANNED, drafted 2026-11-16; scope NOT yet approved)** — user request 2026-11-16: develop `kettle-runtime` (today about 130 lines of Scala: `Unit` conversions and extractor, `suspend`/`suspend2`/`suspend3`, `Future.toSuspend`, `CoroutineSuspended`), starting with an audit of what it should offer. Audit scope: how Scala code uses Kotlin collections today (`List`, `Set`, `Map`, `Sequence`, `Iterable`, `Array`: `map`/`flatMap`/extension ergonomics, conversions both ways), plus nullability, `Pair`/`Triple`, `Result`, ranges, lambdas and function types, and any other friction found in real consumers (arrow, ktor, kotlinx-html, kotest, koin). Prior art to review: the April 2026 `KotlinScalaConversion` typeclass (removed by the `reset all` commit 8342692b2) and `research/kettle-runtime-expansion-candidates.md` (coroutines-focused, written 2026-10-27, uses the old `dev.kettle` package). Every claim about what works today is verified with real Scala code before it is written down or published on the site. Phases 220-223.

- 📋 **v0.35 Suppress Removal (PLANNED, drafted 2026-11-18; scope NOT yet approved)** — user request 2026-11-18: an attempt to get rid of the `@Suppress` annotations in the code. Phase 192 left every remaining suppress justified under a one-way ceiling (`.github/suppress-budget.txt`); this milestone tries to remove the justified ones too, by fixing the cause instead of silencing it. **Approach:** (1) census of every remaining suppress by rule (`ForbiddenMethodCall` on `requireNotNull` is the largest group, then `UNCHECKED_CAST`, `UnusedReceiverParameter`, `DEPRECATION`, `SameReturnValue`, `RedundantSuspendModifier`), each classified as removable by a type or model change (for example sealed variants as in the Scala3SourceUnit split, a checked cast helper, a narrower API), removable by a config change (a per-file rule exemption in `.editorconfig` or `detekt.yml` where the rule is wrong for that file, as done for `NES`), or genuinely irremovable (interop with a Java or ASM API that forces it); (2) removal slices, test first, behaviour and emitted bytes unchanged, the budget lowered in the same change; (3) a closing census that records the final number and the reason for every suppress left. **Principles:** the budget only goes down; a suppress is removed by fixing the cause, not by moving it into a baseline or a broader exemption; a rule disabled globally needs a recorded user decision; no new suppress is introduced to remove another. Interacts with v0.30 (IDIOM-07 sealed variants already target the `requireNotNull` group) and the detekt baselines (their count may only shrink too). Phases 228-230.
  <!-- phases: 228, 229, 230 -->

- 📋 **v0.36 Repository Tidy-Up (PLANNED, drafted 2026-11-18; scope NOT yet approved)** — user request 2026-11-18: a further tidy of the repository: remove files that are not needed, Python scripts and other tooling nobody calls, classes and tests nothing uses, and protect the conventions with detekt so the clean state stays. **Relation to v0.27 (Repository Cleanup):** v0.27 covers tracked files without consumers and planning residue in comments; this milestone covers what v0.27 does not: dead code (classes, functions, test helpers, tests that duplicate another test or assert nothing), unused tooling scripts (`.github/scripts/*.py` and any script no workflow, build file or doc calls), and the detekt guards that keep it that way. Whatever v0.27 has already removed is not repeated; the census starts from `main` after v0.27. **Approach:** (1) census with evidence, each candidate proven unused by a reference search plus a build (nothing is removed on a name match alone): Kotlin and Scala classes and top-level functions with no reference outside their own file and tests, test files whose subject no longer exists, tests that duplicate another one (same fixture, same assertion), Python scripts and their tests not called by any workflow, and orphaned test resources and fixtures; (2) removal slices, one group each, build and test counts compared before and after (a removed test is listed by name and reason, never silently); (3) detekt guards for the conventions this tidy establishes, as config-only rules where possible (unused private members, unused parameters and imports are already enforced or owned by ktlint; add what the census shows is still missing, such as a rule or a CI script for unreferenced scripts), each added with the baseline ratchet so the count only goes down; (4) closing census and docs. **Principles:** evidence before deletion; a deleted test needs a stated reason and an equal or better covering test; no rule is added that the repository does not already satisfy or baseline; the `@Suppress` budget stays as v0.35 leaves it. Interacts with v0.35 (suppress removal) and v0.30 (idiomatic Kotlin): the order against them is the user's. Phases 231-234.
  <!-- phases: 231, 232, 233, 234 -->

- 📋 **v1.0.0 Public Release (PLANNED, scope APPROVED by the user 2026-11-15; drafted 2026-11-13)** — user decision 2026-11-13: making
  the repository public is its own milestone, and the version 1.0.0 is reserved for it. Starts after v0.24 (public-ready
  docs and repository), v0.27 if the cleanup is kept before it, and v0.28 (publishing CI); every 0.x milestone is a pre-public one.
  Draft scope: (1) the pre-public checklist run one last time (secrets and personal data in the tree and in history,
  `LICENSE` present, `.planning/` absent from every ref, no internal runner names or paths); (2) the user flips
  `halotukozak-com/kettle` to public (the user's own action, never done by an agent); (3) the settings that need a
  public repository, deferred from Phase 158-03: ruleset or branch protection on `main` (required CI, no force-push,
  PR-only), secret scanning and push protection, auto-merge, plus the Actions review (allow-list, SHA pinning of
  `uses:`, workflow token permissions); (4) publish tag `v1.0.0` and the first release through the v0.28 publishing CI; (5) post-release checks: clean-clone build from the public URL, CI on
  a first outside-style PR, Renovate and Dependency Dashboard. Dependabot security updates stay off (user decision
  2026-11-13). **Decided 2026-11-15:** scope approved; the pre-public checklist also covers a scrub of internal identifiers in test-resource baseline logs (for example `ARROW-COVERAGE-BASELINE.md`), and the settings that need a public repository stay after the user flips it.
  <!-- phases:  -->
## Phases

<details>
<summary>✅ v0.1 Kotlin-to-Scala 3 TASTY Bridge (Phases 1-10) — SHIPPED 2026-08-28</summary>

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
`.planning/milestones/v0.1-ROADMAP.md`](milestones/v0.1-ROADMAP.md).

</details>

<details>
<summary>✅ v0.2 Extended Kotlin Fidelity (Phases 11-18) — SHIPPED 2026-09-04</summary>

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
`.planning/milestones/v0.2-ROADMAP.md`](milestones/v0.2-ROADMAP.md).

</details>

<details>
<summary>✅ v0.3 Consumer-Side TASTY Generation (Phases 19-24) — SHIPPED 2026-09-06</summary>

- [x] Phase 19: Consumer-Side Feasibility Spike (4/4 plans) — completed 2026-09-04 (GO verdict)
- [x] Phase 20: Core v0.1 Surface Parity from a Plain Jar (7/7 plans) — completed 2026-09-05
- [x] Phase 21: Data / Enum / Sealed + Derived-Jar Assembly (6/6 plans) — completed 2026-09-05
- [x] Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy (7/7 plans) — completed 2026-09-05
- [x] Phase 23: Gradle Artifact-Transform Delivery + Caching (5/5 plans) — completed 2026-09-06
- [x] Phase 24: Arrow Plain-Jar Validation + v0.2 Fidelity Reach (7/7 plans) — completed 2026-09-06 (CVALID-01/02 +
  CPARITY-06 closed here — the milestone's falsifiable acceptance bar)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.3-ROADMAP.md`](milestones/v0.3-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.3-MILESTONE-AUDIT.md`](milestones/v0.3-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v0.4 Build-Tool Delivery Beyond Gradle (Phases 25-29) — SHIPPED 2026-09-09</summary>

- [x] Phase 25: Shared Consumer-Support Extraction (3/3 plans) — completed 2026-09-07
- [x] Phase 26: Foundation Spikes — sbt/Mill Scope-Lock (5/5 plans) — completed 2026-09-07
- [x] Phase 27: sbt Delivery (5/5 plans) — completed 2026-09-08
- [x] Phase 28: Mill Delivery (6/6 plans) — completed 2026-09-09
- [x] Phase 29: scala-cli — Honest Answer (3/3 plans) — completed 2026-09-09

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.4-ROADMAP.md`](milestones/v0.4-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.4-MILESTONE-AUDIT.md`](milestones/v0.4-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v0.5 Engine Hardening (Phases 30-35 + 34.1) — SHIPPED 2026-09-12</summary>

- [x] Phase 30: Corrupted Classfile — Root-Cause & Fix (4/4 plans) — completed 2026-09-09
- [x] Phase 31: Data Object Derivation (6/6 plans) — completed 2026-09-09
- [x] Phase 32: RequestBody Fidelity — ByteArray & Abstract (6/6 plans) — completed 2026-09-10
- [x] Phase 33: Multi-File-Class Facade Merging (6/6 plans) — completed 2026-09-10
- [x] Phase 34: Milestone Acceptance — Real-Library Showcase (5/5 plans) — completed 2026-09-11
- [x] Phase 34.1: A1 Tag-Confusion Family Fix (INSERTED) (8/8 plans) — completed 2026-09-12
- [x] Phase 35: Scala 3.9 LTS Matrix Bump (6/6 plans) — completed 2026-09-12

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.5-ROADMAP.md`](milestones/v0.5-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.5-MILESTONE-AUDIT.md`](milestones/v0.5-MILESTONE-AUDIT.md).

</details>

<details>
<summary>✅ v0.6 Engine Gap Closure (Phases 36-41 + 40.1 inserted) — SHIPPED 2026-09-17</summary>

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
`.planning/milestones/v0.6-ROADMAP.md`](milestones/v0.6-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.6-MILESTONE-AUDIT.md`](milestones/v0.6-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — two new, unassigned engine findings surfaced for the next milestone's scoping).

</details>

<details>
<summary>✅ v0.7 Docs & Test Speed (Phases 42-48) — SHIPPED 2026-09-23</summary>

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
`.planning/milestones/v0.7-ROADMAP.md`](milestones/v0.7-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.7-MILESTONE-AUDIT.md`](milestones/v0.7-MILESTONE-AUDIT.md) (status: passed, 11/11
requirements Validated — the tech-debt-driven SPEED-04/05 gap the first audit found honestly Pending was
closed by Phases 47/48 before this milestone shipped).

</details>

<details>
<summary>✅ v0.8 Suspend Function Support (Phases 49-55) — SHIPPED 2026-09-25</summary>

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
`.planning/milestones/v0.8-ROADMAP.md`](milestones/v0.8-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.8-MILESTONE-AUDIT.md`](milestones/v0.8-MILESTONE-AUDIT.md) (status: tech_debt, no
critical blockers — 8/8 requirements Validated; tech debt carried forward: a disclosed out-of-scope
`kettle-runtime` Unit-boxing gap, a confirmed-harmless `JvmErasure.overloadKey` latent trap, and an
out-of-pipeline network-outage-class gate finding on the LTS leg).

</details>

<details>
<summary>✅ v0.9 Deferred-to-v2 Closure (Phases 56-69, with 62.1/62.2 inserted) — SHIPPED 2026-10-01</summary>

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
`.planning/milestones/v0.9-ROADMAP.md`](milestones/v0.9-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.9-MILESTONE-AUDIT.md`](milestones/v0.9-MILESTONE-AUDIT.md) (status: gaps_found,
20/24 requirements Validated — `COROUTINES-02/03/04` engineering-complete but gate-Pending on an external
Maven Central rate-limit condition, `BOUNDS-02` method-level half a pre-existing open scope decision; neither
is a new engineering gap, so the milestone completed with both recorded as known gaps rather than forcing a
tick or a gap-closure phase).

</details>

<details>
<summary>✅ v0.10 Kotlin Multiplatform `expect`/`actual` (JVM-actual-only) (Phases 70-73) — SHIPPED 2026-10-08</summary>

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
`.planning/milestones/v0.10-ROADMAP.md`](milestones/v0.10-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.10-MILESTONE-AUDIT.md`](milestones/v0.10-MILESTONE-AUDIT.md) (status: passed, 7/7
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v0.11 Kotlin Version Matrix (Phases 74-77) — SHIPPED 2026-10-09</summary>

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
`.planning/milestones/v0.11-ROADMAP.md`](milestones/v0.11-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.11-MILESTONE-AUDIT.md`](milestones/v0.11-MILESTONE-AUDIT.md) (status: passed, 18/18
requirements Validated, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v0.12 Kotlin Reflect Support (Phases 78-79) — SHIPPED 2026-10-10</summary>

- [x] Phase 78: KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation (2/2 plans) — completed
  2026-10-09, KREFLECT-01/02/03 Complete (mapper fix mirrored on a second, independently-discovered
  generation-path layer; both-path and present/absent-jar boundary acceptance tests)
- [x] Phase 79: Documentation Corrections (1/1 plan) — completed 2026-10-10, KREFLECT-04/05 Complete
  (docs/USAGE.md kotlin-reflect section; docs/FEATURE_PARITY.md row corrected via surgical git-blob commit
  preserving the project owner's unrelated uncommitted edit)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.12-ROADMAP.md`](milestones/v0.12-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.12-MILESTONE-AUDIT.md`](milestones/v0.12-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring).

</details>

<details>
<summary>✅ v0.13 Engine Bug Fixes (Phases 80-82) — SHIPPED 2026-10-13</summary>

- [x] Phase 80: Lens Companion-Factory Construction Fix (3/3 plans) — completed 2026-10-11, PATHOF-01 Complete
- [x] Phase 81: JSON Any-Candidate-Completion Crash Fix (4/4 plans) — completed 2026-10-12, JSONCOMPLETION-01 Complete
- [x] Phase 82: Arrow Package-Facade Overload-Matching Fix (4/4 plans) — completed 2026-10-13, ARROWFACADE-01 Complete (SC1 original four-symptom wording corrected to the one confirmed match; the other three recorded as distinct, measured `docs/FEATURE_PARITY.md` gaps)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.13-ROADMAP.md`](milestones/v0.13-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.13-MILESTONE-AUDIT.md`](milestones/v0.13-MILESTONE-AUDIT.md) (status: tech_debt, 3/3
requirements satisfied, zero critical gaps, zero orphaned requirements, zero broken cross-phase wiring — a
combined real-JVM acceptance run across all three phases' own suites confirmed no cross-phase interaction
regression).

</details>


<details>
<summary>✅ v0.14 Fidelity Gap Closure (Phases 83-88) — SHIPPED 2026-10-18</summary>

- [x] Phase 83: Value-Class Position Reach (3/3 plans) — completed 2026-10-16, VALCLASS-09/VALCLASS-11 Complete
- [x] Phase 84: Value-Class Member/Property/Ctor-Param Reach (4/4 plans) — completed 2026-10-16, VALCLASS-13 Complete
- [x] Phase 85: Bounded Vararg Element Erasure (2/2 plans) — completed 2026-10-16, VARARG-02 Complete
- [x] Phase 86: Nothing-to-Void Erasure (2/2 plans) — completed 2026-10-17, ERASURE-02 Complete
- [x] Phase 87: Default-Argument Arbitrary-Subset Omission (3/3 plans) — completed 2026-10-17, DEFARG-06 Complete
- [x] Phase 88: Raise DSL & kotlin.Result Direct-Position Reach (4/4 plans) — completed 2026-10-18, RAISE-01/VALCLASS-12 Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.14-ROADMAP.md`](milestones/v0.14-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.14-MILESTONE-AUDIT.md`](milestones/v0.14-MILESTONE-AUDIT.md) (status: passed, 8/8
requirements satisfied, 6/6 phases, zero critical cross-phase gaps, Nyquist-compliant — a real, cache-cleared
end-to-end re-derivation of `arrow-core-jvm:2.2.3` with all six phases' fixes together passes 22/22
`ArrowConsumerProofTest` methods, including an explicit "zero runtime-backing skips" assertion).

</details>

<details>
<summary>✅ v0.15 Community Build (Phases 89-93) — SHIPPED 2026-10-20</summary>

- [x] Phase 89: Foundation, Candidate Lock & Harness (2/2 plans) — completed 2026-10-18, COMMUNITY-01/02 Complete
- [x] Phase 90: Sweep Wave 1 — JSON & Reflective-Construction Diversity (6/6 plans) — completed 2026-10-19, COMMUNITY-03/04/05/06 Complete (PARTIAL/PARTIAL/BLOCKED/PARTIAL)
- [x] Phase 91: Sweep Wave 2 — Collections, Logging, HTML DSL & the Reified-Generics Boundary (5/5 plans) — completed 2026-10-19, COMMUNITY-07/08/09/10 Complete (PARTIAL/PARTIAL/PARTIAL/PARTIAL)
- [x] Phase 92: Sweep Wave 3 — Coroutines & Datetime Re-confirmation (3/3 plans) — completed 2026-10-20, COMMUNITY-11/12 Complete (FULL PASS/FULL PASS)
- [x] Phase 93: Closing — Disclosure, Full Collision Check & Blanket Gate (2/2 plans) — completed 2026-10-20, COMMUNITY-13 Complete (CONFIRMED)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.15-ROADMAP.md`](milestones/v0.15-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.15-MILESTONE-AUDIT.md`](milestones/v0.15-MILESTONE-AUDIT.md) (status: passed, 13/13
requirements satisfied, 5/5 phases, zero critical cross-phase gaps, Nyquist-compliant — a milestone-wide,
2-source-independent zero-engine-fix check across the whole `b95c2945..HEAD` range found exactly 3
pre-existing-bug-fix commits and zero sweep-disclosure fixes). 12 real Kettle engine gaps disclosed in
`docs/FEATURE_PARITY.md` per the milestone's binding Rule-1/Rule-3 scope override — not fixed in-milestone,
by design.

</details>

<details>
<summary>✅ v0.16 Community Build Gap Fixes (Phases 94-102) — SHIPPED 2026-10-24</summary>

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
`.planning/milestones/v0.16-ROADMAP.md`](milestones/v0.16-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.16-MILESTONE-AUDIT.md`](milestones/v0.16-MILESTONE-AUDIT.md) (status: tech_debt,
12/12 requirements satisfied, 9/9 phases verified, zero critical cross-phase gaps, 9/9 Nyquist-compliant —
one disclosed, non-blocking tech-debt item, `ArrowModuleCompileSmokeTest`'s Arrow coverage ratchet baseline
stale by one (34 vs. measured 33) after Phase 102's merge fix correctly consolidated a genuine pre-existing
collision in Arrow's own vendored `arrow.atomic` module, plus five kotlinx-html residuals explicitly scoped
out of Phase 102 itself). Closed 10 of the 12 real Kettle engine gaps v0.15's Community Build sweep disclosed
in Phases 90-92; the remaining two (`jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s
mangled-method reachability) are permanent boundaries, not Kettle gaps, per `REQUIREMENTS.md`'s own Scope
Note.

</details>

<details>
<summary>✅ v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes (Phases 103-107) — SHIPPED 2026-10-27</summary>

- [x] Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix (3/3 plans) — completed 2026-10-24, HTMLDSL-03 Complete
- [x] Phase 104: kotlinx-html — HTML-Receiver Constructor Parameter Mismatch Fix (4/4 plans) — completed 2026-10-24, HTMLDSL-06 Complete
- [x] Phase 105: kotlinx-html — Property/Function Name-Split Resolution or Disclosure (2/2 plans) — completed 2026-10-25, HTMLDSL-05 Complete
- [x] Phase 106: kotlinx-html — html/FIDELITY-01 Curried-Call-Shape Mechanism (Research-Gated) (4/4 plans) — completed 2026-10-26, HTMLDSL-04 Complete (narrowed, pre-authorized)
- [x] Phase 107: kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) (2/2 plans) — completed 2026-10-26, DATETIME-01 Complete (confirmed non-defect)

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.17-ROADMAP.md`](milestones/v0.17-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.17-MILESTONE-AUDIT.md`](milestones/v0.17-MILESTONE-AUDIT.md) (status: passed, 5/5
requirements satisfied, 5/5 phases independently verified — this milestone's first-ever fresh `gsd-verifier`
pass on every phase — zero critical cross-phase gaps, 5/5 Nyquist-compliant. One disclosed, non-blocking
tech-debt item: no test exercises the specific intersection of Phase 106's trailing-block overload shape and
Phase 105's cross-file merge). Closed all 5 real Kettle engine gap residuals Phase 102 itself disclosed but
deliberately did not fix in v0.16, each reaching far beyond its originally-measured scope once fixed.

</details>

<details>
<summary>✅ v0.18 Kotlin Version Matrix Extension (Phases 108-113) — SHIPPED 2026-11-04</summary>

- [x] Phase 108: Stale-Docs Correctness Fix (1/1 plans) — completed 2026-11-03, KTMATRIX-08 Validated
- [x] Phase 109: Kotlin 2.4.x Freeze (1/1 plans) — completed 2026-11-04, KTMATRIX-01 Validated
- [x] Phase 110: Kotlin 2.1.x Line + Gradle-Wiring Parametrization (4/4 plans) — completed 2026-11-04, KTMATRIX-02/05 Validated
- [x] Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision (3/3 plans) — completed 2026-11-04, KTMATRIX-03 Validated
- [x] Phase 112: Kotlin 2.3.x Line (4/4 plans) — completed 2026-11-04, KTMATRIX-04 Validated
- [x] Phase 113: CI + Docs Wrap-Up (3/3 plans) — completed 2026-11-04, KTMATRIX-06/07/09 Validated

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.18-ROADMAP.md`](milestones/v0.18-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.18-MILESTONE-AUDIT.md`](milestones/v0.18-MILESTONE-AUDIT.md) (status: passed, 9/9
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
<summary>✅ v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit (Phases 114-122) — SHIPPED 2026-11-05</summary>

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
`.planning/milestones/v0.19-ROADMAP.md`](milestones/v0.19-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.19-MILESTONE-AUDIT.md`](milestones/v0.19-MILESTONE-AUDIT.md) (status: passed, 19/19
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
<summary>✅ v0.20 Idiomatic-Kotlin & Readability Refactor II (Phases 123-130) — SHIPPED 2026-11-06</summary>

- [x] Phase 123: Test-Fixture & Production Duplication Cleanup (4/4 plans) — completed 2026-11-05, DEDUP-01/DEDUP-02/DEDUP-04 Complete
- [x] Phase 124: Model & Mapper Core Duplication Cleanup (3/3 plans) — completed 2026-11-05, DEDUP-03/DEDUP-07/DEDUP-08 Complete
- [x] Phase 125: Scala3TypeRef Sealed-Hierarchy Remodel (4/4 plans) — completed 2026-11-05, INVARIANT-01 Complete
- [x] Phase 126: Callback-Hell Reduction (5/5 plans) — completed 2026-11-06, CALLBACK-01/02/03/04/05 Complete
- [x] Phase 127: Remaining requireNotNull/!!/require() Invariant Fixes (5/5 plans) — completed 2026-11-06, INVARIANT-02/03/04/05 Complete
- [x] Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup (4/4 plans) — completed 2026-11-06, DEDUP-05/DEDUP-06/BUILD-01/HELPER-01/COMMENT-01 Complete
- [x] Phase 129: RuntimeBackingPass.kt Decomposition (3/3 plans) — completed 2026-11-06, DECOMP-01 Complete
- [x] Phase 130: Milestone Closure — Scope Guard & Validation (2/2 plans) — completed 2026-11-06, whole-milestone gate zero regressions, 22/22 requirements Complete

Full goals, requirements, success criteria and plan lists: [
`.planning/milestones/v0.20-ROADMAP.md`](milestones/v0.20-ROADMAP.md). Milestone audit: [
`.planning/milestones/v0.20-MILESTONE-AUDIT.md`](milestones/v0.20-MILESTONE-AUDIT.md) (status: tech_debt,
22/22 requirements satisfied, 8/8 phases independently verified via retroactive `gsd-verifier` passes, zero
critical cross-phase gaps). A continuation of v0.19's refactor line run with multiple parallel agents:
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

<details>
<summary>✅ v0.21 Community Build Round 2 & v0.20 Residual Cleanup (Phases 131-144, 146-147, 149-150, 153-154) — SHIPPED 2026-11-13</summary>

Full phase details: [`milestones/v0.21-ROADMAP.md`](milestones/v0.21-ROADMAP.md); audit (tech_debt):
[`milestones/v0.21-MILESTONE-AUDIT.md`](milestones/v0.21-MILESTONE-AUDIT.md).

</details>

### Phases carried out of v0.21 (not shipped; details under Phase Details)

- [x] **Phase 145: SCALA-NIGHTLY-01** (v0.24) — three push Scala legs and manual nightlies; all five plans done, nightly run recorded (2026-11-14).
- [x] **Phase 148: LINT-01** (v0.24) — ktlint in CI; all seven plans done, `lint` job green on main (run of 2026-11-14 09:05, 95a8f604).
- [x] **Phase 151: UNSUP-ZERO-01** (v0.23) — minimize the UnsupportedConstruct registry to zero. Closed PARTIAL 2026-11-17 (user decision `close-partial`): 9 of 18 entries retired, 9 remain (open b lifts, user-deferred reified, unproven c shapes); UNSUP-ZERO-01 NOT ticked; see 151-CLOSURE.md, 151-REGISTRY-AUDIT.md and 151-FOLLOWUPS.md.
- [ ] **Phase 152: CI-COST-01** (v0.29) — CI wall-clock time.

### Phases drafted for v0.24 (2026-11-14)

- [x] **Phase 165: README-01** (v0.24) — reader-first README.
- [x] **Phase 166: DOCS-SPLIT-01** (v0.24) — docs split into a user guide and contributor internals; all four plans done, the split is on main (docs/guide, docs/contributing; 9da19efe1).
- [ ] **Phase 167: DOCS-FEATURES-01** (v0.24) — full Kotlin-feature list and the not-working register (blocked on Phase 151).
- [ ] **Phase 168: REPO-FILES-01** (v0.24) — LICENSE (Apache-2.0, decided 2026-11-15), CONTRIBUTING, SECURITY, CODE_OF_CONDUCT, templates.
- [ ] **Phase 169: PUBLIC-AUDIT-01** (v0.24) — public-readiness audit.
- [ ] **Phase 170: COORDS-01** (v0.24) — publishing coordinates.
- [ ] **Phase 226: KTLINT-02** (v0.24) — bump ktlint 1.8.0 to 2.0.0-ALPHA-4 and empty `config/ktlint/unparseable.txt` (195 files today); drafted 2026-11-18, supersedes backlog 999.10; the bump itself waits for the window after Phase 151 closes (user decision 2026-11-15, `alpha-after-151`); only plan 226-01 (spike) may run earlier.

- [ ] **Phase 171: SITE-SCAFFOLD-01** (v0.31) — Astro Starlight scaffold and the docs-to-site sync.
- [ ] **Phase 172: SITE-CONTENT-01** (v0.31) — guide content, sidebar and the broken-link gate.
- [ ] **Phase 173: SITE-LANDING-01** (v0.31) — the landing page (design contract, page, visual check).
- [ ] **Phase 174: SITE-CI-01** (v0.31) — docs-site workflow, preview artifact, guarded deploy job.
- [ ] **Phase 175: SITE-QUALITY-01** (v0.31) — Lighthouse gate, exposure guard, short README hook-up.
- [x] **Phase 177: PINS-CENSUS-01** - Census refresh and known-gap guard
- [x] **Phase 178: PINS-IFACE-01** - Interface static forwarders and delegated generic setters
- [x] **Phase 179: PINS-CTOR-01** - Reduced-arity companion apply
- [x] **Phase 180: PINS-COMPANION-01** - Companion-nested types and real-class names
- [ ] **Phase 181: PINS-NEGATIVES-01** - Intended negatives and the zero gate
- [x] **Phase 182: PINS-DEEP-01** - Deep nested-object tests (backlog 999.2)
- [x] **Phase 185: REFAC3-CENSUS-01** (v0.26) — inspection and metrics census, conflict map against Phase 151.
- [x] **Phase 186: REFAC3-DEDUP-01** (v0.26) — remove duplicate helpers and literals; both plans done, PR #136 merged 2026-11-17.
- [x] **Phase 187: REFAC3-WHEELS-01** (v0.26) — replace reinvented wheels; both plans done, PR #138 merged 2026-11-17.
- [ ] **Phase 188: REFAC3-SPLIT-01** (v0.26) — smaller functions and files (blocked on Phase 151; RuntimeBackingPass.kt also on classfile/asm).
- [x] **Phase 192: REFAC3-SUPPRESS-01** (v0.26) — done 2026-11-17 (PR #165 merged): every suppress removed or justified, guard with a ratchet at 19 (after PRs #55 and #64; max-line-length batches wait for the blocker PRs listed in its context).
- [ ] **Phase 189: CLEAN-FILES-01** (v0.27) — remove files without consumers (after Phases 166-167 for docs/).
- [ ] **Phase 190: CLEAN-RESIDUE-01** (v0.27) — planning residue and comment hygiene.
- [ ] **Phase 191: CLEAN-GATE-01** (v0.27) — repository hygiene and the grep gate.
- [ ] **Phase 195: PUBLISH-01** (v0.28) — release version from a tag, sources and javadoc jars, checker extended.
- [ ] **Phase 196: PUBLISH-02** (v0.28) — signing, upload mechanism decision, inert remote targets (user checkpoints).
- [ ] **Phase 197: PUBLISH-03** (v0.28) — workflow safety checker, PR dry run, tag-gated release workflow (user checkpoint).
- [ ] **Phase 198: PUBLISH-04** (v0.28) — staged rehearsal and release runbook (user checkpoints).
- [x] **Phase 199: IDIOM-01** (v0.30) — census script, baseline and ranked list; both plans done, ranked list approved by the user 2026-11-14.
- [x] **Phase 200: IDIOM-02** (v0.30) — idiom slices per module group; all six plans done, PRs #139, #140 and #142 merged 2026-11-17.
- [x] **Phase 201: IDIOM-03** (v0.30) — inline audit with measurements; both plans done, PR #155 merged, main green at 96d9eb1d 2026-11-17.
- [x] **Phase 202: IDIOM-04** (v0.30) — value-class audit, ranked candidates, pilot; both plans done, pilot PR #177 merged 2026-11-18.
- [ ] **Phase 203: IDIOM-05** (v0.30) — value-class and Name batches.
- [ ] **Phase 204: IDIOM-06** (v0.30) — idiom guard, explicit API mode, closing census.
- [x] **Phase 205: ARROW-MEASURE-01** (v0.32) — extend the census to every `io.arrow-kt` module from Maven metadata.
- [ ] **Phase 206: ARROW-MEASURE-02** (v0.32) — scalac over the whole derived surface, JVM smoke per module, Gradle/sbt/Mill on Arrow, dashboard JSON as ratchet source.
- [ ] **Phase 207: ARROW-VALUE-01** (v0.32) — value class in direct position (existing plans 151-62, 151-64).
- [ ] **Phase 208: ARROW-DEFAULT-01** (v0.32) — default-argument JVM-signature collision (existing plan 151-34).
- [ ] **Phase 209: ARROW-REIFIED-01** (v0.32) — reified type parameters (existing plans 151-65..69, PR #79).
- [ ] **Phase 210: ARROW-ANNOT-01** (v0.32) — Kotlin annotation classes (no plan yet, design first).
- [ ] **Phase 211: ARROW-CTOR-01** (v0.32) — non-public value-class constructor (151-63, decided 2026-11-15: `private[pkg]`; depends on 207).
- [ ] **Phase 212: ARROW-SEALED-01** (v0.32) — sealed child declared inside another class.
- [x] **Phase 213: ARROW-EXTPROP-01** (v0.32) — extension properties in general (getter `def value`, setter `def value_=`, generic receivers such as `Atomic<T>.value`, plus `errorOrNull`), measured first, then derived and callable from Scala.
- [ ] **Phase 214: ARROW-NEW-01** (v0.32) — PLACEHOLDER: causes the extended census finds (plans after Phases 205-206).
- [ ] **Phase 235: ARROW-REPAIR-01** (v0.32) — repair the causes found by the first full Arrow surface measurement; plans 235-01..08.
- [ ] **Phase 215: ARROW-CLOSE-01** (v0.32) — zero refusals on every lane, ratchet guard, docs.
- [ ] **Phase 216: PERF-CENSUS-01** (v0.33) — census of recursive sites, collection and string loops, lookups, I/O, memory, parallelism, tool overhead and emitted-code cost, with measurements.
- [ ] **Phase 217: PERF-FIX-01** (v0.33) — fix the sites the census proves superlinear, test first, bytes unchanged.
- [ ] **Phase 218: PERF-ALGO-01** (v0.33) — algorithmic review of the whole derivation pipeline on large inputs (module size, class count, member count).
- [ ] **Phase 219: PERF-GUARD-01** (v0.33) — guards for the fixed sites, docs, closure.
- [x] **Phase 220: RUNTIME-AUDIT-01** (v0.34) — audit of Scala-Kotlin interop friction with real Scala code, gap list with consumer evidence.
- [x] **Phase 221: RUNTIME-DESIGN-01** (v0.34) — ranked proposals and prior-art review (user checkpoint: which features go in).
- [ ] **Phase 222: RUNTIME-BUILD-01** (v0.34) — Flow helpers, collection converters and the narrowed Unit given, each test first against a derived real jar.
- [ ] **Phase 224: IDIOM-07** (v0.30) — split `Scala3SourceUnit` into sealed variants so `RuntimeBackingSpec` needs no `requireNotNull` (user decision 2026-11-17: own phase; about 218 test constructions plus 4 production (measured 2026-11-18; the earlier figure of about 2750 was wrong), not behaviour-neutral; NOT planned yet, check conflicts with Phase 151 first).
  Plans: 5 plans, start only after Phase 203 plans 03, 03b, 03c, 04a, 04 and 05 are merged
  - [ ] 224-01-PLAN.md — sealed `Scala3SourceUnit` with three variants, transitional factory, mapper builds variants (wave 1)
  - [ ] 224-02-PLAN.md — `RuntimeBackingSpecBuilders`, `Scala3TastyEmitter` and `Scala3TreePickler` read variants, unwraps removed (wave 2)
  - [ ] 224-03-PLAN.md — migrate the four largest emitter test files, about 110 constructions (wave 2)
  - [ ] 224-04-PLAN.md — migrate the remaining about 108 test constructions (wave 2)
  - [ ] 224-05-PLAN.md — delete the transitional factory, closing census (wave 3)
- [ ] **Phase 223: RUNTIME-CLOSE-01** (v0.34) — docs, site block for `kettle-runtime`, closure.
- [ ] **Phase 225: REIFIED-TYPEOF-01** (v0.32) — support `typeOf<T>()` and the other marker-bearing reified functions (user decision 2026-11-17; supersedes "typeOf stays refused"): spike first, then a macro-derived `KType[T]` given and a rewrite of the TYPE_OF marker.
- [ ] **Phase 228: SUPPRESS-CENSUS-01** (v0.35) — census of every remaining suppress by rule and file, each classified removable by model change, removable by config, or irremovable, with the reason.
- [ ] **Phase 229: SUPPRESS-REMOVE-01** (v0.35) — removal slices for the removable groups, test first, bytes unchanged, budget lowered with each slice.
- [ ] **Phase 230: SUPPRESS-CLOSE-01** (v0.35) — closing census, the reason recorded for every suppress that stays, docs, closure.
- [ ] **Phase 231: TIDY-CENSUS-01** (v0.36) — census of unused classes, functions, tests, Python scripts and test resources, each with reference-search evidence.
- [ ] **Phase 232: TIDY-REMOVE-01** (v0.36) — removal slices for unused code, tests and resources, build and test counts compared before and after.
- [ ] **Phase 233: TIDY-SCRIPTS-01** (v0.36) — remove unused Python and shell tooling, and guard against new unreferenced scripts.
- [ ] **Phase 234: TIDY-GUARD-01** (v0.36) — detekt guards for the conventions the tidy establishes, baseline ratchet, closing census and docs.

## Phase Details

### Phase 145: SCALA-NIGHTLY-01 — Scala Test Legs: 3.3 Floor, 3.9 LTS, 3-next, Manual Nightlies

**Milestone**: moved from v0.21 to v0.24 on 2026-11-13 (user decision); all five plans are done and proven on master; the recorded manual nightly run is in 145-05-NIGHTLY-RUN.md (closed 2026-11-14).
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
- [x] 145-05-PLAN.md -- wave 4: manual-only `scala-nightly.yml`, delete the measurement workflow, docs, first recorded dispatch run (run 43420728744, recorded in 145-05-NIGHTLY-RUN.md)

### Phase 148: LINT-01 — Real ktlint in CI

**Milestone**: moved from v0.21 to v0.24 on 2026-11-13 (user decision). Plans 148-01..06 are done; 148-07 (whole-repo parity and closing document) and the green CI run for 148-04/148-06 remain.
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

### Phase 151: UNSUP-ZERO-01 — closed PARTIAL 2026-11-17 (v0.23)

Phase details moved to [`.planning/milestones/v0.23-ROADMAP.md`](milestones/v0.23-ROADMAP.md); phase files stay in `.planning/phases/151-*/` (see `151-CLOSURE.md`).

### Phase 160: CI-SELECT-01 — Selective Test Execution With a Safety Net

**Milestone**: v0.29. **Goal**: Pull requests run only the affected tests; `main`, nightly and dispatch run everything; a proof run shows the selection never hides a failure. Input: `research/ci-speedup/B-test-suite-and-module-graph.md` (module graph root is `kettle-util`, hidden edges, run-everything list).
**Requirements**: CI-SELECT-01, CI-PROOF-01
**Depends on**: PR #36 merged (done)
**Plans:** 3 plans
Plans:
- [x] 160-01-PLAN.md — selector script and unit tests, TDD (RED then GREEN)
- [x] 160-02-PLAN.md — ci.yml wiring, helper tests in CI, nightly and dispatch triggers, docs/CI.md
- [x] 160-03-PLAN.md — proof: one broken change per narrowed area, full-run subset check, nightly net (closed by user decision 2026-11-16: the throwaway proof PRs are dropped; the local subset check found the sbt/mill gap, which is fixed separately; CI-PROOF-01 stays open)
**Success Criteria**: (1) a unit-tested selector maps changed paths to jobs and falls back to everything for unmapped paths; (2) ci.yml consumes it on pull requests only; (3) a recorded proof: one broken change per mapped area fails its selected subset.

### Phase 161: CI-QUEUE-01 — Queue Control

**Milestone**: v0.29. **Goal**: Short jobs never wait behind 13-minute suites. Runner labels (`ci-fast`), `max-parallel`, concurrency policy and a scheduler decision, from `research/ci-speedup/A-ci-timing-audit.md` (3 runners, 70 to 89% utilised, queue wait median 3.6 min, p90 16 min).
**Requirements**: CI-QUEUE-01
**Depends on**: PR #36 merged (done)
**Plans:** 2 plans
Plans:
- [x] 161-01-PLAN.md -- route short and long jobs by runner label, cap matrix parallelism, baseline, docs
- [x] 161-02-PLAN.md -- apply the runner labels (user action), switch the variables on, measure queue wait again (split kept by user decision)
**Success Criteria**: (1) runner registration labels documented and applied (user action on the runners recorded); (2) queue-wait median and p90 before and after in `161-RESULT.md`; (3) docs/CI.md describes the labels.

### Phase 162: CI-SPEED-01 — Ordering, Caches, Sharding, Flakes

**Milestone**: v0.29. **Goal**: Fail-fast ordering, working Gradle build and compile caches on self-hosted runners (config cache never hits today; `test-gradle-plugin` and `testKt<NN>` run with unchanged inputs), test sharding for the longest suites, and a flaky-test retry policy that cannot hide a real failure.
**Requirements**: CI-SPEED-01
**Depends on**: Phase 160
**Plans:** 4 plans (4 waves: all four edit ci.yml and docs/CI.md, so they serialise; each is independently valuable and stays out of Phase 152's push-path scope)
Plans:
- [x] 162-01-PLAN.md -- wave 1: failure-history baseline, lint gates the suites, matrix fail-fast on pull requests only (user picks A/B/C)
- [x] 162-02-PLAN.md -- wave 2: diagnose cache-key misses with Gradle debug output, make testKt<NN> relocatable and cacheable, gradle-plugin test stays uncached unless launcher identity is declared, optional persistent configuration cache, hit rate from CI
- [ ] 162-03-PLAN.md -- wave 3: TDD flaky_report.py, test-retry plugin scoped to the spike classes (maxRetries 2, maxFailures 3, per-job budget), warnings for every retried test
- [ ] 162-04-PLAN.md -- wave 4: measured go/no-go, then shard `:kettle-gradle-plugin:test` by tool (sbt, mill, rest = complement) with a guard test and completeness check
**Success Criteria**: each change has a measured wall-clock effect recorded in `162-RESULT.md` (from ad hoc `gh` data, or CI-PENDING with the commands); the cache hit rate is shown from a CI run; the retry policy is proven not to turn a deterministic failure green; the selector's run-everything rule is untouched.

### Phase 163: TEST-ENABLE-01 — Re-enable the sbt, Mill and scala-cli Spikes and the Native Probe (was backlog 999.4)

**Milestone**: v0.29. **Goal**: see Phase 999.4 below: install the launchers on the runners, re-enable the 16 test classes and the `kotlin-native` probe, run them as a nightly or labelled-runner job.
**Requirements**: TEST-ENABLE-01
**Depends on**: Phase 161 (labelled runners)
**Plans:** 3 plans

Plans:
- [x] 163-01-PLAN.md -- wave 1: user installs and records sbt, Mill and scala-cli on the long runners, docs/CI.md launchers section
- [x] 163-02-PLAN.md -- wave 2: guard test first, `external-launcher` tag gate in build.gradle.kts, swap @Disabled for the tag in the 16 classes
- [x] 163-03-PLAN.md -- wave 3: nightly/dispatch external-tools workflow, trim test-gradle-plugin, docs, recorded green run and Kotlin/Native probe decision

### Phase 152: CI-COST-01 — Cut CI Wall-Clock Time: Push-Path Scope, Path-Filter Guard, Measurement (goal revised 2026-11-13, plans reconciled with main 2026-11-14)

**Milestone**: moved from v0.21 to v0.24 on 2026-11-13, then to v0.29 CI Speed-Up the same day (user decision).
**Goal**: The whole CI workflow finishes faster, measured as wall-clock time of a run (revised 2026-11-13, user:
the earlier goal of cutting billable job minutes no longer applies, all jobs run on self-hosted runners). The three
push Scala legs stay (user 2026-11-13, supersedes the "one Scala leg on push" decision), and docs-only commits cost
nothing. See `152-DECISIONS.md` for the revised decisions and the one open question.
**Added 2026-11-12.** Reconciled 2026-11-14 with main (selector, runner-label routing, `scala_legs.py`, nightly
`schedule`, markdown path filter all landed): the 2026-11-12 decisions "one Scala leg on push", the `CI_RUNNER`
variable and the `paths-ignore` widening are superseded by `152-DECISIONS.md` (items 1 to 6). Still binding: no path
filter on `test-rest` or `test-gradle-plugin`, and `examples/feature-showcase` and `docs/COMPATIBILITY.md` stay included.
**Depends on**: Phases 147, 145, 148, 160 and 161 (all merged or shipped on main); re-read ci.yml and
`.github/scripts/select_tests.py` at execution time.
**Requirements**: CI-COST-01
**Success Criteria** (what must be TRUE, reconciled 2026-11-14 with origin/main 2a3f308d8):
  1. Runner routing stays on `CI_FAST_RUNNER` / `CI_LONG_RUNNER` (PR #50, no `CI_RUNNER`); every self-hosted run shows a
     visible note, and docs/CI.md documents the maven mirror and the runner risks.
  2. The three push Scala legs stay. The user decides which groups (`test-kt`, `test-gradle-plugin`, both or none) leave
     the push path; the choice is implemented once, in `select_tests.py`, with `schedule` and `workflow_dispatch` still
     running everything, `collect-reports` and the artifact contract intact, and a separate concurrency group for the nightly.
  3. The trigger path filter excludes only audit-proven unread paths and a unit test in `.github/scripts` (run by the
     `matrix` job) keeps it so.
  4. Run wall-clock, critical path and queue time before and after come from `gh api` data
     (ad hoc commands, nothing committed), baseline run 43416897582, separated from Phase 160 and 161 effects, in
     152-RESULT.md, or the phase records CI-PENDING; workflow YAML passes `actionlint`.
**Plans**: 5 plans (4 waves: 01 and 02 in wave 1, then 03, 04, 05; plans 01, 03, 04 serialise on ci.yml and docs/CI.md)
Plans:
- [ ] 152-01-PLAN.md -- wave 1: self-hosted run note in the matrix job, docs/CI.md mirror and runner-risk section (CI_RUNNER and JDK capture dropped: on main)
- [ ] 152-02-PLAN.md -- wave 1: baseline of run 43416897582 from ad hoc `gh api` commands (no committed tool), delta-only push-filter audit and READ list
- [ ] 152-03-PLAN.md -- wave 2: user decision on moving test-kt / test-gradle-plugin off push, selector `push` rule with tests, nightly concurrency group, docs (ci_matrix.py and reduced Scala matrix dropped)
- [ ] 152-04-PLAN.md -- wave 3: guard test for the trigger `paths` filter against the READ list, widening only if the audit allows
- [ ] 152-05-PLAN.md -- wave 4: wall-clock before/after from CI data, attribution against Phases 160 and 161, final docs

### Phase 164: ZERO-SKIP-01 — Zero Skipped Tests and the Full Scala/Kotlin Matrix on Every Run

**Goal:** Every test runs on every supported Scala (3.3.9, 3.9.0, 3.10.1) and Kotlin (1.9-2.4) leg, and no test is skipped. The dashboard tab "Wersje Scali i Kotlina" tracks two numbers with target 0: SKIPPED tests in the latest `main` run (29 distinct on 2026-11-14) and job combinations `main` runs that pull requests do not.
**Requirements**: ZERO-SKIP-01
**Depends on:** Phase 163 (it re-enables the sbt, Mill and scala-cli spikes and the native probe; this phase covers what is left)
**Scope:** classify each remaining skip (missing launcher on the runner, environment gate, flaky timing such as the ContextReuseCanary wall-clock test, 20000-deep stack tests, genuinely unsupported); fix or install the cause; replace each loud skip with a real run or delete the test. Reconcile the zero target for PR runs (`test-gradle-plugin` on 3.3.9 and 3.10.1, selector narrowing, primary-leg-only PRs) with CI cost: record it as a dashboard decision, do not widen PR matrices silently.
**Success criteria:**
1. `skipped_tests.py` (unit-tested first) counts SKIPPED from JUnit XML with a reason per test and splits `unexplained` from `by design` (`not applicable on ...` reason from PR #68); `collect-reports` records `skipped-tests-scala-<ver>.json` for the dashboard.
2. After Phases 163 and 182 the first `main` run lists 0 unexplained SKIPPED tests (29 before: 25 launcher, 3 Deep, 1 ContextReuseCanary); no `@Disabled`, `@EnabledIf*`, `@DisabledIf*` or `assume*` remains in the sources, guarded by a test.
3. Every excluded test tag (`external-launcher`, `kotlin-native`, `benchmark`) has a named nightly job (the Kotlin/Native probe on a hosted x86-64 runner); a script test fails when a tag has no job.
4. The PR-versus-main matrix difference and the missing Scala x Kotlin combinations (test-kt runs on the primary Scala leg only) are a recorded decision with measured cost (164-DECISION.md); only the option the user picked is applied.
5. The main-only gate (`--fail-on-unexplained`, per-leg by-design expectation file) is green on a real `main` run.
**Plans:** 7 plans (164-01 done as a pull request)

Plans:
- [ ] 164-01 (done as a pull request #68, no plan file): fixtures that do not run on a Kotlin line or Scala version are reported as SKIPPED with a recorded `skipReason` instead of being filtered out silently (69 fixtures; user decision 2026-11-14). The dashboard card "Nieuruchamiane z powodu wersji" then folds into the SKIPPED counter.
- [ ] 164-02-PLAN.md -- wave 1: tested skip counter script, XML in the uploads, JSON artifact from collect-reports (needs PR #68 merged)
- [ ] 164-03-PLAN.md -- wave 2: Deep-stack tests confirmed enabled after Phase 182, no own fix (needs Phase 182)
- [ ] 164-04-PLAN.md -- wave 2: ContextReuseCanary wall-clock test to a `benchmark` tag, nightly run (needs Phase 163 plan 03 for the workflow)
- [ ] 164-05-PLAN.md -- wave 3: launcher skips re-measured after Phase 163, Kotlin/Native probe on a hosted runner, tag-has-a-job guard (needs Phase 163 merged)
- [x] 164-06-PLAN.md -- wave 3: PR-versus-main matrix decision with cost, checkpoint:decision for the user, then only the chosen option
- [ ] 164-07-PLAN.md -- wave 4: main-only gate on unexplained skips with per-leg expectation, final numbers (needs 163, 182 and 164-02..06)

Decision on version-gated fixtures: out of the zero target with a recorded reason (recommendation in 164-CONTEXT.md, confirmed by the user in 164-06).

<!-- phases 171-204 drafted 2026-11-14 -->

### Phase 171: SITE-SCAFFOLD-01 — Astro Starlight Scaffold and Docs Sync

**Goal:** A `site/` directory builds a Starlight site from `docs/guide/` without a second copy of the prose.
**Requirements**: SITE-01, SITE-02
**Depends on:** 171-01 none; 171-02 needs PR #60 merged (the guide lives at `docs/guide/` only on that branch).
**Success criteria:**
1. `cd site && npm ci --ignore-scripts && npm run build && npm run check` passes from a clean checkout; Astro, Starlight and plugins are pinned to exact versions recorded in the summary; `site`/`base` come from `SITE_URL`/`SITE_BASE`.
2. The smoke check (index, Pagefind index, no third-party origin in any HTML) failed before the scaffold and passes after.
3. `sync-docs.mjs` is tested first (front matter, H1 removal, fenced `#` lines, link rewriting, unknown and missing page failures); the site holds no committed copy of the prose.
**Plans:** 2 plans
Plans:
- [ ] 171-01-PLAN.md — scaffold, pinned versions, dist smoke check (test-first)
- [ ] 171-02-PLAN.md — tested docs-to-Starlight sync, build wired to it

### Phase 172: SITE-CONTENT-01 — Guide Content, Sidebar and Link Gate

**Goal:** Every guide page renders with title, description, order and sidebar group; no broken link; no planning identifier or private detail in the output.
**Requirements**: SITE-02, SITE-04 (link gate)
**Depends on:** Phase 171.
**Success criteria:**
1. The sync table covers every page of `docs/guide/` (a test fails when a page is added without a row); three ordered sidebar groups are generated from the same table.
2. `CHECK_LINKS=true npm run build` fails on a broken internal link or anchor and passes on the real guide; links leaving the site are rewritten by an explicit rule and listed.
3. A text scan over the built HTML finds no phase, plan or requirement identifiers, local paths, runner names or publication claims; findings in the prose are fixed in `docs/`, not patched in the site.
**Plans:** 2 plans
Plans:
- [ ] 172-01-PLAN.md — sync table completeness test, sidebar from the table
- [ ] 172-02-PLAN.md — links validator, outward-link rule, text scan (test-first)

### Phase 173: SITE-LANDING-01 — Landing Page

**Goal:** A distinctive landing page that tells a first-time visitor in one screen what Kettle does, shows real code and routes them to the guide.
**Requirements**: SITE-03
**Depends on:** Phase 171 (172 for the sidebar and link gate); example run from Phase 165-02 (done); final coordinates from Phase 170 (use current names, update after).
**Success criteria:**
1. A design contract (concept, palette for both themes, type pairing with licences, layout, motion rules) produced with the frontend-design skill exists before any CSS; all text color pairs pass WCAG AA (script output pasted).
2. The page has hero, side-by-side Kotlin to Scala example, three ways in, versions strip generated from `docs/COMPATIBILITY.md`, honest status and limits, footer; every snippet traces to a tested fixture or the recorded example run; no claim of publication or full Kotlin support (tested).
3. Fonts self-hosted, no outbound request; readable without JavaScript; reduced motion respected.
4. Screenshots at 360, 768 and 1280 px in light and dark show no horizontal scroll or overlap, and the user approved them (checkpoint).
**Plans:** 3 plans
Plans:
- [ ] 173-01-PLAN.md — design contract, theme tokens, self-hosted fonts
- [ ] 173-02-PLAN.md — landing page and components, content tests first
- [ ] 173-03-PLAN.md — viewport matrix, Open Graph image, user look (checkpoint)

### Phase 174: SITE-CI-01 — Docs Site Workflow and Preview Artifact

**Goal:** CI builds and checks the site on every pull request and on main and uploads a preview artifact; deploy exists but is off.
**Requirements**: SITE-04
**Depends on:** Phases 171-172; 174-02 also needs PR #60 merged (`docs/contributing/ci.md`).
**Success criteria:**
1. `docs-site.yml` runs on `site/**` and `docs/**` changes: `npm ci`, tests, link-validated build, checks, upload of `site-preview` (14 days) on `ubuntu-latest`; least-privilege permissions, no secrets; a structure test asserts the deploy job is `if: false`.
2. `ci.yml` excludes `site/**` so a site-only change does not start the Gradle matrix, while a mixed change still does; `.github/scripts/test_ci_paths.py` (new, written first) asserts `!site/**` in both `paths` blocks before the `docs/COMPATIBILITY.md` re-include; `docs/contributing/ci.md` matches.
3. A draft pull request run is recorded in `174-PR-RUN.md`: green, artifact downloaded and served locally (174-01 Task 3).
**Plans:** 2 plans
Plans:
- [ ] 174-01-PLAN.md — docs-site workflow with guarded deploy job, structure test, site README
- [ ] 174-02-PLAN.md — ci.yml path exclusion, new `test_ci_paths.py`, CI doc

### Phase 175: SITE-QUALITY-01 — Quality Gates, README Hook-up and Exposure Guard

**Goal:** Accessibility and performance are enforced, nothing is exposed before v1.0.0, and the README is a short front door.
**Requirements**: SITE-05, SITE-06
**Depends on:** Phase 174; README plan 165-03 (completes it, does not duplicate; 175-03 is blocked until it is executed and PR #60 is merged); Phase 170 for final coordinates.
**Success criteria:**
1. Lighthouse CI runs in the workflow on the landing page and one guide page; thresholds were set after a recorded measurement (accessibility and best-practices at least 0.95, SEO at least 0.9, performance at least 0.85), local filesystem reports only.
2. An exposure guard fails on an enabled deploy job, private URLs, local paths, runner labels or `.planning` in the output, and on a missing noindex while the site is not indexable; `site/DEPLOY.md` lists the v1.0.0 switch-on steps.
3. `README.md` is at most 80 lines, keeps the verified example and the versions table equal to `docs/COMPATIBILITY.md`, links to the guide (site URL swapped in at v1.0.0), and claims nothing about publication or a public repository.
**Plans:** 3 plans
Plans:
- [ ] 175-01-PLAN.md — noindex switch, Lighthouse CI measured thresholds (with noindex) and workflow step
- [ ] 175-02-PLAN.md — exposure guard (checks the noindex switch), deploy hand-off page
- [ ] 175-03-PLAN.md — short README and docs index note


### Phase 177: PINS-CENSUS-01 — Census Refresh and Known-Gap Guard

**Goal:** The number of pins is measured, every pin has an owner, and CI makes the count one-way.
**Requirements**: PINS-01, PINS-02
**Depends on:** none to start; rows that Phase 151 flips are removed, so the census is re-checked once 151 closes (Phase 181 re-runs it). The doc page moves in v0.24 Phase 166: the guard must not hard-code its path.
**Success criteria:**
1. `CENSUS.md` lists all 68 pins (27 source markers, 41 fixture keys) and every `@Disabled` with evidence (ran or read), gap group and owner; stale pins are listed with the edit that removes them.
2. `.github/scripts/check_known_gaps.py` (with a unittest twin) exits 1 on a bare `@Disabled`, a malformed marker, a count above `.github/known-gaps-budget.txt`, or a stale allow-list entry; it exits 0 on main and runs in the lint job.
3. The two Deep tests carry markers; the 16 spike `@Disabled` files are allow-listed as 999.4 / v0.29 (the earlier count of 17 was wrong); the two Deep tests now carry markers and are counted in the 68.
**Plans:** 2 plans
Plans:
- [x] 177-01-PLAN.md — refresh the census and run every unclear row
- [x] 177-02-PLAN.md — guard script test-first, markers on the Deep tests, budget file, CI wiring

### Phase 178: PINS-IFACE-01 — Interface Static Forwarders and Delegated Generic Setters

**Goal:** Lift the run-time `NoSuchMethodError` pins: `abstractdefault-a/-b` (missing `$`-static forwarder, `DefaultForwarderRuntimeBacking.kt`) and `ifacedelegmeta-a` (box flag missing on delegated generic var setters, `FunctionMapping.kt`).
**Requirements**: PINS-03
**Depends on:** Phase 177 (PR #64, merged: budget file and guard); take `RuntimeBackingSpecBuilders.kt` after the open Phase 151 plans if they still edit it.
**Success criteria:**
1. Each fixture is flipped first and fails with the recorded `NoSuchMethodError`, then passes after the fix, in plugin and derived-jar mode.
2. Neighbouring `abstractdefault-*` and box-flag fixtures stay green; the budget file drops by the removed pins.
**Plans:** 2 plans
Plans:
- [x] 178-01-PLAN.md — interface static forwarder for plain and defaulted members
- [x] 178-02-PLAN.md — box flag on delegated generic var setters

### Phase 179: PINS-CTOR-01 — Reduced-Arity Companion Apply

**Goal:** `Point(1)` works for a class with a defaulted constructor parameter (pin `ctordefault-new-companion-apply-gap`).
**Requirements**: PINS-04
**Depends on:** Phase 177 (PR #64, merged: budget file and guard) and Phase 151's default-omission plans (same machinery); start after they land.
**Success criteria:**
1. The flipped fixture fails with scalac "missing argument" first; the summary records why the ctor-default forwarder alone does not enable it and the chosen mechanism.
2. `Point(1)`, `Point(1, 2)` and `new Point(1)` work; case/data-class apply fixtures stay green; budget lowered by 1.
**Plans:** 1 plan
Plans:
- [x] 179-01-PLAN.md — flip, decide the mechanism, synthesize reduced-arity apply

### Phase 180: PINS-COMPANION-01 — Companion-Nested Types and Real-Class Names

**Goal:** Types declared inside a Kotlin companion are members of the Scala companion object (`unsup151-54-*`), and a real class with a non-identifier name no longer compiles-then-fails-at-run-time (`unsup151-52-real-class-unreachable`).
**Requirements**: PINS-05
**Depends on:** Phase 177 (PR #64, merged: budget file and guard) and Phase 151 naming plans (it created these fixtures and may still change `NestedClassRouting.kt`); the first task re-runs the rows and drops any 151 already flipped.
**Success criteria:**
1. Each fixture and its `-jar` twin is flipped first and fails with the recorded symptom, then passes.
2. Emitted JVM names of already-supported nested shapes do not change (name-table and sealed-hierarchy tests green in CI).
3. The `Weird name` case (unsup151-52-real-class-unreachable and -jar) is refused early with a diagnostic (user decision 2026-11-14, not emitted under another name) and documented as an intended negative; the Sqldelight `QueryResult.Value` pin (class in companion) flips with the companion re-homing if it becomes constructible.
**Plans:** 2 plans
Plans:
- [x] 180-01-PLAN.md — re-home companion-nested class and enums onto the Scala companion
- [x] 180-02-PLAN.md — real class with a non-identifier name: decide, flip, implement

### Phase 181: PINS-NEGATIVES-01 — Intended Negatives and the Zero Gate

**BLOCKED on Phase 151 finishing and on Phases 178-180 and 182.**
**Goal:** Sort the leftover pins, turn stale and intended-negative ones into ordinary documented tests, and set the guard budget to zero.
**Requirements**: PINS-06, PINS-07
**Depends on:** 151, 177, 178, 179, 180, 182 (frontmatter of 181-01 lists them). The two decisions are locked (DECISIONS-2026-11-14.md): "never" cases (unsignedarith) become documented intended negatives; upstream-blocked pins (scala/scala3#27176) get a separate `KNOWN-GAP-UPSTREAM` counter; only small single-place mapper gaps get fix phases (178-180), larger gaps go to a next-milestone list, own-work budget is 0.
**Success criteria:**
1. The census is re-run on main; no row is 'read'; each row has one class.
2. No marker or `knownGapReason` remains on a stale or intended-negative test; each negative appears in the unsupported-constructs page; `ConsumerFixtureKnownGapTest` and `PluginDeriveFixtureKnownGapTest` stay green.
3. `.github/known-gaps-budget.txt` is 0 (own-work), the upstream counter is tracked apart, the doc comment in `FixtureKnownGap.kt` no longer matches the marker pattern, the larger real gaps are listed for the next milestone, and the guard passes.
**Plans:** 2 plans
Plans:
- [ ] 181-01-PLAN.md — re-run the census, flip-test the read-only rows, classify, get the decisions
- [ ] 181-02-PLAN.md — guard zero-state tests, convert and document, set the budget to zero

### Phase 182: PINS-DEEP-01 — Deep Nested-Object Tests (backlog 999.2)

**Design (plan 01) can run now; implementation (plan 02) is BLOCKED on Phase 151** (touches `RuntimeBackingSpec` and `Scala3TreePickler`). Backlog 999.4 is not here (v0.29 Phase 163).
**Goal:** Re-enable `DeepRuntimeBackingSpecTest` and `DeepTreePicklerTest`. Output is Theta(depth^2) by format, so the plan chooses between removing the cubic re-copy in the pickler and re-scoping the depth with a growth-rate assertion.
**Requirements**: PINS-08
**Depends on:** 177 (PR #64, merged: markers, budget, guard), 151 (for plan 02).
**Success criteria:**
1. `DESIGN.md` has a depth sweep and attributes the cubic term to named functions (`concatPicked`, `lengthFramedPicked`, not `ownerReference` as the guard-PR marker says); the decision is locked by the user 2026-11-14: both the pickler fix and a reduced depth with a growth-rate assertion.
2. A 200-deep pickle byte-equality test passes before and after; both Deep tests run enabled at the reduced depth within the CI time-box with a d versus 2d growth-rate assertion; the `test-rest` duration before and after is recorded in the summary.
**Plans:** 2 plans
Plans:
- [x] 182-01-PLAN.md — depth sweep, attribution, options and recommendation
- [x] 182-02-PLAN.md — equality test first, pickler fix, reduced depth plus growth-rate assertion, re-enable
  Closed 2026-11-16: PR #123 and PR #132 merged; `test-rest` green on 3.3.9, 3.9.0 and 3.10.1 in main run 43890381718 (about 2 min 30 s each, was about 10 min and red on 3.9.0); see 182-02-SUMMARY.md.


### Phase 185: REFAC3-CENSUS-01 — Inspection and Metrics Census

**Milestone**: v0.26
**Goal:** The numbers behind every later slice exist: file and function sizes, the re-measured duplication list, a headless IDEA inspection triaged by module and severity, and a file-by-file conflict map against the open Phase 151 PRs.
**Requirements**: REFAC3-01
**Depends on:** none (read-only on sources, so it can start while Phase 151 PRs are open).
**Success criteria:**
1. A tested script lists files above 500 lines (13 at planning time) and functions above 40 lines per module; the thresholds are recorded as the milestone's targets.
2. A headless IDEA inspection runs from the command line with a named profile and no quick-fixes applied, or its impossibility is recorded with the fallback; every finding is routed to Phase 186, 187, 188 or dropped with a reason.
3. `SLICE-MAP.md` marks each slice file startable or `waits for Phase 151` from the changed files of the open PRs.
**Plans:** 3 plans

Plans:
- [x] 185-01-PLAN.md — metrics script (tested) and measurements
- [x] 185-02-PLAN.md — headless IDEA inspection and triage
- [x] 185-03-PLAN.md — file-to-slice map and conflict map

### Phase 186: REFAC3-DEDUP-01 — Remove Duplicate Helpers and Literals

**Milestone**: v0.26
**Goal:** The open duplication list is closed with no behaviour change: redundant arguments, class-body constants, well-known type constants, shared class-loading and annotation helpers, Gradle probe boilerplate.
**Requirements**: REFAC3-02
**Depends on:** Phase 185-03. Test sources and testkit first; main sources of engine modules only where SLICE-MAP.md says startable.
**Success criteria:**
1. `jvmOwnerIsStatic = true` remains only where it is deliberate (62 sites, 28 `= true`, each kept site listed with a reason). Class-body literal constants and well-known type constants need no work (0 sites remain; the Nothing literal at KotlinDecls.kt:210 moves to 188-05).
2. The existing kettle-util `urlClassLoaderOf` is extended with a temp-dir/bytes variant used by the 7 emitter and testkit sites (10 files mention `URLClassLoader` in total); `AnnotationNode.value` is already single; the Gradle probe boilerplate in kettle-testkit and kettle-compiler-plugin build scripts is shared and the task graph is identical before and after.
3. Every PR records javap parity differences=0 and per-testcase compare exit 0.
**Plans:** 2 plans

Plans:
- [x] 186-01-PLAN.md — redundant `jvmOwnerIsStatic = true` in tests
- [x] 186-02-PLAN.md — extend kettle-util class-loading helper, Gradle probe boilerplate

### Phase 187: REFAC3-WHEELS-01 — Replace Reinvented Wheels

**Milestone**: v0.26
**Goal:** Hand-rolled helpers that the Kotlin stdlib, kotlinx or the JDK already provide are replaced, only where the replacement is proven equivalent.
**Requirements**: REFAC3-03
**Depends on:** Phase 185-03.
**Success criteria:**
1. A candidate table has an equivalence verdict per helper; no `unknown` remains, each resolved by a characterisation test run on both implementations.
2. `equal` helpers are replaced and deleted module by module; `differs` helpers stay with a one-line reason.
3. Per-testcase compare exit 0; any legitimate javap difference is in an ACCEPTED table with its characterisation test.
**Plans:** 2 plans

Plans:
- [x] 187-01-PLAN.md — candidate census with equivalence verdicts
- [x] 187-02-PLAN.md — replacement, module by module

### Phase 188: REFAC3-SPLIT-01 — Smaller Functions and Files

**Milestone**: v0.26
**Goal:** The largest engine functions and files are split along documented seams with no change in emitted output.
**Requirements**: REFAC3-04
**Depends on:** Phase 185-03; per-plan `blockers:` name the Phase 151 PRs that must merge first (recheck `gh pr list` at the start of each plan); 188-04 also needs the classfile/asm blocker (this file, line 160 and the v2.x tech-debt note near line 745) cleared, otherwise it is recorded as deferred.
**Success criteria:**
1. `Scala3TreePickler.defDef` (97) and `pickleClass` (60) are at most 40 lines (`moduleClass` already is) and the file is under 800 lines; proven by a TASTY per-unit hash snapshot before and after (identical), javap differences=0 and per-testcase compare exit 0.
2. RuntimeBackingSpecBuilders.kt (1351), Scala3Tree.kt (1040), ModuleFacadeRuntimeBacking.kt (969), FunctionMapping.kt (760), IrModuleExtractor.kt (733), KotlinDecls.kt (699), RuntimeBackingSpecCodec.kt (640), MetadataClassExtractor.kt (569), RuntimeBackingSpec.kt (562) and MetadataTypeMapperImpl.kt (514) each have an owning plan and are at most 500 lines (a target, not a CI gate) or accepted with a reason in an ACCEPTED list that `.planning/tools/code_metrics.py` is checked against; pure-move commits are separate from extraction commits; files whose PRs have merged or never conflicted (listed in the phase context) start first.
3. RuntimeBackingPass.kt is decomposed when the blocker is clear, or the deferral is recorded with the issue link.
**Plans:** 6 plans

Plans:
- [x] 188-01-PLAN.md — Scala3TreePickler split with TASTY hash proof
- [x] 188-02-PLAN.md — runtime-backing files no open PR touches (CaseClassRuntimeBacking, ClassFileEditor, PlainAccessorRuntimeBacking, EnumRuntimeBacking; startable now)
- [x] 188-03-PLAN.md — mapper, IR extractor and metadata-frontend files (FunctionMapping, ModuleMapping, ClassDefMapping, CompanionSynthesis, IrModuleExtractor, MetadataClassExtractor, MetadataModuleExtractor)
- [ ] 188-04-PLAN.md — RuntimeBackingPass.kt decomposition (blocked on classfile/asm)
- [x] 188-05-PLAN.md — model files Scala3Tree.kt and KotlinDecls.kt: split by sealed family or accept; adds `KTypeRef.NOTHING` (the :210 Nothing literal)
- [x] 188-06-PLAN.md — runtime-backing files that waited for PRs #40/#42, now merged (RuntimeBackingSpecBuilders, ModuleFacadeRuntimeBacking, RuntimeBackingSpecCodec, RuntimeBackingSpec)

### Phase 192: REFAC3-SUPPRESS-01 — Remove or Justify Every Suppress

**Milestone**: v0.26
**Goal:** Every `@Suppress`, `@file:Suppress` and `@nowarn` in the repo is either removed or carries a comment with the reason, and a CI guard keeps it that way.
**Requirements**: REFAC3-SUPPRESS-01
**Depends on:** PR #55 merged (its verified keep-list is used, not redone) and PR #64 merged (guard pattern and the lint-job step); 192-02..04 depend on 192-01; 192-03 touches `AnnotationNode.value` only after the Phase 186 slice that dedupes it; 192-05 depends on 192-02..04. Per-plan `blockers:` name the open PRs (#40, #42, #48, #52, #58, #59, #60, #61, #68 on 2026-11-14) whose files a batch must leave until they merge; the list is in 192-CONTEXT.md.
**Success criteria:**
1. A tested guard (`.github/scripts/check_suppress_justification.py`, allow-list and ratchet budget file in `.github/`, arrow fixtures excluded) fails in the lint job on a suppress without a justification comment, proven red then green on a DRAFT PR.
2. The 134 ktlint max-line-length suppresses are wrapped or extracted module by module, or covered by a file-scoped `.editorconfig` section the user approved at the single checkpoint, or kept with a comment.
3. UNCHECKED_CAST, UNUSED_PARAMETER, DEPRECATION and the single-case test suppresses are removed or justified; the main-code ones (filename, `unused`, UnusedReceiverParameter, UnstableApiUsage, NOTHING_TO_INLINE) are renamed, deleted or justified, with javap `differences=0` for any renamed main file.
4. At close the dashboard shows no unexplained suppress outside fixture input, the ceiling equals the final count, and compile with `allWarningsAsErrors` and `ktlintCheck` are green on CI.
**Plans:** 5 plans

Plans:
- [x] 192-01-PLAN.md — justification guard script, allow-list and ratchet budget, lint-job wiring
- [x] 192-02-PLAN.md — max-line-length cases (134), module by module (moot: commit e04c4a218 removed 130 via ktlint_ignore_back_ticked_identifier; 0 remain on main)
- [x] 192-03-PLAN.md — UNCHECKED_CAST, UNUSED_PARAMETER, DEPRECATION and single-case test/fixture suppresses (moot: nothing left to change on main, see 192-03-SUMMARY.md)
- [x] 192-04-PLAN.md — main-code suppresses: filename renames, `unused`, UnusedReceiverParameter, UnstableApiUsage, NOTHING_TO_INLINE (moot: nothing left to change on main, see 192-04-SUMMARY.md)
- [x] 192-05-PLAN.md — closing: all justified, ceiling at the final number, contributor rule, dashboard note

### Phase 189: CLEAN-FILES-01 — Remove Files Without Consumers

**Milestone**: v0.27
**Goal:** Tracked files that nothing reads are found by consumer, not by name, and removed one group at a time.
**Requirements**: CLEAN-01, CLEAN-04
**Depends on:** none. `docs/` is EXCLUDED from the census until Phases 166 and 167 are merged (decision 2026-11-14).
**Success criteria:**
1. A tested script (`tools/unreferenced.py`, in the repo) classifies every tracked file by reference count and dynamic-access flag (directory globbed or listed by code); no flagged file is removed without a recorded hand check; `ask-user` rows wait for the user.
2. Each removal group is one commit, with the touched modules compiling and per-testcase counts equal except the removed tests, whose list must equal the compare's missing-test output exactly.
3. No Arrow source is vendored: the 28 files are generated from a clone pinned by one `kettleArrowPin` property (a pin separate from the Phase 205 census release), byte-identical to the original vendor commit and token-identical to the tree on main (spike 2026-11-15: main was reformatted after vendoring, 26 of 28 files differ in layout), the Arrow-facing tests keep their assertions with the configuration cache, the baseline numbers and KDoc line citations are re-measured and re-derived on raw upstream, and an offline run fails with a clear message instead of skipping.
**Plans:** 3 plans

Plans:
- [ ] 189-01-PLAN.md — reference-finder script and census
- [ ] 189-02-PLAN.md — group-by-group removal with parity
- [ ] 189-03-PLAN.md — replace the 30 vendored Arrow 2.2.3 files with a pinned sparse clone fetched by a cacheable Gradle task (spike done 2026-11-15 and amended: token-level equivalence, re-derived line citations, re-measured baseline, offline failure text; wire, delete; baseline kept outside the tree)

### Phase 190: CLEAN-RESIDUE-01 — Planning Residue and Comment Hygiene

**Milestone**: v0.27
**Goal:** No tracked file outside `.planning` cites a phase, milestone label, requirement ID, rule ID or planning path except in the written allowed places, and comments keep only a non-obvious why.
**Requirements**: CLEAN-02
**Depends on:** 190-01 depends on nothing (pure census, starts first); 190-02 on 190-01 (docs/ also on Phases 166/167); 190-03 on 190-01, 190-02, Phase 188 (all plans settled) and the Phase 151 PRs touching the same engine files.
**Success criteria:**
1. A tested residue script in the repo (`scripts/check-residue.py`, allow-list `scripts/residue-allowlist.txt`) enumerates every hit (18 files, 10 Kotlin hits at planning time) with an action and has a `--check` mode for CI.
2. Non-code files are cleaned with `.gitignore` non-comment lines byte-identical and the CI job graph unchanged.
3. Source comments are reworded or deleted per the comment rule; the 8 residue-named tests are renamed with a rename table and per-testcase compare passes under it; javap differences=0 for touched main modules only (non-code files: CI job-graph diff; test-only modules: rename table).
4. Residue in the untracked `.claude/skills` is listed for the user.
**Plans:** 3 plans

Plans:
- [x] 190-01-PLAN.md — residue script (`scripts/check-residue.py`) and census (dropped by user decision 2026-11-16: the script PR was closed unmerged; the citations were removed by hand instead)
- [ ] 190-02-PLAN.md — non-code files (build, CI, docs, examples, .gitignore)
- [ ] 190-03-PLAN.md — source comments, test renames, local skills list

### Phase 191: CLEAN-GATE-01 — Repository Hygiene and the Grep Gate

**Milestone**: v0.27
**Goal:** Stale worktrees, branches and ignore patterns are pruned as the user approves, and a CI gate keeps planning residue from returning.
**Requirements**: CLEAN-03
**Depends on:** 191-01 none; 191-02 `autonomous: false` with a `checkpoint:decision` for the user's approved delete list; 191-03 needs 190-01, 190-03 and 191-02 (Phase 190 green); the gate script `scripts/check-residue.py` comes from 190-01. Absorbs Phase 999.5.
**Success criteria:**
1. An inventory lists every worktree (dirty, merged, open PR), branch and tag with a proposed action; nothing is deleted without the user's list; `origin/planning` and open-PR branches are never touched; `git branch -d` only.
2. `.gitignore` is audited pattern by pattern; no tracked-but-ignored file remains.
3. A lint-job step fails on residue patterns outside the allowed-place file, proven by a red run (injected `Phase 12`) before a green run; no new job.
**Plans:** 3 plans

Plans:
- [ ] 191-01-PLAN.md — inventory of worktrees, branches, tags and ignore patterns
- [ ] 191-02-PLAN.md — approved pruning
- [ ] 191-03-PLAN.md — grep gate in CI, red then green


### Phase 195: PUBLISH-01 — Release Version and Artifact Set

**Goal:** A release version can come from a tag without touching the snapshot default, and every published module ships the artifact set Maven Central requires.
**Requirements**: PUBLISH-01
**Depends on:** Phase 170 (checker and metadata). Blocker: Phase 170 is not on main yet; its plans 170-01 to 170-03 must be executed and merged first (POM metadata and `docs/contributing/publishing.md`; there is no committed checker).
**Success criteria:**
1. `release_version.py` maps `v1.0.0` and `v1.2.3-rc.1` to versions and rejects malformed tags, tests first.
2. `-PreleaseVersion=X` sets the version of every module; without it the version stays `0.1.0-SNAPSHOT` and CI is unchanged.
3. A temporary `publishToMavenLocal` yields main, sources, javadoc jars, POM and module metadata for the 10 publishable modules, and the checker fails when any is missing.
4. Nothing is uploaded.
**Plans:** 2 plans

Plans:
- [ ] 195-01-PLAN.md — tag to version script and opt-in release version, test-first
- [ ] 195-02-PLAN.md — sources and javadoc jars, checker completeness rule

### Phase 196: PUBLISH-02 — Signing and Repository Targets

**Goal:** Signed artifacts and inert remote targets; credentials and namespace stay user actions.
**Requirements**: PUBLISH-02
**Depends on:** Phase 195 (and Phase 170). Decided 2026-11-14, not asked again: namespace `com.halotukozak`, no licence headers, security contact = GitHub private vulnerability reporting, sbt and Mill plugins published too. User checkpoint (credentials only): portal token, plugin-portal key and secret, signing key, switching on private vulnerability reporting.
**Success criteria:**
1. With a release version and a key in the environment every artifact has a verifying `.asc`; without the key the build fails naming the variable; without a release version nothing changes.
2. The Central upload mechanism is chosen from a recorded comparison (staging and drop support required).
3. Remote tasks and `publishPlugins` are skipped unless release version, credentials and `-Pkettle.publish.remote=true` are all present; `--validate-only` result recorded.
4. No key or token appears in the repository.
5. The sbt and Mill plugins take a release version, sign from the environment and publish inertly by the same three guards; the checker covers their coordinates. Their remote publication is conditional on the launchers working on a GitHub-hosted runner (proved in Phase 197).
**Plans:** 3 plans

Plans:
- [ ] 196-01-PLAN.md — signing with a throwaway-key rehearsal, signature check, docs
- [ ] 196-02-PLAN.md — mechanism spike, credentials checkpoint, inert wiring
- [ ] 196-03-PLAN.md — sbt and Mill plugins: release-aware version, signing, inert publication, checker coverage

### Phase 197: PUBLISH-03 — Release and Dry-Run Workflows

**Goal:** Tag-gated release behind approval, and a secret-free dry run on pull requests; secrets never reach a self-hosted runner.
**Requirements**: PUBLISH-03
**Depends on:** Phases 195, 196 (and Phase 170). User checkpoint: environment `release` with deployment policy `main` plus tags `v*`, and its secrets (confirm the private-repository plan supports required reviewers).
**Success criteria:**
1. `check_workflows.py [--publishing NAME[,NAME...]]... FILE...` fails on secrets or environments in self-hosted jobs, `pull_request_target` and secrets outside the publish job (all files), and on unpinned actions and missing `permissions` (only files in the publishing list); an empty file set fails; `ci.yml` and `scala-nightly.yml` pass without a publishing list.
2. `publish-dry-run.yml` is green on GitHub-hosted runners with a throwaway key and no secret, publishing the Gradle modules and the sbt and Mill plugins; it is proven on a draft pull request (workflows trigger on `pull_request`, not on a bare branch push).
3. `release.yml` runs verify, the CI gate (via `workflow_call`), the approved publish job and the GitHub release; secrets only in `publish`.
4. `docs/PUBLISHING.md` documents the path and names secrets without values.
**Plans:** 3 plans

Plans:
- [ ] 197-01-PLAN.md — workflow safety checker, test-first
- [ ] 197-02-PLAN.md — pull-request dry-run workflow
- [ ] 197-03-PLAN.md — release workflow, environment checkpoint, docs

### Phase 198: PUBLISH-04 — Rehearsal and Runbook

**Goal:** The path is proven once without a public release, and v1.0.0 has a runbook.
**Requirements**: PUBLISH-04
**Depends on:** Phase 197 (and Phase 170) and the user checkpoints. No tag is pushed; the rehearsal is a `workflow_dispatch` from `main` (the environment admits main and `v*` tags) with a pre-release version staged as `USER_MANAGED`.
**Success criteria:**
1. REHEARSAL.md records run URL, job results, checker output and deployment state; the user dropped the deployment.
2. The plugin portal step ran only as `--validate-only`; the residual risk is written down.
3. `docs/RELEASING.md` (or `docs/contributing/releasing.md`) lists release, pre-release and failure steps and open decisions; link check passes; nothing claims a publication.
**Plans:** 2 plans

Plans:
- [ ] 198-01-PLAN.md — prerequisites checkpoint, dispatch rehearsal, drop deployment
- [ ] 198-02-PLAN.md — runbook and roadmap close

### Phase 199: IDIOM-01 — Census and Baseline

**Goal:** A script-backed census, a measured baseline and one ranked list the user approves.
**Requirements**: IDIOM-01
**Depends on:** none. The census script lives in `.planning/tools/kotlin_census.py` (the repository pull request was closed: it is a planning tool); the guard plan of Phase 204 copies it into `.github/scripts`.
**Success criteria:**
1. `kotlin_census.py` counts every lens over `src/main` with comments and strings stripped; tests first.
2. BASELINE.md has the per-module table over the 123-file set and the CI test counts.
3. RANKED-LIST.md holds every idiom row and value-class candidate with real site counts and an owning plan; the user approved it.
**Plans:** 2 plans

Plans:
- [ ] 199-01-PLAN.md — census script test-first and baseline
- [ ] 199-02-PLAN.md — candidate measurement, ranked list, user approval

### Phase 200: IDIOM-02 — Idiom Slices by Module

**Goal:** Approved idiom rows applied in the approved ranking order under proof P1-P4.
**Requirements**: IDIOM-02
**Depends on:** Phase 199. Each slice is proven on a draft pull request (`ci.yml` runs only on pushes to main and pull requests); the agent never merges it.
**Success criteria:**
1. Each approved row is applied or deferred with a reason; row 8 (`.let`) is limited to chains of three or more and nested ones.
2. Per slice: javap API diff empty or limited to the differences the plan allows and lists (row 5 reshaped variants, row 9 and 10 new named classes), identical test counts and pass sets on CI, unchanged fixtures, ktlint and warnings green.
3. Before and after census lines per touched module in the summaries.
**Plans:** 6 plans

Plans:
- [x] 200-01-PLAN.md — rows 1-4 and 6: `!!`, catch-all `else`, `else null`, unsafe `as T`, `.forEach` (26 sites)
- [x] 200-02-PLAN.md — row 5: `requireNotNull`/`checkNotNull` to sealed-variant fields (32 sites)
- [x] 200-03-PLAN.md — rows 7 and 9: `mutable*Of` to builders (88), Pair/Triple to data classes (19)
- [x] 200-04-PLAN.md — rows 10 and 11: anonymous objects (11), `as?` discipline (31)
- [x] 200-05-PLAN.md — row 8 limited: `.let` chains of three or more and nested ones
- [x] 200-06-PLAN.md — maintainer review idioms: no trailing `_` in positional destructuring (14), no braces on one-expression `when` branches, secondary constructor instead of a forwarding factory

### Phase 201: IDIOM-03 — Inline Audit

**Goal:** Every inline decision backed by a number.
**Requirements**: IDIOM-03
**Depends on:** Phase 200.
**Success criteria:**
1. INLINE-AUDIT.md lists all 37 `inline fun` and every higher-order function with body size, call sites and verdict.
2. An allocation baseline for one representative derivation exists.
3. Each applied change has a before and after number; a change that does not improve is reverted; P1-P4 hold.
**Plans:** 2 plans

Plans:
- [ ] 201-01-PLAN.md — list, size and measure
- [ ] 201-02-PLAN.md — apply verdicts and prove

### Phase 202: IDIOM-04 — Value-Class Audit and Pilot

**Goal:** Costs and benefits of value classes ranked, one candidate migrated.
**Requirements**: IDIOM-04
**Depends on:** Phases 199, 201.
**Success criteria:**
1. Verdicts for the 15 existing declarations with boxing and mangling facts.
2. Ranked candidates V2, V3 and V4 with boxing, mangling, Java and reflection, and Kettle-derivation judgements (V5 and V6 are closed: already `NonEmptyString`).
3. The pilot is migrated test-first; P1 differs only by predicted mangled signatures; calibration recorded.
**Plans:** 2 plans

Plans:
- [x] 202-01-PLAN.md — audit and ranked list
- [x] 202-02-PLAN.md — pilot migration and calibration

### Phase 203: IDIOM-05 — Value-Class and Name Batches

**Goal:** Approved candidates V2, V3 and V7 migrated in batches of at most about 600 sites (V4 is the 202 pilot).
**Requirements**: IDIOM-05
**Depends on:** Phase 202.
**Success criteria:**
1. Plans 01-05 (typed names in testkit and class facts, the `JvmInternalName` spike, five `JvmInternalName` slices, `Descriptor`) each compile and pass on CI before the next starts; V3 runs after V2.
2. No raw-string comparison of a migrated field remains in tests; the sidecar text is byte-identical.
3. Counts versus estimates recorded; P1 differences limited to predicted signatures.
**Plans:** 8 plans

Plans:
- [x] 203-01-PLAN.md — V2: typed names in the testkit facts and class facts (about 49 sites; ASM Bridge overrides stay)
- [x] 203-02-PLAN.md — V3 spike: nullable `JvmInternalName?` stays unboxed (javap), invariant, owner module, sidecar conversion point
- [x] 203-03-PLAN.md — V3 slice A: `JvmInternalName` in `kettle-util`, model, mapper, metadata-frontend, IR extractor (about 403 sites)
- [ ] 203-03b-PLAN.md — V3 slice B: RuntimeBackingSpec family, codec, sidecar format, ASM overloads (about 582 sites)
- [ ] 203-03c-PLAN.md — V3 slice C: module facade, case-class forwarders and backing, pass driver (about 368 sites)
- [ ] 203-04a-PLAN.md — V3 slice D: the other 14 RuntimeBacking passes and ClassMemberTable (about 412 sites)
- [ ] 203-04-PLAN.md — V3 slice E: rest of emitter, ASM wrapper cleanup, testkit, V2 re-type, zero-raw census
- [ ] 203-05-PLAN.md — V7: `Descriptor` type (about 38 sites); V4 moved to the 202 pilot

### Phase 204: IDIOM-06 — Guard and Closure

**Goal:** Gains protected, API deliberate, outcome measured.
**Requirements**: IDIOM-06
**Depends on:** Phases 200-203.
**Success criteria:**
1. A guard (`.github/scripts/idiom_guard.py`, reusing the census lenses) in the lint job fails on new `!!`, catch-all `else -> error` and raw internal-name strings beyond the allowlist.
2. `explicitApi()` is on for the ten published modules with `internal` by default; main and test sources of every module, the testkit, `examples/` and the sbt and Mill plugins compile; the public API diff (mangled value-class signatures accepted) was approved by the user before it was pushed.
3. CLOSING-CENSUS.md shows before, after, delta and identical test counts; deferred items routed.
**Plans:** 3 plans

Plans:
- [ ] 204-01-PLAN.md — idiom guard on the census lenses, ktlint rules, CI wiring (autonomous)
- [ ] 204-02-PLAN.md — closing census and roadmap close (after 204-03)
- [ ] 204-03-PLAN.md — `explicitApi()` and `internal` by default, API diff, user approval checkpoint (not autonomous)


### Phase 205: ARROW-MEASURE-01 — Module Census

**Milestone**: v0.32
**Goal:** Every `io.arrow-kt` module published at the pinned Arrow release is listed from Maven metadata and measured by the consumer lane, so the starting point is a complete count instead of two modules.
**Requirements**: ARROW-01
**Depends on:** None to start; Phase 151 plans already executed are the baseline (measure on `origin/main` at the time, record the SHA).
**Release pin (user decision 2026-11-15):** one release for all `io.arrow-kt` modules, aligned; Maven Central metadata of 2026-11-15 gives `2.3.0` (published 2026-10-26, more than two weeks old); property `kettleArrowRelease`; separate from the source-test pin `kettleArrowPin` of plan 189-03.
**Success criteria:**
1. The module list is generated from the Maven metadata (`maven-metadata.xml` and the POM of the pinned release) and committed with the release version it came from; each module is marked in scope (JVM library surface), excluded with a reason (BOM, KSP or compiler plugin, Gradle plugin, documentation, no JVM variant) or pending a user decision.
2. Every in-scope module is wired into the consumer lane (published jar plus its sibling jars) by `measure-arrow.sh` (dashboard repository) or its committed replacement; the existing `arrow-core` and `arrow-fx-coroutines` lanes still report 43/110 and 23/13 (or the later `origin/main` numbers, recorded) so the extension is proven not to disturb them.
3. A per-module table of emitted, refused, front-end diagnostics, classes skipped and failed, each refusal grouped by cause with examples; every cause that is not one of the seven known ones (value class direct position, non-public value-class constructor, reified, sealed child in a class, default-argument collision, annotation class, extension property) is listed as NEW and gets a row in Phase 214.
**Plans:** 4 plans

Plans:
- [x] 205-01-PLAN.md — generated module list at the one pinned release (`kettleArrowRelease`), 31 coordinates, proposed split (wave 1)
- [x] 205-02-PLAN.md — consumer-lane wiring: existing probes follow the pin, one probe per module, configuration-cache-safe (wave 2)
- [x] 205-03-PLAN.md — dashboard scratch test and `measure-arrow.sh` over all modules, per-module failure isolation, git-ref argument (outside the repo, wave 3)
- [x] 205-04-PLAN.md — `arrow-build.py` one lane per module, census run, per-module table, NEW causes to Phase 214 (outside the repo, wave 4)


### Phase 206: ARROW-MEASURE-02 — Whole-Surface scalac, Build-Tool Paths and the Ratchet Source

**Milestone**: v0.32
**Goal:** scalac compiles the whole derived surface of every in-scope module, the three build tools run on Arrow, and the dashboard Arrow tab is the single ratchet source.
**Requirements**: ARROW-02
**Depends on:** Phase 205.
**Success criteria:**
1. For every in-scope module a generated Scala file references every emitted public member (not only the members the existing proof tests exercise) and `scalac -Werror` compiles it against the derived jar; failures are recorded per cause exactly like refusals.
2. A real-JVM smoke call per in-scope module runs a representative member of each derived package and records the outcome; the 4 ClassTag variants that throw at runtime are listed here until PR #79 merges and then must pass.
3. Gradle, sbt and Mill each resolve and derive at least `arrow-core` and one more module; any tool-specific failure is a recorded cause, not a skipped test.
4. `measure-arrow.sh` and the Arrow dashboard tab report every lane above in one JSON schema (lane, emitted, refused, scalac failures, runtime failures, per-cause counts) and that JSON is the only source the ratchet of Phase 215 reads.
**Plans:** not yet sized (see list)

Plans:
- [ ] 206-01-PLAN.md — plans after Phase 205 measurement (sizing needs the module list)


### Phase 207: ARROW-VALUE-01 — Value Class in Direct Position

**Milestone**: v0.32
**Goal:** A generic `@JvmInline value class` (NonEmptyList, NonEmptySet) is usable as a parameter, return, receiver and property type, which clears the largest cluster (104 consumer refusals, 92 in the source lane).
**Requirements**: ARROW-03
**Depends on:** Phase 206 for the proof harness; the work itself is the existing plans 151-62 (direct positions) and 151-64 (lane closure, retires VALUE_CLASS_MEMBER_BRIDGE). They are referenced, not duplicated, and run in Phase 151's own order (60-63 before 64).
**Success criteria:**
1. The census count of the `value-class` cause is 0 in the consumer lane and the plugin-source lane except for the shapes the user lists as intended negatives, and the named examples (`NonEmptyCollection.toNonEmptySet`, `distinct`, `flatMap`) compile under scalac and run on the JVM.
2. Every value-class shape found by Phase 205 in other modules is either covered by 151-62/64 or becomes a new plan here (plans after Phase 205 measurement).
3. The known-gap guard budget is unchanged and `docs/UNSUPPORTED_CONSTRUCTS.md` no longer lists the lifted shapes.
**Plans:** not yet sized (see list)

Plans:
- [ ] 151-62-PLAN.md and 151-64-PLAN.md — existing, executed from Phase 151 (referenced)
- [ ] 207-01-PLAN.md — any extra value-class shape from Phase 205 (plans after Phase 205 measurement)


### Phase 208: ARROW-DEFAULT-01 — Default-Argument JVM-Signature Collision

**Milestone**: v0.32
**Goal:** Functions whose default-argument overload collides with another JVM signature (13 in arrow-fx-coroutines) derive and run.
**Requirements**: ARROW-04
**Depends on:** Phase 206; the work is the existing plan 151-34 (`$default` mask method behind real Scala default parameters), referenced.
**Success criteria:**
1. The `default-arg` cause is 0 in the arrow-fx-coroutines lane and in every module Phase 205 measured; a smoke call that omits the defaulted argument returns the Kotlin result.
2. Non-colliding functions keep the shipped overload strategy (javap of their API is unchanged).
**Plans:** not yet sized (see list)

Plans:
- [ ] 151-34-PLAN.md — existing, executed from Phase 151 (referenced)


### Phase 209: ARROW-REIFIED-01 — Reified Type Parameters

**Milestone**: v0.32
**Goal:** Inline functions with a reified type parameter either work or are intentionally refused, and no ClassTag variant throws at runtime.
**Requirements**: ARROW-05
**Depends on:** Phase 206; the work is plans 151-65..69 and `151-RESEARCH-reified-widening.md` (read only, not edited here); PR #79 fixes the 4 throwing ClassTag variants.
**Success criteria:**
1. Consumer lane `reified` is 0 (3 refusals today) and the source lane variant (9 today) is 0 or each entry is on the intended-negatives list with the user's approval; the 4 runtime-throwing ClassTag variants pass the real-JVM smoke of Phase 206.
2. Every reified function found in the other modules gets a verdict (works, intended negative, new plan).
**Plans:** not yet sized (see list)

Plans:
- [ ] 151-65-PLAN.md .. 151-69-PLAN.md — existing, executed from Phase 151 (referenced, not touched)
- [ ] 209-01-PLAN.md — extra shapes from Phase 205 (plans after Phase 205 measurement)


### Phase 210: ARROW-ANNOT-01 — Kotlin Annotation Classes

**Milestone**: v0.32
**Goal:** Kotlin annotation classes (9 skipped by the front end today: `DelicateRaiseApi`, `ExperimentalRaiseAccumulateApi`, `RaiseDSL`, ...) are derived and usable from Scala. No plan exists yet.
**Requirements**: ARROW-06
**Depends on:** Phase 206. A design step (plan 01) comes first: the representation of a Kotlin annotation class in Scala 3 (a class extending `scala.annotation.Annotation` or a StaticAnnotation, retention and target mapping, repeatable and parameterised annotations) is a decision, taken from the measured usage.
**Success criteria:**
1. The census count `annotation-class` is 0 in every lane; the front end no longer reports `out of scope: ANNOTATION_CLASS`.
2. A Scala file applies each derived Arrow annotation (including one with `@RequiresOptIn` meaning) and `scalac -Werror` compiles it; the runtime-visible attribute on the Kotlin class is unchanged.
3. The design choice and what it does not model are written in `docs/UNSUPPORTED_CONSTRUCTS.md` or removed from it.
**Plans:** not yet sized (see list)

Plans:
- [ ] 210-01-PLAN.md — design and test-first fixture (plans after Phase 205 measurement)


### Phase 211: ARROW-CTOR-01 — Non-Public Value-Class Constructor

**Milestone**: v0.32
**Goal:** A `@JvmInline value class` with an `internal` constructor (NonEmptyList, NonEmptySet) keeps a factory in Scala.
**Requirements**: ARROW-07
**Depends on:** Phase 207 (changes the model, so after the value-class lane). The work is existing plan 151-63 (`private[pkg] def apply` on the companion). DECIDED by the user 2026-11-15: an `internal` constructor maps to `private[pkg]`, where `pkg` is the package of the declaring module; `private[pkg]` is package-scoped and Kotlin `internal` is module-scoped, so the lifted factory is visible to the whole package in every module, and that approximation is documented.
**Success criteria:**
1. The decision (`internal` maps to `private[pkg]`, 2026-11-15) is recorded in the phase context and the approximation is documented in `docs/UNSUPPORTED_CONSTRUCTS.md`.
2. The `value-class-ctor` cause is 0 (2 refusals today in both the consumer and the source lane).
3. Construction through the derived factory compiles and runs for NonEmptyList and NonEmptySet.
**Plans:** not yet sized (see list)

Plans:
- [ ] 151-63-PLAN.md — existing, user decision recorded 2026-11-15 (`private[pkg]`), runs after Phase 207 (referenced)


### Phase 212: ARROW-SEALED-01 — Sealed Child Declared Inside Another Class

**Milestone**: v0.32
**Goal:** `arrow.core.raise.Value` (children `RaiseAccumulate.Error` and `RaiseAccumulate.Ok`) is emitted as a real sealed type, so Scala 3 exhaustiveness applies.
**Requirements**: ARROW-08
**Depends on:** Phase 206; the closest existing plans are 151-22 and 151-45 (non-public and non-top-level sealed children); whether they cover a child nested in an unrelated class is checked at discussion, otherwise a new plan.
**Success criteria:**
1. The `sealed-child` cause is 0 in the consumer and source lanes; a Scala match over `Value` is exhaustive and compiles under `-Werror`, and a smoke call returns both variants.
2. Other nested sealed shapes Phase 205 finds are covered or listed.
**Plans:** not yet sized (see list)

Plans:
- [ ] 212-01-PLAN.md — plans after Phase 205 measurement (reuse 151-22/45 where they apply)


### Phase 213: ARROW-EXTPROP-01 — Extension Property

**Milestone**: v0.32
**Goal:** Kotlin extension properties in general (widened by the user 2026-11-17 from the single `errorOrNull` diagnostic) derive as Scala 3 `extension` members, getter `def value` and, for a `var`, setter `def value_=`, including generic receivers such as `public var <T> Atomic<T>.value: T` (arrow-atomic, arrow-fx-stm), and are callable from Scala. Plan 01 measures the shapes on Scala 3.3.9, 3.9.0 and 3.10.1 before any production edit; later plans narrow to what it proves.
**Requirements**: ARROW-09
**Depends on:** Phase 206. Check first whether the diagnostic is an extension property in general or one shape (for example a generic receiver); the first plan measures that.
**Success criteria:**
1. The `fe-other` entry for `errorOrNull` is gone from the arrow-fx-coroutines lane; a Scala call `x.errorOrNull` (or the chosen Scala spelling, documented) compiles and runs.
2. Extension properties in the other modules are all derived or listed.
**Plans:** 5 plans

Plans:
- [x] 213-01-PLAN.md — wave 1: measure hand-written Scala extension getter/setter on the real derived arrow-atomic-jvm jar, three Scala versions, classify shapes (213-SHAPES.md)
- [x] 213-02-PLAN.md — wave 2: test-first model and extraction of extension properties in jar mode and IR mode
- [x] 213-03-PLAN.md — wave 3: test-first mapper/emitter change, plugin-derive fixtures in IR and jar mode plus refusal controls
- [x] 213-04-PLAN.md — wave 4: Scala consumer fixtures against real derived Arrow jars (`x.value`, `x.value = v`, `x.errorOrNull`)
- [x] 213-05-PLAN.md — wave 5: docs row and stale-text sweep, dashboard census regeneration


### Phase 225: REIFIED-TYPEOF-01 — Support typeOf and Marker-Bearing Reified Functions

**Milestone**: v0.32
**Goal:** Kotlin inline functions with a reified type parameter that is used through `typeOf<T>()` (and the other marker-bearing shapes the ClassTag variant cannot carry) get a Scala-callable form. User decision 2026-11-17: this replaces the 2026-11-15 rule that `typeOf` stays refused.
**Requirements**: ARROW-05 (reified), extended; a new requirement id is added when the first plan sizes the work.
**Depends on:** Phase 209 (the ClassTag variant and the real-JVM smoke), and the Phase 151 reified research (plan 09: only 42.2% of target-library reified functions are simple, ktor-server-core 0 of 25, 13 of them use `typeOf`).
**Approach (candidate, to be proven by the spike):** a Scala 3 `inline given KType[T]` in `kettle-runtime`, derived by a `scala.quoted` macro that builds a `kotlin.reflect.KType` (probably through `kotlin.jvm.internal.Reflection.typeOf`; to verify it works without kotlin-reflect); Kettle-emitted forwarders add a `using KType[T]` parameter list; a `ClassTag` is derivable from it. The macro alone does not fix the host still holding `reifiedOperationMarker` (it throws when called directly), so the host bytecode must be rewritten to load the `KType` parameter instead of the TYPE_OF marker, and the 12 anonymous crossinline classes with their own markers need regeneration.
**Also in scope (user request 2026-11-18, site review):** `kettle-runtime` helpers for the Kotlin reflection entry points Scala code needs today by hand (`kotlinClassOf[T]`, `kotlinTypeOf[T]` and similar, replacing `JvmClassMappingKt.getKotlinClass(classOf[...])`); the API is decided after the spike.
**Success criteria:**
1. The spike records two measurements: (a) the macro `KType` equals kotlinc's `typeOf<T>()` for `List<User>`, nullable, variance and type parameters; (b) the TYPE_OF marker rewrite is feasible in the 13 ktor functions and the crossinline class cost is known. Any failure ends the phase with the evidence.
2. If the spike passes: a Scala call of a `typeOf`-using Kotlin function compiles and returns the same result as the Kotlin call, proven against a real derived jar on Scala 3.3.9, 3.9.0 and 3.10.1.
3. Each remaining refusal states its reason and sits on the intended-negatives list.
**Plans:** not yet sized; plan 225-01 is the spike (test first, CI instead of full local suites).

Plans:
- [ ] 225-01-PLAN.md — spike: macro KType equality and TYPE_OF marker rewrite feasibility

---

### Phase 214: ARROW-NEW-01 — Causes Found by the Extended Census

**Milestone**: v0.32
**Goal:** Every cause that the Phase 205 and 206 measurement finds beyond the seven known ones is fixed or put on the intended-negatives list. THIS PHASE IS A PLACEHOLDER: its plans and size are unknown until Phases 205 and 206 report.
**Requirements**: ARROW-10
**Depends on:** Phases 205 and 206. The user reviews the NEW rows and approves the split into plans before any is written.
**Success criteria:**
1. Every NEW cause row from Phase 205 and 206 has an owner here (a plan, or an entry on the intended-negatives list approved by the user); the owner list is committed after the measurement.
2. Each fixed cause is test-first, proven by its census count reaching 0 and a real-JVM smoke call.
**Plans:** not yet sized (see list)

Plans:
- [ ] plans after Phase 205 and 206 measurement (no numbers are invented here)

NEW causes from the Phase 205 census (`205-CENSUS.md`, Arrow 2.3.0, `origin/main` 152a97f95, counts from `arrow-failures.json`); Phase 206 adds its own rows:

| NEW cause | Module | Count | Example |
|---|---|---|---|
| front end: unresolved classifier on the classpath | arrow-core-retrofit | 59 | `retrofit2/Retrofit` (ArrowEitherCallAdapter.kt) |
| front end: unresolved supertype classifier on the classpath | arrow-core-retrofit | 7 | `retrofit2/CallAdapter` (ArrowEitherCallAdapter.kt) |
| front end: unresolved supertype classifier on the classpath | arrow-functions | 3 | `kotlin/Function0` (composition-jvm.kt) |
| front end: unresolved supertype classifier on the classpath | arrow-fx-stm | 2 | `kotlin/Throwable` (Impl.kt) |
| front end: unresolved supertype classifier on the classpath | arrow-resilience | 1 | `kotlin/Throwable` (CircuitBreaker.kt) |
| runtime-backing skip: host declares a different signature | arrow-functions | 48 | `Currying$package$.curried` expects `Currying.curriedEffect(Function23)` (also `partially1..22Effect`, `uncurried`) |
| runtime-backing skip: host declares a different signature | arrow-core-high-arity | 1 | `Iterable$package$.zip` expects `MapHighArityKt.zip(Map x6)` |
| runtime-backing skip: host declares no such member | arrow-fx-stm | 1 | `STM.get(I)` |
| runtime-backing skip: host declares no such member | arrow-optics | 1 | `Index.get(Object)` |
| runtime-backing skip: host declares no such member | arrow-resilience | 1 | `SagaScope.invoke()` |


### Phase 235: ARROW-REPAIR-01 — Repair Measured Surface Causes

**Milestone**: v0.32
**Goal:** Each cause of the first measured Arrow surface is diagnosed from emitted output, then fixed test first or documented and kept counted.
**Requirements**: ARROW-12, ARROW-13, ARROW-14
**Depends on:** Phase 206 (measurement), Phase 217 (parity protocol).
**Plans:** 8 plans

Plans:
- [ ] 235-01-PLAN.md — retrofit2/okhttp3 probe classpath and optics plugin lanes (wave 1)
- [ ] 235-02-PLAN.md — star projection wildcard; Jackson E056 x17, E141 x6 (wave 1)
- [ ] 235-03-PLAN.md — 28 tasty-unreadable reads (wave 1)
- [ ] 235-04-PLAN.md — 13 copy-not-defined members of nested data classes (wave 2, after 235-03)
- [ ] 235-07-PLAN.md — arrow-collectors Bad superClass (wave 2, after 235-01)
- [ ] 235-05-PLAN.md — 2 E050 on resource (wave 3)
- [ ] 235-06-PLAN.md — function arity above 22 (wave 4)
- [ ] 235-08-PLAN.md — widened smoke helper, 16 no-candidate packages, docs, final measurement (wave 5)

Phase 214 gains `214-02-PLAN.md` (wave 2, after 235-02).

### Phase 215: ARROW-CLOSE-01 — Closure, Ratchet Guard and Docs

**Milestone**: v0.32
**Goal:** Full Arrow support is proven on every lane and kept: a CI ratchet stops the Arrow refusal count from ever rising, and the docs say what Arrow support means.
**Requirements**: ARROW-11
**Depends on:** Phases 207-214 and 235 (every cause fixed or on the approved list; totals come from the post-repair measurement).
**Success criteria:**
1. Every lane (every in-scope module in the consumer lane, the arrow-core plugin-source lane, Gradle, sbt and Mill) reports refused = 0 and failed = 0, except entries on the committed, user-approved intended-negatives list, which names each declaration and its reason.
2. `scalac -Werror` compiles the full derived surface of every in-scope module, and the real-JVM smoke call per module passes.
3. A CI guard (tested red then green, reading the Phase 206 JSON) fails when the refused count, the scalac failure count or the intended-negatives list grows; a new Arrow release at a new pin must re-run the census and the guard fails until it is clean.
4. The known-gap guard budget is unchanged from the start of the milestone, and the Arrow rows of `docs/FEATURE_PARITY.md` and `docs/UNSUPPORTED_CONSTRUCTS.md` match the census.
**Plans:** not yet sized (see list)

Plans:
- [ ] 215-01-PLAN.md — plans after Phases 205-214


### Phase 216: PERF-CENSUS-01 — Performance and Algorithm Census

**Milestone**: v0.33
**Goal:** Every place where cost can grow faster than the input, or where work is repeated or wasted, is listed with a measurement, so fixes are chosen from data and not from reading code.
**Requirements**: PERF-01
**Depends on:** nothing (read-only; the pickler and erasure loop fix of backlog 999.2 is the reference).
**Success criteria:**
1. A committed census covers the eight areas of the milestone bullet: recursive sites (about 190 `DeepRecursiveFunction` uses over 13 files at the start), collection and string loops, lookups and data structures, I/O and metadata reads, memory, parallelism, tool overhead and the runtime cost of emitted Scala.
2. Each row names the input dimension it grows with (nesting depth, member count, class count, module size, type-argument depth) and is marked linear, superlinear, wasteful (repeated or unused work) or harmless, with the bound stated for harmless ones.
3. Every suspect has a measurement taken by a test (cost at n and 2n, allocation count, heap peak or call count) and not by a committed timing tool; whole-pipeline numbers use real inputs (`arrow-core`, a stdlib-sized jar, generated 20000-deep chains).
4. The table is ranked by gain (growth order or waste) against how large the dimension gets on real inputs, and the top rows become the Phase 217 and 218 work list.
**Plans:** 2 plans

Plans:
- [ ] 216-01-PLAN.md — static census across the eight areas
- [ ] 216-02-PLAN.md — measurements for every suspect and the ranked table

### Phase 217: PERF-FIX-01 — Fix Proven Superlinear Sites

**Milestone**: v0.33
**Goal:** Each item the census proves superlinear or wasteful is fixed without changing a single emitted byte.
**Requirements**: PERF-02
**Depends on:** Phase 216.
**Success criteria:**
1. For every item on the fix list a test is written first and fails (growth ratio above the linear bound, or allocation or call count above the target), then passes after the change.
2. Emitted output is identical before and after: pickle SHA-256 pins, javap parity and the derived-jar comparison show no difference for the existing fixtures.
3. Where a loop replaces a `DeepRecursiveFunction` the reason is one sentence in the KDoc; the rest keeps `DeepRecursiveFunction` for stack safety. Fixes in the other areas (lookups, I/O, caching, parallelism) state the measured before and after in the commit message.
4. No new known-gap pin and no budget change.
**Plans:** not yet sized (see list)

Plans:
- [ ] 217-01-PLAN.md — plans after Phase 216 (one per item group, whatever area the census ranks highest)

### Phase 218: PERF-ALGO-01 — Pipeline Algorithm Review on Large Inputs

**Milestone**: v0.33
**Goal:** The derivation pipeline scales near-linearly with module size, and any step that does not is named and fixed or accepted.
**Requirements**: PERF-03
**Depends on:** Phase 216 (the census gives the suspects); can overlap Phase 217.
**Success criteria:**
1. Derivation wall-clock and allocations are measured at three input sizes (a small module, `arrow-core`, a stdlib-sized jar) and per stage (metadata extraction, mapping, emission, pickling, jar assembly), and the growth per stage is stated.
2. Any stage whose cost grows faster than linear in class count or member count has a cause named in code (the data structure or the repeated scan) and a fix or an accepted-with-reason entry.
3. The derived-jar cache and the parallel per-unit emission are checked for lost work (repeated derivation, repeated reads) and for shared mutable state.
**Plans:** not yet sized

Plans:
- [ ] 218-01-PLAN.md — per-stage measurement at three sizes
- [ ] 218-02-PLAN.md — fixes or accepted entries

### Phase 219: PERF-GUARD-01 — Growth Guards and Closure

**Milestone**: v0.33
**Goal:** A fixed site cannot silently become superlinear again.
**Requirements**: PERF-04
**Depends on:** Phases 217-218.
**Success criteria:**
1. Each fixed item keeps a guard in the normal suite (a growth ratio, allocation or call-count bound at a small n, not a wall-clock limit), cheap enough to run on every PR; the two Deep tests of backlog 999.2 stay enabled.
2. The contributor docs state the rules the census produced (for example: no immutable-collection or string `+` around `callRecursive`, index instead of scanning, read a class file once) and point at the guard tests.
3. The census table is refreshed and every row is closed, fixed or accepted with a reason.
**Plans:** not yet sized

Plans:
- [ ] 219-01-PLAN.md — guard tests and docs


### Phase 220: RUNTIME-AUDIT-01 — Interop Audit

**Milestone**: v0.34
**Goal:** We know, from running real Scala against derived Kotlin libraries, where Scala code meets friction with Kotlin collections and other core types, and what `kettle-runtime` could do about each.
**Requirements**: RUNTIME-01, RUNTIME-02
**Depends on:** nothing (read-only plus throwaway probe code).
**Success criteria:**
1. A committed audit lists, per area, what a Scala caller writes today and whether it works: `List`/`Set`/`Map`/`Sequence`/`Iterable`/`Array` (calling `map`, `flatMap`, `filter`, `fold`, `toList`, `forEach` and building them), conversions both ways, nullable values, `Pair`/`Triple`, `Result`, ranges, lambdas and function types, `Unit`.
2. Each row is backed by a Scala snippet that was compiled and, where it can run, executed against a derived real jar (kotlin-stdlib and one real library per area); rows say works, works with friction (what the caller must write) or does not work (the compiler error).
3. Real consumers (arrow, ktor, kotlinx-html, kotest, koin) are searched for the friction they hit, so each gap names the library and call site that shows it.
4. The April 2026 `KotlinScalaConversion` typeclass and `research/kettle-runtime-expansion-candidates.md` are reviewed: what was there, why it went, what still applies.
**Plans:** 3/3 (delivered as one audit, 2026-11-16)

Plans:
- [x] 220-01-PLAN.md — probe harness and the collection rows (delivered together in AUDIT.md, no separate plan files)
- [x] 220-02-PLAN.md — the other core types and the consumer search (delivered together in AUDIT.md, no separate plan files)
- [x] 220-03-PLAN.md — prior-art review and the gap list (delivered together in AUDIT.md, no separate plan files)

### Phase 221: RUNTIME-DESIGN-01 — Ranked Proposals

**Milestone**: v0.34
**Goal:** The user picks which `kettle-runtime` features get built, from a ranked list with cost and risk.
**Requirements**: RUNTIME-03
**Depends on:** Phase 220.
**Success criteria:**
1. Each gap becomes a proposal: API sketch, where it lives (`kettle-runtime` or derivation), cost, value measured by how many consumer sites it removes friction from, and risks (binary compatibility, name clashes with Scala collections extensions).
2. The list is ranked and each proposal is marked build, defer or reject with a reason; a user checkpoint approves the build set and records it in the dashboard decisions.
**Plans:** not yet sized

Plans:
- [x] 221-01-PLAN.md — proposals, ranking, user checkpoint (PROPOSALS.md 2026-11-16; build set decided on the dashboard; Unit rule investigated in UNIT-RULE.md)

### Phase 222: RUNTIME-BUILD-01 — Approved Features

**Milestone**: v0.34
**Goal:** The features approved in Phase 221 exist (Flow helpers and the narrowed Unit given in `kettle-coroutines-runtime`, collection converters in `kettle-runtime`), each written test first.
**Requirements**: RUNTIME-04
**Depends on:** Phase 221.
**Success criteria:**
1. Each approved feature has failing tests first, then an implementation that compiles on every Scala leg in `kettleScalaPushLegs`.
2. Each feature is exercised from Scala against a derived real jar, not only against hand-written stubs.
**Plans:** 3 plans

Plans:
- [ ] 222-01-PLAN.md — Flow terminal helpers (collectAll/foreach/fold) in kettle-coroutines-runtime (wave 1)
- [ ] 222-02-PLAN.md — explicit Kotlin/Scala collection converters plus opt-in givens in kettle-runtime (wave 2, after 222-01)
- [ ] 222-03-PLAN.md — narrowed `Conversion[Unit, kotlin.Unit]` given in kettle-coroutines-runtime (wave 3, after 222-02; includes Kotlin fixture wiring)

### Phase 223: RUNTIME-CLOSE-01 — Docs, Site and Closure

**Milestone**: v0.34
**Goal:** Users can see what `kettle-runtime` gives them, and only what was verified.
**Requirements**: RUNTIME-05
**Depends on:** Phase 222.
**Success criteria:**
1. The docs and the landing page have a `kettle-runtime` block whose every claim comes from a test or a run recorded in Phase 220 or 222.
2. `docs/contributing/modules.md` describes the module as it is after the milestone.
**Plans:** not yet sized

Plans:
- [ ] 223-01-PLAN.md — docs and site block


## v0.24 Requirements

- [x] **DOCS-01** (Phase 165): `README.md` is reader-first: what Kettle is, a 5-minute example that was run, install coordinates, supported Kotlin and Scala versions, status and limits, links to the guide.
- [x] **DOCS-02** (Phase 166): `docs/` has a user guide (adopting Kettle) and a contributor part (architecture, modules, CI, pins) in separate places, and every existing page has a home or is deleted.
- [ ] **DOCS-03** (Phase 167): A complete list of supported Kotlin features, each with the mechanism that implements it, and a list of what does not work, each with the reason; both generated from or checked against the real registry and tests.
- [ ] **DOCS-04** (Phase 168): The repository root has `LICENSE`, `CONTRIBUTING.md`, `SECURITY.md`, `CODE_OF_CONDUCT.md` and issue and pull-request templates; the licence is the one the user chose.
- [ ] **DOCS-05** (Phase 169): A written public-readiness audit (secrets, personal data, internal paths and runner names, third-party licences, clean-clone build) with every finding fixed or accepted by the user.
- [ ] **DOCS-06** (Phase 170): Publishing coordinates (Maven Central group, Gradle plugin id, artifact names, POM metadata) are fixed, documented and checked locally; no publishing CI.
- [ ] **DOCS-07** (Phases 145, 148, 999.8, 999.9, 999.10): tooling closure carried into v0.24 as listed in the v0.24 milestone bullet (LINT-01, SCALA-NIGHTLY-01 and the backlog items); their requirement IDs stay with those phases.
- [ ] **KTLINT-02** (Phase 226): The pinned ktlint is 2.0.x, `config/ktlint/unparseable.txt` is empty (or holds only files with a recorded reason), `ktlintCheck` is green over every non-fixture Kotlin file, and no behaviour changes (javap parity and test counts per module).

### Phase 165: README-01 — Reader-First README

**Goal:** A first-time reader learns in the README what Kettle is, runs a 5-minute example and finds the install coordinates, without opening `docs/`.
**Requirements**: DOCS-01
**Depends on:** Phase 170 for the final coordinates (use the current `com.halotukozak` names; update once 170 closes). Not blocked on Phase 151 (limits link to the guide).
**Success criteria:**
1. The README sections are: what and why, 5-minute example, install, supported versions, status and limits, links; the version table equals `docs/COMPATIBILITY.md` (checked by a script or by hand with the diff recorded).
2. The example was run from a clean checkout and its output is pasted verbatim; the command is in the README.
3. Every relative link resolves (link check run and recorded); no claim of "supports all of Kotlin": limits point to the guide.
4. The old README text is not lost: facts moved to `docs/` pages (Phase 166) are listed in the plan summary.
**Plans:** 3 plans
Plans:
- [x] 165-01-PLAN.md — link checker, README fact inventory, move the facts that have no docs home
- [x] 165-02-PLAN.md — run the feature-showcase example from a clean checkout and record the output verbatim
- [x] 165-03-PLAN.md — reader-first README, claim checks, moved-facts summary

### Phase 166: DOCS-SPLIT-01 — Split `docs/` Into a User Guide and Contributor Internals

**Goal:** `docs/` separates what an adopter reads from what a contributor or agent reads, with an index.
**Requirements**: DOCS-02
**Depends on:** none (structure and prose only). Can run in parallel with Phase 151; the feature list and the not-working register are Phase 167.
**Success criteria:**
1. `docs/` has an index; the guide part covers architecture overview, how to adopt Kettle (Gradle, sbt, Mill, scala-cli as supported today), configuration and troubleshooting; the contributor part holds the module map, CI, test pins, version targets.
2. A table maps each of the 11 current pages to its new place (moved, merged, split or deleted); no page disappears without a row.
3. Every claim about a build step or task name was checked against the current build files (the plan records how); planning IDs (phase numbers, requirement IDs) do not appear in the guide.
4. Link check green; `docs/CI.md` and other files referenced by CI scripts (path filters, selector) are not broken: the CI selector tests pass.
**Plans:** 4 plans
Plans:
- [x] 166-01-PLAN.md — link checker, link baseline, reference inventory, layout and 11-page mapping table
- [x] 166-02-PLAN.md — contributor part: move five pages, split the architecture page, update references
- [x] 166-03-PLAN.md — guide part: move five pages, docs index, README links, CI-safety check
- [x] 166-04-PLAN.md — configuration and troubleshooting pages, build-claim check, identifier scrub, mapping summary

### Phase 167: DOCS-FEATURES-01 — Full Kotlin-Feature List and the Not-Working Register

**BLOCKED on Phase 151 (UNSUP-ZERO-01) finishing** (its remaining plans change what works; writing earlier produces stale pages). Also depends on Phase 166 for the page location.
**Goal:** The user's full-docs request (2026-09-16 items 3 and 4): a complete list of Kotlin features Kettle handles, with how each is achieved, and a list of what does not work, with why.
**Requirements**: DOCS-03
**Depends on:** Phase 151 closed; Phase 166.
**Success criteria:**
1. Each supported feature row names the mechanism (for example the default-argument mask bridge, folded outer parameter for inner classes) and a test or fixture that proves it; rows without a proof are not listed as supported.
2. The not-working list equals the final `UnsupportedConstruct` registry and `docs/UNSUPPORTED_CONSTRUCTS.md` after 151 (a script or test compares the two lists), each with the reason; if the registry is empty the page says so and lists the remaining design limits (for example the stdlib-reach issue scala/scala3#27176).
3. `docs/FEATURE_PARITY.md` and the new list agree (no feature in one and missing in the other); disagreements are resolved against code, not planning prose.
4. A reviewer who has not read the planning files can find, for any Kotlin construct, whether it works.
**Plans:** 0 plans

### Phase 168: REPO-FILES-01 — Licence and Community Files

**BLOCKED on the user's licence decision** (dashboard decision `licence-choice`, queued 2026-11-14). Do not pick a licence in the plan.
**Goal:** The repository carries a licence and the standard community files.
**Requirements**: DOCS-04
**Depends on:** the licence decision; Phase 169 third-party licence results (the chosen licence must be compatible with the dependencies).
**Success criteria:**
1. `LICENSE` holds the chosen licence text unchanged; the README and the published POM metadata name it (POM part checked in Phase 170); the file-header decision (headers or none) is the user's answer, applied or consistently not applied.
2. `CONTRIBUTING.md` (build, test, format commands that were run), `SECURITY.md` (a private reporting channel the user named), `CODE_OF_CONDUCT.md` and issue and PR templates exist under `.github/`; the contact address is supplied by the user, not invented.
3. The templates render (checked on a draft in the private repo, no comments posted) and the commands in `CONTRIBUTING.md` match `docs/CI.md`.
**Plans:** 0 plans

### Phase 169: PUBLIC-AUDIT-01 — Public-Readiness Audit

**Goal:** Everything that would be embarrassing or harmful once the repository is public is found and either fixed or accepted by the user. Making it public stays in v1.0.0.
**Requirements**: DOCS-05
**Depends on:** none to start; best after Phases 157 and 155 (shipped in v0.22) and before 168 completes. Fixes to history are not done here: findings in history go to the v1.0.0 purge plan.
**Success criteria:**
1. A written audit lists the checks and results: secret scan of the tree and of all history (tool and version named), personal data (names, emails, local paths such as `/Users/...`), internal runner names and hosts in `ci.yml` and docs, `.planning` references from tracked files, and a dependency licence report with compatibility against the chosen licence.
2. A clean-clone build and test from scratch (no caches, no local config) is run once; the result and the exact commands are recorded.
3. Each finding has a state: fixed (commit), accepted (user decision id) or deferred to v1.0.0 with a reason; zero findings stay unclassified.
**Plans:** 3 plans

Plans:
- [ ] 169-01-PLAN.md — secrets, personal data, runner names and planning references: tree and history evidence
- [ ] 169-02-PLAN.md — clean-clone build and third-party licence report
- [ ] 169-03-PLAN.md — classify findings, history-purge list, user decisions, close the audit

### Phase 170: COORDS-01 — Publishing Coordinates

**Goal:** The names under which Kettle will be published are fixed and verified locally. Publishing CI is v0.28 and is out of scope.
**Requirements**: DOCS-06
**Depends on:** none; the licence field in the POM waits for the licence decision (Phase 168). Maven Central namespace ownership for `com.halotukozak` is a user action (the namespace itself is decided).
**Success criteria:**
1. The group (`com.halotukozak`), each artifact id, the Gradle plugin ids (`com.halotukozak.kettle`, `com.halotukozak.kettle.consumer`) and the sbt/Mill plugin coordinates are listed in one doc page and equal what `publishToMavenLocal` produces (checked by running it and listing the repository).
2. Each published POM has name, description, URL, licence, developers and SCM; the licence entry stays a placeholder-free value only after the decision, and the plan says which fields wait.
3. A test or script fails when a publishable module lacks the metadata or uses a different group.
4. Nothing is uploaded to any remote repository.
**Plans:** 3 plans (replanned 2026-11-19: no committed checker; criterion 3 is met by scratch RED/GREEN evidence, the lasting guard is the failing lookup of a module's description in the shared POM block, nothing guards the group)

Plans:
- [ ] 170-01-PLAN.md — shared POM metadata and Apache-2.0 licence for every Gradle publication, verified by a scratch check against a temporary local publish
- [ ] 170-02-PLAN.md — sbt and Mill metadata aligned with the Gradle POM
- [ ] 170-03-PLAN.md — docs/contributing/publishing.md checked against the publish output (after 170-01 and 170-02 are merged)

### Phase 226: KTLINT-02 — Bump ktlint to 2.0 and Empty the Unparseable List

**Milestone**: v0.24 (drafted 2026-11-18 on user decision `draft-phase`; supersedes backlog Phase 999.10, which keeps its measurements)
**Goal:** The pinned ktlint is the 2.0 line and `config/ktlint/unparseable.txt` is empty, so every non-fixture Kotlin file is style-checked, with no behaviour change.
**Requirements**: KTLINT-02
**Depends on:** Phase 148 (closed; `KettleKtlint.kt` already picks `io.github.ktlint.core.Main` for a 2.x version and fetches the GitHub release asset). Timing (user decision 2026-11-15, `alpha-after-151`): the bump and the mass format (plans 02 and 03) run in the window after Phase 151 closes and while no engine pull request is open, because the format touches most Kotlin files; plan 01 (spike on a scratch branch, no tracked change on main) may run any time. Stable 2.0.0 does not exist yet (only 2.0.0-ALPHA-4, pre-release published 21 August 2026); the pin is ALPHA-4 unless the stable release appears before plan 02 starts, in which case plan 01's numbers are re-measured against it.
**Verified facts (2026-11-18, GitHub release page):** latest stable is 1.8.0 (14 November 2025); 2.0.0-ALPHA-4 is the only 2.x release and earlier alphas are not published; Maven group moved `com.pinterest.ktlint` to `io.github.ktlint`, namespace `io.github.ktlint.core`; the notes list "positional name based destructuring" support and a Kotlin 2.4.0/2.4.10 base, rules now all run on a node before the walk moves on (possibly breaking for rules that edit visited nodes), `ConditionWrappingRule` and `DiscouragedCommentLocationRule` removed, Java 8 and 11 dropped. The release notes do NOT mention collection literals or companion blocks; the claim that ALPHA-4 parses them rests only on the 2026-11-13 probe (zero parse errors over the 190 files then listed) and is re-measured by plan 01 over today's 195.
**Measured today (main, 2026-11-18):** `config/ktlint/unparseable.txt` has 195 entries; no `config/ktlint/baseline.xml` is committed (0 entries; the "17 line-keyed entries" in 999.10 are obsolete); `ktlintCheck` is green on 1.8.0; the 2026-11-13 probe found 381 findings in 83 files under ALPHA-4 (recount).
**Success criteria:**
1. Plan 01 records on a scratch branch: files on the list that ALPHA-4 parses (expected 195 of 195), parse failures with their cause, and the finding count per rule over the whole non-fixture tree, with 1.8.0 findings as the control.
2. After the bump: `config/ktlint/unparseable.txt` has 0 entries (from 195), or each remaining entry has a one-line reason in the plan summary; the stale-entry guard in `ktlintCheck` (`now parses`) passes with the list empty.
3. `config/ktlint/baseline.xml` is absent (0 entries, as today) or every entry is justified in the summary; no rule is disabled in `.editorconfig` to reduce counts.
4. `./gradlew ktlintCheck` reports 0 violations and 0 unparseable-list problems on CI; the check covers the 195 formerly excluded files (checked count rises by 195).
5. No behaviour change: `148-tools/javap-parity.py` shows an empty diff and `test-counts.py compare` identical counts per module, including the formerly unformatted files.
6. `docs/contributing/ci.md`, the build-hygiene skill and the dependency pin comment name the real version and no longer describe an unparseable list.
**Plans:** 3 plans

Plans:
- [ ] 226-01-PLAN.md — spike on a scratch branch: parse and findings measurement under 2.0.0-ALPHA-4 (no tracked change)
- [ ] 226-02-PLAN.md — bump the pin, autofix, empty the unparseable list, parity proof (waits for the post-151 window)
- [ ] 226-03-PLAN.md — docs, skill and pin-comment updates; CI proof

### Phase 227: DETEKT-01 — Enforce the Config-Only Code Conventions with detekt

**Milestone**: v0.24 (drafted 2026-11-18 on user decision `detekt-adoption` = `cheap-subset`)
**Goal:** detekt is the standing guard of repo state (user direction 2026-11-18: use it for general upkeep, not only a few rules). The conventions it can express with configuration alone, plus the built-in rule sets whose findings measure as mostly true positives, are enforced in CI with per-module baselines and a count ratchet, so a new violation fails the build and old ones can only shrink; no custom detekt rule is written in this phase.
**Requirements**: DETEKT-01
**Depends on:** Phase 226 is independent (ktlint stays the formatter; detekt style rules stay off). The `shouldBe` import ban waits for the pull request that migrates tests to `shouldEqual` to merge (today 326 files import `shouldBe`). Plan 01 may start any time.
**Measured in the spike (2026-11-18, `scratchpad/detekt-spike.md`):** only detekt 2.0.0-alpha.6 (plugin `dev.detekt`) works with our Kotlin; the type-resolved tasks take about 35 s on all modules and are required for `!!`, ForbiddenMethodCall and ElseCaseInsteadOfExhaustiveWhen; one analyzer crash on `RuntimeBackingSpecCodecParse.kt` (analyzer on Kotlin 2.4.10, sources on 2.5.0-Beta2) was worked around with an exclude; the configuration cache is compatible; no ratchet exists for shrinking baselines. Precise rules: `!!` (3 in main, about 33 in tests, 7/7 sampled true), ForbiddenImport for `java.util.zip.ZipFile` (6 files), ForbiddenComment regex for GSD ids and KNOWN-GAP (29 hits), `requireNotNull` (32 uses, some legitimate). Not expressible without a custom rule (out of scope here): `else -> error`, raw String `internalName`/`descriptor` parameters, `as?`, `continue`, ASM access flags.
**Success criteria:**
1. Plan 01 records the version pin, the minimal `detekt.yml`, the analyzer-crash excludes and the CI wall-clock cost on a scratch branch, with no tracked change on main.
2. detekt runs in CI with type resolution on every module; a deliberately added `!!` in a scratch commit fails the job (red path shown once).
3. Per-module baselines hold only the pre-existing violations (about 70 IDs expected for the config-only set); the summary lists the count per rule.
4. The rules enforced are exactly the config-only subset (`!!`, `ZipFile` import, GSD-id and KNOWN-GAP comments, `requireNotNull` at non-boundary sites, and the `shouldBe` import ban once the test migration has merged); ktlint output is unchanged and no existing guard script is removed.
5. `.planning/CONVENTIONS.md` and the build-hygiene skill state which rules detekt now enforces and which stay review-only.
**Plans:** 3 plans

Plans:
- [ ] 227-01-PLAN.md — scratch-branch spike: pin, minimal config, crash excludes, red-path proof, CI cost (no tracked change)
- [ ] 227-02-PLAN.md — wire detekt into build and CI with baselines; docs and conventions update
- [ ] 227-03-PLAN.md — measure the built-in rule sets (complexity, style, potential-bugs, performance, naming, comments, coroutines) over the whole repo; pick the rules whose findings are mostly true positives; add a ratchet so baseline counts can only shrink (detekt does not fail on stale baseline entries)

---

### Phase 228: SUPPRESS-CENSUS-01 — Census of Every Remaining Suppress

**Milestone**: v0.35 (drafted 2026-11-18, scope not yet approved)
**Goal:** a list of every `@Suppress`, `@file:Suppress` and `@nowarn` still in tracked code, grouped by rule, each classified: removable by a type or model change, removable by a config change, or irremovable with the reason. Measurement first; no production edit.
**Requirements**: SUPPR-01
**Success criteria:**
1. The count matches `.github/suppress-budget.txt`; the list names file, rule and the classification of each.
2. Every "removable" entry names the concrete change (type, helper, config) and the files it touches; every "irremovable" entry names the API that forces it.
3. A ranked order of removal slices, with conflicts against open pull requests noted.

### Phase 229: SUPPRESS-REMOVE-01 — Remove the Removable Suppresses

**Milestone**: v0.35
**Goal:** remove the suppresses classified removable, one group per slice, test first, emitted bytes unchanged, `.github/suppress-budget.txt` lowered in the same change.
**Requirements**: SUPPR-02
**Depends on:** Phase 228.
**Success criteria:**
1. Each slice lowers the budget by exactly the number of suppresses it removes and adds none.
2. No rule is disabled globally or moved into a baseline to achieve a removal.
3. CI is green on every slice and the javap-parity and SHA-256 pins are unchanged.

### Phase 230: SUPPRESS-CLOSE-01 — Closing Census and Documentation

**Milestone**: v0.35
**Goal:** the final suppress count and the reason for each remaining one are recorded, and the contributor docs state the policy.
**Requirements**: SUPPR-03
**Depends on:** Phase 229.
**Success criteria:**
1. The closing census equals the budget and every remaining suppress has a recorded reason.
2. `docs/contributing` states that the budget only goes down and how a suppress is justified.

### Phase 231: TIDY-CENSUS-01 — Census of Unused Code, Tests, Scripts and Resources

**Milestone**: v0.36 (drafted 2026-11-18, scope not yet approved)
**Goal:** a list of everything that can be removed, each with evidence. Measurement first; no deletion.
**Requirements**: TIDY-01
**Depends on:** v0.27 closed (so the census does not repeat its removals).
**Success criteria:**
1. Each candidate names the reference search that found no user (command and result) and whether a build proves it.
2. Tests are listed separately with the reason: subject gone, duplicate of a named test, or asserts nothing; a candidate with no covering test elsewhere is marked keep.
3. Python and shell scripts are listed with who calls them (workflow, build file, doc, another script) or "nobody".

### Phase 232: TIDY-REMOVE-01 — Remove Unused Code, Tests and Resources

**Milestone**: v0.36
**Goal:** the census candidates are removed one group per slice, with a before and after build and test count.
**Requirements**: TIDY-02
**Depends on:** Phase 231.
**Success criteria:**
1. Every removed test is named with its reason in the pull request; test counts change by exactly that list.
2. Emitted bytes and javap parity are unchanged; CI is green on every slice.

### Phase 233: TIDY-SCRIPTS-01 — Remove Unused Tooling and Guard Against New Orphans

**Milestone**: v0.36
**Goal:** scripts nobody calls are removed, and CI fails on a new script no workflow, build file or doc references.
**Requirements**: TIDY-03
**Depends on:** Phase 231.
**Success criteria:**
1. The guard is a tested script shown red on an orphan and green after removal.
2. No script a workflow or doc names is removed.

### Phase 234: TIDY-GUARD-01 — detekt Guards, Closing Census and Docs

**Milestone**: v0.36
**Goal:** the conventions the tidy establishes are enforced by detekt (config-only where possible), each with the baseline ratchet, and the closing census records the result.
**Requirements**: TIDY-04
**Depends on:** Phases 232 and 233.
**Success criteria:**
1. Each new rule is shown red on a scratch violation and green on main; baselines only shrink.
2. `docs/contributing` states which tidy conventions are enforced and which stay review-only.

## v0.31 Requirements

- [ ] **SITE-01** (Phase 171): `site/` is an Astro Starlight project that builds reproducibly from a committed lockfile with exact pinned versions, no outbound requests, and a smoke check.
- [ ] **SITE-02** (Phases 171, 172): the site's prose comes only from `docs/guide/` and `docs/COMPATIBILITY.md` through a tested sync; every guide page has title, description and a place in an ordered sidebar.
- [ ] **SITE-03** (Phase 173): a designed landing page (hero, real Kotlin to Scala example, three ways in, versions strip from COMPATIBILITY, honest status and limits) in light and dark, accessible, readable without JavaScript, approved by the user.
- [ ] **SITE-04** (Phases 172, 174): CI builds the site on pull requests and main, fails on broken internal links, and uploads a preview artifact; the deploy job exists but is disabled; the Gradle CI ignores site-only changes.
- [ ] **SITE-05** (Phase 175): Lighthouse thresholds (measured, then enforced) for accessibility, best practices, SEO and performance.
- [ ] **SITE-06** (Phase 175): nothing is exposed before the public release (machine-checked: no active deploy, no private details, noindex), the deploy switch-on is documented step by step, and the README is short and links to the guide.


## v0.32 Requirements

- [x] **ARROW-01** (Phase 205): Every in-scope `io.arrow-kt` module at the pinned release is listed from Maven metadata and measured in the consumer lane, with a per-module, per-cause table; NEW causes are listed.
- [ ] **ARROW-02** (Phase 206): scalac compiles the whole derived surface of every in-scope module, a real-JVM smoke call per module passes, Gradle, sbt and Mill derive Arrow, and one JSON schema is the ratchet source.
- [ ] **ARROW-03** (Phase 207): A generic `@JvmInline value class` works in direct parameter, return, receiver and property positions (plans 151-62, 151-64).
- [ ] **ARROW-04** (Phase 208): Default-argument overloads that collide on the JVM derive and run (plan 151-34).
- [ ] **ARROW-05** (Phase 209): Reified inline functions work or are approved intended negatives, and no ClassTag variant throws at runtime (plans 151-65..69, PR #79).
- [ ] **ARROW-06** (Phase 210): Kotlin annotation classes are derived and applicable from Scala.
- [ ] **ARROW-07** (Phase 211): An `internal` value-class constructor keeps a factory (plan 151-63), with `internal` mapped to `private[pkg]` (user decision 2026-11-15).
- [ ] **ARROW-08** (Phase 212): A sealed type with a child declared inside another class is emitted sealed with exhaustiveness.
- [ ] **ARROW-09** (Phase 213): Extension properties derive and are callable.
- [ ] **ARROW-10** (Phase 214): Every cause found by the extended census is fixed or on the user-approved intended-negatives list.
- [ ] **ARROW-12** (Phase 235): The optics plugin jars are measured lanes and the retrofit2/okhttp3 probe dependencies are part of the repo.
- [ ] **ARROW-13** (Phase 235): Every cause found by the first full Arrow surface measurement is diagnosed on emitted output and either fixed with a proof test or documented as a counted real Kotlin limit.
- [ ] **ARROW-14** (Phase 235): The widened smoke helper is in the repo, the no-candidate packages have causes, and the arity-23 members compile.
- [ ] **ARROW-11** (Phase 215): Every lane shows refused = 0 and failed = 0 except approved intended negatives; scalac compiles the full derived surface; a CI ratchet keeps the Arrow counts from rising; docs match the census.

## v0.33 Requirements

- [ ] **PERF-01** (Phase 216): A committed census covers recursive sites, collection and string loops, lookups, I/O, memory, parallelism, tool overhead and emitted-code cost, each row with its input dimension and a measurement; harmless ones state their bound.
- [ ] **PERF-02** (Phase 217): Each item the census proves superlinear or wasteful is fixed test-first, with emitted bytes unchanged (pickle pins, javap parity).
- [ ] **PERF-03** (Phase 218): Per-stage cost of the pipeline is measured at three input sizes; every stage that grows faster than linear is fixed or accepted with a reason.
- [ ] **PERF-04** (Phase 219): Guard tests keep each fixed item from regressing, and the contributor docs state the rules.

## v0.34 Requirements

- [ ] **RUNTIME-01** (Phase 220): A committed audit lists Scala-Kotlin interop friction per area (collections, nullability, pairs, Result, ranges, lambdas, Unit), each row backed by Scala code that was compiled and, where possible, run.
- [ ] **RUNTIME-02** (Phase 220): Each gap names the real consumer (arrow, ktor, kotlinx-html, kotest, koin) and call site that shows it, and the earlier `KotlinScalaConversion` work is reviewed.
- [ ] **RUNTIME-03** (Phase 221): Proposals are ranked with cost, value and risk, and the user approves the build set.
- [ ] **RUNTIME-04** (Phase 222): The approved features are in `kettle-runtime`, test first, on every Scala leg, exercised against a derived real jar.
- [ ] **RUNTIME-05** (Phase 223): Docs and the landing page describe `kettle-runtime` using only verified claims.


## v0.25 Requirements

- [x] **PINS-01** (Phase 177): A census ties every pin and every `@Disabled` test to its flip condition, its gap group and an owning phase; every row is marked ran (assertion flipped, symptom recorded) or read, and none stays unclear.
- [x] **PINS-02** (Phase 177): CI fails when a `@Disabled`/`@Ignore` or a source marker appears without a well-formed `KNOWN-GAP: <reason>; flips when <condition>` and when the pin count exceeds a committed budget (ratchet); the 999.4 spike tests are an explicit allow-list.
- [x] **PINS-03** (Phase 178): A Scala implementor can call plain and defaulted members of a derived Kotlin interface, and delegated primitive-bound generic var setters link; the 3 pins flip to passing tests.
- [x] **PINS-04** (Phase 179): `Point(1)` on a class with a defaulted constructor parameter compiles and runs via a reduced-arity companion apply; the pin flips.
- [x] **PINS-05** (Phase 180): Types declared inside a Kotlin companion are reachable from Scala through the companion object, and a real class with a non-identifier name is refused early with a diagnostic (user decision 2026-11-14); the pins (with -jar twins) flip.
- [ ] **PINS-06** (Phase 181): Every remaining pin is classified (stale, intended negative, upstream-blocked, real gap); stale ones are deleted, intended negatives become documented non-pins.
- [ ] **PINS-07** (Phase 181): The pin budget is 0 for own-work gaps (upstream-blocked ones counted apart under `KNOWN-GAP-UPSTREAM`, user decision 2026-11-14; larger real gaps are listed for the next milestone); the guard enforces it.
- [x] **PINS-08** (Phase 182): `DeepRuntimeBackingSpecTest` and `DeepTreePicklerTest` are enabled at a reduced depth with a growth-rate assertion after the pickler fix removes the cubic re-copy, with the pickle byte-equality regression test; backlog 999.2 closes.

## 4. Requirements (add under "v0.26 Requirements" / "v0.27 Requirements" headings, same style as DOCS-05)

- [x] **REFAC3-01** (Phase 185): A tested census gives file and function sizes (targets 500 / 40 lines), a headless IDEA inspection with findings routed, and a conflict map against the open Phase 151 PRs.
- [ ] **REFAC3-02** (Phase 186): The open duplication list (constants, type literals, `jvmOwnerIsStatic`, `URLClassLoader`, `AnnotationNode.value`, Gradle probes) is closed with javap parity and per-testcase parity per slice.
- [ ] **REFAC3-03** (Phase 187): Reinvented wheels are replaced only after an equivalence verdict backed by a characterisation test.
- [ ] **REFAC3-04** (Phase 188): The largest engine functions and files are split along documented seams; the pickler is proven by a TASTY hash snapshot, the rest by javap and test parity.
- [x] **REFAC3-SUPPRESS-01** (Phase 192): Every suppress in the repo (arrow vendored fixtures excluded) is removed or justified with a comment, and a CI guard with a one-way ceiling keeps it that way.
- [ ] **CLEAN-01** (Phase 189): Tracked files without a consumer are removed group by group, found by reference and dynamic-access analysis.
- [ ] **CLEAN-02** (Phase 190): No planning residue or narration comments remain outside the allowed places; test renames are proven by a rename table.
- [ ] **CLEAN-04** (Phase 189): The vendored Arrow 2.2.3 source tree is replaced by a pinned, cacheable, configuration-cache-safe test-time clone; the coverage baseline is kept as a pin-checked file and no test changes what it asserts.
- [ ] **CLEAN-03** (Phase 191): Stale worktrees, branches and ignore patterns are pruned as approved, and a CI grep gate, proven red then green, prevents regressions.

Traceability: REFAC3-01 185, REFAC3-02 186, REFAC3-03 187, REFAC3-04 188, REFAC3-SUPPRESS-01 192 (Complete 2026-11-17), CLEAN-01 189, CLEAN-02 190, CLEAN-03 191, CLEAN-04 189 (the rest Pending).


- [ ] **PUBLISH-01** (Phase 195): A release version is derived from a `vX.Y.Z[-pre]` tag by a tested script and accepted by the build only as an explicit `-PreleaseVersion`; every publishable module produces main, sources and javadoc jars, POM and module metadata, enforced by the publication checker; the default snapshot build is unchanged.
- [ ] **PUBLISH-02** (Phase 196): Artifacts are signed from an in-memory key in the environment (required only for release versions, verified locally with a throwaway key); the Central Portal upload mechanism and the plugin-portal path are chosen and wired but cannot upload without a release version, credentials and an explicit flag; the sbt and Mill plugins are released the same way (release-aware version, signing, inert publication, covered by the checker); credential creation is a recorded user checkpoint and the namespace, licence-header and security-contact decisions are applied, not re-asked.
- [ ] **PUBLISH-03** (Phase 197): A tested checker enforces the runner and secret rules; a pull-request dry run on GitHub-hosted runners proves signed publication of the Gradle modules and the sbt and Mill plugins with no real secret (launcher availability on the hosted runner is the proof the plugins' publication is conditional on); a `v*`-tag release workflow runs verify, the full CI gate, an approval-protected `release` environment (deployment policy: `main` and tags `v*`) and a GitHub release, with secrets only in the publish job.
- [ ] **PUBLISH-04** (Phase 198): One rehearsal with a pre-release version staged and dropped is recorded, and `docs/RELEASING.md` lets a maintainer release `v1.0.0` from the runbook; no document claims anything is published.
- [ ] **IDIOM-01** (Phase 199): A script-backed census and baseline exist for every idiom lens, inline use and value-class candidate, with one ranked list that the user approved.
- [ ] **IDIOM-02** (Phase 200): The approved idiom rows are applied module by module, each slice behaviour-preserving under proof P1-P4.
- [ ] **IDIOM-03** (Phase 201): Every `inline fun` and higher-order function is judged by a written rule; each added or removed `inline` is backed by a bytecode-size or allocation measurement.
- [ ] **IDIOM-04** (Phase 202): The existing value classes are audited, domain-concept String and primitive candidates are ranked with boxing, mangling, Java and reflection cost, and one pilot is migrated test-first.
- [ ] **IDIOM-05** (Phase 203): The approved candidates V2 (typed names in testkit and class facts), V3 (`JvmInternalName`, five slices after the spike) and V7 (`Descriptor`) are migrated in batches of at most about 600 sites, each proven before the next.
- [ ] **IDIOM-06** (Phase 204): A guard keeps the fixed idioms fixed, explicit API mode with deliberate `internal` is on for the published modules, and a closing census shows before and after.

## Ad-hoc merged work

Merged to `main` without a matching plan (decided 2026-11-16: one entry, no SUMMARYs):

- [x] Real-kotlinc consumer fixtures for Kotlin 2.2, 2.3 and 2.4 (#112)
- [x] Result receiver cases run on Kotlin 1.9 and 2.0 (#113)
- [x] Docs spell TASTy per the official Scala 3 name (#114)
- [x] Docs distinguish not applicable from not supported (#115)
- [x] Mirror-driven Show fixture for a data class and a sealed hierarchy (#117)
- [x] Docs mark lifted vararg and suspend-with-default gaps as lifted (#119)

## Backlog

### Phase 999.2: Fix the quadratic cost of 20000-deep nested-object chains in RuntimeBackingSpec.allFor and Scala3TreePickler.ownerReference, then re-enable the two Deep tests (REALIZED as Phase 182, closed 2026-11-16: PRs #123 and #132 merged; the Deep tests run enabled at depth 4000, see 182-02-SUMMARY.md. Earlier: PARTIAL 2026-11-13, constants cut; the two Deep tests stayed @Disabled at 20000 deep, output is Theta(depth^2))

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

### Phase 999.4: Re-enable the sbt, Mill and scala-cli spike tests and the Kotlin/Native probe in CI (MERGED into Phase 163, v0.29; PR #143 merged 2026-11-17)

**Goal:** To get CI green quickly so the older phases could be verified (user decision 2026-11-12), 16 test classes in `kettle-gradle-plugin` are `@Disabled` and the `kotlin-native` tag is excluded unless `-PkmpNativeProbe=true`. Cause: the self-hosted Linux runner has none of the launchers the tests resolve by default (`/opt/homebrew/bin/{sbt,mill,scala-cli}`), nor the Kotlin/Native toolchain. Disabled classes: KettleDoctorCrossToolTest, MillClasspathOverrideProbeTest, SbtBspExportProbeTest, SbtHostileNeighborProbeTest, SbtMajorVersionSplitProbeTest, SbtPluginArrowValidationTest, SbtPluginCacheNoOpTest, SbtPluginHostileNeighborTest, SbtPluginPurityTest, SbtPluginSubstitutionTest, SbtToolClasspathIsolationProbeTest, SbtZincRecompileSetProbeTest, ScalaCliExportMillTest, ScalaCliExportSbtTest, ShadowMavenRepoProbeTest, SpikeHarnessSmokeTest. Fix: install sbt, Mill (installed by the user on 2026-11-12) and scala-cli (`/usr/local/bin/scala-cli`) on the runner, pass `-PsbtLauncher`/`-PmillLauncher`/`-PscalaCliLauncher` in the `Test Gradle plugin` step of ci.yml, decide on a Kotlin/Native toolchain cache for `-PkmpNativeProbe=true`, then remove every `@Disabled` and restore the loud-failure behaviour.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.5: Clean up local git worktrees: merge or delete (MOSTLY DONE 2026-11-12) — ABSORBED into Phase 191 (user ok 2026-11-14)

**Goal:** Dozens of local worktrees have piled up from agent and verification runs (user request 2026-11-12): detached verification trees under the session scratchpads (`wt-*`, `lt-*`, `base-*`) and `.claude/worktrees/agent-*` (some locked, some on `worktree-agent-*` branches such as `worktree-agent-afd06af28abad26f1`). For each one decide: merge its commits into master (when they hold work not yet on master, checked with `git branch --contains` / `git log master..<head>`), or remove it (`git worktree remove`, then delete the leftover `worktree-agent-*` branch, then `git worktree prune`). Locked trees need `git worktree unlock` first, and only when no agent still runs in them. Produce a table (path, head, ahead-of-master commits, dirty or clean, decision) for approval before deleting anything with unmerged or uncommitted work; trees whose head is already an ancestor of master can go without asking.
**Done 2026-11-12:** 37 of 44 trees removed. Seven clean merged trees went first; the dirty or unmerged ones were backed up (tracked diff, untracked files as tgz, in ~/kettle-worktree-backup-2026-11-12, one directory per tree) and their heads kept as refs/backup/worktrees/<name> before removal. Remaining: the locked agent trees agent-a02efcd328e879291 and agent-a6a7b729e2eb49fd8 (unlock once sure no agent runs there), the three trees of the agents still running, leftover worktree-agent-* branches, and deleting the backup refs and backup directory after a retention period.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

### Phase 999.8: Stop requiring experimental Kotlin compiler flags in the library's published artifacts (BACKLOG)

**Goal:** Kettle's published modules should not depend on experimental or unstable compiler features (user decision 2026-11-13: having them in the library is probably a bad idea). Measured 2026-11-13: 12 module build files pass `-Xcollection-literals` (the `[...]` literals), `-Xcompanion-blocks-and-extensions` (`companion { }` blocks) and `-Xreturn-value-checker=full`, and the compiler-plugin and consumer modules add opt-in markers (`ExperimentalCompilerApi`, `UnsafeDuringIrConstruction`, compiler-configuration internals). Source built with the first two flags cannot be compiled by a stock Kotlin toolchain, and the language features may change or be removed before they stabilise, so every Kotlin line in the version matrix is exposed to their churn. They also force the ktlint `unparseable.txt` list (190 files: 136 on companion blocks, 56 on collection destructuring).
**Method (to scope when promoted):** (1) split flags by kind: syntax features (`-Xcollection-literals`, `-Xcompanion-blocks-and-extensions`) versus checker flags (`-Xreturn-value-checker=full`, which changes no emitted API and may stay if confined to Kettle's own build) versus opt-ins for compiler-plugin APIs (unavoidable while the plugin SPI is experimental, kept to the plugin modules); (2) decide per syntax feature whether to revert the affected files (362 collection-literal files, 136 companion-block files) to stable syntax (`listOf`, `companion object`) or to keep the flags only in modules that are not published; (3) a guard that fails the build when a published module's `freeCompilerArgs` contain an `-X` syntax flag; (4) shrink `config/ktlint/unparseable.txt` as a side effect. Ordering: not before Phase 148 closes; relates to the ktlint 2.0.0-ALPHA-4 probe (a newer ktlint removes the formatting cost, but not the toolchain exposure); touches the same files as 999.6, so schedule them apart.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

---

### Phase 999.9: Run scalafmt on the hand-written Scala sources and check it in CI (MERGED 2026-11-15: PR #59; only 1 of 25 files needed formatting)

**Goal:** Scala sources are not formatted today: `.scalafmt.conf` (scalafmt 3.11.5, dialect scala3, 120 columns, a `scala212` override for `kettle-sbt-plugin`) is run by nothing, and `docs/CI.md` says so (user observation 2026-11-13). Measured 2026-11-13: 888 tracked `.scala` files, of which 813 are `src/test/resources` fixtures and expected outputs whose text tests compare (must be excluded, as for ktlint), 50 sit in `.planning`, and only 25 are hand-written: `kettle-runtime` (12), `kettle-coroutines-runtime` (5), `kettle-sbt-plugin` (2), `kettle-mill-plugin` (2) and `examples` (4).
**Method (to scope when promoted):** (1) a `scalafmtCheck` / `scalafmtFormat` pair in `buildSrc`, next to `KettleKtlint.kt`, that excludes `src/test/resources` and `.planning` and honours the `fileOverride` for the Scala 2.12 plugin (decide between a Gradle scalafmt plugin and the scalafmt CLI fetched like ktlint); (2) format the 25 files with a no-behaviour-change proof: compile the touched Scala modules with `-Werror` and run their tests before and after, as in 148-03..05; (3) a step in the `lint` job running `scalafmtCheck` once (not per Scala leg); (4) replace the "not formatted" sentence in `docs/CI.md` and update the build-hygiene skill. Ordering: after the ktlint rollout (Phase 148 and the ktlint 2.0.0 bump) lands, so two formatter sweeps are not mixed; independent of 999.6.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)

---

### Phase 999.10: Bump ktlint to 2.0 and empty the unparseable-file list (BACKLOG, promote right after Phase 148)

> Superseded 2026-11-18 by Phase 226 (KTLINT-02); the measurements below stay as input. The `17 baseline entries` figure is obsolete: no baseline.xml is committed.

**Goal:** Move the pinned ktlint from 1.8.0 to 2.0.0-ALPHA-4 (or the stable 2.0.0 once released) and delete `config/ktlint/unparseable.txt`, so every Kotlin file is checked (user decision 2026-11-13). Measured 2026-11-13: ktlint 2.0.0-ALPHA-4 parses all 190 files that 1.8.0 cannot (136 with companion blocks, 56 with collection destructuring; zero parse errors in a run over the whole list). Running 2.0.0-ALPHA-4 over the whole repository gives 381 findings in 83 files (a probe over only the 190 formerly unparseable files showed 1488, so the rule set differs; recount with `ktlintCheck` after the bump). The main class moved to `io.github.ktlint.core.Main` in 2.x, and the CLI is fetched from GitHub Releases (`8d64f0a7`, because Maven Central rate-limits the runners with 429 and does not carry the prerelease); the version is still 1.8.0 in `gradle/libs.versions.toml`.
**Method:** (1) set `ktlint = "2.0.0-ALPHA-4"` in `gradle/libs.versions.toml`; (2) `./gradlew ktlintFormat` over the whole repository, excluding `src/test/resources` and fixtures as before; (3) empty `config/ktlint/unparseable.txt` and drop the guard that requires its entries to stay unparseable (or keep the guard with an empty list); (4) regenerate `config/ktlint/baseline.xml` (17 line-keyed entries in `RegistrarCompat.kt` and `LookupMatchers.kt` will move) or fix those findings; (5) prove no behaviour change as in 148-03..05: `148-tools/javap-parity.py` and `test-counts.py compare` per module, including the 190 files nobody has formatted yet; (6) `ktlintCheck` green with the configuration cache stored and reused; (7) update `docs/CI.md` and the build-hygiene skill. Risk: 2.0.0-ALPHA-4 is a prerelease; rules may shift before 2.0.0, so decide whether to wait for the stable release. Done by a separate agent on a branch (`ktlint-2-alpha4`) in a worktree. Relates to 999.8 (removing experimental flags would also remove the syntax ktlint 1.8.0 could not parse).
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)


### Phase 999.11: Make derived forwarders call the Kotlin accessor when a field-backed property has a custom getter or setter body (BACKLOG, decided 2026-11-19: fix in the next engine-fix milestone, site limitation entry already written)
**Goal:** A Kotlin property with a backing field and a custom accessor body (for example `var celsius: Int` with `set(value) { field = value.coerceIn(-50, 50) }`) behaves the same from Scala as from Kotlin. Today the derived Scala forwarders `celsius()` and `celsius_$eq` read and write the private field directly, so the accessor body is skipped silently (`thermostat.celsius = 90` then reads 90 instead of 50). A computed property without a backing field is not affected (its forwarders call `getX`/`setX`).
**Evidence:** found 2026-11-19 while building the site's "Custom getters and setters" example; `javap` on the derived jar shows `getCelsius`/`setCelsius` keep the Kotlin bodies while the Scala forwarders bypass them; the real run printed 90 where the Kotlin semantics give 50. Silent behaviour change, so worse than a refusal.
**Method (to scope when promoted):** measurement first: hand-write the Scala forwarder that calls `getX`/`setX` against a real derived jar on Scala 3.3.9, 3.9.0, 3.10.1; classify the shapes (val vs var, private setter, `lateinit`, `const`, delegated, default accessor with no body, custom getter only, custom setter only, inline-class types, `@JvmField` which has no accessor to call); decide whether to call the accessor only when the body is custom or always; keep emitted behaviour for default accessors byte-identical (parity proof); tests first with the Thermostat example; then remove the bullet from `docs/guide/feature-parity.md` and extend the site's Custom getters and setters card with the field-backed variant. Related: the v2.6 gap candidates pool in memory.
**Status of the user-facing note:** a bullet at the top of "Known gaps and limitations found along the way" in `docs/guide/feature-parity.md` exists on the local branch `feat/docs-site-landing` (commit 5abf4a8dc, not pushed); it reaches main with the site branch push.
**Requirements:** TBD
**Plans:** 0 plans

Plans:
- [ ] TBD (promote with /gsd:review-backlog when ready)
