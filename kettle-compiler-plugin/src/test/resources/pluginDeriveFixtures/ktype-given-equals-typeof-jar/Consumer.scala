package kettle.consumer.ktypegivenjar

import halotukozak.kettle.runtime.reflect.KTypeOf
import java.util.{List as JList, Map as JMap, Set as JSet}
import kettle.sample.{Box, User, expected}
import kotlin.reflect.KType

object Consumer {
  private def of[T](using t: KTypeOf[T]): KType = t.value

  def run: String = {
    val macroTypes = List[KType](
      of[User],
      of[JList[User]],
      of[JMap[String, JList[Int]]],
      of[Int],
      of[String],
      of[JList[?]],
      of[Box[? <: User]],
      of[Box[User]],
      of[Box[JList[User]]],
      of[JSet[User]]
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
