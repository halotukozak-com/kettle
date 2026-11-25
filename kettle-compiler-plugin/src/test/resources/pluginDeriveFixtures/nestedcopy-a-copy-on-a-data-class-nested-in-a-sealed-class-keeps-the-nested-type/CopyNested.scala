package kettle.consumer.nestedcopy
import kettle.sample.Reply

object CopyNested {
  def run: String = {
    val ok = Reply.Ok(200, "fine")
    val moved = ok.copy(404, "missing")
    val failed = Reply.Failed("boom").copy("bang")
    moved.code.toString + ":" + moved.text + ":" + failed.reason
  }
}
