package kettle.consumer.ktypenullableabstractjar

import halotukozak.kettle.runtime.reflect.KTypeOf
import java.util.List as JList
import kettle.sample.{User, expected}
import kotlin.reflect.KType

object Consumer {
  private def forwardedNullable[T](using KTypeOf[T]): KType = summon[KTypeOf[T | Null]]

  def run: String = {
    val macroTypes = List[KType](
      forwardedNullable[String],
      forwardedNullable[JList[User]],
      forwardedNullable[Int],
      forwardedNullable[Array[String]],
      forwardedNullable[User | Null]
    )
    val kotlinTypes = expected()
    macroTypes.zipWithIndex
      .map { (t, i) =>
        val k = kotlinTypes.get(i)
        s"$i:${t == k}:${k == t}:${t.hashCode == k.hashCode}"
      }
      .mkString("|")
  }
}
