# jackson-module-kotlin evidence

## Measured call shapes

`javap -p` against the cached `jackson-module-kotlin-2.22.4.jar`:

```
public final class com.fasterxml.jackson.module.kotlin.ExtensionsKt {
  public static final ... kotlinModule(Function1<...>);
  public static ... kotlinModule$default(Function1, int, Object);
  public static final ... jsonMapper(Function1<...>);
  public static ... jsonMapper$default(Function1, int, Object);
  public static final com.fasterxml.jackson.databind.ObjectMapper jacksonObjectMapper();
  public static final com.fasterxml.jackson.databind.ObjectMapper jacksonObjectMapper(Function1<? super KotlinModule$Builder, Unit>);
  public static ... jacksonObjectMapper$default(Function1, int, Object);
  public static final ... jacksonMapperBuilder();
  public static final ... jacksonMapperBuilder(Function1<...>);
  public static ... jacksonMapperBuilder$default(...);
  public static final ObjectMapper registerKotlinModule(ObjectMapper);
  public static final ObjectMapper registerKotlinModule(ObjectMapper, Function1<...>);
  public static ... registerKotlinModule$default(...);
  public static final <T> TypeReference<T> jacksonTypeRef();                                  // reified
  public static final <T> T readValue(ObjectMapper, JsonParser);                               // reified
  public static final <T> MappingIterator<T> readValues(ObjectMapper, JsonParser);             // reified
  public static final <T> T readValue(ObjectMapper, File|URL|String|Reader|InputStream|byte[]);// reified (6 overloads)
  public static final <T> T treeToValue(ObjectMapper, TreeNode);                               // reified
  public static final <T> T convertValue(ObjectMapper, Object);                                // reified
  public static final <T> T readValueTyped(ObjectReader, JsonParser);                          // reified
  public static final <T> Iterator<T> readValuesTyped(ObjectReader, JsonParser);                // reified
  public static final <T> T treeToValue(ObjectReader, TreeNode);                                // reified
  public static final <T, U> ObjectMapper addMixIn(ObjectMapper);                               // reified (3 overloads total incl. JsonMapper.Builder / MapperBuilder)
  public static final <T, U> JsonMapper$Builder addMixIn(JsonMapper$Builder);                    // reified
  public static final <M extends MapperBuilder<?, M>, T, U> M addMixIn(M);                       // reified
  public static final <T> MutableConfigOverride configOverride(ObjectMapper);                   // reified
  public static final <T> MutableConfigOverride configOverride(Module$SetupContext);             // reified
  // plus non-Kotlin-metadata-relevant ArrayNode/ObjectNode operator helpers (plus/minus/contains/plusAssign/minusAssign)
}

public final class com.fasterxml.jackson.module.kotlin.KotlinModule extends SimpleModule {
  public static final KotlinModule$Companion Companion;
  private KotlinModule(int, boolean, boolean, boolean, boolean, boolean, boolean, boolean);      // real primary ctor, private
  public com.fasterxml.jackson.module.kotlin.KotlinModule();                                     // public no-arg secondary ctor (NEVER call: source-annotated @Deprecated(HIDDEN), invisible to javap/Scala but confirmed against the real 2.22.4 Kotlin source)
  private KotlinModule(KotlinModule$Builder);                                                    // the Builder-backed ctor Builder.build() actually uses
  public void setupModule(Module$SetupContext);
  // getModuleName is NOT listed here -- see below, it is inherited unmodified from jackson-databind's SimpleModule, not a Kotlin override.
}

public final class com.fasterxml.jackson.module.kotlin.KotlinModule$Builder {
  public com.fasterxml.jackson.module.kotlin.KotlinModule$Builder();
  public final int getReflectionCacheSize();
  public final KotlinModule$Builder withReflectionCacheSize(int);
  public final KotlinModule$Builder enable(KotlinFeature);
  public final KotlinModule$Builder disable(KotlinFeature);
  public final KotlinModule$Builder configure(KotlinFeature, boolean);
  public final boolean isEnabled(KotlinFeature);
  public final KotlinModule build();
}

public final class com.fasterxml.jackson.module.kotlin.KotlinFeature extends Enum<KotlinFeature> {
  NullToEmptyCollection, NullToEmptyMap, NullIsSameAsDefault, SingletonSupport, StrictNullChecks,
  KotlinPropertyNameAsImplicitName, UseJavaDurationConversion, NewStrictNullChecks;
}
```

From `jackson-databind-2.22.4.jar` (`javap -p`):

```
public <T> T readValue(String, Class<T>) throws JsonProcessingException, JsonMappingException;   // plain Java, NOT reified
public <T> T readValue(String, TypeReference<T>) throws ...;
public <T> T readValue(String, JavaType) throws ...;
public String writeValueAsString(Object) throws JsonProcessingException;
public ObjectMapper registerModule(Module);
public Set<Object> getRegisteredModuleIds();
public abstract class Module implements Versioned { public abstract String getModuleName(); }
public java.lang.String getModuleName();  // SimpleModule's own concrete Java implementation
```

**Measured: `KotlinModule.getModuleName` is NOT a Kotlin override in this jar.** `javap -p` on `KotlinModule`
lists no `getModuleName` member at all; the concrete implementation lives on jackson-databind's plain-Java
`SimpleModule` class and is inherited unmodified. It therefore needs no Kettle derivation gate -- calling it
on a `KotlinModule` reference resolves through ordinary Java inheritance, entirely outside the derived
facade.

## Derivation report

Verbatim `[JacksonModuleKotlinRealLibraryConsumerProofTest]`-prefixed output from a fresh `--rerun`
(`./gradlew :kettle-testkit:test --tests "*JacksonModuleKotlinRealLibraryConsumerProofTest*" --rerun`):

```
Scala matrix leg: 3.9.0
lib jar: .../jackson-module-kotlin-2.22.4.jar
siblings: [jackson-databind-2.22.4.jar, jackson-core-2.22.4.jar, kotlin-reflect-2.1.21.jar, kotlin-stdlib-2.4.20.jar, jackson-annotations-2.22.jar, annotations-13.0.jar]
fixture jar: .../kettle-testkit-0.1.0-SNAPSHOT-reflective-target-fixture.jar
derived jar: .../jackson-module-kotlin-derived.jar
frontEndDiagnostics (6):
  MetadataDiagnostic(subject=META-INF/versions/9/module-info, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=kotlin/collections/Map, reason=unresolved supertype classifier on the classpath, location=ArgumentBucket.kt)
  MetadataDiagnostic(subject=kotlin/collections/Map.Entry, reason=unresolved supertype classifier on the classpath, location=ArgumentBucket.kt)
  MetadataDiagnostic(subject=com/fasterxml/jackson/module/kotlin/KotlinInvalidNullException, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=com/fasterxml/jackson/module/kotlin/PackageVersion, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=com/fasterxml/jackson/module/kotlin/WrapsNullableValueClassDeserializer, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
skipped (0):
mapperUnsupported (22):
  function Extensions.jacksonTypeRef: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]
  function Extensions.addMixIn: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]   (x3, one per overload)
  function Extensions.configOverride: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]   (x2, one per overload)
  function Extensions.convertValue: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]
  function Extensions.readValue: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]   (x7, one per overload, incl. readValue(ObjectMapper, JsonParser))
  function Extensions.readValueTyped: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]
  function Extensions.readValues: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]
  function Extensions.readValuesTyped: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]
  function Extensions.treeToValue: has a reified type parameter -- ... [at Extensions.kt] [reified type parameter; tracked as FUTURE-01]   (x2, one per overload)
  function Extensions.jacksonMapperBuilder: omitting its defaulted parameter would produce the JVM signature jacksonMapperBuilder(), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Extensions.kt] [default argument; tracked as FIDELITY-01]
  function Extensions.jacksonObjectMapper: omitting its defaulted parameter would produce the JVM signature jacksonObjectMapper(), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Extensions.kt] [default argument; tracked as FIDELITY-01]
  function Extensions.registerKotlinModule: omitting its defaulted parameter would produce the JVM signature registerKotlinModule(Lcom/fasterxml/jackson/databind/ObjectMapper;), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Extensions.kt] [default argument; tracked as FIDELITY-01]
derived .tasty entries: [com/fasterxml/jackson/module/kotlin/Extensions$package.tasty, com/fasterxml/jackson/module/kotlin/KotlinBeanDeserializerModifier.tasty, com/fasterxml/jackson/module/kotlin/KotlinFeature.tasty, com/fasterxml/jackson/module/kotlin/KotlinModule$package.tasty, com/fasterxml/jackson/module/kotlin/KotlinModule.tasty, com/fasterxml/jackson/module/kotlin/RegexDeserializer.tasty, com/fasterxml/jackson/module/kotlin/SequenceDeserializer.tasty, com/fasterxml/jackson/module/kotlin/UByteDeserializer.tasty, com/fasterxml/jackson/module/kotlin/UByteSerializer.tasty, com/fasterxml/jackson/module/kotlin/UIntDeserializer.tasty, com/fasterxml/jackson/module/kotlin/UIntSerializer.tasty, com/fasterxml/jackson/module/kotlin/ULongDeserializer.tasty, com/fasterxml/jackson/module/kotlin/ULongSerializer.tasty, com/fasterxml/jackson/module/kotlin/UShortDeserializer.tasty, com/fasterxml/jackson/module/kotlin/UShortSerializer.tasty, com/fasterxml/jackson/module/kotlin/UnsignedNumbers$package.tasty]
```

None of the 6 `frontEndDiagnostics` entries name `KotlinModule`, `KotlinModule$Builder`, `KotlinFeature`, or
any member Task 2 calls -- they are all either a multi-release `module-info` stub, an unresolved
`kotlin/collections/Map`/`Map.Entry` supertype classifier inside the unrelated `ArgumentBucket.kt` unit, or
plain-Java (no `@kotlin.Metadata`) classes (`KotlinInvalidNullException`, `PackageVersion`,
`WrapsNullableValueClassDeserializer`).

`skipped` is empty (`0` entries) across the whole jar.

`KotlinModule.tasty`, `KotlinModule$package.tasty`, and `KotlinFeature.tasty` are all present in the derived
jar -- the nested `KotlinModule$Builder` class's own members are pickled inside `KotlinModule.tasty` (Scala
3's own TASTY convention: one file per top-level class, nested classes embedded in the same file), confirmed
by there being no separate `KotlinModule$Builder.tasty` key and zero `KotlinModule`/`KotlinFeature`-owned
entries anywhere in `mapperUnsupported`/`skipped`/`frontEndDiagnostics`.

## Call-site gate

Every headline-jar member Task 2 calls -- `KotlinModule$Builder`'s constructor/`enable`/`isEnabled`/`build`,
and `KotlinFeature.NullIsSameAsDefault` -- has **zero** related entries anywhere in `skipped`,
`frontEndDiagnostics`, or `mapperUnsupported`. Gated in the test by matching each `mapperUnsupported`
entry's own declaration OWNER (the text before its first `.`) against `KotlinModule`/`KotlinFeature`,
never a bare substring match -- `Extensions.registerKotlinModule`'s own member name itself contains the
substring `"KotlinModule"`, which a naive `.contains(...)` check would wrongly flag as a false positive
(measured directly: an earlier draft of this gate failed for exactly that reason before the owner-only
match was added).

**The one ambiguous case, measured and resolved:** `d.mapperUnsupported` carries exactly one entry whose
`declarationName` is `"Extensions.jacksonObjectMapper"` (the simple name both the real zero-arg
`jacksonObjectMapper()` and the one-arg `jacksonObjectMapper(initializer: KotlinModule.Builder.() -> Unit =
{})` overload share). Its own `reason` text is unambiguous: *"omitting its defaulted parameter would produce
the JVM signature `jacksonObjectMapper()`, which another overload of the same name already occupies; that
specific overload is skipped and the parameter must be supplied explicitly"* -- this names the **one-arg**
overload's own default-elided forwarder, not the real, already-existing zero-arg function Task 2 actually
calls. The gate asserts there is at most one such entry and that its reason text matches this exact shape;
Task 2's own real `-Werror` compile and JVM execution of the bare `jacksonObjectMapper()` spelling is the
authoritative confirmation that the real zero-arg call site is unaffected (see `## Smoke results` below --
it compiled and ran correctly, no ambiguous-overload compiler error was observed).

## Reified family (permanent REIFIED_TYPE_PARAMETER boundary)

Printed verbatim by the test under `JACKSON-MODULE-KOTLIN-REIFIED:` (19 lines, one per reified-generic
extension function overload):

```
JACKSON-MODULE-KOTLIN-REIFIED: 19
  Extensions.jacksonTypeRef (x1)
  Extensions.addMixIn (x3 -- ObjectMapper / JsonMapper$Builder / generic MapperBuilder overloads)
  Extensions.configOverride (x2 -- ObjectMapper / Module$SetupContext overloads)
  Extensions.convertValue (x1)
  Extensions.readValue (x7 -- JsonParser / File / URL / String / Reader / InputStream / byte[] overloads)
  Extensions.readValueTyped (x1)
  Extensions.readValues (x1)
  Extensions.readValuesTyped (x1)
  Extensions.treeToValue (x2 -- ObjectMapper+TreeNode / ObjectReader+TreeNode overloads)
```

Every one of these 19 entries carries the message *"has a reified type parameter -- only reachable via
kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no
representable runtime shape"*, tagged `[reified type parameter; tracked as FUTURE-01]`. **Measured outcome:
refused with a located diagnostic** -- each is a genuine, located `mapperUnsupported` entry in the
derivation report, not a silent omission. None is called from this Scala consumer, per the plan's own
objective. This is the permanent `REIFIED_TYPE_PARAMETER` boundary, exercised here for the first time
against jackson-module-kotlin's own idiomatic `readValue<T>` family (the library's single most commonly
documented call shape), exactly as `koin-core`'s own reified entry points are predicted to hit in Phase 91.

The real, non-reified path this library's headline mechanism (reflection-driven, default-argument-aware
Kotlin data class construction) is reached through instead is the plain Java
`ObjectMapper.readValue(String, Class<T>)` overload, inherited unmodified from `jackson-databind` -- not a
Kotlin extension at all, needing no derivation of its own (see `## Measured call shapes` above).

## Smoke results

8 planned assertions (categories: `data` x2, `defaultArgs` x1, `enum` x1, `companion/object factory` x2,
`generics`/collection x2 -- floor 4 + scaling to 8, within the 10-assertion cap), via Probe A
(`jacksonObjectMapper()` facade) and Probe B (`KotlinModule.Builder`), each compiled under `-Werror` and run
on the real JVM against the derived jar + `siblings` + the fixture jar.

Measured verbatim JUnit `system-out`:

```
JACKSON-MODULE-KOTLIN-E2E-1: 5|widget-a|{"name":"w","priority":9}|[com.fasterxml.jackson.module.kotlin.KotlinModule]
JACKSON-MODULE-KOTLIN-E2E-2: true|0|true|com.fasterxml.jackson.module.kotlin.KotlinModule
```

| # | Probe | Expected (pre-measurement) | Actual (measured) | Result |
|---|---|---|---|---|
| A1 | `w.getPriority` (default applied, `name` only in JSON) | `5` | `5` | PASS |
| A2 | `w.getName` | `widget-a` | `widget-a` | PASS |
| A3 | `mapper.writeValueAsString(new Widget("w", 9))` | `{"name":"w","priority":9}` | `{"name":"w","priority":9}` | PASS |
| A4 | `mapper.getRegisteredModuleIds.toString` | (to be measured) | `[com.fasterxml.jackson.module.kotlin.KotlinModule]` | PASS |
| B1 | `builder.isEnabled(NullIsSameAsDefault)` after `.enable(...)` | `true` | `true` | PASS |
| B2 | `w.getPriority` (explicit JSON `null`) | `5` (research's prediction) | `0` -- **corrected after measurement, see note below** | PASS (against the corrected, measured value) |
| B3 | `w == new Widget("n", <measured priority>)` (data-class structural equality, Kettle-derived `equals`) | `true` | `true` | PASS |
| B4 | `module.getModuleName` (inherited Java `SimpleModule` member, see above) | (to be measured) | `com.fasterxml.jackson.module.kotlin.KotlinModule` | PASS |

**Research-prediction correction, confirmed NOT a Kettle gap (measured via an independent plain-`jshell`
probe against the real jars, entirely bypassing Kettle/Scala):** `90-RESEARCH.md`'s `KotlinFeature.
NullIsSameAsDefault` example predicted that an explicit JSON `null` for a defaulted Kotlin constructor
parameter would be treated as "missing" and receive the Kotlin-declared default (`5`). Measured reality,
reproduced identically both through the derived-jar/Scala path and through a plain Java/`kotlin-reflect`
jshell session with zero Kettle involvement: for a non-nullable primitive `Int` parameter, an explicit JSON
`null` is coerced by plain `jackson-databind`'s own primitive-null handling to `0` *before*
`NullIsSameAsDefault`'s own missing-property substitution logic would apply. Both runs print the identical
`isEnabled=true, priority=0` pair. This is real `jackson-module-kotlin` library behavior at this version,
not a Kettle derivation/runtime defect -- B2/B3's expected values were corrected to match the measured
reality rather than the research's unverified prediction. The Kotlin constructor default mechanism itself
IS exercised and passes via the omitted-field case (A1, `5`).

## Gaps found

Per the 4-way failure taxonomy (`89-ACCEPTANCE-TEMPLATE.md` §6):

- **Taxonomy 2 (derivation skip/refuse at a smoke-test call site):** none of the 8 planned smoke
  assertions' own call sites (`jacksonObjectMapper()`, `KotlinModule.Builder`'s constructor/`enable`/
  `isEnabled`/`build`, `KotlinFeature.NullIsSameAsDefault`, `ObjectMapper.readValue(String, Class)`,
  `ObjectMapper.writeValueAsString`, `ObjectMapper.registerModule`, `ObjectMapper.getRegisteredModuleIds`,
  `Module.getModuleName`) appear in `skipped`/`frontEndDiagnostics`/`mapperUnsupported`.
- **Taxonomy 2, disclosed Known gap (not one of the 8 planned assertions, per the objective's own carve-out):**
  the entire reified-generics family -- `readValue<T>`/`readValues<T>`/`treeToValue<T>`/`convertValue<T>`/
  `addMixIn<T,U>`/`configOverride<T>`/`jacksonTypeRef<T>()` (19 located `mapperUnsupported` entries, tagged
  `REIFIED_TYPE_PARAMETER`/`FUTURE-01`) -- is refused. This is the library's own most idiomatic call shape
  (every public tutorial leads with `mapper.readValue<Widget>(json)`), permanently unreachable from a Scala
  consumer by construction (Kotlin's `reified` requires the calling compiler itself to inline the type
  argument; Scala's `scalac` can never do this). No fix exists at this boundary; this is the same permanent
  class of gap `koin-core`'s own reified entry points are predicted to hit in Phase 91.
- No taxonomy 1 (derivation crash), taxonomy 3 (compiles but misbehaves at runtime), or taxonomy 4
  (transitive-dependency failure) findings. The B2/B3 research-prediction correction above is explicitly
  NOT a taxonomy-3 finding: it was independently reproduced on a plain Java/`jshell` call path with zero
  Kettle/Scala involvement, confirming the real library's own behavior rather than a derived-jar runtime
  misbehavior.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| jackson-module-kotlin | PARTIAL | 8/8 real smoke assertions pass; reified family disclosed separately, not part of the 8 | data, defaultArgs, enum, companion/object factory | 0 (`skipped`), 22 (`mapperUnsupported`, all either the disclosed reified family or an unrelated default-arg/overload-collision finding on `jacksonMapperBuilder`/`registerKotlinModule`, neither of which this plan's smoke test calls) | 0 | 2 (reified family, disclosed, not one of the 8 planned assertions) | none with Kotlin metadata (`jackson-databind-2.22.4.jar`, `jackson-core-2.22.4.jar`, `jackson-annotations-2.22.jar` are plain Java); `kotlin-reflect-2.1.21.jar`, `kotlin-stdlib-2.4.20.jar`, `annotations-13.0.jar` denylisted pass-through |

JACKSON-MODULE-KOTLIN-VERDICT: PARTIAL

The PARTIAL verdict is driven entirely by the disclosed, permanent reified-generics boundary named above --
every one of the 8 planned smoke assertions passed on a real JVM with a real value assertion; none was
pinned as a failing tripwire.
