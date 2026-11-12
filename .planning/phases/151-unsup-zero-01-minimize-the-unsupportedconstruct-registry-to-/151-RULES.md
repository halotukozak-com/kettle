# Phase 151 executor rules (every plan references this file)

## 1. Hard constraints

1. Never run gsd-tools write subcommands (state advance-plan / update-progress / record-session / record-metric, roadmap update-plan-progress, phase complete, milestone complete, commit). Never edit ROADMAP.md, REQUIREMENTS.md or STATE.md. Never push. Never post GitHub comments. Never `git add -A` / `git add .`.
2. Gradle runs ONLY in your own detached worktree under the session scratchpad (`git worktree add --detach $SCR/wt-151-NN <master-sha>`), never in the main tree. Heavy modules (kettle-compiler-plugin, kettle-testkit, kettle-tasty-emitter, kettle-consumer) run only offline: `./gradlew --offline --init-script <force36 init script> ...`; locate the existing force36 init script from Phase 150 plans/summaries (grep `force36` in `.planning/phases/14*/` and `150-*`). No full suites locally. Single Scala leg 3.9.0, no `-PscalaTestVersion`.
3. Foreign dirty/staged files in the main tree are OFF-LIMITS: snapshot `git status --short` first; never edit, stage, restore or commit a path you did not create. Untracked directories of other phases are off-limits.
4. Commit ONLY via a bash script using a temp index: `GIT_INDEX_FILE=$(mktemp)`, `git read-tree HEAD`, `git update-index --add -- <literal paths>`, `git write-tree`, `git commit-tree -p HEAD`, then compare-and-swap `git update-ref refs/heads/master <new> <old-head>`. Before commit-tree check the tree differs from HEAD's tree (non-empty commit). Message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>` (the live session model; it supersedes any model name in older plan text). Recipe reference: `.planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-RULES.md` section 4. No `--amend`. Verify with `git show --stat --format=%h HEAD`.
5. No emojis. No GSD phase/plan/requirement ids, no file:line pointers and no change-history narration in source or test comments; cut comment volume.
6. Tests follow `.planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-RULES.md`: Kotest matchers (no JUnit assertions), minimal `withClue`, infix for single-argument matchers, `NES(...)`/`NonEmptyList` where the production type requires. New tests for derivation shapes are `pluginDeriveFixtures` folders (`setup.properties` with `mode=new-plugin-derive`, `.kt`, `.scala`, `expected.check`, `expected.warnings`), never new `ScalaOracle.compile` strings. Every lifted shape needs a plugin-derive fixture AND a derived-jar-mode fixture (`new-plugin-derive(derived-jar-mode)`), plus a negative-control sibling that still refuses.
7. Sources of truth when a plan names a library: `docs/FEATURE_PARITY.md` per-library sweep. Real-library proof = re-run of the AFFECTED library only (testkit consumer proof, cleared `~/.kettle/consumer-cache`), asserting its `mapperUnsupported` count drops by exactly the expected number and no other category moves. Heavy proofs are confirmed in CI (one push per day, performed by the orchestrator, not by the executor).

## 2. Lift discipline (every lift plan)

- Task order: (1) RED: add the fixtures and flip the pinned "stays refused" tests; record the failing evidence in the SUMMARY (the failure must be the refusal, not a typo) and commit RED alone; (2) GREEN: smallest mapper/pickler/backing change; (3) real-library evidence task or CI-pending note in SUMMARY.
- Before changing any refusal text/label: `grep -rn` the construct name, the label (e.g. SUSPEND-02, FIDELITY-01) and the reason text over `*/src/test`, `*/src/test/resources` (`expected.warnings`, `ARROW-COVERAGE-BASELINE.md`), and `docs/`. Pinned labels and the eight `pluginDeriveFixtures` `expected.warnings` stay verbatim until the lane is lifted. `ArrowModuleCompileSmokeTest` requires every warning label to be a registered `UnsupportedConstruct` entry, so an enum constant is never removed by a lift plan.
- Lift plans do NOT edit `UnsupportedFeature.kt`, `docs/UNSUPPORTED_CONSTRUCTS.md`, `docs/FEATURE_PARITY.md` or `docs/SUPPORT.md`; only the lane closing plan does. A lift plan's SUMMARY must state "what still fails after this lands".
- Both front ends: model fields are additive-optional, populated by both `kettle-compiler-plugin` IR extraction and `kettle-metadata-frontend`; mutually exclusive states use one sealed type (skill `kettle-derivation-model-rules`).
- File locks: the plan's `files_modified` is the lock list; if a needed file is outside it and appears in another plan of the same wave, stop and report instead of editing.

## 3. Lane closing plans

A closing plan (a) produces and commits the grep table (`UnsupportedConstruct.<NAME>\b` in every module `src/main`, bare `<NAME>` in `when`/imports, `src/test`, `src/test/resources`, `docs/`), (b) stops at a `checkpoint:human-verify` that confirms CI is green for the lane's lifts and approves the retirement, (c) then retires fully lifted constants together with their tests, fixtures, ARROW baseline count-0 rows and docs rows (repoint sample-value tests such as `UnsupportedFeatureTest` and `UnsupportedFeatureMatchersTest`), and rewrites the KDoc of retained constants to cite their committed (c) proof. It never ticks UNSUP-ZERO-01 (only 151-39 may).

## 4. Evidence-only plans

No production code change: after the plan, `git diff --stat <base>..HEAD -- '*/src/main/*'` must be empty. Any candidate fix applied to measure must be reverted and proven reverted. Every claim of "impossible" needs a committed measurement (kotlinc `javap`, scalac output or JVM run) on the pinned compiler (CI-confirmed when local kotlinc differs from the pin). Local `kotlinc`/`scalac`/`javap` are for spikes only.

## 5. CI confirmation of (c) proofs (mandatory)

Every ABI or (c) fact measured on the local kotlinc, scalac or javap (which are not the pinned compilers) MUST become a committed `pluginDeriveFixtures` folder or test that runs on the pinned compiler in CI (the fixture asserts the measured descriptor or the expected refusal). A constant may be retained as a (c) only when its CI-confirm line is resolved from a green CI run; an unresolved line keeps the lane PARTIAL and the constant is marked UNCONFIRMED in its KDoc. Lane closing plans and plan 39 carry the rows 'CI-PENDING resolved' and 'CI-confirm resolved' in their grep tables and audit.

## 6. A (b) verdict is never a (c)

If a spike or probe shows a shape is liftable (class b) but the lane plan does not lift it, the executor stops and reports; the orchestrator inserts an additional lift plan before the lane closes. A (b) shape must never be retained as a (c) constant. While such a plan is pending the requirement ends PARTIAL.

## 7. File locks and fixtures

Lift plans only ADD new `pluginDeriveFixtures` folders, always named `unsup151-NN-<shape>` (NN = the plan number; this is the file lock `pluginDeriveFixtures/unsup151-NN-*/`), and flip a pre-existing refusal fixture only by `git mv` into that prefix with its `expected.warnings` removed; they never edit `expected.warnings`, `UnsupportedFeatureTest`, `UnsupportedFeatureMatchersTest`, `ArrowModuleCompileSmokeTest` or `ARROW-COVERAGE-BASELINE.md`. Those belong to the lane closing plan only. Verify steps run targeted `--tests` filters; full module suites and fixture runs happen in CI, heavy modules compile offline only.
