package kettle.consumer.functionsupertype

import kettle.sample.{Adder, Greeter, applyTo}

object Consumer {
  def run: String = {
    val adder = new Adder(10)
    val viaMember = adder.invoke(1)
    val viaFunction = applyTo[Int, String](adder, 5)
    val greeting = new Greeter().invoke()
    s"$viaMember|$viaFunction|$greeting"
  }
}
