package kettle.consumer.absvar

import kettle.sample.*

final class ScalaCounter extends Counter:
  var n: Int = 1

object Consumer:
  def run: String =
    val scala = new ScalaCounter
    scala.n = 10
    val viaKotlin = bump(scala)
    val kotlin = new KotlinCounter
    kotlin.n += 5
    val asCounter: Counter = scala
    asCounter.n = 20
    s"${scala.n} $viaKotlin ${kotlin.n} ${bump(kotlin)} ${asCounter.n}"
