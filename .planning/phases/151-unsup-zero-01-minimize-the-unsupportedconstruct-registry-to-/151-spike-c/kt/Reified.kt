package spike

inline fun <reified T> isA(x: Any?): Boolean = x is T

inline fun <reified T : Any> clsOf(): Class<T> = T::class.java

inline fun <reified T> plainInline(x: T): T = x
