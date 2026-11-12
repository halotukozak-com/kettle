package kettle.consumer

object UseControl {
  def run: String = new kettle.sample.UnrelatedControlClass(7).n.toString
}
