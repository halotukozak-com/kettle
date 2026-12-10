package kettle.consumer.turbine

import app.cash.turbine.Turbine

object TurbineProbe:
  def run: String =
    val turbine = Turbine[Int]()
    turbine.add(7)
    turbine.takeItem().toString
