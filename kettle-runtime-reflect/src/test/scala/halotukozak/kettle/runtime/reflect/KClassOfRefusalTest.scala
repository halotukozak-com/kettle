package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import scala.compiletime.testing.typeCheckErrors

opaque type ClassIdentifier = String

class KClassOfRefusalTest:
  private def stripColors(message: String): String = message.replaceAll("\u001b\\[[0-9;]*m", "")

  // Calling the given directly: the refusal comes from the KTypeOf macro it summons, so the message is KTypeOf's own.
  inline private def refusedWith(inline code: String, expectedMessage: String): Unit =
    val messages = typeCheckErrors(code).map(error => stripColors(error.message))
    assertTrue(messages.exists(_.contains(expectedMessage)), s"$code -> $messages")

  @Test
  def `Scala-only types are refused with the KTypeOf message`(): Unit =
    refusedWith(
      "KClassOf.kClassOf[scala.Option[String]]",
      "KTypeOf: Scala-only type scala.Option has no Kotlin counterpart",
    )
    refusedWith("KClassOf.kClassOf[(Int, String)]", "KTypeOf: Scala-only type scala.Tuple2 has no Kotlin counterpart")
    refusedWith("KClassOf.kClassOf[Unit]", "KTypeOf: Scala-only type scala.Unit has no Kotlin counterpart")
    refusedWith("KClassOf.kClassOf[Nothing]", "KTypeOf: Scala-only type scala.Nothing has no Kotlin counterpart")

  @Test
  def `unions other than a nullable type are refused with the KTypeOf message`(): Unit =
    refusedWith("KClassOf.kClassOf[String | Int]", "KTypeOf: union")
    refusedWith("KClassOf.kClassOf[User | Null | Int]", "KTypeOf: union")

  @Test
  def `an intersection type is refused with the KTypeOf message`(): Unit =
    refusedWith("KClassOf.kClassOf[User & Marker]", "KTypeOf: intersection")

  @Test
  def `an opaque type is refused with the KTypeOf message`(): Unit =
    refusedWith("KClassOf.kClassOf[ClassIdentifier]", "KTypeOf: no KTypeOf given for abstract")
