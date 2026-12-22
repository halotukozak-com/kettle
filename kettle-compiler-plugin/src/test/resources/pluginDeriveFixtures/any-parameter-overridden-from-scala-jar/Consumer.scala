package kettle.consumer.anyoverride
import kettle.sample.{Handler, Meters, dispatch}

class Loud extends Handler:
  override def handle(a: Any): String = "loud:" + a

object Consumer:
  def run: String =
    val h = Loud()
    List(
      h.handle("s"),
      dispatch(h, 4),
      dispatch(Handler(), "t"),
      dispatch(h, Meters(1.0)).startsWith("loud:")
    ).mkString("|")
