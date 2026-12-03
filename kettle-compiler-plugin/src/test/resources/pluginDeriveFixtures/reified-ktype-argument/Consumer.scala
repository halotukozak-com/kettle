package kettle.consumer.reifiedktype

import halotukozak.kettle.runtime.reflect.KTypeOf
import kettle.sample.{describe, isA}

object Consumer {
  def run: String = {
    val tagged = isA[String]("x")
    val described = describe(summon[KTypeOf[java.util.List[String]]])
    s"$tagged|$described"
  }
}
