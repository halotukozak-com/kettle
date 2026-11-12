package kettle.consumer.serializationjson
import kotlinx.serialization.json.*
object JsonBuilderBothAritiesProbe:
  def run: String =
    val j: Json = Json((jb: JsonBuilder) => ())
    val j2: Json = Json(j, (jb: JsonBuilder) => { jb.classDiscriminator = "kind"; () })
    j.configuration.classDiscriminator + "|" + j2.configuration.classDiscriminator
