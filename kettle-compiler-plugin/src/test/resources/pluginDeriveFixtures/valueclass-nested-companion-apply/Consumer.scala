package kettle.consumer.vcnestedconstruct
import kettle.sample.{Inner, Outer, Outer2}

object Consumer:
  def run: String = Inner(3).toString + "|" + Outer(5).toString + "|" + Outer2(7).toString
