package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object TagConsumerProbe:
  def run: String =
    val tc: TagConsumer[String] = createHTML(true, false)
    tc.onTagContent("Hello")
    val html: String = tc.finalize()
    html.contains("Hello").toString
