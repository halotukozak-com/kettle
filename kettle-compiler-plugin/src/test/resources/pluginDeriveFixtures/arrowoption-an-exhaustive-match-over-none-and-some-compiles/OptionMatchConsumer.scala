package kettle.consumer.arrow
import arrow.core.{Option, Some, None}

object OptionMatchConsumer {
  def describe(o: Option[Int]): String = o match {
    case Some(v) => "some:" + v
    case None => "none"
  }

  def run: String = {
    val s: Option[Int] = Some[Int](7)
    val n: Option[Int] = None
    describe(s) + "|" + describe(n)
  }
}
