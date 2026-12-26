package kettle.sample.lazyis

inline fun <reified T> lazyIs(value: Any?): Lazy<Boolean> = lazy { value is T }

inline fun <reified T> viaLazy(value: Any?): Lazy<Boolean> = lazyIs<T>(value)

fun expectedLazy(): String = listOf(viaLazy<String>("a").value, viaLazy<String>(1).value, viaLazy<Int>(1).value).joinToString(",")
