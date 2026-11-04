---
gsd_state_version: 1.0
milestone: v1.1
milestone_name: milestone
status: planning
stopped_at: Completed 114-02-PLAN.md
last_updated: "2026-11-04T18:31:56.610Z"
last_activity: 2026-09-23 — ROADMAP.md/REQUIREMENTS.md/STATE.md written for v1.7 (7 phases, 8/8
progress:
  total_phases: 9
  completed_phases: 0
  total_plans: 4
  completed_plans: 3
  percent: 0
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-11-03, "Current State" replaced with "Current Milestone: v2.9
  Kotlin Version Matrix Extension")

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** v2.9 Kotlin Version Matrix Extension — extend the tested Kotlin version matrix
  (1.9.25/2.0.21/current-line from v2.2) to representative 2.1.x/2.2.x/2.3.x lines plus a frozen 2.4.x
  line, and fix the stale `docs/COMPATIBILITY.md`/`docs/version-configuration.md` version references
  found along the way. Defining requirements now.

**v2.8 (kotlinx-html/kotlinx-datetime Residual Gap Fixes) shipped 2026-10-27** — all 5 phases CLOSED
  (103-107), 15/15 plans, 5/5 requirements satisfied. Closed all 5 real engine gap residuals Phase 102
  itself disclosed but deliberately did not fix: generic-receiver default-bridge erasure, reaching ~98
  kotlinx-html tag builders plus exposed-core/koin-core/kotlin-logging (Phase 103, HTMLDSL-03); a
  directly-constructed `HTML` receiver's star-projected constructor-parameter mismatch, measured across 581
  substituted star slots in 7 real libraries (Phase 104, HTMLDSL-06); the cross-file top-level
  property/function name-split refusal, now merged by erased signature and reaching ktor-client-core and
  kotlinx-serialization-core too (Phase 105, HTMLDSL-05); the `html`/FIDELITY-01 curried-call-shape
  mechanism via trailing-block default overloads with declared-first collision precedence (Phase 106,
  HTMLDSL-04, narrowed per its own pre-authorized scope note); and kotlinx-datetime's `UtcOffset`/
  ktor-client-core's `HttpClient` reachability, measured and confirmed non-defects (Phase 107, DATETIME-01).
  Milestone audit (`.planning/milestones/v2.8-MILESTONE-AUDIT.md`) returned `passed`: 5/5 requirements
  satisfied across the 3-source cross-reference, 5/5 phases independently goal-backward verified (this
  milestone's first-ever fresh `gsd-verifier` pass on every phase), zero critical cross-phase integration
  gaps, 5/5 Nyquist-compliant. One disclosed non-blocking tech-debt item: no test exercises the specific
  intersection of Phase 106's trailing-block overload shape and Phase 105's cross-file merge.

**v2.7 (Community Build Gap Fixes) shipped 2026-10-24** — all 9 phases CLOSED (94-102), 41/41 plans,
  12/12 requirements satisfied. Closed 10 of the 12 real engine gaps v2.6's sweep disclosed: shared
  test-infra `kotlinStdlibJar` mis-resolution + derived-stdlib `ArrayDeque`/`AbstractMutableList`
  self-inconsistency (Phase 94); `kotlinx-serialization-json`'s `Json.Default` collision + `JsonObject`
  interface-delegation invisibility (Phases 95/96); `exposed-core`'s `Table`-subclass + `ComparisonOp`-
  upcast compile failures (Phase 97); `moshi-kotlin`'s whole-jar derivation abort (Phase 98);
  `kotlinx-collections-immutable`'s supertype-classifier member invisibility (Phase 99); `koin-core`'s
  static-only-object runtime-backing gap (Phase 100); `kotlin-logging`'s `scalac` internal-compiler-
  assertion crash, root-caused and fixed, NOT an upstream limitation (Phase 101); and `kotlinx-html`'s
  cross-file toplevel-merge collision + hyphenated-facade sanitization (Phase 102). Milestone audit
  (`.planning/milestones/v2.7-MILESTONE-AUDIT.md`) returned `tech_debt` (zero critical blockers): 12/12
  requirements satisfied across the 3-source cross-reference, 9/9 phases independently goal-backward
  verified, zero critical cross-phase integration gaps, 9/9 Nyquist-compliant. One disclosed non-blocking
  tech-debt item (Arrow coverage ratchet baseline stale by one) plus five kotlinx-html residuals Phase 102
  itself had already scoped out.

**v2.6 (Community Build) shipped 2026-10-20** — all 5 phases CLOSED (89-93), 18/18 plans, 13/13
  requirements satisfied (2 FULL PASS, 7 honest PARTIAL, 1 BLOCKED, none rounded up). Swept 10 real,
  published Kotlin/JVM libraries (8 genuinely new: `kotlinx-serialization-json`, `jackson-module-kotlin`,
  `moshi-kotlin`, `exposed-core`, `kotlinx-collections-immutable`, `kotlin-logging`, `kotlinx-html`,
  `koin-core`; 2 deliberate re-confirmations: `kotlinx-coroutines-core`, `kotlinx-datetime`) through
  derive → real `scalac` compile → real JVM execution, under a binding Rule-1/Rule-3 scope override
  (disclose real engine gaps found, never fix inline) — precisely disclosed 12 real engine gaps in
  `docs/FEATURE_PARITY.md`, zero engine `src/main` fixes anywhere in the milestone's diff, confirmed by a
  milestone-wide, 2-source-independent zero-engine-fix check across all 81 commits. Milestone audit
  `passed` (13/13 satisfied, zero critical cross-phase gaps, Nyquist-compliant). See
  `.planning/MILESTONES.md` and `.planning/milestones/v2.6-ROADMAP.md`/`v2.6-REQUIREMENTS.md`/
  `v2.6-MILESTONE-AUDIT.md` for the full archived record.

**v2.5 (Fidelity Gap Closure) shipped 2026-10-18** — all 6 phases CLOSED (83-88), 18/18 plans, 8/8
  requirements Validated. Closed deferred fidelity/erasure gaps: value-class position/member/property/
  ctor-param reach (VALCLASS-09/11/13), bounded vararg element erasure (VARARG-02), `Nothing`→`Void` host
  erasure (ERASURE-02), arbitrary-subset default-argument omission (DEFARG-06), and Arrow's `Raise` DSL plus
  `kotlin.Result`-direct-position reach (RAISE-01/VALCLASS-12). Scope corrected from 16/12 to 8/6 before any
  phase started, via direct code verification. Milestone audit `passed` (8/8 Validated, zero critical
  cross-phase gaps; a fresh, cache-cleared re-derivation of real Arrow with all six phases' fixes together
  passed 22/22 `ArrowConsumerProofTest` methods). See `.planning/MILESTONES.md` and
  `.planning/milestones/v2.5-ROADMAP.md`/`v2.5-REQUIREMENTS.md`/`v2.5-MILESTONE-AUDIT.md` for the full
  archived record.

**v2.4 (Engine Bug Fixes) shipped 2026-10-13** — all 3 phases CLOSED (80-82), 11/11 plans, 3/3
  requirements Complete. `org.http4k.lens.Path.of(...)`'s `NoSuchMethodError` (PATHOF-01, Phase 80),
  `json(WsMessage.Companion)`'s any-candidate-forces-completion crash (JSONCOMPLETION-01, Phase 81), and
  Arrow's `MemoizedDeepRecursiveFunction` package-facade overload-matching limit (ARROWFACADE-01, Phase 82)
  all fixed, none sharing a root cause. Milestone audit `tech_debt` (zero critical blockers; a combined
  real-JVM acceptance run across all three phases confirmed zero cross-phase interaction regression). See
  `.planning/MILESTONES.md` and `.planning/milestones/v2.4-ROADMAP.md`/`v2.4-REQUIREMENTS.md`/
  `v2.4-MILESTONE-AUDIT.md` for the full archived record.

**v2.3 (Kotlin Reflect Support) shipped 2026-10-10** — both phases CLOSED (78-79), 3/3 plans, 5/5
  requirements Complete. `KFunctionN` (a Kotlin-compiler-only fictitious type) now collapses to the real,
  arity-less `kotlin.reflect.KFunction<R>` on both generation paths (Phase 78, with an unplanned but
  necessary second fix found in `kettle-metadata-frontend`); permanent acceptance tests confirm the
  already-working `KPropertyN`/`KMutablePropertyN`/`KClass`/`KCallable` fallthrough and the measured
  `kotlin-reflect.jar` present/absent boundary; `docs/USAGE.md`/`docs/FEATURE_PARITY.md` corrected to the
  real per-operation boundary (Phase 79), via a surgical git-blob technique preserving the project owner's
  unrelated pending edit. Milestone audit `passed` (5/5 satisfied, zero broken cross-phase wiring, zero
  orphans). See `.planning/MILESTONES.md` and `.planning/milestones/v2.3-ROADMAP.md`/`v2.3-REQUIREMENTS.md`/
  `v2.3-MILESTONE-AUDIT.md` for the full archived record.

**v2.2 (Kotlin Version Matrix) shipped 2026-10-09** — all 4 phases CLOSED (74-77), 19/19 plans, 18/18
  requirements Validated. A real three-Kotlin-line test matrix (`1.9.25`/`2.0.21`/current `2.4.x`) after a
  mid-milestone architecture correction separated "which `kotlinc` compiled the input" from "which KGP
  version builds Kettle's own tool"; the compiler-plugin's own classpath/stdlib-metadata-ceiling problem
  (Phase 74's NO-GO finding) was genuinely fixed on the first real attempt (Phase 76); CI finalized with a
  designed-in Maven Central 429 mitigation and a live-enforced `docs/COMPATIBILITY.md` (Phase 77). Milestone
  audit `passed` (18/18 Validated, zero broken cross-phase wiring). See `.planning/MILESTONES.md` and
  `.planning/milestones/v2.2-ROADMAP.md`/`v2.2-REQUIREMENTS.md`/`v2.2-MILESTONE-AUDIT.md` for the full
  archived record.

**v1.7 (Suspend Function Support) shipped 2026-09-25** — all 7 phases CLOSED (49-55), 21/21 plans, 8/8
  requirements Validated. Delivered plain `suspend fun` ABI mapping ("Level 1") across every shape:
  top-level/member, extension functions, class/interface members (including interface default methods and
  open/override virtual dispatch, scope explicitly widened during Phase 53's discuss-phase), overloaded
  suspend/non-suspend name pairs, and a new `kettle-runtime` Scala-only bridge module. Milestone audit
  `tech_debt` (no critical blockers) — see `.planning/MILESTONES.md` and
  `.planning/milestones/v1.7-ROADMAP.md`/`v1.7-REQUIREMENTS.md`/`v1.7-MILESTONE-AUDIT.md` for the full
  archived record.

**v1.6 (Docs & Test Speed) shipped 2026-09-23** — all 7 phases CLOSED (42-48), 25/25 plans, 11/11
  requirements Validated. Two independent, parallel tracks: Documentation (Phases 42-43, `docs/*.md` current
  through v1.5) and Test Suite Speed (Phases 44-48, blanket-gate consolidation, a root-cause flake fix, a
  refused `dotc` Context-reuse spike, and two gap-closure phases — 47 for SPEED-04's JVM-architecture-
  conditional JUnit5-parallel win, 48 for SPEED-05's structural configuration-cache fix). First milestone
  audit returned `tech_debt` (9/11 Validated, SPEED-04/05 honestly Pending); user chose to close the debt
  before shipping ("Zatrzymaj — najpierw dopłacaj dług"); re-audit returned `passed`. Milestone-close
  lifecycle run entirely by hand (no `gsd-tools` state-mutating subcommand), matching every prior milestone's
  own convention. See `.planning/MILESTONES.md` and `.planning/milestones/v1.6-ROADMAP.md`/
  `v1.6-REQUIREMENTS.md`/`v1.6-MILESTONE-AUDIT.md` for the full archived record.

**v1.5 (Engine Gap Closure) shipped 2026-09-17** — all 7 phases CLOSED, 39/39
  plans. Phase 41 — Milestone Acceptance: Consumer-Showcase Rewrite (the milestone's own closing phase) CLOSED
  2026-09-17, all 5/5 plans. `41-GATE-EVIDENCE.md` renders SC1/SC2/SC3 PASS and SC4/SC5 PARTIAL; EXAMPLE-02
  left honestly Pending (3/5 PASS, not 5/5). Plan 41-05 (CLOSING) ran the twice-deferred v1.5 milestone-end
  full blanket both-legs gate for real (268 classes/1800 tests/0 failures/0 errors both legs), wrote
  `41-GATE-EVIDENCE.md`, made the EXAMPLE-02 bookkeeping call, and named two NEW, still-open engine findings
  for future routing (`Path$.of(...)`'s own `NoSuchMethodError`; the `json(WsMessage$Companion)`
  any-overload-completion crash) — neither assigned to a phase yet, both recommended for a future
  companion-backing/incompletely-derived-surface hardening pass. See `41-05-SUMMARY.md`. Plan 41-01
  (Wave-0 spike + full workaround sweep) COMPLETE 2026-09-16, plan 41-02
  (SC1/SC2/SC3 swap wave) COMPLETE 2026-09-17, plan 41-03 (SC4/SC5 wave) COMPLETE 2026-09-17, then plan
  41-04 (verify.sh + README wave) COMPLETE 2026-09-17. Plan 41-04 extended `verify.sh` with a
  literal proof fragment per success criterion (six new `check` lines, all seven pre-existing preserved)
  plus a four-fragment `refute` negative gate, made `run.sh` matrix-leg-selectable, ran the full gate green
  on both Scala 3 legs for real (3.9.0 via a documented sbt-`++`-fallback deviation after the leg selector
  itself proved a silent no-op on this project's own `build.sbt`), and rewrote `README.md` to name all five
  v1.5 requirement IDs with SC1-SC3 shown closed-and-used and SC4/SC5's measured PARTIAL outcomes stated
  plainly. See `41-04-SUMMARY.md`. Plan 41-03 closed SC4/SC5 to exactly the extent both remaining verdicts
  licensed (VERDICT A and
  VERDICT C both RED, matching VERDICT B's already-RED measurement from 41-01): `DateTimeSection.nowKx()`
  keeps its java.time bridge as a disclosed, honest partial, with a new `describeClockPath()` fragment
  separately demonstrating the real, already-proven DEFAULTBRIDGE-01 shape; `EventApi` gained a real,
  constructed, extracting `statusLens` (proven via a new `lensProof` fragment) while
  `req.query("status")`/`req.path("id")` stay unchanged, since arm C also measured `Path.of("id", ...)`'s
  own CONSTRUCTION throwing `NoSuchMethodError` at real JVM execution -- a NEW, still-open engine-gap
  finding disclosed in-source for 41-05 to report back. Captured as `evidence/41-03-run-sh-sc45.txt` (all
  nine `HttpSection` round-trip lines unchanged, both new proof fragments present, all seven pre-existing
  `verify.sh` fragments present, zero `LensFailure`/`NoSuchMethodError`/`IncompatibleClassChangeError`/
  `VerifyError`), see `41-03-SUMMARY.md`. Plan 41-02 removed all three ROADMAP-named route-arounds from
  `examples/consumer-showcase`'s `EventApi`: real `Status.OK`/`.CREATED`/`.BAD_REQUEST`/`.NOT_FOUND`
  (COMPANION-01, Phase 38) replace `Status.fromCode(Int)`; a real `Response.create(status, "HTTP/1.1")`
  (COMPANION-02, Phase 38) replaces the concrete-response-class workaround; a real Scala `T*` vararg call to
  `routes(...)` (VARARG-01, Phase 40) replaces the non-vararg, fully-qualified overload workaround, captured
  as `evidence/41-02-run-sh-sc123.txt`. One environment finding along the way (41-02): the local
  content-addressed Kettle derivation cache (`~/.kettle/consumer-cache`) had gone stale relative to the
  already-Validated COMPANION-02 fix and had to be cleared before `Response.create` would resolve -- not a
  new engine gap, see `41-02-SUMMARY.md`. Phase 40.1 — Query$ Facade Supertype Fix: CLOSED 2026-09-16, all 4
  plans — QUERYFACADE-01 Validated. Phase 40 — Generic-Array Vararg Support: FULLY CLOSED 2026-09-16, all 11
  plans complete, VARARG-01 Validated.
  **v1.5 MILESTONE COMPLETE 2026-09-17. NEXT STEP: `/gsd:new-milestone`.**

## Current Position

**v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit: Phase 114 (Early Low-Risk Deduplication)
IN PROGRESS 2026-11-04 -- plans 114-01, 114-02, 114-03 of 4 complete (DEDUP-01, DEDUP-02, DEDUP-05).** Plan
114-02 merged the two private `splitClassName` functions in `kettle-metadata-frontend` (one in
`MetadataClassExtractor.kt`, one in `MetadataTypeMapperImpl.kt`) into a single new `internal fun
splitClassName(ClassName): SplitClassName` in a new `ClassNames.kt`. Correction of the phase's own seeding
audit (confirmed by this plan, per its own frontmatter wording): the two bodies were NOT behavior-identical
-- `MetadataTypeMapperImpl`'s version (a type reference's `KTypeRef.simpleName`) keeps the simple name
dot-qualified (`"Outer.Companion"`), while `MetadataClassExtractor`'s version (a declaration's own
`KClassDecl.simpleName`) strips it to the bare last segment (`"Companion"`). The merge did NOT collapse
these: the shared function is the more general dot-qualified body (moved verbatim from
`MetadataTypeMapperImpl`), and `MetadataClassExtractor`'s single call site now applies
`.substringAfterLast('.')` on the result locally to reproduce its prior bare output exactly. Test-first per
the phase's own Wave 0 decision: `SplitClassNameTest` (6 cases) pins both the dot-qualified shape, the bare
declaration shape, and the blank-rejection `IllegalArgumentException`, written RED (unresolved
`splitClassName`) before `ClassNames.kt` existed. Both private copies and their KDoc blocks deleted from
`MetadataTypeMapperImpl.kt`/`MetadataClassExtractor.kt`; the now-unused `dev.kettle.util.replace`/
`dev.kettle.util.substring` imports removed from `MetadataTypeMapperImpl.kt`. Zero behavior change confirmed
by a fresh detached-worktree `:kettle-metadata-frontend:test --rerun` re-run compared HEAD (`a4b74226`, 151
test cases) against `PHASE_BASE` (`c3a3a3e6`, 145 test cases): both `BUILD SUCCESSFUL`, per-testcase status
lists identical except for the 6 new `SplitClassNameTest` cases present only at HEAD, all PASS. Committed
`6653437c`/`90118003`/`a4b74226`, each touching only its own declared `files_modified` paths; scope guard
(`git diff --name-only PHASE_BASE..HEAD -- .../emitter/classfile .../emitter/asm`) confirmed empty.
`114-02-SUMMARY.md` written and self-checked (PASSED). `REQUIREMENTS.md`'s `DEDUP-02` row deliberately left
Pending -- per this project's own "Requirement ticks" convention, only Phase 114's closing plan (114-04)
ticks requirements, after the full phase's cross-module before/after gate runs. **Next step:** continue
Phase 114 -- plan 114-04 (closing gate, reconciles `DEDUP-01`/`DEDUP-02`/`DEDUP-05` requirement checkboxes).

Previously: Plan 114-03 added
`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DeriveWithEvidence.kt`
(`deriveWithEvidence(baseName, record, header, summary, derive)` + the shared `appendDerivationSummary`
extension holding the 4-files-identical success body) and migrated all 6 `deriveRecording` evidence-wrapper
sites (`CompanionFixtureTest`, `VarargFixtureTest`, `DataObjectFixtureTest`, `DefaultBridgeFixtureTest`,
`A1FixtureProofTest`, `Http4kConsumerProofTest`) to delegate to it, with zero change to any test's
assertions. Scope decision (restated per the plan's own explicit instruction): DEDUP-05 covers the 6
`deriveRecording` sites only -- the 30 plain `derive(tmp)` one-liners stay untouched by design, since each is
already a single call to the shared production assembler and differs only in per-fixture DATA, not
duplicated LOGIC. Proved behavior-neutral in two detached worktrees (HEAD `77ed6a6f` vs `PHASE_BASE`
`c3a3a3e6`): both `BUILD SUCCESSFUL`, 25/25 tests PASSED each side, per-testcase status lists identical
(JUnit XML), and all 34 recorded evidence `.txt` files across the 5 affected evidence directories
byte-identical after normalizing known-volatile JVM/tmp-dir noise (worktree root, `junit-<N>`/
`kettle-scala-src<N>` temp-dir names, `@<hex>` JVM identity hashcodes, stack-trace frames). Committed
`7e401c57`/`77ed6a6f`, each touching only its own declared `files_modified` paths. This plan ran in wave 1
alongside plan 114-01 (`DEDUP-01`) in the same working tree; `files_modified` sets were disjoint and each
plan used its own pair of detached worktrees for Gradle runs. `114-03-SUMMARY.md` written and self-checked
(PASSED). `REQUIREMENTS.md`'s `DEDUP-05` row deliberately left Pending -- plan 114-04's own frontmatter also
lists `DEDUP-05` and its objective is to "reconcile REQUIREMENTS.md checkboxes" after the full-phase gate,
per this project's own "Requirement ticks" convention (only the closing plan of a multi-plan phase ticks a
requirement that spans plans). **Next step:** continue Phase 114 -- plan 114-02 (DEDUP-02) to completion,
then 114-04 (closing gate).

Previously: Plan 114-01 unified the two
byte-identical copies of `OUTER_BASE_NAME`/`outerParamName` (one in `kettle-compiler-plugin`'s
`IrModuleExtractor`, one in `kettle-metadata-frontend`'s `MetadataClassExtractor`) into a single new
`kettle-util/src/main/kotlin/dev/kettle/util/FreshNames.kt` (`OUTER_BASE_NAME` + `freshName(base,
takenNames)`), test-first per the phase's own Wave 0 decision (`kettle-util`'s first unit test,
`FreshNamesTest`, 5 cases, pinning `freshName`'s collision behavior directly). Both front ends rewired
onto the shared helper and both local copies deleted; `RECEIVER_BASE_NAME`/`receiverName` (a second,
separate fresh-name duplicate) deliberately left untouched, as DEDUP-01's own wording names only
`outerParamName`/`OUTER_BASE_NAME` (recorded as a follow-up candidate in `114-01-SUMMARY.md`). Zero
behavior change confirmed by a fresh, cache-cleared detached-worktree test re-run of every touched module:
`kettle-util:test` (5/0/0/0, RED-then-GREEN), `kettle-metadata-frontend:test` (145/0/0/0), the four
targeted `kettle-compiler-plugin` InnerClass* classes (12/0/0/0, 6/0/0/0, 4/0/0/0, 4/0/0/0), and
`kettle-testkit`'s `InnerClassConsumerProofTest` (4/0/0/0) -- all green on first run, matching the phase's
own success criterion 4. Committed `efaaa457`/`f33c0be1`/`904daec3`, each touching only its own declared
`files_modified` paths in a shared worktree carrying ~68 foreign-dirty files from a concurrent peer
session's in-progress `kettle-tasty-emitter/.../emitter/{classfile,asm}/` migration (never staged or
touched; scope guard `git diff --name-only <phase-base>..HEAD -- .../classfile .../asm` confirmed empty).
This plan ran in wave 1 alongside plan 114-03 (`DEDUP-05`) in the same working tree; `files_modified` sets
were disjoint and each plan used its own detached worktree for Gradle runs. `114-01-SUMMARY.md` written and
self-checked (PASSED). `REQUIREMENTS.md`'s `DEDUP-01` row deliberately left Pending -- per this project's
own "Requirement ticks" convention, only Phase 114's closing plan (114-04) ticks requirements, after the
full phase's cross-module before/after gate runs. **Next step:** continue Phase 114 -- plans 114-02
(DEDUP-02) and 114-03 (DEDUP-05) to completion, then 114-04 (closing gate).

Previously: **v2.10 Production-Readiness / Idiomatic-Kotlin Refactor Audit: ROADMAP CREATED 2026-11-04 -- 9 phases
(114-122), 0 plans authored yet.** `gsd-roadmapper` read `PROJECT.md`'s Current Milestone section,
`REQUIREMENTS.md`'s 19 v1 requirements (`REFACTOR-01..08`, `DEDUP-01..05`, `HELPER-01..03`,
`COMMENT-01..03`), `.planning/research/v2.10-cleanup-audit.md`'s file:line detail, and `MILESTONES.md`'s
confirmation that v2.9 ended at Phase 113 -- phase numbering starts at 114. Derived 9 phases from the
requirements' natural file/module clusters and dependency order (per the orchestrator's own grouping
guidance): Phase 114 (Early Low-Risk Deduplication -- `DEDUP-01`/`DEDUP-02`/`DEDUP-05`, independent, no
dependencies), Phase 115 (`FunctionMapping.kt` Decomposition -- `REFACTOR-01`, independent), Phase 116
(`ClassDefMapping.kt` Decomposition + Companion Dedup -- `REFACTOR-02`/`REFACTOR-03`/`DEDUP-03`/`DEDUP-04`,
independent, but must land before Phase 118), Phase 117 (`ModuleMapping.kt` Decomposition -- `REFACTOR-07`,
independent), Phase 118 (`ClassDefMapping.kt` File Split -- `REFACTOR-08`, depends on Phase 116), Phase 119
(Front-End Extractor & Pickler Decomposition -- `REFACTOR-04`/`REFACTOR-05`/`REFACTOR-06`, independent of
the mapper cluster), Phase 120 (Semantic Helpers -- `HELPER-01`/`HELPER-02`/`HELPER-03`, depends on Phases
115/119 for conflict-free file overlap), Phase 121 (Comment Cleanup --
`COMMENT-01`/`COMMENT-02`/`COMMENT-03`, depends on Phases 115-119 landing first to avoid merge noise), Phase
122 (Milestone Closure -- whole-repo scope guard, full-module test re-run,
`GATE-EVIDENCE.md`/`VALIDATION.md`, requirements/roadmap/state bookkeeping, depends on all prior phases).
100% requirement coverage confirmed (19/19 mapped, zero orphans, zero duplicates). Every phase's success
criteria require a real before/after test re-run proving byte-identical pass/fail/skip counts per touched
module (the one documented exception: Phase 120's `HELPER-01` deliberately closes `JvmErasure.kt:103`'s
latent `isScalaArray` gap as a named, disclosed side effect, not absorbed silently into "identical"); zero
diff anywhere under `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/` is a standing
scope guard baked into every phase. `ROADMAP.md`, `STATE.md` (this file), and `REQUIREMENTS.md`'s
traceability table all written immediately, not left as a draft. **Next step:** `/gsd:plan-phase 114` (Early
Low-Risk Deduplication).

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 113 (CI + Docs Wrap-Up) FULLY CLOSED 2026-11-04 — 3/3
plans complete, `KTMATRIX-06`/`KTMATRIX-07`/`KTMATRIX-09` all Validated — v2.9's LAST roadmapped phase, all
6 phases now CLOSED, all 9 v1 requirements Validated.** Plan 113-01 widened `testAllKotlinLines`
(`dependsOn` all seven test tasks, `--dry-run` confirms 7, 0 configuration-cache problems),
`printResolvedVersions` (full seven-entry `kettleKotlinMatrix`), and both CI grep-assertion gates
("no Kotlin or Scala 3 version literal hardcoded outside `gradle.properties`"; "the compatibility table
lists every tested version") to all six Kotlin lines — fixing the literal gate's pre-existing red state
along the way (four literal-bearing comments reworded in `gradle/libs.versions.toml` and
`kettle-compiler-plugin/build.gradle.kts`, the gate mechanism itself untouched), green for the first time
since the `kettleKotlinVersion` bump to `2.5.0-Beta2`. One real `testAllKotlinLines` run in a detached
worktree (`BUILD FAILED in 1h 8m 22s`, the only failures being `testKt19`/`testKt20`'s two known
pre-existing cases each) reproduced every Phase 112/109 baseline byte-for-byte: `579/2`, `593/2`, `598/0`,
`629/0`, `665/0`, `666/0`, `666/0`. Fresh current-line classpath evidence confirmed the predicted skew:
`kotlin-compiler:2.5.0-Beta2` (the pin) coexists with kctfork `0.14.0`'s own unforced, transitively-pulled
`kotlin-compiler-embeddable:2.4.20`. Committed `6fd28275`/`a6d2c5b4`/`cd2f87f1`. Plan 113-02 rewrote
`docs/COMPATIBILITY.md` to a seven-row measured table (every author-side cell traced through a new
`doc-counts.txt` to a committed evidence file: `598`/`68`, `629`/`37`, `665`/`1`, `666`/`0`, plus the
corrected current-line `666` — not the stale `601` — and, beyond the plan's own named scope but
pre-identified as in-scope, corrected the `1.9.25`/`2.0.21` rows from the stale `514`/`528` run claims to
the freshly measured `579`/`593`), added a "Known gap: the current line's in-process compiler" section
quoting the measured classpath, rewrote `docs/version-configuration.md`'s Kotlin-line sections and
seam-directory table for six frozen lines and six compat-seam directories, and extended `README.md`'s
kctfork toolchain row and `gradle.properties` key table to all six lines; the CI compat-table gate exits
`0` against the rewritten table. Committed `3093b0fb`/`b3f17bad`. Plan 113-03 (the phase's closing plan, 2
tasks) re-ran both CI grep gates on the final tree (`exit=0` for both), reconfirmed
`printResolvedVersions`'s seven-entry matrix, confirmed the `testAllKotlinLines --dry-run` SKIPPED count is
exactly `7`, ran the whole-phase scope guard from `452e0176` to HEAD (`git diff --stat` lists exactly
seven allowed files — `.github/workflows/ci.yml`, `README.md`, `build.gradle.kts`,
`docs/COMPATIBILITY.md`, `docs/version-configuration.md`, `gradle/libs.versions.toml`,
`kettle-compiler-plugin/build.gradle.kts` — and zero `src/`, ledger, `buildSrc`, or `gradle.properties`
edits, nothing under the peer session's `classfile/` directory), and confirmed plan 01's own seven-line
gate commit (`cd2f87f1`) still valid (`git diff --stat cd2f87f1..HEAD` outside `.planning`/`docs`/
`README.md` is EMPTY, so no second seven-line run was needed to close the phase). Wrote
`113-GATE-EVIDENCE.md` (`PHASE113-GATE: PASS (disclosed: the inherited testKt19/testKt20
ResultValueClassRuntimeRoundTripTest pair; both gates are local, CI-equivalent reproductions, not a hosted
CI run)`, all four ROADMAP success criteria PASS each with quoted evidence, a seven-row No-regression
table), finalized `113-VALIDATION.md` (`status: complete`, `wave_0_complete: true`, every Per-Task
Verification Map row flipped to `✅ green`, Measured-Results/Scope-Decision sections added, Sign-Off
checklist ticked), and wrote `deferred-items.md` (six disclosed, out-of-scope items: the kctfork 2.5.x
pairing gap `KTMATRIX-09`/`KTMATRIX-11`, the 2.2.x–2.4.x consumer-fixture gap, the inherited
`testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` pair, the `compatPre22` rename candidate, the
line-22 `-Xallow-holdsin-contract` re-measure candidate, and hosted-CI confirmation of the widened "Build
and test" step). Committed `ef06c44f`. `KTMATRIX-06`, `KTMATRIX-07` and `KTMATRIX-09` ticked `[x]`
Validated in `REQUIREMENTS.md` (traceability table rows flipped, coverage counts `6/9 -> 9/9`, `Pending:
0`); `ROADMAP.md` hand-edited (Phase 113 checkbox, all three `113-0N` Plans-list entries, and the Progress
table row `0/3 -> 3/3 Complete`). This file hand-edited throughout per this project's own discipline
(`gsd-tools` state/roadmap write subcommands not run, per `kettle-gsd-phase-workflow` skill's
tooling-hazard rule) -- including the `progress:` frontmatter block (`total_plans 13 -> 16`,
`completed_phases 5 -> 6`, `completed_plans 13 -> 16`, `percent 83 -> 100`). v2.9's own milestone audit has
not yet run — this plan's own `<output>` instruction and the standing project convention both forbid
milestone archival from a phase-closing plan. The pre-existing uncommitted edits under
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/` and
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/` (a concurrent peer session's own in-progress
work) were never staged, stashed, reset, or touched throughout this plan. See
`.planning/phases/113-ci-docs-wrap-up/113-GATE-EVIDENCE.md` and `113-03-SUMMARY.md`.
**Next step:** v2.9's milestone audit is next, not yet run -- run `/gsd:audit-milestone`.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 112 (Kotlin 2.3.x Line) FULLY CLOSED 2026-11-04 — 4/4
plans complete, `KTMATRIX-04` Validated.** Plans 112-01/112-02 split two shared compat-seam directories
ahead of wiring line 23 -- the override-form `pluginId` registrar out of `compatKt24` into the new shared
`compatPluginIdOverride` (also consumed by line 24), and the non-override `pluginId` registrar out of
`compatPre22` into the new shared `compatPluginIdDirect` (also consumed by lines 19-22) -- each split
proven a strict no-op on its pre-existing consumers before `testKt23` was wired (112-02 needed a plan
revision after an earlier attempt wiring line 23 directly hit `CLASSIFIER_REDECLARATION`). `testKt23`
(2.3.21 forced over kctfork 0.12.1's bundled 2.3.0, a 3-patch override, the largest in this matrix) became
the sixth `registerKotlinLineTestTask` call site; its first real run (no flags) measured `666/32`, zero
classpath collision, all 32 failures classified `family=CONTEXT-PARAMETERS`, zero `UNEXPLAINED`. Plan
112-03 smoke-measured `-Xallow-holdsin-contract` on real `kotlinc` 2.3.21/2.4.21/2.5.0-Beta2
(`DECISION: NOT NEEDED` -- already redundant on every version measured, diverging from the plan's own
predicted THREAD outcome, genuine measurement discipline), threaded `contextParametersNeedFlag = true`
onto line 23 reusing Phase 111's exact mechanism (recovering all 8 `ContextParameterAcceptanceTest`
cases), then proved both decisions a strict no-op on `testKt19`/`20`/`21`/`22`/`24`/default `test` via a
fresh six-run gate, every TOTAL matching its established baseline byte-for-byte. Plan 112-04 (the phase's
closing plan, 2 tasks) ran a fresh flag-on `testKt23 --rerun`: `tests=666 failures=1` (only
`ContextParameterIrProbeTest`'s own deliberately flag-free probe), populated `kt23.txt` with that single
`CONSTRUCT-ABSENT` entry (identical target/category to `kt22.txt`'s own entry, `2.2.x->2.3.x`
substituted), re-ran to green (`tests=665 failures=0 errors=0 skipped=0`). Committed `9f7ad62f`. Every
K1-BEHAVIOURAL ground-truth test and every vendored-Arrow testcase that `kt22.txt` had to exclude instead
PASSED unflagged on 2.3.21 -- a genuinely measured, disclosed divergence (`holdsIn` already redundant on
this line), not a silent inconsistency. Task 2 ran the whole-phase scope guard from the parent of 112-01's
first commit (`7108ab81`) to HEAD: `docs`, `.github`, `build.gradle.kts`, `buildSrc`, `README.md`, and
`kt19.txt`/`kt20.txt`/`kt21.txt`/`kt22.txt`/`kt24.txt` all show zero diff; the `testAllKotlinLines` block
shows zero added/removed lines; `git diff --stat -- 'kettle-*/src/main'` is EMPTY; `git diff -M` on
`compatPre22`/`compatKt20`/`compatPluginIdDirect` shows only two `//` range-comment pairs (`-> 1.9.x-2.3.x`
/`2.0.x-2.3.x`); `git diff -M --name-status` confirms the `compatPre22`->`compatPluginIdDirect` rename is
exactly one `R100` plus one comment-only `M` on `ir/IrCompat.kt`; `IrParameterKind` appears in no compat
seam; `git diff --stat 0cb1da4a..HEAD -- . ':(exclude).planning'` lists only `kt23.txt` (the
regression-evidence base stayed valid, no six-run repeat needed) -- then wrote `112-GATE-EVIDENCE.md`
(`PHASE112-GATE: PASS (disclosed: one unthreaded-by-design kt22 Arrow holdsIn difference, inherited
pre-existing kt19/kt20 failure pair)`, SC1/SC2 each with quoted evidence, a Compat-seam split section, a
mandatory six-row No-regression table), finalized `112-VALIDATION.md` (`status: complete`,
`wave_0_complete: true`, every Per-Task Verification Map row flipped to `✅ green`, every Wave 0 checklist
item ticked, plus new Measured-Results/Scope-Decision sections), and appended hand-off sections to
`deferred-items.md` for Phase 113 (CI/docs wrap-up, inheriting Phase 111's own list plus three
compat-seam-paragraph corrections) and a candidate follow-up (re-measure `-Xallow-holdsin-contract` on
line 22 specifically). Committed `f5ce6bb9`. Wrote and self-checked `112-04-SUMMARY.md`. `KTMATRIX-04`
ticked `[x]` Validated in `REQUIREMENTS.md` (traceability table row flipped, coverage counts
`5/9 -> 6/9`); `ROADMAP.md` hand-edited (Phase 112 checkbox, all four `112-0N` Plans-list entries, and the
Progress table row `0/TBD -> 4/4 Complete`). This file hand-edited throughout per this project's own
discipline (`gsd-tools` state/roadmap write subcommands not run, per `kettle-gsd-phase-workflow` skill's
tooling-hazard rule) -- including the `progress:` frontmatter block (`total_plans 9 -> 13`,
`completed_phases 4 -> 5`, `completed_plans 9 -> 13`, `percent 67 -> 83`). The pre-existing uncommitted
edit to `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt`
was never staged, stashed, or reverted throughout this plan. See
`.planning/phases/112-kotlin-2-3-line/112-GATE-EVIDENCE.md` and `112-04-SUMMARY.md`.
**Next step:** Phase 113 (CI + Docs Wrap-Up) is next, not yet planned -- run `/gsd:plan-phase 113`.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 111 (Kotlin 2.2.x Line + Opt-In-Flag Decision) FULLY
CLOSED 2026-11-04 — 3/3 plans complete, `KTMATRIX-03` Validated.** Plans 111-01/111-02 wired `testKt22`
(2.2.21 + kctfork 0.9.0, the fifth `registerKotlinLineTestTask` call site, one extra opt-in marker beyond
the research's "zero new opt-in markers" prediction, the same `embeddableCompilerOnlyAtTestRuntime`
classpath fix Phase 110 found on line 21) and then threaded `-Xcontext-parameters` via a new
`contextParametersNeedFlag` per-line parameter plus one shared `contextParametersFlagArgs()` reader,
recovering 31 of 32 flag-gated failures and populating `kt22.txt` (12 entries: 1 `CONSTRUCT-ABSENT`, 3
`K1-BEHAVIOURAL`, 8 `OTHER` covering a separately-gated, unthreaded vendored-Arrow `holdsIn`-contract
finding) down to a green `testKt22` (`tests=629 failures=0`). Neither plan touched bookkeeping, per their
own `<output>` instruction -- deferred to this closing plan. Plan 111-03 (the phase's closing plan, 3
tasks) first corrected `kt21.txt`'s two context-parameter entries' disproved "stable with no flag only
from Kotlin 2.2" claim to the verified Preview-2.2.0/Stable-2.4.0 timeline (prose only: `cut -d'|' -f1,2`
diff vs the pre-edit copy EMPTY, line counts unchanged, 38 on both). Committed `b02024f0`. Then
re-measured all six gate tasks fresh, on the final tree, strictly one at a time: `testKt19`
`BUILD FAILED in 9m 25s` (`tests=579 failures=2 errors=0 skipped=0`, EMPTY diff vs Phase 110's
`gate-testKt19.txt`); `testKt20` `BUILD FAILED in 9m 4s` (`tests=593 failures=2 errors=0 skipped=0`,
EMPTY diff); `testKt21` `BUILD SUCCESSFUL in 9m 30s` (`tests=598 failures=0 errors=0 skipped=0`, EMPTY
diff -- also proving the kt21.txt prose fix a strict no-op); `testKt24` `BUILD SUCCESSFUL in 11m 21s`
(`tests=666 failures=0 errors=0 skipped=0`, EMPTY diff); `test` (default) `BUILD SUCCESSFUL in 11m 47s`
(`tests=666 failures=0 errors=0 skipped=0`, EMPTY diff vs `evidence/test-default-pre.txt`); `testKt22`
(flag on) `BUILD SUCCESSFUL in 9m 59s` (`tests=629 failures=0 errors=0 skipped=0`, EMPTY diff vs
`evidence/testKt22-final.txt`) -- every line reproduced its established baseline byte-for-byte, the flag
mechanism proven a strict no-op off line 22. Committed `00048e0b`. The tree fingerprint
(`ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5`) never moved across the whole gate; a
`--dry-run` configuration-cache check across all six tasks was `BUILD SUCCESSFUL in 2s` with zero
cache-problem lines. Task 3 ran the scope-guard diff across the whole phase (from the parent of 111-01's
first commit to HEAD) -- `docs`, `.github`, `build.gradle.kts`, `buildSrc`, `README.md`, and the three
pre-existing `kt19.txt`/`kt20.txt`/`kt24.txt` ledgers all show zero diff; the `testAllKotlinLines` block
shows zero added/removed lines; `git diff --stat -- 'kettle-*/src/main'` is EMPTY; the only
`src/compatPre22`/`src/compatKt20` diff is three `//` range-comment pairs (`-> 1.9.x-2.2.x`/`2.0.x-2.2.x`);
`IrParameterKind` appears in no compat seam; `git diff --stat -- kettle-compiler-plugin/src/test` lists
exactly the six context-fixture helper files plus `support/KettleCompilation.kt` -- then wrote
`111-GATE-EVIDENCE.md` (`PHASE111-GATE: PASS (disclosed: one pre-existing failure pair on kt19/kt20, one
unthreaded Arrow holdsIn-contract flag on kt22/kt23)`, one section per ROADMAP success criterion SC1-SC3
plus a mandatory No-regression table), finalized `111-VALIDATION.md` (`status: complete`,
`wave_0_complete: true`, every Per-Task Verification Map row flipped to `✅ green`, every Wave 0 checklist
item ticked, plus new Measured-Results/Scope-Decision sections), and appended hand-off sections to
`deferred-items.md` for Phase 112 (`contextParametersNeedFlag = true` on line 23, the same decision block
on `kt23.txt`, the unthreaded `-Xallow-holdsin-contract` gate) and Phase 113 (CI/docs wrap-up, naming
`testAllKotlinLines`, the CI grep gates, `docs/COMPATIBILITY.md`, and `printResolvedVersions`). Committed
`3d4a6132`. Wrote and self-checked `111-03-SUMMARY.md`. `KTMATRIX-03` ticked `[x]` Validated in
`REQUIREMENTS.md` (traceability table row flipped, coverage counts `4/9 -> 5/9`); `ROADMAP.md`
hand-edited (Phase 111 checkbox, all three `111-0N` Plans-list entries, and the Progress table row
`0/TBD -> 3/3 Complete`). This file hand-edited throughout per this project's own discipline (`gsd-tools`
state/roadmap write subcommands not run, per `kettle-gsd-phase-workflow` skill's tooling-hazard rule) --
including the `progress:` frontmatter block (`total_plans 6 -> 9`, `completed_phases 3 -> 4`,
`completed_plans 6 -> 9`, `percent 50 -> 67`). The pre-existing uncommitted edit to
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` was
never staged, stashed, or reverted throughout this plan. See
`.planning/phases/111-kotlin-2-2-opt-in-flag-decision/111-GATE-EVIDENCE.md` and `111-03-SUMMARY.md`.
**Next step:** Phase 112 (Kotlin 2.3.x Line) is next, not yet planned -- run `/gsd:plan-phase 112`.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
Parametrization) FULLY CLOSED 2026-11-04 — 4/4 plans complete, `KTMATRIX-02` and `KTMATRIX-05` both
Validated.** Plan 110-04 (the phase's closing plan, 2 tasks) re-measured every Kotlin-line test task
fresh, on the final tree, strictly one at a time: `testKt19` `BUILD FAILED in 9m 23s`
(`tests=579 failures=2 errors=0 skipped=0`, the pre-existing `ResultValueClassRuntimeRoundTripTest` pair,
EMPTY diff vs `evidence/testKt19-pre.txt`); `testKt20` `BUILD FAILED in 9m 18s`
(`tests=593 failures=2 errors=0 skipped=0`, EMPTY diff vs `testKt20-pre.txt`); `testKt24`
`BUILD SUCCESSFUL in 11m 17s` (`tests=666 failures=0 errors=0 skipped=0`, EMPTY diff vs
`testKt24-pre.txt`); `testKt21` `BUILD SUCCESSFUL in 9m 28s` (`tests=598 failures=0 errors=0 skipped=0`,
EMPTY diff vs `testKt21-final.txt`) -- every line reproduced its established baseline byte-for-byte.
Committed `7a32fa12`. The tree fingerprint
(`ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5`) never moved across the whole gate; a
`--dry-run` configuration-cache check across all four line tasks plus `:test`/`:kettle-testkit:test` was
`BUILD SUCCESSFUL in 4s` with zero cache-problem lines. Task 2 ran the scope-guard diff from the parent
of 110-01's first commit to HEAD -- `docs`, `.github`, `build.gradle.kts`, `buildSrc`, `README.md`, and
all three pre-existing `kt19.txt`/`kt20.txt`/`kt24.txt` ledgers all show zero diff; the
`testAllKotlinLines` block in `build.gradle.kts` shows zero added/removed lines; the only `src/main`-
adjacent files touched across the whole phase are three expected comment-only compat-seam range
widenings (`1.9.x/2.0.x` -> `1.9.x-2.1.x`/`2.0.x-2.1.x` in `MessageCollectorCompat.kt`,
`RegistrarCompat.kt`, `IrCompat.kt`); `IrParameterKind` does not appear in `compatPre22`/`compatKt20` --
then wrote `110-GATE-EVIDENCE.md` (`PHASE110-GATE: PASS (disclosed: none)`, one section per ROADMAP
success criterion SC1-SC4, each with quoted fresh evidence), finalized `110-VALIDATION.md`
(`status: complete`, `wave_0_complete: true`, every Per-Task Verification Map row flipped to `✅ green`,
every Wave 0 checklist item ticked with the compat-seam reuse decision and the `kctfork-core-kt21`
`0.7.0 -> 0.7.1` correction recorded explicitly, plus new Measured-results/Scope-Decision sections), and
appended a "Handed to the CI/docs wrap-up phase" section to `deferred-items.md` (naming
`testAllKotlinLines`, the CI grep gates, `docs/COMPATIBILITY.md`, and `printResolvedVersions` for Phase
113). Committed `4973c2e7`. Wrote and self-checked `110-04-SUMMARY.md`. Committed `28a05b28`.
`KTMATRIX-02` and `KTMATRIX-05` ticked `[x]` Validated in `REQUIREMENTS.md` (traceability table rows
flipped, coverage counts `2/9 -> 4/9`); `ROADMAP.md` hand-edited (Phase 110 checkbox, the `110-04`
Plans-list entry, and the Progress table row `3/4 -> 4/4 Complete`). This file hand-edited throughout
per this project's own discipline (`gsd-tools` state/roadmap write subcommands not run, per
`kettle-gsd-phase-workflow` skill's tooling-hazard rule) -- including backfilling the `progress:`
frontmatter block's own missing v2.9 reset (it had stayed at v2.8's stale `5/5/15/15/100%` values through
Phases 108-109's own closes; now `6/3/6/6/50%` -- see the `progress:` field's own comment trail). The
pre-existing uncommitted edit to
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` was
never staged, stashed, or reverted throughout this plan. See
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-GATE-EVIDENCE.md` and
`110-04-SUMMARY.md`. **Next step:** Phase 111 (Kotlin 2.2.x Line + Opt-In-Flag Decision) is next, not yet
planned -- run `/gsd:plan-phase 111`.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
Parametrization), plan 110-03 COMPLETE 2026-11-04 — 3/4 plans done, phase still OPEN.** Closed the
CONSUMER-side half of `KTMATRIX-02`: Task 1 (RED) extended `SkewFixtureHygieneTest` and
`VersionSkewConsumerProofTest` to require a real kotlinc 2.1.x skew jar -- `kt21JarPath`/`kt21Jar`
mirroring the existing `kt20` entries exactly, a `mv=[2, 1, 0]` expectation, the pairwise-different check
widened from set size 3 to 4, and `"kt21"` added to both `@ValueSource` lists -- and confirmed `BUILD
FAILED` for the right reason (`kettle.skewFixture.kt21.jar is not set`, zero `^e: ` compile errors).
Committed `2f4d10ca`. Task 2 (GREEN) wired `kettle-testkit/build.gradle.kts`: the `kettleKotlinLine21Version`
val, `kotlin21Compiler`/`kotlin21Stdlib` probes, a fourth `registerRealKotlincSkewBuild("Kt21", ...)` call
mirroring the `kt20` call site at every wiring site (the helper itself untouched; the `kt24` lines
unchanged, confirmed via a `git diff` grep for removed `Kt24`/`kt24` lines, zero matches), the two
Maven-coordinate dependency lines, and the three `tasks.test` sites (`inputs.files`, the captured
`Provider<RegularFile>`, the `-D` line). Committed `c01cc73e`. Measured GREEN:
`./gradlew :kettle-testkit:skewFixtureKt21Jar` -> `BUILD SUCCESSFUL` (the jar carries 12 `kettle/skew/`
entries); a configuration-cache dry-run on `:kettle-testkit:test` prints no cache-problem line; the targeted
rerun of both test classes -> `BUILD SUCCESSFUL`, `SkewFixtureHygieneTest tests=6 failures=0 errors=0`,
`VersionSkewConsumerProofTest tests=8 failures=0 errors=0`, both XML files newer than the pre-launch marker.
Both parametrized `VersionSkewConsumerProofTest` kt21 cases land in **OUTCOME (a) CONSUMED CORRECTLY**
(`2|2|7|A3|By|6|5|jvm`) under plain `-Werror` and under `-Werror -Ycheck:all` -- not the accepted OUTCOME
(b) fallback -- so all seven construct categories (data class, enum, generics, sealed hierarchy, suspend
fn, value class, KMP expect/actual) round-trip through the real production `DerivedJarAssembler` and a real
Scala 3 consumer on a real JVM. `kt24`/`kt20`/`kt19` cases in the same run are unchanged. Recorded in
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/consumer-kt21.txt`. Neither
`KTMATRIX-02` nor `KTMATRIX-05` ticked, per this plan's own `<output>` instruction -- only phase 110's
closing plan (110-04) ticks them. The pre-existing uncommitted edit to
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpecBuilders.kt` was never
staged, stashed, or reverted. See
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-03-SUMMARY.md`. **Next step:** plan
110-04 is the phase's closing plan -- both the author-side (110-02) and consumer-side (110-03) measurements
for the 2.1.x line are complete and committed.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
Parametrization), plan 110-02 COMPLETE 2026-11-04 — 2/4 plans done, phase still OPEN.** Resumed after
Task 1 (committed `80f29dca`, unchanged, see the "Previously" block below for its own record) and its
Task 2 blocker. Task 2 fixed the real root cause -- a classpath-ORDER accident unique to the 2.1.x line
(19/20 already resolve `kotlin-compiler-embeddable` first; 24's kctfork `0.14.0` carries no
`ComponentRegistrar` bridge at all) -- by adding one additive, default-`false` parameter
(`embeddableCompilerOnlyAtTestRuntime`) to `registerKotlinLineTestTask` that excludes module
`org.jetbrains.kotlin:kotlin-compiler` from `testKt21RuntimeClasspath` only; the `19`/`20`/`24` call sites
are untouched, and their dependency trees, classpath order, and fresh `--rerun` per-testcase results
(`579/2`, `593/2`, `666/0`) all measured byte-identical before and after. `kctfork-core-kt21` re-pinned
`0.7.0` -> `0.7.1` (the real final 2.1.x-targeted kctfork release). The smoke-probe class that was
`7/7 AbstractMethodError` went `7/7` green. Committed `b0e78d41` (the fix) + `016ace69` (the regression
proof). Task 3 then ran the real `testKt21 --rerun`: `tests=666 failures=68 errors=0`, zero
`AbstractMethodError`, every failure classified from its own compiler diagnostic into a 31-entry
`kt21.txt` (28 `CONSTRUCT-ABSENT` -- `ExperimentalExtendedContracts` in vendored Arrow and
`context(...)` parameter syntax, both stable only from Kotlin 2.2; 3 `K1-BEHAVIOURAL` ground-truth
entries matching `kt20.txt`'s own trio). One disclosed finding:
`ResultValueClassRuntimeRoundTripTest`'s receiver pair fails here with a genuinely different diagnostic
(an explicit `-Xcontext-parameters` flag error, not the kt19/kt20 parse-level "Expecting comma" error on
the same fixture line), so it is ledgered as a real kt21 finding rather than counted as the pre-existing
pair (`preexisting=0`, not 2). After the ledger, a fresh `--rerun` measured `BUILD SUCCESSFUL`,
`tests=598 failures=0 errors=0` (cross-check: `666 - 68 excluded = 598 == run`). Committed `9d59adab`.
Neither `KTMATRIX-02` nor `KTMATRIX-05` ticked, per this plan's own `<output>` instruction -- only
phase 110's closing plan (110-04) ticks them. For the CI/docs wrap-up phase (113): `110-VALIDATION.md`
still names kctfork `0.7.0` for the 2.1.x line and must be corrected to `0.7.1`. See
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-02-SUMMARY.md`. **Next step:** plan
110-03 (consumer-side `KTMATRIX-02`, kettle-testkit's real-kotlinc skew fixture) is unaffected by this
plan and can proceed independently; 110-04 is the phase's closing plan.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
Parametrization), plan 110-02 BLOCKED 2026-11-04 — 1/4 plans done, phase OPEN, Task 2 needs an
architectural decision before it can continue.** Plan 110-02's Task 1 (the pins, the header-only
`kt21.txt`, the fourth `registerKotlinLineTestTask(line = "21", ...)` call reusing `compatPre22`+
`compatKt20`, the three widened compat-seam comments) landed clean and is committed (`80f29dca`):
`gradle.properties`/`gradle/libs.versions.toml` gained the literal `kettleKotlinLine21Version=2.1.21` /
`kctfork-core-kt21=0.7.0` pins, dependency resolution confirmed `2.1.21`+`kctfork:core:0.7.0` (unchanged
under `-PkotlinVersion=2.4.21`), and both `compileMainKt21Kotlin`/`compileTestKt21Kotlin` are `BUILD
SUCCESSFUL` with zero `kt21.txt` entries needed at compile time. Task 2's real `./gradlew
:kettle-compiler-plugin:testKt21 --rerun` run then measured `tests=644 failures=601 errors=0 skipped=0` —
not a handful of API-ABSENT exclusions but a near-total collapse, EVERY failure sharing one root cause:
`com.tschuchort.compiletesting.MainComponentRegistrar` (kctfork `0.7.0`'s `ComponentRegistrar`+
`CompilerPluginRegistrar` dual-interface bridge) throws `AbstractMethodError` against
`KotlinCoreEnvironment$Companion.registerExtensionsFromPlugins$cli_base` on this Kotlin line, because the
shared `registerKotlinLineTestTask` function (plan 110-01, unchanged, per this plan's own scope guard) adds
the PLAIN `org.jetbrains.kotlin:kotlin-compiler` artifact to every line's classpath alongside kctfork's own
transitive `kotlin-compiler-embeddable`, and on the 2.1.x line the plain jar's unshaded-`MockProject`
`ComponentRegistrar` interface copy wins over the shaded-`MockProject` one `MainComponentRegistrar` actually
implements — confirmed via `javap` on the real `kctfork-core-0.7.0.jar` AND via the exact matching upstream
report (`github.com/ZacSweers/kotlin-compile-testing` issue `#310`, same stack trace, same kctfork/Kotlin
pairing, closed with "use `kotlin-compiler-embeddable`, not plain `kotlin-compiler`"). A diagnostic-only,
never-committed probe (`kettleKotlinLine21Version` temporarily set to `2.1.0`, kctfork `0.7.0`'s own exact
native pin, zero override gap) reproduced the IDENTICAL `AbstractMethodError` on a single targeted test,
proving this is NOT a version-skew artifact of the `2.1.21` override — it is inherent to pairing kctfork
`0.7.0`/`0.7.1` (same `MainComponentRegistrar` shape, confirmed by `javap` and by Maven Central/GitHub-release
checks: `0.7.1` bundles `kotlin-compiler-embeddable:2.1.10`, the real final 2.1.x-targeted kctfork release)
with this module's EXISTING per-line dependency wiring. `kctfork-core-kt19`/`kt20`/`kt24` do not hit this
(including `kt20`'s `0.6.0`, same dual-interface `MainComponentRegistrar` shape, verified the same way), so
the trigger is specific to Kotlin 2.1.x's own compiler-plugin-loading path, not to the override mechanism
itself. The only fix paths found all require editing `registerKotlinLineTestTask`'s dependency-wiring body or
its literal `kctfork-core-kt21` version pin — both explicitly out of this plan's own SCOPE GUARD ("Do NOT
edit the body of `registerKotlinLineTestTask`... STOP and report rather than special-casing a line inside
it"). Full root-cause writeup, the three candidate fix directions (a per-line dependency-exclusion knob in
the shared function; `kctfork-core-kt21 = 0.7.1` instead of `0.7.0`, untested; some other classpath-ordering
fix inside the shared function), and the measured evidence are in
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/deferred-items.md` (BLOCKING section) and
`evidence/testKt21-first-run.txt`. Commits: `80f29dca` (Task 1 wiring), `05d461e0` (the blocking finding,
docs-only).

**RESOLVED 2026-11-04 by plan revision (`c464b2f2`):** a fresh classpath-order probe (per-line
`tasks.testKt<line>.classpath` print) found the real cause is simpler than the original diagnosis — lines
19/20 already resolve the embeddable jar FIRST (so the bridge's shaded `MockProject` override matches),
line 24's kctfork has no bridge class at all, and line 21 is the only line where Gradle happens to resolve
the PLAIN jar first. Fix: `registerKotlinLineTestTask` gains one additive, default-`false` parameter
(`embeddableCompilerOnlyAtTestRuntime`) that, when `true`, excludes `org.jetbrains.kotlin:kotlin-compiler`
from that line's `testRuntimeClasspath` configuration — only the `"21"` call site passes `true`; 19/20/24
are untouched. Probed (via a never-committed init script) to flip `ActualDeclarationKindAcceptanceTest`
from 7/7 `AbstractMethodError` to 7/7 passing on both kctfork `0.7.0` and `0.7.1`. Also re-pins
`kctfork-core-kt21` from `0.7.0` to `0.7.1` (Maven-Central-confirmed real final 2.1.x kctfork release,
bundles `kotlin-compiler-embeddable:2.1.10` — matches the "final patch kctfork release" convention already
used for 1.9.x/2.0.x; does not fix the bug alone, but combined with the exclusion surfaces genuine 2.1.x
findings, e.g. `-Xcontext-parameters` experimental-feature errors on some tests, instead of hiding them
behind `AbstractMethodError`). Revised 110-02-PLAN.md's Task 2 (the fix + mandatory fresh `--rerun`
regression proof on 19/20/24, diffed empty against their 110-01 baselines) and Task 3 (the real post-fix
testKt21 run, ledger populated from genuine remaining failures only). **Next step:** `gsd-plan-checker` on
the revision, then resume execution from Task 2.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
Parametrization), plan 110-01 COMPLETE 2026-11-04 — 1/4 plans done, phase still OPEN.** Plan 110-01
(refactor only, deliberately does NOT yet add the 2.1.x line -- that is plan 110-02's job) measured fresh
`--rerun` pre-refactor baselines for `testKt19`/`testKt20`/`testKt24` on the unmodified build script
(`testKt19` 579 tests/2 failures, `testKt20` 593 tests/2 failures -- both the same pre-existing
`ResultValueClassRuntimeRoundTripTest` pair, an `OrdinaryResult.kt` fixture parse defect, logged to this
phase's own `deferred-items.md` rather than fixed; `testKt24` 666 tests/0 failures), then collapsed the three
hand-duplicated per-line Gradle blocks (`mainKt<line>`/`testKt<line>` source sets, the
`resolutionStrategy.eachDependency` version pin, the `kctforkFixtureKt<line>` probe, the registered
`testKt<line>` `Test` task) into one parametrized `registerKotlinLineTestTask(line, compatSeamDirs,
mainOptIns, testOptIns)` function plus three 4-argument call sites, then re-measured all three lines fresh
again and confirmed the per-testcase PASSED/FAILED list and the totals are byte-identical pre vs post on
every line, the resolved `:kettle-compiler-plugin:dependencies` graph is unchanged, `--dry-run` stayed
configuration-cache-clean, and a `--rerun-tasks --no-build-cache` compile of all eight touched compilations
is green. The pre-existing uncommitted `kettle-tasty-emitter/.../RuntimeBackingSpecBuilders.kt` edit (not
this plan's own) was never staged, stashed, or touched, and its own diff fingerprint
(`ce5432ff...`) was re-confirmed unchanged at every measurement checkpoint across all six real test runs.
`ROADMAP.md` hand-edited (110-01 Plans-list entry, Progress table row -> 1/4 In Progress); neither
`KTMATRIX-02` nor `KTMATRIX-05` ticked in `REQUIREMENTS.md` -- per this project's own "only the closing plan
of a multi-plan phase ticks a spanning requirement" rule, both stay Pending until 110-04 closes the phase.
Commits: `1fee46d5` (pre-refactor baseline evidence), `67ff1ffc` (the refactor itself), `3701e686`
(post-refactor equivalence evidence). See
`.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-01-SUMMARY.md` and `deferred-items.md`.
Plan 110-02 (add the real 2.1.21/kctfork-0.7.0 line through the new helper) is next, not yet started.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 109 (Kotlin 2.4.x Freeze), 1/1 plan COMPLETE
2026-11-04 — CLOSED.** Single-plan phase; plan 109-01 reused the already-measured, already-green
`2.4.20`/kctfork-`0.14.0` configuration at the final `2.4.x` patch: added `kettleKotlinLine24Version=2.4.21`
(`gradle.properties`) and the literal (never `version.ref`) `kctfork-core-kt24 = 0.14.0` catalog alias
(`gradle/libs.versions.toml`), created a header-only `kettle-compiler-plugin/kotlin-line-exclusions/kt24.txt`
ledger, and wired a fourth hand-duplicated per-line block in `kettle-compiler-plugin/build.gradle.kts`
(`mainKt24`/`testKt24` source sets, a `mainKt24`/`testKt24`-scoped `resolutionStrategy.eachDependency` pin,
the `kctforkFixtureKt24` detached probe, and the registered `testKt24` `Test` task — `testKt24` carries BOTH
`UnsafeDuringIrConstructionAPI` and `CompilerConfiguration.Internals` opt-ins, like the default `test`
compilation, unlike `testKt19`/`testKt20`). Confirmed via a configuration-cache-clean `--dry-run`, a
`dependencies` resolution showing every `kotlin-compiler`/`kotlin-compiler-embeddable` coordinate landing on
`2.4.21` (never `2.5.0-Beta2`) paired with `dev.zacsweers.kctfork:core:0.14.0`, the same resolution holding
unchanged under `-PkotlinVersion=2.4.20` (task-name-only selection, independent of the moving current-line
knob), and a clean `compileTestKt24Kotlin` compile. The real fresh `./gradlew
:kettle-compiler-plugin:testKt24 --rerun` run measured `BUILD SUCCESSFUL in 11m 30s`, JUnit XML across 111
result files summing `tests=666, failures=0, errors=0, skipped=0` — `kt24.txt` stays header-only, zero new
exclusions, reproducing the pre-existing zero-exclusion result at the slightly newer `2.4.21` patch.
`.planning/phases/109-kotlin-2-4-freeze/deferred-items.md` records two out-of-scope findings: `kettle-testkit`'s
own pre-existing `Kt24`-named identifiers (`skewFixtureKt24Jar`/`kt24Jar`) are bound to the MOVING
`kettleKotlinVersion`, a stale name unrelated to this plan's new FROZEN `kettleKotlinLine24Version`, left
untouched per this plan's own scope guard; and the CI/docs/`testAllKotlinLines` wrap-up (KTMATRIX-06/07/09)
remains Phase 113's job — `testAllKotlinLines` still depends only on `test`/`testKt19`/`testKt20`, byte-
identical to before this plan (confirmed by an empty `git diff` over docs/.github/root build.gradle.kts/
kettle-testkit/). `KTMATRIX-01` ticked `[x]` Validated in `REQUIREMENTS.md` (traceability row + coverage
counts, 1/9 -> 2/9 validated); `ROADMAP.md` hand-edited (Phase 109 checkbox, 109-01 Plans-list entry,
Progress table row -> 1/1 Complete 2026-11-04) per this project's own discipline (`gsd-tools` state/roadmap
write subcommands NOT run, per the `kettle-gsd-phase-workflow` skill's tooling-hazard rule). Commits:
`5745f596` (pins + ledger), `7b2dc7cf` (Gradle wiring), `1fd1f529` (deferred-items.md; `kt24.txt` gained zero
entries so was not re-committed). See `.planning/phases/109-kotlin-2-4-freeze/109-01-SUMMARY.md` and
`deferred-items.md`. Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) is next, not yet planned
— run `/gsd:plan-phase 110`.

Previously: **v2.9 Kotlin Version Matrix Extension: Phase 108 (Stale-Docs Correctness Fix), 1/1 plan COMPLETE
2026-11-03 — CLOSED.** Single-plan phase; plan 108-01 fixed every stale `2.4.20` "current Kotlin line"
literal in `docs/COMPATIBILITY.md` (current-line row), `docs/version-configuration.md` (knobs-table
default + 4 `printResolvedVersions` worked-example values), and `README.md` (toolchain table row) to the
real current `2.5.0-Beta2`, value-only — `kettleKotlinGradlePluginStdlib`/`kettleKotlinMatrix` confirmed as
current, unchanged `build.gradle.kts` `printResolvedVersions` output labels, never `gradle.properties`
keys, so no name was renamed or removed. `README.md`'s `-PkotlinVersion=2.4.20` override example (line 115)
was deliberately left unchanged — it illustrates overriding to a different, real released version.
Docs-wide sweep (`docs/`, `README.md`, `CHANGELOG.md`) found no other stale reference. Both CI grep gates
reproduced locally (no `./gradlew` run, per this plan's own scope guard): the gate this phase exists to fix
("compatibility table lists every tested version") is now green; the unrelated "no hardcoded version
literal" gate surfaces one pre-existing offender (`gradle/libs.versions.toml:48`, a `kotlinMetadataJvm`
comment line not covered by the gate's own exclusion regex, introduced by commit `5b4be526` before this
phase, confirmed byte-for-byte reproducing on pre-phase commit `a76b41e0`) — logged, not fixed, in
`.planning/phases/108-stale-docs-correctness-fix/deferred-items.md` as out of this docs-only plan's scope.
`REQUIREMENTS.md`'s `KTMATRIX-08` ticked `[x]` Validated (traceability row + coverage counts updated);
`ROADMAP.md` hand-edited (Phase 108 checkbox, 108-01 Plans-list entry, Progress table row — all per this
project's own discipline: `gsd-tools` state/roadmap write subcommands were NOT run, per the
`kettle-gsd-phase-workflow` skill's tooling-hazard rule). Commits: `088ee920` (COMPATIBILITY.md),
`ded44161` (version-configuration.md), `b91eebe1` (README.md). See
`.planning/phases/108-stale-docs-correctness-fix/108-01-SUMMARY.md` and `deferred-items.md`. Phase 109
(Kotlin 2.4.x Freeze) is next, not yet planned — run `/gsd:plan-phase 109`.

Previously: **v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 107 (kotlinx-datetime/ktor-client-core —
`UtcOffset`/`HttpClient` Reachability, Research-First), 2/2 plans COMPLETE 2026-10-26 — CLOSED,
`PHASE107-GATE: PASS`.** This is the FIFTH and LAST of v2.8's 5 phases to close — all 5/5 v2.8 requirements
(HTMLDSL-03/04/05/06, DATETIME-01) are now Complete. 107-01 landed GREEN-first permanent regression coverage
for both of DATETIME-01's measured, confirmed-non-defect halves against the real published jars: a new
`kotlinx-datetime-utcoffset-factory-arities` fixture plus a new `KotlinxDatetimeConsumerProofTest` method
pin `UtcOffset()`/`UtcOffset(Int)`/`UtcOffset(Int,Int)`/`UtcOffset(Int,Int,Int)` running on a real JVM
against the real `kotlinx-datetime-jvm:0.8.0` jar (measured `Z|+01:00|+01:30|+01:30`), with a non-vacuous
skip-list assertion pinning that only the one synthesized zero-arg copy is skipped; three new consumer
fixtures pin `HttpClient`'s merged four-overload facade against the real `ktor-client-core-jvm:3.6.0` jar —
the generic `HttpClient(engineFactory){ block }` overload compiles (variant B, compile-time-only
reachability, after two failed variant-A override-compatibility attempts exhausted the plan's own
two-attempt budget), and the other two overloads are pinned as named tripwires at the pre-existing,
already-disclosed invariant star-projection boundary (measured fragments `Missing type parameter for
io.ktor.client.HttpClientConfig`/`Ambiguous overload`), plus a dated Resolved correction appended to a stale
KDoc passage. Zero production-code changes in either plan — confirmed by an empty `git diff --stat
a0f06d13..HEAD -- '*/src/main/*'`. The closing plan (107-02) ran a fresh, cache-cleared, worktree-isolated
`:kettle-testkit:test` module gate (`107-GATE-EVIDENCE.md`: 369 tests, 1 failure, 0 errors, 1 standing skip —
the one failure, `KoinCoreRealLibraryConsumerProofTest`, independently reproduced byte-for-byte — same
testcase name, identical failure-message SHA-256 — on this phase's own pre-phase base `a0f06d13`, per this
project's own rule against citing another phase's base reproduction) plus a targeted sweep (6 classes, 113
tests, 0 failures, all four new fixture folders passing). `docs/FEATURE_PARITY.md`'s cross-file
toplevel-FUNCTION-merge bullet and `docs/SUPPORT.md`'s matching row, both corrected from "unexercised" to
the measured, confirmed-non-defect wording via the surgical git-index staging procedure, leaving the
owner's own uncommitted whole-file table reformat untouched and still uncommitted. `107-VALIDATION.md`
finalized (`status: complete`, `nyquist_compliant: true`). `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked
(DATETIME-01 Complete, confirmed non-defect, Phase 107 Progress row 2/2 Complete). **NEXT STEP:**
`/gsd:audit-milestone` for v2.8 (then archival).

**Previously — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 106 (kotlinx-html — `html`/FIDELITY-01
Curried-Call-Shape Mechanism, Research-Gated), 4/4 plans COMPLETE 2026-10-26 — CLOSED,
`PHASE106-GATE: PASS (narrowed scope disclosed)`.** 106-01/02 pinned the trailing-block default-overload
contract RED-first against the real `kotlinx-html-jvm:0.12.0` jar; 106-03 landed Mechanism 1 (a defaulted,
Kotlin-function-typed last parameter after a defaulted run of length >= 2 gets one flat overload per
positional-prefix length that keeps the block, matching Kotlin's trailing-lambda call) plus declared-first
collision precedence in `resolveDefaultOverloadCollisions`. The closing plan (106-04) ran a fresh,
cache-cleared, worktree-isolated 9-task module gate (`106-GATE-EVIDENCE.md`: 3722 tests, 5 failures, 0
errors, 1 standing skip — two failures are the standing `testKt19`/`testKt20`
`ResultValueClassRuntimeRoundTripTest` pair, independently reproduced byte-for-byte pre-existing on the
pre-phase base; one is an unrelated commit's Arrow-coverage-baseline staleness, fixed as gate hygiene; one is
`KoinCoreRealLibraryConsumerProofTest`, caused by this phase's own declared-first precedence fix correctly
reaching a real, `javap`-confirmed duplicate-signature hazard in koin-core's `koinApplication`, disclosed and
deferred to a future test-maintenance plan) plus a disposable-worktree cross-library reach measurement: six
new, `javap`-confirmed declared-first refusals across koin-core, atomicfu, kotlinx-datetime, ktor-client-core,
and kotlinx-html's own `appendHTML`, and 596 new trailing-block overloads measured across 8 real/synthetic
owners (554 kotlinx-html), consistent with the planning prototype's own ~608/~560 figures, with zero
undisclosed skip/mapperUnsupported/diagnostic-level change anywhere else in the swept suites. `docs/
FEATURE_PARITY.md`'s kotlinx-html bullet and its default-argument-omission-limits table row, and `docs/
SUPPORT.md`'s row, were corrected to the measured narrowed boundary via the surgical git-index staging
procedure, leaving the owner's own uncommitted whole-file table reformat untouched and still uncommitted.
`106-VALIDATION.md` finalized (`status: complete`, `nyquist_compliant: true`). `REQUIREMENTS.md`/`ROADMAP.md`
hand-ticked (HTMLDSL-04 Complete, narrowed, Phase 106 Progress row 4/4 Complete). This is the FOURTH of v2.8's
5 phases to close; Phase 107 remains open and untouched. **NEXT STEP:** `/gsd:plan-phase 107`.

**Previously — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 105 (kotlinx-html — Property/Function
Name-Split Resolution or Disclosure), 2/2 plans COMPLETE 2026-10-25 — CLOSED, `PHASE105-GATE: PASS`.** 105-01
replaced `mergeCrossFileToplevelCollisions`'s blanket "a top-level property and a function sharing a name are
left split and reported" refusal with an overload-key-based merge (`JvmErasure.overloadKey`) that keeps every
differently-aritied function overload beside the property and skips only the overload whose erasure equals
the property's own zero-arg getter, RED-first (5 new mapper unit tests; a real two-file plain-kotlinc
`nameSplitFixture` plus its Scala consumer fixture, measured `5|true|1|3|s|7|40` end to end on a real JVM; a
stash-based RED re-proof). The closing plan (105-02) ran a fresh, cache-cleared 9-task module gate
(`105-GATE-EVIDENCE.md`: 3710 tests, 4 failures — both `testKt19`/`testKt20`
`ResultValueClassRuntimeRoundTripTest` methods, independently reproduced byte-for-byte pre-existing on the
pre-phase base) plus a disposable-worktree cross-library reach measurement that found the fix reaches two
real libraries beyond the synthetic fixture: ktor-client-core's `io.ktor.client.plugins.sse.SSE` (merged into
one package object) and kotlinx-serialization-core's `kotlinx.serialization.modules.EmptySerializersModule`
(narrowed to its genuine zero-argument residual, correctly disclosed instead of the old blanket wording),
with zero undisclosed skip/mapperUnsupported/diagnostic-level change anywhere else in the swept suites.
`docs/FEATURE_PARITY.md`'s limits bullet and table row, and `docs/SUPPORT.md`'s row, were corrected to the
measured boundary via the surgical git-index staging procedure, leaving the owner's own uncommitted
whole-file table reformat untouched and still uncommitted. `105-VALIDATION.md` finalized (`status: complete`,
`nyquist_compliant: true`). `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked (HTMLDSL-05 Complete, Phase 105
Progress row 2/2 Complete). This is the THIRD of v2.8's 5 phases to close; Phases 106-107 remain open and
untouched. **NEXT STEP:** `/gsd:plan-phase 106`.

**Previously — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 104 (kotlinx-html — HTML-Receiver
Constructor Parameter Mismatch Fix), 4/4 plans COMPLETE 2026-10-24 — CLOSED, `PHASE104-GATE: PASS`.** The
closing plan (104-04) ran a fresh, cache-cleared 9-task module gate (`104-GATE-EVIDENCE.md`: 3705 tests, 4
failures — both `testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` methods, independently
reproduced byte-for-byte pre-existing on the pre-phase base) plus a disposable-worktree cross-library reach
measurement: the shared `KTypeRef.starProjectionSubstitute` rule (104-02) resolves 581 star slots to a real
applied type argument across 11 outer classifiers in 7 real libraries beyond kotlinx-html (http4k, Arrow,
kotlinx-serialization-core, kotlinx-datetime, exposed-core), with zero undisclosed skip/mapperUnsupported/
diagnostic-level change across a 37-suite base-vs-HEAD sweep, and every one of 1207 still-correctly-dropped
star slots falling into one of three already-named Scope Decision categories (invariant, explicitly-bounded
covariant, `kotlin`/`kotlin.*`). `docs/FEATURE_PARITY.md`'s kotlinx-html bullet was corrected (the
direct-HTML-receiver Known-gap sentence replaced with the measured working case; one new Known-gap bullet
added disclosing the star-projection residuals) via the surgical git-index staging procedure, leaving the
owner's own uncommitted whole-file table reformat untouched and still uncommitted. `104-VALIDATION.md`
finalized (`status: complete`, `nyquist_compliant: true`). `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked
(HTMLDSL-06 Complete, Phase 104 Progress row 4/4 Complete). This is the SECOND of v2.8's 5 phases to close;
Phases 105-107 remain open and untouched. **NEXT STEP:** `/gsd:plan-phase 105`.

**Previously — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 103 (kotlinx-html — Generic-Receiver
Default-Bridge Erasure Fix), 3/3 plans COMPLETE 2026-10-24 — CLOSED, `PHASE103-GATE: PASS`.** The closing
plan (103-03) ran a fresh, cache-cleared 7-module gate (`103-GATE-EVIDENCE.md`: 2515 tests, 0 failures, 0
errors, 1 pre-existing standing skip) plus a base-vs-HEAD cross-library `$default`-skip diff, finding the
shared `typeParamBounds` fix's own reach broader than any prior phase measured: 125 skip lines removed —
117 across kotlinx-html's FULL tag-builder surface (not only the 13 previously named functions), plus 3
libraries no prior phase named (exposed-core 5, koin-core 1, kotlin-logging 2) — zero additions anywhere,
and 2 confirmed pre-existing, structurally unrelated residuals left disclosed, not fixed (exposed-core's own
class-level F-bounded `AbstractQuery<T: AbstractQuery<T>>`; `kotlin.time.Duration`'s own value-class
`toString-impl` residual). `docs/FEATURE_PARITY.md`'s kotlinx-html bullet's own item (3) was corrected to
the measured fact via the surgical git-index staging procedure, leaving the owner's own uncommitted
whole-file table reformat untouched and still uncommitted. `103-VALIDATION.md` finalized (`status:
complete`, `nyquist_compliant: true`). `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked (HTMLDSL-03 Complete,
Phase 103 Progress row 3/3 Complete). This is the FIRST of v2.8's 5 phases to close; Phases 104-107 remain
open and untouched. **NEXT STEP:** `/gsd:plan-phase 104`.

**Previously — v2.8 kotlinx-html/kotlinx-datetime Residual Gap Fixes: ROADMAP CREATED 2026-10-24.** 5 phases
(103-107) written to `ROADMAP.md`, one phase per requirement (103=HTMLDSL-03, 104=HTMLDSL-06,
105=HTMLDSL-05, 106=HTMLDSL-04, 107=DATETIME-01). A direct read of the real mapper/runtime-backing
source (`RuntimeBackingSpec.buildDefaultForwarder`, `JvmDescriptors.kt`, `JvmErasure.kt`,
`KotlinToScala3Mapper.mergeCrossFileToplevelCollisions`) before grouping phases confirmed
HTMLDSL-03/05/06 share no common mechanism, so each got its own single-themed phase instead of being
combined. Phases ordered narrowest-and-already-root-caused first (103) through two deliberately
research-gated phases last (106=HTMLDSL-04's engine-wide curried-call-shape risk, 107=DATETIME-01's
genuinely unmeasured reachability), mirroring Phase 101's research-first discipline — no phase
technically depends on another (risk-based sequencing only, not a measured code dependency). 5/5
requirements mapped 1:1, zero orphans; `REQUIREMENTS.md` traceability table updated. No phase planned
yet. **NEXT STEP:** `/gsd:plan-phase 103`.

**Previously — v2.7 Community Gap Closure: Phase 102 (kotlinx-html — Package-Facade Merge Collision & Hyphen
Sanitization), 4/4 plans COMPLETE 2026-10-24 -- CLOSED. This is the LAST open phase of v2.7: all 9 phases
(94-102) are now complete, 12/12 requirements Complete.** The closing plan (102-04) strengthened
`KotlinxHtmlRealLibraryConsumerProofTest`'s whole-jar gate (new test: zero hyphenated `kotlinx/html` `.tasty`
entries, `body`/`div`/`p` each resolve from exactly one derived package object carrying both the generic and
concrete-receiver overloads, FIDELITY-01's own 2-entry collision count unchanged), ran a fresh
cache-cleared 7-module gate (`102-GATE-EVIDENCE.md`: `PHASE102-GATE: PASS`, 6/7 modules fully green;
`kettle-compiler-plugin` carries exactly the one already-disclosed, non-regressive `ArrowModuleCompileSmokeTest`
ratchet-staleness finding, independently re-confirmed against this plan's own fresh base-commit
reproduction), corrected ROADMAP's own Success Criterion 3 premise (the literal curried
`createHTML().html { body { p { ... } } }` call shape is not reachable; the underlying `body`/`div`/`p`
resolution it was meant to demonstrate is proven end to end instead, rooted at the generic `body` overload),
and disclosed `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` to the measured state (toplevel-collision and
hyphen causes closed; `html` block overload and its newly-generalized curried-call-shape mechanism kept
open; two new findings disclosed -- the HTML-receiver-constructor `TagConsumer` parameter mismatch, and
kotlinx-datetime's genuinely unmeasured `UtcOffset` open question). `REQUIREMENTS.md`/`ROADMAP.md` hand-
ticked (HTMLDSL-01/02 both Complete, Phase 102 Progress row 4/4 Complete). **NEXT STEP:**
`/gsd:audit-milestone` for v2.7 Community Gap Closure (not run by this plan).

**Previously — v2.7 Community Gap Closure: Phase 102 (kotlinx-html — Package-Facade Merge Collision & Hyphen
Sanitization), plans 102-01/102-02/102-03 of 4 COMPLETE 2026-10-24, plan 102-04 (CLOSING) remains.**
HTMLDSL-01 is now proven end to end against the real, unmodified `kotlinx-html-jvm:0.12.0` jar: a fresh,
cache-cleared `ConsumerFixtureFactoryTest` run confirms `grep -cE "Toplevel definition (body|div|p) is
defined in"` is 0, and a new `kotlinx-html-nested-chain-generic-body-root` fixture proves `body` (generic
`TagConsumer` receiver) and `div`/`p` (`FlowContent` receiver) all resolve from one derived package object,
compiling under `-Werror` and executing on a real JVM with measured value `true|true|true`. Getting there
required deviating from 102-03's own plan-drafted Scala source: measurement showed Kettle's real derived
call shape for a default-argument tag function combines `classes` and `block` into ONE argument list after
the receiver, never two curried lists -- the plan's own verbatim curried source for the brand-new fixture
failed on this call-shape mismatch, not the toplevel collision it was meant to prove, so it was rewritten to
the measured-correct shape and re-verified. The two PRE-EXISTING `nested-body-toplevel-collision`/
`div-toplevel-collision` fixtures split differently: `DivProbe.scala` (not "keep this call site" pinned) was
rewritten the same way and now round-trips (`true|true`), while `NestedProbe.scala` (explicitly "keep this
call site" in the plan) stayed byte-for-byte unchanged and is RE-PINNED, not flipped -- its own literal
curried shape still fails, but now for the SAME newly-measured call-shape mechanism (measured fragment:
"method body in package kotlinx.html does not take more parameters"), which generalizes the already-
disclosed, still-out-of-scope FIDELITY-01 `html`-block-overload gap rather than reopening the collision bug.
A new `kotlinx-html-generic-receiver-omitted-default-gap` fixture independently isolates the separate,
narrower, previously-predicted gap (omitting a defaulted arg on the GENERIC receiver has literally no
matching Scala overload). A third candidate fixture (HTML-receiver `body` via direct construction) was
explored and dropped (never committed) per the plan's own fallback instruction -- blocked by an unrelated
derived-constructor parameter-type mismatch, reported not pinned. The plan's own Task 2 cross-library sweep
(fresh, cache-cleared full `:kettle-testkit:test`, 356 tests) found exactly one real regression:
`ArrowConsumerProofTest`'s `Result` `flatMap` bridge test read a per-file facade location
(`arrow/core/Result$package$.class`) that 102-02's own general merge pass moved -- confirmed via base-commit
reproduction and fixed by reading the real new host (`arrow/core/EitherKt$package$.class`, the facade whose
name sorts first among Either/Ior/Result's three colliding `flatMap` overloads), with the test's KDoc
rewritten to the measured fact. `KotlinxDatetimeConsumerProofTest`'s own UtcOffset/toLocalDateTime narrative
was checked (a combined 3-class sweep shows 0 "Toplevel definition" occurrences on both base and HEAD, since
no live test method exercises that call site) and left as an honest open question, not silently resolved
either way, since the plan's own trigger condition for editing it did not fire. Final fresh full-suite run:
356 tests, 1 skipped (pre-existing), 0 failures, 0 errors, `BUILD SUCCESSFUL`. `REQUIREMENTS.md` deliberately
NOT touched -- HTMLDSL-01 stays Pending, owned by the closing plan 102-04. `ROADMAP.md` hand-edited (102-03
ticked `[x]`, Progress row advanced to "3/4 In Progress") and this file hand-edited (`Current Position`,
`Session Continuity`) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own standing
discipline. Full detail in `102-03-SUMMARY.md`. **NEXT STEP:** execute 102-04 (CLOSING: whole-jar gate,
fresh cache-cleared 7-module gate, disclosure docs, HTMLDSL-01/HTMLDSL-02 bookkeeping).

**Previously — v2.7 Community Gap Closure: Phase 102, plans 102-01/102-02 of 4 COMPLETE 2026-10-24, plans
102-03/102-04 remained.** HTMLDSL-02's
mechanism is fixed at its single source of truth: `KFileDecl.facadeBaseName`
(`kettle-model/.../KotlinDecls.kt`) now sanitizes a literal hyphen to `_` beside the existing `.` rule,
matching kotlinc's own hyphenated-source-file facade-class naming convention exactly. RED-first unit test
(`KotlinDeclsTest`) confirmed the wrong pre-fix value (`Gen-consumer-tags`) before the one-line fix flipped
it green with zero edits to the assertion. Pre-fix measurement (resolving 102-RESEARCH.md's Open Question 1)
found the derived jar's `MODULE_FACADE` backing class WAS already being written -- under the literal,
un-sanitized hyphenated internal name (`Gen-consumer-tags$package$.class` etc.) -- which the TASTY pickler's
separately `$minus`-mangled reference never matched; post-fix it is written under the sanitized name both
sides agree on. The renamed `kotlinx-html-hyphenated-facade-string-overload` consumer fixture (formerly
`kotlinx-html-string-overload-runtime-gap`, a `NoClassDefFoundError` tripwire) flips to `expect=success` with
the real measured value `<html xmlns="en">wrapper</html>` against the real, unmodified
`kotlinx-html-jvm:0.12.0` jar -- the "expected outcome" branch (a) from the plan's own decision tree, with no
second residual gap found. A fresh, cache-cleared run of the whole `ConsumerFixtureFactoryTest` suite is
89/89 green, including the deliberately untouched, still-out-of-scope `kotlinx-html-block-overload-gap`
(`FIDELITY-01`) fixture (confirmed byte-for-byte unchanged via `git diff --stat`). HTMLDSL-01's model-level
fix landed in 102-02: a new `mergeCrossFileToplevelCollisions` pass in `KotlinToScala3Mapper.mapModule`
(wired ahead of `relocateCompanionNamedFactories`) co-locates every overload of a toplevel name declared by
several files of one package into the contributing `$package` facade whose name sorts first, backfilling
each moved def's real JVM owner from its true origin facade and dropping a facade left fully empty -- a
RED-first 10-test contract (`CrossFileToplevelMergeTest`) measured 7/10 failing pre-fix (3 controls green)
and 10/10 green post-fix with zero test edits; the whole `kettle-mapper` module stayed 415/415 green. A
downstream sweep (`kettle-tasty-emitter` 748/748, `kettle-compiler-plugin` 661 tests, `kettle-consumer`
44/44, all run from a clean detached worktree to dodge unrelated dirty-tree noise in the main working tree)
found exactly one failure, `ArrowModuleCompileSmokeTest > arrow coverage does not regress()` -- confirmed by
base-commit worktree reproduction to be a STALE RATCHET BASELINE PIN (committed 34, real pre-fix count
measured at 35, post-fix 33), not a behaviour loss: the fix also consolidates a real, independent, previously
undiagnosed cross-file toplevel collision inside Arrow's own vendored `arrow.atomic` module
(`AtomicBoolean$package.tasty`/`AtomicInt$package.tasty` both correctly absorbed into `Atomic$package.tasty`)
-- the exact bug class the `kettle-toplevel-name-collisions` skill still calls an unfixable "Scala 3
package-merge limit", now measurably stale for at least this case. Left deliberately unfixed/undisclosed-
only per 102-02's own scope boundary (`ARROW-COVERAGE-BASELINE.md` and the skill file are owned elsewhere,
not in this plan's `files_modified`); flagged for 102-04 or a later skill-maintenance pass. `REQUIREMENTS.md`
deliberately NOT touched for either HTMLDSL-01 or HTMLDSL-02 -- both stay Pending; the closing plan (102-04)
owns both ticks. `ROADMAP.md` hand-edited (102-01 and 102-02 both ticked `[x]` in Phase 102's own Plans list
with one-line measured-outcome notes, Progress row now "2/4 In Progress"), and this file hand-edited (Current
Position, Session Continuity) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own
standing discipline. Full detail in `102-01-SUMMARY.md` and `102-02-SUMMARY.md`. **NEXT STEP:** execute
102-03 (prove HTMLDSL-01 against the real `kotlinx-html-jvm:0.12.0` jar end-to-end, plus the `kettle-testkit`
cross-library sweep 102-02 itself did not run).

**Previously — v2.7 Community Gap Closure: Phase 101 (kotlin-logging — scalac Compiler-Crash Research &
Fix/Disclosure) COMPLETE 2026-10-23.** See this file's own frontmatter `status` field for full detail (Phases
98-101 were completed in sessions that updated the frontmatter `status` field and `ROADMAP.md` but left this
`Current Position` section's own prose stale at Phase 97 until this session reconciled it) and each phase's
own `9N-0M-SUMMARY.md`/`9N-GATE-EVIDENCE.md`.

**Previously — v2.7 Community Gap Closure: Phase 97 (exposed-core — Dangling Nested-Type Reference Fixes) COMPLETE
2026-10-22, ready to plan Phase 98.** 7/7 plans closed (01/02 RED-first contracts → 03 the fix → 04 flip the
real-library proof to value assertions → 05 a first closing attempt that found `PHASE97-GATE: FAIL` with two
regressions → 06 fixed one regression and reattributed the other to a pre-existing test-oracle defect → 07
corrected that defect and re-closed with `PHASE97-GATE: PASS`). EXPOSED-01/EXPOSED-02 delivered via two
genuinely independent fixes in `KotlinToScala3Mapper.kt` (confirmed by research, not assumed): (1) a new
`refusedNestedTypeNames` registry threaded into `refuseAndAbortIfUnrepresentable` propagates a refusal to any
declaration dangling-referencing an already-refused nested type (closes `Table`'s `UuidVersion` dangling
reference -- EXPOSED-01); (2) a corrected `nestedDecls` visibility filter admits a nested `CLASS`/`INTERFACE`
when `PUBLIC` or (after 97-06's boolean-precedence fix) `INTERNAL` only, never `PRIVATE`/`PROTECTED` (closes
`Op`'s `OpBoolean` dangling reference -- EXPOSED-02; `OpBoolean` has zero type parameters, a wrong premise in
the original ROADMAP wording now dated-corrected). A real Scala 3 `object Users extends Table(...)` compiles
under `-Werror` and executes `eq`/`+` DSL calls against the real `exposed-core:1.6.0` jar
(`EXPOSED-CORE-E2E-1/2/3/4`, `ExposedCoreRealLibraryConsumerProofTest` 5/5 green). 97-05's first closing
attempt found two regressions in the same filter change: `SealedHierarchyAcceptanceTest` (a genuine
boolean-precedence bug, fixed by 97-06) and `Http4kConsumerProofTest` (NOT a mapper regression at all -- its
own premise that `org.http4k.lens.ParamMeta` is a sealed data-object hierarchy was always false, confirmed
via `javap` against the real jar; 97-03's own correct `declarationName`-qualification fix merely unmasked a
pre-existing test-oracle defect that had let the test pass vacuously before; 97-07 corrected the test, not the
mapper). `97-GATE-EVIDENCE.md` (rewritten by 97-07, superseding 97-05's FAIL record): `PHASE97-GATE: PASS` --
2432 tests, only the 3 standing pre-existing baseline failures (`KettleKmpGroundTruthDualTargetTest`,
`MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`), all reproduced byte-for-byte on the
pre-phase base via a disposable detached worktree; every real-library proof suite, including
`Http4kConsumerProofTest`, is 100% green. Disclosed, non-gating residuals in `docs/FEATURE_PARITY.md`:
`ForUpdateOption`'s unemittable nested children, the delegated-property DSL (`var name by Users.name`,
out of scope since Phase 90), and other `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations with no
other live carrier. Full detail in `ROADMAP.md`'s `### Phase 97` section and `97-07-SUMMARY.md`.
**NEXT STEP:** `/gsd:plan-phase 98`.

**Previously — v2.7 Community Gap Closure: Phase 96 (kotlinx-serialization-json — Interface-Delegation Member
Exposure) COMPLETE 2026-10-22, ready to plan Phase 97.** 4/4 plans closed. SERFIX-02 delivered:
`MetadataMemberExtractor` no longer drops kotlinc's real `MemberKind.DELEGATION` forwarders -- it keeps them
as declared members, marks a delegated property `isOverride` (so the mapper aliases it to its real JVM
getter, fixing a Scala overload-ambiguity error on a delegated `var`), and flags a delegated member's own
return/property type when its real compiled descriptor is the box of its declared Kotlin primitive
classifier, decided directly from the descriptor so it still works when the supertype itself has no
classfile. `JsonObject.get`/`containsKey`/`size`/`isEmpty()`/`keys` and `JsonArray.get`/`size`/`contains` now
return real values on a real JVM against the real published jar, with zero regression to
`JsonPrimitive.content`. A bare 12-shape generality fixture (`InterfaceDelegationMetadataPathAcceptanceTest`)
proves the fix generalizes to user interfaces, `Map`/`List`/`CharSequence`/`Function1` built-ins, and
primitive-bound generics -- not a one-off `JsonObject` patch. Three disclosed, non-gating residuals recorded
in `docs/FEATURE_PARITY.md` (the still-dropped `java.util.*`/`CharSequence`/`Function1` upcast, owned by
Phase 99; `IntCellDeleg`'s delegated-`var` setter boxing gap, pinned as a tripwire; the unmeasured
declared-override generalization of the own-box rule). `96-GATE-EVIDENCE.md`: `PHASE96-GATE: PASS` -- every
module this fix touches is 100% green (2342/2342 tests); the only gate failures are the standing baseline
cluster plus one non-deterministic network stall, both reproduced/attributed. Full detail in `ROADMAP.md`'s
`### Phase 96` section and `96-04-SUMMARY.md`.

**Previously — v2.7 Community Gap Closure: Phase 95 (kotlinx-serialization-json — Json.Default Name-Collision
Fix) COMPLETE 2026-10-22, ready to plan Phase 96.** 4/4 plans closed. SERFIX-01 delivered:
`KotlinToScala3Mapper`'s new `relocateCompanionNamedFactories` post-pass re-homes a same-named top-level
factory function onto its class's non-enum companion as `apply`, and `DefaultForwarder.hostName` makes the
relocated reduced-arity overload's `$default` forwarder target the real host method.
`kotlinx.serialization.json.Json.Default` (bare reference and `import`) now resolves and returns the real
singleton against the real published jar, with zero regression to `Json(builderAction)`/
`Json(from, builderAction)`. Measured generality beyond `Json`: also fixes `JsonPrimitive.serializer()`,
`kotlin.random.Random.Default`, `kotlinx.coroutines.Job.Key`. Four disclosed, non-gating residuals recorded
in `docs/FEATURE_PARITY.md` (two `kettle-tasty-emitter` host-resolution gaps for relocated
value-class-mangled/vararg factories, a positive side effect for three http4k companion default forwarders,
and an environment-level network stall in two unrelated `kettle-gradle-plugin` tests). `95-GATE-EVIDENCE.md`:
`PHASE95-GATE: PASS`. Full detail in `ROADMAP.md`'s `### Phase 95` section and `95-04-SUMMARY.md`.

**Previously — v2.7 Community Gap Closure: ROADMAP CREATED 2026-10-20, ready to plan Phase 94.** gsd-roadmapper locked 9
phases (94-102) from REQUIREMENTS.md's 12 v1 requirements (SERFIX-01/02, EXPOSED-01/02, REFLECT-01, COLL-01,
DI-01, LOGCRASH-01, HTMLDSL-01/02, TESTINFRA-01, STDLIB-01), starting phase numbering at 94 (v2.6's last
phase was 93). Phase 94 (Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency: TESTINFRA-01/
STDLIB-01) has no dependencies and is next, deliberately foundation-first since the `ConsumerJarOracle`
mis-resolution and the derived-stdlib `ArrayDeque`/`AbstractMutableList` self-inconsistency it reveals are
cross-cutting (already confirmed recurring across two separate v2.6 sweep-wave tests). Phases 95-102 all
depend on Phase 94 but are otherwise mutually independent of each other: 95/96 split kotlinx-
serialization-json's two findings across two phases (confirmed, by reading the real codebase, two different
root-cause modules — `kettle-mapper`'s package-facade naming vs `kettle-metadata-frontend`'s
`MetadataMemberExtractor.kt` `MemberKind.DELEGATION` filter); 97 combines exposed-core's two findings into
one phase, pending that phase's own shared-vs-separate-mechanism research; 98/99/100 are three single-themed
phases (moshi-kotlin, kotlinx-collections-immutable, koin-core), each confirmed structurally distinct
(`DerivedJarAssembler.kt`'s whole-jar-abort guard vs `MetadataClassExtractor.kt`'s unresolved-supertype-
classifier dropping vs the object-member runtime-backing instance-dispatch assumption), mirroring the v2.4
precedent; 101 (kotlin-logging) is explicitly research-first, with an honest disclosed-not-fixed outcome
acceptable if `scalac`/Dotty itself turns out to own the root cause (mirroring how `BOUNDS-02` was handled
project-wide); 102 (kotlinx-html) combines its two in-scope causes since both block the same DSL entry point,
leaving the already-tracked `FIDELITY-01` default-argument-overload collision (this library's 3rd disclosed
cause) untouched and still out of scope. Full phase goals/success criteria/requirements mappings are in
`ROADMAP.md`'s v2.7 section (`### Phase 94` through `### Phase 102`). Coverage confirmed 12/12 requirements
mapped, zero orphans (`REQUIREMENTS.md` traceability table). **NEXT STEP:** `/gsd:plan-phase 94`.

**Previously — v2.6 Community Build: Phase 89 (Foundation, Candidate Lock & Harness) plan 89-01 COMPLETE 2026-10-18.**
Plan 89-01 of 2 (89-02 is the closing plan). Added 9 new resolvable, non-consumable probe Configurations to
`kettle-testkit/build.gradle.kts` (`kotlinxSerializationJsonProbe`, `jacksonModuleKotlinProbe`,
`moshiKotlinProbe`, `exposedCoreProbe`, `kotlinxCollectionsImmutableProbe`, `kotlinLoggingProbe`,
`kotlinxHtmlProbe`, `koinCoreProbe`, `kotlinxCoroutinesCoreProbe`), each pinned to an exact version literal
re-verified live against `repo1.maven.org` at execution time and wired into `tasks.test` exactly like the
existing `atomicfuProbe` (Task 1, `f13991ab`). Ran a real sequential 10-probe
`./gradlew :kettle-testkit:dependencies` resolution plus a throwaway (never-committed) `printProbeFiles`
init-script task, confirming all 10 locked candidates (these 9 plus the pre-existing, untouched
`kotlinxDatetimeProbe`) resolve to the correct JVM headline jar with zero js/wasm/native/metadata/ios/linux
variant jars; recorded the full sibling classpath per probe, classified by `KotlinJarClassifier` denylist
status and real `@Metadata` presence, in `.planning/phases/89-foundation-candidate-lock-harness/
89-RESOLUTION-EVIDENCE.md` (`PHASE89-RESOLUTION: PASS (10/10 probes resolve to the expected JVM headline
jar)`, Task 2, `53408896`). Two real findings beyond 89-RESEARCH.md's prediction: the plain "Java core"
`moshi-1.15.2.jar` genuinely carries Kotlin `@Metadata`; `koin-core-jvm` pulls a third Touchlab sibling
(`stately-strict-jvm-2.1.0.jar`) not previously predicted — both recorded in the evidence file's "Prediction
vs measurement" section, not fixed (no engine change in scope). Scoped `:kettle-testkit:test --rerun`:
configuration-cache clean, 293 tests / 2 failures / 0 errors / 1 skipped; both failures
(`DataObjectFixtureTest`, `RequestBodyFixtureTest`) reproduced byte-for-byte on the phase's own pre-phase
base commit (`b95c2945`) in a disposable detached worktree — zero new failures from the 9 new probes. Three
items flagged for later phases, not decided here: exposed-core's transitive `kotlinx-datetime-jvm:
0.7.1-0.6.x-compat` vs the existing `kotlinxDatetimeProbe` `0.8.0` pin; the new `kotlinxCoroutinesCoreProbe`
`1.11.0` pin vs `gradle/libs.versions.toml`'s `kotlinxCoroutinesCore = "1.8.0"`; and the three (not two)
Touchlab `stately-*-jvm` siblings under `koin-core-jvm` (all owned by Phase 92/91 respectively).
REQUIREMENTS.md, ROADMAP.md, and the acceptance-template artifact deliberately NOT touched — 89-02 is the
closing plan and owns COMMUNITY-01/02's ticks plus the shared template. This file hand-edited directly (no
`gsd-tools state`-mutating subcommand invoked, per this project's own standing tooling-hazard discipline).
**NEXT STEP:** plan 89-02 (the closing plan — locks the shared acceptance template, confirms the 429
mitigation and Rule-1/Rule-3 override already in place, ticks COMMUNITY-01/02, updates ROADMAP.md's
progress table).

**Previously — v2.6 Community Build: ROADMAP CREATED 2026-10-18, ready to plan Phase 89.** gsd-roadmapper
locked 5 phases (89-93) from REQUIREMENTS.md's 13 v1 requirements (COMMUNITY-01..13), starting phase
numbering at 89 (v2.5's last phase was 88). Phase 89 (Foundation, Candidate Lock & Harness: COMMUNITY-01/02)
has no dependencies and is next. Phases 90/91/92 (the three sweep waves) all depend on Phase 89 but are
mutually independent of each other; Phase 93 (Closing) depends on all three waves. Full phase goals/success
criteria/requirements mappings are in `ROADMAP.md`'s v2.6 section (`### Phase 89` through `### Phase 93`).
Coverage confirmed 13/13 requirements mapped, zero orphans (`REQUIREMENTS.md` traceability table). An
explicit Rule-1/Rule-3 executor-auto-fix scope override is written into ROADMAP.md's v2.6 overview and
restated in each sweep-wave phase's own scope note: any real engine gap found while deriving/smoke-testing a
swept library in Phases 90-92 is disclosed in `docs/FEATURE_PARITY.md`, NOT fixed inline.

**Previously — Phase 75 (Version Matrix Core & Consumer-Path Skew Extension) plan 75-01 COMPLETE 2026-10-08.** Task 1
(`81113e3e`) re-verified the Kotlin/kctfork pairing against live Maven Central metadata at execution time
(not the 75-RESEARCH.md document's own date), added `kettleKotlinLine19Version=1.9.25` and
`kettleKotlinLine20Version=2.0.21` to `gradle.properties` immediately above the existing `kettleKotlinVersion`
(which stays the single current/latest-line knob every `-PkotlinVersion` call site already reads), bumped
`kettleKotlinVersion` `2.4.0` → `2.4.20` and `kctfork` `0.13.0` → `0.14.0` (`gradle/libs.versions.toml`) in the
SAME commit, and extended `printResolvedVersions` with a fifth `kettleKotlinMatrix=1.9.25,2.0.21,2.4.20` line.
Kotlin `2.4.21` is now the newest stable 2.4.x patch (confirmed via a same-day `maven-metadata.xml` fetch),
but no kctfork release (latest: `0.14.0`) pins `kotlin-compiler-embeddable` to `2.4.21` exactly — fell back to
`2.4.20`, kctfork `0.14.0`'s own exact, POM-verified match, per this plan's own documented fallback rule.
Task 2 (`fdc25e48`) ran the real default-leg (no `-P` flags) `./gradlew build --continue` and classified
every failure: `:kettle-runtime:compileTestScala` and two `kettle-testkit` test methods
(`DataObjectFixtureTest`/`RequestBodyFixtureTest`) are confirmed byte-identical to the known pre-existing set
(Phase 70/71/72's own `deferred-items.md`); `:kettle-compiler-plugin:compileKotlin` is a genuinely NEW
bump-regression — confirmed via a pre-bump (`37c175f8`) detached-worktree `--rerun-tasks` recompile (clean
there, broken on this plan's own commit) — caused by Kotlin 2.4.20 now gating `KettleTastyPipeline.kt`'s
direct `MESSAGE_COLLECTOR_KEY` access behind an opt-in requirement and flagging `IrModuleExtractor.kt`'s K1-era
`IrProperty.hasAnnotation(...)` overload as a hard error. Per this plan's own explicit instruction ("if it
needs a change to kettle-compiler-plugin/src/main ... STOP and report it as a blocker ... instead of widening
scope"), this break was deliberately left UNFIXED — documented as a blocker in `75-01-SUMMARY.md` and this
phase's own new `deferred-items.md` (which also logs an unrelated, pre-existing `kettleScalaLtsVersion`
doc/config drift found in passing). `docs/version-configuration.md` updated for the three-key matrix and the
kctfork-lockstep bump procedure. `REQUIREMENTS.md` deliberately NOT touched — 75-09 is this phase's own
closing plan and owns the KOTVER-01/02 tick, per this project's own `kettle-gsd-plan-bookkeeping` convention.
This file and `ROADMAP.md` hand-edited directly (no `gsd-tools state`-mutating subcommand invoked, per this
project's own standing `kettle-gsd-tools-state-corruption-hazard` discipline). **Blocker carried forward:**
any later Phase 75 plan, or Phase 76/KPLUG-01, that needs `kettle-compiler-plugin`'s kctfork-driven test suite
green on the default leg must first resolve the `KettleTastyPipeline.kt`/`IrModuleExtractor.kt` API-migration
break above. See `75-01-SUMMARY.md` and `evidence/75-01-kotlin-bump.txt` for full detail. **NEXT STEP:**
plan 75-02 (plans 75-02..75-09 remain in this phase).

**Previously — Phase 74 (Ground-Truth Spike — Kotlin Version Compatibility) CLOSED 2026-10-08.** All 5/5 plans complete
(74-01..74-05), 5/5 requirements (KSPIKE-01..05) Validated. Plan 74-05 (CLOSING, docs-only) synthesized all
four prior plans' measured findings into `74-VERDICT.md`:

```
KSPIKE-VERDICT: NO-GO
PHASE76-SCOPE: kctfork-pinning+per-major-source-variants+k1-behavioural-handling
PHASE76-LINE-1.9: dropped
PHASE76-LINE-2.0: dropped
```

Rule-derived: both lines are `dropped` because `KSPIKE02-{1.9,2.0}-LINE-DIFFERENTIAL: FAIL` on both (74-03's
own classpath/stdlib-metadata-ceiling finding — `KettleCompilation.run`'s `inheritClassPath=true` ties every
forced-older-compiler leg to this repo's own `2.4.0`-compiled `kotlin-stdlib`, confirmed to recur at
full-suite scale by 74-04: 99/100 and 98/99 classes). This is NOT a "Kettle can never support older Kotlin"
verdict — 74-01's compat patches are small and real (2 files/16 lines for 2.0.21, 3 files/18 lines for
1.9.25), 74-02's three module-graph breaks are each independently diagnosed, and 74-03's kctfork pairings are
proven clean in isolation — but Phase 76 as ROADMAP currently scopes it (kctfork-pinning-only vs.
+per-major-source-variants) is measured-insufficient: a THIRD, unmeasured fix for the classpath/stdlib
ceiling itself is also required before KPLUG-03's differential suite can pass on either older line. Two
cross-phase findings routed forward: Phase 75's own 6-leg CI matrix needs per-leg source variants or module
exclusion for `kettle-util`/`kettle-model`-test/`kettle-testkit` at `1.9.25`/`2.0.21` (both 2.1+-only Kotlin
features, per 74-02); Phase 77 must route `kettle-gradle-plugin`'s Gradle-9.6.1-vs-older-KGP-API-jar-metadata
mismatch as a hard per-module ceiling to document/exclude, not a fixable source issue. `REQUIREMENTS.md`
(KSPIKE-01..05 ticked `[x]`/Validated, Traceability updated, Coverage now `Validated: 5/18`), `ROADMAP.md`
(Phase 74 ticked `[x]` CLOSED with verdict, Phase 76's `**Scope (measured by Phase 74):**` line added, Phase
75/77 each gain a `**Phase 74 finding:**` line), and this file were all hand-edited — zero `gsd-tools`
state/roadmap/requirements-mutating subcommand invoked, per this project's own standing discipline (three
prior plans in this same phase confirmed these subcommands destructively truncate this file). See
`74-05-SUMMARY.md` and `74-VERDICT.md` for full detail. **NEXT STEP:** `/gsd:plan-phase 75` (Version Matrix
Core & Consumer-Path Skew Extension) — Phase 76 stays conditional on this verdict's own named scope above,
not yet planned.

**Previously — v2.2 Kotlin Version Matrix — started 2026-10-08.** Scope confirmed with the user via
`/gsd:new-milestone` questioning: a real, multi-Kotlin-version CI test matrix replacing today's
single-pinned-but-overridable `kettleKotlinVersion=2.4.0` property. Three real Kotlin lines in scope —
`1.9.x`, `2.0.x`, `2.4.x` (the current pin) — crossed with the FULL existing Scala 3 matrix (LTS + latest) as
a genuine Cartesian product (not Kotlin-only), each leg running the full representative test package (real
`kotlinc` → Kettle derivation → real `scalac` → real JVM execution for a representative fixture subset).
`PROJECT.md`'s Current Milestone section written. ROADMAP.md/REQUIREMENTS.md have since been written (Phases
74-77, KSPIKE-01..05 among the requirements); Phase 74 (Ground-Truth Spike — Kotlin Version Compatibility) is
now executing. NEXT STEP (superseded by the paragraph above): Phase 74 plan 74-05 (wave 4, `74-VERDICT.md`
synthesis + bookkeeping close) is next; 74-01/74-02/74-03/74-04 (waves 1-3) are complete.

**Phase 74 plan 74-04 (K1/K2 IR-shape divergence census, KSPIKE-04) COMPLETE 2026-10-08** — see
`.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-04-SUMMARY.md` and
`evidence/74-04-ir-shape-divergence.txt`. Ran the five IR-shape-sensitive classes (`DataClassIrOriginTest`,
`SimpleEnumAcceptanceTest`, `MultiFileSealedHierarchyAcceptanceTest`, `FacadeJvmGroundTruthTest`,
`PluginRegistrarTest`) for real on 2.4.0 (all PASS), 2.0.21 (`DataClassIrOriginTest`/`PluginRegistrarTest` 5/7,
the other three 0/N), and 1.9.25 forced (`DataClassIrOriginTest` only 1/7, `PluginRegistrarTest` 5/7, the
other three 0/N) — read from real JUnit XML. A throwaway, version-neutral `KspikeIrShapeDumpTest` probe (no
pre-unification parameter-list API) against one fixed multi-construct fixture produced a real 143-line
declaration-origin dump on 2.4.0 (confirms `Point.equals` measures `GENERATED_DATA_CLASS_MEMBER`,
`Named.toString` measures `DEFINED`), but was `BLOCKED` on both forced-older lines by the SAME
classpath/metadata-ceiling root cause 74-03 first surfaced (the fixture's own enum/value-class/JvmStatic/
`uppercase()` constructs read stdlib symbols whose real 2.4.0 metadata exceeds each forced-older compiler's
own read ceiling). A genuine, narrower K1-vs-K2 divergence IS measured beneath that shared ceiling: 1.9.25's
own metadata-read ceiling (`"expected version is 1.9.0"`) is narrower than 2.0.21's (`"2.0.0"`-`"2.1.0"`) and
is crossed by ORDINARY bare-data-class synthesis alone (`DataClassIrOriginTest`'s Point/Named fixtures compile
cleanly on 2.0.21 but fail to reach IR generation at all on 1.9.25) — confirmed by an ad hoc, uncommitted
diagnostic isolating the bare fixture alone. `KSPIKE04-K1-K2-DIVERGENCE: observed`. The FULL
`kettle-compiler-plugin` test suite was then run once per line as a census: 2.4.0 baseline is 104 classes/
601 tests/0 failures (clean); 2.0.21 is 100 classes/550 tests/524 failures (99 of 100 classes fail, the one
survivor being `KModuleNormalizerTest`, the only class that never calls `KettleCompilation.compile`); 1.9.x is
99 classes/536 tests/514 failures (98 of 99 classes fail, identical pattern). Every one of the combined 1038
failures across both legs was classified by regex-scanning real JUnit messages: 0 are a genuine
`UNCLEAN-API-FAILURE`, 0 are a genuine behavioural `ASSERTION` divergence, 100% match the SAME
classpath/metadata-ceiling root cause — confirming 74-03's own prediction that this ceiling recurs across a
much larger fraction of the suite than its own 3-probe-class sample showed. One commit: `194569cc` (docs, both
tasks). `REQUIREMENTS.md`/`ROADMAP.md` deliberately left untouched by this plan's own task content (plan
74-05's bookkeeping job), aside from the plan-checklist tick this executor makes.

**Previously — Phase 74 plan 74-03 (kctfork driving KettlePluginRegistrar, KSPIKE-02) COMPLETE 2026-10-08** — see
`.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-03-SUMMARY.md` and
`evidence/74-03-kctfork-drive.txt`. Five-leg real in-process kctfork measurement (L0 baseline 2.4.0/0.13.0,
L1 1.9.23/0.4.1, L2 1.9.25-forced/0.4.1, L3 2.0.21/0.6.0, CTL cross-major 1.9.25/0.13.0-not-forced), each
prepared in one reused detached scratch worktree. Confirmed both SKILL.md-documented kctfork pairings resolve
exactly as claimed and are free of `UNCLEAN-API-FAILURE` on their own lines, and that the 1.9.23→1.9.25 force
is API-compatibility-clean (`KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`). The cross-major control cleanly
confirms per-line pinning is load-bearing: kctfork 0.13.0 forced onto 1.9.25 throws a hard `NoSuchMethodError`
(`K2JVMCompilerArguments.setJvmDefaultStable`) before any Kettle logic runs. A new, previously-unmeasured
finding: none of L1/L2/L3 actually reach a clean PASS on any of the three probe classes despite zero
`UNCLEAN-API-FAILURE` symptoms — `KettleCompilation.run`'s `inheritClassPath = true` structurally couples
every forced-older-compiler leg to `kotlin-stdlib`'s real 2.4.0 metadata version (this plan's init-script
force is deliberately scoped to only `:kettle-compiler-plugin`'s own configs, per 74-01's own design), so
every compile attempt — even a bare `class Foo` — fails during classpath/stdlib resolution before Kettle's
plugin logic ever runs. Classified `KSPIKE02-<leg>-FAILURE-KIND: COMPILE` (a real Kotlin compile error,
distinct from both `UNCLEAN-API-FAILURE` and a genuine behavioural `ASSERTION` divergence), explained
explicitly in the evidence's own Interpretation section as a new third failure axis for Phase 76 to weigh
against plan 74-04's broader census. One commit: `1156ccee` (docs, both tasks). `REQUIREMENTS.md`/
`ROADMAP.md` deliberately left untouched by this plan's own task content (plan 74-05's bookkeeping job),
aside from the plan-checklist tick this executor makes.

**Previously — v2.1 Kotlin Multiplatform expect/actual (JVM-actual-only) SHIPPED (2026-10-08).** 4 phases
(70-73), 17 plans, 7/7 requirements Validated. Milestone audit `passed` on the first pass — 7/7 requirements
Validated across three independent sources (REQUIREMENTS.md traceability + each phase's own
VERIFICATION.md + SUMMARY frontmatter), 4/4 phases independently goal-backward verified, zero critical
gaps, zero orphaned requirements, zero broken cross-phase wiring (5/5 integration checks: KMP-05's scoping
rule confirmed unmodified through Phase 72's sweep, the dotted-facade fix confirmed a real execution-time
dependency of Phase 72's own re-check, Phase 73's docs confirmed accurate against Phases 70-72's real
evidence). Hand-archived — `.planning/milestones/v2.1-{ROADMAP,REQUIREMENTS,MILESTONE-AUDIT}.md` and
`.planning/milestones/v2.1-phases/`; `.planning/ROADMAP.md` collapsed to a one-line summary;
`.planning/REQUIREMENTS.md` deleted (fresh for next milestone); `.planning/PROJECT.md` given a full
evolution review (7/7 requirements moved to Validated, `KMP-08`/`KMP-09` and two pre-existing documentation
staleness items added to Active, 5 new Key Decisions recorded). Local git tag `v2.1` created, not pushed.

**Previously — Phase 73 (Scope Documentation) CLOSED 2026-10-08 (plan 73-01, CLOSING, docs-only).** KMP-07
ticked Validated: `PROJECT.md`'s Out of Scope KMP bullet rewritten to the measured JVM-actual-only scope,
KT-59644 recorded as investigated and cleared, `docs/FEATURE_PARITY.md` gains a test-cited Kotlin
Multiplatform subsection; zero code files touched (`evidence/73-01-scope.txt`: `SCOPE-CODE-FILES: 0`).
v2.1's phase sequence (70-73) completed, 7/7 requirements Validated.

**v2.1 Kotlin Multiplatform expect/actual (JVM-actual-only) — started 2026-10-05.** ROADMAP created
(Phases 70-73); Phase 70 (Ground-Truth Spike — Real Gradle KMP Build) planned as 4 plans across 3 waves
(70-01..70-04). Both wave-1 plans are now COMPLETE: Plan 70-01 (SC1: real Gradle
`kotlin("multiplatform") { jvm() }` fixture + differential test vs plain `kotlin("jvm")`) COMPLETE
2026-10-06 — see `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-01-SUMMARY.md`. A new
`KettleKmpSampleProject` fixture writer (JVM-only, +js, +linuxX64 variants — the latter two for plan 70-03 —
plus a plain-JVM control sharing identical file names/declarations) and a new permanent test
(`KettleKmpGroundTruthTest`) drive a real `GradleRunner` build through the unmodified `dev.kettle` plugin.
Measured, not predicted: the real task names (`:compileKotlinJvm`, `:kettleAttachTastyjvmMain`, both
matching the research's prediction exactly) and the real kotlinc `-Xfragment-refines`/`-Xfragment-sources`/
`-Xfragments`/`-Xmulti-platform` arguments, which show the single-module JVM compile Kettle's hook runs
inside already has `commonMain` folded in alongside `jvmMain` before Kettle ever sees it. A
falsifiability-controlled differential (one test, both halves): the `expect`-only `Api.kt` produces zero
JVM artifacts of its own, while the plain `Common.kt` facade in the same source set, and every `actual`
declaration, derive byte-identically (5/5 shared `.tasty` files) and structurally identically (7/7
declarations compared via `tasty-query`'s `declaredNames`/`parentNames`/`signedNamesOf`) to the plain-JVM
control, with zero Kettle diagnostics on either side. One pre-existing (non-KMP) finding, not a new gap:
`expect`/`actual annotation class` never gets a `.tasty` at all, identically on both sides
(`IrModuleExtractor.kt:599` deliberately refuses `ClassKind.ANNOTATION_CLASS` regardless of
multiplatform-ness). Evidence captured at `evidence/70-01-kmp-jvm-ground-truth.txt`. One honest scope
deviation: `testImplementation(libs.tasty.query)` had to be added to
`kettle-gradle-plugin/build.gradle.kts` (mirrors `kettle-compiler-plugin`'s own identical, pre-existing
line) so `TastyInspector`'s `ClassSymbol` return type resolves on this module's test classpath —
`SCOPE-BUILD-FILES` measured `1`, not the plan's assumed `0`, recorded honestly in the evidence file's own
Findings section rather than forced to match. Plan 70-02 (SC4: metadata-version-skew pre-flight over
current published `atomicfu-jvm`/`kotlinx-serialization-core-jvm`/`ktor-client-core-jvm`) also COMPLETE
2026-10-06 — see `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-02-SUMMARY.md`. A new,
non-purity-scanned `kmpVersionSkewProbe` Gradle configuration in `kettle-metadata-frontend` resolves the
three real jars by coordinate; a new permanent test (`KmpLibraryMetadataSkewTest`) measured Kettle's own
unmodified `MetadataReader.readMetadataLenient` against every one of 774 `@Metadata`-bearing classes across
all three jars — 0 null reads, 0 above the pinned `[2, 4, 0]` reader ceiling, with a real strip-metadata
falsifiability control proving the harness distinguishes a metadata-bearing class from one without.
Evidence captured at `evidence/70-02-metadata-skew-preflight.txt`, explicitly scoped to the lenient-read
mechanism only (not end-to-end consumption, which is Phase 72/KMP-06's job). `REQUIREMENTS.md` deliberately
NOT touched by either plan — `KMP-01` depends on SC1 (70-01) + SC2/SC3 (70-03) + SC4 (70-02) together, and
stays Pending until 70-04 (CLOSING) makes that bookkeeping call.

Plan 70-03 (SC2/SC3 dual-target task-graph measurement + `70-VERDICT.md`, wave 2) also COMPLETE 2026-10-06 —
see `.planning/phases/70-ground-truth-spike-real-gradle-kmp-build/70-03-SUMMARY.md`. A new
`KettleKmpGroundTruthDualTargetTest` drives a real `./gradlew assemble` build for each of three variants
(single-target reference, jvm+js, jvm+linuxX64) through the unmodified Kettle plugin, with a real second
`tasks --all` `GradleRunner` invocation per variant checking the REGISTERED (not just executed) task graph.
Measured, not predicted: `:compileKotlinJvm` is the ONLY compile task whose own logged kotlinc args ever
contain `kettle-compiler-plugin` in either the js or linuxX64 variant; the non-JVM compile still runs to real
`SUCCESS`; zero `.tasty` exists anywhere outside the JVM classes dir; the JVM output's `.tasty` set and
`tasty-query` structural shape (7/7 declarations) are unchanged by a second target's presence, and the JVM
compile's own `-Xfragment-*`/`-Xmulti-platform` flags are byte-identical (after `<projectDir>` redaction) to a
single-target reference build. commonMain's real compile count: 3 for js
(`compileCommonMainKotlinMetadata`/`compileKotlinJs`/`compileKotlinJvm`, all three logging args referencing
`Api.kt`), 2 LOGGED for linuxX64 (`compileKotlinLinuxX64`'s own args are never logged by the warning-log
mechanism — it runs through `KotlinNativeToolRunner` instead — disclosed honestly as `args-not-logged`, not
invented). Two real findings corrected this plan's own planning-time predictions: (1) BOTH `jvmMain` AND
`jvmTest` compilations are `platformType == jvm`, so Kettle correctly registers TWO `kettleAttachTasty*` tasks
(`kettleAttachTastyjvmMain`, `kettleAttachTastyjvmTest`), not the one originally assumed — the test's own
assertion was corrected in-flight to check every registered task is jvm-only, a stronger SC3 check, not a
weakening; (2) `linuxX64` was really measured (not merely toolchain-gated-and-skipped) under default `auto`
mode on this host — the real JVM process running `./gradlew` is an x86_64 binary under Rosetta 2
(`os.arch=x86_64`, confirmed via `java -XshowSettings:properties`), and the matching
`kotlin-native-prebuilt-macos-x86_64-2.4.0` toolchain was already cached, contradicting the plan's own
`uname -m`=`arm64`-based prediction that `auto` would skip. All three runs (A: default, B: `-PkmpNativeProbe=true`,
C: default again) are byte-identical in every `DUAL-*` value except the probe-mode line itself — fully
reproducible, zero flakiness. `70-VERDICT.md` was written this plan, rendering all four ROADMAP Phase 70
success criteria PASS, each quoting the three phase-owned evidence files verbatim, with `## New findings` and
`## What this does NOT claim` sections. `REQUIREMENTS.md`/`ROADMAP.md`'s top-level Phase 70 checklist line
deliberately NOT touched by this plan either — only this plan's own `70-03-PLAN.md` line inside the Phase 70
details block was ticked; `KMP-01` bookkeeping and the phase-level close stay 70-04's (CLOSING's) job, which
also owns the blanket gate and `70-GATE-EVIDENCE.md`. **NEXT STEP:** plan 70-04 (CLOSING: blanket gate,
`70-GATE-EVIDENCE.md`, `KMP-01` bookkeeping), wave 3 — all three of its wave 1/2 dependencies (70-01, 70-02,
70-03) are now confirmed complete.

**Previously — v2.1 requirements defined 2026-10-05, roadmap creation next.** Scope confirmed with the
user: Kettle reads/handles a Kotlin Multiplatform library's resolved JVM `actual` output only, ignoring
JS/Native entirely, with no multiplatform-awareness needed beyond that one jvm-target module/source-set
(explicit decision, reversing the prior blanket "JVM-only" Out of Scope line in `PROJECT.md`). Research
complete and synthesized (`.planning/research/{STACK,FEATURES,ARCHITECTURE,PITFALLS,COMPANION-SPIKE,
SUMMARY}.md`, all measured via real kotlinc compiles/IR dumps, not reasoned from docs) — overwhelmingly a
validation milestone: `expect`/`actual` resolves away before either Kettle front-end observes it. Two real
engine gaps found (default-value fidelity in `IrModuleExtractor.kt:622`, `actual typealias`-to-generic-class
name preservation); one flagged risk (KT-59644 companion-object collision) investigated via a real fixture
+ real `kettle-metadata-frontend` run and cleared — not a residual risk. `REQUIREMENTS.md` defined
(KMP-01..09, 7 v1 + 2 v2-deferred).

**Previously — v2.0 Deferred-to-v2 Closure is SHIPPED (2026-10-01).** 16 phases (56-69, with 62.1/62.2 inserted), 61
plans, 20/24 requirements Validated. Milestone audit: `gaps_found` — the FAIL-gate rule correctly triggered
by 3 requirements (`COROUTINES-02`/`03`/`04`, Phases 65/66/67) that are engineering-complete but blocked by
an intermittent external Maven Central 429 condition on the full blanket gate, plus 1 (`BOUNDS-02`
method-level) that is a pre-existing, deliberately open scope decision since Phase 59 — neither is a new
engineering gap a dedicated gap-closure phase could actually fix, so the milestone completed anyway via the
workflow's own documented "Proceed anyway" path, with both recorded honestly in `MILESTONES.md`'s own Known
Gaps section. Archived to `.planning/milestones/v2.0-{ROADMAP,REQUIREMENTS,MILESTONE-AUDIT}.md` and
`.planning/milestones/v2.0-phases/` (all 16 phase directories); `ROADMAP.md` collapsed to a one-line summary
(1343 → 275 lines) matching every prior shipped milestone's own convention; `REQUIREMENTS.md` deleted (a
fresh one is created by the next `/gsd:new-milestone`); `PROJECT.md` given a full evolution review (new v2.0
`<details>` block, Validated/Active/Deferred requirement sections updated, Key Decisions +4 rows, Context +2
entries); `RETROSPECTIVE.md` given a full v2.0 section plus 2 new cross-milestone Top Lessons. Local
annotated git tag `v2.0` created, NOT pushed (standing instruction). **NEXT STEP: `/gsd:new-milestone`** — no
next milestone chosen yet. The known gaps above are the natural first things to revisit: re-run
`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` for Phases 65/66/67 when Maven Central's rate limit
genuinely clears (checked once per actual attempt, never polled proactively), and raise `BOUNDS-02`
method-level's own scope question (fix kotlin-stdlib reach vs. accept the residual permanently) with the
user at the start of whatever comes next.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 69 (Coroutines Milestone Acceptance) CLOSED 2026-10-01: 2/2 plans
(69-01, 69-02), COROUTINES-06 Validated via `69-GATE-EVIDENCE.md`.** Phase 69 is the LAST phase in the v2.0
ROADMAP's own numbered sequence (56 → ... → 69, with 62.1/62.2 inserted) — closing it is a PHASE-level close
only, NOT a claim that the v2.0 milestone as a whole is complete. SC1-SC3 all PASS under this phase's own
narrow (62.1/62.2/63/68-style) verdict rule: the blanket gate's own overall exit was FAIL (lts, Maven Central
429 on `kotlin-stdlib:2.3.21`, confined entirely to `:kettle-gradle-plugin:test`'s nested sub-builds) /
CANCELLED (latest, the gate script's own standard behavior once one leg fails) — the rule's own
FAIL-tolerance clause genuinely carried this tick (unlike Phase 68, whose gate happened to come back a clean
PASS): all nine SC-critical `kettle-coroutines-runtime` test classes (the new
`CoroutinesMilestoneAcceptanceTest` plus the eight pre-existing classes) confirmed green, zero failures/skips,
both legs, from real JUnit XML independently re-pulled from the kept gate worktrees. Zero production code was
changed anywhere in the repository across the whole phase — constructing a new `Flow` from Scala composes for
free via the existing, unmodified Phase 67 `FlowOperatorBlock`, reused unmodified for a different call site
(`FlowKt.flow`'s own collector-receiver builder vs. `onEach`'s value-transform); the existing
`launch`/`collectFlow`/cancellation bridge (Phases 65-68) needed zero modification to compose with it; this
phase's only real engineering output is one new permanent, real-JVM test file
(`CoroutinesMilestoneAcceptanceTest.scala`, 72 lines, 2 JUnit 5 tests) proving it. SC1 (real/honestly-disclosed
purpose-built fixture compiles, derives, executes correctly both legs): a purpose-built, honestly-labeled
fixture (research's own time-boxed search found no suitable small real external Kotlin library) — a baseline
ordered-delivery case plus the composed scenario — compiles, derives, and executes correctly, real JVM, both
Scala legs. SC2 (launch/async + Flow + cancellation in ONE coherent scenario): the composed case's single call
path — `launch` a child, construct and collect a Scala-authored `Flow[Integer]` inside it, cancel the real
parent `Job` mid-collection after a 40ms window against a 10,000-emission/5ms-per-value flow, assert
`childJob.isCancelled` and received far short of `totalEmitted` — also closes `68-GATE-EVIDENCE.md`'s own
disclosed residual (Scala-authored `FlowCollector.emit` cancellation mid-suspension). SC3 (bookkeeping
hand-edited only by this closing plan): this very plan's own Task 3, direct Read/Edit/Write only, zero
`gsd-tools` state/roadmap/requirements-mutating subcommand invoked anywhere in the phase. A frozen-boundary
proof, re-measured across the WHOLE phase range (69-01 + 69-02), confirmed exactly one new file anywhere
outside `.planning`: `CoroutinesMilestoneAcceptanceTest.scala` — `kettle-runtime/`, `kettle-mapper/src/main`,
`kettle-tasty-emitter/src/main`, `kettle-consumer/src/main`, `kettle-coroutines-runtime/src/main`, and
`kettle-coroutines-runtime/build.gradle.kts` are all byte-unchanged; `checkRuntimePurity` reconfirmed green;
zero foreign commits landed in the phase range. One residual carried forward unchanged from
`68-GATE-EVIDENCE.md`'s own Structurally-open #2: whether a coroutine cancelled BEFORE its first suspension
point is correctly handled by `Future.fromSuspend`'s own top-level `Try(call)`, very likely safe but not
independently measured, out of this phase's own literal ROADMAP scope. `REQUIREMENTS.md` (COROUTINES-06
`[x]`/Validated, traceability row, Coverage block, footer), `ROADMAP.md` (top checklist, Phase 69 plan
checkboxes, Progress row `2/2 | Complete`, Progress narrative appended), `STATE.md` (this file), and
`69-VALIDATION.md` (`wave_0_complete: true`, sign-off) were all hand-edited — zero `gsd-tools`
state/roadmap/requirements-mutating subcommand invoked. NEXT STEP: Phase 69 is the last phase in the v2.0
ROADMAP's own numbered sequence — there is no Phase 70 to plan. Phase 65/66/67's own closing gates remain
separately open — `COROUTINES-02`/`COROUTINES-03`/`COROUTINES-04` still Pending in `REQUIREMENTS.md`, freshly
re-checked at this very close, blocked only on the same environmental Maven Central 429 condition this very
Phase 69 gate run independently reconfirmed is still live, named explicitly here rather than silently assumed
resolved. The genuinely next step is the milestone-level audit/complete/cleanup lifecycle
(`/gsd:audit-milestone` → `/gsd:complete-milestone` → cleanup), a separate step owned by the orchestrator, not
a further phase-planning action — that lifecycle will also need to account for Phase 65/66/67's own still-open
gate status, not silently treat the milestone as fully clean.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 68 (Structured Concurrency & Cancellation) CLOSED 2026-10-01: 2/2
plans (68-01, 68-02), COROUTINES-05 Validated via `68-GATE-EVIDENCE.md`.** SC1-SC3 all PASS, judged from
targeted, real-JVM, both-legs test evidence under the narrow (62.1/62.2/63-style) verdict rule — but this
phase did not even need that rule's own FAIL-tolerance clause: the both-legs blanket gate itself ran to a
clean `OVERALL: PASS` on the FIRST attempt (lts 3.3.8 in 1h00m11s, latest 3.9.0 in 1h02m02s), no retry
needed, unlike every other v2.0 closing plan this session (62.1/62.2/63/65/66/67 all hit the Maven Central
429 condition). Zero production code was changed anywhere in the repository across the whole phase — research
found the existing Phases 65-66 `launch`/`async`/`suspendThen`/`Future.fromSuspend` bridge already correctly
threads real cancellation end-to-end; this phase's only real engineering output is one new permanent,
real-JVM test file (`CancellationTest.scala`, 117 lines, 6 JUnit 5 tests) proving it. SC1
(parent-cancels-child): a real cancelled `Job`'s captured exception is the real, concrete
`kotlinx.coroutines.JobCancellationException`, extending `java.util.concurrent.CancellationException`, and
cancelling mid-`delay(30000)` stops the child in well under 5 real seconds. SC2 (`CancellationException` not
swallowed by a generic bridge path): both the forward bridge (`Future.fromSuspend`/`.recover`/`.transform`)
and the reverse bridge (`suspendThen`) deliver the real cancellation distinctly from an ordinary failure; a
disclosed, clearly-labeled non-bug (a deliberately generic `NonFatal` recover genuinely absorbing a real
cancellation) is kept as a permanent fact, not a regression guard, and does not count against the verdict —
an inherent `scala.concurrent.Future` property, not a Kettle bridge defect. SC3 (dispatcher-hop thread
affinity): `withContext(Dispatchers.Default)` resumes the continuation on a real, different, named
`DefaultDispatcher-worker-*` thread (real captured thread names, not just a correct value), composing only
the existing bridge with zero new mechanism. A frozen-boundary proof, re-measured across the WHOLE phase
range (68-01 + 68-02, not just re-citing 68-01's own per-plan claim), confirmed exactly one new file
anywhere outside `.planning`: `CancellationTest.scala` — `kettle-runtime/`, `kettle-mapper/src/main`,
`kettle-tasty-emitter/src/main`, `kettle-consumer/src/main`, `kettle-coroutines-runtime/src/main`, and
`kettle-coroutines-runtime/build.gradle.kts` are all byte-unchanged; `checkRuntimePurity` reconfirmed green;
zero foreign commits landed in the phase range. Two residuals disclosed, not independently measured this
phase (out of this phase's own literal ROADMAP scope): whether a Scala-authored `FlowCollector.emit` body
cancelled mid-suspension behaves identically, and whether pre-first-suspension-point cancellation is
correctly handled by `Future.fromSuspend`'s own top-level `Try(call)` (very likely safe on ordinary Scala
`Try` semantics, not independently measured). `REQUIREMENTS.md` (COROUTINES-05 `[x]`/Validated, traceability
row, Coverage block, footer), `ROADMAP.md` (top checklist, Phase 68 plan checkboxes, Progress row `2/2 |
Complete`, stale "68, 69 remain not-yet-planned" narrative corrected), `STATE.md` (this file), and
`68-VALIDATION.md` (`wave_0_complete: true`, sign-off) were all hand-edited — zero `gsd-tools`
state/roadmap/requirements-mutating subcommand invoked. NEXT STEP: Phase 69 (Coroutines Milestone
Acceptance) is the genuinely next plannable phase, depending on Phase 68 (now closed). Phase 65/66/67's own
closing gates remain separately open — `COROUTINES-02`/`COROUTINES-03`/`COROUTINES-04` still Pending in
`REQUIREMENTS.md`, blocked only on the same environmental Maven Central 429 condition, named explicitly here
rather than silently assumed resolved; this is not Phase 68's own concern and not a blocker for planning
Phase 69.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 62.2 (kotlin.Result Suspend Continuation) CLOSED 2026-10-01: 4/4
plans (62.2-01..62.2-04), VALCLASS-05 Validated via `62.2-GATE-EVIDENCE.md`.** SC1-SC4 all PASS, judged
from targeted, real-JVM, both-legs test evidence (not the overall blanket-gate exit code, mirroring Phase
63's/62.1's own precedent). This phase's real engineering surface differed from `62.2-CONTEXT.md`'s
carried-forward framing in BOTH directions, measured via real `javap`/decompilation BEFORE any runtime code
was written: SMALLER in `kettle-runtime` — the already-shipped async `resumeWith` path was already correct
for a `Result.failure(...)` resumption, so zero new `Continuation` subtype and zero
`FutureContinuation.scala`/`Continuation.scala` change was needed anywhere in the phase; LARGER in
`kettle-mapper`/`kettle-tasty-emitter` — all THREE refuse gates (not just the one named-by-dottedName branch
originally assumed) had to be relaxed in lockstep, a genuinely new `DIRECT_BOX_BRIDGE` box/unbox bridge
mechanism had to be built from scratch for the direct, non-nullable `kotlin.Result<T>` position kotlinc
itself leaves raw, and that mechanism then had to be reused (not duplicated) inside a suspend forwarder's
own synchronous-fast-path body via a `COROUTINE_SUSPENDED`-check-then-box-impl sequence. Real,
ground-truthed kotlinc → Kettle → scalac → JVM round trip for BOTH the ordinary-function shape
(`ResultValueClassRuntimeRoundTripTest`) and the suspend-function shape (`SuspendResultRuntimeRoundTripTest`,
both CPS paths — synchronous fast path AND a genuine suspend-then-resume): `Result.success(...)` boxes
correctly (SC1); `Result.failure(...)` surfaces as a normal, successfully-resumed boxed `Result` value
rather than a failed `Future` (SC2); a genuine coroutine crash — constructed via `resumeWithException(e)`,
the CPS machinery's own failure channel, never `resume(Result.failure(e))` — still fails the `Future` (SC3),
independently reconfirmed by pure `kettle-runtime`-level regression tests with zero dependency on the
mapper/emitter pipeline. Zero golden-byte movement on every existing suspend-facade/value-class fixture,
both legs (SC4; all eleven SC-critical classes this plan named green with zero failures/skips, 22/22
leg-class combinations, read from real JUnit XML); the one allowed pre-existing-test modification
(`ValueClassAcceptanceTest.kt`'s stale "Result stays refused" test, already RESOLVED in 62.2-02 once
superseded by the new round-trip test) is disclosed, not hidden. The gate's own `OVERALL` exit was FAIL,
entirely attributable to the SAME live, pre-existing/environmental Maven-Central rate-limiting outage
(`kettle-gradle-plugin:test` only, HTTP 429) Phase 63's own gate and Phase 62.1's own gate independently
classified earlier in this same session — zero relation to any Phase 62.2 commit; one targeted, zero-network
`--offline` re-run was needed for six `kettle-compiler-plugin` classes the LATEST leg's own cancellation cut
off before their JUnit-XML write step, mirroring Phase 62.1's own precedent for this exact situation. A
frozen-boundary proof confirmed Phase 62.2's own production footprint is confined to exactly the files every
62.2-0N SUMMARY names (`Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, `Scala3Tree.kt`,
`RuntimeBackingSpec.kt`, `RuntimeBackingPass.kt`, new `DirectBoxBridgeRuntimeBacking.kt` — created as
`ResultDirectBridgeRuntimeBacking.kt`, renamed by the disclosed, user-requested, pure-rename follow-up
commit `100ce3f9` with zero behavior change and zero widening of the `kotlin.Result`-only scope gates —
`ModuleFacadeRuntimeBacking.kt`, plus test-only changes to `SuspendFixture.kt`/
`FutureContinuationOutcomesTest.scala`) — zero `kettle-runtime/src/main`/`kettle-consumer/src/main` touch
anywhere; `FutureContinuation.scala`/`Continuation.scala` byte-for-byte unchanged across the WHOLE
92-commit, 5-phase-wide measured range, confirmed three separate times (this phase's own core research
finding — the async resumeWith path was already correct). 92 commits in the measured range, 13 Phase 62.2's
own (including the plan-creation commit and the disclosed `100ce3f9` rename follow-up), 79 foreign from
Phases 62.1/63/65/66/67 disclosed by hash and per-file disaggregation, not reverted, not counted as Phase
62.2's own footprint. `REQUIREMENTS.md` (VALCLASS-05 `[x]`/Validated, traceability row, Coverage block,
footer), `ROADMAP.md` (top checklist, Phase 62.2 plan checkboxes, Progress row `4/4 | Complete`, narrative
correction — confirmed via `git diff` that only Phase 62.2's own checkbox/row lines changed), `STATE.md`
(this file), and `62.2-VALIDATION.md` (`wave_0_complete: true`, Per-Task Verification Map filled with real
rows, sign-off) were all hand-edited — zero `gsd-tools` state/roadmap/requirements-mutating subcommand
invoked. NEXT STEP: Phase 62.1/62.2/63 are now ALL closed; Phase 68 (Structured Concurrency & Cancellation)
is the genuinely next plannable phase per ROADMAP's own current checklist, depending on Phase 67's own
engineering (not its bookkeeping tick); Phase 65/66/67's own closing gates remain separately open, blocked
only on the same environmental Maven Central 429 gate condition, not this phase's concern.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 62.1 (Value-Class Operator/Member Bridging) CLOSED
2026-09-30: 4/4 plans (62.1-01..62.1-04), VALCLASS-07 Validated via `62.1-GATE-EVIDENCE.md`.** SC1-SC4 all
PASS, judged from targeted, real-JVM, both-legs test evidence (not the overall blanket-gate exit code,
mirroring Phase 63's own just-established precedent, not the stricter whole-gate-clean convention
COROUTINES-0X phases use). The requirement's own wording is widened at this tick (2026-09-30 user decision,
`62.1-CONTEXT.md`) to cover both shape 1 (a static-only value-class member with no real
instance-dispatchable twin at all, e.g. `Duration.plus`) and shape 2 (a real interface override whose own
instance form is name-mangled, e.g. `Duration.compareTo` — only `compareTo-LRDsOJo(J)I` exists). A new
root-direct `RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE` patches a real instance method onto the value
class's compiled root class: the emitter's two-scan resolution tries a non-static exact-descriptor twin
first (shape 2, `INVOKEVIRTUAL`, no `GETFIELD`), falling back to the static field-prepended twin (shape 1,
`GETFIELD` + `INVOKESTATIC`) only on zero non-static candidates. Real stdlib `kotlin.time.Duration`
arithmetic (`plus`/`minus`/`times`/`div`/`unaryMinus`) executes correctly on a real JVM via a derived stdlib
SLICE; raw-argument `compareTo` is proven via a RED/GREEN real-JVM pair. The new bridge composes cleanly
with Phase 62's own companion-`apply` construction on the same class pair. Zero golden-byte movement on
every pre-existing value-class fixture, both legs; the gate's own `OVERALL` exit was FAIL, entirely
attributable to the SAME environmental Maven-Central rate-limiting outage Phase 63's own gate independently
classified less than 30 minutes earlier. Two genuine production bugs found via this phase's own real-JVM
verification were fixed WITHIN this phase (`hostName` wiring, `@JvmName`-alias-exposure forwarder marker
inheritance); two still-open, disclosed pre-existing findings carried forward as tracked follow-up (the
whole-stdlib `unary_-` derivation crash, `MetadataClassExtractor.hasRealDispatchableTwin`'s name-only
matching). Full detail in `62.1-GATE-EVIDENCE.md`.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 63 (Unsigned Arithmetic Semantics) CLOSED 2026-09-30:
2/2 plans (63-01, 63-02), UNSIGNED-01 Validated via `63-GATE-EVIDENCE.md`.** SC1-SC3 all PASS, judged from
targeted, real-JVM, both-legs test evidence (not the overall blanket-gate exit code, per this plan's own
explicit verdict rule): `UnsignedArithmeticAcceptanceTest`'s boundary-value comparison (SC1),
division/remainder (SC2), and `+`/`-` regression (SC3) assertions are all green with zero failures/skips on
both Scala legs, read from real JUnit XML (including a targeted `--offline` re-verification of the `latest`
leg after a script-cancellation prevented its own JUnit-XML write). The gate's own `OVERALL` exit was FAIL,
entirely attributable to a live, independently-confirmed, pre-existing/environmental Maven-Central/
Gradle-Plugin-Portal rate-limiting outage (HTTP 429) confined to `kettle-gradle-plugin:test`'s own
nested-build integration tests — the SAME condition independently blocking Phases 62.1/62.2/65/66/67's own
closing gates today, zero relation to any Phase 63 commit. A frozen-boundary proof confirmed Phase 63's own
isolated diff (`3617ea28^..0983d5d9`) touches exactly the two test files 63-01 produced
(`UnsignedArithmeticAcceptanceTest.kt` new, `UnsignedPrimitiveAcceptanceTest.kt` KDoc-only) — zero
`kettle-mapper/src/main`/`kettle-tasty-emitter/src/main`/`kettle-runtime/src/main` change anywhere, matching
research's own zero-production-code-gap finding; 7 foreign, unrelated Phase 62.2 commits that landed in the
same measured `git log` range from a concurrently-executing sibling session are disclosed by hash, not
reverted, not counted as Phase 63's own footprint. `63-GATE-EVIDENCE.md` also explicitly discloses two
shape-2 sub-cases, neither folded into any SC verdict: Shape 2a (a Scala consumer's own native comparison of
two separately-obtained, direct-position-erased `UInt` values) is a permanent, structural, by-design
residual — genuinely broken (measured: the naive-signed-backwards answer), not fixable without reversing
`SANCTIONED_UNSIGNED_PRIMITIVES`' own erase exemption, and not required by ROADMAP's literal text; Shape 2b
(nullable-position `.compareTo` dispatch) is an already-working bonus capability, riding entirely on Phase
62's own class-derivation mechanism with zero new engineering — a new finding beyond research's own
predictions. `REQUIREMENTS.md` (UNSIGNED-01 `[x]`/Validated, traceability, Coverage block, footer),
`ROADMAP.md` (top checklist, Phase 63 plan checkboxes, Progress row `2/2 | Complete`, narrative correction),
`STATE.md` (this file), and `63-VALIDATION.md` (`status: complete`, `nyquist_compliant: true`,
`wave_0_complete: true`, sign-off) were all hand-edited — zero `gsd-tools` state/roadmap/
requirements-mutating subcommand invoked. NEXT STEP: Phase 62.1 (`62.1-04-PLAN.md`, CLOSING) or Phase 62.2
(`62.2-04-PLAN.md`, CLOSING) — both are genuinely next-open, each blocked only on the same environmental
Maven Central 429 gate condition as Phases 65/66/67, not on any Phase 63 concern; re-running any of those
gates once the rate limit clears is independent of this phase's own now-closed status.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 67 (Flow/FlowCollector Support) ENGINEERING COMPLETE
2026-09-30: all 3 plans done (67-01/67-02/67-03), SC1-SC3 all PASS on targeted both-legs offline runs;
blanket gate PENDING (environmental: Maven Central 429).** 67-03 (CLOSING) Task 1 (`9bede565`, docs): confirmed `COROUTINES-04`
still `[ ]`/Pending (not prematurely ticked by 67-01/67-02); frozen boundary (`BASE=7ea0362a^`) shows all 6
commits in range are Phase 67's own, footprint exactly the 9 predicted files; `kettle-runtime/`,
mapper/emitter/consumer `src/main`, and `kettle-testkit/` all empty-diff (the phase's one new dependency
EDGE — `kettle-coroutines-runtime`'s own `testImplementation(project(":kettle-testkit"))`, test-only —
disclosed explicitly as an ADDITION, never a modification to `kettle-testkit` itself); SC3 independently
re-verified (not just citing 67-02's own claim): zero `Subscription`/`Subscriber`/`Publisher`/`request(`
across all five facade files, zero `java.util.concurrent.Flow`/`org.reactivestreams` import collision,
`checkRuntimePurity` green. Targeted both-legs runs: 29/29 tests, zero failures/skips, both legs
(`FlowCollectorTest` 4, `FlowOperatorTest` 2, `FlowReifiedNegativeControlTest` 1, `ReverseBridgeTest` 8,
`SuspendChainTest` 6, `CoroutineTypesTest` 4, `DispatchersTest` 4). Task 2 (`0827d84f`, docs): both-legs
blanket gate attempted twice (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then the same with
`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline"`), both `PENDING (environmental: Maven Central 429` —
`kotlin-stdlib:2.3.21` (both attempts), plus `sbt:1.10.7`/`mill-dist:1.0.6` on the offline retry, all inside
`:kettle-gradle-plugin:test`'s own nested Gradle-TestKit/sbt/Mill/scala-cli subprocess builds which never
inherit the outer `--offline` flag — the SAME condition Phases 62.1/62.2/63/65/66 are independently blocked
on or have already recorded PENDING for. Zero of the failing builds touch any Phase 67 file; all 21
`dev.kettle.coroutines`/`dev.kettle.runtime` tests PASSED inside both gate attempts themselves, both legs,
zero flakes this time (unlike Phase 66's own gate). `67-GATE-EVIDENCE.md` written: SC1-SC3 PASS (pre-gate),
gate PENDING, mechanism summary, every residual named (`filter`/`map`/`transform` generalization first,
`FlowCollector`'s own unverified variance, the new `kettle-testkit` edge, the gate itself) — and names Phase
66's own `COROUTINES-03` as STILL Pending too, not silently assumed resolved. Both kept worktrees removed;
`git worktree list` restored to just the main worktree. Task 3 (this commit, docs): hand-edited bookkeeping
per branch B — `REQUIREMENTS.md` left UNCHANGED (`COROUTINES-04` stays `[ ]`/Pending); `ROADMAP.md`'s 67-03
line annotated engineering-complete/gate-pending, narrative updated, progress row correctly stays
`2/3 | In Progress | -`; this file and `67-VALIDATION.md` updated (`wave_0_complete: true`,
`status: gate-pending`). Also disclosed: a concurrent session was observed cosmetically reformatting
(scalafmt-style, zero semantic change) several `kettle-coroutines-runtime`/`kettle-mill-plugin`/`examples`
source files in the main working tree during this plan's own gate window — uncommitted, unstaged by this
plan, and unrelated to any of this plan's own measurements (which compare committed `HEAD` content or run
inside isolated ephemeral worktrees). NEXT STEP: re-run the blanket gate for Phase 67 once Maven Central's
rate limit clears (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then this plan's own Task 3
branch A); Phase 68 (Structured Concurrency & Cancellation) depends on Phase 67's own engineering, not its
bookkeeping tick, and can begin research/planning in parallel; Phase 62.1/62.2/63/65/66's own closing gates
remain separately open, not this phase's concern.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 67 (Flow/FlowCollector Support) IN PROGRESS: plan 67-02 complete
(2026-09-30) of 3 planned.** Built SC2 in full and confirmed SC3 structurally, test-first, on top of 67-01's
`ScalaFlowCollector`/`collectFlow`. Task 1 (RED, `5f8e050f`): `FlowOperatorTest.scala` (2 real-JVM cases:
`onEach` observing every emitted value before the downstream `collectFlow` consumer, and a reflection-forced
`filterIsInstance` reified throw) + `FlowReifiedNegativeControlTest.scala` (1 real-compiler case: a minimal
Scala snippet calling `FlowKt.filterIsInstance(flow)` must fail to compile) — confirmed failing to compile
with exactly 2 errors, both about `onEach` and `dev.kettle.testkit` not being found (the dependency didn't
exist on the classpath yet either), zero unrelated errors. Task 2 (GREEN, `7dce74af`): `FlowOperatorBlock[T, R]`
(a NEW value-threading `Function2` sibling to `ReverseSuspendBlock` — threads the emitted value to the
block instead of discarding it, unlike `ReverseSuspendBlock`'s ignorable `CoroutineScope` receiver) and
`Flow[T].onEach` (wraps the real, undereived `FlowKt.onEach`), plus `kettle-coroutines-runtime`'s own
`scalaOracle` Gradle configuration + `testImplementation` on `:kettle-testkit` (reusing its `ScalaOracle`
directly, zero duplication of its ~150 lines of `dotty.tools.dotc.Driver` reflection choreography). Four
real, newly-measured findings fixed within-task (all Rule 1 — Bug): (1) `FlowKt.onEach`'s second argument
needed an explicit wildcard-matching cast on the ARGUMENT
(`.asInstanceOf[kotlin.jvm.functions.Function2[? >: T, ? >: Continuation[? >: Unit], ?]]`), not the
plan-anticipated `.asInstanceOf[Flow[T]]` on the return — an extension method's own abstract type parameter
`T` doesn't unify against `FlowKt.onEach`'s Java wildcard-heavy generic signature the way the research
spike's concrete `Integer` leg did; (2) `ScalaOracle.compile(...)` is not callable from Scala — `ScalaOracle`
is a Kotlin `object` whose `compile` member is an ordinary (non-`@JvmStatic`) instance method, confirmed via
`javap` (an `INSTANCE` field + instance method, no static `compile` forwarder), so Kotlin's own
compiler-inserted `.INSTANCE` access must be written explicitly from Scala as
`ScalaOracle.INSTANCE.compile(...)`; (3) `ScalaCompileResult.success`/`.output` are not Scala-visible fields
— a plain (non-Kettle-derived) Kotlin data class's properties are only reachable via their real JVM getters
(`.getSuccess`/`.getOutput`), confirmed via `javap`; (4) `kettle.coroutines.testClasspath` sourced from the
TEST runtime classpath (as the plan specified) transitively drags `kettle-testkit`'s own `tasty-query`
dependency's `scala3-library 3.8.3` onto the classpath, colliding with `ScalaOracle`'s own isolated
`scala3-library_3:3.3.8` jar for the LTS leg — a real `dotc` crash (`package scala contains object and
package with same name: caps`), measured directly on the 3.3.8 leg only; fixed by sourcing that property
from the MAIN source set's runtime classpath instead (derived coroutines jar + `kotlinx-coroutines-core-jvm`
+ `kotlin-stdlib` only — everything the probed snippet's `Flow`/`FlowKt` references need, with no
`kettle-testkit` on that classpath at all). All 29 tests green both Scala legs (LTS 3.3.8, latest 3.9.0),
zero failures/skips: 2 new `FlowOperatorTest` + 1 new `FlowReifiedNegativeControlTest` + 4
`FlowCollectorTest` + 8 `ReverseBridgeTest` + 6 `SuspendChainTest` + 4 `CoroutineTypesTest` + 4
`DispatchersTest`. Zero Reactive-Streams-shaped vocabulary (`Subscription`/`Subscriber`/`Publisher`/
`request(`) in any of this phase's facade files, confirmed structurally. Frozen boundary confirmed empty
(`git diff --stat HEAD~1` against `kettle-runtime/`, `kettle-mapper/`, `kettle-tasty-emitter/`,
`kettle-consumer/`, 67-01's own `FlowCollector.scala`/`Flow.scala`, `.planning/REQUIREMENTS.md`).
`67-02-SUMMARY.md` written. Per this plan's own explicit instruction, `.planning/REQUIREMENTS.md` left
UNCHANGED (`COROUTINES-04` stays `[ ]`/Pending — only 67-03, the closing plan, ticks it after the gate).
`ROADMAP.md` hand-edited (67-02 ticked `[x]` COMPLETE, Phase 67 progress row updated). NEXT STEP:
`/gsd:execute-phase 67` (plan 67-03, CLOSING: frozen boundary, SC3 structural proof (already confirmed here,
re-verify at closing), both-legs blanket gate, `67-GATE-EVIDENCE.md`, hand-edited bookkeeping).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 67 (Flow/FlowCollector Support) IN PROGRESS: plan 67-01 complete
(2026-09-30) of 3 planned.** Built SC1 (the core FlowCollector mechanism) and closed 67-CONTEXT.md's own
Open Question 1 (a suspending `emit` body), test-first, transcribing `67-RESEARCH.md`'s own real-JVM-proved
design. Task 1 (RED, `7ea0362a`): `FlowCollectorTest.scala` (4 real-JVM cases: `FlowKt.flowOf(1,2,3)`
collected end-to-end in order, `FlowKt.emptyFlow()` completing with zero emissions, a suspending `emit` body
reusing Phase 66's `suspendThen` unmodified, and failure propagation through a suspending `emit` body) —
confirmed failing to compile with exactly 4 errors, all "Wrong number of parameters, expected: 2" at the 4
`.collect(...)` call sites (the real, undereived 2-arg `Flow.collect(FlowCollector, Continuation)` member),
not the plan's own anticipated "value collect is not a member of ..." wording — disclosed as a New Finding,
independently confirmed correct (zero unrelated `FlowKt`/`flowOf`/`emptyFlow`/`suspendThen`/`delay` errors).
Task 2 (GREEN, `8cdc6a20`): `ScalaFlowCollector[T]` (extends the real, undereived
`kotlinx.coroutines.flow.FlowCollector[T]` directly — no `Function2`/erased-invoke bridge needed, confirming
`FlowCollector.emit` is an ordinary suspend interface method, not a `launch`/`async`-shaped block parameter;
`emit` composes with Phase 66's own `suspendThen`, unmodified) and a new `Flow[T].collectFlow` extension
(drives the real, undereived `Flow.collect` call with an explicit `Continuation`, exactly like
`TestCoroutines.delay`'s own call into `DelayKt.delay`), plus `Flow[+T]`/`FlowCollector[-T]` type aliases in
`types.scala` (`@uncheckedVariance`, since both are undereived raw classfile interop with zero
declaration-site variance readable from the plain bytecode, unlike `Deferred[+T]`'s own derived-TASTY case).
One real, newly-measured finding fixed within-task (Rule 1, contradicting the plan's own stated assumption):
naming the consumption extension `collect` — identically to the REAL Kotlin interface member of that same
name — made it permanently unreachable by ordinary dot syntax, since Scala 3 resolves a dot-call against any
real member of the requested name FIRST and never falls back to extension search for that name, regardless
of whether the real member's arity fits the call (measured directly: `flow.collect(v => ...)` still failed
with the real member's own arity error even after the extension existed). Fixed by renaming the extension to
`collectFlow`, updating the already-committed test file's 4 call sites accordingly; disclosed as a general,
reusable finding for `67-02`'s own `Flow` operator naming choices. All 26 tests green both Scala legs (LTS
3.3.8, latest 3.9.0), zero failures/skips: 4 new `FlowCollectorTest` + 8 pre-existing `ReverseBridgeTest` + 6
`SuspendChainTest` + 4 `CoroutineTypesTest` + 4 `DispatchersTest`. Zero `deriveCoroutinesSlice`/
`build.gradle.kts` diff (confirmed via direct `git diff --stat` and both legs' green runs against the
pre-existing derived slice). Frozen boundary confirmed empty (`git diff --stat HEAD~2` against
`kettle-runtime/`, `kettle-mapper/`, `kettle-tasty-emitter/`, `kettle-consumer/`, `.planning/REQUIREMENTS.md`).
`67-01-SUMMARY.md` written. Per this plan's own explicit instruction, `.planning/REQUIREMENTS.md` left
UNCHANGED (`COROUTINES-04` stays `[ ]`/Pending — only 67-03, the closing plan, ticks it after the gate).
`ROADMAP.md` hand-edited (67-01 ticked `[x]` COMPLETE, Phase 67 progress row updated). NEXT STEP:
`/gsd:execute-phase 67` (plan 67-02, Flow operator support — a real non-`reified` Flow operator, Pattern 2
per `67-CONTEXT.md`'s own scoping note, proven callable end-to-end on a real JVM).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 66 (launch/async Reverse Bridge) IN PROGRESS: plan 66-01
complete (2026-09-30) of 3 planned.** Built the permanent reverse CPS bridge and `launch`/`async`
wrappers, test-first, transcribing `66-RESEARCH.md`'s own real-JVM-proved design (Patterns 1-4). Task 1
(RED, `08c63508`): `TestCoroutines.scala` (shared `freshScope`/`delay`/`awaitValue`/`awaitCompletion`
helpers, reused directly by 66-02) plus `ReverseBridgeTest.scala` (8 real-JVM cases: the erased
`Function2` invoke, single- and multi-step suspension via a hand-built intermediate continuation,
`launch`/`async` wrappers, `Deferred.await()` through the existing `Future.fromSuspend`, an explicit
`Dispatchers.Unconfined` context, and `CoroutineStart.LAZY`) — confirmed failing to compile with errors
naming only the not-yet-existing `ReverseSuspendBlock`/`launch`/`async` (plus direct cascades of those
same three missing symbols, not independent test bugs). Task 2 (GREEN, `e76fee4b`):
`ReverseSuspendBlock.scala` (stdlib-only `Function2` erased-invoke bridge — zero `kotlinx` import,
confirmed both by source grep and a real `javap -c -p` bytecode scan showing 0 `kotlinx` references) and
`Builders.scala` (`CoroutineScope.launch`/`.async` extensions calling the plain, derivation-free 4-arg
`BuildersKt` overloads directly with Scala-native `context`/`start` defaults — sidestepping
`DEFAULTBRIDGE-01`'s real, measured candidate-generation gap for this exact shape, per `66-CONTEXT.md`'s
own superseded-decision note; not fixed here, correctly out of scope). One real, newly-measured finding
fixed within-task (Rule 1, not anticipated by `66-RESEARCH.md`): Gradle's `Test` task defaults `-ea`,
auto-enabling kotlinx-coroutines' own debug agent, which renames the running thread to append
`@coroutine#N` for a coroutine body's duration — broke a same-thread-identity assertion under
`Dispatchers.Unconfined` even though the block never actually left the calling thread; fixed via
`systemProperty("kotlinx.coroutines.debug", "off")` added to `kettle-coroutines-runtime`'s own
`tasks.test` block (already one of this plan's own declared `files_modified`). All 16 tests (8 new + 4
pre-existing `CoroutineTypesTest` + 4 pre-existing `DispatchersTest`) green, zero failures/skips, both
Scala legs (LTS 3.3.8, latest 3.9.0). Main-compile wiring check confirmed `compileScala` already
transitively depended on `deriveCoroutinesSlice` via the derived-jar `FileCollection` on the main source
set's own classpath (65-02's own wiring) — no build-script dependency change needed for that half.
Frozen boundary confirmed empty (`git diff --stat HEAD~2` against `kettle-runtime/`, `kettle-mapper/`,
`kettle-tasty-emitter/`, `kettle-consumer/`, `.planning/REQUIREMENTS.md`). `66-01-SUMMARY.md` written,
self-check PASSED. Per this plan's own explicit instruction, `.planning/REQUIREMENTS.md` left UNCHANGED
(`COROUTINES-03` stays `[ ]`/Pending — only 66-03, the closing plan, ticks it after the gate).
`ROADMAP.md` hand-edited (66-01 ticked `[x]` COMPLETE, Phase 66 progress row 0/3 -> 1/3);
`total_plans`/`completed_plans` re-measured (51/48 -> 54/49: +3 total_plans for Phase 66's own 3
now-real PLAN.md files, +1 completed_plans for this plan's own SUMMARY.md landing on disk);
`total_phases`/`completed_phases` unchanged — Phase 66 was already counted among the 16 total phases,
and is not yet closed. NEXT STEP: `/gsd:execute-phase 66` (plan 66-02, multi-step `suspendThen`
chaining generalization, reusing this plan's own `TestCoroutines` helpers).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 65 (kettle-coroutines-runtime Module & Real Type Bindings)
ENGINEERING COMPLETE, GATE PENDING: plan 65-04 (CLOSING) complete (2026-09-30) of 4 planned.**
`65-GATE-EVIDENCE.md` records SC1-SC3 all PASS, judged from this closing plan's own Task 1 targeted
both-legs offline runs (MAIN Gradle home) — `kettle-runtime/` (including `checkRuntimePurity`) confirmed
byte-unchanged across the whole phase (SC1), `CoroutineTypesTest`/`DispatchersTest`/
`JvmStaticObjectMemberAcceptanceTest`/`JvmStaticObjectMemberMappingTest` all green zero failures/skips
both legs (SC2), zero `kotlinx-coroutines` on any of `kettle-runtime`'s four purity-guarded classpaths
(SC3). The full both-legs blanket gate itself was attempted twice (plain, then retried once with
`--offline` per this plan's own rule) and both attempts fail identically on `kettle-gradle-plugin:test`'s
own 51 nested sbt/Mill/scala-cli-build tests hitting Maven Central HTTP 429 — the SAME external condition
independently blocking Phases 62.1-04/62.2-04/63-02's own closing gates today; ZERO of those 51 failures
touch any Phase 65 file. Per this plan's own explicit STOP-retrying rule, NOT retried a third time — gate
verdict recorded `PENDING (environmental: Maven Central 429)`, never PASS, never silently FAIL. Per this
plan's own branch-B bookkeeping rule: `REQUIREMENTS.md` left UNCHANGED (`COROUTINES-02` stays `[ ]`/
Pending); `ROADMAP.md`'s 65-04 plan line stays unticked, annotated "ENGINEERING COMPLETE ... gate
PENDING"; Phase 65 is recorded as `ENGINEERING COMPLETE, gate pending (environmental)`, not `CLOSED`.
Three atomic commits (`234cce86` Task 1, `bf5afa5d` Task 2, plus this bookkeeping commit), all
hand-edited, no `gsd-tools` state/roadmap/requirements-mutating subcommand invoked. NEXT STEP: re-run
`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears, then this
plan's own Task 3 branch A to actually close Phase 65 and tick `COROUTINES-02`; Phase 66 (`launch`/
`async` Reverse Bridge) depends on Phase 65's own engineering (not its bookkeeping tick) and
research/planning can begin in parallel; Phases 62.1/62.2/63's own closing gates remain separately open,
not this phase's concern.

**Previously — v2.0 Deferred-to-v2 Closure — Phase 65 (kettle-coroutines-runtime Module & Real Type
Bindings) IN PROGRESS: plan 65-03 complete (2026-09-30) of 4 planned.** Proved SC2's `Dispatchers` half end-to-end,
now that 65-01's `@JvmStatic` mapper fix and 65-02's module both exist. Re-derived the
`kotlinx-coroutines-core-jvm` slice (`--rerun-tasks`) and confirmed zero `Dispatchers$.*` derivation
skips on the real jar (`skipped=1`, only the pre-existing `Job.invokeOnCompletion$default`, down from
`skipped=5` pre-65-01) -- no synthetic-fixture-vs-real-jar divergence. New `DispatchersTest.scala`
(4 real-JVM tests: `Default`/`IO`/`Unconfined` resolve via `toString`, `Main` resolves without
dispatching, `Default`/`IO` are stable singletons, and a runtime assertion the derivation report carries
zero `Dispatchers$.` + `skipped` lines) green 4/4 on both Scala legs. `javap -c -p` of the derived
`Dispatchers$` module confirms all four members forward via a bare `invokestatic ...
kotlinx/coroutines/Dispatchers.get<Name>` + `areturn`, never `getstatic ... INSTANCE`; `javap -p` of the
original class confirms the real ABI ground truth matches 65-RESEARCH.md exactly. No build-script change
needed (65-02's `tasks.test` already tracked the derivation report as an input). Module-wide
`:kettle-coroutines-runtime:check :kettle-runtime:check` green both legs (`CoroutineTypesTest` 4/4,
`DispatchersTest` 4/4, zero failures/skips). Two atomic commits (`fad252ec` Task 1, `92bd5a9b` Task 2),
`65-03-SUMMARY.md` written, self-check PASSED. No REQUIREMENTS.md change (COROUTINES-02 spans all four 65
plans; only 65-04 does that bookkeeping). The `CoroutineScope.coroutineContext`
`IncompatibleClassChangeError` finding 65-02 disclosed remains open, out of this plan's own scope, carried
forward for 65-04. NEXT STEP: `/gsd:execute-phase 65` (plan 65-04, CLOSING: frozen boundary, blanket gate
(429-aware), `65-GATE-EVIDENCE.md`, REQUIREMENTS.md bookkeeping for COROUTINES-02).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 65 plan 65-02 complete (2026-09-30) of 4 planned.**
Stood up the new `kettle-coroutines-runtime`
Gradle subproject exactly as `65-CONTEXT.md` locked it: a version-catalog pin
(`kotlinxCoroutinesCore = "1.8.0"`, resolved fully offline via an ordinary GAV declaration -- Open Question
3 from `65-RESEARCH.md` answered YES), a phase-owned `DeriveKettleSlice` task that shells out to
unmodified `dev.kettle.consumer.ConsumerMain` via `ExecOperations.javaexec` (never the `dev.kettle.derived`
Gradle-plugin substitution mechanism, which denylists `kotlinx-coroutines-`; never the whole jar, which a
measured `TastyAttributionPass` crash rules out) to derive a 7-entry `Job`/`Job$Key`/`Job$DefaultImpls`/
`CoroutineScope`/`Deferred`/`Deferred$DefaultImpls`/`Dispatchers` slice, and derived-jar-first classpath
prepending on both main and test source sets. `dev.kettle.coroutines.{Job, CoroutineScope, Deferred[+T]}`
type-alias facade compiles as written -- no variance downgrade needed, since the real
`kotlinx.coroutines.Deferred<out T>` is itself covariant and Scala 3 does not variance-check a transparent
alias against its RHS. Real scalac + real JVM proof, both Scala legs (LTS 3.3.8, latest 3.9.0): a real
`Job`'s lifecycle (`isActive`/`isCompleted`/`isCancelled`/`complete()` on a `CompletableJob`), a real
`Deferred[String]` keeping its type argument with no cast (`getCompleted(): String`), and derived-jar TASTY
presence for all four sliced types with a plain-jar negative control (`Job.tasty` absent). A second,
build-script-level negative control captured the RED scalac error for the typecheck boundary itself:
temporarily excluding the derived jar from test's `compileClasspath` reproduces
`value coroutineContext is not a member of dev.kettle.coroutines.CoroutineScope` (reverted before commit,
not committed). `:kettle-runtime:checkRuntimePurity` stays green and `kettle-runtime/`,
`kettle-consumer/src/main`, `kettle-tasty-emitter/src/main` are byte-unchanged across both commits. Found
(not fixed, per this plan's own explicit Task 2 step 3 scope boundary) a genuinely NEW gap:
`scope.coroutineContext` typechecks via the derived TASTY but throws
`java.lang.IncompatibleClassChangeError` ("Found interface kotlinx.coroutines.CoroutineScope, but class was
expected") at real JVM runtime, even though `javap -v` confirms the real derived `.class` file is genuinely
`ACC_INTERFACE` -- distinct from every research-disclosed shape (the `@JvmStatic` Dispatchers gap 65-01
fixed, `Job.invokeOnCompletion$default`, FIDELITY-01 overload collisions). Worked around per the plan's own
instruction: the runtime assertion was replaced with `assertNotNull(scope)` and the failing member kept
referenced in a never-invoked private method so its typecheck is still proven without executing the failing
call; disclosed in `65-02-SUMMARY.md`'s "New findings" for 65-04 to carry forward, not routed through the
standard deviation auto-fix rules. A concurrently-running Phase 65-01 agent held
`kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-compiler-plugin` in a mid-edit,
transiently-uncompilable state for most of this plan's own execution window (since `deriveCoroutinesSlice`
builds `:kettle-consumer`, and therefore the mapper, from the current tree) -- per this plan's own explicit
`<important_note>`, none of it was fixed; a background retry loop simply waited until 65-01 committed
(`5ba04a6b`), after which the build was stable and green on the very next attempt; re-deriving the slice
post-65-01 shows only 1 skip line (`Job.invokeOnCompletion$default`), down from 5 (the 4
`Dispatchers$.*` static-vs-instance skips are gone, confirming 65-01's fix). Two atomic commits (`7a8ac4c7`
Task 1, `21f085ef` Task 2), `65-02-SUMMARY.md` written, self-check PASSED. No REQUIREMENTS.md change
(COROUTINES-02 spans all four 65 plans; only 65-04 does that bookkeeping). NEXT STEP:
`/gsd:execute-phase 65` (plan 65-03, Dispatchers real-JVM proof, wave 2 -- its 65-01/65-02 dependency is
now met).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 65 plan 65-01 complete (2026-09-30) of 4 planned.**
Fixed the `@JvmStatic` object-member gap the
user locked in-phase (65-CONTEXT.md): a plain Kotlin `object`'s `@JvmStatic val` compiles to a bare
`public static final` getter with no instance twin (real javap ground truth on
`kotlinx.coroutines.Dispatchers.getDefault()`), but the mapper always set `jvmOwnerIsStatic = false` for
object values, so `ModuleFacadeRuntimeBacking` verified the host expecting an instance method, found a
static one, and skipped the forwarder (`NoSuchMethodError` at real JVM execution). New
`KPropertyDecl.jvmGetterIsStatic` (default `false`, every pre-existing construction site unchanged) is
populated on both front-ends -- the metadata path via a new ASM `hasStaticOnlyGetter` check on the owner
class file (mirroring the existing `hasRealDispatchableTwin` precedent), the IR path via
`kotlin.jvm.JvmStatic` annotation presence gated to a non-companion object -- and threaded into
`mapObjectDef`'s value mapping, so the emitter's pre-existing `hostIsStatic`/INVOKESTATIC branch fires
instead of skipping. Test-first per user preference: Task 1 (`59d8daa2`) committed RED (mapper unit test
failing to compile on the missing field; both-front-ends acceptance test failing with the exact
"expected ... to be an instance method, but it is static; skipped" message), Task 2 (`daa2ac80`) committed
GREEN, proven against real `scalac -Werror` + real JVM execution on both front-ends plus a direct bytecode
assertion (`INVOKESTATIC ... getAnswer`, never `GETSTATIC ... INSTANCE`). The companion-object
`@JvmStatic val` and plain non-static `val` regression controls stayed unchanged (both pass green). Full
`:kettle-compiler-plugin:test` suite green (zero failures, 11m45s); `:kettle-model:test`,
`:kettle-mapper:test`, `:kettle-metadata-frontend:check`, `:kettle-tasty-emitter:test`,
`:kettle-consumer:check` all green. Frozen boundary confirmed empty against
`kettle-tasty-emitter/src/main`, `kettle-consumer/src/main`, `kettle-runtime`. Residual, disclosed not
fixed per the locked scope: `@JvmStatic fun` on a plain object is untouched (ripples into
`$default`/receiver/suspend forwarder shapes measured out of this plan). See `65-01-SUMMARY.md`.
`.planning/REQUIREMENTS.md` intentionally NOT touched -- COROUTINES-02 is ticked only by the closing plan
65-04. This fix is a prerequisite for 65-03's real `Dispatchers` proof (`Dispatchers.Default`/`.IO`/`.Main`
are exactly this shape). Plan 65-02 (module standup) runs in parallel, file-disjoint. NEXT STEP:
`/gsd:execute-phase 65` (plan 65-03, once 65-02 also lands, or whichever wave-order the orchestrator
selects next).

**Previously — v2.0 Deferred-to-v2 Closure — Phase 62.1 (Value-Class Operator/Member Bridging) IN PROGRESS:
plan 62.1-03 complete (2026-09-30) of 4 planned.** Real-JVM acceptance proof lands for VALCLASS-07's widened
scope, both bridge shapes, both front-end paths: SC2 (IR plugin path) proves a hand-built value class
constructed via its companion `apply` dispatches through five patched instance bridges on a real JVM; SC1 +
SC4 (metadata path) derive a real `kotlin.time.Duration`+`Companion` slice from the project's own pinned
stdlib jar through the production `DerivedJarAssembler`, proving real arithmetic executes correctly and a
raw-argument `compareTo` RED/GREEN pair (`NoSuchMethodError` against the original class, correct value
against the patched one) -- both Scala legs; SC3 confirmed as a real regression check
(`ValueClassAcceptanceTest`/`ValueClassIrProbeTest` green, zero source edits). Found and fixed a real
production bug this real-stdlib proof exposed: `buildValueClassMemberBridge` was passing the metadata
front-end's already-mangled `jvmMethodName` straight through as `hostName`, defeating
`ValueClassMemberBridgeRuntimeBacking`'s own hash-suffix-discovering scan and silently failing every real
Duration bridge (invisible on the IR-plugin path, where `jvmMethodName` is never populated pre-lowering) --
fixed to always use the plain unmangled name, plus a related fix excluding value-class-member-bridge-marked
defs from the pre-existing `@JvmName`-alias forwarder. See `62.1-03-SUMMARY.md`. VALCLASS-07 stays
`[ ]`/Pending (spans all four 62.1 plans; only 62.1-04 does that bookkeeping). NEXT STEP:
`/gsd:execute-phase 62.1` (plan 62.1-04, CLOSING).

**Previously — v2.0 Deferred-to-v2 Closure, Phase 62.1 plan 62.1-02 complete 2026-09-30:** Emitter-side half
of the widened VALCLASS-07 scope shipped: new `RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE` patches a real
instance method directly onto a value class's compiled root class for every member 62.1-01's
`valueClassMemberBridge` marked, composing alongside an unchanged `VALUE_CLASS` spec.
`ValueClassMemberBridgeRuntimeBacking` resolves each entry with a two-scan real-bytecode search verified
against kotlinc's own compiled class -- a non-static exact-descriptor scan FIRST (shape 2, `INVOKEVIRTUAL`,
e.g. Duration's real `compareTo-LRDsOJo(J)I`), falling back only on zero candidates to a static
field-prepended-descriptor scan (shape 1, `GETFIELD`+`INVOKESTATIC`, e.g. Duration's real
`plus-LRDsOJo(JJ)J`) -- every unresolvable/ambiguous shape degrades to a located skip, never a crash. New
shared `ClassMemberTable` backs both scans; `RuntimeBackingPass` is fully wired. See `62.1-02-SUMMARY.md`.
NEXT STEP was `/gsd:execute-phase 62.1` (plan 62.1-03).

**Previously — v2.0 Deferred-to-v2 Closure, Phase 62.1 plan 62.1-01 complete 2026-09-30:** Mapper-side half
of the widened VALCLASS-07 scope shipped: `Scala3DefDef.valueClassMemberBridge` marks both shape 1
(static-only, e.g. `Duration.plus`) and shape 2 (name-mangled dispatchable, e.g. `Duration.compareTo`)
value-class members with `valueClassMemberBridge = ownerIsValueClass && (!hasDispatchableTwin ||
realHostNameMangled)`; six residual shapes the emitter bridge cannot soundly cover stay refused per-member
with a shape-specific `VALCLASS-07` diagnostic (both shapes); the operator-alias guard excludes a marked
bridge member of either shape. See `62.1-01-SUMMARY.md`. NEXT STEP was `/gsd:execute-phase 62.1` (plan
62.1-02, emitter-side runtime backing).

**Previously — v2.0 Deferred-to-v2 Closure, Phase 62 CLOSED 2026-09-29:** Phase 62 CLOSED (7/7 plans,
VALCLASS-03 Validated, VALCLASS-04 Validated, VALCLASS-05 re-scoped to newly-inserted Phase 62.2, new
requirement VALCLASS-07 minted for newly-inserted Phase 62.1), Phase 62.1 (Value-Class Operator/Member
Bridging) or Phase 63 (Unsigned Arithmetic Semantics) was next (2026-09-29) — no hard ordering dependency
between them. NEXT STEP was `/gsd:plan-phase 62.1` or `/gsd:plan-phase 63`.

**Previously — v2.0 Deferred-to-v2 Closure, Phase 61 CLOSED 2026-09-29:** Phase 61 CLOSED (7/7 plans,
INNER-02 Validated, VALCLASS-06 Validated, A10 FIXED as new requirement VALCLASS-08), Phase 62
(Value-Class Deep-Cut) was next (2026-09-29). NEXT STEP was `/gsd:plan-phase 62`.

**Also closed in parallel — Phase 64 (Coroutines Ground-Truth Spike) CLOSED 2026-09-29, out of numeric
order (1/1 plan): COROUTINES-01 ground-truth spike Recorded, GO verdict for the thin-facade-over-the-real-Job-tree
architecture carried forward via `64-GATE-EVIDENCE.md`, for Phase 65+ to consume once Phase
62.1/62.2/63 close. This does NOT change the project's primary sequential next step above.**

**Stopped at:** Completed 114-02-PLAN.md
both legs), `62-GATE-EVIDENCE.md` written, REQUIREMENTS/ROADMAP/STATE bookkeeping done by hand, Phase
62.1/62.2 inserted into ROADMAP.md. **Resume file:** None

**Previously — v2.0 Deferred-to-v2 Closure, Phase 60 CLOSED 2026-09-29:** Phase 60 CLOSED (4/4 plans,
BOUNDS-02 class-level half closed), Phase 61 (Inner-Class-of-Generic-Outer & Value-Class-in-Generic-
Position) was next (2026-09-29). NEXT STEP was `/gsd:plan-phase 61`.

**Previously — v2.0 Deferred-to-v2 Closure, Phase 59 CLOSED 2026-09-28:** Phase 59 CLOSED (5/5 plans,
BOUNDS-01 Validated), Phase 60 (F-Bounded Class-Level Type Parameter Pickler Fix) was next (2026-09-28).
NEXT STEP was `/gsd:plan-phase 60`.

**Previously — v2.0 Deferred-to-v2 Closure, Phase 58 CLOSED 2026-09-28:** Phase 58 CLOSED (7/7 plans,
DEFARG-04/EXTRACT-07/FIDELITY-15/DOCTOR-01 Validated, SC1-SC4 PASS), Phase 59 (Bounds & Intersection-Type
Erasure Fix) was next (2026-09-28). NEXT STEP was `/gsd:plan-phase 59`.

**Previously — v2.0 Deferred-to-v2 Closure, Phase 57 CLOSED 2026-09-28:** Phase 57 CLOSED (4/4 plans,
METALS-01/DELIVER-02/SCALACLI-02 Validated, SC1-SC4 PASS), Phase 58 (Contained Mapper & Consumer-Path
Fixes) was next (2026-09-28). NEXT STEP was `/gsd:plan-phase 58`.

**Previously — v2.0 Deferred-to-v2 Closure, Phase 56 CLOSED 2026-09-28:** Phase 56 CLOSED (2/2 plans,
RUNTIME-01 + ERASURE-01 Validated, SC1-SC3 PASS), Phase 57 (Ergonomics Ground-Truth Spikes & Verdicts) was
next (2026-09-28). NEXT STEP was `/gsd:plan-phase 57`.

**Previously — v2.0 Deferred-to-v2 Closure, ROADMAP CREATED 2026-09-27:** 22 v1 requirements defined
(RUNTIME-01/ERASURE-01, BOUNDS-01/02, VALCLASS-03/04/05/06, UNSIGNED-01, DEFARG-04, EXTRACT-07,
FIDELITY-15, INNER-02, METALS-01, DOCTOR-01, DELIVER-02, SCALACLI-02, COROUTINES-02/03/04/05/06), mapped
1:1 across 14 phases (56-69, zero orphaned requirements) — see `.planning/ROADMAP.md`'s Phase Details.
Phase: Not started (Phase 56 was next at that point). NEXT STEP was `/gsd:plan-phase 56`.

**Previously — v2.0 Deferred-to-v2 Closure, requirements defined 2026-09-27, roadmap not yet drafted:**
Scope confirmed with the user: the full "Deferred to v2" backlog (14 items across 5 themes: coroutines &
tooling ergonomics, generics & bounds, value-class & numeric semantics, mapper/consumer-path residuals,
v1.7-audit tech debt), including `COROUTINES-01` despite it being materially larger than every other item.

**Previously — no active milestone, v1.7 Suspend Function Support MILESTONE COMPLETE 2026-09-25, fully
archived:**

Audit (`v1.7-MILESTONE-AUDIT.md`, status `tech_debt`, no critical blockers) found 8/8 requirements Validated
across three independent sources, 7/7 phases independently verified (including a verification gap this
audit found and closed for Phase 53), 8/8 checked cross-phase mechanisms wired correctly, zero broken flows.
Archived entirely by hand (no `gsd-tools` milestone/state/roadmap-mutating subcommand): `.planning/ROADMAP.md`
kept as the live roadmap with v1.7's phase-detail section collapsed to a one-line SHIPPED summary pointing
to `.planning/milestones/v1.7-ROADMAP.md`; `.planning/REQUIREMENTS.md` archived to
`.planning/milestones/v1.7-REQUIREMENTS.md` then deleted (fresh file awaits the next milestone); phase
directories 49-55 moved to `.planning/milestones/v1.7-phases/`; `.planning/MILESTONES.md` and `.planning/
PROJECT.md` both given a full entry/evolution review. See `.planning/milestones/v1.7-MILESTONE-AUDIT.md`
for the full audit report and this session's earlier Phase 55 closing narrative (below, prefixed
"Previously") for the milestone's own technical content.

**Previously — v1.7 Suspend Function Support, Phase 55 CLOSED (2/2 plans, SUSPEND-08 Validated, SC1-SC4 all
PASS); all seven v1.7 phases closed, 8/8 requirements Validated (2026-09-25):**
55-01 built a purpose-built, honestly-labeled toy warehouse-ledger Kotlin fixture (`kettle.sample.warehouse`:
`LoadingDock`, `binLabel`, `StockLedger`), stdlib `kotlin.coroutines.suspendCoroutine`-only, compiled through
the real kotlinc -> Kettle plugin -> `TastyAttributionPass` -> real `-Werror` scalac -> real JVM pipeline,
proving derivation cleanliness and consumption on both Scala 3 matrix legs, the did-not-suspend fast path, a
genuine cross-thread `suspendCoroutine` suspend/resume, and a cross-thread `resumeWith(Result.failure(...))`
surfacing as a failed `Future` through the real derived facade. This closing plan (55-02) ran
`scripts/blanket-gate.sh` for real for the first time this milestone: both legs completed a full, uncancelled
`./gradlew check` (lts 3.3.8, latest 3.9.0), `SuspendMilestoneAcceptanceTest` 5/5 green on both legs every
run. The gate's only suspend-pipeline failure was the one already-disclosed, pre-existing `kettle-runtime`
`FutureContinuation` Unit-boxing finding; a separate, out-of-pipeline `kettle-gradle-plugin` network-outage
flake was also measured and fully disclosed in `55-GATE-EVIDENCE.md`, judged non-blocking since it never
touches suspend-function code. SUSPEND-08 is now Validated (8/8 total requirements). One carried-forward open
item for the milestone audit: the pre-existing `kettle-runtime` `FutureContinuation` Unit-boxing gap
(`53-GATE-EVIDENCE.md`), still open, out of this proof-only phase's scope.
NEXT STEP: `/gsd:audit-milestone` (v1.7 Suspend Function Support).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 54 CLOSED (3/3
plans, SUSPEND-05 Validated, SC1-SC2 both PASS), Phase 55 (Milestone Acceptance — Real End-to-End Proof,
SUSPEND-08) is next (2026-09-24).
kotlinc rejects a suspend/non-suspend pair sharing identical own params (`Conflicting overloads`, a real
diagnostic 54-02 measured verbatim), so every legal pair this phase's fixtures exercise differs in its own
declared params — correcting `54-RESEARCH.md`'s "matching ordinary parameter lists" framing of the natural
case. 54-01's Wave 0 pinned `JvmErasure.overloadKey`'s isSuspend-blindness as a named regression (the
erasure-colliding `tally(List<String>)`/`suspend tally(List<Int>)` pair shares one key but both members
survive, since `resolveDefaultOverloadCollisions` never drops a real member on a key collision) and proved,
via `AstDecoder` over Kettle's own emitted TASTY, that every pair name carries exactly two DEFDEF nodes with
diverging GIVEN/ORtype shape and distinct scalac-accepted host descriptors. 54-02 proved the same on the real
pipeline: the new `TastyInspector.signedNamesOf` (additive, +7 lines — the ONLY `src/main` change in the
whole phase) found exactly two distinct signed names per pair on the real kotlinc-derived facade for every
shape (top-level `load`/`tally`/`fetch`, class member `Svc.get`/`Svc.describe`, interface member `Api.ping`),
and real JVM execution returned each overload's own correct result on both CPS outcomes. The flagged
Continuation-param `edge` edge case (a non-suspend sibling sharing its suspend twin's parameter descriptor,
differing only in return type) measured Outcome A on both the pickler level and the real pipeline: zero
Kettle warnings, zero runtime-backing skips, two distinct real signed names, real JVM execution of both
members. The closing gate (six modules, `--rerun-tasks`) produced exactly one failure — a pre-existing,
already-disclosed-by-`53-GATE-EVIDENCE.md`, out-of-scope `kettle-runtime` `FutureContinuation` Unit-boxing
finding reproduced by Phase 53's own test class, not any Phase 54-authored test: 139/271/534/518/244/37
tests, 0 failures/errors across five modules, that one disclosed finding in `kettle-compiler-plugin`, 1
pre-existing env-gated skip in `kettle-testkit`. `54-GATE-EVIDENCE.md` records both SC verdicts with real,
quoted evidence, the Wave 0 ground truth, the edge-case outcome, and a frozen-boundary scope proof
(`src/main` changes confined to the one additive `TastyInspector.kt` file).
SUSPEND-05 is now Validated (7/8 total requirements).
NEXT STEP: `/gsd:plan-phase 55` (Milestone Acceptance — Real End-to-End Proof, SUSPEND-08).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 53 CLOSED (3/3
plans, SUSPEND-04 Validated, SC1-SC4 all PASS), Phase 54 (Overloaded Suspend/Non-Suspend Pairs, SUSPEND-05)
is next (2026-09-24).
Phase 53 (Suspend Class/Interface Members) widened its own scope during `/gsd:discuss-phase 53` to cover
interface default methods (SC3) and open/override virtual dispatch (SC4) alongside the original concrete
class member (SC1) and abstract interface DAO/service member (SC2). 53-01's Wave 0 measured kotlinc's real
descriptors/access-flags for every shape and confirmed every Scala call site Kettle's TASTY produces resolves
on kotlinc's real class hierarchy — CONFIRMING RESEARCH.md's "pure verification, zero new bytecode" premise
— then closed the reserved `RuntimeBackingKind.SUSPEND_FORWARD` hook with a verify-only spec + pass branch,
test-first (one correction along the way: `Greeting$DefaultImpls` IS emitted by the pinned toolchain, harmless
since every call site resolves against the real default method directly). 53-02 proved all four SC shapes by
real JVM execution on both CPS outcomes: SC1 (`Counter`, 4/4 PASS), SC2 (`UserDao`/`Store<T>`, 4/5 PASS, one
real, located, non-blocking finding — a Unit-returning suspend member resumes with `kotlin.Unit` not Scala's
`()`, a `kettle-runtime` adapter-layer gap out of this phase's scope, never weakened), SC3 (`Greeting`
default method, 5/5 PASS, unoverridden and overridden), SC4 (`Repo`/`CachedRepo` open/override, 4/4 PASS —
the first proof anywhere in the repo that an overridden method dispatches to the subclass through a
Kettle-derived facade). 53-03 (this closing plan) measured the one compounding edge planning flagged — a
class/interface suspend member taking/returning a `@JvmInline` value class — against its non-suspend twin,
resolved as Outcome A: the existing 51-02 `SUSPEND_VALUE_CLASS_COMPOUNDING` refusal already covers
class/interface members with ZERO `src/main` change, since `mapClassDef` routes every member through the
same `KFunctionDecl.map` call site a top-level/extension function uses. The closing gate (six modules) ran
genuinely clean on its second attempt (the first hit a disclosed, transient, unrelated `kettle-runtime`
classpath race from a concurrent out-of-scope edit session): 139/266/530/506/244/37 tests, 0 failures/errors
across five modules, exactly the one already-disclosed SC2 Unit-return finding in `kettle-compiler-plugin`.
`53-GATE-EVIDENCE.md` records all four SC verdicts with real, quoted evidence (SC2 PASS carries the disclosed
limitation, argued explicitly, not dropped), the Wave 0 ground truth, the value-class outcome, and a
frozen-boundary scope proof (`src/main` changes confined to `RuntimeBackingSpec.kt`/`RuntimeBackingPass.kt`).
SUSPEND-04 is now Validated (6/8 total requirements).
NEXT STEP: `/gsd:plan-phase 54` (Overloaded Suspend/Non-Suspend Pairs, SUSPEND-05).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 52 CLOSED (both
plans, SUSPEND-03 Validated, SC1+SC2 both PASS), Phase 53 (Suspend Class/Interface Members, SUSPEND-04) is
next (2026-09-24).
Phase 51 delivered the base ABI mapping: a derived suspend facade gets a trailing `using
kotlin.coroutines.Continuation[T]` clause and a `T | CoroutineSuspended` return type, erasing
unconditionally to `Object` (real, measured, not assumed). Two named refusals shipped:
`SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING` and `SUSPEND_VALUE_CLASS_COMPOUNDING` (the latter's real cause —
`SuspendRuntimeBacking.verify`'s exact-name host lookup can't resolve kotlinc's value-class-mangled
method name — was measured, not guessed). `51-GATE-EVIDENCE.md`/`51-VERIFICATION.md` both green.
After closing, `kettle-runtime`'s `FutureContinuation.callSuspend` was reopened by explicit user
instruction and changed from a plain function parameter to a Scala 3 context function
(`Continuation[T] ?=> T | CoroutineSuspended`), verified safe for existing Kotlin callers via a real
scratch compile+run before touching the already-shipped module (context functions erase to the same
`scala.Function1` shape as plain functions). `SuspendAbiConstructionAcceptanceTest.kt`'s four call sites
were simplified to `callSuspend(f())` (dropping manual `using` threading and, once confirmed safe via a
second scratch test, explicit `[T]` type arguments too — inference works in every real fixture). Also
this window: `classOf<T>()`/`primitiveClassOf<T>()` reified test helpers added to `kettle-runtime` and
`kettle-compiler-plugin` test support, replacing `::class.java`/`javaPrimitiveType!!` call sites
repo-wide, per explicit user direction (readability, not deduplication — user's own stated rationale).
`52-CONTEXT.md` found zero founder-level gray areas: the phase composes two already-independent,
already-proven mechanisms (extension-receiver-as-leading-param from EXT-01/02, and Phase 51's trailing
`using Continuation` clause) with no new design surface; `VarargOverloadDisambiguationSuspendTest.kt`
already proves the exact composed descriptor shape at unit level.
Phase 52 then executed both its plans: 52-01 proved SC1 (receiver-leading, `Continuation`-trailing, matching
kotlinc's real compiled descriptor) and SC2 (real JVM execution on both the did-not-suspend and
did-suspend-and-resumed paths) with zero `src/main` changes. 52-02 (this closing plan) measured the one
receiver-side compounding edge planning flagged — a `@JvmInline` value class as an extension function's
RECEIVER — against its non-suspend twin, and resolved it as outcome C: both twins refused identically by the
pre-existing, already-named FUTURE-05 value-class-receiver gap, not a SUSPEND-03-specific one, so no
`src/main` change was needed here either. `52-GATE-EVIDENCE.md` records both SC verdicts PASS. SUSPEND-03 is
now Validated (5/8 total requirements).
NEXT STEP: `/gsd:plan-phase 53` (Suspend Class/Interface Members, SUSPEND-04).

*Previously (2026-09-24, superseded by the above):* v1.7 Suspend Function Support — Phase 50 CLOSED (all 4 plans, SUSPEND-06/07 Validated, independently
re-verified 4/4), Phase 51 (Suspend ABI Construction — Base Mapping, SUSPEND-02) context gathered
(2026-09-24). v1.7 Suspend Function Support — Phase 50 (kettle-runtime,
SUSPEND-06/07), plan 50-03 executed. Phase 49 (SUSPEND-01) is CLOSED (see YAML `status`/`stopped_at` above). Phase 50 has 4 plans
(50-01..50-04) planned and committed. Plan 50-01 (Wave 0 build spike) is executed: `:kettle-runtime` module
stands up with Gradle's built-in scala plugin co-applied with kotlin.jvm, both Scala legs (LTS 3.3.8 /
latest 3.9.0) pass under the persisted configuration cache, and a `checkRuntimePurity` guard (proven on two
real, reverted violations) is wired into `:kettle-runtime:check`. Evidence in
`.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-01-build-spike.txt` and
`50-01-SUMMARY.md`. Plan 50-02 (real `Continuation`/`CoroutineSuspended` bindings) is executed, test-first:
`Continuation[T]` is a pure type alias of `kotlin.coroutines.Continuation[T]` (no reimplemented class), and
`CoroutineSuspended` is an opaque type whose singleton is reached via
`MethodHandles.publicLookup().findStatic(classOf[IntrinsicsKt], "getCOROUTINE_SUSPENDED", ...)` — the direct
call form was re-measured in this plan's own execution and confirmed NOT to compile, matching
49-VERDICT.md SC2's finding — with `unapply` compiling to `if_acmpne` (reference identity, not `equals`).
`CoroutineSuspendedIdentityTest` is 5/5 green on both Scala legs. Real compiled Kotlin suspend fixtures
(`syncSuccess`/`syncThrow`/`asyncSuccess`/`asyncFailure`/`resumesTwice`) and test support
(`SuspendFixture`/`ScalaSentinel`/`DiscardingContinuation`) exist in `kettle-runtime`'s test sources. Evidence
in `.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-02-sentinel-binding.txt`
and `50-02-SUMMARY.md`. One auto-fixed test bug along the way (Rule 1): the plan's own Task 1 test asserted
`assertSame` on independently-boxed `Integer`s, which is not a valid identity check — switched to
`assertEquals`. Plan 50-03 (`FutureContinuation`, the `scala.concurrent.Future` CPS adapter) is now also
executed, test-first: `FutureContinuation[T]` genuinely `implements kotlin.coroutines.Continuation<T>`
(javap-confirmed) and drives a `Promise[T]` to completion via `callSuspend`, resolving every real CPS
outcome against the 50-02 fixtures — synchronous success/throw and suspend-then-resume success/failure from
a background thread — each with its own dedicated test (`FutureContinuationOutcomesTest`, 5/5, ROADMAP SC3).
The locked log-and-drop double-resumeWith policy (first outcome wins; a later one is logged via
`java.util.logging` at WARNING and dropped, never thrown) is exercised by five deliberate tests including
the real compiled `resumesTwice` fixture (`DoubleResumeWithTest`, 5/5, ROADMAP SC4). Both test classes pass
on both Scala legs; module total 15/15 on `./gradlew :kettle-runtime:check` (purity guard stays green).
Evidence in
`.planning/phases/50-kettle-runtime-real-type-bindings-future-adapter/evidence/50-03-future-adapter.txt` and
`50-03-SUMMARY.md`. One auto-fixed test bug along the way (Rule 1): the plan's own prescribed
`assertDoesNotThrow` wrapper around a `Future`-returning lambda did not compile (JUnit's
`Executable`/`ThrowingSupplier<T>` overloads are ambiguous there) — removed, since a throwing `callSuspend`
already fails the test on its own. Also encountered and worked around: `CoroutineSuspended.scala` (out of
this plan's scope) was observed being actively edited by a concurrent, unrelated IntelliJ Scala-compile
session mid-execution, transiently breaking the module compile twice; handled by waiting for it to stabilize
back to its committed content rather than reverting or fighting the concurrent edit — never staged or
committed by this plan. SUSPEND-06/SUSPEND-07 both stay deliberately Pending in REQUIREMENTS.md (this plan's
own `important_context` instructs skipping that bookkeeping; only 50-04's closing step ticks them). Per this
plan's own instructions, no `gsd-tools` state/roadmap/requirements-mutating subcommand was invoked; this
note is the only planning-doc hand-edit made after 50-03 (ROADMAP.md and REQUIREMENTS.md are untouched by
design — see 50-03's own `important_context`, which defers both to plan 50-04's closing bookkeeping step).
NEXT STEP: continue Phase 50 execution with plan 50-04 (closing bookkeeping: ticks SUSPEND-06/SUSPEND-07).

Everything below this point (including the stale "Phase 49 of 55 — Not started" block immediately following)
is v1.6-and-earlier / pre-50-01 history, retained for continuity and NOT corrected here — see the YAML
`status`/`stopped_at` fields above and this note for the current, accurate position.

Phase: 49 of 55 (Ground-Truth Spike & Suspend Detection) — Not started
Plan: 0 of TBD in current phase
Status: Ready to plan
Last activity: 2026-09-23 — ROADMAP.md/REQUIREMENTS.md/STATE.md written for v1.7 (7 phases, 8/8
  requirements mapped)

Progress: [░░░░░░░░░░] 0%

Phase: 47 of 48 (JUnit5 Parallel Wall-Clock Gap Closure — SPEED-04) — CLOSED 2026-09-22, 3/3 plans
  complete. v1.6 now has six phases closed (42, 43, 44, 45, 46, 47 — 21/21 executed plans) and one open
  (48, 4 plans planned, 0 executed); 10/11 requirements Validated. Plan 47-03 (CLOSING) proved the frozen
  boundary from git rather than asserting it, with every number attribution-filtered to Phase 47's own
  commits so a concurrently-executing Phase 48 could not false-fail it (`SCOPE-FOREIGN-COMMITS: 2`,
  disclosed by sha and subject): `SCOPE-NON-PLANNING-FILES-CHANGED: 0`, `SCOPE-BUILD-FILES-CHANGED: 0`,
  `SCOPE-GRADLE-PLUGIN-DIFF-LINES: 0`, `SCOPE-BOUNDARY-VIOLATIONS: 0`, and SC4's exclusion line proved on
  its TEXT at the line number `grep -n` really returned (`SC4-LINE-NUMBER: 301`, `SC4-LINE-INTACT: yes`).
  It then ran the three target modules green on the auto-detected toolchain with `JAVA_HOME` unset
  (45 classes / 481 tests / 0 failures / 0 errors, `GATE-CONFIG-CACHE-USED: no`), so the phase's conclusion
  does not leave an unconfigured developer with an unverified suite.
  The phase's real outcome in one line: Phase 45's blocking `PARALLEL-SPEEDUP-RATIO: 0.95` was never a
  property of the JUnit5 configuration alone — it required the JVM's architecture COMBINED WITH Gradle's
  own project-level parallelism contending for the same cores. The same byte-identical configuration
  measures `CONTROL-ISOLATED-SPEEDUP-RATIO: 0.939` on the auto-detected x86_64-under-Rosetta JDK and
  `NATIVE-ISOLATED-SPEEDUP-RATIO: 1.143` on a native aarch64 JDK 21 with `--no-parallel` (`ARCH-RATIO-FLIPS:
  yes`, `SAME-CONFIG-BOTH-LEGS: yes`, N=9 per leg, `ZERO-SAMPLE-OVERLAP: yes`, both validity guards held) —
  but under this repo's own default `org.gradle.parallel=true`, the JDK swap alone only reaches
  `P45-COMPARABLE-SPEEDUP-RATIO: 0.964`, still a slowdown. With
  `REPEAT-GREEN-RUNS: 5` / `REPEAT-NEW-FLAKES: 0` at Phase 45's own flake bar. `47-GATE-EVIDENCE.md` renders
  SC1 PASS, SC2 PASS, SC3 N/A (its "no genuine reduction" precondition did not occur) and SC4 PASS.
  The lever is the test JVM's `os.arch`/JDK selection, so the phase changed no repo file at all;
  `gradle/gradle-daemon-jvm.properties` was rejected on the record and not created. The win is recorded at
  its real size and with its limits: `CEILING-REALISED-SAVING-SECONDS: 0.198`,
  `CEILING-FIXED-COST-FRACTION: 0.658`, `CEILING-AMDAHL-MAX-RATIO: 1.356`, and absorbed entirely under this
  repo's default `org.gradle.parallel=true` (`P45-COMPARABLE-SPEEDUP-RATIO: 0.964`,
  `GRADLE-OVERLAP-START-SPREAD-MS: 52` — Gradle's project-level parallelism and JUnit5's class-level
  parallelism compete for the same 10 cores rather than stacking). Measured on one development host; not
  measured on CI. SPEED-04 ticked `[x]`/Validated with those limits carried in the requirement note itself;
  `[x]` count 9 -> 10. SPEED-05 untouched in every file.
  NEXT STEP: Phase 48 (Configuration-Cache Full-Gate Fix, SPEED-05) — v1.6's last open phase, 4 plans
  planned and 0 executed, owning the milestone's one remaining Pending requirement
  (`GATE-CC-OPTIN-MODE: flag-only` after a repo-wide opt-in was proved to break `./gradlew check` on every
  fresh checkout, and `:kettle-gradle-plugin:test` still cannot be stored in the cache). The v1.6
  milestone-close lifecycle (audit -> complete -> cleanup) cannot run until it closes, and this plan
  deliberately does not declare the milestone shipped.
  Phase 46 (dotc Context-Reuse Canary Spike — High-Risk, Canary-Gated) — CLOSED 2026-09-22, 3/3 plans
  complete. **(Superseded: this was believed to be v1.6's last phase at the time; the milestone audit then
  added Phases 47 and 48.)** All five phases (42, 43, 44, 45, 46) are closed, 18/18 plans
  executed, 9/11 requirements Validated. Plan 46-03 (CLOSING) proved the scope claim from git rather than
  asserting it (`SCOPE-SCALAORACLE-DIFF-LINES: 0` — `ScalaOracle.kt` byte-unchanged;
  `SCOPE-MAIN-SRC-FILES-CHANGED: 0`; `SCOPE-TEST-SRC-FILES-CHANGED: 2`;
  `SCOPE-PRE-EXISTING-TEST-CLASSES-CHANGED: 0`; `SCOPE-BOUNDARY-VIOLATIONS: 0`), ran the three-module gate
  green on both Scala legs (124 classes / 838 tests / 0 failures per leg, no configuration cache), and wrote
  the two closing documents. `46-GATE-EVIDENCE.md` renders SC1 PASS, SC2 PASS, SC3 PARTIAL and SC4 PASS;
  `46-VERDICT.md` records `## Verdict: NO-GO` with the mechanism explicitly NOT applied repo-wide.
  The phase's real outcome in one line: the dotc `ContextBase`-reuse mechanism works and is ~5x faster per
  compile (`TIMING-LATEST-RATIO: 5.06`, `TIMING-LTS-RATIO: 5.79`), and it is unsafe for `ScalaOracle`'s
  workload — both canaries RED under reuse on both legs (`LTS-MATCHES-LATEST: yes`), because the shared
  `Definitions` that makes reuse cheap is the same one that lets an earlier compile's symbols answer a later
  compile's lookups, and dotc exposes no supported purge between runs. Nothing was adopted; the mechanism is
  two `internal` test files that nothing in the build ever activates. SPEED-06 ticked `[x]`/Validated on its
  own literal wording (a canary-gated, correctly-scoped spike, gated before being trusted — not a working
  mechanism); `[x]` count 8 -> 9. Zero `kettle-*/src/main` files changed anywhere in the phase.
  NEXT STEP: Phase 46 was v1.6's LAST phase, so what follows is the v1.6 milestone-close lifecycle
  (audit -> complete -> cleanup), NOT another phase. This plan deliberately does not declare the milestone
  shipped. Still open in the milestone: SPEED-04 (Pending — the JUnit5 class-level parallel config is real,
  correctly scoped and flake-free but measured `PARALLEL-SPEEDUP-RATIO: 0.95`, a ~5% slowdown, where its
  gating SC2 requires a measured reduction) and SPEED-05 (Pending — `GATE-CC-OPTIN-MODE: flag-only` after a
  repo-wide configuration-cache opt-in was proved to break `./gradlew check` on every fresh checkout, and
  `CC-RUN2-REUSED-CACHE: no`); both were left honestly Pending by Phase 45 with their measured gaps named
  and ranked follow-ups recorded in that phase's `deferred-items.md`.
  Phase 45 (Test Execution Speedups — Flake Fix, JUnit5 Parallel, Configuration Cache) — CLOSED
  2026-09-22, 4/4 plans complete. Plan 45-04 (CLOSING) ran the project's real blanket gate at full scale
  twice: once with `--configuration-cache` (OVERALL FAIL on both legs, zero tests executed — a real,
  newly-found store-time incompatibility in `:kettle-gradle-plugin:test`), then, after reverting plan
  45-03's repo-wide configuration-cache opt-in to flag-only (`df94d7b6`), once more at default args —
  reaching `OVERALL: PASS`, the first ever produced by `scripts/blanket-gate.sh`, with 268 classes /
  1800 tests / 0 failures per leg and 00:54:03 wall clock. `45-GATE-EVIDENCE.md` renders SC1 PASS,
  SC2 PARTIAL (`PARALLEL-SPEEDUP-RATIO: 0.95`, a slowdown), SC3 PARTIAL (1 unresolved problem per leg on a
  fresh checkout) and SC4 FAIL (`CC-RUN2-REUSED-CACHE: no`). SPEED-03 ticked `[x]`/Validated; SPEED-04 and
  SPEED-05 left honestly Pending with their measured gaps named. Zero `kettle-*/src/main` files changed
  anywhere in the phase; the net `gradle.properties` diff across the phase is comment-only. The structural
  configuration-cache blocker is written up in the phase's `deferred-items.md` with ranked follow-ups.
  Phase 43 (Feature Parity Tables, Grounded Audit) — CLOSED 2026-09-18, 4/4 plans complete. Plan 43-04
  (CLOSING) added the `### Audit notes` subsection (five caught discrepancies D1-D5, plus a "deliberately not
  given their own construct rows" list), repaired the four stale `.planning/phases/2[5678]-*` citation paths,
  ran the full grounding audit for real, and wrote `43-GATE-EVIDENCE.md` — SC1-SC4 all `## Verdict: PASS`.
  `docs/FEATURE_PARITY.md` carries 57 Supported rows across six subsections and 38 Unsupported/Deferred/
  Out-of-scope rows across two sub-buckets, 95 grounded rows total. DOCS-04/DOCS-05 both ticked
  `[x]`/Validated. Phase 44 (Blanket Gate
  Consolidation & Worktree Parallelism) — CLOSED 2026-09-17, 3/3 plans complete. `44-GATE-EVIDENCE.md`
  renders SC1/SC2/SC3 `## Verdict: PASS` and SC4 `## Verdict: PARTIAL`. SPEED-01/SPEED-02 both ticked
  `[x]`/Validated. Phase 42 (Core Docs Refresh) — CLOSED 2026-09-17, 4/4 plans complete, DOCS-01/02/03
  Validated (retained here for continuity). Documentation track (Phases 42-43) is now FULLY CLOSED —
  DOCS-01..05 all Validated. Phase 45 (Test Execution Speedups — Flake Fix, JUnit5
  Parallel, Configuration Cache) — PLANNED 2026-09-18, 4 plans across 3 waves committed, zero executed;
  SPEED-03/04/05 all still `[ ]`/Pending, and only plan 45-04 (CLOSING) may tick them. It inherits an
  unmodified `build.gradle.kts`/`gradle.properties` and the real, committed `scripts/blanket-gate.sh`. Both tracks were independent
  starting points; the Documentation track has no further phases scheduled in this milestone.
Plan: 45-04 (CLOSING) — COMPLETE (two full-scale gate runs, the configuration-cache opt-in revert,
  `45-GATE-EVIDENCE.md`, SPEED-03/04/05 bookkeeping — Phase 45 fully closed, 4/4 plans)
Status: Plan 45-04 COMPLETE 2026-09-22 — the phase's own gate found a real regression introduced earlier in
  the same phase: plan 45-03's persisted `org.gradle.configuration-cache=true` sat on top of a store-time
  incompatibility invisible on a warm checkout, making `./gradlew check` fail in 3 seconds on every fresh
  clone, CI checkout and gate worktree. Three candidate narrow fixes were measured and all failed (the
  decisive diagnostic: removing the argument provider entirely still fails), so the opt-in was reverted to
  flag-only in `df94d7b6` and the structural blocker recorded in `deferred-items.md`. The re-run gate then
  produced `scripts/blanket-gate.sh`'s first-ever `OVERALL: PASS` — both legs green, 268 classes / 1800
  tests / 0 failures / 0 errors each, 124/124 actionable tasks executed each, 00:54:03 wall clock, zero HTTP
  429s, TargetNameSpikeTest green on both legs with no re-run. `45-GATE-EVIDENCE.md` renders SC1 PASS,
  SC2 PARTIAL, SC3 PARTIAL, SC4 FAIL. SPEED-03 ticked `[x]`/Validated in REQUIREMENTS.md (Coverage
  7/11 -> 8/11); SPEED-04 and SPEED-05 stay `[ ]`/Pending, each carrying a one-sentence measured note naming
  exactly what is missing. ROADMAP.md's Phase 45 checklist line, all four plan entries and Progress row are
  flipped to complete (4/4, 2026-09-22), and Phase 46's `**Depends on**` block now records what Phase 45
  changed in the build. Phase 45 is CLOSED; only Phase 46 remains in v1.6.
  Next: `/gsd:plan-phase 46`.

Prior status: Plan 43-04 COMPLETE 2026-09-18 — `docs/FEATURE_PARITY.md`'s `### Audit notes` subsection names five
  caught grounding discrepancies (D1 conflated context-receivers/Raise row, D2 stale enclosing-class-
  type-parameter-bound enum label, D3 stale Build/Toolchain rows, D4 coarse out-of-scope/deferred
  classification conflict, D5 unsigned-arithmetic bucket conflict) and its own justified-omissions list; the
  four stale `.planning/phases/2[5678]-*` citation paths in the Delivery-mechanisms table are repaired to
  their real `.planning/milestones/v1.3-phases/2[5678]-*` locations. `43-GATE-EVIDENCE.md` renders SC1-SC4
  all `## Verdict: PASS`, quoting `evidence/43-citation-check.txt` (106 citations, one intentional
  placeholder unresolved) and `evidence/43-construct-crossref.txt` (195-entry SC3 cross-reference, 134
  PRESENT/61 OMITTED/0 UNACCOUNTED). DOCS-04 and DOCS-05 both ticked `[x]`/Validated in REQUIREMENTS.md
  (Coverage 5/11 -> 7/11). ROADMAP.md's Phase 43 checklist/plan-list/Progress-table row all flipped to
  complete (4/4, 2026-09-18). Phase 43 is CLOSED; the Documentation track (Phases 42-43) has no further
  phases in this milestone. Next: `/gsd:plan-phase 45` (Test Suite Speed track).
Last activity: 2026-09-22 — Executed plan 45-04 (CLOSING, autonomous, 3 tasks) top to bottom, closing Phase
  45. Ran the real blanket gate twice at full scale, found and fixed a real regression the phase itself had
  introduced (the persisted configuration-cache opt-in), reached the blanket-gate script's first-ever
  `OVERALL: PASS`, and made the SPEED-03/04/05 bookkeeping call with two requirements left honestly Pending.
  See the frontmatter `last_activity` entry above and
  `.planning/phases/45-test-execution-speedups-flake-fix-junit5-parallel-configuration-cache/45-04-SUMMARY.md`
  for full detail. NEXT STEP: `/gsd:plan-phase 46` (dotc Context-Reuse Canary Spike), the last v1.6 phase.

Prior activity: 2026-09-18 — Executed plan 43-04 (CLOSING, autonomous, 3 tasks) top to bottom, closing Phase
  43. See `.planning/phases/43-feature-parity-tables-grounded-audit/43-04-SUMMARY.md` for full detail.

Prior activity (retained for continuity):

Last activity: 2026-09-17 — Executed plan 44-03 (CLOSING, autonomous, 3 tasks) top to bottom, after plan
  44-02's own smoke-tested `scripts/blanket-gate.sh` landed. Ran the real mechanism at full scale THREE
  times; none reached `OVERALL: PASS`, but every failure traced to one of exactly two classified,
  non-regression causes (the tracked `TargetNameSpikeTest` flake, or a newly-discovered concurrency-specific
  contention effect — a local `GradleRunner`-teardown race in attempt 1, external Maven/Gradle-Plugin-Portal
  `429` rate-limiting in attempts 2 and 3). SC2/SC3 measured `PASS`; SC4 measured `PARTIAL` (1.94x/1.45x
  approximate speedup from attempt 1's own complete-task-graph run). Wrote `44-GATE-EVIDENCE.md` (SC1-3
  PASS, SC4 PARTIAL, a git-computed Frozen boundary showing zero build files touched anywhere in the phase,
  a New findings section naming both concurrency discoveries, and a retired-37-03-hazard section proven
  under real failure conditions). Made the SPEED-01/SPEED-02 bookkeeping call (both ticked, gated on SC1-3
  per this plan's own instruction, independent of SC4's own PARTIAL verdict). Full detail in the frontmatter
  `last_activity` entry above and `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/
  44-03-SUMMARY.md`. NEXT STEP: `/gsd:plan-phase 43` (Documentation track) and/or `/gsd:plan-phase 45` (Test
  Suite Speed track).

  2026-09-17 — Executed plan 42-04 (CLOSING, autonomous, 2 tasks) top to bottom, after all
  three wave-1 plans (42-01/42-02/42-03) landed. Task 1 (`7ce695ef`, docs) measured all four of Phase 42's
  own ROADMAP success criteria for real against the current on-disk content of the three refreshed docs,
  wrote `42-GATE-EVIDENCE.md` (SC1/SC2/SC3/SC4 all `## Verdict: PASS`, quoting real grep/diff output), and
  committed `evidence/42-docs-diffstat.txt` (a real `git diff --stat`/`--numstat` over the three files
  since the phase's own real start anchor). One Rule-3 deviation: the plan's own primary anchor-resolution
  command (grep for the earliest `docs(42-0` commit subject) collided with an unrelated, much older Phase
  42 from a prior milestone reusing the same phase number; fell back to the plan's own documented fallback
  anchor (`docs(42): create phase plan`, `60d92e01`), which correctly predates all five of this phase's
  real docs-touching commits. The diffstat's own "changed outside docs/.planning" check found one file,
  `.gitignore` — traced to Phase 44's own concurrent commit (`ee402376`), not Phase 42 scope creep,
  documented in the gate evidence's own "Scope boundary" section. Task 2 made the DOCS-01/02/03 bookkeeping
  call — all three ticked `[x]`/Validated in `REQUIREMENTS.md` (each naming `42-GATE-EVIDENCE.md`,
  Traceability rows flipped to Validated, Coverage block updated to 3/11 Validated), `ROADMAP.md`'s v1.6
  checklist/Phase-42-details/Progress-table row all flipped to complete (4/4, 2026-09-17), and this
  `STATE.md` update recording Phase 42 CLOSED. See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-GATE-EVIDENCE.md` and
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-04-SUMMARY.md`. NEXT STEP:
  `/gsd:plan-phase 43` (Documentation track) and/or continue Phase 44 (plan 44-02).

  2026-09-17 — Executed plan 42-03 (autonomous, 2 tasks): Task 1 (`b2e9800c`) audited every
  snippet coordinate/version literal in `docs/USAGE.md` against the real build files and fixtures (Kotlin
  2.4.0, Scala 3.9.0, Mill 1.0.6/`kettle-mill-plugin_mill1_3`, sbt 1.10.7, arrow-core 2.2.3/arrow-core-jvm) —
  all already correct, zero literal corrections needed — and stripped `.planning/...` citations plus
  "measured" process flavor from the sbt/Mill/scala-cli sections. Task 2 appended a `## Worked example`
  section pointing at `examples/consumer-showcase`, naming all four real unversioned coordinates
  (`http4k-core`, `kotlinx-datetime-jvm`, `okhttp-jvm`, `arrow-core-jvm`) without duplicating the README's
  own findings. **Deviation:** Task 2's own diff landed inside the same concurrent, unrelated commit
  (`ee402376`, `chore(44-01)`) that also swept in 42-02's Task 1 — parallel plan executors sharing this one
  working directory; `docs/USAGE.md`'s content at `HEAD` was independently re-verified against every
  acceptance criterion in `42-03-PLAN.md` (all four delivery layers present, `<kettle-version>` intact x5,
  zero `.planning`/`Phase N`/`measured` occurrences, Worked example section last and correctly linked) — no
  history rewrite attempted, per git-safety rules, since other agents were still committing to the branch.
  DOCS-02 deliberately left `[ ]` (plan 42-04 owns that call). See
  `.planning/phases/42-core-docs-refresh-architecture-usage-modules/42-03-SUMMARY.md`. NEXT STEP: plan 42-04
  (CLOSING).

Phase 44 (Test Suite Speed track) — plan 44-01 EXECUTED 2026-09-17 (autonomous, 2 tasks), concurrently with
  the Phase 42 executor above (independent track, zero file overlap by design; see 42-03's own "Deviation"
  note above for the shared cross-contamination this concurrency caused). Task 1 (`ee402376`, chore) added
  the `.gate-worktrees/` gitignore entry plan 44-02's `scripts/blanket-gate.sh` depends on, and captured all
  nine required Gradle `--dry-run` task-graph transcripts (the 8-command gate's seven module commands plus
  root `check` on both the 3.9.0 and 3.3.8 legs) — all `BUILD SUCCESSFUL`, zero failures. Task 2 (`be7967a5`,
  docs) computed the coverage diff and wrote `evidence/44-01-check-coverage-diff.txt`: measured
  `TASKS-IN-8-COMMAND-UNION-MISSING-FROM-ROOT-CHECK: 0` (187-task union vs. root `check`'s own 268-task
  graph, 81 tasks gained including the entire `kettle-util` module), `LEG-TASK-GRAPH-DIFF-LINES: 0` (the task
  graph is byte-identical on both Scala legs), all ten subprojects' own root-`check` wiring re-confirmed by
  name, rendering `## Verdict: PASS`. **Deviation (cross-contamination, same class as 42-03's own note
  above):** Task 1's own commit (`ee402376`) absorbed the concurrent Phase 42 executor's own staged
  `docs/ARCHITECTURE.md`/`docs/USAGE.md` changes (git index race between the two agents' near-simultaneous
  `git add`/`git commit` calls) — confirmed via `git diff --name-only ee402376^ be7967a5` that this plan's
  OWN two commits touch exactly `.gitignore` and the one evidence file; no history rewrite attempted per
  git-safety rules while the other agent was still committing; Task 2's own commit was preceded by an
  explicit `git diff --cached --name-only` staged-file check to avoid repeating it (`be7967a5` is clean, one
  file). SPEED-01/SPEED-02 deliberately left `[ ]` in `REQUIREMENTS.md` per 44-01-PLAN.md's own instruction —
  plan 44-03 (CLOSING) owns that bookkeeping call. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-01-SUMMARY.md` and
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/evidence/44-01-check-coverage-diff.txt`.
  NEXT STEP: plan 44-02 (`scripts/blanket-gate.sh`).

  2026-09-17 — Executed plan 44-02 (autonomous, 2 tasks), resuming a prior session interrupted by an
  API rate limit after Task 1 had already landed (`864dfb92` feat, `548a1243` fix). Task 1 verified
  complete on disk and in git history rather than redone. Task 2 (`21a2edcd`, feat) ran
  `scripts/blanket-gate.sh` for real twice: Run A (`:kettle-model:test` both legs) proved the all-green
  concurrent path (`OVERALL: PASS`, `EXIT: 0`, both worktrees removed, overlapping per-leg timestamps);
  Run B (unknown task on `lts`, `:kettle-compiler-plugin:test` on `latest`) proved the fail-one/
  cancel-the-other path (`lts` FAIL keeps its worktree, `latest` CANCELLED in 17s vs. its own 8m 31s/9m
  29s historical baseline, worktree removed, daemon confirmed stopped via a `GRADLE_USER_HOME`-scoped
  `./gradlew --stop`, `OVERALL: FAIL`, `EXIT: 1`). Both runs left the main checkout clean and
  `.gate-worktrees`-free in `git worktree list` afterward. Real transcripts committed as
  `evidence/44-02-smoke-green.txt`/`evidence/44-02-smoke-failure-cancel.txt`. SPEED-01/SPEED-02
  deliberately left `[ ]` in `REQUIREMENTS.md`, and `ROADMAP.md`'s Phase 44 checkboxes/Progress row
  deliberately untouched, per 44-02-PLAN.md's own `<output>` instruction — plan 44-03 (CLOSING) owns that
  bookkeeping call. See
  `.planning/phases/44-blanket-gate-consolidation-worktree-parallelism/44-02-SUMMARY.md`. NEXT STEP: plan
  44-03 (CLOSING, the real ~1-hour blanket gate run).

Progress: [███░░░░░░░] ~29% of v1.6 (5/~TBD plans across 5 phases, this update's own count; Phase 42
  CLOSED at 4/4 plans, Phase 44 known at 3 plans (1/3 complete), Phases 43/45/46 plan counts TBD until
  planned)

v1.5 (Engine Gap Closure) fully shipped and archived 2026-09-17 — history retained below for continuity.

Phase 41 of 41 (Milestone Acceptance — Consumer-Showcase Rewrite) — CLOSED, 5/5 plans complete
Plan: 41-05 of 41-05 — COMPLETE.
Status: Phase 41 CLOSED 2026-09-17 — all 5 plans complete, `41-GATE-EVIDENCE.md` renders SC1-3 PASS/SC4-5
  PARTIAL, EXAMPLE-02 left honestly Pending; v1.5 (Engine Gap Closure) is now fully executed, 7/7 phases,
  39/39 plans — see the "Current focus" paragraph above for the measured outcome; full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-05-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-GATE-EVIDENCE.md`.
  Plan 41-04 (verify.sh + README wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-04-SUMMARY.md`,
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.3.8.txt`,
  and `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-04-verify-scala-3.9.0.txt`.
  Plan 41-03 (SC4/SC5 wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-03-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-03-run-sh-sc45.txt`.
  Plan 41-02 (SC1/SC2/SC3 swap wave) COMPLETE 2026-09-17 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-02-SUMMARY.md` and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/evidence/41-02-run-sh-sc123.txt`.
  Plan 41-01 (Wave-0 spike + full workaround sweep) COMPLETE 2026-09-16 — full detail in
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md`,
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-WORKAROUND-SWEEP.md`, and
  `.planning/phases/41-milestone-acceptance-consumer-showcase-rewrite/41-01-SUMMARY.md`.
  Phase 40.1 (prior phase, now closed) history retained below for continuity.

Phase 40's 7 original plans CLOSED 2026-09-16 (VARARG-01 left Pending, SC1/SC2 measured PARTIAL).
  A 4-plan gap-closure wave (40-08..40-11) was then planned against `40-VERIFICATION.md` to close the
  residual routes-overload Seq-descriptor collision via `@targetName`-based JVM-name disambiguation. Gap
  wave 1 (40-08, SPIKE) COMPLETE 2026-09-16 — measured `@targetName` end to end against real scalac and a
  real JVM on both matrix legs: VERDICT: @targetName WORKS across separate compilation. Gap wave 2 (40-09,
  TASTY-emission half) COMPLETE 2026-09-16 — `VarargOverloadDisambiguation` (the one shared, deterministic
  collision decision) plus `Scala3TreePickler`'s own real `@scala.annotation.targetName` TASTY annotation,
  proven end to end against real `dotc` on both matrix legs (a hand-built two-overload facade compiles
  clean under `-Werror`, resolving `T*` on both to two distinct real JVM names). Gap wave 3 (40-10,
  runtime-backing half) COMPLETE 2026-09-16 — `facadeForwarders` now emits a colliding vararg overload
  under its `VarargOverloadDisambiguation`-decided name instead of reverting it, with the pre-existing
  array-descriptor revert kept as the residual safety net; a permanent synthetic `merge(...)` fixture pair
  proves both overloads LINK and EXECUTE with real `T*` syntax on a real JVM, both matrix legs. Gap wave 4
  (40-11, CLOSING) COMPLETE 2026-09-16 — re-ran plan 40-06's own real-http4k SC1/SC2 tests, flipped from
  record-only to hard-asserted: the derived `Http$package$` facade declares
  `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (Seq-shaped, collision diagnostic absent), and
  real JVM execution of both real http4k overloads returns the correctly Seq-to-array-bridged route-list
  size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs. **VARARG-01 NOW VALIDATED** in
  `REQUIREMENTS.md` — Phase 40 is fully CLOSED, 11/11 plans. See
  `.planning/phases/40-generic-array-vararg-support/40-08-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-09-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-10-SUMMARY.md`,
  `.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`, and
  `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md` (original 7-plan close plus its
  own "Gap closure" section).
  Phase 40 plan 40-01 (foundational spike + permanent varargFixture infrastructure) COMPLETE 2026-09-16.
  Phase 40 plan 40-02 (generic kotlin.Array<T> representability) COMPLETE 2026-09-16.
  Phase 40 plan 40-03 (KValueParam.varargElementType extraction plumbing) COMPLETE 2026-09-16.
  Phase 40 plan 40-04 (scala.<repeated>[T] pickling + mapper last-param marking) COMPLETE 2026-09-16.
  Phase 40 plan 40-05 (forwarder Seq->Array bridge + synthetic rung-3 GREEN proof) COMPLETE 2026-09-16.
  Phase 40 plan 40-06 (real http4k routes(vararg ...) proof -- SC1/SC2 PARTIAL, SC3/SC4 PASS) COMPLETE
  2026-09-16.
  Phase 40 plan 40-07 (CLOSING: gate evidence, frozen-boundary attribution, VARARG-01 bookkeeping call)
  COMPLETE 2026-09-16 — VARARG-01 LEFT PENDING (measured, not forced).
  Phase 40 plan 40-08 (gap-closure wave 1, SPIKE: measure @targetName against real scalac and a real JVM)
  COMPLETE 2026-09-16 — VERDICT: @targetName WORKS across separate compilation, both matrix legs; VARARG-01
  still NOT ticked (this plan gates 40-09/40-10, it is not the requirement's own closing plan).
Last activity: 2026-09-16 — Executed plan 40-02 (autonomous, 2 tasks) top to bottom. Task 1 (`556c524d`,
  RED) deleted the obsolete negative pinning test (`generic kotlin Array is deliberately NOT
  primitive-array-mapped`) and its now-false `PRIMITIVE_ARRAY_ELEMENTS` KDoc justification, replacing it
  with five positive tests: two in `Scala3TypeMappingTest.kt` for the plain/parametrized-element mapping,
  one in `Scala3TypeMappingTest.kt` for the arity-guard refusal (0 and 2 type arguments), one in
  `Scala3TypeMappingTest.kt` for an unrepresentable element staying refused, and one in
  `kettle-tasty-emitter`'s own `JvmDescriptorsTest.kt` for the exact `javap`-measured `[Lkotlin/Pair;`
  descriptor erasure (placed there rather than in `kettle-mapper` since that module has no dependency on
  `kettle-tasty-emitter` — confirmed via `build.gradle.kts`, no new inter-module dependency added). 3 of 5
  new tests failed pre-fix as expected; the unrepresentable-element test already passed since the
  pre-existing recursive `unrepresentableReason` check already covers any container's type arguments.
  Task 2 (`6fbb2acc`, GREEN) added a `GENERIC_ARRAY` private const + a `toScala3` branch mapping
  `kotlin.Array<T>` to `Scala3TypeRef.array(mappedArguments.single())` (placed after both the primitive-array
  table and BUILTINS so neither is shadowed), plus a matching arity guard in both
  `unrepresentableConstruct`/`unrepresentableReason` reusing the existing, previously-unused
  `UnsupportedConstruct.APPLIED_GENERIC_TYPE` enum entry rather than adding a new row.
  `JvmDescriptors.kt`/`JvmErasure.kt` deliberately untouched (confirmed via `git diff --name-only`) — their
  existing `Array` erasure special case, correct since v1.0 but previously unreachable for a generic-element
  array, now fires correctly. Both `:kettle-mapper:test` and `:kettle-tasty-emitter:test` full suites green,
  zero collateral test-expectation changes needed anywhere in either module. VARARG-01 NOT ticked (this
  plan closes only the type-representability half of the gap; vararg call-site marking and forwarder-side
  ABI bridging are plans 40-03..40-07's own responsibility — matches this project's own
  multi-plan-requirement discipline). An untracked file
  (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt`) appeared mid-session
  with no corresponding work from this plan — left untouched, not committed, consistent with this project's
  own prior cross-contamination handling precedent (37-07's own finding) given `"parallelization": true`.
  NEXT STEP (as of 40-02): re-plan 40-03..40-07 against PLAN B (likely via `/gsd:plan-phase 40` re-run or
  a manual plan-file rewrite) before resuming Phase 40 execution.

  Executed plan 40-03 (autonomous, 2 tasks, TDD) top to bottom, concurrently with 40-02 per this project's
  own `"parallelization": true` config (zero file overlap by design — 40-03's own `important_context`
  explicitly named this). Task 1 (`b926564b`, RED) added `VarargIrProbeTest.kt` (cloning
  `ContextParameterIrProbeTest`'s capture-and-freeze template) measuring real `IrValueParameter
  .varargElementType` facts against the pinned `kotlin-compiler:2.4.0` — `kotlin.String`/`kotlin.Pair`/
  `kotlin.Int` element types for `echo`/`echoPairs`/`echoInts` (all three MEASURED, matching
  40-RESEARCH.md's own HIGH-confidence claim exactly, no divergence), null for both negative controls —
  plus a final probe driving the real `IrModuleExtractor` pipeline that fails to COMPILE until Task 2 (the
  RED signal). `MetadataMemberExtractionTest.kt` gained two tests for the metadata path's own symmetric
  mapping. Confirmed RED: both modules failed with `Unresolved reference 'varargElementType'`, zero
  `src/main` changes. Task 2 (`9e04e3b3`, GREEN) added `KValueParam.varargElementType: KTypeRef?` (null
  default) plus a derived `isVararg`, appended AFTER `hasDefault` so `KotlinToScala3Mapper`'s three
  existing `{ (name, type) -> ... }` positional destructurings stay untouched; both
  `MetadataTypeMapper.KmValueParameter.toKotlin()` and `IrModuleExtractor.IrValueParameter.toKotlin()`
  populate it. The two OTHER `KValueParam(...)` construction sites in `IrModuleExtractor` (outer-instance
  ctor param, extension receiver) deliberately left untouched — neither is ever built from a parameter that
  can be `vararg`. No `KModuleNormalizer.kt` tolerance needed — `DifferentialEquivalenceTest` stayed green
  with zero changes, confirming the field is genuinely symmetric (unlike Phase 38's metadata-only JVM-ABI
  fields). `kettle-mapper`/`kettle-tasty-emitter` fully untouched (empty `git diff`/grep, confirmed). Full
  verification green (`kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin`, cross-checked
  directly against JUnit XML reports after three of my own overlapping Gradle invocations produced
  infra-level collisions — `java.io.EOFException`/`NoSuchFileException` on the shared
  `test-results/.../binary` files — a solo re-run confirmed `BUILD SUCCESSFUL`, zero failures). VARARG-01
  NOT ticked (plumbing only; plans 40-04..40-07 still own the mapping/pickling/forwarder work). NEXT STEP:
  re-plan 40-04..40-07 against PLAN B before resuming Phase 40 execution.

Executed plan 40-08 (gap-closure wave 1 of 4, SPIKE, autonomous, 2 tasks) top to bottom, after `40-VERIFICATION.md`
  and `/gsd:plan-phase 40 --gaps` (commit `eeeddbb8`) added plans 40-08..40-11 to close VARARG-01's own
  residual routes-overload Seq-descriptor collision. Task 1 (`4bfafb12`) measured `@targetName` end to end
  against real scalac and a real JVM, four arms: a negative control (two same-erasure vararg overloads
  without `@targetName` fail to compile, confirmed via real dotc's own "have the same type ... after
  erasure" diagnostic), the real JVM names dotc emits for two `@targetName`-annotated overloads (read via
  ASM from a real compiled classfile — `pick$vararg$String`/`pick$vararg$Integer`, both
  `(Lscala/collection/immutable/Seq;)I`, no bare `pick` member), a consumer compiled in a SEPARATE scalac
  invocation with the stage-1 SOURCES excluded from its own source list (TASTY-only visibility) resolving
  both overloads by argument type and referencing both distinct real names, and real JVM execution returning
  12 (2 from the `String*` overload + 10 from `Integer*` — a value only correct per-overload dispatch
  produces). VERDICT: `@targetName` WORKS across separate compilation, identically on both Scala 3 matrix
  legs (3.9.0, 3.3.8) — an unambiguous GO signal for plan 40-09. Task 2 (`fe181d27`) captured the verbatim
  real TASTY byte shape of `@targetName` on a `DEFDEF` by reusing `DerivedTastyLoadSweep`'s own isolated-
  classloader `TastyPrinter` reflection (lifted from a private `reader` field to an `internal
  readTasty(file: Path): String` function rather than writing a second reflection copy): `ANNOTATION ->
  TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`, with `SHAREDtype`/`TERMREFdirect`/
  `TYPEREFsymbol` address back-references named explicitly under a `REFERENCE SHAPE FOR PLAN 40-09` heading
  for plan 40-09's pickler to mirror rather than guess. Zero `src/main` changes throughout (confirmed empty
  `git status --porcelain -- '*/src/main/*'` after every commit). VARARG-01 deliberately NOT ticked — this
  plan is a measurement spike gating plans 40-09/40-10, not VARARG-01's own closing plan (per
  `40-VERIFICATION.md`'s own gap-closure wave sequencing, that is plan 40-11's job, and only if the real
  http4k execution then actually passes). NEXT STEP (as of 40-08): plan 40-09 (gap wave 2 — the
  TASTY-emission half: `VarargOverloadDisambiguation` + `Scala3TreePickler` emitting a real `@targetName`
  `ANNOTATION`).

Executed plan 40-09 (gap-closure wave 2 of 4, autonomous, 3 tasks, 2 TDD) top to bottom, after plan 40-08's
  own positive VERDICT gated it. Task 1 (`a4034972`) added `VarargOverloadDisambiguation`
  (`dev.kettle.emitter` module root, importable by both `dev.kettle.emitter.pickle` and
  `dev.kettle.emitter.classfile` with neither depending on the other): `descriptorsOf`/`keyOf`/`targetNames`
  -- the facade/host descriptor-pair computation MOVED verbatim out of `RuntimeBackingSpec`'s own private
  `forwarderDescriptors`/`ForwarderDescriptors` (deleted; both of `RuntimeBackingSpec`'s own call sites
  re-pointed, including a second, previously-unlisted `extensionOperatorAliasForwarders` call site found by
  grep, not just the one the plan's own `<interfaces>` block quoted) so the computation exists exactly once
  in the repository, plus a deterministic, order-independent (shuffle/reverse-tested) collision decision
  that names a group `"<name>$vararg$<elementSimpleName>"` only when doing so is genuinely safe -- declining
  (empty map for that group) when the proposed name would collide with a sibling's, with another proposed
  name in the same group, or with any pre-existing method name. Task 2 (`dd6611a9`) added
  `Scala3TreePickler.targetNameAnnotation`, mirroring plan 40-08's own captured reference TASTY byte shape
  (`ANNOTATION -> TYPEREF(targetName) -> APPLY -> SELECTin(<init>) -> STRINGconst`) using the SAME literal
  non-address-sharing convention the pre-existing `annotation`/`constructorApply` pair already uses
  successfully (invariant 1: a back-reference is written out again by name, never as `SHAREDtype` --
  confirmed sufficient by Task 3's own real-`dotc` acceptance, so no adjustment from the plan's own sketch
  was needed); `defDef` gained a defaulted `targetName: String? = null` parameter, appended to `content`
  AFTER `flags` (mirroring `pickleClass`'s own flags-then-annotations order) as `plain(ByteArray(0))` when
  null -- a true byte-for-byte no-op for every non-colliding def; `pickleObject` computes
  `VarargOverloadDisambiguation.targetNames(obj.methods)` exactly ONCE per object, looking each method's own
  entry up by `keyOf`; the class-member `DEFDEF` path (`cls.methods.map { defDef(it, cls) }`) is untouched.
  Task 3 (`639533b1`) proved the whole mechanism end to end: a hand-built `$package` facade carrying
  `merge(String*)`/`merge(Integer*)` (both Seq-shaped-facade-descriptor colliding, mirroring http4k's own
  real `routes(vararg ...)` shape) compiles clean under real `dotc -Werror` on BOTH matrix legs (3.9.0,
  3.3.8), with a separately-written consumer's `T*` calls to both overloads resolving, in its OWN compiled
  bytecode, to the two distinct real names (`merge$vararg$String` / `merge$vararg$Integer`), never the bare,
  ambiguous `merge` -- execution deliberately NOT asserted (no real kotlinc host class exists for a
  hand-built unit; the test's own KDoc names plan 40-10 as the owner of that rung). Zero ground-truth test
  edits anywhere in `kettle-tasty-emitter/src/test` (confirmed via `git diff --stat`), the full module suite
  green throughout, and the frozen boundary holds: `git diff --name-only` against the pre-plan commit
  (`70049916`) touches ONLY `kettle-tasty-emitter/` (`kettle-model`/`kettle-mapper`/
  `kettle-metadata-frontend`/`kettle-compiler-plugin`/`kettle-testkit` all empty-diff confirmed).
  `:kettle-testkit:test --tests "*VarargFixtureTest*"` (the fixture with no colliding overload) stayed
  green, confirming the decision function returns an empty map for it, exactly as expected -- no emitted
  bytecode behaviour changed by this plan. VARARG-01 deliberately NOT ticked -- this plan closes only the
  TASTY-emission half; plan 40-10 owns the runtime-backing half, and only plan 40-11 (closing) makes the
  VARARG-01 bookkeeping call, gated on real http4k execution actually passing.

Executed plan 40-10 (gap-closure wave 3 of 4, autonomous, 2 tasks, 1 TDD) top to bottom, after plan 40-09's
  own TASTY-emission half landed. Task 1 (`99d2dd65`) re-pointed `facadeForwarders`' ordinary-forwarder
  construction site (`methodForwarders`) at `VarargOverloadDisambiguation.targetNames(objectDef.methods)`,
  computed ONCE from the FULL, unfiltered member list and looked up per-def via
  `VarargOverloadDisambiguation.keyOf(def)` -- `defaultForwarders`/`operatorAliases`/`valueForwarders`/
  `fieldForwarders` are structurally immune (none of those four forwarder-building code paths ever reads the
  map), confirmed by a dedicated operator-alias test rather than left to a comment.
  `resolveVarargDescriptorCollisions` stays completely unchanged in mechanism (it now simply finds nothing
  to revert for an already-renamed pair) with only its diagnostic string reworded for the now-residual case
  ("...and could not be given distinct JVM names..."). Found and fixed inline (Rule 1/3, blocking): eagerly
  computing `targetNames` over every method reintroduced an unguarded `VarargOverloadDisambiguation
  .descriptorsOf` call that broke a PRE-EXISTING, deliberately-throwing negative-control test
  ("a context parameter whose type has no JVM descriptor makes the forwarder SKIPPED, not wrongly emitted")
  -- `targetNames` now wraps each `descriptorsOf(def)` call in its own `runCatching`, restoring the
  pre-existing never-throw contract now that the computation runs once per object instead of once per
  forwarder. `RuntimeBackingSpecTest` gained four cases: the pre-existing collision test re-pointed onto a
  renamed/no-diagnostic assertion (distinct element simple names, e.g. `RoutingHttpHandler` vs `Pair`), a NEW
  same-simple-name (`a.Box`/`b.Box`) decline-and-revert test preserving the original assertion shape, an
  `@JvmName`-renamed vararg test confirming `hostName` never changes, and the operator-alias immunity test.
  `ModuleFacadeRuntimeBackingTest` gained a real-ASM-emitted two-overload `merge(...)` host proving both
  disambiguated forwarders really emit under their own names, both Seq-shaped, both bridging via
  `size`/`ANEWARRAY`/`copyToArray` to the real, SINGLE-named host method's own two real array descriptors.
  Task 2 (`4a5c377c`) appended the exact http4k `routes(...)` collision shape, reproduced synthetically and
  permanently, to `varargFixture`'s own `Echo.kt`: `merge(vararg String)` / `merge(vararg Pair<String, Int>)`
  (the `* 10` on the second is load-bearing -- it makes a wrong-overload dispatch produce a different number,
  never an accidentally-equal one). A new permanent `VarargFixtureTest` case drives the REAL
  `DerivedJarAssembler`, asserts the disambiguation actually succeeded (no skip mentioning `merge`, no
  decline diagnostic), asserts the derived facade declares BOTH `merge$vararg$String` and `merge$vararg$Pair`
  (both Seq-shaped) and no bare, ambiguous `merge`, then compiles and executes THREE separate real-`dotc`
  `-Werror` consumer probes (direct `String*`, direct `Pair*`, and a version-gated spread call) against a
  real JVM -- `3`/`10`/`3`, all correct per-overload dispatch. The pre-existing rung-3 test is untouched and
  stays green unchanged; its own `frontEndDiagnostics` count grows from 2 to 4 purely because the new
  `merge(Pair)` overload contributes two more of the SAME pre-existing, harmless "`kotlin/Pair` unresolved
  classifier" `MetadataDiagnostic` already emitted for `echoPairs` -- not a regression, and outside that
  test's own concerning-name filter (`echo`/`echoPairs`/`countArray`/`plain`) by construction, so no
  assertion needed changing. `build.gradle.kts` needed zero new wiring (confirmed via empty `git diff`).
  Evidence committed for both Scala matrix legs (3.9.0, 3.3.8). Frozen boundary holds: `git diff --name-only`
  against the pre-plan commit (`9500569b`) touches ONLY the two `kettle-tasty-emitter/src/main` files the
  plan's own `<interfaces>` block named (`VarargOverloadDisambiguation.kt`, `RuntimeBackingSpec.kt`) plus
  test/fixture/evidence files. VARARG-01 deliberately NOT ticked -- this plan closes only the runtime-backing
  half; only plan 40-11 (closing) makes the VARARG-01 bookkeeping call, gated on real http4k execution
  actually passing. NEXT STEP: plan 40-11 (gap wave 4, CLOSING — real http4k re-measurement against the now
  fully-landed `@targetName` disambiguation mechanism, gate evidence, and the VARARG-01 bookkeeping call).

Executed plan 40-11 (gap-closure wave 4 of 4, CLOSING, autonomous, 3 tasks) top to bottom, after plan
  40-10's own runtime-backing half landed. Task 1 (`42c302cd`) flipped plan 40-06's own SC1/SC2 real-http4k
  tests from record-only execution outcome to hard-asserted: the facade-declaration assertion now resolves
  the derived facade's own two Seq-shaped `routes`-prefixed member names dynamically
  (`routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair`) instead of the pre-existing literal `"routes"`
  filter, asserts the collision diagnostic is ABSENT from `d.skipped`, and hard-asserts the real JVM
  execution outcome. The first execution-observable choice
  (`RoutingHttpHandler.invoke(Request).status.code`) hit a real, separate, non-VARARG-01 gap
  (`IncompatibleClassChangeError: Found interface org.http4k.core.Response, but class was expected`,
  reading `.status` off a value returned through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own
  generic return type) — sidestepped by switching to `RoutingHttpHandler.getRoutes().size()` (a value only
  a correctly Seq-to-array-bridged, correctly-dispatched vararg call can produce, `2` for SC1's two routes,
  `3` for SC2's three method-dispatched pairs), which does not route through the generic `invoke()` return
  type at all. Both tests pass, both matrix legs, with `NoSuchMethodError` confirmed absent from the new
  evidence. New evidence committed under `evidence/40-11-sc{1,2}-*-scala-*.txt`, plan 40-06's own four
  pre-fix evidence files left byte-for-byte untouched. Task 2 (non-regression sweep, no code changes) ran
  both touched modules' full suites: both modules pass cleanly when run independently (both legs); the
  combined `:kettle-tasty-emitter:test :kettle-testkit:test` invocation reproducibly flakes on ONE
  PRE-EXISTING, unrelated test (`TargetNameSpikeTest`, added by plan 40-08, untouched by this plan) due to
  `DerivedTastyLoadSweep`'s own lazy-singleton reader being shared across a cross-module JVM/daemon
  boundary — confirmed via five separate verification runs (isolated pass, `:kettle-testkit:test` alone
  passes both legs, `--max-workers=1` does not eliminate it) to be unrelated to plan 40-11's own changes,
  logged in `deferred-items.md` rather than fixed (Rule 4, test-infrastructure architectural finding, out
  of this plan's own task scope). Commit-attributed frozen boundary for the whole gap-closure wave: exactly
  THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
  `RuntimeBackingSpec.kt`), all three mechanisms (`targetNames`, `STRINGconst`,
  `targetNames(objectDef.methods)`) re-confirmed present in `HEAD` verbatim. Task 3 recorded the measured
  outcome everywhere: `REQUIREMENTS.md`'s VARARG-01 ticked `[x]` Validated; `40-GATE-EVIDENCE.md` gained a
  "Gap closure" section re-rendering SC1/SC2 as PASS without rewriting the original honest PARTIAL
  rendering; `deferred-items.md`'s first entry marked RESOLVED with the resolving mechanism, plus two new
  entries for the `RoutingHandler.invoke()` gap and the `TargetNameSpikeTest` cross-module flake;
  `ROADMAP.md` updated (Phase 40 all 11 plans complete, Phase 41's own SC3 dependency line answered
  truthfully — unblocked for the `routes(vararg ...)` shape, the separate `RoutingHandler.invoke()` gap
  named as still open). NEXT STEP: Phase 41 (Milestone Acceptance — Consumer-Showcase Rewrite), not yet
  planned.

Executed plan 40.1-01 (wave 1 of 4, mechanism half, TDD, autonomous, 2 tasks) top to bottom, after Phase 40
  fully closed and 40.1-RESEARCH.md/40.1-01..04-PLAN.md were minted. Task 1 (RED, `c50faed5`) pinned the
  full multi-arg super-init contract against a synthetic `Base`/`Host` ASM fixture reproducing
  `Query`/`BiDiLensSpec`'s exact measured real shape. Task 2 (GREEN, `def9442b`) added
  `ClassFileEditor.SuperCtorArg` and `moduleClass`'s `superInitArgs` parameter, re-expressing the old
  two-hardcoded-shapes `require` as a real descriptor-agreement check rather than weakening it; one fresh
  `GETSTATIC host.INSTANCE` per argument, no stack juggling. `ModuleFacadeRuntimeBacking`'s marker branch
  now rides the same uniform mechanism (`SuperCtorArg.ConstNull(...)`), proving no regression to the
  already-shipped Arrow `Option`/`None` facade path. Frozen boundary: exactly `ClassFileEditor.kt`/
  `ModuleFacadeRuntimeBacking.kt`, matching the plan's own `<interfaces>` block. QUERYFACADE-01
  deliberately NOT ticked — plan 04 (CLOSING) makes that call, gated on plan 03's real http4k execution.
  NEXT STEP: plan 40.1-02 (wave 2, TDD — the decision half: `resolveSuperInit`'s third, getter-sourced
  tier). See `.planning/phases/40.1-query-facade-supertype-fix/40.1-01-SUMMARY.md`.

Executed plan 40.1-02 (wave 2 of 4, decision half, TDD, autonomous, 2 tasks) top to bottom, after plan
  40.1-01's own mechanism half landed. Task 1 (RED, `c63829f1`) pinned all three `resolveSuperInit` tiers and
  five decline paths against a synthetic three-level ASM hierarchy (`SpecRoot`/`SpecBase`/`Meta`/`Fn`/`Q`)
  mirroring `Query`/`BiDiLensSpec`/`LensSpec`'s exact measured real shape. Measured RED (recorded honestly,
  differing slightly from the plan's own prediction): only the happy-path test was actually RED
  (`expected: <kettle/sample/SpecBase> but was: <java/lang/Object>`) — both precedence tests and all five
  decline tests were already GREEN at HEAD, since the pre-existing marker/plain branches are unconditional
  and independent of the not-yet-implemented third tier. Task 2 (GREEN, `98a2bffe`) added
  `getterSourcedSuperInit`: declines an abstract parent, a parent without exactly one accessible
  arguments-taking ctor, a host with no real class file or no `INSTANCE` singleton field, or any ctor
  parameter with zero or >1 matching candidate. The candidate pool walks `rootInternalName`'s own superclass
  chain (root first, `java.lang.Object` excluded, capped at 16 hops), collecting accessible non-static
  `get*()` instance getters (`ACC_BRIDGE`/`ACC_SYNTHETIC` excluded) plus public static `access$get*$p`
  bridges whose single parameter type is itself in the walked chain. `resolveSuperInit` gained a
  `rootInternalName` parameter; marker/plain precedence completely untouched. Frozen boundary: exactly
  `ModuleFacadeRuntimeBacking.kt`, matching the plan's own `<interfaces>` block (`RuntimeBackingSpec.kt` diff
  empty). QUERYFACADE-01 deliberately NOT ticked — plan 04 (CLOSING) makes that call, gated on plan 03's real
  http4k execution. NEXT STEP: plan 40.1-03 (real http4k execution proof). See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-02-SUMMARY.md`.

Executed plan 40.1-03 (wave 3 of 4, real http4k rung-3 proof, autonomous, 2 tasks) top to bottom, after
  plan 40.1-02's own decision half landed. Task 1 (`3af57d11`, feat) added a new permanent
  `Http4kConsumerProofTest` case measuring the two falsifiable observables this plan's own objective named:
  structural (the derived `org/http4k/lens/Query$.class`'s real `super_class`, read via `ZipFile` +
  `ClassFileFacts` out of the real derived jar, measured `org/http4k/lens/BiDiLensSpec` — inverting 37-04's
  own pre-fix `java/lang/Object` baseline) and behavioural (a Scala 3 consumer calling
  `LensSpecKt.string(Query).required(...)`, executing on a real JVM, and reading the lens's own
  `meta.location` — measured `"query"`, the real kotlinc-baked location string only a genuinely-copied
  facade state can produce). The plan's own member-spelling contingency measured true: the JVM-getter
  spelling (`lens.getMeta().getLocation()`) failed to compile; the idiomatic Scala property spelling
  (`lens.meta.location`) resolved — both attempts recorded verbatim in evidence, per the plan's own
  instruction. The plan's own OTHER named contingency (a forwarder colliding with a newly-real final
  inherited method) did NOT materialize — `ModuleFacadeRuntimeBacking.kt` stayed untouched, confirmed via
  empty `git diff`. A new `QueryFacadeEvidence` recorder (verbatim twin of `VarargEvidence`) plus its own
  `evidence/` directory wiring landed in `kettle-testkit/build.gradle.kts`. The pre-existing LENS-01 Rung C
  test's KDoc was updated to point at the new test, its own body/assertions unchanged. Evidence committed
  both matrix legs (3.9.0, 3.3.8). Task 2 (`e8ec2d42`, docs, non-regression sweep, zero production-code
  changes) ran `ArrowConsumerProofTest` (the real Arrow `None`/`Option` marker-ctor path — this plan's own
  most important regression check) green both legs, confirming the new getter-sourced `resolveSuperInit`
  tier is unreachable for `None` (marker precedence still wins first). Both COMPANION-01/02 real-http4k
  acceptance pins confirmed green by name, both legs. `kettle-tasty-emitter` (506 tests) and `kettle-testkit`
  (240 tests) full suites run SEPARATELY per the plan's own instruction, both legs, zero failures on a clean
  run. One pre-existing flake measured and classified honestly rather than assumed: `TargetNameSpikeTest`'s
  `DerivedTastyLoadSweep`-backed test failed intermittently even within a STANDALONE `:kettle-testkit:test`
  invocation (refining, not superseding, Phase 40's own "combined invocation only" characterization) —
  confirmed pre-existing via a direct `git worktree add <path> 75a01ac5` A/B measurement against the
  pre-plan commit, which reproduced the identical failure with zero changes from this plan present. Logged
  in a new phase-scoped `deferred-items.md` (this phase's first), not chased (Rule 4). QUERYFACADE-01
  MEASURED PASS on both of this phase's own named ROADMAP observables but deliberately left un-ticked in
  `REQUIREMENTS.md` — this plan's own `<output>` instruction reserves that bookkeeping call for plan 04
  (CLOSING). NEXT STEP: plan 40.1-04 (CLOSING — gate evidence, frozen-boundary attribution across all three
  plans, and the QUERYFACADE-01 bookkeeping call). See
  `.planning/phases/40.1-query-facade-supertype-fix/40.1-03-SUMMARY.md`.

Progress: [██████████] 100% of v1.5 (39/39 known plans; v1.0-v1.4 all previously shipped, see MILESTONES.md;
  Phase 36, 37, 38, 39, 40, 40.1, 41 all CLOSED — Phase 41's own EXAMPLE-02 left honestly Pending at a
  measured 3/5 PASS, per `41-GATE-EVIDENCE.md`; v1.5 fully executed, milestone audit/complete/cleanup next)

## Performance Metrics

**Velocity (cumulative, v1.0-v1.4):**
- Total plans completed: 218 (68 + 29 + 36 + 22 + 41 + 8 across 34.1, folded into the 41, + 2 for 36)
- v1.5: 39 plans complete (36-01, 36-02, 37-01 through 37-07, 38-01 through 38-06, 39-01 through 39-04,
  40-01 through 40-11, 40.1-01 through 40.1-04, 41-01 through 41-05) — ALL 7 phases CLOSED (Phase 40 FULLY
  closed, all 11 plans including its 4-plan gap-closure wave; Phase 40.1, inserted, gates Phase 41's own
  SC5, all 4 plans, QUERYFACADE-01 Validated; Phase 41, the milestone's own closing phase, all 5 plans,
  EXAMPLE-02 left honestly Pending at a measured 3/5 PASS) — **v1.5 (Engine Gap Closure) is fully executed,
  next step is milestone audit/complete/cleanup**

**By Milestone:**

| Milestone | Phases | Plans | Status |
|-----------|--------|-------|--------|
| v1.0 | 10 | 68 | Shipped 2026-08-28 |
| v1.1 | 8 | 29 | Shipped 2026-09-04 |
| v1.2 | 6 | 36 | Shipped 2026-09-06 |
| v1.3 | 5 | 22 | Shipped 2026-09-09 |
| v1.4 | 7 | 41 | Shipped 2026-09-12 |
| v1.5 | 7 | 39 | All phases executed 2026-09-17 (7/7 phases closed, 39/39 plans complete) — audit/complete/cleanup next |

**Recent Trend:**
- v1.4 ran 2026-09-09 → 2026-09-12 (4 days, 7 phases). v1.5 Phase 36 (2 plans) completed 2026-09-12, same
  day as v1.5's own kickoff. Phase 37 (7 plans) closed same-day as it started, 2026-09-13. Phase 38 plan 01
  (companion fixture infrastructure) completed 2026-09-13, ~20 min. Phase 38 plan 02 (JVM-ABI facts
  plumbing) completed 2026-09-14, ~90 min (spanning two account rate-limit interruptions). Phase 38 plan 03
  (COMPANION-01 field-backed accessor) completed 2026-09-14, ~50 min. Phase 38 plan 04 (COMPANION-02
  alternate-name member) completed 2026-09-14, ~70 min. Phase 38 plan 05 (real-http4k rung-3 convergence)
  completed 2026-09-14, ~90 min. Phase 38 plan 06 (CLOSING: full blanket gate on both matrix legs + gate
  evidence + COMPANION-01/02 tick) completed 2026-09-14 — Phase 38 closed two days after it started, all 6
  plans across two sessions. Phase 39 plan 01 (emitter generalization) completed 2026-09-14, ~35 min. Phase
  39 plan 02 (mapper gate relaxation + synthetic fixture rung-3) completed 2026-09-14, ~80 min. Phase 39
  plan 03 (real kotlinx-datetime rung-3, both legs) completed 2026-09-15, ~4 min of active execution
  (resuming an already-diagnosed plan). Phase 39 plan 04 (CLOSING: frozen-boundary proof + gate evidence +
  DEFAULTBRIDGE-01 tick, full blanket-gate re-sweep explicitly deferred to milestone-end per user direction)
  completed 2026-09-16 — Phase 39 closed across three sessions spanning 2026-09-14 through 2026-09-16. Phase
  40 plan 01 (foundational spike + permanent `varargFixture` infrastructure) completed 2026-09-16. Phase 40
  plan 02 (generic `kotlin.Array<T>` representability) completed 2026-09-16, ~6 min. Phase 40 plan 03
  (`KValueParam.varargElementType` extraction plumbing, executed concurrently with 40-02, zero file
  overlap) completed 2026-09-16, ~45 min. Phase 40 plan 04 (`scala.<repeated>[T]` TASTY pickling + mapper
  last-parameter marking, re-planned against `VERDICT: C`/Plan B) completed 2026-09-16, ~55 min, 3 TDD
  tasks (RED then GREEN each). Phase 40 plan 05 (forwarder Seq->Array bridge + synthetic rung-3 GREEN
  proof, re-planned against `VERDICT: C`/Plan B) completed 2026-09-16, ~25 min, 3 tasks. Phase 40 plan 06
  (real http4k `routes(vararg ...)` proof, SC1/SC2 rendered PARTIAL against the measured overload-collision
  blocker, SC3/SC4 PASS) completed 2026-09-16, ~75 min, 2 tasks. Phase 40 plan 07 (CLOSING: gate evidence,
  frozen-boundary attribution -- 11 engine `src/main` files, exactly matching this phase's own post-re-scope
  expectation -- and the VARARG-01 bookkeeping call, left Pending per the measured SC1/SC2 PARTIAL) completed
  2026-09-16, ~35 min, 3 tasks — Phase 40 closed same-day as plan 40-06, all 7 plans across a single
  continuous multi-session execution spanning 2026-09-16. Phase 40 gap-closure plan 08 (SPIKE, VERDICT
  positive) completed 2026-09-16. Phase 40 gap-closure plan 09 (TASTY-emission half) completed 2026-09-16.
  Phase 40 gap-closure plan 10 (runtime-backing half: disambiguated facade renaming + a permanent synthetic
  `merge(...)` rung-3 GREEN proof, both matrix legs) completed 2026-09-16, ~40 min, 2 tasks. Phase 40
  gap-closure plan 11 (CLOSING: real http4k SC1/SC2 re-measurement, now hard-asserted and PASSING both
  matrix legs; non-regression sweep; VARARG-01 bookkeeping call) completed 2026-09-16, ~50 min, 3 tasks —
  Phase 40 now FULLY closed, all 11 plans (7 original + 4 gap-closure) across a single continuous
  multi-session execution spanning 2026-09-16. Phase 40.1 plan 01 (wave 1, mechanism half: `SuperCtorArg` +
  `moduleClass`'s N-argument super-init emission, TDD) completed 2026-09-16, ~20 min, 2 tasks. Phase 40.1
  plan 02 (wave 2, decision half: `resolveSuperInit`'s third, getter-sourced tier, TDD) completed
  2026-09-16, ~15 min, 2 tasks. Phase 40.1 plan 03 (wave 3, real http4k rung-3 proof: derived `Query$`
  `super_class` measured `BiDiLensSpec`, real JVM execution returning `"query"`, both matrix legs, plus a
  non-regression sweep) completed 2026-09-16, ~30 min, 2 tasks. Phase 40.1 plan 04 (CLOSING: gate evidence
  with three PASS verdicts, commit-attributed two-file frozen-boundary disclosure, QUERYFACADE-01
  bookkeeping call, ROADMAP/STATE bookkeeping plus a Rule-1 staleness fix to the v1.5 milestone-summary
  paragraph) completed 2026-09-16, ~15 min, 2 tasks — Phase 40.1 closed same-day as it started, all 4 plans
  in a single continuous session. Phase 41 plan 01 (Wave-0 spike + full workaround sweep) completed
  2026-09-16, ~25 min, 3 tasks. Phase 41 plan 02 (SC1/SC2/SC3 swap wave) completed 2026-09-17, ~30 min, 2
  tasks. Phase 41 plan 03 (SC4/SC5 wave, both verdicts RED, honest PARTIAL) completed 2026-09-17, ~7 min, 2
  tasks. Phase 41 plan 04 (verify.sh + README wave, both matrix legs proven green) completed 2026-09-17,
  ~25 min, 3 tasks. Phase 41 plan 05 (CLOSING: milestone-end blanket gate both legs green 268c/1800t/0f,
  gate evidence SC1-3 PASS/SC4-5 PARTIAL, commit-attributed frozen-boundary proof, EXAMPLE-02 left
  honestly Pending per plan 40-07's own precedent, two NEW engine findings named and routed forward) spanned
  multiple session resumes (interrupted mid-blanket-gate twice, resumed each time from the last-confirmed
  step) and completed 2026-09-17, 3 tasks — **Phase 41 CLOSED, all 5 plans, v1.5's own 7th and final phase
  complete.**

*Updated after each plan completion*
| Phase 40 P05 | 25min | 3 tasks | 10 files |
| Phase 40 P06 | 75min | 2 tasks | 4 files |
| Phase 40 P07 | 35min | 3 tasks | 6 files |
| Phase 40 P11 | 50min | 3 tasks | 8 files |
| Phase 40.1 P01 | 20min | 2 tasks | 3 files |
| Phase 40.1 P02 | 15min | 2 tasks | 2 files |
| Phase 40.1 P03 | 30min | 2 tasks | 5 files |
| Phase 40.1 P04 | 15min | 2 tasks | 4 files |
| Phase 41 P01 | 25min | 3 tasks | 5 files |
| Phase 41 P02 | 30min | 2 tasks | 2 files |
| Phase 41 P03 | 7min | 2 tasks | 2 files |
| Phase 41 P04 | 25min | 3 tasks | 5 files |
| Phase 41 P05 | see SUMMARY (spanned multiple session resumes) | 3 tasks | 9 files |
| Phase 74 P03 | ~40min | 2 tasks | 3 files |
| Phase 74 P04 | ~50min | 2 tasks | 5 files |
| Phase 114 P02 | 15min | 2 tasks | 4 files |

## Accumulated Context

### Roadmap Evolution

- Phase 40.1 inserted after Phase 40 (2026-09-16): Query$ Facade Supertype Fix (URGENT). Phase 37-04's own
  finding (a real, measured JVM `VerifyError` on the derived `org/http4k/lens/Query$` module-facade, routed
  to Phase 41 "for scoping" with no owning fix) blocks Phase 41's own SC5 Lens-API acceptance target
  (`Query.string()`) — Phase 41 is examples-only/zero-engine-changes by its own frozen boundary, so it
  cannot fix an engine defect itself. 40.1 closes that gap first; Phase 41's "Depends on" line updated to
  include it.

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- Plan 67-02 (2026-09-30): calling from Scala into a plain (non-Kettle-derived) Kotlin `object`/data class
  requires two explicit steps Kotlin source does implicitly: (1) an ordinary (non-`@JvmStatic`) `object`
  member is an INSTANCE method, not a static forwarder — write `Object.INSTANCE.member(...)`, confirmed via
  `javap` on `dev.kettle.testkit.ScalaOracle`; (2) a data class's properties are only reachable via their
  real JVM getters (`.getSuccess`/`.getOutput`, not `.success`/`.output`), confirmed via `javap` on
  `ScalaCompileResult`. Also: reusing a shared test-compiler oracle's isolated classpath from a NEW module
  must feed it that module's MAIN (not TEST) source set's runtime classpath if the module's own test
  dependencies (here `kettle-testkit` -> `tasty-query`) carry a DIFFERENT version of the oracle's own
  compiler/library jars — mixing versions produced a real `dotc` "package and object with same name: caps"
  crash on the 3.3.8 leg. Also: `FlowKt.onEach`'s `Function2` argument needs an explicit cast to the exact
  wildcard-matching type (`Function2[? >: T, ? >: Continuation[? >: Unit], ?]`) when called from an
  extension method's own abstract type parameter, not a cast on the return value as originally anticipated.
  Binding for `67-03` and any future Scala test file calling into plain Kotlin objects/data classes or
  reusing `ScalaOracle`.
- Plan 67-01 (2026-09-30): a Scala extension method must NEVER share a name with a REAL Kotlin interface
  member (confirm via `javap` first) — Scala 3 resolves a dot-call against any real member of the requested
  name FIRST and never falls back to extension search for that name on that receiver, regardless of whether
  the real member's arity fits the call. `kotlinx.coroutines.flow.Flow<T>.collect` is a real abstract
  interface member, so the plan's own originally-chosen extension name `collect` was permanently unreachable
  by dot syntax once written; renamed to `collectFlow` and confirmed working both Scala legs. `launch`/
  `async` (Phase 66) were safe under identical naming only because they are themselves Kotlin-stdlib
  top-level extension functions with no real member of that name on `CoroutineScope`'s own interface — not
  because of any arity-based disambiguation as Phase 66/67's own planning assumed. Binding for `67-02`'s own
  `Flow` operator wrapper naming.
- v1.5 scope confirmed 2026-09-12 (locked during v1.4 close-out, reconfirmed at `/gsd:new-milestone`
  time): fix the five real, still-open engine gaps navigated around in `examples/consumer-showcase`
  during v1.4, plus two closely-related already-diagnosed items (LENS-01, FBOUND-01), then rewrite
  `examples/consumer-showcase` to remove every workaround.
- Phase 36 (ROBUST-01) lands first, ahead of any other fix — de-risks every subsequent phase by turning
  a throwing derivation unit into a graceful skip.
- Phase 37 batches LENS-01 + FBOUND-01 (same pickler/erasure territory); Phase 38 batches COMPANION-01 +
  COMPANION-02 (suspected shared root cause); Phase 39 (DEFAULTBRIDGE-01) and Phase 40 (VARARG-01) are
  each independent root-cause investigations; Phase 41 is the milestone's closing acceptance phase.
- Plan 37-01 (2026-09-13): `primaryConstructor`'s call site deliberately keeps `owner = null` while only
  `defDef` receives the real enclosing owner — a class is not its own enclosing class, and
  `ctorTypeParamLabels` already resolves a class's own-type-parameter self-references before `typeRef`'s
  owner branch is ever reached. This asymmetry was deliberate and load-bearing for plan 37-02's re-point
  (see below — RESOLVED).
- Plan 37-02 (2026-09-13): `PerUnitEmissionRobustnessTest`'s regression trigger re-pointed from
  `LensInjector.inject`'s METHOD type parameter `R` (fixed by 37-01, no longer throws) onto
  `LensInjector`'s own CLASS type parameter `IN` (still throws via `primaryConstructor`'s `owner = null`
  path). `injectDanglingTypeParameterBound` (the method-scoped forging helper) was deleted, not kept
  dead, once its only call site was replaced. `primaryConstructor`'s `owner = null` is now an explicitly
  documented, load-bearing dependency of ROBUST-01's only regression coverage — a future phase that also
  threads a real owner through `primaryConstructor` will correctly make this fixture's `skipped`
  assertions fail loudly again, per the refreshed STALENESS MARKER in
  `PerUnitEmissionRobustnessTest.kt`'s own class KDoc.
- Plan 37-03 (2026-09-13): the mapper's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (Phase 31's stopgap) is
  fully removed, along with its entire `enclosingClassTypeParamNames` threading mechanism (confirmed zero
  surviving readers by grep + compile-guided removal) — nothing narrower was left in place, matching the
  plan's own RECOMMENDED full-deletion option. The `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`
  enum entry itself is retained, unused, per `UnsupportedFeature.kt`'s own retained-but-unused convention
  (do not delete it in a future plan). `Http4kConsumerProofTest`'s real-http4k assertion now requires an
  EMPTY refusal set plus a positive anti-vacuity check that `LensExtractor`/`LensInjector`/`BiDiLens` still
  emit real `.tasty` — a future regression in either direction (refusal reappears, OR the types silently
  stop deriving) will fail this test.
- Plan 37-04 (2026-09-13): Rung D (real JVM execution) is measured but deliberately NOT asserted by the
  permanent regression test — it is blocked by two real, distinct, non-LENS-01 gaps found by extracting and
  `javap`-ing the actual derived jar (not just reading the surface diagnostic): a new, unnamed `Query$`
  module-facade supertype-backing defect (no existing v1.5 requirement ID covers it — `Query$`'s real
  `super_class` is `java/lang/Object`, not `BiDiLensSpec`, despite the `.tasty` signature typechecking it as
  one), and COMPANION-02 (`Request.create(...)`, the exact shape REQUIREMENTS.md's own `Response.create(...)`
  example names, absent from the derived `Request$` facade which only forwards `invoke`/`apply`). Both are
  named explicitly in the permanent test's own KDoc and in `evidence/37-04-lens-rung3-scala-3.8.4.txt` for
  Phase 38/41 to pick up — carried forward, not silently dropped.
- Plan 37-05 (2026-09-13): `descriptorOf`/`methodDescriptor`'s new `typeParamBounds` parameter is threaded
  into ONLY `RuntimeBackingSpec`'s module-facade method-forwarder call site — the three ctor-descriptor call
  sites and `JvmErasure.overloadKey` (the DEFARG-02 collision guard) deliberately keep the empty-map
  default, per 37-RESEARCH.md's own "Anti-Patterns to Avoid" (do not widen speculatively). The
  non-recursion rule (`descriptorOf(bound, emptyMap())` on the inner recursive call, never threading the
  original map through) is a STRUCTURAL guarantee, not merely a tested one — plan 37-06 relies on this when
  narrowing the mapper's own `FBOUNDED_METHOD_TYPE_PARAMETER` refuse.
- Plan 37-06 (2026-09-13): `KotlinToScala3Mapper.mapTypeParam`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard
  gained exactly one condition, `remainingBounds.size > 1` — narrowed, never deleted, per 37-RESEARCH.md's
  own Pitfall 2. Resolved 37-05's flagged `Scala3TypeMapping.BUILTINS` gap
  (`kotlin.Comparable -> java.lang.Comparable`) as a plan-authorized prerequisite fix, kept as its own
  separate commit (`bd60b5f`) from the guard-narrowing commit. The real Scala consumer in
  `FBoundAcceptanceTest` calls `maxOf[java.lang.Integer](3, 7)`, not `maxOf[Int](3, 7)` — `scala.Int` is
  never itself a subtype of `java.lang.Comparable[Int]` (only boxed `java.lang.Integer` is), a real,
  pre-existing Scala 3 fact confirmed by a standalone `dotc` probe, unrelated to Kettle.
- Plan 37-07 (2026-09-13, CLOSING): SC2 ("A Scala 3 consumer constructs and invokes http4k's typed `Lens`
  API ... compiling and executing on a real JVM") is rendered `PARTIAL`, not `PASS` — the compile-time rung
  (including SC2's own named `Query.string()`/`Path.of()` construction) is fully proven on both matrix
  legs, but real JVM execution is blocked by two OTHER, precisely root-caused, non-LENS-01/FBOUND-01 gaps
  (37-04's own findings: an unnamed `Query$` module-facade supertype-backing defect, and COMPANION-02).
  LENS-01 itself is still fully Validated — its own criterion is SC1, which PASSED outright — this PARTIAL
  belongs to SC2, a broader ROADMAP criterion that spans requirement boundaries. The frozen boundary is SIX
  `src/main` files, not five: `Scala3TypeMapping.kt`'s single `BUILTINS` row (37-06's own plan-authorized
  prerequisite fix) sits outside this plan's own `<interfaces>`-block-enumerated five, named explicitly
  rather than silently folded in or omitted. Also corrected two pre-existing ROADMAP.md staleness bugs
  found while updating the Progress table for Phase 37's own close (Phase 36's row still showed "1/2 In
  Progress" despite closing 2026-09-12; the v1.5 milestone-summary paragraph still read "0/6 phases, 0
  plans complete" after Phase 36 had already shipped) — both are Rule-1 bug fixes (the table and its own
  Phase Details section directly disagreed), not scope creep.
- Phase 38 planner-level decisions (locked 2026-09-13, executed 2026-09-13/14): one shared
  `JvmSignatureFacts` plumbing pass (plan 38-02) lands as TWO narrow, independently-testable consuming
  changes rather than one combined COMPANION-01/02 fix — `CompanionFieldRuntimeBacking.kt` (38-03) and the
  `KotlinToScala3Mapper.mapFunction` alternate-name-member emission (38-04) each build on the same fact
  fields but ship as separate plans with their own rung-3 proofs. A getter-less `@JvmField`-hoisted
  companion accessor rides inside the EXISTING `MODULE_FACADE` `RuntimeBackingSpec` rather than a new
  `RuntimeBackingKind` — resolves `38-RESEARCH.md`'s own Open Question 1. The new JVM-ABI fact fields
  (`jvmGetterName`/`jvmFieldName`/`jvmMethodName`) are metadata-path-only by design; `IrModuleExtractor`
  stays at `null` defaults — resolves Open Question 2, deliberate not deferred-by-oversight. The
  metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload and the `Query$` module-facade
  `super_class` defect are BOTH deliberately out of Phase 38's own scope from the planning stage onward —
  the former is structurally DEFAULTBRIDGE-01's (Phase 39) territory (needs bytecode-level `@JvmOverloads`
  detection, not `KmFunction`/`KmProperty` metadata), the latter is a structurally different root cause
  (`resolveSuperInit`'s silent `Object` fallback vs. COMPANION-01/02's "wrong target name from source-level
  info" pattern) sharing only a source file with `ModuleFacadeRuntimeBacking.kt`, routed to Phase 41.
- Plan 38-02 (2026-09-14): `KModuleNormalizer.kt` (a `kettle-compiler-plugin` TEST file, not in this plan's
  own `files_modified` list) was fixed as an in-scope Rule-1 auto-fix — the new JVM-ABI fact fields made the
  IR-vs-metadata differential-test harness's full structural-equality check fail on the KNOWN, DELIBERATE
  metadata-path-only asymmetry; both sides are nulled before comparison, mirroring the harness's existing
  `KSourceLocation.line` tolerance for the same underlying reason.
- Plan 38-03 (2026-09-14): the rung-3 test deliberately avoids `ConsumerJarOracle.assertRoundTrips` (which
  hard-requires an empty `derived.skipped`) since the `companionFixture` jar's `Envelope` companion still
  carried the COMPANION-02 gap at that point in the phase (fixed by 38-04, a later plan) — `compileAgainst`
  + `run` used directly instead, with a targeted assertion scoped to the `getREADY`/`getDONE` skip shape
  only.
- Plan 38-04 (2026-09-14): the alternate-name member (`fn.jvmMethodName?.let { forwarders +=
  primary.copy(name = it) }`) is deliberately NOT gated on `fn.isOperator` — `@JvmName` divergence is
  independent of the operator modifier, pinned by a dedicated non-operator negative control. No new
  `Forwarder`/`OperatorAlias` field was needed — both already had a name-vs-real-target split
  (`hostName`/`realMethodName`) from FIDELITY-10/22-02; the fix is a one-line `?: <fallback>` on each.
- Plan 38-05 (2026-09-14): both new real-http4k probes read `Status`/`Response` members via Kettle's
  idiomatic Scala property spelling (`.code`/`.description`/`.status`), never the raw compiled JVM getter
  names (`getCode()`/`getStatus()`) — confirmed via `javap` on the real jar and via `CompanionFixtureTest`'s
  own precedent. The COMPANION-02 invoke-skip filter matches only the exact pre-fix shape
  (`"Response$Companion.invoke("`/`"Request$Companion.invoke("`, open paren included), not a blanket
  `contains("invoke")` check — avoids false-positively failing on the unrelated, already-routed
  DEFAULTBRIDGE-01 `invoke$default(...)` skips genuinely still present in `d.skipped`.
- Plan 38-06 (2026-09-14, CLOSING): all four ROADMAP Phase 38 success criteria render `PASS` — no `PARTIAL`
  this time, unlike Phase 37's own SC2. The frozen boundary is SEVEN `src/main` files, identical to the
  plan's own pre-stated `<interfaces>`-block expected shape (no divergence to explain, unlike 37-06's/
  37-07's own `Scala3TypeMapping.kt` sixth-file finding) — three of the seven sit beyond ROADMAP's own
  narrower two-module frozen-boundary EXPECTATION (`MetadataMemberExtractor.kt`/`KotlinDecls.kt`/
  `Scala3Tree.kt`, all 38-02's own plan-authorized addition, plus `CompanionFieldRuntimeBacking.kt`, 38-03's
  own new sibling file), named explicitly per this project's own convention. `deferred-items.md` (created by
  38-04) gained a fourth entry (the stale `kettle.companionEvidence.dir`/`kettle.dataObjectEvidence.dir`
  regeneration hazard, recurring on every plan from 38-02 onward) plus a closing line marking the file
  complete as of Phase 38's close.
- Phase 39 planner-level decision (locked 2026-09-14, executed 2026-09-14/15): the mapper's default-overload-
  synthesis gate (`KotlinToScala3Mapper.mapFunction`) is relaxed from `receiverParam == null` to
  `receiverParam == null || jvmOwnerIsStatic` — NOT to `|| true` unconditionally. `jvmOwnerIsStatic` is
  hardcoded `true` at exactly one call site (`mapFile`'s own top-level-function walk) and `false` at the
  other four (class/enum/companion member functions), so the relaxed gate admits exactly the measured target
  shape (a top-level/file-facade extension function with a trailing default parameter, the real
  `kotlinx-datetime` `atStartOfDayIn`/`toInstant` shape) while deliberately continuing to exclude the
  unmeasured class/object/companion-member-extension-function shape. The emitter-side half needed its own
  generalization first (plan 39-01, `DefaultReceiverSource.LOAD_LEADING_PARAM`) — the mapper gate alone would
  have synthesized a reduced-arity overload the emitter then mis-shaped (loading `this`/`GETSTATIC` instead
  of the extension receiver's own leading parameter), per 39-RESEARCH.md's own root-cause analysis.
- Plan 39-01 (2026-09-14): `OperatorAliasRuntimeBacking.emitBody`'s own receiver `when` also switches on the
  shared `DefaultReceiverSource` enum and is compiler-enforced exhaustive; adding `LOAD_LEADING_PARAM` broke
  its compilation even though the plan's own interfaces block only called out `RuntimeBackingSpec.kt`'s
  sidecar `when`-expressions. Fixed inline (Rule 3, blocking issue): a documented `error(...)` branch, since
  an `OperatorAlias` can never actually carry `LOAD_LEADING_PARAM` in practice (22-02's own
  `extensionOperatorAliasForwarders` already routes extension operators through the ordinary `Forwarder`
  shape instead).
- Plan 39-02 (2026-09-14): a real Scala 3 dot-syntax call to a top-level Kotlin extension function needs an
  explicit `import <pkg>.<methodName>` in scope — standard Scala 3 extension-method resolution (an extension
  member outside the receiver's own companion object is never found via bare dot-syntax without an import),
  re-confirmed here for `kettle.defaultbridge.describe`, matching this project's own prior
  `ExtensionContextParamProofTest` finding for an unrelated fixture (`kettle.extctx.doubled`) — not a Kettle
  representability gap. Large, unrelated, concurrent, user-authorized commits (a comment de-slop pass, and a
  bigger if/else-to-when control-flow refactor spanning `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`) landed on `master` during this plan's own execution window, widening the raw
  `git diff --name-only` frozen-boundary check well beyond this plan's own three-file scope — confirmed
  neither commit touches production logic this plan is responsible for beyond restyling files 39-01/39-02
  themselves already legitimately modified, every one of this plan's own tests (including the rung-3 E2E
  proof) re-run AFTER the refactor landed and stayed green.
- Plan 39-03 (2026-09-15): deliberately did NOT add a dedicated `localDateTimeToInstant` exercise
  (39-RESEARCH.md's own Open Question 3 cheap-widening suggestion) — out of scope per this plan's own literal
  Task 1 action (which names only `atStartOfDayIn`/`toInstant`), named explicitly rather than silently
  skipped, since the fix mechanism is general and the two exercised targets already prove it. The same
  concurrent-commit widening 39-02 found continued into this plan's own execution window; re-confirmed as
  NOT caused by this plan's own two commits (`38f3a344`/`2f45cc69`), which touch zero `src/main` files.
- Plan 39-04 (2026-09-16, CLOSING): a PRIOR execution attempt of this plan was mid-flight through Task 1's
  own full blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun
  na koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone),
  explicitly redirecting this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5
  full rerun covering Phases 39/40/41 together, rather than re-running it now — the first v1.5 closing plan
  to depart from Phase 36/37/38's own "always re-run the full gate at closing time" precedent, done openly
  (deferred-items.md's own third entry) rather than silently. The frozen-boundary proof could not reproduce a
  literal narrow `git diff --name-only` emptiness on the three ROADMAP-named conditional modules (already
  widened by 39-02/39-03's own concurrent-commit finding, now further widened by ~70 additional commits from
  an independent repo-wide cleanup initiative spanning this whole phase's execution window) — resolved by
  commit-level attribution instead: exactly two commits (`bbbc0e7c`, `bdd27331`) carry DEFAULTBRIDGE-01's own
  semantic fix logic, confirmed by per-commit `git show --stat` plus a fresh `grep -n` re-confirmation that
  the gate line and `LOAD_LEADING_PARAM`'s wiring are both still present verbatim in `HEAD`.
- Phase 40 planner-level decision (spike-driven, locked 2026-09-16 mid-phase): plan 40-01's own foundational
  spike settled `VERDICT: C` — dotc erases a `scala.<repeated>[T]` parameter learned ONLY from
  Kettle-written `.tasty` to `scala.collection.immutable.Seq`, never a raw JVM array, on every arm that
  reached a valid call site, and Kettle's own forwarder classfile carrying `ACC_VARARGS` makes ZERO
  difference to that erasure decision (Arm D, byte-identical `NoSuchMethodError` with or without the flag —
  `ACC_VARARGS` is deliberately never set anywhere in `kettle-tasty-emitter/src/main`, confirmed by an empty
  `grep -rn`). This forced plans 40-04 through 40-07 to be RE-PLANNED against PLAN B before execution
  continued (commit `810f7dbf`): keep the TASTY-side `<repeated>[T]` pickling for `T*` call-site SYNTAX, but
  move the array/Seq ABI bridging into Kettle's own already-controlled module-facade forwarder body instead
  of relying on any classfile-level flag or a raw-array call site dotc was never going to produce.
- Plan 40-02 (2026-09-16): `kotlin.Array<T> -> Scala3TypeRef.array(element)` is generalized in
  `Scala3TypeMapping.toScala3` at ANY position (parameter, return, field, type argument) — not gated to the
  vararg position specifically — since PLAN B's own forwarder-side `Seq -> Array[T]` conversion needs
  `kotlin.Array<T>` to be a representable TYPE regardless of which pickling approach the downstream
  vararg-specific plans eventually took, and a plain (non-vararg) `Array<T>`-typed parameter/return is
  equally real Kotlin surface with no reason to stay unrepresentable.
- Plan 40-04 (2026-09-16): the PICKLED type (`scala.<repeated>[T]`, what dotc's own `T*` call-site
  typechecking sees) and the DESCRIPTOR-bearing host type (`scala.Array[T]`, what
  `RuntimeBackingSpec`/`JvmDescriptors` still use for the real, unmodified kotlinc method's own descriptor)
  are DELIBERATELY split at `Scala3TreePickler.defDef` — only the pickled tpt is swapped, `Scala3Param.type`
  itself stays the `scala.Array[T]` mapping. A non-last vararg, a value-class-erased vararg, and a
  primitive-element vararg (`kotlin.IntArray` etc.) are all refused via the existing, previously
  one-off-only `UnsupportedConstruct.OTHER` category rather than minting three new enum rows.
- Plan 40-05 (2026-09-16): the module-facade forwarder for a vararg method DECLARES the Seq-shaped
  descriptor dotc's own erasure actually calls with (`Forwarder.descriptor`), while separately carrying the
  real host's own array-shaped descriptor (`Forwarder.hostDescriptor`) for the `INVOKESTATIC`/`INVOKEVIRTUAL`
  to kotlinc's real, unmodified method — the two fields are guarded by an `init` invariant so they can never
  fall out of sync. The forwarder body converts `Seq -> Array[T]` itself (`size`/`ANEWARRAY`/`copyToArray`),
  javap-confirmed against the real `scala-library` jar. `resolveVarargDescriptorCollisions` reverts BOTH
  forwarders to their array descriptors when Seq-shaping would collapse two same-named vararg overloads onto
  one identical descriptor (the exact shape SC1/SC2 later measured firing for real against http4k) — a
  correctness-preserving fallback (no silently-broken bytecode ships) whose own DOWNSTREAM consequence
  (plan 40-04's mapper is not aware of this later, emitter-time collision decision) plan 40-06 then measured
  as VARARG-01's own residual PARTIAL, not a flaw in the fallback rule itself.
- Gap-closure wave (planned 2026-09-16 via `/gsd:plan-phase 40 --gaps` against `40-VERIFICATION.md`, commit
  `eeeddbb8`): four more plans (40-08..40-11) pursue option (a) — `@targetName`-based JVM-name
  disambiguation, keeping real `T*` syntax on BOTH colliding overloads under two distinct real JVM names.
  Option (b) (mapper-time fallback to plain `Array[T]`, no `T*`) is deliberately rejected — it links but
  loses `T*` sugar, which SC1/SC2's own literal wording ("not a fully-qualified non-vararg overload
  workaround") forbids. Plan 40-08 is a pure measurement spike (writes zero `src/main`); only if its VERDICT
  is positive do plans 40-09/40-10 proceed, and only plan 40-11 (closing) ticks VARARG-01, and only if real
  http4k execution then actually passes.
- Plan 40-08 (2026-09-16, gap-closure wave 1, SPIKE): VERDICT: `@targetName` WORKS across separate
  compilation, measured (not assumed) on both Scala 3 matrix legs — real dotc accepts two same-source-named
  vararg overloads erasing to an identical `Seq` descriptor when annotated with distinct `@targetName`
  values, emits those literal strings as the real JVM method names, a separately-compiled consumer resolves
  both by argument type and calls both real names, and real JVM execution returns the value only correct
  per-overload dispatch produces. `DerivedTastyLoadSweep.readTasty` was lifted from a private field to an
  `internal` function so the new `TargetNameSpikeTest` reuses the same reflective `TastyPrinter` invocation
  mechanism rather than a second copy — the only file besides the new test class this plan touched, and it
  is a `kettle-testkit` test-infrastructure file, not `src/main`. VARARG-01 deliberately NOT ticked (this
  plan gates 40-09/40-10, it is not VARARG-01's own closing plan).
- Plan 40-09 (2026-09-16, gap-closure wave 2, TASTY-emission half): `VarargOverloadDisambiguation` lives at
  the `kettle-tasty-emitter` module ROOT (`dev.kettle.emitter`), not inside `dev.kettle.emitter.pickle` or
  `dev.kettle.emitter.classfile`, specifically so neither of those two packages has to depend on the other
  to share the one decision both need — resolves the plan's own stated design constraint with no new
  inter-package dependency edge. The pickled `@targetName` annotation shape needed NO adjustment from the
  plan's own sketch (modeled on the pre-existing `annotation`/`constructorApply` pair): the one difference
  visible in plan 40-08's own captured reference dump — real scalac's OWN printer showing an `IDENTtpt`
  wrapper on the ctor's first NEW-target occurrence and a `SHAREDtype` address back-reference on the second
  — is real dotc's own address-compression choice on ITS OWN output, not a TASTY grammar requirement; Kettle
  never writes `SHAREDtype`/`TYPEREFsymbol`/`TERMREFdirect` back-references at all (this pickler's own
  invariant 1), so the existing "write the referenced node out again by name" convention already produces
  bytes a real `dotc` reader accepts unchanged — confirmed directly by Task 3's own real-`dotc` round trip,
  not merely assumed. `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-compiler-plugin`/
  `kettle-testkit` are all untouched (frozen boundary confirmed via `git diff --name-only` against the
  pre-plan commit) — every change lives inside `kettle-tasty-emitter`. VARARG-01 deliberately NOT ticked
  (this plan closes only the TASTY-emission half; plan 40-10 owns the runtime-backing half, and only plan
  40-11, closing, makes the VARARG-01 bookkeeping call).
- Plan 40-10 (2026-09-16, gap-closure wave 3, runtime-backing half): the rename decision is wired into
  ONLY `facadeForwarders`' ordinary-forwarder construction site (`methodForwarders`) — `defaultForwarders`/
  `operatorAliases`/`valueForwarders`/`fieldForwarders` never consult `VarargOverloadDisambiguation
  .targetNames` at all, a structural (not merely tested) guarantee confirmed by a dedicated operator-alias
  test rather than left as a code comment, per the plan's own explicit instruction. Computing
  `targetNames` EAGERLY, once per object from the full unfiltered member list (required so the pickler and
  this forwarder never disagree), surfaced a real, pre-existing latent bug: `VarargOverloadDisambiguation
  .descriptorsOf` can throw for a method whose type is not descriptor-representable, and unlike the
  per-forwarder `runCatching` sites that already tolerated this, the new eager, whole-object call had no
  such guard — broke a pre-existing negative-control test, fixed inline (Rule 1/3) by wrapping each
  `descriptorsOf(def)` call inside `targetNames` in its own `runCatching`. This same latent gap already
  existed, unexercised, in `Scala3TreePickler.pickleObject`'s own identical eager call (added by 40-09) —
  not fixed there in this plan (out of this plan's own file scope), named here for a future plan to pick up
  if a colliding-vararg-adjacent unrepresentable-type method is ever measured against it.
- Plan 40-11 (2026-09-16, gap-closure wave 4, CLOSING): confirms the planning-stage decision above — option
  (a) (`@targetName`-based JVM-name disambiguation) is the mechanism that actually shipped and was measured
  to work against real, unmodified http4k-core:6.58.0.0, both matrix legs; option (b) (mapper-time fallback
  to plain `Array[T]`, no `T*` sugar) was never built, per the same rejection reasoning recorded at planning
  time. This plan's own new decision: when the first-chosen execution observable
  (`RoutingHttpHandler.invoke(Request).status.code`) hit a real, separate, non-VARARG-01 gap
  (`IncompatibleClassChangeError` reading `.status` off a value returned through a THREE-type-parameter
  generic class's own `invoke(Request): R`), the plan did NOT attempt to diagnose or fix that gap (Rule 4 —
  a genuinely different generics-substitution mechanism, out of this plan's own `@targetName`-disambiguation
  scope) and instead switched the observable to `RoutingHttpHandler.getRoutes().size()`, a value that still
  only a correctly Seq-to-array-bridged, correctly-dispatched vararg call can produce, without routing
  through the generic `invoke()` return type at all. The new gap and a separate, confirmed-unrelated
  `TargetNameSpikeTest` cross-module Gradle-parallelism flake (found during the non-regression sweep) are
  both named in `deferred-items.md` rather than chased further.
- Plan 40.1-01 (2026-09-16, wave 1, mechanism half): `ClassFileEditor.moduleClass`'s old
  `require(superInitDescriptor == "()V" || superInitDescriptor == DEFAULT_CONSTRUCTOR_MARKER_DESC)` guard is
  RE-EXPRESSED as a structural descriptor-agreement check (`superInitArgs.map { it.descriptor }` must equal
  `Type.getMethodType(superInitDescriptor).argumentTypes.map { it.descriptor }`), never weakened — this is
  what lets the pre-existing marker/plain-`()V` shapes and the new arbitrary-arity shape share one mechanism
  without losing the original "never emit a `super()` call that cannot link" guarantee. One fresh
  `GETSTATIC host.INSTANCE` per argument (not a single load plus `DUP`/`SWAP`), per 40.1-RESEARCH.md's own
  explicit recommendation. `resolveSuperInit`'s marker branch now builds an explicit
  `SuperCtorArg.ConstNull(...)` rather than special-casing `ACONST_NULL` at the `moduleClass` call site —
  its resolution LOGIC (which branch fires, in what precedence) is untouched, confirmed by the pre-existing
  Arrow `Option`/`None` test staying green with zero changes. Getter-matching / host-scanning (deciding
  WHICH `SuperCtorArg` plan to build for a given real parent) deliberately stayed out of this plan —
  `ClassFileEditor` remains the one ASM-only, policy-free file; plan 40.1-02 owns that decision.
- Plan 40.1-02 (2026-09-16, wave 2, decision half): `resolveSuperInit` gained a `rootInternalName` parameter
  rather than widening `readHostShape`/`HostShape`'s existing single-class, no-inheritance-walk contract —
  the new tier's superclass-chain walk is a genuinely different, root-relative, multi-class traversal.
  `getterSourcedSuperInit` is all-or-nothing per constructor: any one unmatched or ambiguous parameter
  declines the WHOLE tier back to `java.lang.Object`, mirroring this file's own pre-existing VALCLASS-01
  "0 or >1 candidates => decline" idiom, reused for BOTH the parent's own ctor-candidate count and each
  argument's own getter-candidate count. The candidate pool is built in two passes (collect the full ordered
  chain of class NAMES first, then scan every visited class's MEMBERS against that already-complete set) so
  a static `access$get*$p` bridge's own single parameter type can validate against the FULL chain, not just
  classes visited earlier in a single interleaved pass — matches the real
  `BiDiLensSpec.access$getSet$p(BiDiLensSpec)` shape where the accessor's declaring class and its own
  parameter's class are the same class. Measured (not merely assumed) that the plan's own RED prediction for
  both precedence tests didn't hold — they were already GREEN at HEAD, since marker/plain resolution is
  unconditional and independent of the third tier; recorded honestly rather than forced, per the plan's own
  explicit permission to do so.
- Plan 40.1-04 (2026-09-16, wave 4, CLOSING) locked two decisions for this phase's own gate: (a) the frozen
  boundary is TWO `src/main` files, not ROADMAP's planning-time one, because `ClassFileEditor.moduleClass`'s
  own `require(...)` guard and zero-or-one-argument `<init>` emission structurally could not call a
  multi-argument `super(...)` — the mechanism half HAD to land in `ClassFileEditor.kt` alongside
  `resolveSuperInit`'s decision half in `ModuleFacadeRuntimeBacking.kt`, exactly as `40.1-RESEARCH.md`
  predicted before any code was written; (b) `getterSourcedSuperInit`'s own third tier is deliberately
  type-matched, all-or-nothing, and single-level by design — a parameter that is ambiguous or unmatched
  declines the WHOLE tier back to `java.lang.Object` rather than fabricating a value, because `LensSpec`'s
  own `Intrinsics.checkNotNullParameter` would turn a fabricated `null` into an NPE inside the facade's own
  `<clinit>` rather than a safe, silent fallback. Both decisions are load-bearing for any future phase that
  touches either file.
- [Phase 114]: DEDUP-02: merged splitClassName preserving both the dot-qualified (type-ref) and bare (declaration) output shapes exactly, rather than collapsing them as the seeding audit assumed

### Pending Todos

None yet for v1.5 — see `.planning/todos/pending/` if any exist from prior milestones.

**Added (58-07, 2026-09-28):**
- The Scala-implementor `<name>$` static-forwarder gap (`58-GATE-EVIDENCE.md` SC1, `58-02-SUMMARY.md` New
  findings): a Scala class directly extending any Kotlin interface with a concrete member fails at runtime
  with `NoSuchMethodError: '...<name>$(<Host>)'` — pre-existing for every Kotlin interface, not specific to
  default arguments. Not yet assigned to a phase; worth routing to a future consumer-path/mapper phase.
- `scripts/blanket-gate.sh` removes a PASSing leg's own worktree before a closing plan can harvest its
  per-module JUnit XML (`KETTLE_GATE_KEEP_WORKTREES` defaults to `"0"`) — a real process gap for future
  closing-plan authors (`58-GATE-EVIDENCE.md` New findings #3): set `KETTLE_GATE_KEEP_WORKTREES=1` if a
  PASSing leg's own detailed per-module counts are wanted post-hoc.

**Added (59-05, 2026-09-28):**
- Future ground-truth spike candidate: a method-level facade/host descriptor split (the same mechanism
  `VarargOverloadDisambiguation` already uses) to bridge dotc's own lexicographic `erasedGlb` choice for
  all-interface bounds on OBJECT MEMBERS only (`59-GATE-EVIDENCE.md`, Structurally open) — could not help
  constructors or instance methods on kotlinc-compiled classes. Not yet assigned to a phase.
- `scripts/blanket-gate.sh` again removed both PASSing legs' worktrees before this closing plan could
  harvest per-module JUnit XML — the identical, still-unfixed process gap `58-GATE-EVIDENCE.md` New
  findings #3 already named (`59-GATE-EVIDENCE.md` New findings #2): set `KETTLE_GATE_KEEP_WORKTREES=1`
  ahead of the run, not after, if per-module XML is wanted post-hoc.

**Added (60-04, 2026-09-29):**
- A class-level F-bounded type parameter that is one of SEVERAL bounds (`class Ranked<T> where T :
  Comparable<T>, T : java.io.Serializable`-shaped) stays refused — no TASTY form has been measured for it
  yet (`60-GATE-EVIDENCE.md`, Structurally open #1). Not yet assigned to a phase.
- A class-level bound naming a SIBLING type parameter (`class Paired<A, B : Comparable<A>>`-shaped; real
  measured examples: http4k's `RoutingHandler.Self`/`TemplatedRoute.F`) stays refused — no TASTY form has
  been measured (`60-GATE-EVIDENCE.md`, Structurally open #2). Not yet assigned to a phase.
- A self-referencing class-level bound on a NESTED class has no fixture — the writer handles the outer
  class's own self-reference prefix shapes, but the prefix shape for a nested class's own self-reference is
  unmeasured (`60-GATE-EVIDENCE.md`, Structurally open #3). Not yet assigned to a phase.
- `scripts/blanket-gate.sh`'s own `.gate-worktrees/logs/*.log` reset is unconditional at the START of every
  invocation, regardless of `KETTLE_GATE_KEEP_WORKTREES` — a NEW variant of the already-disclosed
  `KETTLE_GATE_KEEP_WORKTREES` process gap (`58/59-GATE-EVIDENCE.md`): a multi-attempt gate run must copy
  attempt N's logs to a separate path BEFORE invoking attempt N+1, or lose them (`60-GATE-EVIDENCE.md`, New
  findings #2). Worth a small script fix (only reset a leg's own log files, or timestamp them) for a future
  tooling-hygiene phase.

**Added (61-07, 2026-09-29):**
- A DEEPER, TYPE-RESHAPING interface chain for A10's generic-bridge override-boxing fix (an intermediate
  interface that RE-BINDS the type parameter rather than passing it through by identity) remains
  genuinely unmeasured — only the two-level IDENTITY-PASSTHROUGH case was measured and fixed
  (`61-GATE-EVIDENCE.md`, Structurally open #3, `61-06-SUMMARY.md`'s own explicit finding). Not yet
  assigned to a phase; a future plan should measure the re-binding case explicitly before assuming it too
  is covered by the existing single-level `overriddenSymbols` walk.
- A genuine, deterministic, source-attributed bug in `kettle-gradle-plugin`'s own
  `ConsumerTransformCachingTest.kt` (foreign commit `a460f0a6`, unrelated to Phase 61): `--no-daemon` is
  appended AFTER the task-name vararg in `GradleRunner.withArguments(*args, "--stacktrace",
  "--no-daemon")`, so Gradle's own CLI parser treats it as an unrecognized task-level option for
  `:compileScala` and fails before the nested build starts — found by this gate's own real run
  (`61-GATE-EVIDENCE.md`, New findings #1). Not yet assigned to a phase; a one-line fix (move
  `--no-daemon` before `*args`, or use `GradleRunner`'s own separate daemon-control mechanism) would
  restore this test.

**Added (62.1-04, 2026-09-30):**
- `MetadataClassExtractor.hasRealDispatchableTwin` matches by NAME only, not by whether the plain declared
  name/descriptor itself resolves on the real class — a static-only overload sharing a name with a real
  instance method (Duration's `toString(unit, decimals)` vs `toString()`) is wrongly marked dispatchable,
  producing the pre-existing `toString$default` runtime-backing skip instead of a bridge or a located
  refusal (`62.1-GATE-EVIDENCE.md`, New findings #2). The widened Phase 62.1 gate is equally (im)precise on
  both front-end paths — not made better or worse by this phase. Not yet assigned to a phase.

### Blockers/Concerns

**NON-BLOCKING (69-02, 2026-10-01):** During this plan's own Task 2, an external IntelliJ IDEA background
process (the Scala plugin, confirmed running via `ps aux`) was observed cosmetically reformatting
(import-reordering plus brace-to-colon-indentation conversion, zero semantic change) several
`kettle-coroutines-runtime` test files (`ReverseBridgeTest.scala`, `SuspendChainTest.scala`,
`CancellationTest.scala`) directly in the main working tree, uncommitted and unstaged by this plan, during
and after this plan's own session. One instance (`ReverseBridgeTest.scala`) was successfully reverted via
`git checkout --`; further instances kept recurring on other files and a second revert attempt was blocked by
this session's own safety classifier ("Irreversible Local Destruction") — left untouched per that denial,
not staged or committed, disclosed here for the user's own awareness, not a blocker for this plan (frozen-
boundary diffs compare committed `HEAD` content, and the blanket gate ran in isolated ephemeral worktrees
checked out from `49413069`, so none of this plan's own measurements were affected). The user may want to
either accept IDEA's reformatting (if desired) or disable "reformat on the fly"/"optimize imports on save"
for this project if not.

**OPEN (69-02, 2026-10-01; same condition shared with every other v2.0 closing plan this session):** Phase
65/66/67's own blanket gates remain `PENDING` — `REQUIREMENTS.md` still records `COROUTINES-02 | Phase 65 |
Pending`, `COROUTINES-03 | Phase 66 | Pending`, `COROUTINES-04 | Phase 67 | Pending`, freshly re-checked at
Phase 69's own close, 2026-10-01, not silently assumed resolved. Phase 69's own gate run independently
reconfirmed the same Maven Central 429 condition (`kotlin-stdlib:2.3.21`, confined to
`:kettle-gradle-plugin:test`'s nested sub-builds) is still live. Each of Phase 65/66/67's own closing plans
must independently re-run `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` and record its own gate
before its own requirement can be ticked — Phase 69's own close does not do this on their behalf. This is
NOT a blocker for Phase 69 (closed) or for the milestone-level audit/complete/cleanup lifecycle beginning,
but that lifecycle will need to account for these three still-open requirements, not silently treat the
milestone as fully clean.

**OPEN (62.1-04, 2026-09-30):** Deriving the WHOLE pinned `kotlin-stdlib-2.4.0.jar` (as opposed to a
targeted slice) through `ConsumerMain`/`DerivedJarAssembler` aborts the ENTIRE module before emission with
`IllegalArgumentException: unary_- declares an extension receiver but hasParamClause=false`, from
`Scala3DefDef.<init>` via the operator-alias `primary.copy(... hasParamClause = !isUnaryAlias)` in
`KotlinToScala3Mapper.map` — ANY library with a top-level `operator fun X.unaryMinus()` extension cannot be
derived whole (`62.1-GATE-EVIDENCE.md`, New findings #1; measured by 62.1-03's own Duration proof, which
works around it by deriving a `Duration.class`+`Duration$Companion.class` slice instead of the whole jar).
Blocks any future "derive the whole kotlin-stdlib jar" effort until fixed. Not yet assigned to a phase.

**OPEN (67-03, 2026-09-30; environmental, shared with 62.2-04/63-02/65-04/66-03):** Phase 67's own
both-legs blanket gate is `PENDING`, not run clean — two attempts (`KETTLE_GATE_KEEP_WORKTREES=1
./scripts/blanket-gate.sh`, then the same with `KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline"`) both
fail identically on `kettle-gradle-plugin:test`'s own nested Gradle-TestKit/sbt/Mill/scala-cli subprocess
build test methods (`ArrowTransformAcceptanceTest`, `ConsumerTransformAcceptanceTest`,
`ConsumerTransformCachingTest` x4, `ConsumerTransformSanityProbeTest`/`SubstitutionControlTest`/
`VerificationTest`, `KettleDoctorGradleTest`, `KettleGradlePluginFunctionalTest` x5,
`ScalaConsumerDependencyTest` x5, `StdlibPassThroughTest`, and — attempt 2 only, same underlying 429
condition — every sbt/Mill/scala-cli-dependent probe test (`SbtPluginArrowValidationTest`,
`MillPluginSubstitutionTest`, `ScalaCliExportMillTest`/`ExportSbtTest`, etc., 51 tests total on attempt 2)),
which need LIVE Maven Central resolution for `kotlin-stdlib:2.3.21` (both attempts) plus
`sbt:1.10.7`/`mill-dist:1.0.6` (attempt 2, same 429 condition, different artifacts) — HTTP 429, never
inheriting the outer `--offline` flag even on the second, explicitly `--offline` retry. ZERO of these
failures touch any Phase 67 file — see `67-GATE-EVIDENCE.md`'s own `## Gate` section for the full
two-attempt disclosure. Unlike Phase 66's own gate, NO test flake was observed in either attempt: all 21
`dev.kettle.coroutines`/`dev.kettle.runtime` tests relevant to this phase PASSED inside both gate attempts
themselves, both legs, zero failures/skips. SC1-SC3 are all separately PASS via this closing plan's own
targeted both-legs offline runs (`evidence/67-03-frozen-boundary.txt`), so Phase 67's own engineering is
complete; only the gate itself, and therefore `COROUTINES-04`'s own bookkeeping tick, remains blocked.
**Re-run**: `KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears
(or the missing coordinates become locally cached some other way); if it then runs clean (or every failure
classifies as pre-existing/environmental/foreign, never a Phase 67 file), re-run this plan's own Task 3
under branch A to tick `COROUTINES-04` and close the phase. This is the SAME external condition
independently blocking Phases 62.1-04/62.2-04/63-02/65-04/66-03's own closing gates today — not specific to
Phase 67, not something a future Phase 67 session can fix by itself. Also note: Phase 66's own
`COROUTINES-03` is likewise still Pending (same environmental block, see the entry immediately below) —
Phase 67's engineering builds on Phase 66's engineering, not its bookkeeping tick, and this dependency's
own still-open status is disclosed here, not silently assumed resolved. Separately, a NON-BLOCKING
observation: a concurrent session was seen cosmetically reformatting (scalafmt-style, zero semantic change)
several `kettle-coroutines-runtime`/`kettle-mill-plugin`/`examples` source files in the main working tree
during this plan's own gate window (uncommitted, unstaged by this plan) — disclosed for the record, not a
blocker; none of this plan's own commits or measurements were affected.

**OPEN (66-03, 2026-09-30; environmental, shared with 62.1-04/62.2-04/63-02/65-04):** Phase 66's own
both-legs blanket gate is `PENDING`, not run clean — two attempts (`KETTLE_GATE_KEEP_WORKTREES=1
KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh`, then the same with
`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline"`) both fail identically on `kettle-gradle-plugin:test`'s
own nested Gradle-TestKit-build test methods (`ArrowTransformAcceptanceTest`,
`ConsumerTransformAcceptanceTest`, `ConsumerTransformCachingTest` x3,
`ConsumerTransformSanityProbeTest`/`SubstitutionControlTest`/`VerificationTest`, `KettleDoctorGradleTest`),
which need LIVE Maven Central resolution for `kotlin-stdlib:2.3.21` (HTTP 429), never inheriting the outer
`--offline` flag. ZERO of these failures touch any Phase 66 file — see `66-GATE-EVIDENCE.md`'s own `## Gate`
section for the full two-attempt disclosure. A SEPARATE, non-blocking finding from the same two attempts:
`ReverseBridgeTest`'s own suspension-sentinel assertion flaked exactly once per attempt, alternating legs —
classified as a CPU-contention-triggered kotlinx-coroutines suspend-intrinsic timing race under the gate's
own heavy concurrent load (clean on both legs in this plan's own lighter-load targeted runs, twice), NOT a
Phase 66 code defect; see `evidence/66-03-blanket-gate.txt`'s own Classification section. SC1-SC3 are all
separately PASS via this closing plan's own targeted both-legs offline runs
(`evidence/66-03-frozen-boundary.txt`), so Phase 66's own engineering is complete; only the gate itself, and
therefore `COROUTINES-03`'s own bookkeeping tick, remains blocked. **Re-run**:
`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears (or the
missing artifact becomes locally cached some other way); if it then runs clean (or every failure classifies
as pre-existing/environmental/foreign, never a Phase 66 file), re-run this plan's own Task 3 under branch A
to tick `COROUTINES-03` and close the phase. This is the SAME external condition independently blocking
Phases 62.1-04/62.2-04/63-02/65-04's own closing gates today — not specific to Phase 66, not something a
future Phase 66 session can fix by itself. Also note: Phase 65's own `COROUTINES-02` is likewise still
Pending (same environmental block, see the entry immediately below) — Phase 66's engineering builds on
Phase 65's engineering, not its bookkeeping tick, and this dependency's own still-open status is disclosed
here, not silently assumed resolved.

**OPEN (65-04, 2026-09-30; environmental, shared with 62.1-04/62.2-04/63-02):** Phase 65's own both-legs
blanket gate is `PENDING`, not run clean — two attempts (`KETTLE_GATE_KEEP_WORKTREES=1
KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh`, then the same with
`KETTLE_GATE_GRADLE_ARGS="--rerun-tasks --offline"`) both fail identically on
`kettle-gradle-plugin:test`'s own 51 nested sbt/Mill/scala-cli-build test methods, which need LIVE Maven
Central resolution for artifacts not already cached in the ephemeral gate worktrees' own per-leg
`GRADLE_USER_HOME` (`kotlin-stdlib:2.3.21`/`2.4.0`, `kotlin-gradle-plugin:2.4.0`,
`kotlin-gradle-plugins-bom:2.4.0`, `mill-dist:1.0.6`, `sbt:1.10.7` — all HTTP 429). `--offline` does not
help: those 51 tests spawn their own separate sbt/Mill/scala-cli/Gradle-TestKit subprocesses that make
their own network calls, never inheriting the outer `./gradlew check --offline` flag. ZERO of the 51
failures touch any Phase 65 file — see `65-GATE-EVIDENCE.md`'s own `## Gate` section for the full
two-attempt disclosure. SC1-SC3 are all separately PASS via this closing plan's own targeted both-legs
offline runs (`evidence/65-04-frozen-boundary.txt`), so Phase 65's own engineering is complete; only the
gate itself, and therefore `COROUTINES-02`'s own bookkeeping tick, remains blocked. **Re-run**:
`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh` once Maven Central's rate limit clears (or the
missing artifacts become locally cached some other way); if it then runs clean (or every failure
classifies as pre-existing/environmental/foreign, never a Phase 65 file), re-run this plan's own Task 3
under branch A to tick `COROUTINES-02` and close the phase. This is the SAME external condition
independently blocking Phases 62.1-04/62.2-04/63-02's own closing gates today — not specific to Phase 65,
not something a future Phase 65 session can fix by itself.

**OPEN (59-05, 2026-09-28; class-level half closed by Phase 60, 2026-09-29; upstream issue filed
2026-09-29):** BOUNDS-02 method-level: kotlin-stdlib's own top-level functions (`sorted`/`maxOf`/`minOf`)
are unreachable from Scala via Java interop (an inheriting multi-file facade plus a package-private part
class, measured on both Scala legs, see `59-GATE-EVIDENCE.md` SC2/Structurally open) — root cause is
`scalac`'s own static-member resolver looking only at the DECLARING class's visibility (the package-private
part, `CollectionsKt___CollectionsKt`) rather than resolving through the inheritance chain the way `javac`
does; the underlying method is genuinely public and callable from Java/Kotlin, just not from Scala 3. The
user filed this upstream: **https://github.com/scala/scala3/issues/27176** — the decision is now WAIT for
an upstream `scalac` fix (tracked via that issue) rather than choosing between building Kettle-side stdlib
facades (reverses the deliberate pass-through design `StdlibPassThroughTest.kt` protects) or accepting
permanently out of scope. The table-stakes method-level F-bound path itself (real stdlib bytecode through a
Kettle-derived wrapper) is fully proven and not blocked by this. Phase 60 closed the CLASS-level half in
full (`60-GATE-EVIDENCE.md`, SC1-SC4 all PASS) — this entry now names only the remaining method-level
decision. BOUNDS-02 stays Pending in REQUIREMENTS.md until the upstream issue resolves one way or another
(fixed, or closed as won't-fix, at which point the Kettle-side decision — build a workaround facade, or
accept permanently out of scope — gets revisited).

**RESOLVED (56-01/56-02, 2026-09-28):** kettle-runtime `FutureContinuation` returned Kotlin's
`kotlin.Unit.INSTANCE` instead of Scala `()` for a Unit-returning suspend call
(`SuspendClassMemberRuntimeRoundTripTest` "Unit-returning abstract interface member", red on both legs of
the Phase 55 blanket gate; first disclosed in 53-GATE-EVIDENCE.md, carried open through the v1.7 milestone
audit as `RUNTIME-01`). Fixed by `FutureContinuation.complete`'s `eq`-based Unit-singleton normalization;
the same real end-to-end test now returns `true:()` on both legs, confirmed by `56-GATE-EVIDENCE.md`.

**RESOLVED (40-01..40-07, 2026-09-16):** Phase 40's own foundational spike (plan 40-01 Task 3) measured
`40-RESEARCH.md`'s Open Question 1 by REAL compile + REAL JVM execution: `VERDICT: C` — dotc erases a Scala
`T*` call site against a `scala.<repeated>[T]` parameter learned ONLY from Kettle-written `.tasty` into a
`scala.collection.immutable.Seq`, NEVER a raw JVM array, and the callee classfile's own `ACC_VARARGS` bit
has ZERO effect on that decision (Arm D). This forced plans 40-04 through 40-07 to be RE-PLANNED against
PLAN B (keep the TASTY-side `<repeated>[T]` pickling for `T*` call-site SYNTAX, but move the array/Seq ABI
bridging into Kettle's own already-controlled module-facade forwarder body — commit `810f7dbf`) before any
of them proceeded; plans 40-02/40-03 were unaffected and executed as originally written. **Resolution, as of
plan 40-07's close:** PLAN B landed and works end-to-end for the non-colliding case (plan 40-05's synthetic
rung-3 GREEN proof, both matrix legs) — but plan 40-06's real http4k measurement then found a genuinely NEW,
previously-unmeasured residual: http4k's own `routes(vararg RoutingHttpHandler)`/`routes(vararg
Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor, so plan 40-05's own
correctness-preserving collision fallback reverts both to array descriptors while plan 40-04's TASTY pickler
(unaware of that later, emitter-time decision) still marks both `isVararg` — SC1/SC2 render PARTIAL, not
PASS. Plan 40-07 (closing) rendered the full gate evidence, attributed the 11-file frozen boundary
commit-by-commit (exactly matching this phase's own post-re-scope expectation, zero divergence), and made
the honest bookkeeping call: `VARARG-01` is LEFT `[ ]`/Pending in `REQUIREMENTS.md`, NOT ticked — its own
literal acceptance bar is not met at that point. The follow-up (`@targetName`-based disambiguation of
same-erasure repeated-parameter overloads) was named and routed in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md`, with a direct, disclosed consequence
for Phase 41.

**RESOLVED (gap-closure wave 40-08..40-11, 2026-09-16):** the follow-up above is exactly what was built.
Option (b) from `deferred-items.md`'s own two named directions (mapper-time fallback to plain `Array[T]`,
compiling but losing `T*` sugar) was explicitly REJECTED — SC1/SC2's own literal wording ("not a
fully-qualified non-vararg overload workaround") forbids it. Option (a) (`@targetName`-based JVM-name
disambiguation, keeping real `T*` syntax on BOTH overloads) was built instead: plan 40-08 (SPIKE) measured
it works across separate compilation, real scalac, real JVM, both matrix legs; 40-09 built the
TASTY-emission half (`VarargOverloadDisambiguation` + `Scala3TreePickler`'s real
`@scala.annotation.targetName` annotation); 40-10 built the runtime-backing half
(`RuntimeBackingSpec.facadeForwarders` naming a colliding forwarder from that same shared decision instead
of reverting it); 40-11 (closing) re-ran plan 40-06's own real-http4k SC1/SC2 tests, now hard-asserted: the
derived `Http$package$` facade declares `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (both
Seq-shaped, collision diagnostic absent), and real JVM execution of both real http4k overloads returns the
correctly Seq-to-array-bridged route-list size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs.
**`VARARG-01` is now `[x]`/Validated in `REQUIREMENTS.md`.** Frozen boundary for the whole gap-closure wave:
exactly THREE `src/main` files (`VarargOverloadDisambiguation.kt` new, `Scala3TreePickler.kt`,
`RuntimeBackingSpec.kt`). Two new, non-VARARG-01 findings surfaced and were deliberately NOT fixed (named in
`deferred-items.md`): a separate `IncompatibleClassChangeError` reading `.status` off a value returned
through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type (a `RoutingHandler`
generics-substitution question, unrelated to `@targetName` disambiguation), and a pre-existing
`TargetNameSpikeTest` flake (added by plan 40-08, untouched by 40-11) that surfaces only when
`:kettle-tasty-emitter:test` and `:kettle-testkit:test` run in the SAME Gradle invocation (a
`DerivedTastyLoadSweep` lazy-singleton cross-task JVM-sharing hazard, confirmed unrelated to the vararg
mechanism — passes 100% of the time in isolation or when either module runs alone). See
`.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`'s "Gap closure" section and
`.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`.

Phase 40 (Generic-Array Vararg Support) is CLOSED (11/11 plans complete — 7 original plus the 4-plan
gap-closure wave, 2026-09-16) — see `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`
and `.planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md`. Phase 41 (Milestone Acceptance —
Consumer-Showcase Rewrite) is next, not yet planned. Phase 41's own SC3 dependency on real
`routes(vararg ...)` is now UNBLOCKED for that specific shape; the separate `RoutingHandler.invoke()`
generics gap above remains open and unrelated.

**LOAD-BEARING INVARIANT (confirmed at Phase 37's own close, 37-07, 2026-09-13; reconfirmed untouched at
Phase 38's own close, 38-06, 2026-09-14; reconfirmed untouched at Phase 39's own close, 39-04, 2026-09-16 —
`Scala3TreePickler.kt` DID change this phase, but a hand-inspected, formatting-only diff, `owner = null`
confirmed still present verbatim at every one of its pre-existing call sites):**
`Scala3TreePickler.primaryConstructor`'s call site must keep `owner = null` — do NOT thread a real
enclosing owner into it in a future phase without first re-pointing
`PerUnitEmissionRobustnessTest`'s (ROBUST-01's own) regression trigger, or that fixture's `skipped`
assertions go vacuous (the exact staleness mode 37-02 already measured and fixed once for the METHOD-level
path 37-01 closed). The refreshed STALENESS MARKER in `PerUnitEmissionRobustnessTest.kt`'s own class KDoc
documents this explicitly.

**Carried forward (39-04, 2026-09-16), five items, none fixed this phase, all named and routed — full
detail in `.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md` (now marked complete)
and `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md`'s own "Scope Held"
section:**
1. **The class/object-member extension-function-with-default-parameter shape** (this phase's own PLANNER
   DECISION, plan 39-02's objective): `receiverParam != null && !jvmOwnerIsStatic` still produces only the
   uncallable full-arity form, unmeasured and unfixed, confirmed unchanged by
   `DefaultArgumentMappingTest.kt`'s own pre-existing test. No regression (it already didn't work before
   this phase), but a real, narrower gap than DEFAULTBRIDGE-01's own literal scope. No requirement ID; not
   previously tracked anywhere. Routed to Phase 41/future.
2. **The `invoke$default`/`jvmMethodName` bonus fix** (39-RESEARCH.md Pitfall 5 / Open Question 1) —
   `DefaultForwarderRuntimeBacking.verify`/`emitBody` still hardcode `"${forwarder.name}$default"` as the
   target `$default` method name (never `def.jvmMethodName`), so `Response$Companion`/`Request$Companion`'s
   own residual `invoke$default(...)` skips (38-05-SUMMARY.md finding) are NOT fixed by this phase —
   deliberately deferred, a PLANNER DECISION from plan 39-02's own planning stage. Still has no dedicated
   requirement ID. Routed to Phase 41/future.
3. **The `Query$` module-facade `super_class` defect** (Phase 37's own 37-04 finding, re-confirmed a
   structurally DIFFERENT root cause from COMPANION-01/02 by `38-RESEARCH.md`'s own Open Question 4):
   `ModuleFacadeRuntimeBacking.resolveSuperInit`'s silent `java.lang.Object` fallback fires when the real
   parent class has no accessible no-arg/`DefaultConstructorMarker` constructor. Confirmed untouched this
   phase too (zero `resolveSuperInit` matches in any Phase 39 commit). Routed to Phase 41 / a future
   milestone. Still has no requirement ID.
   **RESOLVED (Phase 40.1, 2026-09-16):** minted `QUERYFACADE-01`, planned and closed as its own inserted
   4-plan phase rather than left for Phase 41 (whose own examples-only frozen boundary could never have
   fixed an engine defect). `resolveSuperInit` gained a third, getter-sourced tier
   (`ModuleFacadeRuntimeBacking.kt`) backed by `ClassFileEditor.moduleClass`'s new N-argument `super(...)`
   emission mechanism (`ClassFileEditor.kt`) — the derived `org/http4k/lens/Query$` now carries
   `super_class org/http4k/lens/BiDiLensSpec`, and real JVM execution of `LensSpecKt.string(Query)` succeeds,
   both matrix legs, zero regression. See
   `.planning/phases/40.1-query-facade-supertype-fix/40.1-GATE-EVIDENCE.md`.
4. **The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload**: `Response$Companion`'s real
   compiled bytecode declares a genuinely separate, non-`$default` 1-arg `create(Status)` overload,
   invisible at the `kotlin-metadata-jvm` level entirely. Phase 38 routed this to Phase 39, but
   `39-RESEARCH.md`'s own Pitfall 4 explicitly excluded it from this phase's own scope (`@JvmOverloads`
   generates multiple, genuinely separate real JVM methods per defaulted-parameter suffix — a
   STRUCTURALLY DIFFERENT mechanism from the `$default`/`OverloadMarker` mask/marker bridge DEFAULTBRIDGE-01
   actually targets, confirmed by direct `KmClass.functions` inspection: `create(Status)` is invisible at
   the metadata level entirely). RE-ROUTED to Phase 41 / a future milestone — still needs bytecode-level
   `@JvmOverloads` detection (ASM-level, not `kotlin-metadata-jvm`-level).
5. **The stale `kettle.dataObjectEvidence.dir`/`kettle.companionEvidence.dir`-class Gradle-property evidence
   regeneration hazard** (pre-existing, first logged by 37-03 below; recurred again this phase — a prior,
   user-interrupted attempt at plan 39-04's own Task 1 regenerated six evidence files elsewhere in this repo
   with non-deterministic temp-dir paths, reverted via `git checkout --` before this plan's own resumed
   execution). Still not fixed — a future plan could point every one of these properties at a build-output
   path copied into the committed `evidence/` directory only by an explicit, deliberate step.
6. **The IR-path asymmetry** (Phase 38's own Open Question 2, unchanged this phase): `IrModuleExtractor`
   still does not compute `jvmGetterName`/`jvmFieldName`/`jvmMethodName` at all — null on that path by
   construction. Deliberate, not a bug — COMPANION-01/02's/DEFAULTBRIDGE-01's own acceptance criteria are
   all explicitly jar-derivation (metadata-path) scenarios; the IR path inherits Phase 39's fix with zero
   IR-extractor change for the same reason, confirmed by the frozen-boundary's own negative proof on
   `kettle-compiler-plugin/src/main`.

**Carried forward (40-07, 2026-09-16; updated 40-11, 2026-09-16), full detail in
`.planning/phases/40-generic-array-vararg-support/deferred-items.md` (now marked complete as of the
gap-closure close) and `.planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md`'s own "Scope
Held" section:** the `routes`-overload Seq-descriptor collision (VARARG-01-owned, the SC1/SC2 PARTIAL
blocker) is now **RESOLVED** by the gap-closure wave (40-08..40-11, `@targetName`-based disambiguation —
see the RESOLVED paragraph above); the remaining items are unchanged and still carried forward, none fixed:
the `kettle.dataObjectEvidence.dir` stale-property hazard worked around (not fixed) again via
`VarargEvidence`, same mitigation as 37/38/39; fully type-parameter-erased generic varargs (no requirement
ID, 40-CONTEXT.md's own locked deferral); JVM-primitive-element varargs; vararg forwarding on a case-class
runtime backing; constructor vararg parameters; vararg on a reduced-arity `$default` overload/operator
alias; the `ACC_VARARGS`-never-set note (not a gap, a recorded non-load-bearing fact); a recurrence check
confirming the stale `*Evidence.dir`-regeneration hazard did NOT itself recur Phase 40 (unlike Phase 39);
plus two NEW items added at plan 40-11's own close: a separate `IncompatibleClassChangeError` reading
`.status` off a value returned through `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return
type (unrelated to `@targetName` disambiguation), and a pre-existing `TargetNameSpikeTest` flake that
surfaces only when `:kettle-tasty-emitter:test`/`:kettle-testkit:test` run in the same Gradle invocation (a
`DerivedTastyLoadSweep` lazy-singleton cross-task hazard, confirmed unrelated to this plan's own changes).

**Non-blocking (37-07, 2026-09-13):** Task 1's own full blanket gate run (the first Phase 37 invocation to
exercise `kettle-gradle-plugin`'s FULL test suite via the root `check` sweep, not just 34.1-08's own
10-class subset) surfaced two out-of-scope findings, both logged in `deferred-items.md`, neither fixed:
(1) seven MORE stale pre-archival `*Evidence.dir`-regenerated directories beyond the one 37-03 already
found (26-foundation-spikes-sbt-mill-scope-lock, 27-sbt-delivery, 28-mill-delivery,
29-scala-cli-honest-answer, 30-corrupted-classfile-root-cause-fix,
32-requestbody-fidelity-bytearray-abstract, 33-multifile-class-facade-merging,
34.1-a1-tag-confusion-family-fix) — same root cause, same mitigation (gitignored); (2) a two-file,
in-place, UNCOMMITTED `src/main` mutation of unexplained origin appeared mid-sweep with no corresponding
commit (most plausibly cross-contamination from a concurrent `.claude/worktrees/` agent session, this
project's own `"parallelization": true` config making that plausible) — reverted byte-for-byte from `HEAD`
before anything was staged; the frozen boundary was re-confirmed clean immediately after.

**RESOLVED (37-06, 2026-09-13):** `kettle-mapper`'s `Scala3TypeMapping.BUILTINS` table had no entry
mapping `kotlin.Comparable` to `java.lang.Comparable` (unlike `kotlin.CharSequence`/`Iterable`/`List`/etc.,
which were already present) — the real `KotlinToScala3Mapper.mapTypeParam`-produced upper bound for a
Kotlin `T : Comparable<T>` erased to `Lkotlin/Comparable;`, NOT the real kotlinc-measured
`Ljava/lang/Comparable;`. Fixed by adding the single `BUILTINS` row
(`"kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable")`), the same shape as the pre-existing
`kotlin.CharSequence`/`kotlin.collections.*` rows. Confirmed resolved: `FBoundAcceptanceTest`'s `MaxOf`
test now compiles and executes end-to-end on both matrix legs, with the `javap`-measured real forwarder
descriptor (`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) matching kotlinc's own.
See `.planning/phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md`.

**Non-blocking, new finding (37-04, 2026-09-13):** the derived `org/http4k/lens/Query$.class` module-facade
(Kettle's synthetic Scala-module wrapper for a plain Kotlin `object X : SomeGenericSuperclass(...)`, as
opposed to a companion object) does not propagate that object's own real supertype onto the facade class —
real, measured JVM `VerifyError` (`Type 'org/http4k/lens/Query$' ... is not assignable to
'org/http4k/lens/BiDiLensSpec'`) when a value typed via that object is passed where its declared supertype is
statically required, even though it type-checks cleanly at compile time from the `.tasty` signature. Not
caught by any existing `frontEndDiagnostics`/`mapperUnsupported`/`skipped` diagnostic. Does not match
COMPANION-01 (constant getters) or COMPANION-02 (invoke-style factories) by their own REQUIREMENTS.md
definitions — no requirement ID names it today. Full technical detail:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt`. Not fixed (outside
this plan's frozen boundary); handed to Phase 38/41 for scoping.

**Non-blocking (37-03, 2026-09-13):** `kettle-testkit`'s `kettle.dataObjectEvidence.dir` Gradle property
still points at the pre-archival `.planning/phases/31-data-object-derivation/evidence` path (v1.4's own
milestone archival moved that phase directory to `.planning/milestones/v1.4-phases/31-data-object-
derivation/evidence/` without updating the Gradle wiring). Any `Http4kConsumerProofTest` run regenerates a
stray, now-gitignored directory at the old path. Logged in
`.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md`; not fixed (unrelated to LENS-01, outside
this plan's frozen boundary).

**RESOLVED (37-02, 2026-09-13):** `PerUnitEmissionRobustnessTest`'s synthetic dangling-bound trigger (a
forged `@kotlin.Metadata` dangling type-parameter-id bound, landed 36-01) sat at a METHOD-level type
parameter — the exact path plan 37-01 fixed, which would have silently disabled ROBUST-01's only
regression coverage. Measured the staleness for real (staleness proof:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt`), then re-pointed the
trigger onto `LensInjector`'s own CLASS type parameter `IN` (`primaryConstructor`'s call site, which 37-01
deliberately keeps at `owner = null`). All four robustness tests green again, `skipped.isNotEmpty()`
assertions unchanged. See `.planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md`.

**RESOLVED (36-01, 2026-09-12):** Plan 36-01's Task 2 regression fixture could not reproduce LENS-01 (the
`Lens owner=null` emission-time throw) at `DerivedJarAssembler`'s catch site — `kettle-mapper`'s
`KotlinToScala3Mapper.kt:1620-1644` (Phase 31's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse) already
intercepts every measured `LensInjector`-shaped trigger upstream of the emitter. Further research confirmed
no natural, currently-open construct throws at this catch site at all (every other v1.5 gap is likewise
mapper-refused or non-crashing). Re-scoped per CONTEXT.md's own sanctioned synthetic-fault-injection
fallback: a forged `@kotlin.Metadata` dangling type-parameter-id bound reaches the identical real throw
site/exception shape. Plan 36-01 is now COMPLETE (all 3 tasks). Full trace:
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` (current, re-scoped
measurement), `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` (original 4-shape measurement,
preserved), and `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.

Carried awareness from v1.4 research (non-blocking, informational): `okio.ByteString`'s
A1-family status remains deliberately unmeasured (not in v1.5 scope); A8/A9/A10 (`Wildcard` stale
`toString`, `Sorter` cyclic-reference, `AppliedIntRepo` `NoSuchMethodError`) explicitly deferred past v1.5.

## Session Continuity

Last session: 2026-11-04T18:31:28.495Z
  Executed 104-04 (Phase 104, kotlinx-html -- HTML-Receiver Constructor Parameter Mismatch Fix, plan 4 of
  4, Wave 4, CLOSING) top to bottom, 2 tasks. Task 1: `rm -rf ~/.kettle/consumer-cache`, then one
  `--rerun --continue` per task across all 9 module-gate tasks (kettle-model/kettle-metadata-frontend/
  kettle-mapper/kettle-consumer/kettle-compiler-plugin default+testKt19+testKt20/kettle-testkit in the main
  tree, kettle-tasty-emitter in a clean detached worktree at HEAD) -- 3705 tests, 4 failures (both
  testKt19/testKt20 ResultValueClassRuntimeRoundTripTest methods), 0 errors, 1 pre-existing standing skip.
  The 4 failures independently reproduced byte-for-byte on the pre-phase base worktree (`ae121d61`) for
  `testKt19`; `testKt20`'s identical mechanism was already confirmed pre-existing via 104-02's own
  stash-based check. A base-vs-HEAD printed-line diff (disposable `p104-base` worktree) swept every
  `*ProofTest*` class plus every `*Arrow*`-tagged test on both trees across 37 suites: zero
  skip/mapperUnsupported/diagnostic-level differences anywhere (every raw-text diff hit was cosmetic --
  absolute paths, a random temp dirname, or 104-01's own new coreFixture class names). A disposable
  `p104-probe` worktree (temporary println only, never reaching `*/src/main/*`) counted the shared
  substitution rule's real reach: 581 substituted star slots across 11 outer classifiers in 7 real
  libraries beyond kotlinx-html (http4k 72, Arrow 13, kotlinx-serialization-core 12, kotlinx-datetime 10,
  exposed-core 8), plus 1207 correctly-kept-drop slots, every one falling into one of the three already-
  named Scope Decision categories. Wrote `104-GATE-EVIDENCE.md`: `PHASE104-GATE: PASS`. All three
  worktrees (`p104-head`, `p104-base`, `p104-probe`) removed and confirmed gone via `git worktree list`.
  Task 2: `docs/FEATURE_PARITY.md`'s kotlinx-html bullet's direct-HTML-receiver sentence replaced with the
  measured working case, one new Known-gap bullet added for the star-projection residuals, via the surgical
  git-index staging procedure (`git show HEAD:... > scratch copy`, edit the copy, `git hash-object -w` +
  `git update-index --cacheinfo` to stage it directly, then the identical Edit applied to the working-tree
  file so the owner's own uncommitted whole-file table reformat stays unstaged) -- `git diff --cached`
  confirmed scoped to only that bullet plus the new one before commit. `104-VALIDATION.md` finalized
  (`status: complete`, `nyquist_compliant: true`, all 8 Per-Task rows green, a new Scope Decisions section,
  Sign-Off ticked, Approval set). `REQUIREMENTS.md`/`ROADMAP.md`/this file hand-edited (HTMLDSL-06 Complete,
  Phase 104 Progress row 4/4 Complete, `Current Position` and this Session Continuity block) -- no
  `gsd-tools` state-mutating subcommand invoked. `git status --short` reconfirmed unchanged from this
  session's start: the same pre-existing owner dirty files, no new untracked legacy phase directory staged.
  This is the SECOND of v2.8's 5 phases to close. NEXT STEP: `/gsd:plan-phase 105`.

Last session: 2026-10-24T11:50:00+02:00 (gsd-executor, 103-03 closing plan)
  Executed 103-03 (Phase 103, kotlinx-html -- Generic-Receiver Default-Bridge Erasure Fix, plan 3 of 3,
  Wave 3, CLOSING) top to bottom, 2 tasks. Task 1: `rm -rf ~/.kettle/consumer-cache`, then one
  `--rerun --continue` per module across all 7 touched modules (kettle-model/kettle-metadata-frontend/
  kettle-mapper/kettle-consumer/kettle-compiler-plugin/kettle-testkit in the main tree,
  kettle-tasty-emitter in a clean detached worktree at HEAD per the standing dirty-tree-isolation
  discipline) -- 2515 tests, 0 failures, 0 errors, 1 pre-existing standing skip, all 7/7 `BUILD
  SUCCESSFUL`. A base-vs-HEAD cross-library `$default`-skip diff (base worktree at `d71ac0f1`, the
  recorded pre-phase BASE_SHA) swept every `*ProofTest*` class plus every `*Arrow*`-tagged test on both
  trees: 125 distinct skip lines removed (117 across kotlinx-html's FULL tag-builder surface, not only
  the 13 previously-measured names; plus 5 exposed-core, 1 koin-core, 2 kotlin-logging bridges no prior
  phase named), 0 added, 2 confirmed pre-existing unrelated residuals unchanged byte-for-byte on both
  trees (exposed-core's own class-level F-bounded `AbstractQuery<T: AbstractQuery<T>>`, root-caused this
  session via `javap` against the real jar; `kotlin.time.Duration`'s own value-class `toString-impl`
  residual, reproduced directly on the base worktree). Wrote `103-GATE-EVIDENCE.md`:
  `PHASE103-GATE: PASS`. Both worktrees (`p103-head`, `p103-base`) removed and confirmed gone via
  `git worktree list`. Task 2: `docs/FEATURE_PARITY.md`'s kotlinx-html bullet's own item (3) corrected via
  the surgical git-index staging procedure (`git show HEAD:... > scratch copy`, edit the copy, `git
  hash-object -w` + `git update-index --cacheinfo` to stage it directly, then the identical Edit applied
  to the working-tree file so the owner's own uncommitted whole-file table reformat stays unstaged) --
  `git diff --cached` confirmed scoped to only that one bullet before commit. `103-VALIDATION.md`
  finalized (`status: complete`, `nyquist_compliant: true`, all 6 Per-Task rows green, a new Scope
  Decisions bullet recording the cross-library bonus reach and the new exposed-core residual, Sign-Off
  ticked, Approval set). `REQUIREMENTS.md`/`ROADMAP.md`/this file hand-edited (HTMLDSL-03 Complete, Phase
  103 Progress row 3/3 Complete, `Current Position` and this Session Continuity block) -- no `gsd-tools`
  state-mutating subcommand invoked. `git status --short` reconfirmed unchanged from this session's start:
  the same pre-existing owner dirty files, no new untracked legacy phase directory staged. This is the
  FIRST of v2.8's 5 phases to close. NEXT STEP: `/gsd:plan-phase 104`.

Last session: 2026-10-24T01:00:00+02:00 (gsd-roadmapper)
  Created the v2.8 `ROADMAP.md`: 5 phases (103-107), one per requirement, derived from the 5-item
  `REQUIREMENTS.md` gap list. Read `102-GATE-EVIDENCE.md`'s own Scope Decisions plus the real
  mapper/runtime-backing source (`RuntimeBackingSpec.kt`, `JvmDescriptors.kt`, `JvmErasure.kt`)
  before grouping phases, not assumed: confirmed HTMLDSL-03/05/06 share no common mechanism
  (`buildDefaultForwarder`'s missing `typeParamBounds` threading vs. `mergeCrossFileToplevelCollisions`'s
  deliberate val/def refusal vs. an unexplored constructor-parameter-type gap), so each got its own
  single-themed phase rather than being combined. Ordered 103 (HTMLDSL-03, narrowest/already
  root-caused) -> 104 (HTMLDSL-06) -> 105 (HTMLDSL-05) -> 106 (HTMLDSL-04, research-gated,
  engine-wide risk, mirrors Phase 101's research-first discipline) -> 107 (DATETIME-01,
  research-first, different library area entirely, lowest-confidence scope) -- risk-based
  sequencing, not a measured code dependency (none exists between these 5 independent fixes).
  Every phase's success criteria require real derive -> real scalac compile -> real JVM execution
  against the real published kotlinx-html-jvm:0.12.0/kotlinx-datetime-jvm/ktor-client-core jars,
  per this project's standing Rung-3 bar. `ROADMAP.md` (new v2.8 milestone bullet + Phases section
  + Progress table reset to 103-107/Not started), `REQUIREMENTS.md` (traceability table filled in,
  all 5 rows mapped), and this file (frontmatter milestone/status/stopped_at/last_updated/
  last_activity/progress, Current Position, this Session Continuity block) all hand-edited, no
  `gsd-tools` state-mutating subcommand invoked, per this project's own standing tooling-hazard
  discipline.
Stopped at: v2.8 `ROADMAP.md` created, 5 phases (103-107), 5/5 requirements mapped, zero orphans.
  Phase 103 is next, not yet planned.
Resume file: none -- run /gsd:plan-phase 103 to plan the first v2.8 phase.

Last session: 2026-10-24T00:17:17+02:00
  Executed plan 102-01 (Phase 102, kotlinx-html -- Package-Facade Merge Collision & Hyphen Sanitization,
  plan 1 of 4, Wave 1) top to bottom, 2 tasks. Task 1 (`b648aca7` RED, `a4101314` GREEN) added a RED-first
  unit test pinning kotlinc's own hyphen-to-underscore facade-naming rule, confirmed it failed with the wrong
  pre-fix value (`Gen-consumer-tags`), then added `.replace('-', '_')` beside the existing `.replace('.', '_')`
  in `KFileDecl.facadeBaseName` (`kettle-model/.../KotlinDecls.kt`) -- the single getter every facade-name
  consumer reads from. A pre-fix measurement (resolving 102-RESEARCH.md's own Open Question 1) found the
  derived jar's `MODULE_FACADE` backing class was already being written, just under the literal un-sanitized
  hyphenated name (`Gen-consumer-tags$package$.class` etc.), which the TASTY pickler's separately
  `$minus`-mangled reference never matched. `kettle-model`/`kettle-metadata-frontend` suites green throughout.
  Task 2 (`76ca5e32`) renamed the `kotlinx-html-string-overload-runtime-gap` consumer fixture (a
  `NoClassDefFoundError` tripwire with no `description=` line) to `kotlinx-html-hyphenated-facade-string-overload`,
  flipped it to `expect=success`, and pasted the real measured value
  (`<html xmlns="en">wrapper</html>`) from a placeholder-run's own diagnostics -- the plan's own "expected
  outcome" branch (a), no second residual gap. A fresh, cache-cleared run of the whole
  `ConsumerFixtureFactoryTest` suite is 89/89 green, with the explicitly out-of-scope
  `kotlinx-html-block-overload-gap` (`FIDELITY-01`) fixture confirmed byte-for-byte unchanged. `REQUIREMENTS.md`
  deliberately NOT touched -- `HTMLDSL-02` stays Pending, owned by the closing plan 102-04. `ROADMAP.md`
  hand-edited (102-01 ticked `[x]`, Progress row corrected to "1/4 In Progress") and this file (`Current
  Position` prose, which this session also found stale at Phase 97 since Phases 98-101 only updated the
  frontmatter `status` field and `ROADMAP.md` -- bridged with a short "Previously" note rather than
  backfilling all four) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own standing
  tooling-hazard discipline. See `.planning/phases/102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization/102-01-SUMMARY.md`.
Stopped at: Plan 102-01 complete; plan 102-02 (independent `KotlinToScala3Mapper.kt`-only cross-file merge
  pass for HTMLDSL-01, disjoint files, same wave) is next, then 102-03, then 102-04 (CLOSING).
Resume file: none -- run /gsd:execute-phase 102 to continue with plan 102-02.

Last session: 2026-10-24T00:52:40+02:00
  Executed plan 102-02 (Phase 102, kotlinx-html -- Package-Facade Merge Collision & Hyphen Sanitization,
  plan 2 of 4, Wave 1) top to bottom, 3 tasks (2 committed, 1 evidence-only). Task 1 (`798804ff`) added a
  10-test RED-first contract file (`CrossFileToplevelMergeTest.kt`) pinning the cross-file merge contract at
  the `KModule -> MappedModule` level, measured-RED against the unmodified mapper (7 failures, the 3
  predicted controls -- different-package, single-file, companion-apply-ordering -- green). Task 2
  (`893546d9`) implemented the new private `mergeCrossFileToplevelCollisions` function in
  `KotlinToScala3Mapper.kt` and wired it as `relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))`
  in `mapModule`: groups `$package` facades by package, picks the contributing facade whose simpleName sorts
  first as host, backfills every contributing def's `jvmOwnerInternalName` from its own true origin facade
  (host's own pre-existing members included, not only the physically-moved ones -- a deliberate widening
  beyond the plan's literal algorithm text, needed because the contract test checks the field directly, not
  through `RuntimeBackingSpec`'s empty-owner fallback), moves every non-host def of a colliding name onto the
  host, drops a duplicate-erasure moved def with a located `MEMBER_NAME_COLLISION`, and refuses (without
  moving) a name colliding between a top-level property and function. All 10 contract tests pass with zero
  test edits; the whole `kettle-mapper` module stayed 415/415 green. Task 3 (no commit -- evidence only) ran
  `kettle-tasty-emitter` (748/748 green), `kettle-compiler-plugin` (661 tests, 1 failure), and `kettle-consumer`
  (44/44 green) from a clean detached worktree at this plan's own HEAD (dodging unrelated, pre-existing dirty
  working-tree edits to `kettle-tasty-emitter`'s own `TastyDump.kt` that break compilation in the main tree,
  named in this plan's own prompt as out-of-scope noise, never touched). The one failure
  (`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`) was confirmed, via a second detached
  worktree at this plan's own base commit plus a throwaway (never committed) diagnostic test, to be a STALE
  RATCHET BASELINE PIN, not a regression: the real pre-fix count was already 35 (one above the committed
  baseline of 34, tolerated silently by the ratchet's `>=` check), and the fix correctly drops to 33 by
  consolidating a real, independent, previously undiagnosed cross-file toplevel collision inside Arrow's own
  vendored `arrow.atomic` module (`AtomicBoolean$package.tasty`/`AtomicInt$package.tasty` both absorbed into
  `Atomic$package.tasty`) -- the exact bug class the `kettle-toplevel-name-collisions` skill still calls an
  unfixable "Scala 3 package-merge limit", now measurably stale for at least this case. Left deliberately
  unfixed (not this plan's `files_modified`: `ARROW-COVERAGE-BASELINE.md` and the skill file are owned
  elsewhere) and disclosed in `102-02-SUMMARY.md` for 102-04 or a later skill-maintenance pass. Both detached
  worktrees removed cleanly after the sweep (confirmed via `git worktree list`). `REQUIREMENTS.md`
  deliberately NOT touched -- `HTMLDSL-01` stays Pending, owned by the closing plan 102-04. `ROADMAP.md`
  hand-edited (102-02 ticked `[x]`, Progress row advanced to "2/4 In Progress") and this file (`Current
  Position` prose) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own standing
  tooling-hazard discipline. See `.planning/phases/102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization/102-02-SUMMARY.md`.
Stopped at: Plan 102-02 complete; plan 102-03 (prove HTMLDSL-01 against the real `kotlinx-html-jvm:0.12.0`
  jar end-to-end, plus the `kettle-testkit` cross-library sweep this plan did not run) is next, then 102-04
  (CLOSING).
Resume file: none -- run /gsd:execute-phase 102 to continue with plan 102-03.

Last session: 2026-10-24T04:30:00+02:00 (interrupted once mid-session by a session-limit reset; resumed
  from coordinator-verified on-disk state with no rework)
  Executed plan 102-03 (Phase 102, kotlinx-html -- Package-Facade Merge Collision & Hyphen Sanitization,
  plan 3 of 4) top to bottom, 2 tasks. Task 1 (`5a3c8905`) measured the two pre-existing toplevel-collision
  fixtures fresh against the real jar: the collision text is gone (`grep -cE "Toplevel definition
  (body|div|p) is defined in"` is 0), but both fixtures' own literal curried call shape
  (`h.body(null) { ... }`) now fails for a DIFFERENT, newly-measured reason -- Kettle derives a
  default-argument tag function's `classes`/`block` params as one combined argument list, never curried, so
  Scala's trailing-closure sugar resolves the first application alone against a shorter exact-arity
  overload. Added `kotlinx-html-nested-chain-generic-body-root` (the primary real-jar proof, rewritten from
  the plan's own curried draft to the measured-correct single-argument-list shape after the draft failed the
  same way): `body`/`div`/`p` all resolve from one derived package object, `true|true|true` on a real JVM.
  Rewrote `DivProbe.scala` the same way (now `true|true`, withoutClass moved to a concrete FlowContent
  receiver per the plan's own branch-1 contingency); kept `NestedProbe.scala` (plan-pinned "keep this call
  site") byte-for-byte unchanged and re-pinned with the new measured fragment instead. Added
  `kotlinx-html-generic-receiver-omitted-default-gap`, isolating the separate, narrower, previously-predicted
  gap (no matching overload at all for an omitted-classes call on the generic receiver). Dropped (never
  committed) a third candidate HTML-receiver-body fixture, blocked by an unrelated derived-constructor
  parameter-type mismatch. Confirmed `kotlinx-html-block-overload-gap` (FIDELITY-01) byte-for-byte unchanged.
  Fresh cache-cleared `ConsumerFixtureFactoryTest`: 91/91 green. Task 2 (`3b8a69af`) ran a fresh cache-cleared
  full `:kettle-testkit:test` sweep (356 tests) and found exactly one real regression --
  `ArrowConsumerProofTest`'s `Result` `flatMap` bridge test reading a per-file facade location
  (`Result$package$`) that 102-02's own merge pass moved -- confirmed via base-commit reproduction and fixed
  by reading the real new host (`EitherKt$package$`, located via a direct probe against the derived jar),
  with the test's KDoc rewritten to the measured fact. A combined 3-class sweep
  (`KotlinxDatetimeConsumerProofTest`/`ArrowConsumerProofTest`/`MultiFileFacadeFixtureTest`) showed zero
  "Toplevel definition" occurrences on both the pre-phase base and HEAD, so `KotlinxDatetimeConsumerProofTest`'s
  own UtcOffset/toLocalDateTime KDoc narrative (unexercised by any live test method) was left untouched, per
  the plan's own conditional trigger not firing -- reported as an open question, not silently resolved.
  Final fresh full-suite run: 356 tests, 1 skipped (pre-existing), 0 failures, 0 errors, `BUILD SUCCESSFUL`.
  Both detached worktrees used for base-commit reproduction removed cleanly (confirmed via `git worktree
  list`). `REQUIREMENTS.md` deliberately NOT touched -- `HTMLDSL-01` stays Pending, owned by the closing plan
  102-04. `ROADMAP.md` hand-edited (102-03 ticked `[x]`, Progress row advanced to "3/4 In Progress") and this
  file (`Current Position` prose) -- no `gsd-tools` state-mutating subcommand invoked, per this project's own
  standing tooling-hazard discipline. See `.planning/phases/102-kotlinx-html-package-facade-merge-collision-hyphen-sanitization/102-03-SUMMARY.md`.
Stopped at: Plan 102-03 complete; plan 102-04 (CLOSING: whole-jar gate, fresh cache-cleared 7-module gate,
  disclosure docs, HTMLDSL-01/HTMLDSL-02 bookkeeping) is next.
Resume file: none -- run /gsd:execute-phase 102 to continue with plan 102-04.

Last session: 2026-10-24T05:02:00+02:00
  Executed plan 102-04 (Phase 102, kotlinx-html -- Package-Facade Merge Collision & Hyphen Sanitization,
  plan 4 of 4, CLOSING) top to bottom, 3 tasks. Task 1 (`e3cc7a49`) strengthened
  `KotlinxHtmlRealLibraryConsumerProofTest.kt` with a new whole-jar test: zero hyphenated `kotlinx/html`
  `.tasty` entries on a fresh derive, `Gen_consumer_tags$package.tasty` present, and `body`/`div`/`p` each
  resolve from exactly one derived package object (`Gen_consumer_tags$package$`, measured `javap` descriptors
  for both the generic `TagConsumer` and concrete-receiver overloads pasted verbatim) -- confirmed by
  independently re-deriving the real jar and inspecting it directly with `javap`/`unzip`, not only through
  the test's own assertions. The FIDELITY-01 scope guard (`assertEquals(2, htmlDefaultCollisions.size)`)
  confirmed unchanged. Task 2 (`79b4c56f`) ran a fresh cache-cleared 7-module gate: `kettle-model` (145),
  `kettle-metadata-frontend` (141), `kettle-mapper` (415), `kettle-consumer` (44) all green directly;
  `kettle-tasty-emitter` (748) run from a clean detached worktree at HEAD, dodging the same pre-existing dirty
  `TastyDump.kt` that blocked 102-02's own direct run; `kettle-testkit` (357, +1 over 102-03's own baseline)
  green, including `kotlinx-html-block-overload-gap` PASSED (FIDELITY-01 confirmed red-as-expected for a
  fourth time across the phase); `kettle-compiler-plugin` (661) carried the one already-disclosed
  `ArrowModuleCompileSmokeTest` ratchet-staleness failure -- independently re-confirmed by THIS plan's own
  fresh base-commit reproduction at the strict pre-phase base (`ebff1d58`, detached worktree, removed after),
  which PASSES there, confirming the failure is a real, deliberate, measured, non-regressive consequence of
  102-02's own merge-pass fix (dropping the real emitted-TASTY count from a true pre-fix 35 to a true
  post-fix 33 against a stale committed baseline of 34), not a silent or unexplained regression; written up
  as `102-GATE-EVIDENCE.md` (`PHASE102-GATE: PASS`, 11 `##` sections). Task 3 (this commit) disclosed
  `docs/FEATURE_PARITY.md` (HEAD-copy-staged via `git update-index --cacheinfo`, confirmed via
  `git diff --cached` showing only the four intended paragraph/row edits, the owner's own ~230-line
  uncommitted table reformat left untouched and unstaged) and `docs/SUPPORT.md`: closed the kotlinx-html
  Known-gap bullet's toplevel-collision/hyphen causes into a new Engine-fidelity-table row, kept the `html`
  block overload and named the newly-generalized curried-call-shape mechanism alongside it, disclosed two new
  findings (HTML-receiver-constructor `TagConsumer` parameter mismatch; kotlinx-datetime's genuinely
  unmeasured `UtcOffset` open question); corrected the Arrow `flatMap` paragraph and the multiplatform
  cross-file-facade bullet from "an open Dotty package-merge limit" to the measured fact (functions now
  co-located, a real Scala call unexercised). Finalized `102-VALIDATION.md` (`status: complete`,
  `nyquist_compliant: true`, a new `## Scope Decisions` section mirroring the gate evidence's own five).
  Hand-ticked `REQUIREMENTS.md` (HTMLDSL-01/02 both `[x]` Complete) and `ROADMAP.md` (Phase 102 `[x]`, SC3
  carries a dated premise correction, Progress row 4/4 Complete). `ARROW-COVERAGE-BASELINE.md` left
  untouched for a third time (not in this plan's own `files_modified`, owned by a different phase/plan) --
  flagged again for a later pass. The `kettle-toplevel-name-collisions` local project skill (untracked,
  `.claude/`-gitignored) was checked and found to ALREADY describe the merge pass correctly (not stale),
  contrary to 102-02/102-03's own worry that it might still call this bug class unfixable -- left unedited,
  as instructed, since no staleness was actually found. This file hand-edited throughout (frontmatter
  `status`, `Current Position`, this `Session Continuity` entry) -- no `gsd-tools` state-mutating subcommand
  invoked, per this project's own standing discipline. Full detail in `102-04-SUMMARY.md`.
Stopped at: Phase 102 FULLY CLOSED 2026-10-24 (4/4 plans, HTMLDSL-01/02 both Complete); this is the LAST open
  phase of milestone v2.7 (Community Gap Closure) -- all 9 phases (94-102) are now complete, 12/12
  requirements Complete. The milestone audit (`/gsd:audit-milestone`) is next, not yet run.
Resume file: none -- run /gsd:audit-milestone for v2.7 Community Gap Closure.

Last session: 2026-10-18T18:45:13+02:00
  Executed plan 89-01 (Phase 89, Foundation, Candidate Lock & Harness, plan 1 of 2) top to bottom, 2 tasks.
  Task 1 (`f13991ab`) added 9 new resolvable `*Probe` Gradle Configurations to
  `kettle-testkit/build.gradle.kts` (kotlinxSerializationJsonProbe, jacksonModuleKotlinProbe,
  moshiKotlinProbe, exposedCoreProbe, kotlinxCollectionsImmutableProbe, kotlinLoggingProbe,
  kotlinxHtmlProbe, koinCoreProbe, kotlinxCoroutinesCoreProbe), each pinned to an exact version literal
  re-verified live against repo1.maven.org immediately before editing, wired into `tasks.test` exactly like
  the existing `atomicfuProbe` pattern. Task 2 (`53408896`) ran a real sequential 10-probe
  `./gradlew :kettle-testkit:dependencies` resolution plus a throwaway, never-committed `printProbeFiles`
  init-script task, confirming all 10 locked candidates (these 9 plus the pre-existing, untouched
  `kotlinxDatetimeProbe`) resolve to the correct JVM headline jar; recorded the full sibling classpath per
  probe in `.planning/phases/89-foundation-candidate-lock-harness/89-RESOLUTION-EVIDENCE.md`
  (`PHASE89-RESOLUTION: PASS (10/10 probes resolve to the expected JVM headline jar)`). Two real findings
  beyond 89-RESEARCH.md's prediction (moshi's plain Java-core jar carries real Kotlin `@Metadata`;
  koin-core-jvm pulls a third Touchlab sibling `stately-strict-jvm`) recorded, not fixed. Scoped
  `:kettle-testkit:test --rerun`: configuration-cache clean, 293 tests / 2 failures / 0 errors / 1 skipped;
  both failures (`DataObjectFixtureTest`, `RequestBodyFixtureTest`) reproduced byte-for-byte on the phase's
  own pre-phase base commit (`b95c2945`) in a disposable detached worktree, confirming zero new failures.
  `REQUIREMENTS.md`/`ROADMAP.md` deliberately NOT touched -- plan 89-02 (the closing plan) owns
  COMMUNITY-01/02's ticks and the shared acceptance-template artifact. This file hand-edited directly (no
  `gsd-tools state`-mutating subcommand invoked, per this project's own standing tooling-hazard discipline).
  See `.planning/phases/89-foundation-candidate-lock-harness/89-01-SUMMARY.md` and
  `89-RESOLUTION-EVIDENCE.md`. Stopped at: Completed 89-01-PLAN.md.

Last session: 2026-10-08T19:16:22+02:00
  Executed plan 75-01 (Phase 75, Version Matrix Core & Consumer-Path Skew Extension, plan 1 of 9, Wave 1,
  KOTVER-01/02) top to bottom, 2 tasks. Task 1 (`81113e3e`) re-verified Kotlin/kctfork currency live against
  Maven Central metadata (kotlin-gradle-plugin and dev.zacsweers.kctfork:core maven-metadata.xml, plus a
  direct kctfork-0.14.0 POM fetch) rather than trusting 75-RESEARCH.md's own research-date snapshot: Kotlin
  2.4.21 is now newest stable, but no kctfork release pins it exactly (0.14.0's own POM pins 2.4.20), so fell
  back to 2.4.20 per the plan's own documented fallback rule. Added `kettleKotlinLine19Version=1.9.25` and
  `kettleKotlinLine20Version=2.0.21` to `gradle.properties` immediately above `kettleKotlinVersion` (bumped
  2.4.0 -> 2.4.20), bumped `kctfork` 0.13.0 -> 0.14.0 in `gradle/libs.versions.toml` in the SAME commit, and
  extended `build.gradle.kts`'s `printResolvedVersions` with a fifth `kettleKotlinMatrix=<l19>,<l20>,<current>`
  line (reading the CONFIGURED values, never the `-PkotlinVersion` override). Verified: default
  `printResolvedVersions`, the `-PkotlinVersion=2.0.21` override, and `:kettle-compiler-plugin:dependencies`'s
  resolved `kotlin-compiler`/`kotlin-compiler-embeddable` both landing on `2.4.20` -- all as expected; the
  anti-hardcode guard grep stayed clean. Task 2 (`fdc25e48`) ran the real default-leg (no `-P`)
  `./gradlew build --continue`: BUILD FAILED in 6m16s, 3 failing tasks. Classified each: 2 (`:kettle-runtime:
  compileTestScala`, plus `DataObjectFixtureTest`/`RequestBodyFixtureTest` inside `:kettle-testkit:test`) are
  byte-identical to the project's own known pre-existing set (Phase 70/71/72 `deferred-items.md`); the third
  (`:kettle-compiler-plugin:compileKotlin`, two real errors -- an `OPT_IN_USAGE_ERROR` on direct
  `MESSAGE_COLLECTOR_KEY` access in `KettleTastyPipeline.kt:74`, and a K1-API-deprecated-to-error break on
  `IrProperty.hasAnnotation(...)` in `IrModuleExtractor.kt:538`) was confirmed as a genuine NEW
  bump-regression via a pre-bump (`37c175f8`) detached-worktree `--rerun-tasks` recompile (clean there,
  broken here) -- then deliberately left UNFIXED per this plan's own explicit instruction not to widen scope
  into `kettle-compiler-plugin/src/main`, documented instead as a blocker in `75-01-SUMMARY.md` and a new
  `deferred-items.md` (which also logs an unrelated, pre-existing `kettleScalaLtsVersion` doc/gradle.properties
  drift found in passing: docs say `3.3.8`, actual value is `3.9.0`). Updated `docs/version-configuration.md`
  (new matrix-key rows, five-line `printResolvedVersions` sample, kctfork-lockstep bump procedure).
  `REQUIREMENTS.md` deliberately NOT touched -- 75-09 (this phase's own closing plan) owns the KOTVER-01/02
  tick, per this project's own `kettle-gsd-plan-bookkeeping` convention. `ROADMAP.md` and this file (Current
  Position, frontmatter `status`) hand-edited directly -- zero `gsd-tools state`-mutating subcommand invoked,
  per this project's own standing `kettle-gsd-tools-state-corruption-hazard` discipline.
Stopped at: Plan 75-01 (Wave 1) complete; plans 75-02..75-08 remain, then 75-09 (CLOSING). A confirmed,
  unfixed `kettle-compiler-plugin/src/main` bump-regression blocks that module's kctfork-driven test suite on
  the default leg -- see `75-01-SUMMARY.md`'s "Deferred Issues" section and
  `.planning/phases/75-version-matrix-core-consumer-path-skew-extension/deferred-items.md`.
Resume file: none -- run /gsd:execute-phase 75 to continue with plan 75-02.

Last session: 2026-10-08T15:36:00.000Z
  Executed plan 74-04 (Phase 74, Ground-Truth Spike — Kotlin Version Compatibility, plan 4 of 5, Wave 3,
  KSPIKE-04). One commit (`194569cc` docs: measure K1/K2 IR-shape divergence and full-suite census per Kotlin
  line). Both tasks run against a single reused detached scratch worktree (`${TMPDIR}/kettle-kspike-74-04`),
  reset with `git checkout -- . && git clean -fdq -- kettle-compiler-plugin/src` between legs: 2.4.0
  (baseline, no patch), 2.0.21 (74-01's compat patch, 4 deleted non-protected test files, reusing 74-03's own
  L3 recipe), 1.9.x via L2 1.9.25-forced (74-01's 1.9.25 compat patch + 74-03's own `74-03-harness-0.4.1.patch`
  + 5 deleted non-protected test files, per the plan's own `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`
  fallback rule). Task 1 ran the five IR-shape-sensitive classes plus a new throwaway
  `KspikeIrShapeDumpTest` probe (version-neutral: `IrFile.declarations`/`IrClass.declarations`/`.kind`/
  `.isData`/`IrDeclaration.origin`/`isFakeOverride` only, no pre-unification parameter-list API) against one
  fixed multi-construct `Shapes.kt` fixture: real 143-line declaration-origin + normalized-`KModule` dump
  captured on 2.4.0 (confirms `Point.equals` -> `GENERATED_DATA_CLASS_MEMBER`, `Named.toString` -> `DEFINED`),
  `BLOCKED` on both forced-older lines (`onIrModule` never fired — the SAME classpath/metadata-ceiling root
  cause 74-03 first surfaced, triggered here by the fixture's own enum/value-class/JvmStatic/`uppercase()`
  constructs). Beneath that shared ceiling, a genuine K1-vs-K2 divergence WAS measured:
  `DataClassIrOriginTest`'s bare Point/Named fixtures (no enum/value-class/JvmStatic/uppercase) reach IR
  generation cleanly on 2.0.21 (5/7 PASS) but fail to on 1.9.25 (1/7 PASS), because 1.9.25's own
  metadata-read ceiling (`"expected version is 1.9.0"`) is narrower than 2.0.21's (`"2.0.0"`-`"2.1.0"`) and is
  crossed by ordinary data-class synthesis alone — confirmed via one ad hoc, uncommitted diagnostic (isolated
  bare-`Point` compile on 1.9.25 alone), discarded after use, not part of the committed probe.
  `KSPIKE04-K1-K2-DIVERGENCE: observed`. Task 2 ran the FULL `kettle-compiler-plugin` suite once per line
  (background, polled to `BUILD SUCCESSFUL|BUILD FAILED`, legs sequential never concurrent): 2.4.0 is 104
  classes/601 tests/0 failures (clean baseline); 2.0.21 is 100 classes/550 tests/524 failures (99 of 100
  classes fail — the sole survivor `KModuleNormalizerTest`, the only class that never calls
  `KettleCompilation.compile`); 1.9.x is 99 classes/536 tests/514 failures (98 of 99 classes fail, identical
  pattern). Every one of the combined 1038 failures classified by regex-scanning real JUnit messages: 0 are a
  genuine `UNCLEAN-API-FAILURE` (one textual `NoSuchMethodError` pattern hit was a test's own descriptive NAME,
  not a thrown exception — checked and excluded), 0 are a genuine behavioural `ASSERTION` divergence, 100%
  match the SAME classpath/metadata-ceiling root cause — confirming 74-03's own prediction that the ceiling
  recurs across a much larger fraction of the suite than its own 3-probe-class sample showed. Evidence:
  `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-ir-shape-divergence.txt`
  (full `## IR-shape tests per leg`/`## Dump diffs`/`## Machine-readable`/`## Full-suite census`/
  `## Interpretation`), plus `74-04-KspikeIrShapeDumpTest.kt.txt` (re-runnable probe source) and three per-leg
  irdump files (`74-04-irdump-{2.4.0,2.0.21,1.9.x}.txt`). `git status --porcelain -- kettle-compiler-plugin/`
  on the real checkout confirmed empty after every leg, after `git worktree remove --force`, and after the
  commit. `REQUIREMENTS.md` deliberately NOT touched (plan 74-05's own bookkeeping job per this plan's own
  "No verdict, no bookkeeping edits" scope note); `ROADMAP.md` (74-04-PLAN.md ticked `[x]`, own bullet detail
  added, Progress narrative updated) and this file hand-edited directly — no `gsd-tools state`
  mutating-subcommand invoked, per this project's own confirmed-hazard avoidance discipline (see 74-03's own
  session entry below for the reproduction). NEXT STEP: plan 74-05 (wave 4, `74-VERDICT.md` synthesis +
  bookkeeping close, CLOSING) is next.
Stopped at: Plan 74-04 (Wave 3) complete; plan 74-05 (Wave 4, CLOSING) remains, the last plan in Phase 74.
  See .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-04-SUMMARY.md and
  .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-04-ir-shape-divergence.txt.
Resume file: none -- run /gsd:execute-phase 74 to continue with plan 74-05.

Last session: 2026-10-08T14:44:48.000Z
  Executed plan 74-03 (Phase 74, Ground-Truth Spike — Kotlin Version Compatibility, plan 3 of 5, Wave 2,
  KSPIKE-02). One commit (`1156ccee` docs: measure kctfork 0.4.1/0.6.0 driving KettlePluginRegistrar). Both
  tasks run against a single reused detached scratch worktree (`${TMPDIR}/kettle-kspike-74-03`), reset with
  `git checkout -- . && git clean -fdq -- kettle-compiler-plugin/src` between each of 5 legs: L0 (2.4.0/
  0.13.0 baseline, no patch — confirmed PASS 7/7+5/5+8/8 on the three probes), L1 (1.9.23/0.4.1, 74-01's own
  1.9.25 compat patch + a real-measured 2-line protected-set `DataClassIrOriginTest.kt` fix + 5 deleted
  non-protected test files), L2 (1.9.25-forced/0.4.1, byte-identical harness/outcomes to L1 — confirms
  `KSPIKE02-FORCE-1.9.23-TO-1.9.25-CLEAN: yes`), L3 (2.0.21/0.6.0, 74-01's 2.0.21 compat patch, 4 deleted
  non-protected files, zero protected-set edits needed), CTL (cross-major control: 1.9.25 forced, kctfork
  NOT forced, stays 0.13.0). Real dependency-resolution proofs (`:kettle-compiler-plugin:dependencies
  --configuration testRuntimeClasspath`) confirmed every SKILL.md-documented kctfork pairing resolves
  exactly as claimed, including kctfork 0.4.1's own natural `kotlin-compiler-embeddable:1.9.23` and the
  1.9.23→1.9.25 force-up arrow. CTL's real run threw a clean `NoSuchMethodError:
  K2JVMCompilerArguments.setJvmDefaultStable` before any Kettle logic ran — `UNCLEAN-API-FAILURE`, proving
  per-line kctfork pinning is load-bearing, not cosmetic. L1/L2/L3 all showed zero `UNCLEAN-API-FAILURE`
  symptoms (no NoSuchMethodError/NoClassDefFoundError/ClassCastException/AbstractMethodError/
  IncompatibleClassChangeError anywhere) but ALSO never reached a clean PASS — a new, previously-unmeasured
  finding: `KettleCompilation.run`'s `inheritClassPath = true` puts `kotlin-stdlib-2.4.0.jar` (compiled by
  the repo's own KGP 2.4.0 pin, untouched by this plan's `:kettle-compiler-plugin`-scoped init-script force)
  on the SAME classpath the forced-DOWN in-process `kotlinc` must read, and every forced-older compiler's
  metadata-reader ceiling sits below 2.4.0 (quoted verbatim: `"can read versions up to 2.0.0"`), so every
  compile attempt — even `class Foo` — fails during classpath/stdlib resolution before Kettle's plugin logic
  ever runs. Classified `KSPIKE02-<leg>-FAILURE-KIND: COMPILE` (a genuinely new third failure axis distinct
  from both `UNCLEAN-API-FAILURE` and a real behavioural `ASSERTION` divergence), explained explicitly in
  the evidence transcript's Interpretation section rather than forced into either of the plan's two
  anticipated buckets. Evidence: `.planning/phases/74-ground-truth-spike-kotlin-version-compatibility/
  evidence/74-03-kctfork-drive.txt` (full `## Leg preparation`/`## Results per leg`/`## Failures`/
  `## Machine-readable`/`## Interpretation`), plus two throwaway harness patches (`74-03-harness-0.4.1.patch`:
  1 file/2 deletions; `74-03-harness-0.6.0.patch`: `# no harness patch needed`). `git status --porcelain --
  kettle-compiler-plugin/` on the real checkout confirmed empty after every leg and after the commit.
  `REQUIREMENTS.md` deliberately NOT touched (plan 74-05's own bookkeeping job); `ROADMAP.md` (74-03-PLAN.md
  ticked `[x]`, own bullet detail added) and this file hand-edited directly — `gsd-tools state
  advance-plan`/`state update-progress`/`state record-session` were each tried and found to DESTRUCTIVELY
  TRUNCATE this file (995 lines collapsed to 14 on the first attempt, confirmed via `git diff --stat` and
  immediately reverted via `git checkout -- .planning/STATE.md` before any commit), so this project's own
  documented hand-edit convention was followed instead; `state record-metric` appears safe (only appends a
  Performance Metrics row) and was kept. NEXT STEP: plan 74-04 (K1/K2 IR-shape divergence, full-suite census,
  wave 3) is next.
Stopped at: Plan 74-03 (Wave 2) complete; plan 74-04 (Wave 3) remains, then 74-05 (Wave 4, CLOSING). See
  .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/74-03-SUMMARY.md and
  .planning/phases/74-ground-truth-spike-kotlin-version-compatibility/evidence/74-03-kctfork-drive.txt.
Resume file: none -- run /gsd:execute-phase 74 to continue with plan 74-04.

Last session: 2026-10-08T00:26:00.000Z
  Executed plan 72-04 (Phase 72, Regression Fixtures & Real-Library Validation Sweep, plan 4 of 6, Wave 2 —
  run concurrently with 72-05 in the same shared working tree). Three atomic commits (`65a7d42c` test:
  atomicfu, `bf7e9414` test: serialization-core, `58ff0c3a` test: ktor-client-core). Task 1 measured
  `atomicfu-jvm:0.33.0`'s real jar shape first (`javap`/`unzip`), then drove it through the real
  `DerivedJarAssembler` and a real Scala 3 `-Werror` consumer: `actual class` `AtomicInt`/`AtomicLong`/
  `AtomicBoolean`/`AtomicRef`, `actual fun` `atomic(...)`, `actual var` `value`, the dotted
  `AtomicFU.common.kt` facade's `atomicArrayOfNulls` (72-02's fix directly load-bearing), and two
  monomorphic `actual typealias` (`locks.ReentrantLock`/`locks.SynchronizedObject`) all executed on a real
  JVM (`KMP-06-ATOMICFU-E2E: 5|true|11|b|true|8|3|false`). A genuine measurement-driven test-code fix: the
  plan's own naive "skipped/unsupported mentions X" check false-positived on atomicfu's `loop` overloads
  (which legitimately mention `AtomicInt`/`AtomicLong`/etc. as PARAMETER types in an unrelated, pre-existing
  `Nothing`-vs-`Void` return-type mismatch) -- rewrote the check to scope to each entry's own declaration
  name, not the whole free-text message. Task 2 derived the real `kotlinx-serialization-core-jvm:1.11.0`
  jar: both halves of the real two-part multifile `SerializersKt` facade (`serializer(Type)` jvm half +
  `serializer(KClass)` common half, called via `serializer(kc)()` -- Kettle's own curried spelling for this
  extension function) merged into ONE derived facade and both invoked in the same probe -- a second
  real-library MULTIFILE-01/02 data point beyond `kotlinx-datetime` (`KMP-06-SERIALIZATION-E2E:
  kotlin.String|kotlin.Int|kettle.Id|STRING|kotlin.collections.ArrayList`). A second genuine finding,
  routed forward not fixed: `PrimitiveKind.STRING.toString()` through the derived facade does NOT delegate
  to the real host's `SerialKind.toString()` override (returns the Scala-synthesized class name
  `PrimitiveKind$STRING$` instead of `"STRING"`) -- confirmed general (zero multiplatform relationship),
  worked around via an identity/equality check instead of `toString()`. `Platform_commonKt` (the dotted
  `.common.kt` file 72-02's fix targets) correctly produced NO facade at all -- confirmed via `javap` that
  every one of its members is Kotlin-`internal` (unmangled, `@PublishedApi`-style), not a regression. Task 3
  derived the real `ktor-client-core-jvm:3.6.0` jar: `actual object`+`actual fun` (`ProxyBuilder.socks`),
  two `actual typealias` (`ProxyConfig`/`SocketTimeoutException`), `actual class`+`actual constructor`
  (`ConnectTimeoutException`) all executed on a real JVM without ever calling `HttpClient { }`
  (`KMP-06-KTOR-E2E: SOCKS|true|t|c|true`). The plan's own `<interfaces>` block's assumed package paths for
  the two dotted units were wrong (measured real paths: `io.ktor.client.io.PlatformStaticConfig_jvmKt`,
  `io.ktor.client.statement.DispatcherSwitching_jvmKt`, not `io.ktor.client.engine` as assumed) -- corrected
  via direct `unzip -l`/`javap`, not left unverified. The plan's fourth target, ktor's own `actual val`
  extension property `ProxyConfig.type`, could NOT be exercised at all: Kettle's metadata front-end refuses
  EVERY extension property with a receiver type outright (confirmed via a positive, hard-asserted
  `frontEndDiagnostics` check, not merely absence from `skipped`/`mapperUnsupported` -- the refusal happens
  before the mapper/emitter ever see it, so `ProxyConfigJvm$package`'s own derived member list is simply
  `[resolveAddress, <init>, ProxyConfig]`). Classified NOT expect/actual-specific: the SAME derivation run
  independently refuses ~15 entirely unrelated, non-`actual` extension properties with the byte-identical
  reason text, and `KotlinxDatetimeConsumerProofTest`'s own KDoc already documents the identical refusal for
  `isoDayNumber` -- per the plan's own genuine-gap protocol, no "closest equivalent call" exists (nothing
  was ever emitted), so the probe's own joined E2E value shrank from the plan's originally-specified 6
  fields to 5, fully documented in the test's own KDoc, the evidence file's own `## Gap found` section, and
  this plan's SUMMARY. Zero expect/actual-specific defect across all three libraries (31 skipped + 135
  mapperUnsupported entries total, every one classified a pre-existing general limit: `$default`-bridge-
  absent, name-mangled value-class methods, forwarders to non-public statics, companion-object-descriptor
  mismatches, primitive-vs-boxed-return erasure, reified-type-parameter/FUTURE-01, suspend-with-default/
  SUSPEND-02, `@JvmInline`-with-default/FUTURE-05, sealed-hierarchy-unemittable-child/SEALED-01, class-level
  type-parameter bound/BOUNDS-02 residual, default-argument overload collision/FIDELITY-01). Evidence
  committed: `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/
  72-04-real-library-sweep.txt` (per-library jar-shape measurements, every skip/unsupported entry
  classified, E2E markers, MULTIFILE-01/02 observation, the one Gap found, sweep-wide machine-readable
  block: `KMP-06-SC3-LIBRARIES-PROVEN: 3/3`, `KMP-06-SC3-EXPECT-ACTUAL-SPECIFIC-DEFECTS: 0`,
  `KMP-06-SC3-KNOWN-LIMIT-HITS: 1`, `KMP-06-HTTPCLIENT-CALLED: false`, `KMP-06-SC3-MAIN-SRC-CHANGED: 0`).
  `REQUIREMENTS.md` deliberately NOT touched -- KMP-06 stays Pending, per this plan's own `<output>`
  instruction (only the closing plan, 72-06, ticks it). This plan ran concurrently with 72-05 in the same
  Wave 2 (shared working directory/`.git` index, not separate worktrees) -- every commit here used an
  explicit pathspec (`git commit -- <paths>`) after a `git diff --cached --stat` confirmation immediately
  beforehand; zero cross-contamination with 72-05's own concurrently-added files
  (`KotlinxDatetimeExpectActualShapesTest.kt`, `ExpectActualShapesTest.kt`), confirmed via `git status
  --short` before each add. `ROADMAP.md` (72-04-PLAN.md ticked `[x]`, own bullet detail added) and this file
  hand-edited -- per this project's own standing `kettle-gsd-plan-bookkeeping` discipline, `gsd-tools
  roadmap update-plan-progress`/`state advance-plan` NOT invoked for either file (the former was tried
  read-only to confirm status; it made no edits). NEXT STEP: both Wave 2 plans (72-04, 72-05) are now
  complete; 72-06 (Wave 3, CLOSING) is next.
Stopped at: Plans 72-04 and 72-05 (Wave 2) both complete; plan 72-06 (Wave 3, CLOSING) remains. See
  .planning/phases/72-regression-fixtures-real-library-sweep/72-04-SUMMARY.md,
  .planning/phases/72-regression-fixtures-real-library-sweep/72-05-SUMMARY.md, and
  .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-04-real-library-sweep.txt.
Resume file: none -- run /gsd:execute-phase 72 (or /gsd:plan-phase 72 if 72-06 is not yet planned) to close
  Phase 72.

Last session: 2026-10-08T00:19:00.000Z
  Executed plan 72-05 (Phase 72, Regression Fixtures & Real-Library Validation Sweep, plan 5 of 6, Wave 2 —
  run concurrently with 72-04 in the same shared working tree). Two atomic commits (`52677215` test:
  datetime re-check, `77439f9c` test: coroutines re-check). Task 1 measured kotlinx-datetime-jvm:0.8.0's
  FULL jvm-source `actual`-declaration inventory via a real `git clone --branch v0.8.0` (154 lines: 57 fun,
  52 val, 12 override, 9 constructor, 7 companion, 7 class, 5 operator, 5 object, 1 typealias; zero
  interface/annotation class), resolving 71-RESEARCH.md's own Open Question 2 by exhaustive measurement.
  New `KotlinxDatetimeExpectActualShapesTest` names each already-working call by the specific `actual` kind
  it routes through (companion object + val UTC, fun of, fun currentSystemDefault, val id/totalSeconds,
  override equals) against the real derived jar, real `-Werror` scalac, real JVM
  (`KMP-06-DATETIME-E2E: 0|Europe/Warsaw|true|false|true`); every one of the derivation report's 7
  skipped + 25 mapperUnsupported entries classified `expect/actual-specific: no`. A genuine, previously-
  unmeasured deviation was found and handled honestly rather than forced: the plan's own literal probe
  (`new FixedOffsetTimeZone(UtcOffset.ZERO)`, target string `"0|Europe/Warsaw|0|true|true"`) failed to
  compile on the real dotc "Toplevel definition UtcOffset" diagnostic even after routing the argument
  through `.offset` instead of the top-level factory the plan's own `<important_context>` already warned
  about -- measured that ANY Scala use of a `UtcOffset`-typed value, even a bare property read with no
  construction at all, independently hits that same already-known general collision. Separately (confirmed
  via `javap` on both the real and derived jar), `FixedOffsetTimeZone`'s own public single-arg `actual`
  secondary constructor is structurally unreachable regardless of argument spelling: Kettle's derived TASTY
  carries only a class's PRIMARY constructor (here `internal`-in-Kotlin-but-JVM-public, two-arg) --
  `kettle-mapper/KotlinToScala3Mapper.kt`'s own documented "exactly one constructor per class" design,
  general and pre-existing, not expect/actual-specific (confirmed: `LocalDateTime`/`LocalTime`'s own
  `actual` secondary constructors, which DO carry a defaulted parameter, are visibly logged under
  FIDELITY-01 in the same report; `FixedOffsetTimeZone`'s/`YearMonth`'s do not, since they carry no default,
  and are silently dropped with ZERO log entry at all -- named explicitly in evidence as the masked-gap-
  adjacent finding this re-check measured). Adapted the probe to the class's own deprecated, Int-returning
  `totalSeconds` convenience property plus two `equals` comparisons (true/false) instead, final value
  `"0|Europe/Warsaw|true|false|true"` -- fully documented in both the test's own KDoc and the SUMMARY's
  Deviations section; `KotlinxDatetimeConsumerProofTest`'s pre-existing 7 methods re-run green, zero
  regression. Task 2: `find kettle-coroutines-runtime -iname "*Test*"` confirmed the plan's own prediction
  exactly (`DispatchersTest` covers `actual object Dispatchers` + its `actual val`s only); new
  `ExpectActualShapesTest` (4/4 green) closes the gap -- `newFixedThreadPoolContext` (real multifile facade
  `ThreadPoolDispatcherKt`, a second independent MULTIFILE-01/02 real-library proof point),
  `CloseableCoroutineDispatcher`/`CancellationException` (both monomorphic typealiases, the former a
  real-library KMP-05-scope NEGATIVE control since it expands to a Kotlin-authored class), and
  `CompletionHandler` (the public typealias from the dotted `CompletionHandler.common.kt` file 72-02 fixed)
  -- all against the real, unmodified `kotlinx-coroutines-core-jvm:1.8.0` jar. Re-derived fresh
  (`--rerun-tasks`): `common$package` skip count stays 0, confirming 72-02's fix holds and is now proven on
  the real consumer, not just the derivation report. All 46 skip lines classified `expect/actual-specific:
  no` (grouped: 34 `$default`-bridge-absent, 4 value-class name-mangling, 3 non-public-static-forwarder, 2
  bare-Object-descriptor, 1 suspend-forwarder-mismatch, 1 operator-absent, 1 generic-erasure). Full module
  suite green, 15/15 tests across 5 classes; the `:kettle-runtime:compileTestScala` pre-existing failure
  this plan's own `<important_context>` warned about did not block this run (no `-x` flag needed). Evidence
  committed: `.planning/phases/72-regression-fixtures-real-library-sweep/evidence/
  72-05-datetime-coroutines-recheck.txt` (full inventory, every skip/mapperUnsupported entry classified for
  BOTH libraries, masked-gap summary, machine-readable block: `KMP-06-SC4-MASKED-GAPS-FOUND: 1`,
  `KMP-06-SC4-MASKED-GAPS-OPEN: 0`, `KMP-06-SC4-EXPECT-ACTUAL-SPECIFIC-DEFECTS-OPEN: 0`,
  `KMP-06-SC4-MAIN-SRC-CHANGED: 0`). `REQUIREMENTS.md` deliberately NOT touched -- KMP-06 stays Pending,
  per this plan's own `<output>` instruction and this project's `kettle-gsd-plan-bookkeeping` skill (only
  the closing plan, 72-06, ticks it). This plan ran concurrently with 72-04 in the same Wave 2 (shared
  working directory/`.git` index, not separate worktrees) -- every commit here used an explicit pathspec
  (`git commit -- <paths>`) after a `git diff --cached --stat` confirmation immediately beforehand; zero
  cross-contamination with 72-04's own concurrently-added files (`SerializationCoreRealLibraryConsumerProofTest.kt`,
  `KtorClientCoreRealLibraryConsumerProofTest.kt`), confirmed via `git status --short` before each add.
  `ROADMAP.md` (72-05-PLAN.md ticked `[x]`, own bullet detail added) and this file hand-edited -- per this
  project's own standing `kettle-gsd-plan-bookkeeping` discipline, `gsd-tools roadmap update-plan-progress`/
  `state advance-plan` NOT invoked for either file. NEXT STEP: 72-04 (also Wave 2) is running concurrently
  in this same session; 72-06 (Wave 3, CLOSING) remains after this wave merges.
Stopped at: Plan 72-05 complete; plan 72-04 (Wave 2, concurrent) and 72-06 (Wave 3, CLOSING) remain. See
  .planning/phases/72-regression-fixtures-real-library-sweep/72-05-SUMMARY.md and
  .planning/phases/72-regression-fixtures-real-library-sweep/evidence/72-05-datetime-coroutines-recheck.txt.
Resume file: none -- 72-06 is next once 72-04 merges.

Last session: 2026-10-07T21:53:44.000Z
  Executed plan 72-03 (Phase 72, Regression Fixtures & Real-Library Validation Sweep, plan 3 of 6, Wave 1 —
  run concurrently with 72-01/72-02 in the same shared working tree). Four atomic commits (`52562e5a` test:
  compiler-plugin leg, `1aa0295c` build: kettle-testkit Gradle wiring, `c17b9001` refactor: a self-correction
  dropping phase/requirement-ID citations this plan's own first drafts had added to new KDoc/build-script
  comments -- caught against this plan's own explicit "no new citations" acceptance check before it could
  compound, `16f2b992` test: consumer leg + evidence). SC2's monomorphic `actual typealias` fixture is
  deliberately distinct from Phase 71's generic `AtomicRef<T>` fixture: `Lock = ReentrantLock` (a JDK
  platform-class expansion, atomicfu's real shape) and `Clock = FixedClock` (a Kotlin-authored-class
  expansion in the SAME module, kotlinx-coroutines' real `CloseableCoroutineDispatcher` shape), covering
  both jar-locality-gate outcomes in one fixture. Compiler-plugin leg (`ActualTypeAliasAcceptanceTest`, 3/3
  green): real-JVM execution (`KMP-03-PLUGIN-E2E: t=42|42|true|false`), confirms the actualised expect
  classes produce no classfile of their own, and a tasty-set parity check against a plain, non-`actual`
  typealias control (same source, `actual `/`expect` stripped) shows byte-for-byte identical sorted
  `.tasty` lists on both sides -- direct proof the `actual`-qualified case reuses the ordinary typealias
  mechanism verbatim, zero new code path. `kettle-testkit/build.gradle.kts` gained the
  `actualMonoAliasFixtureClasses`/`actualMonoAliasFixtureJar` tasks (reusing the existing
  `kotlinPinnedCompiler`/`kotlinPinnedStdlib` configurations verbatim) plus three new probe configurations
  (`atomicfuProbe`/`kotlinxSerializationCoreProbe`/`ktorClientCoreProbe`, pinned exactly to
  `atomicfu-jvm:0.33.0`/`kotlinx-serialization-core-jvm:1.11.0`/`ktor-client-core-jvm:3.6.0`) and four new
  `tasks.test` system properties -- verified the fixture jar builds (`FixedClock.class` present, `Clock`/
  `Lock.class` absent) and all three probes resolve the real pinned coordinates, plus confirmed the
  pre-existing `ActualTypeAliasConsumerProofTest` (Phase 71's own generic-alias proof) stays green and
  unaffected. Consumer leg (`MonomorphicActualTypeAliasConsumerProofTest`, 3/3 green), driven through the
  REAL production `DerivedJarAssembler`: zero `skipped`/`mapperUnsupported` mention of the alias names or
  alias-using members; a real Scala 3 `-Werror` consumer executes on a real JVM
  (`KMP-03-CONSUMER-E2E: t=42|42|true|false`); a real tasty-query read-back confirms `newLock`'s declared
  type still names the jar-local platform alias `Lock` (reusing the exact mechanism Phase 71 proved for its
  own non-generic `Lock` use site), while `newClock`'s declared type is RECORDED (not asserted) as
  `FixedClock` -- a Kotlin-authored-class expansion correctly falls outside the jar-locality gate's scope.
  Two transient Gradle infra failures (`java.io.EOFException` on `:kettle-testkit:test`'s report-writing
  step; a `:kettle-compiler-plugin:compileTestKotlin` compile error) hit mid-session, both caused by this
  wave's concurrently-running sibling plans (72-01/72-02) writing to/reading from the same shared working
  tree at the same time -- both vanished on an immediate `--rerun-tasks` re-run with zero code change
  (fresh JUnit XML: `tests="3" failures="0" errors="0"` both times), consistent with the shared-build-
  directory/git-index hazard 72-01/72-02 each independently found in their own sessions. `72-03-SUMMARY.md`
  written; `ROADMAP.md` (72-03's own Plans-list line ticked `[x]` with outcome) and this file hand-edited
  per this project's own `kettle-gsd-plan-bookkeeping` skill -- zero `gsd-tools` state/roadmap-mutating
  subcommand invoked. `.planning/REQUIREMENTS.md` deliberately left UNCHANGED (`KMP-03` stays `[ ]`/Pending
  -- only the closing plan, 72-06, ticks it). NEXT STEP: Wave 1 (72-01/72-02/72-03) is now fully merged;
  72-04/72-05 (Wave 2) and 72-06 (Wave 3, CLOSING) remain.
Previous session: 2026-10-07T21:53:00.000Z
  Executed plan 72-02 (Phase 72, Regression Fixtures & Real-Library Validation Sweep, plan 2 of 6, Wave 1 —
  run concurrently with 72-01/72-03 in the same shared working tree). Two atomic commits (`4e2e08f6` test:
  RED-first unit + producer-path acceptance tests plus Before/RED evidence; `8a24b43f` fix: the one-line
  `facadeBaseName` dot-to-underscore sanitisation plus After/regression-sweep/machine-readable evidence).
  Per the plan's own measure-first safeguard, Task 1 re-measured the gap on HEAD BEFORE any code edit: the
  real `kotlinx-coroutines-core-jvm:1.8.0` derivation report showed 4 `common$package` skip lines
  (`CompletionHandler.common$package`/`internal.Synchronized.common$package`, each logged twice) — gap
  confirmed present, not already fixed. RED-first unit test (`KotlinDeclsTest`, 5 cases) and a new producer-
  path acceptance test (`DottedSourceFileFacadeAcceptanceTest`, real kotlinc -> Kettle -> scalac -Werror ->
  JVM round trip over a real on-disk `Handlers.common.kt`) both failed against unmodified production code —
  the acceptance test's failure mode is a hard `IrGenerationExtensionException` compile failure (the
  producer path does not catch-and-skip the way the post-hoc jar-derivation path does), carrying the exact
  same `IllegalArgumentException: internal name must be slash-separated` as the real-jar measurement. GREEN:
  `KFileDecl.facadeBaseName` gained `.replace('.', '_')` after the extension strip, zero test edits. Real-
  jar re-derivation: `common$package` skips 0 (was 4), `backed` 102 (was 100, +2), `skipped` total 46 (was
  50, -4, zero new skips elsewhere) — both `CompletionHandler_common$package.tasty` and
  `Synchronized_common$package.tasty` now present. Full regression sweep green across kettle-model/mapper/
  metadata-frontend, tasty-emitter's `TastyAttributionPassTest`/`TypeAlias*` (including the pre-existing
  dotted-skip defensive test, confirmed unchanged and still passing), compiler-plugin's `TypeAlias*`/
  `TopLevelAndObjectAcceptanceTest`/`ArrowSourceFixtureTest`/`MultiFileSealedHierarchyAcceptanceTest`,
  testkit's three consumer-proof classes, and `kettle-coroutines-runtime:test`. Two transient Gradle infra
  failures (`NoSuchFileException` on a JUnit binary-result file, then `ClassNotFoundException:
  dev.kettle.testkit.TastyInspector`) hit mid-sweep, both caused by this wave's concurrently-running sibling
  plans (72-01/72-03) writing to the same shared `build/` output directories at the same time — neither
  mentioned a dotted file/alias/`$package`, both vanished on an immediate re-run with no code change, logged
  not fixed (same shared-`build/`-directory hazard 72-01 independently found in its own session). One
  unrelated file (`ActualTypeAliasAcceptanceTest.kt`) appeared modified mid-session from a concurrent
  sibling plan's own in-progress work — explicitly excluded from both of this plan's commits via
  `git diff --cached --stat` immediately before each commit. `72-02-SUMMARY.md` written; `ROADMAP.md`
  (72-02's own Plans-list line ticked `[x]` with outcome) and this file hand-edited per this project's own
  `kettle-gsd-plan-bookkeeping` skill — zero `gsd-tools` state/roadmap-mutating subcommand invoked.
  `.planning/REQUIREMENTS.md` deliberately left UNCHANGED (`KMP-06` stays `[ ]`/Pending — its own acceptance
  bar is the full real-library sweep, 72-04/72-05, not this one fix; only the closing plan, 72-06, ticks
  it). NEXT STEP: 72-01/72-03 (also Wave 1) are running concurrently in this same session; 72-04/72-05
  (Wave 2) and 72-06 (Wave 3, CLOSING) remain after this wave merges.
Previous session: 2026-10-07T23:46:00.000Z
  Executed plan 72-01 (Phase 72, Regression Fixtures & Real-Library Validation Sweep, plan 1 of 6, Wave 1 —
  run concurrently with 72-02/72-03 in the same shared working tree). Two atomic commits (`d1d0c8cf`
  test: class/fun/val/object kinds + plain-JVM tasty parity; `c475f7ec` test: evidence capture).
  `ActualDeclarationKindAcceptanceTest` (7 tests) drives each of the six `actual` declaration kinds
  (class, fun, val, object, interface, annotation class) through a real `-Xmulti-platform` kotlinc compile,
  the real unmodified `kettle-compiler-plugin`, a real Scala 3 `-Werror` consumer compile, and real JVM
  execution — all 7/7 green on first run, RED-first not applicable (plan's own stated expectation: targets
  already-shipped behavior), zero production code touched, zero Kettle warnings/runtime-backing skips. The
  fifth test confirms the multiplatform compile's `.tasty` set is byte-for-byte identical to a plain-JVM
  control (same source, every `actual ` keyword stripped); the annotation-class kind is proven by the same
  parity shape (`MyAnno.class` present / `MyAnno.tasty` absent on BOTH sides) plus a real reflective
  RUNTIME-annotation read on a real JVM. Zero gap found — consistent with Phase 70's own structural-
  equivalence finding; this plan adds exactly the real-scalac + real-JVM-execution leg Phase 70 left
  undone. One shared-`build/`-directory hazard (distinct from the git-index race the
  `gsd-parallel-wave-git-index-race` skill covers) surfaced on the first verification run: a concurrent
  Wave-1 agent's own simultaneous `:kettle-compiler-plugin:test` invocation caused a
  `NoSuchFileException` on Gradle's own JUnit binary-result aggregation file AFTER all 7 of this plan's own
  tests had already reported PASSED; a re-run ~30s later succeeded cleanly (`BUILD SUCCESSFUL`, same 7/7
  PASSED) — logged in `72-01-SUMMARY.md`, not a defect in this plan's own fixture. `72-01-SUMMARY.md`
  written; `ROADMAP.md` (72-01's own Plans-list line ticked `[x]` with outcome) and this file hand-edited
  per this project's own `kettle-gsd-plan-bookkeeping` skill — zero `gsd-tools` state/roadmap-mutating
  subcommand invoked. `.planning/REQUIREMENTS.md` deliberately left UNCHANGED (`KMP-02` stays `[ ]`/Pending
  — only the closing plan, 72-06, ticks it, after SC2/SC3/SC4 from the sibling Wave-1/Wave-2 plans are also
  confirmed). NEXT STEP: 72-02/72-03 (also Wave 1) are running concurrently in this same session; 72-04/
  72-05 (Wave 2) and 72-06 (Wave 3, CLOSING) remain after this wave merges.
Previous session: 2026-09-30T19:45:00.000Z
  Executed plan 67-02 (Phase 67, Flow/FlowCollector Support, plan 2 of 3). Two atomic commits (`5f8e050f`
  RED, `7dce74af` GREEN), both Scala legs green (29/29 tests, zero failures/skips). Four real, newly-measured
  findings fixed within-task, all Rule 1 (Bug): an onEach argument-cast placement correction, two genuine
  Kotlin-object/data-class-from-Scala interop findings (`.INSTANCE` access, getter-only property access), and
  one classpath-scoping fix (ScalaOracle's extra classpath sourced from the MAIN, not TEST, source set to
  avoid a real scala3-library version collision) — see Decisions above. `67-02-SUMMARY.md` written;
  `STATE.md`/`ROADMAP.md` hand-edited per this project's own discipline, no `gsd-tools` state/roadmap-
  mutating subcommand invoked. `.planning/REQUIREMENTS.md` left UNCHANGED (`COROUTINES-04` stays `[ ]`/
  Pending — only 67-03 ticks it). NEXT STEP: `/gsd:execute-phase 67` (plan 67-03, CLOSING).
Previous session: 2026-09-30T19:15:00.000Z
  Executed plan 67-01 (Phase 67, Flow/FlowCollector Support, plan 1 of 3). Two atomic commits (`7ea0362a`
  RED, `8cdc6a20` GREEN), both Scala legs green (26/26 tests, zero failures/skips), zero
  `deriveCoroutinesSlice`/`build.gradle.kts` diff. One naming-collision finding fixed within-task: the
  consumption extension renamed `collect` -> `collectFlow` (see Decisions above). `67-01-SUMMARY.md`
  written; `STATE.md`/`ROADMAP.md` hand-edited per this project's own discipline, no `gsd-tools`
  state/roadmap-mutating subcommand invoked for STATE.md itself (`roadmap update-plan-progress` used for
  ROADMAP.md only, diff verified before trusting it). `.planning/REQUIREMENTS.md` left UNCHANGED
  (`COROUTINES-04` stays `[ ]`/Pending — only 67-03 ticks it). NEXT STEP: `/gsd:execute-phase 67` (plan
  67-02, Flow operator support).
Previous session: 2026-09-28T11:10:29.969Z
  SCOPE CHANGE: a PRIOR execution attempt of this same plan was mid-flight through Task 1's own full
  blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun na
  koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone), redirecting
  this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5 full rerun covering
  Phases 39/40/41 together, rather than re-running it now. That prior attempt was killed cleanly (no
  orphaned Gradle processes); its one side effect (six evidence files elsewhere in this repo regenerated
  with non-deterministic temp-dir paths by the known stale-property bug) was reverted via `git checkout --`
  before this session resumed; `git status --porcelain` confirmed clean both before and after. Task 1 was
  therefore SKIPPED per the scope change (not run, not fabricated). Task 2 (`500cb90d`) proved the frozen
  boundary — commit-level attribution (exactly two commits, `bbbc0e7c`/`bdd27331`, carry DEFAULTBRIDGE-01's
  own semantic logic across FOUR `src/main` files) against a much wider raw `git diff` caused by an
  unrelated, concurrent, user-authorized repo-wide cleanup wave (already disclosed by 39-02/39-03-SUMMARY.md)
  — and wrote `39-GATE-EVIDENCE.md`: four PASS verdicts (SC1-SC4), each citing plans 39-01/39-02/39-03's own
  already-committed task-level evidence instead of a fresh sweep, honestly documenting the blanket-gate
  deferral rather than fabricating one. `deferred-items.md` created (Phase 39's first plan to touch it) with
  three named entries: the blanket-gate deferral, the class/object-member extension-function-with-default
  shape, and the `invoke$default`/`jvmMethodName` bonus fix. Task 3 hand-edited `REQUIREMENTS.md`
  (DEFAULTBRIDGE-01 ticked `[x]`/Validated, confirmed the ONLY commit across the whole phase touching that
  file), `ROADMAP.md` (Phase 39 `[x]` complete, Progress row 4/4 Complete 2026-09-16, all four plans listed
  with outcomes, v1.5 milestone-summary paragraph updated to "4/6 phases, 19 plans complete"), and this file
  — all hand-edited per this project's own discipline, no `gsd-tools` state-mutating subcommand invoked,
  frontmatter re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T13:00:00.000Z
  Executed plan 40-01 (Phase 40's own foundational spike, autonomous, 3 tasks) top to bottom. Task 1
  (`a3f33a4d`) built the permanent `varargFixture` source set + Gradle wiring + `VarargEvidence`, verified
  against real `javap`-measured `ACC_VARARGS` descriptors. Task 2 (`d15b5019`) recorded the pre-fix RED
  baseline via `VarargFixtureTest`: the negative control (`kettle.vararg.plain`) compiles/executes today;
  both trigger attempts (bare qualified `T*` call, and an import+bare-call fallback per plan 39-02's own
  prior finding) fail to compile today with a real, measured `kotlin.Array[String]` unresolved-reference
  dotc diagnostic. Task 3 ran the plan's own decisive spike: a throwaway, fully-reverted three-file
  production patch (`Scala3TypeMapping.kt`/`Scala3Tree.kt`/`Scala3TreePickler.kt`) plus a temporary,
  deleted-before-commit `VarargSpikeScratchTest.kt` drove Arms A/B/C/D through real
  `DerivedJarAssembler.assemble` + real `-Werror` scalac + real JVM execution. `VERDICT: C` — dotc erases
  a `scala.<repeated>[T]` parameter learned only from Kettle-written `.tasty` to
  `scala.collection.immutable.Seq`, never a raw array, and Kettle's own forwarder classfile carrying
  `ACC_VARARGS` (Arm D, a fourth throwaway patch to `ModuleFacadeRuntimeBacking.kt`, also reverted) makes
  zero difference — both produce the identical `NoSuchMethodError`. Committed (`17cd6296`)
  `40-SPIKE-FINDINGS.md` with the full per-arm table, evidence-file links, and the PLAN B re-scope
  recommendation for downstream plans; frozen boundary re-confirmed clean via `git diff --name-only`
  against every Kettle engine `src/main` tree across all three of this plan's own commits (empty). Since
  the verdict is C, appended the re-scope note to this file's own Blockers/Concerns section, per the
  plan's own explicit VERDICT-C instruction to do so and stop — this plan's own Task 3 is the plan's last
  task, so no separate "stop" action was needed beyond normal plan completion. `REQUIREMENTS.md`
  deliberately NOT touched: VARARG-01 stays Pending (this plan covers only the foundational spike +
  fixture infrastructure, not the actual fix — matches this project's own carried-forward discipline
  around multi-plan requirements, see `project_kettle_requirements_bug` in memory). `ROADMAP.md` hand-edited
  (Phase 40's own Plans list, Progress row 1/7 In Progress, v1.5 milestone-summary paragraph updated to
  "4/6 phases, 20 plans complete" plus a new Phase-40-in-progress paragraph naming the re-scope), and this
  file — all hand-edited per this project's own discipline (this repo's `STATE.md` format does not parse
  under `gsd-tools state advance-plan`, confirmed by a direct invocation attempt this session), frontmatter
  re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T15:13:11.000Z
  Executed plan 40-02 (generic `kotlin.Array<T>` representability, autonomous, 2 tasks) top to bottom. Task 1
  (`556c524d`, RED) deleted the obsolete negative pinning test and its now-false `PRIMITIVE_ARRAY_ELEMENTS`
  KDoc paragraph, replacing it with five positive tests (four in `Scala3TypeMappingTest.kt`, one in
  `kettle-tasty-emitter`'s own `JvmDescriptorsTest.kt` — confirmed via `build.gradle.kts` that `kettle-mapper`
  has no dependency on `kettle-tasty-emitter`, so no new inter-module dependency was added). 3 of 5 tests
  failed pre-fix as expected; the unrepresentable-element test already passed via the pre-existing recursive
  check. Task 2 (`6fbb2acc`, GREEN) added the `GENERIC_ARRAY` branch to `toScala3` plus a matching arity guard
  in `unrepresentableConstruct`/`unrepresentableReason`, reusing the existing, previously-unused
  `UnsupportedConstruct.APPLIED_GENERIC_TYPE` enum entry. `JvmDescriptors.kt`/`JvmErasure.kt` confirmed
  untouched (`git diff --name-only` empty). Both `:kettle-mapper:test` and `:kettle-tasty-emitter:test` full
  suites green with zero collateral test-expectation changes. `REQUIREMENTS.md` deliberately NOT touched:
  VARARG-01 stays Pending (this plan closes only the type-representability half of the gap; vararg call-site
  marking and forwarder-side ABI bridging are plans 40-03..40-07's own responsibility — matches this
  project's own carried-forward multi-plan-requirement discipline). `ROADMAP.md` hand-edited (Phase 40's own
  Plans list, Progress row 2/7 In Progress, v1.5 milestone-summary paragraph updated to "4/6 phases, 21 plans
  complete" plus an explicit note that 40-02 proceeded unaffected by `VERDICT: C`), and this file (Blockers/
  Concerns UPDATE note added distinguishing plan 40-02 from the still-blocked 40-03..40-07) — all hand-edited
  per this project's own discipline (this repo's `STATE.md` format does not parse under `gsd-tools state
  advance-plan`, per 40-01's own prior confirmed finding), frontmatter re-read to confirm it still parses as
  valid YAML before committing. An untracked file
  (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt`) appeared mid-session with
  no relation to this plan's own two files — left untouched and uncommitted, per this project's own prior
  cross-contamination handling precedent (37-07) given `"parallelization": true`.
Last session: 2026-09-16T15:46:00.000Z
  Executed plan 40-03 (`KValueParam.varargElementType` extraction plumbing, autonomous, 2 tasks, TDD) top
  to bottom, concurrently with plan 40-02 per this project's own `"parallelization": true` config (zero
  file overlap by design, confirmed in this plan's own `important_context`). Task 1 (`b926564b`, RED) added
  `VarargIrProbeTest.kt` (cloning `ContextParameterIrProbeTest`'s capture-and-freeze template) — measured,
  not assumed: `echo(vararg parts: String)` -> element `kotlin.String`; `echoPairs(vararg pairs:
  Pair<String,Int>)` -> element `kotlin.Pair` (generics erased at this layer); `echoInts(vararg ns: Int)`
  -> element `kotlin.Int`, param `type` the JVM-specialized `kotlin.IntArray`; both `countArray(parts:
  Array<String>)` and `plain(name: String)` carry null (negative controls) — all confirmed against the
  pinned `kotlin-compiler:2.4.0`, matching 40-RESEARCH.md's own HIGH-confidence Pattern 1 claim exactly,
  zero divergence. A final probe driving the real `IrModuleExtractor` pipeline failed to COMPILE (the RED
  signal) until Task 2. `MetadataMemberExtractionTest.kt` gained two tests for the metadata path's own
  symmetric mapping (directly-constructed `KmValueParameter`, vararg and non-vararg). Confirmed RED: both
  modules failed with `Unresolved reference 'varargElementType'`, zero `src/main` changes. Task 2
  (`9e04e3b3`, GREEN) added `KValueParam.varargElementType: KTypeRef?` (null default) plus a derived
  `isVararg`, appended AFTER `hasDefault` so `KotlinToScala3Mapper`'s three existing `{ (name, type) -> ...
  }` positional destructurings stay untouched; both `MetadataTypeMapper.KmValueParameter.toKotlin()` and
  `IrModuleExtractor.IrValueParameter.toKotlin()` populate it symmetrically. The two OTHER
  `KValueParam(...)` construction sites in `IrModuleExtractor` (outer-instance ctor param, extension
  receiver) deliberately left untouched — neither is ever built from a parameter that can be `vararg`. No
  `KModuleNormalizer.kt` tolerance needed — `DifferentialEquivalenceTest` stayed green with zero changes,
  confirming the field is genuinely symmetric (unlike Phase 38's metadata-only JVM-ABI fields).
  `kettle-mapper`/`kettle-tasty-emitter` fully untouched (empty `git diff --name-only`, and a repo-wide
  `grep -rn "varargElementType"` across both returns nothing). Full verification green across
  `kettle-model`/`kettle-metadata-frontend`/`kettle-compiler-plugin` — three of my own overlapping Gradle
  invocations (launched while waiting on a slow background command) collided with each other, producing
  infra-level failures (`java.io.EOFException`, then `java.nio.file.NoSuchFileException` on the shared
  `test-results/.../binary` files) at the very end of the `kettle-compiler-plugin:test` task, even though
  every individual test (including all six `VarargIrProbeTest` cases) had already reported PASSED in each
  overlapping run before the collision; a clean solo `--rerun-tasks` re-run confirmed `BUILD SUCCESSFUL`,
  cross-checked directly against the JUnit XML reports (`failures="0" errors="0"` everywhere, including
  `DifferentialEquivalenceTest` and `MetadataMemberExtractionTest tests="8"`) — not a real regression, an
  artifact of my own concurrent invocations. `REQUIREMENTS.md` deliberately NOT touched: VARARG-01 stays
  Pending (plumbing only; plans 40-04..40-07 still own the mapping/pickling/forwarder work — matches this
  project's own carried-forward multi-plan-requirement discipline). `ROADMAP.md` hand-edited (Phase 40's
  own Plans list, Progress row 3/7 In Progress, v1.5 milestone-summary paragraph updated to "4/6 phases, 22
  plans complete" plus an explicit note that 40-03 proceeded unaffected by `VERDICT: C`), and this file
  (Blockers/Concerns UPDATE note added distinguishing plan 40-03 from the still-blocked 40-04..40-07) — all
  hand-edited per this project's own discipline (this repo's `STATE.md` format does not parse under
  `gsd-tools state advance-plan`, per 40-01's own prior confirmed finding), frontmatter re-read to confirm
  it still parses as valid YAML before committing. The stray `VarargIrProbeTest.kt` file the concurrent
  40-02 session noted as "appeared mid-session, unrelated" was in fact MY OWN Task 1 file, created before I
  committed it — resolved by that commit (`b926564b`), no actual cross-contamination.
Last session: 2026-09-16T16:55:00.000Z
  Executed plan 40-04 (`scala.<repeated>[T]` TASTY pickling + mapper last-parameter marking + non-last/
  primitive-element refusals, autonomous, 3 tasks, TDD) top to bottom. Task 1 (`c66f3ee4` RED, `9abcda5f`
  GREEN) added `Scala3TypeRef.repeated(element)` (building `scala.<repeated>[T]`) and
  `Scala3TypeRef.SCALA_IMMUTABLE_SEQ` (`scala.collection.immutable.Seq`, erasing to
  `Lscala/collection/immutable/Seq;` -- the Seq-shaped descriptor 40-05's forwarder needs) to `kettle-model`,
  a defaulted `Scala3Param.isVararg` (every existing positional construction unaffected), and a hard
  `JvmDescriptors.descriptorOf` guard (`require`) refusing to erase `scala.<repeated>` at all -- structural
  enforcement of 40-RESEARCH.md's own Anti-Pattern. Task 2 (`84de467a` RED, `b8023b72` GREEN) changed
  `Scala3TreePickler.defDef`'s own-parameter clause to swap ONLY the PICKLED tpt for a repeated parameter to
  `Scala3TypeRef.repeated(...)`, leaving `Scala3Param.type` (the real host-descriptor-bearing `scala.Array[T]`
  mapping) untouched -- two `require`s guard malformed input. `RepeatedParamShapeAcceptanceTest` (new,
  cloning `AppliedGenericShapeAcceptanceTest`'s hand-built-unit + `ScalaOracle` + negative-control template)
  proved, through a REAL scalac under `-Werror`, that direct `T*` calls, a spread call, and an
  applied-element repeated parameter (a JDK `java.util.List[String]`, not `kotlin.Pair` -- avoiding spike Arm
  C's classpath confound) all TYPECHECK, with a negative control (`countArray`, `isVararg = false`) proving
  the assertion is not vacuous; COMPILE-ONLY by design, per `VERDICT: C` -- execution is plan 40-05's own
  proof bar. The spread-call consumer's own splice syntax (`xs*` vs `xs: _*`) is chosen via
  `ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 4)`, not hardcoded -- measured directly: `xs: _*` is a
  hard `-Werror` failure on the resolved 3.9.0 leg ("no longer supported for vararg splices"), a real Scala 3
  deprecation this session discovered while running the test, fixed inline (Rule 1) by making the syntax
  choice version-gated exactly as the plan's own action steps anticipated. Task 3 (`148a3b42` RED, `3f01dfcd`
  GREEN) changed `KotlinToScala3Mapper.mapFunction`'s value-parameter block to read the whole `KValueParam`
  (not just name/type), marking the last vararg parameter `isVararg = true` and refusing -- with located
  diagnostics, reusing `UnsupportedConstruct.OTHER` (no existing category fits either shape; already
  precedented elsewhere in this file for equally one-off refusals) -- a non-last vararg, a value-class-erased
  vararg, and a primitive-element vararg (`kotlin.IntArray` etc., since plan 40-05's forwarder adapter
  rebuilds the array via `ANEWARRAY`, reference arrays only). The two primary-constructor-parameter
  `Scala3Param` sites (`mapClassDef`/`mapEnumClass`) deliberately left untouched, per the plan's own explicit
  instruction -- a vararg PRIMARY CONSTRUCTOR parameter is unmeasured and no ROADMAP success criterion needs
  it. `VarargMappingTest` (new) covers every behaviour bullet, asserting on diagnostic CONTENT for both
  refusals, not merely absence. Full `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` suites green
  throughout, zero `*GroundTruthTest` expectation changes, frozen boundary clean
  (`RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt` untouched across all three tasks' own commits --
  plan 40-05's own job). `REQUIREMENTS.md` deliberately NOT touched: `VARARG-01` stays Pending -- this plan
  proves only the TASTY/signature-side typecheck against hand-built units; the requirement's own acceptance
  bar (real `org.http4k.routing.routes(vararg ...)` fixed, real JVM execution) needs plans 40-05/40-06.
  `ROADMAP.md` hand-edited (Phase 40's own Plans list entry for 40-04 ticked `[x]` with full detail, Progress
  row corrected to "4/7 In Progress" after `gsd-tools roadmap update-plan-progress 40` mangled the table
  row's own column alignment -- fixed by hand, v1.5 milestone-summary paragraph updated), and this file
  (Current Position/Progress/Performance Metrics/Blockers-Concerns all updated to reflect 40-04 COMPLETE,
  distinguishing it from the still-remaining 40-05..40-07) -- all hand-edited per this project's own
  discipline (`gsd-tools state advance-plan` still cannot parse this repo's own `STATE.md` format, confirmed
  again this session), frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Phase 59 CLOSED 2026-09-28 (plan 59-05, CLOSING -- 59-GATE-EVIDENCE.md SC1/SC3/SC4 PASS, SC2 PARTIAL)
  execute, starting with wave 4 (40-05, the forwarder `ACC_VARARGS` + Seq->Array bridge + synthetic rung-3
  GREEN proof). See .planning/phases/40-generic-array-vararg-support/40-04-SUMMARY.md and
  .planning/phases/40-generic-array-vararg-support/40-SPIKE-FINDINGS.md.
Resume file: None

Last session: 2026-09-16T14:45:00.000Z
  Executed plan 40-05 (autonomous, 3 tasks) top to bottom. Task 1 (`4af54efc`) gave
  `RuntimeBackingSpec.Forwarder` a `hostDescriptor`/`varargElementInternalName` pair (defaulted equal/null,
  guarded by an `init` invariant so the two can never fall out of sync), a `forwarderDescriptors` helper
  (replacing, not tripling, the duplicated descriptor-building expression at both `methodForwarders`/
  `extensionOperatorAliasForwarders`), and `resolveVarargDescriptorCollisions` (both overloads revert to
  their array descriptors when Seq-shaping collapses them onto one signature, with a located diagnostic on a
  new `RuntimeBackingSpec.varargCollisionDiagnostics` field, round-tripped through the sidecar). Fixed inline
  (Rule 1) one pre-existing `OperatorAliasRuntimeBackingSpecTest` negative control the new invariant broke
  (it overrode `descriptor` without `hostDescriptor`). Task 2 (`e09ce38d`) added the Seq-to-array adapter
  (`size`/`ANEWARRAY`/`DUP_X1`/`copyToArray`, branch-free) to `ModuleFacadeRuntimeBacking`'s forwarder body,
  re-keyed host verification onto `hostDescriptor`, appended collision diagnostics to `skippedMembers`, and
  added the explicit vararg skip to `CaseClassRuntimeBacking` -- verified via a real `CheckClassAdapter` pass
  on the generated facade (new `asm-util` test dependency) and javap-confirmed against the real
  `scala-library-2.13.18.jar` that `IterableOnceOps.size()I`/`copyToArray(Ljava/lang/Object;)I` both resolve
  through ordinary superinterface lookup. `ACC_VARARGS` deliberately never set anywhere (confirmed empty via
  `grep -rn "ACC_VARARGS" kettle-tasty-emitter/src/main`). Task 3 (`d1b094b4`) inverted plan 40-01's own RED
  baseline into the permanent GREEN rung-3 proof: the `varargFixture` derives, compiles four real Scala 3
  probes (direct/spread/parametrized-element/negative-control) under `-Werror`, and executes all four on a
  real JVM (3/2/2/4), on BOTH the 3.9.0 and 3.3.8 matrix legs, with the consumer's own compiled call site
  confirmed reaching `kettle/vararg/Echo$package$.echo(Lscala/collection/immutable/Seq;)I` and never
  `EchoKt` directly. Widened `ConsumerJarOracle.kotlinStdlibJar` to public (visibility-only diff) so
  `echoPairs`' `kotlin.Pair` reference resolves at compile time too. `REQUIREMENTS.md` deliberately NOT
  touched: `VARARG-01` stays Pending, per `40-04-SUMMARY.md`'s own explicit note that the requirement's
  acceptance bar is the real `org.http4k.routing.routes(vararg ...)` shape, plan 40-06's job. `ROADMAP.md`
  and this file hand-edited (Current Position/Progress/Performance Metrics/Blockers-Concerns updated to
  reflect 40-05 COMPLETE) -- `gsd-tools state advance-plan` still cannot parse this repo's own `STATE.md`
  format, confirmed again this session; `gsd-tools state update-progress`/`record-metric` were used where
  they worked. Frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Plan 40-05 complete; plans 40-06 (real http4k proof) and 40-07 (closing) remain, ready to
  execute, starting with wave 5 (40-06). See
  .planning/phases/40-generic-array-vararg-support/40-05-SUMMARY.md.

Last session: 2026-09-16T17:40:00.000Z
  Executed plan 40-06 (real http4k `routes(vararg ...)` proof, autonomous, 2 tasks) top to bottom. Task 1
  (`f54db32f`) measured Step 0 BEFORE writing any permanent test: `javap` against the resolved
  `http4k-core-6.58.0.0.jar` confirms `org/http4k/routing/HttpKt` declares `routes(RoutingHttpHandler...)`
  (`([Lorg/http4k/routing/RoutingHttpHandler;)L...;`) and `routes(Pair<Method,HttpHandler>...)`
  (`([Lkotlin/Pair;)L...;`), same name/class/return type, both `ACC_VARARGS`; a throwaway, uncommitted
  scratch spike (`Scratch4006Test.kt`, deleted before the real commit) established that the derived
  Scala-facing facade is `org/http4k/routing/Http$package$` -- NOT the real, untouched `HttpKt` classfile,
  which carries zero `.tasty`. Both overloads Seq-shape to the identical facade descriptor, so plan 40-05's
  `resolveVarargDescriptorCollisions` fires for real (located diagnostic confirmed in `d.skipped`). A
  previously-unmeasured consequence: plan 40-04's mapper marks `isVararg = true` from the Kotlin source
  shape alone, independent of the emitter's later collision decision, so the TASTY pickler still emits
  `scala.<repeated>[T]` for both -- a real Scala `T*`/spread call COMPILES `-Werror` but throws
  `NoSuchMethodError: 'org.http4k.routing.RoutingHttpHandler org.http4k.routing.Http$package$.routes
  (scala.collection.immutable.Seq)'` at real JVM execution (confirmed via the scratch spike before writing
  the permanent test). The new SC1 test hard-asserts everything measured TRUE regardless of the collision
  (facade declares `routes`, no unexpected skip/mapperUnsupported entries, T*/spread COMPILE, consumer
  Seq-shaped call site, zero direct `HttpKt` references, the facade's own correct array-shaped
  `INVOKESTATIC` to the real host) and RECORDS (never hard-asserts) the execution outcome. Updated the
  pre-existing `classParentApply` test's own KDoc (the only change to any pre-existing assertion in the
  whole 967-line file, confirmed via `git diff`). Task 2 (`270f93fd`) mirrored SC1's structure for
  `routes(vararg Pair<Method, HttpHandler>)` (SC2) -- `kotlin.Pair` constructed explicitly via
  `new kotlin.Pair(...)` with an explicit `Function1` type ascription on the lambda argument (a Scala
  `Tuple2` is NOT a `kotlin.Pair`) -- identical measured outcome (COMPILES, throws `NoSuchMethodError`).
  Ran the whole `Http4kConsumerProofTest` class fresh (`--rerun-tasks`, not cache-reused) on both Scala 3
  matrix legs (3.9.0, 3.3.8): 11/11 tests green on each. Rendered explicit verdicts: SC1 PARTIAL, SC2
  PARTIAL, SC3 PASS, SC4 PASS. `REQUIREMENTS.md` deliberately NOT touched: `VARARG-01` stays Pending --
  its own literal acceptance bar is not yet met; plan 40-07's own job is the final bookkeeping call given
  this measured PARTIAL. Created `.planning/phases/40-generic-array-vararg-support/deferred-items.md`
  (two entries: the routes-overload collision blocker with its routed `@targetName` follow-up, and the
  pre-existing `kettle.dataObjectEvidence.dir` stale-property hazard worked around -- not fixed -- by using
  plan 40-05's own already-correctly-wired `VarargEvidence` recorder for the two new tests only, leaving
  every pre-existing test's own evidence path in this file untouched). `ROADMAP.md` hand-edited (Phase 40's
  own Plans list entry for 40-06 ticked `[x]` with full detail, Progress table row corrected by hand after
  `gsd-tools roadmap update-plan-progress 40` again mangled the row's own column alignment -- exactly the
  same tool defect 40-04 already found -- v1.5 milestone-summary paragraph updated), and this file (Current
  Position/Progress/Performance Metrics/Blockers-Concerns all updated to reflect 40-06 COMPLETE) -- all
  hand-edited per this project's own discipline; `gsd-tools state advance-plan`/`state update-progress`
  both re-confirmed this session to still mis-parse this repo's own `STATE.md` format (the latter silently
  substituted STALE content from elsewhere in the file into `stopped_at`/`last_activity` -- caught via
  `git diff` before committing, reverted with `git checkout --`, then hand-edited instead). Frontmatter
  re-read to confirm it still parses as valid YAML before committing.
Last session: 2026-09-16T18:30:00.000Z
  Executed plan 40-07 (CLOSING, autonomous, 3 tasks) top to bottom. Task 1 attributed this phase's own 24
  commits (all dated 2026-09-16, filtered by date from a phase-NUMBER-reused git history -- an unrelated,
  much-earlier "TASTY driver harness" Phase 40 also used `(40-0X)` commit tags) via `git show --stat` on
  every `feat`/`test` commit, confirmed each of the 11 real engine `src/main` files still carries its own
  semantic change verbatim in `HEAD` by a fresh `grep -n` re-confirmation, and wrote `40-GATE-EVIDENCE.md`:
  SC1 and SC2 both rendered PARTIAL (real http4k `routes(vararg RoutingHttpHandler)`/`routes(vararg
  Pair<Method, HttpHandler>)` collide on an identical Seq-shaped facade descriptor on the derived
  `org/http4k/routing/Http$package$` facade; plan 40-05's collision fallback correctly reverts both to array
  descriptors, but plan 40-04's TASTY pickler marks `isVararg` from Kotlin source shape alone, independent
  of that later emitter decision, so a real Scala `T*` call COMPILES `-Werror` but throws
  `NoSuchMethodError` at real JVM execution -- quoted verbatim from `evidence/40-06-sc{1,2}-*.txt`, not
  paraphrased), SC3 and SC4 both PASS. The mid-phase `VERDICT: C` re-scope (40-01) is recorded as its own
  section citing all four spike-arm evidence files. The 11-file engine frozen boundary matches this phase's
  own post-re-scope `<interfaces>`-block expectation EXACTLY, with zero unexplained divergence (a first for
  this phase -- every other v1.5 closing plan found at least one unplanned extra file); one
  `kettle-testkit/.../ConsumerJarOracle.kt` test-infrastructure file (the `kotlinStdlibJar` visibility
  widening) disclosed separately, per this project's own convention. `git status --porcelain --ignored`
  confirmed the stale `*Evidence.dir`-regeneration hazard (STATE.md carried-forward item 5) did NOT recur
  this phase, unlike 39-04. Task 2 added eight more `deferred-items.md` entries beyond plan 40-06's original
  two (fully type-erased generic varargs, primitive-element varargs, case-class vararg forwarding,
  constructor vararg parameters, vararg-on-default-overload combination, the `ACC_VARARGS`
  non-load-bearing note, and the recurrence-check entry itself), then made the closing bookkeeping call:
  re-reading `40-GATE-EVIDENCE.md`'s own SC1/SC2 PARTIAL verdicts, `VARARG-01` is LEFT `[ ]`/Pending in
  `REQUIREMENTS.md` (checkbox and mapping-table row both unchanged), with a new trailing "Last updated" note
  explaining exactly why, per this plan's own explicit instruction not to force a tick that is not true.
  Confirmed this closing plan's own commit is the ONLY Phase-40 commit touching `REQUIREMENTS.md`
  (`git log --oneline -- .planning/REQUIREMENTS.md` showed zero prior Phase-40 commits). Task 3 closed
  `ROADMAP.md` (Phase 40 `[x]`, Progress row `7/7 Complete 2026-09-16`, the stale "need re-planning" mid-phase
  warning removed, the Phase 40 Plans-list entry for 40-07 filled in, the long Phase-40 narrative paragraph
  rewritten from "IN PROGRESS (6/7 plans complete)" to "CLOSED 2026-09-16", and the v1.5 milestone-summary
  paragraph corrected from "4/6 phases, 22 plans complete" to "5/6 phases, 26 plans complete" -- a Rule-1 bug
  fix: the "22 plans complete" figure had already drifted stale by plan 40-06's own close, since 36+37+38+39
  alone already summed to 19 and 40-01..40-06 added 6 more = 25, not 22; recomputed here as 36(2)+37(7)+
  38(6)+39(4)+40(7)=26) and this file (frontmatter `completed_phases: 5`, `stopped_at`/`last_activity`
  rewritten for Phase 40's close, Current Position repointed to Phase 41/plan-phase-41, Performance Metrics
  Recent Trend/table row updated, Blockers/Concerns' `RE-SCOPE NEEDED` chain resolved and every other
  carried-forward item preserved verbatim, Session Continuity rewritten) -- all hand-edited per this
  project's own discipline (`gsd-tools state advance-plan`/`state update-progress` both still mis-parse this
  repo's own `STATE.md` format, per every prior Phase 40 plan's own confirmed finding), frontmatter re-read
  to confirm it still parses as valid YAML before committing. No `gsd-tools` state-mutating subcommand was
  invoked for the `REQUIREMENTS.md` edit itself, per the plan's own explicit instruction.
Stopped at: Phase 40 CLOSED 2026-09-16 (VARARG-01 stays Pending, measured not forced -- SUPERSEDED, see the
  next session block below: the gap-closure wave then closed this); Phase 41 (Milestone
  Acceptance -- Consumer-Showcase Rewrite) is next, not yet planned. See
  .planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md,
  .planning/phases/40-generic-array-vararg-support/40-07-SUMMARY.md, and
  .planning/phases/40-generic-array-vararg-support/deferred-items.md.
Resume file: none (superseded -- gap-closure wave 40-08..40-11 ran next; see below).

Last session: 2026-09-16T20:10:00.000Z
  Executed the gap-closure wave (plans 40-08..40-11) to completion. 40-08 (SPIKE) measured `@targetName`
  works across separate compilation, real scalac, real JVM, both matrix legs. 40-09 built the
  TASTY-emission half (`VarargOverloadDisambiguation` + `Scala3TreePickler`'s real `@targetName`
  annotation). 40-10 built the runtime-backing half (`RuntimeBackingSpec.facadeForwarders` naming a
  colliding forwarder from that shared decision instead of reverting it), proven on a permanent synthetic
  fixture. 40-11 (closing, this session) re-ran plan 40-06's own real-http4k SC1/SC2 tests, flipped from
  record-only to hard-asserted: the derived `Http$package$` facade declares
  `routes$vararg$RoutingHttpHandler`/`routes$vararg$Pair` (Seq-shaped, collision diagnostic absent), and
  real JVM execution of both real http4k overloads returns the correctly Seq-to-array-bridged route-list
  size (`2`/`3`), zero `NoSuchMethodError`, both matrix legs -- new evidence committed alongside plan
  40-06's untouched pre-fix evidence. A separate, non-VARARG-01 gap was found and sidestepped (not fixed):
  `IncompatibleClassChangeError` reading `.status` off a value returned through
  `RoutingHandler<R,F,Self>.invoke(Request): R`'s own generic return type. The non-regression sweep found
  one pre-existing, unrelated flake (`TargetNameSpikeTest`, plan 40-08's own test) that surfaces only when
  `:kettle-tasty-emitter:test`/`:kettle-testkit:test` run in the SAME Gradle invocation (a
  `DerivedTastyLoadSweep` lazy-singleton cross-task hazard) -- confirmed unrelated via five verification
  runs, logged not fixed. `REQUIREMENTS.md`'s VARARG-01 ticked `[x]` Validated; `40-GATE-EVIDENCE.md` gained
  a "Gap closure" section (original PARTIAL preserved); `deferred-items.md`'s first entry marked RESOLVED
  plus two new entries added; `ROADMAP.md` updated (Phase 40 all 11 plans complete, Phase 41's own SC3
  dependency answered truthfully); this file hand-edited throughout (frontmatter, Current Position, Blockers/
  Concerns, Decisions, Performance Metrics) per this project's own discipline (`gsd-tools` state-mutating
  subcommands still unreliable for this repo's own `STATE.md` format, per every prior Phase 40 plan's own
  confirmed finding), frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Phase 40 FULLY CLOSED 2026-09-16 (all 11 plans complete, VARARG-01 Validated); Phase 41
  (Milestone Acceptance -- Consumer-Showcase Rewrite) is next, not yet planned. See
  .planning/phases/40-generic-array-vararg-support/40-GATE-EVIDENCE.md,
  .planning/phases/40-generic-array-vararg-support/40-11-SUMMARY.md, and
  .planning/phases/40-generic-array-vararg-support/deferred-items.md.
Resume file: none -- run /gsd:plan-phase 41 to plan the next phase.
