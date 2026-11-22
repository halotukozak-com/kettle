package kettle.consumer.control

import kettle.sample.*

object ControlConsumer {
  def run: String =
    s"${describePlain(Plain(7))}:${colorName(Color.GREEN)}:${labelOf()}:${Registry.label}:${greetViaInterface(Loud)}:${loudAsGreeter().greet()}"
}
