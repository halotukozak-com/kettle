package kettle.consumer.ktoml

import com.akuleshov7.ktoml.Toml
import kotlinx.serialization.builtins.BuiltinSerializersKt
import kotlin.jvm.internal.StringCompanionObject

object TomlProbe:
  def run: String =
    val string = BuiltinSerializersKt.serializer(StringCompanionObject.INSTANCE)
    val serializer = BuiltinSerializersKt.MapSerializer(string, string)
    val decoded = Toml.Default.decodeFromString(serializer, "name = \"kettle\"\nkind = \"toml\"")
    s"${decoded.get("name")}|${decoded.get("kind")}|${decoded.size}"
