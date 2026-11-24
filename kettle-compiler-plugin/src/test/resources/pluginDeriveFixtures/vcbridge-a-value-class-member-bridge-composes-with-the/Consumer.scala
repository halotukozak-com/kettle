package kettle.consumer.vc621distance
import kettle.sample.Distance

object Consumer {
  def run: String = {
    val d = Distance(2.0)
    val lower = Distance(1.0)
    val higher = Distance(9.0)
    List(
      d.plus(Distance(3.0)).metres.toString,
      d.between(Distance(2.5), Distance(4.0)).metres.toString,
      d.label().text,
      d.scaled(3).toString,
      d.plus(Distance(1.5)).label().text,
      d.compareTo(lower).toString,
      d.compareTo(higher).toString,
    ).mkString("|")
  }
}
