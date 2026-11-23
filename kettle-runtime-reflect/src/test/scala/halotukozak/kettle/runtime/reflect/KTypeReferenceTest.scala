package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.lang.reflect.Type
import java.util.{List as JList, Map as JMap}
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KTypeReferenceTest:
  private def of[T](using reference: KTypeReference[T]): KTypeReference[T] = reference

  private def forwarded[T: KTypeOf]: KTypeReference[JList[T]] = summon[KTypeReference[JList[T]]]

  private def fromContextBound[T: KTypeOf]: KTypeReference[T] = summon[KTypeReference[T]]

  private def compare(expectedKType: KType, expectedJavaType: String, actual: KTypeReference[?]): Unit =
    assertEquals(expectedKType, actual.kType)
    assertEquals(expectedJavaType, actual.javaType.getTypeName)

  @Test
  def `a plain class carries the class itself`(): Unit =
    assertEquals(classOf[User], of[User].javaType)

  @Test
  def `a plain class carries the KType of typeOf`(): Unit =
    assertEquals(KTypeFixtureKt.expectedUser(), of[User].kType)

  @Test
  def `a top-level primitive is a primitive class`(): Unit =
    assertEquals(classOf[Int], of[Int].javaType)

  @Test
  def `a generic class is a parameterized type`(): Unit =
    compare(
      KTypeFixtureKt.expectedBoxOfUser(),
      "halotukozak.kettle.runtime.reflect.fixture.Box<halotukozak.kettle.runtime.reflect.fixture.User>",
      of[Box[User]],
    )

  @Test
  def `a nested map is a parameterized type`(): Unit = compare(
    KTypeFixtureKt.expectedMapStringListInt(),
    "java.util.Map<java.lang.String, java.util.List<java.lang.Integer>>",
    of[JMap[String, JList[Int]]],
  )

  @Test
  def `an object array is the array class`(): Unit =
    assertEquals(classOf[Array[String]], of[Array[String]].javaType)

  @Test
  def `a primitive array is the primitive array class`(): Unit =
    assertEquals(classOf[Array[Int]], of[Array[Int]].javaType)

  @Test
  def `an array of a generic type is a generic array type`(): Unit = assertEquals(
    "java.util.List<java.lang.String>[]",
    of[Array[JList[String]]].javaType.getTypeName,
  )

  @Test
  def `an array of primitive arrays is a two-dimensional primitive array`(): Unit =
    assertEquals(classOf[Array[Array[Int]]], of[Array[Array[Int]]].javaType)

  @Test
  def `a star projection is an unbounded wildcard`(): Unit =
    compare(KTypeFixtureKt.expectedStarList(), "java.util.List<?>", of[JList[?]])

  @Test
  def `a covariant projection is an upper-bounded wildcard`(): Unit = compare(
    KTypeFixtureKt.expectedBoxOfOutUser(),
    "halotukozak.kettle.runtime.reflect.fixture.Box<? extends halotukozak.kettle.runtime.reflect.fixture.User>",
    of[Box[? <: User]],
  )

  @Test
  def `a contravariant projection is a lower-bounded wildcard`(): Unit = assertEquals(
    "halotukozak.kettle.runtime.reflect.fixture.Box<? super halotukozak.kettle.runtime.reflect.fixture.User>",
    of[Box[? >: User]].javaType.getTypeName,
  )

  @Test
  def `a nested class is its binary class`(): Unit =
    assertEquals(classOf[Outer.Inner], of[Outer.Inner].javaType)

  @Test
  def `a nullable top-level primitive is its box`(): Unit =
    assertEquals(classOf[Integer], KTypeReference[Int | Null](KTypeFixtureKt.expectedNullableInt()).javaType)

  @Test
  def `nullability inside a type argument is not visible in the Java type`(): Unit = assertEquals(
    "java.util.List<halotukozak.kettle.runtime.reflect.fixture.User>",
    KTypeReference[JList[User | Null] | Null](KTypeFixtureKt.expectedNullableListOfNullableUser()).javaType.getTypeName,
  )

  @Test
  def `a reference summoned through a context bound equals the direct one`(): Unit =
    assertEquals(of[JList[User]], fromContextBound[JList[User]])

  @Test
  def `a reference summoned for an abstract type forwards its KTypeOf`(): Unit =
    assertEquals(KTypeFixtureKt.expectedListOfUser(), forwarded[User].kType)

  @Test
  def `equal types give equal references`(): Unit =
    assertEquals(of[JMap[String, JList[Int]]], of[JMap[String, JList[Int]]])
