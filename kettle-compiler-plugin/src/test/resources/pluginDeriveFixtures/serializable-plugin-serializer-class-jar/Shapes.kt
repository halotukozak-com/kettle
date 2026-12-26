package kettle.serialplugin

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
class Cookie(val name: String, val value: String)

@Serializable
data class Wrapper(val cookie: Cookie, val tag: String)

fun encodeWrapper(wrapper: Wrapper): String = Json.encodeToString(Wrapper.serializer(), wrapper)
