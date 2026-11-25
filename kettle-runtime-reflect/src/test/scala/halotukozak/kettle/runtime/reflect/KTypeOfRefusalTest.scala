package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.List as JList
import kotlin.jvm.internal.Reflection
import kotlin.reflect.{KType, KTypeProjection}
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeCheckErrors

opaque type Identifier = String

trait Shape
object ScalaObject
enum ScalaEnum:
  case First

class KTypeOfRefusalTest:
  private def stripColors(message: String): String = message.replaceAll("\u001b\\[[0-9;]*m", "")

  // Calling the given directly surfaces the macro's own message; a plain `summon` reports it as a missing given.
  inline private def refusedWith(inline code: String, expectedMessage: String): Unit =
    val messages = typeCheckErrors(code).map(error => stripColors(error.message))
    assertTrue(messages.exists(_.contains(expectedMessage)), s"$code -> $messages")

  inline private def refusedByImplicitSearch(inline code: String, typeName: String): Unit =
    val messages = typeCheckErrors(code).map(error => stripColors(error.message))
    assertTrue(messages.exists(m => m.contains("No given instance") && m.contains(typeName)), s"$code -> $messages")

  private def of[T](using t: KTypeOf[T]): KType = t

  private def forwardedOnce[T](using KTypeOf[T]): KType = of[Box[T]]
  private def forwardedTwice[T](using KTypeOf[T]): KType = forwardedOnce[JList[T]]
  private def forwardedThrice[T](using KTypeOf[T]): KType = forwardedTwice[Box[T]]
  private def forwardedHigherKinded[F[_]](using KTypeOf[F[User]]): KType = of[F[User]]

  private def classType(cls: Class[?]): KType = Reflection.typeOf(cls)

  private def kotlinRow(rows: java.util.Map[String, KType], name: String): KType = rows.get(name)

  @Test
  def `Scala-only types name themselves in the macro message`(): Unit =
    refusedWith(
      "KTypeOf.kTypeOf[scala.Option[String]]",
      "KTypeOf: Scala-only type scala.Option has no Kotlin counterpart",
    )
    refusedWith("KTypeOf.kTypeOf[(Int, String)]", "KTypeOf: Scala-only type scala.Tuple2 has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[Unit]", "KTypeOf: Scala-only type scala.Unit has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[Nothing]", "KTypeOf: Scala-only type scala.Nothing has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[Null]", "KTypeOf: Scala-only type scala.Null has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[AnyVal]", "KTypeOf: Scala-only type scala.AnyVal has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[Matchable]", "KTypeOf: Scala-only type scala.Matchable has no Kotlin counterpart")
    refusedWith(
      "KTypeOf.kTypeOf[Either[String, Int]]",
      "KTypeOf: Scala-only type scala.util.Either has no Kotlin counterpart",
    )
    refusedWith(
      "KTypeOf.kTypeOf[scala.collection.immutable.List[String]]",
      "KTypeOf: Scala-only type scala.collection.immutable.List has no Kotlin counterpart",
    )
    refusedWith(
      "KTypeOf.kTypeOf[scala.collection.immutable.Map[String, Int]]",
      "KTypeOf: Scala-only type scala.collection.immutable.Map has no Kotlin counterpart",
    )
    refusedWith("KTypeOf.kTypeOf[Int => String]", "KTypeOf: Scala-only type scala.Function1 has no Kotlin counterpart")
    refusedWith("KTypeOf.kTypeOf[() => Int]", "KTypeOf: Scala-only type scala.Function0 has no Kotlin counterpart")

  @Test
  def `Scala-only types are refused by plain summon as a missing given naming the type`(): Unit =
    refusedByImplicitSearch("summon[KTypeOf[scala.Option[String]]]", "Option[String]")

  @Test
  def `unions other than a nullable type are refused`(): Unit =
    refusedWith("KTypeOf.kTypeOf[String | Int]", "KTypeOf: union scala.Predef.String | scala.Int has no Kotlin type")
    refusedWith("KTypeOf.kTypeOf[User | Null | Int]", "KTypeOf: union")

  @Test
  def `an intersection type is refused`(): Unit =
    refusedWith("KTypeOf.kTypeOf[User & Marker]", "KTypeOf: intersection")

  @Test
  def `a wildcard with both bounds is refused`(): Unit =
    refusedWith(
      "KTypeOf.kTypeOf[Box[? >: User <: Object]]",
      "KTypeOf: bounded wildcard _ >: halotukozak.kettle.runtime.reflect.fixture.User <: java.lang.Object has no Kotlin projection",
    )

  @Test
  def `an opaque type or an abstract type without a given is refused`(): Unit =
    refusedWith("KTypeOf.kTypeOf[Identifier]", "KTypeOf: no KTypeOf given for abstract")

  @Test
  def `an abstract type is forwarded through several nesting levels`(): Unit =
    val rows = KTypeMatrixFixtureKt.userClassRows()
    assertEquals(kotlinRow(rows, "Box[User]"), forwardedOnce[User])
    assertEquals(kotlinRow(rows, "Box[List[User]]"), forwardedTwice[User])
    assertEquals(kotlinRow(rows, "Box[List[Box[User]]]"), forwardedThrice[User])
    assertEquals(kotlinRow(rows, "Box[List[Box[User]]]").hashCode, forwardedThrice[User].hashCode)

  @Test
  def `a higher-kinded type is forwarded when the applied type has its own given`(): Unit =
    assertEquals(kotlinRow(KTypeMatrixFixtureKt.collectionRows(), "List[User]"), forwardedHigherKinded[JList])

  @Test
  def `Scala-defined classes map to their own class`(): Unit =
    assertEquals(classType(classOf[Shape]), of[Shape])
    assertEquals(classType(classOf[ScalaEnum]), of[ScalaEnum])
    assertEquals(classType(classOf[java.lang.Integer]), of[java.lang.Integer])
    assertEquals(classType(classOf[Object]), of[Object])
    assertEquals(classType(ScalaObject.getClass), of[ScalaObject.type])
    assertEquals(classType(classOf[ScalaEnum]), of[ScalaEnum.First.type])

  @Test
  def `a Kotlin object type is the class of the object`(): Unit =
    assertEquals(kotlinRow(KTypeMatrixFixtureKt.userClassRows(), "Singleton.type"), of[Singleton])

  @Test
  def `a path-dependent class and a class local to a method map to their runtime class`(): Unit =
    val owner = PathOwner()
    assertEquals(classType(classOf[PathOwner#Member]), of[owner.Member])
    class LocalClass
    assertEquals(classType(classOf[LocalClass]), of[LocalClass])

  @Test
  def `a Scala type lambda is applied before the macro runs`(): Unit =
    type Local = [A] =>> JList[A]
    assertEquals(kotlinRow(KTypeMatrixFixtureKt.collectionRows(), "List[User]"), of[Local[User]])

  @Test
  def `a Class type maps to java Class`(): Unit =
    assertEquals(Reflection.typeOf(classOf[Class[?]], KTypeProjection.Companion.getSTAR), of[Class[?]])
