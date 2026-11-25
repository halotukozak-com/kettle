package kettle.consumer.scope

import kettle.sample.*

object ScopeConsumer {
  def run: String = {
    val iface = s"${greetViaInterface(Loud)}:${loudAsGreeter().greet()}"
    val obj = greetWith(Loud)
    val nested = readInner(Outer.Inner)
    val deep = readDeep(Top.Deep)
    val data = markerName(Marker)
    val over = SourceImpl().pick(Loud)
    s"$iface|$obj|$nested|$deep|$data|$over"
  }
}
