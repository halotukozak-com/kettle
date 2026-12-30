package kettle.consumer.resultabstract

import kettle.sample.{Base, Circle, Derived, Shape, describe, kotlinShape}
import halotukozak.kettle.runtime.{Result as KResult}

object Consumer {
  def run: String = {
    val d = new Derived(KResult.box(KResult.success(1)))
    val scalaBase = new Base(KResult.box(KResult.success(2))) { override val label: String = "scala" }
    val scalaCircle = new Circle(KResult.box(KResult.success(3)))
    List(d.result, d.label, scalaBase.result, scalaBase.label, describe(scalaCircle), describe(kotlinShape()), kotlinShape().result).mkString("|")
  }
}
