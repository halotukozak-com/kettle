# koin-core evidence

## Measured call shapes

`javap -p` against the real cached `koin-core-jvm-4.2.2.jar`:

```
public final class org.koin.java.KoinJavaComponent {
  public static final org.koin.java.KoinJavaComponent INSTANCE;
  private org.koin.java.KoinJavaComponent();
  public static final <T> kotlin.Lazy<T> inject(Class<?>, Qualifier, Function0<ParametersHolder>);
  public static final <T> kotlin.Lazy<T> inject(Class<?>, Qualifier);
  public static final <T> kotlin.Lazy<T> inject(Class<?>);
  public static final <T> T get(Class<?>, Qualifier, Function0<ParametersHolder>);
  public static final <T> T get(Class<?>, Qualifier);
  public static final <T> T get(Class<?>);
  public static final <T> T getOrNull(Class<?>, Qualifier, Function0<ParametersHolder>);
  public static final <T> T getOrNull(Class<?>, Qualifier);
  public static final <T> T getOrNull(Class<?>);
  public static final Koin getKoin();
  // ...all public members are "public static final" -- NONE is a plain instance method.
}
```
**Measured, surprising finding:** `javap -p org.koin.java.KoinJavaComponent | grep -v static` prints only
the private no-arg constructor -- every single public member of this real Kotlin `object` is compiled
STATIC-ONLY. There is no instance-dispatchable form at all for `get`/`getOrNull`/`inject`/`injectOrNull`/
`getKoin`, at any arity. See `## Gaps found` below.

```
public final class org.koin.core.context.GlobalContext implements KoinContext {
  public static final GlobalContext INSTANCE;
  private org.koin.core.context.GlobalContext();
  public Koin get();                                         // real INSTANCE method, non-static
  public Koin getOrNull();
  public KoinApplication startKoin(KoinApplication);
  public KoinApplication startKoin(Function1<KoinApplication, Unit>);
  public void stopKoin();
  ...
}
```
`GlobalContext` is a real Kotlin `object` with genuinely instance-dispatched members (confirmed: no
`static` keyword on any of them) -- the normal, expected compiled shape for a Kotlin `object`, unlike
`KoinJavaComponent` above.

```
public final class org.koin.core.Koin {
  public final <T> T get(Qualifier, Function0<ParametersHolder>);                 // REIFIED (no KClass)
  public final <T> T getOrNull(Qualifier, Function0<ParametersHolder>);           // REIFIED (no KClass)
  public final <T> kotlin.Lazy<T> inject(Qualifier, LazyThreadSafetyMode, Function0<ParametersHolder>); // REIFIED
  public final <T> T get(KClass<?>, Qualifier, Function0<ParametersHolder>);      // working, non-reified
  public final <T> T getOrNull(KClass<?>, Qualifier, Function0<ParametersHolder>);// working, non-reified
  ...
}

public final class org.koin.core.scope.Scope {
  public final <T> T get(Qualifier, Function0<ParametersHolder>);                 // REIFIED (no KClass)
  public final <T> T getOrNull(Qualifier, Function0<ParametersHolder>);           // REIFIED (no KClass)
  public final <T> kotlin.Lazy<T> inject(Qualifier, LazyThreadSafetyMode, Function0<ParametersHolder>); // REIFIED
  public final <T> T get(KClass<?>, Qualifier, Function0<ParametersHolder>);      // working, non-reified
  public final <T> T getOrNull(KClass<?>, Qualifier, Function0<ParametersHolder>);// working, non-reified
  ...
}

public final class org.koin.core.module.Module {
  public final <T> KoinDefinition<T> single(Qualifier, boolean, Function2<Scope, ParametersHolder, T>); // REIFIED
  public final <T> KoinDefinition<T> factory(Qualifier, Function2<Scope, ParametersHolder, T>);         // REIFIED
  public final <T> KoinDefinition<T> factory(Qualifier, Function2<...>, Qualifier);                      // REIFIED
  ...
}

public final class org.koin.dsl.ModuleDSLKt {
  public static final Module module(boolean, Function1<Module, Unit>);   // non-reified, the `module { }` DSL entry
}
public final class org.koin.core.qualifier.QualifierKt {
  public static final StringQualifier named(String);                     // non-reified
  ...
}
```
`org.koin.dsl.module` and `org.koin.core.qualifier.named` -- the two functions the fixture's own
`buildGreeterModule()` imports -- are confirmed exactly as the plan's objective predicted; no import-path
correction was needed.

## Fixture import-path correction

None needed. `org.koin.dsl.module` and `org.koin.core.qualifier.named` matched the plan's objective exactly,
confirmed by `javap -p` before writing `KoinGlue.kt` (see above).

## Derivation report

Verbatim `[KoinCoreRealLibraryConsumerProofTest]`-prefixed output from a fresh `--rerun`
(`./gradlew :kettle-testkit:test --tests "*KoinCoreRealLibraryConsumerProofTest*" --rerun`):

```
Scala matrix leg: 3.9.0
lib jar: .../koin-core-jvm-4.2.2.jar
siblings: [stately-concurrent-collections-jvm-2.1.0.jar, stately-concurrency-jvm-2.1.0.jar, stately-strict-jvm-2.1.0.jar, kotlin-stdlib-2.4.20.jar, annotations-13.0.jar]
fixture jar: .../kettle-testkit-0.1.0-SNAPSHOT-koin-module-fixture.jar
derived jar: .../koin-core-derived.jar
frontEndDiagnostics (10):
  MetadataDiagnostic(subject=org/koin/compiler/hints/KoinConfigurationHint, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=KoinConfigurationHint.kt)
  MetadataDiagnostic(subject=org/koin/core/annotation/KoinDelicateAPI, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=KoinAnnotations.kt)
  MetadataDiagnostic(subject=org/koin/core/annotation/KoinExperimentalAPI, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=KoinAnnotations.kt)
  MetadataDiagnostic(subject=org/koin/core/annotation/KoinInternalApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=KoinAnnotations.kt)
  MetadataDiagnostic(subject=org/koin/core/annotation/KoinViewModelScopeApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=KoinAnnotations.kt)
  MetadataDiagnostic(subject=org/koin/core/module/KoinApplicationDslMarker, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Markers.kt)
  MetadataDiagnostic(subject=org/koin/core/module/KoinDslMarker, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Markers.kt)
  MetadataDiagnostic(subject=org/koin/core/module/OptionDslMarker, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=Markers.kt)
  MetadataDiagnostic(subject=qualifier, reason=extension property (has a receiver type) is not representable here, location=Qualifier.kt)
  MetadataDiagnostic(subject=inMs, reason=extension property (has a receiver type) is not representable here, location=DurationExt.kt)
skipped (16):
  (3x) kettle: expected org/koin/core/component/KoinScopeComponentKt.createScope$default(...), but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
  (5x) kettle: org/koin/java/KoinJavaComponent$.<inject|injectOrNull|get|getOrNull|getKoin> expected ... to be an instance method, but it is static; skipped
  (8x) kettle: expected org/koin/java/KoinJavaComponent.<inject|injectOrNull|get|getOrNull>$default(...), but that host declares no such member (the real $default method genuinely does not exist -- most likely an abstract member); skipped
mapperUnsupported (190):
  184x reified type parameter [tracked as FUTURE-01] -- across FactoryOf(23), New(23), ScopedFactoryOf(23), ScopedOf(23), SingleOf(23), CreateDSL(22), org.koin.core.Koin(9), org.koin.core.parameter.ParametersHolder(7), org.koin.core.scope.Scope(7), org.koin.core.module.Module(3), Module(3), InjectProperty(3), org.koin.core.extension.ExtensionManager(2), org.koin.dsl.ScopeDSL(2), ModuleExt(2), KoinComponent(2), KoinScopeComponent(1)
  3x default argument [tracked as FIDELITY-01] -- ModuleExt.createDefinition (2), KoinScopeComponent.createScope (1)
  3x type alias [v1 representability limit] -- org.koin.core.definition.Definition, org.koin.core.definition.OnCloseCallback, org.koin.core.module.dsl.DefinitionOptions
derived .tasty entries: [76 top-level classes/package-facades, including org/koin/core/Koin.tasty, org/koin/core/KoinApplication.tasty, org/koin/core/component/KoinComponent.tasty, org/koin/core/context/GlobalContext.tasty, org/koin/core/module/Module.tasty, org/koin/core/scope/Scope.tasty, org/koin/dsl/ModuleDSL$package.tasty, org/koin/java/KoinJavaComponent.tasty, ...]
```

The 184-entry reified family confirms koin-core's own billing as the sweep's highest reified-generics-density
candidate: beyond the seven call sites this plan's smoke test deliberately attempts (below), the WHOLE jar's
own `SingleOf`/`FactoryOf`/`ScopedOf`/`ScopedFactoryOf`/`New`/`CreateDSL` convenience-DSL facades (each
generating ~23 reified overloads per class/constructor arity) and `Koin`/`Scope`/`ParametersHolder`/
`ExtensionManager`'s own OTHER reified members are refused identically. None of these extra 177 reified
entries is called by this plan's smoke test; a non-empty library-wide skip list is not itself a failure
(`89-ACCEPTANCE-TEMPLATE.md` §5, gate per call site, not per jar).

## Call-site gate

`requiredWorking` (the non-reified entry points this plan's own smoke test actually calls): `GlobalContext`
(the companion/module-facade entry point: `.startKoin`/`.get`/`.stopKoin`) and `KoinApplication.modules`.
Neither name appears, by EXACT subject/declaration-owner match (not substring), anywhere in `skipped`,
`frontEndDiagnostics`, or `mapperUnsupported`. (A naive substring check on `"KoinApplication"` would
false-positive on the unrelated `org/koin/core/module/KoinApplicationDslMarker` annotation class --
measured directly, an earlier draft of this gate failed for exactly that reason before the exact-match
fix was made.)

`Koin.get`/`Scope.get` (the real, working, non-reified `KClass`-taking overloads this plan's smoke test
also calls) are deliberately NOT asserted absent from `mapperUnsupported` here: the report's own
declaration-name format (`"$ownerFullName.$name"`, no parameter list) cannot distinguish these working
overloads from their reified no-`KClass` siblings sharing the IDENTICAL owner.member name
(`"org.koin.core.Koin.get"` / `"org.koin.core.scope.Scope.get"`) -- both the reified sibling's own
`mapperUnsupported` entry (asserted present below, as one of the seven) and the real working `KClass`-taking
overload are real, measured facts, but this string-based report format cannot tell them apart. Task 3's own
real `-Werror` compile and JVM execution of the exact `KClass`-taking spelling is the authoritative
confirmation instead (see `## Smoke results` below -- all three `Koin.get(KClass, ...)` call shapes
compiled and ran correctly, returning real, correct values).

## The seven pinned reified refusals

All seven confirmed present in `mapperUnsupported`, by exact `declarationName` match, each tagged
`REIFIED_TYPE_PARAMETER`/`FUTURE-01`:

| Declaration | Exact rendered `declarationName` | Where found | Working non-reified twin |
|---|---|---|---|
| `KoinComponent.get` (extension on the `KoinComponent` interface) | `KoinComponent.get` | `mapperUnsupported` | `KoinJavaComponent.get(Class, ...)` (TASTY/compile-time fine, but see `## Gaps found` -- genuinely broken at runtime for an unrelated reason) / `Koin.get(KClass, ...)` (confirmed working) |
| `KoinComponent.inject` (same file) | `KoinComponent.inject` | `mapperUnsupported` | `KoinJavaComponent.inject(Class, ...)` (same runtime caveat) |
| `Scope.get` (no-`KClass` overload) | `org.koin.core.scope.Scope.get` | `mapperUnsupported` (shared name with the working `KClass` overload -- see Call-site gate note) | `Scope.get(KClass, ...)` |
| `Scope.getOrNull` (no-`KClass` overload) | `org.koin.core.scope.Scope.getOrNull` | `mapperUnsupported` | `Scope.getOrNull(KClass, ...)` |
| `Scope.inject` | `org.koin.core.scope.Scope.inject` | `mapperUnsupported` | none (no non-reified public twin exists for `Scope.inject` specifically; the library-wide skip list above shows `Scope` carries 7 total reified members) |
| `Module.single` | `org.koin.core.module.Module.single` | `mapperUnsupported` | none (registration has no non-reified public twin -- the fixture's own `KoinGlue.kt` builds it via this exact reified DSL, compiled by real `kotlinc`, never derived) |
| `Module.factory` | `org.koin.core.module.Module.factory` | `mapperUnsupported` | none, same reason |

`KOIN-CORE-REIFIED-REFUSALS-CONFIRMED: 7 of 7` (printed verbatim by the test).

## Gaps found (beyond the expected seven reified refusals)

**Gap 1 (taxonomy 2/3, newly discovered, NOT one of the seven) -- `KoinJavaComponent`'s own object members
are compiled static-only.** `org.koin.java.KoinJavaComponent` -- the template's originally-locked smoke-test
entry point (`89-ACCEPTANCE-TEMPLATE.md` §7) -- is a real Kotlin `object`, but `javap -p` confirms every
single one of its public members (`get`/`getOrNull`/`inject`/`injectOrNull`/`getKoin`, at every arity) is
compiled STATIC-ONLY: zero instance-dispatchable form exists anywhere on the class. Kettle's object-member
runtime backing always expects an instance-dispatchable form (confirmed by the report's own 5
"expected ... to be an instance method, but it is static" skip entries, plus 8 more `$default`-bridge skips
expecting a leading instance parameter that does not exist on this static-only class). The TASTY signature
for `KoinJavaComponent.get(Class)` still emits fine and compiles under `-Werror` (confirmed: the dedicated
test below compiles successfully), but invoking it from a real Scala consumer throws
`java.lang.NoSuchMethodError: 'java.lang.Object org.koin.java.KoinJavaComponent$.get(java.lang.Class)'`,
wrapped in a `java.lang.reflect.InvocationTargetException` by the JVM's own reflective invocation path --
confirmed, pinned by exact exception class and message, in a dedicated isolated test
(`KoinCoreRealLibraryConsumerProofTest`'s `UNEXPECTED GAP` test method). Not fixed, per the milestone's
scope override. This plan instead uses `GlobalContext` (confirmed via `javap -p` to have genuine
instance-dispatched members, the NORMAL compiled shape for a Kotlin `object`) as the real companion/
module-facade entry point for its own value-asserted smoke assertions.

**Gap 2 (taxonomy 4-adjacent, pre-existing `kettle-testkit` infrastructure gap, NOT specific to koin-core) --
`ConsumerJarOracle.kotlinStdlibJar` resolves to `kettle-runtime`'s DERIVED `kotlin-stdlib-derived.jar`,
not the real published `kotlin-stdlib` jar, inside `kettle-testkit`'s own test JVM.** That helper's own
documented assumption ("kotlin.Unit's own class file already lives inside the real kotlin-stdlib jar on
this module's own runtime classpath") is measured FALSE specifically for `kettle-testkit`, because
`kettle-testkit:test`'s project dependency on `kettle-runtime` shadows the real stdlib jar for
`kotlin.Unit::class.java`'s own code source. Measured directly: that derived jar's own
`kotlin.collections.ArrayDeque`/`AbstractMutableList` pair is internally inconsistent (`ArrayDeque` overrides
a method the derivation pass marked `final` on `AbstractMutableList`), producing
`java.lang.IncompatibleClassChangeError: class kotlin.collections.ArrayDeque overrides final method
kotlin.collections.AbstractMutableList.size()I` the first time any real-library call path in this whole
sweep milestone actually touches that pair at runtime -- koin-core's own `Scope` class does, via its
`ThreadLocal<ArrayDeque<ParametersHolder>>` field, the moment `GlobalContext.startKoin{}` is called. This is
a real, previously-unknown, pre-existing gap in shared `kettle-testkit` infrastructure, unrelated to
koin-core's own derivation, and is NOT fixed here (touching `ConsumerJarOracle.kt` is out of this plan's own
file scope and could affect every other sweep test that already passes against it silently). Worked around,
in this plan's OWN test file only, by selecting the real, already-resolved `kotlin-stdlib-2.4.20.jar` from
`koinCoreProbe`'s own resolved sibling list and ordering it ahead of every other jar via a direct
`ScalaOracle.invokeObjectMethod` call (`KoinCoreRealLibraryConsumerProofTest.runReal`), bypassing
`ConsumerJarOracle.run`'s own hard-coded (and, for this module, wrong) stdlib selection -- never editing
`ConsumerJarOracle.kt` itself. Confirmed, independently, with a plain Java reproduction outside Gradle/Scala
entirely: the real stdlib jar alone (no Kettle derivation involved) calls `GlobalContext.startKoin`/`.get`
cleanly; adding the derived stdlib jar ahead of it on the classpath reproduces a classloading failure.

Neither gap is one of the seven already-known, already-expected reified refusals; both are disclosed here
as newly-discovered Known gaps per the milestone's scope override, not fixed.

## Smoke results

4 planned value-asserted assertions (floor: 4; categories exercised: `generics` [`KClass`-typed retrieval via
`Koin.get`], `companion/object factory` [`GlobalContext`], `defaultArgs` [`Koin.get`'s `@JvmOverloads`-
defaulted `qualifier`/`parameters` across differing arities]) plus the isolated, pinned `KoinJavaComponent`
gap test (not counted among the 4, matching this plan's own gap-pinning policy for an unexpected finding).

Measured verbatim JUnit `system-out`:

```
KOIN-CORE-E2E-1: hello from koin
KOIN-CORE-E2E-2: alt hello
KOIN-CORE-E2E-3: hello from koin|true
KOIN-CORE-KOINJAVACOMPONENT-GAP-THROWN: java.lang.reflect.InvocationTargetException
KOIN-CORE-KOINJAVACOMPONENT-GAP-CAUSE: java.lang.NoSuchMethodError: 'java.lang.Object org.koin.java.KoinJavaComponent$.get(java.lang.Class)'
```

| # | Probe | Expected | Actual (measured) | Result |
|---|---|---|---|---|
| 1 | `GlobalContext.startKoin{modules(fixture)}` then `Koin.get(KClass(Greeter), null, null)` -- default binding | `hello from koin` | `hello from koin` | PASS |
| 2 | Same started instance, `Koin.get(KClass(Greeter), named("alt"), null)` -- qualifier-scoped binding | `alt hello` | `alt hello` | PASS |
| 3a | `Koin.get(KClass(Greeter))` (1-arg, omitting `qualifier`/`parameters`) | `hello from koin` | `hello from koin` | PASS |
| 3b | `shortest == explicit` (structural equality between the omit-default and fully-explicit-arguments overloads) | `true` | `true` | PASS |

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| koin-core | PARTIAL | 4/4 real smoke assertions pass (floor); 7/7 expected reified refusals confirmed by exact name (disclosure, not counted among the 4); 1 newly-discovered gap (`KoinJavaComponent`) isolated and pinned separately | generics, companion/object factory, defaultArgs | 16 (`skipped`), 190 (`mapperUnsupported`: 184 reified, 3 default-argument, 3 type-alias) | 0 on the 4 planned assertions' own call sites; 16 on `KoinJavaComponent`/`KoinScopeComponentKt` (none of which the 4 planned assertions touch) | 2 (the `KoinJavaComponent` static-only-object gap) and a 4-adjacent pre-existing `kettle-testkit` infra gap (`ConsumerJarOracle.kotlinStdlibJar`'s stdlib-jar mis-selection), both newly discovered, neither one of the seven already-known reified refusals | `stately-concurrency-jvm-2.1.0.jar`; `stately-concurrent-collections-jvm-2.1.0.jar`; `stately-strict-jvm-2.1.0.jar` (all three, per `89-RESOLUTION-EVIDENCE.md`'s own corrected count) |

KOIN-CORE-VERDICT: PARTIAL

This is the correct, expected outcome per ROADMAP Phase 91 success criterion 4: not FULL PASS, because
koin-core's registration/retrieval reified family (`single<T>{}`/`factory<T>{}`/`KoinComponent.get`/
`Scope.get`/`.getOrNull`/`.inject`) is refused by design and has no non-reified public twin for
registration; not BLOCKED, because the real companion/module-facade non-reified surface
(`GlobalContext.startKoin`/`.get`/`.stopKoin` plus `Koin.get(KClass, ...)`) is fully usable and
value-asserted working, end to end, through a real derived jar and a real fixture-built `Module` registered
via the real, reified `single<T>{}` DSL.
