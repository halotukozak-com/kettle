package kettle.consumer.serializationjson
object JsonDefaultMemberProbe:
  def run: String = kotlinx.serialization.json.Json.Default.configuration.classDiscriminator
