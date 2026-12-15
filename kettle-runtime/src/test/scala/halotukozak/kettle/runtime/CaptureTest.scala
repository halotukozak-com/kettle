package halotukozak.kettle.runtime

import java.lang.reflect.ParameterizedType

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

// The library-side class, shaped as kotlinc writes `object : Reference<T>() {}` in an inline function: no members
// but a constructor, and a generic superclass in a type variable.
abstract class Reference[T]:
  def captured: java.lang.reflect.Type =
    getClass.getGenericSuperclass.asInstanceOf[ParameterizedType].getActualTypeArguments()(0)

final class Anonymous[T] extends Reference[T]

class CaptureTest:
  private def captured[T](using capture: Capture[T]): String =
    val copy = CapturedClasses.instantiate(capture, classOf[Anonymous[?]]).asInstanceOf[Reference[?]]
    copy.captured.toString

  @Test
  def `a concrete type is captured whole, not erased`(): Unit =
    assertEquals(
      "scala.collection.immutable.Map<java.lang.String, scala.collection.immutable.List<java.lang.String>>",
      captured[Map[String, List[String]]],
    )

  @Test
  def `an array and a wildcard argument are captured`(): Unit =
    assertEquals("class [Ljava.lang.String;", captured[Array[String]])
    assertEquals("java.util.List<? extends java.lang.Number>", captured[java.util.List[? <: Number]])

  @Test
  def `the erasure of the captured type is the class tag's class`(): Unit =
    assertEquals(classOf[Int], summon[Capture[Int]].runtimeClass)
    assertEquals(classOf[List[?]], summon[Capture[List[String]]].runtimeClass)

  @Test
  def `a primitive type argument is written as Object by scalac`(): Unit =
    assertEquals(captured[List[Int]], captured[List[Long]])

  @Test
  def `a type variable is refused instead of captured as Any`(): Unit =
    def generic[T: scala.reflect.ClassTag]: String = captured[T]
    val failure = assertThrows(classOf[IllegalArgumentException], () => generic[String])
    assertTrue(failure.getMessage.contains("cannot capture"), failure.getMessage)

  @Test
  def `one hidden class is defined for each captured type`(): Unit =
    val capture = summon[Capture[List[String]]]
    val first = CapturedClasses.instantiate(capture, classOf[Anonymous[?]])
    val second = CapturedClasses.instantiate(capture, classOf[Anonymous[?]])
    assertSame(first.getClass, second.getClass)
