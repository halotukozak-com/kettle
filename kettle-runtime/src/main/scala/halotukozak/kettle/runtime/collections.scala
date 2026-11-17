package halotukozak.kettle.runtime

import java.util as ju
import scala.jdk.javaapi.CollectionConverters

// Kotlin List/Set/Map reach Scala as java.util.List/Set/Map. These extensions convert both ways. Every
// conversion is an O(n) copy: the result is independent of the source and keeps its iteration order.

extension [A](xs: ju.List[? <: A])
  def toScalaList: List[A] = List.from(CollectionConverters.asScala(xs: ju.Collection[? <: A]))

extension [A](xs: ju.Set[? <: A])
  def toScalaSet: Set[A] = Set.from(CollectionConverters.asScala(xs: ju.Collection[? <: A]))

extension [K, V](xs: ju.Map[? <: K, ? <: V])
  def toScalaMap: Map[K, V] =
    val builder = Map.newBuilder[K, V]
    xs.forEach((k, v) => builder += k -> v)
    builder.result()

extension [A](xs: List[A])
  def toKotlinList: ju.List[A] = ju.ArrayList[A](CollectionConverters.asJavaCollection(xs))

extension [A](xs: Set[A])
  def toKotlinSet: ju.Set[A] = ju.LinkedHashSet[A](CollectionConverters.asJavaCollection(xs))

extension [K, V](xs: Map[K, V])
  def toKotlinMap: ju.Map[K, V] =
    val result = ju.LinkedHashMap[K, V]()
    xs.foreach((k, v) => result.put(k, v))
    result

// Implicit conversions between the same pairs of types. They are opt-in because each use is a silent O(n)
// copy: `import halotukozak.kettle.runtime.collections.given` (plus scala.language.implicitConversions at the
// use site). Importing `halotukozak.kettle.runtime.*` does not bring them into scope.
object collections:
  given javaListToScala[A]: Conversion[ju.List[A], List[A]] = _.toScalaList
  given javaSetToScala[A]: Conversion[ju.Set[A], Set[A]] = _.toScalaSet
  given javaMapToScala[K, V]: Conversion[ju.Map[K, V], Map[K, V]] = _.toScalaMap
  given scalaListToJava[A]: Conversion[List[A], ju.List[A]] = _.toKotlinList
  given scalaSetToJava[A]: Conversion[Set[A], ju.Set[A]] = _.toKotlinSet
  given scalaMapToJava[K, V]: Conversion[Map[K, V], ju.Map[K, V]] = _.toKotlinMap
