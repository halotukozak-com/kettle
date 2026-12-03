package kettle.consumer.effects

import kettle.sample.{Runner, describe, repeatTwice}
import kotlin.coroutines.Continuation

object EffectsUse:
  def run: String =
    val add: kotlin.jvm.functions.Function3[Int, Int, Continuation[Int], Object] = (a, b, k) => Int.box(a + b)
    val same: kotlin.jvm.functions.Function2[String, Continuation[String], Object] = (s, k) => s
    List(
      describe(add),
      repeatTwice(same, "x"),
      Runner().label(same, "y"),
    ).mkString("|")
