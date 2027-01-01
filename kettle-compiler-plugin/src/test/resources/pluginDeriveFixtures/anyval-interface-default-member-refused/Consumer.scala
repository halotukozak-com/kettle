package kettle.consumer.gauge

import kettle.sample.{Gauge, KotlinOverridingGauge, Level, drive, level}

final class InheritingGauge extends Gauge {
  def base(): Int = 100
}

object Consumer {
  def run: String = List(
    drive(new KotlinOverridingGauge),
    drive(new InheritingGauge)
  ).mkString("|")
}
