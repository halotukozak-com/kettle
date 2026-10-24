package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
import java.util.Collections
object DirectHtmlReceiverProbe:
  def run: String =
    val tc: TagConsumer[String] = createHTML(true, false)
    val html = new HTML(Collections.emptyMap[String, String](), tc, "")
    html.body(null, (b: BODY) => { b.text("Hi") })
    val rendered: String = tc.finalize()
    rendered.contains("<body>Hi</body>").toString
