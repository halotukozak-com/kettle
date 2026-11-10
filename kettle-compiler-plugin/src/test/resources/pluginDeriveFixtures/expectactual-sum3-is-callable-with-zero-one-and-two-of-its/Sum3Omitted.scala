package kettle.consumer.kmpdefault
import kettle.kmpdefault.sum3

object Sum3Omitted:
  def run: String =
    val zero = sum3(1)
    val one = sum3(1, 2)
    val two = sum3(1, 2, 3)
    zero.toString + "," + one.toString + "," + two.toString
