package halotukozak.kettle.runtime.reflect

import java.lang.reflect.ParameterizedType

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

// The library-side class, shaped as kotlinc writes `object : Reference<T>() {}` in an inline function: no members
// but a constructor, and a generic superclass in a type variable.
abstract class Reference[T]:
  def captured: java.lang.reflect.Type =
    getClass.getGenericSuperclass.asInstanceOf[ParameterizedType].getActualTypeArguments()(0)

final class Anonymous[T] extends Reference[T]

class CapturedClassesTest:
  private def captured[T](using tpe: KTypeOf[T]): String =
    val copy = CapturedClasses.instantiate(tpe, classOf[Anonymous[?]]).asInstanceOf[Reference[?]]
    copy.captured.toString

  @Test
  def `a concrete type is captured whole, not erased`(): Unit =
    assertEquals(
      "scala.collection.immutable.Map<java.lang.String, scala.collection.immutable.List<java.lang.String>>",
      captured[Map[String, List[String]]],
    )

  @Test
  def `a primitive type argument is boxed, so List of Int and List of Long differ`(): Unit =
    assertEquals("scala.collection.immutable.List<java.lang.Integer>", captured[List[Int]])
    assertEquals("scala.collection.immutable.List<java.lang.Long>", captured[List[Long]])
    assertNotEquals(captured[List[Int]], captured[List[Long]])

  @Test
  def `a primitive type itself is captured as its box`(): Unit =
    assertEquals("class java.lang.Integer", captured[Int])

  @Test
  def `arrays are captured`(): Unit =
    assertEquals("class [Ljava.lang.String;", captured[Array[String]])
    assertEquals("class [I", captured[Array[Int]])
    assertEquals("java.util.List<java.lang.Integer>[]", captured[Array[java.util.List[Int]]])

  @Test
  def `a wildcard argument keeps its variance and a star projection`(): Unit =
    assertEquals("java.util.List<? extends java.lang.Number>", captured[java.util.List[? <: Number]])
    assertEquals("java.util.List<? super java.lang.Integer>", captured[java.util.List[? >: Integer]])
    assertEquals("java.util.List<?>", captured[java.util.List[?]])

  @Test
  def `one hidden class is defined for each captured type`(): Unit =
    val tpe = summon[KTypeOf[List[String]]]
    val first = CapturedClasses.instantiate(tpe, classOf[Anonymous[?]])
    val second = CapturedClasses.instantiate(tpe, classOf[Anonymous[?]])
    assertSame(first.getClass, second.getClass)
