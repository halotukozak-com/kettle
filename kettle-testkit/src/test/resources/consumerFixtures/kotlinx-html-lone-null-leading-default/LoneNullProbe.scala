package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object LoneNullProbe:
  def run: String =
    createHTML(true, false).div(null)
