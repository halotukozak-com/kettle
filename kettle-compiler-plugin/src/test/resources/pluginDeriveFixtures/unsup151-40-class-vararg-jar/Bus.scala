package kettle.consumer.varargs

import kettle.sample.*

object Members:
  def run: String =
    val bus = new Bus("b")
    val m = classOf[Bus].getMethod("post", classOf[Array[String]])
    List(
      bus.post(Array("a", "b")),
      bus.post(Array[String]()),
      bus.postAt(Array("x"), 3),
      bus.postAll(java.util.List.of("p", "q")),
      bus.count(Array(1, 2, 3)),
      m.getName + "/" + m.getParameterTypes.head.getSimpleName
    ).mkString("\n")
