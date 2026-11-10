package kettle.consumer.sealedjvm17
import kettle.sample.{Toggle, Off, On}

object ToggleMatchConsumer {
  def describe(t: Toggle): String = t match {
    case Off => "off"
    case On(lvl) => "on:" + lvl
  }

  def run: String = describe(Off) + "|" + describe(On(5))
}
