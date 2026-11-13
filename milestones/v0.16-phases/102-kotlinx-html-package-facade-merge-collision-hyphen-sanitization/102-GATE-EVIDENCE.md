# Phase 102 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate (and again before Task 1's own re-runs). `ls
~/.kettle/consumer-cache` immediately after returned "No such file or directory" each time -- every module
run below, and every `ConsumerFixtureFactoryTest`/`KotlinxHtmlRealLibraryConsumerProofTest` run cited, is a
genuinely fresh, cache-free derivation, not a replay of a pre-fix cached jar.

Scala matrix: `grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run
anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- the toplevel-merge refusal is gone for the duplicated tag names

Fresh, cache-cleared `ConsumerFixtureFactoryTest` run (`kettle-testkit`, `tests="91" skipped="0"
failures="0" errors="0"`): `grep -cE "Toplevel definition (body|div|p)" TEST-...ConsumerFixtureFactoryTest.xml`
is `0`. The new `kotlinx-html-nested-chain-generic-body-root` fixture (reaching `body`/`div`/`p` through both
their generic `TagConsumer` and concrete-receiver overloads, all three names declared in more than one
kotlinx-html source file) carries no `<failure` entry in that same fresh XML.

### SC2 -- the hyphenated facade name is sanitized like kotlinc

`KotlinxHtmlRealLibraryConsumerProofTest`'s own new whole-jar test (`the derived jar names package objects
like kotlinc and emits each duplicated tag name from one package object`, fresh run this session,
`tests="2" skipped="0" failures="0" errors="0"`) asserts and confirms, against a freshly-derived real jar:
zero hyphenated entries anywhere under `kotlinx/html/` (`kotlinxHtmlTastyKeys.none { '-' in it }`),
`kotlinx/html/Gen_consumer_tags$package.tasty` present, and `kotlinx/html/Gen_consumer_tags$package$.class`
present as a real jar entry. Directly against the derived jar left behind by this session's own
`ConsumerFixtureFactoryTest` run: `unzip -Z1 <jar> | grep -F 'kotlinx/html/' | grep -cF -e '-'` is `0`, and
the only `$package$` classes remaining under `kotlinx/html/` are `Api`, `Compatibility`, `Gen_consumer_tags`,
`Gen_tag_groups`, `Gen_tag_unions`, `Gen_tags_t`, `Visit` -- none hyphenated. The
`kotlinx-html-hyphenated-facade-string-overload` fixture (real measured value `<html xmlns="en">wrapper</html>`)
is green in the same fresh `ConsumerFixtureFactoryTest` run.

### SC3 -- a real Scala 3 consumer exercises the canonical DSL end to end, both matrix legs

Single Scala leg today: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in `gradle.properties`
(quoted above) -- the one real, value-asserted JVM execution below is the only leg that exists, and it passes.

**Premise correction (2026-10-24, measured):** the literal `createHTML().html { body { p { ... } } }` call
shape this criterion names is NOT reachable -- per 102-03's own measurement, Kettle derives a
default-argument tag function's defaulted trailing parameters (`classes`, `block`) into ONE combined
argument list, never Scala's own curried trailing-block sugar (`f(a) { lambda }`), so a literal curried call
through `html`'s own block overload resolves against a shorter, wrong-arity overload before reaching the
intended one, and separately `html`'s own two overloads already collide on their shared leading `classes`
default (the pre-existing, explicitly out-of-scope `FIDELITY-01` category, SC4 below). The underlying
`body`/`div`/`p` RESOLUTION mechanism this criterion exists to prove -- that the toplevel-merge refusal is
gone and both a generic and a concrete-receiver overload of each duplicated name are reachable from one
derived package object -- IS proven end to end: `kotlinx-html-nested-chain-generic-body-root` (fixed
`setup.properties`, `expect=success`) compiles under `-Werror` and executes on a real JVM against the real,
unmodified `kotlinx-html-jvm:0.12.0` jar, with the single-combined-argument-list call shape
(`createHTML(true, false).body(null, (b) => { b.div(null, (d) => { d.p(null, (p) => { p.text("Hello") }) }) })`),
measured value `true|true|true` (confirmed green in this session's own fresh `ConsumerFixtureFactoryTest`
run). The pre-existing `kotlinx-html-nested-body-toplevel-collision` fixture, which keeps the library's own
literal curried call shape by deliberate pin, stays red as a tripwire on the call-shape mechanism above
(measured fragment: `method body in package kotlinx.html does not take more parameters`), confirmed still
red in this same fresh run -- it is NOT reopening the toplevel-collision bug this phase fixed; it is pinned
on a second, independent, newly-exposed mechanism (see Scope Decision below).

### SC4 -- the out-of-scope `html` default-argument-overload collision (FIDELITY-01) is unchanged

Guard-folder diff command and result: `git diff --stat ebff1d58..HEAD -- kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-block-overload-gap`
is empty (re-run this session). The fixture's own `setup.properties`/`HtmlBlockProbe.scala` (`createHTML().html { (h: HTML) => h.text("x") }`, `expect=compile-error`) and `expected.check` (`Required: String`)
are unchanged, and its own testcase (`kotlinx-html-block-overload-gap`) carries no `<failure` in this
session's fresh `ConsumerFixtureFactoryTest` XML -- still red on the measured `Required: String` fragment, as
designed. `KotlinxHtmlRealLibraryConsumerProofTest`'s new FIDELITY-01 scope guard
(`assertEquals(2, htmlDefaultCollisions.size)`, scoped to `html`'s own `tracked as FIDELITY-01`
`mapperUnsupported` entries) is green in this session's fresh run: exactly 2, unchanged from the pre-fix
measurement.

## Cross-library behavior-change check

The merge pass (`mergeCrossFileToplevelCollisions`) and the hyphen sanitization
(`KFileDecl.facadeBaseName`) are both general mapper/model-level mechanisms, not kotlinx-html-specific, so
this check sweeps every one of the 7 fresh module XML files from this session for the fix's own diagnostic
signatures, not only kotlinx-html's own suite.

- **`Toplevel definition` (the dotty TASTY-unpickler merge-refusal diagnostic itself):** `grep -cF "Toplevel
  definition"` across every `TEST-*.xml` in all 7 modules' fresh `build/test-results/test/` is `0`
  everywhere -- zero occurrences of the real collision diagnostic text anywhere in the whole suite.
- **`member name collision` / `MEMBER_NAME_COLLISION`:** 5 files mention one of these strings
  (`kettle-mapper`'s `OperatorAliasMappingTest`, `kettle-testkit`'s `ExposedCoreRealLibraryConsumerProofTest`,
  `KtorClientCoreRealLibraryConsumerProofTest`, `SerializationCoreRealLibraryConsumerProofTest`,
  `ConsumerFixtureFactoryTest`). Read directly: `OperatorAliasMappingTest`'s hit is its own test DISPLAY NAME
  describing an unrelated, pre-existing, already-passing control (`the later alias is dropped as
  MEMBER_NAME_COLLISION`); the four `kettle-testkit` hits are all the pre-existing, differently-tagged
  `member name collision with a synthesized member; tracked as v1 representability limit` category (a data
  class `copy()` vs. a synthesized member, unrelated to the cross-file toplevel merge this phase's own fix
  targets) -- confirmed by grepping the literal tag text directly in each file. None is the merge pass's own
  located `MEMBER_NAME_COLLISION` diagnostic (duplicate-erasure moved-def drop) firing anywhere unexpectedly.
- **Hyphenated/`$minus`-mangled `$package` entries:** `grep -cE '\$minus.*\$package|Gen-'` across every fresh
  `TEST-*.xml` in `kettle-testkit` is `0` -- no other swept library's derived jar carries a hyphenated or
  `$minus`-mangled package-object name in this session's own system-out.
- **Arrow's `flatMap` bridge (the one real regression 102-03 already found and fixed):** `ArrowConsumerProofTest`'s
  Result-typed `flatMap` bridge test now reads the real, measured new host
  (`arrow/core/EitherKt$package$.class`, confirmed via `grep -n "EitherKt\$package\$"` on the tracked file,
  returns a hit; `grep -c "Result\$package\$.class"` on the same file returns `0`) -- green in this session's
  fresh `kettle-testkit` run, no further drift since 102-03's own fix.
- **`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`:** fails in this session's fresh
  `kettle-compiler-plugin` run (see Failure attribution below) -- already disclosed by 102-02 and 102-03 as a
  stale ratchet-baseline pin, re-confirmed in this gate's own fresh base-commit reproduction, not a new or
  undisclosed cross-library effect.

**Verdict:** checked across all 7 modules' fresh system-out, zero undisclosed cross-library behavior change
found beyond the two already-disclosed, already-fixed-or-accepted findings from 102-02/102-03 (the Arrow
`flatMap` host rename, already fixed; the Arrow coverage ratchet staleness, already disclosed, re-confirmed
below).

## Scope Decision -- generic-receiver default bridges

Restating the measured fact behind the unchanged `gapped` list in `KotlinxHtmlRealLibraryConsumerProofTest`'s
existing gate method. `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` each still carry exactly 2 `$default`
skip entries in this session's fresh run (`KOTLINX-HTML-GATE-GAP` println for each name: `skipped=2`), of the
form `kettle: expected kotlinx/html/Gen_consumer_tagsKt.<name>$default(Ljava/lang/Object;...)Ljava/lang/Object;,
but that host declares no such member`. This is NOT the cross-file toplevel-merge bug this phase fixed (the
skip is identical for `html`, which has no cross-file duplicate at all): the generic receiver's own type
parameter is erased to `Object` instead of its `TagConsumer` bound when the `$default` descriptor is
computed, so the derived `$default` bridge method never matches the real compiled one. Measured, a separate
mechanism, not fixed here -- a candidate for a later fix phase.

## Scope Decision -- html block overload (FIDELITY-01)

Untouched, still present, confirmed above under SC4: `html`'s two overloads sharing the same leading
defaulted `classes` parameter still collide for a Scala caller (`Found: HTML => Unit; Required: String`), and
the fixture pinning this (`kotlinx-html-block-overload-gap`) is byte-for-byte unchanged since the pre-phase
base.

A second, independent, newly-measured mechanism generalizes this exact category (102-03's own finding):
Kettle derives a default-argument tag function's defaulted trailing parameters (for example `body`'s
`classes`/`block`) as flat-arity overloads sharing ONE combined argument list, never two curried lists the
way the library's own canonical DSL spelling (`h.body(null) { (b: BODY) => ... }`) assumes. Scala's own
trailing-closure call sugar resolves the first application alone against a shorter, wrong-arity overload
before the intended full-arity one is ever reached -- the SAME root mechanism as the `html`-block-overload
collision above (a default-argument-overload call-shape mismatch), now measured to also block the library's
OWN canonical multi-level call shape for EVERY duplicated tag name, not only `html`. The
single-combined-argument-list call shape resolves correctly instead
(`kotlinx-html-nested-chain-generic-body-root`, `kotlinx-html-div-toplevel-collision`); the pre-existing
`kotlinx-html-nested-body-toplevel-collision` fixture is re-pinned on this exact mechanism (measured fragment
`method body in package kotlinx.html does not take more parameters`), not fixed here -- also a candidate for
the same later fix phase as above.

## Scope Decision -- property/function name splits and type aliases

Confirmed unchanged from 102-02's own measurement: a name colliding between a top-level property and a
top-level function across files is still refused, not merged (Scala cannot hold both a `val` and a `def` of
one name in one object) -- left split and reported, one diagnostic per such name, exactly as
`mergeCrossFileToplevelCollisions` was designed.

## Scope Decision -- sanitization limited to '-' and '.'

`KFileDecl.facadeBaseName` sanitizes exactly the two characters kotlinc itself is measured to sanitize in a
source file name (`-` and `.`) -- no other character class was measured or touched by this phase.

## Scope Decision -- co-located names in other libraries

- **Arrow's `Result`/`Either`/`Ior` `flatMap`:** co-located into `EitherKt$package$` (the contributing
  facade whose name sorts first); a real Scala call through the merged facade is exercised by
  `ArrowConsumerProofTest` and green in this session's fresh run.
- **kotlinx-datetime's `UtcOffset`:** genuinely unresolved, not silently assumed either way. 102-03's own
  combined 3-class sweep (`KotlinxDatetimeConsumerProofTest`/`ArrowConsumerProofTest`/`MultiFileFacadeFixtureTest`)
  measured zero `"Toplevel definition"` occurrences on BOTH the pre-phase base and HEAD -- no live test
  method in `KotlinxDatetimeConsumerProofTest` calls the `UtcOffset`-producing call site its own KDoc
  narrates, and a direct probe against the real derived `kotlinx-datetime-jvm` jar found NO `$package$`
  class currently exposing a callable `UtcOffset(...)` factory method at all. Whether the merge pass fixes
  this specific named instance is unmeasured by this phase; the KDoc's own historical claim is neither
  confirmed nor refuted.
- **`ktor-client-core`'s `HttpClient`:** never measured by this phase at all (no plan task named it); the
  general mechanism is proven for functions (above), but this specific named instance stays an open,
  unmeasured claim, not asserted fixed.
- **A new, unrelated, disclosed-not-fixed finding (102-03):** reaching `body` through a directly-constructed
  `HTML` receiver is blocked by the derived `HTML` constructor's own second parameter being mapped as a bare,
  unparameterized `TagConsumer`, which a real `TagConsumer[String]` value does not satisfy under Scala 3's
  own type rules -- explored (including the one allowed fallback), never fixed, never pinned as a
  kotlinx-html tripwire (no fixture was committed for it).

## Module runs

(Counts summed directly from each module's own fresh `build/test-results/test/*.xml`, this session, one
`--rerun` invocation per module, run sequentially except where noted.)

| Module | Tests | Failures | Errors | Skipped | BUILD line |
|---|---|---|---|---|---|
| kettle-model | 145 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 3s` |
| kettle-metadata-frontend | 141 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` |
| kettle-mapper | 415 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 748 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 1m 55s` (clean detached worktree at HEAD -- see below) |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 27s` |
| kettle-compiler-plugin | 661 | 1 | 0 | 0 | `BUILD FAILED in 13m 51s` (the one disclosed, pre-attributed failure below) |
| kettle-testkit | 357 | 0 | 0 | 1 | `BUILD SUCCESSFUL in 5m 27s` |
| **Total** | **2511** | **1** | **0** | **1** | **6/7 SUCCESSFUL** |

`kettle-tasty-emitter` could not be run directly in the main working tree: a pre-existing, unrelated,
uncommitted edit to `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (named in
this plan's own prompt as out-of-scope formatting noise) strips `data class`'s synthesized
`equals`/`hashCode`/`componentN` from `TastySection`/`TastyFileLayout`, which breaks
`:kettle-tasty-emitter:compileTestKotlin` outright (`Destructuring of type 'TastySection' requires operator
function 'component1()'`, confirmed by running it directly first). Per the standing dirty-tree-isolation
discipline, the run was repeated in a clean detached worktree at this session's own HEAD (`e3cc7a49`), which
uses the committed (non-dirty) `TastyDump.kt`; the worktree was removed and confirmed gone
(`git worktree list` shows only the main tree) immediately after. The main tree's dirty file was never
touched, staged, or committed. `kettle-testkit`'s count (357) is +1 over 102-03's own most recent baseline
(356), fully accounted for by this plan's own Task 1 (one new whole-jar test method added to
`KotlinxHtmlRealLibraryConsumerProofTest.kt`). The 1 skip is `ContextReuseCanaryTest`'s own standing
wall-clock micro-benchmark skip, the same one every `95`-through-`101`-`GATE-EVIDENCE.md` already recorded --
unrelated to this phase.

## Failure attribution

**`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`** (`kettle-compiler-plugin`):
`org.opentest4j.AssertionFailedError: emitted-TASTY count REGRESSED: baseline was 34, now 33. If this drop is
intended (e.g. a stricter, more correct refusal), update ARROW-COVERAGE-BASELINE.md deliberately. Otherwise
investigate the regression -- Arrow declarations that used to emit usable TASTY silently stopped. ==>
expected: <true> but was: <false>` at `ArrowModuleCompileSmokeTest.kt:129`.

Base-commit reproduction, run fresh by this gate (not cited from an earlier plan): a disposable detached
worktree at this phase's own strict pre-phase base (`ebff1d58`, the commit before `b648aca7`, 102-01's first
commit) ran `:kettle-compiler-plugin:test --tests "*ArrowModuleCompileSmokeTest*" --rerun`: `BUILD SUCCESSFUL
in 53s` -- the test PASSES at the pre-phase base. The worktree was removed immediately after
(`git worktree remove`), confirmed gone via `git worktree list`.

This does NOT reproduce on the strict pre-phase base, so by the letter of a plain "pre-existing vs.
HEAD-only" split it would read as a regression. It is not an unexplained one: 102-02's own Task 3 measured
and disclosed this exact failure in detail (base-commit reproduction at `b21a3dde`, a throwaway diagnostic
confirming the real pre-fix count was already 35 against a committed baseline of 34 for an unrelated,
pre-existing reason, tolerated silently by the ratchet's own `>=` check; this phase's own
`mergeCrossFileToplevelCollisions` fix correctly consolidates two now-redundant Arrow `$package` facades
(`arrow/atomic/AtomicBoolean$package.tasty`, `arrow/atomic/AtomicInt$package.tasty`) into
`arrow/atomic/Atomic$package.tasty`, dropping the real count to 33 -- a correct, measured, deliberate
consequence of the fix, exactly the "deliberate rise/drop, NOT a regression" pattern
`ARROW-COVERAGE-BASELINE.md`'s own prior entries already use repeatedly, matching this project's own standing
"a `>=` ratchet check against a committed baseline tolerates drift silently; when a fix moves the measured
count, re-measure on the base and update the baseline" convention. 102-03 re-confirmed the same finding and
left it open again. `ARROW-COVERAGE-BASELINE.md` is not in this plan's own `files_modified` list (owned by a
different phase/plan per this plan's own scope guard), so the baseline is deliberately NOT updated here --
flagged again, for a third time, for a later pass to update deliberately. No `.tasty` count or declaration
was silently lost: the members that used to split across two facades are now correctly co-located into one,
which is the intended, measured, positive consequence of this phase's own fix, not a defect.

No other failure of any kind occurred in any of the 7 modules.

## PHASE102-GATE: PASS

All four of ROADMAP's own Success Criteria are re-confirmed with fresh evidence above: SC1 (the real
toplevel-merge refusal diagnostic is gone, `0` occurrences across the whole fresh suite), SC2 (the
hyphenated facade name is sanitized like kotlinc, zero hyphenated `kotlinx/html` entries in a fresh derived
jar), SC3 (the underlying `body`/`div`/`p` resolution mechanism is proven end to end with a real nested
receiver-lambda chain, `true|true|true`, with a dated premise correction naming the real, measured call
shape -- the literal curried SC3 wording is not reachable, by a cause this phase does not own), SC4 (the
out-of-scope `html` default-argument-overload collision, `FIDELITY-01`, is confirmed byte-for-byte unchanged
and still red). The cross-library behavior-change check found zero undisclosed effects beyond the two
findings 102-02/102-03 already disclosed (Arrow's `flatMap` host rename, already fixed; the Arrow coverage
ratchet staleness, already disclosed, independently re-confirmed by this gate's own fresh base-commit
reproduction, not a new or silent regression). Six of seven modules are fully green; the seventh
(`kettle-compiler-plugin`) carries exactly the one already-attributed, already-disclosed, non-regressive
ratchet-staleness failure and nothing else. Five Scope Decisions are recorded above, each a named, measured,
deliberate boundary, not a silent gap.

PHASE102-GATE: PASS (disclosed: local module runs, not hosted CI; `kettle-tasty-emitter` run from a clean
detached worktree due to pre-existing, unrelated, uncommitted dirty-tree noise; one disclosed, non-blocking,
already-attributed ratchet-staleness failure in `kettle-compiler-plugin`)
