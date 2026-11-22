package kettle.consumer.registry

import kettle.sample.*

object RegistryConsumer {
  def run: String = {
    val control = s"${describePlain(Plain(7))}:${colorName(Color.GREEN)}:${labelOf()}"
    val ext = s"${Registry.describe("!")}:${Registry.listOf(1, 2)}"
    val param = use(Registry)
    val ret = registry().label
    val member = Holder().take(Registry)
    val memberRet = Holder().give().label
    s"$control|$ext|$param|$ret|$member|$memberRet"
  }
}
