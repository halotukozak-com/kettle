package kettle.consumer.ops
import kettle.sample.Grid

object GetOperator {
  def run: Int = {
    val g = new Grid(100)
    g(3)
  }
}
