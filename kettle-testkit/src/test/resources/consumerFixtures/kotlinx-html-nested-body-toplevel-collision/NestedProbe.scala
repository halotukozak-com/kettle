package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object NestedProbe:
  def run: String =
    val html: String = createHTML(true, false).html { (h: HTML) =>
      h.body(null) { (b: BODY) =>
        b.p(null) { (p: P) =>
          p.text("Hello")
        }
      }
    }
    html.contains("<p>Hello</p>").toString + "|" + html.contains("<body>").toString + "|" +
      html.contains("<html>").toString
