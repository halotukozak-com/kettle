package kettle.extctx

import java.lang.reflect.ParameterizedType

/** Shaped as the `TypeReference` of a library that reads `T` back from the generic superclass of a subclass. */
abstract class TypeToken<T> {
    val type: String get() = (javaClass.genericSuperclass as ParameterizedType).actualTypeArguments[0].typeName
}

context(logger: Logger)
inline fun <reified T> describe(): String = "${logger.tag()} ${object : TypeToken<T>() {}.type}"

context(logger: Logger)
inline fun <reified T> describeValue(value: T): String = "${logger.tag()} $value ${object : TypeToken<T>() {}.type}"

context(_: Logger)
inline fun <reified T> describeAnonymous(): String = object : TypeToken<T>() {}.type

context(logger: Logger)
inline fun <reified T> Point.describeAt(value: T): String =
    "${logger.tag()} $x,$y $value ${object : TypeToken<T>() {}.type}"

context(logger: Logger)
inline fun <reified A, reified B> describePair(): String =
    "${logger.tag()} ${object : TypeToken<A>() {}.type} ${object : TypeToken<B>() {}.type}"
