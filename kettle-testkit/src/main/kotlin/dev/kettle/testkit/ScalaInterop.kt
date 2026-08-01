package dev.kettle.testkit

import scala.jdk.javaapi.CollectionConverters

/** Converts a Kotlin collection into the `scala.collection.immutable.List` tasty-query APIs expect. */
fun <A> Collection<A>.toScalaList(): scala.collection.immutable.List<A> =
    CollectionConverters.asScala(ArrayList(this)).toList()

/** Materialises any Scala collection into a Kotlin list by walking its iterator. */
fun <A> scala.collection.Iterable<A>.toKotlinList(): List<A> {
    val result = ArrayList<A>()
    val iterator = this.iterator()
    while (iterator.hasNext()) {
        result.add(iterator.next())
    }
    return result
}
