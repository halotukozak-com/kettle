# Phase 139 close notes (proposed text for the orchestrator; no tracker file was edited)

## Proposed ROADMAP.md plan list lines

- [x] 139-01: runner capabilities (compile-success, args, classpath, file, count, blank-output keys) and the BEFORE baseline: 683 cases = 537 PASS / 146 FAIL; 18 new PluginDeriveEmitChecksTest cases PASS
- [x] 139-02: 30 tests of 5 classes (DefaultArgument family, ConstructorDefaultGroundTruth, NamedArgument, AppliedParent) -> 34 fixtures; 6 E018 originals recovered; 0 waivers
- [x] 139-03: 28 tests of 8 classes (Copy, CompanionFactory x2, CallableReference, ExpectActual, ActualTypeAlias, DottedFacade, AbstractMember) -> 34 fixtures; 16 E018 recovered + 3 in place; 1 waiver
- [x] 139-04: 31 tests of 7 classes (DataClass x3, Enum x3, Mirror) -> 36 folders / 35 parity cases; 10 E018 recovered + 2 in place; 1 residue compile site kept (DataClassRuntimeRoundTrip determinism test); 0 waivers
- [x] 139-05: 29 tests of 7 sealed-hierarchy classes -> 36 fixtures; 3 E018 recovered; 5 waivers (blank)
- [x] 139-06: 32 tests of 8 generics classes -> 37 fixtures; 6 E018 recovered; dual-outcome originals pinned stricter; 0 waivers
- [x] 139-07: 34 tests of 10 function/nested/visibility classes -> 36 fixtures; 12 E018 recovered; 1 waiver
- [x] 139-08: phase-wide gate from CI run 42809423453 (sha 4bd8fafb): parity unexplained=0, 92 FAIL->PASS (5 in migrated classes, 87 from non-139 commit 1ffadfa5), `ScalaOracle.compile(` 266 -> 186 (266 - 81 migrated + 1 runner site), zero drift

## Proposed STATE.md status paragraph

Phase 139 plans 01-08 are complete: 45 classes migrated to plugin-derive fixtures (212 factory cases, 18 emit-check cases), compile sites 266 -> 186 outside `.planning`, production code untouched. Gate evidence is taken from GitHub CI run 42809423453 (head 4bd8fafb, `Build and test` green, local runs forbidden): case-level parity against `139-BEFORE-plugin.cases` reports removed=181 added=230 fail_to_pass=92 unexplained=0; AFTER is 732 PASS / 0 FAIL / 0 SKIP (BEFORE 537 / 146 / 0). BEFORE came from JUnit XML and AFTER from the Gradle HTML report; no non-migrated test name was lost or renamed (502 of 683 BEFORE keys match verbatim, the other 181 are manifest rows). 87 of the 92 FAIL->PASS come from non-139 commit 1ffadfa5 (embedded-Scala line breaks restored), not from the migration. Next: Phase 140 (remaining a-verdict sites, about 60 by research arithmetic: extensions/operators, properties and value classes, arrow/interop/derived-jar, suspend, two tasty-emitter classes, ValueClassMemberBridge L194; the six C4 tasty-emitter files re-verdicted to b are Phase 140's concern; then the FIXTURE-03 re-grep and the exception list, which must include the DataClassRuntimeRoundTrip residue site).

## Status

FIXTURE-02b stays Pending. Outstanding a-verdict sites for Phase 140: about 60 (141 research a-verdict sites minus 81 migrated; derived arithmetic, not a per-file re-grep). FIXTURE-03 is untouched.

## For the user

`AbstractMemberDefaultArgumentAcceptanceTest.kt` had an IDE-modified copy in the main tree when plan 03 landed (plan 03 landed the HEAD version from its worktree and left the IDE copy untouched). At the start of this closing task the main tree was clean, so that IDE copy is already gone or committed; nothing further was found, but re-check if the file appears modified again.
