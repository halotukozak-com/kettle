package kettle.consumer

import kettle.sample.{Animal, Dog, instance}

object UseInstance {
  def run: String = instance[Animal, Dog]().toString
}
