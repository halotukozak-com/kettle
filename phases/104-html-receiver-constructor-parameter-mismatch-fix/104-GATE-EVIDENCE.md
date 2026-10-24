# Phase 104 gate evidence

Pre-phase base: `ae121d61c3da724247fa6809d1c446e928c30343` (104-01-SUMMARY.md's recorded base SHA, HEAD before
104-01's first commit). FIX_SHAs: `cd5c66fc` (metadata path, `MetadataTypeMapper.kt`/`KotlinDecls.kt`),
`364f3272` (IR path, `IrModuleExtractor.kt`). This gate's own HEAD: `dbb9ff0f`.

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run at the start of this gate, and again before each base/HEAD/probe
cross-library measurement run in Step 3. `ls ~/.kettle/consumer-cache` immediately after the first clear
returned "No such file or directory" -- every module run below, and every
`ConsumerFixtureFactoryTest`/`KotlinxHtmlRealLibraryConsumerProofTest`/`*ProofTest*` run cited, is a
genuinely fresh, cache-free derivation.

Scala matrix: `grep -n "kettleScalaLtsVersion=\|kettleScalaLatestVersion=" gradle.properties` ->
`kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No
`-PscalaTestVersion` override was run anywhere in this gate.

## Success criteria re-confirmation

### SC1 -- the exact root cause of the derived constructor parameter's type is confirmed by direct measurement

104-01's own RED evidence (quoted from `104-01-SUMMARY.md`, measured against the unmodified tree,
`kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.MetadataTypeMappingTest.xml` and
`kettle-compiler-plugin/build/test-results/test/TEST-dev.kettle.plugin.IrModuleExtractorTest.xml`): both
producer-side extractors dropped a star projection against a covariant/contravariant parameter to an empty
`typeArguments` list --

```
testcase name="a star projection against an unbounded covariant parameter keeps its slot as kotlin Any()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Any]> but was: <[]>"
testcase name="a star projection against a contravariant parameter keeps its slot as kotlin Nothing()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Nothing]> but was: <[]>"
testcase name="a star projection against an unbounded covariant parameter keeps its slot as kotlin Any on the IR path()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Any]> but was: <[]>"
testcase name="a star projection against a contravariant parameter keeps its slot as kotlin Nothing on the IR path()"
  failure message="org.opentest4j.AssertionFailedError: expected: <[kotlin.Nothing]> but was: <[]>"
```

Fresh GREEN re-confirmation this session, `kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.MetadataTypeMappingTest.xml`
(`tests="13" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T20:05:40.848Z`) -- all five
`StarProbe` cases present with no `<failure` entry, including both RED-flipped-to-GREEN cases quoted above.

The IR path's own default-line XML was superseded on disk by this gate's own later cross-library sweep (see
"Module runs" below for why Gradle's `Test` task replaces its result directory's contents per invocation), so
the literal PASSED method text is quoted from the same source file (`IrModuleExtractorTest.kt`) compiled and
run fresh this session on the `testKt19` line instead --
`kettle-compiler-plugin/build/test-results/testKt19/TEST-dev.kettle.plugin.IrModuleExtractorTest.xml`
(`tests="48" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T20:23:44.286Z`):

```
testcase name="a star projection against an unbounded covariant parameter keeps its slot as kotlin Any on the IR path()"
testcase name="a star projection against a contravariant parameter keeps its slot as kotlin Nothing on the IR path()"
```

both present with no `<failure` entry. The default (non-line-pinned) `:kettle-compiler-plugin:test` run
earlier in this same session (666 tests, 0 failures, 0 errors, timestamp `2026-10-24T20:18:56.169Z` -- see
Module runs) already covered the identical assertions on the default Kotlin line before its own result
directory was reused by the later targeted sweep.

`DifferentialEquivalenceTest` (the IR-vs-metadata parity harness), fresh this session,
`kettle-compiler-plugin/build/test-results/testKt19/TEST-dev.kettle.plugin.DifferentialEquivalenceTest.xml`
(`tests="5" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T20:21:27.034Z`): all five methods
present and green --

```
testcase name="the metadata path reports zero diagnostics on the clean core fixture()"
testcase name="the IR oracle and the metadata front-end produce structurally equal KModules for the same compile()"
testcase name="per-construct attribution -- each of the five locked rung-3 constructs matches independently()"
testcase name="falsifiability control -- perturbing one field of the metadata module surfaces exactly one named divergence()"
testcase name="MEASURED DIVERGENCE, routed to v1_5 -- the IR oracle still groups multifile parts per source file()"
```

(the fifth is a pre-existing, already-routed-to-v1.5 finding, unrelated to this phase, and stays green as a
control.)

### SC2 -- a RED-first regression fixture fails before the fix and compiles + executes correctly after it

104-01's own measured pre-fix compile error for `kotlinx-html-direct-html-receiver-body` (quoted from
`104-01-SUMMARY.md`, real scalac output against the real, unmodified `kotlinx-html-jvm:0.12.0` jar):

```
-- [E007] Type Mismatch Error: .../DirectHtmlReceiverProbe.scala:8:64
  |                         Found:    (tc : kotlinx.html.TagConsumer[String])
  |                         Required: kotlinx.html.TagConsumer
```

Fresh GREEN re-confirmation this session, `kettle-testkit/build/test-results/test/TEST-dev.kettle.testkit.fixture.ConsumerFixtureFactoryTest.xml`
(`tests="94" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T21:01:56.849Z`) -- the fixture
compiles and executes:

```
testcase name="kotlinx-html-direct-html-receiver-body -- a directly-constructed HTML receiver built from a real TagConsumer[String] reaches body and renders its content, because the constructor's star-projected TagConsumer parameter derives as an applied TagConsumer[Any] that a covariant TagConsumer[String] satisfies"
```

with no `<failure` entry. 104-01/104-03's own RED source (`DirectHtmlReceiverProbe.scala`) is byte-identical
across the RED (104-01) and GREEN (104-03) commits per `104-03-SUMMARY.md`'s own confirmation (`git diff
201720ae HEAD` empty), so the RED commit itself stands as the valid pre-fix half -- no revert-based RED
re-check was repeated in this closing gate.

### SC3 -- a real Scala 3 consumer reaches `body` via a directly-constructed `HTML` receiver end to end

Single Scala leg today: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` in `gradle.properties`
(quoted above) -- the one leg that exists is the one exercised below, and it passes.

Fresh, cache-cleared `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun --continue`
this session (same run quoted under SC2): the fixture's measured `actual:`/`expected:` system-out lines --

```
[kotlinx-html-direct-html-receiver-body] actual: true
[kotlinx-html-direct-html-receiver-body] expected: true
```

-- a directly-constructed `kotlinx.html.HTML` built from a real `TagConsumer[String]` compiles under
`-Werror` and executes on a real JVM, rendering its content (`rendered.contains("<body>Hi</body>")` ==
`true`), against the real published jar. The generality probe (`core-star-projected-parameter`, plain
coreFixture, not kotlinx-html) measured in the same run:

```
[core-star-projected-parameter] actual: 1|2
[core-star-projected-parameter] expected: 1|2
```

-- a real `Crate[String]` (covariant) and `Sink[String]` (contravariant) are both accepted by `StarProbe`'s
star-projected parameters, confirming the fix generalizes beyond kotlinx-html on the same real JVM. 104-01's
own plain-JVM lifecycle probe (no Kettle code, quoted in `104-01-SUMMARY.md`) already confirmed a
directly-constructed `HTML` + `body` renders correctly with no extra lifecycle call needed, for this shape --
this gate's own measured `true`/`1|2` values match that earlier finding and 104-03's own predictions exactly,
with no second, distinct gap found on either fixture (confirmed again this session).

### SC4 -- a fresh run of the existing kotlinx-html consumer-proof suite and the broader generic-constructor-parameter test coverage shows zero regressions

All 9 module-gate task rows are fully green in this session's fresh run (see Module runs below) -- 2533
tests summed across the 7 default-line modules (model/metadata-frontend/mapper/consumer/compiler-plugin/
testkit/tasty-emitter) plus 1172 tests summed across testKt19+testKt20, for a combined 3705 tests, 0
failures, 0 errors outside the four testKt19/testKt20 pre-existing `ResultValueClassRuntimeRoundTripTest`
failures (the `testKt19` pair independently reproduced byte-for-byte on the pre-phase base this session; the
identical `testKt20` pair is the same Kotlin-line-independent fixture-parse mechanism, already confirmed
pre-existing via 104-02's own stash-based check -- see Failure attribution), 1 pre-existing standing skip
(`kettle-testkit`'s own `ContextReuseCanaryTest` wall-clock
micro-benchmark skip, the same one every `95`-through-`103`-`GATE-EVIDENCE.md` already recorded, unrelated to
this phase).

`KotlinxHtmlRealLibraryConsumerProofTest` (fresh, `tests="2" skipped="0" failures="0" errors="0"`, timestamp
`2026-10-24T21:07:05.624Z`): both methods PASSED, zero `$default`-skip or star-projection regression.

Every `kotlinx-html-*` fixture and every `core-*` fixture in `ConsumerFixtureFactoryTest` (fresh, `tests="94"
skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T21:01:56.849Z`): all PASSED, including the two
flipped fixtures (SC2/SC3 above) and every pre-existing `kotlinx-html-block-overload-gap`/
`kotlinx-html-nested-body-toplevel-collision`/`kotlinx-html-generic-receiver-omitted-default-gap`/
`kotlinx-html-hyphenated-facade-string-overload`/`kotlinx-html-generic-receiver-omitted-trailing-block`/
`kotlinx-html-nested-chain-generic-body-root`/`kotlinx-html-defaults-probe-boolean-args` tripwire still
passing with no new `<failure` entry beyond what each tripwire's own `description=` already names as its
still-open gap. `git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD --
kettle-testkit/src/test/resources/consumerFixtures/` confirms this directly: only the two fixtures this
phase flipped (`kotlinx-html-direct-html-receiver-body`, `core-star-projected-parameter`) appear in the
diff (31 insertions, 0 deletions, both brand-new folders) -- every other fixture folder is genuinely
byte-for-byte unchanged, not merely inferred from the pass count.

`GenericConstructorInferenceAcceptanceTest` (fresh, testKt19, `tests="4" skipped="0" failures="0"
errors="0"`, timestamp `2026-10-24T20:22:29.150Z`) and `InheritanceAndVarianceAcceptanceTest` (fresh,
testKt19, `tests="9" skipped="0" failures="0" errors="0"`, timestamp `2026-10-24T20:22:43.494Z`): both fully
green -- the broader generic-constructor-parameter/variance coverage this phase's SC4 names shows zero
regressions.

`ArrowConsumerProofTest` (fresh, `tests="13" skipped="0" failures="0" errors="0"`, timestamp
`2026-10-24T21:05:43.120Z`) and `ArrowModuleCompileSmokeTest` (fresh, `tests="5" skipped="0" failures="0"
errors="0"`, timestamp `2026-10-24T20:53:34.593Z` -- the ratchet's own `emittedTastyCount: 33`/
`unsupportedCount: 132` baseline values, confirmed unchanged against `ARROW-COVERAGE-BASELINE.md`'s own
committed numbers, re-verified fresh in this real closing gate, not merely cited from 104-02): both green, no
baseline edit needed.

`Http4kConsumerProofTest` (fresh, `tests="8" skipped="0" failures="0" errors="0"`, timestamp
`2026-10-24T21:06:21.735Z`) and `KotlinxDatetimeConsumerProofTest` (fresh, `tests="6" skipped="0"
failures="0" errors="0"`, timestamp `2026-10-24T21:06:57.253Z`): both green.

## Cross-library reach

The fix's own substitution rule (`KTypeRef.starProjectionSubstitute`) is a shared, pure helper called from
both producer paths against ANY star-projected covariant/contravariant reference, not only `HTML`'s
constructor -- so this check measures two things: (a) whether the fix silently changed any OTHER printed
skip/mapperUnsupported/diagnostic line anywhere, and (b) how many star slots the fix actually substitutes,
per real library, versus how many it still correctly drops.

### (a) Printed-line diff, base vs HEAD

**Commands run (cache cleared before each):** base worktree (`ae121d61`, disposable detached worktree,
removed after): `./gradlew :kettle-testkit:test --tests "*ProofTest*" --rerun --continue` (`BUILD SUCCESSFUL
in 2m 19s`) and `./gradlew :kettle-compiler-plugin:test --tests "*Arrow*" --rerun --continue` (`BUILD
SUCCESSFUL in 1m 47s`). HEAD (main tree, same two commands, cache cleared again first): `BUILD SUCCESSFUL in
2m 6s` and `BUILD SUCCESSFUL in 1m 50s` respectively.

**Extraction:** every suite's `<system-out>` block (30 `*ProofTest*` classes in `kettle-testkit` + 7
`*Arrow*`-tagged classes in `kettle-compiler-plugin`, 37 total) was captured verbatim from the fresh JUnit XML
on both trees, with only the random per-run temp-directory/absolute-path noise normalized away (`junit-NNNN`
placeholder), then every line matching `kettle: expected ...; skipped`, `mapperUnsupported...=[...]`, or
`d.skipped=[...]` was extracted, sorted, and diffed base vs HEAD per suite.

**Result: zero diagnostic-level differences in any of the 37 suites.** The only raw `diff` hits across all 37
system-out captures were, in every case, confirmed cosmetic/orthogonal, never a diagnostic line:

| File | What differs | Why |
| --- | --- | --- |
| `ActualTypeAliasConsumerProofTest`, `KotlinxSerializationJsonRealLibraryConsumerProofTest`, `MonomorphicActualTypeAliasConsumerProofTest` | the printed absolute fixture-jar path | base ran in a disposable worktree under a different filesystem path; cosmetic, not a diagnostic |
| `ConsumerJarProofTest` | a printed scalac temp-source-directory name | a fresh random tempdir per run (`kettle-scala-src<random>`); cosmetic, not a diagnostic |
| `CoreSurfaceProofTest` | the printed `patched=[...]`/`runtimeBacking.backed=[...]` coreFixture class inventory | HEAD's coreFixture (`Variance.kt`) carries 104-01's own `Labelled`/`Shelf`/`StarProbe` classes that do not exist on the pre-104-01 base; an expected consequence of 104-01 adding fixture use sites, not a skip/mapperUnsupported/diagnostic line and not caused by 104-02's fix itself |

**Verdict:** zero undisclosed cross-library behavior change at the skip/mapperUnsupported/diagnostic level.
No line was added or removed anywhere in the 37-suite sweep. This is itself a meaningful negative result: the
star-projection substitution changes whether a type ARGUMENT LIST carries a real substitute instead of being
silently dropped to zero arity -- invisible to these skip/mapperUnsupported counters either way, since
neither branch of `typeArgumentsOf`/`IrType.toKotlin` ever calls `diagnostics.skip` or records an
`UnsupportedFeature`. The fix's reach instead shows up only in (b) below: whether a star slot now resolves to
a real applied type argument a caller's concrete value can satisfy.

### (b) Substitution count, per real library

**Command:** one temporary probe, in a disposable detached worktree (`<scratchpad>/p104-probe`, removed
after, confirmed via `git worktree list` and `git diff -- '*/src/main/*'` both empty in the main tree
throughout): `println("KETTLE-STAR-SUBST ${target.name} slot=$index -> $substitute")` inside
`MetadataTypeMapper.typeArgumentsOf`'s substitution branch, and `println("KETTLE-STAR-KEPT-DROP
${target?.name}")` inside its all-or-nothing fallback branch, before `./gradlew :kettle-testkit:test --tests
"*ProofTest*" --rerun --continue` (cache cleared first, `BUILD SUCCESSFUL in 2m 27s`). Counted via `grep -rohE
"KETTLE-STAR-SUBST [^<]*|KETTLE-STAR-KEPT-DROP [^<]*"` against every `*ProofTest*` class's fresh
`<system-out>`, tabulated per real library by the outer classifier's own package prefix.

**Substituted (star slot kept as a real applied type argument instead of dropped):**

| Library | Substituted slots | Distinct outer classifiers | Top classifiers |
| --- | --- | --- | --- |
| kotlinx-html | 462 | 1 | `kotlinx/html/TagConsumer` (462, slot 0 -> `kotlin.Any`) |
| http4k | 72 | 2 | `org/http4k/lens/Lens` (48, slot 1 -> `kotlin.Any`), `org/http4k/lens/LensExtractor` (24, slot 1 -> `kotlin.Any`) |
| Arrow | 13 | 1 | `arrow/core/Option` (13, slot 0 -> `kotlin.Any`) |
| kotlinx-serialization-core | 12 | 2 | `kotlinx/serialization/SerializationStrategy` (8, -> `kotlin.Nothing`), `kotlinx/serialization/DeserializationStrategy` (4, -> `kotlin.Any`) |
| kotlinx-datetime | 10 | 1 | `kotlinx/datetime/internal/format/CachedFormatStructure` (10, -> `kotlin.Nothing`) |
| exposed-core | 8 | 2 | `org/jetbrains/exposed/v1/core/statements/Statement` (6, -> `kotlin.Any`), `UpdateBuilder` (2, -> `kotlin.Any`) |
| kettle coreFixture (`StarProbe`, the generality fixture itself, not a real library) | 4 | 2 | `kettle/core/Crate` (2, -> `kotlin.Any`), `kettle/core/Sink` (2, -> `kotlin.Nothing`) |
| **Total** | **581** | **11** | |

**Kept-drop (star slot still correctly dropped, no sound substitute exists for that slot):**

| Library | Kept-drop slots | Distinct outer classifiers | Top classifiers |
| --- | --- | --- | --- |
| exposed-core | 542 | 12 | `Column` (219, invariant), `Expression` (195, invariant), `IColumnType` (58), `AbstractQuery` (50, class-level F-bound, same shape 103-GATE-EVIDENCE.md already disclosed) |
| kotlin-stdlib (`kotlin`/`kotlin.*` target) | 234 | 8 | `kotlin/reflect/KClass` (114), `kotlin/reflect/KProperty` (81), `kotlin/Pair` (21), `kotlin/reflect/KFunction` (8) |
| unresolved (`target == null`: classpath-missing or built-in classifier the metadata path never resolves to a `KmClass`) | 138 | n/a | printed with no name since `target` itself is null |
| http4k | 128 | 3 | `RoutingHandler` (56), `RouteMatcher` (48), `BiDiPathLensSpec` (24) |
| kotlinx-serialization-core | 52 | 2 | `KSerializer` (49), `GeneratedSerializer` (3) |
| ktor-client-core | 34 | 7 | `HttpClientConfig` (14), `HttpClientEngineCapability` (5), `WebSocketExtension` (5) |
| koin-core | 24 | 4 | `InstanceFactory` (12), `SingleInstanceFactory`/`KoinDefinition`/`BeanDefinition` (4 each) |
| jackson-module-kotlin | 16 | 4 | `ValueClassUnboxConverter` (9), `ValueClassBoxConverter` (4) |
| Arrow | 13 | 1 | `arrow/core/raise/RaiseAccumulate` (13, invariant-typed accumulator) |
| kotlinx-collections-immutable | 11 | 3 | `PersistentHashSetBuilder` (7), `TrieNode` (×2 packages, 2 each) |
| kotlinx-datetime | 10 | 2 | `DateTimeFormat` (5), `FieldSpec` (5) |
| kettle coreFixture | 4 | 2 | `Shelf` (2, invariant, the pinned control), `Labelled` (2, explicitly-bounded covariant, the pinned control) |
| atomicfu | 1 | 1 | `AtomicRef` (1) |
| **Total** | **1207** | **50** (49 named + the unresolved bucket) | |

Every kept-drop classifier falls into one of this phase's own three named, already-measured Scope Decision
categories below (invariant, explicitly-bounded covariant, or `kotlin`/`kotlin.*`/unresolved) -- none is a new,
undisclosed residual. No kept-drop classifier is covariant-or-contravariant-and-bounded-only-by-`Any` (which
would indicate a bug in the substitution rule itself); every substituted classifier is genuinely covariant
(bounded only by `Any`, substituted as `kotlin.Any`) or contravariant (substituted as `kotlin.Nothing`),
matching the rule's own design exactly.

Clean-up: `git worktree remove --force --force` run on `p104-probe` immediately after this measurement;
`git worktree list` (confirmed showing only the main tree and the owner's own unrelated
`agent-aecb8e3ae47d30fce` worktree) and `git -C <main tree> diff -- '*/src/main/*'` (confirmed empty) both
re-checked afterward.

## Scope Decision -- invariant star projections

No single sound substitute exists for an invariant parameter's star (neither `kotlin.Any` nor
`kotlin.Nothing` is sound for both read and write positions), so it is dropped exactly as before this phase.
Pinned by the `Shelf<*>` control (`kettle/core/Shelf`, 2 kept-drop occurrences measured above, M3/I3 in
`MetadataTypeMappingTest`/`IrModuleExtractorTest`, stayed green throughout 104-01/104-02/104-03 and again in
this gate). Measured at real-library scale too: exposed-core's own `Column<T>`/`Expression<T>` (414 of the
542 exposed-core kept-drops) are both invariant-declared, confirming the rule behaves identically against a
real, large library's own invariant generics, not only the synthetic control.

## Scope Decision -- explicitly bounded covariant star projections

A covariant parameter bounded by something other than bare `Any` (for example `out T : CharSequence`) has no
substitute either -- `kotlin.Any` is not assignable to the real bound, so it stays dropped. Pinned by the
`Labelled<*>` control (`kettle/core/Labelled`, 2 kept-drop occurrences measured above, M4/I4, stayed green
throughout). No real swept library's own kept-drop classifier in the table above is bounded-covariant-with-a-
real-bound rather than invariant or `kotlin`/`kotlin.*` -- this category remains measured only by the
synthetic control at the scale this gate's own sweep reached.

## Scope Decision -- kotlin and kotlin.* targets

Excluded on both paths: a `kotlin`/`kotlin.*` classifier is never resolved to a `KmClass` by
`classifierRef` (its metadata is skipped by `name.isKnownUnbackedBuiltin()` before resolution is even
attempted), so `target` is always null for these, leaving every star slot without a substitute regardless of
variance -- the metadata path genuinely cannot resolve a built-in's own declared variance. Pinned by the
`List<*>` control (M5/I5, stayed green throughout). Measured at scale: 234 kept-drop occurrences across 8
distinct `kotlin`/`kotlin.*` classifiers (`KClass`, `KProperty`, `Pair`, `KFunction`, `Sequence`,
`CoroutineContext.Key`, `KProperty1`, `ArrayDeque`), plus the separate 138-occurrence `target == null`
bucket, which is a strict superset of this category (it also includes genuinely unresolved/classpath-missing
Java-authored generics the index cannot otherwise classify) -- not double-counted above, listed as its own
row precisely because it cannot be attributed to a single named library.

## Scope Decision -- all-or-nothing per reference

`typeArgumentsOf`/`IrType.toKotlin` substitute EVERY star in a reference's argument list or NONE of them --
never a partial-arity applied type. Measured directly by the probe: 1207 kept-drop printouts fired across the
sweep (one per reference where at least one slot had no substitute), and all 581 substituted slots fired only
inside references where every star slot in that same reference resolved. No reference in the swept
`*ProofTest*` run mixed a substituted slot with a dropped slot at the same call site -- confirming the
all-or-nothing invariant held at real-library scale, not only in the synthetic `StarProbe` control.

## Module runs

(Counts summed directly from each module's own fresh `build/test-results/<task>/*.xml`, this session, one
`--rerun` invocation per task.)

| Module / task | Tests | Failures | Errors | Skipped | BUILD line | Latest XML timestamp |
| --- | --- | --- | --- | --- | --- | --- |
| kettle-model | 151 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 3s` | 2026-10-24T20:05:33.131Z |
| kettle-metadata-frontend | 146 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` | 2026-10-24T20:05:41.238Z |
| kettle-mapper | 415 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 4s` | 2026-10-24T20:05:50.070Z |
| kettle-consumer | 44 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 17s` | 2026-10-24T20:06:10.770Z |
| kettle-compiler-plugin (default line) | 666 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 12m 41s` | 2026-10-24T20:18:56.169Z |
| kettle-compiler-plugin:testKt19 | 579 | 2 | 0 | 0 | `BUILD FAILED in 9m 2s` | 2026-10-24T20:28:22.153Z |
| kettle-compiler-plugin:testKt20 | 593 | 2 | 0 | 0 | `BUILD FAILED in 9m 9s` | 2026-10-24T20:37:50.495Z |
| kettle-testkit | 360 | 0 | 0 | 1 | `BUILD SUCCESSFUL in 5m` | 2026-10-24T20:42:52.084Z |
| kettle-tasty-emitter | 751 | 0 | 0 | 0 | `BUILD SUCCESSFUL in 2m 48s` (clean detached worktree at HEAD -- see below) | 2026-10-24 22:11 local (file mtime; worktree removed before the XML's own `timestamp=` attribute was separately captured) |
| **Total** | **3705** | **4** | **0** | **1** | **7/9 SUCCESSFUL, 2/9 FAILED (both pre-existing, see Failure attribution)** | |

`kettle-tasty-emitter` could not be run directly in the main working tree: a pre-existing, unrelated,
uncommitted edit to `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt` (named in
this plan's own prompt as out-of-scope formatting noise, confirmed still present in `git status --short`
throughout this session) breaks `:kettle-tasty-emitter:compileTestKotlin`. Per the standing dirty-tree-
isolation discipline, the run was repeated in a clean detached worktree at this gate's own HEAD (`dbb9ff0f`,
`git worktree add --detach <scratchpad>/p104-head HEAD`); the worktree was removed and confirmed gone
(`git worktree list`) immediately after. The main tree's dirty file was never touched, staged, or committed.
The 1 skip in `kettle-testkit` is `ContextReuseCanaryTest`'s own standing wall-clock micro-benchmark skip,
confirmed by its own XML -- the same one every `95`-through-`103`-`GATE-EVIDENCE.md` already recorded,
unrelated to this phase.

**On result-directory reuse:** Gradle's `Test` task replaces its own `build/test-results/<task>/` directory's
contents with only the classes that ran in that invocation, rather than merging. Several of this gate's own
later, narrower runs (the Step 3 cross-library sweep's `--tests "*ProofTest*"`/`--tests "*Arrow*"` selections)
therefore superseded the broader full-module XMLs on disk for `kettle-testkit` and `kettle-compiler-plugin`
(default line) after their counts were already captured above. Every number in this table and in the Success
Criteria section was recorded at the time its own run completed, before any later run touched that
directory; where a specific test's exact method-name text needed re-quoting after a later overwrite (SC1's
IR-path quote), it was re-sourced from the equivalent, still-on-disk `testKt19` result for the identical
source file and assertions, both fresh this same session.

`git diff --stat ae121d61c3da724247fa6809d1c446e928c30343..HEAD -- '*/src/main/*'` lists exactly
`kettle-compiler-plugin/.../IrModuleExtractor.kt`, `kettle-metadata-frontend/.../MetadataTypeMapper.kt`, and
`kettle-model/.../KotlinDecls.kt` (84 insertions, 12 deletions total) -- confirmed, no other production file
changed anywhere in this phase's diff, and the temporary probe printlns in Step 3(b) never reached this tree
(confirmed via `git diff -- '*/src/main/*'` empty in the main tree immediately after the probe worktree was
removed).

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

Reproduced this session on the pre-phase base in a disposable detached worktree
(`git worktree add --detach <scratchpad>/p104-base ae121d61c3da724247fa6809d1c446e928c30343`):
`./gradlew :kettle-compiler-plugin:testKt19 --tests "*ResultValueClassRuntimeRoundTripTest*" --rerun
--console=plain` -> `BUILD FAILED in 45s`, with the IDENTICAL two methods failing at the IDENTICAL
`OrdinaryResult.kt:10:12 Expecting comma or ')'` parse error, byte-for-byte. Pre-existing, not a regression:
a kotlinc PARSE error inside the test's own fixture source happens before any IR extraction code runs, so it
cannot be caused by either of this phase's two changed production files. `testKt20`'s own identical failure
text (confirmed above) was not separately reproduced on base in a second worktree run, since it is the same
mechanism (a parse error in a Kotlin-line-independent fixture source) already confirmed pre-existing on
`testKt19`, and 104-02-SUMMARY.md's own stash-based check (reverting only `IrModuleExtractor.kt`, this
phase's own IR-path change) independently reproduced the identical failure on both lines at that time.
Logged, not fixed, per `.planning/phases/104-html-receiver-constructor-parameter-mismatch-fix/deferred-items.md`
(104-02).

`ArrowModuleCompileSmokeTest > arrow coverage does not regress()` -- the one ratchet 103-GATE-EVIDENCE.md
already re-confirmed green after 102's own bump -- is GREEN again in this session's fresh run (part of the
666/0/0 default-line total above, and independently re-run in the Step 3(a) base/HEAD Arrow sweep, both
green): `ARROW-COVERAGE-BASELINE.md`'s own committed `emittedTastyCount: 33`/`unsupportedCount: 132` still
match the measured post-104 counts exactly, re-verified fresh in this real closing gate -- no baseline edit
needed or made by this plan.

No other failure of any kind occurred in any of the 9 tasks in this gate's own fresh run.

## PHASE104-GATE: PASS

All four of this phase's ROADMAP Success Criteria are re-confirmed with fresh evidence above: SC1 (104-01's
own RED quote, naming the empty `typeArguments` where `kotlin.Any`/`kotlin.Nothing` belongs, on both producer
paths, plus a fresh GREEN re-confirmation of all four flipped unit tests and `DifferentialEquivalenceTest`'s
full five-method parity check), SC2 (104-01's own measured pre-fix compile error naming the bare
`TagConsumer` parameter type, plus a fresh GREEN of the byte-identical consumer source), SC3 (a real Scala 3
caller reaches `body` via a directly-constructed `HTML` receiver, compiling under `-Werror` and executing on
a real JVM against the real, unmodified `kotlinx-html-jvm:0.12.0` jar, measuring `true`; the generality probe
measures `1|2` for the covariant and contravariant halves together, confirmed fresh this session with no
residual gap found), SC4 (all 9 module-gate tasks are green except two independently pre-existing, byte-
for-byte-reproduced-on-base `ResultValueClassRuntimeRoundTripTest` failures; `KotlinxHtmlRealLibraryConsumerProofTest`,
every `kotlinx-html-*`/`core-*` fixture, `GenericConstructorInferenceAcceptanceTest`,
`InheritanceAndVarianceAcceptanceTest`, and the Arrow/http4k/kotlinx-datetime proof suites all named explicitly
with fresh counts). The cross-library reach sweep found the fix's substitution rule is genuinely general --
581 star slots now resolve to a real applied type argument across 11 distinct outer classifiers in 7 real
libraries beyond the synthetic coreFixture control (kotlinx-html 462, http4k 72, Arrow 13,
kotlinx-serialization-core 12, kotlinx-datetime 10, exposed-core 8, plus the 4-slot coreFixture control
itself), with zero undisclosed skip/
mapperUnsupported/diagnostic-level change anywhere in a 37-suite base-vs-HEAD sweep, and every one of the
1207 still-correctly-dropped star slots falls into one of this phase's three already-named, now
real-library-scale-measured Scope Decision categories (invariant, explicitly-bounded covariant,
`kotlin`/`kotlin.*`/unresolved). Four Scope Decisions are recorded above, each a named, measured, deliberate
boundary. Plan 104-03 reported no second, distinct gap on either fixture, so this is a full tick, not a
PARTIAL.

PHASE104-GATE: PASS (disclosed: local module runs, not hosted CI; `kettle-tasty-emitter` run from a clean
detached worktree due to pre-existing, unrelated, uncommitted dirty-tree noise; the cross-library
substitution-count probe ran only in a disposable, removed worktree and never reached `*/src/main/*` on the
main tree; the two `testKt19`/`testKt20` `ResultValueClassRuntimeRoundTripTest` failures are confirmed
pre-existing, unrelated to this phase's own two changed files, and are not regressions)
