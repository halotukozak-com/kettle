package kettle.consumer.serialization
object SerializationProbe:
  def run: String =
    val str = kotlinx.serialization.serializer(classOf[String])
    val kc = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[java.lang.Integer])
    val int = kotlinx.serialization.serializer(kc)()
    val prim = kotlinx.serialization.descriptors
      .PrimitiveSerialDescriptor("kettle.Id", kotlinx.serialization.descriptors.PrimitiveKind.STRING)
    val list = kotlinx.serialization.builtins.ListSerializer(str)
    // prim.kind.toString is NOT used here: the derived facade backs a nested Kotlin `object`
    // (PrimitiveKind.STRING) with its own Scala-side class whose default toString does not
    // delegate to the real host's SerialKind.toString() override (measured, pre-existing,
    // general -- not expect/actual-specific). An identity/equality check against the very same
    // singleton reference is the closest equivalent that still exercises the real
    // PrimitiveKind.STRING object correctly.
    val kindLabel =
      if prim.kind == kotlinx.serialization.descriptors.PrimitiveKind.STRING then "STRING" else prim.kind.toString
    str.descriptor.serialName + "|" + int.descriptor.serialName + "|" + prim.serialName + "|" + kindLabel + "|" +
      list.descriptor.serialName
