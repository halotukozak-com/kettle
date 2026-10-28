package kettle.consumer.serializationjson
object JsonArrayListAccessProbe:
  def run: String =
    val parsed = kotlinx.serialization.json
      .Json((jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE)
      .parseToJsonElement("[7,8]")
    val arr = kotlinx.serialization.json.JsonElementKt.getJsonArray(parsed)
    arr.get(1).toString + "|" + arr.size + "|" + arr.contains(arr.get(0))
