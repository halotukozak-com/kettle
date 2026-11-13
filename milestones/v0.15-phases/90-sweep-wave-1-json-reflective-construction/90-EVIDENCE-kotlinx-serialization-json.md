# kotlinx-serialization-json evidence

Real, unmodified `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0` (`kotlinxSerializationJsonProbe`,
system property `kettle.kotlinxSerializationJsonJvm.files`), derived exactly once through the production
`DerivedJarAssembler` (headline jar only; `kotlinx-serialization-core-jvm-1.11.0.jar` is a classpath-only
sibling, never independently derived). A real Scala 3 consumer under `-Werror` drives discriminator-based
sealed-class polymorphic JSON through the derived headline jar.

## Scope decision: no compiler plugin

Nothing in this repository applies the `kotlin("plugin.serialization")` compiler plugin, and wiring it for one
sweep is disproportionate. The target sealed hierarchy (`kettle.reflectivetarget.Shape`/`Circle`/`Square`)
comes from the plain-kotlinc `reflectiveTargetFixture` (90-01), and the two `KSerializer`s are hand-written in
Scala against kotlinx-serialization's own public, non-reified API -- a deliberate scope decision, not an
engine gap.

## Measured call shapes

Measured with `javap -p` directly against the cached jars before writing any Scala source.

```
public final class kotlinx.serialization.modules.SerializersModuleBuilder implements kotlinx.serialization.modules.SerializersModuleCollector {
  public kotlinx.serialization.modules.SerializersModuleBuilder();
  public <Base, Sub extends Base> void polymorphic(kotlin.reflect.KClass<Base>, kotlin.reflect.KClass<Sub>, kotlinx.serialization.KSerializer<Sub>);
  public final kotlinx.serialization.modules.SerializersModule build();
}

public final class kotlinx.serialization.PolymorphicSerializer<T> extends kotlinx.serialization.internal.AbstractPolymorphicSerializer<T> {
  public kotlinx.serialization.PolymorphicSerializer(kotlin.reflect.KClass<T>);
  public kotlinx.serialization.descriptors.SerialDescriptor getDescriptor();
}

public interface kotlinx.serialization.KSerializer<T> extends kotlinx.serialization.SerializationStrategy<T>, kotlinx.serialization.DeserializationStrategy<T> {
  public abstract kotlinx.serialization.descriptors.SerialDescriptor getDescriptor();
}
// SerializationStrategy: getDescriptor(); serialize(Encoder, T)
// DeserializationStrategy: getDescriptor(); deserialize(Decoder): T

public final class kotlinx.serialization.descriptors.SerialDescriptorsKt {
  public static final SerialDescriptor buildClassSerialDescriptor(String, SerialDescriptor[], Function1<ClassSerialDescriptorBuilder, Unit>);
  public static final SerialDescriptor PrimitiveSerialDescriptor(String, PrimitiveKind);
}
public final class kotlinx.serialization.descriptors.ClassSerialDescriptorBuilder {
  public final void element(String, SerialDescriptor, List<Annotation>, boolean);
}
public final class kotlinx.serialization.descriptors.PrimitiveKind$DOUBLE extends PrimitiveKind {
  public static final PrimitiveKind$DOUBLE INSTANCE;
}

public interface kotlinx.serialization.encoding.Encoder { ... beginStructure(SerialDescriptor): CompositeEncoder; ... }
public interface kotlinx.serialization.encoding.CompositeEncoder { ... encodeDoubleElement(SerialDescriptor, int, double); endStructure(SerialDescriptor); }
public interface kotlinx.serialization.encoding.Decoder { ... beginStructure(SerialDescriptor): CompositeDecoder; ... }
public interface kotlinx.serialization.encoding.CompositeDecoder {
  public static final int DECODE_DONE;
  public abstract int decodeElementIndex(SerialDescriptor);
  public abstract double decodeDoubleElement(SerialDescriptor, int);
  public abstract void endStructure(SerialDescriptor);
}

public final class kotlinx.serialization.builtins.BuiltinSerializersKt {
  public static final KSerializer<Integer> serializer(kotlin.jvm.internal.IntCompanionObject);
  public static final <T> KSerializer<List<T>> ListSerializer(KSerializer<T>);
}
public final class kotlin.jvm.internal.IntCompanionObject {
  public static final IntCompanionObject INSTANCE;
}

// Headline jar (derived):
public abstract class kotlinx.serialization.json.Json implements kotlinx.serialization.StringFormat {
  public static final Json$Default Default;
  public final JsonConfiguration getConfiguration();
  public final <T> String encodeToString(SerializationStrategy<? super T>, T);
  public final <T> T decodeFromString(DeserializationStrategy<? extends T>, String);
  public final JsonElement parseToJsonElement(String);
  public final <T> String encodeToString(T);       // reified, inline -- refused (mapperUnsupported, FUTURE-01)
  public final <T> T decodeFromString(String);      // reified, inline -- refused (mapperUnsupported, FUTURE-01)
}
public final class kotlinx.serialization.json.JsonKt {
  public static final Json Json(Json from, Function1<JsonBuilder, Unit> builderAction);
  public static Json Json$default(Json, Function1, int, Object);   // Kettle derives this into a genuine
                                                                     // reduced-arity Scala overload
}
public final class kotlinx.serialization.json.JsonBuilder {
  // var serializersModule: SerializersModule ; var classDiscriminator: String  (idiomatic Scala property
  // syntax on the DERIVED type, not raw setSerializersModule/setClassDiscriminator)
}
public final class kotlinx.serialization.json.JsonConfiguration {
  // val classDiscriminator: String  (idiomatic Scala property on the DERIVED type, not getClassDiscriminator())
}
public final class kotlinx.serialization.json.JsonObject extends JsonElement implements java.util.Map<String, JsonElement> {
  public JsonElement get(String);   // real JVM method, but a Kotlin interface-DELEGATION member (`by content`)
                                     // -- Kettle's metadata front-end does not emit it as a declared member
                                     // (MetadataDiagnostic, MemberKind.DELEGATION); unreachable from the derived
                                     // TASTY (see Gaps found #2)
}
public abstract class kotlinx.serialization.json.JsonPrimitive extends JsonElement {
  public abstract String getContent();   // genuinely declared (not delegated) -- `.content` works
}
```

Name-collision watch (Architecture Decision 1): the derived package `kotlinx.serialization.json` holds both
class `Json` (whose real companion is named `Default`) and a top-level function `Json(...)`. Measured: this IS
a real, reproducible collision (see Gaps found #1).

## Derivation report

Verbatim, from the real `DerivedJarAssembler.assemble` run (printed before any assertion):

```
Scala matrix leg: 3.9.0
lib jar: kotlinx-serialization-json-jvm-1.11.0.jar
siblings: [kotlinx-serialization-core-jvm-1.11.0.jar, kotlin-stdlib-2.4.20.jar, annotations-13.0.jar]
fixture jar: kettle-testkit-0.1.0-SNAPSHOT-reflective-target-fixture.jar

frontEndDiagnostics (72):
  MetadataDiagnostic(subject=META-INF/versions/9/module-info, reason=no @kotlin.Metadata -- stripped, obfuscated or not Kotlin, location=<unknown>)
  MetadataDiagnostic(subject=kotlin/collections/List, reason=unresolved supertype classifier on the classpath, location=JsonElement.kt)
  MetadataDiagnostic(subject=contains, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=containsAll, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=get, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=indexOf, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=isEmpty, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=iterator, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=lastIndexOf, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=listIterator, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=listIterator, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=subList, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=size, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=getElementAnnotations, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementDescriptor, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementIndex, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementName, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isElementOptional, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=annotations, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=elementsCount, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isInline, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isNullable, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=kind, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/JsonClassDiscriminator, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=JsonAnnotations.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/JsonDslMarker, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=JsonElementBuilders.kt)
  MetadataDiagnostic(subject=jsonPrimitive, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=jsonObject, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=jsonArray, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=jsonNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=int, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=intOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=long, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=longOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=double, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=doubleOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=float, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=floatOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=boolean, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=booleanOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=contentOrNull, reason=extension property (has a receiver type) is not representable here, location=JsonElement.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/JsonIgnoreUnknownKeys, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=JsonAnnotations.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/JsonNames, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=JsonAnnotations.kt)
  MetadataDiagnostic(subject=kotlin/collections/Map, reason=unresolved supertype classifier on the classpath, location=JsonElement.kt)
  MetadataDiagnostic(subject=containsKey, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=containsValue, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=get, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=isEmpty, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=entries, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=keys, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=size, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=values, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElement.kt)
  MetadataDiagnostic(subject=getElementAnnotations, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementDescriptor, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementIndex, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=getElementName, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isElementOptional, reason=MemberKind.DELEGATION function, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=annotations, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=elementsCount, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isInline, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=isNullable, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=kind, reason=MemberKind.DELEGATION property, not a declared member, location=JsonElementSerializers.kt)
  MetadataDiagnostic(subject=schemaCache, reason=extension property (has a receiver type) is not representable here, location=JsonSchemaCache.kt)
  MetadataDiagnostic(subject=.kotlinx/serialization/json/internal/AbstractJsonTreeEncoder$inlineUnsignedNumberEncoder$1, reason=unresolved classifier on the classpath, location=TreeJsonEncoder.kt)
  MetadataDiagnostic(subject=.kotlinx/serialization/json/internal/AbstractJsonTreeEncoder$inlineUnquotedLiteralEncoder$1, reason=unresolved classifier on the classpath, location=TreeJsonEncoder.kt)
  MetadataDiagnostic(subject=kotlin/CharSequence, reason=unresolved supertype classifier on the classpath, location=ReaderJsonLexer.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/internal/JsonFriendModuleApi, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=JsonStreams.kt)
  MetadataDiagnostic(subject=kotlin/collections/Iterator, reason=unresolved supertype classifier on the classpath, location=JsonIterator.kt)
  MetadataDiagnostic(subject=kotlin/collections/Iterator, reason=unresolved supertype classifier on the classpath, location=JsonIterator.kt)
  MetadataDiagnostic(subject=isUnsignedNumber, reason=extension property (has a receiver type) is not representable here, location=StreamingJsonEncoder.kt)
  MetadataDiagnostic(subject=isUnquotedLiteral, reason=extension property (has a receiver type) is not representable here, location=StreamingJsonEncoder.kt)
  MetadataDiagnostic(subject=kotlinx/serialization/json/internal/SuppressAnimalSniffer, reason=out of scope: ANNOTATION_CLASS/ENUM_ENTRY, location=SuppressAnimalSniffer.kt)
  MetadataDiagnostic(subject=requiresTopLevelTag, reason=extension property (has a receiver type) is not representable here, location=TreeJsonEncoder.kt)

skipped (0):

mapperUnsupported (10):
  function kotlinx.serialization.json.Json.encodeToString: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
  function kotlinx.serialization.json.Json.decodeFromString: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
  sealed class kotlinx.serialization.json.Json: its subclass(es) kotlinx.serialization.json.Json.Default are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 exhaustiveness checking will not apply to it [at Json.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  function Json.encodeToJsonElement: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
  function Json.decodeFromJsonElement: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
  sealed class kotlinx.serialization.json.JsonPrimitive: its subclass kotlinx.serialization.json.JsonLiteral cannot itself be mapped to Scala 3 (kotlinx.serialization.json.JsonLiteral is not public); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at JsonElement.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
  function JvmStreams.encodeToStream: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at JvmStreams.kt] [reified type parameter; tracked as FUTURE-01]
  function JvmStreams.decodeFromStream: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at JvmStreams.kt] [reified type parameter; tracked as FUTURE-01]
  function JvmStreams.decodeToSequence: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at JvmStreams.kt] [reified type parameter; tracked as FUTURE-01]
  function JsonStreams.decodeToSequenceByReader: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at JsonStreams.kt] [reified type parameter; tracked as FUTURE-01]

derived .tasty entries: [kotlinx/serialization/json/ClassDiscriminatorMode.tasty, kotlinx/serialization/json/DecodeSequenceMode.tasty, kotlinx/serialization/json/Json$package.tasty, kotlinx/serialization/json/Json.tasty, kotlinx/serialization/json/JsonArray.tasty, kotlinx/serialization/json/JsonArrayBuilder.tasty, kotlinx/serialization/json/JsonBuilder.tasty, kotlinx/serialization/json/JsonConfiguration.tasty, kotlinx/serialization/json/JsonContentPolymorphicSerializer.tasty, kotlinx/serialization/json/JsonDecoder.tasty, kotlinx/serialization/json/JsonDecodingException.tasty, kotlinx/serialization/json/JsonElement$package.tasty, kotlinx/serialization/json/JsonElement.tasty, kotlinx/serialization/json/JsonElementBuilders$package.tasty, kotlinx/serialization/json/JsonEncoder.tasty, kotlinx/serialization/json/JsonEncodingException.tasty, kotlinx/serialization/json/JsonException.tasty, kotlinx/serialization/json/JsonNamingStrategy.tasty, kotlinx/serialization/json/JsonNull.tasty, kotlinx/serialization/json/JsonObject.tasty, kotlinx/serialization/json/JsonObjectBuilder.tasty, kotlinx/serialization/json/JsonPrimitive.tasty, kotlinx/serialization/json/JsonTransformingSerializer.tasty, kotlinx/serialization/json/JvmStreams$package.tasty, kotlinx/serialization/json/internal/FormatLanguage$package.tasty, kotlinx/serialization/json/internal/InternalJsonReader.tasty, kotlinx/serialization/json/internal/InternalJsonReaderCodePointImpl.tasty, kotlinx/serialization/json/internal/InternalJsonWriter.tasty, kotlinx/serialization/json/internal/JsonStreams$package.tasty, kotlinx/serialization/json/internal/StreamingJsonDecoder$package.tasty, kotlinx/serialization/json/internal/StringOps$package.tasty, kotlinx/serialization/json/internal/TreeJsonDecoder$package.tasty, kotlinx/serialization/json/internal/TreeJsonEncoder$package.tasty]
```

Note the `Json$package.tasty` entry alongside `Json.tasty`: the top-level builder function `Json(...)` (file
`Json.kt`, JVM facade `JsonKt`) derives onto its own Scala package-object-shaped TASTY unit, coexisting with
the real class `Json`'s own TASTY -- the real, measured shape behind the name-collision gap below.

## Call-site gate

Every headline-jar member the smoke tests call was gated against `skipped`/`mapperUnsupported` by its own
fully-qualified declaration (`Json.encodeToString`, `Json.decodeFromString`, `Json.parseToJsonElement`,
`Json.getConfiguration`, `JsonConfiguration.getClassDiscriminator`, the top-level `Json` builder,
`JsonBuilder.setSerializersModule`/`setClassDiscriminator`, `JsonElementKt.getJsonObject`/`getJsonPrimitive`,
`JsonPrimitive.getContent`, `JsonObject.get`) -- none of these exact declarations appears in `skipped` or
`mapperUnsupported` (the 10 `mapperUnsupported` entries are the REIFIED `encodeToString(T)`/
`decodeFromString(String)`/`encodeToJsonElement`/`decodeFromJsonElement` overloads -- never called by this
proof -- plus the two `SEALED-01` sealed-exhaustiveness notes and the `JvmStreams`/`JsonStreams` reified
sequence helpers, also never called). This gate passed (`KotlinxSerializationJsonRealLibraryConsumerProofTest
> the real jar derives and none of the JSON smoke call sites is skipped or refused` -- PASSED).

## Reified members

```
KOTLINX-SERIALIZATION-JSON-REIFIED: function kotlinx.serialization.json.Json.encodeToString: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
KOTLINX-SERIALIZATION-JSON-REIFIED: function kotlinx.serialization.json.Json.decodeFromString: has a reified type parameter -- only reachable via kotlinc's own source inlining, which a Scala caller can never trigger; the compiled fallback method has no representable runtime shape [at Json.kt] [reified type parameter; tracked as FUTURE-01]
```

These are the `encodeToString(T)`/`decodeFromString(String)` reified, inline overloads -- the SerializationStrategy-taking
overloads used by both probes are a different, non-reified pair and derive/execute correctly.

## Smoke results

Two `@Test` probes, 8 planned value assertions (floor 4 + 4 scaling, categories: sealed, data, companion/
object factory, generics), all of which derive, compile, and execute correctly on a real JVM through the real
derived jar:

| # | Probe | Expected | Actual | Result |
|---|---|---|---|---|
| 1 | `Json.Default`-equivalent + `ListSerializer(Int)` round trip | `[1,2,3]` | `[1,2,3]` | PASS |
| 2 | `parseToJsonElement` + `JsonPrimitive.content` | `3` | `3` | PASS |
| 3 | `JsonConfiguration.classDiscriminator` (un-customized default) | `type` | `type` | PASS |
| 4 | Sealed dispatch encode (`PolymorphicSerializer` + hand-written `CircleSerializer`) | `{"kind":"circle","radius":2.5}` | `{"kind":"circle","radius":2.5}` | PASS |
| 5 | Sealed dispatch decode (`PolymorphicSerializer` + hand-written `SquareSerializer`) | `Square` | `Square` | PASS |
| 6 | Decoded `Square` data-equals a hand-built `Square(3.0)` | `true` | `true` | PASS |
| 7 | `ListSerializer(poly)` over a mixed-subtype `List[Shape]` | `[{"kind":"circle","radius":1.0},{"kind":"square","side":2.0}]` | `[{"kind":"circle","radius":1.0},{"kind":"square","side":2.0}]` | PASS |
| 8 | Builder-configured `classDiscriminator` (`"kind"`) | `kind` | `kind` | PASS |

Assertions #1-3 do not literally spell `Json.Default` (see Gaps found #1): they call the real, derived,
reduced-arity `Json(builderAction)` overload with a no-op builder action. This is Kettle's own real
default-argument-forwarding of the Kotlin source's `from: Json = Json.Default` parameter -- the idiomatic
call shape a real Kotlin/Scala caller uses by omitting a defaulted argument, not a workaround invented to
dodge the collision. The resulting instance carries the exact same configuration values as `Json.Default`
(assertion #3 proves this directly: the un-customized `classDiscriminator` is still the library's own
default, `"type"`).

Two additional, isolated compile-only probes pin two real gaps found while writing these probes (see Gaps
found below); both reproduced as compile failures and are NOT part of the 8 planned assertions above.

```
KOTLINX-SERIALIZATION-JSON-E2E-1: [1,2,3]|3|type
KOTLINX-SERIALIZATION-JSON-E2E-2: {"kind":"circle","radius":2.5}|Square|true|[{"kind":"circle","radius":1.0},{"kind":"square","side":2.0}]|kind
```

## Gaps found

1. **Taxonomy 2-adjacent (a derived-package name collision, not a derivation skip/refuse).** A bare,
   qualified Scala reference to `kotlinx.serialization.json.Json.Default` -- the real companion/object entry
   point the plan's own `must_haves.truths` names -- is unreachable, in BOTH a plain expression
   (`Json.Default.parseToJsonElement(...)`) and an explicit `import kotlinx.serialization.json.Json.Default`
   statement. `kotlinx-serialization-json`'s headline package derives both a class `Json` (companion
   `Default`) AND a colliding top-level builder function, itself genuinely overloaded by Kettle's OWN correct
   default-argument-forwarding of the real Kotlin `from: Json = Json.Default` parameter (confirmed in the
   `Json$package.tasty` entry above). Real Scala 3 dot-chain selection in term position resolves `Json`
   against the term overload set first and never falls back to the type's own static-interop member, for
   either spelling. Measured verbatim (`Json Default itself is unreachable from Scala due to a real name
   collision with the builder function` -- PASSED as a tripwire):
   ```
   -- [E051] Reference Error: .../SerializationJsonProbes.scala:10:34
   Ambiguous overload. The overloaded alternatives of method Json in package kotlinx.serialization.json with types
    (builderAction: kotlin.jvm.functions.Function1[kotlinx.serialization.json.JsonBuilder, Unit]): kotlinx.serialization.json.Json
    (from: kotlinx.serialization.json.Json, builderAction: kotlin.jvm.functions.Function1[kotlinx.serialization.json.JsonBuilder, Unit]): kotlinx.serialization.json.Json
   both match expected type a type that can be selected or applied
   ```
   No fix attempted, per this milestone's scope override -- this is a genuine Scala-resolution-order fact
   about a real, derived name collision between two legitimately-derived declarations, not a defect in
   either one individually.
2. **Taxonomy 2 (derivation skip/refuse at a smoke-test call site).** `JsonObject`'s own Map-style element
   access (`get`, `containsKey`, `size`, ...) is a real Kotlin interface-delegation member
   (`JsonObject(content: Map<String, JsonElement>) : JsonElement(), Map<String, JsonElement> by content`).
   Kettle's metadata front-end does not emit delegated members as declared members (confirmed directly in
   `frontEndDiagnostics` above: `MetadataDiagnostic(subject=get, reason=MemberKind.DELEGATION function, not
   a declared member, location=JsonElement.kt)`, repeated for every delegated `Map`/`List` member on
   `JsonElement`'s sealed hierarchy). The real JVM method physically exists in the un-attributed classfile,
   but `JsonObject.tasty` is authoritative for Scala member lookup and omits it, so `obj.get("n")` is
   unreachable. Measured verbatim (`JsonObject's own Map element access is unreachable from Scala due to
   unemitted interface delegation` -- PASSED as a tripwire):
   ```
   -- [E008] Not Found Error: .../JsonObjectGetProbe.scala:...
   value get is not a member of kotlinx.serialization.json.JsonObject
   ```
   No fix attempted, per this milestone's scope override. (`JsonPrimitive.getContent()` is NOT delegated --
   it is genuinely declared directly on `JsonPrimitive` -- so `.content` works fine, used in assertion #2.)

No fix was attempted for either gap, per this milestone's scope override.

## Evidence row

| Library | Verdict | Assertions planned/passed | Categories exercised | Library-wide skip count | Call-site skips | Taxonomy category per failure | Underived siblings |
|---|---|---|---|---|---|---|---|
| kotlinx-serialization-json | PARTIAL | 8/8 (+2 pinned gap tripwires, additional) | sealed, data, companion/object factory, generics | 0 skipped, 10 mapperUnsupported | 0 (none of the gated call-site declarations appears in `skipped`/`mapperUnsupported`; both pinned gaps are Scala-consumer-side compile failures, not entries in the derivation report itself) | 2 (collision gap: taxonomy-2-adjacent name collision; delegation gap: taxonomy 2) | kotlinx-serialization-core-jvm-1.11.0.jar (Kotlin-metadata, already-covered-ground at v0.10, classpath-only); kotlin-stdlib-2.4.20.jar (denylisted); annotations-13.0.jar (plain Java) |

KOTLINX-SERIALIZATION-JSON-VERDICT: PARTIAL
