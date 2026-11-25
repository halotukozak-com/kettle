package kettle.consumer.reifiedcompanion

import kettle.sample.Envelope

object Consumer {
  def run: String = {
    val defaulted = Envelope.payload[String]("x").description
    val explicit = Envelope.payload[String]("y", 201).description
    s"$defaulted|$explicit"
  }
}
