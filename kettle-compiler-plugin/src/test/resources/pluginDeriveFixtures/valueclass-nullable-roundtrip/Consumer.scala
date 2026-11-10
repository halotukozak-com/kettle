package kettle.consumer.vcnullableconstruct
import kettle.sample.{Meters, boxNullable}

object Consumer:
  def run: String = boxNullable(Meters(7.0)).toString + "|" + boxNullable(null)
