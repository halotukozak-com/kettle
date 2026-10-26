package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object NestedBareProbe:
  def run: String =
    val html: String = createHTML(true, false).html { (h: HTML) =>
      h.body { (b: BODY) =>
        b.p { (p: P) =>
          p.text("Hello")
        }
      }
    }
    val namedNull: String = createHTML(true, false).div(classes = null)
    html.contains("<p>Hello</p>").toString + "|" + html.contains("<body>").toString + "|" +
      html.contains("<html>").toString + "|" + (namedNull == "<div></div>").toString
