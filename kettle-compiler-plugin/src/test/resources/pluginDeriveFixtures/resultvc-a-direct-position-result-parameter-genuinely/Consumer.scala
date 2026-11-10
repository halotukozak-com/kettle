package kettle.consumer.resultvc
import kettle.sample.{ordinaryResultOk, ordinaryResultParam}

object OrdinaryResultParam {
  def run: Boolean = ordinaryResultParam(ordinaryResultOk(41))
}
