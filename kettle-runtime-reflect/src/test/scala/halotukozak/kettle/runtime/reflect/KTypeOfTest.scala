package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.{List as JList, Map as JMap, Set as JSet}
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeCheckErrors

class KTypeOfTest:
  private def of[T](using t: KTypeOf[T]): KType = t

  private def forwardedList[T](using KTypeOf[T]): KType = of[JList[T]]
  private def forwarded[T](using KTypeOf[T]): KType = of[T]

  private def assertEqualKType(expected: KType, actual: KType): Unit =
    assertEquals(expected, actual)
    assertEquals(expected.hashCode, actual.hashCode)

  @Test
  def `a plain class equals typeOf`(): Unit = assertEqualKType(KTypeFixtureKt.expectedUser(), of[User])

  @Test
  def `a read-only list equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedListOfUser(), of[JList[User]])

  @Test
  def `a nested map equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedMapStringListInt(), of[JMap[String, JList[Int]]])

  @Test
  def `primitives and String equal typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedInt(), of[Int])
    assertEqualKType(KTypeFixtureKt.expectedLong(), of[Long])
    assertEqualKType(KTypeFixtureKt.expectedBoolean(), of[Boolean])
    assertEqualKType(KTypeFixtureKt.expectedString(), of[String])

  @Test
  def `Object equals typeOf Any`(): Unit = assertEqualKType(KTypeFixtureKt.expectedAny(), of[Object])

  @Test
  def `a star projection equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedStarList(), of[JList[?]])

  @Test
  def `an upper-bounded wildcard is a covariant projection`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedBoxOfOutUser(), of[Box[? <: User]])

  @Test
  def `an array equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedArrayOfString(), of[Array[String]])

  @Test
  def `a nested class equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedInner(), of[Outer.Inner])

  @Test
  def `a generic class equals typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedBoxOfUser(), of[Box[User]])
    assertEqualKType(KTypeFixtureKt.expectedBoxOfListOfUser(), of[Box[JList[User]]])

  @Test
  def `a set and a two-argument map equal typeOf`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedSetOfUser(), of[JSet[User]])
    assertEqualKType(KTypeFixtureKt.expectedMapStringUser(), of[JMap[String, User]])

  @Test
  def `an abstract type argument is resolved through its own given`(): Unit =
    assertEqualKType(KTypeFixtureKt.expectedListOfUser(), forwardedList[User])
    assertEqualKType(KTypeFixtureKt.expectedListOfUser(), forwarded[JList[User]])

  @Test
  def `a Scala class is described by its own class and type arguments`(): Unit =
    val option = of[Option[String]]
    assertEquals(kotlin.jvm.internal.Reflection.getOrCreateKotlinClass(classOf[Option[?]]), option.getClassifier)
    assertEquals(of[String], option.getArguments.get(0).getType)
    val list = of[scala.collection.immutable.List[User]]
    assertEquals(
      kotlin.jvm.internal.Reflection.getOrCreateKotlinClass(classOf[scala.collection.immutable.List[?]]),
      list.getClassifier,
    )
    assertEquals(KTypeFixtureKt.expectedUser(), list.getArguments.get(0).getType)
    assertEquals(
      of[(Int, String)].getClassifier,
      kotlin.jvm.internal.Reflection.getOrCreateKotlinClass(classOf[Tuple2[?, ?]]),
    )
    assertTrue(of[Option[String | Null]].getArguments.get(0).getType.isMarkedNullable)

  @Test
  def `Unit and Nothing have no class and are a compile error naming the type`(): Unit =
    val errors = typeCheckErrors("summon[KTypeOf[Unit]]").map(_.message)
    assertTrue(errors.exists(_.contains("scala.Unit")), errors.toString)

  @Test
  def `a union that is not a nullable type is a compile error naming the union`(): Unit =
    val errors = typeCheckErrors("summon[KTypeOf[String | Int]]").map(_.message)
    assertTrue(errors.exists(_.contains("union")), errors.toString)

  @Test
  def `an abstract type without a given is a compile error naming the type`(): Unit =
    val errors = typeCheckErrors("def f[T] = summon[KTypeOf[JList[T]]]").map(_.message)
    assertTrue(errors.exists(m => m.contains("no KTypeOf given") && m.contains("T")), errors.toString)
