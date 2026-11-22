# 209-COMMON: rules shared by plans 209-01 .. 209-06

Every plan of this phase has this file in its context. Facts were measured on 2026-11-22 from the census file `arrow-failures-207-05.json` (`origin/main` `35f4d7ae2`; `origin/main` was `db94ac816` when planning, the differences are CI-only and object-as-type scope fixtures) and from `javap -c -p` of the real arrow 2.3.0 jars in the Gradle cache. NOTHING in section A was produced by running Kettle: the "cause" column is a bytecode and source reading, to be confirmed by 209-01. The working checkout is stale and carries foreign dirty files: read code with `git show origin/main:<path>` or inside the plan's own worktree.

## A. What the measurement says

### A1. Counts per lane (reified rows of `errors[]`, equal to the `reified` cause counts of `lanes[]`)

| lane | reified refusals | note |
|---|---|---|
| consumer-arrow-raise-ktor-server | 42 | `typeOf` |
| consumer-arrow-raise-ktor-server-resources | 12 | `typeOf` |
| consumer-arrow-resilience | 3 | suspend |
| consumer-arrow-core | 2 | `Either.Companion.catchOrThrow`, `RaiseKt.catch` |
| consumer-arrow-optics | 1 | `arrow.optics.Companion.instanceOf` |
| consumer-arrow-optics-reflect | 1 | `Reflection.instance` |
| consumer total | 61 | |
| plugin-source | 9 | `catchOrThrow`, `Either.catch`, `Option.filterIsInstance`, `Map.filterIsInstance`, `ErrorHandlers.catch` x2, `Raise.recover`, `Raise.catch` x2 |

Every other consumer lane has 0 reified refusals (arrow-core already emits 7 ClassTag variants: 5 `catch`/`recover` pinned by `ReifiedClassTagSmokeTest`, 2 `filterIsInstance`; arrow-core has 9 reified candidates, so 9 = 7 + 2 refused). The census does not record how many ClassTag variants each module emits; 209-01 adds that column.

### A2. Cause attribution by bytecode (class-level `reifiedOperationMarker` kinds: 1 as, 2 as?, 3 is, 4 class literal, 6 typeOf)

- ktor-server (42) and ktor-server-resources (12): EVERY marker-bearing class in both jars carries kind 6. 54 of 54 are `typeOf` functions. Not Phase 209.
- resilience (3): `ScheduleKt.retry`, `retryOrElse`, `retryOrElseEither`: marker kind 4 (`E::class`), then `ldc Throwable; Reflection.getOrCreateKotlinClass` and a tail call to a PUBLIC non-reified overload `retry(Schedule, KClass, Function1, Continuation)`; a `suspend` host (`Continuation` last parameter). The mapper gate `reifiedClassVariantParams` rejects `isSuspend`; no other blocker appears in the scan (no try/catch, no anonymous class on the reified body itself). Hypothesis: the only blocker is `isSuspend`.
- arrow-core `Either.Companion.catchOrThrow` (`@JvmStatic public inline fun <reified T : Throwable, R> catchOrThrow(f: () -> R): Either<T, R> = arrow.core.raise.catch<T, _, _>(f, ::Right, ::Left)`): marker kind 3, try/catch, a member of `Either.Companion` (instance method) with a static twin on `Either`. Hypothesis: `jvmOwnerIsStatic` false (companion member) so `reifiedClassVariantParams` is empty; and the static twin is a stub that forwards to the instance method, the same stub-versus-body shape PR #79 handled for multifile parts.
- arrow-core `RaiseKt.catch` (one of two `ErrorHandlers.catch` overloads): the `Effect<Error, A>.catch(crossinline catch: suspend Raise<Error>.(T) -> A)` form compiles to a suspend lambda class `RaiseKt__ErrorHandlersKt$catch$2` (state machine, try/catch inside); the `EagerEffect` form (`$catch$5`, a plain lambda class) is cloneable and already emitted. Which of the two overloads is the refused one is inferred, not observed.
- optics `PPrism.Companion.instanceOf<A, B : A>()`: kind 3 inside two singleton lambda classes (`PPrism$Companion$instanceOf$1/$2`, reached by `GETSTATIC INSTANCE`, which the cloner supports); the host is an instance method of `PPrism.Companion`. Hypothesis: only the member owner blocks.
- optics-reflect `Reflection.instance<S, A : S>()`: host spawns object expression `ReflectionKt$instance$2` whose `getOrModify` holds marker kind 2 (`as?`); the rewriter accepts only kinds 1, 3, 4 (`ReifiedClassVariantRewriter.kt`, "marker kind N ... is not an is-check, as-cast or class literal").
- plugin-source (9), read against the arrow-core 2.2.3 sources (2.3.0 sources are not in the cache; the shapes are the same):
  - `Option.filterIsInstance` (`flatMap { when (it) { is B -> Some(it) ... } }`), `Map.filterIsInstance` (`filterValues { it is R } as Map<K, R>`), `Either.catch` (`recover { e -> if (e is T) catch(e) else throw e }`), `Raise.recover` (`fold(block, { t -> if (t is T) ... }, recover, ::identity)`), both `Raise.catch` forms (`catch(block) { t: Throwable -> if (t is T) catch(t) else throw t }`): the reified use sits inside a lambda passed to an INLINE function. kotlinc inlines that lambda into the host, so in bytecode it is a plain is-check in the host; `ReifiedMarkerScan.kt` answers `unclassifiable` for every `IrFunctionExpression` (`visitFunctionExpression`). 6 functions; all 6 are emitted in jar mode today.
  - `catchOrThrow`: delegates to a reified callee (`arrow.core.raise.catch<T,_,_>`) and passes function references `::Right`, `::Left` (`visitCall`/`visitFunctionReference` on a reified callee). Also a companion member (A2 above).
  - `ErrorHandlers.catch` x2 (`EagerEffect` and `Effect` receivers): `crossinline` lambda that kotlinc regenerates as a class. The `EagerEffect` one is emitted in jar mode (cloner), the `Effect` one is not (suspend lambda).
- Roadmap line `ReifiedMarkerScan`: the source-lane census title already states "delegation to another reified function and lambdas only jar mode knows".

### A3. Not measured (named, not guessed)

- The census has no per-function refusal reason beyond the one fixed sentence; the causes in A2 are inferred. 209-01 produces the real reason per function.
- The Gradle/sbt/Mill lanes (`build-tool-*`) are `measured: false` in the census.
- Effect of a runtime-backing Skip in plugin mode (A2 plan 209-02 depends on it): see 209-01 question Q1.
- koin-core, kotest-assertions-core, jackson, ktor-server-core are outside Arrow; their counts (`151-RESEARCH-reified-widening.md`) are used only to size a shared mechanism.

## B. Standing requirement (in the must_haves and verify section of every code plan)

Each code-changing fix carries real-code fixture folders under `kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/`: a real `.kt`, a real `.scala` consumer, `setup.properties` (with a `description=` sentence, `emitChecks=no-runtime-backing-skips`, `consumerClasspath=kettle-runtime,kettle-runtime-derived-stdlib`), and `expected.check`, in plugin mode (`mode=new-plugin-derive`) AND the `-jar` twin (`mode=new-plugin-derive(derived-jar-mode)`, single `.kt` file only), written before the fix and failing for the right reason first (red commit first, never pushed on its own). `expected.check` is never hand-written for a green fixture: `PLACEHOLDER` first, run once, paste the real `actual:` text. Pattern to copy: `reified-default-parameters` and `reified-default-parameters-jar`. The first run on the unfixed code must show the real current behaviour (the located `[reified type parameter]` warning and the missing `ClassTag` overload, i.e. a Scala `-Werror` compile failure "no matching alternative" or "No given instance of ClassTag"), so the red is for the right reason. Where the `-jar` twin ALREADY passes on unfixed main (the jar lane lifts the shape today) it is the parity control: it must pass in the red commit and stay green; say so in the SUMMARY, never edit it to force a red. Fixture shapes copy the real Arrow shapes (a `Throwable`-bounded `T`, a `Raise<E>.(T) -> A` lambda parameter, an `Option<*>` receiver, a suspend function with a `KClass` forwarding call), not toy `Int` examples, and mix JVM types so a permuted descriptor cannot pass. Each variant is CALLED from the Scala consumer and its value asserted for a matching and a non-matching type (a variant that compiles but throws `UnsupportedOperationException: ... reified type parameter` is the failure this phase exists to prevent). No test asserts that a removed category or diagnostic is gone; a flipped pin is edited, not deleted into an absence test.

## C. Branch and pull-request shape

- One pull request per code plan, from a worktree cut from `origin/main` (never the main checkout): `fix/reified-ir-scan-inline-lambdas` (209-02), `fix/reified-companion-member-variant` (209-03, name adjusted to the 209-01 verdict), `fix/reified-suspend-variant` (209-04), `fix/reified-safe-cast-marker` (209-05), `docs/reified-closure` (209-06). 209-01 is measurement only: no pull request; results live in this phase directory (write to the scratchpad planning-files directory when `.planning` is not writable).
- Fixture commits stay separate from fix commits (red commit first).
- Never merge a pull request, never post a GitHub comment, pull requests are non-draft. Everything written into the repository (commits, PR text, code comments, docs, fixture folder names) is English.
- NO GSD identifiers outside `.planning`: no phase, plan or requirement ids, no decision keys, no `209`, `151-6x`, `ARROW-05`, no wording that cites planning documents, no word `spike`, in code, comments, tests, fixtures, docs, commit messages and PR titles/bodies. Before reporting a pull request run `git diff -U0 origin/main | grep '^+' | grep -v '^+++' | grep -iE 'phase [0-9]+|plan [0-9]+|ARROW-[0-9]+|209|151-6|spike'` and `git log origin/main..HEAD --format=%B | grep -iE 'phase [0-9]+|plan [0-9]+|ARROW-[0-9]+|209|151-6|spike'`; both must print nothing.
- Commit messages end with `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`; pull request bodies end with the Claude Code attribution line from the session's reminder. Commit with `git commit -- <paths>`, never `--amend` without a pathspec. No executor commit touches REQUIREMENTS.md, ROADMAP.md or STATE.md.
- Agents run on Sonnet. No retries anywhere (no retry loop, no rerun "to see if it passes", no flaky marker): a failing step is reported with its log.
- Merge conflicts are cheap: rebase on `origin/main` before opening the pull request; do not hold work back for open pull requests. Files likely shared with other open work: `FunctionMapping.kt`, `FunctionMappingErasure.kt` (object-as-type, default-argument plans), `ModuleFacadeRuntimeBacking.kt`, `RuntimeBackingSpec*.kt`.

## D. Gradle and test rules

No full local suites, never `--rerun-tasks`, never `./gradlew --stop`. ONE Gradle invocation at a time on the machine, one module per invocation, `--tests` class patterns with `--rerun`, `--console=plain 2>&1 | tee <log>`; a step counts only when its log has `BUILD SUCCESSFUL` (an expected-red step: the `BUILD FAILED` line plus the failing test names in the JUnit XML under `<module>/build/test-results/test`). Scala-compiling tests run on three legs, each its own invocation: `-PscalaTestVersion=3.3.9`, `-PscalaTestVersion=3.9.0`, `-PscalaTestVersion=3.10.1` (read `kettleScalaPushLegs` in `gradle.properties` first). `kettle-mapper` and `kettle-metadata-frontend` tests do not compile Scala and run once; `kettle-tasty-emitter` reified tests (`ReifiedClassVariantRewriterTest`, real JVM with verifier) run once. Fixture folders run through `PluginDeriveFixtureFactoryTest`; read `pluginDeriveFixtures/README.md` first. Tests use Kotest matchers. Root `ktlintCheck` is its own invocation before a pull request is opened. After a mapper or emitter change clear the consumer cache (`~/.kettle/consumer-cache`) before any red-to-green decision. Prefer pushing and reading CI over repeating a long local run. The real-library proofs (`ReifiedClassTagSmokeTest`, `ArrowConsumerProofTest` reified test, `ArrowCensusWiringTest`) are `kettle-testkit` tests; run them once per plan that changes emitter or mapper behaviour.

## E. Parity (every plan that changes `src/main`)

A function that is not on the plan's list keeps byte-identical output. Procedure is `phases/235-arrow-repair-01-repair-measured-surface-causes/235-COMMON.md` section F (TASTY hash snapshot, derived-jar digests, `javap-parity.py`, test counts), scaled down as in `phases/208-*/208-COMMON.md` section E: the BEFORE state is the recorded `origin/main` commit in a detached scratch worktree; the plan lists in advance which classes may differ; the PARITY file records `differing outside the list: 0` and `legs: 3.3.9 3.9.0 3.10.1 pass`. The existing 5 + 2 arrow-core ClassTag variants must keep their exact descriptors and bodies unless the plan lists them (209-02 changes only the source lane, so jar-lane output is identical by construction and must be shown to be).

## F. Ratchet and census

The census lane count per cause is the ratchet. After each code plan the executor re-derives only the affected artifact (one Gradle invocation, `measure-arrow.sh` for that module or the plugin-source lane, leg 3.10.1) and records the new `reified` count in the SUMMARY. Expected counts after the whole phase are in `209-06-PLAN.md`. The dashboard script `~/gsd-dashboard/arrow-build.py` labels the cause `plan: 151-66..69 (poszerzanie reified)`; that label is stale and is replaced in 209-06 (outside the repository, listed there, not edited by plans 02-05).

## G. Environment

Repo root `/Users/bartlomiejkozak/IdeaProjects/kettle`; `.planning` is its own worktree on branch `planning` and is absent inside source worktrees (call planning files by absolute path). Real Arrow jars for measurements are in `~/.gradle/caches/modules-2/files-2.1/io.arrow-kt/` (`arrow-core-jvm` 2.3.0 `280218c47cb6578a60b1726c82c71739813906b4/arrow-core-jvm-2.3.0.jar`, `arrow-resilience-jvm` 2.3.0, `arrow-optics-jvm` 2.3.0, `arrow-optics-reflect` 2.3.0, `arrow-raise-ktor-server-jvm` 2.3.0). The census script is `~/gsd-dashboard/measure-arrow.sh` (run once per Scala leg with `GRADLE_EXTRA=-PscalaTestVersion=<leg>`); output `~/gsd-dashboard/arrow-failures.json`. SCRATCH is the session scratchpad; write the value used into every SUMMARY.

## H. Relevant code (all paths verified on `origin/main` `db94ac816`)

- Mapper gate: `kettle-mapper/.../FunctionMapping.kt` (`refuseUnsupportedShapes`, the `REIFIED_TYPE_PARAMETER` refusal text; `mapErased` computes `reifiedClassParams`), `FunctionMappingErasure.kt` (`reifiedClassVariantParams`: requires `hostHoldsReifiedMarker == true`, `reifiedMarkersAreSimple`, `jvmOwnerIsStatic`, not value-class owner, `!isSuspend`, `!isAbstract`, no context parameters, no vararg).
- Facts: `kettle-metadata-frontend/.../AsmClassFacts.kt` (`hostHoldsReifiedMarker`, `reifiedMarkersAreSimple`, `isSimpleForClassVariant`, `SIMPLE_MARKER_KINDS`) for jar mode; `kettle-compiler-plugin/.../ir/ReifiedMarkerScan.kt` (`reifiedUseScan`, `ReifiedUseScan`) for plugin mode, wired in `IrModuleExtractor.kt:496-497`.
- Emitter: `kettle-tasty-emitter/.../reified/ReifiedClassVariantRewriter.kt` (kinds 1, 3, 4; `Result.Skip`), `AnonymousClassCloner.kt`, `ReifiedMarkerOps.kt`, `ModuleFacadeRuntimeBacking.kt` (call at about lines 639-650).
- Existing tests to extend, not duplicate: `ReifiedTypeParameterMappingTest`, `ReifiedClassVariantRewriterTest`, `ReifiedMarkerScanTest`, `ReifiedTypeParameterAcceptanceTest`, `ReifiedClassTagSmokeTest`, fixtures `reified-*`, `unsup151-65-multifile-reified`.
