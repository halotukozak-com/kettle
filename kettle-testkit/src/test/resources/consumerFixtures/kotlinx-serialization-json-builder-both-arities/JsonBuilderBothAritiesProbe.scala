package kettle.consumer.serializationjson
import kotlinx.serialization.json.*
object JsonBuilderBothAritiesProbe:
  def run: String =
    val j: Json = Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)
    val j2: Json = Json(j, (jb: JsonBuilder) => { jb.classDiscriminator = "kind"; kotlin.Unit.INSTANCE })
    j.configuration.classDiscriminator + "|" + j2.configuration.classDiscriminator
