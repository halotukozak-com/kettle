package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object DefaultsProbe:
  def run: String =
    val defaults: String = createHTML().finalize()
    val explicit: String = createHTML(true, false).finalize()
    (defaults == explicit).toString
