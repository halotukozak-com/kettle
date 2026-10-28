package kettle.consumer.serializationjson
object JsonObjectMapAccessProbe:
  def run: String =
    val parsed = kotlinx.serialization.json
      .Json((jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE)
      .parseToJsonElement("{\"n\":3,\"m\":4}")
    val obj = kotlinx.serialization.json.JsonElementKt.getJsonObject(parsed)
    obj.get("n").toString + "|" + obj.containsKey("n") + "|" + obj.containsKey("zz") + "|" + obj.size + "|" +
      obj.isEmpty() + "|" + obj.keys.size
