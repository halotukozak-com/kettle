package kettle.consumer.varargs

import kettle.sample.*

object Members:
  def run: String =
    val sink: Sink = new ListSink
    val m = classOf[Sink].getMethod("put", classOf[Array[String]])
    List(
      sink.put(Array("a", "b")),
      sink.put(Array[String]()),
      sink.drain(),
      m.getName + "/" + m.getParameterTypes.head.getSimpleName
    ).mkString("\n")
