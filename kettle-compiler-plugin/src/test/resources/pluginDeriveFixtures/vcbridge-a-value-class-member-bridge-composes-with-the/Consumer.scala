package kettle.consumer.vc621distance
import kettle.sample.Distance

object Consumer {
  def run: String = {
    val d = Distance(2.0)
    val lower: Double = 1.0
    val higher: Double = 9.0
    List(
      d.plus(3.0).toString,
      d.between(2.5, 4.0).toString,
      d.label(),
      d.scaled(3).toString,
      Distance(d.plus(1.5)).label(),
      d.compareTo(lower).toString,
      d.compareTo(higher).toString,
    ).mkString("|")
  }
}
