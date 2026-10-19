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
                                     // (MetadataDiagnostic, MemberKind.DELEGATION)
}
public abstract class kotlinx.serialization.json.JsonPrimitive extends JsonElement {
  public abstract String getContent();   // genuinely declared (not delegated) -- `.content` works
}
```

Name-collision watch (Architecture Decision 1): the derived package `kotlinx.serialization.json` holds both
class `Json` (whose real companion is named `Default`) and a top-level function `Json(...)`.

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
the real class `Json`'s own TASTY.

## Call-site gate

Every headline-jar member the smoke tests will call was gated against `skipped`/`mapperUnsupported` by its
own fully-qualified declaration (`Json.encodeToString`, `Json.decodeFromString`, `Json.parseToJsonElement`,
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
overloads the smoke tests use are a different, non-reified pair and are expected to derive/execute correctly.
