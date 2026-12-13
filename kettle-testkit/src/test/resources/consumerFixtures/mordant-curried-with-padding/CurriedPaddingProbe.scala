package kettle.consumer.mordant
import com.github.ajalt.mordant.widgets.*
object CurriedPaddingProbe:
  def run: String =
    val padded = new Text("hi").withPadding(true) { (_: Padding.Builder) => () }
    (padded != null).toString
