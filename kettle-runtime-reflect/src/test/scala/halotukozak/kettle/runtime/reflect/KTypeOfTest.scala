package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.{List as JList, Map as JMap, Set as JSet}
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeCheckErrors

class KTypeOfTest:
  private def of[T](using t: KTypeOf[T]): KType = t.value

  private def forwardedList[T](using KTypeOf[T]): KType = of[JList[T]]
  private def forwarded[T](using KTypeOf[T]): KType = of[T]

  private def assertSameType(expected: KType, actual: KType): Unit =
    assertEquals(expected, actual)
    assertEquals(expected.hashCode, actual.hashCode)

  @Test
  def `a plain class equals typeOf`(): Unit = assertSameType(KTypeFixtureKt.expectedUser(), of[User])

  @Test
  def `a read-only list equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedListOfUser(), of[JList[User]])

  @Test
  def `a nested map equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedMapStringListInt(), of[JMap[String, JList[Int]]])

  @Test
  def `primitives and String equal typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedInt(), of[Int])
    assertSameType(KTypeFixtureKt.expectedLong(), of[Long])
    assertSameType(KTypeFixtureKt.expectedBoolean(), of[Boolean])
    assertSameType(KTypeFixtureKt.expectedString(), of[String])

  @Test
  def `Object equals typeOf Any`(): Unit = assertSameType(KTypeFixtureKt.expectedAny(), of[Object])

  @Test
  def `a star projection equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedStarList(), of[JList[?]])

  @Test
  def `an upper-bounded wildcard is a covariant projection`(): Unit =
    assertSameType(KTypeFixtureKt.expectedBoxOfOutUser(), of[Box[? <: User]])

  @Test
  def `an array equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedArrayOfString(), of[Array[String]])

  @Test
  def `a nested class equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedInner(), of[Outer.Inner])

  @Test
  def `a generic class equals typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedBoxOfUser(), of[Box[User]])
    assertSameType(KTypeFixtureKt.expectedBoxOfListOfUser(), of[Box[JList[User]]])

  @Test
  def `a set and a two-argument map equal typeOf`(): Unit =
    assertSameType(KTypeFixtureKt.expectedSetOfUser(), of[JSet[User]])
    assertSameType(KTypeFixtureKt.expectedMapStringUser(), of[JMap[String, User]])

  @Test
  def `an abstract type argument is resolved through its own given`(): Unit =
    assertSameType(KTypeFixtureKt.expectedListOfUser(), forwardedList[User])
    assertSameType(KTypeFixtureKt.expectedListOfUser(), forwarded[JList[User]])

  @Test
  def `a Scala-only type is a compile error naming the type`(): Unit =
    val errors = typeCheckErrors("summon[KTypeOf[scala.Option[String]]]").map(_.message)
    assertTrue(errors.exists(_.contains("scala.Option")), errors.toString)

  @Test
  def `a union that is not a nullable type is a compile error naming the union`(): Unit =
    val errors = typeCheckErrors("summon[KTypeOf[String | Int]]").map(_.message)
    assertTrue(errors.exists(_.contains("union")), errors.toString)

  @Test
  def `an abstract type without a given is a compile error naming the type`(): Unit =
    val errors = typeCheckErrors("def f[T] = summon[KTypeOf[JList[T]]]").map(_.message)
    assertTrue(errors.exists(m => m.contains("no KTypeOf given") && m.contains("T")), errors.toString)
