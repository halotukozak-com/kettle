package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object HtmlBlockProbe:
  def run: String =
    createHTML().html { (h: HTML) => h.text("x") }
