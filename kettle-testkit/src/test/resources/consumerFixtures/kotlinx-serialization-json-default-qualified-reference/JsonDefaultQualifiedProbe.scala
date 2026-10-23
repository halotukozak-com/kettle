package kettle.consumer.serializationjson
object JsonDefaultQualifiedProbe:
  def run: String =
    val d: AnyRef = kotlinx.serialization.json.Json.Default
    d.getClass.getName + "|" +
      (d eq classOf[kotlinx.serialization.json.Json].getField("Default").get(null)) + "|" +
      d.asInstanceOf[kotlinx.serialization.json.Json].configuration.classDiscriminator
