# Track B: requirements ledger audit (read-only), 2026-11-10

Method: grep / file reads / `gsd-sdk query stats.json` only. No Gradle, no tests, nothing ticked or edited except this report.
Sources: `.planning/REQUIREMENTS.md` (R), `.planning/ROADMAP.md` (RM), `.planning/audit/A-phases.md`, phase 136/139/142 files.
HEAD at audit: 33bd27e7.

## Counts

- Total 25 (R:336). `[x]` = 11: COMMUNITY2-01/02/03/06/09/10, INVARIANT-06, TESTUTIL-01, FIXTURE-01, FIXTURE-02a, COMMENT-02.
  This equals `stats.json` `requirements_complete: 11`, `requirements_total: 25`.
- `[ ]` = 14: COMMUNITY2-04/05/07/08, DEDUP-09/10/11, TESTUTIL-02/03, SCALA-NIGHTLY-01, TESTFMT-01, CI-PAR-01, FIXTURE-02b/03.
- Traceability table (R:309-333) status "Complete*" rows = 12 (the 11 `[x]` plus COMMUNITY2-04); "Partial" = 5 (05, 07, 08, DEDUP-09, DEDUP-10); "Pending" = 8.
- Classification of the 14 `[ ]`: real reason open = 9 (05, 07, 08 by user decision; FIXTURE-02b/03, DEDUP-11, TESTUTIL-02, SCALA-NIGHTLY-01, CI-PAR-01 with an owning phase; TESTUTIL-03 and TESTFMT-01 owned by unstarted phases, counted below); bookkeeping gap = 1 (COMMUNITY2-04); **orphaned in practice = 2 (DEDUP-09, DEDUP-10)**. Precisely: bookkeeping 1, user-decided 3, orphaned 2, open-with-owner 8 (FIXTURE-02b, FIXTURE-03, DEDUP-11, TESTUTIL-02, TESTUTIL-03, SCALA-NIGHTLY-01, TESTFMT-01, CI-PAR-01).

## Requirements table (all 14 `[ ]`)

| Requirement | State | Evidence (file:line) | Owner phase/plan | Recommended action | Needs user |
|---|---|---|---|---|---|
| COMMUNITY2-04 | Bookkeeping gap | R:48 `[ ]` but R:50 text "Complete (measured FULL PASS), Phase 132"; traceability R:312 "Complete (FULL PASS)"; RM:688 lists it under Phase 132 (`[x]` at RM:550) | Phase 132 (closed) | User ticks `[x]` at R:48. No work needed | Y (user ticks) |
| COMMUNITY2-05 | Open by user decision (measured PARTIAL) | R:51 `[ ]`, text "Complete (measured PARTIAL)"; R:313 "Partial"; R:68-69 user decision 2026-11-10; BACKLOG.md:18 | Phase 133 (closed) | None. Stays unticked | N (decided) |
| COMMUNITY2-07 | Open by user decision (measured PARTIAL) | R:55-56; R:315 "Partial"; R:68-69 | Phase 133 (closed) | None. Stays unticked | N (decided) |
| COMMUNITY2-08 | Open by user decision (measured PARTIAL) | R:57-58; R:316 "Partial" (mapped to 132, RM:688); R:68-69 | Phase 132 (closed) | None. Stays unticked | N (decided) |
| DEDUP-09 | **Orphaned** (PARTIAL 0/6) | R:88-98 `[ ]`; RM:843 maps it to 136; RM:848 plan 136-01 withdrawn `[—]`; 6 sites still at HEAD (list below); 142 excludes it (no 142 plan mentions URLClassLoader) | Nominally 136, but 136 has no open plan (01 withdrawn, 02/03 done, RM:859-861) | Add a plan (136-04 or new phase) routing the 6 sites through `urlClassLoaderOf`; the files are clean now (A-phases 136 row). Recipe in `phases/136-*/deferred-items.md` | Y (assign owner) |
| DEDUP-10 | **Orphaned** (PARTIAL) | R:99-112; RM:843; 12 private declarations in 4 testkit files + `MetadataFixtures.kt:21` still at HEAD (list below); 142-RESEARCH.md:56,173,230 mark them "KEEP-OWNED (Phase 136)"; 142-07-PLAN.md:45 "DEDUP-10 sites ... are untouched"; R:134 (DEDUP-11 text) and RM:1066-1067 exclude them from 142 | Nominally 136; no plan owns them | Same follow-up plan as DEDUP-09 (second commit) | Y (same decision) |
| DEDUP-11 | Open, real reason | R:124; trace R:328 "Pending"; RM:1067; 13 PLANs exist, 0 SUMMARY; 142-04 `blocked_until: Phase 140 closed` (A-phases) | Phase 142, plans 01-13 | Wait for 140-10; execute 142. Fix ROADMAP `Plans: TBD` (RM:1077) | N |
| TESTUTIL-02 | Open, real reason | R:135; R:329; RM:1089; 143-01..04 done, 05-25 pending (A-phases) | Phase 143, plans 05-25 (blocked on 140/142 per 143-05) | Continue per A-phases blockers list | N |
| TESTUTIL-03 | Open, real reason (phase not started) | R:150; R:330; RM:1133, `Plans: TBD` RM:1141; no phase dir | Phase 144 (unplanned) | None now; depends on 143 | N |
| SCALA-NIGHTLY-01 | Open, real reason | R:162; R:331; RM:1150; 145-01/02 planned, no SUMMARY; criterion 1 may be a recorded no-op (no Scala 3.9.1 yet, A-phases) | Phase 145, plans 01-02 | Execute after 147-01 gate; decide real bump vs recorded no-op at that time. Fix RM:1159 `Plans: TBD` (2 plans exist) | N |
| TESTFMT-01 | Open, real reason (phase not started, last by user decision) | R:169; R:332; RM:1166, `Plans: TBD` RM:1172 | Phase 146 (unplanned) | None | N |
| CI-PAR-01 | Open, real reason | R:177; R:333; RM:1183, `Plans: 3 plans` RM:1193; 147-01 tasks 1-2 done, gate pending CI | Phase 147, plans 01-03 | Per A-phases (gate from complete split CI run, then 02/03) | Y (branch protection rename, from A) |
| FIXTURE-02b | Open, real reason | R:277; trace R:325 maps ONLY to 139 "Pending"; RM:971 "partial, may close across 139 and 140"; RM:997 140 "closing"; 139 is `[x]` and `139-VERIFICATION.md` status passed, with ~39 classes assigned to 140 | Phase 140 (140-10 closes) | Keep unticked until 140-10. Optionally change traceability to "139, 140" | N |
| FIXTURE-03 | Open, real reason | R:283; R:326 "Pending", Phase 140; RM:997 | Phase 140, plan 10 (final re-grep) | Keep unticked until 140-10 | N |

## Exact remaining DEDUP-09 / DEDUP-10 sites (grep at HEAD 33bd27e7)

DEDUP-09, `git grep -nE 'URLClassLoader\(' -- '*.kt' ':!.planning'`: 6 construction sites, all in `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/`:
- `ClassFileEditorTest.kt:48`, `:112`
- `ModuleFacadeRuntimeBackingTest.kt:60`
- `RuntimeBackingPassTest.kt:561`, `:716`, `:1049` (written `java.net.URLClassLoader(`; `:561` passes parent `null`, the others the platform loader)
Non-targets: `kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt:8` (the factory) and a KDoc mention at `DerivedStdlibSelfConsistencyTest.kt:57`.

DEDUP-10, `git grep -nE 'fun (ClassNode\.)?(classNodeOf|metadataAnnotation|reconstructMetadataAnnotation)\(' -- '*.kt' ':!.planning'` (all under `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/`), 12 private declarations:
- `ContextReceiverTypesMeasurementTest.kt`: classNodeOf `:18`, metadataAnnotation `:22`, reconstructMetadataAnnotation `:31`
- `KotlinxDatetimeConsumerProofTest.kt`: `:28`, `:32`, `:36`
- `MultiFileClassGroundTruthTest.kt`: `:28`, `:34`, `:38`
- `MultiFileFacadeFixtureTest.kt`: `:26`, `:30`, `:34`
Plus `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt:21` (module-local `classNodeOf`, SKIP_CODE; candidate to route through `MetadataReader.classNodeOf`, `MetadataReader.kt:33`). `MetadataFixtures.kt:31` `reconstructMetadataAnnotation()` is a one-line delegate (fine). Canonical public versions: `MetadataReader.kt:33` (classNodeOf), `:59` (`metadataAnnotation`). The `kettle-consumer` classNodeOf copy named in R:99-104 no longer appears (already clean).

Which Phase 142 plan covers them: **none**. Grep of the 142 PLAN files for `URLClassLoader|classNodeOf|metadataAnnotation|DEDUP-09|DEDUP-10` hits only 142-02-PLAN.md:71 (an unrelated `classNamed` helper), 142-07-PLAN.md:45 (states the DEDUP-10 sites are "untouched") and 142-13-PLAN.md:74 (a generic final re-scan). DEDUP-09 is not mentioned at all. 142's CONTEXT-level exclusion rests on "Phase 136 owns them", and 136 has no open plan. Hence these 6 + 12 + 1 sites are owned by no executable plan. If 142-13's final re-scan is run, the `classNodeOf`/`metadataAnnotation` groups will appear as "unexplained duplicate groups" unless they are listed as KEEP-OWNED, which would make 142's criterion 3 (RM:1073-1074, "zero unexplained duplicate groups") hinge on this gap.

## `[x]` requirements resting on A-phases.md gaps

| Requirement | Tick | Gap (per A-phases.md) | Evidence |
|---|---|---|---|
| TESTUTIL-01 | R:113 `[x]`, R:322 Complete | Phase 136 verdict gaps_found: no `136-VERIFICATION.md`, `136-VALIDATION.md` still draft (`nyquist_compliant: false`). The tick itself is substantively justified (assertThrows util verified present, tests RED-first, parity gate in 136-GATE-EVIDENCE.md); caveat: only 1 production consumer; STATE blocker: `wip/main-tree-dirty-2026-11-10` would delete `AssertThrows.kt` if applied | A-phases "136 verdict" item 3 |
| COMMENT-02 | R:187 `[x]`, R:327 Complete, RM:587 `[x]` | Phase 141 verdict gaps_found (minor): no `141-VERIFICATION.md`, no `141-VALIDATION.md` (W009); `KettleConsumerSampleProject.kt` lines 49, 149, 210, 212 still cite `24-03`/`CVALID-01`; 5 evidence-path pointers remain (`ArrowModuleCompileSmokeTest.kt:13`, `DefaultArgumentGroundTruthTest.kt:26`, `RuntimeContractGroundTruthTest.kt:19,68`, `feature-showcase/scala-consumer/Main.scala:6`); ~103 plan-ID comment lines in compiler-plugin tests | A-phases "141 verdict" |

Other `[x]` items were not flagged by A-phases. FIXTURE-01 (137) and FIXTURE-02a (138) have both VERIFICATION and VALIDATION files; FIXTURE-02a/01 were not independently re-verified here.

## Mismatch list

1. R:48 COMMUNITY2-04 `[ ]` vs R:50 "Complete (measured FULL PASS)" vs R:312 "Complete (FULL PASS)" vs RM:550/688 (Phase 132 `[x]`, lists 04). This is the only checkbox-vs-traceability disagreement; it explains why the traceability table has 12 Complete rows against 11 ticks.
2. R:51, R:55-56, R:57-58 (05/07/08): checkbox `[ ]`, but inline text says "Complete (measured PARTIAL)" (wording says Complete, state is Partial). Traceability R:313/315/316 says "Partial", which is consistent with unticked. Cosmetic wording inconsistency, deliberate per user decision; not to be argued.
3. R:60-69 COMMUNITY2-10 is `[x]` and says it covers all of 02..09 yet three of them are unticked; R:343 footer says "all 10 COMMUNITY2 requirements ticked, 05/07/08 measured PARTIAL", which contradicts the actual 7-of-10 ticks and R:68. Footer wording is wrong/stale. The same footer says "after Phase 134 close" while the file has been edited since (Phases 135-147 content).
4. R:309-333 vs RM:843, 971, 997: FIXTURE-02b is mapped to Phase 139 only in traceability (R:325), but RM:971 and RM:997 make Phase 140 co-owner/closer; Phase 139 is `[x]` and verified while its requirement stays Pending (correct, but not visible in the table). Traceability has one phase per requirement and cannot express DEDUP-09/10 or FIXTURE-02b splitting.
5. R:320-321 and RM:843, RM:565: DEDUP-09/10 are mapped to Phase 136 which is "Executed" with no open plan; RM:1066 and 142-RESEARCH.md:56 also say 136 owns them. Ownership loop with no executor (see orphan section).
6. RM:1077 Phase 142 `**Plans**: TBD` while 13 PLAN files exist; RM:1159 Phase 145 `Plans: TBD` while 145-01/02 exist. (RM:1141, 1172 are correct: 144/146 unplanned.)
7. R:134 / RM:1066-1067: DEDUP-11 text and Phase 142 depend on "Phase 136 owns DEDUP-10" although 136 is closed-as-executed.
8. Counts: coverage block R:336-341 gives 25 total / 25 mapped / 0 unmapped, matches stats.json total 25 and the 25 table rows; `stats.json` complete 11 matches the `[x]` count but not the traceability "Complete" count (12). No ROADMAP `**Requirements**:` line disagrees with the traceability phase column except the FIXTURE-02b co-ownership in item 4 and RM:843 listing three IDs for 136 (matching R:320-322).
9. RM:565 Phase 136 checkbox `[ ]` vs `stats.json` status "Executed" vs RM:861 "Executed 2026-11-07": three status vocabularies for one phase (from A-phases).
10. BACKLOG.md:9 says DEDUP-10 "4 z 6 plików", consistent with R:108-111; BACKLOG.md:18 open-requirements list omits CI-PAR-01 (it names 9 IDs; CI-PAR-01 is `[ ]` at R:177).

## Orphaned items

- DEDUP-09 (6 URLClassLoader sites) and DEDUP-10 (12 testkit declarations + `MetadataFixtures.kt:21`): no phase has an open plan. 136-01 was withdrawn and never replaced; Phase 142 explicitly leaves them out. No other requirement is orphaned: all others have an owning phase (TESTUTIL-03 -> 144, TESTFMT-01 -> 146 are unplanned but mapped).

## Needs user

1. Assign an owner for DEDUP-09/10 (reopen 136 with a 136-04 plan, or add a plan to 142, or a new small phase). Until then 142-13's final scan can not reach zero unexplained groups without a recorded KEEP-OWNED exception.
2. Tick COMMUNITY2-04 (R:48).
3. Decide whether to correct the R:343 footer and the "Complete (measured PARTIAL)" wording on 05/07/08 (wording only, ticks unchanged).
4. Inherited from A-phases: COMMENT-02 tick with residue vs reopen; branch-protection names for CI-PAR-01.
