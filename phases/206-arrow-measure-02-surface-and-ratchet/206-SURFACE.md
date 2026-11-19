# 206-SURFACE: whole-surface scalac, runtime smoke and build tools on Arrow 2.3.0

Source of every number: `~/gsd-dashboard/arrow-failures.json` (schema version 2, generated 2026-11-19 11:24), one run of `measure-arrow.sh` on `origin/main` `380414222500097113ffa103fb73812143650f0c`, Arrow release 2.3.0 for every module. An earlier run of the same script on `f68dc6b30031d29850a66f5fde7a0a25ac174711` (generated 11:13, before PR 219 merged) gave the same totals (239 / 122 / 77 / 1); it differed only in that the arrow-collectors scalac error carried no cause text. Raw dumps of the run: `/tmp/kettle-arrow-raw.bizQjB` (one `consumer-<artifact>.txt` per module, `build-tools/*.tsv`). Previous JSON kept as `~/gsd-dashboard/arrow-failures.before-206.json.bak1`. No number is estimated.

Column meaning. Emitted / refused: units derived or refused by Kettle (as in the census). Scalac failures: distinct derived members that scalac rejects, from `DerivedSurfaceScalac` (members referenced from Scala under `-Werror`) plus members whose smoke caller did not compile. Runtime failures: smoke packages whose call ended in a `LinkageError` or `ClassCastException`. Surface = members / ok / failed / unreferenced (unreferenced = no reference form exists, for example overloads with equal arity, context parameters, constructors of abstract or nested classes). Smoke = packages / ok / threw / linkage / compile-failed / no-candidate. `threw` is the library throwing on synthetic arguments and is not a Kettle failure.

## Per-module table (26 measured consumer modules)

| Module | Emitted | Refused | Scalac failures | Runtime failures | Surface | Smoke |
|---|---|---|---|---|---|---|
| arrow-annotations | 1 | 0 | 0 | 0 | 12 / 11 / 0 / 1 | 1 / 1 / 0 / 0 / 0 / 0 |
| arrow-atomic | 4 | 0 | 0 | 0 | 39 / 13 / 0 / 26 | 1 / 1 / 0 / 0 / 0 / 0 |
| arrow-autoclose | 2 | 0 | 0 | 0 | 6 / 5 / 0 / 1 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-cache4k | 2 | 0 | 0 | 0 | 11 / 10 / 0 / 1 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-collectors | 9 | 0 | 0 | 0 | not run | 1 / 1 / 0 / 0 / 0 / 0 |
| arrow-core | 43 | 43 | 5 | 0 | 919 / 546 / 5 / 368 | 3 / 3 / 0 / 0 / 0 / 0 |
| arrow-core-high-arity | 2 | 0 | 0 | 0 | 57 / 11 / 0 / 46 | 2 / 0 / 0 / 0 / 0 / 2 |
| arrow-core-jackson | 27 | 2 | 22 | 0 | 119 / 96 / 22 / 1 | 2 / 1 / 0 / 0 / 0 / 1 |
| arrow-core-jackson2 | 27 | 2 | 21 | 0 | 117 / 95 / 21 / 1 | 2 / 1 / 0 / 0 / 0 / 1 |
| arrow-core-result4k | 1 | 0 | 0 | 0 | 4 / 3 / 0 / 1 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-core-retrofit | 6 | 0 | 10 | 1 | 102 / 86 / 10 / 6 | 2 / 1 / 0 / 1 / 0 / 0 |
| arrow-core-serialization | 6 | 0 | 0 | 0 | 28 / 28 / 0 / 0 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-eval | 3 | 0 | 6 | 0 | 147 / 119 / 6 / 22 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-exception-utils | 3 | 0 | 0 | 0 | 5 / 5 / 0 / 0 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-functions | 4 | 0 | 1 | 0 | 895 / 1 / 1 / 893 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-fx | 23 | 13 | 6 | 0 | 221 / 91 / 6 / 124 | 3 / 1 / 0 / 0 / 0 / 2 |
| arrow-fx-stm | 17 | 0 | 0 | 0 | 233 / 171 / 0 / 62 | 2 / 1 / 0 / 0 / 0 / 1 |
| arrow-optics | 32 | 1 | 0 | 0 | 381 / 291 / 0 / 90 | 5 / 2 / 0 / 0 / 0 / 3 |
| arrow-optics-reflect | 1 | 1 | 0 | 0 | 5 / 5 / 0 / 0 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-platform | 4 | 0 | 0 | 0 | 17 / 16 / 0 / 1 | 2 / 1 / 0 / 0 / 0 / 1 |
| arrow-raise-ktor-server | 4 | 42 | 0 | 0 | 17 / 8 / 0 / 9 | 2 / 1 / 0 / 0 / 0 / 1 |
| arrow-raise-ktor-server-resources | 2 | 12 | 0 | 0 | 2 / 2 / 0 / 0 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-resilience | 7 | 6 | 4 | 0 | 215 / 163 / 4 / 48 | 1 / 0 / 0 / 0 / 0 / 1 |
| arrow-resilience-ktor-client | 6 | 0 | 2 | 0 | 107 / 96 / 2 / 9 | 1 / 1 / 0 / 0 / 0 / 0 |
| suspendapp | 2 | 0 | 0 | 0 | 12 / 6 / 0 / 6 | 1 / 0 / 0 / 0 / 0 / 1 |
| suspendapp-ktor | 1 | 0 | 0 | 0 | 19 / 0 / 0 / 19 | 1 / 0 / 0 / 0 / 0 / 1 |
| **Total** | 239 | 122 | 77 | 1 | 3690 / 1878 / 77 / 1735 | 41 / 16 / 0 / 1 / 0 / 24 |

arrow-collectors: scalac failures and surface are `null` (not 0). The whole-surface check did not complete, see "Helper errors". Its smoke ran (1 package, ok). The totals above add the module as 0 for scalac and have no surface numbers for it.

Other lanes: `plugin-source` emitted 39, refused 50; `proof-tests` 36 tests, 0 failed, 0 skipped. Exempt (listed under `exempt`, not part of the zero target): arrow-stack (bom), arrow-version-catalog (catalog), arrow-optics-compiler-plugin (compiler-plugin), arrow-optics-ksp-plugin (ksp-plugin), arrow-optics-compose (compose-runtime-not-on-maven-central).

## Differences from the 2026-11-15 census (refusal columns)

Census (`152a97f957c334c9ded64052a8ae05d3e44da0b4`): 236 emitted, 203 refused. Now: 239 emitted, 122 refused. Per module the refusal count fell for arrow-core 110 to 43, arrow-core-high-arity 11 to 0 and arrow-core-serialization 4 to 0; emitted rose for arrow-optics 29 to 32. Unchanged: arrow-fx-coroutines 23/13, arrow-raise-ktor-server 4/42, arrow-raise-ktor-server-resources 2/12, arrow-resilience 7/6, arrow-core-jackson and jackson2 27/2, arrow-optics-reflect 1/1 (arrow-optics gained one refusal: a reified one, 0 to 1). Attribution by `git log --no-merges 152a97f..origin/main` over mapper, emitter, metadata-frontend, consumer and model: generic value class derivation (9e49828b1, 71803f028, 0ab24006e, 46fa06522, 2346743a3), reified functions with default parameters (5b6d69ddf), extension property accessors (4a790740b, 3d154e178), nested value class bridges (15ddb4dc9). I did not re-run the census commit, so the split per module between those commits is not verified. Against the immediately previous dashboard JSON (`e1c55410582c35622ae322f7d7c802233ac0c247`, 2026-11-18) arrow-core refused fell from 44 to 43; the likely cause is `f3ff8946f` (Unit parameter erased to kotlin.Unit) but this is unverified, recorded as unexplained.

## Scalac failures by cause (77, 5 modules plus 1 helper error)

| Cause | Count | Modules | Examples (up to three) | Looks like |
|---|---|---|---|---|
| `tasty-unreadable` | 28 | arrow-core 5, arrow-core-jackson 10, arrow-core-jackson2 10, arrow-eval 1, arrow-fx-coroutines 2 | `arrow.core.Either`, `arrow.core.Ior`, `arrow.core.None`, `arrow.fx.coroutines.Race3` | Question for the user, see Q-A. tasty-query throws `ClassCastException: AppliedType cannot be cast to TypeRef` while reading the entry; scalac itself loads Either, Ior and Option in the existing consumer proofs, so a reader limit of the generator is likelier than malformed TASTY, but this is not proven. Each unreadable entry hides its other members, so the surface counts undercount. |
| `Error` `X is not defined in inferred type` on `.copy` | 13 | arrow-eval 5, arrow-resilience 4, arrow-fx-coroutines 2, arrow-resilience-ktor-client 2 | `arrow.eval.SuspendEval.Memoize.copy`, `arrow.fx.coroutines.ExitCase.Cancelled.copy`, `arrow.resilience.CircuitBreaker.OpeningStrategy.Count.copy` | Probably a reference-form limit of the generator (a wildcard-applied owner of a nested case class gives a path-dependent result type), not read in the derived output. Generator-limit candidate: reported as Q-A. |
| `Error` unresolved retrofit2 / okhttp3 type | 10 | arrow-core-retrofit | `EitherCallAdapterFactory.apply`, `ResponseE.raw#1`, `ResponseE.<init>` | Probe classpath gap, see Q-C. |
| `E056 Syntax Error` Missing type parameter for `ValueDeserializer` / `JsonDeserializer` / serializer | 17 | arrow-core-jackson 9, arrow-core-jackson2 8 | `EitherDeserializerResolver.findBeanDeserializer`, `EitherSerializerResolver.findSerializer` | Likely a Kettle gap: a Java generic class appears in a derived signature without type arguments (Kotlin star projection to a Java generic). From the error text only; the derived signature was not inspected. |
| `E141 Type Error` same missing type parameter, in inferred type | 6 | arrow-core-jackson 3, arrow-core-jackson2 3 | `ElementDeserializer.deserializer#1` | Same as the row above. |
| `Error` Cannot resolve reference to type `kotlin.jvm.functions.type.Function23` | 1 | arrow-functions | `Partials$package.partially22Effect` | Kettle gap: the arity 23 function type (decision `arrow-arity23-functions` was answered `fix`). |
| `E050 Type Error` `resource` does not take parameters | 2 | arrow-fx-coroutines | `Resource$package.resource#1`, `#2` | Probably a reference-form limit: a package `arrow.fx.coroutines.resource` and a function `resource` share a name. Q-A. |

Helper errors (scalac check itself did not complete, recorded as null with reason, never 0): arrow-collectors, `java.lang.AssertionError: assertion failed: Bad superClass for class Collectors: val <none>` raised inside scalac. That is scalac rejecting the derived `Collectors` class, so it is most likely a Kettle gap, but the members were not individually inspected.

## Runtime smoke

41 packages in 26 modules: ok 16, threw 0, linkage 1, compile-failed 0, no-candidate 24.

- Linkage (the one runtime failure): arrow-core-retrofit, package `arrow.retrofit.adapter.either`, call `EitherCallAdapterFactory.create`, `NoClassDefFoundError`. The same missing retrofit2 and okhttp3 classes explain it; classpath gap, Q-C.
- Q-B, no-candidate packages and why. `representatives` returns null when a package has no member that is a facade or object function or a public concrete non-generic class constructor whose parameters are all in the closed table (Int, Long, Boolean, String, Unit, empty java.util List/Set/Map, constant-lambda functions) and that has no same-shape overload. The raw dump records the null, not which rule excluded each package, so the exact reason per package is not measured. The 24 packages: arrow (arrow-autoclose), arrow.core (cache4k, high-arity, exception-utils, functions), arrow.core.raise (high-arity, result4k), arrow.core.serialization, arrow.eval, arrow.fx.coroutines.await, arrow.fx.coroutines.resource.context, arrow.fx.stm, arrow.optics (optics-reflect), arrow.optics.dsl, arrow.optics.regex, arrow.optics.regex.dsl, arrow.platform.test, arrow.raise.ktor.server.resources, arrow.raise.ktor.server.routing, arrow.resilience, arrow.continuations (suspendapp), arrow.continuations.ktor, arrow.integrations.jackson.module.internal (jackson and jackson2). Several of these hold only extension-receiver DSL functions with type-parameter or lambda-with-receiver signatures, which the table excludes by design; that is an expectation from the rule, not a per-package finding.

## Classifier-on-classpath diagnostics (Q-C)

arrow-core-retrofit still reports 66 front-end diagnostics (59 unresolved classifier, 7 unresolved supertype, all `retrofit2/*` and `okhttp3/*`), and scalac now fails on the same types (10 scalac failures, 1 linkage failure). Scalac sees the same jar list as the probe, so this confirms a probe classpath gap, not a Kettle gap: the POM of arrow-core-retrofit 2.3.0 declares only arrow-core-jvm and kotlin-stdlib. The decision `arrow-harness-retrofit-probe` was answered `add-to-probe` on 2026-11-16, but the census module list and probe (in the kettle repository) do not yet carry retrofit and okhttp, so the lane is still affected. Other unresolved-supertype diagnostics (`kotlin/Function0` in arrow-functions, `kotlin/Throwable` in arrow-fx-stm and arrow-resilience) are unchanged and not a classpath gap of a third-party library; they remain open Kettle diagnostics.

## Build tools (six lanes, Arrow 2.3.0)

| Tool | arrow-core | arrow-fx-coroutines |
|---|---|---|
| Gradle (`ArrowSecondModuleTransformAcceptanceTest`) | ok | ok |
| Mill 1.0.6 (`MillPluginArrowSecondModuleValidationTest`) | ok | ok |
| sbt (`SbtPluginArrowSecondModuleValidationTest`, local sbt from PATH) | ok | ok |

No cause recorded because no tool failed. Operational note: with `KETTLE_MAVEN_MIRROR_URL` set (the mirror answers the Mill launcher download with a redirect the test's HTTP client does not follow) the Mill test recorded `launcher-missing` in an earlier run of the same script; the script now runs this third invocation against Maven Central directly.

## ClassTag variants

Measured in the helper plan (`ReifiedClassTagSmokeTest`, arrow-core 2.3.0): five ClassTag variants are emitted (Either.catch, three Raise.catch forms, Raise.recover), each called from a Scala caller on a real JVM with the executed value asserted. None threw; the four variants refused at arrow-core 2.2.3 are now emitted. This run's smoke has no `threw` or compile-failed package in arrow-core (3 packages, 3 ok).

## NEW causes table (same shape as the census rows; not written to ROADMAP or any other file)

| Artifact | Cause | Count | Example |
|---|---|---|---|
| arrow-core, arrow-eval, arrow-fx-coroutines, arrow-core-jackson, arrow-core-jackson2 | derived TASTY not readable by tasty-query (`tasty-unreadable`) | 28 | `arrow.core.Either` (ClassCastException AppliedType to TypeRef) |
| arrow-eval, arrow-resilience, arrow-fx-coroutines, arrow-resilience-ktor-client | scalac: nested case class `.copy` reference, owner not defined in inferred type | 13 | `arrow.eval.SuspendEval.Memoize.copy` |
| arrow-core-jackson, arrow-core-jackson2 | Java generic class without type arguments in a derived signature (E056, E141) | 23 | `EitherDeserializerResolver.findBeanDeserializer` |
| arrow-core-retrofit | retrofit2 / okhttp3 not on the probe classpath (scalac error, linkage error) | 10 + 1 | `ResponseE.raw#1`, `EitherCallAdapterFactory.create` |
| arrow-fx-coroutines | package and function named `resource` clash in the reference | 2 | `Resource$package.resource#1` |
| arrow-functions | `kotlin.jvm.functions.Function23` unresolved | 1 | `Partials$package.partially22Effect` |
| arrow-collectors | scalac assertion `Bad superClass for class Collectors` while checking the surface | 1 (module check did not complete) | `arrow.collectors.Collectors` |

Intended negatives: none are proposed or decided here. [USER DECISION pending (d), entry by entry]

## Questions raised (the user decides)

- Q-A: which scalac causes are generator limits and may be filtered from the ratchet? Candidates by error text only: the 13 `.copy` references, the 2 `resource` references and the `tasty-unreadable` reads. Nothing was filtered; all 77 are counted.
- Q-B: whether the 24 no-candidate packages should get a wider parameter table (the current rule is closed on purpose); the reason per package is not in the dump.
- Q-C: add retrofit and okhttp to the census probe classpath (answered `add-to-probe` on 2026-11-16, not yet implemented in the repository).
- Q-D: decision `arrow-unmeasured-lanes` was answered `measure-plugin-jars`; this run kept all five lanes exempt (plan default), because measuring the two optics plugin jars needs a change to the in-repository module list and probe.
- Q-E: decision `arrow-ratchet-location` was answered `dashboard-only`, so no committed snapshot exists and CI cannot enforce the ratchet.

## Verification

Spot check of three modules (raw file against JSON, counted by a script from the raw dump): arrow-core TASTY 43, MAP 43, distinct failing members 5, linkage 0 against JSON 43 / 43 / 5 / 0; arrow-eval 3 / 0 / 6 / 0 against 3 / 0 / 6 / 0; arrow-fx-coroutines 23 / 13 / 6 / 0 against 23 / 13 / 6 / 0. Column totals recomputed from the JSON: 239, 122, 77, 1; surface members 3690 = 1878 ok + 77 failed + 1735 unreferenced (arrow-collectors excluded from the surface sums).

## Decisions after the first full run (2026-11-19, dashboard)

- `arrow-scalac-generator-limits` = `count-all`: no scalac cause is filtered out of the measurement. All 77 failures count as gaps, to be fixed or accepted one by one. The `arrow-collectors` `Bad superClass for class Collectors` assertion is still uninvestigated.
- `arrow-no-candidate-smoke` = `widen-table`: widen the smoke parameter table, and record a reason for every package that still has no candidate.
