package kettle.consumer.arrow

import arrow.core.{None, Option, Some}

object NoneProbe {
  private def matched(o: Option[Int]): String = o match {
    case None => "case-none"
    case _: Some[?] => "case-some"
  }

  def run: String = {
    val none: Option[Int] = None
    val folded = none.fold(() => "none", _ => "some")
    val fromKotlin: Option[Int] = new Some(1).filter(_ => false)
    s"$folded|${fromKotlin eq None}|${matched(none)},${matched(fromKotlin)}|$none"
  }
}
