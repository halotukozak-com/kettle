# Phase 106 gate evidence

Pre-phase base: `c95cd2e2bad9b419f6df77e837567dc2fc0047bb` (106-01-SUMMARY.md's recorded base SHA, HEAD before
106-01's first commit). Fix SHA: `59cd9eb8` (`fix(106-03): derive trailing-block default overloads and let
declared overloads win collisions`). Tripwire-flip SHA: `3efb0d86` (`test(106-03): flip trailing-block
tripwires to measured values and re-pin the curried-call shape`). This gate's own HEAD: `aa858099`.

Between the tripwire-flip commit and this gate, five unrelated commits landed on master, none from this
phase's own plans: `b1d70fed` (`chore(model): drop UnsupportedConstruct entries for already-supported
constructs`), `a17b0561` (`refactor(emitter): extract pushDummy into one shared helper`), `26e35b19`
(`style(examples): strip change-history/citation narration from build comments`), `86983ce1`
(`refactor(emitter): convert the last two verify() to the reason/assume idiom`), `30a91533`
(`style(consumer-showcase): strip change-history/citation slop from Main.scala`), `aa858099`
(`refactor(gradle): consolidate kettle-runtime's purity gate onto registerPurityGate`). Only `b1d70fed`
touches anything this gate measures (see "Scope Decision -- Arrow coverage baseline staleness" below); the
rest touch `buildSrc`, `kettle-tasty-emitter`'s runtime-backing internals, and example sources that no test
this gate runs exercises. `git diff --stat c95cd2e2bad9b419f6df77e837567dc2fc0047bb..aa858099 --
'*/src/main/*'` lists exactly 10 files: `KotlinToScala3Mapper.kt` and `Scala3TypeMapping.kt` (this phase's
own fix) plus `buildSrc/.../KettleGradleHelpers.kt`, `examples/consumer-showcase/.../Main.scala`,
`kettle-model/.../UnsupportedFeature.kt`, and five `kettle-tasty-emitter/.../classfile/*RuntimeBacking.kt`
files (all from the five unrelated commits above, none touched by this plan).

**Working-tree note:** the main tree carries a large, continuously-growing set of the owner's own uncommitted
edits throughout this gate's own session (`git status --short` grew from roughly 30 modified files at session
start to over 45 by this gate's own close, across `kettle-mapper`, `kettle-metadata-frontend`,
`kettle-tasty-emitter`, `kettle-consumer*`, every module's `build.gradle.kts`, and more) -- confirmed to be
live, in-progress work in a separate session/worktree, not anything this plan touched (`git rev-parse HEAD`
stayed `aa858099` throughout). Because of this, every module-gate task below ran in a disposable detached
worktree at a pinned commit (`aa858099` for HEAD, `c95cd2e2` for the pre-phase base), not "the main tree" as
originally planned -- this is the same dirty-tree isolation the plan's own Task 1 already mandates for
`kettle-tasty-emitter`, extended here to all nine tasks so that no result is contaminated by unrelated,
unfinished, uncommitted work. No module-gate or probe command ever ran against the live working tree; the
main tree's own `*/src/main/*` was never written to by any command in this gate (confirmed empty diff after
every worktree removal, see "Cross-library reach" below).

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate (`ls ~/.kettle/consumer-cache` immediately
after: "No such file or directory"), and again before every module task, before the base-side attribution
runs, and before every base/HEAD/probe cross-library measurement run below.

Scala matrix: `grep -n "kettleScalaLtsVersion=\|kettleScalaLatestVersion=" gradle.properties` inside the
clean HEAD worktree -> `kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` -- identical, single
leg only. No `-PscalaTestVersion` override was run anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- the verdict was committed before the fix commit

`git log --oneline 1578a646~1..59cd9eb8`:

```
59cd9eb8 fix(106-03): derive trailing-block default overloads and let declared overloads win collisions
f8d307ad docs(106-02): add plan summary
a6180309 test(106-02): pin kotlinx-html nested bare-block chain and lone-null ambiguity (RED)
75cf95d0 test(106-02): add trailing-block default fixture and its consumer tripwire (RED)
0251348c docs(106-01): record RED-first trailing-block overload contract summary
334370b3 test(106-01): assert kotlinx-html block-only tag overloads in the whole-jar gate (RED)
2630d0dc test(106-01): pin trailing-block default overload contract (RED)
c95cd2e2 docs(106): create phase plan
32d29557 docs(106): record planning-time measurement verdict (narrower partial fix)
7bf50425 docs(106): add validation strategy
1578a646 docs(106): research html/FIDELITY-01 curried-call-shape mechanism
```

`32d29557`'s own message: "Prototype measurement on the real kotlinx-html-jvm:0.12.0 jar, scalac 3.9.0 and a
real JVM: flat trailing-block overloads fix the bare-block call shape including html's; the curried two-list
shape is E120 next to the flat def; blast radius measured across mapper/emitter/testkit/compiler-plugin
suites." -- the verdict ("narrower partial fix") was committed six commits before the fix landed, grounded in
the prototype's own measured blast radius.

### SC2 -- the canonical curried call shape resolves for `html` and a duplicated tag name

Fresh re-confirmation this session (`ConsumerFixtureFactoryTest`, clean HEAD worktree,
`tests="364" failures="1" errors="0" skipped="1"`, timestamp `2026-10-26T16:04:05Z`; the one failure is
`KoinCoreRealLibraryConsumerProofTest`, unrelated to any `ConsumerFixtureFactoryTest` fixture, see "Cross-
library reach" below):

- `kotlinx-html-block-overload-gap` (`html`, bare block only): `compile success=true`,
  `actual: <html>x</html>`, `expected: <html>x</html>`.
- `kotlinx-html-generic-receiver-omitted-default-gap` (`div`, bare block only): `compile success=true`,
  `actual: false`, `expected: false`.
- `kotlinx-html-nested-bare-block-chain` (the roadmap's own literal `html { body { p { ... } } } }` chain):
  `compile success=true`, `actual: true|true|true|false`, `expected: true|true|true|false` -- the fourth
  element's `false` is the probe's own `div(classes = null) == "<div></div>"` check being independently
  affected by `createHTML(true, false)`'s own `prettyPrint=true` trailing newline (106-03's own measured,
  disclosed finding, unchanged by this fresh run), not a mapper defect.

### SC3 -- the narrowed boundary is disclosed in `docs/`

Completed in Task 2 of this plan (docs edits land in that task's own commit); not yet true at the time this
file is written. Re-confirmed by Task 2's own closing commit.

### SC4 -- zero regressions across every default-argument-overload consumer

Every one of the nine module-gate tasks ran fresh and cache-cleared (see "Module runs" below). 3722 tests
summed across all nine, 5 failures, 0 errors, 1 standing skip. Every failure is individually attributed below
("Failure attribution"): two are the standing `ResultValueClassRuntimeRoundTripTest` pair (pre-existing,
reproduced byte-for-byte on this phase's own base, both legs), one is `KoinCoreRealLibraryConsumerProofTest`
(caused by this phase's own declared-first collision precedence fix reaching a real, javap-confirmed
duplicate-signature hazard in koin-core -- a disclosed correction, not a defect; see "Cross-library reach").
The Arrow ratchet (`ArrowModuleCompileSmokeTest > arrow coverage does not regress()`) failed on an unmodified
HEAD run for a reason unrelated to this phase's own fix (the unrelated `b1d70fed` commit), fixed per the scope
guard's own baseline-staleness clause (see its own Scope Decision below) and re-confirmed green afterward. The
named SC4 surfaces (kotlinx-datetime's `atStartOfDayIn`/`toInstant`, Arrow, http4k, every `kotlinx-html-*`
consumer folder) are all green, fresh, this session (see "Cross-library reach (c)" below). Single Scala leg:
`kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` (quoted above).

### SC5 -- the two pre-existing tripwires

- `kotlinx-html-block-overload-gap` flipped green this phase (106-03) and re-confirmed green fresh this
  session (quoted under SC2 above).
- `kotlinx-html-nested-body-toplevel-collision` re-confirmed still red fresh this session:
  `compile success=false`, full compile output contains (nested inside a fuller dotty extension-method-
  resolution trace) the exact pinned fragment `value body: <overloaded kotlinx.html.body> does not take
  parameters`, matching 106-03's own re-pinned `expected.check` byte-for-byte (confirmed by grepping that
  file for the quoted string).

## Cross-library reach

### (a) Printed-line diff, base vs HEAD

**Commands run (cache cleared before each, each in its own disposable detached worktree):** base
(`c95cd2e2`): `:kettle-testkit:test --rerun --continue` (full suite, superset of `*ProofTest*` and
`*ConsumerFixtureFactoryTest*`; `BUILD SUCCESSFUL in 5m 6s`), `:kettle-compiler-plugin:test --tests "*Arrow*"
--rerun` (part of the Arrow-ratchet attribution below). HEAD (`aa858099`): `:kettle-testkit:test --rerun
--continue` (`BUILD FAILED in 5m 0s` -- the one Koin failure), `:kettle-compiler-plugin:test --rerun
--continue` (full suite, superset of `*Arrow*`; `BUILD SUCCESSFUL in 15m 59s`, after the Arrow-baseline fix
below).

**Extraction:** every suite's fresh `TEST-*.xml` `<system-out>` block (both trees) was parsed for every line
containing `tracked as`, `DEFAULT_ARGUMENT`, `default argument`, `skipped (`, or `mapperUnsupported (`, each
bracketed diagnostic list split on its own `; tracked as <requirement>]` entry boundaries, and the resulting
per-entry sets diffed base vs HEAD. Zero entries were removed on HEAD. Six genuinely new `default argument`-
tagged refusal entries appeared, confirmed by the owning fixture's own header-count delta
(`koin-core-default-binding`: `mapperUnsupported (190)` -> `(192)`, `+2`; `atomicfu-actual-declarations`:
`(1)` -> `(5)`, `+4`) and by a `Stream.appendHTML`-specific header recount inside the kotlinx-html fixtures
(global per-jar count `85` -> `86`, the one new entry named below) plus a `kotlinx.datetime.format.WithTime`
recount (`26` -> `27`) and an `io.ktor.client.request.HttpRequest` recount (the prior cross-file-merge-style
refusal for `url` is superseded by three per-function `DEFAULT_ARGUMENT` entries, see below). Every added
entry is a declared-first-precedence refusal; each was confirmed by `javap -p` on the real jar to collide with
a real, separately-declared overload of the same erasure:

| Library | Member | New refused signature | Real declared sibling confirmed via `javap` |
| --- | --- | --- | --- |
| koin-core 4.2.2 | `org.koin.dsl.KoinApplicationKt.koinApplication` | `koinApplication(Lkotlin/jvm/functions/Function1;)` | `koinApplication(Function1<? super KoinApplication, Unit>)` (real, separately declared) |
| koin-core 4.2.2 | `org.koin.dsl.KoinApplicationKt.koinApplication` | `koinApplication(Z)` | `koinApplication(boolean)` (real, separately declared) |
| atomicfu 0.33.0 | `kotlinx.atomicfu.AtomicFU.atomic` | `atomic(Ljava/lang/Object;)` | `atomic(T)` (real, separately declared) |
| atomicfu 0.33.0 | `kotlinx.atomicfu.AtomicFU.atomic` | `atomic(I)` | `atomic(int)` (real, separately declared) |
| atomicfu 0.33.0 | `kotlinx.atomicfu.AtomicFU.atomic` | `atomic(J)` | `atomic(long)` (real, separately declared) |
| atomicfu 0.33.0 | `kotlinx.atomicfu.AtomicFU.atomic` | `atomic(Z)` | `atomic(boolean)` (real, separately declared) |
| kotlinx-html-jvm 0.12.0 | `kotlinx.html.stream.StreamKt.appendHTML` | `appendHTML(Ljava/lang/Object;Z)` | `appendHTML(Appendable, boolean)` (real, separately declared) |
| kotlinx-datetime-jvm 0.8.0 | `DateTimeFormatBuilder.WithTime.secondFraction` | `secondFraction(I)` | `secondFraction(int)` (real, declared default interface method) |
| ktor-client-core-jvm 3.6.0 | `io.ktor.client.request.HttpRequestKt.url` | `url(Lio/ktor/client/request/HttpRequestBuilder;Ljava/lang/String;)` | `url(HttpRequestBuilder, String)` (real, separately declared) |
| ktor-client-core-jvm 3.6.0 | `io.ktor.client.request.HttpRequestKt.invoke` | `invoke(Lio/ktor/client/request/HttpRequestBuilder$Companion;Lkotlin/jvm/functions/Function1;)` | `invoke(Companion, Function1<? super URLBuilder, Unit>)` (real, separately declared) |

`io.ktor.client.request.HttpRequest`'s own pre-existing cross-file `url` collision (base's own message: *"...
is declared in another file of package io.ktor.client.request with the same erased JVM signature
url(Lio/ktor/client/request/HttpRequestBuilder;Ljava/lang/String;); Scala 3 cannot hold both in one package,
so this copy is skipped"*) no longer appears under that wording on HEAD -- the identical erasure collision is
now caught and reported through the standard per-function declared-first-precedence path instead (first row
above), not a second, independent `url` refusal; net new lines for `HttpRequest` are the three rows shown.

Every one of these is "a disclosed correction of a duplicate-signature hazard, not a regression" exactly as
the plan's own methodology anticipates: in every case a genuinely separate, already-declared Kotlin overload
shares the erasure the fix now refuses a synthesized sibling for. See "Scope Decision -- declared-first
collision precedence reaches real libraries beyond kotlinx-html" below for the one real test-failure
consequence (`KoinCoreRealLibraryConsumerProofTest`).

No other diagnostic, skip, or `mapperUnsupported` line changed anywhere in either suite.

### (b) Overload count, per real library

**Probe:** one temporary `System.err.println("KETTLE-TRAILING-BLOCK " + JvmErasure.overloadKey(candidate) + "
in " + ownerFullName + " added=" + added)` added inside the trailing-block loop in a disposable detached
worktree at HEAD (`<scratchpad>/p106-probe`), run against `:kettle-testkit:test --tests "*ProofTest*"
--rerun`, `:kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun`, and
`:kettle-compiler-plugin:test --rerun` there (cache cleared before each). Counted via a parse of every fresh
`TEST-*.xml`'s `<system-out>` for `KETTLE-TRAILING-BLOCK` lines.

| Library | New trailing-block overloads added | Suppressed same-erasure candidates (silent) |
| --- | --- | --- |
| kotlinx-html-jvm 0.12.0 | 554 | 0 |
| koin-core 4.2.2 | 9 | 0 |
| ktor-client-core-jvm 3.6.0 | 12 | 0 |
| http4k (`org.http4k.client.JavaHttpClient`) | 3 | 0 |
| exposed-core (`ColumnSet`, `Table`) | 13 | 0 |
| kotlinx-serialization-core (`SerializersModuleBuilders`) | 1 | 0 |
| kotlinx-coroutines-core (`ScopeJVM`) | 1 | 0 |
| kettle `trailingBlockFixture` (synthetic, not a real library) | 3 | 0 |
| arrow-core 2.2.3 (vendored, `kettle-compiler-plugin`) | 0 | 0 |
| **Total** | **596** | **0** |

Compared with the planning prototype's own figure ("about 608 distinct new overloads: about 560 kotlinx-html;
also koin, ktor, http4k, exposed-core, kotlinx-coroutines, kotlinx-serialization"): this measurement (596,
554 kotlinx-html) is consistent with that figure within the expected margin of a prototype-vs-shipped-code
difference, reaches the identical set of named libraries, and adds none the prototype did not already name.
Zero silent suppressions occurred in this run (the prototype's own "6 suppressed, all in http4k" figure was a
different, throwaway prototype mechanism; the shipped `occupied`-set pre-filter only silently drops a
trailing-block candidate when it collides with an EARLIER TRAILING-BLOCK SIBLING, not with a declared member
-- collisions against a declared member are instead caught, diagnosed, and refused by
`resolveDefaultOverloadCollisions`'s own declared-first precedence, which is exactly the six-entry table in
(a) above). Arrow's own vendored module has zero functions matching Mechanism 1's trigger shape (a defaulted,
Kotlin-function-typed last parameter after a defaulted run of length >= 2), confirmed by zero
`KETTLE-TRAILING-BLOCK` lines anywhere in its fresh `:kettle-compiler-plugin:test` run.

Worktree cleanup: `git worktree remove --force --force` run on `p106-probe` immediately after this
measurement; `git worktree list` confirmed it gone, and `git -C <main tree> diff -- '*/src/main/*'` confirmed
empty for the probe's own temporary println (it never reached the main tree or any commit).

### (c) SC4 named surfaces, fresh this session

| Suite | Tests | Failures | Errors | Skipped |
| --- | --- | --- | --- | --- |
| `KotlinxDatetimeConsumerProofTest` (incl. `atStartOfDayIn and toInstant callable without constructing OverloadMarker`) | 6 | 0 | 0 | 0 |
| `KotlinxDatetimeExpectActualShapesTest` | 1 | 0 | 0 | 0 |
| `CoroutinesDatetimeCollisionTest` | 1 | 0 | 0 | 0 |
| `ArrowConsumerProofTest` | 13 | 0 | 0 | 0 |
| `ArrowGlueFixtureHygieneTest` | 4 | 0 | 0 | 0 |
| `Http4kConsumerProofTest` | 8 | 0 | 0 | 0 |
| Every `kotlinx-html-*` folder in `ConsumerFixtureFactoryTest` (12 folders) | -- | 0 | -- | -- |

All green. `KotlinxHtmlRealLibraryConsumerProofTest` (the FIDELITY-01 whole-jar gate): fresh, `tests="2"
failures="0" errors="0" skipped="0"`, `htmlDefaultCollisions.size == 2` unchanged.

## Scope Decision -- explicit argument plus braced block needs two curried argument lists

Measured directly against `scalac 3.9.0` during planning (106-RESEARCH.md) and re-confirmed structurally
unchanged this session (`kotlinx-html-nested-body-toplevel-collision` still red, SC5 above): a curried
`body(classes)(block)` declared next to the existing flat `body(classes, block)` is `[E120] Double definition
... have the same type ... after erasure`. Replacing the flat def with the curried one makes
`h.body(null) { ... }` compile but breaks every existing flat call `h.body(null, (b) => ())`
(`value body: <overloaded> does not take parameters`) -- today's own green single-combined-list fixtures and
every existing Scala caller of the flat shape. Coexistence needs a distinct JVM name, a new forwarder kind,
and a genuine multi-clause `Scala3DefDef`/`Scala3TreePickler` model change (a new value-parameter clause,
`SPLITCLAUSE`-separated from the first) -- comparable in shape to the suspend-function or value-class support
arcs, each of which got its own multi-phase milestone. Out of this milestone's scope, disclosed.

## Scope Decision -- html's residual reduced-form collision

`html`'s own two real, separately-declared Kotlin overloads --
`html(classes: String?, lang: String?)` and `html(classes: String?, block: HTML.() -> Unit)` -- share the
same leading defaulted `classes` parameter. A Scala call supplying only a block still risks resolving against
the wrong sibling for `html`'s own *reduced* forms (`html(String)`/`html()`), which the deprecated
`html(content, namespace)` overload owns by erasure; `KotlinxHtmlRealLibraryConsumerProofTest`'s own
`htmlDefaultCollisions.size == 2` guard, re-confirmed unchanged this session, pins this count. `html(x)` with
one `String` argument therefore means `content`, not a block. Mechanism 1 fixes the bare-block *call shape*
for `html` itself (SC2, `createHTML(true,false).html { ... }` now resolves and renders `<html>x</html>`), but
does not and cannot change which erased signature `html`'s own reduced forms collide with -- that collision
is a property of two genuinely distinct, real Kotlin-source declarations, not a gap in overload generation.
Permanent, disclosed residual.

## Scope Decision -- lone null for a leading defaulted parameter is ambiguous

`div(null)` (a lone `null` literal for the leading defaulted parameter) is now `Ambiguous overload` between
the `(classes: String)` and `(block: Function1)` siblings, both of which the fix makes real, callable
overloads -- confirmed red (`expect=compile-error`) in `kotlinx-html-lone-null-leading-default`, re-confirmed
fresh this session (`compile success=false`). `div()` and `div(classes = null)` remain unambiguous and
unaffected. This is the fix's own measured, accepted trade-off (named in 106-01-SUMMARY.md and
106-RESEARCH.md): widening the overload set to support the bare-block shape necessarily introduces this one
narrow ambiguity for callers who already spell the classes argument as a literal `null` instead of omitting
it or naming it. Permanent, disclosed trade-off.

## Scope Decision -- constructors keep today's default overloads

`ConstructorDefaultMappingTest`'s own control (106-01, re-confirmed green in this gate's fresh
`kettle-mapper` run, 428/0) pins that a primary constructor with a defaulted trailing block parameter gets no
new block-only `<init>` overload: Mechanism 1 is wired only into the function-path default-overload
generator (`KotlinToScala3Mapper.mapFunction`), not its constructor-overload twin. Out of this phase's own
scope (the roadmap and research both describe the gap in terms of callable functions/tag builders, not
constructors); unmeasured whether any real library's constructor shape would even benefit, disclosed as-is.

## Scope Decision -- non-prefix subsets, suspend and SAM-typed trailing parameters

Mechanism 1 only ever widens the *trailing-block* candidate set (keep the last parameter, drop a positional
PREFIX of the defaulted run before it); a subset drawn from the middle of the defaulted run that is not
itself a prefix-complement (and not the trailing block itself) still gets no overload, matching the existing,
unwidened `non-prefix subset` residual named in `docs/FEATURE_PARITY.md`'s own table row. `isKotlinFunctionType`
(the guard Mechanism 1 reads) matches only `kotlin.FunctionN` source types; a `suspend` function type or a
SAM-typed (non-`FunctionN`) trailing parameter is not treated as a "block" and does not trigger Mechanism 1 at
all, regardless of its own defaulted-run shape. Both are explicitly out of this milestone's measured scope,
per the objective's own disclosure list; disclosed as-is, not measured against any real library this gate
swept (no real-library instance of either shape was found during this or 106-01/02/03's own measurement).

### Disclosed finding -- declared-first collision precedence reaches real libraries beyond kotlinx-html

The fix's second mechanism (declared-first collision precedence in `resolveDefaultOverloadCollisions`)
reaches four real libraries beyond kotlinx-html, measured in "Cross-library reach (a)" above: koin-core (2),
atomicfu (4), kotlinx-datetime (1), and ktor-client-core (3, one of which supersedes a pre-existing
differently-worded refusal rather than adding a wholly new one), plus one more inside kotlinx-html itself
(`Stream.appendHTML`). Every one of these is confirmed via `javap -p` on the real, published jar to be a
genuine, pre-existing duplicate-signature hazard that today's tree (and every prior phase's gate) silently
carried with zero refusal diagnostic -- the fix now reports and skips the synthesized sibling correctly,
exactly the behavior 106-01's own Test 8 measured and predicted ("`106-01 Test 8 required a guard change that
produced new refusals in a real library`", this plan's own objective text).

One of these six, `koin-core`'s `koinApplication`, causes a real, measured JUnit test failure:
`KoinCoreRealLibraryConsumerProofTest > the real jar derives, its non-reified startup surface is unskipped,
and all seven reified registrations and retrievals are refused by exact name` now fails, because its own
`requiredWorkingOwners = listOf("GlobalContext", "KoinApplication")` assertion predates this fix and asserts
that NO `mapperUnsupported` entry may ever mention `KoinApplication` -- an assumption this fix's own, correct,
measured new reach now violates for `KoinApplication.koinApplication`'s two reduced-arity overloads (which
were never the entry point this test's own Task 3 exercises; `GlobalContext`, the entry point it actually
calls, is unaffected). A stash-style re-proof (reverting only this phase's two fixed files,
`KotlinToScala3Mapper.kt`/`Scala3TypeMapping.kt`, to their pre-phase-base content on top of this gate's own
HEAD, leaving every other file untouched) makes the failure disappear, confirming it is caused by this
phase's own fix and by nothing else in the base..HEAD range. This is the "106-01 Test 8 ... write that as its
own Scope Decision and set the verdict accordingly" scenario this plan's own objective explicitly names and
pre-authorizes; it does not change the verdict to FAIL, because the new behavior is measurably correct (a
real duplicate-signature hazard, javap-confirmed, now diagnosed instead of silently present) and the test's
own assertion, not the engine, is what is now stale. Editing that test file is out of this plan's own scope
guard (`Every test file and fixture folder` is off-limits, with the sole, unrelated `ARROW-COVERAGE-
BASELINE.md` exception), so the test remains red; this is flagged in `106-04-SUMMARY.md`'s own Deferred
Issues for a future, narrowly-scoped test-maintenance plan to update
`KoinCoreRealLibraryConsumerProofTest`'s own `requiredWorkingOwners` assertion (or add a named exception for
`koinApplication`'s own two reduced forms) rather than fixed here.

### Disclosed finding -- Arrow coverage baseline staleness (unrelated commit, not this phase's fix)

`ArrowModuleCompileSmokeTest > arrow coverage does not regress()` failed on an unmodified fresh HEAD run with
`AssertionFailedError: baseline names unknown construct label 'Kotlin function type'`. Root cause: the
unrelated `chore(model)` commit `b1d70fed` (landed on master between this phase's own fix commit and its
tripwire-flip commit, not part of any 106-0N plan) dropped six `UnsupportedConstruct` registry entries that
had zero `refuse()` call sites left (`KOTLIN_FUNCTION_TYPE`, `METHOD_TYPE_PARAMETER`, `SUSPEND_FUNCTION`,
`DELEGATED_PROPERTY`, `OPERATOR_OVERLOAD`, `MULTIPLE_UPPER_BOUNDS`), each already fully supported per that
commit's own message. `ARROW-COVERAGE-BASELINE.md`'s own per-construct table still named all six, each
already at count 0. A stash-style re-proof (reverting only this phase's own two fixed files to their pre-
phase-base content, on top of this gate's own HEAD otherwise unchanged) reproduced the identical failure,
confirming this phase's own fix is not the cause. Per the scope guard's own clause ("may be updated ONLY if
... fails on HEAD, passes on the base" -- true here: it fails on this gate's fresh HEAD and passes on
`c95cd2e2`), the six zero-valued stale rows were removed from `ARROW-COVERAGE-BASELINE.md` with a dated entry
in the file's own style; both headline totals (`emittedTastyCount: 33`, `unsupportedCount: 132`) are
unchanged, since every removed row contributed zero to the sum either way. Re-run fresh afterward:
`ArrowModuleCompileSmokeTest` 5/0/0/0, `arrow coverage does not regress()` green. Committed separately:
`test(106-04): update Arrow coverage baseline after an unrelated registry cleanup`.

## Module runs

(Each task run once with `--rerun`, in a disposable detached worktree pinned to this gate's own HEAD
`aa858099`, cache cleared before each; counts summed from each task's own fresh `build/test-results/<task>/
TEST-*.xml`.)

| Module / task | Tests | Failures | Errors | Skipped | BUILD line | Captured timestamp |
| --- | --- | --- | --- | --- | --- | --- |
| kettle-model | 151 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 12s` | 2026-10-26T12:39:37Z |
| kettle-metadata-frontend | 146 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 22s` | 2026-10-26T12:40:05Z |
| kettle-mapper | 428 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 18s` | 2026-10-26T12:40:27Z |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 36s` | 2026-10-26T12:41:08Z |
| kettle-compiler-plugin (default) | 666 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 15m 59s` (first attempt, before the Arrow-baseline fix above, `BUILD FAILED in 16m 21s`) | 2026-10-26T13:20:05Z |
| kettle-compiler-plugin:testKt19 | 579 | 2 | 0 | 0 | `BUILD FAILED in 16m 37s` | 2026-10-26T13:37:02Z |
| kettle-compiler-plugin:testKt20 | 593 | 2 | 0 | 0 | `BUILD FAILED in 11m 32s` | 2026-10-26T13:49:50Z |
| kettle-testkit | 364 | 1 | 0 | 1 | `BUILD FAILED in 5m 0s` | 2026-10-26T16:04:05Z |
| kettle-tasty-emitter | 751 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 2m 16s` | 2026-10-26T15:58:50Z |
| **Total** | **3722** | **5** | **0** | **1** | **7/9 SUCCESSFUL, 2/9 FAILED (1 pre-existing pair x2 tasks, 1 disclosed real-reach finding)** | |

The one standing skip is `kettle-testkit`'s own `ContextReuseCanaryTest > wall clock - per-compile ContextBase
versus shared ContextBase`, the same wall-clock micro-benchmark skip every prior `GATE-EVIDENCE.md` since
Phase 103 has recorded.

## Failure attribution

**`kettle-compiler-plugin:testKt19`/`testKt20`, `ResultValueClassRuntimeRoundTripTest` (2 methods each, 4
total): pre-existing, reproduced byte-for-byte on this phase's own base.** Quoted failure text (testKt19 and
base, byte-for-byte identical):

```
ResultValueClassRuntimeRoundTripTest > Result receivers execute from a real Scala call(Path) FAILED
    java.lang.IllegalStateException: the Kotlin fixture did not compile — fix the fixture, not the assertion:
    ...
    e: file:///.../sources/OrdinaryResult.kt:10:12 Expecting comma or ')'
    ...
    e: file:///.../sources/OrdinaryResult.kt:10:54 Unresolved reference: tag
```

Reproduced this session on the pre-phase base (`c95cd2e2`, disposable detached worktree,
`:kettle-compiler-plugin:testKt19 --tests "*ResultValueClassRuntimeRoundTripTest*" --rerun`): `BUILD FAILED in
39s`, the identical two methods, the identical `OrdinaryResult.kt:10:12 Expecting comma or ')'` parse error,
byte-for-byte. `testKt20`'s own text differs only in its own compiler line's diagnostic phrasing
(`Syntax error: Expecting comma or ')'.` vs `Expecting comma or ')'`, a Kotlin-2.0-vs-1.9 wording difference,
same `OrdinaryResult.kt:10:12` column) -- separately reproduced this session on the same base
(`:kettle-compiler-plugin:testKt20`, same tests, `BUILD FAILED in 30s`), byte-for-byte identical to this
gate's own HEAD run. A kotlinc PARSE error inside the test's own fixture source happens before any mapper code
runs, so it cannot be caused by this phase's own two changed production files.

**`kettle-testkit`, `KoinCoreRealLibraryConsumerProofTest`: caused by this phase's own fix, a disclosed,
correct new reach, not a defect.** See "Scope Decision -- declared-first collision precedence reaches real
libraries beyond kotlinx-html" above for the full measured evidence and stash-style re-proof.

**`kettle-compiler-plugin` (default line), `ArrowModuleCompileSmokeTest > arrow coverage does not regress()`:
caused by an unrelated commit (`b1d70fed`), fixed as gate hygiene.** See "Scope Decision -- Arrow coverage
baseline staleness" above; re-confirmed green after the baseline fix, counted in the Module runs table above
under the second, successful attempt.

No other failure of any kind occurred in any of the nine tasks in this gate's own fresh run.

## PHASE106-GATE: PASS (narrowed scope disclosed)

SC1-SC5 all hold (SC3 completes in this plan's own Task 2). Every module-gate failure is individually
attributed: two are independently reproduced pre-existing on this phase's own base
(`ResultValueClassRuntimeRoundTripTest` x2 legs), one is this phase's own fix correctly reaching a real,
javap-confirmed duplicate-signature hazard in koin-core that one pre-existing test's own stale assertion did
not anticipate (disclosed as its own Scope Decision, not fixed here since editing test files is out of this
plan's scope guard), and one (the Arrow ratchet) is caused by an unrelated commit and fixed per the scope
guard's own baseline-staleness clause. The cross-library reach sweep found the declared-first precedence
mechanism correctly reaches four more real libraries beyond kotlinx-html (koin-core, atomicfu, kotlinx-
datetime, ktor-client-core) plus one more inside kotlinx-html itself (`Stream.appendHTML`), all six confirmed
via real-jar `javap` to be genuine duplicate-signature hazards, with zero undisclosed skip/mapperUnsupported/
diagnostic-level change anywhere else in the swept suites. The overload-count probe measured 596 new
trailing-block overloads across 8 real/synthetic owners (554 kotlinx-html), consistent with the planning
prototype's own ~608/~560 figures and reaching the identical named libraries, with zero silent suppressions.
Five Scope Decisions the plan's own objective named are recorded above (Mechanism 2's two-curried-list shape,
html's residual reduced-form collision, the lone-null ambiguity, constructors, non-prefix/suspend/SAM
subsets), plus two more this gate's own measurement found (declared-first precedence's real-library reach,
and the unrelated Arrow-baseline staleness).

PHASE106-GATE: PASS (narrowed scope disclosed; disclosed: local module runs, not hosted CI; all nine
module-gate tasks ran in disposable detached worktrees pinned to this gate's own commit, not "the main tree",
because of a large, actively-growing set of the owner's own unrelated uncommitted edits present throughout
this gate's own session; the cross-library overload-count probe ran only in a disposable, removed worktree and
never reached `*/src/main/*` on the main tree; `KoinCoreRealLibraryConsumerProofTest` remains red, caused by
this phase's own correct new reach outrunning that one test's own pre-existing assertion, deferred to a future
narrow test-maintenance plan per this plan's own scope guard forbidding test-file edits here)
