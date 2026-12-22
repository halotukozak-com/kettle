package kettle.consumer.reifiedcompanionapply

import kettle.sample.Key

object Consumer {
  def run: String =
    val plain = new Key[String]("plain")
    val viaApply = Key[String]("applied", kettle.sample.Info.none)
    s"${plain.name}:${viaApply.name}"
}
