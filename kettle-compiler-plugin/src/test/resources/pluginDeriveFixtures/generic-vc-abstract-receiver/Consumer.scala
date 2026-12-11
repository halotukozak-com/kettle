package kettle.consumer.gvcabsreceiver

import kettle.sample.{Box, KotlinSink, Sink, drive}

final class ScalaSink extends Sink {
  extension (b: Box[String]) def put(n: Int): String = "scala:" + b.v + n
}

object Consumer {
  def run: String = {
    val kotlinSink = new KotlinSink()
    val scalaSink = new ScalaSink()
    List(
      kotlinSink.put(Box("a"))(2),
      drive(kotlinSink),
      scalaSink.put(Box("b"))(3),
      drive(scalaSink)
    ).mkString("|")
  }
}
