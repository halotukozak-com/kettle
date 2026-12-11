package kettle.consumer.gvcabsctx

import kettle.sample.{Box, KotlinSink, Sink, drive}

final class ScalaSink extends Sink {
  def put(using b: Box[String])(n: Int): String = "scala:" + b.v + n
}

object Consumer {
  def run: String = {
    given Box[String] = Box("a")
    val kotlinSink = new KotlinSink()
    val scalaSink = new ScalaSink()
    List(
      kotlinSink.put(2),
      drive(kotlinSink),
      scalaSink.put(3),
      drive(scalaSink)
    ).mkString("|")
  }
}
