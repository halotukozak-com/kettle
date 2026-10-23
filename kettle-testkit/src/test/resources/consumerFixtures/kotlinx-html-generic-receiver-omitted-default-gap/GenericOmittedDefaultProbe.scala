package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object GenericOmittedDefaultProbe:
  def run: String =
    val withoutClass: String = createHTML(true, false).div { (d: DIV) =>
      d.text("other")
    }
    withoutClass.contains("class=").toString
