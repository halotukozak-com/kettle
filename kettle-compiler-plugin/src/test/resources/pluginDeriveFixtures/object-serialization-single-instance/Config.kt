package kettle.objserial

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
object Config

@Serializable
data object Marker

@Serializable
class Holder(val config: Config, val marker: Marker, val label: String)

fun encodeConfig(): String = Json.encodeToString(Config.serializer(), Config)

fun encodeMarker(): String = Json.encodeToString(Marker.serializer(), Marker)

fun encodeHolder(holder: Holder): String = Json.encodeToString(Holder.serializer(), holder)

fun decodeConfig(text: String): Config = Json.decodeFromString(Config.serializer(), text)

fun decodeMarker(text: String): Marker = Json.decodeFromString(Marker.serializer(), text)

fun decodeHolder(text: String): Holder = Json.decodeFromString(Holder.serializer(), text)

fun describeSerializers(): String =
    listOf(
        Config.serializer().descriptor.serialName,
        Marker.serializer().descriptor.serialName,
        Holder.serializer().descriptor.serialName,
        Config::class.java.name,
        Marker::class.java.name,
        Marker.toString(),
    ).joinToString(",")

fun kotlinSide(): String {
    val holder = decodeHolder("""{"config":{},"marker":{},"label":"x"}""")
    return listOf(
        encodeConfig(),
        encodeMarker(),
        encodeHolder(Holder(Config, Marker, "x")),
        decodeConfig("{}") === Config,
        decodeMarker("{}") === Marker,
        holder.config === Config,
        holder.marker === Marker,
        holder.label,
        describeSerializers(),
    ).joinToString("|")
}
