package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object CurriedGenericConsumerProbe:
  def run: String =
    val curried: String = createHTML(true, false).div("note") { (d: DIV) =>
      d.text("a")
    }
    val omitted: String = createHTML(true, false).div { (d: DIV) =>
      d.text("b")
    }
    val named: String = createHTML(true, false).div(classes = "named") { (d: DIV) =>
      d.text("c")
    }
    val body: String = createHTML(true, false).body("page") { (b: BODY) =>
      b.text("d")
    }
    curried.contains("<div class=\"note\">a</div>").toString + "|" + omitted.contains("<div>b</div>").toString + "|" +
      named.contains("<div class=\"named\">c</div>").toString + "|" + body.contains("<body class=\"page\">d</body>").toString
