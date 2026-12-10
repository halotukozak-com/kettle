package kettle.consumer.kaml

import com.charleskorn.kaml.Yaml
import kotlinx.serialization.builtins.BuiltinSerializersKt
import kotlin.jvm.internal.StringCompanionObject

object YamlProbe:
  def run: String =
    val string = BuiltinSerializersKt.serializer(StringCompanionObject.INSTANCE)
    val serializer = BuiltinSerializersKt.MapSerializer(string, string)
    val decoded = Yaml.default.decodeFromString(serializer, "name: kettle\nkind: yaml")
    s"${decoded.get("name")}|${decoded.get("kind")}|${decoded.size}"
