package kettle.consumer.ktypenullablejar

import halotukozak.kettle.runtime.reflect.KTypeOf
import java.util.List as JList
import kettle.sample.{User, expected}
import kotlin.reflect.KType

object Consumer {
  private def of[T](using t: KTypeOf[T]): KType = t.value

  private def forwardedNullableList[T](using KTypeOf[T]): KType = of[JList[T] | Null]

  def run: String = {
    val macroTypes = List[KType](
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
