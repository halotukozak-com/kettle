package kettle.consumer.serializationjson
import kotlinx.serialization.json.Json.Default
object JsonDefaultImportProbe:
  def run: String =
    val d: AnyRef = Default
    d.getClass.getName + "|" + d.asInstanceOf[kotlinx.serialization.json.Json].configuration.classDiscriminator
