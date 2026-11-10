package kettle.consumer.defaults
import kettle.sample.sum3

object TwoDefaults {
  def run: String = {
    val zero = sum3(1)
    val one = sum3(1, 2)
    val two = sum3(1, 2, 3)
    zero.toString + "," + one.toString + "," + two.toString
  }
}
