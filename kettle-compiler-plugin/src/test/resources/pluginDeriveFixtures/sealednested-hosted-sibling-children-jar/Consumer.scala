package kettle.consumer.hostedsibling

import kettle.sample.Accumulator

object Consumer:
  def describe(v: Accumulator.Value[Int]): String = v match
    case _: Accumulator.Ok[?] => "ok:" + v.value
    case _: Accumulator.Error =>
      try "unreachable:" + v.value
      catch case ex: IllegalStateException => "error:" + ex.getMessage

  def run: String =
    val acc = new Accumulator[String]("tag")
    val both = List[Accumulator.Value[Int]](acc.ok(1), acc.failing("boom"))
    both.map(describe).mkString(";") + "|" + acc.count()
