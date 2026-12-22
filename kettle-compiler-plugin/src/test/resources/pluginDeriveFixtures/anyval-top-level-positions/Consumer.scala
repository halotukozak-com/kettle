package kettle.consumer.anyval

import kettle.anyval.*

object Consumer:
  def run: String =
    val p: Percent = Percent(30)
    val d: Percent = double(p)
    val boxed: java.util.List[Percent] = java.util.List.of(p, d)
    val back: Percent = boxed.get(1)
    val viaGeneric: Percent = keep(p)
    val thrown =
      try
        Percent(101)
        "no"
      catch case e: IllegalArgumentException => e.getMessage
    val eq = (p == Percent(30), p == d, p.equals(Percent(30)), p.hashCode == Percent(30).hashCode)
    List(
      describe(d),
      mint(3).value.toString,
      p.plusOne().value.toString,
      total(boxed).value.toString,
      firstOf(boxed).value.toString,
      back.value.toString,
      viaGeneric.value.toString,
      applyTwice(x => double(x), Percent(10)).value.toString,
      flip(Flag(true)).isOn.toString,
      tick(Ticks(10L), 5L).count.toString,
      both(p, Ticks(2L)).toString,
      sameName(p),
      sameName(1L),
      topPercent.value.toString,
      derivedPercent.value.toString,
      thrown,
      eq.toString,
      p.toString
    ).mkString("|")
