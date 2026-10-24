package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object GenericOmittedTrailingBlockProbe:
  def run: String =
    val withClass: String = createHTML(true, false).div("note")
    val bare: String = createHTML(true, false).p()
    withClass.contains("class=\"note\"").toString + "|" + bare.contains("<p></p>").toString
