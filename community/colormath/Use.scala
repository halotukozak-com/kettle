// A Scala consumer of the derived jar. It is compiled with -Werror and run, so a TASTy file Scala cannot read, or a
// forwarder that does not link, fails the library. A color is built from channel values, rendered as hex, and converted
// to another color model and back.
import com.github.ajalt.colormath.RenderCondition
import com.github.ajalt.colormath.model.*

@main def use(): Unit =
  val red = RGB.from255(255, 0, 0, 255)
  assert(red.toHex(true, RenderCondition.AUTO) == "#ff0000")

  val hsl = red.toHSL()
  assert(hsl.getH() == 0f)
  assert(hsl.toSRGB().toHex(true, RenderCondition.AUTO) == "#ff0000")
  println("colormath: ok")
