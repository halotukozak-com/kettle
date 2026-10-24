# Phase 103 gate evidence

Pre-phase base: `d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5` (103-01-SUMMARY.md's recorded `BASE_SHA`, HEAD before
103-01's first commit). FIX_SHA: `4ed4395a`. This gate's own HEAD: `59429fad`.

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate. `ls ~/.kettle/consumer-cache` immediately
after returned "No such file or directory" -- every module run below, and every
`ConsumerFixtureFactoryTest`/`KotlinxHtmlRealLibraryConsumerProofTest` run cited, is a genuinely fresh,
cache-free derivation.

Scala matrix: `grep -n "kettleScalaLtsVersion=\|kettleScalaLatestVersion=" gradle.properties` ->
`kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No
`-PscalaTestVersion` override was run anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- the RED-first regression fixture demonstrates the skip before the fix and resolves after it

103-01's own RED evidence (quoted from `103-01-SUMMARY.md`, measured against unmodified production code,
`kettle-tasty-emitter/build/test-results/test/TEST-dev.kettle.emitter.RuntimeBackingSpecTest.xml`):

```
<testcase name="a $default forwarder erases a bounded generic receiver to its bound, not Object()">
  <failure message="org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;> but was: <(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;>" .../>
<testcase name="a $default forwarder erases a bounded type parameter on a dropped parameter and the return to its bound()">
  <failure message="org.opentest4j.AssertionFailedError: expected: <(Lkettle/sample/Point;Ljava/lang/String;ILjava/lang/Object;)Lkettle/sample/Point;> but was: <(Ljava/lang/Object;Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/Object;>" .../>
```

Fresh GREEN re-confirmation this session, clean detached worktree at HEAD (`59429fad`), console log (`grep -n
"bounded generic receiver\|bounded type parameter on a dropped\|unbounded generic receiver"` on this
session's own `:kettle-tasty-emitter:test --rerun --continue` run):

```
RuntimeBackingSpecTest > a $default forwarder erases a bounded type parameter on a dropped parameter and the return to its bound() PASSED
RuntimeBackingSpecTest > a $default forwarder erases a bounded generic receiver to its bound, not Object() PASSED
RuntimeBackingSpecTest > a $default forwarder keeps an unbounded generic receiver erased to Object() PASSED
```

The fresh emitter-module run (see Module runs below) is 751/751 passed, 0 failed, 0 errored, 0 skipped --
`RuntimeBackingSpecTest`'s whole class, including all three fixtures above, is part of that count.

### SC2 -- a fresh, cache-cleared derivation of the real jar shows `skipped=0` for all six named functions

Fresh, cache-cleared `./gradlew :kettle-testkit:test --rerun --continue` this session,
`TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml` (`tests="2" skipped="0"
failures="0" errors="0"`, timestamp `2026-10-24T11:46:...Z`): both whole-jar gate methods pass. Per-name
`$default(`-occurrence sweep run directly against this fresh XML for the six named functions plus the seven
previously-measured siblings, all 13 showing zero:

| name | fresh $default-skip occurrences |
| --- | --- |
| html | 0 |
| body | 0 |
| div | 0 |
| p | 0 |
| htmlObject | 0 |
| htmlVar | 0 |
| colGroup | 0 |
| hGroup | 0 |
| map | 0 |
| optGroup | 0 |
| rp | 0 |
| samp | 0 |
| sup | 0 |

All 13 names are individually asserted, not merely covered by the suite-wide sweep: the test source
(`KotlinxHtmlRealLibraryConsumerProofTest.kt:135-159`) runs a per-name `assertTrue(d.skipped.none {
declarationNameOf(it) == term })` for every one of them (`noSkip` list), plus a `noUnsupported` check for
all but `html` (which keeps its own, separately tracked `FIDELITY-01` collision). No extra name is left to
only the general sweep assertion -- the "Scope Decision -- unasserted extra names" section this plan's own
template reserves is correctly omitted below.

`html`'s own `FIDELITY-01` default-argument-overload-collision count is re-confirmed unchanged: the test's
own `assertEquals(2, htmlDefaultCollisions.size)` (`KotlinxHtmlRealLibraryConsumerProofTest.kt:268`) passed
in this fresh run.

### SC3 -- a real Scala 3 caller omits a defaulted trailing parameter, compiles under `-Werror`, executes on a real JVM

Single Scala leg today: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in `gradle.properties`
(quoted above) -- the one leg that exists is the one exercised below, and it passes.

Fresh, cache-cleared `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun
--continue` this session, `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml` (`tests="92"
skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T11:46:12.111Z`): the
`kotlinx-html-generic-receiver-omitted-trailing-block` fixture (103-02's own new consumer fixture) carries
no `<failure` entry in this fresh run -- its own `expected.check` (`true|true`, the real measured value for
`createHTML(true, false).div("note")` and `createHTML(true, false).p()` against the real, unmodified
`kotlinx-html-jvm:0.12.0` jar, compiled under `-Werror`, per `103-02-SUMMARY.md`) is confirmed matching in
this fresh run (a mismatch would surface as a `<failure>` naming the actual text; none did). The fixture's
own `skipped` list in this fresh run's own system-out is the 7 unrelated `unaryPlus()V` operator entries
(`DefaultUnsafe`/`HEAD`/`HTML`/`SCRIPT`/`STYLE`/`Tag`/`Unsafe`), zero `$default(` skips.

### SC4 -- a fresh run of the existing default-forwarder-dependent suites shows zero new regressions

All 7 touched modules are fully green in this session's fresh run (see Module runs below) -- 2515 tests, 0
failures, 0 errors, 1 pre-existing standing skip (`ContextReuseCanaryTest`'s own wall-clock micro-benchmark
skip, the same one every `95`-through-`102`-`GATE-EVIDENCE.md` already recorded, unrelated to this phase).
kotlinx-html (`KotlinxHtmlRealLibraryConsumerProofTest`, `ConsumerFixtureFactoryTest`'s kotlinx-html
fixtures), kotlinx-datetime (`KotlinxDatetimeConsumerProofTest`, part of the fresh `*ProofTest*` sweep below,
0 `$default(` skips before or after), Arrow (`ArrowModuleCompileSmokeTest` -- fresh `BUILD SUCCESSFUL`, the
ratchet baseline's own ``emittedTastyCount: 33`` committed value matches the measured count exactly, no
regression, no baseline edit needed this time) and http4k (covered by `kettle-consumer`'s 44/44 fresh green
run, part of the 7-module table) are all named explicitly with their fresh counts in the Module runs table
below.

## Cross-library behavior-change check

The fix threads one shared `typeParamBounds` map through `buildDefaultForwarder`'s five `JvmDescriptors`
calls -- a shared emitter function, not a kotlinx-html-specific one -- so this check sweeps the fresh,
cache-cleared `*ProofTest*` suite (base and HEAD) and the `*Arrow*`-tagged suite (base and HEAD) for every
printed `$default(` skip line, not only kotlinx-html's own.

**Commands run:** base worktree (`d71ac0f1`, disposable detached worktree, removed after):
`./gradlew :kettle-testkit:test --tests "*ProofTest*" --rerun --continue` (`BUILD SUCCESSFUL in 3m 23s`, 116
tests, 0 failures) and `./gradlew :kettle-compiler-plugin:test --tests "*Arrow*" --rerun --continue` (`BUILD
SUCCESSFUL in 1m 57s`, 35 tests, 0 failures). HEAD: the same signal is read directly from this gate's own
fresh, full `:kettle-testkit:test` (358 tests) and `:kettle-compiler-plugin:test` (661 tests) runs in the
Module runs table below -- a superset of the targeted base selection, since the full suite includes every
`*ProofTest*`/`*Arrow*` class plus everything else.

**Extraction:** `grep -rhoE 'kettle: expected [^<]*\$default\([^<]*?; skipped' <module>/build/test-results/test/TEST-*.xml | sort -u`
on both trees, then a per-suite distinct-line count.

| Suite (module) | Base distinct `$default(` skips | HEAD distinct `$default(` skips | Removed | Added |
| --- | --- | --- | --- | --- |
| `KotlinxHtmlRealLibraryConsumerProofTest` (kettle-testkit) | 117 | 0 | 117 | 0 |
| `ExposedCoreRealLibraryConsumerProofTest` (kettle-testkit) | 6 | 1 | 5 | 0 |
| `KoinCoreRealLibraryConsumerProofTest` (kettle-testkit) | 1 | 0 | 1 | 0 |
| `KotlinLoggingRealLibraryConsumerProofTest` (kettle-testkit) | 2 | 0 | 2 | 0 |
| `KotlinxDatetimeConsumerProofTest` (kettle-testkit) | 0 | 0 | 0 | 0 |
| `ValueClassMemberBridgeAcceptanceTest` (kettle-compiler-plugin, unrelated to the `*Arrow*` selection) | 1 | 1 | 0 | 0 |
| Every `*Arrow*`-tagged test (`ArrowModuleCompileSmokeTest`, `ArrowConsumerProofTest`, etc.) | 0 | 0 | 0 | 0 |
| **Total** | **127** | **2** | **125** | **0** |

**Every diff line, removed (125, all explained as the same mechanism generalizing beyond kotlinx-html):**

- 117 kotlinx-html entries (`kotlinx/html/Gen_consumer_tagsKt.<name>$default(...)`, plus `CompatibilityKt.legEnd$default`/`object_$default`/`var_$default`
  and `stream/StreamKt.appendHTML$default`) -- every generic-`TagConsumer`-receiver trailing-default
  tag-builder function in the real jar, not only the 13 previously individually measured names (102/103-02
  measured `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` plus 7 siblings; this sweep shows the base's own
  skip was never limited to those 13 -- it was every one of the ~98 tag-builder functions sharing the same
  bounded-receiver shape). Expected, the fix's own direct target.
- `org/jetbrains/exposed/v1/core/TableKt.crossJoin$default`/`fullJoin$default`/`innerJoin$default`/`leftJoin$default`/`rightJoin$default`
  -- 5 exposed-core bridges sharing the identical method-level bounded-type-parameter shape (a generic
  receiver/parameter bounded by `Table`), now resolve. An unplanned but correct, measured bonus reach of the
  shared emitter fix -- not asserted by any exposed-core test before this session (no test previously named
  this skip as a tripwire), confirmed removed, not previously pinned.
- `org/koin/core/component/KoinScopeComponentKt.createScope$default` -- 1 koin-core bridge, identical shape,
  now resolves. Same disclosure: unplanned, correct, measured, not previously pinned.
- `io/github/oshai/kotlinlogging/internal/KLoggerHiddenExtensionsKt.catchingWithCompilerData$default`/`throwingWithCompilerData$default`
  -- 2 kotlin-logging bridges, identical shape, now resolve. Same disclosure.

**Unchanged (2, confirmed NOT silently masked, listed because they still print `$default(` on both trees):**

- `org/jetbrains/exposed/v1/core/AbstractQuery.withDistinct$default(Lorg/jetbrains/exposed/v1/core/AbstractQuery;ZILjava/lang/Object;)Ljava/lang/Object;`
  -- present byte-for-byte on base and HEAD. Root-caused this session via `javap -p -s` on the real
  `exposed-core-1.6.0.jar`: `AbstractQuery<T extends AbstractQuery<T>>` is a CLASS-level self-bounded
  (F-bounded) type parameter, and `withDistinct(boolean): T` is a non-generic member method whose return
  type is that CLASS's own type parameter, not the method's own. The real compiled descriptor returns
  `Lorg/jetbrains/exposed/v1/core/AbstractQuery;`; Kettle's derived descriptor still returns
  `Ljava/lang/Object;`. 103-01's fix only threads `def.typeParams` (a DEF's own type parameters) through
  `buildDefaultForwarder` -- it does not reach a bound carried by the ENCLOSING CLASS's own type parameter.
  A genuinely different shape from this phase's own scope (HTMLDSL-03 and `103-01-SUMMARY.md`'s RED fixtures
  are both method-level bounds), confirmed measured, disclosed, NOT fixed here -- a candidate residual for a
  future phase.
- `kotlin/time/Duration.toString-impl$default(...)` -- present byte-for-byte on base and HEAD (reproduced
  directly this session: `./gradlew :kettle-compiler-plugin:test --tests
  "*ValueClassMemberBridgeAcceptanceTest*" --rerun` on the base worktree reproduces the identical skip line
  verbatim). A pre-existing, already-tolerated `kotlin.time.Duration` value-class residual (that test's own
  name, "none of them is refused or skipped", still PASSES, since this specific skip is an accepted part of
  its own baseline) -- unrelated to any generic-receiver bound, untouched by this fix.

**Added:** none, in any of the 7 modules' fresh system-out, anywhere.

**Verdict:** zero undisclosed cross-library behavior changes. Every removed skip line is a correctly
explained, positive consequence of the shared `typeParamBounds` fix generalizing to three libraries this
phase's own success criteria never named (exposed-core, koin-core, kotlin-logging), all sharing kotlinx-html's
exact method-level bounded-receiver/parameter shape. The two unchanged entries are confirmed pre-existing,
structurally different residuals (a class-level F-bound, and an unrelated value-class ABI residual), not
silently masked regressions.

## Scope Decision -- curried call shape and html overload collision

Unchanged, still present, byte-for-byte: `git diff --stat d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5..HEAD --
kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-block-overload-gap
kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-nested-body-toplevel-collision` is empty.
`kotlinx-html-generic-receiver-omitted-default-gap`'s own `description=` line was the only change made
(103-02, byte-identical `.scala`/`expected.check`/`expect=compile-error` otherwise). All three tripwires
(`kotlinx-html-block-overload-gap`, `kotlinx-html-generic-receiver-omitted-default-gap`,
`kotlinx-html-nested-body-toplevel-collision`) stay red on their own unchanged compile-error fragments,
confirmed in this session's fresh `ConsumerFixtureFactoryTest` run (92/92 tests PASSED -- each tripwire's own
JUnit test passes BECAUSE it asserts the still-present expected compile-error text, not because the
underlying gap is gone). Owned by Phase 106 (`html` block overload / curried-call-shape, HTMLDSL-04).

## Scope Decision -- kotlincHost for default-bridge host descriptors

Not passed at any of `buildDefaultForwarder`'s five call sites (per 103-01). No `Nothing`-typed parameter
appears in any kotlinx-html tag builder, so this divergence stays genuinely unmeasured for this fix;
unmeasured elsewhere in this gate too. Deferred, per the plan's own scope guard.

## Scope Decision -- other descriptor builders

Per 103-01's own duplicate-copy probe (`RuntimeBackingSpec.kt`): `buildOperatorAlias`,
`buildValueClassMemberBridge` (the method overload), `buildDirectBoxBridge`, and
`buildCtorDefaultForwarder` all share the same `typeParamBounds`-omission shape `buildDefaultForwarder` had
before this fix. None of them were touched -- confirmed by `git diff --stat
d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5..HEAD -- kettle-tasty-emitter/src/main` showing only
`buildDefaultForwarder`'s own file changed, with the diff limited to the lines 103-01 already quoted (8
insertions, 3 deletions). Candidate residuals for a future phase, not this one.

## Module runs

(Counts summed directly from each module's own fresh `build/test-results/test/*.xml`, this session, one
`--rerun` invocation per module.)

| Module | Tests | Failures | Errors | Skipped | BUILD line | Latest XML timestamp |
| --- | --- | --- | --- | --- | --- | --- |
| kettle-model | 145 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` | 2026-10-24T11:28:03.699Z |
| kettle-metadata-frontend | 141 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` | 2026-10-24T11:28:13.779Z |
| kettle-mapper | 415 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` | 2026-10-24T11:28:23.168Z |
| kettle-tasty-emitter | 751 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 2m 37s` (clean detached worktree at HEAD -- see below) | 2026-10-24T11:31:44.545Z |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 15s` | 2026-10-24T11:28:43.632Z |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 13m 58s` | 2026-10-24T11:42:56.269Z |
| kettle-testkit | 358 | 0 | 0 | 1 | `BUILD SUCCESSFUL in 4m 50s` | 2026-10-24T11:47:52.141Z |
| **Total** | **2515** | **0** | **0** | **1** | **7/7 SUCCESSFUL** | |

`kettle-tasty-emitter` could not be run directly in the main working tree: a pre-existing, unrelated,
uncommitted edit to `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (named in
this plan's own prompt as out-of-scope formatting noise, confirmed still present in `git status --short`
throughout this session) breaks `:kettle-tasty-emitter:compileTestKotlin`. Per the standing dirty-tree-
isolation discipline, the run was repeated in a clean detached worktree at this gate's own HEAD (`59429fad`,
`git worktree add --detach <scratchpad>/p103-head HEAD`); the worktree was removed and confirmed gone
(`git worktree list` shows neither `p103-head` nor `p103-base`) immediately after. The main tree's dirty
file was never touched, staged, or committed. The 1 skip in `kettle-testkit` is `ContextReuseCanaryTest`'s
own standing wall-clock micro-benchmark skip, confirmed by its own XML (`tests="4" skipped="1" failures="0"
errors="0"`) -- the same one every `95`-through-`102`-`GATE-EVIDENCE.md` already recorded, unrelated to this
phase.

`git diff --stat d71ac0f18f80f04fc9bf8b6d68de273f5744b1e5..HEAD -- '*/src/main/*'` lists only
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (8 insertions, 3
deletions) -- confirmed, no other production file changed anywhere in this phase's diff.

## Failure attribution

No failure of any kind occurred in any of the 7 modules in this gate's own fresh run. `ArrowModuleCompileSmokeTest
> arrow coverage does not regress()` -- the one failure 102-GATE-EVIDENCE.md disclosed and left open for a
"later pass to update deliberately" -- is GREEN in this session's fresh run: `ARROW-COVERAGE-BASELINE.md`'s
own committed `emittedTastyCount: 33` already matches the measured post-102 count exactly (confirmed by
reading the file directly this session), so no baseline edit is needed or made by this plan.

## PHASE103-GATE: PASS

All four of this phase's ROADMAP Success Criteria are re-confirmed with fresh evidence above: SC1 (103-01's
own RED quote, naming `Ljava/lang/Object;` where a real bound belongs, plus a fresh GREEN re-confirmation of
all three `RuntimeBackingSpecTest` fixtures including the unbounded control), SC2 (a fresh, cache-cleared
real-jar derivation shows `skipped=0` for all 13 individually asserted names, `html`'s own `FIDELITY-01`
collision count unchanged at 2), SC3 (the real Scala 3 consumer fixture compiles under `-Werror` and
executes on a real JVM against the real, unmodified `kotlinx-html-jvm:0.12.0` jar, confirmed green in this
session's own fresh run), SC4 (all 7 touched modules are fully green, zero new regressions, kotlinx-html/
kotlinx-datetime/Arrow/http4k all named with fresh counts). The cross-library `$default` sweep found the
fix's own reach is broader than any prior phase measured -- 125 skip lines removed across kotlinx-html (117,
the full tag-builder surface, not only the 13 previously-named functions), exposed-core (5), koin-core (1)
and kotlin-logging (2), all the same correctly-explained consequence of one shared erasure fix -- with zero
undisclosed additions anywhere, and exactly two confirmed pre-existing, structurally-different, unrelated
residuals left unchanged (exposed-core's class-level F-bound on `AbstractQuery`, and `kotlin.time.Duration`'s
own value-class `toString-impl` residual). Three Scope Decisions are recorded above, each a named, measured,
deliberate boundary.

PHASE103-GATE: PASS (disclosed: local module runs, not hosted CI; `kettle-tasty-emitter` run from a clean
detached worktree due to pre-existing, unrelated, uncommitted dirty-tree noise; the cross-library sweep
surfaced three new unplanned-but-correct fix-reach disclosures (exposed-core/koin-core/kotlin-logging) and
one new unplanned-but-pre-existing residual disclosure (exposed-core's `AbstractQuery` class-level F-bound),
none of which are regressions)
