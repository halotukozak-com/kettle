package kettle.consumer.generics

import scala.annotation.targetName

class Person extends kettle.sample.Named, kettle.sample.Aged {
  @targetName("getDisplayName")
  val displayName: String = "p"
  @targetName("getAge")
  val age: Int = 3
}

object CombineConsumer {
  def run: String = kettle.sample.combine(new Person)
}
