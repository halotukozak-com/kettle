package kettle.consumer.sweepb
import kettle.sample.makeNullable

object C {
  def run: String = makeNullable(8.0).om.toString
}
