package kettle.consumer.named
import kettle.sample.Point

object CtorNamed {
  def run: String = {
    val p = Point(y = 9, x = 4)
    p.x.toString + "," + p.y.toString
  }
}
