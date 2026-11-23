package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.{Collection as JCollection, Iterator as JIterator, List as JList, Map as JMap, Set as JSet}
import kotlin.jvm.functions.Function1
import kotlin.reflect.{KClass, KType}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeChecks

class KClassOfTest:
  private def of[T](using k: KClassOf[T]): KClass[T] = k

  private def forwarded[T](using KTypeOf[T]): KClass[T] = summon[KClassOf[T]]

  private def javaOf[T](using k: KClassOf[T]): Class[T] = kotlin.jvm.JvmClassMappingKt.getJavaClass(k)

  private def compare(expected: java.util.Map[String, KClass[?]], rows: (String, KClass[?])*): Unit =
    val failures = rows.flatMap: (name, actual) =>
      val kotlin = expected.get(name)
      val equal = kotlin != null && kotlin == actual && kotlin.hashCode == actual.hashCode
      println(s"KCLASS $name equal=$equal kotlin=$kotlin macro=$actual")
      Option.unless(equal)(s"$name: kotlin=$kotlin macro=$actual")
    assertTrue(failures.isEmpty, failures.mkString("\n", "\n", ""))

  @Test
  def `primitives, String, Any and Kotlin Unit`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "Int" -> of[Int],
    "Long" -> of[Long],
    "Short" -> of[Short],
    "Byte" -> of[Byte],
    "Char" -> of[Char],
    "Boolean" -> of[Boolean],
    "Double" -> of[Double],
    "Float" -> of[Float],
    "String" -> of[String],
    "Any" -> of[Any],
    "kotlin.Unit" -> of[kotlin.Unit],
  )

  @Test
  def `arrays`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "IntArray" -> of[Array[Int]],
    "LongArray" -> of[Array[Long]],
    "ByteArray" -> of[Array[Byte]],
    "Array[String]" -> of[Array[String]],
    "Array[User]" -> of[Array[User]],
    "Array[Array[String]]" -> of[Array[Array[String]]],
  )

  @Test
  def `read-only collection views map to the java.util classes`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "List" -> of[JList[User]],
    "Set" -> of[JSet[User]],
    "Map" -> of[JMap[String, User]],
    "Collection" -> of[JCollection[User]],
    "Iterable" -> of[java.lang.Iterable[User]],
    "Iterator" -> of[JIterator[User]],
    "List" -> of[JList[JList[Int]]],
  )

  @Test
  def `classes from a Kotlin fixture drop their type arguments`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "User" -> of[User],
    "Box" -> of[Box[User]],
    "Box" -> of[Box[JList[User]]],
    "Pair2" -> of[Pair2[User, String]],
    "Producer" -> of[Producer[?]],
    "Marker" -> of[Marker],
    "Holder.Nested" -> of[Holder.Nested],
    "Outer.Inner" -> of[Outer.Inner],
    "Color" -> of[Color],
    "kotlin.Pair" -> of[kotlin.Pair[User, String]],
    "Function1" -> of[Function1[Int, String]],
  )

  @Test
  def `a nullable type has the class of the non-null type`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "User" -> of[User | Null],
    "Int" -> of[Int | Null],
    "List" -> of[JList[User] | Null],
  )

  @Test
  def `a type parameter forwards the evidence of the caller`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "Int" -> forwarded[Int],
    "List" -> forwarded[JList[User]],
    "User" -> forwarded[User],
    "IntArray" -> forwarded[Array[Int]],
  )

  @Test
  def `a Scala alias is dealiased`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "List" -> of[UserList],
    "List" -> of[Wrapped[User]],
  )

  @Test
  def `java returns what T::class.java returns in Kotlin`(): Unit =
    val expected = KClassFixtureKt.javaClassRows()
    assertEquals(expected.get("Int"), javaOf[Int])
    assertEquals(expected.get("Boolean"), javaOf[Boolean])
    assertEquals(expected.get("String"), javaOf[String])
    assertEquals(expected.get("List"), javaOf[JList[User]])
    assertEquals(expected.get("IntArray"), javaOf[Array[Int]])
    assertEquals(expected.get("User"), javaOf[User])
    assertEquals(expected.get("Color"), javaOf[Color])

  @Test
  def `a KClassOf is accepted where a KClass is expected and is not a KType`(): Unit =
    val evidence: KClass[User] = summon[KClassOf[User]]
    assertEquals(KClassFixtureKt.classRows().get("User"), evidence)
    assertFalse(typeChecks("val k: KType = summon[KClassOf[User]]"))

  @Test
  def `a plain KClass is not accepted as a KClassOf`(): Unit =
    val kClass: KClass[User] = summon[KClassOf[User]]
    assertFalse(typeChecks("val e: KClassOf[User] = kClass"))

  @Test
  def `a type KTypeOf refuses is refused`(): Unit =
    assertFalse(typeChecks("summon[KClassOf[scala.Option[String]]]"))
    assertFalse(typeChecks("summon[KClassOf[User & Marker]]"))
