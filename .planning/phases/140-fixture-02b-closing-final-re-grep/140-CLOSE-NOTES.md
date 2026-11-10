# Phase 140 close notes (plan 140-10)

## Outcome: RED, nothing ticked

REQUIREMENTS.md and ROADMAP.md are unchanged. FIXTURE-02b and FIXTURE-03 stay open.

What failed:
1. GATE-EVIDENCE verdict FAIL: the plan's parity command reports unexplained=5 on plugin (CI run 42853684303, sha 9b216249). Four are the derive-only Kotlin tests 140-06 kept (new case names in KReflectRich/KReflectType; 140-06 used `--allow-added-class` for them), one is a removal by foreign commit d3324097 (IrModuleExtractorTest "skipped parameter kind still forces isOutOfScope", deleted together with the API). With the 140-06 flag, unexplained=1.
2. fixture03_check exits 1: after adding the five SUMMARY-named residue rows, two (NothingErasureAcceptanceTest, ArrowShapeGroundTruthTest) lack a manifest row with stays-residue or a `KEPT-IN-KOTLIN:` note.

Everything else is green: all CI jobs success, plugin 746/0/0 and emitter 748/0/0, FAIL->PASS 0, emitter diff fully explained, manifest_check --final OK for 140-01..08, live sites 139 all inside the exception list.

Fastest route to green (not done here, plan-scoped files): add a `KEPT-IN-KOTLIN:` note to the two manifest rows (140-06 Nothing metadata-path row, 140-09 ArrowShape nested-class row), and either add manifest rows for the four kept KReflect derive-only cases or accept the `--allow-added-class` precedent plus a waiver for the d3324097 removal; then rerun Tasks 1-3 of 140-10.

## Proposed STATE.md paragraph

Phase 140 plans 01-09 complete; plan 10 closing gate run against CI 42853684303 (sha 9b216249, all jobs green): plugin 732 -> 746 PASS (removed 146, added 160, FAIL->PASS 0), emitter 746 -> 748 PASS. Gate recorded VERDICT FAIL on 5 bookkeeping lines (4 kept KReflect derive-only cases, 1 foreign removal d3324097) and FIXTURE-03 checker red on 2 missing manifest notes; FIXTURE-02b/03 not ticked. Next: fix the manifest notes, rerun the closing tasks, then tick.

## Follow-ups

- Kotlin-line ledger drift (report only): 38 of 111 entries in kt19..kt22 reference classes/methods that no longer exist (migrated ContextParameterAcceptanceTest, SuspendAbiConstructionAcceptanceTest, ArrowEmittedClasspathSmokeTest, ExpectActualDefaultAcceptanceTest; SuspendExtensionRuntimeRoundTripTest SC2 methods and ResultValueClassRuntimeRoundTripTest "Result receivers execute" renamed/migrated). Full list in 140-GATE-EVIDENCE.md. Heuristic matching; confirm before pruning.
- Runner-key gaps left as residue: consumer-output bytecode assertions (6 residue files), emitted-file layout (ArrowShape).
- Main tree foreign dirty files (untouched): KettleTastyPipeline.kt, NonEmptyString.kt, QualifiedName.kt. 140-02 notes stale untracked old test files in the main tree.
