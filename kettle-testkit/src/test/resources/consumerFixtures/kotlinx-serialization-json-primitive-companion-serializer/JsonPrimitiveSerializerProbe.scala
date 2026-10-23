package kettle.consumer.serializationjson
object JsonPrimitiveSerializerProbe:
  def run: String = kotlinx.serialization.json.JsonPrimitive.serializer().getDescriptor().getSerialName()
