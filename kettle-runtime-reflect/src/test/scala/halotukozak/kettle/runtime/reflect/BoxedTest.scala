package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.{CapturedTypeFixtureKt, Reference}
import java.util.{List as JList, Map as JMap}
import kotlin.jvm.functions.Function1 as KFunction1
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeCheckErrors

class Meters(val value: Int) extends AnyVal
class Higher[F[_]]
object Opaque:
  opaque type Id = Int
type EitherString[A] = Either[String, A]

class BoxedTest:
  // What a derived function creates at the call site, as a named local class to keep scalac from warning that an
  // anonymous one is duplicated at each inline site.
  inline private def captured[T]: String =
    inline Boxed.of[T] match
      case _: Boxed[x] =>
        final class Captured extends Reference[x]
        new Captured().getType.toString

  private def kotlinc(row: String): String = CapturedTypeFixtureKt.capturedRows().get(row)

  inline private def refusedWith(inline code: String, expectedMessage: String): Unit =
    val messages = typeCheckErrors(code).map(_.message.replaceAll("\u001b\\[[0-9;]*m", ""))
    assertTrue(messages.exists(_.contains(expectedMessage)), s"$code -> $messages")

  @Test
  def `primitives are captured as their boxes, as kotlinc writes them`(): Unit =
    assertEquals(kotlinc("Int"), captured[Int])
    assertEquals(kotlinc("MutableList<Int>"), captured[JList[Int]])
    assertEquals("scala.collection.immutable.List<java.lang.Long>", captured[List[Long]])
    assertEquals("class java.lang.Integer", captured[1])

  @Test
  def `an array of a primitive is the primitive array of Kotlin, an array of a box is its boxed array`(): Unit =
    assertEquals(kotlinc("IntArray"), captured[Array[Int]])
    assertEquals(kotlinc("Array<Int>"), captured[Array[Integer]])
    assertEquals(kotlinc("Array<String>"), captured[Array[String]])
    assertEquals(kotlinc("Array<IntArray>"), captured[Array[Array[Int]]])

  @Test
  def `function types box their primitives`(): Unit =
    assertEquals("kotlin.jvm.functions.Function1<java.lang.Integer, java.lang.Integer>", captured[KFunction1[Int, Int]])
    assertEquals("scala.Function1<java.lang.Integer, java.lang.Integer>", captured[Int => Int])

  @Test
  def `wildcard bounds are boxed like other arguments`(): Unit =
    assertEquals(kotlinc("MutableList<in Int>"), captured[JList[? >: Int]])
    assertEquals(kotlinc("MutableList<out Number>"), captured[JList[? <: Number]])
    assertEquals(kotlinc("MutableList<*>"), captured[JList[?]])

  // scalac writes `? extends C` as `C` for a final `C`, where kotlinc keeps the wildcard it takes from the
  // declaration-site variance of a Kotlin type.
  @Test
  def `an upper bound that is a final class is written without its wildcard, unlike kotlinc`(): Unit =
    assertEquals("java.util.List<? extends java.lang.Integer>", kotlinc("List<Int>"))
    assertEquals("java.util.List<java.lang.Integer>", captured[JList[? <: Int]])
    assertEquals("java.util.List<java.lang.Integer>[]", captured[Array[JList[? <: Int]]])
    assertEquals("java.util.Map<java.lang.String, java.lang.Integer>", captured[JMap[String, ? <: Int]])
    assertEquals(
      "kotlin.jvm.functions.Function1<? super java.lang.Integer, java.lang.Integer>",
      captured[KFunction1[? >: Int, ? <: Int]],
    )

  @Test
  def `a value class and a higher-kinded argument keep their own classes`(): Unit =
    assertEquals("class halotukozak.kettle.runtime.reflect.Meters", captured[Meters])
    assertEquals(
      "scala.collection.immutable.List<halotukozak.kettle.runtime.reflect.Meters>",
      captured[List[Meters]],
    )
    assertEquals("halotukozak.kettle.runtime.reflect.Higher<scala.collection.immutable.List>", captured[Higher[List]])
    assertEquals("halotukozak.kettle.runtime.reflect.Higher<scala.Option>", captured[Higher[Option]])

  @Test
  def `an abstract type is refused wherever it stands`(): Unit =
    refusedWith("def f[T]: Any = Boxed.of[T]", "cannot capture the abstract type T")
    refusedWith("def f[T]: Any = Boxed.of[List[List[T]]]", "cannot capture the abstract type T")
    refusedWith("def f[T]: Any = Boxed.of[Array[T]]", "cannot capture the abstract type T")
    refusedWith("def f[F[_]]: Any = Boxed.of[F[Int]]", "cannot capture the abstract type F")
    refusedWith("def f[F[_]]: Any = Boxed.of[Higher[F]]", "cannot capture the abstract type F")
    refusedWith("def f[T]: Any = Boxed.of[JList[? <: T]]", "cannot capture the abstract type T")
    refusedWith("def f[T]: Any = Boxed.of[JList[? >: T]]", "cannot capture the abstract type T")
    refusedWith("def f[T]: Any = Boxed.of[T | Null]", "cannot capture the abstract type T")

  @Test
  def `a union or an intersection is refused, with an abstract member or without`(): Unit =
    refusedWith("def f[T]: Any = Boxed.of[List[T | String]]", "cannot capture the union")
    refusedWith("def f[T]: Any = Boxed.of[List[T & Serializable]]", "cannot capture the intersection")
    refusedWith("Boxed.of[Int | String]", "cannot capture the union")
    refusedWith("Boxed.of[List[Int & java.io.Serializable]]", "cannot capture the intersection")

  @Test
  def `an opaque type is refused, because its signature would be Object`(): Unit =
    refusedWith("Boxed.of[Opaque.Id]", "cannot capture the opaque type")
    refusedWith("Boxed.of[List[Opaque.Id]]", "cannot capture the opaque type")

  @Test
  def `a type lambda that is not a class is refused`(): Unit =
    refusedWith("Boxed.of[Higher[EitherString]]", "cannot capture the type lambda")
