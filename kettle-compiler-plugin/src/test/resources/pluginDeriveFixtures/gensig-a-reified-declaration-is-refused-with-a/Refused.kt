package kettle.sample

inline fun <reified T : Enum<T>> nameOf(): String = enumValues<T>().toList().toString()
