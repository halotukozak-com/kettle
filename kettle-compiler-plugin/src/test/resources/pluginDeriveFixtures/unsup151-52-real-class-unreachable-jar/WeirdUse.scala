package kettle.consumer.names

object WeirdUse {
  def run: String = new kettle.sample.Outer.`Weird name`(4).twice().toString
}
