# Phase 150 Plan 37: infix repo matchers Summary

Base: 98bf80f3. Pure syntax change: 15 repo matchers became `infix`, 140 dotted call sites became infix calls. No test method,
annotation or assertion semantics changed.

## Matchers made infix (15)

shouldHaveSucceeded, shouldBeUpToDate, shouldHaveFailedAt (gradle-plugin BuildResultMatchers); shouldHaveAllAccessBits,
shouldHaveNoAccessBits, shouldHaveNoEntryContaining, shouldHaveValueFor, shouldHaveEntryEndingWith,
shouldHaveSingleEntryContaining (compiler-plugin testFixtures); shouldContainTastyUuid (consumer-support);
shouldNotReferenceOwner, shouldContainPath, shouldContainClassEntry, shouldBeFreeOfKettleMarkers, shouldCarryTastyAttribute(entryName)
(testkit testFixtures). The zero-argument `shouldCarryTastyAttribute()` overload in consumer-support stays a plain `fun`.

## Skipped matchers (not infix-capable)

- vararg: shouldHaveEntryContainingAll, shouldHaveDiagnosticContaining, shouldHaveNoDiagnosticContaining (2 + 2 + 3 = 7 dotted
  call sites remain, all with a single vararg element).
- two or more parameters: shouldHaveTaskOutcome, shouldNotLeakToolEntry, shouldHaveMethod/Field and their Not variants,
  shouldHaveSignature, shouldBeDefaultForward, shouldReferenceMember, shouldCarryTastyUuid, shouldContainTag and others.
- zero parameters: all `shouldCompile`, `shouldBeAbstract`-style matchers.

## Results

Finder (`dotted-infix.py`) lines: 220 before; 158 after fixing the finder to skip declaration lines (62 declaration lines were false positives); 15 after the rewrite = 8 Kotest-as-input source-string lines
(Community2AllEightCollisionTest 209/210, KotestAssertionsCoreRealLibraryConsumerProofTest 143/144/187/230,
KotestOkioSqldelightKotlinxIoCollisionTest 120/121) + the 7 vararg call sites above. The line numbers moved against the planning
text; the fixture contents are unchanged.

Also: `KettleDoctorCrossToolTest` `allRuns.forEach(::assertHeaders)` and `forEach(::assertRowsMatchPattern)` now use `forAll`.
Four sites were converted by hand (receiver after a comment, `emptyList<MemberRef>()` receiver, a trailing-comma multi-line call).

## Verification

- `compileTestKotlin` and `compileTestFixturesKotlin` for kettle-consumer-support, kettle-consumer, kettle-compiler-plugin,
  kettle-testkit, kettle-gradle-plugin, run with `--offline` and the force36 init script in a detached worktree: BUILD SUCCESSFUL,
  0 `e:` lines; warning multiset (path and position normalised) identical to HEAD except one environment warning
  (ExperimentalCompilerApi opt-in) that the cached run did not re-emit.
- Per-testcase parity (test-counts compare, rc 0): kettle-consumer-support TastyAttributeMatchersTest 7/7 and kettle-consumer
  MultiReleaseJarSupportTest 6/6, identical before and after.
- Heavy modules (testkit, compiler-plugin, gradle-plugin): compiled only, tests not run (CI does that).

## Deviations

None. Unverified: runtime of the heavy-module tests (compile-only, as the change is syntactic).
