package kettle.consumer.outputprintln

import kettle.sample.Greeter

object Consumer {
  def run: Unit = {
    val greeter = new Greeter()
    println(greeter.greet("Ada"))
    println(greeter.greet("Grace"))
  }
}
