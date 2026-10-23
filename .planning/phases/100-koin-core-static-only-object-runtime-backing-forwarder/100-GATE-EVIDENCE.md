# Phase 100 gate evidence

## Cache clearing

`rm -rf ~/.kettle/consumer-cache` run before any module invocation. `ls ~/.kettle/consumer-cache` returned
"No such file or directory" both before and after the `rm -rf` -- a genuinely fresh, cache-free run for
every module below. Cleared a second time before the pre-phase-base reproduction run (see "Failure
attribution" below), with the same confirmed-absent result.

## Scala matrix leg

`grep -E "kettleScala(Lts|Latest)Version" gradle.properties` -> `kettleScalaLtsVersion=3.9.0`,
`kettleScalaLatestVersion=3.9.0` -- identical, single leg only. No `-PscalaTestVersion` override was run.

## Gate commands, base hash, HEAD hash

Per `100-VALIDATION.md`'s own "Full suite command", one module per `--rerun` invocation, run sequentially
(never concurrently in this tree):

```
rm -rf ~/.kettle/consumer-cache
./gradlew :kettle-model:test --rerun --continue --console=plain
./gradlew :kettle-metadata-frontend:test --rerun --continue --console=plain
./gradlew :kettle-mapper:test --rerun --continue --console=plain
./gradlew :kettle-tasty-emitter:test --rerun --continue --console=plain
./gradlew :kettle-consumer:test --rerun --continue --console=plain
./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain
./gradlew :kettle-testkit:test --rerun --continue --console=plain
```

- **Pre-phase base:** `9ad1685d` (`docs(100): create phase plan`, the commit immediately before `64bdc78a`,
  100-01's first commit -- confirmed via `git rev-parse --short 64bdc78a^`).
- **HEAD at gate time:** `d8c63bc1` (100-04's own closing commit; this plan's own Task 1 had not yet
  committed anything at the time this run was taken).

Decided only from each log's own `grep -n '^BUILD'` line, never a job's exit code:

| Module | BUILD line |
|---|---|
| `kettle-model` | `BUILD SUCCESSFUL in 4s` |
| `kettle-metadata-frontend` | `BUILD SUCCESSFUL in 5s` |
| `kettle-mapper` | `BUILD SUCCESSFUL in 4s` |
| `kettle-tasty-emitter` | `BUILD SUCCESSFUL in 1m 43s` |
| `kettle-consumer` | `BUILD SUCCESSFUL in 17s` |
| `kettle-compiler-plugin` | `BUILD SUCCESSFUL in 12m 39s` |
| `kettle-testkit` | **`BUILD FAILED in 4m 31s`** |

6 of 7 modules report `BUILD SUCCESSFUL`. `kettle-testkit` reports `BUILD FAILED` -- 21 failing test methods,
all newly broken by this phase's own fix (confirmed below, not pre-existing).

## Success criteria re-confirmation

### SC1 -- `KoinJavaComponent.get`/`.getOrNull`/`.inject`/`.injectOrNull`/`.getKoin` all reachable and correctly callable

`KoinCoreRealLibraryConsumerProofTest`'s full class run, THIS fresh run's own XML
(`TEST-dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest.xml`):

```
<testsuite name="dev.kettle.testkit.consumer.KoinCoreRealLibraryConsumerProofTest" tests="5" skipped="0" failures="0" errors="0" timestamp="2026-10-23T05:42:19.164Z" ...>
```

All 5 tests PASSED, including the dedicated flipped test
(`` `KoinJavaComponent -- get, getOrNull, inject, injectOrNull and getKoin are all reachable and correctly callable(Path)` ``).
Measured system-out, this fresh run:

```
KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (fixed, expected 0): 0
KOIN-CORE-E2E-STATICONLY: hello from koin|hello from koin|hello from koin|hello from koin|true
```

Exactly the values 100-04 measured and predicted. SC1 holds.

### SC2 -- distinct, recognized runtime-backing case, generalized via a bare regression fixture

`StaticOnlyObjectExtractionTest`'s full class run, THIS fresh run's own XML
(`TEST-dev.kettle.metadata.StaticOnlyObjectExtractionTest.xml`):

```
<testsuite name="dev.kettle.metadata.StaticOnlyObjectExtractionTest" tests="3" skipped="0" failures="0" errors="0" timestamp="2026-10-23T05:24:18.566Z" ...>
```

All 3 tests PASSED: `StaticOnlyObject's greet and answer both extract with hasDispatchableTwin false --
generality()`, `MixedStaticAndInstanceObject's staticOnly is false while ordinary stays true on the SAME
object -- per-member granularity()`, `a companion's own JvmStatic fun member stays hasDispatchableTwin true
-- stability control()`. SC2 holds at the unit level.

`JvmStaticObjectMemberMappingTest`'s full class run (100-03's mapper-level RED-first test and its 3 siblings),
THIS fresh run's own XML (`TEST-dev.kettle.mapper.JvmStaticObjectMemberMappingTest.xml`):

```
<testsuite name="dev.kettle.mapper.JvmStaticObjectMemberMappingTest" tests="4" skipped="0" failures="0" errors="0" timestamp="2026-10-23T05:24:27.436Z" ...>
```

All 4 tests PASSED, including `a plain object's static-only function with a default-valued parameter maps
to static-dispatch methods, not a value-class-member refusal()`.

### SC3 -- `GlobalContext`/`Koin.get(KClass, ...)` unaffected, zero regression

`KoinCoreRealLibraryConsumerProofTest`'s other 3 tests (`DefaultProbe`/`QualifierProbe`/`OmitDefaultProbe`
equivalents), same fresh XML as SC1 above: `` `Koin-get's KClass overload retrieves a qualifier-scoped
binding from the same fixture Module(Path)` ``, `` `Koin-get's own JvmOverloads-defaulted qualifier and
parameters arity resolves to the same default binding as the fully-explicit-arguments overload(Path)` ``,
`` `the fixture's real reified single-T DSL registers a default binding that GlobalContext plus Koin-get
retrieves correctly(Path)` `` -- all 3 PASSED, unregressed. `KOIN-CORE-REIFIED-REFUSALS-CONFIRMED: 7 of 7`
also held (the seven-reified-refusals control, untouched by this phase, still correct).

**However, SC3's own underlying premise -- "this fix is narrowly scoped and does not regress any OTHER
already-working object/companion-member call site" -- does NOT hold at the whole-suite level.** See
"Cross-library behavior-change check" immediately below: 21 previously-passing tests in 4 OTHER real-library
proof-test classes (none of them `KoinCoreRealLibraryConsumerProofTest`) now fail, all for companion-object
members, all newly broken by this phase's own fix. SC3's own narrow scope (Koin's `GlobalContext`/`Koin.get`)
holds; the phase's broader "zero regression elsewhere" expectation does not.

### SC4 -- both Scala 3 matrix legs pass

Confirmed above: `kettleScalaLtsVersion` == `kettleScalaLatestVersion` == `3.9.0` -- a single leg today
satisfies both names. SC1's real, value-asserted JVM execution proof is the only leg that exists, and it
passes. (SC4's own narrow scope holds; it says nothing about the cross-library regression below.)

## Cross-library behavior-change check

This fix is general, not koin-core-specific -- `100-RESEARCH.md`'s own Scope Guards section explicitly named
the risk: "this fix is a general front-end/mapper change (not a koin-core-specific patch), it may ALSO
silently change behavior for any OTHER real-library proof test whose library directly exercises a
static-only `@JvmStatic`-on-an-object/companion function shape." No such library was identified by that
research among Phases 90-99's own closed evidence. **This fresh, cache-cleared gate found one anyway, and it
is a genuine, measured regression, not a hypothetical.**

**Finding: 21 previously-green tests across 4 OTHER real-library proof-test classes now FAIL on this
phase's own HEAD, all tracing to companion-object members whose real compiled JVM method differs in some way
from the plain declared-name lookup `MetadataClassExtractor.kt`'s widened `hasDispatchableTwin` gate performs
(`classFile.hasRealDispatchableTwin(decl.name)`).** None of these 4 classes is `KoinCoreRealLibraryConsumerProofTest`
or `StaticOnlyObjectExtractionTest` or `JvmStaticObjectMemberMappingTest` (this phase's own 3 touched test
classes, all green per SC1-SC2 above).

| Test class | Tests | Failures | Exact measured symptom |
|---|---|---|---|
| `ArrowConsumerProofTest` | 22 | 17 | `IllegalStateException: runtime-backing skips deriving the real arrow-core-jvm jar: [kettle: arrow/core/Option$.catch expected arrow/core/Option$Companion.tryCatchOrNone(Lkotlin/jvm/functions/Function1;)Larrow/core/Option; to be static, but it is an instance method; skipped, kettle: arrow/core/Option$.tryCatchOrNone expected arrow/core/Option$Companion.tryCatchOrNone(...) to be static, but it is an instance method; skipped, kettle: arrow/core/Option$.catch expected arrow/core/Option$Companion.tryCatch(...) to be static, but it is an instance method; skipped, kettle: arrow/core/Option$.tryCatch expected arrow/core/Option$Companion.tryCatch(...) to be static, but it is an instance method; skipped]` (plus the dedicated `the real arrow-core-jvm derivation has no runtime-backing skips` test asserting zero skips and measuring 4) |
| `CompanionFixtureTest` | 6 | 1 | `java.lang.VerifyError: Operand stack underflow` at `kettle/companion/Envelope$.apply(Ljava/lang/String;I)Lkettle/companion/Envelope;` (bytecode `2b1c b600 1bb0`, an `invokevirtual` with an empty stack -- the forwarder body itself is now malformed, not merely skipped) |
| `Http4kConsumerProofTest` | 14 | 1 | `java.lang.VerifyError: Operand stack underflow` at `org/http4k/core/Response$.apply(Lorg/http4k/core/Status;Ljava/lang/String;)Lorg/http4k/core/Response;` -- same malformed-forwarder shape as `Envelope$.apply` above |
| `JsonCompletionConsumerProofTest` | 4 | 2 | `CompanionValueProbe outcome: Failure(java.lang.reflect.InvocationTargetException) ==> expected: <ws=true\|body=true> but was: <null>` (`WsMessage`/`Body` Companion probes) and `BodyJsonProbe outcome: Failure(java.lang.reflect.InvocationTargetException) ==> expected: <body={"a":1}> but was: <null>` |

**21 total failures** (17 + 1 + 1 + 2), zero errors, across these 4 classes; every OTHER test in all 4
classes, and every other `*RealLibraryConsumerProofTest`/`*ProofTest`/`*AcceptanceTest` in the fresh
`:kettle-testkit:test` run, stayed green (328 of 349 `kettle-testkit` tests passed; the only non-pass entries
are these 21 failures plus the single standing `ContextReuseCanaryTest` skip, unrelated, named below).

**Pre-phase-base reproduction (confirms this is a genuine regression, not pre-existing):** per the skill's
"Attributing gate failures to a phase" procedure, `git worktree add --detach
<scratch>/p100-base 9ad1685d` (the pre-phase base), then `rm -rf ~/.kettle/consumer-cache` again inside that
worktree, then `./gradlew :kettle-testkit:test --tests "*ArrowConsumerProofTest*" --tests
"*CompanionFixtureTest*" --tests "*Http4kConsumerProofTest*" --tests "*JsonCompletionConsumerProofTest*"
--rerun --continue --console=plain`:

```
BUILD SUCCESSFUL in 1m 51s
```

Every one of the 21 tests that fails on HEAD PASSED on the pre-phase base, confirmed directly in that run's
own console output (`ArrowConsumerProofTest > the real arrow-core-jvm derivation has no runtime-backing
skips(Path) PASSED`, `CompanionFixtureTest > invoke-sugar and the real JvmName factory both compile and
execute on a real JVM(Path) PASSED`, `Http4kConsumerProofTest > a Scala 3 consumer constructs real http4k
Responses via invoke-sugar and via the real create name(Path) PASSED`, `JsonCompletionConsumerProofTest >
WsMessage Companion and Body Companion resolve as plain values to the real Kotlin companion instances(Path)
PASSED`, `JsonCompletionConsumerProofTest > Jackson json of Body Companion builds a body lens that
round-trips a JsonNode on a real JVM(Path) PASSED`). The worktree was removed immediately after
(`git worktree remove --force --force <scratch>/p100-base`), confirmed clean via `git worktree list` (only
the main working tree remains).

**This is therefore a confirmed, phase-attributable regression, not a pre-existing failure.** It fails only
on HEAD (after 100-02/100-03's combined fix) and passes on the base immediately before 100-01's first
commit.

**Working hypothesis for the next plan (NOT verified to the point of a production fix -- recorded here as a
disclosed lead, not a diagnosis this plan is authorized to act on):** `MetadataClassExtractor.kt`'s widened
gate computes `hasRealDispatchableTwin(decl.name)` using the Kotlin-metadata-declared name of the function
(`decl.name`) against the object/companion's own real class file. For `KoinJavaComponent` (a plain object
with no renaming/relocation anywhere in its surface) `decl.name` always equals the real compiled JVM method
name, so the check is sound. For Arrow's `Option.catch`/`.tryCatchOrNone`/`.tryCatch` and for http4k's/
kotlinx-serialization-json's companion `apply` factory members (the latter plausibly routed through the
existing, already-disclosed `CompanionFactoryRelocation` mechanism named in `docs/FEATURE_PARITY.md`'s own
fixes table), the Kotlin-declared name and the real compiled JVM method name diverge for reasons the
extractor-level check does not account for -- `hasRealDispatchableTwin` then fails to find the expected
non-static method under the literal declared name, wrongly concluding "static-only" (`hasDispatchableTwin =
false`) for a member that is genuinely instance-dispatched. The resulting wrong `jvmOwnerIsStatic = true`
either gets safely caught and skipped by `ModuleFacadeRuntimeBacking.apply`'s own verify step (Arrow's case,
confirmed by the quoted skip messages above) or -- for members built through a different code path not
guarded by that same verify step (`CompanionFactoryRelocation`'s own forwarder emission, the likely
explanation for `Envelope$.apply`/`Response$.apply`'s `VerifyError`) -- produces a genuinely malformed
class file that fails real JVM bytecode verification instead of being safely skipped. This is unverified
beyond the measurements above; a real fix plan must re-derive and confirm the exact mechanism before
touching production code, per this plan's own scope guard.

**Verdict: a real, undisclosed behavior change WAS found** -- the opposite of "checked, zero behavior change
found outside this phase's own touched files." Per this plan's own scope guard ("If Task 1's fresh gate
finds a real regression, STOP and report rather than fixing production code here") and its own Step 5
instruction ("fails only on HEAD -> regression: STOP and report (do not tick DI-01)"), this plan does NOT
proceed to Task 2, does NOT edit `docs/FEATURE_PARITY.md`, and does NOT tick `DI-01`.

## Scope Decision -- kettle-compiler-plugin's IrModuleExtractor.kt:429

Recorded here as a named, deliberate decision regardless of the gate's own FAIL verdict above (this
decision is independent of the regression found in `kettle-testkit`, and 100-RESEARCH.md's own Open
Question 1 reasoning holds unchanged either way): `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:429`
has the structurally identical restrictive pattern (`hasDispatchableTwin = !ownerIsValueClass ||
function.overriddenSymbols.isNotEmpty()`, gated to value classes only, the same restriction
`MetadataClassExtractor.kt`'s function-side gate had before 100-02's fix) -- but it backs a genuinely
DIFFERENT extraction path: live Kotlin IR, exercised only when Kettle's own compiler plugin is attached
directly to a `kotlinc` invocation (Kettle's own `kettle-runtime` module and any `kettle-compiler-plugin`
test fixture). Every real published library jar Kettle derives -- including `koin-core-jvm` -- goes through
`kettle-metadata-frontend`'s `MetadataClassExtractor` exclusively; it is never compiled with Kettle's plugin
attached. DI-01's own success criteria (SC1-SC4) are all scoped to the metadata-frontend path and a bare
regression fixture that itself goes through that same path, not through `kettle-compiler-plugin`'s IR
extraction. Widening `IrModuleExtractor.kt` too would be a second, independent generalization with its own
separate test surface (mirroring `ValueClassIrProbeTest.kt`'s own existing precedent) and is therefore left
deliberately out of this phase's scope -- a named, considered decision, not a silent omission. (Given the
regression found above in the metadata-frontend path's own analogous widening, a future attempt to widen
`IrModuleExtractor.kt` the same way should additionally account for the same declared-name-vs-real-JVM-name
divergence risk this gate just measured.)

## Module runs

(Counts summed directly from each module's `build/test-results/test/*.xml`, immediately after the gate run,
before any other Gradle invocation touched those directories, except `kettle-testkit` which also required
the pre-phase-base reproduction run inside a separate, isolated worktree afterward.)

| Module | Tests | Failures | Errors | Skipped | Newest XML timestamp | BUILD line |
|---|---|---|---|---|---|---|
| kettle-model | 144 | 0 | 0 | 0 | 2026-10-23 07:24:09 | `BUILD SUCCESSFUL in 4s` |
| kettle-metadata-frontend | 140 | 0 | 0 | 0 | 2026-10-23 07:24:19 | `BUILD SUCCESSFUL in 5s` |
| kettle-mapper | 405 | 0 | 0 | 0 | 2026-10-23 07:24:28 | `BUILD SUCCESSFUL in 4s` |
| kettle-tasty-emitter | 746 | 0 | 0 | 0 | 2026-10-23 07:26:15 | `BUILD SUCCESSFUL in 1m 43s` |
| kettle-consumer | 44 | 0 | 0 | 0 | 2026-10-23 07:26:37 | `BUILD SUCCESSFUL in 17s` |
| kettle-compiler-plugin | 661 | 0 | 0 | 0 | 2026-10-23 07:39:24 | `BUILD SUCCESSFUL in 12m 39s` |
| kettle-testkit | 349 | **21** | 0 | 1 | 2026-10-23 07:44:03 | **`BUILD FAILED in 4m 31s`** |
| **Total** | **2489** | **21** | **0** | **1** | | |

`kettle-metadata-frontend`'s 140 (vs. 99-GATE-EVIDENCE.md's 137 baseline) reflects this phase's own 3 new
tests (100-01's `StaticOnlyObjectExtractionTest`). `kettle-mapper`'s 405 (vs. 404 baseline) reflects 100-03's
own 1 new test (`JvmStaticObjectMemberMappingTest`'s function-side RED-first test). `kettle-testkit`'s 1 skip
is the standing, pre-existing `ContextReuseCanaryTest` skip (confirmed by name against Phases 95-99's own
gate evidence, unrelated to this phase's own fixtures or to the regression found above).

## Failure attribution

All 21 failures are in 4 test classes, all attributed and reproduced per the "Cross-library behavior-change
check" section above (quoted messages, exact test counts, and the pre-phase-base worktree reproduction are
recorded there rather than duplicated here):

| Test class | Failures | Base-worktree verdict |
|---|---|---|
| `ArrowConsumerProofTest` | 17 | REGRESSION -- all 17 PASS on pre-phase base `9ad1685d`, fail only on HEAD |
| `CompanionFixtureTest` | 1 | REGRESSION -- PASSES on pre-phase base `9ad1685d`, fails only on HEAD |
| `Http4kConsumerProofTest` | 1 | REGRESSION -- PASSES on pre-phase base `9ad1685d`, fails only on HEAD |
| `JsonCompletionConsumerProofTest` | 2 | REGRESSION -- both PASS on pre-phase base `9ad1685d`, fail only on HEAD |

`git worktree list` after removal confirms only the main working tree remains (no leftover `p100-base`).

No other failures occurred anywhere in the 7 touched modules -- `kettle-model`, `kettle-metadata-frontend`,
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-consumer`, and `kettle-compiler-plugin` are all
`BUILD SUCCESSFUL` with zero failures and zero errors. The 3 standing baseline failures named in Phases
97/98/99's own gate evidence (`KettleKmpGroundTruthDualTargetTest`/`MillPluginArrowValidationTest`/
`SbtPluginArrowValidationTest`) live in `kettle-coroutines-runtime`/`kettle-gradle-plugin`, neither of which
is in this phase's own 7-module full suite -- not reproduced or re-confirmed by this gate because they are
out of this gate's own module scope, and they are unrelated to the regression found above.

PHASE100-GATE: FAIL -- a genuine, confirmed regression in 4 OTHER real-library proof-test classes (ArrowConsumerProofTest x17, CompanionFixtureTest x1, Http4kConsumerProofTest x1, JsonCompletionConsumerProofTest x2 = 21 failures), none pre-existing (zero reproduce on the pre-phase base 9ad1685d), caused by this phase's own general fix (100-02/100-03's widened hasDispatchableTwin/jvmOwnerIsStatic computation for KDeclKind.OBJECT) wrongly marking some companion-object members as static-only when their real compiled JVM form is genuinely instance-dispatched -- DI-01 is NOT ticked; Task 2 of this plan does not run.
