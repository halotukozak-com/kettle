package kettle.consumer.reifiedktype

import halotukozak.kettle.runtime.reflect.KTypeOf
import kettle.sample.{describe, isA}

object Consumer {
  def run: Unit = {
    println(isA[String]("x"))
    println(describe(summon[KTypeOf[java.util.List[String]]]))
  }
}
