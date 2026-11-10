package kettle.consumer.ctordefaults

object SizedOmitted {
  def run: Int = new kettle.sample.Sized(3).area()
}
