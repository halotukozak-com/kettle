package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object CurriedDivProbe:
  def run: String =
    val html: String = createHTML(true, false).html { (h: HTML) =>
      h.body(null) { (b: BODY) =>
        b.div("wrapper") { (d: DIV) =>
          d.text("a")
        }
        b.div(classes = "named") { (d: DIV) =>
          d.text("b")
        }
      }
    }
    html.contains("<div class=\"wrapper\">a</div>").toString + "|" + html.contains("<div class=\"named\">b</div>").toString
