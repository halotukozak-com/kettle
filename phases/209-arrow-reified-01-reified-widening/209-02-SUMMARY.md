---
phase: 209-arrow-reified-01-reified-widening
plan: 02
status: complete (PR open, CI being watched)
---
# 209-02 SUMMARY: plugin-source reified gate

PR: https://github.com/halotukozak-com/kettle/pull/270 (branch `feat/reified-source-lane-gate`, head 5b5c6a9b0 (after two CI fixes: per-line compiler seam for call arguments, suppress removed from fixtures), worktree `.claude/worktrees/reified-02`). Commits: 5b4e95fd3 red fixtures, d6175ab53 implementation + docs. SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p209-02 (logs red1-4, green-*, arrow-before/after, guard-off, ktlint).

## Deviations from the plan text (measurement wins)
- Plan said "lambdas only"; measurement 209-01 showed 5 of 6 are also blocked by IMPLICIT_CAST and Map by a CAST to `Map<K,R>`. Implemented: IMPLICIT_CAST to the reified parameter and explicit CAST to a type that only mentions it in a type argument leave no marker (arrow-core bytes carry only kind 3 markers) so neither sets found nor unclassifiable. Only lambdas bound to inline, non-noinline, non-crossinline parameters are host code.
- Plan scan pins in `ReifiedMarkerScanTest` (plugin ir): that file does not exist in the plugin module (only a bytecode-side one in metadata-frontend), so the pins are fixtures: positives (plugin + -jar twin) and a control folder for non-inline callee / noinline / crossinline / object expression, plus a switch guard folder. Pin 6 (`it is List<T>`) is not expressible (kotlinc rejects it), not written.
- Safety net (Task 3a): Q1 said a scan/rewriter disagreement ends in NoSuchMethodError. Per the user's instruction the gate stays exact: a `when` with >= 3 branches inside an inlined lambda is unclassifiable (possible tableswitch/lookupswitch). Guard fixture `reified-inline-lambda-control-switch` passes with the guard and, with the guard disabled (measured, reverted), the variant is accepted with no warning (log SCRATCH/guard-off.log), i.e. the guard is what holds it. Conservative by design (3-branch `is` chains also refused).
- Parity: not a full TASTY/javap-parity run. Done: class hashes of the whole vendored arrow-core plugin output before vs after (SCRATCH/before, after): only `Either$package(.tasty/.class/$)`, `Map$package(...)`, `ErrorHandlers$package(...)` differ (the facades of the six functions); 6 warning lines removed, none added. Jar mode unchanged by construction (only the plugin scan changed). Fixture twin map `Map<K, Any?>` used instead of `Map<K, *>` (see open finding).

## Results
- Red: 2 plugin positives failed (located `[reified type parameter]` refusal then Scala "not a member"); 2 -jar twins and the 2 controls passed (parity control).
- Green: `*PluginDeriveFixtureFactoryTest*` filter `reified` (15 incl. existing reified-* and unsup151-65-multifile-reified) + `ReifiedTypeParameterAcceptanceTest` pass on 3.3.9, 3.9.0, 3.10.1. Arrow source acceptance tests (ArrowSourceFixtureTest, Either/Option acceptance, module compile smoke) pass.
- Source-lane `reified` refusals: 9 -> 3 (remaining: `Companion.catchOrThrow`, `ErrorHandlers.catch` x2 = reifiedCallee). Counted from plugin warnings, not via the full census script.
- ktlintCheck passes. Identifier greps empty.

## Not proven
- The six vendored-Arrow plugin variants were not called from Scala (fixtures with the same shapes were). `ReifiedClassTagSmokeTest`/`ArrowConsumerProofTest` (jar lane) not re-run (no jar-side change).
- Gradle/sbt/Mill lanes, full census script, javap parity script.
- Pre-existing, found: derived-jar signature for `Map<K, *>` receiver is `java.util.Map[K]` (one type argument), uncallable from Scala; worth a separate look. Rewriter/scan disagreement NoSuchMethodError (Q1) still exists in bodies the IR cannot see into.

## CI (PR 270, head 5b5c6a9b0, last poll)
Pass: build, detekt, lint, showcase, test-gradle-plugin, test-plugin, plugin on Kotlin 1.9 and 2.0, CodeRabbit. Pending at hand-back: plugin on Kotlin 2.1, 2.2, 2.3, 2.4. Two earlier failures were mine and fixed: (1) first push used the unified parameters API unavailable on old Kotlin lines (now `IrCall.argumentsByParameter()` in both compat seams; all main lines compiled locally); (2) a `@Suppress` without a justification comment in the fixtures (removed).
