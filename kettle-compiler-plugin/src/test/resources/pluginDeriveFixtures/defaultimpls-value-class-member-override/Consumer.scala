package kettle.consumer.gauge

import kettle.sample.{Gauge, KotlinGauge, KotlinOverridingGauge, Level, drive, level}

final class InheritingGauge extends Gauge {
  def base(): Int = 100
}

final class OverridingGauge extends Gauge {
  def base(): Int = 100

  override def bump(by: Level): Int = base() + 1000
}

object Consumer {
  def run: String = List(
    drive(new KotlinGauge),
    drive(new KotlinOverridingGauge),
    drive(new InheritingGauge),
    new InheritingGauge().bump(level(4)).toString,
    new KotlinOverridingGauge().bump(level(4)).toString,
    new OverridingGauge().bump(level(4)).toString
  ).mkString("|")
}
