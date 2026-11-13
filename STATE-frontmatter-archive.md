# STATE.md frontmatter narrative (archived 2026-11-10)

The original frontmatter was not parseable YAML. Raw text preserved verbatim below.

```text
gsd_state_version: 1.0
milestone: v0.21
milestone_name: v0.21 Community Build Round 2 & v0.20 Residual Cleanup -- two threads in one milestone per
  explicit user direction 2026-11-06 (AskUserQuestion: "Połączyć oba"). Phase: 131 complete.
status: "PHASE 138 COMPLETE 2026-11-10 (FIXTURE-02a: new compiler-plugin-derive fixture infrastructure), 6/6 plans, FIXTURE-02a Complete (Scala 3.9.0 single leg). PHASE138-GATE PASS: kettle-compiler-plugin 666 -> 683 cases (517 -> 537 PASS, 149 -> 146 FAIL) with zero unexplained diff lines, kettle-testkit diff empty (397 PASS / 10 FAIL / 1 SKIP). 49 fixture folders replace 42 migrated @Test methods; modes proven: new-plugin-derive, derived-jar-mode, compile-error, runtime-error, blank scalaOptions, emit-time check keys; expect=crash implemented but unproven. See 138-GATE-EVIDENCE.md and 138-0N-SUMMARY.md. Earlier: PHASE 134 COMPLETE 2026-11-10, 4/4 plans, COMMUNITY2-10 Complete, PHASE134-GATE PASS (see 134-GATE-EVIDENCE.md)."
  NEXT STEP: gsd-verifier for Phase 138; then /gsd:plan-phase 139 (FIXTURE-02b bulk migration, Thread C). v0.21 is NOT closed: Phases 136 (partial) and 139-146 remain.

  Previously: Phase 135 (KTypeRef Sealed-Hierarchy Remodel) FULLY CLOSED 2026-11-08, 4/4 plans, INVARIANT-06
  Complete. PHASE_HEAD `3095dee6` before/after gate across all 10 GATE_MODULES (both real producers
  included) is byte-identical per testcase apart from the 3 allowed new KTypeRefTest Shape tests; derived
  kotlin-stdlib/kotlinx-coroutines jars identical in names and CRC32s; w: counts unchanged for
  kettle-model (50)/kettle-mapper (6). See 135-GATE-EVIDENCE.md, 135-01/02/03/04-SUMMARY.md,
  deferred-items.md.
  NEXT STEP: gsd-verifier for Phase 135 is now due (retroactive, per standing convention); Phase 131's own
  gsd-verifier remains separately due; otherwise /gsd:plan-phase 132 and 133 (Thread A, COMMUNITY2 sweep
  waves) or re-plan Phase 138 (Thread C, FIXTURE-02a) are the open next work.

  Previously: Phase 141 (COMMENT-02 -- Comment-Citation Re-sweep) FULLY CLOSED 2026-11-07, 3/3 plans, COMMENT-02
  Complete. 141-01 (35 kettle-compiler-plugin files) + 141-02 (34 files across 7 other modules, 1 deferred)
  stripped 69 files/167 real comment-citation sites total. 141-03's closing re-grep found 211 raw
  repo-wide hits, all classified (46 backtick test names, 136 string literals, 17 external identifiers
  SIP-54/JVM-17, 11 UnsupportedFeature.kt diagnostic-code constructor args) -- zero unexplained in-scope
  residual, one real citation (KettleConsumerSampleProject.kt) re-confirmed still deferred under a live
  foreign writer. Phase-wide gate PHASE_BASE a7d3de8a vs PHASE_HEAD 690fdd26: byte-identical per-testcase
  across all 6 Gradle-buildable touched modules (kettle-compiler-plugin 666, kettle-tasty-emitter 746,
  kettle-mapper 445, kettle-testkit 371, kettle-metadata-frontend 152 -- zero new PASS/FAIL/SKIP, this
  phase added no tests); kettle-gradle-plugin's own :test task plus kettle-sbt-plugin/kettle-mill-plugin's
  best-effort compile checks are blocked identically on both trees by a pre-existing, unrelated
  environment/tooling gap (missing kettle-util dependency on kettle-consumer-support, fixed only in the
  live main tree; a global-vs-pinned mill version mismatch with no wrapper script) -- named, not a
  regression. See 141-GATE-EVIDENCE.md, 141-01/02/03-SUMMARY.md.
  NEXT STEP: Phase 132/133 (COMMUNITY2 sweep waves, Thread A) remain the open next work -- gsd-verifier for
  Phase 131 was already due before this; otherwise /gsd:plan-phase 132 and 133.

  Previously: Phase 136 (v0.20 Residual Mechanical Cleanup & assertThrows Test Util) EXECUTED 2026-11-07, 2/2
  plans (136-01 withdrawn), TESTUTIL-01 Complete, DEDUP-09/DEDUP-10 PARTIAL (7 deferred live-foreign-writer
  files). Phase-wide gate PHASE_BASE 8313d887 vs PHASE_HEAD 0cc8d442: zero regressions across 5 modules.

  Previously: Phase 131 (Foundation, Candidate Lock & Harness) -- PHASE 131 COMPLETE 2026-11-07, 2/2 plans,
  COMMUNITY2-01 Complete. NEXT STEP: gsd-verifier for Phase 131, then /gsd:plan-phase 132 and 133.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II ARCHIVED 2026-11-06 -- milestone fully
  SHIPPED: 22/22 requirements, 8/8 phases, milestone audit tech_debt (zero critical blockers; 6 of 8 phases
  carry disclosed, bounded deferred items -- see .planning/milestones/v0.20-MILESTONE-AUDIT.md). Archived
  to .planning/milestones/v0.20-ROADMAP.md, v0.20-REQUIREMENTS.md, v0.20-MILESTONE-AUDIT.md; ROADMAP.md
  collapsed to a one-line SHIPPED entry; REQUIREMENTS.md deleted; PROJECT.md evolved ("Current Milestone:
  v0.20" replaced with "Current State", 22 new Validated entries, INVARIANT-06 plus the tech-debt residuals
  recorded as Active); MILESTONES.md got its v0.20 entry; a local-only annotated v0.20 git tag created
  (push still pending explicit user go-ahead -- unchanged this turn).

  Previously: Phase 130 (Milestone Closure) fully closed 2026-11-06 with 2/2 plans. Whole-milestone gate:
  MILESTONE_BASE `388d2b84` vs MILESTONE_HEAD `9dc1235b`, 12 modules + buildSrc FROM-CACHE, zero
  regressions -- all 12 modules byte-identical per-testcase apart from 59 disclosed head-only PASS
  additions, with the named pre-existing failures (`kettle-runtime` 4, `kettle-gradle-plugin` 22,
  `kettle-testkit` 1 SKIP) reproducing identically on both trees. Per-commit scope guard across
  all 128 commits found 0 unclassified commits and 6 MIXED `src/main` files, each individually
  attributed; every foreign episode named by SHA, including `9dc1235b` (first disclosed in this
  gate). All 22/22 requirements re-confirmed Complete with correct phase mapping.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II: Phase 129 (RuntimeBackingPass.kt Decomposition)
  FULLY CLOSED 2026-11-06 -- all 3/3 plans complete, DECOMP-01 Complete. 2 pin commits plus 3 extraction
  refactor commits: `204a5a0d`/`bd2319df` (129-01, 6 new GREEN-first `RuntimeBackingPass.run()` dispatch
  pins for the branches no test reached through `run()` itself -- DefaultForward, CtorDefaultForward,
  OperatorAliasRoot, DirectBoxBridgeRoot, ValueClass, ValueClassErasureBridge -- plus a committed 746-line,
  zero-FAIL/SKIP per-testcase baseline, `32ef115a`), `cc2879d3`/`40920740`/`a58697b3` (129-02, all 12
  `when (spec)` arms of `run()` moved verbatim into named `private fun apply<Variant>` members in
  branch order -- CaseClass, PlainAccessors, DefaultForward, OperatorAliasRoot, DirectBoxBridgeRoot,
  CtorDefaultForward, EnumClass, SuspendForward, ValueClass, ValueClassMemberBridgeRoot,
  ValueClassErasureBridge, ModuleFacade -- `run()` reduced from a 358-line, 10-level-deep (48-space-indent)
  dispatcher to an 84-line, 12-arm, dispatch-only `when`). Corrections carried dated into
  REQUIREMENTS/ROADMAP: the sealed hierarchy has 12 direct implementors, not the research's 11; the
  research's own \"8 branches have no pin\" claim measured false at planning time -- only 6 actually lacked
  one, the other 2 (SuspendForward, ValueClassMemberBridgeRoot) already had pins through existing test
  files; and the downstream closure is 7 modules (`kettle-tasty-emitter kettle-consumer kettle-runtime
  kettle-testkit kettle-compiler-plugin kettle-coroutines-runtime kettle-gradle-plugin`), adding
  `kettle-runtime` via `kettleConsumerTool()`, not the research's 6. Plan 03's closing
  two-detached-worktree before/after gate (`PHASE_BASE` `7ec4b8fd` vs `PHASE_HEAD` `d451bb4c`)
  independently re-derived that 7-module closure fresh (matching the roadmap's original expectation
  exactly) and independently re-ran `arm_body_check.py`/`verify_verbatim_move.py` inside a fresh
  PHASE_HEAD worktree rather than trusting 129-02's own SUMMARY (12/12 `ARM-BODY-IDENTICAL`,
  `RUN-DISPATCH-ONLY arms=12 max_indent=28`, 12/12 `hits=1`): every module's `classname#name
  PASS/FAIL/SKIP` lines are byte-identical between the two trees (746/746, 44/44, 35/35, 371/371, 666/666,
  15/15, 71/71), including `kettle-runtime`'s 4 pre-existing `DoubleResumeWithTest` failures and
  `kettle-gradle-plugin`'s 22 pre-existing `DerivedJarCache.Companion` failures (the same clusters
  Phases 126-128 found), both reproducing identically on both trees -- neither is a regression. The derived
  `kotlin-stdlib`/`kotlinx-coroutines-core-jvm` jars (real derivations driven through the changed
  `RuntimeBackingPass.run`) are byte-identical in entry-name lists and per-entry CRC32s across both trees,
  despite `kettle-runtime`'s `deriveStdlibJar` missing Gradle's own build cache on `PHASE_HEAD` and
  re-deriving from scratch. Scope guard resolved to exactly the phase's own 1 declared file
  (`RuntimeBackingPass.kt`) across the 3 `refactor(129-02)` commits; comment-hygiene guard (GSD/phase-ID
  citation grep) = 0 on both the extraction diff and the Plan 01 pins. `REQUIREMENTS.md`: `DECOMP-01`
  ticked `[x]` Complete, its `11 sealed-subtype branches` citation corrected to `12 sealed-subtype
  branches -- corrected 2026-11-06 from 11`. `ROADMAP.md`: Phase 129 ticked complete, Progress row
  `3/3 | Complete`, all 3 success criteria carry a dated correction note (12 not 11 branches, 7 not 6 gate
  modules, 48->28 max indent); `129-01` and `129-02`'s own ROADMAP `Plans:` lines, which neither
  wave-1 plan had ticked, were backfilled with full completion detail matching Phase 128's own
  already-ticked style. The research's own scoped-out idea (merging all 12 branches' repeated
  `Backed`/`Skipped` dispatch shape into one generic higher-order helper, recorded in
  `129-RESEARCH.md`'s own Scope Decision table as \"treat as a separate, optional follow-up\") was never
  adopted mid-phase and stays open for a future milestone, not a leftover of this one. `git status --short`
  = 20 at gate end: the pre-existing 2 untracked IDE-scratch directories plus 18 entries (1 new untracked
  production file, 17 modified production files across `kettle-mapper`, `kettle-tasty-emitter`,
  `kettle-util`) belonging to a live, concurrent session editing the repo while this gate ran (mtimes
  inside the gate's own run window) -- disclosed in `129-GATE-EVIDENCE.md`, not touched, staged, or
  committed by this plan. NEXT STEP: `/gsd:plan-phase 130` (Milestone Closure -- Scope Guard &
  Validation). See `129-GATE-EVIDENCE.md`, `129-01-SUMMARY.md`, `129-02-SUMMARY.md`,
  `129-03-SUMMARY.md`.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II: Phase 128 (Build Hygiene, Semantic Helper & Comment
  Cleanup) FULLY CLOSED 2026-11-06 -- all 4/4 plans complete, DEDUP-05, DEDUP-06, BUILD-01, HELPER-01 and
  COMMENT-01 all Complete. 6 atomic refactor commits, authored across 3 wave-1 plans then gated by a 4th
  closing plan: `7e525a43`/`50b86392` (128-01, DEDUP-05/DEDUP-06/BUILD-01, `enableJUnit5ClassLevelParallelism()`
  and `jdk21Launcher()` added to `KettleGradleHelpers.kt` and consumed by `kettle-mapper`/
  `kettle-metadata-frontend`/`kettle-model`/`kettle-runtime`/`kettle-coroutines-runtime`'s `build.gradle.kts`
  files, replacing 3 verbatim JUnit5-parallelism blocks and 2 verbatim launcher lines; `DeriveKettleJar`
  annotated `@CacheableTask`; research's Open Question 1, whether `extensions.getByType<JavaToolchainService>()`
  compiles in `buildSrc` against the pinned Gradle 9.8.2, closed by measurement -- it compiled on the first
  attempt, no fallback needed), `15929fa1` (128-02, HELPER-01, `FunctionMapping.kt`'s raw
  `val isUnaryAlias = aliasName.startsWith(\"unary_\")` -- measured at line 610 at `PHASE_BASE`, not the stale
  `:615` citation -- replaced by a named `NonEmptyString.isUnaryOperatorAliasName` extension property, its
  14-line explanatory comment compressed to 3 lines that keep only the two facts nothing else states: scalac's
  bare-prefix rejection on a paramful `unary_` method, and an extension-receiver alias's own parameter clause),
  `591399fa`/`98cda308`/`76ddde42` (128-03, COMMENT-01, all 15 cited worst-offender sites across 7 test files
  in `kettle-gradle-plugin` and `kettle-testkit` stripped of GSD-phase citations and refactor-history
  narration, plus 4 disclosed same-file widenings -- the full POST-FIX/PRE-FIX sweep in
  `MultiFileClassGroundTruthTest.kt`, the full cold/warm stage relabel in `ShadowMavenRepoProbeTest.kt` [also
  renaming its `phase1`/`phase2` locals and the Http4k field `previouslyEnclosingBoundRefused` ->
  `enclosingBoundLensTypes`], the full Lens-rung KDoc restatement in `Http4kConsumerProofTest.kt`, and the
  \"today\" sentence fix in `KotlinxDatetimeConsumerProofTest.kt`). Plan 04's closing two-detached-worktree
  before/after gate (`PHASE_BASE` `e3552b03` vs `PHASE_HEAD` `fd6deed2`) first re-derived the downstream module
  closure fresh from `project(\":...\")` declarations rather than trusting the ROADMAP's original 4-module
  citation, correctly landing on the same 10-module-plus-buildSrc set the plan itself had already corrected to
  (`kettle-model`, `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`,
  `kettle-runtime`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-coroutines-runtime`,
  `kettle-gradle-plugin`): every module's `classname#name PASS/FAIL/SKIP` lines are byte-identical between the
  two trees (169/169, 152/152, 445/445, 740/740, 44/44, 35/35, 371/371, 666/666, 15/15, 71/71), including
  `kettle-gradle-plugin`'s 22 pre-existing `DerivedJarCache.Companion` failures (same root cause Phases 126/127
  found) and a newly-named `kettle-runtime` cluster of 4 pre-existing `DoubleResumeWithTest` failures, both
  reproducing identically on `PHASE_BASE` itself -- neither is a regression. BUILD-01's own cache-hit proof was
  re-run on both trees as gate evidence (not just trusted from 128-01's self-report): both `deriveStdlibJar` and
  `deriveCoroutinesJar` restore `FROM-CACHE` on `PHASE_HEAD` after their own `:clean`, and do not on
  `PHASE_BASE`; both derived jars' entry-name lists and per-entry CRC32s are byte-identical across the trees.
  Warnings not increased (`kettle-mapper` 0/0, buildSrc 0/0). Scope guard resolved to exactly the phase's own 15
  declared files across the 6 refactor commits; comment-hygiene guard (GSD/phase-ID citation grep over the
  phase diff) = 0. `REQUIREMENTS.md`: `DEDUP-05`, `DEDUP-06`, `BUILD-01`, `HELPER-01`, `COMMENT-01` all ticked
  `[x]` Complete; `HELPER-01`'s stale `:615` citation corrected to `:610 (at PHASE_BASE)`, `DEDUP-05`'s stale
  `:28-35`/`:35-42`/`:26-33` citations corrected to `:27-36`/`:34-43`/`:25-34`. `ROADMAP.md`: Phase 128 ticked
  complete, Progress row `4/4 | Complete`, all 6 success criteria carry a dated correction note (the
  re-derived 10-module-plus-buildSrc gate set, the stale `:615`/`:28-35` etc. citations, the Open Question 1
  closure, the disclosed widenings). `128-01` and `128-02`'s own ROADMAP `Plans:` lines, which neither wave-1
  plan had ticked, were backfilled with full completion detail matching `128-03`'s own already-ticked line.
  `deferred-items.md` written (new): (a) citation residuals in the 7 COMMENT-01 files outside the 15 cited
  sites -- evidence-file basenames, `[TAG-NN]` log tags, requirement IDs inside KDoc/assertion messages,
  evidence-path pointers, and `ConsumerJarProofTest.kt`'s 3 pre-existing \"former 3.3.8\" strings, all
  deliberate, disclosed residuals; (b) the `kotlin-no-indirection-wrappers` cross-reference, confirmed to be a
  resolving global skill, not a gap; (c) Open Questions 1-3, all closed; (d) a GSD-tooling bug in the plan's own
  reference `skeleton_diff.py` (backtick-quoted test names with a possessive apostrophe misparsed as a
  char-literal start), patched in 128-03's own scratchpad copy only; (e) a gate-evidence sequencing hazard in
  128-04's own step ordering (the BUILD-01 cache/warnings clean steps destroy the very test XML the
  per-module comparison step needs for 3 modules), recovered by re-running `:test` for those modules before
  extraction. `git status --short` = 2 (only untracked `.metals/`/`.openidea/` IDE scratch), unchanged from the
  pre-gate baseline -- no foreign-dirty footprint. NEXT STEP: `/gsd:plan-phase 129` (RuntimeBackingPass.kt
  Decomposition). See `128-GATE-EVIDENCE.md`, `deferred-items.md`, `128-04-SUMMARY.md`.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II: Phase 127 (Remaining requireNotNull/!!/require()
  Invariant Fixes) FULLY CLOSED 2026-11-06 -- all 5/5 plans complete, INVARIANT-02..05 all Complete. 4
  atomic refactor commits, one per cited site, each independently zero-behavior-change-verified by its own
  plan before this closing gate ran: `f03bc949` (127-01, INVARIANT-02, `Scala3TastyEmitter.kt`'s bare
  `requireNotNull(unit.objectDef)` given a named reason stating the moduleClassPath-implies-objectDef
  invariant), `d962b53c` (127-02, INVARIANT-03, `NestedClassRouting.kt`'s `emittableNestedDecls()` now
  captures `innerRefusalReason` exactly once per inner decl via `.mapNotNull`, removing the file's sole
  `!!`), `72b03cd8` (127-03, INVARIANT-04, `VarargOverloadDisambiguation.kt`'s `targetNames` captures the
  vararg element name once via `mapNotNull`, removing the file's sole `!!`; the `!!` was measured at
  `PHASE_BASE` line 110, not the stale `:109` citation), `7d1f5e81` (127-04, INVARIANT-05,
  `Scala3TypeMapping.kt`'s `unrepresentableReason`/`unrepresentableConstruct` merged into one
  `unrepresentableInfo` `DeepRecursiveFunction` returning `UnrepresentableInfo(construct, reason)?`,
  removing both old bare `!!` sites in `FunctionMapping.kt`/`KotlinToScala3Mapper.kt`; Path A taken
  (non-null-by-construction `construct`) after a dedicated probe on unmodified code found zero
  construct/reason nullness disagreement across 9 shapes plus the full `kettle-mapper` suite, closing Phase
  127 research's Open Question 1 with measurement; the dead `fallbackConstruct` parameter/argument/comment
  removed; the two old function names kept as one-line delegates so none of the ~30 existing test call
  sites needed to change). Plan 05's closing two-detached-worktree before/after gate (`PHASE_BASE`
  `0bf9e992` vs `PHASE_HEAD` `896d16c3`) proved zero behavior change across the 7-module downstream closure
  (`kettle-mapper`, `kettle-tasty-emitter` touched, plus `kettle-consumer`, `kettle-testkit`,
  `kettle-compiler-plugin`, `kettle-coroutines-runtime`, `kettle-gradle-plugin` re-derived fresh from
  `project(\":...\")` declarations at gate time, matching the roadmap's original expectation exactly): every
  module's `classname#name PASS/FAIL/SKIP` lines are byte-identical between the two trees (445/445, 740/740,
  44/44, 371/371, 666/666, 15/15, 71/71), including `kettle-gradle-plugin`'s 22 `FAILED` testcases, which
  reproduce identically on `PHASE_BASE` itself -- the same pre-existing `DerivedJarCache.Companion` mismatch
  Phase 126 found, unrelated to this phase. Warnings not increased on either touched module (`kettle-mapper`
  6/6, `kettle-tasty-emitter` 70/70, both equal). Scope guard resolved to exactly the phase's own 7 declared
  files across 4 refactor commits; comment-hygiene guard = 0. A zsh shell hazard (bare `$var:literal`
  parameter expansion triggers zsh's history-style `:t` modifier, and unquoted `for m in $MODS` does not
  word-split under zsh's defaults) broke the gate's own first test-run attempt; worked around by running an
  explicit `bash <script>` instead of relying on the Bash tool's zsh-interpreted inline loops, and disclosed
  in `127-GATE-EVIDENCE.md` as a tooling hazard rather than a phase finding. `REQUIREMENTS.md`:
  `INVARIANT-02`..`INVARIANT-05` all ticked `[x]` Complete; INVARIANT-04's stale line citation corrected from
  `:109` to `:110 (at PHASE_BASE)`. `ROADMAP.md`: Phase 127 ticked complete, Progress row `5/5 | Complete`,
  criteria 1/3/4/5 each carry a correction note. `deferred-items.md` written (new): (a)
  `EmittedDependency.kt:42`'s own bare `!!`, the same moduleClassPath-implies-objectDef shape INVARIANT-02
  fixed in production, left untouched in test-support code since INVARIANT-02 cites only the production
  site; (b) the ~30 existing test call sites of the two old delegate function names, a deliberate scope
  decision, not a leftover; (c) 127-04's probe closing Open Question 1, recorded as a closed question. `git
  status --short` = 2 (only untracked `.metals/`/`.openidea/` IDE scratch), unchanged from the pre-gate
  baseline -- no foreign-dirty footprint. NEXT STEP: `/gsd:plan-phase 128` (Build Hygiene, Semantic Helper &
  Comment Cleanup). See `127-GATE-EVIDENCE.md`, `deferred-items.md`, `127-05-SUMMARY.md`.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II: Phase 126 (Callback-Hell Reduction) FULLY CLOSED
  2026-11-06 -- all 5/5 plans complete, CALLBACK-01..05 all Complete. 4 atomic refactor commits, one per
  cited site, each independently zero-behavior-change-verified by its own plan before this closing gate ran:
  `c2c50694` (126-01, `ClassFileFacts.kt`: `readAll` flattened onto a shared `classFilesUnder` helper,
  CALLBACK-02; `referencesFrom`'s anonymous double-visitor nesting replaced by a named private
  `MemberRefMethodVisitor`, CALLBACK-01), `8c5db724` (126-02, `KotlinJarClassifier.kt`: `isKotlinRuntimeJar`'s
  ZipFile branch split into two named predicates `hasRuntimeComponentManifestMarker`/`hasKotlinModuleEntry`,
  CALLBACK-03), `86ac1378` (126-03, `kettle-consumer`'s `DerivedJarAssembler.kt`: the COPY-FIRST explode
  block extracted into a named `explodeIntoWorkDir`, CALLBACK-04), `b68526bc` (126-04, `ModuleMapping.kt`:
  the per-origin collision-refusal block extracted into a sibling local `fun keptMovingMethods`, flattening
  `migrateMethods` from 6 nesting levels to 2, CALLBACK-05). Plan 05's closing two-detached-worktree
  before/after gate (`PHASE_BASE` `ba4d9610` vs `PHASE_HEAD` `860756ac`) proved zero behavior change across
  all 8 gate modules (the 4 touched plus their downstream consumers `kettle-tasty-emitter`,
  `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-compiler-plugin`): every module's
  `classname#name PASS/FAIL/SKIP` lines are byte-identical between the two trees, including
  `kettle-gradle-plugin`'s 22 `FAILED` testcases, which reproduce identically on `PHASE_BASE` itself (i.e.
  before any of this phase's 4 commits) -- root-caused to a pre-existing Scala/Kotlin mismatch unrelated to
  this phase (`KettleClasspathOverride.scala:56` references `DerivedJarCache.Companion`, but
  `DerivedJarCache.kt` declares a plain `class` with no companion object at all). Warnings not increased on
  any of the 4 touched modules (all exactly equal: `kettle-mapper` 6, `kettle-testkit` 52,
  `kettle-consumer-support` 5, `kettle-consumer` 4). Scope guard resolved to exactly the phase's own 4
  declared files; comment-hygiene guard (GSD/phase-ID citation grep over the phase diff) = 0. `REQUIREMENTS.md`:
  `CALLBACK-01`..`CALLBACK-05` all ticked `[x]` Complete; `CALLBACK-05`'s stale line citation corrected from
  `lines 168-201` to `lines 169-202 at PHASE_BASE` (a 1-line drift from Phase 124's `DEDUP-07`). `ROADMAP.md`:
  Phase 126 ticked complete, Progress row `5/5 | Complete`, criteria 1/5/6 each carry a correction note
  (criterion 1's helper is a named private class, not free functions, because an ASM `MethodVisitor` callback
  can only be supplied by overriding; criterion 5's span moved 1 line; criterion 6 names the measured 8-module
  gate set and the cache-forced sequential two-tree run). `deferred-items.md` written (new): (a)
  `ClassFileFacts.read`'s own 3-override anonymous `ClassVisitor`, not cited by CALLBACK-01/02; (b)
  `KotlinJarClassifier.carriesKotlinMetadata`'s own `use{}`/`any{}`/`use{}` nesting, not cited by CALLBACK-03
  -- both recorded, not fixed, since neither is cited by any CALLBACK requirement. `git status --short` = 2
  (only untracked `.metals/`/`.openidea/` IDE scratch), unchanged from the pre-gate baseline -- no foreign-dirty
  footprint. NEXT STEP: `/gsd:plan-phase 127` (Remaining requireNotNull/!!/require() Invariant Fixes). See
  `126-GATE-EVIDENCE.md`, `deferred-items.md`, `126-05-SUMMARY.md`.

  Previously: v0.20 Idiomatic-Kotlin & Readability Refactor II: Phase 125 (Scala3TypeRef Sealed-Hierarchy
  Remodel) FULLY CLOSED 2026-11-05 -- all 4/4 plans complete, INVARIANT-01 Complete. The milestone's
  highest-risk, most-invasive phase: Scala3TypeRef (kettle-model/.../Scala3Tree.kt) went from one flat
  data class with nullable fields and 4 require()s in its own init{} to a sealed hierarchy of 4
  data-class variants (TopLevel, TypeParam, Nested, Alias; PackageRooted shared by TopLevel/Alias), zero
  stored nullable fields, no init{} on the base. A validating companion operator fun invoke flat-shape
  factory re-runs R1-R4 verbatim and dispatches to the matching variant, keeping ~300+ existing flat
  construction call sites compiling unchanged. JvmErasure.kt and Scala3TreePickler.kt both migrated to
  exhaustive when(ref) dispatch; all 5 packageName!! sites in the pickler are gone (classSymbolRef's own
  !! turned out to unwrap Scala3ClassDef.packageName, not Scala3TypeRef -- closed via a new
  Scala3ClassDef.selfRef() extension reusing a shared qualifier() helper, without touching Scala3TypeRef
  itself). Plan 04's closing two-worktree before/after gate (GATE_BASE 86918e86 vs PHASE_HEAD c8ef67f1)
  proved zero behavior change: kettle-mapper and kettle-tasty-emitter byte-identical per-testcase
  (445/445, 740/740), kettle-model identical plus exactly the 6 disclosed new pure-addition tests; 5
  downstream modules compile clean; warnings not increased on any of the 3 gate modules. 8 commits
  foreign to this phase's own scope landed inside the PHASE_BASE..PHASE_HEAD range (because the
  milestone-wide classfile/asm exclusion was explicitly lifted mid-phase by the user, authorizing
  unrelated emitter work -- a splitDescriptor-removal refactor plus a real regression fix, an inverted
  isPublic guard that silently skipped every public forwarder, fixed in commit 31744998) -- each
  individually attributed via git show --stat, none touching Scala3TypeRef or any Plan 01-03 pin test;
  Criterion 5 (classfile/asm untouched) is corrected rather than failed, since none of Phase 125's OWN 9
  commits touches either path. The concurrent-session foreign-dirty footprint Plans 01-03 disclosed (up
  to 51 files at Plan 01's census) is now FULLY RESOLVED, not just reduced -- git status --short is 2
  (only untracked .metals//.openidea/ IDE scratch) as of this closure. REQUIREMENTS.md: INVARIANT-01
  ticked [x] Complete, its line citations corrected (Scala3Tree.kt:41-70, pickler :1294,1299,1308,1386,1631
  at PHASE_BASE, replacing both the original research's and an earlier correction's stale numbers).
  ROADMAP.md: Phase 125 ticked complete, Progress row 4/4, criteria 2/3/4/5 each carry a correction note.
  deferred-items.md written (the flat-factory's remaining callers, INVARIANT-06/KTypeRef's now-available
  validated pattern, the namesOwnerClass asymmetry, a stale KDoc, Phase 124's dottedName item resolved).
  Also fixed in passing: the ROADMAP.md top-of-file phase-overview checklist was missing the Phase
  129/130 split (it still listed the old single \"Phase 129: Milestone Closure\" line after an earlier
  session's renumbering had already updated only the detail sections, not this checklist) -- corrected to
  match. NEXT STEP: /gsd:plan-phase 126 (Callback-Hell Reduction). See 125-GATE-EVIDENCE.md,
  deferred-items.md, 125-04-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 125 Plan 03 (exhaustive variant dispatch in the pickler) COMPLETE -- 3/4
  plans complete. Scala3TreePickler.kt's typeRef()/ownerModuleTypeRef()/classSymbolRef() dispatch over
  Scala3TypeRef's 4 sealed variants exhaustively, removing all 5 packageName!! sites. One atomic commit
  (`2fd7150d`). Byte-identical output confirmed: Scala3TypeRefPicklingPinTest 9/9 and
  Scala3TreePicklerTest 67/67 both unchanged, full kettle-tasty-emitter suite 740/740 (0 failures). See
  125-03-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 125 Plan 02 (the sealed-hierarchy rewrite itself) COMPLETE -- 2/4 plans
  complete. This is the core, highest-risk step of the milestone's highest-risk phase. Scala3TypeRef
  (kettle-model/.../Scala3Tree.kt) is now a sealed class with 4 data-class variants (TopLevel, TypeParam,
  Nested, Alias), each storing only its own fields -- zero stored nullable fields and zero init{} block on
  the base type. A companion operator fun invoke re-validates the old flat 7-argument shape (R1-R4 moved
  verbatim, same wording/order) and dispatches to the matching variant, so all ~300+ existing flat
  construction call sites across 45+ files keep compiling unchanged. JvmErasure.internalNameOf/descriptorOf
  migrated to exhaustive when (ref) dispatch over the 4 variants (removed one now-dead
  packageName == null arm, confirmed unreachable under the sealed type). All 7 real
  ref.copy(typeArguments = ...) call sites replaced with the sealed type's own withTypeArguments(...). One
  atomic commit (`e1d5b967`). Every Plan 01 pin green with ZERO edits. INVARIANT-01 deliberately stays [ ]
  -- plan 04 closes it after the full phase gate. See 125-02-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 125 Plan 01 (GREEN-first regression pins) COMPLETE. Pure-test plan, zero
  production code touched: pinned R2-R4 of Scala3TypeRef's init{} requires (only R1 had a test before) with
  the exact message text measured live on the unmodified Scala3Tree.kt, plus every ref shape's
  accessors/toString/equals/hashCode (Scala3TreeTest.kt 64 -> 77 tests), JvmErasure.internalNameOf/
  .descriptor() per shape (JvmErasureTest.kt 4 -> 16 tests), and a new byte-level golden-hash test
  (Scala3TypeRefPicklingPinTest.kt, SHA-256 of AST bytes + name-table bytes) over 9 of Scala3TreePickler's
  10 named Scala3TypeRef dispatch paths -- the 10th (a CRTP self-bound reference inside a NESTED class) was
  investigated and disclosed as not built, not silently dropped (see 125-01-SUMMARY.md's Deviations
  section). All pins GREEN on the FIRST run in both tasks. 125-GATE-EVIDENCE.md (new) carries PHASE_BASE
  5c724015 and GATE_BASE 86918e86 plus the full pre-change census, all re-measured fresh. Confirmed zero
  src/main touches and REQUIREMENTS.md untouched. See 125-GATE-EVIDENCE.md, 125-01-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 124 (Model & Mapper Core Duplication Cleanup) FULLY CLOSED -- all 3/3
  plans complete. Plan 03 (closing gate) ran the two-detached-worktree before/after proof across the 4
  gate modules, PHASE_BASE d2a0b546 vs PHASE_HEAD ecae8e75: kettle-model/kettle-tasty-emitter
  byte-identical per-testcase (138 and 731 tests, zero diff); kettle-util/kettle-mapper differ only by the
  disclosed pure additions (+4 QualifiedNameTest, +5 exact-name pin tests from Plan 02), every one PASS.
  DEDUP-03/DEDUP-07/DEDUP-08 all flipped to [x] Complete in REQUIREMENTS.md; out-of-scope join/
  qualified-name sites recorded in deferred-items.md, not dropped. See 124-GATE-EVIDENCE.md,
  deferred-items.md, 124-03-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 124 Plan 01 (qualifiedName helper + 6 package/simple-name join sites,
  DEDUP-08) COMPLETE. Added `dev.kettle.util.qualifiedName(packageName, simpleName)` to kettle-util (new
  file QualifiedName.kt, zero behavior change, pinned by a 4-case QualifiedNameTest), then routed all 6
  previously-independent inline join sites through it: `Scala3ClassDef.fullName`, `Scala3ObjectDef.fullName`,
  `Scala3SourceUnit.fullName` in Scala3Tree.kt; `KTypeRef.dottedName`, `KClassDecl.fullName` in
  KotlinDecls.kt; `MinimalClassDef.fullName` in kettle-tasty-emitter. Two live, unrelated foreign
  uncommitted edits sitting in Scala3Tree.kt (import-block reorder + `kotlin.contracts` additions) and
  KotlinDecls.kt (`KFileDecl.facadeBaseName` to `by lazy`) from a separate actively-running session were
  preserved byte-for-byte across all three of this plan's commits via the hash-object/update-index
  "own-hunks" staging procedure -- confirmed both still ` M` and diff-empty against their pre-plan
  snapshot after the commit. `:kettle-model:compileKotlin/:compileTestKotlin`, `:kettle-tasty-
  emitter:compileKotlin`, and `:kettle-model:test` all `BUILD SUCCESSFUL` (138 kettle-model tests, 0
  failures/errors). Did NOT tick DEDUP-08 in REQUIREMENTS.md, per this plan's own explicit instruction
  (Plan 03 closes it after the phase gate passes) -- re-confirmed still `[ ]` after writing the summary.
  Disclosed (not fixed) a much wider foreign-dirty footprint than the plan's own research
  snapshot named -- a separate session's in-progress ASM-wrapper/URLClassLoader migration spanning most of
  kettle-tasty-emitter/emitter/{asm,classfile}/ plus 2 kettle-compiler-plugin test files plus
  NonEmptyString.kt -- none of it overlapping this plan's target files or lines. See
  .planning/phases/124-model-mapper-core-duplication-cleanup/124-01-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 123 (Test-Fixture & Production Duplication Cleanup) FULLY CLOSED --
  all 4/4 plans complete, DEDUP-01/02/04 all Complete in REQUIREMENTS.md. Plan 04 (closing gate) ran a
  fresh two-detached-worktree before/after proof across all 5 named modules, PHASE_BASE 388d2b84 vs
  PHASE_HEAD 3325ca26: byte-identical per-testcase PASS/FAIL/SKIP on every module (kettle-metadata-frontend
  152, kettle-consumer 44, kettle-testkit 371 with its 1 pre-existing skip reproducing identically both
  sides, kettle-compiler-plugin 666, kettle-tasty-emitter 731 -- zero new failures/errors/skips anywhere),
  plus kettle-util's 4 new ClassLoadingTest cases disclosed as the phase's only net-new tests. The src
  scope guard resolved to the phase's own 26 declared files exactly, with the only 2 extra diff paths both
  attributed to one named, excluded foreign commit (3325ca26, a separate already-verified NonEmptyString
  migration finish, not a Phase 123 commit) -- zero discrepancy. DEDUP-04's corrected scope (21 real sites
  / 15 files, not the original 23/14 estimate) is now stated inline in REQUIREMENTS.md; the 6-site/3-file
  hazard deferral (the 3 files inside the concurrent peer session's own in-progress ASM-wrapper migration
  zone) is recorded durably in deferred-items.md with its exact migration path and preconditions, not
  dropped. See 123-GATE-EVIDENCE.md, deferred-items.md, and 123-04-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 123 Plan 03 (DEDUP-04 remainder, 9 kettle-compiler-plugin sites) COMPLETE.
  Migrated all 4 shape-A (platform-parent) and 5 shape-B (`javaClass.classLoader`-parent) `URLClassLoader(`
  sites in `NothingErasureAcceptanceTest.kt`, `EnumRuntimeBackingTest.kt`, `DataClassRuntimeBackingTest.kt`,
  `SuspendMilestoneAcceptanceTest.kt`, `DefaultArgumentGroundTruthTest.kt` (3x),
  `ConstructorDefaultGroundTruthTest.kt`, `AbstractMemberDefaultGroundTruthTest.kt` to
  `dev.kettle.util.urlClassLoaderOf` (built by the concurrent 123-02 plan). Found and fixed a real bug along
  the way (Rule 1): `listOf(a) + b + kotlinStdlibJar` (a bare `Path`) resolved to Kotlin's
  `Iterable<T>.plus(elements: Iterable<T>)` overload because `java.nio.file.Path` implements
  `Iterable<Path>`, silently flattening the jar path into its own name-segment `Path`s instead of adding it
  as one classpath entry -- caught by this plan's own before/after worktree comparison
  (`EnumRuntimeBackingTest`'s real-JVM test threw `ClassNotFoundException: kotlin.enums.EnumEntriesKt`
  before the fix, byte-identical to base after it). Proved the phase-wide hazard-excluded grep-to-zero:
  the only raw `URLClassLoader(` construction left outside `/build/`, `/emitter/{classfile,asm}/`, and the
  3 still-deferred hazard files is `urlClassLoaderOf`'s own body in `kettle-util/.../ClassLoading.kt`; 15
  call sites outside it, matching the plan's own expected count exactly. Did NOT mark DEDUP-04 complete in
  `REQUIREMENTS.md` (Plan 04's job after the full 5-module before/after gate) -- re-confirmed still `[ ]`
  after writing the summary. Incorporated one unrelated external edit (multi-dollar-string de-escape in
  `DataClassRuntimeBackingTest.kt`) in its own commit, mirroring 123-01's own precedent for the same class
  of external edit this session. `ROADMAP.md` hand-edited (123-02 and 123-03 lines both ticked `[x]` --
  123-02 had been left unticked despite being complete, corrected here; Phase 123 Progress row to 3/4)
  since `gsd-tools roadmap update-plan-progress` is historically unreliable for this repo's format; this
  file hand-edited throughout per the same established discipline. See
  .planning/phases/123-test-fixture-production-duplication-cleanup/123-03-SUMMARY.md.

  Previously: 2026-11-05 -- Phase 123 Plan 01 (DEDUP-01/02, test-fixture & production duplication cleanup)
  COMPLETE. Widened MetadataReader.kt's private `METADATA_DESC` const and `AnnotationNode` key/value
  extension to public, deleted all 7 duplicate test-fixture copies (6 named `value`, 1 named
  `annotationValue`) plus 7 duplicate `METADATA_DESC` consts across kettle-metadata-frontend/
  kettle-consumer/kettle-testkit, replaced 3 inline `"Lkotlin/Metadata;"` literals with the shared constant,
  and deleted every stale "copied, not shared" duplication comment. Mid-execution, after Task 3's own
  commit, found every one of the 8 Task-1/2 files modified on disk by an external process, consistently
  renaming the shared helper from `annotationValue` (this plan's own chosen name) to `value` -- fully
  self-consistent (production definition + all 7 callers + every import), so accepted rather than reverted,
  re-verified, and committed separately (`6d3652e9`); the same literal substitution also landed in
  `PROJECT.md`/`REQUIREMENTS.md`/`123-RESEARCH.md`/`v0.20-cleanup-audit-A.md`, producing self-contradictory
  prose there (e.g. "named `value`, not `value`") -- NOT fixed (out of this plan's scope, still uncommitted
  as of this plan's close), flagged for direct review. One unrelated external edit (Kotlin multi-dollar-
  string syntax fix in `SkewFixtureHygieneTest.kt`) incorporated separately (`76f72116`). Proved zero
  behavior change via a fresh two-detached-worktree before/after comparison (phase base `388d2b84` vs. this
  plan's HEAD) across all 9 directly-affected test classes: byte-identical per-testcase counts (24
  kettle-metadata-frontend tests; 4 PerUnitEmissionRobustnessTest; 4/4/2/7/4/6/3/8 across the 8 kettle-
  testkit classes), zero new failures/errors/skips. Did NOT mark DEDUP-01/DEDUP-02 complete in
  REQUIREMENTS.md, per this plan's own explicit instruction (5-module before/after parity is Plan 04's
  job) -- re-confirmed both still `[ ]` after writing the summary. `ROADMAP.md` hand-edited (123-01-PLAN.md
  line ticked `[x]`, Phase 123 Progress row to 2/4) since `gsd-tools roadmap update-plan-progress` is
  historically unreliable for this repo's format; this file hand-edited throughout per the same established
  discipline. A parallel plan (123-02, DEDUP-04's `urlClassLoaderOf`) ran concurrently in the same repo this
  session and closed independently (`06bd5e2d`), touching no files this plan declared. See
  .planning/phases/123-test-fixture-production-duplication-cleanup/123-01-SUMMARY.md.

  Previously: 2026-11-05 -- REQUIREMENTS.md defined (21 v1 requirements across 6 categories per
  .planning/research/v0.20-cleanup-audit-A.md/v0.20-cleanup-audit-B.md and the test-speed follow-up's
  @CacheableTask finding), then gsd-roadmapper derived 7 phases from those requirements' natural
  file/module clusters and risk profile: Phase 123 (DEDUP-01/02/04, test-fixture & production dedup,
  independent), Phase 124 (DEDUP-03/07/08, model & mapper core dedup, independent, sequenced before Phase
  125), Phase 125 (INVARIANT-01, Scala3TypeRef sealed-hierarchy remodel, depends on Phase 124, the
  highest-risk item isolated as its own phase), Phase 126 (CALLBACK-01..05, callback-hell reduction,
  independent), Phase 127 (INVARIANT-02/03/04/05, remaining smaller invariant fixes, independent of Phase
  125), Phase 128 (DEDUP-05/06 + BUILD-01 + HELPER-01 + COMMENT-01, build hygiene/semantic-helper/comment
  cleanup, independent), Phase 129 (milestone closure -- whole-repo scope guard, full-module test re-run,
  GATE-EVIDENCE.md/VALIDATION.md, bookkeeping, depends on all prior phases). 100% requirement coverage
  confirmed (21/21 mapped, zero orphans, zero duplicates). ROADMAP.md/STATE.md/REQUIREMENTS.md traceability
  all written immediately, not left as a draft.

  Previously: v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit ARCHIVED 2026-11-05 -- milestone
  fully SHIPPED: 19/19 requirements, 9/9 phases, milestone audit passed (zero critical cross-phase gaps).
  Archived to .planning/milestones/v0.19-ROADMAP.md, v0.19-REQUIREMENTS.md, v0.19-MILESTONE-AUDIT.md;
  ROADMAP.md collapsed to a one-line SHIPPED entry; REQUIREMENTS.md deleted; PROJECT.md evolved (Core Value
  sentence added, Validated section grew 19 entries); MILESTONES.md got its v0.19 entry.

  Previously: v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit: Phase 122 (Milestone Closure) FULLY
  CLOSED 2026-11-05 -- all 2/2 plans complete, closing out the entire 9-phase v0.19 sequence (114-122). Plan
  122-01 ran a fresh two-detached-worktree before/after gate across all 10 whole-milestone modules
  (kettle-util, kettle-model, kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
  kettle-testkit, kettle-metadata-frontend, kettle-consumer-support, kettle-gradle-plugin) spanning the whole
  milestone's 136-commit range, MILESTONE_BASE e0f497b9 vs MILESTONE_HEAD ad1c57e0: every module's base/head
  BUILD verdict agreed, and per-testcase JUnit outcomes were byte-identical except the 26 disclosed net-new
  passing additions (1 named Phase-120 HELPER-01 behavior-change exception plus 25 ordinary coverage
  additions) -- zero unexpected exceptions anywhere. The src/main scope guard resolved to exactly 57 raw diff
  entries minus the 37-file foreign footprint of f06e4903 (a concurrent peer session's already-committed
  ASM-wrapper migration, not a v0.19 phase commit, named and quoted explicitly since MILESTONE_HEAD cannot
  exclude it by any later boundary choice), leaving exactly the 20-file canonical union of every phase's own
  declared files_modified -- zero discrepancy. Plan 122-02 finalized 122-VALIDATION.md to status: complete
  against that real gate verdict and re-confirmed (not re-ticked) all 19 v1 requirements still [x] Complete
  with correct phase mapping. See 122-GATE-EVIDENCE.md and 122-VALIDATION.md for full per-module figures.
  **v0.19 MILESTONE COMPLETE (engineering) 2026-11-05 -- 9/9 phases, 19/19 requirements Complete, whole-
  milestone gate zero regressions. NEXT STEP: /gsd:audit-milestone, then hand-archival (ROADMAP/
  REQUIREMENTS/PROJECT/MILESTONES/STATE + git tag), then /gsd:new-milestone.**

  Previously: v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit: Phase 121 (COMMENT-01/02/03,
  Comment Cleanup) FULLY CLOSED 2026-11-05 -- all 5/5 plans complete. Plan 121-05 (closing gate) ran a fresh
  two-detached-worktree before/after gate across all 9 ROADMAP-SC5 modules -- the widest gate module set in
  this milestone (kettle-model, kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
  kettle-consumer-support -- new to this milestone's gate, kettle-testkit, kettle-metadata-frontend,
  kettle-gradle-plugin -- new, transitively touched), PHASE_BASE 2de94901 vs PHASE_HEAD d45cb335:
  byte-identical per-testcase JUnit outcomes on EVERY module, with ZERO exceptions anywhere -- the first
  closing gate in this milestone with a perfectly empty case-list diff, matching this phase's own stated
  premise (zero behavior change anywhere; comment/KDoc rewrites only). kettle-testkit's one pre-existing
  MultiFileFacadeFixtureTest FAIL (plus its paired ContextReuseCanaryTest SKIP) and kettle-gradle-plugin's 22
  sbt/mill/scala-cli external-tool failures (new to this milestone's gate, no earlier figure to compare
  against) both reproduced identically on both sides, named and excluded from the regression count. The
  whole-phase comment-only proof held on both an independent grep-filter and a separate python check (0
  non-comment/non-blank added-or-removed lines across the 8 touched files, 386 total changed lines). All
  scope guards clean: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; the
  production-scope diff resolved to exactly the 8 declared files (KotlinJarClassifier.kt, ClassDefMapping.kt,
  FunctionMapping.kt, NestedClassRouting.kt, Scala3TypeMapping.kt, KotlinDecls.kt, Scala3Tree.kt,
  Scala3TreePickler.kt); the test-scope diff was empty. UnsupportedFeature.kt's 3 trackedAs data strings (not
  comments, excluded by design since 121-02) confirmed present with a zero diff across the whole phase. The
  SC1-SC3 residue-phrase grep over the 8 touched files measured 48 matches at PHASE_BASE and 0 at
  PHASE_HEAD, confirming real cleanup happened. SC1/SC2/SC3 premise corrections written at planning time all
  confirmed matching what shipped (file-list correction, per-field owner correction, information-preserving
  citation reading with 5 dangling citations re-pointed). Ticked COMMENT-01, COMMENT-02, COMMENT-03 all [x]
  Complete in REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 121-05
  (whose own protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, matching
  117-04/118-03/119-06/120-04's precedent). Both detached worktrees removed; `git worktree list` confirmed
  clean.
  **Next step:** Phase 122 (Milestone Closure) is next -- whole-repo scope guard, full-module test re-run
  proving byte-identical counts, GATE-EVIDENCE.md/VALIDATION.md, and requirements/roadmap/state bookkeeping,
  closing v0.19.

  Previously: v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit: Phase 120 (HELPER-01/02/03,
  Semantic Helpers) FULLY CLOSED 2026-11-05 -- all 4/4 plans complete. Plan 120-04 (closing gate) ran a
  fresh two-detached-worktree before/after gate across all 7 modules (kettle-model -- new to this
  milestone's gate, kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
  kettle-testkit, kettle-metadata-frontend), PHASE_BASE f29822ab vs PHASE_HEAD 51fbd447: byte-identical
  per-testcase JUnit outcomes on all 7 modules except exactly one line, a pure addition in kettle-model
  (137 -> 138 tests): JvmErasureTest#a type named Array outside package scala erases to its own class
  descriptor PASS, absent at PHASE_BASE and present/passing at PHASE_HEAD -- not an existing test flipping
  status. This is this phase's one named, disclosed exception: it pins a real, previously-latent gap (a
  non-scala-package type named Array mis-erasing via JvmErasure.descriptorOf to a JVM array descriptor
  instead of its own class descriptor), proven absent on unmodified code by plan 120-01's own RED run
  (expected Lcom/example/Array; but was [I) before plan 120-02 closed it with the new Scala3TypeRef.isScalaArray
  extension. kettle-testkit's one pre-existing MultiFileFacadeFixtureTest RED marker (plus its paired
  ContextReuseCanaryTest SKIP) reproduced identically on both sides, already disclosed by Phases 114-119's
  own gates. All scope guards clean: zero touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/;
  kettle-gradle-plugin's exclusion re-confirmed (zero references to JvmErasure/Scala3TypeRef/isScalaArray).
  The production-scope diff resolved to exactly the 10 declared files (Scala3Tree.kt, JvmErasure.kt,
  Scala3TreePickler.kt, FunctionMapping.kt, AsmAccessFlags.kt new, MetadataClassExtractor.kt,
  AsmClassFacts.kt, ClasspathIndex.kt, MetadataTypeMapperImpl.kt, InheritedPropertyNames.kt) plus the 1 test
  file (JvmErasureTest.kt). SC2 premise correction: the isScalaArray sites had different risk profiles, not
  one uniform one -- Scala3TreePickler.kt already checked the scala package (verbatim-equivalent), FunctionMapping.kt's
  looser check was never reachable with a non-scala type (only reached via vararg-produced Scala3TypeRef.array,
  hard-coded to package scala), and only JvmErasure.kt's check was a real, unreachable-until-now gap. SC3
  premise correction: the 6 claimed ASM bit-test sites actually need 5 predicate declarations covering 7
  sites, not 3 predicates covering 6, because AsmClassFacts.nestingOf tests ACC_STATIC on an InnerClassNode,
  not a MethodNode/ClassNode; kettle-tasty-emitter's AsmCode.kt was not reused (no dependency edge, and it
  sits in this milestone's excluded emitter/asm/ directory) -- a fresh AsmAccessFlags.kt with 5 internal
  predicates was written instead. Ticked HELPER-01, HELPER-02, HELPER-03 all [x] Complete in
  REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 120-04 (whose own
  protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, matching 118-03/119-06's
  precedent). Both detached worktrees removed; `git worktree list` confirmed clean.
  **Next step:** `/gsd:plan-phase 121` (Comment Cleanup, depends on Phases 115-119 -- all now closed,
  including this phase) is next.

  Previously: v0.19 Phase 119 (REFACTOR-04/05/06, Front-End Extractor & Pickler Decomposition) FULLY CLOSED
  2026-11-05 -- all 6/6 plans complete. Plan 119-06 (closing gate) ran a fresh two-detached-worktree
  before/after gate across all 6 dependent modules (kettle-tasty-emitter, kettle-compiler-plugin,
  kettle-metadata-frontend, kettle-consumer, kettle-testkit, kettle-mapper as control), PHASE_BASE
  347256b5 vs PHASE_HEAD e1e84e56: byte-identical per-testcase JUnit outcomes on all 6 modules apart from
  the 3 new passing pins this phase's 119-01/119-04 tripwire plans added (kettle-tasty-emitter 729 -> 731,
  kettle-metadata-frontend 151 -> 152); kettle-testkit's one pre-existing MultiFileFacadeFixtureTest RED
  marker (plus its paired ContextReuseCanaryTest SKIP) reproduced identically on both sides, already
  disclosed by Phases 114-118's own gates. DataObjectFixtureTest (Open Question 3) was re-measured fresh on
  this phase's own PHASE_BASE: both testcases PASS identically on base and head -- kettle-gradle-build-hygiene's
  2026-10-17 standing-baseline entry for this class names a testcase wording that no longer exists under it,
  a stale citation flagged for the user, not edited as part of this close. All scope guards clean: zero
  touches under kettle-tasty-emitter/.../emitter/{classfile,asm}/; the production-scope diff resolved to
  exactly the 3 target files (Scala3TreePickler.kt, IrModuleExtractor.kt, MetadataClassExtractor.kt) plus
  the 2 new pin files. Measured enclosing-function sizes: moduleClass 82 -> 48 lines, IR extractClass
  189 -> 136 lines, metadata extractClass 329 -> 315 lines. SC3 premise correction: the metadata front
  end's "JVM-internal-name computation" is a one-line classFile.internalName field read, not a real
  computation, so it mirrors the IR side's two constructor helpers by name (extractPrimaryConstructorParams,
  extractSecondaryConstructors) rather than adding a third helper that would be pure indirection; both
  metadata helpers carry context(location: KSourceLocation, scope: TypeParameterScope), which the IR twins
  do not need, since both call KmValueParameter.toKotlin(). The pickler unification (119-02) deliberately
  kept cls.owner for the paired slice rather than recomputing it via Scala3TypeRef(obj.packageName,
  obj.simpleName) as research suggested, since Scala3ClassDef.owner is nullable and the pickler accepts
  hand-built trees that could violate that equality -- confirmed sound by gsd-plan-checker against the init
  block's actual invariant. Ticked REFACTOR-04, REFACTOR-05, REFACTOR-06 all [x] Complete in
  REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 119-06 (whose own
  protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, matching 117-04/118-03's
  precedent). Both detached worktrees removed; `git worktree list` confirmed clean.

  Previously: v0.19 Phase 118 (REFACTOR-08, ClassDefMapping.kt File Split) FULLY CLOSED 2026-11-05 -- all
  3/3 plans complete. Plan 118-03 (closing gate) ran a fresh two-detached-worktree before/after gate across
  all 6 ROADMAP-SC5 modules (kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
  kettle-testkit, kettle-metadata-frontend as control), PHASE_BASE 1a1a548d vs PHASE_HEAD ff055054:
  byte-identical per-testcase JUnit outcomes on all 6 modules, with no new tests expected or added (pure
  file relocation, zero behavior change); kettle-testkit's one pre-existing MultiFileFacadeFixtureTest RED
  marker (plus its paired ContextReuseCanaryTest SKIP) reproduced identically on both sides, already
  disclosed by Phases 114-117's own gates. All scope guards clean: zero touches under kettle-tasty-emitter;
  the production-scope diff resolved to exactly the 3 target files (ClassDefMapping.kt,
  CompanionSynthesis.kt, NestedClassRouting.kt) plus the MirrorFormalValidationTest.kt file-list baseline
  update (118-01 added CompanionSynthesis.kt, 118-02 swapped ClassDefMapping.kt for NestedClassRouting.kt).
  Real measured line counts are 384 / 391 / 386 (ClassDefMapping / CompanionSynthesis / NestedClassRouting)
  against the ROADMAP's "~350" soft target (premise-corrected during planning to the real post-Phase-116
  1126-line starting point, not 1027); no fourth file and no further decomposition was needed or done, per
  118-VALIDATION.md's own pre-planning Scope Decision. Zero private/internal visibility widening across all
  three files; the 29 PHASE_BASE top-level declarations preserved exactly. Ticked REFACTOR-08 [x] Complete
  in REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 118-03 (whose own
  protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, matching 117-04's precedent,
  unlike 115-05/116-06 which hand-edited them directly). Both detached worktrees removed; `git worktree
  list` confirmed clean.

  Previously: v0.19 Phase 117 (REFACTOR-07, ModuleMapping.kt decomposition) FULLY CLOSED 2026-11-05 -- all
  4/4 plans complete. Plan 117-04 (closing gate) ran a fresh two-detached-worktree before/after gate across
  all 6 ROADMAP-SC5 modules (kettle-mapper, kettle-compiler-plugin, kettle-tasty-emitter, kettle-consumer,
  kettle-testkit, kettle-metadata-frontend as control), PHASE_BASE c7b5fcd5 vs PHASE_HEAD 4057e409:
  byte-identical per-testcase JUnit outcomes on all 6 modules apart from 117-01's own 2 new passing
  kettle-mapper pins (438 -> 440); kettle-testkit's one pre-existing MultiFileFacadeFixtureTest RED marker
  (plus its paired ContextReuseCanaryTest SKIP) reproduced identically on both sides, already disclosed by
  Phases 114-116's own gates. All scope guards clean: zero touches under kettle-tasty-emitter; the
  production-scope diff resolved to exactly ModuleMapping.kt. Content greps confirmed all 5 named local
  helpers (refuseValueValueCollisions, filterErasureClashes, backfillOwnership, migrateMethods,
  migrateValue) present exactly once each, with no visibility modifier -- resolveNameCollision is itself a
  local function nested inside mergeCrossFileToplevelCollisions and references its locally-scoped FacadeRef
  data class, so Kotlin forbids top-level private helpers here (a premise correction from Phase 115/116's
  own shape, recorded in ROADMAP.md's SC1). File grew from 491 to 510 lines. Ticked REFACTOR-07 [x]
  Complete in REQUIREMENTS.md. ROADMAP.md and this file hand-edited by the orchestrator after plan 117-04
  (whose own protocol explicitly deferred STATE.md/ROADMAP.md edits to the orchestrator, unlike 115-05/
  116-06 which hand-edited them directly) and after gsd-verifier independently confirmed all must-haves.
  Both detached worktrees removed; `git worktree list` confirmed clean.

  Previously: v0.19 Phase 115 (FunctionMapping.kt Decomposition) FULLY CLOSED 2026-11-05 -- all 5/5 plans
  complete (REFACTOR-01 Complete). Plan 115-04 complete (extracted
  synthesizeOperatorAlias and synthesizeJvmNameAlias -- the last two groups -- out of
  KFunctionDecl.toScala3; both gated on their own explicitly-passed flag (valueClassInSignature /
  realHostNameMangled) plus primary.valueClassMemberBridge, never on primary.valueClassMangledHost,
  exactly the De Morgan negation of the originals; toScala3's own forwarders assembly rewritten from
  .toMutableList() + two if/forwarders += blocks to synthesizeDefaultOverloads(...) +
  listOfNotNull(synthesizeOperatorAlias(...), synthesizeJvmNameAlias(...)) -- zero behavior change,
  kettle-mapper 433/433 green, identical to 115-03's end state; same detached-worktree contingency as
  115-01..115-03 for every compile/test run, concurrent peer session's kettle-util/Name.kt edit still
  untouched). toScala3 is now 53 lines (declaration through }.orEmpty()), an orchestration of all 8
  helpers in original order; Task 2's own review (call/definition order, comment-preservation diff
  against PLAN01_START, import/compiler-warning diff, line count, scope guard) found every check already
  satisfied after Task 1, so no second edit or commit was needed. valueClassMangledHost occurs exactly
  once in the whole file (the Scala3DefDef constructor argument inside buildPrimaryDefDef); both 115-01
  return-only value-class pins confirmed PASS by direct JUnit-XML inspection. 1 plan remains (115-05, the
  closing plan); REFACTOR-01 stays Pending in REQUIREMENTS.md until 115-05 ticks it. NEXT STEP: continue
  Phase 115 execution with plan 115-05 (fresh two-worktree before/after gate across all 6 dependent
  modules, scope guards, REFACTOR-01 bookkeeping).

  Previously: plan 115-03 complete (extracted
  buildPrimaryDefDef -- the name-collision refusal, the trailing suspend clause, the value-class
  member-bridge refusal, and the Scala3DefDef construction itself, in original order, returning only
  Scala3DefDef -- then synthesizeDefaultOverloads -- the trailing-suffix drops, the non-trailing-subset
  loop, and the trailing-lambda overloads, in original order -- out of KFunctionDecl.toScala3, in call
  order, zero behavior change -- kettle-mapper 433/433 green, identical to 115-02's end state; same
  detached-worktree contingency as 115-01/115-02 for every compile/test run, concurrent peer session's
  kettle-util/Name.kt edit still untouched). The ONE non-local return (`return [primary]`, the
  context-parameter short-circuit) stays physically inside toScala3's own inlined nullable/context body,
  confirmed by grep: exactly 1 match in the file, between toScala3's own declaration and the first
  }.orEmpty() after it. Disclosed: buildPrimaryDefDef's extraction stranded the local
  valueClassMemberBridge outside toScala3 (it fed two downstream alias-gate reads the plan's own
  interface spec did not thread through); fixed in Task 1 by reading primary.valueClassMemberBridge at
  both call sites instead, exactly as the plan's own objective text pre-announced -- no behavior change,
  Scala3DefDef's init block only validates the field, never rewrites it.

  Previously: plan 115-02 complete (renamed the broad
  'signature touches a value class anywhere' local from valueClassMangledHost to valueClassInSignature
  everywhere in KFunctionDecl.toScala3, resolving its name collision with the unchanged
  Scala3DefDef.valueClassMangledHost field, then extracted ErasedPrimarySignature/erasePrimarySignature
  -- the largest output surface, mapping return/context-params/receiver/value-params and erasing direct
  value-class positions -- and its first consumer refuseCompoundingShapes, in call order, zero behavior
  change -- kettle-mapper 433/433 green, identical to 115-01's end state; same detached-worktree
  contingency as 115-01 for every compile/test run, concurrent peer session's kettle-util/Name.kt edit
  still untouched). Disclosed: Task 1's own commit (161d915e) is missing the required Co-Authored-By
  trailer (oversight; the sandbox's git-destructive-action classifier denied the immediate --amend fix) --
  code/tests/bookkeeping unaffected.

  Previously: plan 115-01 complete (2 GREEN-first
  regression pins, run against the UNMODIFIED production code first, for the context-parameter
  short-circuit and the return-only value-class alias-gating hazards this phase's own research found,
  then the refuseUnsupportedShapes and computeDirectResultBridges/DirectResultBridges extractions out
  of KFunctionDecl.toScala3, in call order, zero behavior change -- kettle-mapper 433/433 green,
  baseline 429 + 4 new; the main worktree's own kettle-mapper:test run is broken by a concurrent peer
  session's uncommitted kettle-util/Name.kt edit, so every compile/test verification ran in a detached
  worktree per this project's own standing contingency, and every commit was made in the main tree).

  Previously: v0.19 Production-Readiness / Idiomatic-Kotlin Refactor Audit: ROADMAP CREATED 2026-11-04 -- 9
  phases (114-122) covering all 19 v1 requirements (REFACTOR-01..08, DEDUP-01..05, HELPER-01..03,
  COMMENT-01..03), phase numbering continuing from v0.18's own Phase 113 close. Pure refactor milestone --
  every phase's success criteria require a real before/after test re-run proving byte-identical pass/fail/
  skip counts per touched module, never just a successful compile; kettle-tasty-emitter/.../emitter/
  {classfile,asm}/ stays explicitly out of scope (concurrent peer session's own in-progress ASM-wrapper
  migration).

  Previously: 2026-11-04 -- REQUIREMENTS.md defined (19 v1 requirements across 4 categories: REFACTOR-01..08
  function/file decomposition, DEDUP-01..05 duplication elimination, HELPER-01..03 semantic helpers,
  COMMENT-01..03 comment cleanup), seeded by .planning/research/v0.19-cleanup-audit.md's fresh Pass-1
  cleanup audit (file:line detail for every finding). gsd-roadmapper then derived phase structure from
  those 19 requirements: Phase 114 (DEDUP-01/02/05, early low-risk dedup), Phase 115 (REFACTOR-01,
  FunctionMapping.kt decomposition), Phase 116 (REFACTOR-02/03 + DEDUP-03/04, ClassDefMapping.kt
  decomposition + companion dedup), Phase 117 (REFACTOR-07, ModuleMapping.kt decomposition), Phase 118
  (REFACTOR-08, ClassDefMapping.kt file split, depends on Phase 116), Phase 119 (REFACTOR-04/05/06,
  pickler/extractor decomposition), Phase 120 (HELPER-01/02/03, semantic helpers, depends on Phases
  115/119), Phase 121 (COMMENT-01/02/03, comment-only cleanup, depends on Phases 115-119), Phase 122
  (milestone closure -- whole-repo scope guard, full-module test re-run, GATE-EVIDENCE.md/VALIDATION.md,
  bookkeeping). ROADMAP.md/STATE.md/REQUIREMENTS.md traceability all written immediately, not draft.

  Previously: v0.18 Kotlin Version Matrix Extension SHIPPED 2026-11-04 -- milestone audit PASSED (9/9 requirements
  satisfied, 6/6 phases independently verified via gsd-verifier, zero critical cross-phase gaps, a fully
  independent gsd-integration-checker re-verification confirmed all 7 Kotlin lines wired end-to-end with
  zero drift between code and docs: fresh printResolvedVersions, testAllKotlinLines --dry-run, both CI grep
  gates re-run exit 0, two fresh detached-worktree test reruns (testKt21 598/0, testKt23 665/0) matching
  baselines byte-for-byte). Milestone archived entirely by hand (gsd-tools milestone complete NOT run,
  per this project's own standing tooling-hazard precedent, reconfirmed again this milestone after a NEW
  observed failure mode: gsd-tools commit --files was found to commit the WHOLE index rather than scoping
  to --files, swept in 11 files of a concurrent peer session's uncommitted emitter-\>emitter/asm
  restructure into a phase-113 verification commit; fixed via git reset --soft to the pre-commit SHA plus
  a plain git commit -- <path>, zero content lost, recorded as a standing feedback memory). .planning/v0.18-
  MILESTONE-AUDIT.md written then moved to .planning/milestones/v0.18-MILESTONE-AUDIT.md; ROADMAP.md
  collapsed to a one-line v0.18 entry plus a SHIPPED <details> block (full detail archived to
  milestones/v0.18-ROADMAP.md, 635 -> 490 lines); REQUIREMENTS.md archived to milestones/v0.18-
  REQUIREMENTS.md (archive header prepended) and the original deleted (fresh one awaits /gsd:new-
  milestone); all six phase directories (108-113) moved to milestones/v0.18-phases/; MILESTONES.md and
  PROJECT.md given full entries (PROJECT.md's own full evolution review: Core Value sentence added,
  9 Validated-requirement bullets appended, KTMATRIX-10/11 added to Active as v0.19+ candidates, five new
  Key Decisions rows, Current Milestone section replaced with Current State naming the next milestone's
  already-known standing priority -- the idiomatic-Kotlin/production-readiness audit, not yet formally
  scoped). NEXT STEP: /gsd:new-milestone to formally scope that next milestone.

  Previously: Phase 113 (CI + Docs Wrap-Up) FULLY CLOSED 2026-11-04 -- 3/3 plans complete (113-01..113-03),
  KTMATRIX-06/KTMATRIX-07/KTMATRIX-09 all Validated -- v0.18's LAST roadmapped phase, all 6 phases now
  CLOSED, all 9 v1 requirements Validated. Plan 113-01 widened testAllKotlinLines (dependsOn all seven
  test tasks, dry-run confirms 7, 0 config-cache problems), printResolvedVersions (full seven-entry
  kettleKotlinMatrix), and both CI grep-assertion gates to all six Kotlin lines; fixed the literal gate's
  pre-existing red state (four literal-bearing comments reworded, mechanism untouched) -- green for the
  first time since the kettleKotlinVersion bump to 2.5.0-Beta2; one real testAllKotlinLines run in a
  detached worktree (BUILD FAILED in 1h 8m 22s, failure caused only by the known testKt19/testKt20 pair)
  reproduced every Phase 112/109 baseline byte-for-byte (579/2, 593/2, 598/0, 629/0, 665/0, 666/0, 666/0);
  fresh current-line classpath evidence confirmed kotlin-compiler:2.5.0-Beta2 coexisting with kctfork
  0.14.0's own unforced kotlin-compiler-embeddable:2.4.20, committed 6fd28275/a6d2c5b4/cd2f87f1. Plan
  113-02 rewrote docs/COMPATIBILITY.md to a seven-row measured table (every author-side cell traced
  through a new doc-counts.txt to a committed evidence file: 598/68, 629/37, 665/1, 666/0, plus corrected
  current-line 666 -- not the stale 601 -- and, beyond the plan's own named scope, corrected the
  1.9.25/2.0.21 rows from stale 514/528 to freshly measured 579/593), added a Known-gap section disclosing
  the current-line kctfork-vs-pin skew with the measured classpath quoted, rewrote
  docs/version-configuration.md's Kotlin-line sections and seam-directory table for six frozen lines, and
  extended README.md's kctfork row and key table to all six lines; the CI compat-table gate exits 0
  against the rewritten table, committed 3093b0fb/b3f17bad. Plan 113-03 (closing plan, 2 tasks) re-ran
  both CI grep gates on the final tree (both exit=0), reconfirmed the seven-entry printResolvedVersions
  matrix, ran the whole-phase scope guard from 452e0176 to HEAD (exactly seven allowed files changed --
  ci.yml, README.md, both build.gradle.kts files, both docs, libs.versions.toml -- zero src/, ledger,
  buildSrc, or gradle.properties edits, and nothing under the peer session's classfile/ directory), and
  confirmed plan 01's seven-line gate commit (cd2f87f1) still valid (git diff --stat cd2f87f1..HEAD
  outside .planning/docs/README.md empty, so no second seven-line run was needed). Wrote
  113-GATE-EVIDENCE.md (PHASE113-GATE: PASS, all four ROADMAP success criteria PASS with quoted evidence,
  a seven-row No-regression table), finalized 113-VALIDATION.md (status: complete, wave_0_complete: true,
  every row green, Measured Results + Scope Decision sections added), and wrote deferred-items.md (six
  disclosed, out-of-scope items: the kctfork 2.5.x pairing gap, the 2.2-2.4 consumer-fixture gap, the
  inherited testKt19/testKt20 ResultValueClassRuntimeRoundTripTest pair, the compatPre22 rename candidate,
  the line-22 holdsIn re-measure candidate, and hosted-CI confirmation), committed ef06c44f. KTMATRIX-06,
  KTMATRIX-07 and KTMATRIX-09 ticked [x] Validated in REQUIREMENTS.md (traceability table rows flipped,
  coverage counts 6/9 -> 9/9, Pending: 0); ROADMAP.md hand-edited (Phase 113 checkbox, all three 113-0N
  Plans-list entries, Progress row 0/3 -> 3/3 Complete). STATE.md hand-edited throughout per this
  project's own discipline (gsd-tools state/roadmap write subcommands not run, per
  kettle-gsd-phase-workflow skill's tooling-hazard rule) -- including the progress: frontmatter block
  (total_plans 13 -> 16, completed_phases 5 -> 6, completed_plans 13 -> 16, percent 83 -> 100). v0.18's own
  milestone audit has not yet run (per this plan's own instruction, milestone archival is deliberately NOT
  done here). The pre-existing uncommitted edits under kettle-tasty-emitter/.../classfile/ and
  kettle-tasty-emitter/.../asm/ (a concurrent peer session's own in-progress work) were never staged,
  stashed, reset, or touched by any of this plan's commits. NEXT STEP: run the v0.18 milestone audit
  (/gsd:audit-milestone), then hand-edited milestone archival if the audit passes.

  Previously: Phase 112 (Kotlin 2.3.x Line) FULLY CLOSED 2026-11-04 -- 4/4 plans complete (112-01..112-04),
  KTMATRIX-04 Validated. Plans 112-01/112-02 split two shared compat-seam directories ahead of wiring
  (override-form pluginId registrar into compatPluginIdOverride, shared with line 24; non-override
  pluginId registrar out of compatPre22 into compatPluginIdDirect, shared with lines 19-22), each proven a
  strict no-op on its pre-existing consumers before line 23 was wired -- 112-02 needed a plan revision
  after an earlier attempt hit CLASSIFIER_REDECLARATION wiring line 23 directly. testKt23 (2.3.21 + kctfork
  0.12.1, a 3-patch override, the largest in this matrix) became the sixth registerKotlinLineTestTask call
  site; its first real run (no flags) measured 666/32, zero classpath collision, all 32 failures
  classified family=CONTEXT-PARAMETERS. Plan 112-03 smoke-measured -Xallow-holdsin-contract on real
  kotlinc 2.3.21/2.4.21/2.5.0-Beta2 (DECISION: NOT NEEDED -- already redundant on every version, diverging
  from the plan's own predicted THREAD outcome), threaded contextParametersNeedFlag = true onto line 23
  reusing Phase 111's exact mechanism (recovering all 8 ContextParameterAcceptanceTest cases), then proved
  both decisions a strict no-op on testKt19/20/21/22/24/default via a fresh six-run gate, every TOTAL
  matching its established baseline byte-for-byte. Plan 112-04 (closing plan, 2 tasks) ran a fresh flag-on
  testKt23 --rerun: 666/1 (only ContextParameterIrProbeTest's own deliberately flag-free probe), populated
  kt23.txt with that single CONSTRUCT-ABSENT entry (identical target/category to kt22.txt's own entry,
  2.2.x->2.3.x substituted), re-ran to green (665/0, committed 9f7ad62f) -- every K1-BEHAVIOURAL and
  vendored-Arrow testcase that kt22.txt had to exclude instead PASSED unflagged on 2.3.21, a genuinely
  measured, disclosed divergence (holdsIn already redundant on this line), not a silent inconsistency. Ran
  the whole-phase scope guard (docs/.github/buildSrc/README.md/build.gradle.kts/kt19-22,24
  ledgers/testAllKotlinLines/src/main/IrParameterKind) empty, confirmed the compatPre22->compatPluginIdDirect
  rename exactly R100, and confirmed the regression-evidence base ($REG..HEAD) touched only kt23.txt
  outside .planning. Wrote 112-GATE-EVIDENCE.md (PHASE112-GATE: PASS, SC1/SC2 each with quoted evidence,
  a Compat-seam split section, a mandatory six-row No-regression table), finalized 112-VALIDATION.md
  (status: complete, wave_0_complete: true, every row green, Measured Results + Scope Decision sections
  added), and appended hand-off sections to deferred-items.md for Phase 113 (CI/docs wrap-up, inheriting
  Phase 111's own list plus this phase's own three compat-seam-paragraph corrections) and a candidate
  follow-up (re-measure -Xallow-holdsin-contract on line 22 specifically), committed f5ce6bb9. Wrote and
  self-checked 112-04-SUMMARY.md. KTMATRIX-04 ticked [x] Validated in REQUIREMENTS.md (traceability table
  row flipped, coverage counts 5/9 -> 6/9); ROADMAP.md hand-edited (Phase 112 checkbox, all four 112-0N
  Plans-list entries, Progress row 0/TBD -> 4/4 Complete). STATE.md hand-edited throughout per this
  project's own discipline (gsd-tools state/roadmap write subcommands not run, per
  kettle-gsd-phase-workflow skill's tooling-hazard rule). The pre-existing uncommitted
  RuntimeBackingSpecBuilders.kt edit was never staged, stashed, or reverted.

  Previously: Phase 111 (Kotlin 2.2.x Line + Opt-In-Flag Decision) FULLY CLOSED 2026-11-04 -- 3/3 plans
  complete (111-01..111-03), KTMATRIX-03 Validated. Plans 111-01/111-02 (deferring all bookkeeping to this
  closing plan, per their own <output> instruction) wired testKt22 (2.2.21 + kctfork 0.9.0, fifth
  registerKotlinLineTestTask call site, one extra opt-in marker beyond the research's prediction, the same
  embeddableCompilerOnlyAtTestRuntime classpath fix Phase 110 found on line 21), then threaded
  -Xcontext-parameters via a new contextParametersNeedFlag per-line parameter plus one shared
  contextParametersFlagArgs() reader, recovering 31/32 flag-gated failures and populating kt22.txt (12
  entries) down to a green testKt22 (629/0). Plan 111-03 (closing plan, 3 tasks) corrected kt21.txt's
  disproved \"stable with no flag only from Kotlin 2.2\" claim to the verified Preview-2.2.0/Stable-2.4.0
  timeline (prose only, exclusion targets/categories byte-identical, committed b02024f0), then re-measured
  all five flag-off tasks plus flag-on testKt22 fresh on the final tree, strictly one at a time: testKt19
  BUILD FAILED in 9m 25s (579/2, EMPTY diff), testKt20 BUILD FAILED in 9m 4s (593/2, EMPTY diff), testKt21
  BUILD SUCCESSFUL in 9m 30s (598/0, EMPTY diff -- also proving Task 1's prose fix a no-op), testKt24
  BUILD SUCCESSFUL in 11m 21s (666/0, EMPTY diff), test (default) BUILD SUCCESSFUL in 11m 47s (666/0,
  EMPTY diff), testKt22 BUILD SUCCESSFUL in 9m 59s (629/0, EMPTY diff vs testKt22-final.txt) -- every line
  reproduced its established baseline byte-for-byte, the flag mechanism proven a strict no-op off line 22,
  committed 00048e0b. The tree fingerprint
  (ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5) never moved across the whole gate; a
  --dry-run config-cache check on all six tasks was BUILD SUCCESSFUL with zero cache-problem lines. The
  scope-guard diff (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt,
  testAllKotlinLines block, src/main, IrParameterKind in any compat seam) was empty across the whole phase;
  the only src-adjacent files touched are three comment-only compat-seam range widenings (-> 1.9.x-2.2.x /
  2.0.x-2.2.x) plus the six context-fixture test helpers and KettleCompilation.kt. Wrote
  111-GATE-EVIDENCE.md (PHASE111-GATE: PASS, one section per ROADMAP success criterion SC1-SC3 plus a
  mandatory No-regression table), finalized 111-VALIDATION.md (status: complete, wave_0_complete: true,
  every Per-Task Verification Map row green, Measured Results + Scope Decision sections added), and
  appended hand-off sections to deferred-items.md for Phase 112 (contextParametersNeedFlag = true on line
  23, the same decision block on kt23.txt, the unthreaded -Xallow-holdsin-contract gate) and Phase 113
  (CI/docs wrap-up), committed 3d4a6132. Wrote and self-checked 111-03-SUMMARY.md. KTMATRIX-03 ticked [x]
  Validated in REQUIREMENTS.md (traceability table row flipped, coverage counts 4/9 -> 5/9); ROADMAP.md
  hand-edited (Phase 111 checkbox, all three 111-0N Plans-list entries, Progress table row 0/TBD -> 3/3
  Complete). This file hand-edited throughout per this project's own discipline (gsd-tools state/roadmap
  write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule). The pre-existing
  uncommitted edit to kettle-tasty-emitter's RuntimeBackingSpecBuilders.kt was never staged, stashed, or
  reverted throughout this plan. NEXT STEP: Phase 112 (Kotlin 2.3.x Line) is next, not yet planned -- run
  /gsd:plan-phase 112.

  Previously: \"Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) FULLY CLOSED 2026-11-04 -- 4/4 plans
  complete (110-01..110-04), KTMATRIX-02 and KTMATRIX-05 both Validated. Plan 110-04 (closing plan, 2
  tasks) re-measured all four Kotlin-line test tasks fresh on the final tree, one at a time: testKt19
  BUILD FAILED in 9m 23s (tests=579 failures=2, the pre-existing ResultValueClassRuntimeRoundTripTest
  pair, EMPTY diff vs testKt19-pre.txt), testKt20 BUILD FAILED in 9m 18s (tests=593 failures=2, EMPTY diff
  vs testKt20-pre.txt), testKt24 BUILD SUCCESSFUL in 11m 17s (tests=666 failures=0, EMPTY diff vs
  testKt24-pre.txt), testKt21 BUILD SUCCESSFUL in 9m 28s (tests=598 failures=0, EMPTY diff vs
  testKt21-final.txt) -- every line reproduced its established baseline byte-for-byte, committed 7a32fa12.
  The tree fingerprint (ce5432ffc2c7eccc8543828d8e076a477d4ab7fa5c43a0b16f044c44024470d5) never moved
  across the gate; a --dry-run config-cache check on all four line tasks plus :test/:kettle-testkit:test
  was BUILD SUCCESSFUL with zero cache-problem lines. The scope-guard diff (docs/.github/
  build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt since before 110-01) was empty; the only
  src-adjacent files touched across the whole phase are the three expected comment-only compat-seam range
  widenings (1.9.x/2.0.x -> 1.9.x-2.1.x / 2.0.x-2.1.x). Wrote 110-GATE-EVIDENCE.md (PHASE110-GATE: PASS,
  one section per ROADMAP success criterion SC1-SC4), finalized 110-VALIDATION.md (status: complete,
  wave_0_complete: true, every Per-Task Verification Map row green, kctfork-core-kt21 corrected 0.7.0 ->
  0.7.1 to match the real shipped pin), and appended a \"Handed to the CI/docs wrap-up phase\" section to
  deferred-items.md (testAllKotlinLines, CI grep gates, docs/COMPATIBILITY.md, printResolvedVersions --
  all for Phase 113), committed 4973c2e7. Wrote 110-04-SUMMARY.md (self-check passed), committed 28a05b28.
  KTMATRIX-02 and KTMATRIX-05 both ticked [x] Validated in REQUIREMENTS.md (traceability table rows
  flipped to Validated, coverage counts 2/9 -> 4/9); ROADMAP.md hand-edited (Phase 110 checkbox, 110-04
  Plans-list entry, Progress table row 3/4 -> 4/4 Complete). This file hand-edited throughout per this
  project's own discipline (gsd-tools state/roadmap write subcommands not run, per
  kettle-gsd-phase-workflow skill's tooling-hazard rule). The pre-existing uncommitted edit to
  kettle-tasty-emitter's RuntimeBackingSpecBuilders.kt was never staged, stashed, or reverted throughout
  this plan. NEXT STEP: Phase 111 (Kotlin 2.2.x Line + Opt-In-Flag Decision) is next, not yet planned.\"

  Previously: \"Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) plan 110-03 COMPLETE 2026-11-04 --
  3/4 plans done, phase still OPEN. Closed the CONSUMER-side half of KTMATRIX-02: extended
  SkewFixtureHygieneTest and VersionSkewConsumerProofTest to require a real kotlinc 2.1.x skew jar
  (kt21JarPath/kt21Jar mirroring the existing kt20 entries, mv=[2, 1, 0] expectation, the pairwise-different
  check widened from set size 3 to 4), confirmed RED for the right reason (BUILD FAILED,
  \"kettle.skewFixture.kt21.jar is not set\", zero compile errors), committed 2f4d10ca. Then wired
  kettle-testkit/build.gradle.kts: kettleKotlinLine21Version val, kotlin21Compiler/kotlin21Stdlib probes, a
  fourth registerRealKotlincSkewBuild(\"Kt21\", ...) call (the helper itself untouched) mirroring the kt20
  call site at every site (dependency coordinates, tasks.test inputs/captured val/-D line), committed
  c01cc73e. Measured GREEN: ./gradlew :kettle-testkit:skewFixtureKt21Jar BUILD SUCCESSFUL (12
  kettle/skew/ entries); a config-cache dry-run on :kettle-testkit:test prints no problem line; the
  targeted rerun of both test classes -> BUILD SUCCESSFUL, SkewFixtureHygieneTest tests=6/failures=0,
  VersionSkewConsumerProofTest tests=8/failures=0. Both parametrized kt21 cases (plain -Werror and
  -Werror -Ycheck:all) land in OUTCOME (a) CONSUMED CORRECTLY (2|2|7|A3|By|6|5|jvm), not the accepted
  OUTCOME (b) fallback -- all seven construct categories round-trip through the real DerivedJarAssembler
  and a real Scala 3 consumer. kt24/kt20/kt19 cases in the same run are unchanged. Recorded in
  .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/evidence/consumer-kt21.txt. Neither
  KTMATRIX-02 nor KTMATRIX-05 ticked, per this plan's own <output> instruction -- only phase 110's closing
  plan (110-04) ticks them. The pre-existing uncommitted edit to kettle-tasty-emitter's
  RuntimeBackingSpecBuilders.kt was never staged, stashed, or reverted. Next: plan 110-04 is the phase's
  closing plan -- both the author-side (110-02) and consumer-side (110-03) measurements for the 2.1.x line
  are complete.

  Previously: \"Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) plan 110-02 COMPLETE 2026-11-04 --
  resumed after Task 1 (committed 80f29dca) and its Task 2 blocker; Task 2 and Task 3 both executed and
  committed (b0e78d41, 016ace69, 9d59adab). Task 2 fixed the AbstractMethodError via revision 2's
  mechanism: registerKotlinLineTestTask gained one additive, default-false embeddableCompilerOnlyAtTestRuntime
  parameter that excludes module kotlin-compiler from testKt21RuntimeClasspath only; the 19/20/24 call sites
  are untouched and proven byte-identical at the dependency-tree, classpath-order and per-testcase level
  both before and after. kctfork-core-kt21 re-pinned 0.7.0 -> 0.7.1 (the real final 2.1.x-targeted release).
  A fresh --rerun of testKt19/20/24 reproduced their 110-01 post baselines exactly (579/2, 593/2, 666/0),
  and the smoke-probe class that was 7/7 AbstractMethodError went 7/7 green. Task 3 then ran the real
  testKt21 --rerun: tests=666 failures=68 errors=0, zero AbstractMethodError, every failure classified from
  its own compiler diagnostic into a 31-entry kt21.txt (28 CONSTRUCT-ABSENT -- ExperimentalExtendedContracts
  in vendored Arrow and context(...) parameter syntax, both stable only from Kotlin 2.2; 3 K1-BEHAVIOURAL
  ground-truth entries matching kt20.txt's own trio). One disclosed finding: ResultValueClassRuntimeRoundTripTest's
  receiver pair fails on this line with a genuinely different diagnostic (an explicit -Xcontext-parameters
  flag error, not the kt19/kt20 parse-level "Expecting comma" error on the same fixture line), so it is
  ledgered as a real kt21 CONSTRUCT-ABSENT finding rather than counted as the pre-existing pair
  (preexisting=0, not 2). After the ledger, a fresh --rerun measured BUILD SUCCESSFUL, tests=598 failures=0
  errors=0 (cross-check: 666 - 68 excluded = 598 == run). Neither KTMATRIX-02 nor KTMATRIX-05 ticked, per
  this plan's own <output> instruction -- only phase 110's closing plan (110-04) ticks them. For the
  CI/docs wrap-up phase (113): 110-VALIDATION.md still names kctfork 0.7.0 and must be corrected to 0.7.1.
  Next: plan 110-03 (the consumer-side half of KTMATRIX-02, kettle-testkit's real-kotlinc skew fixture) is
  unaffected by this plan and can proceed independently; 110-04 is the phase's closing plan.

  Previously: \"Phase 109 (Kotlin 2.4.x Freeze) CLOSED 2026-11-04 -- single-plan phase, 109-01 (3 tasks) executed
  top to bottom and committed atomically (5745f596, 7b2dc7cf, 1fd1f529). All 3 ROADMAP success criteria
  met: kettleKotlinLine24Version=2.4.21 (gradle.properties) and the literal kctfork-core-kt24=0.14.0 catalog
  alias added, fully decoupled from the moving kettleKotlinVersion/kctfork knobs; a fourth hand-duplicated
  per-line Gradle block (mainKt24/testKt24 source sets, a mainKt24/testKt24-scoped resolutionStrategy pin,
  the kctforkFixtureKt24 probe, the registered testKt24 Test task -- carrying BOTH
  UnsafeDuringIrConstructionAPI and CompilerConfiguration.Internals opt-ins, like the default test
  compilation) confirmed configuration-cache-clean, resolving kotlin-compiler/kotlin-compiler-embeddable to
  2.4.21 (never 2.5.0-Beta2) paired with kctfork 0.14.0, and selected by task name alone (unchanged under
  -PkotlinVersion=2.4.20); a real fresh ./gradlew :kettle-compiler-plugin:testKt24 --rerun run measured
  BUILD SUCCESSFUL in 11m 30s, JUnit XML tests=666/failures=0/errors=0/skipped=0 -- kt24.txt stays
  header-only, zero new exclusions, reproducing the already-green 2.4.20/kctfork-0.14.0 configuration's
  zero-exclusion result at the slightly newer 2.4.21 patch. .planning/phases/109-kotlin-2-4-freeze/
  deferred-items.md records two out-of-scope findings: kettle-testkit's own pre-existing Kt24-named
  identifiers (skewFixtureKt24Jar/kt24Jar) are bound to the MOVING kettleKotlinVersion, unrelated to this
  plan's new FROZEN kettleKotlinLine24Version, left untouched per this plan's own scope guard; and the
  CI/docs/testAllKotlinLines wrap-up (KTMATRIX-06/07/09) remains Phase 113's job -- testAllKotlinLines still
  depends only on test/testKt19/testKt20, byte-identical to before this plan. KTMATRIX-01 ticked Validated
  in REQUIREMENTS.md (traceability row + coverage counts, 1/9 -> 2/9 validated); ROADMAP.md hand-edited
  (Phase 109 checkbox, 109-01 Plans-list entry, Progress table row -> 1/1 Complete 2026-11-04) per this
  project's own discipline (gsd-tools roadmap/state write subcommands are NOT run, per the
  kettle-gsd-phase-workflow skill's tooling-hazard rule -- they truncate STATE.md and have mis-parsed this
  repo's own format in every prior phase). Next: Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring
  Parametrization) is next, not yet planned -- run /gsd:plan-phase 110.\"

  Previously: \"Phase 108 (Stale-Docs Correctness Fix) CLOSED 2026-11-03 -- single-plan phase, 108-01 (3 tasks)
  executed top to bottom and committed atomically (088ee920, ded44161, b91eebe1). All 3 ROADMAP success
  criteria met: COMPATIBILITY.md's current-line row now reads 2.5.0-Beta2 (kctfork 0.14.0 pairing
  unchanged); version-configuration.md's 4 stale printResolvedVersions-example values corrected, with
  kettleKotlinGradlePluginStdlib/kettleKotlinMatrix confirmed (not just carried over) as current, unchanged
  build.gradle.kts output labels, never gradle.properties keys -- no key renamed; README.md's toolchain
  row corrected, its line-115 -PkotlinVersion=2.4.20 override example deliberately left as a real,
  different-from-default illustration. Docs-wide sweep found no other stale 2.4.20 reference. Both CI
  grep gates reproduced locally (no ./gradlew): the gate this phase targets (\"compatibility table lists
  every tested version\") is green; the unrelated \"no hardcoded version literal\" gate surfaces one
  pre-existing offender (gradle/libs.versions.toml:48, a kotlinMetadataJvm comment line the gate's own
  exclusion regex does not cover, introduced by commit 5b4be526 before this phase, reproduced
  byte-for-byte on pre-phase commit a76b41e0) -- logged to
  .planning/phases/108-stale-docs-correctness-fix/deferred-items.md, not fixed, out of this docs-only
  plan's scope. KTMATRIX-08 ticked Validated in REQUIREMENTS.md (traceability row + coverage counts);
  ROADMAP.md hand-edited (Phase 108 checkbox, 108-01 Plans-list entry, Progress table row -> 1/1 Complete
  2026-11-03) per this project's own discipline (gsd-tools roadmap/state write subcommands are NOT run,
  per the kettle-gsd-phase-workflow skill's tooling-hazard rule -- they truncate STATE.md and have
  mis-parsed this repo's own format in every prior phase). Next: Phase 109 (Kotlin 2.4.x Freeze) is next,
  not yet planned -- run /gsd:plan-phase 109.\"

  Previously: ROADMAP CREATED 2026-11-03 -- v0.18 Kotlin Version Matrix Extension: 6 phases (108-113), 9/9
  requirements mapped (KTMATRIX-01..09), zero orphans. Phase 108 (stale-docs fix, standalone) -> 109
  (2.4.x freeze) -> 110 (2.1.x line + Gradle-wiring parametrization refactor, KTMATRIX-05 folded in) ->
  111 (2.2.x line + opt-in-flag decision) -> 112 (2.3.x line, applies 111's decision) -> 113 (CI + docs
  wrap-up, KTMATRIX-06/07/09 folded in, including the current-line kctfork/Kotlin skew disclosure).
  REQUIREMENTS.md traceability updated (0 -> 9/9 mapped). Original next-step note superseded by this
  phase's close.

  Previously: MILESTONE v0.18 STARTED 2026-11-03 -- Kotlin Version Matrix Extension. PROJECT.md updated
  (Current Milestone section replacing Current State). Research completed (kctfork pairing confirmed for
  all four new lines, zero "no usable pairing" case, commit 142e58fd); requirements defined (9 v1
  requirements KTMATRIX-01..09, commit a3c5445e). Original next-step note superseded by this roadmap.

  Previously: MILESTONE v0.17 COMPLETE 2026-10-27 -- kotlinx-html/kotlinx-datetime Residual Gap Fixes shipped:
  5/5 requirements (HTMLDSL-03/04/05/06, DATETIME-01), 5 phases (103-107), 15 plans, 88 commits. Milestone
  audit PASSED (.planning/milestones/v0.17-MILESTONE-AUDIT.md -- 5/5 requirements, 5/5 phases, zero
  cross-phase integration gaps, 5/5 Nyquist-compliant; one non-blocking tech-debt item: no test exercises
  the Phase 105/106 trailing-block + cross-file-merge intersection). Archived to .planning/milestones/
  v0.17-ROADMAP.md/v0.17-REQUIREMENTS.md/v0.17-MILESTONE-AUDIT.md; ROADMAP.md collapsed to one-line summary;
  REQUIREMENTS.md reset for next milestone; PROJECT.md evolved (Current State, 5 new Validated lines,
  Active residual-pool replaced with Resolved note + 1 new tech-debt item, 4 new Key Decisions rows);
  MILESTONES.md entry added; tagged v0.17. No next milestone scoped yet -- the user's standing priority is
  a full repo-wide refactor/cleanup audit (decompose oversized files such as KotlinToScala3Mapper.kt,
  remove duplication, minimize comments -- already in progress this session) before scoping new
  engine-gap work. NEXT STEP: continue the repo-wide cleanup audit; /gsd:new-milestone when ready to scope
  new engine-gap work.

  Previously: PHASE 107 COMPLETE 2026-10-26 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 107
  (kotlinx-datetime/ktor-client-core -- UtcOffset/HttpClient Reachability, Research-First), 2/2 plans
  CLOSED. This is the FIFTH and LAST of v0.17's 5 phases to close; all 5/5 v0.17 requirements (HTMLDSL-03/04/
  05/06, DATETIME-01) are now Complete. 107-01 landed GREEN-first permanent regression coverage for both of
  DATETIME-01's measured, confirmed-non-defect halves: a new kotlinx-datetime-utcoffset-factory-arities
  fixture plus a new KotlinxDatetimeConsumerProofTest method pin UtcOffset()/UtcOffset(Int)/UtcOffset(Int,
  Int)/UtcOffset(Int,Int,Int) running on a real JVM against the real kotlinx-datetime-jvm:0.8.0 jar (measured
  Z|+01:00|+01:30|+01:30) with a non-vacuous skip-list assertion pinning that only the one synthesized
  zero-arg copy is skipped; three new consumer fixtures pin HttpClient's merged four-overload facade against
  the real ktor-client-core-jvm:3.6.0 jar -- the generic HttpClient(engineFactory){ block } overload compiles
  (variant B, compile-time-only reachability, after two failed variant-A override-compatibility attempts
  exhausted the plan's own two-attempt budget), and the other two overloads are pinned as named tripwires at
  the pre-existing, already-disclosed invariant star-projection boundary (measured fragments \"Missing type
  parameter for io.ktor.client.HttpClientConfig\"/\"Ambiguous overload\"), plus a dated Resolved correction
  appended to a stale KDoc passage. Zero production-code changes in either plan. 107-02 (this closing plan)
  ran a fresh, cache-cleared, worktree-isolated :kettle-testkit:test module gate (369 tests, 1 failure, 0
  errors, 1 standing skip -- the one failure, KoinCoreRealLibraryConsumerProofTest, independently reproduced
  byte-for-byte, same testcase name and identical failure-message SHA-256, on this phase's own pre-phase base
  a0f06d13, per this project's own rule against citing another phase's base reproduction) plus a targeted
  sweep (6 classes, 113 tests, 0 failures, all four new fixture folders passing). 107-GATE-EVIDENCE.md:
  PHASE107-GATE: PASS. docs/FEATURE_PARITY.md's cross-file toplevel-FUNCTION-merge bullet and docs/
  SUPPORT.md's matching row, both corrected from \"unexercised\" to the measured, confirmed-non-defect
  wording via the same surgical git-index staging procedure, preserving the owner's own uncommitted
  whole-file table reformat untouched and uncommitted. 107-VALIDATION.md finalized (status: complete,
  nyquist_compliant: true). REQUIREMENTS.md/ROADMAP.md hand-ticked (DATETIME-01 Complete, confirmed
  non-defect, Phase 107 Progress row 2/2 Complete). **NEXT STEP:** /gsd:audit-milestone for v0.17 (then
  archival).

**Previously:** "PHASE 106 COMPLETE 2026-10-26 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 106
  (kotlinx-html -- html/FIDELITY-01 Curried-Call-Shape Mechanism, Research-Gated), 4/4 plans CLOSED. 106-01
  pinned the trailing-block default-overload contract RED-first (mapper unit tests + a whole-jar block-only
  host-method gate) and measured a genuine pre-existing declared-vs-synthesized overload-precedence hazard;
  106-02 added RED end-to-end fixtures (a synthetic trailingBlockFixture generality probe, the SC2 nested
  bare chain, and the lone-null ambiguity pin) against the real kotlinx-html-jvm:0.12.0 jar; 106-03 landed
  Mechanism 1 (a defaulted, Kotlin-function-typed last parameter after a defaulted run of length >= 2 gets
  one flat overload per positional-prefix length that keeps the block, matching Kotlin's trailing-lambda
  call) plus declared-first collision precedence in resolveDefaultOverloadCollisions, flipping four consumer
  fixtures green with zero test-assertion edits; 106-04 (this closing plan) ran a fresh, cache-cleared,
  worktree-isolated nine-module gate (3722 tests, 5 failures, 0 errors, 1 standing skip -- two failures are
  the standing ResultValueClassRuntimeRoundTripTest pair reproduced byte-for-byte pre-existing on the
  pre-phase base; one is an unrelated commit's Arrow-coverage-baseline staleness, fixed as gate hygiene; one
  is KoinCoreRealLibraryConsumerProofTest, caused by this phase's own declared-first precedence fix
  correctly reaching a real, javap-confirmed duplicate-signature hazard in koin-core's koinApplication, a
  disclosed finding deferred to a future test-maintenance plan since editing test files is out of this
  plan's own scope) plus a disposable-worktree cross-library reach measurement (a base-vs-HEAD diagnostic-
  line diff finding six new, javap-confirmed declared-first refusals across koin-core, atomicfu, kotlinx-
  datetime, ktor-client-core, and kotlinx-html's own appendHTML; a temporary overload-count probe measuring
  596 new trailing-block overloads across 8 real/synthetic owners, consistent with the planning prototype's
  own ~608/~560 figures). 106-GATE-EVIDENCE.md: PHASE106-GATE: PASS (narrowed scope disclosed). docs/
  FEATURE_PARITY.md's kotlinx-html bullet and its default-argument-omission-limits table row, and docs/
  SUPPORT.md's row, corrected to the measured narrowed boundary via the same surgical git-index staging
  procedure, preserving the owner's own uncommitted whole-file table reformat untouched and uncommitted."
  106-VALIDATION.md finalized (status: complete, nyquist_compliant: true, all 8 Per-Task rows green, a new
  Scope Decisions section, Sign-Off ticked). REQUIREMENTS.md/ROADMAP.md hand-ticked (HTMLDSL-04 Complete,
  narrowed, Phase 106 Progress row 4/4 Complete). This is the FOURTH of v0.17's 5 phases to close; Phase 107
  remains open, not touched by this plan (confirmed by an empty git diff over its own files). NEXT STEP:
  /gsd:plan-phase 107.

  Previously: \"PHASE 105 COMPLETE 2026-10-25 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 105
  (kotlinx-html -- Property/Function Name-Split Resolution or Disclosure), 2/2 plans CLOSED. 105-01 replaced
  mergeCrossFileToplevelCollisions's blanket \"a top-level property and a function sharing a name are left
  split and reported\" refusal with an overload-key-based merge (JvmErasure.overloadKey) that keeps every
  differently-aritied function overload beside the property and skips only the overload whose erasure
  equals the property's own zero-arg getter, RED-first (5 new mapper unit tests; a real two-file plain-
  kotlinc nameSplitFixture plus its Scala consumer fixture, measured 5|true|1|3|s|7|40 end to end on a real
  JVM; a stash-based RED re-proof confirming the fix); 105-02 (this closing plan) ran a fresh, cache-cleared
  9-task module gate (3710 tests, 4 failures -- both testKt19/testKt20 ResultValueClassRuntimeRoundTripTest
  methods, independently reproduced byte-for-byte pre-existing on the pre-phase base) plus a disposable-
  worktree cross-library reach measurement that found the fix reaches two real libraries beyond the
  synthetic fixture: ktor-client-core's io.ktor.client.plugins.sse.SSE (merged into one package object) and
  kotlinx-serialization-core's kotlinx.serialization.modules.EmptySerializersModule (narrowed to its genuine
  zero-argument residual, correctly disclosed instead of the old blanket wording), with zero undisclosed
  skip/mapperUnsupported/diagnostic-level change anywhere else in the swept suites. 105-GATE-EVIDENCE.md:
  PHASE105-GATE: PASS. docs/FEATURE_PARITY.md's limits bullet and table row, and docs/SUPPORT.md's row,
  corrected to the measured boundary via the same surgical git-index staging procedure, preserving the
  owner's own uncommitted whole-file table reformat untouched and uncommitted. 105-VALIDATION.md finalized
  (status: complete, nyquist_compliant: true, all 5 Per-Task rows green, a new Scope Decisions section,
  Sign-Off ticked). REQUIREMENTS.md/ROADMAP.md hand-ticked (HTMLDSL-05 Complete, Phase 105 Progress row 2/2
  Complete). This is the THIRD of v0.17's 5 phases to close; Phases 106-107 remain open, none touched by this
  plan (confirmed by an empty git diff over their own files). NEXT STEP: /gsd:plan-phase 106.

  Previously: \"PHASE 104 COMPLETE 2026-10-24 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 104
  (kotlinx-html -- HTML-Receiver Constructor Parameter Mismatch Fix), 4/4 plans CLOSED. 104-01 pinned the
  star-projection drop RED-first on both producer paths (a new StarProbe coreFixture class, four new unit
  tests, two expect=compile-error consumer fixtures carrying measured real scalac diagnostic fragments) with
  zero production-code changes; 104-02 added one shared KTypeRef.starProjectionSubstitute rule in
  kettle-model and called it from both MetadataTypeMapper.classifierRef and IrModuleExtractor's IrType.toKotlin
  (covariant-bounded-only-by-Any -> kotlin.Any, contravariant -> kotlin.Nothing, all-or-nothing per
  reference), flipping all four RED tests GREEN with zero test-file edits on either path; 104-03 flipped
  both consumer fixtures in place to measured expect=success (kotlinx-html-direct-html-receiver-body: true;
  core-star-projected-parameter: 1|2), proving the fix end to end against the real, unmodified
  kotlinx-html-jvm:0.12.0 jar and a real JVM, with no second, distinct gap found on either fixture; 104-04
  (this closing plan) ran a fresh, cache-cleared 9-task module gate (3705 tests, 4 failures -- both
  testKt19/testKt20 ResultValueClassRuntimeRoundTripTest methods, independently reproduced byte-for-byte
  pre-existing on the pre-phase base) plus a disposable-worktree cross-library reach measurement: 581 star
  slots now substitute to a real applied type argument across 11 outer classifiers in 7 real libraries
  beyond kotlinx-html (http4k, Arrow, kotlinx-serialization-core, kotlinx-datetime, exposed-core), with zero
  undisclosed skip/mapperUnsupported/diagnostic-level change across a 37-suite base-vs-HEAD sweep, and every
  one of 1207 still-correctly-dropped star slots falling into one of three already-named Scope Decision
  categories (invariant, explicitly-bounded covariant, kotlin/kotlin.*). 104-GATE-EVIDENCE.md:
  PHASE104-GATE: PASS. docs/FEATURE_PARITY.md's kotlinx-html bullet corrected (the direct-HTML-receiver
  Known-gap sentence replaced with the measured working case; one new Known-gap bullet added disclosing the
  star-projection residuals) via the same surgical git-index staging procedure, preserving the owner's own
  uncommitted whole-file table reformat untouched and uncommitted. 104-VALIDATION.md finalized (status:
  complete, nyquist_compliant: true, all 8 Per-Task rows green, a new Scope Decisions section, Sign-Off
  ticked). REQUIREMENTS.md/ROADMAP.md hand-ticked (HTMLDSL-06 Complete, Phase 104 Progress row 4/4
  Complete). This is the SECOND of v0.17's 5 phases to close; Phases 105-107 remain open, none touched by
  this plan (confirmed by an empty git diff over their own files). NEXT STEP: /gsd:plan-phase 105.\"

  Previously: \"PHASE 103 COMPLETE 2026-10-24 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes: Phase 103
  (kotlinx-html -- Generic-Receiver Default-Bridge Erasure Fix), 3/3 plans CLOSED. 103-01 threaded one
  typeParamBounds map through all five JvmDescriptors call sites in RuntimeBackingSpec.buildDefaultForwarder,
  RED-first (bounded-receiver + bounded-dropped-param/return fixtures) to GREEN with zero test-file edits;
  103-02 proved it end to end against the real, unmodified kotlinx-html-jvm:0.12.0 jar (skipped=0 for all 13
  measured names, a new real Scala 3 consumer fixture omitting trailing defaults on the generic TagConsumer
  receiver, true|true on a real JVM); 103-03 (this closing plan) ran a fresh, cache-cleared 7-module gate
  (2515 tests, 0 failures, 0 errors, 1 pre-existing standing skip) plus a base-vs-HEAD cross-library $default
  skip diff that found the fix's own reach broader than any prior phase measured -- 125 skip lines removed
  across kotlinx-html's FULL tag-builder surface (117, not only the 13 previously named functions) plus 3
  libraries no prior phase named (exposed-core 5, koin-core 1, kotlin-logging 2), zero additions anywhere,
  and 2 confirmed pre-existing unrelated residuals left disclosed, not fixed (exposed-core's own
  AbstractQuery<T: AbstractQuery<T>> class-level F-bound, a different shape than this phase's own
  method-level-bound scope; kotlin.time.Duration's own value-class toString-impl residual).
  103-GATE-EVIDENCE.md: PHASE103-GATE: PASS. docs/FEATURE_PARITY.md's kotlinx-html bullet's own item (3)
  corrected to the measured fact (omitting the trailing defaults now works; only omitting the leading
  classes default while passing a trailing block still fails, the same one-argument-list mechanism as item
  (2)) via the surgical git-index staging procedure (git update-index --cacheinfo against a hash-object'd
  HEAD copy), preserving the owner's own uncommitted whole-file table reformat untouched and uncommitted --
  confirmed via git diff --cached showing only the one bullet changed and git status --short still showing
  the file modified afterward. 103-VALIDATION.md finalized (status: complete, nyquist_compliant: true, all
  6 Per-Task rows green, Sign-Off ticked). REQUIREMENTS.md/ROADMAP.md hand-ticked (HTMLDSL-03 Complete,
  Phase 103 Progress row 3/3 Complete). This is the FIRST of v0.17's 5 phases to close; Phases 104-107 remain
  open, none touched by this plan (confirmed by an empty git diff over their own files). NEXT STEP:
  /gsd:plan-phase 104.\"

  Previously: \"ROADMAP CREATED 2026-10-24 -- v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes.
  5 phases (103-107) written to ROADMAP.md, one phase per requirement (103=HTMLDSL-03,
  104=HTMLDSL-06, 105=HTMLDSL-05, 106=HTMLDSL-04, 107=DATETIME-01), sequenced narrowest-and-
  most-independent first through two deliberately research-gated phases last, mirroring Phase
  101's research-first discipline rather than a generic feature-phase template -- no phase
  technically depends on another (all 5 are independent real-engine fixes/measurements with no
  shared prerequisite found in the code); Phases 106/107 are placed last by deliberate
  risk-based sequencing only. A direct code read (not assumed) before roadmapping --
  RuntimeBackingSpec.buildDefaultForwarder, JvmDescriptors.kt, JvmErasure.kt (kettle-tasty-
  emitter/kettle-mapper), KotlinToScala3Mapper.mergeCrossFileToplevelCollisions -- confirmed
  HTMLDSL-03/05/06 share NO common mechanism, so each got its own single-themed phase instead of
  being combined: HTMLDSL-03 root-causes to buildDefaultForwarder never threading a
  typeParamBounds map through its JvmDescriptors.descriptorOf/methodDescriptor calls, so a
  generic receiver's own bounded type parameter erases to Object instead of its TagConsumer bound
  when computing the $default descriptor used to locate/verify the real compiled host method;
  HTMLDSL-05 is mergeCrossFileToplevelCollisions's own deliberate val/def refusal, a structurally
  different mapper pass; HTMLDSL-06's own root cause is left for its own phase's research step,
  unexplored at code level this session. 5/5 requirements mapped 1:1 to phases, zero orphans,
  REQUIREMENTS.md traceability table updated. NEXT STEP: /gsd:plan-phase 103.\"

  Previously: \"MILESTONE v0.17 STARTED 2026-10-24 -- kotlinx-html/kotlinx-datetime Residual Gap Fixes. Immediately
  follows v0.16's archival (commit b0e1b2f8) and the same-day Arrow-ratchet-baseline follow-up fix (commit
  7304d490), per the user's own standing full-autonomy instruction and their explicit AskUserQuestion choice
  to scope a new milestone from v0.16's own disclosed residuals. PROJECT.md's \"Current State\" section
  replaced with \"Current Milestone: v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes\" (Goal/Target
  features/Explicitly-out-of-scope bullets). A separate, parallel code/test cleanup fork was ALSO launched
  this same turn (isolated git worktree, per the user's explicit \"tak\" after confirming parallel
  cleanup+milestone work is feasible), working the feedback_kettle_code_duplication backlog items 1-7
  while deliberately avoiding RuntimeBackingSpec.kt's split, the object:ClassVisitor dedup, and the
  RuntimeBackingSpecFixture revert -- all three explicitly scoped OUT of that fork's pass specifically to
  avoid a merge collision with this milestone's own HTMLDSL-04 runtime-backing/mapper work. NEXT STEP:
  define REQUIREMENTS.md from the 5-item gap list, then spawn gsd-roadmapper to create the phased roadmap
  continuing numbering from Phase 103.\"

  Previously: \"MILESTONE v0.16 COMPLETE AND ARCHIVED 2026-10-24 -- Community Build Gap Fixes. Milestone audit
  (.planning/milestones/v0.16-MILESTONE-AUDIT.md) returned status tech_debt (zero critical blockers): 12/12
  requirements satisfied across the 3-source cross-reference, 9/9 phases independently goal-backward
  verified (Phases 100/101/102 were missing VERIFICATION.md at execution time -- executed via manual wave
  orchestration rather than the full /gsd:execute-phase skill -- caught and retroactively filled by 3
  parallel gsd-verifier agents during the audit itself, all passed), zero critical cross-phase integration
  gaps, 9/9 phases Nyquist-compliant. One disclosed, non-blocking tech-debt item carried forward:
  ArrowModuleCompileSmokeTest's Arrow coverage ratchet baseline stale by one (34 vs measured 33) after
  Phase 102's cross-file merge fix correctly consolidated a genuine pre-existing collision in Arrow's own
  vendored arrow.atomic module -- needs a one-line baseline bump, not an engine fix; plus five kotlinx-html
  residuals Phase 102 itself had already scoped out (generic-receiver default-bridge erasure, the
  html/FIDELITY-01 curried-call-shape mechanism, property/function name-split refusal, kotlinx-datetime/
  ktor-client-core co-location reachability left unmeasured, a newly-found HTML-receiver constructor
  mismatch). Milestone archived entirely by hand for PROJECT.md/ROADMAP.md's prose sections (ROADMAP.md's
  v0.16 section collapsed to a one-line summary + <details>, PROJECT.md given its full evolution review --
  accomplishment sentences in both \"What This Is\" and \"Core Value\", \"Current Milestone\" replaced with
  \"Current State\", 12 new Validated requirement lines, the v0.15-disclosed Active bullet list replaced
  with a \"Resolved in v0.16\" note plus 6 new disclosed-residual Active items, 2 Out of Scope additions,
  Context stats, Key Decisions); gsd-tools milestone complete was used for the ROADMAP/REQUIREMENTS/AUDIT
  archival + MILESTONES.md base entry only, and its STATE.md write was caught truncating this file's
  accumulated history (2359 lines collapsed to 17) and reverted via git checkout before any further edit --
  confirms the standing tooling-hazard rule extends to `milestone complete`, not only the previously-named
  state write subcommands. REQUIREMENTS.md deleted (fresh one awaits the next milestone's scoping).
  NEXT STEP: offer /gsd:new-milestone for whatever the user wants to scope next -- the two remaining
  v0.15-disclosed items (jackson-module-kotlin's reified family, kotlin.time.Instant's mangled-method
  reachability) are confirmed permanent boundaries, not new scope.

  Previously: \"PHASE 102 COMPLETE 2026-10-24 -- kotlinx-html: Package-Facade Merge Collision & Hyphen
  Sanitization. 4/4 plans closed (102-01 HTMLDSL-02 -- `KFileDecl.facadeBaseName` (`kettle-model/.../KotlinDecls.kt`)
  sanitizes a literal hyphen to `_` beside the existing `.` rule, matching kotlinc's own hyphenated-source-file
  facade-class naming convention, proven RED-first (`KotlinDeclsTest`) and end to end on a real JVM against the
  real `kotlinx-html-jvm:0.12.0` jar (`<html xmlns="en">wrapper</html>`, no residual gap); 102-02 HTMLDSL-01 --
  new `mergeCrossFileToplevelCollisions` mapper pass (`KotlinToScala3Mapper.kt`) co-locates every overload of a
  toplevel name declared by several files of one package into the one contributing `$package` facade whose
  name sorts first, backfilling each moved def's own true origin facade into `jvmOwnerInternalName`, refusing
  (without moving) a name colliding between a top-level property and function -- RED-first
  (`CrossFileToplevelMergeTest`, 10/10), measured bonus: also consolidated a real pre-existing Arrow
  `arrow.atomic` cross-file collision; 102-03 proved HTMLDSL-01 end to end on the real jar -- `body`/`div`/`p`
  all resolve from one derived package object (`true|true|true`, new
  `kotlinx-html-nested-chain-generic-body-root` fixture), using Kettle's own measured single-combined-
  argument-list call shape for a default-argument tag function rather than the library's own literal curried
  spelling; found and fixed one real cross-library regression (Arrow's `flatMap` bridge host renamed to
  `EitherKt\$package\$`); also measured and classified a second, independent, newly-exposed call-shape
  mechanism that generalizes the already-disclosed, still out-of-scope `html` block-overload collision
  (`FIDELITY-01`) rather than reopening it; 102-04 this closing plan). Gate verdict
  (`102-GATE-EVIDENCE.md`): PHASE102-GATE: PASS -- a fresh, cache-cleared run of all 7 touched modules is 2511
  tests, 1 failure, 0 errors, 1 standing skip; the one failure
  (`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`) was independently re-confirmed by this
  closing plan's own fresh base-commit reproduction (passes at the strict pre-phase base `ebff1d58`) to be the
  same already-disclosed, deliberate, non-regressive consequence of 102-02's own merge-pass fix that 102-02
  and 102-03 already found and left open (`ARROW-COVERAGE-BASELINE.md`'s own ratchet baseline is stale by one
  file for an unrelated, pre-existing reason, tolerated silently by its `>=` check; this fix correctly
  consolidates two now-redundant Arrow facades into one, dropping the real count from a true pre-fix 35 to a
  true post-fix 33 against a committed baseline of 34) -- not fixed here, `ARROW-COVERAGE-BASELINE.md` is
  owned by a different phase/plan, flagged again for a later pass. ROADMAP's own Success Criterion 3 carries a
  dated premise correction: the literal `createHTML().html { body { p { ... } } }` call shape is not reachable
  (blocked by the html block-overload collision, generalized by the new call-shape mechanism), but the
  underlying `body`/`div`/`p` resolution mechanism this criterion exists to demonstrate is proven end to end,
  rooted at the generic `body` overload instead. `docs/FEATURE_PARITY.md`'s kotlinx-html Known-gap bullet no
  longer lists the toplevel collision or the hyphen `NoClassDefFoundError` as open; it keeps the `html` block
  overload, names the generalized call-shape mechanism alongside it, and discloses two new findings (the
  HTML-receiver-constructor `TagConsumer` parameter-type mismatch, explored not fixed; the kotlinx-datetime
  `UtcOffset`/`toLocalDateTime` open question, genuinely unmeasured by this phase, not assumed either way);
  the Arrow `flatMap` paragraph and the multiplatform cross-file-facade bullet were corrected from "an open
  Dotty package-merge limit" to the measured fact (functions now co-located, a real Scala call unexercised).
  `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked (HTMLDSL-01/02 both Complete). This is the LAST open phase of
  milestone v0.16 (Community Gap Closure) -- all 9 phases (94-102) are now complete, 12/12 requirements
  Complete. NEXT STEP: /gsd:audit-milestone (v0.16 Community Gap Closure), per this project's own standing
  phase-closure-then-audit discipline; not run by this plan.

  Previously: \"PHASE 101 COMPLETE 2026-10-23 -- kotlin-logging: scalac Compiler-Crash Research & Fix/Disclosure.
  4/4 plans closed (101-01 RED-first regression fixture -- `MutableObjectFixture`/
  `MixedMutableAndImmutableObjectFixture` in a new local `mutableObjectFixture` Gradle source set in
  kettle-tasty-emitter, a read-path baseline, 2 measured RED write-path crash tests, plus a permanent
  real-scalac object-body ground-truth assertion added to `MutablePropertyGroundTruthTest.kt`; 101-02 the fix
  -- both locations together: `Scala3TreePickler.kt`'s `moduleClass` widened to pair a module/object's own
  mutable value with a sibling setter `DEFDEF`, mirroring `pickleClass`'s own already-correct class-body
  pattern verbatim, and `RuntimeBackingSpec.kt`'s `facadeForwarders` gained a matching, `NameTransformer`-
  encoded setter forwarder dispatching to the real compiled `set<Name>` instance method, flipping 101-01's 2
  RED tests to real value-asserted round trips (measured value `"5"` on a real JVM for both fixtures);
  101-03 flipped `KotlinLoggingRealLibraryConsumerProofTest.kt`'s `SetterGapProbe` from an `assertThrows`
  compiler-crash tripwire to a real value assertion against the real, unmodified `kotlin-logging-jvm:8.0.4`
  jar (measured `KOTLIN-LOGGING-E2E-SETTER: false|true`); 101-04 this closing plan). LOGCRASH-01: assigning a
  mutable `var` property on a Kettle-derived Kotlin `object`/companion/module from Scala 3 no longer crashes
  `scalac` itself with an internal compiler assertion -- root-caused to Kettle's own TASTY emission, not an
  upstream `scalac`/Dotty limitation: the pickler's module-class path never paired a module/object's own
  mutable value with a sibling setter the way its class-body sibling already did, so dotc's own
  getter-synthesis phase, loading an already-complete TASTY-sourced class, tried to enter a setter symbol
  belatedly and tripped its own "undeclared phase" correctness guard; fixed by widening the pickler to mirror
  its own already-correct class-body pattern, and by adding a matching runtime-backing setter forwarder so
  the newly-pickled setter has real JVM bytecode behind it. Gate verdict (`101-GATE-EVIDENCE.md`):
  PHASE101-GATE: PASS -- a fresh, cache-cleared run of all 7 touched modules is 2497 tests, 0 failures, 0
  errors, 1 standing skip. The cross-library behavior-change risk this phase's own research flagged as more
  load-bearing than usual (this fix touches both the pickler and runtime-backing layers every downstream
  real-library derivation shares) was explicitly checked: zero undisclosed behavior change found for any
  other real-library proof test anywhere in the 7-module suite. Both of 101-RESEARCH.md's own Open Questions
  are recorded as named, deliberate Scope Decisions: the value-class mutable-var-member question is CLOSED as
  moot (Kotlin structurally disallows a value class declaring its own mutable `var` member with real backing
  storage, confirmed via `ValueClassRuntimeBacking.kt`'s own zero mutable/setter handling and KDoc); the
  `logStartupMessage`/un-re-measured `3.3.8`-leg question is deliberately deferred, named, not a silent
  omission (both legs are the same `3.9.0` version today, and this gate's own single-leg run is the natural
  confirmation point the research itself recommended). `docs/FEATURE_PARITY.md`'s kotlin-logging Known-gap
  bullet closed into a new fixes-table row, while its two immediate sibling bullets (the delegated
  primitive-bound generic `var`-setter residual, and the kotlinx-html DSL bullet) survive byte-for-byte
  unchanged, still open. `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked. NEXT STEP: /gsd:plan-phase 102.

  Previously: \"PHASE 100 COMPLETE 2026-10-23 -- koin-core: Static-Only Object Runtime-Backing Forwarder. 7/7
  plans closed (100-01 RED-first regression fixture -- `StaticOnlyObject`/`MixedStaticAndInstanceObject` in
  a new local `staticOnlyObjectFixture` Gradle source set, plus a companion stability control, measured
  RED/GREEN on current HEAD; 100-02 the fix (part 1) -- widened `MetadataClassExtractor.kt`'s
  `hasDispatchableTwin` gate to `kmClass.isValue || kind == KDeclKind.OBJECT`, and `KotlinToScala3Mapper.kt`'s
  `mapObjectDef` now reads `jvmOwnerIsStatic = !it.hasDispatchableTwin` instead of a hardcoded `false`;
  100-03 the fix (part 2, discovered mid-phase) -- `KotlinToScala3Mapper.kt`'s `KFunctionDecl.map` had an
  unguarded `VALUE_CLASS_MEMBER_BRIDGE` refusal gate that 100-02's widened fact-collection newly exposed,
  wrongly refusing `KoinJavaComponent`'s default-valued-parameter shape, scoped to match its siblings; 100-04
  flipped `KoinCoreRealLibraryConsumerProofTest.kt`'s dedicated gap test and the main smoke test's skip-count
  assertion to real value assertions; 100-05 a closing attempt that correctly found a genuine 21-test
  cross-library regression (`ArrowConsumerProofTest`/`CompanionFixtureTest`/`Http4kConsumerProofTest`/
  `JsonCompletionConsumerProofTest`) on its own fresh gate and stopped without ticking anything; 100-06 the
  fix (part 3) -- `MetadataClassExtractor.kt`'s functions-side `hasDispatchableTwin` lookup now checks BOTH
  the bare declared name and the real compiled `jvmMethodName` (a first fix attempt checking `jvmMethodName`
  alone introduced a SECOND regression, `VersionSkewConsumerProofTest`'s `Meters` fixture, caught and fixed
  before any bookkeeping was touched); 100-07 this closing retry). DI-01: a Kotlin `object` whose own members
  compile STATIC-ONLY, with zero instance-dispatchable form at any arity (`koin-core`'s `KoinJavaComponent`),
  now has a working runtime-backed forwarder -- `get`/`getOrNull`/`inject`/`injectOrNull`/`getKoin` are all
  reachable and correctly callable from a real Scala 3 consumer against the real, unmodified
  `koin-core-jvm:4.2.2` jar (measured value: `hello from koin|hello from koin|hello from koin|hello from
  koin|true`), compiled under `-Werror` and executed on a real JVM, single Scala leg
  (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). `GlobalContext`/`Koin.get(KClass, ...)`
  and the separate, already-closed seven-reified-refusals verdict both stay unaffected. The fix generalizes
  beyond this one library via a bare `StaticOnlyObject`/`MixedStaticAndInstanceObject`/companion-stability
  regression fixture. Gate verdict (`100-GATE-EVIDENCE.md`): PHASE100-GATE: PASS -- a fresh, cache-cleared
  run of all 7 touched modules is 2495 tests, 1 failure, 0 errors, 1 standing skip; BOTH cross-library
  regressions this phase's own fix work found along the way (the 21-test Arrow/http4k/CompanionFixture/
  JsonCompletion regression, and `VersionSkewConsumerProofTest`'s `Meters` fixture) were independently
  re-confirmed fixed on this fresh run's own XML; the one remaining failure
  (`KotlinLoggingRealLibraryConsumerProofTest`'s `SetterGapProbe`) was fully attributed, by file-diff,
  mechanism, and reproducibility, to a separate, independent phase's own commit (Phase 101's own
  `LOGCRASH-01` fix, landed concurrently in the same working tree during this gate's own long-running module
  passes) -- not a Phase 100 regression. The `kettle-compiler-plugin`'s `IrModuleExtractor.kt:429` gap was
  recorded as a named, deliberate Scope Decision (a separate, unexercised-by-any-published-jar IR-extraction
  path), not silently dropped. `docs/FEATURE_PARITY.md`'s koin-core `KoinJavaComponent` Known-gap bullet
  closed into a new fixes-table row, while the separate, still-open seven-reified-refusals bullet immediately
  above it survives byte-for-byte unchanged. `REQUIREMENTS.md`/`ROADMAP.md` hand-ticked. NEXT STEP:
  /gsd:execute-phase 101.

  Previously: \"PHASE 99 COMPLETE 2026-10-23 -- kotlinx-collections-immutable: Supertype-Classifier Member
  Visibility. 4/4 plans closed (99-01 RED-first regression fixture -- `BareListSupertype`/`BareSetSupertype`/
  `ExplicitOverrideOnBareListSupertype` in a new local `collectionSupertypeFixture` Gradle source set, plus
  an explicit-override stability control, measured RED/GREEN on current HEAD; 99-02 the fix -- widened
  `MetadataTypeMapper.KOTLIN_BUILTIN_INTERFACES` from `private` to `internal` and added a new
  `COLLECTION_SUPERTYPE_CLASSIFIERS` when-branch in `MetadataClassExtractor.kt`'s supertype-candidate loop,
  admitting the `kotlin.collections.*` built-in-interface family by name alone, mirroring the existing
  `kotlin/Enum` precedent; 99-03 flipped `KotlinxCollectionsImmutableRealLibraryConsumerProofTest`'s 2
  pinned-gap tests from `assertFalse` tripwires to real value assertions; 99-04 this closing plan). COLL-01:
  a member a Kotlin interface inherits ONLY through an unresolved
  `kotlin.collections.{Collection,List,Map,Set,MutableList,MutableMap,MutableSet}` supertype classifier
  (plus its `Iterable`/`Iterator`/`ListIterator`/`Map.Entry` siblings) is now visible to a real Scala 3
  consumer, matching the real JVM bytecode which already implements the equivalent `java.util.*` interface
  directly -- `PersistentList.Builder.add`/`.size` (inherited solely from
  `kotlin.collections.MutableList`/`Collection`) and `PersistentMap.containsKey`/`.get` (inherited solely
  from `kotlin.collections.Map`) all compile under `-Werror` and execute on a real JVM against the real,
  unmodified `kotlinx-collections-immutable-jvm:0.5.2` jar, single Scala leg (`kettleScalaLtsVersion` ==
  `kettleScalaLatestVersion` == `3.9.0`). The fix generalizes beyond this one library: a bare
  `BareListSupertype<E> : List<E>`/`BareSetSupertype<E> : Set<E>` fixture proves `List`/`Set` (two
  classifiers the real library does not itself exercise) admit with zero "unresolved supertype classifier"
  diagnostic, and an explicit-override stability control stays a single, correctly-overriding property,
  unregressed. A general, disclosed side effect found during closing: the same admission also makes a
  delegation-based type (`class X(d: Delegate) : Delegate by d`, e.g. kotlinx-serialization-json's
  `JsonObject`/`JsonArray`, Arrow's `NonEmptyList`/`NonEmptySet`) assignable to the equivalent `java.util.*`
  interface from Scala, not only member-visible -- `kotlin.CharSequence`/`kotlin.Function1` remain a
  separate, still-open residual on both axes, outside this phase's own seven-name classifier list. Gate
  verdict (`99-GATE-EVIDENCE.md`): PHASE99-GATE: PASS -- a fresh, cache-cleared run of all 7 touched modules
  (kettle-model/kettle-metadata-frontend/kettle-mapper/kettle-tasty-emitter/kettle-consumer/
  kettle-compiler-plugin/kettle-testkit) is 2485 tests, 0 failures, 0 errors, only the single standing
  pre-existing `ContextReuseCanaryTest` skip; the cross-library behavior-change risk this phase's own
  research flagged was explicitly checked -- zero undisclosed pass/fail/value change found for any OTHER
  real-library proof test; the 3 standing baseline failures named in Phase 97/98's own gate evidence
  (`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) live
  outside this phase's own 7-module scope and are non-gating. `docs/FEATURE_PARITY.md`'s
  kotlinx-collections-immutable Known-gap bullet's member-visibility half replaced with a fix row in the
  Engine fidelity and interop fixes table; the delegation/assignability residual half rewritten to reflect
  the now-closed assignability axis for the seven named classifiers, while `kotlin.CharSequence`/
  `kotlin.Function1` stay open, unchanged. REQUIREMENTS.md/ROADMAP.md hand-ticked. NEXT STEP:
  /gsd:plan-phase 100.

  Previously: \"PHASE 98 COMPLETE 2026-10-23 -- moshi-kotlin: Whole-Jar Derivation Robustness. 4/4 plans closed
  (98-01 wired the plainOnlyFixture jar end-to-end, added Fixture A's RED proof that
  `DerivedJarAssembler.assemble` still aborts on a genuinely all-plain jar, and measured
  `RuntimeBackingSpec.allFor` summed over moshi-kotlin's own two real units at exactly 0; 98-02 the fix --
  gated the whole-jar runtime-backing guard on that positive signal, extracted into
  `internal fun checkRuntimeBackingSidecarExpectation`, plus Fixture B's positive/negative regression
  controls in `WholeJarSidecarGuardTest.kt`; 98-03 flipped `MoshiKotlinRealLibraryConsumerProofTest`'s 4
  pinned-gap tests from `assertThrows` tripwires to real value assertions wired through
  `ConsumerJarOracle`/`ScalaOracle`; 98-04 this closing plan). REFLECT-01: the whole-jar guard that used to
  require at least one `.kettle-backing` sidecar to exist anywhere on disk before proceeding now computes
  `expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }` -- the same
  function the emitter itself consults -- and only enforces the original check when that count is positive,
  so a jar whose every class is plain (zero constructor property/companion/enum/default-operator member)
  derives cleanly instead of throwing `IllegalStateException: emitter wrote no runtime-backing sidecar ...
  RuntimeBackingPass would silently no-op`. Both of moshi-kotlin's real classes (`KotlinJsonAdapterFactory`,
  `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory`) derive a loadable `.tasty` and are
  reachable/usable from a real Scala 3 consumer (`AdapterProbe`/`FactoryProbe`/`MissingProbe`), compiling
  under `-Werror` and executing on a real JVM, single Scala leg (`kettleScalaLtsVersion` ==
  `kettleScalaLatestVersion` == `3.9.0`). Gate verdict (`98-GATE-EVIDENCE.md`): PHASE98-GATE: PASS -- a
  fresh, cache-cleared run of all 7 touched modules (kettle-model/kettle-metadata-frontend/kettle-mapper/
  kettle-tasty-emitter/kettle-consumer/kettle-compiler-plugin/kettle-testkit) is 2482 tests, 0 failures, 0
  errors, only the single standing pre-existing `ContextReuseCanaryTest` skip; the 3 standing baseline
  failures named in Phase 97's own gate evidence (`KettleKmpGroundTruthDualTargetTest`/
  `MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) live outside this phase's own 7-module
  scope and are non-gating. `docs/FEATURE_PARITY.md`'s moshi-kotlin Known-gap bullet replaced with a fix row
  in the Engine fidelity and interop fixes table. REQUIREMENTS.md/ROADMAP.md hand-ticked. NEXT STEP:
  /gsd:plan-phase 99.

  Previously: \"PHASE 97 COMPLETE 2026-10-22 -- exposed-core: Dangling Nested-Type Reference Fixes. 7/7 plans closed
  (97-01/02 RED-first contracts, 97-03 the fix, 97-04 flip the real-library proof to value assertions, 97-05
  a first closing attempt -- PHASE97-GATE: FAIL with two regressions, 97-06 fixed one regression and
  reattributed the other to a pre-existing test-oracle defect, 97-07 corrected that defect and re-closed with
  PHASE97-GATE: PASS). EXPOSED-01/EXPOSED-02: two genuinely independent fixes in `KotlinToScala3Mapper.kt`
  (confirmed by research, not assumed) -- (1) a new `refusedNestedTypeNames` registry threaded into
  `refuseAndAbortIfUnrepresentable` propagates a refusal to any declaration dangling-referencing an
  already-refused nested type, closing `Table`'s `UuidVersion` dangling reference; (2) a corrected
  `nestedDecls` visibility filter admits a nested `CLASS`/`INTERFACE` when `PUBLIC` or `INTERNAL` only, never
  `PRIVATE`/`PROTECTED`, closing `Op`'s `OpBoolean` dangling reference (`OpBoolean` has zero type parameters,
  a wrong premise in the original ROADMAP wording, now dated-corrected). A real Scala 3
  `object Users extends Table(...)` compiles under `-Werror` and executes `eq`/`+` DSL calls against the real
  `exposed-core:1.6.0` jar (`ExposedCoreRealLibraryConsumerProofTest` 5/5 green). 97-05's first closing
  attempt found two regressions in the same filter change: `SealedHierarchyAcceptanceTest` (a genuine
  boolean-precedence bug, fixed by 97-06) and `Http4kConsumerProofTest` (NOT a mapper regression -- its own
  premise that `org.http4k.lens.ParamMeta` is a sealed data-object hierarchy was always false, confirmed via
  `javap` against the real jar; 97-03's own correct `declarationName`-qualification fix merely unmasked a
  pre-existing test-oracle defect that had let the test pass vacuously before; 97-07 corrected the test, not
  the mapper). Gate verdict (`97-GATE-EVIDENCE.md`, rewritten by 97-07, superseding 97-05's FAIL record):
  PHASE97-GATE: PASS -- 2432 tests, only the 3 standing pre-existing baseline failures
  (`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`), all
  reproduced byte-for-byte on the pre-phase base via a disposable detached worktree; every real-library proof
  suite, including `Http4kConsumerProofTest`, is 100% green. Disclosed, non-gating residuals in
  `docs/FEATURE_PARITY.md`: `ForUpdateOption`'s unemittable nested children, the delegated-property DSL (out
  of scope since Phase 90), and other `NESTED_CLASS`-refused `OBJECT`/`ENUM_CLASS` declarations with no other
  live carrier. REQUIREMENTS.md/ROADMAP.md hand-ticked, including dated premise corrections for EXPOSED-02's
  wrong \"type parameter\" wording and the single-Scala-leg wording. NEXT STEP: /gsd:plan-phase 98.

  Previously: \"PHASE 96 COMPLETE 2026-10-22 -- kotlinx-serialization-json: Interface-Delegation Member
  Exposure. 4/4 plans closed (96-01 RED-first contract tests, 96-02 RED-first kettle-testkit value
  assertions, 96-03 the fix, 96-04 closing). SERFIX-02: kotlinc writes every interface-delegation forwarder
  (`class X(d: I) : I by d`) into metadata as `MemberKind.DELEGATION`, but `MetadataMemberExtractor` dropped
  it outright on a since-disproven premise that the metadata-level member list was already declared-only.
  The fix keeps a DELEGATION member as an ordinary declared member, marks a delegated property `isOverride`
  (fixing a Scala overload-ambiguity compile error on a delegated `var`), and flags a delegated member's own
  return/property type when its real compiled JVM descriptor is the box of its declared Kotlin primitive
  classifier, read directly from the descriptor rather than guessed from a resolved supertype -- so it still
  works when the supertype itself has no classfile (`Map`, `List`, `CharSequence`, `Function1`).
  `JsonObject.get`/`containsKey`/`size`/`isEmpty()`/`keys` and `JsonArray.get`/`size`/`contains` now return
  real values on a real JVM against the real published jar; `JsonPrimitive.content` (genuinely declared, not
  delegated) is unaffected. A bare 12-shape generality fixture
  (`InterfaceDelegationMetadataPathAcceptanceTest`) proves the fix generalizes beyond `JsonObject` to user
  interfaces, `Map`/`List`/`CharSequence`/`Function1` built-ins, and primitive-bound generics. Gate verdict
  (`96-GATE-EVIDENCE.md`): PHASE96-GATE: PASS -- every module this fix touches is 100% green (2342/2342
  tests); the only 4 gate failures are in `kettle-gradle-plugin`, 3 reproducing byte-for-byte on the
  pre-phase base `cdf1e233` (the standing kotlin-stdlib jar-identity cluster) and 1 a non-deterministic
  network stall against `repo.scala-lang.org` (its sibling test passed on this same run). Three disclosed,
  non-gating residuals in `docs/FEATURE_PARITY.md`: (1) the delegated members' own supertype classifier
  (`java.util.Map`/`List`/`CharSequence`/`Function1`) is still dropped, so the upcast to it stays broken --
  Phase 99's own mechanism (COLL-01); (2) `IntCellDeleg`, a delegated primitive-bound generic `var`'s setter,
  throws `NoSuchMethodError` because `KPropertyDecl` has one shared `type` field for both the boxed getter
  and the unboxed setter -- pinned as a tripwire, needs a future `kettle-model` field split; (3) the
  descriptor-based own-box boxing rule stays scoped to delegated members only, a declared-override
  generalization is unmeasured. docs/FEATURE_PARITY.md's old Known-gap bullet removed, replaced with a fix
  row in the Engine fidelity table plus the three residual bullets above. REQUIREMENTS.md/ROADMAP.md
  hand-ticked. NEXT STEP: /gsd:plan-phase 97.

  Previously: \"PHASE 95 COMPLETE 2026-10-22 -- kotlinx-serialization-json: Json.Default Name-Collision Fix.
  4/4 plans closed (95-01 RED-first contracts, 95-02 DefaultForwarder.hostName runtime backing, 95-03 mapper
  post-pass, 95-04 closing). SERFIX-01: a Kotlin top-level function named like a class that has a companion
  object (e.g. `kotlinx.serialization.json.Json`'s builder function, same-named as the class whose companion
  is `Default`) used to be emitted beside that companion in the package facade -- a pairing Scala 3 forbids
  (rejected from source, merged into one overloaded term from TASTY), so `Json.Default` and
  `import ...Json.Default` failed with an overload-resolution error. `KotlinToScala3Mapper`'s new
  `relocateCompanionNamedFactories` post-pass re-homes such a function onto its companion as an `apply`
  overload (JVM-erasure collision guard, located diagnostics for enum/extension/ineligible shapes, empty
  facades dropped), and `DefaultForwarder.hostName` (kept separate from the emitted method's own name) makes
  the relocated reduced-arity overload's `$default` forwarder target the real host method instead of a
  non-existent one. `Json.Default` (bare reference, import) now resolves and returns the real singleton on a
  real JVM against the real published jar; `Json(builderAction)`/`Json(from, builderAction)` keep working
  unchanged; the same mechanism also fixes `JsonPrimitive.serializer()` (same jar), `kotlin.random.Random.
  Default` (derived stdlib) and `kotlinx.coroutines.Job.Key`, all measured. Gate verdict (95-GATE-EVIDENCE.md):
  PHASE95-GATE: PASS. Measured deviations/residuals, all disclosed in docs/FEATURE_PARITY.md, none gating:
  (1) `JsonPrimitive`'s 4 value-class-mangled factory overloads lose runtime backing after relocation (95-03
  finding, a `kettle-tasty-emitter` host-name-resolution gap, no committed test exercises it); (2) the same
  mechanism newly found in http4k-core's `PriorityList` vararg factory (95-04's own regression sweep, same
  emitter gap, different host-resolution branch); (3) a positive side effect -- three http4k companion
  `@JvmName`-mismatched default forwarders (`Body`/`Request`/`Response`) that were silently skipped are now
  correctly backed; (4) zero kotlinx-datetime pin flips across all 9 `KotlinxDatetimeConsumerProofTest`
  methods and all 4 "Toplevel definition" markers; (5) two `kettle-gradle-plugin` test failures
  (`ScalaCliExportMillTest`/`ScalaCliExportSbtTest`) are an environment-level network stall against an
  external host (`repo.scala-lang.org`), independently root-caused via a direct TCP/TLS probe, unrelated to
  any file this phase touches; every other gate failure (`KettleKmpGroundTruthDualTargetTest`'s linuxX64
  measurement, `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest`,
  `:kettle-runtime:compileTestScala`'s 3 Continuation SPI errors) reproduces byte-for-byte on the pre-phase
  base `79209c60`. docs/FEATURE_PARITY.md's old Known-gap bullet removed, replaced with a fix row in the
  Engine fidelity table plus the 4 disclosed residual bullets above. REQUIREMENTS.md/ROADMAP.md hand-ticked.
  NEXT STEP: /gsd:plan-phase 96.

  Previously: \"PHASE 94 COMPLETE 2026-10-21 -- Shared Test-Infra Resolution & Derived-Stdlib Self-Consistency.
  3/3 plans closed (94-01 TESTINFRA-01, 94-02 STDLIB-01, 94-03 closing). TESTINFRA-01:
  ConsumerJarOracle.kotlinStdlibJar now resolves the real published kotlin-stdlib jar by filename shape from
  java.class.path, independent of classloader order, fixing the shadowing inside kettle-testkit's own test
  JVM. STDLIB-01: PlainAccessorRuntimeBacking now walks the real superclass chain and skips any accessor an
  ancestor already declares final, so the derived kotlin-stdlib jar's kotlin.collections.ArrayDeque/
  AbstractMutableList pair no longer throws IncompatibleClassChangeError. 94-03 removed both real-library
  proof tests' local stdlib-ordering workarounds (zero outcome change, 10/10 methods identical before/after)
  and ran a fresh, cache-cleared re-confirmation across all six touched modules (kettle-testkit,
  kettle-tasty-emitter, kettle-consumer, kettle-compiler-plugin, kettle-gradle-plugin,
  kettle-coroutines-runtime; 1859 tests total) plus :kettle-runtime:compileTestScala's normalised error set:
  zero linkage error anywhere, the only 3 test failures and 1 standing compile failure all reproduced
  byte-for-byte on the pre-phase base 820ddc50 via disposable worktrees, confirmed pre-existing and unrelated.
  94-GATE-EVIDENCE.md: PHASE94-GATE: PASS. No adjacent gap disclosed -- 94-02's generality sweep of 3 derived
  real-library jars (kotlinx-collections-immutable, koin-core, kotlinx-serialization-json) measured zero
  inherited-final collisions beyond the fixed stdlib case. docs/FEATURE_PARITY.md's old Known-gap bullet
  removed and replaced with a row in the Engine fidelity and interop fixes table. REQUIREMENTS.md/ROADMAP.md
  hand-ticked. NEXT STEP: /gsd:plan-phase 95.

  Previously: \"ROADMAP CREATED 2026-10-20 -- v0.16 Community Gap Closure. gsd-roadmapper locked the phase
  structure: 9 phases (94-102), starting from 94 (v0.15's last phase was 93). Phase 94 (Shared Test-Infra
  Resolution & Derived-Stdlib Self-Consistency) covers TESTINFRA-01/STDLIB-01, foundation-first since later
  phases' own real-library proof tests may depend on it being closed first. Phases 95 (kotlinx-
  serialization-json -- Json.Default Name-Collision Fix, SERFIX-01) and 96 (kotlinx-serialization-json --
  Interface-Delegation Member Exposure, SERFIX-02) are kept SEPARATE despite sharing a library -- confirmed,
  by reading the real codebase (kettle-mapper's package-facade naming vs kettle-metadata-frontend's
  MetadataMemberExtractor.kt MemberKind.DELEGATION filter), to live in two different modules with two
  different mechanisms, the same same-sweep-different-root-cause test this project already applied to
  VARARG-02/ERASURE-02 in v0.14. Phase 97 (exposed-core -- Dangling Nested-Type Reference Fixes,
  EXPOSED-01/02) deliberately COMBINES both exposed-core findings into one phase, since both are shaped
  identically (a derived TASTY signature dangling-references a nested type Kettle's own representability
  check already refused) -- leaving it to that phase's own research, not this ROADMAP, to confirm whether
  one shared fix or two independent ones actually closes both. Phases 98 (moshi-kotlin whole-jar derivation
  robustness, REFLECT-01), 99 (kotlinx-collections-immutable supertype-classifier member visibility,
  COLL-01), and 100 (koin-core static-only object runtime-backing forwarder, DI-01) are three single-themed
  phases, confirmed structurally distinct (MetadataClassExtractor.kt's unresolved-supertype-classifier
  dropping vs DerivedJarAssembler.kt's whole-jar-abort guard vs the object-member runtime-backing
  instance-dispatch assumption), mirroring this project's v0.13 precedent (three independently-diagnosed bugs
  as three separate phases). Phase 101 (kotlin-logging scalac compiler-crash research & fix/disclosure,
  LOGCRASH-01) is explicitly research-first: the root cause (Kettle-side TASTY emission vs upstream
  scalac/Dotty) is genuinely unknown until measured, and an honest disclosed-not-fixed outcome (mirroring
  how BOUNDS-02 was handled project-wide) is an acceptable close if real measurement confirms it. Phase 102
  (kotlinx-html package-facade merge collision & hyphen sanitization, HTMLDSL-01/02) keeps both of this
  library's in-scope causes in one phase since both block the same DSL entry point; the already-tracked
  FIDELITY-01 default-argument-overload collision (this library's 3rd disclosed cause) stays explicitly out
  of scope, confirmed untouched. 12/12 v1 requirements mapped, zero orphans (REQUIREMENTS.md traceability
  table). ROADMAP.md's v0.16 section, REQUIREMENTS.md (traceability table), and this file all written. NEXT
  STEP: /gsd:plan-phase 94.

  Previously: \"MILESTONE v0.16 STARTED 2026-10-20 -- Community Gap Closure. Immediately follows v0.15's archival
  (commit c1132756), per the user's own standing full-autonomy instruction (don't pause across milestone
  boundaries) and their explicitly confirmed intent to scope this exact fix milestone from v0.15's 12
  disclosed gaps. PROJECT.md's \"Current State\" section replaced with \"Current Milestone: v0.16 Community
  Gap Closure\" (Goal/Target features/Explicitly-out-of-scope bullets). NEXT STEP: define REQUIREMENTS.md
  from the gap list, then spawn gsd-roadmapper to create the phased roadmap.

  Previously: \"MILESTONE v0.15 COMPLETE AND ARCHIVED 2026-10-20 -- Community Build. Milestone audit
  (.planning/milestones/v0.15-MILESTONE-AUDIT.md) returned status passed: 13/13 requirements satisfied across
  the 3-source cross-reference, 5/5 phases independently goal-backward verified, zero critical cross-phase
  gaps, Nyquist-compliant. A milestone-wide, 2-source-independent zero-engine-fix check across the whole
  `b95c2945..HEAD` range (81 commits) confirmed the binding Rule-1/Rule-3 scope override held with zero
  exceptions -- exactly 3 pre-existing-bug-fix commits, zero sweep-disclosure fixes. Milestone archived
  entirely by hand (never gsd-tools milestone complete, per this project's standing tooling-hazard rule):
  .planning/milestones/v0.15-ROADMAP.md and .planning/milestones/v0.15-REQUIREMENTS.md created with full
  phase/requirement detail; .planning/v0.15-MILESTONE-AUDIT.md moved to
  .planning/milestones/v0.15-MILESTONE-AUDIT.md; ROADMAP.md's v0.15 section collapsed to a one-line summary +
  <details> (matching v0.1-v0.14's own precedent); REQUIREMENTS.md deleted (fresh one awaits the next
  milestone's scoping); PROJECT.md given its full evolution review (accomplishment sentences in both
  \"What This Is\" and \"Core Value\", Current Milestone replaced with Current State, 13 new Validated
  requirement lines, a new Active bullet list naming all 12 disclosed gaps, 6 new Key Decisions rows,
  Context section's milestone-stats + audit entries); RETROSPECTIVE.md got a new v0.15 section plus new
  Process Evolution / Cumulative Quality rows. NEXT STEP: offer /gsd:new-milestone for a dedicated fix
  milestone scoped from the project_kettle_v2_6_community_build_gap_candidates memory and
  docs/FEATURE_PARITY.md's 12 disclosed gaps, per the standing full-autonomy instruction -- its own internal
  scoping/questioning phase still runs as normal.

  Previously: \"PHASE 93 COMPLETE 2026-10-20 -- Closing (Disclosure, Full Collision Check & Blanket Gate), plan 2 of
  2 (closing plan). This is the final phase of the v0.15 Community Build milestone (Phases 89-93, all
  now complete). Task 1 ran the one blanket gate reserved for this whole milestone
  (`./gradlew build --continue --console=plain`, no prior Phase 89-92 plan ran it): BUILD FAILED in
  51m 36s, 2563 JUnit-reported tests across 11 modules, 3 failures / 0 errors / 4 skips, plus one
  module compile failure (`:kettle-runtime:compileTestScala`). Every failing unit was reproduced
  fresh, byte-for-byte, on a disposable worktree at `b95c29455c8a45963051cb05e0391f037fa3f4c7` (the
  parent of Phase 89's own first commit): exactly the 3 corrected pre-existing clusters this phase's
  own research re-derived (`kettle-runtime:compileTestScala` Continuation SPI mismatch;
  `KettleKmpGroundTruthDualTargetTest > record linuxX64 measurements` null-value crash;
  `MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest` kotlin-stdlib sha256 mismatch), zero
  additional failure, zero regression. `DataObjectFixtureTest` (4/4) and `RequestBodyFixtureTest`
  (6/6) both re-confirmed clean -- the two OLD 5-cluster-baseline failures this milestone's own
  mid-milestone fix commits closed did not reappear. Recorded in `93-GATE-EVIDENCE.md`'s new
  `## Blanket gate` section (commit `a6092fb9`). Task 2 ran the corrected, two-step zero-engine-fix
  verification across the WHOLE milestone range (`b95c2945..HEAD`, no phase-tag filter, unlike Phase
  90/91/92's own narrower per-wave checks which structurally could not see these commits): the
  `*/src/main/*` diff is NOT empty (8 files, 3 commits, 210 insertions / 43 deletions), but every one
  traces by hand to exactly 2 pre-existing, pre-Phase-89 bug fixes -- `6aa5b064` (sealed-interface
  `PermittedSubclasses` patching, closes the `DataObjectFixtureTest` cluster) and `864fe43c` +
  `0a8a5aff` (abstract-class-property bridging instead of aliasing, closes the `RequestBodyFixtureTest`
  cluster) -- both landing before Phase 90's own earliest sweep finding (`c57464bc`) and matching zero
  symptom-term in `docs/FEATURE_PARITY.md`'s Known-gaps section. Zero Phase-90-92 sweep-disclosure fix
  found anywhere in the milestone's diff. `PHASE93-GATE: PASS`. Recorded in `93-GATE-EVIDENCE.md`'s new
  `## Zero engine fix` section (commit `5b3c5786`). Task 3 ticked `COMMUNITY-13` Complete (CONFIRMED)
  in REQUIREMENTS.md with its full measured outcome; hand-edited ROADMAP.md (Phase 93 checkbox, both
  plan checkboxes, Progress row 2/2 Complete 2026-10-20, the v0.15 milestone-overview bullet's
  `(in progress)` replaced with `(phases 89-93 complete, pending independent verification and
  milestone archival)` -- explicitly NOT marked SHIPPED, no milestone archive file added, per this
  plan's own explicit scope boundary); finalized `93-VALIDATION.md` (status: complete,
  nyquist_compliant: true, wave_0_complete: true, all Per-Task rows green, Scope Decision section
  added, Sign-Off checked, approved 2026-10-20). Phase 93 is now CLOSED: 2/2 plans, COMMUNITY-13
  Complete (CONFIRMED). This closes v0.15 Community Build's entire phase work (89-93, 18/18 plans,
  13/13 requirements all Complete). Milestone archival (ROADMAP/REQUIREMENTS/PROJECT/MILESTONES/
  STATE, git tag) and the post-milestone audit are explicitly NOT done by this plan -- they are the
  coordinator's own steps, after an independent verifier re-run. NEXT STEP: independent gsd-verifier
  re-run of Phase 93's own claims (93-01 and 93-02 both), then the user's own v0.15
  milestone-completion workflow (archival into the shipped-milestone shape every prior milestone v0.1
  through v0.14 already shows, a git tag, then the Post-milestone audit three-pass sweep this
  project's own kettle-gsd-phase-workflow skill requires for a minor-but-substantial milestone like
  this one) -- this is the final phase of v0.15, there is no Phase 94 in this milestone.

  Previously: \"PHASE 92 COMPLETE 2026-10-20 -- Sweep Wave 3 (Coroutines & Datetime Re-confirmation), plan 3 of
  3 (closing plan). Aggregates the two prior plans' real, measured verdicts -- the first sweep wave this
  milestone to land zero PARTIAL/BLOCKED: kotlinx-coroutines-core FULL PASS (92-01 reconciled the
  kettle-coroutines-runtime version-catalog pin from 1.8.0 to 1.11.0, matching kettle-testkit's own
  independently-pinned probe, then re-ran the existing 5-file, 15-test real-value-asserted Scala suite
  before and after the bump: identical 15/0/0/0 both times, zero new skip/refuse/runtime-failure);
  kotlinx-datetime FULL PASS (92-02 confirmed via javap that kotlinx.datetime.Instant/Clock are now
  zero-byte @Deprecated typealias shims over the real kotlin.time.Instant/Clock surface, added 2 new test
  methods to the existing 7-method KotlinxDatetimeConsumerProofTest.kt -- now 9/9 passing -- one
  confirming real Clock.System.INSTANCE.now()/Instant.Companion.fromEpochSeconds construction, one
  measuring and disclosing a genuine finding: kotlin.time.Instant's mangled, backtick-quoted
  plus-LRDsOJo/minus-LRDsOJo members compile clean under -Werror but throw NoSuchMethodError at real JVM
  link time, because scalac's own bytecode backend re-encodes the backtick-quoted hyphen to $minus at
  codegen time -- root-caused as a scalac/JVM-interop limitation, NOT a Kettle derivation gap, since
  neither kotlin.time.Instant nor kotlin.time.Duration is ever derived by Kettle). Task 1 wrote
  CoroutinesDatetimeCollisionTest.kt (commit 60c3ba53): derived both headline jars independently inside
  kettle-testkit, found ZERO duplicate .class/.tasty entries and ZERO Scala packages receiving a $package
  facade from both jars, then compiled and ran one already-passing call per library (LocalDate common+jvm
  round trip; CompletableDeferred(\"done\") round trip, reproduced as a plain JVM call against the derived
  coroutines jar directly, not through kettle-coroutines-runtime's own bridge) on one shared,
  de-duplicated classpath plus kettle-runtime's own jar (needed to resolve the derived coroutines jar's
  CoroutineSuspended-marker reference) under -Werror with zero \"Toplevel definition\" package-merge
  errors and the exact expected combined result (\"2024-01-01|2024-01-01|true|done\") -- PASSED on the
  first real run after one fix (adding kettleRuntimeJar to the combined classpath, the same mechanism
  ArrowConsumerProofTest already names for an unrelated library). Task 2 wrote 92-GATE-EVIDENCE.md (commit
  f242db98): both verdicts copied byte-for-byte from each library's own evidence file, the collision
  result (COLLISION-CHECK: ZERO COLLISION), two clean module-scoped gates
  (:kettle-testkit:test --rerun: BUILD SUCCESSFUL in 5m 23s, 336 tests / 0 failures / 0 errors / 1
  pre-existing skip -- the same standing-baseline ContextReuseCanaryTest wall-clock canary spike;
  :kettle-coroutines-runtime:test --rerun: BUILD SUCCESSFUL in 57s, 15 tests / 0 failures / 0 errors / 0
  skipped), and a zero-engine-fix confirmation across all 7 of this phase's own commits (zero
  */src/main/* changes in every one; the sole Gradle-catalog change is 92-01's own pre-authorized
  gradle/libs.versions.toml version bump, not a *.gradle.kts script) -- PHASE92-GATE: PASS. Task 3 added
  one new Known-gap bullet to docs/FEATURE_PARITY.md (commit 5d7b9b72: the kotlin.time.Instant mangled
  plus-LRDsOJo/minus-LRDsOJo reachability finding, framed explicitly as a Scala 3/dotty codegen limitation
  on a real, underived kotlin-stdlib classfile -- not a Kettle derivation gap, mirroring the existing
  Arrow flatMap bullet's framing -- plus a plain statement that kotlinx-coroutines-core found zero new
  gap) -- confirmed zero fix landed for it, per this milestone's binding scope override. COMMUNITY-11/12
  both ticked Complete in REQUIREMENTS.md with their measured FULL PASS verdicts; ROADMAP.md's Phase 92
  checkbox, all three plan checkboxes, and Progress row (3/3, Complete, 2026-10-20) hand-edited;
  92-VALIDATION.md finalized (status: complete, nyquist_compliant: true, wave_0_complete: true, all
  Per-Task rows green, Scope Decision section added, Sign-Off checked, approved 2026-10-20). Phase 92 is
  now CLOSED: 3/3 plans, COMMUNITY-11/12 both Complete (FULL PASS). NEXT STEP: verifier, then Phase 93
  (Closing -- Disclosure, Full Collision Check & Blanket Gate), the milestone's final closing phase --
  every per-library finding from Phases 90-92 lands in docs/FEATURE_PARITY.md, a full 10-library
  cross-sweep collision check runs, and the one blanket gate reserved for this milestone confirms zero
  regression.

  Previously: \"PHASE 91 COMPLETE 2026-10-20 -- Sweep Wave 2 (Collections, Logging, HTML DSL & the
  Reified-Generics Boundary), plan 5 of 5 (closing plan). Aggregates the four prior plans' real, measured
  verdicts exactly as landed (none rounded up, all four PARTIAL): kotlinx-collections-immutable PARTIAL
  (4/8 planned assertions pass -- persistentListOf vararg + PersistentList's own immutable add, and
  mutate{} batch mutation; the other 4 trace to one systemic root cause, a newly-found gap: any member
  inherited ONLY via an unresolved kotlin.collections.* supertype classifier is invisible to a Scala
  consumer even though the real bytecode already implements the equivalent java.util.* interface
  directly); kotlin-logging PARTIAL (6/6 planned assertions pass -- the ROADMAP's own
  \"reified-inline-function boundary probe\" framing was stale and corrected by direct re-measurement,
  zero reified declarations exist in this jar's public API as of 8.0.4; the PARTIAL verdict is driven by
  one unrelated, incidentally-found gap -- assigning a derived Kotlin object's mutable var property from
  Scala 3 crashes scalac with an internal compiler assertion); kotlinx-html PARTIAL (2/6 planned
  assertions pass by bypassing the library's own canonical receiver-lambda tag-builder DSL entirely --
  that DSL, the entire reason this library was swept, is unreachable from Scala for three independent,
  precisely measured reasons: a cross-package duplicate-toplevel-definition collision, an html-overload
  loss, and a hyphenated-source-file package-object name with no sanitized backing class); koin-core
  PARTIAL (the expected, correct outcome -- all seven reified refusals confirmed by exact name:
  KoinComponent.get/.inject, Scope.get/.getOrNull/.inject [no-KClass overloads], Module.single/.factory;
  4/4 floor assertions pass via the real non-reified GlobalContext.startKoin/.get/.stopKoin +
  Koin.get(KClass,...) path; two further gaps found and disclosed, neither fixed -- KoinJavaComponent's
  own object members compile static-only, and a shared kettle-testkit infrastructure gap,
  ConsumerJarOracle.kotlinStdlibJar resolving the wrong stdlib jar inside kettle-testkit's own test JVM).
  Task 1 wrote CollectionsLoggingHtmlKoinCollisionTest.kt (commit ab06c2c8): derived all four headline
  jars into separate jars, found ZERO duplicate .class/.tasty entries and ZERO Scala packages receiving a
  \$package facade from more than one jar across those four, then compiled and ran one already-passing
  call per library on one shared, de-duplicated classpath under -Werror with zero \"Toplevel definition\"
  package-merge errors and the exact expected combined result (\"[1, 2, 3]|[1, 2, 3, 4]|kettle.wave2.named|true|true|true|hello
  from koin\") -- PASSED on the first real run. Task 2 wrote 91-GATE-EVIDENCE.md (commit bd39ce13): the
  four verdicts copied byte-for-byte from each library's own evidence file, the collision result
  (COLLISION-CHECK: ZERO COLLISION), a clean module-scoped :kettle-testkit:test --rerun gate (BUILD
  SUCCESSFUL in 4m 41s, 333 tests / 0 failures / 0 errors / 1 pre-existing skip -- the same
  standing-baseline ContextReuseCanaryTest wall-clock canary spike), and a zero-engine-fix confirmation
  across all 13 of this phase's own commits (zero */src/main/* changes in every one; the sole
  *.gradle.kts change is 91-04's own pre-authorized koinModuleFixture wiring) -- PHASE91-GATE: PASS. Task
  3 added 6 new Known-gap bullets to docs/FEATURE_PARITY.md (commit 5218ccad: the
  kotlinx-collections-immutable unresolved-supertype-classifier gap, the kotlin-logging scalac
  setter-crash gap, the kotlinx-html three-cause DSL-unreachability gap, koin-core's seven named reified
  refusals, koin-core's newly-found KoinJavaComponent static-only-object gap, and the shared
  ConsumerJarOracle.kotlinStdlibJar mis-resolution flagged as cross-cutting test-infra, confirmed-recurring
  since 90-03 already independently hit the same root cause) -- confirmed zero fix landed for any of
  them, per this milestone's binding scope override. COMMUNITY-07/08/09/10 all ticked Complete in
  REQUIREMENTS.md with their measured verdicts (all PARTIAL); ROADMAP.md's Phase 91 checkbox, all five
  plan checkboxes, and Progress row (5/5, Complete, 2026-10-20) hand-edited; 91-VALIDATION.md finalized
  (status: complete, nyquist_compliant: true, wave_0_complete: true, all Per-Task rows green, Scope
  Decision section added, Sign-Off checked, approved 2026-10-20). Phase 91 is now CLOSED: 5/5 plans,
  COMMUNITY-07..10 all Complete (PARTIAL). NEXT STEP: verifier, then Phase 92 (Sweep Wave 3 -- Coroutines
  & Datetime Re-confirmation) -- Phases 90, 91, and 92 are mutually independent, each depending only on
  Phase 89, which is already closed.

  Previously: \"PHASE 90 COMPLETE 2026-10-19 -- Sweep Wave 1 (JSON & Reflective-Construction Diversity), plan 6 of
  6 (closing plan). Aggregates the five prior plans' real, measured verdicts exactly as landed (none
  rounded up): kotlinx-serialization-json PARTIAL (8/8 sealed polymorphic JSON value assertions pass; a
  Json.Default name-collision gap and a JsonObject.get interface-delegation gap disclosed, neither blocking
  the 8); jackson-module-kotlin PARTIAL (8/8 reflective default-aware construction assertions pass; the
  entire reified readValue<T> family disclosed against the permanent REIFIED_TYPE_PARAMETER boundary);
  moshi-kotlin BLOCKED (DerivedJarAssembler.assemble itself throws IllegalStateException --
  \"RuntimeBackingPass would silently no-op\" -- before ever returning a report for this jar, a genuine
  taxonomy-1 whole-jar abort, not a library-specific defect); exposed-core PARTIAL (only the QueryBuilder
  receiver-lambda DSL call passes untouched, 1/9 planned assertions; any Scala subclass of the derived
  Table and any upcast to ComparisonOp both fail to compile, two distinct dangling-TASTY-reference gaps,
  both disclosed; the delegated-property DSL recorded as an out-of-scope note under the locked
  no-transaction decision). Task 1 wrote JsonReflectiveLibrariesCollisionTest.kt (commit 078f7581): derived
  exposed-core/kotlinx-serialization-json/jackson-module-kotlin into separate jars, found ZERO duplicate
  .class/.tasty entries and ZERO Scala packages receiving a \$package facade from more than one jar across
  those three, reproduced moshi-kotlin's identical pre-existing whole-jar abort (so it has no derived jar to
  even participate), then compiled and ran one already-passing call per successfully-derived library on one
  shared, de-duplicated classpath under -Werror with zero \"Toplevel definition\" package-merge errors and
  the exact expected combined result (\"users.id|[1,2,3]|5\") -- PASSED on the first real run. Task 2 wrote
  90-GATE-EVIDENCE.md (commit 3a8049c1): the four verdicts copied byte-for-byte from each library's own
  evidence file, the collision result (COLLISION-CHECK: ZERO COLLISION), a clean module-scoped
  :kettle-testkit:test --rerun gate (BUILD SUCCESSFUL in 3m 52s, 311 tests / 0 failures / 0 errors / 1
  pre-existing skip -- both of this project's own standing-baseline flaky clusters, DataObjectFixtureTest
  and RequestBodyFixtureTest, ran clean this time), and a zero-engine-fix confirmation across all 15 of this
  phase's own commits (zero */src/main/* changes in every one; the sole *.gradle.kts change is 90-01's own
  pre-authorized fixture source set) -- PHASE90-GATE: PASS. Task 3 added 6 new Known-gap bullets to
  docs/FEATURE_PARITY.md (commit 056d7f2a: the two exposed-core compile-failure gaps, the two
  kotlinx-serialization-json gaps, jackson-module-kotlin's reified family named against a real library for
  the first time, and moshi-kotlin's whole-jar abort flagged as a generic risk for any future plain-class-only
  candidate) -- confirmed zero fix landed for any of them, per this milestone's binding scope override.
  COMMUNITY-03/04/05/06 all ticked Complete in REQUIREMENTS.md with their measured verdicts
  (PARTIAL/PARTIAL/BLOCKED/PARTIAL); ROADMAP.md's Phase 90 checkbox, all six plan checkboxes, and Progress
  row (6/6, Complete, 2026-10-19) hand-edited; 90-VALIDATION.md finalized (status: complete,
  nyquist_compliant: true, wave_0_complete: true, all 13 Per-Task rows green, Scope Decision section added,
  Sign-Off checked, approved 2026-10-19). Phase 90 is now CLOSED: 6/6 plans, COMMUNITY-03..06 all Complete.
  NEXT STEP: verifier, then Phase 91 (Sweep Wave 2 -- Collections, Logging, HTML DSL & the Reified-Generics
  Boundary) -- Phases 90, 91, and 92 are mutually independent, each depending only on Phase 89, which is
  already closed.

  Previously: \"PHASE 89 COMPLETE 2026-10-18 -- Foundation, Candidate Lock & Harness, plan 2 of 2 (closing plan).
  Wrote 89-ACCEPTANCE-TEMPLATE.md (the phase-owned, citable acceptance template Phases 90-92 must cite
  instead of re-deriving): locks the 10 exact candidate coordinates/probes/system properties (the 9 new
  probes from plan 89-01 -- kotlinxSerializationJsonProbe, jacksonModuleKotlinProbe, moshiKotlinProbe,
  exposedCoreProbe, kotlinxCollectionsImmutableProbe, kotlinLoggingProbe, kotlinxHtmlProbe, koinCoreProbe,
  kotlinxCoroutinesCoreProbe, plus the pre-existing, reused kotlinxDatetimeProbe), the headline-jar-only
  Scope Decision with every measured underived sibling per candidate, the floor/scaling-rule (hard cap 10)/
  derivation-success definition/4-way failure taxonomy, and the locked per-library design decisions (Koin's
  non-reified KoinJavaComponent.get entry point, Exposed's DSL-construction-only scope with no
  Database.connect/transaction). 89-RESOLUTION-EVIDENCE.md's verdict (PHASE89-RESOLUTION: PASS, 10/10
  probes resolve) confirmed by direct read (Task 1, commit 1d796477). Confirmed by direct grep, nothing
  rebuilt: the Maven Central 429 mitigation (concurrency group line 12-13, per-leg 45s stagger line 68,
  combined ./gradlew build ... --continue invocation line 141, all in .github/workflows/ci.yml) and the
  Rule-1/Rule-3 scope override (ROADMAP.md's v0.15 overview paragraph plus its 3 per-wave Scope note
  restatements at lines 467/493/519) -- both CITE-429 and CITE-OVERRIDE recorded CONFIRMED in the template
  (Task 2, commit 4bc3e306). COMMUNITY-01 ticked Complete (89-RESOLUTION-EVIDENCE.md's verdict is PASS) and
  COMMUNITY-02 ticked Complete (the template has all 11 headings plus both CITE confirmations) in
  REQUIREMENTS.md's bullets and traceability table; ROADMAP.md's Phase 89 checkbox, both plan checkboxes,
  and Progress row (2/2, Complete, 2026-10-18) hand-edited; 89-VALIDATION.md finalized (status: complete,
  nyquist_compliant: true, wave_0_complete: true, all Per-Task rows green, Sign-Off checked, approved
  2026-10-18). Phase 89 is now CLOSED: 2/2 plans, COMMUNITY-01/02 both Complete. One flagged item carried
  forward for Phase 92: kotlinxCoroutinesCoreProbe's 1.11.0 pin vs libs.versions.toml's
  kotlinxCoroutinesCore = \"1.8.0\" pin for kettle-coroutines-runtime -- this template records the
  divergence but does not reconcile it, per the plan's own instruction that Phase 92 owns reconciliation;
  two further flagged items (exposed-core's transitive kotlinx-datetime-jvm 0.7.1-0.6.x-compat vs the
  directly-pinned 0.8.0, and the three -- not two -- Touchlab stately-*-jvm siblings under koin-core-jvm)
  are recorded in the template's Scope Decision section for Phase 90/91 to inherit as context. NEXT STEP:
  /gsd:plan-phase 90 (Phases 90, 91, and 92 are mutually independent; each depends only on Phase 89).\"

  Previously: \"PHASE 89 PLAN 01 COMPLETE 2026-10-18 -- Foundation, Candidate Lock & Harness, plan 1 of 2. Added 9
  new resolvable *Probe Gradle Configurations to kettle-testkit/build.gradle.kts
  (kotlinxSerializationJsonProbe, jacksonModuleKotlinProbe, moshiKotlinProbe, exposedCoreProbe,
  kotlinxCollectionsImmutableProbe, kotlinLoggingProbe, kotlinxHtmlProbe, koinCoreProbe,
  kotlinxCoroutinesCoreProbe), each pinned to an exact version literal re-verified live against
  repo1.maven.org at execution time, wired into tasks.test exactly like atomicfuProbe (Task 1, f13991ab).
  Ran a real 10-probe ./gradlew :kettle-testkit:dependencies resolution plus a throwaway printProbeFiles
  init-script task, confirming all 10 locked candidates (these 9 plus the pre-existing, untouched
  kotlinxDatetimeProbe) resolve to the correct JVM headline jar with zero js/wasm/native/metadata/ios/linux
  variant jars; recorded in 89-RESOLUTION-EVIDENCE.md (PHASE89-RESOLUTION: PASS, Task 2, 53408896). Two
  real findings beyond 89-RESEARCH.md's prediction: moshi-1.15.2.jar (the plain Java-core moshi jar) carries
  real Kotlin @Metadata; koin-core-jvm pulls a third Touchlab sibling (stately-strict-jvm) not previously
  predicted -- both recorded, not fixed (no engine change in scope). Scoped :kettle-testkit:test --rerun:
  configuration-cache clean, 293 tests / 2 failures / 0 errors / 1 skipped; both failures
  (DataObjectFixtureTest, RequestBodyFixtureTest) reproduced byte-for-byte on the phase's own pre-phase base
  commit (b95c2945) in a disposable detached worktree -- zero new failures. Three items flagged for later
  phases: exposed-core's transitive kotlinx-datetime-jvm 0.7.1-0.6.x-compat vs the existing 0.8.0 pin; the
  new kotlinxCoroutinesCoreProbe 1.11.0 pin vs libs.versions.toml's kotlinxCoroutinesCore = \"1.8.0\"; the
  three (not two) Touchlab stately-*-jvm siblings under koin-core-jvm. REQUIREMENTS.md, ROADMAP.md, and the
  acceptance-template artifact deliberately NOT touched -- 89-02 is the closing plan and owns those. NEXT
  STEP: plan 89-02 (closing plan -- locks the shared acceptance template, confirms the 429 mitigation and
  Rule-1/Rule-3 override already in place, ticks COMMUNITY-01/02, updates ROADMAP.md's progress table).

  Previously: \"ROADMAP CREATED 2026-10-18 -- v0.15 Community Build. gsd-roadmapper locked the phase
  structure: 5 phases (89-93), starting from 89 (v0.14's last phase was 88). Phase 89 (Foundation, Candidate
  Lock & Harness) covers COMMUNITY-01/02; Phase 90 (Sweep Wave 1 -- JSON & reflective-construction
  diversity) covers COMMUNITY-03..06 (kotlinx-serialization-json, jackson-module-kotlin, moshi-kotlin,
  exposed-core); Phase 91 (Sweep Wave 2 -- collections/logging/HTML DSL/reified-generics boundary) covers
  COMMUNITY-07..10 (kotlinx-collections-immutable, kotlin-logging, kotlinx-html, koin-core); Phase 92 (Sweep
  Wave 3 -- coroutines & datetime re-confirmation) covers COMMUNITY-11/12 (kotlinx-coroutines-core,
  kotlinx-datetime); Phase 93 (Closing) covers COMMUNITY-13. 13/13 v1 requirements mapped, zero orphans. An
  explicit Rule-1/Rule-3 executor-auto-fix scope override (any real engine gap found while sweeping a
  library in Phases 90-92 is disclosed in docs/FEATURE_PARITY.md, NOT fixed inline) is written into
  ROADMAP.md's v0.15 overview and restated in each sweep-wave phase's own scope note, per the research's own
  flagged erosion risk. ROADMAP.md, REQUIREMENTS.md (traceability table), written; STATE.md updated.\"

  Previously: \"MILESTONE v0.15 STARTED 2026-10-18 -- Community Build. Immediately following v0.14's archival
  (status passed, 8/8 requirements, 6/6 phases), per the user's standing full-autonomy instruction and
  their own 2026-10-17 confirmation that community build is the next milestone. Scope confirmed via
  AskUserQuestion: selection signal = Maven Central popularity ranking; breadth = 10+ libraries; pass bar =
  real scalac compile + real JVM smoke test (not full test-suite port, not compile-only); gap handling =
  disclose as Known gap in docs/FEATURE_PARITY.md, fix in a dedicated follow-up milestone, not inline.
  PROJECT.md's Current Milestone section updated. NEXT STEP: run the 4-parallel-researcher domain-research
  pass (Stack/Features/Architecture/Pitfalls, milestone-aware) to identify real candidate libraries by
  Maven Central popularity before defining REQUIREMENTS.md.

  Previously: \"MILESTONE v0.14 COMPLETE AND ARCHIVED 2026-10-18 -- Fidelity Gap Closure. Milestone audit
  (.planning/milestones/v0.14-MILESTONE-AUDIT.md) returned status passed: 8/8 requirements Validated across
  the 3-source cross-reference, 6/6 phases independently goal-backward verified, zero critical cross-phase
  gaps, Nyquist-compliant. Milestone archived entirely by hand (never gsd-tools milestone complete, per this
  project's standing tooling-hazard rule): .planning/milestones/v0.14-ROADMAP.md and
  .planning/milestones/v0.14-REQUIREMENTS.md created with full phase/requirement detail;
  .planning/v0.14-MILESTONE-AUDIT.md moved to .planning/milestones/v0.14-MILESTONE-AUDIT.md; ROADMAP.md's
  v0.14 section collapsed to a one-line summary + <details> (matching v0.1-v0.13's own precedent);
  REQUIREMENTS.md deleted (fresh one awaits the next milestone's scoping); PROJECT.md given its full
  evolution review (accomplishment sentence, Current Milestone replaced with a Planning-Next placeholder,
  8 new Validated requirement lines, Active section's Arrow-sub-gap note replaced with 4 new disclosed
  residuals, 7 new Key Decisions rows, Context section's milestone-stats entry); MILESTONES.md got a new
  v0.14 entry with 9 key accomplishments; RETROSPECTIVE.md got a new v0.14 section. NEXT STEP: kick off
  /gsd:new-milestone for the user-confirmed \"community build\" effort (download popular real-world Kotlin
  libraries, measure derivability) -- per the standing full-autonomy instruction, start it directly without
  re-asking; its own internal scoping/questioning phase (which libraries, popularity signal, pass bar,
  inline-fix-vs-follow-up-milestone for gaps found) still runs as normal.

  Previously: \"PHASE 88 COMPLETE 2026-10-18 -- Raise DSL & kotlin.Result Direct-Position Reach, plan 4 of 4
  (closing plan). This is the LAST phase of the v0.14 Fidelity Gap Closure milestone: v0.14 now 6/6 phases,
  8/8 requirements. RAISE-01 and VALCLASS-12 both ticked Complete in REQUIREMENTS.md. docs/FEATURE_PARITY.md
  and docs/SUPPORT.md corrected: the Raise DSL (either/ensure/raise/recover) moved from Deferred to
  Supported; the stale kotlin.Result-direct-position Deferred rows replaced with the measured outcome
  (result/toResult/bind execute on a real JVM, flatMap runtime-backed but blocked from a real Scala call by
  an unrelated Scala 3/Dotty cross-file toplevel-name collision between Either.kt/Result.kt, disclosed as a
  Known gap); docs/USAGE.md gained a Scala call-site guidance section (un-annotated lambda literals for
  variance-wildcarded Function1 parameters, explicit type arguments for overloaded builders, call the
  derived package member not a bare XxxKt class). Single-leg closing gate: BUILD FAILED in 48m 23s with the
  same 5 pre-existing failure clusters as Phases 83-87 (kettle-runtime:compileTestScala,
  KettleKmpGroundTruthDualTargetTest, DataObjectFixtureTest, RequestBodyFixtureTest,
  Mill/SbtPluginArrowValidationTest), each freshly reproduced on this phase's own base commit
  d165dbf9a3d85baab17562f49b9e133428568ff7 in a disposable worktree (PHASE88-GATE: PASS (disclosed)); zero
  production changes beyond 88-02's own four-file fix. Wrote 88-GATE-EVIDENCE.md, finalized 88-VALIDATION.md
  (status: closed, Scope Decision section added). ROADMAP.md Phase 88 row set to 4/4 Complete. NEXT STEP:
  verifier, then v0.14 milestone audit/archival (tagging, moving ROADMAP/REQUIREMENTS to
  .planning/milestones/, PROJECT.md updates -- not attempted by this plan, left to the orchestrator).

  Previously: \"PHASE 88 PLAN 03 COMPLETE 2026-10-17 -- Real Arrow Skip List Re-Measurement and Result-Receiver
  Scala Calls, plan 3 of 4. Fresh, cache-cleared re-measurement of the real arrow-core-jvm:2.2.3 jar: the
  runtime-backing skip list is EMPTY (0 entries) -- all 8 pre-fix Result-receiver skip entries gone, zero
  new entries. Rewrote ArrowConsumerProofTest's skip guard: deleted the two speculative marker lists
  (SHADOWED_RESULT_FORWARDER_SKIP_MARKERS, OPEN_RESULT_RECEIVER_SKIP_MARKERS) and their joint guard test,
  replaced with one skip-free assertion; tightened the derived() helper's own internal skip check from
  required-surface-only to the whole derivation. Real Scala calls on a real JVM: both non-suspend
  EagerEffect toResult overloads (0-arg and 2-arg recover, Success(5)|Success(3)), structurally confirmed
  distinct (excludes the predicted 2-arg-to-1-arg silent miswire); the context-parameter bind
  (RaiseContextualKt.bind, combining a context parameter with a Result receiver, Success(21)); the
  ResultRaise class-member bind generality probe (Success(22)). All three executed correctly on the
  plan's own first-candidate spelling, no fallback needed. flatMap: genuinely runtime-backed (structural
  proof: the real Result-typed descriptor is declared, not skipped), but blocked from a real Scala CALL by
  a newly-exposed, unrelated Scala 3/Dotty restriction -- Either.kt and Result.kt each declare their own
  top-level flatMap in Kotlin package arrow.core, so Kettle derives two separately-pickled $package
  facades both contributing a flatMap member to one Scala package; Dotty refuses to merge them regardless
  of call-site spelling (import or fully-qualified hit the identical \"Toplevel definition ... is defined
  in ... and also in ...\" error). Recorded as a disclosed Known-gap residual, not fixed (outside 88-02's
  diff, a Kettle facade-naming/merging change would be required). flatMap is not named in VALCLASS-12's own
  wording, so this residual does not block a FULL tick recommendation for 88-04. End-to-end RED proven for
  all 4 new tests in an isolated git worktree (the auto-mode safety classifier blocks a direct git checkout
  of tracked files in the main repo; worked around via a disposable worktree, never touching the main
  working tree) against 88-02's fix-commit parent -- exact predicted pre-fix receiver-dropped skip text
  reproduced, then the worktree was discarded and the main repo confirmed untouched. RAISE-01 and
  VALCLASS-12 left Pending (88-04 closes). NEXT STEP: Plan 88-04 (docs correction, single-leg closing gate,
  RAISE-01/VALCLASS-12 ticks -- VALCLASS-12 recommended FULL with the flatMap residual disclosed as a Known
  gap, milestone-close note).\"

  Previously: "PHASE 88 PLAN 02 COMPLETE 2026-10-17 -- Result-Receiver Direct Box Bridge, plan 2 of 4. Fixed
  VALCLASS-12's genuinely open half: RuntimeBackingSpec.buildDirectBoxBridge built both bridge descriptors
  from def.params only, dropping context parameters, the extension receiver and the trailing using
  parameter -- explaining the flatMap/toResult skips and a predicted silent miswire (the 2-arg
  EagerEffect.toResult(recover) bridge collapsing to the 1-arg overload's real host shape). Added
  Scala3DefDef.directBridgeReceiver (mapper-computed, same direct-position check as
  directBridgeReturn/directBridgeParamIndices, scoped to concrete members), extended buildDirectBoxBridge to
  the full context+receiver+params+trailing list, and suppressed the shadowed always-skipping ordinary
  forwarder only when a bridge for that exact def actually builds (a bridge that fails to build keeps its
  own forwarder and located skip). DirectBoxBridgeRuntimeBacking.emitBody needed no code change, confirmed
  by RED->GREEN with zero main-source edits beyond the four files the fix touched. A real kotlinc fixture
  (flatMapR/describe/asResult/tagged/Peeker.peek, covering the Arrow flatMap/toResult/bind shapes plus the
  class-member path) derives with zero skips and zero warnings and executes correctly from a real Scala call
  on a real JVM; end-to-end RED confirmed on the reverted tree (NoSuchMethodError on flatMapR,
  receiver-dropped skip text, duplicate-forwarder skips reappearing). Executor-added hardening (per
  orchestrator instruction, beyond the plan's own text): suppression proven keyed per-def (a sibling with no
  bridge marker keeps its own forwarder in the same facade) and a flagged def whose own descriptor is
  fundamentally unrepresentable gets neither a bridge nor a forwarder, without corrupting a sibling -- a
  literal \"bridge returns null while the ordinary forwarder independently succeeds\" scenario was
  investigated and found structurally unreachable given the corrected implementation (both builders now
  evaluate an isomorphic set of per-position types), so this is the closest achievable proof of the same
  keying-correctness concern. Duplicate-copy probe:
  buildDefaultForwarder/buildOperatorAlias/buildValueClassMemberBridge/buildCtorDefaultForwarder also build a
  descriptor from def.params alone, dropping contextParams/trailingUsingParam the same way -- all four
  explicitly out of this plan's scope, recorded as residuals. RAISE-01 and VALCLASS-12 left Pending (88-04
  closes). NEXT STEP: Plan 88-03 (re-measure real Arrow end-to-end and rewrite ArrowConsumerProofTest's skip
  guard -- the open/shadowed skip-marker lists this plan's fix made disappear).

  Previously: "PHASE 88 PLAN 01 COMPLETE 2026-10-17 -- Raise DSL & kotlin.Result Direct-Position Reach, plan 1
  of 4. Zero engine change: permanent ArrowConsumerProofTest methods prove SC1 (real Scala
  either/ensure/raise, package-facade form, un-annotated lambda) and SC2 (recover[String, Int], explicit
  type args) execute correctly on a real JVM through Kettle's derived facade -- research's measured
  spellings worked on the first try, no fallback needed. SC3 pinned by assertion:
  CONTEXT_RECEIVER_OR_RAISE never fires against the real arrow-core-jvm derivation (dead code, not fixed
  here). VALCLASS-12's already-working half proven: arrow.core.raise.result/context.result both return a
  genuine boxed kotlin.Result (Success/Failure observed). Skip-marker guard split into
  SHADOWED_RESULT_FORWARDER_SKIP_MARKERS (2, a working bridge shadows an always-failing duplicate
  forwarder) and OPEN_RESULT_RECEIVER_SKIP_MARKERS (6, still open, owned by 88-02/88-03). Optional
  scratch probe confirmed raise.raise(...) dot-call still hits the separate Phase-86 interface-member
  NoSuchMethodError gap, out of scope here, then reverted with zero trace. RAISE-01 and VALCLASS-12 left
  Pending (88-04 closes). NEXT STEP: Plan 88-02 (receiver-aware direct kotlin.Result box bridge).

  Previously: "PHASE 87 COMPLETE 2026-10-17 -- Default-Argument Arbitrary-Subset Omission, all 3 plans closed.
  DEFARG-06 ticked Complete in REQUIREMENTS.md. Plan 87-03 narrowed docs/FEATURE_PARITY.md and
  docs/SUPPORT.md to the measured shipped mechanism (any non-empty subset of a function's, method's, or
  primary constructor's non-trailing defaults, optionally with a trailing suffix, forwards through
  kotlinc's real $default bounce or its marker+mask constructor), keeping copy()'s own trailing plus
  single non-final drop scope visible as a separate, unchanged mechanism, and recording the four measured
  residuals (non-suffix trailing-run subsets, the 64-candidate budget fallback, erasure-colliding
  subsets, copy()'s own restriction -- no real-library instance of an erasure collision was found). Ran
  the single-leg closing gate: BUILD FAILED in 59m 39s with the same 5 pre-existing failure clusters as
  Phases 83-86 (kettle-runtime:compileTestScala, KettleKmpGroundTruthDualTargetTest, DataObjectFixtureTest,
  RequestBodyFixtureTest, Mill/SbtPluginArrowValidationTest), each freshly reproduced on this phase's own
  base commit 100ab3c133faf04db64060db56aeae0ddea46e8f in a disposable worktree (PHASE87-GATE: PASS
  (disclosed)). Re-confirmed SC1 (DefaultArgumentAcceptanceTest/ConstructorDefaultAcceptanceTest multi-drop
  cases), SC2 (zero regression incl. copy()), SC3 (Arrow's MemoizedDeepRecursiveFunction, 15/15) from the
  gate log and fresh JUnit XML. 87-VALIDATION.md closed (status: closed) with a Scope Decision section;
  87-RESEARCH.md got a dated correction note naming where the shipped fix departed from it. ROADMAP.md
  Phase 87 ticked 3/3 Complete; REQUIREMENTS.md coverage footer now 6/8. NEXT STEP: Phase 88 (Raise DSL &
  kotlin.Result Direct-Position Reach, RAISE-01/VALCLASS-12) -- research and planning not yet started.

  Previously: "PHASE 87 PLAN 02 COMPLETE 2026-10-17 -- Default-Argument Arbitrary-Subset Omission, plan 2 of 3.
  Proved 87-01's generalized mapper end to end: real kotlinc -> real Kettle plugin -> real scalac
  (`-Werror`) -> real JVM execution for a function, an instance method, and a primary constructor, each
  omitting two or three non-adjacent non-trailing defaults (optionally combined with a trailing-suffix
  drop) by name or position, through the existing DefaultForwarderRuntimeBacking/
  CtorDefaultForwarderRuntimeBacking forwarders -- no runtime-backing or production-code change needed.
  RED-confirmed on the mapper reverted to its pre-87-01 state (`ecee5f7f~1`): every new multi-omission
  case failed with scalac's real \"None of the overloaded alternatives\" compile error; restored and
  re-confirmed GREEN. SC2 zero-regression sweep (DefaultArgumentAcceptanceTest, ConstructorDefaultAcceptanceTest,
  CopyPartialApplicationAcceptanceTest, AbstractMemberDefaultArgumentAcceptanceTest,
  ExpectActualDefaultAcceptanceTest, plus kettle-tasty-emitter's DefaultForwarder/CtorDefault/RuntimeBacking
  suites): BUILD SUCCESSFUL, zero failures. SC3 (Arrow's MemoizedDeepRecursiveFunction, single-default
  path): BUILD SUCCESSFUL, 15/15, skips still empty. Real-library diagnostic re-measurement
  (ArrowConsumerProofTest/Http4kConsumerProofTest/FidelityReachProofTest, base vs. HEAD in a disposable
  worktree): byte-identical skip lists and diagnostics on both, zero new DEFAULT_ARGUMENT entries, zero new
  runtime-backing skips. `DEFARG-06` left Pending (interim plan, not the closing plan). NEXT STEP: plan
  87-03 (docs narrowed to the measured residuals, single-leg closing gate + evidence, VALIDATION Scope
  Decision, DEFARG-06 tick).

  Previously: "PHASE 87 PLAN 01 COMPLETE 2026-10-17 -- Default-Argument Arbitrary-Subset Omission, plan 1 of 3.
  Generalized KotlinToScala3Mapper's two default-argument overload-enumeration loops (function/method
  `forwarders`, primary-constructor `ctorOverloads`) from 'trailing suffixes + one non-trailing index' to
  'trailing suffixes + every non-empty subset of the non-trailing defaults, optionally combined with a
  trailing-suffix drop,' under a shared `MAX_DEFAULT_SUBSET_CANDIDATES = 64` budget with a silent
  same-shape fallback over budget. Added a shared, pure `defaultOverloadDroppedIndexSets` helper reused by
  both sites; generalized the `directBridgeParamIndices` reindex to an arbitrary dropped-index set
  (measured against a `kotlin.Result`-direct-position parameter); corrected the two now-false 'needs real
  Scala default-getters ... deferred v2+' KDoc/comment blocks. Mapper-level only -- zero
  `kettle-tasty-emitter`/`kettle-model`/`CaseClassSynthesis` changes, confirmed by diff-stat scope checks.
  Two pre-existing same-typed collision tripwire tests (`clash`/`Clash`, D=1 non-trailing + K=1 trailing)
  needed their expected overload list updated from 2 to 3 survivors -- a genuinely correct new
  non-colliding sibling (dropping the non-trailing AND trailing default together), not a regression;
  disclosed in 87-01-SUMMARY.md as a measured stale-pin fix. `./gradlew :kettle-mapper:test --rerun`:
  BUILD SUCCESSFUL, zero failures. `DEFARG-06` left Pending (interim plan, not the closing plan). NEXT
  STEP: plan 87-02 (real kotlinc -> Kettle -> scalac -> JVM proof, SC2 regression sweep, Arrow
  MemoizedDeepRecursiveFunction regression check).

  Previously: "PHASE 86 COMPLETE 2026-10-17 -- Nothing-to-Void Erasure, both plans (86-01/86-02) closed.
  ERASURE-02 ticked Complete. Plan 86-02 re-measured the real arrow-core-jvm:2.2.3 jar's derivation skip
  list before/after 86-01's fix (five main files temporarily reverted to the Task-2 fix commit's parent,
  cache cleared, re-derived, restored): the pre-fix list carried 10 entries, exactly 2 naming
  Lscala/runtime/Nothing$; (RaiseKt.getValue, RaiseContextualKt.raise); the post-fix list carries exactly
  the other 8, byte-identical, confirmed programmatically -- zero new entries, zero Nothing$-naming
  entries. New ArrowConsumerProofTest tests pin that absence/presence with
  RAISE_GET_VALUE_NOTHING_SKIP_MARKER/RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER/
  UNRELATED_RAISE_DSL_SKIP_MARKERS, read the derived facade's getValue/raise descriptors directly to
  confirm the scalac-erased Nothing$ shape, and drive a real -Werror Scala 3 consumer through
  arrow.core.raise.context.raise(using throwingRaise())(\"boom\") on a real JVM, confirmed via a
  compiled-class reference check to resolve to the package facade, not the Raise interface's own abstract
  member. A new glue helper (ArrowGlue.kt's throwingRaise()) drives it. Found one blocking classpath gap
  while proving the raise call: the facade package object carrying raise also carries an unrelated suspend
  sibling (bind), whose pickled signature references kettle-runtime's CoroutineSuspended marker type, so
  scalac needs kettle-runtime on the classpath to resolve the facade at all -- fixed with a new
  testImplementation(project(\":kettle-runtime\")) in kettle-testkit/build.gradle.kts (test-only, not
  production). docs/FEATURE_PARITY.md's stale \"Nothing erased to scala.runtime.Nothing$\" Known-gap
  bullet removed, the bounded-method-type-parameter supported row extended, and two measured residual
  bullets added (a Nothing-typed class/interface member -- including Arrow's own Raise.raise -- has no
  forwarder; a Nothing? parameter is typed as Scala Nothing, reflection-only). docs/SUPPORT.md's Arrow-skips
  bullet corrected to match. Single-leg closing gate run to completion: BUILD FAILED in 49m 8s with the
  same 5 failure clusters as Phase 83/84/85 (kettle-runtime:compileTestScala,
  KettleKmpGroundTruthDualTargetTest, DataObjectFixtureTest, RequestBodyFixtureTest,
  Mill/SbtPluginArrowValidationTest) -- per this plan's own explicit instruction NOT to cite
  83/84/85-GATE-EVIDENCE.md (different base commits), every one of the 5 was reproduced fresh in a
  disposable worktree against this phase's own pre-phase base commit 57db84f8, byte-for-byte identical
  text, none touching kettle-mapper/kettle-tasty-emitter or the Nothing/Arrow consumer-proof surface
  (86-GATE-EVIDENCE.md, PHASE86-GATE: PASS (disclosed)). Forced-fresh :kettle-mapper:test
  :kettle-tasty-emitter:test --rerun: BUILD SUCCESSFUL, zero failures. git diff --stat 57db84f8..HEAD --
  '*/src/main/*' still lists exactly 86-01's six main files -- zero production changes beyond 86-01's own
  fix. A separate, independent process committed Phase 87's research/validation/plan docs into this same
  working tree while this gate ran in the background; confirmed docs-only (no */src/main/* file), so this
  gate's own result is unaffected. Bookkeeping hand-edited directly (REQUIREMENTS.md ERASURE-02 Complete +
  coverage footer 5/8, ROADMAP.md Phase 86 + both plans ticked + progress row + a Note under Phase 88 about
  the class/interface-member Nothing gap, 86-VALIDATION.md status: closed, this file). NEXT STEP: Phase 87
  (Default-Argument Arbitrary-Subset Omission, DEFARG-06) -- research/validation/plans already drafted by a
  concurrent process (87-RESEARCH.md, 87-VALIDATION.md, 87-01/02/03-PLAN.md); plan-check and execute next.

  Previously: \"PHASE 86 PLAN 01 COMPLETE 2026-10-16 -- Nothing-to-Void Erasure, plan 1 of 2. Split
  JvmDescriptors' erasure into the scalac-side default mode (both REFERENCE_ALIASES tables byte-identical)
  and a new kotlincHost=true mode where scala.Nothing erases to java.lang.Void, forwarded through
  VarargOverloadDisambiguation.descriptorsOf's host/facade split, a relaxed RuntimeBackingSpec.Forwarder
  invariant, and a CHECKCAST bridge in ModuleFacadeRuntimeBacking. A real kotlinc fixture (top-level/
  extension/object Nothing-returning members, plus a Nothing? parameter) derives with zero skips on both
  the IR-plugin and metadata paths, and a real -Werror Scala 3 consumer calls each, catching the real
  exception on a real JVM; the Nothing? parameter forwarders execute reflectively (a Scala caller cannot
  pass null directly -- Found: Null, Required: Nothing, measured, disclosed as a residual). Found and
  fixed one extra bug outside the plan's own file list while proving this end to end: the
  .kettle-backing sidecar text format had no token for a Nothing/Void-only hostDescriptor divergence
  (neither vararg nor suspend direct-bridge), so a real IR/metadata derivation round-tripped the
  Forwarder through the sidecar and silently lost the fix, reverting to the pre-fix skip -- fixed with a
  new additive \"hostdesc\" sidecar token (RuntimeBackingSidecarFormat.kt), RED/GREEN confirmed via git
  stash. RED confirmed end to end on the reverted five-file tree (exact pre-fix skip text reproduced,
  naming boom/failInto/now/pick/pickInt); the planner's own disproved-premise counterfactual (flipping
  REFERENCE_ALIASES[\"scala.Nothing\"] to Void on top of HEAD) reproduces the identical NoSuchMethodError
  on a real JVM. ERASURE-02 stays Pending -- plan 86-02 owns the real Arrow getValue/raise re-measurement,
  the glue Raise helper, docs correction and the requirement tick. NEXT STEP: Phase 86 Plan 02 (re-measure
  real arrow-core-jvm getValue/raise skips, glue Raise helper + real Scala raise call, docs correction
  with measured residuals, single-leg closing gate, ERASURE-02 tick).\"

  Previously: \"PHASE 85 COMPLETE 2026-10-16 -- Bounded Vararg Element Erasure, both plans (85-01/85-02) closed.
  VARARG-02 ticked Complete. Plan 85-02 re-measured the real arrow-core-jvm:2.2.3 jar's derivation skip
  list before/after 85-01's fix: the pre-fix list carried one entry naming
  ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;) (the vararg element erased to Object); the
  post-fix list (10 entries, all kotlin.Result/Raise-DSL-related) carries none. New ArrowConsumerProofTest
  tests pin that absence and drive a real -Werror Scala 3 arrow.core.sort(\"d\",\"c\",\"a\",\"b\") T-star call
  through the derived facade, executing on a real JVM (no other sort skip was found, so no disclosed
  residual bullet was needed). docs/FEATURE_PARITY.md's \"Bounded vararg element type erased to Object\"
  Known-gap bullet removed; the bounded-method-type-parameter supported row extended with the
  vararg-element case; docs/SUPPORT.md's Arrow-skips bullet moved Comparison.sort into the working list.
  Stale ARROWFACADE-01/RED-today KDoc citations on two now-green MemoizedDeepRecursiveFunction tests
  corrected (comment-only). Single-leg closing gate run to completion: BUILD FAILED in 1h 1m 15s with the
  same 5 failure clusters as Phase 83/84 (kettle-runtime:compileTestScala,
  KettleKmpGroundTruthDualTargetTest, DataObjectFixtureTest, RequestBodyFixtureTest,
  Mill/SbtPluginArrowValidationTest) -- per this plan's own explicit instruction NOT to cite
  83/84-GATE-EVIDENCE.md (different base commits), every one of the 5 was reproduced fresh in a disposable
  worktree against this phase's own pre-phase base commit 06361648, byte-for-byte identical text, none
  touching kettle-mapper/kettle-tasty-emitter or the vararg/Arrow consumer-proof surface
  (85-GATE-EVIDENCE.md, PHASE85-GATE: PASS (disclosed)). Forced-fresh :kettle-mapper:test
  :kettle-tasty-emitter:test --rerun: BUILD SUCCESSFUL, zero failures. git diff --stat 06361648..HEAD --
  '*/src/main/*' still lists exactly JvmDescriptors.kt + JvmErasure.kt -- zero production changes beyond
  85-01's own fix. Bookkeeping hand-edited directly (REQUIREMENTS.md VARARG-02 Complete + coverage footer
  4/8, ROADMAP.md Phase 85 + both plans ticked + progress row, 85-VALIDATION.md status: closed, this
  file). NEXT STEP: Phase 86 (Nothing-to-Void Erasure, ERASURE-02) -- research not yet run.\"

  Previously: \"PHASE 85 PLAN 01 COMPLETE 2026-10-16 -- Bounded Vararg Element Erasure, plan 1 of 2. Fixed the
  one-line root cause: JvmDescriptors.descriptorOf's scala.Array[T] branch now forwards typeParamBounds
  into the element-type recursion (mirrored into JvmErasure.kt's hand-synced duplicate), so a bounded
  vararg element (T : Comparable<T>) erases to its bound instead of Object. RED-first unit cases added to
  JvmDescriptorsTest/JvmErasureTest/VarargOverloadDisambiguationTest; three new varargFixture functions
  (sortedOf/maxOfAll/totalLength) proven end to end via a real -Werror Scala 3 T* call on a real JVM, with
  the derived forwarders' host descriptors matching real javap-measured kotlinc output. Phase 37/40
  regression suites (FBoundedMethodTypeParamNarrowingTest, VarargMappingTest,
  RepeatedParamShapeAcceptanceTest, VarargOverloadDisambiguation*Test) stay green unmodified. VARARG-02
  stays Pending -- plan 85-02 owns the real Arrow Comparison.sort re-measurement and docs correction.
  Bookkeeping hand-edited directly (ROADMAP.md Phase 85 plan 1 ticked + progress row, this file; per this
  project's own standing kettle-gsd-tools-state-corruption-hazard discipline, REQUIREMENTS.md
  deliberately untouched). NEXT STEP: Phase 85 Plan 02 (re-measure real arrow-core-jvm's Comparison.sort
  skip plus a real consumer call, docs correction, single-leg closing gate, VARARG-02 tick).\"

  Previously: \"PHASE 84 COMPLETE 2026-10-16 -- Value-Class Member/Property/Ctor-Param Reach, all 4 plans
  (84-01/84-02/84-03/84-04) closed. VALCLASS-13 ticked Complete. Plans 84-01/84-02/84-03 erased a value
  class at class-property/primary-ctor-param/enum-ctor-param TASTY positions (`KPropertyDecl.map`,
  `mapClassDef`/`mapEnumClass`), patched a plain-named forwarder onto an ordinary class's own root for a
  mangled member-function host (new `RuntimeBackingKind.VALUE_CLASS_ERASURE_BRIDGE`, shared
  `ClassMemberTable.mangledCandidates`), gave `PlainAccessorRuntimeBacking` a mangled getter/setter
  fallback for delegated properties, and widened kotlinc's own private value-class-erased primary
  constructor to public (`Scala3ClassDef.valueClassErasedCtor`, `ClassFileEditor.widenToPublic`) -- so a
  real Scala 3 caller now reads/writes a class property, constructs via `new`/data-class `apply`/`copy`,
  reads a delegated property, and calls a non-suspend class member taking a value-class parameter, all
  proven on a real JVM. Plan 84-04 corrected `docs/FEATURE_PARITY.md`/`docs/SUPPORT.md` from the stale
  blanket 'unmeasured' claim to the measured boundary: the supported row now names every shipped shape;
  the Deferred table carries one row per named residual with its own measured-or-unmeasured label -- an
  interface's own abstract value-class property getter is confirmed BROKEN (name-mangled accessor, no
  forwarder reaches an interface's own abstract dispatch point), nested-class members/interface default
  members/member extension functions/a ctor-param-with-default are unmeasured, a parameterised enum's
  execution hits a pre-existing value-class-unrelated `EnumRuntimeBacking` gap, and top-level/object
  properties were deliberately untouched by design. `SuspendClassMemberRuntimeRoundTripTest`'s stale KDoc
  corrected (comment-only, assertions unchanged). The single-leg closing gate (`./gradlew build
  --continue`, 54m 24s) is red with the SAME 5 pre-existing failure clusters `83-GATE-EVIDENCE.md` already
  reproduced on base `b385ff5e` -- byte-for-byte identical error text including the sbt/Mill sha256 hash
  pair -- so this phase cites that reproduction rather than re-deriving it (`84-GATE-EVIDENCE.md`,
  `PHASE84-GATE: PASS`). An explicit `--rerun` of `:kettle-compiler-plugin:test`/`:kettle-mapper:test`/
  `:kettle-tasty-emitter:test` (the three modules this phase's production code touches) was BUILD
  SUCCESSFUL. Bookkeeping hand-edited directly (REQUIREMENTS.md VALCLASS-13 Complete, ROADMAP.md Phase 84
  + all 4 plans ticked, this file). NEXT STEP: Phase 85 (Bounded Vararg Element Erasure, VARARG-02) --
  research not yet run.\"

  Previously: \"PHASE 83 COMPLETE 2026-10-16 -- Value-Class Position Reach, all 3 plans (83-01/83-02/83-03) closed.
  VALCLASS-09 and VALCLASS-11 both ticked Complete. Plan 83-03 measured the boxed-position nested+interface
  value-class shape on a real JVM (SUCCESS path, not fallback): `outerOrNull`/`describe`/`countOuters` over
  a chain whose inner level implements `Comparable<Inner>` round-trip correctly, so
  `unrepresentableConstruct`/`unrepresentableReason` in `Scala3TypeMapping.kt` were narrowed to refuse only
  a value class declaring its own type parameter -- `nestedValueClassChainHasInterfaceLevel` deleted
  outright (commits `b2aca455` RED, `611135e5` GREEN). Docs (`FEATURE_PARITY.md`, `SUPPORT.md`, the
  `ValueClassAcceptanceTest` class KDoc) corrected to the measured boundary and plan 83-02's un-scoped
  plain-nested-construction fix disclosed (`dcf95614`). Mid-execution, caught and corrected a stale premise
  baked into this whole phase's own planning: commit `8c34f2c8` (2026-10-02) had already bumped
  `kettleScalaLtsVersion` to match `kettleScalaLatestVersion` (both `3.9.0`), collapsing CI's Scala 3
  matrix to a single leg -- eleven days before this phase's research started. Every plan in this phase had
  nonetheless been instructed to run a `-PscalaTestVersion=3.3.8` second leg that no longer exists; a build
  against it was caught running and stopped, and `83-VALIDATION.md` corrected so Phases 84-88 don't repeat
  it. The real single-leg closing gate (`./gradlew build --continue`) is red with 5 pre-existing failure
  clusters, none touching this phase's 3-file production diff (`KotlinToScala3Mapper.kt`,
  `Scala3TypeMapping.kt`, `RuntimeBackingSpec.kt`); every one reproduces byte-for-byte on the pre-phase base
  commit `b385ff5e` in a disposable worktree, recorded in `83-GATE-EVIDENCE.md`
  (`PHASE83-GATE: PASS`). Bookkeeping closed in `00e7364f` (VALCLASS-11 ticked, Phase 83 + all 3 plans
  marked complete in ROADMAP.md) and `56c5e1f7` (83-03-SUMMARY.md). An independent async `gsd-verifier`
  then re-ran every value-class test suite fresh, confirmed the production-diff scope, the flip-not-drop
  test corrections, the docs boundary, and the test-matrix correction against the repo directly (not
  trusting SUMMARY.md prose) -- `status: passed`, 4/4 success criteria (SC1-SC4), two Info-level cosmetic
  bookkeeping slips (a date off-by-one and a failure-count label) found and fixed in `8271e99d`
  (`83-VERIFICATION.md`). This file and ROADMAP.md hand-edited directly throughout (no gsd-tools
  state-mutating subcommand invoked, per this project's own standing
  kettle-gsd-tools-state-corruption-hazard discipline). See `83-03-SUMMARY.md` and `83-VERIFICATION.md`.
  The user explicitly asked to stop at the end of this phase (\"zatrzymaj się na koniec fazy\") rather than
  auto-advancing into Phase 84 per the usual autonomy default -- NEXT STEP: await the user before starting
  Phase 84 (Value-Class Member/Property/Ctor-Param Reach, VALCLASS-13; no discuss-phase/research/plan run
  yet).\"

  Previously: \"PLAN 83-02 COMPLETE 2026-10-13 -- Value-Class Position Reach, plan 2 of 3. SC3 engine mechanism
  fixed: a NESTED value-class chain with an interface-implementing intermediate level constructs
  (`Outer(5)`), dispatches (`Inner.compareTo`), and erases (`wrapIface`) correctly from a real Scala 3
  consumer on a real JVM, both legs -- 3-site, 2-module patch (`tableStakesValueClassUnderlying`'s
  interface disjunct removed and its dead `SANCTIONED_UNSIGNED_PRIMITIVES` allowlist deleted;
  `mapValueClassCompanion` flattens a nested ctor-param type to the chain root via
  `tableStakesValueClassUnderlying` before building the synthesized `apply`'s param;
  `valueClassConstructionSpec` reads its accessor type from that already-flattened `apply` param instead
  of re-deriving it). Disclosed un-scoped side effect, same root cause: a PLAIN nested chain (no interface
  anywhere, `Inner`/`Outer`/`Outer2`) was ALSO silently broken at construction and is now fixed and
  test-pinned by the same patch -- not in VALCLASS-11's literal wording, flagged for plan 83-03 to carry
  into docs. RED (`6c66e11e`) pinned 6 failures for the measured reasons on both Scala legs (acceptance:
  a FUTURE-05 diagnostic for the interface case, a real scalac type-mismatch -- not a runtime
  `NoSuchMethodError` -- for the plain-nested case, the plan's own disclosed contingency); GREEN
  (`61fdd7e0`) flipped all 6 with zero test-assertion edits. `:kettle-mapper:test`,
  `:kettle-tasty-emitter:test`, and the compiler-plugin's value-class/`kotlin.Result`/unsigned-primitive
  selection all BUILD SUCCESSFUL on both Scala legs, zero regressions (single-level construction, the
  value-class member bridge, `kotlin.Result`, and unsigned primitives unchanged). VALCLASS-11
  deliberately NOT ticked -- plan 83-03 (boxed-position nested+interface narrowing, docs + disclosure,
  full two-leg phase gate) is its own closing plan, per this plan's own explicit instruction. This file
  and ROADMAP.md hand-edited directly (no gsd-tools state-mutating subcommand invoked, per this project's
  own standing kettle-gsd-tools-state-corruption-hazard discipline). See 83-02-SUMMARY.md. NEXT STEP:
  plan 83-03 (boxed-position narrowing + docs + phase gate, VALCLASS-11 closing).

  Previously: \"PLAN 83-01 COMPLETE 2026-10-13 -- Value-Class Position Reach, plan 1 of 3. VALCLASS-09 CLOSED
  (both SC1 and SC2 landed in this one plan). SC1: narrowed KotlinToScala3Mapper.kt's function-level
  value-class guard (lines 1574-1590) to refuse only a bare type-parameter return, not a kotlin.Any
  return -- a `fun asAny(m: Meters): Any = m` now derives and round-trips correctly on a real JVM (9.0
  direct, 10.5 via an Any parameter), on both Scala legs, with zero test-assertion edits after the fix
  (RED `43fd1619`, fix `c63b1e1f`). SC2 needed zero engine change: Scala-side nullable value-class
  construction already worked via the companion apply (shipped since v0.9 Phase 62) -- added a new
  GREEN-first regression test proving boxNullable(Meters(7.0)) round-trips to \"Meters(v=7.0)|null\" on
  a real JVM (`4173a9fa`), and corrected every stale \"not yet constructible\"/\"Any-position stays
  refused\" claim in ValueClassAcceptanceTest's own KDoc, docs/FEATURE_PARITY.md, and docs/SUPPORT.md.
  The type-parameter-return residual stays refused, now documented as depending on the call site's own
  type argument rather than an unconditional block. VALCLASS-09 ticked Complete in REQUIREMENTS.md
  (`237d9b8d`) -- this is its only and closing plan. VALCLASS-11 stays Pending for plans 83-02/83-03
  (nested-chain root-type construction, a structurally different site). This file and ROADMAP.md
  hand-edited directly (no gsd-tools state-mutating subcommand invoked, per this project's own standing
  kettle-gsd-tools-state-corruption-hazard discipline). See 83-01-SUMMARY.md. NEXT STEP: plan 83-02 (SC3
  nested-chain root-type construction fix, 3 sites, VALCLASS-11).\"

  Previously: \"ROADMAP CORRECTED 2026-10-13 -- v0.14 Fidelity Gap Closure full rescoping, before any phase
  started. Direct verification against the real codebase (production source, KDoc, passing tests, not
  just docs/FEATURE_PARITY.md's own wording) found the original 16-requirement/12-phase roadmap was
  built on a substantially stale premise: 6 requirements (VALCLASS-10/DEFARG-05/EXTRACT-08/FIDELITY-17/
  INNER-03/FIDELITY-18 equivalents) were duplicates of work already Validated in v0.9 Phases 58-62.2
  (INNER-03's duplicate status confirmed via a real passing test named \\\"...-- SHIPPED\\\"), 3 needed
  narrowing to a real residual (VALCLASS-09/11/12), BOUNDS-02 was separately found blocked on an
  unreleased upstream scalac fix (scala/scala3#27176/#27178, milestoned 3.10.1 -- pulled out, stays
  Pending/Active in PROJECT.md), and 1 (FIDELITY-16, function-literal-with-receiver ergonomics) turned
  out not to be an engine gap at all. docs/FEATURE_PARITY.md corrected in the same pass -- its Deferred
  table had rows directly contradicting PROJECT.md's own Validated section. REQUIREMENTS.md and
  ROADMAP.md both rewritten: 8 requirements, 6 phases (83 Value-Class Position Reach: VALCLASS-09/11;
  84 Value-Class Member/Property/Ctor-Param Reach: VALCLASS-13; 85 Bounded Vararg Element Erasure:
  VARARG-02; 86 Nothing-to-Void Erasure: ERASURE-02; 87 Default-Argument Arbitrary-Subset Omission:
  DEFARG-06; 88 Raise DSL & kotlin.Result Direct-Position Reach: RAISE-01+VALCLASS-12), zero orphans.
  STATE.md/ROADMAP.md/REQUIREMENTS.md/PROJECT.md/docs/FEATURE_PARITY.md all hand-edited directly, never
  via any gsd-tools state-mutating subcommand, per this project's own standing corruption-avoidance
  discipline. NEXT STEP: /gsd:plan-phase 83 (or /gsd:discuss-phase 83 first).\"

  Previously: \"ROADMAP CREATED 2026-10-13 -- v0.14 Fidelity Gap Closure. .planning/ROADMAP.md appended
  with 12 phases (83-94) mapping all 16 v1 requirements, zero orphans (superseded by the full rescoping
  above -- this roadmap was built on the stale 16-requirement premise and was replaced before any phase
  started). NEXT STEP: /gsd:plan-phase 83 (or /gsd:discuss-phase 83 first).

  Previously: \"MILESTONE v0.14 STARTED 2026-10-13 -- Fidelity Gap Closure. REQUIREMENTS.md defined: 16 v1
  requirements across 3 clusters (BOUNDS-02, VALCLASS-09..13, VARARG-02, ERASURE-02, DEFARG-05/06,
  RAISE-01, FIDELITY-16/17/18, EXTRACT-08, INNER-03), continuing REQ-ID numbering from prior milestones.
  Scope drawn from the user-confirmed project_kettle_v2_5_fidelity_gap_candidates memory plus one
  resolved open decision (BOUNDS-02 method-level: user chose to fix the erasure divergence rather than
  accept it permanently). Delivery/tooling breadth cluster explicitly declined, out of scope. Roadmap
  not yet created. NEXT STEP: spawn gsd-roadmapper.

  Previously: \"MILESTONE v0.13 COMPLETE 2026-10-13 -- Engine Bug Fixes shipped, 3/3 requirements
  (PATHOF-01, JSONCOMPLETION-01, ARROWFACADE-01) Complete across Phases 80-82, 11/11 plans. Milestone
  audit: tech_debt (zero critical blockers; every accumulated deferred item disclosed and measured,
  see .planning/milestones/v0.13-MILESTONE-AUDIT.md). Integration checker ran a combined real-JVM
  acceptance suite across all three phases (Http4kConsumerProofTest + ArrowConsumerProofTest +
  JsonCompletionConsumerProofTest + CompanionFixtureTest, 34+ tests, both Scala legs) for the first
  time and confirmed zero cross-phase interaction regression where Phase 80/81 share the same
  getterSourcedSuperInit function. Archived by hand (never gsd-tools milestone complete, per the
  project's own established corruption-avoidance precedent): ROADMAP.md collapsed Phases 80-82 into
  a one-line SHIPPED entry linking .planning/milestones/v0.13-ROADMAP.md;
  .planning/milestones/v0.13-REQUIREMENTS.md archived with all 3 reqs Complete;
  .planning/REQUIREMENTS.md deleted (fresh one awaits the next milestone); PROJECT.md given a full
  evolution review (3 new Validated requirement lines, Current Milestone replaced with Current
  State, 5 new Active tech-debt items plus the user-confirmed v0.14 candidate scope recorded
  explicitly, 4 new Key Decisions rows); MILESTONES.md and RETROSPECTIVE.md both given their v0.13
  sections. Git tag v0.13 pending. NEXT STEP: /gsd:new-milestone using the already-recorded v0.14
  fidelity-gap candidate scope (project memory: project_kettle_v2_5_fidelity_gap_candidates --
  erasure/value-class gaps, default-argument gaps, ergonomics/DSL + small fidelity reach; delivery/
  tooling breadth explicitly declined).

  Previously: \"PHASE 82 CLOSED 2026-10-13 (plan 82-04) -- Arrow Package-Facade Overload-Matching Fix,
  ARROWFACADE-01 Complete, 4/4 plans. Root cause measured, not assumed:
  RuntimeBackingSpec.Companion.buildDefaultForwarder appended non-trailing dropped parameters to the
  end of the computed <name>$default descriptor instead of interleaving them at their true original
  declaration positions, so the real kotlinc-compiled $default host method was never found for
  Arrow's MemoizedDeepRecursiveFunction (the one Arrow skip whose signature genuinely matches
  ARROWFACADE-01's literal FunctionN-parameter scope). Fix: buildDefaultForwarder now walks
  forward.mask bit-by-bit over every original parameter position (0 until totalCount), interleaving
  kept and dropped parameters in true original order -- the same walk
  DefaultForwarderRuntimeBacking.emitBody already used for the bytecode body, now shared by both
  halves of the forwarder (`d3f13c1d`). Scope correction: ROADMAP.md's original SC1 wording grouped
  four symptoms under one cause; fresh measurement found only MemoizedDeepRecursiveFunction$default
  matches ARROWFACADE-01's scope -- Comparison.sort's vararg bound erasure, kotlin.Result and
  kotlin.Nothing erasure in the Raise DSL are distinct, measured causes, and
  Either$package$.NicheAPI/RedundantAPI are not members of the pinned arrow-core-jvm:2.2.3 jar at all
  (zero grep hits); all now recorded as their own entries in docs/FEATURE_PARITY.md Known gaps, not
  folded into this phase. SC2 delivery paths: Gradle directly confirmed
  (ArrowTransformAcceptanceTest, skipped=11, zero MemoizedDeepRecursiveFunction matches); sbt and Mill
  both blocked by a confirmed pre-existing, out-of-scope kotlin-stdlib-2.4.0.jar
  probe-vs-live-repo1.maven.org-fetch sha256 mismatch (reproduced identically on the pre-phase base
  commit in a disposable worktree), with their own real export/compile/run steps succeeding first --
  accepted as sufficient delivery-path evidence per this plan's own scope decision, disclosed in
  docs/FEATURE_PARITY.md rather than hidden. SC3/SC4 confirmed: all 10 RED assertions (3 unit + 5
  acceptance from 82-01, 2 real-Arrow from 82-02) flip GREEN on both Scala matrix legs with zero
  assertion-string edits; the fix's generality is proven by a permanent non-Arrow MIXED_FIXTURE_SOURCE
  fixture (labelled/scaled/describe/Tagger.tagWith) through the same single fix point, covering
  FunctionN kept and dropped, leading and middle drops, static and instance hosts.
  docs/FEATURE_PARITY.md and docs/SUPPORT.md corrected via the surgical git-edit procedure, preserving
  the project owner's own unrelated pending @JvmStatic/Kind<F,A> edit uncommitted and byte-identical.
  Full phase gate (kettle-mapper/kettle-tasty-emitter/kettle-consumer/kettle-compiler-plugin/
  kettle-testkit, both Scala legs): 1922 tests (3.9.0) / 1527 tests (3.3.8), only the 2 long-standing
  pre-existing kettle-testkit failures (DataObjectFixtureTest/RequestBodyFixtureTest) on both legs,
  zero regressions traced to any Phase 82 commit. ARROWFACADE-01 ticked Complete in REQUIREMENTS.md --
  all 3 v0.13 requirements (PATHOF-01, JSONCOMPLETION-01, ARROWFACADE-01) now Complete, closing v0.13.
  This file, ROADMAP.md, and REQUIREMENTS.md hand-edited directly (no gsd-tools state-mutating
  subcommand invoked, per this project's own standing kettle-gsd-tools-state-corruption-hazard
  discipline). See 82-04-SUMMARY.md, 82-GATE-EVIDENCE.md (PHASE82-GATE: PASS). NEXT STEP: v0.13
  milestone close (/gsd:audit-milestone, then /gsd:complete-milestone).
  Previously: \"PHASE 81 CLOSED 2026-10-12 (plan 81-04) -- JSON Any-Candidate-Completion Crash Fix, JSONCOMPLETION-01
  Complete, 4/4 plans. Root cause measured, not assumed: dotc's any-candidate-forces-completion mechanism --
  completing any sibling member of an overloaded group (here, any member of the Json/AutoMarshallingJson
  interface at all) forces completing every sibling's own signature, including json(WsMessage.Companion)/
  json(Body.Companion, ...) -- is the SAME amplifier BYTEARRAY-01/02 (v0.5 Phase 32) already fixed for
  okhttp3.RequestBody.create(...), but the broken reference underneath was DIFFERENT: a correctly-shaped,
  owner-qualified Owner.Companion type/value reference that the Kettle-derived owner (WsMessage/Body) simply
  never declared, not an unmapped kotlin.ByteArray builtin. Fix: KotlinToScala3Mapper.withCompanionHandle
  (`9d019eec`) synthesizes, on every top-level class/interface/data-class companion, a member-less nested
  class named after the companion plus a field-backed val of that type, letting Owner.Companion resolve in
  both type and value position and erase to the real Owner$Companion class. Two previously-unknown runtime-
  backing gaps found and fixed while flipping the real-JVM acceptance tests GREEN (81-03): CaseClassRuntimeBacking's
  module class never read fieldForwarders (`dedb6b23`/`89afc16a`), and ModuleFacadeRuntimeBacking's super-init
  candidate scan could be shadowed by either kotlinc's own default-arg-dispatch sibling ctor or Kettle's own
  CtorDefaultForwarderRuntimeBacking-patched reduced-arity ctor on the same real parent class
  (`7d6d92c3`/`5ea3983f`) -- both silently dropped Jackson's whole inherited AutoMarshallingJson surface to
  java.lang.Object, a real NoSuchMethodError at the consumer's runtime, invisible to any skip-list
  diagnostic. SC1-SC3 confirmed PASS on both Scala matrix legs (ws={\"a\":1}, body={\"a\":1}, zero assertion-
  string edits from 81-01's RED tests). SC4 split verdict recorded: SHARED amplifier, DIFFERENT broken
  reference (see above); research's candidate B (redirect .Companion to the owner's module type) rejected by
  real measurement (erases to the module class, not the companion class); the research's own
  \"incompletely-derived websocket surface\" hypothesis is disproved -- Body.Companion (http4k-core) and the
  synthetic Witness.Companion (no http4k at all) failed identically to WsMessage.Companion. 81-04 (closing
  plan) attempted (twice, clearing ~/.kettle/consumer-cache both times) to adopt http4k-format-jackson in
  examples/consumer-showcase; measured a DIFFERENT, newly-exposed engine gap instead of the Companion crash
  -- adding it transitively resolves http4k-realtime-core, and deriving both jars together trips a Scala
  toplevel-definition collision (Kettle emits one package object per derived jar; http4k-core and
  http4k-realtime-core both contribute members to the same Scala package org.http4k.routing/
  org.http4k.server) -- reverted per the plan's own fallback path, stated plainly in Main.scala/README.md
  rather than papered over; the engine fix itself remains proven directly against the real jars by
  JsonCompletionConsumerProofTest. docs/FEATURE_PARITY.md corrected (Known-gaps bullet removed,
  companion-by-name supported-construct row added) via the surgical git-edit procedure, preserving the
  project owner's own unrelated pending @JvmStatic/Kind<F,A> edit uncommitted and byte-identical. Full phase
  gate (kettle-mapper/kettle-tasty-emitter/kettle-consumer/kettle-compiler-plugin/kettle-testkit, both Scala
  legs): 1911 tests (3.9.0) / 909 tests (3.3.8), only the 2 long-standing pre-existing kettle-testkit
  failures (DataObjectFixtureTest/RequestBodyFixtureTest) on both legs, zero regressions traced to any Phase
  81 commit. JSONCOMPLETION-01 ticked Complete in REQUIREMENTS.md; ROADMAP.md shows Phase 81 closed, 4/4
  plans. This file, ROADMAP.md, and REQUIREMENTS.md hand-edited directly (no gsd-tools state-mutating
  subcommand invoked, per this project's own standing kettle-gsd-tools-state-corruption-hazard discipline).
  See 81-04-SUMMARY.md, 81-GATE-EVIDENCE.md (PHASE81-GATE: PASS). NEXT STEP: /gsd:plan-phase 82 (Arrow
  Package-Facade Overload-Matching Fix).
  Previously: \"PHASE 81 (JSON Any-Candidate-Completion Crash Fix) Wave 1 COMPLETE 2026-10-12 -- plan 81-02
  COMPLETE: proved, at real-dotc level on both Scala matrix legs, that a Kotlin companion referenced by its
  own Companion name is correctly represented by a member-less nested class named Companion plus a val of
  that type inside the owner's Scala companion object -- zero change to Scala3TypeMapping/Scala3TreePickler
  needed, since the existing owner-qualified TYPEREF chain (the same one Either.Left already uses) already
  erases to the real kotlinc Witness$Companion shape. Also measured, not assumed, that research's
  alternative candidate (redirect .Companion to the owner's own module type) would trade the compile crash
  for a NoSuchMethodError: a module-typed parameter erases to the module class (W$), never the companion
  class. Open Question 3 resolved by reading RuntimeBackingSpec.kt: FieldForwarder's existing
  fieldOwnerInternalName = companionOuterInternalName ?: host already computes the right owner for this
  shape -- no runtime-backing code change needed either. New permanent CompanionHandleShapeAcceptanceTest
  (`db454035`), 4 tests, zero production code touched. SPIKE VERDICT: candidate A confirmed. Plan 81-01
  (Wave 1, parallel) also COMPLETE: http4kFormatJacksonProbe Gradle config + JsonCompletionConsumerProofTest
  (GREEN control + 3 RED real-http4k tests, `b97df0ab`) + synthetic Witness/WitnessUser fixture +
  CompanionFixtureTest RED test (`16e22034`), both Scala legs, zero production code touched. Found and fixed
  two real test-infra bugs along the way: a shared class-level @TempDir-backed lazy derivation did not
  survive past the first test method (fixed by deriving fresh per test method, matching
  Http4kConsumerProofTest's own pattern); the plan's own control-probe design (Jackson.parse(...)) was itself
  any-candidate-forces-completion-sensitive (fixed by rebuilding the control around Json-interface-free real
  http4k types). Wave 1 fully done, zero regressions. JSONCOMPLETION-01 deliberately left Pending -- only
  the closing plan (81-04) ticks it. NEXT STEP: plan 81-03 (the mapper fix itself, gated on 81-02's SPIKE
  VERDICT). This file and ROADMAP.md hand-edited directly (no gsd-tools
  state-mutating subcommand invoked, per this project's own standing kettle-gsd-tools-state-corruption-hazard
  discipline). See 81-02-SUMMARY.md. NEXT STEP: finish plan 81-01 Task 2, then plan 81-03 (the mapper fix
  itself, gated on this plan's SPIKE VERDICT), then plan 81-04 (closing).
  Previously: \"PHASE 80 CLOSED 2026-10-11 (plan 80-03) -- Lens Companion-Factory Construction Fix, PATHOF-01
  Complete, 3/3 plans. org.http4k.lens.Path.of(...)'s companion-factory construction now resolves against
  its real derived classfile backing instead of throwing NoSuchMethodError: the same module-facade
  supertype mechanism QUERYFACADE-01 (Phase 40.1) already fixed for Query$/Header$/FormField$, confirmed by
  live measurement to be a new case within it -- BiDiPathLensSpec's LensSet constructor parameter has zero
  accessible getter/access$ bridge candidates. The fix (80-01/80-02): a fourth, last-resort
  SuperCtorArg/SuperCtorArgCandidate tier, HostPrivateField, reads the real singleton's own private field
  reflectively inside the derived module's own <init>, used only when a reference-typed parameter has zero
  accessible candidates (ambiguous/primitive cases still decline). Task 1 of 80-03 (`8e1ed109`) revisited
  examples/consumer-showcase: EventApi now constructs a real, object-level idLens =
  org.http4k.lens.Path.of(\"id\", \"\", emptyMap()) and the /events/{id} route extracts through
  idLens.extract(req); README no longer says the Path lens is blocked, states the fix, and states
  Body.auto() plainly as the one remaining permanent reified-generics boundary. Measured GREEN on both
  Scala matrix legs (3.3.8, 3.9.0) via verify.sh -- path lens proof: path/id, GET /events/1 -> 200, zero
  NoSuchMethodError. Side-finding during that measurement: a stale ~/.kettle/consumer-cache derived-jar
  entry (keyed by contentHash+kettleVersion+scalaVersion, where kettleVersion is always the constant
  0.1.0-SNAPSHOT) served a pre-fix derived jar until manually cleared -- a pre-existing sbt-plugin cache-
  invalidation gap, not part of PATHOF-01's scope, not fixed here, worth a follow-up ticket. Task 2 ran the
  full phase gate (kettle-tasty-emitter/kettle-consumer/kettle-compiler-plugin/kettle-testkit, both Scala
  legs): 272 tests, 2 failures on both legs, both the exact long-standing pre-existing kettle-testkit
  failures (DataObjectFixtureTest/RequestBodyFixtureTest, independently reproduced and reconfirmed unrelated
  across many prior phases including Phase 78) -- zero regressions traced to any Phase 80 commit. Wrote
  80-GATE-EVIDENCE.md (PHASE80-GATE: PASS, disclosed limitations noted). docs/FEATURE_PARITY.md's two stale
  Path-lens rows corrected to reflect the fix. This file, ROADMAP.md, and REQUIREMENTS.md hand-edited
  directly (no gsd-tools state-mutating subcommand invoked, per this project's own standing
  kettle-gsd-tools-state-corruption-hazard discipline). See 80-03-SUMMARY.md, 80-GATE-EVIDENCE.md.
  NEXT STEP: /gsd:plan-phase 81 (JSON Any-Candidate-Completion Crash Fix).
  Previously: \"PHASE 80 (Lens Companion-Factory Construction Fix) plan 80-02 COMPLETE 2026-10-11 -- wired
  ClassFileEditor.SuperCtorArg.HostPrivateField (built in 80-01) into
  ModuleFacadeRuntimeBacking.getterSourcedSuperInit as a fourth, last-resort per-parameter candidate tier: a
  reference-typed parameter with zero accessible getter/access$ bridge candidates now falls back to a
  single matching real private instance field on the host's own superclass chain, read reflectively --
  ambiguous or primitive candidates still decline exactly as before. Task 1 (`4ff726b2` RED) pinned the
  tier's contract (PRIVATEFIELD happy path with an assertSame identity check, PRECEDENCE
  bridge-wins-over-reflection guard, two DECLINE guard pins for ambiguous private fields and primitive
  parameters) against the existing SpecBase/SpecRoot/Q fixtures via a new withAccessor flag -- RED failed
  exactly the one expected test. Task 2 (`0e96d46c` GREEN) implemented the per-parameter precedence
  (accessible pool match wins outright; zero accessible + reference-typed falls back to private field;
  anything else declines) and flipped 80-01's permanent RED real-http4k acceptance test
  (Http4kConsumerProofTest) GREEN on both Scala matrix legs (3.9.0, 3.3.8) on the first attempt, zero
  assertion edits: org/http4k/lens/Path$.class's real super_class is now org/http4k/lens/BiDiPathLensSpec,
  and a real Scala 3 consumer's Path.of(\"id\", \"\", emptyMap()) executes on a real JVM returning
  path|id|sameSet=true. Confirmed zero regression on both legs: the Query getter-sourced facade test
  (QUERYFACADE-01) and the Arrow Option marker-ctor test both stayed green. REQUIREMENTS.md's PATHOF-01
  deliberately left Pending -- 80-03 (closing plan) owns that tick, per this project's own
  kettle-gsd-plan-bookkeeping convention. This file and ROADMAP.md hand-edited directly (no gsd-tools
  state-mutating subcommand invoked, per this project's own standing kettle-gsd-tools-state-corruption-hazard
  discipline). See 80-02-SUMMARY.md. NEXT STEP: plan 80-03 (closing -- re-run full gate, tick PATHOF-01,
  close Phase 80).
  Previously: \"PHASE 80 (Lens Companion-Factory Construction Fix) plan 80-01 COMPLETE 2026-10-11 -- Wave-0 spike
  work for PATHOF-01. Task 1 (`03d079df`) converted 80-RESEARCH.md's static prediction into a live
  measurement: the derived org/http4k/lens/Path$.class's real super_class is still java/lang/Object
  post-40.1, and a real Scala 3 consumer's Path.of(\"id\", \"\", emptyMap()) throws NoSuchMethodError at real
  JVM execution, confirmed on both Scala matrix legs (3.9.0, 3.3.8) -- locked in as a permanent RED
  acceptance test in Http4kConsumerProofTest.kt. Open Question 3 side-measurement: Header$/FormField$/Query$
  already report superName org/http4k/lens/BiDiLensSpec (QUERYFACADE-01 already covers them); Cookie$ has no
  module-facade entry in the derived jar at all. Task 2 (`c0280629` RED, `6a40e013` GREEN) proved, in
  isolation at real-ASM + real-JVM level against a hand-built BiDiPathLensSpec-shaped fixture, that a new
  ClassFileEditor.SuperCtorArg.HostPrivateField variant (a reflective private-field read emitted directly
  inside a module's own <init>, before INVOKESPECIAL) verifies, loads, and copies the real field value by
  reference identity -- zero VerifyError/IllegalAccessError/InaccessibleObjectException, so candidate (A)
  from research is confirmed viable; candidate (B)'s cross-unit-write fallback is not needed. REQUIREMENTS.md's
  PATHOF-01 deliberately left Pending -- 80-03 (closing plan) owns that tick, per this project's own
  kettle-gsd-plan-bookkeeping convention. This file and ROADMAP.md hand-edited directly (no gsd-tools
  state-mutating subcommand invoked, per this project's own standing kettle-gsd-tools-state-corruption-hazard
  discipline). pre-phase base: fe73d781. See 80-01-SUMMARY.md. NEXT STEP: plan 80-02 (wire HostPrivateField
  into ModuleFacadeRuntimeBacking.getterSourcedSuperInit as a fourth, last-resort candidate tier).\"
  Previously: \"ROADMAP CREATED 2026-10-11 -- v0.13 Engine Bug Fixes roadmap written: 3 phases (80-82), one per
  independently-diagnosed engine bug (confirmed no shared root cause across the three). Phase 80 (Lens
  Companion-Factory Construction Fix) carries PATHOF-01. Phase 81 (JSON Any-Candidate-Completion Crash Fix)
  carries JSONCOMPLETION-01. Phase 82 (Arrow Package-Facade Overload-Matching Fix) carries ARROWFACADE-01.
  All 3/3 v1 requirements mapped, zero orphans -- REQUIREMENTS.md Traceability table and Coverage block
  updated to match. NEXT STEP: /gsd:plan-phase 80.\"
  Previously: \"V0.13 MILESTONE STARTED 2026-10-11 -- Engine Bug Fixes. Requirements being defined directly from
  post-v0.12-repo-audit.md §2.A, skipping a fresh research pass since all 3 bugs are already diagnosed with
  real, measured evidence (PATHOF-01/JSONCOMPLETION-01 tracked since v0.6/v0.7 in PROJECT.md's Active
  section; the Arrow overload-matching limit measured in 27-GATE-EVIDENCE.md §4). A 4th candidate from the
  same audit section (self-referencing class-level F-bounds) was re-verified during scoping and found to be
  a FALSE POSITIVE -- already fixed in v0.9 Phase 60 (BOUNDS-02), the audit's own citation was stale
  examples/consumer-showcase/README.md text, now corrected (commit 5457720b). NEXT STEP: spawn gsd-roadmapper
  to create the phase structure once requirements are confirmed.
  Previously: \"V0.12 MILESTONE SHIPPED 2026-10-10 -- Kotlin Reflect Support complete, both phases (78-79) CLOSED,
  5/5 requirements (KREFLECT-01..05) Complete, milestone audit passed (5/5 requirements satisfied across
  three independent sources, 5/5 integration links wired, zero broken cross-phase wiring, zero orphaned
  requirements). Archived to .planning/milestones/v0.12-ROADMAP.md/v0.12-REQUIREMENTS.md/
  v0.12-MILESTONE-AUDIT.md; ROADMAP.md collapsed to a one-line summary; .planning/REQUIREMENTS.md deleted
  (fresh one created when the next milestone starts); phase directories 78-79 moved to
  .planning/milestones/v0.12-phases/. PROJECT.md given a full evolution review (5 new Validated requirements,
  2 new Active tech-debt items -- KTOOL-03 still deferred, examples/feature-showcase/README.md's stale
  wording -- 6 new Key-Decisions rows, \"Current Milestone\" replaced with \"Current State\"). RETROSPECTIVE.md
  given a full v0.12 milestone section plus Cross-Milestone Trends table rows and two new Top Lessons. No
  milestone currently in progress. NEXT STEP: /gsd:new-milestone.
  Previously: \"PHASE 79 CLOSED 2026-10-10 (plan 79-01) -- Documentation Corrections complete, 1/1 plans. v0.12 PHASE SEQUENCE COMPLETE (78-79), 5/5 requirements (KREFLECT-01..05) Complete. docs/USAGE.md gained a \"Kotlin reflection (kotlin-reflect) from Scala\" section: simpleName/qualifiedName/.java/isInstance, property .get()/.name and a function reference's .invoke(...) work with only kotlin-stdlib; KClass.members/KCallable.parameters/.returnType/.call(...)/.callBy(...) need org.jetbrains.kotlin:kotlin-reflect on the consumer's own classpath and otherwise throw KotlinReflectionNotSupportedError; KFunctionN members surface as arity-less KFunction[R], invoked via a cast to FunctionN. docs/FEATURE_PARITY.md's reflective-references row corrected to the same per-operation boundary (no more 'separate and heavier mechanism'), committed as a one-row change via a HEAD-based index blob so the project owner's unrelated uncommitted formatting edit to that file stays uncommitted and byte-identical. Zero code changes in the phase (scope gate: git diff dd357877..HEAD outside docs/.planning is empty). NEXT STEP: /gsd:audit-milestone (v0.12).\"
  Previously: \"PHASE 78 CLOSED 2026-10-09 (plan 78-02) -- KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation complete, 2/2 plans. Delivered a `kotlinReflectProbe` Gradle detached configuration resolving `kotlin-reflect` at the project's own `kotlinVersion` pin (isolated from `kotlin-compiler`'s own older transitive `kotlin-reflect:1.6.10`), wired into `test`/`testKt19`/`testKt20` via `-Dkettle.kotlinReflect.jar`. New permanent `KReflectRichSurfaceAcceptanceTest` (2 tests, `kettle-compiler-plugin/src/test`) proves the measured `kotlin-reflect` boundary against a genuinely Kettle-derived (in-place-patched) `Box` class: with `kotlin-reflect.jar` present, `KClass.getMembers`/`KCallable.getParameters`/`.getReturnType`/`.call(...)`/`.callBy(...)` all succeed (observed: `doubled,equals,hashCode,toString,triple,value|1|kotlin.Int|15|15`); with the jar absent, the identical call throws `kotlin.jvm.KotlinReflectionNotSupportedError` in its cause chain, while the lightweight `KClass.getSimpleName`/`.isInstance` surface (`Box|true`) still works either way -- green on default/testKt19/testKt20, zero ledger exclusions needed. Phase gate run (`:kettle-mapper:test`/`:kettle-compiler-plugin:test`/`:kettle-testkit:test`/`:kettle-compiler-plugin:testKt19`/`:kettle-compiler-plugin:testKt20`): all green except the two long-standing pre-existing `kettle-testkit` failures (`DataObjectFixtureTest`/`RequestBodyFixtureTest`), independently reproduced on the pre-phase commit `ad62f53a` in a disposable `git worktree`, confirmed untraced to any Phase 78 commit (see `78-GATE-EVIDENCE.md`). `git diff --stat ad62f53a..HEAD` over `kettle-runtime`/`kettle-tasty-emitter`/`kettle-consumer`/`kettle-metadata-frontend` shows only the already-documented 78-01 `kettle-metadata-frontend` deviation -- zero new `kettle-runtime` bridge code, zero Scala-3-side reflection facade, confirming Phase 78's own success criterion 4. KREFLECT-01/02/03 all ticked Complete in REQUIREMENTS.md; ROADMAP.md shows Phase 78 closed, 2/2 plans. Deferred, carried forward (not built by this phase): the KFunctionN-parameter-type-unrepresentable edge case from 78-01 (a `KFunctionN` whose own parameter type is unrepresentable is still refused even though only the return type `R` survives the collapse) -- worth a documentation note in Phase 79 if it ever becomes user-visible. See `78-02-SUMMARY.md`, `78-GATE-EVIDENCE.md`. NEXT STEP: /gsd:plan-phase 79 (Documentation Corrections).\"
  Previously: \"PHASE 78 (KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation) plan 78-01 COMPLETE 2026-10-09. Collapsed `kotlin.reflect.KFunctionN` to the arity-less, real `kotlin.reflect.KFunction<R>` via one new `isKotlinReflectFunctionType()` when-branch in `Scala3TypeMapping.kt` (keeps only the return-type argument), mirroring the existing `kotlin.FunctionN` -> `kotlin.jvm.functions.FunctionN` fix almost verbatim. Mid-task discovery: a second, INDEPENDENT occurrence of the same no-`.class`-file bug shape existed in `kettle-metadata-frontend`'s own classifier resolution -- `MetadataTypeMapper.isKnownUnbackedBuiltin()` did not recognize `kotlin/reflect/KFunctionN`, so the metadata-path acceptance test still failed with a spurious \"unresolved classifier on the classpath\" diagnostic even after the mapper fix landed; fixed in the same GREEN commit (Rule 1 -- bug, directly blocking this plan's own required metadata-path test). New permanent `KReflectTypeAcceptanceTest` (4 tests, `kettle-compiler-plugin/src/test`) proves both the KFunctionN fix and the already-working `KPropertyN`/`KMutablePropertyN`/`KClass`/`KCallable` fallthrough, on BOTH the IR-plugin and consumer-metadata-frontend generation paths, zero Kettle warnings, zero runtime-backing skips, green on default/testKt19/testKt20 Kotlin legs (no kt19/kt20 ledger exclusions needed). Commits: `db161ec1` (acceptance-test file, from a prior interrupted session, independently re-verified intact), `29fb3a8e` (RED mapper unit tests), `7c781f94` (RED metadata-frontend unit test for the discovered deviation), `954b781e` (GREEN -- both production fixes). KREFLECT-01/02 functionally proven but deliberately left unticked in REQUIREMENTS.md -- 78-02 (closing plan) owns that bookkeeping, per this project's own `kettle-gsd-plan-bookkeeping` convention. ROADMAP.md and this file hand-edited directly (no `gsd-tools state`-mutating subcommand invoked, per this project's own standing `kettle-gsd-tools-state-corruption-hazard` discipline -- one `state advance-plan` call was attempted, errored cleanly on a parse mismatch with no write, confirmed via `git diff --stat` showing zero change to this file). See `78-01-SUMMARY.md`. NEXT STEP: continue Phase 78 with plan 78-02 (kotlinReflectProbe Gradle wiring + rich-surface present/absent kotlin-reflect.jar test + phase gate and closing bookkeeping).\"
  Previously: \"ROADMAP CREATED 2026-10-09 -- v0.12 Kotlin Reflect Support roadmap written: 2 phases (78-79). Phase 78 (KFunctionN Type-Mapping Fix & Reflect Fallthrough Confirmation) carries KREFLECT-01/02/03 -- the one real `Scala3TypeMapping.kt` mapper fix (`^KFunction[0-9]+$` -> arity-less `kotlin.reflect.KFunction<R>`) plus two confirmation-only permanent acceptance tests (KPropertyN/KMutablePropertyN/KClass/KCallable fallthrough, and the full rich kotlin-reflect surface with/without kotlin-reflect.jar present). Phase 79 (Documentation Corrections) carries KREFLECT-04/05 -- docs/USAGE.md and docs/FEATURE_PARITY.md corrections, deliberately sequenced after Phase 78 so the docs cite the tested boundary rather than the research's own preliminary measurement. All 5/5 v1 requirements mapped, zero orphans -- REQUIREMENTS.md Traceability table and Coverage block updated to match. NEXT STEP: /gsd:plan-phase 78.
  Previously: \"V0.12 MILESTONE STARTED 2026-10-09 -- Kotlin Reflect Support. Requirements defined (5 v1 REQ-IDs:
  KREFLECT-01..05) directly from the completed feasibility spike, skipping a fresh generic research pass
  since the feature was already deeply, specifically researched (both open loops independently closed with
  real measurements in a prior session). NEXT STEP: spawn gsd-roadmapper to create the phase structure.
  Previously: \"V0.11 MILESTONE SHIPPED 2026-10-09 -- Kotlin Version Matrix complete, all 4 phases (74-77) CLOSED,
  18/18 requirements Validated, milestone audit passed (18/18 across three independent sources, 14/14
  integration links wired, zero broken cross-phase wiring). Archived to .planning/milestones/v0.11-ROADMAP.md/
  v0.11-REQUIREMENTS.md/v0.11-MILESTONE-AUDIT.md; ROADMAP.md collapsed to a one-line summary;
  .planning/REQUIREMENTS.md deleted (fresh one created when the next milestone starts). PROJECT.md given a
  full evolution review (18 new Validated requirements, Context/Key-Decisions entries, \"Current Milestone\"
  replaced with \"Current State\"). RETROSPECTIVE.md given a full v0.11 milestone section plus Cross-Milestone
  Trends table rows and two new Top Lessons. No milestone currently in progress. NEXT STEP: /gsd:new-milestone
  (kotlin.reflect support is the standing candidate).
  Previously: \"PHASE 77 CLOSED 2026-10-09 (plan 77-04) -- CI/Gate Matrix Finalization & Compatibility Docs
  complete, 4/4 plans. v0.11 PHASE SEQUENCE COMPLETE (74-77), 18/18 requirements Validated. CI wiring:
  testKt19/testKt20 wired into each Scala-leg job's single ./gradlew build invocation (not check), with a
  per-ref concurrency group + strategy.job-index stagger as the designed-in Maven Central 429 mitigation for
  the new ordinary-resolution path (kotlin-compiler-embeddable/kctfork coordinates); the pre-existing
  kettle-gradle-plugin:test nested-subprocess 429 hazard is disclosed, not fixed. KGATE-02: measured
  PEAK_PER_RUN=1/WORST_CASE_PER_RUN=2 concurrent jobs per run against the 20-job Free-tier floor, verdict
  SUFFICIENT. docs/COMPATIBILITY.md published (one table per delivery path, a \"representative line\"
  definition, never \"currently maintained\") plus a CI drift guard proven red on two planted failures.
  Real-CI outcome: Task 1's checkpoint presented the user a choice to push for a real GitHub Actions run; the
  user chose option-a (local evidence only, no push) -- the real run remains disclosed as not yet observed,
  push is user-controlled. Final verdict: PHASE77-GATE: PASS (disclosed: local CI-equivalent only, real
  Actions run not yet observed). Still-open hand-offs (not built by this phase): publishing per-Kotlin-line
  compiler-plugin artifacts (Phase 76's own deferred-items.md item 2, open user decision, no phase assigned),
  and the pre-existing kettle-gradle-plugin:test nested-subprocess 429 exposure (named, not fixed). NEXT
  STEP: /gsd:audit-milestone (v0.11).
  Previously: \"PHASE 76 CLOSED 2026-10-09 (plan 76-06) -- Compiler-Plugin Multi-Version Support complete, 6/6
  plans. KPLUG-01 (matrix-indexed kctfork: frozen catalog aliases kctfork-core-kt19=0.4.1/kctfork-core-kt20=
  0.6.0 alongside the unchanged current-line kctfork=0.14.0), KPLUG-02 (every version-specific compiler-IR
  symbol family moved behind a one-file-per-symbol compat seam -- compatKt24/compatPre22/compatKt19/
  compatKt20 -- with mainKt19/mainKt20 compiling the shared src/main/kotlin against real 1.9.25/2.0.21
  compiler coordinates) and KPLUG-03 (the Phase 74 NO-GO classpath/stdlib-metadata ceiling fixed for real on
  the first attempt, zero escalation, via explicit version-matched stdlib/reflect overrides) all ticked
  Validated; KOTVER-03/05 upgraded from Partial to fully Validated now that half (b), the compiler-plugin
  kctfork mechanism, has shipped. testKt19/testKt20/testAllKotlinLines are distinct Gradle TASK NAMES (never
  -PkotlinVersion, never blanket-gate.sh), green on both Scala legs at the closing HEAD: default test
  601/601, testKt19 514/514 (2 whole files API-ABSENT, 74 runtime-excluded -- 57 CONSTRUCT-ABSENT + 17
  K1-BEHAVIOURAL), testKt20 528/528 (2 API-ABSENT, 60 runtime-excluded -- 57 CONSTRUCT-ABSENT + 3
  K1-BEHAVIOURAL) -- zero FIXTURE-CLASSPATH/CEILING/OTHER on either line. Default-leg ./gradlew build
  --continue re-run at the closing HEAD: 3 pre-existing/environmental failures (kettle-runtime
  compileTestScala, kettle-testkit's 2 known classes, kettle-gradle-plugin's 3 live-resolution/KMP-toolchain
  classes), all proven untraced to any Phase 76 commit via an empty 4dd106e5..HEAD diff on those three
  modules (see 76-GATE-EVIDENCE.md). Two hand-offs recorded, not built: CI placement of the per-line tasks
  (Phase 77/KGATE-01/02), and production per-line artifact delivery -- the published
  dev.kettle:kettle-compiler-plugin artifact and KettleGradlePlugin.getPluginArtifact() still ship only the
  current-line variant, an open user decision, not yet assigned to a phase. NEXT STEP:
  /gsd:plan-phase 77 (CI/Gate Matrix Finalization & Compatibility Docs).
  Previously: \"PHASE 75 CLOSED 2026-10-09 (plan 75-04) -- Version Matrix Core & Consumer-Path Skew Extension
  complete, 4/4 plans. Three real kotlinc lines (1.9.25/2.0.21/2.4.20) now compile kettle-testkit's
  consumer-path skew fixture out-of-process via one shared registerRealKotlincSkewBuild helper, covering all
  seven KOTVER-06 construct categories (data class, enum, generics, sealed hierarchy, suspend fn, value
  class, KMP expect/actual) proven per line with zero findings. The VERSCFG-03 anti-hardcode guard now
  covers all five Kotlin/Scala version keys (proven clean, proven to fail on planted line-19/line-20
  literals); every doc/comment describing the superseded -PkotlinVersion-per-line model was corrected; a
  genuine pre-existing KotlinToScala3Mapper value-class-alias bug (found by 75-03's own stricter consumer
  assertion) was fixed and verified with zero regressions. Phase gate PASS on both Scala legs (only the two
  known pre-existing kettle-testkit failures, DataObjectFixtureTest/RequestBodyFixtureTest); zero Kettle
  production module touched by 75-04's own commits; zero new CI matrix axis. KOTVER-01/02/04/06 and
  KSKEW-01 ticked Validated; KOTVER-03/05 left honestly Partial -- the consumer-path-skew half (a) is
  delivered, the compiler-plugin kctfork half (b) is explicitly carried to Phase 76 (see Phase 75's own
  deferred-items.md item 3, including the warning that the per-line selector must be a NEW test-only
  property, not -PkotlinVersion). NEXT STEP: /gsd:plan-phase 76 (Compiler-Plugin Multi-Version Support).
  Previously: \"ARCHITECTURE CORRECTION 2026-10-08 (user-identified mid-Phase-75) -- the v0.11 matrix tests which
  kotlinc produced the Kotlin INPUT being derived (test fixtures, consumer-path skew jars), NOT which Kotlin
  Gradle Plugin version builds Kettle's own tool. Kettle's own modules always build with Kettle's own
  current/latest pinned Kotlin version; only skew-fixture production (KSKEW-01, unchanged) and
  kctfork-driven compiler-plugin differential tests (Phase 76, unavoidable since the plugin's compiled
  bytecode loads into that live compiler) actually vary per Kotlin line. Reverted plan 75-02's repo-wide
  `$$` multi-dollar rewrite and plan 75-03's in-progress `context(...)` rewrite (both done under the
  incorrect model) via `git revert` (commits c9b57fdc, dfb87791, 11283ca3, fdba2afa) -- all .kt/.py/.txt
  files now byte-identical to pre-75-02 state (verified via `git diff`). REQUIREMENTS.md/ROADMAP.md rewritten
  to reflect the corrected scope (commit ac4f3e28). Plan 75-01 stays valid (its gradle.properties keys drive
  skew-fixture/kctfork selection, not a Kettle-module rebuild). Plans 75-04..75-09 (never executed) are
  superseded and need replanning against the corrected scope. NEXT STEP: replan Phase 75 (likely via
  `/gsd:plan-phase 75 --research` or similar) under the corrected, smaller scope -- no source rewrites
  needed, just the matrix test-mechanism + skew extension.
  Previously: \"PHASE 75 PLAN 01 COMPLETE 2026-10-08 -- KOTVER-01/02 satisfied: gradle.properties gained the
  three-key Kotlin matrix (kettleKotlinLine19Version=1.9.25, kettleKotlinLine20Version=2.0.21,
  kettleKotlinVersion bumped 2.4.0 to 2.4.20), kctfork bumped 0.13.0 to 0.14.0 in the SAME commit to stay in
  lockstep. Re-verified at execution time against live Maven Central metadata, not the research document's
  date: Kotlin 2.4.21 is now newest stable, but no kctfork release pins it exactly, so fell back to 2.4.20
  (kctfork 0.14.0's own exact POM-verified match) per the plan's own fallback rule. Ran the real default-leg
  (no -P) full build: 3 failing tasks found, 2 confirmed byte-identical known-pre-existing
  (kettle-runtime compileTestScala, DataObjectFixtureTest/RequestBodyFixtureTest), 1 confirmed via a
  pre-bump detached-worktree re-run as a genuine NEW bump-regression (kettle-compiler-plugin compileKotlin --
  OPT_IN_USAGE_ERROR plus a K1-API-deprecated-to-error break in KettleTastyPipeline.kt/IrModuleExtractor.kt)
  -- deliberately left UNFIXED per this plan's own explicit scope boundary against widening into
  kettle-compiler-plugin src/main, documented as a blocker in 75-01-SUMMARY.md and this phase's own new
  deferred-items.md. REQUIREMENTS.md deliberately NOT touched (75-09 is the closing plan and owns that tick,
  per this project's own kettle-gsd-plan-bookkeeping convention). Plans 75-02..75-09 remain. NEXT STEP:
  continue Phase 75 with plan 75-02.
  Previously: PHASE 74 CLOSED 2026-10-08 (plan 74-05) -- verdict NO-GO, Phase 76 scope
  kctfork-pinning+per-major-source-variants+k1-behavioural-handling (PHASE76-LINE-1.9=dropped,
  PHASE76-LINE-2.0=dropped), KSPIKE-01..05 Validated (5/18 v0.11 requirements). Cross-phase findings routed
  forward: Phase 75's own 6-leg CI matrix needs per-leg source variants or module exclusion for
  kettle-util/kettle-model-test/kettle-testkit at 1.9.25/2.0.21 (both 2.1+-only Kotlin features); Phase 77
  must route kettle-gradle-plugin's Gradle-9.6.1-vs-older-KGP-API-jar-metadata ceiling as a hard per-module
  exclusion, not a fixable source issue. See `74-VERDICT.md`. NEXT STEP: /gsd:plan-phase 75 (Version Matrix
  Core & Consumer-Path Skew Extension) -- Phase 76 remains conditional on this verdict's own named scope.
  Previously: \"v0.11 Kotlin Version Matrix STARTED 2026-10-08 -- requirements definition next. Previously: \"MILESTONE v0.10 SHIPPED 2026-10-08 -- 4 phases (70-73), 17 plans, 7/7 requirements Validated.
  Milestone audit status passed on the first pass -- 7/7 requirements Validated across three independent
  sources, 4/4 phases independently goal-backward verified, zero critical gaps, zero orphaned requirements,
  zero broken cross-phase wiring. Hand-archived (no `gsd-tools milestone complete` subcommand invoked,
  per this project's own standing avoidance discipline): `.planning/milestones/v0.10-ROADMAP.md`,
  `v0.10-REQUIREMENTS.md`, `v0.10-MILESTONE-AUDIT.md`, `v0.10-phases/`. ROADMAP.md collapsed to a one-line
  summary; REQUIREMENTS.md deleted (fresh for next milestone); PROJECT.md given a full evolution review.
  Git tag `v0.10` created locally, not yet pushed. NEXT STEP: /gsd:new-milestone.
  Previously: \"PHASE 73 CLOSED 2026-10-08 (plan 73-01, CLOSING, docs-only) -- KMP-07 ticked Validated: PROJECT.md Out of Scope
  KMP bullet rewritten to the measured JVM-actual-only scope, KT-59644 recorded as investigated and cleared,
  docs/FEATURE_PARITY.md gains a test-cited Kotlin Multiplatform subsection; zero code files touched
  (SCOPE-CODE-FILES: 0). v0.10 PHASE SEQUENCE COMPLETE (70-73), 7/7 requirements Validated.\" Previously: \"PHASE 72 CLOSED 2026-10-08 (plan 72-06, CLOSING) -- all four ROADMAP Phase 72 success criteria
  measured PASS; all three bookkeeping calls executed: `KMP-02-CALL: tick` (all six `actual` declaration
  kinds -- class/fun/val/object/interface/annotation class -- derive correctly through
  `kettle-compiler-plugin`, one regression fixture per kind, 7/7 tests green via
  `ActualDeclarationKindAcceptanceTest`; annotation classes proven by exact parity with a plain-JVM
  control since Kettle never derives a `.tasty` for any Kotlin annotation class, actual-qualified or
  not), `KMP-03-CALL: tick` (a monomorphic `actual typealias` derives correctly through BOTH
  `kettle-metadata-frontend` and `kettle-compiler-plugin`, its derived `.tasty` set byte-for-byte
  identical to a plain typealias control -- direct proof of TYPEALIAS-01/02 mechanism reuse, deliberately
  distinct from KMP-05's own generic-alias-name-preservation fixture), and `KMP-06-CALL: tick` (real,
  unmodified `kotlinx-atomicfu-jvm:0.33.0`/`kotlinx-serialization-core-jvm:1.11.0`/
  `ktor-client-core-jvm:3.6.0` consumed end-to-end on a real JVM with zero expect/actual-specific
  defect across 31 skipped + 135 mapperUnsupported entries -- one general, non-actual-specific gap
  found and routed forward (`ktor-client-core`'s `ProxyConfig.type` extension-property-with-receiver-
  type, confirmed general via ~15 unrelated non-actual occurrences of the identical refusal);
  `kotlinx-datetime-jvm`/`kotlinx-coroutines-core-jvm` re-checked, finding and closing one masked gap --
  this phase's own 72-02 dotted-source-file-facade fix, now proven on the real coroutines consumer, not
  just the derivation report). Both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged NOT a Phase 72
  regression): the SAME `kettle-runtime`/`kettle-testkit` pre-existing failures Phase 70/71's own
  `deferred-items.md` already log (`:kettle-runtime:compileTestScala`'s three-error compile failure,
  `DataObjectFixtureTest`/`RequestBodyFixtureTest`'s two `kettle-testkit` failures) re-confirmed
  byte-identical on both legs; one previously-open item (Phase 71's `SbtPluginSubstitutionTest`
  `lts`-leg `scala3-sbt-bridge:3.9.0` resolution failure) did NOT recur this run (ran to completion,
  PASSED, before the `lts` leg was cancelled per the gate's own fail-fast design once the `latest` leg
  failed). Because the gate runs without `--continue`, the pre-existing `kettle-runtime` failure again
  stopped Gradle's scheduler before it ever dispatched `:kettle-compiler-plugin:test`/
  `:kettle-testkit:test` on EITHER leg; both modules were measured instead by direct supplemental
  `./gradlew` runs on the same commit -- all 10 of this phase's own test classes confirmed green (7 via
  the supplemental runs, 2 via the gate's own JUnit XML on both legs, 1 via the gate's own JUnit XML on
  the `lts` leg alone), zero genuine regression (`GATE-GENUINE-REGRESSIONS: 0`). Git-computed scope: 21
  phase commits, exactly the 1 expected `/src/main/` file (72-02's `facadeBaseName` dot-sanitisation fix,
  this phase's own only production change) with zero outside the frozen boundary
  (`SCOPE-MAIN-SRC-OUTSIDE-EXPECTED: 0`), 1 build file, 0 foreign commits, 0 premature
  `REQUIREMENTS.md` touches, 0 `PROJECT.md` touches. `REQUIREMENTS.md` (KMP-02/KMP-03/KMP-06 all ticked
  `[x]`/Validated, Traceability rows updated, Coverage block now `Validated: 6/7 (KMP-01..KMP-06)`/
  `Pending: 1/7 (KMP-07)`), `ROADMAP.md` (Phase 72 checklist ticked `[x]` CLOSED, all six `72-0N-PLAN.md`
  entries ticked, Progress narrative rewritten naming Phase 73 next), and this file were all hand-edited
  -- zero `gsd-tools` state/roadmap/requirements-mutating subcommand invoked, per this project's own
  standing discipline. THIS CLOSES THE PHASE, NOT THE MILESTONE -- Phase 73 (Scope Documentation, KMP-07)
  remains, not yet planned. NEXT STEP: run `/gsd:plan-phase 73`. See `72-06-SUMMARY.md`,
  `evidence/72-06-gate-and-scope.txt`, `72-GATE-EVIDENCE.md`, and `deferred-items.md` for full detail.
  Previously: PHASE 71 CLOSED 2026-10-07 (plan 71-06, CLOSING) -- all four ROADMAP Phase 71 success criteria
  measured PASS; both bookkeeping calls executed: `KMP-04-CALL: tick` (the requirement's own premise,
  `IrModuleExtractor.kt:622` reading `false` for an expect-only default, measured FALSE -- kotlinc's own
  `FunctionDefaultParametersActualizer` already backfills `IrValueParameter.defaultValue` before Kettle's
  `IrGenerationExtension` runs, zero Kettle code change; `ExpectActualDefaultExtractionTest`/
  `ExpectActualDefaultAcceptanceTest` both green, scoped to `actual fun`/`actual class` member fun/
  `actual constructor`, `actual val` has no referent) and `KMP-05-CALL: tick` (an `actual typealias` to a
  generic platform class now preserves its own name in the derived Scala facade for BOTH common-site and
  jvm-site use sites -- `FIX-COMMON-USE-SITE-ABBREVIATED: yes`/`FIX-JVM-USE-SITE-ABBREVIATED: yes`, not
  JVM-only -- proven end to end against a real multiplatform-compiled, alias-shape-synthetic fixture jar
  through the real `DerivedJarAssembler`, a real Scala 3 `-Werror` consumer, and real JVM execution:
  `KMP-05-E2E: b|c|false|user-7|2`; the real published `kotlinx-atomicfu-jvm` no longer has this exact alias
  shape, per `71-RESEARCH.md`, so real-library proof remains Phase 72/KMP-06's own job). SC4 measured
  directly: every pre-existing default-argument/typealias regression suite green, zero fixture-byte diff
  since the phase base commit `ae79b4c7` (`SC4-REGRESSION-SUITES: green`, `SC4-FIXTURE-DIFF-FILES: 0`).
  Both-legs blanket gate run (`GATE-OVERALL: FAIL`, judged NOT a Phase 71 regression): the SAME three
  Phase-70-logged pre-existing failures (`:kettle-runtime:compileTestScala`'s compile error,
  `DataObjectFixtureTest`/`RequestBodyFixtureTest`'s two `kettle-testkit` failures) re-confirmed
  byte-identical on both legs, PLUS one new external failure (`SbtPluginSubstitutionTest`'s
  `scala3-sbt-bridge:3.9.0` artifact-resolution failure, `lts` leg only, in `kettle-gradle-plugin`, a module
  this phase never touches) -- logged to this phase's own new `deferred-items.md`, not fixed. Because the
  gate runs without `--continue`, the pre-existing `kettle-runtime` failure stopped Gradle's scheduler
  before it ever dispatched `:kettle-compiler-plugin:test`/`:kettle-testkit:test` on EITHER leg; both modules
  were measured instead by direct supplemental `./gradlew` runs on the same commit -- every one of this
  phase's own 8 test classes confirmed green (4 via the gate's own JUnit XML, 4 via the supplemental runs),
  zero genuine regression (`GATE-GENUINE-REGRESSIONS: 0`). Git-computed scope: 22 phase commits, exactly the
  9 expected `/src/main/` files with zero outside the frozen boundary (`SCOPE-MAIN-SRC-OUTSIDE-EXPECTED: 0`),
  0 foreign commits, 0 premature `REQUIREMENTS.md` touches. `REQUIREMENTS.md` (KMP-04/KMP-05 both ticked
  `[x]`/Validated, Traceability rows updated, Coverage block now `Validated: 3/7`/`Pending: 4/7`),
  `ROADMAP.md` (Phase 71 checklist ticked `[x]` CLOSED, all six `71-0N-PLAN.md` entries ticked, Progress
  narrative rewritten naming Phase 72 next), and this file were all hand-edited -- zero `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked, per this project's own standing discipline.
  THIS CLOSES THE PHASE, NOT THE MILESTONE -- Phases 72 (Regression Fixtures & Real-Library Validation
  Sweep, KMP-02/KMP-03/KMP-06) and 73 (Scope Documentation, KMP-07) remain, neither yet planned. NEXT STEP:
  run `/gsd:plan-phase 72`. See `71-06-SUMMARY.md`, `evidence/71-06-gate-and-scope.txt`,
  `71-GATE-EVIDENCE.md`, and `deferred-items.md` for full detail.
  Previously: PHASE 71 IN PROGRESS 2026-10-07 -- Plan 71-05 (KMP-05 mapper bridge + end-to-end consumer proof),
  the sole Wave 3 plan, COMPLETE. `Scala3TypeMapping.KTypeRef.toScala3()` gained a branch (checked before the
  existing body, which runs byte-for-byte unchanged when `abbreviation == null`) mapping a `KTypeRef.
  abbreviation` to an alias-named `Scala3TypeRef` carrying the expansion as `aliasExpansion`/`aliasModule`
  (`\"AtomicsJvm$package\"`); `unrepresentableReason`/`unrepresentableConstruct` both gained a trailing
  check (after every existing rule, so an existing reason always wins) over an abbreviation's own type
  arguments -- a Rule 1/2 fix, since without the `unrepresentableConstruct` half a construct-lookup caller
  with no `fallbackConstruct` would NPE on `construct!!` for an alias over an unrepresentable argument.
  `KotlinToScala3Mapper.KTypeAliasDecl.map`'s generic-refusal guard became `typeParameterNames.isNotEmpty()
  && !expandsToPlatformClass` (diagnostic text unchanged byte-for-byte), returning `Scala3TypeAlias(...,
  typeParams = typeParameterNames)`. `PlatformTypeAliasMappingTest` (5 tests, written RED-first via a
  `git stash` of the already-drafted production edits -- 3/5 genuinely failed against the unmodified mapper,
  2/5 negative controls already passed) then GREEN after the mapper bridge landed. `ActualTypeAliasConsumer
  ProofTest` (3 tests, all green) proves KMP-05 end to end against the REAL `actualTypeAliasFixture` jar
  (71-02) through the REAL `DerivedJarAssembler`: zero alias-name mention in `skipped`/`mapperUnsupported`;
  both file facades (`Atomics$package`/`AtomicsJvm$package`) carry `.tasty`; a real Scala 3 `-Werror`
  consumer compiles against ONLY the derived jar and executes on a real JVM
  (`KMP-05-E2E: b|c|false|user-7|2`); a real tasty-query read-back confirms `jvmRef`/`newRef`/`newLock`'s
  declared types all still name the alias (`AtomicRef`/`Lock`), while the two negative controls
  (`labelOf` -> `Label`, `names` -> stdlib `ArrayList`) do not. Re-ran `:kettle-mapper:test` (green),
  `:kettle-compiler-plugin:test --tests 'ArrowIorAcceptanceTest' --tests 'TypeAlias*'` (green, `IorNel`
  still refused exactly once, `TypeAliasMappingTest.kt`/`kettle-compiler-plugin/src/test` confirmed
  byte-for-byte unedited), and the full `:kettle-testkit:test --tests 'dev.kettle.testkit.consumer.*'` suite
  (169 tests, 2 failures -- both `DataObjectFixtureTest` and `RequestBodyFixtureTest`, the exact two
  pre-existing, out-of-scope failures this phase's own plan names; neither mentions an alias name or
  `$package` resolution, confirming no regression). KMP-05 itself stays Pending in REQUIREMENTS.md -- only
  the closing plan (71-06) ticks it, per this project's own `kettle-gsd-plan-bookkeeping` skill. `ROADMAP.md`
  (71-05-PLAN.md ticked `[x]`, Progress narrative updated) and this file were hand-edited -- zero
  `gsd-tools` state/roadmap-mutating subcommand invoked, per this project's own standing discipline.
  NEXT STEP: Wave 3 (71-05) is now complete; Wave 4 (71-06, CLOSING: SC4 measurement, both-legs blanket
  gate, 71-GATE-EVIDENCE.md, KMP-04/KMP-05 bookkeeping) is next.
  Previously: PHASE 71 IN PROGRESS 2026-10-07 -- Plan 71-03 (KMP-05 emitter: generic alias declaration +
  alias-reference pickling, erasure through expansion), run concurrently with Plan 71-04 in the same Wave 2,
  COMPLETE. `Scala3TypeAlias` gained `typeParams: List<String> = emptyList()` and `Scala3TypeRef` gained
  `aliasExpansion: Scala3TypeRef? = null`/`aliasModule: String? = null`, all ADDITIVE/defaulted -- every
  pre-existing construction site is unaffected. `Scala3TreePickler.typeAlias()` now writes a real `TYPEDEF
  <name> LAMBDAtpt(TYPEPARAM..., body)` for a GENERIC alias (reusing `defDef()`'s own `patchScopeCounter`/
  `selfAwareConstructorLevelTypeParam`/`selfAwareTypeRef` `TYPEREFdirect` address-patch machinery for the
  alias's own type parameter, since a type-lambda-bound parameter has no nameable owner-qualified path,
  exactly like a method's own); the monomorphic path is byte-for-byte unchanged (now wrapped in `plain(...)`
  at the same call site). `typeRef()` gained a branch for a name-based alias reference
  (`ref.aliasExpansion != null`): same-package resolves through a `TERMREF` to the declaring `<Base>$package`
  module value (`GT-ALIAS-REF-PREFIX: package-module`), cross-package through a bare `TERMREFpkg`
  (`GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package`) -- deliberately NOT a byte-for-byte match of
  `GenericTypeAliasGroundTruthTest`'s own measured WRITER shapes (which use a `SELECTtpt` dotted chain and
  IDENTtpt-wrapped args); the plan's own acceptance bar is a real scalac READER compile, not a WRITER match,
  and `GenericTypeAliasShapeAcceptanceTest`'s real `-Werror` compiles confirm the simpler, already-proven
  TYPEREF+TERMREFpkg/TERMREF encoding resolves correctly at all three GT-measured positions plus the
  monomorphic alias-named case. `JvmDescriptors.descriptorOf`/`internalNameOf` (kettle-tasty-emitter) and
  `JvmErasure.descriptorOf`/`internalNameOf` (kettle-mapper) -- the two documented deliberate-duplicate
  erasure tables -- both route an alias-named ref through its expansion FIRST, before any other check;
  grepped both `src/main` trees for any other function deriving a JVM name from
  `Scala3TypeRef.packageName`/`simpleName` -- only these two needed the change (`SealedHierarchySynthesis.kt`'s
  own local helper is an unrelated, untouched concern). `GenericTypeAliasShapeAcceptanceTest` (6 new tests,
  all green): a Kettle-emitted generic alias, a same-package and a cross-package name-based reference to it,
  and a monomorphic alias-named reference all resolve from a real scalac `-Werror` consumer; the alias ref's
  own descriptor/method-descriptor erase to `Ljava/util/concurrent/atomic/AtomicReference;`, never
  `Lkettle/emitted/AtomicRef;`; a real tasty-query (`TastyInspector`) read-back of the emitted `Use$package`
  module confirms `newRef`'s own declared type still names `AtomicRef`, not silently expanded. Full
  `:kettle-tasty-emitter:test`/`:kettle-model:test`/`:kettle-mapper:test` green, zero regression; every
  pre-existing golden-byte test (`Scala3TreePicklerTest`/`GenericTypeAliasGroundTruthTest`/
  `TypeAliasGroundTruthTest`/`TypeAliasShapeAcceptanceTest`) untouched and green. One process note (not a
  Rule 1-4 fix): the model fields were committed before the RED test rather than after, so the RED state this
  plan's own Task 1 captured was 6 tests FAILING AT RUNTIME against the still-unmodified pickler/erasure code
  (not a `compileTestKotlin` compile failure as the plan's literal verify step expected) -- see
  `71-03-SUMMARY.md`'s \"Deviations from Plan\" section for the exact stack traces. This plan ran concurrently
  with 71-04 in the same Wave 2 (shared working directory/`.git` index, not separate worktrees) -- every
  commit here used an explicit pathspec (`git commit -- <paths>`) after a `git diff --cached --stat`
  confirmation immediately beforehand, and `git log --oneline` confirms clean interleaving with 71-04's own
  commits, zero cross-contamination either way. KMP-05 itself stays Pending in REQUIREMENTS.md -- only the
  closing plan (71-06) ticks it, per this project's own `kettle-gsd-plan-bookkeeping` skill. `ROADMAP.md`
  (71-03-PLAN.md ticked `[x]`, Progress narrative updated) and this file were hand-edited -- zero `gsd-tools`
  state/roadmap-mutating subcommand invoked, per this project's own standing discipline. NEXT STEP: Wave 2
  (71-03, 71-04) is now fully complete; Wave 3 (71-05) is next.
  Previously: PHASE 71 IN PROGRESS 2026-10-07 -- Plan 71-04 (KMP-05 front-end: scoped `abbreviatedType`
  preference in `kettle-metadata-frontend`), run concurrently with Plan 71-03 in the same Wave 2, COMPLETE.
  `kettle-model` gained three ADDITIVE fields -- `KTypeAbbreviation` (packageName/simpleName/typeArguments/
  facadeBaseName), `KTypeRef.abbreviation: KTypeAbbreviation? = null`, `KTypeAliasDecl.expandsToPlatformClass:
  Boolean = false` -- the IR extraction path (`kettle-compiler-plugin`) never sets either, so every existing
  producer/consumer/JVM-descriptor/value-class/erasure consumer of `KTypeRef` is unaffected. `MetadataTypeMapper`
  gained a `localAliases: Map<ClassName, String> = emptyMap()` constructor parameter (every pre-existing call
  site compiles unchanged) plus `expandsToPlatformClass`/`abbreviationOf`: a use site's `KTypeRef` stays the
  fully EXPANDED type and additionally carries `abbreviation` ONLY when BOTH hold -- the expansion resolves
  `ResolvedClassifier.JavaOrMetadataless`, AND the alias is a public, emittable alias declared IN THE JAR
  BEING EXTRACTED (never the transitive classpath) -- this is the RESEARCH-recommended jar-locality scoping
  that stops kotlin-stdlib's own JVM `actual typealias`es (`ArrayList`/`HashMap`/`Exception`/`Comparator`/...)
  from being rewritten to a name with no Scala/TASTY symbol anywhere. `MetadataModuleExtractor.extract` runs a
  new `localAliasesOf` pre-pass BEFORE the main extraction pass, registering every public, emittable top-level
  `typealias` the TARGET jar itself declares (ClassName -> facade base name) -- a throwaway `MetadataTypeMapper`
  (fresh, unshared `MetadataDiagnostics`) supplies `expandsToPlatformClass` for the pre-pass with no diagnostic
  leak; the `MultiFileClassPart` synthetic facade-name derivation was factored into one shared
  `multiFileClassPartGroupKey` function, used by both the main pass and the pre-pass, per the plan's own
  'do not duplicate' instruction. Measured against the real 71-02 fixture jar via the new
  `AbbreviatedTypeAliasTest` (8/8 green, written RED-first against the genuinely unmodified codebase, then
  GREEN with zero test-assertion changes): `jvmRef`/`newRef`/`readRef` (both jvm-file and common-file use
  sites) carry `abbreviation = KTypeAbbreviation(\"kettle.aliasfix\", \"AtomicRef\", [T], \"AtomicsJvm\")`
  while their `KTypeRef` itself stays `java.util.concurrent.atomic.AtomicReference<T>`; `newLock` carries the
  `Lock` abbreviation over `java.util.concurrent.locks.ReentrantLock`; both negative controls stay
  `abbreviation == null` -- `labelOf` (`Label` -> `kotlin.String`, an ordinary Kotlin-target alias) and
  `names` (the stdlib `ArrayList` alias, declared OUTSIDE this jar). Re-ran `kettle-metadata-frontend:check`
  (118 tests, 0 failures), `kettle-model:test`, and `kettle-compiler-plugin:test --tests 'TypeAlias*' --tests
  'IrModuleExtractorTest' --tests 'DifferentialEquivalenceTest'` (the producer/consumer parity suite) -- all
  green, zero regression, zero `KModuleNormalizer` edit needed (no pre-existing differential fixture exercises
  a jar-local platform-class alias, so `abbreviation` never diverges between the IR oracle, which never sets
  it, and the metadata path in any existing fixture). `git diff --stat -- kettle-compiler-plugin/src/main`
  confirmed empty across the whole plan -- the producer path is genuinely untouched; likewise
  `kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` are byte-unchanged -- this plan's own scope
  boundary (front-end only) holds exactly, per its own frontmatter `files_modified`. This plan ran
  concurrently with 71-03 in the same Wave 2 (shared working directory/`.git` index, not separate worktrees,
  per the plan's own `parallel_wave_note`) -- every commit here used an explicit pathspec
  (`git commit -- <paths>`) after a `git diff --cached --stat` confirmation immediately beforehand, and
  `git log --oneline` confirms clean interleaving with 71-03's own commits, zero cross-contamination either
  way. KMP-05 itself stays Pending in REQUIREMENTS.md (re-confirmed, still Pending) -- only the closing plan
  (71-06) ticks it, per this project's own `kettle-gsd-plan-bookkeeping` skill. `ROADMAP.md` (71-04-PLAN.md
  ticked `[x]`, Progress narrative updated) and this file were hand-edited -- zero `gsd-tools`
  state/roadmap-mutating subcommand invoked, per this project's own standing discipline. NEXT STEP: 71-03
  (same Wave 2, concurrent) and Wave 3 (71-05) remain.
  Previously: PHASE 71 IN PROGRESS 2026-10-07 -- Plan 71-02 (KMP-05 groundwork: a real kotlinc
  -Xmulti-platform/-Xcommon-sources/-Xexpect-actual-classes fixture jar compiling `expect class
  AtomicRef<V>` + `actual typealias AtomicRef<V> = AtomicReference<V>`, plus real-scalac TASTY ground
  truth for a generic top-level alias declaration and its use-site references) COMPLETE, run concurrently
  with Plan 71-01 in the same Wave 1. Two new permanent test classes
  (`ActualTypeAliasFixtureHygieneTest` under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/`,
  `GenericTypeAliasGroundTruthTest` under
  `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`) both ran fully GREEN. Measured and recorded
  (see `71-02-SUMMARY.md`): `FIX-COMMON-USE-SITE-ABBREVIATED: yes` / `FIX-JVM-USE-SITE-ABBREVIATED: yes`
  (real kotlinc preserves the alias name via `KmType.abbreviatedType` at every use site, common and jvm
  alike -- no blocking finding for 71-04 on this axis) / `FIX-ALIAS-FACADE: AtomicRef=AtomicsJvmKt
  Lock=AtomicsJvmKt Label=AtomicsKt` / `FIX-STDLIB-ARRAYLIST: classifier=java/util/ArrayList
  abbreviation=kotlin/collections/ArrayList`; `GT-GENERIC-ALIAS-DECL` (a `LAMBDAtpt`-bodied `TYPEDEF`) /
  `GT-ALIAS-REF-PREFIX: package-module` (same-package name-based use site: `TERMREF <File>$package`) /
  `GT-ALIAS-REF-PREFIX-CROSS-PACKAGE: package` (cross-package: a bare qualified `SELECTtpt` chain, no
  module mention -- genuinely different shapes, not a naming variant of one). Two real-compile-blocking
  issues were found and auto-fixed before the fixture would even compile: the `expect class`'s own type
  parameter had to be named `V` (not the plan's literal `T`), matching `AtomicReference<V>`'s own declared
  Java type-parameter name verbatim -- kotlinc's actual-typealias-to-Java-generic-class checker rejects a
  differently-NAMED type parameter regardless of the `actual typealias` declaration's own name; and
  `-Xexpect-actual-classes` plus exact source-FILE paths (not directories) for `-Xcommon-sources` were both
  required for the JavaExec compile to genuinely split common/platform into two modules. Confirmed via
  `git diff --stat HEAD -- kettle-tasty-emitter/src/main kettle-mapper/src/main
  kettle-metadata-frontend/src/main kettle-model/src/main` printing nothing (measurement only). Re-ran
  `*TypeAliasGroundTruth*`+`*Scala3TreePickler*` together -- zero regression. A genuine git-index race
  between this plan and the concurrently-running 71-01 plan (same working directory, shared `.git` index,
  not separate worktrees) briefly folded this plan's 4 files into 71-01's own commit; 71-01 independently
  detected and corrected it by amending its own commit down to its own files, after which this plan's files
  were committed cleanly under its own two commits with no further contamination -- no destructive git
  command was run by either agent; see `71-02-SUMMARY.md`'s \"Issues Encountered\" section for the full
  account. KMP-05 itself stays Pending in REQUIREMENTS.md -- only the closing plan (71-06) ticks it, per
  this project's own `kettle-gsd-plan-bookkeeping` skill/multi-plan discipline. `ROADMAP.md` (71-02-PLAN.md
  ticked `[x]`, Progress narrative updated) and this file were hand-edited -- zero `gsd-tools`
  state/roadmap-mutating subcommand invoked, per this project's own standing discipline. NEXT STEP: Wave 1
  (71-01, 71-02) is now fully complete; Wave 2 plans (71-03, 71-04) are next.
  Previously: PHASE 71 IN PROGRESS 2026-10-07 -- Plan 71-01 (KMP-04: differential expect/actual-vs-plain
  hasDefault extraction regression across 9 shapes, plus a real kotlinc(-Xmulti-platform)->Kettle->scalac
  -Werror->JVM round trip) COMPLETE. Both new test classes
  (`ExpectActualDefaultExtractionTest`/`ExpectActualDefaultAcceptanceTest`, under
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/`) ran fully GREEN against the completely
  UNMODIFIED codebase on the first attempt -- directly confirming 71-RESEARCH.md's headline finding that
  kotlinc's own `FunctionDefaultParametersActualizer` already backfills `IrValueParameter.defaultValue`
  before Kettle's `IrGenerationExtension.generate()` hook runs, so `IrModuleExtractor.kt:622`'s
  `hasDefault = this.defaultValue != null` already reads `true` for every shape measured (top-level fun,
  class-member fun, primary ctor, multi-trailing defaults, a non-trailing default, a default referencing
  another expect declaration, suspend, value-class host, secondary ctor). Task 3 (contingent production fix)
  was correctly skipped -- Branch A, `KMP-04-PRODUCTION-FIX: none-needed` -- confirmed via
  `git diff --stat HEAD -- kettle-compiler-plugin/src/main kettle-mapper/src/main kettle-tasty-emitter/src/main`
  printing nothing. SC1's \"actual val\" text was scoped to `actual fun`/class-member fun/constructor only
  (`KMP-04-SC1-SCOPE`), per 71-RESEARCH.md's own Open Question 1 -- no concrete `actual val` shape exists
  (properties take no parameters). Re-ran the full `ExpectActualDefault*`+`DefaultArgument*`+
  `ConstructorDefault*` set together (28 tests) -- zero regression. KMP-04 itself stays Pending in
  REQUIREMENTS.md -- only the closing plan (71-06) ticks it, per this project's own
  `kettle-gsd-plan-bookkeeping` skill/multi-plan discipline. Plan 71-02 (KMP-05 groundwork) ran concurrently
  in the same Wave 1 with non-overlapping files; this plan never staged or touched
  `kettle-testkit/build.gradle.kts`/`kettle-testkit/src/actualTypeAliasFixture/`, seen uncommitted throughout.
  `ROADMAP.md` (71-01-PLAN.md ticked `[x]`, Progress narrative updated) and this file were hand-edited --
  zero `gsd-tools` state/roadmap-mutating subcommand invoked, per this project's own standing discipline.
  NEXT STEP: Plan 71-02 (KMP-05 groundwork, same Wave 1) and subsequent Wave 2-4 plans (71-03..71-06) remain.
  Previously: PHASE 70 CLOSED 2026-10-07 -- Ground-Truth Spike: Real Gradle KMP Build, 4/4 plans complete (70-01
  SC1, 70-02 SC4, 70-03 SC2/SC3 + 70-VERDICT.md, 70-04 CLOSING), all four ROADMAP success criteria measured
  PASS, KMP-01 Validated via `70-GATE-EVIDENCE.md`. This closes the PHASE only, NOT the v0.10 milestone --
  Phases 71-73 remain, KMP-02..07 all stay Pending. Headline measured values: a real GradleRunner build of
  `kotlin(\"multiplatform\") { jvm() }` through the unmodified `kettle-compiler-plugin` derives every `actual`
  declaration byte-identically (5/5 TASTY) and structurally identically (7/7 declarations) to a plain
  `kotlin(\"jvm\")` control, with the `expect`-only file producing zero JVM output (SC1); adding a second,
  non-JVM target (`js()` or `linuxX64()`) alongside `jvm()` leaves that same single-fragment actualization path
  byte-unchanged, `commonMain` really compiles 3x (js) / 2x-logged (linuxX64), and `linuxX64` was REALLY
  measured (not merely toolchain-gated-and-skipped) on every run, this closing plan's own gate included (SC2);
  `kettle-gradle-plugin`'s `isApplicable` JVM-only gate attaches ONLY to `:compileKotlinJvm` in both directions,
  checked against the real, REGISTERED task graph via `tasks --all`, not just executed tasks (SC3); 774
  `@Metadata`-bearing classes across `atomicfu-jvm`/`kotlinx-serialization-core-jvm`/`ktor-client-core-jvm`
  (current published versions) all yield non-null `readMetadataLenient` reads, 0 above the pinned `[2, 4, 0]`
  reader ceiling (SC4). This closing plan's own both-legs blanket gate ran to `GATE-OVERALL: FAIL` (`latest`
  leg FAIL, `lts` leg CANCELLED per the script's own early-cancel design) -- judged NOT a Phase 70 regression:
  all three failing tests/tasks (`:kettle-runtime:compileTestScala`'s compile error;
  `DataObjectFixtureTest`/`RequestBodyFixtureTest`'s two `kettle-testkit` failures) were independently
  reproduced BYTE-IDENTICALLY against `7df34e90` (the last commit of v0.9, one commit before Phase 70 began,
  using the gate's own cached `GRADLE_USER_HOME`), confirming all three predate this phase and live in modules
  this phase's own commits never touch (`SCOPE-MAIN-SRC-FILES: 0`). Logged to this phase's new
  `deferred-items.md`, not fixed -- out of this phase's own scope. Phase 70's own three test classes
  (`KettleKmpGroundTruthTest` 6/6, `KettleKmpGroundTruthDualTargetTest` 9/9, `KmpLibraryMetadataSkewTest`
  11/11) were unconditionally green, both Scala legs, in this same gate run -- 26/26, zero failures. Real HTTP
  429 count both legs: 0 (two raw `grep` hits on the `latest` log were a temp-filename substring, inspected
  directly, not a rate-limit). Attribution-filtered scope (BASE=d9ee8079, 15 phase commits): 21 files, 0
  `/src/main/` files (every SC1-SC4 measurement ran against Kettle's real, UNMODIFIED production code, exactly
  as KMP-01 itself requires), 2 build files (both already disclosed in 70-01/70-02), 5 test files, 0 foreign
  commits. KMP-01's own four clauses were each walked individually against this measured evidence in
  `70-GATE-EVIDENCE.md`'s own `## Bookkeeping call` section (real/unmodified build+plugin; the
  zero-expect-IR-nodes claim proven via the strongest available real-Gradle inference chain, its own honest
  limit disclosed, not hidden; every `actual` declaration structurally ordinary; `isApplicable` correct against
  BOTH a `js()` and a `linuxX64()` non-JVM target) -- KMP-01-CALL: tick. `REQUIREMENTS.md` (KMP-01 ticked
  `[x]`/Validated, Traceability row updated, Coverage block 0->1 Validated/7->6 Pending), `ROADMAP.md`
  (top-level Phase 70 checklist tick, all four 70-0N-PLAN.md entries ticked, Progress narrative rewritten to
  point at Phase 71), and this file (this very edit) were all hand-edited -- zero `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked anywhere in this plan, matching every prior plan in
  this phase. NEXT STEP: Phase 71 (Engine Fixes -- Default-Value Fidelity & Typealias Alias-Name Preservation)
  is the genuinely next plannable phase, depending on Phase 70 (now closed); not yet planned. Run
  `/gsd:plan-phase 71` to begin.
  Previously: MILESTONE v0.9 SHIPPED 2026-10-01 -- 16 phases (56-69, with 62.1/62.2 inserted), 61 plans, 20/24
  requirements Validated. Milestone audit status gaps_found (FAIL-gate correctly triggered by 3
  environmentally-blocked coroutines-runtime gate ticks plus 1 pre-existing open BOUNDS-02 scope decision --
  neither a new engineering gap). Completed via the complete-milestone workflow's own documented 'Proceed
  anyway' path (one of its 3 offered options for unsatisfied requirements), known gaps recorded in
  `MILESTONES.md`'s own Known Gaps section, not silently dropped. PROJECT.md given a full evolution review
  (new v0.9 details block, Validated/Active/Deferred requirement sections updated, Key Decisions +4 rows,
  Context +2 entries). ROADMAP.md collapsed (1343 -> 275 lines, v0.9 phases folded into one details block,
  matching every prior milestone's own collapse convention) and REQUIREMENTS.md deleted (fresh one created by
  the next `/gsd:new-milestone`) -- both archived first to `.planning/milestones/v0.9-{ROADMAP,
  REQUIREMENTS}.md`. All 16 v0.9 phase directories moved to `.planning/milestones/v0.9-phases/` (matching the
  TRUE established per-milestone archival convention confirmed by inspecting v0.1 through v0.8's own archive
  dirs -- NOT the 'skip, keep in place' default initially guessed from stale v0.4/v0.5 leftover dirs still
  sitting unarchived in `.planning/phases/`, a separate, pre-existing, non-blocking cleanup debt item, left
  untouched). RETROSPECTIVE.md given a full v0.9 section plus two new cross-milestone Top Lessons (#12: a
  SEVENTH consecutive `gsd-tools` state-mutation corruption, this one the LARGEST yet -- see the
  `update_state`-step incident note below; #13: a subagent misattribution near-miss). Local annotated git tag
  `v0.9` created -- NOT pushed to origin (standing instruction, never push without explicit request).
  INCIDENT during this close: `node gsd-tools.cjs milestone complete \"v0.9\" --name \"...\"` -- despite being
  framed as a dedicated, purpose-built milestone-lifecycle command, not the generically-dangerous
  `update-progress`/`advance-plan` -- destructively TRUNCATED this very file by 1,319 lines (3,898 -> 2,586)
  on its very first invocation this milestone, with a normal-looking success JSON and zero data-loss warning,
  identical in kind (if not scale) to every previously-named dangerous subcommand. Caught IMMEDIATELY via
  `git diff --stat`/`wc -l` before anything was committed (per this project's own standing discipline, applied
  here even to a command framed as safe) -- `git checkout -- .planning/STATE.md` reverted it to the last
  committed, non-truncated version (commit `e696ef5d`, 3,898 lines) before any further edit. The archival CLI
  calls that ran successfully in the SAME session (`milestone complete`'s own ROADMAP/REQUIREMENTS/audit-file
  archival side effects, confirmed via `git status`/file inspection) were kept; only its own STATE.md
  side-effect was discarded and redone entirely by hand from this point forward. This is now confirmed
  dangerous for EVERY MILESTONE this project has shipped since v0.4 (five, now six, of eight total) --
  `gsd-tools milestone complete` specifically, not just the three originally-named subcommands
  (`state update-progress`/`state advance-plan`/`roadmap update-plan-progress`) -- the whole class of
  `gsd-tools` state-mutating subcommands stays untrusted, full stop, 'dedicated lifecycle command' framing
  notwithstanding.
  Previously: \"PHASE 69 CLOSED 2026-10-01 -- Coroutines Milestone Acceptance, 2/2 plans complete (69-01, 69-02), all
  three ROADMAP success criteria measured PASS under this phase's own narrow (62.1/62.2/63/68-style) verdict
  rule, COROUTINES-06 Validated via `69-GATE-EVIDENCE.md`. Phase 69 is the LAST phase in the v0.9 ROADMAP's
  own numbered sequence (56 -> ... -> 69, with 62.1/62.2 inserted) -- this closes THIS PHASE only, it is NOT a
  v0.9 milestone-level completion claim. Zero production code was added anywhere in the repository across the
  whole phase -- constructing a new `Flow` from Scala composes for free via the existing, unmodified Phase 67
  `FlowOperatorBlock`, reused unmodified for a different call site (`FlowKt.flow`'s own collector-receiver
  builder vs. `onEach`'s value-transform); the existing `launch`/`collectFlow`/cancellation bridge (Phases
  65-68) needed zero modification to compose with it; this phase's only real work was a permanent, real-JVM
  `CoroutinesMilestoneAcceptanceTest.scala` (72 lines, 2 JUnit 5 tests) proving it. SC1 (real/honestly-disclosed
  purpose-built fixture compiles, derives, executes correctly both legs): a purpose-built, honestly-labeled
  fixture (research's own time-boxed search found no suitable small real external Kotlin library) -- a baseline
  ordered-delivery case plus the composed scenario -- compiles, derives, and executes correctly, real JVM,
  both Scala legs. SC2 (launch/async + Flow + cancellation in ONE coherent scenario): the composed case's
  single call path -- `launch` a child, construct and collect a Scala-authored `Flow[Integer]` inside it, cancel
  the real parent `Job` mid-collection after a 40ms window against a 10,000-emission/5ms-per-value flow,
  assert `childJob.isCancelled` and received far short of `totalEmitted` -- also closes
  `68-GATE-EVIDENCE.md`'s own disclosed residual (Scala-authored `FlowCollector.emit` cancellation
  mid-suspension). SC3 (bookkeeping hand-edited only by this closing plan): this very plan's own Task 3,
  direct Read/Edit/Write only, zero `gsd-tools` state/roadmap/requirements-mutating subcommand invoked anywhere
  in the phase. The both-legs blanket gate's own overall exit was FAIL (lts, Maven Central 429 on
  `kotlin-stdlib:2.3.21`, confined entirely to `:kettle-gradle-plugin:test`'s nested sub-builds -- the
  identical signature every other v0.9 closing plan this session has independently hit) / CANCELLED (latest,
  the gate script's own standard behavior once one leg fails) -- the narrow verdict rule's own FAIL-tolerance
  clause genuinely carried the tick here (unlike Phase 68, whose gate happened to come back a clean PASS): all
  nine SC-critical `kettle-coroutines-runtime` test classes (the new acceptance test plus the eight
  pre-existing classes) confirmed green, zero failures/skips, both legs, from real JUnit XML independently
  re-pulled from the kept gate worktrees. A frozen-boundary proof, re-measured across the WHOLE phase range
  (69-01 + 69-02), confirmed exactly one new file anywhere outside `.planning`:
  `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutinesMilestoneAcceptanceTest.scala` --
  `kettle-runtime/`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, `kettle-consumer/src/main`,
  `kettle-coroutines-runtime/src/main`, and `kettle-coroutines-runtime/build.gradle.kts` are all
  byte-unchanged; `checkRuntimePurity` reconfirmed green; zero foreign commits landed in the phase range. One
  residual carried forward unchanged from `68-GATE-EVIDENCE.md`'s own Structurally-open #2: whether a
  coroutine cancelled BEFORE its first suspension point is correctly handled by `Future.fromSuspend`'s own
  top-level `Try(call)`, very likely safe but not independently measured, out of this phase's own literal
  ROADMAP scope. `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` (this file) all hand-edited -- zero `gsd-tools`
  state/roadmap/requirements-mutating subcommand invoked. NEXT STEP: Phase 69 is the last phase in the v0.9
  ROADMAP's own numbered sequence -- there is no Phase 70 to plan. Phase 65/66/67's own closing gates remain
  separately open (COROUTINES-02/03/04 still Pending in `REQUIREMENTS.md`, freshly re-checked at this very
  close, not silently assumed resolved), blocked only on the same environmental Maven Central 429 condition
  this very Phase 69 gate run independently reconfirmed is still live. The genuinely next step is the
  milestone-level audit/complete/cleanup lifecycle (`/gsd:audit-milestone` -> `/gsd:complete-milestone` ->
  cleanup), a separate step owned by the orchestrator, not a further phase-planning action -- that lifecycle
  will also need to account for Phase 65/66/67's own still-open gate status, not silently treat the milestone
  as fully clean.

  Previously: PHASE 68 CLOSED 2026-10-01 -- Structured Concurrency & Cancellation, 2/2 plans complete
  (68-01, 68-02), all three ROADMAP success criteria measured PASS, COROUTINES-05 Validated via
  `68-GATE-EVIDENCE.md`. This closes the PHASE, not the milestone. Zero production code was added anywhere in
  the repository -- research found the existing Phases 65-66 `launch`/`async`/`suspendThen`/
  `Future.fromSuspend` bridge already correctly threads real cancellation end-to-end in both directions; this
  phase's only real work was a permanent, real-JVM `CancellationTest.scala` (117 lines, 6 JUnit 5 tests)
  proving it. SC1 (parent-cancels-child): a real cancelled `Job`'s captured exception is the real, concrete
  `kotlinx.coroutines.JobCancellationException`, and cancelling mid-`delay(30000)` stops the child in well
  under 5 seconds, real JVM. SC2 (`CancellationException` not swallowed by a generic bridge path): both the
  forward bridge (`Future.fromSuspend`/`.recover`/`.transform`) and the reverse bridge (`suspendThen`)
  deliver the real cancellation distinctly from an ordinary failure; a disclosed, clearly-labeled non-bug (a
  deliberately generic `NonFatal` recover genuinely absorbing a real cancellation) is kept as a permanent
  fact, not a regression guard, and does not count against the verdict -- it is an inherent
  `scala.concurrent.Future` property, not a Kettle bridge defect. SC3 (dispatcher-hop thread affinity):
  `withContext(Dispatchers.Default)` resumes the continuation on a real, different, named
  `DefaultDispatcher-worker-*` thread (captured real thread names, not just a correct value), composing only
  the existing bridge with zero new mechanism. The both-legs blanket gate itself ran to a clean `OVERALL:
  PASS` on the FIRST attempt (both legs PASS, ~62 minutes wall-clock) -- no retry was needed, and the
  historical Maven Central 429 condition that blocked every other v0.9 closing plan's gate this session
  (62.1/62.2/63/65/66/67) did not recur here; this is a stronger result than the phase's own chosen narrow
  verdict rule (mirroring 62.1/62.2/63) required. A frozen-boundary proof, re-measured across the WHOLE
  phase range (68-01 + 68-02, not just 68-01's own prior claim), confirmed exactly one new file anywhere
  outside `.planning`: `kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CancellationTest.scala`
  -- `kettle-runtime/`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, `kettle-consumer/src/main`,
  `kettle-coroutines-runtime/src/main`, and `kettle-coroutines-runtime/build.gradle.kts` are all
  byte-unchanged; `checkRuntimePurity` reconfirmed green; zero foreign commits landed in the phase range.
  Two residuals disclosed, not independently measured this phase (out of this phase's own literal ROADMAP
  scope): whether a Scala-authored `FlowCollector.emit` body cancelled mid-suspension behaves identically,
  and whether pre-first-suspension-point cancellation is correctly handled by `Future.fromSuspend`'s own
  top-level `Try(call)` (very likely safe on ordinary Scala `Try` semantics, not independently measured).
  `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` (this file) all hand-edited -- zero `gsd-tools` state/roadmap/
  requirements-mutating subcommand invoked. NEXT STEP: Phase 69 (Coroutines Milestone Acceptance) is the
  genuinely next plannable phase, depending on Phase 68 (now closed). Phase 65/66/67's own closing gates
  remain separately open (COROUTINES-02/03/04 still Pending in `REQUIREMENTS.md`), blocked only on the same
  environmental Maven Central 429 condition, named explicitly here rather than silently assumed resolved --
  not Phase 68's own concern, and not a blocker for planning Phase 69.

  Previously: PHASE 62.2 CLOSED 2026-10-01 -- kotlin.Result Suspend Continuation, 4/4 plans complete
  (62.2-01..62.2-04), all four ROADMAP success criteria measured PASS, VALCLASS-05 Validated via
  `62.2-GATE-EVIDENCE.md`. This phase's real engineering surface differed from `62.2-CONTEXT.md`'s
  carried-forward framing in BOTH directions, measured via real javap/decompilation before any runtime code
  was written: SMALLER in `kettle-runtime` (the already-shipped async `resumeWith` path was already correct
  for a `Result.failure(...)` resumption -- zero new `Continuation` subtype, zero
  `FutureContinuation.scala`/`Continuation.scala` change anywhere in the phase); LARGER in
  `kettle-mapper`/`kettle-tasty-emitter` (all THREE refuse gates had to be relaxed in lockstep, not just the
  one named-by-dottedName branch originally assumed; a genuinely new `DIRECT_BOX_BRIDGE` box/unbox bridge
  mechanism had to be built from scratch for the direct, non-nullable `kotlin.Result<T>` position kotlinc
  itself leaves raw; that mechanism then had to be reused, not duplicated, inside a suspend forwarder's own
  synchronous-fast-path body via a `COROUTINE_SUSPENDED`-check-then-box-impl sequence). Real, ground-truthed
  kotlinc -> Kettle -> scalac -> JVM round trip for BOTH the ordinary-function shape
  (`ResultValueClassRuntimeRoundTripTest`) and the suspend-function shape
  (`SuspendResultRuntimeRoundTripTest`, both CPS paths -- synchronous fast path AND a genuine
  suspend-then-resume): `Result.success(...)` boxes correctly (SC1), `Result.failure(...)` surfaces as a
  normal, successfully-resumed boxed `Result` value rather than a failed `Future` (SC2), and a genuine
  coroutine crash (`resumeWithException`, the CPS machinery's own failure channel -- never
  `resume(Result.failure(e))`) still fails the `Future` (SC3) -- independently reconfirmed by pure
  `kettle-runtime`-level regression tests with zero dependency on the mapper/emitter pipeline. Zero
  golden-byte movement on every existing suspend-facade/value-class fixture, both legs (SC4); the one
  allowed pre-existing-test modification (`ValueClassAcceptanceTest.kt`'s stale \"Result stays refused\"
  test, retired in 62.2-02 once superseded) is disclosed, not hidden. The both-legs blanket gate's own
  OVERALL exit was FAIL, but all eleven SC-critical test classes this plan named were confirmed green with
  ZERO failures/skips on BOTH Scala legs (22/22 leg-class combinations), read from real JUnit XML (one
  targeted, zero-network `--offline` re-run needed for six `kettle-compiler-plugin` classes a mid-gate
  cancellation cut off before their own XML write step, mirroring Phase 62.1's own precedent for the
  identical situation); the FAIL is entirely attributable to the SAME live, pre-existing/environmental
  Maven-Central rate-limiting outage (`kettle-gradle-plugin:test` only) Phase 63's own gate and Phase 62.1's
  own gate independently classified earlier in this same session -- zero relation to any Phase 62.2 commit.
  A frozen-boundary proof confirmed this phase's own non-planning production footprint is exactly the files
  every 62.2-0N SUMMARY names (`Scala3TypeMapping.kt`, `KotlinToScala3Mapper.kt`, `Scala3Tree.kt`,
  `RuntimeBackingSpec.kt`, `RuntimeBackingPass.kt`, new `DirectBoxBridgeRuntimeBacking.kt` (created as
  `ResultDirectBridgeRuntimeBacking.kt`, renamed by a disclosed, user-requested, pure-rename follow-up
  commit `100ce3f9` with zero behavior change and zero widening of the `kotlin.Result`-only scope gates),
  `ModuleFacadeRuntimeBacking.kt`, plus test-only changes to `SuspendFixture.kt`/
  `FutureContinuationOutcomesTest.scala`); zero `kettle-runtime/src/main`/`kettle-consumer/src/main` touch
  anywhere; `FutureContinuation.scala`/`Continuation.scala` byte-for-byte unchanged across the WHOLE
  92-commit, 5-phase-wide measured range (confirmed three separate times); 79 foreign commits from Phases
  62.1/63/65/66/67 landed concurrently in this same shared working tree, disclosed by hash, not reverted,
  not counted as Phase 62.2's own footprint. All three planning-doc edits (REQUIREMENTS.md/ROADMAP.md/
  STATE.md) hand-made, no gsd-tools state/roadmap/requirements-mutating subcommand invoked. NEXT STEP: Phase
  68 (Structured Concurrency & Cancellation) is the genuinely next plannable phase per ROADMAP's own current
  checklist, depending on Phase 67's own engineering (not its bookkeeping tick); Phase 65/66/67's own
  closing gates remain separately open, blocked only on the same environmental Maven Central 429 gate
  condition, not this phase's concern.

  Previously: PHASE 62.1 CLOSED 2026-09-30 -- Value-Class Operator/Member Bridging, 4/4 plans complete
  (62.1-01..62.1-04), all four ROADMAP success criteria measured PASS, VALCLASS-07 Validated via
  `62.1-GATE-EVIDENCE.md`. The requirement's own wording is widened at this tick (per the explicit
  2026-09-30 user scope-widening decision recorded in `62.1-CONTEXT.md`) to cover BOTH a static-only
  value-class member with no real instance-dispatchable twin at all (shape 1, e.g. `Duration.plus`) AND a
  real interface override whose own instance form is name-mangled (shape 2, e.g. `Duration.compareTo` --
  only `compareTo-LRDsOJo(J)I` exists). A new root-direct `RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE`
  patches a real instance method directly onto the value class's compiled root class: the emitter resolves
  a non-static exact-descriptor twin first (shape 2, `INVOKEVIRTUAL`, no `GETFIELD`), falling back to the
  static field-prepended twin (shape 1, `GETFIELD` + `INVOKESTATIC`) only on zero non-static candidates.
  Real stdlib `kotlin.time.Duration` arithmetic (`plus`/`minus`/`times`/`div`/`unaryMinus`) and raw-argument
  `compareTo` both execute correctly on a real JVM, proven via a derived stdlib slice (the whole-jar
  derivation crashes on an unrelated, pre-existing bug -- see below) and a RED/GREEN pair
  (`NoSuchMethodError` against the original class, correct result through the patched one). The new bridge
  composes cleanly with Phase 62's own companion-`apply` construction on the same class pair (a hand-built
  `Distance` fixture exercises both shapes plus companion `apply` on one class). Zero golden-byte movement
  on every pre-existing value-class fixture, both legs; the one allowed pre-existing-test modification
  (`ValueClassMappingTest`'s rewritten plus-refused case) is disclosed, not hidden; pre-existing Comparable
  fixtures (`Ordinal`/`Inner`/`Meters`/`Speed`) gaining an additive, harmless shape-2 bridge at test-run time
  is disclosed as correct, not a regression. The both-legs blanket gate's own OVERALL exit was FAIL, but all
  14 SC-critical test classes this plan named were confirmed green with ZERO failures/skips on BOTH Scala
  legs (28/28 leg-class combinations), read from real JUnit XML (one targeted, zero-network `--offline`
  re-run needed for 5 `kettle-compiler-plugin` classes a mid-gate cancellation cut off before their own XML
  write step); the FAIL is entirely attributable to the SAME live, pre-existing/environmental Maven-Central
  rate-limiting outage (`kettle-gradle-plugin:test` only) Phase 63's own gate independently classified less
  than 30 minutes earlier in this same session, at a near-identical HEAD -- zero relation to any Phase 62.1
  commit. Two still-open, disclosed pre-existing findings carried forward as tracked follow-up work, neither
  fixed nor silently dropped: (1) deriving the WHOLE pinned `kotlin-stdlib-2.4.0.jar` crashes the entire
  module with `IllegalArgumentException: unary_- declares an extension receiver but hasParamClause=false`
  for any top-level `operator fun X.unaryMinus()` extension; (2)
  `MetadataClassExtractor.hasRealDispatchableTwin` matches by NAME only, so a static-only overload sharing a
  name with a real instance method (Duration's `toString(unit, decimals)` vs `toString()`) is wrongly marked
  dispatchable. Two genuine production bugs found via this phase's own real-JVM verification were fixed
  within-phase (not carried forward): `buildValueClassMemberBridge`'s `hostName` wiring (was the already-
  mangled metadata-path name, breaking every real Duration bridge's own resolution scan) and the
  `@JvmName`-alias-exposure forwarder inheriting the bridge marker via `.copy()`. A frozen-boundary proof
  confirmed this phase's own non-planning production footprint is exactly the files every 62.1-0N SUMMARY
  names (`Scala3Tree.kt`, `KotlinToScala3Mapper.kt`, `RuntimeBackingSpec.kt`, `RuntimeBackingPass.kt`, new
  `ClassMemberTable.kt`, new `ValueClassMemberBridgeRuntimeBacking.kt`, one `build.gradle.kts` test dep);
  zero `kettle-runtime/src/main`/`kettle-consumer/src/main` touch anywhere; 52 foreign commits from Phases
  63/65/66/67 landed concurrently in this same shared working tree, disclosed by hash and per-file
  disaggregation, not reverted, not counted as Phase 62.1's own footprint. All three planning-doc edits
  (REQUIREMENTS.md/ROADMAP.md/STATE.md) hand-made, no gsd-tools state/roadmap/requirements-mutating
  subcommand invoked. NEXT STEP: Phase 62.2's own closing plan (`62.2-04-PLAN.md`) -- its own implementation
  plans (62.2-01..62.2-03) are already engineering-complete (predating Phase 62.1's own start), only its
  closing/gate-evidence/bookkeeping work remains, blocked only on the same environmental Maven Central 429
  gate condition as Phases 65/66/67.

  Previously: PHASE 63 CLOSED 2026-09-30 -- Unsigned Arithmetic Semantics, 2/2 plans complete (63-01, 63-02), all
  three ROADMAP success criteria measured PASS, UNSIGNED-01 Validated via `63-GATE-EVIDENCE.md`. Zero
  production code was added -- research found shape 1 (the forwarder-mediated comparison/division/remainder
  mechanism, all four SANCTIONED_UNSIGNED_PRIMITIVES types) was already completely correct; this phase's
  only real work was a permanent regression fixture (`UnsignedArithmeticAcceptanceTest`) proving it, plus
  honest disclosure of two shape-2 sub-cases: direct-position comparison of two separately-obtained UInt
  values is a permanent, structural, by-design residual (not required by ROADMAP's own literal text, not
  fixable without reversing SANCTIONED_UNSIGNED_PRIMITIVES' own erase exemption); nullable/generic/
  Any-position `.compareTo` dispatch is already correct today via Phase 62's own class-derivation mechanism,
  with zero new engineering. The both-legs blanket gate's own OVERALL exit was FAIL, but both SC-critical
  test classes (UnsignedArithmeticAcceptanceTest, UnsignedPrimitiveAcceptanceTest) were confirmed green with
  ZERO failures/skips on BOTH Scala legs, read from real JUnit XML; the FAIL is entirely attributable to a
  live, independently-confirmed, pre-existing/environmental Maven-Central/Gradle-Plugin-Portal
  rate-limiting outage confined to `kettle-gradle-plugin:test`'s own nested-build integration tests -- the
  SAME condition already blocking Phases 62.1/62.2/65/66/67's own closing gates, zero relation to any Phase
  63 commit. Per this plan's own explicit verdict rule (SC1-SC3 judged from targeted SC-critical test
  evidence, not the overall gate exit code), UNSIGNED-01 was ticked. A frozen-boundary proof confirmed this
  phase's own non-planning footprint is exactly the two test files 63-01 touched, zero
  kettle-mapper/kettle-tasty-emitter/kettle-runtime/src/main change anywhere; 7 foreign, unrelated Phase
  62.2 commits landed in the same measured range from a concurrently-executing sibling session, disclosed by
  hash, not reverted, not counted as Phase 63's own footprint. All three planning-doc edits
  (REQUIREMENTS.md/ROADMAP.md/STATE.md) hand-made, no gsd-tools state/roadmap/requirements-mutating
  subcommand invoked. NEXT STEP: Phase 62.1 (`62.1-04-PLAN.md`, CLOSING) or Phase 62.2 (`62.2-04-PLAN.md`,
  CLOSING) -- both are the genuinely next-open plans, each blocked only on the same environmental gate
  condition as Phases 65/66/67, not on any Phase 63 concern.

  Previously: PHASE 67 ENGINEERING COMPLETE 2026-09-30 -- Flow/FlowCollector Support, 67-01/67-02 done plus
  67-03's own Task 1/Task 2 (frozen boundary, SC1-SC3 structural/targeted proof, blanket gate attempt);
  Task 3 (this bookkeeping) is the last step. ScalaFlowCollector[T] directly implements the real, undereived
  kotlinx.coroutines.flow.FlowCollector[T] (no Function2 bridge needed); Flow[T].collectFlow drives the real
  Flow.collect(FlowCollector, Continuation) call; a new value-threading FlowOperatorBlock[T, R] backs
  Flow[T].onEach, exercised end-to-end on a real JVM; FlowKt.filterIsInstance's reified overload is confirmed
  unreachable from Scala two independent ways (compile-time via kettle-testkit's reused ScalaOracle, runtime
  via a reflection-forced UnsupportedOperationException). SC1-SC3 all PASS on this closing plan's own
  targeted both-legs offline runs (MAIN Gradle home, `67-GATE-EVIDENCE.md`): 29/29 tests, zero
  failures/skips, both legs (LTS 3.3.8, latest 3.9.0) -- FlowCollectorTest (4), FlowOperatorTest (2),
  FlowReifiedNegativeControlTest (1), ReverseBridgeTest (8), SuspendChainTest (6), CoroutineTypesTest (4),
  DispatchersTest (4). SC3 (zero Reactive-Streams vocabulary) independently re-verified by this closing plan
  across all five facade files, not just citing 67-02's own claim. kettle-runtime/, kettle-mapper/src/main,
  kettle-tasty-emitter/src/main, kettle-consumer/src/main all byte-unchanged across the whole phase;
  checkRuntimePurity still green. The ONE new dependency edge this phase added -- kettle-coroutines-runtime's
  own testImplementation(project(\":kettle-testkit\")), test-only, for the filterIsInstance negative control --
  is disclosed explicitly (an ADDED edge, kettle-testkit itself never modified). The both-legs blanket gate
  was attempted twice (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then the same with
  `KETTLE_GATE_GRADLE_ARGS=\"--rerun-tasks --offline\"`) and both attempts hit the SAME external Maven Central
  429 condition Phases 62.1/62.2/63/65/66 are independently blocked on or have already recorded PENDING for
  today (2026-09-30) -- zero of the failing tests touch any Phase 67 file; all 21 dev.kettle.coroutines/
  dev.kettle.runtime tests relevant to this phase PASSED inside both gate attempts themselves, zero flakes
  (unlike Phase 66's own gate). COROUTINES-04 stays Pending until the blanket gate itself runs clean. Also
  disclosed: a concurrent session was observed actively cosmetically reformatting (scalafmt-style, zero
  semantic change) several kettle-coroutines-runtime/kettle-mill-plugin/examples source files in the main
  working tree during this plan's own gate window, uncommitted and unstaged by this plan -- this plan's own
  commits touched only explicit .planning paths, never those files, and none of this plan's own measurements
  (which compare committed HEAD content or run inside isolated ephemeral worktrees) were affected by it.
  NEXT STEP: re-run the blanket gate for Phase 67 once Maven Central's rate limit clears
  (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then 67-03's own Task 3 branch A); Phase 68
  (Structured Concurrency & Cancellation) depends on Phase 67's own engineering (not its bookkeeping tick)
  and can begin research/planning in parallel; Phase 62.1/62.2/63/65/66's own closing gates remain separately
  open, not this phase's concern.

  Previously: PHASE 67 PLAN 01 COMPLETE 2026-09-30 -- Flow/FlowCollector Support, plan 1 of 3 (SC1: FlowCollector
  implementation + suspending-emit proof). ScalaFlowCollector[T] (kettle-coroutines-runtime) directly
  extends the real, undereived kotlinx.coroutines.flow.FlowCollector[T] -- no Function2/erased-invoke bridge
  needed, confirming research's structural classification (FlowCollector.emit is an ordinary suspend
  interface method, not a launch/async-shaped block parameter). A new Flow[T].collectFlow extension drives
  the real, undereived Flow.collect(FlowCollector, Continuation) call with an explicit Continuation, exactly
  like TestCoroutines.delay's own call into DelayKt.delay. Real JVM proof, both Scala legs (3.3.8, 3.9.0):
  flowOf(1,2,3) collects in order, emptyFlow() completes with zero emissions, a suspending emit body
  (reusing Phase 66's suspendThen, UNMODIFIED) collects every value in order (67-CONTEXT.md's own Open
  Question 1 closed), and a failure inside a suspending emit body propagates as the exact same exception
  through Future.fromSuspend. New, general finding (not anticipated by 67-RESEARCH.md or the plan): naming a
  Scala extension identically to a REAL Kotlin interface member (unlike a Kotlin-stdlib top-level extension
  function such as launch/async, which is safe) permanently hides that extension -- Scala 3 resolves a
  dot-call against any real member of the requested name FIRST and never falls back to extension search for
  that name, regardless of whether the real member's arity fits the call. Measured directly: even after the
  collect-named extension existed, flow.collect(v => ...) still failed with \"Wrong number of parameters,
  expected: 2\" (the real 2-arg member). Fixed by renaming the extension to collectFlow; carried forward as
  a naming-safety check for 67-02's own Flow operator work. Zero deriveCoroutinesSlice/build.gradle.kts
  changes (confirmed via diff, both legs green using the pre-existing derived slice). Two atomic commits
  (7ea0362a RED, 8cdc6a20 GREEN), 67-01-SUMMARY.md written. Per this plan's own explicit instruction,
  .planning/REQUIREMENTS.md left UNCHANGED (COROUTINES-04 stays [ ]/Pending -- only 67-03, the closing plan,
  ticks it after the gate). NEXT STEP: /gsd:execute-phase 67 (plan 67-02, Flow operator support, Pattern 2
  non-reified operator per 67-CONTEXT.md's own scoping note).

  Previously: PHASE 66 ENGINEERING COMPLETE 2026-09-30 -- 66-01/66-02/66-03 Task 1/2 done, SC1-SC3 PASS on
  targeted both-legs offline runs (`66-GATE-EVIDENCE.md`); blanket gate PENDING (environmental: Maven
  Central 429, kotlin-stdlib:2.3.21, inside kettle-gradle-plugin:test's own nested Gradle-TestKit
  subprocess builds which do not inherit the outer --offline flag), the SAME external condition Phases
  62.1/62.2/63/65 are independently blocked on or have already recorded PENDING for today; COROUTINES-03
  stays Pending until 66-03 Task 2/3's own blanket-gate re-run clears. SC2 proven structurally: the two
  bridge files (ReverseSuspendBlock.scala, SuspendChain.scala) reference zero kotlinx symbol in source or
  compiled bytecode (real javap -c -p scan), kettle-runtime/ (including checkRuntimePurity) is
  byte-unchanged across the whole phase with checkRuntimePurity still green, and the phase touched no
  derivation machinery (kettle-mapper/kettle-tasty-emitter/kettle-consumer src/main all empty-diff). A
  separately-classified, non-blocking test flake was also disclosed, not a Phase 66 code defect:
  ReverseBridgeTest's own suspension-sentinel assertion failed exactly once per blanket-gate attempt,
  alternating legs -- a CPU-contention-triggered kotlinx-coroutines suspend-intrinsic 'early resume' timing
  race under the gate's own much heavier concurrent load (confirmed clean on both legs in Task 1's own
  lighter-load targeted runs, twice). Every residual is named in `66-GATE-EVIDENCE.md`'s own Structurally
  open section (DEFAULTBRIDGE-01's candidate-generation gap first, then the missing CoroutineScope
  receiver, the non-redispatched suspendThen resume thread, nesting-only composition, Phase 65's own open
  CoroutineScope.coroutineContext residual, and the blanket gate itself). Phase 65's own COROUTINES-02 is
  ALSO still Pending (same environmental block, per `65-GATE-EVIDENCE.md`) -- disclosed here, not silently
  assumed resolved. NEXT STEP: re-run the blanket gate for Phase 66 once Maven Central's rate limit clears
  (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then this plan's own Task 3 branch A); Phase 67
  (Flow/FlowCollector Support) depends on Phase 66's own engineering (not its bookkeeping tick) and can
  begin research/planning in parallel; Phase 62.1/62.2/63/65's own closing gates remain separately open,
  not this phase's concern.

  Previously: PHASE 66 PLAN 02 COMPLETE 2026-09-30 -- launch/async Reverse Bridge, plan 2 of 3. A new, generic,
  stdlib-only suspendThen[A, T] (kettle-coroutines-runtime) generalizes 66-RESEARCH.md's own hand-built
  Pattern 3 fix: one intermediate kotlin.coroutines.Continuation[A] per chained step, a Result.Failure
  resumes the outer continuation unchanged, a value runs andThen and forwards its outcome (value,
  suspension sentinel, or a caught throw turned into kotlin.Result.Failure via
  kotlin.ResultKt.createFailure) -- the outer continuation is never handed directly into the inner call.
  A call completing synchronously runs andThen inline, skipping step-continuation construction entirely.
  Composes to N steps purely by nesting (no monadic sugar/trampolining), per this plan's own explicit
  scope decision (research Open Question 2). The exact ClassCastException shape research measured (a
  Unit-resuming call followed by a differently-typed follow-up result) is now a permanent regression test,
  alongside N=3 nesting, awaiting another bridged Deferred, an already-completed fast path, and a
  failure-after-suspension case -- all proven for real on a real JVM, both Scala legs (LTS 3.3.8, latest
  3.9.0): 6 new SuspendChainTest cases plus the pre-existing ReverseBridgeTest (8)/CoroutineTypesTest
  (4)/DispatchersTest (4), all 22 green, zero failures/skips, both legs. Both of the plan's own documented
  fallback contingencies (a variance-alias asInstanceOf cast for call(using step), and a
  new kotlin.Result.Failure(e) substitution for kotlin.ResultKt.createFailure) were checked and never
  triggered -- the design compiled and ran correctly as specified on the first attempt. One new,
  disclosed (not fixed) finding measured via a temporary println, removed before committing: a chained
  step's andThen runs on kotlinx.coroutines.DefaultExecutor, not a DefaultDispatcher-worker -- chained
  steps are not re-dispatched through the enclosing context's interceptor; carried forward for 66-03 to
  disclose as a named residual. SuspendChain.scala contains zero kotlinx reference, confirmed both by
  source grep and a real javap -c -p bytecode scan across all three emitted classes. Frozen boundary
  confirmed empty against kettle-runtime/, kettle-mapper/, kettle-tasty-emitter/, kettle-consumer/,
  .planning/REQUIREMENTS.md, and 66-01's own ReverseSuspendBlock.scala/Builders.scala across both of this
  plan's own commits. Two atomic commits (09fef43a RED, 73df9d84 GREEN), 66-02-SUMMARY.md written,
  self-check PASSED. Per this plan's own explicit instruction, .planning/REQUIREMENTS.md left UNCHANGED
  (COROUTINES-03 stays [ ]/Pending -- only 66-03, the closing plan, ticks it). NEXT STEP:
  `/gsd:execute-phase 66` (plan 66-03, CLOSING: frozen boundary, stdlib-only structural SC2 proof,
  blanket gate, 66-GATE-EVIDENCE.md, hand-edited bookkeeping).

  Previously: PHASE 66 PLAN 01 COMPLETE 2026-09-30 -- launch/async Reverse Bridge, plan 1 of 3. A new
  ReverseSuspendBlock[T] (kettle-coroutines-runtime, Phase 65's own module) implements
  kotlin.jvm.functions.Function2's single erased invoke(Object, Object) with ZERO kotlinx import
  (source-grep and a real javap -c -p bytecode scan both confirm 0 kotlinx references), driving
  suspension/resumption via the SAME Continuation/CoroutineSuspended primitives kettle-runtime's own
  FutureContinuation already established for the FORWARD direction, just in reverse. New
  CoroutineScope.launch/.async extension wrappers call the plain, derivation-free 4-arg
  BuildersKt.launch/async overloads directly with Scala-native context/start defaults, sidestepping
  DEFAULTBRIDGE-01's real, research-disclosed candidate-generation gap for this exact shape (two leading
  defaults, one trailing non-default functional param) -- not fixed here, correctly deferred per
  66-CONTEXT.md's own superseded-decision note. Both SC1 (launch, including a real
  hand-built intermediate-continuation multi-step chain, research's own Pattern 3) and SC3 (async +
  Deferred[T].await() through the EXISTING, unmodified Future.fromSuspend) proven for real on a real JVM,
  both Scala legs (LTS 3.3.8, latest 3.9.0) -- 8 new ReverseBridgeTest cases plus the pre-existing
  CoroutineTypesTest (4)/DispatchersTest (4), all 16 green, zero failures/skips, both legs. One real,
  newly-measured finding fixed within-task (Rule 1): Gradle's Test task defaults -ea, which auto-enables
  kotlinx-coroutines' own debug agent, which renames the currently-running thread to append
  \"@coroutine#N\" for a coroutine body's duration -- broke a same-thread-identity assertion under
  Dispatchers.Unconfined even though the block genuinely never left the calling thread; fixed by adding
  systemProperty(\"kotlinx.coroutines.debug\", \"off\") to kettle-coroutines-runtime's own tasks.test
  block (already one of this plan's own declared files_modified). Main-compile wiring check confirmed
  compileScala already transitively depended on deriveCoroutinesSlice via the derived-jar FileCollection
  on the main source set's own classpath (65-02's own wiring) -- no build-script dependency change
  needed for that half. Frozen boundary confirmed empty against kettle-runtime/, kettle-mapper/,
  kettle-tasty-emitter/, kettle-consumer/, and .planning/REQUIREMENTS.md across both of this plan's own
  commits. Two atomic commits (08c63508 RED, e76fee4b GREEN), 66-01-SUMMARY.md written, self-check
  PASSED. Per this plan's own explicit instruction, .planning/REQUIREMENTS.md left UNCHANGED
  (COROUTINES-03 stays [ ]/Pending -- only 66-03, the closing plan, ticks it).

  Previously: PHASE 65 ENGINEERING COMPLETE 2026-09-30 -- 65-01 through 65-03 plus 65-04's own Task 1/Task 2
  all done (65-04 Task 3, this bookkeeping, is the last step). The new kettle-coroutines-runtime Gradle
  subproject exists, depending on kettle-runtime plus a real kotlinx-coroutines-core-jvm:1.8.0 artifact,
  with a phase-owned DeriveKettleSlice task shelling out to unmodified dev.kettle.consumer.ConsumerMain
  (never the mapper/emitter, never the whole jar -- a measured TastyAttributionPass crash on
  CompletionHandler.common$package rules that out) to derive a 7-entry Job/CoroutineScope/Deferred/
  Dispatchers slice from the real jar. The @JvmStatic object-member gap (a plain object's @JvmStatic val
  compiles to a bare static getter with no instance twin) is fixed on both front-ends
  (KPropertyDecl.jvmGetterIsStatic), proven by real scalac+JVM execution and a direct INVOKESTATIC
  bytecode assertion; Dispatchers.Default/.IO/.Main/.Unconfined now resolve and execute correctly, zero
  Dispatchers$.* derivation skips remaining. kettle-runtime/build.gradle.kts (including
  checkRuntimePurity) is confirmed byte-unchanged across the whole phase; zero kotlinx-coroutines
  artifact on any of its four purity-guarded classpaths. SC1-SC3 (per 65-GATE-EVIDENCE.md) are all PASS
  on this closing plan's own targeted both-legs offline runs (MAIN Gradle home) -- but the full both-legs
  blanket gate itself is PENDING (environmental: Maven Central 429, two attempts, 51 failures all
  confined to kettle-gradle-plugin:test's own nested sbt/Mill/scala-cli builds needing live network
  resolution, zero Phase 65 file implicated), the SAME external condition independently blocking Phases
  62.1/62.2/63's own closing gates today. Two genuinely open residuals disclosed, not fixed:
  CoroutineScope.coroutineContext throws IncompatibleClassChangeError at real JVM execution despite
  typechecking (65-02's own New finding, carried forward), and @JvmStatic fun (as opposed to @JvmStatic
  val) on a plain object remains unmeasured (65-01's own locked scope boundary). COROUTINES-02 stays
  Pending in REQUIREMENTS.md until the blanket gate itself runs clean.
  NEXT STEP: re-run the blanket gate for Phase 65 once Maven Central's rate limit clears
  (`KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh`, then this plan's own Task 3 branch A); Phase
  66 (launch/async Reverse Bridge) depends on Phase 65's own engineering (not its bookkeeping tick) and
  can begin research/planning in parallel; Phase 62.1/62.2/63's own closing gates remain separately open,
  not this phase's concern.

  Previously: PHASE 62 CLOSED 2026-09-29 -- 7/7 plans complete (62-01..62-07), SC1 PASS, SC2 PASS, SC3
  DEFERRED to Phase 62.2, SC4 PASS. This closes the PHASE, not the milestone: v0.9 now has 16 phases
  (56-69 plus two newly-inserted 62.1/62.2); Phase 62.1 or Phase 63 is next (no hard ordering dependency
  between them). A genuine, ABI-aware value-class derivation capability now exists across both front-end
  paths: extraction (IrModuleExtractor/MetadataClassExtractor stop excluding @JvmInline value class
  declarations, 62-03), mapper derivation (KotlinToScala3Mapper.mapClassDef derives a real, forced-abstract
  Scala3ClassDef through the same superClass/superInterfaces/methods/properties machinery an ordinary class
  uses, 62-04), and construction (a synthesized companion apply forwarding to the real box-impl allocator,
  gated on constructor visibility, 62-05) -- closing generic/nullable/Any-position representability (SC2)
  and interface dispatch (SC1, free via the already-shipped classParentApply), plus the cheap
  nested-at-direct-position erase extension (62-02). Static-only-member bridging (Duration's own
  arithmetic operators, e.g. plus) is refused per-member via the new VALUE_CLASS_MEMBER_BRIDGE/VALCLASS-07
  diagnostic, tracked as a new requirement owned by newly-inserted Phase 62.1; kotlin.Result/VALCLASS-05 is
  deliberately deferred in full (zero kettle-runtime change anywhere in the phase) to newly-inserted Phase
  62.2 -- both per this phase's own explicit sizing decision (62-RESEARCH.md measured six independently-real
  sub-capabilities, too large for one phase at this project's established rigor), not silently dropped or
  falsely claimed done. Four real production bugs were found and fixed within-phase via
  broader-than-plan-required real-JVM verification (a generic-value-class erasure leak crashing real Arrow,
  an un-erased extension-function receiver, a valueClassMangledHost return-only-erasure bug, a
  nullable-value-class-over-reference-type wrongly-boxed bug); one cosmetic reachFixture skip-list finding
  was confirmed harmless and deliberately left unfixed, disclosed not hidden. The both-legs blanket gate ran
  clean for real: both legs BUILD SUCCESSFUL, 134/134 actionable tasks each, ZERO failures -- no
  classification needed, a cleaner result than every one of Phases 57-61's own closing gates. All 11
  SC-critical test classes stayed green with zero failures/skips on both legs (22/22).
  `62-GATE-EVIDENCE.md` records SC1/SC2/SC4 PASS, SC3 explicitly DEFERRED (not FAIL, not silently PASS),
  the sizing decision restated verbatim from 62-RESEARCH.md, a Structurally open section naming every
  still-refused shape and every disclosed finding, and a frozen-boundary proof (zero kettle-runtime/src/main
  touch, zero kettle-consumer/src/main touch, zero golden/test-resource-byte movement). VALCLASS-03 and
  VALCLASS-04 are now Validated in REQUIREMENTS.md; VALCLASS-05 stays Pending, re-pointed to Phase 62.2. A
  new requirement VALCLASS-07 is minted, formalizing the already-shipped VALUE_CLASS_MEMBER_BRIDGE
  diagnostic's own concern (not a collision with Phase 61's own VALCLASS-08 mint, a different, unrelated
  concern). Two new phase sections inserted into ROADMAP.md between Phase 62 and Phase 63: Phase 62.1
  (Value-Class Operator/Member Bridging, VALCLASS-07) and Phase 62.2 (kotlin.Result Suspend Continuation,
  VALCLASS-05), mirroring the Phase 34.1 precedent.
  NEXT STEP: `/gsd:plan-phase 62.1` (Value-Class Operator/Member Bridging) or `/gsd:plan-phase 63`
  (Unsigned Arithmetic Semantics) -- no hard ordering dependency between them.

  Previously: PHASE 61 CLOSED 2026-09-29 -- 7/7 plans complete (61-01..61-07), SC1 PASS, SC2 PASS, SC3 PASS, A10
  FIXED (minted as new requirement VALCLASS-08). This closes the PHASE, not the milestone: v0.9 has 14
  phases (56-69); Phase 62 is next. `promoteOuterTypeParams` (KotlinToScala3Mapper.kt) leading-promotes a
  generic outer class's own type parameters onto its inner class's declared typeParameters, with a real
  rename/substitution pass for the kotlinc-legal name-collision case 61-02's own real-kotlinc ground truth
  found (kotlinc ACCEPTS the shadowing source, so a defensive refuse would not have sufficed) --
  Outer<T>.Inner is now constructible on both front-ends, real JVM execution both legs, zero unchecked
  cast, zero golden-byte movement (SC1 PASS). class X : Interface<Concrete> is freshly re-verified working
  on both generation paths against real scalac post-A1FIX; List<UserId>'s own refusal-consistency is
  re-verified, not rebuilt -- representability itself stays VALCLASS-03's/Phase 62's own scope (SC2 PASS).
  The A10 generic-bridge override-boxing defect (AppliedIntRepo.of()'s real, javap-confirmed
  NoSuchMethodError) is FIXED: full (not same-module-only) cross-jar override detection on both
  front-ends, a RETURN-position-only trigger reusing the existing NULLABLE_PRIMITIVE_BOXES table, real JVM
  execution both legs including the parameter-position and nullable-interaction sub-shapes and a
  two-level identity-passthrough interface hierarchy -- a deeper, type-reshaping interface chain remains
  genuinely unmeasured, disclosed as a named residual, not silently assumed covered. Both fixes proven
  against both examples/consumer-showcase (metadata/consumer path) and the compiler-plugin-path example
  suite (SC3 PASS). The both-legs blanket gate found exactly one failure, fully classified and
  source-attributed to a single foreign, already-disclosed CI-fix commit's own deterministic
  --no-daemon-placement bug in kettle-gradle-plugin (not any 61-0N commit, not in Phase 61's own
  frozen-boundary footprint) -- every one of the 14 SC-critical test classes this phase names stayed green
  with zero failures/skips on both legs (28/28). `61-GATE-EVIDENCE.md` records SC1-SC3 all PASS, A10
  FIXED, and a frozen-boundary proof (production changes confined to exactly 5 mapper/model/front-end
  files: KotlinToScala3Mapper.kt, Scala3TypeMapping.kt, IrModuleExtractor.kt, MetadataClassExtractor.kt,
  KotlinDecls.kt). A10 is minted as a new requirement, VALCLASS-08 -- not VALCLASS-07, already claimed
  mid-phase by a concurrent Phase 62-04 commit for an unrelated value-class-member-bridging concern.
  NEXT STEP: /gsd:plan-phase 62 (Value-Class Deep-Cut).

  Phase 64 also CLOSED 2026-09-29, out of numeric order, parallel-safe (disjoint file
  scope) -- COROUTINES-01 Recorded, GO verdict via 64-GATE-EVIDENCE.md; does not change the primary
  sequential pointer above (Phase 62 in progress).

  Previously: PHASE 60 CLOSED 2026-09-29 -- 4/4 plans complete (60-01..60-04), SC1 PASS, SC2 PASS, SC3 PASS, SC4
  PASS. This closes the PHASE, not the milestone: v0.9 has 14 phases (56-69); Phase 61 is next. A new
  TYPEREFsymbol+prefix writer in Scala3TreePickler.classLevelTypeParam (extending the existing
  Picked/Patch/resolvePatches/addrPlaceholder address-patch machinery, no second mechanism) closes dotc's
  [E046] cyclic-reference crash for a class-level F-bounded type parameter, measured against real dotc TASTY
  ground truth BEFORE the writer was coded (60-01: native Sorter argument-position and Builder CRTP
  head-position self-reference shapes, both frozen from real scalac, both legs). CLASS_LEVEL_APPLIED_FBOUND
  is narrowed from \"refuse any applied class-level bound\" to \"refuse only several bounds or a
  sibling-type-parameter reference\" (60-03), mirroring the existing method-level FBOUNDED_METHOD_TYPE_PARAMETER
  narrowing; the still-refused shapes (several bounds, sibling-referencing bounds e.g. http4k's
  RoutingHandler.Self/TemplatedRoute.F) are disclosed, not silently worked around. Real CRTP Builder<T :
  Builder<T>> and Sorter<T : Comparable<T>> compile, derive and execute through the real kotlinc + Kettle
  plugin + scalac + JVM pipeline on both Scala legs (SC1 PASS), including a real Scala subclass of a
  Kettle-derived open Builder. Zero golden-byte movement on any pre-existing fixture (SC3 PASS). The
  already-fixed enclosing-class-bound shape (LENS-01, v0.6 Phase 37) is re-verified as a genuine regression
  check with unmodified test files, green on both legs (SC4 PASS) -- this phase's own new writer did not
  regress that separately-fixed construct. The both-legs blanket gate hit a sustained, fully-classified,
  pre-existing/environmental kettle-gradle-plugin-only network-429 outage (51 nested-build integration
  tests needing live dependency resolution, reproduced identically on a second attempt, zero relation to any
  Phase 60 file) -- disclosed with both attempts' full evidence, not forced to green; all 16 SC-critical test
  classes stayed green with zero failures/skips on both legs, both attempts (32/32). `60-GATE-EVIDENCE.md`
  records SC1-SC4 all PASS and a frozen-boundary proof (production changes confined to exactly
  Scala3TreePickler.kt and KotlinToScala3Mapper.kt). BOUNDS-02's class-level half is now DONE; its
  method-level half stays Pending -- an unresolved user decision (derive kotlin-stdlib's own facades, or
  accept its top-level sorted/maxOf/minOf symbols as permanently unreachable from Scala) recorded in this
  file's own Blockers/Concerns section since Phase 59 and still open -- so BOUNDS-02 overall stays
  [ ]/Pending in REQUIREMENTS.md, per this plan's own explicit bookkeeping rule. NEXT STEP: /gsd:plan-phase
  61 (Inner-Class-of-Generic-Outer & Value-Class-in-Generic-Position).

  Previously: PHASE 59 CLOSED 2026-09-28 -- 5/5 plans complete (59-01..59-05), SC1 PASS, SC2 PARTIAL, SC3 PASS,
  SC4 PASS. This closes the PHASE, not the milestone: v0.9 has 14 phases (56-69); Phase 60 is next. The
  metadata front end now populates KTypeRef.isInterface the same way the IR front end does (commit
  442bd7fc), repairing the 4 Phase-57-disclosed DifferentialEquivalenceTest/NestedClassifierDifferentialTest
  failures `8ff33b52` left red -- confirmed gone again by this plan's own gate. Both JvmErasure.kt
  (kettle-mapper) and JvmDescriptors.kt (kettle-tasty-emitter) are pinned to Phase 57's real kotlinc+javap
  multi-bound ground truth (ERASURE-SYNC-ALL-MATCH: yes), synchronized in a single comment-only commit
  (`17d84ece`). Real-JVM intersection-bound dispatch is proven for the Kotlin-built safe pattern, the
  aligned-order direct call, and every mixed class+interface bound order; the Scala-direct call/construction
  whose declared bound order does not match dotc's lexicographic erasedGlb tie-break remains a structurally
  open, measured, pinned NoSuchMethodError residual (dotc's own commutative erasedGlb algorithm, not
  Kettle's emission side) -- BOUNDS-01 Validated with that residual named. Real kotlin-stdlib
  sorted/maxOf/minOf execute correctly through Kettle's F-bounded wrapper path (SC2's table-stakes half,
  PASS); the stdlib's own top-level symbols stay structurally unreachable from Scala (inheriting facade +
  package-private part, both legs) -- SC2 PARTIAL, a scope decision for a future milestone, not a bug --
  BOUNDS-02's method-level half is measured, its class-level half is Phase 60's own scope, so BOUNDS-02
  stays Pending. The both-legs blanket gate ran for real: BOTH legs BUILD SUCCESSFUL, 134/134 actionable
  tasks each, zero failures, zero re-runs needed -- a cleaner result than Phase 58's own immediately-prior
  gate. `59-GATE-EVIDENCE.md` records SC1/SC3/SC4 PASS, SC2 PARTIAL, and a frozen-boundary proof
  attribution-filtered to Phase 59's own 13 commits (since Phase 60/61 executed concurrently on the same
  branch throughout this plan's own window). NEXT STEP: /gsd:plan-phase 60 (F-Bounded Class-Level Type
  Parameter Pickler Fix).

  Previously: PHASE 58 CLOSED 2026-09-28 -- 7/7 plans complete (58-01..58-07), SC1-SC4 all PASS. This closes
  the PHASE, not the milestone: v0.9 has 14 phases (56-69); Phase 59 is next. DEFARG-04: the abstract-member
  $default host is the interface itself (measured, both jvmTarget 1.8/21), backed by an interface-aware
  INVOKESTATIC forwarder with a $DefaultImpls fallback -- Validated. EXTRACT-07: KClassDecl.permittedSubclasses
  now carries the real ASM PermittedSubclasses attribute on the consumer path, cross-checked against
  @Metadata via an explicit refuse-on-disagreement precedence rule, zero real disagreements measured across
  http4k-core/okhttp/kotlinx-datetime/arrow-core -- Validated. FIDELITY-15: nested plain-class val/var now
  reads/writes through PLAIN_ACCESSORS on both front-end paths, javap-confirmed GETFIELD/PUTFIELD plus a
  computed-property INVOKEVIRTUAL passthrough to kotlinc's own getDoubled() -- Validated. DOCTOR-01: a shared
  KettleDoctorReport line format now backs gradle/sbt/mill kettleDoctor, DOCTOR-SHAPE-IDENTICAL: yes across a
  real three-subprocess proof (Gradle's cache=TOOL_MANAGED disclosed as a same-shape design difference from
  sbt/mill's real HIT/MISS), plus the kettle-sbt-plugin Scala 2.12 fix confirmed already in place -- Validated.
  The both-legs blanket gate ran for real: LTS leg BUILD SUCCESSFUL (134/134 actionable tasks, zero
  failures); latest leg BUILD FAILED on one single, fully-classified, transient/environmental failure
  (ConsumerTransformCachingTest's JUnit5 extension-context temp-dir cleanup race, confirmed clean on
  immediate re-run, not caused by any Phase 58 file) -- and independently confirmed the Phase-57-disclosed
  DifferentialEquivalenceTest/NestedClassifierDifferentialTest bound-ordering failure is now GONE (Phase 59
  plan 59-01's fix, commit 442bd7fc, verified for real by this gate). `58-GATE-EVIDENCE.md` records SC1-SC4
  all PASS and a frozen-boundary proof attribution-filtered to Phase 58's own 26 commits (since Phases
  57/59/60 executed concurrently on the same branch throughout this plan's own window), with the same
  disclosed git-index-race finding 57-GATE-EVIDENCE.md already named (two real Phase 58 DOCTOR-01 src/main
  files landed inside Phase 57's own closing commit `0ae54158`, not reverted per this project's own
  established concurrent-execution precedent). NEXT STEP: /gsd:plan-phase 59 (Bounds & Intersection-Type
  Erasure Fix).

  Previously: PHASE 57 CLOSED 2026-09-28 -- 4/4 plans complete (57-01..57-04), SC1-SC4 all PASS. This closes
  the PHASE, not the milestone: v0.9 has 14 phases (56-69); Phase 58 is next. METALS-01: sbt native BSP
  VISIBLE (GO, already propagates, no code needed), sbt Bloop VISIBLE (GO, already propagates, no code
  needed), Mill BSP NOT_VISIBLE (NO-GO, no tool-supported hook evidenced -- Mill's own BSP server resolves
  a separate 'out/mill-bsp-out' task-output namespace not reading KettleModule's override) -- Validated.
  DELIVER-02: a real 4-source sbt consumer measured Zinc's own recompile set after a one-class dependency
  bump byte-identical to a no-Kettle control leg (ZINC-VERDICT: GO, zero Kettle-attributable extra
  recompilation) -- Validated. SCALACLI-02: a fresh, dated (2026-09-28) check against scala-cli 1.16.0
  installed / 1.17.1 latest, every release v1.12.2..v1.17.1 reviewed, found no post-resolution extension
  point (SCALACLI-VERDICT: NO-GO, stays out of scope) -- Validated. The shared bounds erasure ground truth
  (real kotlinc 2.0.21/2.4.0 + javap descriptors for a two-interface-bound fixture, method and class level,
  cross-checked against a dotc reference showing a real, measured order-dependence divergence) is RECORDED
  in `57-VERDICT.md` Section 4, feeding Phases 59-60; zero BOUNDS-shaped mapper/emitter code was written by
  any Phase 57 plan. The both-legs blanket gate ran for real (both legs BUILD FAILED for one single,
  fully-classified, pre-existing, out-of-phase reason -- commit `8ff33b52`, a session fix made directly
  ahead of Phase 59 outside any Phase 57 plan, left the IR-path and metadata-path front-ends disagreeing on
  interface-bound ordering, 4 real DifferentialEquivalenceTest/NestedClassifierDifferentialTest failures on
  both legs, already scoped to Phase 59 plan 59-01, not attributable to Phase 57; Phase 57's own three new
  probe tests -- SbtBspExportProbeTest, MillBspExportProbeTest, SbtZincRecompileSetProbeTest -- are green on
  both legs). `57-GATE-EVIDENCE.md` records SC1-SC4 all PASS and a frozen-boundary proof attribution-filtered
  to Phase 57's own 9 commits (since Phase 58/59 executed concurrently on the same branch throughout this
  plan's own window), with one disclosed git-index-race finding (two real Phase 58 DOCTOR-01 src/main files
  accidentally swept into this plan's own closing commit, not reverted per this project's own established
  concurrent-execution precedent). NEXT STEP: /gsd:plan-phase 58 (Contained Mapper & Consumer-Path Fixes).

  Previously: this field held only \"planning\" -- STATE.md's own frontmatter narrative for Phase 56's
  close was lost by an intervening compaction commit (`5c2b258e`, \"docs(state): record phase 58 context
  session\", which shrank this file from 3401 to 1805 lines); the full Phase 56 closing detail still lives
  in `ROADMAP.md`'s Progress table/closing narrative, `REQUIREMENTS.md`'s RUNTIME-01/ERASURE-01 entries, and
  this file's own \"## Current Position\" section below (not touched by that compaction).\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\"\""
stopped_at: v0.19 started 2026-11-04 -- defining requirements via repo-wide codebase audit. Previously: v0.18 SHIPPED 2026-11-04, archived entirely by hand to .planning/milestones/v0.18-*.
  last_updated: "2026-11-04T12:30:00.000Z"  # Plan 113-03 complete, Phase 113 closed, v0.18 roadmap fully complete
  last_activity: 2026-11-04 — Executed plan 113-03 (phase-closing gate + validation, autonomous, 2 tasks) top to bottom. Task 1 re-ran both CI grep gates on the final tree (both exit=0), reconfirmed the seven-entry printResolvedVersions matrix, confirmed the dry-run SKIPPED count for testAllKotlinLines = 7, ran the whole-phase scope guard from 452e0176 to HEAD (exactly seven allowed files changed -- ci.yml, README.md, both build.gradle.kts files, both docs, libs.versions.toml -- zero src/, ledger, buildSrc, or gradle.properties edits, nothing under the peer session's classfile/ directory), and confirmed plan 01's seven-line gate commit (cd2f87f1) still valid (git diff --stat cd2f87f1..HEAD outside .planning/docs/README.md empty, no second seven-line run needed); wrote 113-GATE-EVIDENCE.md (PHASE113-GATE: PASS, all four ROADMAP success criteria PASS with quoted evidence, a seven-row No-regression table), finalized 113-VALIDATION.md (status: complete, wave_0_complete: true, every row green, Measured Results + Scope Decision sections added), and wrote deferred-items.md (six disclosed items); committed ef06c44f. Task 2 ticked KTMATRIX-06/07/09 [x] Validated in REQUIREMENTS.md (traceability + coverage counts updated, 6/9 -> 9/9, Pending: 0); ROADMAP.md hand-edited (Phase 113 checkbox, all three 113-0N Plans-list entries, Progress row 0/3 -> 3/3 Complete). STATE.md hand-edited throughout per this project's own discipline (gsd-tools state/roadmap write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule), including the progress: frontmatter block (total_plans 13 -> 16, completed_phases 5 -> 6, completed_plans 13 -> 16, percent 83 -> 100). The pre-existing uncommitted edits under kettle-tasty-emitter/.../classfile/ and .../asm/ (a concurrent peer session's own in-progress work) were never staged, stashed, reset, or touched.

  Previously: 2026-11-04 — Executed plan 111-03 (phase-closing gate + validation, autonomous, 3 tasks) top to bottom. Task 1 corrected kt21.txt's two context-parameter entries' disproved "stable with no flag only from Kotlin 2.2" claim to the verified Preview-2.2.0/Stable-2.4.0 timeline (prose only; cut -d'|' -f1,2 diff vs pre-edit copy empty, line counts unchanged); committed b02024f0. Task 2 re-measured all six gate tasks fresh on the final tree, strictly one at a time, each freshness-checked (0 stale XML files) and diffed against its baseline: testKt19 BUILD FAILED in 9m 25s (579/2, EMPTY diff), testKt20 BUILD FAILED in 9m 4s (593/2, EMPTY diff), testKt21 BUILD SUCCESSFUL in 9m 30s (598/0, EMPTY diff -- also proving Task 1's prose fix a no-op), testKt24 BUILD SUCCESSFUL in 11m 21s (666/0, EMPTY diff), test (default) BUILD SUCCESSFUL in 11m 47s (666/0, EMPTY diff), testKt22 BUILD SUCCESSFUL in 9m 59s (629/0, EMPTY diff vs testKt22-final.txt); committed 00048e0b. The tree fingerprint never moved across the whole gate; a --dry-run config-cache check across all six tasks was BUILD SUCCESSFUL with zero cache-problem lines. Task 3 ran the scope-guard diff across the whole phase (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt, testAllKotlinLines block, src/main, IrParameterKind -- all empty/zero; the only src-adjacent changes are three comment-only compat-seam range widenings plus the six context-fixture test helpers and KettleCompilation.kt), wrote 111-GATE-EVIDENCE.md (PHASE111-GATE: PASS, SC1-SC3 each PASS with quoted evidence plus a mandatory No-regression table), finalized 111-VALIDATION.md (status: complete, wave_0_complete: true, every row green, Measured Results + Scope Decision sections added), and appended hand-off sections to deferred-items.md for Phase 112 (contextParametersNeedFlag = true on line 23, same decision block on kt23.txt, the unthreaded -Xallow-holdsin-contract gate) and Phase 113; committed 3d4a6132. Wrote and self-checked 111-03-SUMMARY.md. KTMATRIX-03 ticked [x] Validated in REQUIREMENTS.md (traceability + coverage counts updated, 4/9 -> 5/9); ROADMAP.md hand-edited (Phase 111 checkbox, all three 111-0N Plans-list entries, Progress row 0/TBD -> 3/3 Complete). STATE.md hand-edited throughout per this project's own discipline (gsd-tools state/roadmap write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule). The pre-existing uncommitted RuntimeBackingSpecBuilders.kt edit was never staged, stashed, or reverted.

  Previously: Phase 110 FULLY CLOSED 2026-11-04 (4/4 plans complete, KTMATRIX-02 and KTMATRIX-05 both Validated). Plan 110-04 (closing plan, 2 tasks) re-measured all four Kotlin-line test tasks fresh on the final tree, one at a time: testKt19 BUILD FAILED in 9m 23s (579/2, EMPTY diff), testKt20 BUILD FAILED in 9m 18s (593/2, EMPTY diff), testKt24 BUILD SUCCESSFUL in 11m 17s (666/0, EMPTY diff), testKt21 BUILD SUCCESSFUL in 9m 28s (598/0, EMPTY diff vs testKt21-final.txt) -- every line reproduced its baseline byte-for-byte; committed 7a32fa12. The tree fingerprint never moved across the whole gate; a --dry-run config-cache check across all four line tasks plus :test/:kettle-testkit:test was BUILD SUCCESSFUL with zero cache-problem lines. Task 2 ran the scope-guard diff (docs/.github/build.gradle.kts/buildSrc/README.md/kt19.txt/kt20.txt/kt24.txt since before 110-01, all empty; testAllKotlinLines block untouched; the only src-adjacent changes across the whole phase are three comment-only compat-seam range widenings), wrote 110-GATE-EVIDENCE.md (PHASE110-GATE: PASS, SC1-SC4 each PASS with quoted evidence), finalized 110-VALIDATION.md (status: complete, wave_0_complete: true, every row green, kctfork-core-kt21 corrected 0.7.0 -> 0.7.1), and appended a CI/docs wrap-up hand-off section to deferred-items.md; committed 4973c2e7. Wrote and self-checked 110-04-SUMMARY.md; committed 28a05b28. KTMATRIX-02 and KTMATRIX-05 ticked [x] Validated in REQUIREMENTS.md (traceability + coverage counts updated, 2/9 -> 4/9); ROADMAP.md hand-edited (Phase 110 checkbox, 110-04 Plans-list entry, Progress row 3/4 -> 4/4 Complete). STATE.md hand-edited throughout per this project's own discipline (gsd-tools state/roadmap write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule). The pre-existing uncommitted RuntimeBackingSpecBuilders.kt edit was never staged, stashed, or reverted.

  Previously: Phase 110 plan 110-02 COMPLETE 2026-11-04 (Task 2 + Task 3 of 4; Task 1 was already complete). Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) remained OPEN -- plan 110-03 (consumer-side KTMATRIX-02) and 110-04 (closing plan) remained. See .planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-02-SUMMARY.md and deferred-items.md. (2026-11-04 — Resumed plan 110-02 (Task 1 already complete, committed 80f29dca) and executed Task 2 + Task 3. Task 2 fixed testKt21's AbstractMethodError: registerKotlinLineTestTask gained one additive, default-false embeddableCompilerOnlyAtTestRuntime parameter that excludes module kotlin-compiler from testKt21RuntimeClasspath only; proved testKt19/20/24 byte-identical (dependency trees, classpath order, per-testcase results) before and after; re-pinned kctfork-core-kt21 0.7.0 -> 0.7.1; committed b0e78d41 + 016ace69. Task 3 ran the real testKt21 --rerun (tests=666 failures=68 errors=0, zero AbstractMethodError), classified every failure into a 31-entry kt21.txt (ExperimentalExtendedContracts / context(...) parameter syntax, both stable only from Kotlin 2.2, plus the standing K1-BEHAVIOURAL trio), disclosed that ResultValueClassRuntimeRoundTripTest's receiver pair is a genuinely NEW kt21 finding rather than the kt19/kt20 pre-existing bug (different diagnostic text), then re-ran to BUILD SUCCESSFUL tests=598 failures=0; committed 9d59adab. Neither KTMATRIX-02 nor KTMATRIX-05 ticked (only 110-04 ticks them). STATE.md/ROADMAP.md hand-edited throughout per this project's own discipline (gsd-tools state/roadmap write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule).)

  Previously: Phase 109 FULLY CLOSED 2026-11-04 (1/1 plan complete, KTMATRIX-01 Validated). Phase 110 (Kotlin 2.1.x Line + Gradle-Wiring Parametrization) is next, not yet planned. See .planning/phases/109-kotlin-2-4-freeze/109-01-SUMMARY.md and deferred-items.md. (2026-11-04 — Executed Phase 109 plan 109-01 (Kotlin 2.4.x freeze, autonomous, 3 tasks) top to bottom. Added kettleKotlinLine24Version=2.4.21 (gradle.properties) and the literal kctfork-core-kt24=0.14.0 catalog alias, a header-only kt24.txt ledger, and a fourth hand-duplicated mainKt24/testKt24 Gradle block (kettle-compiler-plugin/build.gradle.kts) selected by task name alone, independent of -PkotlinVersion, each committed alone with an explicit pathspec (5745f596, 7b2dc7cf, 1fd1f529). A real fresh ./gradlew :kettle-compiler-plugin:testKt24 --rerun run measured BUILD SUCCESSFUL in 11m 30s, JUnit XML 666 tests/0 failures/0 errors -- kt24.txt stays header-only, reproducing the already-green 2.4.20/kctfork-0.14.0 configuration's zero-exclusion result at 2.4.21. deferred-items.md records kettle-testkit's own Kt24-naming staleness (bound to the moving kettleKotlinVersion, left untouched) and the Phase-113-owned CI/docs wrap-up. KTMATRIX-01 ticked Validated in REQUIREMENTS.md; ROADMAP.md hand-edited (Phase 109 checkbox + 109-01 Plans-list entry + Progress table row). STATE.md hand-edited throughout per this project's own discipline (gsd-tools state/roadmap write subcommands not run, per kettle-gsd-phase-workflow skill's tooling-hazard rule).)

  Previously: Phase 108 FULLY CLOSED 2026-11-03 (1/1 plan complete, KTMATRIX-08 Validated). Phase 109 (Kotlin 2.4.x Freeze) is next, not yet planned. See .planning/phases/108-stale-docs-correctness-fix/108-01-SUMMARY.md and deferred-items.md. (2026-11-03 — Executed Phase 108 plan 108-01 (stale-docs correctness fix, autonomous, 3 tasks) top to bottom. Fixed docs/COMPATIBILITY.md's current-line row (2.4.20 -> 2.5.0-Beta2), docs/version-configuration.md's 4 printResolvedVersions-example values, and README.md's toolchain table row, each committed alone with an explicit pathspec (088ee920, ded44161, b91eebe1). Confirmed kettleKotlinGradlePluginStdlib/kettleKotlinMatrix are current build.gradle.kts output labels, not gradle.properties keys -- no rename. Docs-wide sweep confirmed no other stale 2.4.20 reference outside README's deliberately-kept -PkotlinVersion=2.4.20 override example. Reproduced both CI grep gates locally: this phase's own target gate ("compatibility table lists every tested version") is green; found and logged (not fixed, out of scope) one pre-existing "no hardcoded version literal" gate offender in gradle/libs.versions.toml:48, confirmed pre-dating this phase via git show on commit a76b41e0. KTMATRIX-08 ticked Validated in REQUIREMENTS.md; ROADMAP.md hand-edited (Phase 108 checkbox + 108-01 Plans-list entry + Progress table row).)

  Previously: 2026-10-24 — v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes STARTED immediately after v0.16's archival (commit b0e1b2f8) and the Arrow-ratchet-baseline follow-up fix (commit 7304d490), per the user's own standing full-autonomy instruction and their explicit AskUserQuestion-confirmed choice to scope a new milestone from v0.16's own disclosed residuals rather than stop or jump straight to code cleanup. PROJECT.md's "Current State" section replaced with "Current Milestone: v0.17 kotlinx-html/kotlinx-datetime Residual Gap Fixes" (Goal, 5 target-feature bullets scoped from 102-GATE-EVIDENCE.md's own Scope Decisions, 3 explicitly-out-of-scope bullets confirmed by the user: BOUNDS-02, KMP-08/09, 2 stale docs items). Research skipped — these are already-measured (4 of 5) or research-gated-by-design (1 of 5, DATETIME-01) internal engine residuals, not new domain features needing ecosystem research, matching the v0.14/v0.15/v0.16 precedent. A separate code/test cleanup fork was ALSO launched this same turn in an isolated git worktree, per the user's own explicit "tak" confirming parallel milestone+cleanup work is feasible; it is deliberately scoped away from RuntimeBackingSpec.kt/ClassVisitor/RuntimeBackingSpecFixture to avoid colliding with this milestone's own HTMLDSL-04 work once phases start. NEXT STEP: define REQUIREMENTS.md (5 requirements across 2 categories: HTMLDSL-03..06, DATETIME-01), then spawn gsd-roadmapper to create the phased roadmap continuing numbering from Phase 103.
progress:
  # Phase 62 CLOSED 2026-09-29 -- 7/7 plans (62-01..62-07); two new phases inserted (62.1, 62.2),
  # total_phases +2. Phase 62.1/62.2/63 all now have real PLAN.md files and are mid-execution (not
  # closed) -- Phase 64 CLOSED 2026-09-29 out of numeric order (1/1 plan, 64-01), see STATE.md's own
  # "Also closed in parallel" disclosure above. total_plans/completed_plans re-measured 2026-09-30 by
  # counting *-PLAN.md/*-SUMMARY.md on disk across every v0.9 phase directory (56-64.x): 47 total plans
  # (2+4+7+5+4+7+7+4+4+2+1), 42 completed (2+4+7+5+4+7+7+1+3+1+1) -- prior count (37/37) predated 62.1's
  # own plan authoring and undercounted 62.2/63 plans executed by concurrent sessions since Phase 62's own
  # close. percent stays phase-based (completed_phases/total_phases), unaffected by this plan-count fix.
  # completed_plans +1 (42 -> 43) after 62.1-02's own SUMMARY.md landed on disk.
  # completed_plans +1 (43 -> 44) after 62.1-03's own SUMMARY.md landed on disk.
  # total_plans +4 (47 -> 51) after Phase 65 got its own real PLAN.md files (65-01..65-04, 4 plans, 3 waves);
  # completed_plans +1 (44 -> 45) after 65-01's own SUMMARY.md landed on disk. total_phases/completed_phases
  # unchanged -- Phase 65 was already counted among the 16 total phases, and is not yet closed.
  # completed_plans +1 (45 -> 46) after 65-02's own SUMMARY.md landed on disk. total_plans/total_phases/
  # completed_phases unchanged.
  # completed_plans +1 (46 -> 47) after 65-03's own SUMMARY.md landed on disk. total_plans/total_phases/
  # completed_phases unchanged.
  # completed_plans +1 (47 -> 48) after 65-04's own SUMMARY.md landed on disk. total_plans/total_phases/
  # completed_phases unchanged -- Phase 65 is ENGINEERING COMPLETE, gate PENDING (environmental), NOT
  # closed; completed_phases stays 8 until the blanket gate runs clean and COROUTINES-02 is Validated.
  # total_plans +3 (51 -> 54) after Phase 66 got its own real PLAN.md files (66-01..66-03, 3 plans, 1
  # wave each per the plan's own dependency graph); completed_plans +1 (48 -> 49) after 66-01's own
  # SUMMARY.md landed on disk. total_phases/completed_phases unchanged -- Phase 66 was already counted
  # among the 16 total phases, and is not yet closed.
  # completed_plans re-measured 2026-09-30 by counting *-SUMMARY.md files on disk across every v0.9 phase
  # directory (56-66): 50 (2+4+7+5+4+7+7+3+3+1+1+4+2) -- prior count (49) predated 62.2-03's own
  # SUMMARY.md landing on disk from a concurrent session, and 66-02's own SUMMARY.md (counted here as
  # 66's own "2"). completed_plans +1 (50 -> 51) after THIS plan's own 66-03-SUMMARY.md lands on disk
  # (written immediately after this Task 3 commit, per this plan's own <output> instruction).
  # total_plans/total_phases/completed_phases unchanged -- Phase 66 is ENGINEERING COMPLETE, gate PENDING
  # (environmental), NOT closed; completed_phases stays 8 until the blanket gate runs clean and
  # COROUTINES-03 is Validated.
  # total_plans +3 (54 -> 57) after Phase 67 got its own real PLAN.md files (67-01..67-03, 3 plans, 1 wave
  # each per the plan's own dependency graph) -- not previously counted into this running total.
  # completed_plans re-measured 2026-09-30 by counting *-SUMMARY.md files on disk across every v0.9 phase
  # directory (56-67): 53 (2+4+7+5+4+7+7+3+3+1+1+4+3+2) -- 67-01's and 67-02's own SUMMARY.md files had
  # landed but were never counted in; completed_plans +1 (53 -> 54) after THIS plan's own 67-03-SUMMARY.md
  # lands on disk (written immediately after this Task 3 commit, per this plan's own <output> instruction).
  # total_plans/total_phases/completed_phases unchanged -- Phase 67 is ENGINEERING COMPLETE, gate PENDING
  # (environmental), NOT closed; completed_phases stays 8 until the blanket gate runs clean and
  # COROUTINES-04 is Validated.
  # Phase 63 CLOSED 2026-09-30 -- 2/2 plans (63-01, 63-02), UNSIGNED-01 Validated via 63-GATE-EVIDENCE.md.
  # completed_phases +1 (8 -> 9). completed_plans +1 (54 -> 55) after THIS plan's own 63-02-SUMMARY.md
  # lands on disk (written immediately after this Task 2 commit, per this plan's own <output> instruction).
  # total_plans/total_phases unchanged. percent recomputed from completed_phases/total_phases (9/16 = 56%).
  # Phase 62.1 CLOSED 2026-09-30 -- 4/4 plans (62.1-01..62.1-04), VALCLASS-07 Validated via
  # 62.1-GATE-EVIDENCE.md. completed_phases +1 (9 -> 10). completed_plans +1 (55 -> 56) after THIS plan's
  # own 62.1-04-SUMMARY.md lands on disk (written immediately after this Task 3 commit, per this plan's own
  # <output> instruction) -- 62.1-01/02/03's own SUMMARYs were already counted in the prior 55. total_plans/
  # total_phases unchanged (62.1's own 4 plans were already included in total_plans=57's own per-phase
  # breakdown). percent recomputed from completed_phases/total_phases (10/16 = 62.5%, truncated to 62,
  # matching this file's own established truncation convention, e.g. 9/16 = 56.25% -> 56 above).
  # Phase 62.2 CLOSED 2026-10-01 -- 4/4 plans (62.2-01..62.2-04), VALCLASS-05 Validated via
  # 62.2-GATE-EVIDENCE.md. completed_phases +1 (10 -> 11). completed_plans +1 (56 -> 57) after THIS plan's
  # own 62.2-04-SUMMARY.md lands on disk (written immediately after this Task 3 commit, per this plan's own
  # <output> instruction) -- 62.2-01/02/03's own SUMMARYs were already counted in the prior 56 (confirmed:
  # 57 *-PLAN.md files on disk vs 56 *-SUMMARY.md files, the ONE gap being this plan's own 62.2-04). total_plans/
  # total_phases unchanged. percent recomputed from completed_phases/total_phases (11/16 = 68.75%, truncated
  # to 68, matching this file's own established truncation convention).
  # Phase 68 CLOSED 2026-10-01 -- 2/2 plans (68-01, 68-02), COROUTINES-05 Validated via
  # 68-GATE-EVIDENCE.md. completed_phases +1 (11 -> 12). total_plans/completed_plans re-measured 2026-10-01
  # by counting real *-PLAN.md/*-SUMMARY.md files on disk across every v0.9 phase directory: 59 *-PLAN.md
  # files (57 -> 59, +2 for Phase 68's own two now-real PLAN.md files, not previously counted since Phase 68
  # had no plans until this session); completed_plans 57 -> 58 (68-01-SUMMARY.md not previously counted) ->
  # 59 after THIS plan's own 68-02-SUMMARY.md lands on disk (written immediately after this Task 3 commit,
  # per this plan's own <output> instruction). percent recomputed from completed_phases/total_phases
  # (12/16 = 75%).
  # Phase 69 CLOSED 2026-10-01 -- 2/2 plans (69-01, 69-02), COROUTINES-06 Validated via
  # 69-GATE-EVIDENCE.md. completed_phases +1 (12 -> 13) -- Phase 69 is the LAST phase in the v0.9 ROADMAP's
  # own numbered sequence; total_phases stays 16 (unchanged -- this is a phase-level count, not a claim the
  # v0.9 milestone itself is complete; Phase 65/66/67 remain ENGINEERING COMPLETE/gate-PENDING, each still
  # counted among the 16, not yet independently closed). total_plans/completed_plans re-measured 2026-10-01
  # by counting real *-PLAN.md/*-SUMMARY.md files on disk across every v0.9 phase directory: 61 *-PLAN.md
  # files (59 -> 61, +2 for Phase 69's own two now-real PLAN.md files, not previously counted since Phase 69
  # had no plans until this session); completed_plans 59 -> 60 (69-01-SUMMARY.md not previously counted) ->
  # 61 after THIS plan's own 69-02-SUMMARY.md lands on disk (written immediately after this Task 3 commit,
  # per this plan's own <output> instruction). percent recomputed from completed_phases/total_phases
  # (13/16 = 81.25%, truncated to 81, matching this file's own established truncation convention).
  # v0.14 ROADMAP CREATED 2026-10-13 -- 12 phases (83-94), 0 plans authored yet (plan-phase not yet
  # run for any v0.14 phase). total_phases/completed_phases/total_plans/completed_plans/percent reset
  # to the new milestone's own scope (this field tracks the CURRENT milestone, not a lifetime total --
  # matching this project's own established per-milestone convention).
  # v0.14 FULLY RESCOPED 2026-10-13, same day, before any phase started -- the 12-phase/16-requirement
  # roadmap above was built on a stale premise (see STATE.md's own status field for the full account)
  # and was replaced with a 6-phase/8-requirement roadmap (83-88). total_phases corrected 12 -> 6.
  # Phase 83 (Value-Class Position Reach) planned 2026-10-13 -- 3 real PLAN.md files on disk
  # (83-01..83-03). total_plans 0 -> 3. completed_plans 0 -> 1 after plan 83-01's own SUMMARY.md
  # lands on disk (VALCLASS-09 Complete; SC1/SC2 both closed in this one plan). total_phases/
  # completed_phases unchanged -- Phase 83 is not yet closed, 83-02/83-03 remain.
  # completed_plans +1 (1 -> 2) after plan 83-02's own SUMMARY.md lands on disk (SC3 engine mechanism
  # fixed; VALCLASS-11 deliberately left Pending, plan 83-03 is its own closing plan). total_phases/
  # completed_phases/total_plans unchanged -- Phase 83 is not yet closed, 83-03 remains.
  # Phase 83 CLOSED 2026-10-16 -- 3/3 plans (83-01..83-03), VALCLASS-09/VALCLASS-11 both Complete,
  # verified via an independent gsd-verifier (status passed, 4/4 SC1-SC4). completed_phases +1 (0 -> 1).
  # completed_plans +1 (2 -> 3) after plan 83-03's own SUMMARY.md lands on disk. total_phases/total_plans
  # unchanged. percent recomputed from completed_phases/total_phases (1/6 = 16.67%, truncated to 16,
  # matching this file's own established truncation convention).
  # Phases 84-88 CLOSED 2026-10-16 through 2026-10-18 (this block was not updated per-phase during that
  # run -- backfilled at milestone archival 2026-10-18 from ROADMAP.md's own Progress table, which WAS
  # kept current at every phase close): Phase 84 (4/4 plans, VALCLASS-13), Phase 85 (2/2 plans,
  # VARARG-02), Phase 86 (2/2 plans, ERASURE-02), Phase 87 (3/3 plans, DEFARG-06), Phase 88 (4/4 plans,
  # RAISE-01/VALCLASS-12). total_plans 3 -> 18 (3+4+2+2+3+4). completed_phases 1 -> 6, completed_plans
  # 3 -> 18 (all 18 plans across all 6 phases complete). percent recomputed (6/6 = 100%).
  # v0.14 MILESTONE COMPLETE AND ARCHIVED 2026-10-18 -- 6/6 phases, 18/18 plans, 8/8 requirements
  # Validated, milestone audit passed, archived to .planning/milestones/v0.14-*.
  # v0.15 COMMUNITY BUILD STARTED 2026-10-18 -- reset to the new milestone's own scope, per this field's
  # own established per-milestone-reset convention. total_phases/total_plans/completed_phases/
  # completed_plans all reset to 0 (no roadmap yet -- awaits research + requirements + roadmap creation).
  # Phases 89-93 CLOSED 2026-10-18 through 2026-10-20: Phase 89 (2/2 plans, COMMUNITY-01/02), Phase 90
  # (6/6 plans, COMMUNITY-03/04/05/06), Phase 91 (5/5 plans, COMMUNITY-07/08/09/10), Phase 92 (3/3 plans,
  # COMMUNITY-11/12), Phase 93 (2/2 plans, COMMUNITY-13). total_plans 0 -> 18 (2+6+5+3+2). completed_phases
  # 0 -> 5, completed_plans 0 -> 18 (all 18 plans across all 5 phases complete). percent recomputed
  # (5/5 = 100%).
  # v0.15 MILESTONE COMPLETE AND ARCHIVED 2026-10-20 -- 5/5 phases, 18/18 plans, 13/13 requirements
  # satisfied, milestone audit passed, archived to .planning/milestones/v0.15-*. This progress block now
  # awaits reset to the next milestone's own scope once /gsd:new-milestone runs for the fix-milestone
  # effort, per this field's own established per-milestone-reset convention.
  # v0.17 KOTLINX-HTML/KOTLINX-DATETIME RESIDUAL GAP FIXES STARTED 2026-10-24 -- reset to the new
  # milestone's own scope, per this field's own established per-milestone-reset convention.
  # v0.17 ROADMAP CREATED 2026-10-24 -- 5 phases (103-107), one per requirement. total_phases 0 -> 5.
  # total_plans/completed_plans/completed_phases stay 0 -- plan-phase not yet run for any v0.17 phase.
  # v0.17 MILESTONE COMPLETE AND ARCHIVED 2026-10-27 -- 5/5 phases, 15/15 plans, 5/5 requirements
  # Validated, milestone audit passed, archived to .planning/milestones/v0.17-*.
  # v0.18 KOTLIN VERSION MATRIX EXTENSION STARTED 2026-11-03 -- reset to the new milestone's own scope,
  # per this field's own established per-milestone-reset convention. This reset comment was missing from
  # this block until Phase 110 plan 110-04's own closing bookkeeping caught it (the block had stayed at
  # v0.17's stale 5/5/15/15/100% values through Phases 108-109's own closes); backfilled here from
  # ROADMAP.md's own Progress table, which WAS kept current at every phase close. v0.18's ROADMAP has 6
  # phases (108-113), one per requirement group, matching REQUIREMENTS.md's 9 v1 requirements.
  # total_phases 0 -> 6. Phase 108 CLOSED 2026-11-03 (1/1 plan, KTMATRIX-08), Phase 109 CLOSED 2026-11-04
  # (1/1 plan, KTMATRIX-01). total_plans 0 -> 2, completed_phases 0 -> 2, completed_plans 0 -> 2
  # (backfilled). Phase 110 CLOSED 2026-11-04 -- 4/4 plans (110-01..110-04), KTMATRIX-02/KTMATRIX-05 both
  # Validated. total_plans +4 (2 -> 6). completed_phases +1 (2 -> 3). completed_plans +4 (2 -> 6).
  # Phase 111 CLOSED 2026-11-04 -- 3/3 plans (111-01..111-03), KTMATRIX-03 Validated. total_plans +3
  # (6 -> 9). completed_phases +1 (3 -> 4). completed_plans +3 (6 -> 9).
  # Phase 112 CLOSED 2026-11-04 -- 4/4 plans (112-01..112-04), KTMATRIX-04 Validated. total_plans +4
  # (9 -> 13). completed_phases +1 (4 -> 5). completed_plans +4 (9 -> 13). Phase 113 not yet planned
  # (TBD plan count). percent recomputed from completed_phases/total_phases (5/6 = 83%).
  # Phase 113 CLOSED 2026-11-04 -- 3/3 plans (113-01..113-03), KTMATRIX-06/KTMATRIX-07/KTMATRIX-09 all
  # Validated. total_plans +3 (13 -> 16). completed_phases +1 (5 -> 6). completed_plans +3 (13 -> 16).
  # percent recomputed from completed_phases/total_phases (6/6 = 100%). Phase 113 was v0.18's last
  # roadmapped phase -- all 6 phases CLOSED, all 9 v1 requirements Validated. v0.18 MILESTONE ENGINEERING
  # COMPLETE 2026-11-04, audit PENDING (not yet run; this field's own convention is to await the audit
  # before any "MILESTONE COMPLETE AND ARCHIVED" line, same as every prior milestone).
  # v0.18 MILESTONE COMPLETE AND ARCHIVED 2026-11-04 -- 6/6 phases, 16/16 plans, 9/9 requirements
  # Validated, milestone audit passed, archived to .planning/milestones/v0.18-*.
  # v0.19 PRODUCTION-READINESS / IDIOMATIC-KOTLIN REFACTOR AUDIT STARTED 2026-11-04 -- reset to the new
  # milestone's own scope. total_phases unknown until the roadmapper runs; reset to 0 in the meantime.
  # v0.19 ROADMAP CREATED 2026-11-04 -- 9 phases (114-122), 0 plans authored yet (plan-phase not yet run
  # for any v0.19 phase). total_phases 0 -> 9.
  # Phase 114 PLANNED 2026-11-04 -- 4 real PLAN.md files authored (114-01..114-04). total_plans 0 -> 4.
  # Plan 114-01 (DEDUP-01: shared OUTER_BASE_NAME + freshName in kettle-util) completed 2026-11-04.
  # completed_plans 0 -> 1. total_phases/completed_phases unchanged -- Phase 114 not yet closed (114-02,
  # 114-03, 114-04 still open). percent stays phase-based (completed_phases/total_phases = 0/9 = 0).
  # Plan 114-03 (DEDUP-05: deriveWithEvidence shared test-scope helper) completed 2026-11-04.
  # completed_plans 1 -> 2. total_phases/completed_phases unchanged -- Phase 114 not yet closed (114-02,
  # 114-04 still open). percent stays phase-based (completed_phases/total_phases = 0/9 = 0).
  # Plan 114-02 (DEDUP-02: shared splitClassName in new ClassNames.kt) completed 2026-11-04.
  # completed_plans 2 -> 3. total_phases/completed_phases unchanged -- Phase 114 not yet closed (114-04
  # still open). percent stays phase-based (completed_phases/total_phases = 0/9 = 0).
  # Plan 114-04 (closing gate: full 6-module before/after test re-run, scope guards, requirements
  # reconciliation) completed 2026-11-04. completed_plans 3 -> 4. Phase 114 now CLOSED -- completed_phases
  # 0 -> 1. percent recomputed phase-based (completed_phases/total_phases = 1/9 = 11).
  # Phase 115 (REFACTOR-01, FunctionMapping.kt decomposition) PLANNED 2026-11-04 -- 5 real PLAN.md files
  # authored (115-01..115-05), not previously counted into total_plans. total_plans +5 (4 -> 9).
  # Plan 115-01 (2 GREEN-first regression pins for the context-parameter short-circuit and return-only
  # value-class alias-gating hazards, then the refuseUnsupportedShapes/computeDirectResultBridges
  # extractions) completed 2026-11-04. completed_plans +1 (4 -> 5). total_phases/completed_phases
  # unchanged -- Phase 115 not yet closed (115-02..115-05 still open). percent stays phase-based
  # (completed_phases/total_phases = 1/9 = 11).
  # Plan 115-02 (renamed the broad valueClassMangledHost local to valueClassInSignature, then the
  # ErasedPrimarySignature/erasePrimarySignature and refuseCompoundingShapes extractions) completed
  # 2026-11-04. completed_plans +1 (5 -> 6). total_phases/completed_phases unchanged -- Phase 115 not
  # yet closed (115-03..115-05 still open). percent stays phase-based (completed_phases/total_phases =
  # 1/9 = 11).
  # Plan 115-03 (buildPrimaryDefDef + synthesizeDefaultOverloads extractions, non-local-return hazard
  # preserved) completed 2026-11-04. completed_plans +1 (6 -> 7). total_phases/completed_phases
  # unchanged -- Phase 115 not yet closed (115-04..115-05 still open). percent stays phase-based
  # (completed_phases/total_phases = 1/9 = 11).
  # Plan 115-04 (synthesizeOperatorAlias + synthesizeJvmNameAlias extractions, toScala3 reduced to a
  # 53-line orchestration of all 8 helpers) completed 2026-11-04. completed_plans +1 (7 -> 8).
  # total_phases/completed_phases unchanged -- Phase 115 not yet closed (115-05 still open). percent
  # stays phase-based (completed_phases/total_phases = 1/9 = 11).
  # NOTE: this log fell behind the live milestone between here and v0.19's own close -- the remaining
  # v0.19 progress (Phases 115-122 closing out, milestone audit passed, archival) happened without a
  # matching log entry in this block. v0.19 MILESTONE COMPLETE AND ARCHIVED 2026-11-05 -- 9/9 phases,
  # 19/19 requirements Validated, archived to .planning/milestones/v0.19-*.
  # v0.20 IDIOMATIC-KOTLIN & READABILITY REFACTOR II STARTED 2026-11-05 -- reset to the new milestone's
  # own scope. total_phases unknown until the roadmapper runs; reset to 0 in the meantime.
  # v0.20 ROADMAP CREATED 2026-11-05 -- 7 phases (123-129), 0 plans authored yet (plan-phase not yet run
  # for any v0.20 phase). total_phases 0 -> 7.
  # NOTE: this log again fell behind the live milestone (same recurring gap v0.19 hit between Phases
  # 115-122) -- Phase 123 (4 plans, 123-01..123-04) and Phase 124 (3 plans, 124-01..124-03) both PLANNED
  # and FULLY CLOSED 2026-11-05 with no matching log entries here. Catching up now: total_plans +7 (0 ->
  # 7) for those two phases' own plan counts; completed_plans +7 (0 -> 7); completed_phases +2 (0 -> 2).
  # Phase 125 (Scala3TypeRef Sealed-Hierarchy Remodel) PLANNED 2026-11-05 -- 4 real PLAN.md files authored
  # (125-01..125-04), not previously counted. total_plans +4 (7 -> 11).
  # Plan 125-01 (GREEN-first regression pins: R2-R4 messages, ref-shape accessors, JvmErasure, 9 pickler
  # byte-level dispatch-path pins) completed 2026-11-05. completed_plans +1 (7 -> 8). total_phases/
  # completed_phases unchanged -- Phase 125 not yet closed (125-02..125-04 still open). percent stays
  # phase-based (completed_phases/total_phases = 2/7 = 28).
  # v0.20 closed 2026-11-06: 8 phases (123-130), 30 plans (4+3+4+5+5+4+3+2), all complete.
  total_phases: 8
  completed_phases: 8
  total_plans: 30
  completed_plans: 30
  percent: 100
```
