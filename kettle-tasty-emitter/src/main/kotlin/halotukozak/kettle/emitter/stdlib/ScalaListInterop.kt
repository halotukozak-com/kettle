package halotukozak.kettle.emitter.stdlib

import scala.jdk.javaapi.CollectionConverters

/**
 * Converts a Kotlin collection into the `scala.collection.immutable.List` tasty-query's entry points expect.
 *
 * Deliberately duplicated from kettle-testkit's ScalaInterop: kettle-testkit is a test-only dependency of
 * kettle-tasty-emitter, and promoting it to `implementation` would put the Scala 3 compiler oracle on the
 * emitter's production classpath.
 */
internal fun <A> Collection<A>.toScalaList(): scala.collection.immutable.List<A> =
    CollectionConverters.asScala(ArrayList(this)).toList()
