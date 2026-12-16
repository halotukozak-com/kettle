package kettle.consumer.abstractclassreceiver

import kettle.sample.{Box, KotlinSink, Meters, Sink, drive}

final class ScalaSink extends Sink {
  extension (b: Box[String]) def put(n: Int): String = "scala:" + b.v + n
  extension (m: Meters) def scale(n: Int): String = "scala:" + (m.v * n)
}

object Consumer {
  def run: String = {
    val kotlinSink = new KotlinSink()
    val scalaSink = new ScalaSink()
    List(
      kotlinSink.put(Box("a"))(2),
      kotlinSink.scale(Meters(4))(5),
      drive(kotlinSink),
      scalaSink.put(Box("b"))(3),
      scalaSink.scale(Meters(6))(7),
      drive(scalaSink)
    ).mkString("|")
  }
}
