package kettle.consumer.kotlinxhtml
import kotlinx.html.*
import kotlinx.html.stream.createHTML
object NestedChainProbe:
  def run: String =
    val html: String = createHTML(true, false).body(
      null,
      (b: BODY) => {
        b.div(
          null,
          (d: DIV) => {
            d.p(
              null,
              (p: P) => {
                p.text("Hello")
              },
            )
          },
        )
      },
    )
    html.contains("<body>").toString + "|" + html.contains("<div>").toString + "|" +
      html.contains("<p>Hello</p>").toString
