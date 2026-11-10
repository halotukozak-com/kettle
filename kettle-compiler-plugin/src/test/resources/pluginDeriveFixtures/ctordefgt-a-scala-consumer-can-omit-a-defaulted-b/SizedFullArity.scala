package kettle.consumer.ctordefaults

object SizedFullArity {
  def run: Int = new kettle.sample.Sized(3, 4).area()
}
