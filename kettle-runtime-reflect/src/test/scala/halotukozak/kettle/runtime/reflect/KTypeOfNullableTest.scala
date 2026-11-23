package halotukozak.kettle.runtime.reflect

import halotukozak.kettle.runtime.reflect.fixture.*
import java.util.List as JList
import kotlin.reflect.KType
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KTypeOfNullableTest:
  private def of[T](using t: KTypeOf[T]): KType = t

  private def compare(rows: (String, KType)*): Unit =
    val expected = KTypeFixtureKt.nullableRows()
    val failures = rows.flatMap: (name, actual) =>
      val kotlin = expected.get(name)
      val equal = kotlin != null && kotlin == actual && actual == kotlin
      val sameHash = kotlin != null && kotlin.hashCode == actual.hashCode
      println(s"NULLABLE $name equal=$equal hash=$sameHash kotlin=$kotlin macro=$actual")
      Option.unless(equal && sameHash)(s"$name: kotlin=$kotlin macro=$actual")
    assertTrue(failures.isEmpty, failures.mkString("\n", "\n", ""))

  @Test
  def `a nullable KType equals the typeOf of the nullable type`(): Unit = compare(
    "String" -> KTypeOf.nullable(of[String]),
    "List<User>" -> KTypeOf.nullable(of[JList[User]]),
    "Int" -> KTypeOf.nullable(of[Int]),
    "Array<String>" -> KTypeOf.nullable(of[Array[String]]),
  )

  @Test
  def `an already nullable KType stays equal to the typeOf of it`(): Unit = compare(
    "User" -> KTypeOf.nullable(KTypeOf.nullable(of[User])),
  )
