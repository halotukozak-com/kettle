package kettle.consumer.nestedcopy
import kettle.sample.Result

object CopyGenericNested {
  def run: String = {
    val success = Result.Success[Int](1)
    val next = success.copy(2)
    val failure = Result.Failure("no").copy("never")
    next.value.toString + ":" + failure.message
  }
}
