package kettle.consumer
import kettle.core.Crate
object CrateConsumer {
  def run(): Int = {
    val c: Crate[Int] = new Crate(7)
    val widened: Crate[Any] = c
    c.item
  }
}
