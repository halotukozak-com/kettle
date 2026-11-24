package kettle.consumer.vcanyposition
import kettle.sample.{Meters, asAny, fromAny}

object Consumer:
  def runReturn: Double = asAny(Meters(9.0)).asInstanceOf[Meters].v
  def runParam: Double = fromAny(asAny(Meters(9.0))) + fromAny(Meters(1.5))
  def run: String = runReturn.toString + "|" + runParam.toString
