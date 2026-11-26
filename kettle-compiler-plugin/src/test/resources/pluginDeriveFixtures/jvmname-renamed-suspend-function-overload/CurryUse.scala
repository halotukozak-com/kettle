package kettle.consumer.curry

import kettle.sample.{curried, partially}
import kotlin.coroutines.Continuation

object CurryUse:
  def run: String =
    val add: kotlin.jvm.functions.Function3[Int, Int, Int, Int] = (a, b, c) => a + b + c
    val addEffect: kotlin.jvm.functions.Function3[Int, Int, Continuation[Int], Object] = (a, b, k) => Int.box(a + b)
    List(
      curried(add).invoke(1).invoke(2).invoke(3).toString,
      partially((a: Int, b: Int, c: Int) => a * b * c, 2),
      partially(add, 3),
      curried(addEffect),
      partially(addEffect, 4),
    ).mkString("|")
