package halotukozak.kettle.runtime

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

import java.util as ju

class CollectionsTest:

  @Test
  def `toScalaList copies a java List`(): Unit =
    val source = ju.ArrayList[Int]()
    source.add(1)
    source.add(2)
    source.add(3)
    val converted: List[Int] = source.toScalaList
    source.add(4)
    assertEquals(List(1, 2, 3), converted)

  @Test
  def `toScalaSet and toScalaMap keep the iteration order of the source`(): Unit =
    val set = ju.LinkedHashSet[String]()
    set.add("c")
    set.add("a")
    set.add("b")
    assertEquals(List("c", "a", "b"), set.toScalaSet.toList)

    val map = ju.LinkedHashMap[String, Int]()
    map.put("z", 1)
    map.put("m", 2)
    map.put("a", 3)
    assertEquals(List("z" -> 1, "m" -> 2, "a" -> 3), map.toScalaMap.toList)

  @Test
  def `toKotlinList toKotlinSet toKotlinMap build java collections with the same elements`(): Unit =
    val list: ju.List[Int] = List(1, 2).toKotlinList
    assertEquals(2, list.size())
    assertEquals(1, list.get(0))
    assertEquals(2, list.get(1))

    val set: ju.Set[Int] = Set(5).toKotlinSet
    assertEquals(1, set.size())
    assertTrue(set.contains(5))

    val map: ju.Map[String, Int] = Map("k" -> 7).toKotlinMap
    assertEquals(1, map.size())
    assertEquals(7, map.get("k"))

  @Test
  def `the Kotlin direction preserves order and copies`(): Unit =
    val source = List(3, 1, 2)
    val list = source.toKotlinList
    assertEquals(List(3, 1, 2), List.from(scala.jdk.javaapi.CollectionConverters.asScala(list)))
    list.add(9)
    assertEquals(List(3, 1, 2), source)

  @Test
  def `empty inputs give empty outputs`(): Unit =
    assertEquals(Nil, ju.ArrayList[Int]().toScalaList)
    assertTrue(ju.HashSet[Int]().toScalaSet.isEmpty)
    assertTrue(ju.HashMap[Int, Int]().toScalaMap.isEmpty)
    assertTrue(List.empty[Int].toKotlinList.isEmpty)
    assertTrue(Set.empty[Int].toKotlinSet.isEmpty)
    assertTrue(Map.empty[Int, Int].toKotlinMap.isEmpty)

  @Test
  def `null elements survive the java to Scala direction`(): Unit =
    val source = ju.ArrayList[String]()
    source.add(null)
    source.add("x")
    assertEquals(List(null, "x"), source.toScalaList)

  @Test
  def `a round trip is the identity`(): Unit =
    val xs = List(1, 2, 3)
    assertEquals(xs, xs.toKotlinList.toScalaList)
    val set = Set(1, 2)
    assertEquals(set, set.toKotlinSet.toScalaSet)
    val map = Map("a" -> 1, "b" -> 2)
    assertEquals(map, map.toKotlinMap.toScalaMap)

  @Test
  def `the opt-in givens convert implicitly`(): Unit =
    import scala.language.implicitConversions
    import halotukozak.kettle.runtime.collections.given
    val fromJava: List[Int] = List(1, 2).toKotlinList
    val back: ju.List[Int] = List(4, 5)
    assertEquals(List(1, 2), fromJava)
    assertEquals(2, back.size())
