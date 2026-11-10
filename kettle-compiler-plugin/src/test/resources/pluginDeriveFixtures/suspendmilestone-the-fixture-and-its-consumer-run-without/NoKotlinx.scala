package kettle.consumer.acceptance

object NoKotlinx {
  def run: String = {
    Class.forName("kotlin.coroutines.Continuation")
    Class.forName("kotlinx.coroutines.CoroutineScope")
    "unreachable"
  }
}
