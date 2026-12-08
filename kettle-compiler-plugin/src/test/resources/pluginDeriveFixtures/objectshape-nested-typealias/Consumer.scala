package kettle.consumer.shapefour
import kettle.shapefour.*

object Consumer:
  def run: String =
    val r: String = Registry.first(java.util.Arrays.asList("a", "b"))
    r + Registry.toString.isEmpty
