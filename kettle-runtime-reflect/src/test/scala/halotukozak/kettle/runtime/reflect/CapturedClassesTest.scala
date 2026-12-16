package halotukozak.kettle.runtime.reflect

import java.lang.reflect.ParameterizedType

import kotlin.reflect.{KClassifier, KType, KTypeProjection}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

// The library-side class, shaped as kotlinc writes `object : Reference<T>() {}` in an inline function: no members
// but a constructor, and a generic superclass in a type variable.
abstract class Reference[T]:
  def captured: java.lang.reflect.Type =
    getClass.getGenericSuperclass.asInstanceOf[ParameterizedType].getActualTypeArguments()(0)

final class Anonymous[T] extends Reference[T]

// Long and double constants take two constant-pool slots each, which the class-file reader has to step over.
final class WideConstants[T] extends Reference[T]:
  def wide: Array[Any] = Array(123456789012345L, 9.87654321e100, -42L, 2.5e-300, "tail")

// Several class attributes (InnerClasses, EnclosingMethod of the nested classes, and so on) before and after Signature.
final class ManyAttributes[T] extends Reference[T]:
  class Inner
  def local: AnyRef =
    class Local
    new Local
  def anonymous: AnyRef = new Object {}
  def lambda: () => Long = () => 987654321098765L

class CapturedClassesTest:
  private def captured[T](using tpe: KTypeOf[T]): String = capturedBy(classOf[Anonymous[?]], tpe)

  private def capturedBy(original: Class[? <: Reference[?]], tpe: KType): String =
    CapturedClasses.instantiate[Reference[?]](tpe, original).captured.toString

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
    val first = CapturedClasses.instantiate[Reference[?]](tpe, classOf[Anonymous[?]])
    val second = CapturedClasses.instantiate[Reference[?]](tpe, classOf[Anonymous[?]])
    assertSame(first.getClass, second.getClass)

  @Test
  def `a class file with long and double constants is read past their two-slot entries`(): Unit =
    assertEquals(
      "scala.collection.immutable.List<java.lang.String>",
      capturedBy(classOf[WideConstants[?]], summon[KTypeOf[List[String]]]),
    )

  @Test
  def `a class file with several class attributes keeps its Signature attribute patched`(): Unit =
    assertEquals(
      "scala.collection.immutable.Map<java.lang.String, java.lang.Long>",
      capturedBy(classOf[ManyAttributes[?]], summon[KTypeOf[Map[String, Long]]]),
    )

  @Test
  def `a classifier that is not a class is refused`(): Unit =
    val parameter = new KClassifier {
      override def toString = "type parameter T"
    }
    val tpe = new KType:
      def getClassifier: KClassifier = parameter
      def getArguments: java.util.List[KTypeProjection] = java.util.List.of()
      def isMarkedNullable: Boolean = false
      def getAnnotations: java.util.List[java.lang.annotation.Annotation] = java.util.List.of()
    val error = assertThrows(classOf[IllegalStateException], () => CapturedClasses.signatureOf(tpe))
    assertEquals("cannot capture a type whose classifier is not a class: type parameter T", error.getMessage)
