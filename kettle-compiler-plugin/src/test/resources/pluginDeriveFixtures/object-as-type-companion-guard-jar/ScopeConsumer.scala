package kettle.consumer.scope

import kettle.sample.*

object ScopeConsumer {
  def run: String = {
    val iface = s"${greetViaInterface(Loud)}:${loudAsGreeter().greet()}"
    val comp = readComp(WithCompanion.Companion)
    s"$iface|$comp"
  }
}
