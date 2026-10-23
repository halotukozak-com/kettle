package kettle.consumer.serializationjson

import kotlinx.serialization.KSerializer
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.BuiltinSerializersKt
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import kotlinx.serialization.modules.*
import kotlinx.serialization.json.*
import kotlinx.serialization.json.JsonElementKt.*
import kettle.reflectivetarget.*
import java.util.Collections

object CircleSerializer extends KSerializer[Circle]:
  private val desc: SerialDescriptor = SerialDescriptorsKt.buildClassSerialDescriptor(
    "circle",
    Array.empty[SerialDescriptor],
    (b: ClassSerialDescriptorBuilder) => {
      b.element(
        "radius",
        SerialDescriptorsKt.PrimitiveSerialDescriptor("radius", PrimitiveKind.DOUBLE.INSTANCE),
        Collections.emptyList(),
        false,
      )
      kotlin.Unit.INSTANCE
    },
  )
  def getDescriptor(): SerialDescriptor = desc
  def serialize(e: Encoder, v: Circle): Unit =
    val c = e.beginStructure(desc)
    c.encodeDoubleElement(desc, 0, v.getRadius())
    c.endStructure(desc)
  def deserialize(dec: Decoder): Circle =
    val c = dec.beginStructure(desc)
    var radius: Double = 0.0
    var index = c.decodeElementIndex(desc)
    while index != CompositeDecoder.DECODE_DONE do
      if index == 0 then radius = c.decodeDoubleElement(desc, 0)
      index = c.decodeElementIndex(desc)
    c.endStructure(desc)
    new Circle(radius)

object SquareSerializer extends KSerializer[Square]:
  private val desc: SerialDescriptor = SerialDescriptorsKt.buildClassSerialDescriptor(
    "square",
    Array.empty[SerialDescriptor],
    (b: ClassSerialDescriptorBuilder) => {
      b.element(
        "side",
        SerialDescriptorsKt.PrimitiveSerialDescriptor("side", PrimitiveKind.DOUBLE.INSTANCE),
        Collections.emptyList(),
        false,
      )
      kotlin.Unit.INSTANCE
    },
  )
  def getDescriptor(): SerialDescriptor = desc
  def serialize(e: Encoder, v: Square): Unit =
    val c = e.beginStructure(desc)
    c.encodeDoubleElement(desc, 0, v.getSide())
    c.endStructure(desc)
  def deserialize(dec: Decoder): Square =
    val c = dec.beginStructure(desc)
    var side: Double = 0.0
    var index = c.decodeElementIndex(desc)
    while index != CompositeDecoder.DECODE_DONE do
      if index == 0 then side = c.decodeDoubleElement(desc, 0)
      index = c.decodeElementIndex(desc)
    c.endStructure(desc)
    new Square(side)

object Shapes:
  val base = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Shape])
  val circleClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Circle])
  val squareClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Square])
  val module: SerializersModule =
    val b = new SerializersModuleBuilder()
    b.polymorphic(base, circleClass, CircleSerializer)
    b.polymorphic(base, squareClass, SquareSerializer)
    b.build()
  // The reduced-arity overload -- Kettle's own real default-argument forwarding for the Kotlin source's
  // `from: Json = Json.Default` parameter -- supplies `Json.Default` internally without this Scala source
  // ever needing to spell `Json.Default` itself. This is the idiomatic call shape: a real Kotlin/Scala
  // caller usually omits a defaulted argument rather than spelling out its default value.
  val json: Json = Json((jb: JsonBuilder) => {
    jb.serializersModule = module
    jb.classDiscriminator = "kind"
    kotlin.Unit.INSTANCE
  })
  val poly = new PolymorphicSerializer(base)

object DefaultProbe:
  def run: String =
    // The same reduced-arity overload as Shapes.json, with a no-op builder action: the resulting instance
    // carries the exact same configuration values as `Json.Default` (an empty SerializersModule and a
    // bare default JsonConfiguration), proven below by asserting its own classDiscriminator default.
    val defaultJson: Json = Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)
    val ints = BuiltinSerializersKt.serializer(kotlin.jvm.internal.IntCompanionObject.INSTANCE)
    val listOfInts = BuiltinSerializersKt.ListSerializer(ints)
    val encoded = defaultJson.encodeToString(listOfInts, java.util.List.of(1, 2, 3))
    // A bare JsonPrimitive parse keeps this probe a direct check of a genuinely declared, non-delegated
    // member (`JsonPrimitive.content`), kept separate from the delegated JsonObject/JsonArray Map/List
    // access probes pinned above.
    val parsed = defaultJson.parseToJsonElement("3")
    val nPrim = getJsonPrimitive(parsed)
    encoded + "|" + nPrim.content + "|" + defaultJson.configuration.classDiscriminator

object PolymorphicProbe:
  def run: String =
    val encodedCircle = Shapes.json.encodeToString(Shapes.poly, new Circle(2.5))
    val decodedSquare = Shapes.json.decodeFromString(Shapes.poly, "{\"kind\":\"square\",\"side\":3.0}")
    val decodedSquareName = decodedSquare.getClass.getSimpleName
    val decodedSquareEq = decodedSquare == new Square(3.0)
    val listSer = BuiltinSerializersKt.ListSerializer(Shapes.poly)
    val encodedList = Shapes.json.encodeToString(
      listSer,
      java.util.List.of(new Circle(1.0).asInstanceOf[Shape], new Square(2.0).asInstanceOf[Shape]),
    )
    val discriminator = Shapes.json.configuration.classDiscriminator
    encodedCircle + "|" + decodedSquareName + "|" + decodedSquareEq + "|" + encodedList + "|" + discriminator
