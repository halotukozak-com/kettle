package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.{Collection as JCollection, Iterator as JIterator, List as JList, Map as JMap, Set as JSet}
import kotlin.jvm.functions.{Function0, Function1, Function2, Function3}
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

type UserList = JList[User]
type UserListAlias = UserList
type Wrapped[A] = JList[A]

class PathOwner:
  class Member

class KTypeOfMatrixTest:
  private def of[T](using t: KTypeOf[T]): KType = t

  private def compare(expected: java.util.Map[String, KType], rows: (String, KType)*): Unit =
    val failures = rows.flatMap { (name, actual) =>
      val kotlin = expected.get(name)
      val equal = kotlin != null && kotlin == actual
      val sameHash = kotlin != null && kotlin.hashCode == actual.hashCode
      println(s"MATRIX $name equal=$equal hash=$sameHash kotlin=$kotlin macro=$actual")
      Option.when(!(equal && sameHash))(s"$name: kotlin=$kotlin macro=$actual")
    }
    assertTrue(failures.isEmpty, failures.mkString("\n", "\n", ""))

  @Test
  def `primitives, String, Any and Kotlin Unit`(): Unit =
    compare(
      KTypeMatrixFixtureKt.primitiveRows(),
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
      "Any" -> of[AnyRef],
      "kotlin.Unit" -> of[kotlin.Unit],
    )

  @Test
  def `arrays of primitives, objects and nested arrays`(): Unit =
    compare(
      KTypeMatrixFixtureKt.arrayRows(),
      "Array[Int]" -> of[Array[Int]],
      "Array[Long]" -> of[Array[Long]],
      "Array[Short]" -> of[Array[Short]],
      "Array[Byte]" -> of[Array[Byte]],
      "Array[Char]" -> of[Array[Char]],
      "Array[Boolean]" -> of[Array[Boolean]],
      "Array[Double]" -> of[Array[Double]],
      "Array[Float]" -> of[Array[Float]],
      "Array[String]" -> of[Array[String]],
      "Array[User]" -> of[Array[User]],
      "Array[Array[String]]" -> of[Array[Array[String]]],
      "Array[Array[Int]]" -> of[Array[Array[Int]]],
      "Array[List[User]]" -> of[Array[JList[User]]],
      "Array[Array[Array[User]]]" -> of[Array[Array[Array[User]]]],
    )

  @Test
  def `read-only collection views with nested generics`(): Unit =
    compare(
      KTypeMatrixFixtureKt.collectionRows(),
      "List[User]" -> of[JList[User]],
      "Set[User]" -> of[JSet[User]],
      "Map[String, User]" -> of[JMap[String, User]],
      "Collection[User]" -> of[JCollection[User]],
      "Iterable[User]" -> of[java.lang.Iterable[User]],
      "Iterator[User]" -> of[JIterator[User]],
      "List[List[List[Int]]]" -> of[JList[JList[JList[Int]]]],
      "Map[String, Map[Int, List[User]]]" -> of[JMap[String, JMap[Int, JList[User]]]],
      "Set[Set[User]]" -> of[JSet[JSet[User]]],
      "List[Array[String]]" -> of[JList[Array[String]]],
      "List[Any]" -> of[JList[Any]],
      "List[star]" -> of[JList[?]],
      "Map[star, star]" -> of[JMap[?, ?]],
      "Map[String, star]" -> of[JMap[String, ?]],
    )

  @Test
  def `user classes with one, two and three type parameters, bounds and nesting`(): Unit =
    compare(
      KTypeMatrixFixtureKt.userClassRows(),
      "User" -> of[User],
      "Box[User]" -> of[Box[User]],
      "Pair2[User, String]" -> of[Pair2[User, String]],
      "Triple3[User, String, Int]" -> of[Triple3[User, String, Int]],
      "Box[Box[Box[User]]]" -> of[Box[Box[Box[User]]]],
      "Box[List[Pair2[String, User]]]" -> of[Box[JList[Pair2[String, User]]]],
      "Bounded[Integer]" -> of[Bounded[java.lang.Integer]],
      "Recursive[String]" -> of[Recursive[String]],
      "Holder.Nested" -> of[Holder.Nested],
      "Outer.Inner" -> of[Outer.Inner],
      "Color" -> of[Color],
      "Marker" -> of[Marker],
      "kotlin.Pair[User, String]" -> of[kotlin.Pair[User, String]],
      "kotlin.Triple[User, String, Int]" -> of[kotlin.Triple[User, String, Int]],
    )

  @Test
  def `declaration-site and use-site variance and projections`(): Unit =
    compare(
      KTypeMatrixFixtureKt.varianceRows(),
      "Producer[User]" -> of[Producer[User]],
      "Consumer[User]" -> of[Consumer[User]],
      "Mixed[User, String]" -> of[Mixed[User, String]],
      "Producer[star]" -> of[Producer[?]],
      "Consumer[star]" -> of[Consumer[?]],
      "Box[out User]" -> of[Box[? <: User]],
      "Box[in User]" -> of[Box[? >: User]],
      "Box[star]" -> of[Box[?]],
      "Box[out Box[in User]]" -> of[Box[? <: Box[? >: User]]],
      "Pair2[out User, in String]" -> of[Pair2[? <: User, ? >: String]],
      "Pair2[star, out List[User]]" -> of[Pair2[?, ? <: JList[User]]],
      "Producer[out Box[star]]" -> of[Producer[Box[?]]],
    )

  @Test
  def `Kotlin function types`(): Unit =
    compare(
      KTypeMatrixFixtureKt.functionRows(),
      "Function0[Int]" -> of[Function0[Int]],
      "Function1[Int, String]" -> of[Function1[Int, String]],
      "Function2[Int, Int, Int]" -> of[Function2[Int, Int, Int]],
      "Function3[Int, Int, Int, Int]" -> of[Function3[Int, Int, Int, Int]],
      "Function0[Unit]" -> of[Function0[kotlin.Unit]],
      "Function1[List[User], Box[User]]" -> of[Function1[JList[User], Box[User]]],
      "Function1[Function1[Int, Int], Int]" -> of[Function1[Function1[Int, Int], Int]],
      "Function1[String, Int] receiver" -> of[Function1[String, Int]],
    )

  @Test
  def `Scala aliases are dealiased`(): Unit =
    compare(
      KTypeMatrixFixtureKt.collectionRows(),
      "List[User]" -> of[UserList],
      "List[User]" -> of[UserListAlias],
      "List[User]" -> of[Wrapped[User]],
    )

  @Test
  def `a path-dependent class`(): Unit =
    val owner = PathOwner()
    println("MATRIX path-dependent " + of[owner.Member])
