package kettle.consumer.vcmember

object Consumer {
  def one: Double = new kettle.sample.Ruler().lengthPlusOne(3.0)
  def two: Double = new kettle.sample.Ruler().scaled(2.5, 2)
  def ctl: Int = new kettle.sample.Ruler().plain(4)
  def run: String = List(one.toString, two.toString, ctl.toString).mkString("|")
}
