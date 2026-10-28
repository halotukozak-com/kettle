package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object DivProbe:
  def run: String =
    val withClass: String = createHTML(true, false).div("wrapper", (d: DIV) => { d.text("text") })
    val withoutClass: String = createHTML(true, false).div(
      "outer",
      (d: DIV) => {
        d.div(null, (inner: DIV) => { inner.text("other") })
      },
    )
    withClass.contains("class=\"wrapper\"").toString + "|" + withoutClass.contains("<div>other</div>").toString
