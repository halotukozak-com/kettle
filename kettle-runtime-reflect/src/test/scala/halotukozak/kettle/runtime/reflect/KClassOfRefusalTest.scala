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
  def `types without a class are refused with the KTypeOf message`(): Unit =
    refusedWith("KClassOf.kClassOf[Unit]", "KTypeOf: Scala type scala.Unit has no class to describe")
    refusedWith("KClassOf.kClassOf[Nothing]", "KTypeOf: Scala type scala.Nothing has no class to describe")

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
