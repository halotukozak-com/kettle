package kettle.consumer.vc17nullable
import kettle.sample.boxNullable

object Consumer:
  def run: String = String.valueOf(boxNullable(null))
