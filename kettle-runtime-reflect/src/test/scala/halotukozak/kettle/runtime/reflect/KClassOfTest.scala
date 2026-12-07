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
  def `a union or an intersection is refused`(): Unit =
    assertTrue(typeChecks("summon[KClassOf[scala.Option[String]]]"))
    assertTrue(typeChecks("summon[KClassOf[Unit]]"))
    assertFalse(typeChecks("summon[KClassOf[User & Marker]]"))

  @Test
  def `nested arrays, enums, a Kotlin object and bounded generic classes`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "Array[Array[Int]]" -> of[Array[Array[Int]]],
    "Array[List]" -> of[Array[JList[User]]],
    "Color" -> of[Color],
    "Singleton" -> of[Singleton],
    "Bounded" -> of[Bounded[java.lang.Integer]],
    "Recursive" -> of[Recursive[String]],
    "Mixed" -> of[Mixed[User, String]],
    "Triple3" -> of[Triple3[User, String, Int]],
    "Consumer" -> of[Consumer[?]],
  )

  @Test
  def `a type alias to a primitive gives the primitive class`(): Unit = compare(
    KClassFixtureKt.classRows(),
    "Int" -> of[ClassCount],
    "Long" -> of[Long],
  )

  @Test
  def `java of each primitive, array, enum and Kotlin class equals Kotlin's T::class.java`(): Unit =
    val expected = KClassFixtureKt.javaClassRows()
    val rows = Seq[(String, Class[?])](
      "Int" -> javaOf[Int],
      "Long" -> javaOf[Long],
      "Short" -> javaOf[Short],
      "Byte" -> javaOf[Byte],
      "Char" -> javaOf[Char],
      "Boolean" -> javaOf[Boolean],
      "Double" -> javaOf[Double],
      "Float" -> javaOf[Float],
      "String" -> javaOf[String],
      "List" -> javaOf[JList[User]],
      "IntArray" -> javaOf[Array[Int]],
      "Array[Array[Int]]" -> javaOf[Array[Array[Int]]],
      "Array[List]" -> javaOf[Array[JList[User]]],
      "User" -> javaOf[User],
      "Color" -> javaOf[Color],
      "Singleton" -> javaOf[Singleton],
      "Bounded" -> javaOf[Bounded[java.lang.Integer]],
      "Recursive" -> javaOf[Recursive[String]],
    )
    val failures = rows.filterNot((name, actual) => expected.get(name) == actual).map(_._1)
    assertTrue(failures.isEmpty, s"java differs for $failures")

  private def compareInstances(rows: (String, KClass[?], Any, Boolean)*): Unit =
    val failures = rows.flatMap: (name, kClass, value, expected) =>
      val actual = kClass.isInstance(value)
      println(s"KCLASS isInstance $name expected=$expected actual=$actual")
      Option.unless(actual == expected)(s"$name: expected=$expected actual=$actual")
    assertTrue(failures.isEmpty, failures.mkString("\n", "\n", ""))

  // These rows pin kotlin-stdlib behaviour of KClass.isInstance that a later is/as? lowering would rely on; they do
  // not test code of ours.
  @Test
  def `stdlib isInstance boxes primitives`(): Unit = compareInstances(
    ("Int accepts a boxed Int", of[Int], 1: Any, true),
    ("Int refuses a String", of[Int], "s": Any, false),
    ("Int refuses a boxed Long", of[Int], 1L: Any, false),
    ("Boolean accepts a boxed Boolean", of[Boolean], true: Any, true),
    ("String accepts a String", of[String], "s": Any, true),
    ("Any accepts a String", of[Any], "s": Any, true),
  )

  @Test
  def `stdlib isInstance tells a Kotlin List from a Scala List`(): Unit = compareInstances(
    ("List accepts a java ArrayList", of[JList[User]], new java.util.ArrayList[Int](): Any, true),
    ("List refuses a Scala List", of[JList[User]], scala.List(1): Any, false),
    ("Set refuses a java ArrayList", of[JSet[User]], new java.util.ArrayList[Int](): Any, false),
  )

  @Test
  def `stdlib isInstance refuses null and checks array element types`(): Unit = compareInstances(
    ("User refuses null", of[User], null, false),
    ("User accepts a User", of[User], new User(): Any, true),
    ("IntArray accepts an int[]", of[Array[Int]], Array(1): Any, true),
    ("IntArray refuses a long[]", of[Array[Int]], Array(1L): Any, false),
    ("Array[String] accepts a String[]", of[Array[String]], Array("a"): Any, true),
    ("Array[String] refuses an int[]", of[Array[String]], Array(1): Any, false),
  )

type ClassCount = Int
