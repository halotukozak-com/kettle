---
phase: 103-generic-receiver-default-bridge-erasure-fix
plan: 02
subsystem: testkit
tags: [consumer-fixture, real-library-proof, kotlinx-html, default-forwarder, erasure]

requires: ["103-01"]
provides:
  - "Measured proof, on the real unmodified kotlinx-html-jvm:0.12.0 jar, that the 103-01 erasure fix removes every $default skip for html/body/div/p/htmlObject/htmlVar (plus 7 unmeasured siblings, all also clean)"
  - "A real Scala 3 consumer fixture (kotlinx-html-generic-receiver-omitted-trailing-block) exercising the omitted-default call shape end to end on a real JVM"
affects: ["103-03"]

tech-stack:
  added: []
  patterns:
    - "declarationNameOf-scoped negative assertions over a measured no-skip name list, plus a repo-wide kotlinx/html \$default( sweep, replace a stale 'reproduce the gap' pin once the fix lands"

key-files:
  created:
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/setup.properties
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/GenericOmittedTrailingBlockProbe.scala
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/expected.check
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt
    - kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-default-gap/setup.properties

key-decisions:
  - "Both halves of the new probe (div(\"note\") omitting only the trailing block, and p() omitting both defaults) compiled under -Werror and executed correctly -- measured true|true, no need to drop either half or invent an unmeasured third shape."
  - "The sweep assertion (d.skipped.none { kotlinx/html AND \\$default( } ) was added: step 1 measured zero remaining \$default skips under kotlinx/html/ after the fix -- the only 7 residual skips are an unrelated unaryPlus operator gap (DefaultUnsafe/HEAD/HTML/SCRIPT/STYLE/Tag/Unsafe)."

requirements-completed: []

duration: ~23min
completed: 2026-10-24
---

# Phase 103 Plan 02: Generic-receiver $default erasure fix (real-jar proof) Summary

**The 103-01 fix, measured against the real unmodified `kotlinx-html-jvm:0.12.0` jar: zero `$default` skips remain for any of the six named functions (plus 7 unmeasured siblings, all also clean), and a real Scala 3 caller omitting a generic-receiver tag builder's trailing defaults (`div("note")`, `p()`) compiles under `-Werror` and runs on a real JVM returning `true|true`.**

## Performance

- **Duration:** ~23 min
- **Started:** 2026-10-24T13:00Z (first cache-cleared measurement run)
- **Completed:** 2026-10-24T13:23Z
- **Tasks:** 2 completed
- **Files modified:** 2 modified, 3 created

## Accomplishments

- Measured the fresh, cache-cleared post-fix report on the real jar: 7 total `d.skipped` entries, all an unrelated `unaryPlus()V` operator gap (`DefaultUnsafe`/`HEAD`/`HTML`/`SCRIPT`/`STYLE`/`Tag`/`Unsafe`) -- zero `$default` skips remain anywhere under `kotlinx/html/`.
- Flipped `KotlinxHtmlRealLibraryConsumerProofTest`'s whole-jar gate from a "skip present" pin (`gapped`) into a "no skip" assertion (`noSkip`) covering all 13 measured names, plus a repo-wide `kotlinx/html/.*\$default(` sweep assertion, plus 6 new positive `hasMethod` assertions on the measured omitted-default descriptors of `body`/`div`/`p` (so the negative assertions cannot pass vacuously).
- Added the real Scala 3 consumer fixture `kotlinx-html-generic-receiver-omitted-trailing-block`: `createHTML(true, false).div("note")` (omits only the trailing `block`) and `createHTML(true, false).p()` (omits both defaults), measured `true|true` on a real JVM.
- Corrected the `kotlinx-html-generic-receiver-omitted-default-gap` tripwire's own `description=` line only (byte-identical `.scala`, `expected.check`, `expect=`) to state the gap precisely: a lone trailing lambda, with the leading defaulted `classes` omitted, resolves against the one-argument classes-only overload instead of the intended full-arity one.
- Proved both the gate and the new fixture end to end RED with the 103-01 fix reverted (`git checkout 4ed4395a~1 -- RuntimeBackingSpec.kt`), then restored and reconfirmed GREEN.

## Task Commits

1. **Task 1: Flip the whole-jar gate from "skip present" to "no skip"** - `b8bc770d` (test)
2. **Task 2: Real Scala 3 consumer fixture + end-to-end RED check** - `ed8b5309` (test)

## Step 1 measurements (fresh, cache-cleared, post-fix)

Full `d.skipped` (7 entries total, all unrelated to this fix):

```
kettle: expected kotlinx/html/DefaultUnsafe.unaryPlus()V, but that host declares no such member (the real operator method genuinely does not exist); skipped
kettle: expected kotlinx/html/HEAD.unaryPlus()V, ...; skipped
kettle: expected kotlinx/html/HTML.unaryPlus()V, ...; skipped
kettle: expected kotlinx/html/SCRIPT.unaryPlus()V, ...; skipped
kettle: expected kotlinx/html/STYLE.unaryPlus()V, ...; skipped
kettle: expected kotlinx/html/Tag.unaryPlus()V, ...; skipped
kettle: expected kotlinx/html/Unsafe.unaryPlus()V, ...; skipped
```

Per-name skip/mapperUnsupported counts, all 13 names:

| name | skip count | mapperUnsupported count |
| --- | --- | --- |
| html | 0 | 2 (both tagged `tracked as FIDELITY-01`, unchanged) |
| body | 0 | 0 |
| div | 0 | 0 |
| p | 0 | 0 |
| htmlObject | 0 | 0 |
| htmlVar | 0 | 0 |
| colGroup | 0 | 0 |
| hGroup | 0 | 0 |
| map | 0 | 0 |
| optGroup | 0 | 0 |
| rp | 0 | 0 |
| samp | 0 | 0 |
| sup | 0 | 0 |

Sweep assertion added: YES -- step 1(c) measured zero remaining `$default(` skips under `kotlinx/html/` (confirmed by the full 7-entry list above containing none), so `d.skipped.none { "kotlinx/html/" in it && "$default(" in it }` was added to the gate.

Measured omitted-default descriptors (`javap`-equivalent via `ClassFileFacts`, from a temporary, reverted probe println):

```
body(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;
body(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;
div(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;
div(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;
p(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;
p(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;
```

These exactly matched the plan's predicted shape; the temporary println was reverted before the real edit (`git diff` on the test file was empty before step 2).

## GREEN evidence (Task 1, after the gate rewrite)

Fresh cache-cleared `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 12s`. `TEST-dev.kettle.testkit.consumer.KotlinxHtmlRealLibraryConsumerProofTest.xml`: `tests="2" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T11:07:45.349Z`.

## Which `p` call shape compiled (Task 2, step 1)

Both predicted shapes compiled on the first attempt: `createHTML(true, false).div("note")` (one-arg, omits only the trailing `block`) and `createHTML(true, false).p()` (omits both defaults). No third shape was needed.

## PLACEHOLDER-run actual text (Task 2, step 2)

```
java.lang.IllegalStateException: actual output did not match expected.check.
expected: PLACEHOLDER
actual:   true|true
```

`expected.check` was set to the measured `true|true` verbatim.

## GREEN evidence (Task 2, after the new fixture + description fix, before the RED check)

Fresh cache-cleared `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 2m 39s`. `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`: `tests="92" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T11:12:43.674Z`.

## End-to-end RED evidence (Task 2, step 5; fix reverted via `git checkout 4ed4395a~1 -- RuntimeBackingSpec.kt`)

Fresh cache-cleared `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun --console=plain`: `BUILD FAILED in 2m 53s`, `94 tests completed, 3 failed` -- exactly the gate's two methods plus the new fixture; every other test (including the three curried-call-shape tripwires `kotlinx-html-block-overload-gap`, `kotlinx-html-generic-receiver-omitted-default-gap`, `kotlinx-html-nested-body-toplevel-collision`) stayed PASSED on its own unchanged compile-error fragment.

New fixture's failure (a real link-time error, not a compile error -- the pre-fix `$default` descriptor used `Ljava/lang/Object;` for the receiver, so the real host declares no matching member):

```
java.lang.NoSuchMethodError: 'java.lang.Object kotlinx.html.Gen_consumer_tags$package$.div(kotlinx.html.TagConsumer, java.lang.String)'
    at kettle.consumer.kotlinxhtml.GenericOmittedTrailingBlockProbe$.run(GenericOmittedTrailingBlockProbe.scala:6)
```

Gate method's failure (names `html` in `d.skipped`, with the erased-to-`Object` `$default` descriptor):

```
org.opentest4j.AssertionFailedError: expected 'html' to carry no skip entry, but one is named 'html':
[kettle: expected kotlinx/html/CompatibilityKt.legEnd$default(Ljava/lang/Object;Ljava/lang/String;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Ljava/lang/Object;,
but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped, ...]
```

Restore confirmed: `git diff --stat -- '*/src/main/*'` and `git diff --cached --stat -- '*/src/main/*'` both empty after `git checkout HEAD -- RuntimeBackingSpec.kt`.

## Final GREEN re-confirmation (Task 2, after restore)

Fresh cache-cleared `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun --console=plain`: `BUILD SUCCESSFUL in 2m 45s`. `TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`: `tests="92" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T11:20:08.711Z`.

## Deviations from Plan

None -- plan executed exactly as written. Both predicted call shapes (`div("note")`, `p()`) compiled on the first measured attempt, so no shape substitution or half-drop was needed. The sweep assertion was addable because step 1 measured zero residual `$default(` skips under `kotlinx/html/`.

## Scope guard confirmation

- `git diff <plan-start>..HEAD -- '*/src/main/*'` : empty except the already-committed 103-01 fix itself (`git diff --stat d71ac0f1..HEAD -- '*/src/main/*'` lists only `RuntimeBackingSpec.kt`, 8 insertions/3 deletions -- unchanged from 103-01, confirming this plan touched no production code at all).
- `git diff <plan-start>..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md docs/` is empty -- this interim plan did not tick HTMLDSL-03 or touch bookkeeping, per the plan's own explicit instruction (reserved for the closing plan 103-03).
- `kotlinx-html-block-overload-gap/`, `kotlinx-html-nested-body-toplevel-collision/`, `kotlinx-html-nested-chain-generic-body-root/` are byte-identical (`git diff --stat` empty against the pre-plan commit).
- `kotlinx-html-generic-receiver-omitted-default-gap/setup.properties` has exactly one changed line (`description=`); its `.scala`, `expected.check`, and `expect=compile-error` are untouched.
- The owner's uncommitted working-tree edits (`docs/FEATURE_PARITY.md`, `gradle.properties`, `kettle-coroutines-runtime/src/test/...`, `kettle-tasty-emitter/src/test/...`) and the untracked `.planning/phases/{38,39,40,40.1}-*/` directories were never staged, touched, or reverted.

## Issues Encountered

None.

## Next Phase Readiness

Both ROADMAP Success Criteria 2 and 3 for this phase are now proven against the real jar. Plan 103-03 (the closing plan) can tick HTMLDSL-03 in REQUIREMENTS.md/ROADMAP.md/STATE.md and run the phase's full-module fresh gate.

## Self-Check: PASSED

- Commit `b8bc770d` resolves via `git log --oneline -1 b8bc770d` on master.
- Commit `ed8b5309` resolves via `git log --oneline -1 ed8b5309` on master.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` exists on master with the rewritten gate (`grep -cF "gapped"` is 0, `grep -cF "KOTLINX-HTML-GATE-GAP"` is 0).
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/{setup.properties,GenericOmittedTrailingBlockProbe.scala,expected.check}` all exist on master; `expected.check` reads `true|true`, not `PLACEHOLDER`.
- All RED/GREEN counts and failure-text quotes above were read from this session's own JUnit XML and Gradle logs, not hand-typed.
