package kettle.sample.suspendvararg

suspend inline fun <reified T : Any> kind(vararg parts: String): String = T::class.java.simpleName + ":" + parts.joinToString("+")
