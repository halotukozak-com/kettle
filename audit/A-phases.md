# Track A: phase closure audit (read-only), 2026-11-10

Method: grep / git log / file reads only. No Gradle, no tests, nothing ticked. Sources: ROADMAP, REQUIREMENTS, STATE,
BACKLOG, every `.planning/phases/13[6-9]*` and `14*` directory, `gsd-sdk query stats.json` and `validate.health`.
HEAD at audit: b5cc5132 (working tree clean at start). `validate.health`: status degraded, 2 x W009 (141, 143), I001 for
140-07..10, 142-01..13 (no SUMMARY, "may be in progress"). Phases 144 and 146 have no directory (not in scope).

## Phase table

| Phase | State | Evidence | Missing artifact | Recommended action | Needs user |
|---|---|---|---|---|---|
| 136 | Executed, ROADMAP `[ ]`, progress row "Partial", verdict **gaps_found** | plans 02, 03 have SUMMARY, 136-01 withdrawn; `136-GATE-EVIDENCE.md` present; TESTUTIL-01 `[x]`; DEDUP-09/10 `[ ]` PARTIAL; `git grep 'URLClassLoader('` still finds 6 sites in 3 files | `136-VERIFICATION.md`; `136-VALIDATION.md` is present but `draft`, `nyquist_compliant: false`, sign-off boxes unchecked | Write VERIFICATION as gaps_found. Open a follow-up plan (136-04, or a new phase) for the 6 URLClassLoader sites and the 4 testkit files; all 8 deferred files are clean now. Do NOT tick DEDUP-09/10. Phase 142 treats DEDUP-10 as KEEP-OWNED, so no phase owns the rest today | Y: assign the owner (reopen 136 vs fold into 142) |
| 140 | In progress, ROADMAP `[ ]` (also all 10 plan boxes `[ ]`) | PLAN 01-10; SUMMARY + MANIFEST for 01-06 (commits 7851e5cb..81328a04); 07, 08 have MANIFEST but no SUMMARY; 09, 10 have no SUMMARY/manifest; `140-VALIDATION.md` present (draft, `nyquist_compliant: false`); 140-10 gate not run (verdict comes from CI) | SUMMARY 07-10; GATE-EVIDENCE, RECONCILIATION, CLOSE-NOTES (all produced by 140-10) | Finish 07/08, push, 140-09, then 140-10 from a complete CI run. Bookkeeping: tick plan boxes 01-06 in ROADMAP (summaries exist). FIXTURE-02b/03 stay `[ ]` until 140-10 | N |
| 141 | ROADMAP `[x]`, REQUIREMENTS COMMENT-02 `[x]`; verdict **gaps_found (minor)** | 3/3 SUMMARY, `141-GATE-EVIDENCE.md`; 69 .kt/.scala files touched by 141-01/02 commits (matches claim); `KettleConsumerSampleProject.kt` still cites `24-03` and `CVALID-01` at lines 49, 149, 210, 212 | `141-VERIFICATION.md`, `141-VALIDATION.md` (W009: RESEARCH has a Validation Architecture) | Write VERIFICATION. Strip the deferred file (now clean) and the 5 residual evidence-path pointers in a small follow-up commit; then mark COMMENT-02 fully verified. Generate VALIDATION.md retroactively (`/gsd-validate-phase 141`) or record waiver, as comment-only | Y: accept "ticked with residue", or reopen COMMENT-02 |
| 142 | Planned, ROADMAP `[ ]`, no executed plan | 13 PLANs, CONTEXT, RESEARCH, 3 scan scripts; waves 1-3; `142-04` has `blocked_until: Phase 140 closed`; all plans say "starts after 136 and 140" | SUMMARYs (none yet); VALIDATION.md not required (RESEARCH has no Validation Architecture) | Wait for 140-10. Plans 01-03, 05-08 are `wave 1`, no deps, but the phase header gates them on 140 (same files). Resolve the DEDUP-10 ownership gap (see 136) before starting | Y (same decision as 136) |
| 143 | Planned 25 plans; 01-04 done; ROADMAP `[ ]` for all 25 | SUMMARY + commits for 01-04 (d2ef4538, 7b19fd04, a868e93f, 1d456478), each `status: complete`; 05-25 have PLAN only; `143-baselines/`, `143-tools/` present; W009 | `143-VALIDATION.md` (REQUIRED: RESEARCH line 202 has "Validation Architecture"; absent); ROADMAP boxes 143-01..04 not ticked though complete | Generate VALIDATION (`/gsd-validate-phase 143`) or waive. Tick 01-04 boxes. Blockers listed below | N (Y only for blocker waivers) |
| 144 | Not started, ROADMAP `[ ]`, no phase dir | `stats.json` has no phase 144 directory | RESEARCH/PLANs (not planned) | None now; depends on 143 | N |
| 145 | Planned, ROADMAP `[ ]` | 145-01, 145-02 PLAN; no SUMMARY; criterion 1 may be a recorded no-op (no 3.9.1 on Maven Central as of 2026-11-10); 145-01 edits `ci.yml` and should wait for 147 | SUMMARYs; VALIDATION not required (no Validation Architecture) | Execute 145-01 after 147-01 gate; 145-02 after it. Keep unticked until a real bump or recorded no-op | N |
| 146 | Not started, last by user decision, no phase dir | ROADMAP only | n/a | None | N |
| 147 | In progress, ROADMAP `[ ]` (3 plan boxes `[ ]`) | 147-01 SUMMARY `status: tasks 1-2 complete; task 3 pending CI run`; commit dc40ec9f (ci.yml split); 147-02/03 PLAN only; latest `gh run list`: 42825817317 (ci(147-01) commit) in_progress, 42827462512 pending | `147-01-GATE-EVIDENCE.md` (needs `CI run:/OLD run:/VERDICT:` lines); SUMMARY 02, 03; VALIDATION not required (RESEARCH has no Validation Architecture) | When a complete run of the split workflow finishes, run the 147-01 task 3 steps (download `test-reports-scala-3.9.0`, `html_cases.py` diff vs old run, timings) and write the gate file. Then 147-02, 147-03. Tick 147-01 only after the gate says PASS. Also record branch-protection rename (STATE blocker) | Y: branch protection (`build (Scala 3 3.9.0)` now compile-only, `test-default` is new) |

## 143 blockers (every blocked plan, exact text)

Source of truth: STATE.md "Current focus": "143/144/146 remain (143-05, 10-24 blocked)"; session note
`.planning/notes/2026-11-09-session-status-v2-12-plus-test-framework.md` line 90: "143-06/07 (consumer, mapper)
czekają na Fazę 142; 143-05 (testkit; usuwa kotlin("test")) i 10-24 czekają na 139/140/142 + czyste build files
testkit/gradle-plugin." The plans carry these preconditions:

- **143-05** (wave 3, depends_on 143-01): two blockers. (a) 143-05 PLAN "Build-file precondition (STOP rule)": if
  `git status --short -- kettle-testkit/build.gradle.kts kettle-compiler-plugin/build.gradle.kts kettle-tasty-emitter/build.gradle.kts kettle-gradle-plugin/build.gradle.kts`
  prints any line, "a foreign sweep still has uncommitted changes in a build file this plan must edit: STOP and report to the orchestrator". At audit start `git status` was clean, so this blocker is currently clear. (b) line 104: "this plan's baselines must be taken on a master that already contains Phases 138/139/140/142's test rewrites" (loop `for p in 138 139 140 142` at line 97). 138 and 139 done; 140 and 142 are open. This is the live blocker.
- **143-10..12** (tasty-emitter), **143-13..16** (testkit tests), **143-17..22** (compiler-plugin), **143-23..24** (gradle-plugin): wave 4-5, all `depends_on: ["143-05"]`, so they inherit 143-05's blocker (140 and 142 test rewrites). 143-12, 143-16, 143-22, 143-24 are module parity gates.
- **143-25** (closing, wave 6): depends on 143-01..24.
- **143-06** (kettle-consumer, "gated on Phase 142") and **143-07/08/09** (kettle-mapper): carry the plan note "This plan edits files Phase 142 (DEDUP-11) may rewrite concurrently" with `PRECONDITION FAILED` stop rule; wait for Phase 142. Note: in the session note these are listed as waiting on 142, but they are NOT in the STATE.md "05, 10-24" list. ROADMAP says kettle-mapper "can migrate earlier", which conflicts with the 142 gate in 143-07..09; worth a user decision (see items needing user).
- 143-02/03/04 left "dangling dirty IDE files" (model 73 calls in 3 files, metadata 32 in 3) to be settled by 143-25; not a blocker, a carried residue.
- No plan has a `blocked_until` frontmatter key; the blockers are prose preconditions only (the only `blocked_until` in the repo phases is 142-04).

## VALIDATION.md requirement per phase

| Phase | RESEARCH has "Validation Architecture" | VALIDATION.md required | Exists |
|---|---|---|---|
| 136 | yes (line 271) | yes | yes, but `status: draft`, `nyquist_compliant: false`, sign-off unchecked, all task rows `pending` |
| 140 | no (no such heading) | no (optional) | yes (draft, `nyquist_compliant: false`) |
| 141 | yes (W009) | yes | **no** |
| 142 | no | no | no |
| 143 | yes (line 202) | yes | **no** (W009) |
| 145 | no | no | no |
| 147 | no | no | no |

## 136 verdict: gaps_found

ROADMAP success criteria vs code (all via `git grep`, `git log`, file reads):

1. **URLClassLoader routing: NOT MET (0/6).** `git grep -nE 'URLClassLoader\(' -- '*.kt'` outside `.planning` returns, besides the allowed
   factory in `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt:8` and a KDoc mention
   (`DerivedStdlibSelfConsistencyTest.kt:57`), exactly the 6 target sites:
   `ClassFileEditorTest.kt:48,112`, `ModuleFacadeRuntimeBackingTest.kt:60`, `RuntimeBackingPassTest.kt:561,716,1049`
   (all in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`). Plan 136-01 was withdrawn (live writer). DEDUP-09 correctly stays `[ ]` PARTIAL (0/6). `deferred-items.md` "Status at phase close" confirms all deferred files were clean at close, so the work was never retried.
2. **Helper consolidation: PARTIAL.** Done: `MetadataReader.metadataAnnotation()` and `toKotlinMetadata()` are public (`MetadataReader.kt:59,72`); the 2 clean files (`PerUnitEmissionRobustnessTest.kt`, `ActualTypeAliasFixtureHygieneTest.kt`) have no private copies; `MetadataFixtures.reconstructMetadataAnnotation()` is a one-line delegate (line 31); scope extension `reconstructMetadataAnnotation()` disclosed in 136-02-SUMMARY. Remaining (still in tree): private `classNodeOf` x4, `ClassNode.metadataAnnotation()` x4 and `reconstructMetadataAnnotation()` x4 in the four `kettle-testkit/.../consumer/` files `ContextReceiverTypesMeasurementTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`, `MultiFileClassGroundTruthTest.kt`, `MultiFileFacadeFixtureTest.kt` (12 declarations), plus a module-local `classNodeOf` in `kettle-metadata-frontend/src/test/.../MetadataFixtures.kt:21` (not part of the original 6, and it reads with SKIP_CODE like the canonical one; candidate to route through `MetadataReader.classNodeOf`). The summary's count of "16 remaining declarations" matches this. DEDUP-10 correctly `[ ]` PARTIAL.
3. **assertThrows util: MET.** `kettle-util/src/testFixtures/kotlin/dev/kettle/util/AssertThrows.kt` is `@IgnorableReturnValue inline fun <reified T : Throwable> assertThrows(noinline executable: () -> Any): T` using `val _ = executable()`; `kettle-util/build.gradle.kts:9` has `java-test-fixtures`, lines 46-47 skip both test-fixtures variants (publication parity: empty POM/module diff per GATE-EVIDENCE); `kettle-consumer/build.gradle.kts:35` has `testImplementation(testFixtures(project(":kettle-util")))`; tests `AssertThrowsTest.kt` (5 cases) and `UtilTestFixturesConsumptionTest.kt` (1 case) exist and were committed RED-first (30fd9008, then 899ca635, 0cc8d442). TESTUTIL-01 `[x]` is justified. Caveat: only one production consumer (`dev.kettle.util.assertThrows` import count = 1); `ConsumerMainTest.kt` deliberately not migrated.
4. **Before/after parity: MET (as documented).** `136-GATE-EVIDENCE.md`: PHASE_BASE 8313d887 to PHASE_HEAD 0cc8d442, five modules, only the 6 declared PASS additions, 15 pre-existing failures + 1 skip identical on both trees; scope guard shows only `.planning/` foreign commits. Not re-run (audit is read-only).

Other findings:
- No `136-VERIFICATION.md`; `136-VALIDATION.md` is stale draft (`nyquist_compliant: false`).
- Ownership gap: `142-RESEARCH.md` lines 55, 230 list DEDUP-10's `classNodeOf`/`metadataAnnotation`/`reconstructMetadataAnnotation` as "KEEP-OWNED (Phase 136)", and 142-07 says DEDUP-10 sites "are untouched". So after 142 the 12 testkit declarations and 6 URLClassLoader sites still belong to nobody.
- STATE blocker: local branch `wip/main-tree-dirty-2026-11-10` contains an unapplied "AssertThrows deletion"; if applied it would break TESTUTIL-01's criterion 3 (the file is tracked at HEAD).
- Phase statuses disagree: stats.json "Executed", ROADMAP checkbox `[ ]`, progress row "Partial", ROADMAP body "Executed ... DEDUP-09/DEDUP-10 PARTIAL". Consistent in meaning, but 136 can never reach `[x]` without the follow-up.
- Recommended close path: one small follow-up plan (two commits: 6 URLClassLoader sites; 4 testkit files + MetadataFixtures classNodeOf), then VERIFICATION passed and tick DEDUP-09/10. Mechanical per `deferred-items.md`, which already has the exact edit recipe.

## 141 verdict: gaps_found (minor, bookkeeping plus 1 deferred file)

1. **Classification and strip (SC1): MOSTLY MET.** 141-01/02 commits touched 69 distinct .kt/.scala files (`git log --grep='(141-0[12])' --name-only`), matching "69 files". `141-GATE-EVIDENCE.md` classifies the closing grep (211 hits) into 5 buckets with zero unexplained. Re-run now (`git ls-files '*.kt' '*.scala' | xargs grep -noE '\b[A-Z][A-Z0-9]{1,15}-[0-9]{2}\b'`) gives 191 hits (fewer than 211: later commits removed some, none added; not a regression).
2. **ConsumerJarProofTest (SC2): MET.** Lines 251 and 306 (string literals "MEASURED divergence from the former 3.3.8 leg") are intact; the real comment at 205-207 and 25 carries no stale citation. (ROADMAP's 259/287/316 numbers shifted after edits.)
3. **Fresh residual re-grep (SC3): NOT FULLY MET.**
   - Deferred file: `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/support/KettleConsumerSampleProject.kt` still has KDoc citations `24-03 / StdlibPassThroughTest` (line 49), `24-03 / ArrowTransformAcceptanceTest` (149, 210) and `CVALID-01` (212). `git status` is clean now, so the "live foreign writer" reason is gone.
   - "Evidence-path pointers" shape: 6 comment lines still point into `.planning/` or at `NN-VERIFICATION.md`: `ArrowModuleCompileSmokeTest.kt:13`, `DefaultArgumentGroundTruthTest.kt:26`, `RuntimeContractGroundTruthTest.kt:19,68`, `examples/feature-showcase/scala-consumer/Main.scala:6` (plus `.planning/milestones/.../63-00-Spike.kt:16`, archived evidence, out of scope). The 141 grep pattern (`[A-Z]{2,}-NN`) could not see these shapes, though SC3 names "evidence-path pointers".
   - Plan-ID citations like `08-01`, `13-02`, `04-12` are not caught by the pattern either: 103 comment lines in `kettle-compiler-plugin/src/test` (e.g. `InnerClassIrProbeTest.kt` x6, `RuntimeContractGroundTruthTest.kt` x4, `ArrowOptionAcceptanceTest.kt` x3). Under the repo's hygiene rule ("GSD phase/rule-ID/planning-doc citations in comments are slop") these are in the same class. ROADMAP's 141 scope names requirement-ID shapes, so this is arguably out of 141's literal scope, but it is the real remaining volume for the "comment-prose trimming (B)" audit item.
4. **Parity (SC4): MET with disclosed exceptions.** Gate byte-identical on 6 Gradle-buildable modules; `kettle-gradle-plugin` test task and sbt/mill plugins blocked identically on both trees (environment), named in `141-GATE-EVIDENCE.md`. Comment-only edits, so low risk.
5. **Artifacts:** no `141-VERIFICATION.md`; no `141-VALIDATION.md` although RESEARCH has a Validation Architecture (this is the W009).
6. **Tick status:** ROADMAP `[x]`, REQUIREMENTS `[x]` Complete, traceability "Complete". Defensible only if the deferred file and 5 pointers are treated as accepted residue; otherwise reopen.

## Items needing the user

1. 136/142 ownership of the remaining DEDUP-09/10 sites (6 URLClassLoader + 12 testkit declarations + MetadataFixtures classNodeOf): reopen 136 with a 136-04 plan, or add them to 142 explicitly.
2. COMMENT-02: accept the tick with the one deferred file, 5 pointers and ~103 plan-ID comment lines as residue, or add a small cleanup commit (and decide whether `NN-NN` plan IDs count).
3. VALIDATION.md for 141 and 143 (W009): generate retroactively or waive in writing; 136's draft needs sign-off or a waiver.
4. 147-01 gate: needs a complete CI run of the split workflow (runs 42825817317 and 42827462512 were in_progress/pending at audit time); then branch-protection check names (`build (Scala 3 3.9.0)`, new `test-default`).
5. 143-07/08/09 (kettle-mapper) are gated on Phase 142 in the plans, but ROADMAP says mapper "can migrate earlier": confirm which rule wins.
6. `wip/main-tree-dirty-2026-11-10` contains an AssertThrows deletion: do not merge it as is.
