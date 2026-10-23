package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object HtmlStringOverloadProbe:
  def run: String =
    createHTML(false, false).html("wrapper", "en")
