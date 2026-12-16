package kettle.consumer.abstractclassctx

import kettle.sample.{Box, KotlinSink, Sink, drive}

final class ScalaSink extends Sink {
  def put(using b: Box[String])(n: Int): String = "scala:" + b.v + n
}

object Consumer {
  def run: String = {
    val box = Box("a")
    given Box[String] = box
    val kotlinSink = new KotlinSink()
    val scalaSink = new ScalaSink()
    List(kotlinSink.put(2), drive(kotlinSink, box), scalaSink.put(3), drive(scalaSink, box)).mkString("|")
  }
}
