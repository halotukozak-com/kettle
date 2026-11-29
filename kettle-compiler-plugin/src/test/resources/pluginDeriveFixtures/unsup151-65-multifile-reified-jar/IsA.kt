@file:JvmMultifileClass
@file:JvmName("Checks")

package kettle.sample

inline fun <reified T> isA(x: Any?): Boolean = x is T
