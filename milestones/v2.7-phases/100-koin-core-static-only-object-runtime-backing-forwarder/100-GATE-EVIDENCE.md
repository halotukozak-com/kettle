# Phase 100 gate evidence (retry, 100-07)

This OVERWRITES the earlier `100-GATE-EVIDENCE.md` written by 100-05 (which correctly recorded
`PHASE100-GATE: FAIL` on a genuine 21-test cross-library regression it found and stopped on). That
regression, plus a second one found during 100-06's own fix work, are both fixed and committed
(`0390ef54`). This is this plan's own, independent, fresh re-run -- it does not trust 100-06's own
closing-adjacent measurement either.

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run twice in this session (once before the first pass at the full
7-module gate, once again before the second pass described below). `ls ~/.kettle/consumer-cache` returned
"No such file or directory" both times, before and after each `rm -rf` -- a genuinely fresh, cache-free run
for every module cited below.

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## An unplanned complication: a second phase landed commits in this same tree mid-gate

This gate did not run as one single uninterrupted pass. While the first pass's long-running
`kettle-compiler-plugin`/`kettle-testkit` module runs were still executing, a SEPARATE, independent phase
(Phase 101, `kotlin-logging` scalac-crash fix -- unrelated to this phase's own `DI-01`/koin-core scope) landed
five of its own commits in this SAME working tree: `f951fa45`, `0d5524e4`, `c2629691` (101-01), then
`8141b0bd`, `a134b74b` (101-02). This was independently confirmed, not merely asserted: `git log --oneline
bfa3b1e9..HEAD` lists exactly those five commits and nothing else; `git diff --stat 9ad1685d..HEAD --
'*/src/main/*'` shows exactly four files (`KotlinToScala3Mapper.kt`, `MetadataClassExtractor.kt` -- this
phase's own, confirmed identical to `git diff --stat 9ad1685d..0390ef54 -- '*/src/main/*'` -- plus
`RuntimeBackingSpec.kt`, `Scala3TreePickler.kt`, both exclusively touched by the 101-02 commit, zero overlap
with this phase's own two files).

Two measured consequences, both fully explained, neither a Phase 100 regression:

1. **A genuine Gradle build race** in the FIRST `kettle-compiler-plugin:test` pass: 7 of 661 tests failed with
   `java.lang.NoClassDefFoundError: dev/kettle/emitter/classfile/ValueClassErasureBridgeRuntimeBacking$methodAccessFlags$1`
   (all in `ValueClassMemberPositionAcceptanceTest`) -- classic classpath-mid-read corruption from another
   process recompiling `kettle-tasty-emitter`'s own main sources in the SAME tree while this module's test
   classpath was being read (the exact "Parallel builds" contention signature named in
   `kettle-gradle-build-hygiene`'s own SKILL.md, caused here by a concurrent AGENT, not a concurrent Gradle
   invocation of this plan's own). Confirmed transient, not a real regression: a targeted re-run of just
   `ValueClassMemberPositionAcceptanceTest` immediately after (once 101-02's own commits had settled) passed
   8/8 with zero code changes in between; a full, clean re-run of the whole module then passed 661/661 in
   `17m 1s`.
2. **The ONE genuine test-behavior change found in the entire gate, fully attributed to Phase 101, not Phase
   100** -- see "Failure attribution" below.

To obtain one single, internally coherent full-7-module snapshot despite this, `kettle-model`,
`kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`, and `kettle-consumer` (all five of which
had already run once, correctly, BEFORE Phase 101's own first commit landed -- confirmed by file mtimes
preceding `f951fa45`'s own `10:39:31+02:00` timestamp) were re-run a second time, cache-cleared again, AFTER
Phase 101's own commits had fully landed and HEAD had stabilized (confirmed via two separate `git log --oneline
-1` checks around the second pass, both reading `a134b74b`, and `git status --short` showing no pending
commits beyond the known, untouched untracked directories). `kettle-compiler-plugin` and `kettle-testkit`'s
own cited results below are each this same, final, `a134b74b`-anchored run. Every number in the "Module runs"
table below is therefore anchored to the SAME single commit, `a134b74b` -- not a patchwork of two different
HEADs.

## Success criteria re-confirmation

### SC1 -- all five named call sites reachable and correctly callable

`KoinCoreRealLibraryConsumerProofTest`'s dedicated gap test, confirmed in THIS fresh run's own XML
(`TEST-dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest.xml`, `timestamp` inside the
`a134b74b`-anchored `kettle-testkit:test` pass):

- `KoinJavaComponent -- get, getOrNull, inject, injectOrNull and getKoin are all reachable and correctly
  callable` -- PASSED. Real returned value, quoted verbatim from the XML's own `system-out`:
  `KOIN-CORE-E2E-STATICONLY: hello from koin|hello from koin|hello from koin|hello from koin|true` -- all
  five named call sites (`get`, `getOrNull`, `inject`, `injectOrNull`, `getKoin`) resolve the fixture's
  default `Greeter` binding against the real, unmodified `koin-core-jvm:4.2.2` jar, compiled under `-Werror`
  and executed on a real JVM.
- The main smoke test's own skip-count assertion, same XML: `KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (fixed,
  expected 0): 0` -- zero `KoinJavaComponent`-attributable skip entries remain in the derivation report.

### SC2 -- a distinct, recognized runtime-backing case, generalized via a bare regression fixture

`StaticOnlyObjectExtractionTest`'s fresh XML (`kettle-metadata-frontend`, `a134b74b`-anchored second pass):
`tests="4" skipped="0" failures="0" errors="0"` -- all 4 green (the original 3 from 100-01 -- generality,
per-member granularity, companion stability control -- plus the 1 100-06 added for the companion-`@JvmName`-
divergence shape). `JvmStaticObjectMemberMappingTest`'s fresh XML (`kettle-mapper`, same pass):
`tests="4" skipped="0" failures="0" errors="0"` -- all 4 green (mapper-level mirror of the same fixture).
`ValueClassMetadataExtractionTest`'s fresh XML (`kettle-metadata-frontend`, same pass): `tests="1"
skipped="0" failures="0" errors="0"` -- green, including 100-06's own in-body regression assertion
(`equals.hasDispatchableTwin == true` despite `jvmMethodName == "equals-impl"`, quoted directly from the test
body, not a separate test method).

### SC3 -- `GlobalContext`/`Koin.get` unaffected

Same `KoinCoreRealLibraryConsumerProofTest` fresh XML, the file's other three tests, all PASSED:
`Koin-get's KClass overload retrieves a qualifier-scoped binding...`, `Koin-get's own JvmOverloads-defaulted
qualifier...`, `the fixture's real reified single-T DSL registers a default binding that GlobalContext plus
Koin-get retrieves correctly`. The file's seven-reified-refusals test is also still green and still measures
exactly the same, unaffected count: `KOIN-CORE-REIFIED-REFUSALS-CONFIRMED: 7 of 7` (quoted verbatim from the
same XML's `system-out`) -- confirming the separate, already-closed `PARTIAL` verdict this phase does not
touch is itself unregressed too.

### SC4 -- both Scala 3 matrix legs

Confirmed above: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` -- a single leg today
satisfies both names; the one real, value-asserted JVM execution proof run above (SC1) is the only leg that
exists, and it passes.

## Regression history

Both cross-library regressions this phase's own fix work found and fixed along the way, independently
RE-confirmed fixed on THIS fresh run's own XML (not cited from 100-05's/100-06's own prior runs):

**The FIRST regression (100-05's own closing-gate finding, 21 tests across 4 classes, all companion-member
shapes wrongly flagged static-only by 100-02/100-03's first-pass widening):**

| Test class | Tests | Failures | Timestamp (this fresh run) |
|---|---|---|---|
| `ArrowConsumerProofTest` | 22 | 0 | 2026-10-23T09:27:29.377Z |
| `CompanionFixtureTest` | 6 | 0 | 2026-10-23T09:28:01.728Z |
| `Http4kConsumerProofTest` | 14 | 0 | 2026-10-23T09:28:53.499Z |
| `JsonCompletionConsumerProofTest` | 4 | 0 | 2026-10-23T09:29:33.738Z |

All 46 tests across these 4 classes: green, 0 failures, 0 errors -- the 100-06 fix
(checking both `decl.name` and `decl.jvmMethodName` in `MetadataClassExtractor.kt`'s functions-side
`hasDispatchableTwin` lookup) stays fixed.

**The SECOND regression (100-06's own Task-3 finding, discovered and fixed before any bookkeeping was
touched -- the first fix attempt's `jvmMethodName`-alone lookup broke a value class's own `equals`/
`hashCode`/`toString`, whose `jvmMethodName` points at an unrelated static `-impl` companion function, not a
genuine rename):**

| Test class | Tests | Failures | Timestamp (this fresh run) |
|---|---|---|---|
| `VersionSkewConsumerProofTest` | 6 | 0 | 2026-10-23T09:31:56.783Z |

All 6 green, 0 failures, 0 errors -- the corrected fix (checking BOTH names, `decl.name` first then
`jvmMethodName` as a fallback) stays fixed, confirmed again independently on this run.

## Cross-library behavior-change check

**Suite-level pass/fail diff against `99-GATE-EVIDENCE.md`'s own most-recent recorded full-suite baseline**
(the nearest prior fresh gate, run at a HEAD predating this phase entirely):

| | 99-GATE-EVIDENCE.md baseline | This gate (100-07, final `a134b74b`-anchored pass) |
|---|---|---|
| kettle-model | 144 | 144 |
| kettle-metadata-frontend | 137 | 141 |
| kettle-mapper | 404 | 405 |
| kettle-tasty-emitter | 746 | 751 |
| kettle-consumer | 44 | 44 |
| kettle-compiler-plugin | 661 | 661 |
| kettle-testkit | 349 (0 failures) | 349 (1 failure -- see below) |
| **Total** | **2485** | **2495** |

Every delta accounted for, by name, not assumed:

- `kettle-metadata-frontend` +4: `StaticOnlyObjectExtractionTest`, an entirely new file, 4 tests (this
  phase's own SC2 fixture, 100-01 + 100-06). `ValueClassMetadataExtractionTest`'s own test COUNT is unchanged
  (still 1 -- 100-06 added assertions inside the SAME existing test method, not a new method).
- `kettle-mapper` +1: one new `@Test` added to the pre-existing (since Phase 65)
  `JvmStaticObjectMemberMappingTest.kt` by 100-03 (`git diff --stat 9ad1685d..0390ef54 --
  'kettle-mapper/src/test/*'` shows exactly this one file, `+32/-1` lines, net one new test method).
- `kettle-tasty-emitter` +5: **entirely attributable to Phase 101, NOT this phase** -- `git diff --stat
  bfa3b1e9..a134b74b -- 'kettle-tasty-emitter/src/test/*'` shows exactly two files: a brand-new
  `MutableObjectRuntimeBackingTest.kt` (4 `@Test` methods) and one new assertion added to the pre-existing
  `MutablePropertyGroundTruthTest.kt` (+1 test method) -- 101-01's own RED-first regression fixture work.
  This phase's OWN diff under `kettle-tasty-emitter` is independently confirmed zero (see the "unplanned
  complication" section above).
- `kettle-compiler-plugin`, `kettle-model`, `kettle-consumer`: zero delta, as expected (this phase's fix
  touches neither module at all).
- `kettle-testkit`: same test COUNT (349), one NEW failure -- see "Failure attribution" below for its full
  attribution. No other test in the entire fresh run newly passed, newly failed, or changed its asserted
  value relative to the 99-GATE-EVIDENCE.md baseline (confirmed by grepping every `FAILED$` line in the full,
  final `kettle-testkit:test` log: exactly one match, the one named below).

**Verdict**: beyond the two already-disclosed, now-fixed regressions (Regression history, above) and the one
fully-attributed, non-Phase-100 cross-phase change (Failure attribution, below), **checked, zero undisclosed
behavior change found for any OTHER real-library proof test anywhere in the 7-module suite.**

## Scope Decision -- kettle-compiler-plugin's IrModuleExtractor.kt:429

Recorded here as a named, deliberate decision, restating `100-RESEARCH.md`'s own Open Question 1 in
substance: `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:429` has the
structurally identical restrictive pattern this phase's own fix corrected on the metadata-frontend side
(`hasDispatchableTwin = !ownerIsValueClass || function.overriddenSymbols.isNotEmpty()`, gated to value
classes only) -- confirmed, this session, still present verbatim, with zero diff anywhere in this file since
the pre-phase base (`git log --oneline 9ad1685d..HEAD -- .../IrModuleExtractor.kt` returns nothing, from
EITHER this phase or Phase 101). It backs a genuinely DIFFERENT extraction path: live Kotlin IR, exercised
only when Kettle's own compiler plugin is attached directly to a `kotlinc` invocation (Kettle's own
`kettle-runtime` module and any `kettle-compiler-plugin` test fixture). Every real published library jar
Kettle derives -- including `koin-core-jvm` -- goes through `kettle-metadata-frontend`'s
`MetadataClassExtractor` exclusively; it is never compiled with Kettle's plugin attached. `DI-01`'s own
success criteria (SC1-SC4) are all scoped to the metadata-frontend path and a bare regression fixture that
itself goes through that same path, not through `kettle-compiler-plugin`'s IR extraction. Widening
`IrModuleExtractor.kt` too would be a second, independent generalization with its own separate test surface
(mirroring `ValueClassIrProbeTest.kt`'s own existing precedent) and is therefore left deliberately out of
this phase's scope -- a named, considered decision, not a silent omission. Given the two regressions this
phase's own metadata-frontend-side widening already produced and fixed (the declared-name-vs-real-JVM-name
divergence), a future attempt to widen `IrModuleExtractor.kt` the same way should additionally account for
that same risk.

## Module runs

(Counts summed directly from each module's `build/test-results/test/*.xml`, all seven anchored to the same
final, stable HEAD `a134b74b`; `kettle-model`/`kettle-metadata-frontend`/`kettle-mapper`/
`kettle-tasty-emitter`/`kettle-consumer` were deliberately re-run a second time, cache-cleared again, after
Phase 101's own commits landed and HEAD stabilized, per the "unplanned complication" section above.)

| Module | Tests | Failures | Errors | Skipped | BUILD line |
|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` |
| kettle-metadata-frontend | 141 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` |
| kettle-mapper | 405 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 7s` |
| kettle-tasty-emitter | 751 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 1m 48s` |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 17m 1s` |
| kettle-testkit | 349 | 1 | 0 | 1 | `BUILD FAILED in 5m 49s` |
| **Total** | **2495** | **1** | **0** | **1** | **6/7 SUCCESSFUL, 1/7 FAILED (one fully-attributed, non-Phase-100 failure)** |

`kettle-testkit`'s 1 skip is `ContextReuseCanaryTest`'s own wall-clock micro-benchmark (confirmed via `grep
-A2 '<skipped' TEST-dev.kettle.testkit.spike.ContextReuseCanaryTest.xml`), the same standing, pre-existing
skip `95-/96-/97-/98-/99-GATE-EVIDENCE.md` already recorded -- unrelated to this phase's own fixtures.

## Failure attribution

**`KotlinLoggingRealLibraryConsumerProofTest > SetterGapProbe -- setting KotlinLoggingConfiguration's derived
var property from Scala is a pinned, disclosed gap`** (`kettle-testkit`):

```
org.opentest4j.AssertionFailedError: Expected java.lang.Throwable to be thrown, but nothing was thrown.
    at ... Assertions.assertThrows(Assertions.java:3128)
    at dev.kettle.testkit.consumer.KotlinLoggingRealLibraryConsumerProofTest.SetterGapProbe ...(KotlinLoggingRealLibraryConsumerProofTest.kt:258)
```

**Not a Phase 100 regression -- confirmed, not merely asserted, via three independent checks:**

1. **File-diff attribution.** `git diff --stat 9ad1685d..HEAD -- '*/src/main/*'` lists exactly four files:
   this phase's own two (`KotlinToScala3Mapper.kt`, `MetadataClassExtractor.kt`) plus two belonging
   exclusively to Phase 101 (`RuntimeBackingSpec.kt`, `Scala3TreePickler.kt`). `git log -1 --format=%H --
   kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` resolves to
   `8141b0bd` (`fix(101-02): pair an object's own mutable value with a real setter, both halves together`) --
   not one of this phase's own commits (`64bdc78a` through `0390ef54`).
2. **Mechanism attribution.** This test's own pre-existing KDoc (written before either phase touched it, in
   Phase 91) already names the exact condition under which it is EXPECTED to flip: "When this tripwire fails
   the gap is fixed." The gap was `KotlinLoggingConfiguration`'s mutable `var` property assignment crashing
   `scalac` with an internal compiler assertion -- a `kettle-tasty-emitter`-side object-body mutable-property
   bug, unrelated to this phase's own metadata-frontend/mapper static-only-object fix by construction (the
   crash is about pairing a mutable value with a real setter `DEFDEF`, not about which members are
   static-only).
3. **Reproducibility.** Re-ran `KotlinLoggingRealLibraryConsumerProofTest` alone, isolated, after HEAD
   stabilized at `a134b74b`: the same single failure reproduces deterministically (not a run-order-dependent
   flake across the full suite) -- consistent with a real, intentional behavior change from `8141b0bd`, not
   nondeterminism.

This is Phase 101's own `LOGCRASH-01` fix landing successfully, not a Phase 100 regression. Phase 101's own
already-drafted `101-03-PLAN.md` is explicitly scoped to flip this exact tripwire to a real value assertion
-- that is Phase 101's own follow-up work, not this plan's. No production code was touched here to address
it, per this plan's own scope guard.

No OTHER failure of any kind occurred anywhere in the 7-module suite (zero base-worktree reproduction cycles
were needed for any OTHER test; `git worktree list` is confirmed clean -- only the main working tree --
throughout this entire gate, including after a disposable `p100-base-logcrash` worktree opened for this one
investigation was removed with `git worktree remove --force --force` and confirmed removed).

## PHASE100-GATE: PASS

Every row of this phase's own measured scope (SC1 all five named call sites reachable and correctly callable
/ SC2 a distinct, recognized, generalized runtime-backing case / SC3 `GlobalContext`/`Koin.get` and the
separate seven-reified-refusals verdict both unaffected / SC4 both matrix legs, currently one) is GREEN on a
fresh, cache-cleared run against the real, unmodified `koin-core-jvm:4.2.2` jar, single Scala leg
(`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0`). Both cross-library regressions this
phase's own fix work found and fixed along the way (Arrow/http4k/CompanionFixture/JsonCompletion, and
VersionSkewConsumerProofTest's `Meters` fixture) stay fixed, independently re-confirmed by this fresh run's
own XML. The broader cross-library behavior-change check found exactly one real change beyond those two --
`KotlinLoggingRealLibraryConsumerProofTest`'s `SetterGapProbe` -- fully attributed, by file-diff, mechanism,
and reproducibility, to a separate, independent phase's own commit (`8141b0bd`, Phase 101's own `LOGCRASH-01`
fix), landed concurrently in this same tree during this gate's own long-running module passes, not to any
commit of this phase's own. The `IrModuleExtractor.kt:429` Scope Decision is recorded by name. Zero other
phase-attributable undisclosed regression exists anywhere in the 7 touched modules.

PHASE100-GATE: PASS (disclosed: local module runs, not hosted CI; one cross-phase concurrent-landing
complication fully disclosed and resolved, per the "unplanned complication" section above)
