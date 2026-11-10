package kettle.consumer.sealedidentity
import kettle.sample.{Toggle, Off, On}
import kettle.sample.makeOff

object IdentityConsumer {
  def describe(t: Toggle): String = t match {
    case Off => "off"
    case On(lvl) => "on:" + lvl
  }

  def run: String = describe(makeOff())
}
