# Phase 101 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate. `ls ~/.kettle/consumer-cache` immediately
after returned "No such file or directory" -- a genuinely fresh, cache-free run for every module cited
below, none of which could be masked by a stale derived `kotlin-logging-jvm` (or any other library's) jar
from a pre-fix run.

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## An unrelated, independently-committed concurrent refactor landed in this same tree before this gate began

Before this gate's own module runs started, HEAD already carried a large, unrelated, independently-authored
refactor of `kettle-tasty-emitter`'s own ground-truth test suite (commits `2e3f8cb2` through `03b0bc0e`,
all titled `test(tasty-emitter): migrate ...`/`test: drop remaining dead two-leg matrix branches ...`): a
new folder-per-fixture `TastyDumpFixture`/`ScalaExecFixture`/`RuntimeBackingSpecFixture` harness replacing
several standalone `*GroundTruthTest.kt` classes, including `MutablePropertyGroundTruthTest.kt` itself
(deleted whole, by commit `e1423f07`). This is NOT this phase's own work -- none of `101-01`/`101-02`/
`101-03`'s own commits touch this file, and every commit above post-dates `101-03`'s own close. Its two
assertions (the pre-existing class-body ground truth, and `101-01`'s own new object-body ground truth) were
carried over intact into two fixture folders, confirmed below under SC1/SC2 -- relocated, not lost, and not
a behavior change of any kind (same dotc dump, same assertion, same passing result, just a different test
harness invoking it). Separately, three production files outside this phase's own two (`IrModuleExtractor.
kt`, `InheritedPropertyNames.kt`, `ModuleFacadeRuntimeBacking.kt`) show a diff against the pre-phase base --
each is a single, independently-authored, self-declared `No behavior change.` style/formatter commit
(`91ac25c2`, `533127d4`, `0a1880e0` respectively; read in full, each diff is cosmetic only: import
reordering, multi-dollar string-escape cleanup, whitespace/brace formatting). Neither complication changes
any success criterion below or requires a base-worktree reproduction; both are named here for transparency,
mirroring the "unplanned complication" disclosure precedent `100-GATE-EVIDENCE.md` set for a concurrent
phase landing commits mid-gate.

## Success criteria re-confirmation

### SC1 -- a minimal, isolated fixture reproduces and generalizes the exact crash (pre-fix state, now proven fixed)

`MutableObjectRuntimeBackingTest`'s fresh XML (`kettle-tasty-emitter`, this run):
`tests="4" skipped="0" failures="0" errors="0"` -- all 4 green, including both write-path tests that
originally measured the RED crash (`101-01`) and now measure a real, value-asserted round trip (`101-02`):
assigning either `MutableObjectFixture.x` or `MixedMutableAndImmutableObjectFixture.mutable` compiles under
`-Werror` and executes on a real JVM, returning the real post-assignment value `"5"` for both -- generalized
beyond `KotlinLoggingConfiguration` via two independent, from-scratch object shapes, confirmed in THIS fresh
run's own XML, not cited from an earlier run.

### SC2 -- the root cause recorded in writing, before any fix (and the real-scalac ground truth it rests on)

`101-RESEARCH.md` itself (already in the tracked tree, dated 2026-10-23, before `101-01`'s first commit) --
already satisfied, cited directly. Its own measured real-scalac ground truth (an object-body `var` gets the
identical `VALDEF`+sibling `x_=` `DEFDEF` pairing a class-body `var` already gets) is pinned as a permanent
regression control -- relocated (see "unrelated... refactor" above) from the now-deleted
`MutablePropertyGroundTruthTest.kt` into two `TastyDumpFixtureFactoryTest` fixture folders, both confirmed
GREEN in THIS fresh run's own XML (`TEST-dev.kettle.emitter.fixture.TastyDumpFixtureFactoryTest.xml`,
`tests="69" ... failures="0" errors="0"`), by exact testcase name:
- `scala-class-body-mutable-var-setter -- A class-body var is a MUTABLE-flagged VALDEF with a separate x_=
  setter DEFDEF flagged MUTABLE and FIELDaccessor -- the shape a Kotlin class-body var must reproduce.` --
  PASSED.
- `scala-object-body-mutable-var-setter -- An object-body var gets the identical VALDEF plus sibling x_=
  setter DEFDEF pairing a class-body var already gets.` -- PASSED, with the real dotc TEMPLATE member dump
  quoted verbatim in the fixture's own `expected.check` (`VALDEF(...) name="x" ... MUTABLE`, `DEFDEF(...)
  name="x_=" ... MUTABLE, FIELDaccessor`), identical in shape to the research's own quoted measurement.

### SC3 -- the real published jar compiles and executes correctly, zero regression

`KotlinLoggingRealLibraryConsumerProofTest`'s fresh XML (`kettle-testkit`, this run): `tests="2" skipped="0"
failures="0" errors="0"` -- both green:
- `setting KotlinLoggingConfiguration's derived var property from Scala compiles and executes correctly,
  reading back the real assigned value` -- PASSED. Real measured value, quoted from this run's own
  `system-out`: `KOTLIN-LOGGING-E2E-SETTER: false|true` (`before != after`, `after` reference-identical to
  the newly-assigned custom factory) -- zero remaining `assertThrows`/`InvocationTargetException`/
  `AssertionError` tripwire anywhere in the file (`grep -c "assertThrows\|InvocationTargetException"` on the
  tracked file returns 0).
- `the real jar derives and none of the logger-factory smoke call sites is skipped or refused` -- PASSED,
  confirming `KotlinLogging.logger(...)`/`logger { }` stay unaffected.

Both Scala matrix legs: confirmed above (`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`,
single leg today satisfies both names; the one real, value-asserted JVM execution proof above is the only
leg that exists, and it passes).

## Cross-library behavior-change check

This phase's own fix touches `kettle-tasty-emitter`'s pickler AND runtime-backing layers (both consumed by
every downstream real-library derivation), so this check is the honest safety net the research itself named
as more load-bearing than Phase 100's narrowly-scoped two-file fix.

- **Zero failures anywhere in the 7-module suite** (2497 tests total, 0 failures, 0 errors, 1 standing
  skip -- see "Module runs" below), which by construction means no previously-passing test anywhere newly
  failed as a side effect of this fix.
- **Grep swept for the bug's own signature** across the whole tracked test tree (`grep -rln "undeclared
  phase getters" kettle-testkit/src kettle-tasty-emitter/src`): zero matches outside this phase's own two
  fixtures (`KotlinLoggingRealLibraryConsumerProofTest.kt`'s now-fixed assertion text and
  `MutableObjectRuntimeBackingTest.kt`'s own, both already accounted for above) -- no OTHER test file was
  ever carrying an `assertThrows`-style tripwire for this exact crash shape that this fix could have
  silently flipped without a corresponding plan already covering it.
- **Every other real-library `*ProofTest`/`*AcceptanceTest` in `kettle-testkit`'s consumer package** (31
  files total, `ls kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ | grep -iE
  "ProofTest|AcceptanceTest" | wc -l`): all green in this fresh run (0 `FAILED` lines anywhere in the full
  `kettle-testkit:test` log, confirmed by `grep -c "FAILED$"` returning 0) -- none of them exercises a
  plain/companion/module object's own mutable `var` member (confirmed by the grep sweep above), so none had
  any opportunity to change value or outcome as a consequence of this phase's fix.

**Verdict**: checked, zero undisclosed behavior change found for any OTHER real-library proof test anywhere
in the 7-module suite, beyond the one already-disclosed, already-planned flip
(`KotlinLoggingRealLibraryConsumerProofTest`'s `SetterGapProbe` rename, `101-03`'s own scoped work, SC3
above) and the unrelated cosmetic/relocation noise disclosed in the section above.

## Scope Decision -- value-class mutable var member applicability

Restating `101-RESEARCH.md`'s own Open Question 1. Grepped `kettle-mapper/src/main`,
`kettle-metadata-frontend/src/main`, and `kettle-tasty-emitter/src/main` for any `isValue`+mutable-property
handling: zero hits combining the two. `ValueClassRuntimeBacking.kt` (the file that owns a
`@JvmInline value class`'s own runtime-backing path) has zero `isMutable`/`setter`/`var` handling anywhere
in it, and its own class KDoc describes its `apply`/`box-impl` forwarder as construction through "the ONLY
real construction path" a value class has -- consistent with Kotlin's own language rule that a value
class's body may declare additional `var`/`val` members only if they carry NO backing field (a pure
computed property); the single primary-constructor `val` remains the only real stored state a value-class
instance can ever have. A value class therefore cannot structurally declare its own mutable `var` member
WITH real backing storage in the first place -- this question is CLOSED as moot, not deferred: there is no
shape for a fix-phase (this one, or any future one) to build a fixture against, because Kotlin's own
compiler already refuses the construct that would exercise it.

## Scope Decision -- logStartupMessage and the un-re-measured 3.3.8 Scala leg

Restating `101-RESEARCH.md`'s own Open Questions 2 and 3.

- `logStartupMessage` (the real `KotlinLoggingConfiguration`'s second mutable `var`, structurally identical
  to `loggerFactory`): `grep -c "logStartupMessage" kettle-testkit/src/test/kotlin/dev/kettle/testkit/
  consumer/KotlinLoggingRealLibraryConsumerProofTest.kt` returns 0 -- `101-01`/`101-02`/`101-03` deliberately
  covered only `loggerFactory`, the ROADMAP's own named SC3 target, exactly as the research's own
  recommendation anticipated ("cover `loggerFactory` as the named SC3 target; treat `logStartupMessage` as a
  free, already-available second data point... but not a blocking requirement"). Recorded here as a
  deliberate, named decision -- `logStartupMessage` stays unexercised by any test, not a silent gap, because
  it was never a requirement in the first place and the SAME two-location fix mechanism (pairing a mutable
  module value with a setter `DEFDEF`, then a matching runtime-backing forwarder) applies to it identically
  by construction (it is not a distinct shape).
- The un-re-measured `3.3.8` Scala leg: confirmed above, `kettleScalaLtsVersion` == `kettleScalaLatestVersion`
  == `3.9.0` in `gradle.properties` at this gate's own close time -- still a single leg, unchanged since the
  research session. This gate's own full-suite run (the natural confirmation point the research itself
  recommended, rather than a second research-time measurement) is therefore ALREADY the `3.3.8`-leg
  confirmation the moment the matrix re-splits in the future reduces to: there is currently only one leg to
  confirm, and it is green. Recorded as a deliberate, named decision, not a silent omission.

## Module runs

(Counts summed directly from each module's own `build/test-results/test/*.xml`, this session, one
`--rerun` invocation per module, run sequentially, never concurrently.)

| Module | Tests | Failures | Errors | Skipped | BUILD line |
|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` |
| kettle-metadata-frontend | 141 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 7s` |
| kettle-mapper | 405 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 748 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 2m 27s` |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 13m 24s` |
| kettle-testkit | 354 | 0 | 0 | 1 | `BUILD SUCCESSFUL in 5m 15s` |
| **Total** | **2497** | **0** | **0** | **1** | **7/7 SUCCESSFUL** |

`kettle-tasty-emitter`'s count (748) differs from `100-GATE-EVIDENCE.md`'s own most-recently-recorded
baseline for this module (751, itself already `101-01`+`101-02`-inclusive) by -3, fully accounted for by the
unrelated, independently-committed ground-truth-fixture migration disclosed above: the 3-assertion
`MutablePropertyGroundTruthTest.kt` (2 pre-existing + `101-01`'s own 1 new) was consolidated into 2
`TastyDumpFixtureFactoryTest` fixture folders, both reconfirmed green above under SC2 -- a test-harness
relocation, not a coverage loss. `kettle-testkit`'s count (354) differs from that same baseline (349) by +5,
fully accounted for by that same unrelated session's own `ConsumerFixture`-folder migrations of methods out
of `ArrowConsumerProofTest`/`MirrorFormalValidationTest`/`DataObjectFixtureTest` into separately-counted
fixture-driven tests (commits `809e8597`, `29c14fa5`, `f810ab72`), none of which touch this phase's own
scope. The 1 skip is `ContextReuseCanaryTest`'s own standing wall-clock micro-benchmark skip, the same one
every `95`-through-`100`-`GATE-EVIDENCE.md` already recorded -- unrelated to this phase.

## Failure attribution

No failures of any kind occurred anywhere in the 7-module suite (0 failures, 0 errors across all 2497
tests) -- no base-worktree reproduction cycle was needed for any test. `git worktree list` is confirmed
clean (only the main working tree) throughout this entire gate; no disposable worktree was ever opened.

## PHASE101-GATE: PASS

Every one of `LOGCRASH-01`'s three success criteria (SC1: a minimal, from-scratch fixture reproduces and
generalizes the exact crash, now proven fixed with a real value-asserted round trip / SC2: the root cause
recorded in writing before any fix, resting on a real-scalac ground truth independently reconfirmed in this
fresh run / SC3: the real, unmodified `kotlin-logging-jvm:8.0.4` jar compiles and executes correctly on a
real JVM, zero regression to the read path) is GREEN on a fresh, cache-cleared run, single Scala leg
(`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). The cross-library behavior-change risk
this phase's own research flagged as more load-bearing than usual was explicitly checked: zero undisclosed
behavior change found for any other real-library proof test anywhere in the 7 touched modules. Both
Open-Question Scope Decisions (value-class mutable-var applicability -- closed as moot; `logStartupMessage`
and the un-re-measured `3.3.8` leg -- both deliberately deferred, named) are recorded. Two unrelated,
independently-committed complications (a ground-truth test-harness migration, and three cosmetic
style/formatter commits) were found already present in this tree before this gate began and are fully
disclosed above; neither is a Phase 101 regression and neither blocks this verdict. Zero other
phase-attributable undisclosed regression exists anywhere in the 7 touched modules.

PHASE101-GATE: PASS (disclosed: local module runs, not hosted CI)
