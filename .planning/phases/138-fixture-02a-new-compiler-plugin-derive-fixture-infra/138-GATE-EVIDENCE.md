# Phase 138 Gate Evidence (closing plan 138-05)

Verdict: **PHASE138-GATE: PASS** (Scala 3.9.0, single leg; no matrix-leg claim is made).

- AFTER run: detached worktree at `c4cd5080` (HEAD after the 138-05 runtime-error fixture commit; contents of the
  tracked tree identical to the main tree's HEAD for every file the phase touched), command
  `./gradlew :kettle-compiler-plugin:test :kettle-testkit:test --continue --rerun-tasks --console=plain`,
  wall clock 887 s (14 m 47 s), `BUILD FAILED` only because of the pre-existing failing families below
  (exit 1 expected: 146 plugin + 10 testkit failures, all in the frozen baselines).
- Case lists rendered from `build/test-results/test/*.xml` with `.planning/phases/118-classdefmapping-kt-file-split/scripts/cases.py`
  (`LC_ALL=C sort`), committed as `138-AFTER-plugin.cases` and `138-AFTER-testkit.cases`.
- BEFORE: frozen at `66c3adf1` (`138-BEFORE-plugin.cases`, `138-BEFORE-testkit.cases`), captured at base `7b19fd04`.

## Parity table

| module | BEFORE total | PASS | FAIL | SKIP | AFTER total | PASS | FAIL | SKIP |
|---|---|---|---|---|---|---|---|---|
| kettle-compiler-plugin | 666 | 517 | 149 | 0 | 683 | 537 | 146 | 0 |
| kettle-testkit | 408 | 397 | 10 | 1 | 408 | 397 | 10 | 1 |

Only the two modules above are touched by the phase: `git diff --name-only 66c3adf1~1..c4cd5080 -- . ':!.planning'`
lists 208 paths, all under `kettle-compiler-plugin/src/test/` (six migrated Kotlin test classes, the three
`fixture/` Kotlin files, the `pluginDeriveFixtures/` resource tree). `kettle-testkit` has zero changed files in the
range; it is gated anyway because the new runner calls its main-source helpers.

## kettle-testkit

`diff 138-BEFORE-testkit.cases 138-AFTER-testkit.cases` is EMPTY (exit 0). The 10 FAIL and 1 SKIP are the same
`class#name` entries as in the baseline (the pre-existing kettle-testkit failures reproduced in the Phase 132/133/134
gates). No `Community2AllEightCollisionTest`-era difference appears, because the BEFORE baseline was captured on a
tree that already contains it (base `7b19fd04` is after the Phase 134 close); the comparison is by `class#name`
and there is nothing to explain.

## kettle-compiler-plugin: arithmetic

- Removed: 42 lines = 6 ActualDeclarationKind + 2 DataClassUnapply + 2 JvmStatic + 8 ConstructorDefault + 4 ArrowEither
  + 20 ValueClass migrated `@Test` methods. 39 were PASS, 3 were baseline FAIL.
- Added: 59 lines, all PASS = 49 `PluginDeriveFixtureFactoryTest` dynamic cases (48 migrated fixtures from plans
  01-04, plus `runtime-error-consumer-throws` from this plan) + 10 `PluginDeriveEmitChecksTest` cases (plan 138-06 runner tests).
- PASS: 517 - 39 + 59 = 537. FAIL: 149 - 3 = 146. Total: 666 - 42 + 59 = 683. All three match the measured run.
- Outcome changes among the other 624 shared cases: none (the diff contains no line other than the removals and
  additions below; the set of AFTER failures minus the set of BEFORE failures is empty).
- Method-to-folder ratio: 42 methods became 48 folders (not 1:1). ConstructorDefault 8 methods -> 12 folders (four
  methods compile two consumers each), ValueClass 20 -> 21 (the name-absent method has independent ok/bad compiles),
  ArrowEither 4 -> 5 (variance test split widen/narrow). The other 3 files are 1:1 (6, 2, 2).

### Classification of every diff line

Kind A, removed (42, each an intentional migration; a Kind-A line whose status is FAIL is a baseline `[E018]`
failure that the real `.scala` fixture now passes):

- ActualDeclarationKindAcceptanceTest#actual annotation class is applied and reflectively readable, with no tasty on either side(Path) PASS
- ActualDeclarationKindAcceptanceTest#actual class with actual constructor, actual val and actual companion object(Path) PASS
- ActualDeclarationKindAcceptanceTest#actual fun(Path) PASS
- ActualDeclarationKindAcceptanceTest#actual interface implemented from Scala and passed back to Kotlin(Path) PASS
- ActualDeclarationKindAcceptanceTest#actual object(Path) PASS
- ActualDeclarationKindAcceptanceTest#actual val(Path) PASS
- ArrowEitherAcceptanceTest#a scala 3 consumer constructs and reads an Either Left(Path) PASS
- ArrowEitherAcceptanceTest#a scala 3 consumer constructs and reads an Either Right(Path) PASS
- ArrowEitherAcceptanceTest#an exhaustive match over Left and Right compiles under -Werror and executes both branches(Path) FAIL
- ArrowEitherAcceptanceTest#declaration-site variance on Either survives to the use site(Path) FAIL
- ConstructorDefaultAcceptanceTest#a NON-trailing defaulted constructor parameter can be omitted, positionally and by name(Path) PASS
- ConstructorDefaultAcceptanceTest#a Scala consumer constructs a Kotlin class omitting its trailing defaulted constructor parameter(Path) PASS
- ConstructorDefaultAcceptanceTest#a data class with a defaulted constructor parameter is constructible via new -- the companion apply form is a scoped gap(Path) FAIL
- ConstructorDefaultAcceptanceTest#a non-trailing and a trailing defaulted constructor parameter can be omitted together(Path) PASS
- ConstructorDefaultAcceptanceTest#a secondary constructor WITH a default is refused, its primary constructor stays usable(Path) PASS
- ConstructorDefaultAcceptanceTest#a sibling declaration in the same file is unaffected(Path) PASS
- ConstructorDefaultAcceptanceTest#the full-arity constructor call still works unchanged -- regression(Path) PASS
- ConstructorDefaultAcceptanceTest#two non-adjacent non-trailing defaulted constructor parameters can be omitted together(Path) PASS
- DataClassUnapplyAcceptanceTest#a destructured field keeps its real TASTY type, not Any(Path) PASS
- DataClassUnapplyAcceptanceTest#a match with the wrong arity does not compile(Path) PASS
- JvmStaticObjectMemberAcceptanceTest#the IR plugin path forwards a plain object's JvmStatic val with zero runtime-backing skips(Path) PASS
- JvmStaticObjectMemberAcceptanceTest#the metadata path forwards a plain object's JvmStatic val with zero runtime-backing skips(Path) PASS
- ValueClassAcceptanceTest#a Kettle-derived interface-implementing value class dispatches compareTo correctly on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a Scala consumer constructs a derived value class via its companion apply and it round-trips(Path) PASS
- ValueClassAcceptanceTest#a Scala consumer round-trips a value-class param and return, dual-channel, and it executes to 6_0(Path) PASS
- ValueClassAcceptanceTest#a Scala-constructed value class round-trips through a nullable parameter and return on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a String-underlying value class round-trips greet-label to hi bob(Path) PASS
- ValueClassAcceptanceTest#a nested value class with an interface-implementing intermediate level constructs, dispatches and erases on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a nested value class with an interface-implementing level round-trips through nullable and generic positions on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a non-primitive-underlying value class (List underlying, the NonEmptyList shape) now round-trips(Path) PASS
- ValueClassAcceptanceTest#a nullable value class is representable -- boxNullable(null) typechecks from Scala(Path) PASS
- ValueClassAcceptanceTest#a nullable value class round-trips on a real JVM for both the null and non-null case(Path) PASS
- ValueClassAcceptanceTest#a plain nested value class round-trips through nullable and generic positions on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a plain nested value-class chain constructs from Scala via its companion apply on a real JVM(Path) PASS
- ValueClassAcceptanceTest#a value class at a generic position is now representable and callable with an empty list(Path) PASS
- ValueClassAcceptanceTest#a value class nested inside another value class erases to its root Int at a direct position(Path) PASS
- ValueClassAcceptanceTest#a value class passes through an Any-typed direct function parameter and return on a real JVM(Path) PASS
- ValueClassAcceptanceTest#an Any-typed value-class position round-trips the correct boxed value on a real JVM(Path) PASS
- ValueClassAcceptanceTest#an interface-implementing value class now round-trips -- iface-impl guard narrowed(Path) PASS
- ValueClassAcceptanceTest#an ordinary function in the SAME module as a refused value-class-typed one still works end to end(Path) PASS
- ValueClassAcceptanceTest#real kotlin time Duration dispatches compareTo correctly through its real bridge on a real JVM(Path) PASS
- ValueClassAcceptanceTest#the value-class name is absent from emitted TASTY -- the consumer sees Double, never Meters(Path) PASS

Kind B, added (59, all PASS, each an intentional new case):

- fixture.PluginDeriveEmitChecksTest#a check that needs an unobservable channel fails loudly instead of passing vacuously(Path) PASS
- fixture.PluginDeriveEmitChecksTest#a setup without emit keys has no emit checks(Path) PASS
- fixture.PluginDeriveEmitChecksTest#expectClassWithoutTasty needs the class present and the tasty absent(Path) PASS
- fixture.PluginDeriveEmitChecksTest#expected warnings cannot be combined with no-kettle-warnings(Path) PASS
- fixture.PluginDeriveEmitChecksTest#expected warnings need exact count and one distinct match per paragraph(Path) PASS
- fixture.PluginDeriveEmitChecksTest#no-kettle-warnings passes on a clean emit and fails on a warning(Path) PASS
- fixture.PluginDeriveEmitChecksTest#no-runtime-backing-skips honours its scope(Path) PASS
- fixture.PluginDeriveEmitChecksTest#noWarningsMentioning flags only a warning that names the symbol(Path) PASS
- fixture.PluginDeriveEmitChecksTest#the runner fails a warning-emitting fixture under no-kettle-warnings and passes it under expected warnings(Path) PASS
- fixture.PluginDeriveEmitChecksTest#unknown emitChecks tokens, unknown keys and a scope without its check fail fast(Path) PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-annotation-class -- a KMP actual annotation class is applied and reflectively readable PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-class-ctor-val-companion -- a KMP actual class's constructor, instance members and companion factory all execute from a real Scala consumer PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-fun -- a KMP actual top-level function returns the real jvm actual value to a real Scala consumer PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-interface-passed-back -- a Scala implementation of a KMP actual interface is passed back into Kotlin and forwards through, while also being called directly PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-object -- a KMP actual object's member executes the real jvm actual implementation from a real Scala consumer PASS
- fixture.PluginDeriveFixtureFactoryTest#actual-val -- a KMP actual top-level val reads the real jvm actual value from a real Scala consumer PASS
- fixture.PluginDeriveFixtureFactoryTest#arrow-either-exhaustive-match -- an exhaustive match over Either Left and Right compiles under -Werror and both branches dispatch and execute PASS
- fixture.PluginDeriveFixtureFactoryTest#arrow-either-left -- a Scala 3 consumer constructs and reads back an arrow Either.Left, covering the Left branch and not only the happy Right path PASS
- fixture.PluginDeriveFixtureFactoryTest#arrow-either-right -- a Scala 3 consumer constructs and reads back an arrow Either.Right through the cached real arrow-core derivation PASS
- fixture.PluginDeriveFixtureFactoryTest#arrow-either-variance-narrow -- declaration-site covariance on Either survives to the use site: narrowing Either[String, Int] to Either[Nothing, Int] is rejected PASS
- fixture.PluginDeriveFixtureFactoryTest#arrow-either-variance-widen -- declaration-site covariance on Either survives to the use site: Either[Nothing, Int] widens to Either[String, Int] PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-data-class-new -- a data class with a defaulted constructor parameter is constructible via new, omitting the default PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-full-arity-regression -- the full-arity constructor call still works unchanged next to the reduced-arity overload PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-new-companion-apply-gap -- the companion apply form Point(1) is a scoped gap: apply stays full-arity-only so scalac reports the missing argument PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-nontrailing-and-trailing-full-arity -- the full-arity call on a class with a non-trailing and a trailing default still works PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-nontrailing-and-trailing-omit -- a non-trailing and a trailing defaulted constructor parameter can be omitted together PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-nontrailing-omit-named -- a non-trailing defaulted constructor parameter can be omitted by name PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-nontrailing-omit-positional -- a non-trailing defaulted constructor parameter can be omitted positionally PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-secondary-ctor-refused -- a secondary constructor with a default is refused but the primary constructor stays usable and executes PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-sibling-unaffected -- a sibling declaration in the same file as defaulted-constructor classes is unaffected PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-trailing-omit -- a Scala consumer omitting the trailing defaulted constructor parameter gets kotlinc's real default (3 * 5) PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-two-nonadjacent-nontrailing-omit-named -- two non-adjacent defaulted constructor parameters can be omitted together by name PASS
- fixture.PluginDeriveFixtureFactoryTest#ctordefault-two-nonadjacent-nontrailing-omit-positional -- two non-adjacent defaulted constructor parameters can be omitted together positionally PASS
- fixture.PluginDeriveFixtureFactoryTest#jvmstatic-derived-jar -- a plain object's JvmStatic vals and a companion's JvmStatic val forward correctly through the derived-jar metadata route PASS
- fixture.PluginDeriveFixtureFactoryTest#jvmstatic-ir-plugin -- a plain object's JvmStatic vals and a companion's JvmStatic val forward correctly through the IR-plugin derivation route PASS
- fixture.PluginDeriveFixtureFactoryTest#runtime-error-consumer-throws -- a derived Kotlin class is usable from a Scala consumer whose entry point then throws; the thrown cause chain carries the message PASS
- fixture.PluginDeriveFixtureFactoryTest#unapply-wrong-arity -- a pattern with the wrong arity against an emitted data class is rejected by scalac, proving the arity comes from the emitted TASTY PASS
- fixture.PluginDeriveFixtureFactoryTest#unapply-wrong-type -- a destructured Int field is not assignable to String, proving the field type scalac sees comes from the emitted TASTY and not Any PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-any-position-param-return -- a value class passes through an Any-typed direct function parameter and return on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-any-typed-position -- an Any-typed value-class position round-trips the correct boxed value on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-construct-companion-apply -- a Scala consumer constructs a derived value class via its synthesized companion apply and it round-trips PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-duration-comparator -- real kotlin.time.Duration dispatches compareTo correctly through its real bridge on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-generic-position -- a value class at a generic position is representable and callable with an empty list PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-interface-impl -- an interface-implementing value class round-trips at a direct position PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-meters-dual-channel -- a Scala consumer round-trips a value-class param and return at a direct position, erased to Double, and it executes to 6.0 PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-name-absent-bad -- the value-class name is absent from emitted TASTY: a consumer passing a kettle.sample.Meters where the erased Double is expected is rejected with a type mismatch PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-name-absent-ok -- the value-class name is absent from emitted TASTY: a consumer writing the erased type literally (Double => Double) compiles and executes PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nested-companion-apply -- a plain nested value-class chain constructs from Scala via its companion apply on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nested-direct-position -- a value class nested inside another value class erases to its root Int at a direct position, two and three levels deep PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nested-interface-intermediate -- a nested value class with an interface-implementing intermediate level constructs, dispatches and erases on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nested-interface-nullable-generic -- a nested value class with an interface-implementing level round-trips through nullable and generic positions on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nested-nullable-generic -- a plain nested value class round-trips through nullable and generic positions on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nonprim-nonemptylist -- a non-primitive-underlying value class (List underlying, the NonEmptyList shape) round-trips PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nullable-both-cases -- a nullable value class round-trips on a real JVM for both the null and non-null case PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nullable-representable -- a nullable value class is representable: boxNullable(null) typechecks from Scala PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-nullable-roundtrip -- a Scala-constructed value class round-trips through a nullable parameter and return on a real JVM, and null comes back as null PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-ordinal-dispatch -- a Kettle-derived interface-implementing value class dispatches compareTo correctly on a real JVM PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-refused-sibling-unaffected -- an ordinary function in the same module as a value-class-typed one still works end to end PASS
- fixture.PluginDeriveFixtureFactoryTest#valueclass-string-underlying-greet -- a String-underlying value class round-trips greet-label to hi bob PASS

No line is neither Kind A nor Kind B: zero unexplained differences.

## The 146 remaining failures

All 146 are in the frozen BEFORE failing set (149 minus the 3 Kind-A FAIL lines above). They are the pre-existing
IntelliJ-collapsed-embedded-Scala `[E018]` family; their fix is deferred to the last project phase by user decision
and this phase does not touch them. The 3 that disappeared were fixed incidentally because their fixture
replacements are real `.scala` files: `ArrowEither` exhaustive-match, `ArrowEither` variance,
`ConstructorDefault` data-class new / apply gap.

## Modes and outcomes: proven versus not proven

| mode / outcome | status | committed proof |
|---|---|---|
| `mode=new-plugin-derive` | PROVEN | every fixture except the two below |
| `mode=new-plugin-derive(derived-jar-mode)` | PROVEN | `jvmstatic-derived-jar` |
| `arrowCore=true` (cached classpath) | PROVEN | 5 `arrow-either-*` folders (first 40.6 s, others under 2 s) |
| `expect=success` | PROVEN | 40+ folders |
| `expect=compile-error` | PROVEN | `unapply-wrong-arity`, `unapply-wrong-type`, `ctordefault-new-companion-apply-gap`, `arrow-either-variance-narrow`, `valueclass-name-absent-bad` |
| blank `scalaOptions=` | PROVEN | the compile-error folders above that use it |
| `expect=runtime-error` | PROVEN (this plan) | `runtime-error-consumer-throws`: Kotlin `Guard` class derived, Scala `Consumer.run` throws `IllegalStateException("fixture-over-limit")`; logged chain `java.lang.reflect.InvocationTargetException: null <- java.lang.IllegalStateException: fixture-over-limit`; `expected.check` is a substring of that chain; PASS in the full run |
| `expect=crash` | IMPLEMENTED BUT UNPROVEN | no real scalac internal-assertion fixture exists in the old tests at `7b19fd04` (the only `scala.MatchError: 162` mention, `AppliedParentAcceptanceTest`, asserts the crash is ABSENT). A contrived crash was not invented. |
| emit-time keys (`emitChecks`, `runtimeBackingSkipScope`, `noWarningsMentioning`, `expectClassWithoutTasty`, `expected.warnings`) | PROVEN by 38 fixtures (plan 138-06) plus 10 runner tests, including a negative control through the real runner |

## Disclosed gaps (carried forward, not fixed here)

1. The plain-JVM control half of the old multiplatform annotation-class test (warnings on a second, `actual`-stripped
   compile of the same source) is not covered: a fixture folder has exactly one derivation. The class-present /
   tasty-absent half is covered by `expectClassWithoutTasty` on `actual-annotation-class`.
2. `no-kettle-warnings` and `expectClassWithoutTasty` are unavailable in derived-jar mode (the channel is not
   exposed there); they fail loudly in that mode rather than pass vacuously.
3. `expect=crash` is implemented but unproven (see above).
4. Exclusions beyond the 3 in 138-RESEARCH.md (ConstructorDefault DefaultConstructorMarker test, JvmStatic ASM
   `INVOKESTATIC` test, ValueClass Arrow baseline-count test): 2 categories, 6 methods.
   - 4 `DataClassUnapplyAcceptanceTest` methods that are compile-success-only because Kettle emits an empty
     `Point$` carrier with no real `unapply` body (executing would throw `NoSuchMethodError`);
   - 2 `ArrowEitherAcceptanceTest` methods that branch on live runtime state (`warningsMentioning("Either")`,
     `compiled.success`), which a static `expect=` cannot express.
   Also stays Kotlin: the ArrowEither discovery test (no Scala compile) and the ActualDeclarationKind tasty-parity test.
5. 10 of the 48 migrated fixtures carry no emit-time checks because their originals asserted none (5 arrow-either,
   2 unapply-wrong-*, valueclass-name-absent-ok/-bad, valueclass-refused-sibling-unaffected).
6. Several fixtures are deliberately stricter than their originals (they now also execute the entry point):
   `arrow-either-variance-widen`, `valueclass-nullable-representable`, `valueclass-duration-comparator`, and the
   two-invocation entry points in `valueclass-nested-direct-position` / `-any-position-param-return`.
7. The stale premise of the old `name-absent-bad` test ("`Meters` is unresolvable") was replaced by the measured E007
   diagnostic (`Meters` resolves but is not accepted where `Double` is expected).

## Hand-off to Phase 139

Bulk migration of the remaining Cluster 1 sites (about 100+) can use all modes and the emit-check keys;
`137-TRIAGE.md` remains the site list.
