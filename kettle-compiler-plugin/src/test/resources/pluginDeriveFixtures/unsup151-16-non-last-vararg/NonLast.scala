package kettle.consumer.varargs

import kettle.sample.*

object NonLast:
  def run: String =
    val hostDescriptor = Class.forName("kettle.sample.VarargsKt")
      .getMethod("joinThen", classOf[Array[String]], java.lang.Boolean.TYPE)
      .toString
    List(
      hostDescriptor,
      joinThen(Array("a", "b"), true),
      "x".extJoin(Array("a", "b"), false),
      withDefault(Array("a", "b")),
      withDefault(Array("a"), false),
      new Box("t").memJoin(Array("a", "b"), true)
    ).mkString("\n")
