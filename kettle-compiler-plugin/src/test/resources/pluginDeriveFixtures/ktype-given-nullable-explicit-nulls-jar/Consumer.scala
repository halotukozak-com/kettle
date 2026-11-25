package kettle.consumer.ktypenullablejar

import halotukozak.kettle.runtime.reflect.KTypeOf
import java.util.{Collection as JCollection, List as JList, Map as JMap, Set as JSet}
import kettle.sample.{Box, Pair2, Producer, User, expected}
import kotlin.reflect.KType

object Consumer {
  private def of[T](using t: KTypeOf[T]): KType = t

  private def forwardedNullableList[T](using KTypeOf[T]): KType = of[JList[T] | Null]

  def run: String = {
    val macroTypes = List[KType](
      of[Long | Null],
      of[Short | Null],
      of[Byte | Null],
      of[Char | Null],
      of[Boolean | Null],
      of[Double | Null],
      of[Float | Null],
      of[Object | Null],
      of[User | Null],
      of[Array[Int] | Null],
      of[Array[String | Null]],
      of[Array[String] | Null],
      of[Array[Array[User | Null] | Null] | Null],
      of[JSet[User | Null] | Null],
      of[JMap[String | Null, JList[User | Null] | Null] | Null],
      of[JMap[String, JMap[Int | Null, JList[User] | Null]]],
      of[JCollection[User | Null]],
      of[java.lang.Iterable[User] | Null],
      of[Box[User | Null]],
      of[Box[Box[User | Null] | Null] | Null],
      of[Pair2[User | Null, String | Null]],
      of[Pair2[User, String] | Null],
      of[Producer[User | Null] | Null],
      of[Box[? <: User | Null]],
      of[Box[? >: User | Null] | Null],
      of[JList[?] | Null],
      of[Box[?] | Null],
      of[kotlin.jvm.functions.Function0[Int | Null]],
      of[kotlin.jvm.functions.Function1[User | Null, String] | Null],
      of[kotlin.Pair[User | Null, String] | Null],
      of[JList[User | Null] | Null],
      of[Int | Null],
      of[String | Null],
      forwardedNullableList[User]
    )
    val kotlinTypes = expected()
    macroTypes.zipWithIndex
      .map { (t, i) =>
        val k = kotlinTypes.get(i)
        s"$i:${t == k}:${t.hashCode == k.hashCode}"
      }
      .mkString("|")
  }
}
