package kettle.consumer.reifiedtypeofnullable

import kettle.sample.*

import kotlin.reflect.KType

object Consumer {
  private def same(actual: KType, expected: KType): String =
    s"${actual == expected},${actual.hashCode == expected.hashCode}"

  def run: String = List(
    same(nullableOf[User](), expectedNullableUser()),
    same(nullableOf[User | Null](), expectedNullableUser()),
    same(nullableOf[java.util.List[User]](), expectedNullableList()),
    same(listOfType[User | Null](), expectedListOfNullableUser()),
    same(mapOfTypes[String, Int](), expectedStringIntMap())
  ).mkString("|")
}
