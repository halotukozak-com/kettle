package kettle.consumer.vcabstractdefaults

import kettle.sample.*

final class ScalaHandler extends Handler:
  def handle(o: Ordinal, step: Int): Int = o.v * 2 + step

  def next(o: Ordinal): Ordinal = Ordinal(o.v * 2)

  def sum(o: Ordinal, rest: Array[Int]): Int = o.v * 2 + rest.sum

final class ScalaShifter extends Shifter:
  def shift(o: Ordinal, by: Int): Ordinal = Ordinal(o.v * 2 + by)

  def total(o: Ordinal, rest: Array[Int]): Int = o.v * 2 + rest.sum

object Consumer:
  private def handled(h: Handler): String =
    List(h.handle(Ordinal(5)), h.handle(Ordinal(5), 1), h.next().v, h.next(Ordinal(4)).v, h.sum(Ordinal(5), Array(1, 2))).mkString(",")

  private def shifted(s: Shifter): String =
    List(s.shift(Ordinal(5)).v, s.shift(Ordinal(5), 1).v, s.total(Ordinal(5), Array(1, 2))).mkString(",")

  def run: String =
    val handler = new ScalaHandler
    val shifter = new ScalaShifter
    List(
      handled(handler),
      callHandler(handler),
      handled(kotlinHandler()),
      callHandler(kotlinHandler()),
      shifted(shifter),
      callShifter(shifter),
      shifted(kotlinShifter()),
      callShifter(kotlinShifter())
    ).mkString("|")
