package kettle.consumer.absvarnested

import kettle.sample.*

final class ScalaBase extends Holder.CounterBase:
  var n: Int = 20

final class ScalaCounter extends Holder.Counter:
  var m: Int = 1

object Consumer:
  def run: String =
    val base = new ScalaBase
    val viaKotlin = base.bump()
    val kotlin = new Holder.KotlinCounter
    val counter = new ScalaCounter
    s"$viaKotlin ${kotlin.bump()} ${Holder.bumpCounter(counter)} ${counter.m}"
