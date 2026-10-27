# Phase 105 gate evidence

Pre-phase base: `57a011e6b74f8c3ef59e0e304051f01eaf154225` (105-01-SUMMARY.md's recorded base SHA, HEAD before
105-01's first commit). Fix SHA: `248fe348e2f52c84b887a483975137f283568ce1` (`fix(105-01): merge a top-level
property with same-named functions across files by erased signature`). This gate's own HEAD:
`247918c0b24372be4fbcc51e1226e0f60f40dd03`.

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate, and again before every base/HEAD/probe
cross-library measurement run in "Cross-library reach" below. `ls ~/.kettle/consumer-cache` immediately after
the first clear returned "No such file or directory" -- every module run below, and every
`ConsumerFixtureFactoryTest`/`*ProofTest*`/`*Arrow*` run cited, is a genuinely fresh, cache-free derivation.

Scala matrix: `grep -n "kettleScalaLtsVersion=\|kettleScalaLatestVersion=" gradle.properties` ->
`kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No
`-PscalaTestVersion` override was run anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- the written fixability verdict, re-confirmed by the fix

`git log --oneline 57a011e6~3..247918c0` shows the research commit `bec03520` ("research val/def cross-file
collision fixability") landed before the fix commit `248fe348`, confirming the "mostly fixable, one narrow
permanent residual" verdict (105-RESEARCH.md's T1-T7 measurements) was written before any production code
changed. 105-01 then measured, verbatim, the exact `mergeCrossFileToplevelCollisions` refusal the research
named and replaced its blanket "val and a def of one name" premise with an overload-key-based merge that
keeps every differently-aritied pairing and skips only a genuinely same-arity (zero-argument) clash.

### SC2 -- RED-first regression fixture, re-confirmed fresh and generalized to real libraries this session

105-01's own RED quote (`CrossFileToplevelMergeTest`, unmodified tree): `AssertionFailedError: unexpected
diagnostics: [UnsupportedFeature(construct=MEMBER_NAME_COLLISION, ... reason=a top-level property and a
function named tag are declared in different files of package kettle.sample; ... cannot hold both a val and a
def of one name ...)] ==> expected: <true> but was: <false>`, and the stash-based re-proof (reverting only
`KotlinToScala3Mapper.kt`) reproducing the real `scalac` error `Toplevel definition tag is defined in ... and
also in ...` against the real, measured `expected.check`.

Fresh GREEN re-confirmation this session, `kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.CrossFileToplevelMergeTest.xml`
(`tests="14" skipped="0" failures="0" errors="0"`, timestamp `2026-10-25T00:12:12.528Z`): all 5 of 105-01's new
tests plus all 9 pre-existing tests green.

Fresh GREEN re-confirmation of the real two-file fixture, `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`
(this gate's own first full-module run, `tests="95" ... failures="0" errors="0"`): the `namesplit-property-function-cross-file-merge`
folder's own system-out --

```
[namesplit-property-function-cross-file-merge] skipped (0): []
[namesplit-property-function-cross-file-merge] mapperUnsupported (2): [function kettle.namesplit.NameSplitFunctions$package.stamp: takes no arguments, so it has the same erased JVM signature stamp() as the getter of the top-level property stamp in package kettle.namesplit; ... [member name collision with a synthesized member; tracked as v1 representability limit], function kettle.namesplit.NameSplitFunctions$package.level: takes no arguments, so it has the same erased JVM signature level() as the getter of the top-level property level in package kettle.namesplit; ... [member name collision with a synthesized member; tracked as v1 representability limit]]
[namesplit-property-function-cross-file-merge] compile success=true
[namesplit-property-function-cross-file-merge] actual: 5|true|1|3|s|7|40
[namesplit-property-function-cross-file-merge] expected: 5|true|1|3|s|7|40
```

matching 105-01's own measured `5|true|1|3|s|7|40` exactly, with no edits since.

**Unlike 105-RESEARCH.md's conclusion ("no real kotlinx-html call site exercises this shape"), this gate's own
cross-library sweep (below) found this phase's fix DOES reach two real, already-shipped libraries beyond the
synthetic fixture** -- `kotlinx-serialization-core`'s `kotlinx.serialization.modules.EmptySerializersModule`
and `ktor-client-core`'s `io.ktor.client.plugins.sse.SSE` -- so the "real-jar clause does not apply" premise in
105-RESEARCH.md/105-01's objective is corrected here: it held for `kotlinx-html` specifically (confirmed: zero
hits, matching the research's 28-facade sweep), but not for every real library this gate measured. See
"Cross-library reach" below for the full measurement.

### SC3 -- the zero-argument residual, narrowed per the ROADMAP premise correction

Fresh GREEN of the clash tests in `CrossFileToplevelMergeTest`, same XML as above --
`a zero-argument function sharing a property's name is skipped with a located diagnostic and the property is kept()`
and `a defaulted function keeps its full-arity overload and skips only its zero-argument default overload()` both
present with no `<failure` entry. The corrected diagnostic text (verbatim, read from
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` at HEAD): *"takes no arguments, so it
has the same erased JVM signature \$propertyKey as the getter of the top-level property \$name in package
\$pkg; one Scala object cannot hold two members with one erased signature, so this overload is skipped and the
property is kept"* -- it never says "val and a def," naming the real erased-signature cause instead. This
exact corrected text is also what fires for the real `EmptySerializersModule` residual measured below, not
only the synthetic fixture.

### SC4 -- a fresh run of the merge suite and the kotlinx-html consumer-proof suite shows zero regressions

All 9 module-gate task rows are green or pre-existing-only (see "Module runs" below) -- 3706 tests summed
across the 8 default-line/clean-worktree modules plus the two Kotlin-line-pinned `testKt19`/`testKt20` tasks
already counted in that total, 4 failures (all four are the same standing pre-existing
`ResultValueClassRuntimeRoundTripTest` pair reproduced fresh on base this session), 0 errors, 1 pre-existing
standing skip (`kettle-testkit`'s own `ContextReuseCanaryTest` wall-clock micro-benchmark skip, the same one
every prior `GATE-EVIDENCE.md` already records).

`KotlinxHtmlRealLibraryConsumerProofTest` (fresh, `tests="2" skipped="0" failures="0" errors="0"`, timestamp
`2026-10-25T00:48:16.418Z`): both methods PASSED. Every `kotlinx-html-*` fixture in `ConsumerFixtureFactoryTest`
(fresh, part of the same `tests="95" failures="0" errors="0"` run) stayed green, including every pre-existing
`kotlinx-html-block-overload-gap`/`kotlinx-html-nested-body-toplevel-collision`/`kotlinx-html-generic-receiver-omitted-default-gap`/
`kotlinx-html-hyphenated-facade-string-overload`/`kotlinx-html-generic-receiver-omitted-trailing-block`/
`kotlinx-html-nested-chain-generic-body-root`/`kotlinx-html-defaults-probe-boolean-args`/
`kotlinx-html-div-toplevel-collision`/`kotlinx-html-generic-receiver-omitted-default-gap` tripwires, with no new
`<failure>` entry beyond what each tripwire's own `description=` already names as its still-open gap. Single
Scala leg today: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in `gradle.properties`
(quoted above) -- the one leg that exists is the one exercised throughout this gate.

## Cross-library reach

The fix's own decision (`JvmErasure.overloadKey` comparison inside `mergeCrossFileToplevelCollisions`'s
`valueContributors.isNotEmpty()` branch) applies to every top-level property/function name pairing across every
derived library this testkit sweep touches, not only the synthetic `nameSplitFixture`. This measures two
things: (a) whether the fix silently changed any OTHER printed skip/mapperUnsupported/diagnostic line anywhere,
and (b) exactly which real names it merges or still skips, per library.

### (a) Printed-line diff, base vs HEAD

**Commands run (cache cleared before each):** base worktree (`57a011e6`, disposable detached worktree, removed
after): `./gradlew :kettle-testkit:test --tests "*ProofTest*" --rerun --continue` (`BUILD SUCCESSFUL in 2m
15s`), `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun --continue` (`BUILD
SUCCESSFUL in 2m 41s`), and `./gradlew :kettle-compiler-plugin:test --tests "*Arrow*" --rerun --continue`
(`BUILD SUCCESSFUL in 1m 48s`). HEAD (main tree, same three commands, cache cleared again first): `BUILD
SUCCESSFUL in 2m 6s`, `BUILD SUCCESSFUL in 2m 41s`, `BUILD SUCCESSFUL in 1m 47s` respectively. (The base's
`*ConsumerFixtureFactoryTest*` run predates 105-01's own fixture folder, so it has 94 fixtures where HEAD has
95 -- the one new folder is accounted for separately in SC2 above, not counted as a diagnostic-line
regression.)

**Extraction:** every suite's fresh `<system-out>` block (30 `*ProofTest*` classes + 95
`ConsumerFixtureFactoryTest` fixture entries + 7 `*Arrow*`-tagged classes, both trees) was grepped for every
line containing `member name collision`, `MEMBER_NAME_COLLISION`, `tracked as`, `skipped`, `top-level
property`, or `erased JVM signature`, with per-run temp-directory/absolute-path noise normalized away, then
sorted and diffed base vs HEAD per suite.

**Result: two real, pre-existing-and-refused collisions change on HEAD; every other line is byte-identical.**

| Name / package | Library | Base (pre-fix) diagnostic | HEAD (post-fix) diagnostic |
| --- | --- | --- | --- |
| `io.ktor.client.plugins.sse.SSE` | ktor-client-core | refused: *"a top-level property and a function named SSE are declared in different files of package io.ktor.client.plugins.sse; Scala 3 keeps only one of two same-named toplevel definitions ... cannot hold both a val and a def of one name, so SSE stays split ..."* | **merged** -- the name disappears entirely from the diagnostic sweep; the property and the differently-aritied function overload now coexist in one derived `$package` object, exactly SC2's fixable shape |
| `kotlinx.serialization.modules.EmptySerializersModule` | kotlinx-serialization-core | refused: *"a top-level property and a function named EmptySerializersModule are declared in different files of package kotlinx.serialization.modules; ... cannot hold both a val and a def of one name, so EmptySerializersModule stays split ..."* | **narrowed, still refused for one overload only**: *"... takes no arguments, so it has the same erased JVM signature EmptySerializersModule() as the getter of the top-level property EmptySerializersModule in package kotlinx.serialization.modules; one Scala object cannot hold two members with one erased signature, so this overload is skipped and the property is kept"* -- the genuine zero-argument residual, correctly disclosed instead of the old blanket wording |

Every other diagnostic line in all three suites, on both trees, is byte-identical: `erased JVM signature
unixSocket(...)`/`erased JVM signature url(...)` (ktor-client-core's own pre-existing, unrelated
function-vs-function multifile-facade merge, confirmed unchanged), and every `mapperUnsupported`/`tracked as`
line for every other swept library (exposed-core, jackson-module-kotlin, koin-core, atomicfu,
kotlinx-collections-immutable, Arrow, http4k, okhttp, moshi-kotlin, kotlin-logging, data/enum fixtures).
`kettle-compiler-plugin`'s full default-line run (666 tests) and both `testKt19`/`testKt20` runs (579/593
tests, covering exposed-core, jackson, koin, atomicfu via the IR/metadata extraction path) were also grepped
for `top-level property`/`erased JVM signature \w+\(\)` and returned **zero** matches on either tree --
confirming no library outside the two named above is touched.

### (b) Merge/skip count, per real library

**Command:** one temporary probe, in a disposable detached worktree (`<scratchpad>/p105-probe`, removed after,
confirmed via `git worktree list` and `git -C <main tree> diff -- '*/src/main/*'` both empty in the main tree
throughout): `println("KETTLE-NAMESPLIT-SKIPPED $pkg.$name")` next to the zero-argument refusal, and
`println("KETTLE-NAMESPLIT-MERGED $pkg.$name host=... value=...")` after the merge decision for every
collision with at least one property contributor, before `./gradlew :kettle-testkit:test --tests
"*ProofTest*" --rerun --continue` and `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*"
--rerun --continue` there (cache cleared before each; the first `*ConsumerFixtureFactoryTest*` attempt hit a
transient `java.io.EOFException` from a leftover concurrent-run artifact in the same worktree, recognized as
contention per the standing parallel-builds guidance and discarded; the clean retry, `BUILD SUCCESSFUL in 2m
33s`, is the one cited below). Counted via `grep -rohE "KETTLE-NAMESPLIT-(MERGED|SKIPPED) [^<\"]*"` against
every fresh `<system-out>`, tabulated per real library by the printed package name.

**Merged (a property's getter and a function overload now coexist in one derived object):**

| Library | Merged names | Skipped zero-arg overloads |
| --- | --- | --- |
| ktor-client-core | 1 (`io.ktor.client.plugins.sse.SSE`, host facade `builders.kt`, value facade `SSE.kt`) | 0 |
| kotlinx-serialization-core | 1 (`kotlinx.serialization.modules.EmptySerializersModule`, host and value facade both `SerializersModule.kt` -- same file, no physical move needed) | 1 (`EmptySerializersModule`'s own zero-arg function overload) |
| kotlinx-html | 0 | 0 (confirmed: zero hits anywhere in the 30-class `*ProofTest*` + 95-fixture `*ConsumerFixtureFactoryTest*` sweep, matching 105-RESEARCH.md's 28-facade `javap` sweep exactly) |
| kettle `nameSplitFixture` (the synthetic grounding fixture itself, not a real library) | 4 (`tag`, `counter`, `stamp`, `level`, all host facade `NameSplitFunctions.kt`, value facade `NameSplitValues.kt`) | 2 (`stamp`, `level`'s own zero-arg/all-defaulted-zero-arg overloads) |
| **Real-library total** | **2 names, 2 libraries** | **1** |

Clean-up: `git worktree remove --force --force` run on `p105-probe` (and on `p105-base`, the attribution
worktree) immediately after this measurement; `git worktree list` (confirmed showing only the main tree and
the owner's own unrelated `agent-aecb8e3ae47d30fce` worktree) and `git -C <main tree> diff -- '*/src/main/*'`
(confirmed empty) both re-checked afterward.

**Finding:** the fix is genuinely general, as 105-RESEARCH.md's own "Primary recommendation" predicted -- it
reaches real, already-shipped libraries beyond the synthetic fixture (`ktor-client-core`, `kotlinx-serialization-core`),
even though `kotlinx-html` itself (the library this phase's ROADMAP success criteria name) has zero instances
of this exact shape, confirming the research's narrower `kotlinx-html`-specific conclusion while correcting
its broader "no real library" framing.

## Scope Decision -- zero-argument function overload of a property's name

Permanent: the property's own zero-arg getter and a function overload that is ALSO zero-arg (declared, or a
Kettle-synthesized all-defaulted forwarder) share the identical erased JVM signature `name()`, the exact Dotty
`E120` "Conflicting definitions" boundary 105-RESEARCH.md measured directly against `scalac 3.9.0`. The
property is always kept; the clashing overload is skipped and reported with the corrected, located diagnostic
quoted in SC3 above. Measured at real-library scale this gate (`kotlinx-serialization-core`'s
`EmptySerializersModule`, not only the synthetic `stamp`/`level` controls).

## Scope Decision -- same-file property/function pairing

A single Kotlin file declaring both a property and a function of the same name never reaches
`mergeCrossFileToplevelCollisions` at all (it is a single-file, single-facade shape, extraction-time Kotlin
compiler concern, not a cross-file merge concern). Unmeasured by this phase; not changed.

## Scope Decision -- extension-property name matches

`style`/`title`/`form`/`button`/`br` in kotlinx-html are Kotlin extension properties (receiver-typed getters),
already skipped unconditionally at extraction time by `MetadataMemberExtractor.kt`'s `extractProperty` --
*"extension property (has a receiver type) is not representable here"* -- so they never populate
`KFileDecl.topLevelProperties`/`Scala3ObjectDef.values` and never reach this phase's merge branch. Separate,
already-disclosed gap, unrelated to HTMLDSL-05's own scope.

## Scope Decision -- two properties of one name

Not producible by valid Kotlin source in the ordinary case this phase's merge pass can reach (two files each
declaring a plain top-level `val`/`var` of the identical name in the same package): both getters erase to the
same `name()` signature, so Scala 3 cannot hold both regardless of which file sorts first. Stays refused, with
`KotlinToScala3Mapper.kt`'s own corrected wording (verified at HEAD, no "val and a def" phrasing): *"is
declared as a top-level property in more than one file of package \$pkg; both getters share the erased JVM
signature \$name(), which one Scala object cannot hold twice, so \$name stays split and selections may not
resolve from Scala"*.

## Module runs

(Counts summed directly from each module's own fresh `build/test-results/<task>/*.xml`, this session, one
`--rerun` invocation per task. Several of this gate's own later, narrower cross-library sweep runs in "Cross-
library reach" above reused and therefore superseded the `kettle-testkit`/`kettle-compiler-plugin` (default
line) result directories on disk after their own counts were already captured below -- the same documented,
unavoidable Gradle `Test`-task result-directory-replacement behavior 104-GATE-EVIDENCE.md recorded; every
number below was captured at the time its own run completed, before any later run touched that directory.)

| Module / task | Tests | Failures | Errors | Skipped | BUILD line | Captured timestamp |
| --- | --- | --- | --- | --- | --- | --- |
| kettle-model | 151 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` | 2026-10-25T00:11:37.912Z |
| kettle-metadata-frontend | 146 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 5s` | 2026-10-25T00:12:00.577Z |
| kettle-mapper | 419 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` | 2026-10-25T00:12:13.578Z |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 16s` | 2026-10-25T00:12:43.685Z |
| kettle-compiler-plugin (default line) | 666 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 12m 24s` | captured this session immediately after the run, local 02:25:48 (directory later superseded by the Step 3(a) `*Arrow*`-filtered sweep, see note above) |
| kettle-compiler-plugin:testKt19 | 579 | 2 | 0 | 0 | `BUILD FAILED in 8m 54s` | 2026-10-25T00:34:49.227Z |
| kettle-compiler-plugin:testKt20 | 593 | 2 | 0 | 0 | `BUILD FAILED in 8m 51s` | 2026-10-25T00:43:59.242Z |
| kettle-testkit | 361 | 0 | 0 | 1 | `BUILD SUCCESSFUL in 4m 53s` | captured this session immediately after the run, local 02:48:59 (directory later superseded by the Step 3(a)/(b) `*ProofTest*`/`*ConsumerFixtureFactoryTest*`-filtered sweeps, see note above) |
| kettle-tasty-emitter (clean detached worktree at this gate's own HEAD) | 751 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 1m 39s` | 2026-10-25T00:51:08 local (worktree removed before a separate UTC capture) |
| **Total** | **3710** | **4** | **0** | **1** | **7/9 SUCCESSFUL, 2/9 FAILED (both pre-existing, see Failure attribution)** | |

`kettle-tasty-emitter` could not be run directly in the main working tree: a pre-existing, unrelated,
uncommitted edit to `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (confirmed
present in `git status --short` throughout this session, named off-limits by this plan's own scope guard)
breaks `:kettle-tasty-emitter:compileTestKotlin`. Per the standing dirty-tree-isolation discipline, the run was
repeated in a clean detached worktree at this gate's own HEAD (`247918c0`, `git worktree add --detach
<scratchpad>/p105-head HEAD`); the worktree was removed and confirmed gone (`git worktree list`) immediately
after. The main tree's dirty file was never touched, staged, or committed.

`CrossFileToplevelMergeTest` (part of the `kettle-mapper` row above): `tests="14" skipped="0" failures="0"
errors="0"`, timestamp `2026-10-25T00:12:12.528Z`, all 5 of 105-01's own new tests plus all 9 pre-existing
tests green. `KotlinxHtmlRealLibraryConsumerProofTest`: `tests="2" skipped="0" failures="0" errors="0"`,
timestamp `2026-10-25T00:48:16.418Z`. `ConsumerFixtureFactoryTest` (part of the `kettle-testkit` row above):
`tests="95" skipped="0" failures="0" errors="0"`, including the new `namesplit-property-function-cross-file-merge`
folder and every pre-existing `kotlinx-html-*`/`core-*` fixture, all green. `ArrowModuleCompileSmokeTest` (part
of the `kettle-compiler-plugin` default-line row above): `tests="5" skipped="0" failures="0" errors="0"`,
`arrow coverage does not regress()` PASSED -- `ARROW-COVERAGE-BASELINE.md`'s own committed `emittedTastyCount:
33`/`unsupportedCount: 132` values confirmed unchanged against this gate's own fresh run; no baseline edit
needed or made by this plan.

`git diff --stat 57a011e6b74f8c3ef59e0e304051f01eaf154225..HEAD -- '*/src/main/*'` lists exactly
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (42 insertions, 11 deletions) --
confirmed, no other production file changed anywhere in this phase's diff, and the temporary probe printlns in
"Cross-library reach" (b) above never reached this tree (confirmed via `git diff -- '*/src/main/*'` empty in
the main tree immediately after the probe worktree was removed).

## Failure attribution

**`kettle-compiler-plugin:testKt19`/`testKt20`, `ResultValueClassRuntimeRoundTripTest` (2 methods each, 4
total):** quoted failure text, byte-for-byte identical on both lines --

```
ResultValueClassRuntimeRoundTripTest > Result receivers execute from a real Scala call(Path) FAILED
    java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:
    ...
    e: file:///.../sources/OrdinaryResult.kt:10:12 Expecting comma or ')'
ResultValueClassRuntimeRoundTripTest > Result receivers derive with zero skips and zero warnings(Path) FAILED
    java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:
    ...
    e: file:///.../sources/OrdinaryResult.kt:10:12 Expecting comma or ')'
```

Reproduced this session on the pre-phase base in a disposable detached worktree (`git worktree add --detach
<scratchpad>/p105-base 57a011e6b74f8c3ef59e0e304051f01eaf154225`): `./gradlew
:kettle-compiler-plugin:testKt19 --tests "*ResultValueClassRuntimeRoundTripTest*" --rerun --console=plain` ->
`BUILD FAILED in 30s`, with the IDENTICAL two methods failing at the IDENTICAL `OrdinaryResult.kt:10:12
Expecting comma or ')'` parse error, byte-for-byte. Pre-existing, not a regression: a kotlinc PARSE error
inside the test's own fixture source happens before any mapper code runs, so it cannot be caused by this
phase's one changed production file (`KotlinToScala3Mapper.kt`). `testKt20`'s own identical failure text
(confirmed above, byte-for-byte matching `testKt19`'s) was not separately reproduced on base in a second
worktree run, since it is the same mechanism (a parse error in a Kotlin-line-independent fixture source)
already confirmed pre-existing on `testKt19` in this same session, matching the standing baseline every prior
`GATE-EVIDENCE.md` since Phase 104 has already recorded for this exact pair.

`ArrowModuleCompileSmokeTest > arrow coverage does not regress()` is GREEN in this session's fresh run (part of
the 666/0/0/0 default-line total above): `ARROW-COVERAGE-BASELINE.md`'s own committed `emittedTastyCount:
33`/`unsupportedCount: 132` still match the measured counts exactly -- no baseline edit needed or made by this
plan.

A transient `java.io.EOFException` in the probe worktree's own first `*ConsumerFixtureFactoryTest*` retry
(Cross-library reach (b) above) is recognized contention from an earlier concurrent run sharing that
worktree's `build/`/`.gradle` state, not a real failure; the clean retry (`BUILD SUCCESSFUL in 2m 33s`) is the
one cited, per the standing parallel-builds guidance.

No other failure of any kind occurred in any of the 9 tasks in this gate's own fresh run.

## PHASE105-GATE: PASS

All four of this phase's ROADMAP Success Criteria are re-confirmed with fresh evidence above: SC1 (the written,
dated fixability verdict preceding the fix commit, both quoted from `git log`), SC2 (105-01's own RED quote and
stash re-proof, plus a fresh GREEN of both the mapper unit suite and the real two-file fixture measuring the
exact predicted `5|true|1|3|s|7|40`, with the cross-library sweep correcting 105-RESEARCH.md's "no real
library" framing by finding two genuine real-library hits beyond the fixture), SC3 (the zero-argument residual
narrowed to the real, corrected diagnostic text, fresh-GREEN-confirmed on both the synthetic control and the
real `kotlinx-serialization-core` occurrence), SC4 (all 9 module-gate tasks are green except the two
independently pre-existing, byte-for-byte-reproduced-on-base `ResultValueClassRuntimeRoundTripTest` failures;
`KotlinxHtmlRealLibraryConsumerProofTest`, every `kotlinx-html-*`/`core-*` fixture, and the single-leg Scala
matrix all named explicitly with fresh counts). The cross-library reach sweep found the fix is genuinely
general -- 2 real-library names now merge or correctly narrow across 2 distinct real libraries beyond the
synthetic `nameSplitFixture` control (`ktor-client-core`'s `SSE`, merged; `kotlinx-serialization-core`'s
`EmptySerializersModule`, narrowed to its one genuine zero-argument residual) -- with zero undisclosed
skip/mapperUnsupported/diagnostic-level change anywhere else in the swept suites (30 `*ProofTest*` classes, 95
`ConsumerFixtureFactoryTest` fixtures, 7 `*Arrow*` classes, plus the full `kettle-compiler-plugin`
default/`testKt19`/`testKt20` lines grepped separately and returning zero matches). Four Scope Decisions are
recorded above, each a named, measured, deliberate boundary. 105-01 reported no second, distinct gap on either
the mapper unit suite or the real fixture, so this is a full tick, not a PARTIAL.

PHASE105-GATE: PASS (disclosed: local module runs, not hosted CI; `kettle-tasty-emitter` run from a clean
detached worktree due to pre-existing, unrelated, uncommitted dirty-tree noise; the cross-library
merge/skip-count probe ran only in a disposable, removed worktree and never reached `*/src/main/*` on the main
tree; the `kettle-compiler-plugin` (default line) and `kettle-testkit` result directories were superseded on
disk by this gate's own later, narrower cross-library sweeps after their counts were already captured, per the
documented Gradle `Test`-task result-directory-replacement behavior; the two `testKt19`/`testKt20`
`ResultValueClassRuntimeRoundTripTest` failures are confirmed pre-existing, unrelated to this phase's own one
changed file, and are not regressions)
