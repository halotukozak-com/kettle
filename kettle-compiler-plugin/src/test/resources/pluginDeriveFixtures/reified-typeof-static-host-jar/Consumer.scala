package kettle.consumer.reifiedtypeofstatichost

import halotukozak.kettle.runtime.reflect.KTypeOf
import kettle.sample.{Described, User, describe, expectedInt, expectedList, expectedMap}

object Consumer {
  private def same(actual: Described, expected: Described): String =
    s"${actual.label == expected.label},${actual.kType == expected.kType},${actual.kType.hashCode == expected.kType.hashCode}"

  def forwarded[T](value: T)(using KTypeOf[T]): Described = describe[T](200, 1L, value)

  def run: String = List(
    same(describe[java.util.List[User]](200, 1L, new java.util.ArrayList[User]()), expectedList()),
    same(describe[Int](1, 2L, 7), expectedInt()),
    same(describe[java.util.Map[String, java.util.List[Int]]](3, 4L, new java.util.HashMap()), expectedMap()),
    same(forwarded[java.util.List[User]](new java.util.ArrayList[User]()), expectedList())
  ).mkString("|")
}
