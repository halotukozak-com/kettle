package kettle.consumer.serializationjson
object JsonPrimitiveFactoryProbe:
  def run: String = kotlinx.serialization.json.JsonPrimitive("abc").content
