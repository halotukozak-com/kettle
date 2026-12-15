package kettle.consumer.varargs

import kettle.sample.*

object NonLast:
  def run: String =
    val hostDescriptor = Class.forName("kettle.sample.VarargsKt")
      .getMethod("joinThen", classOf[Array[String]], java.lang.Boolean.TYPE)
      .toString
    List(
      hostDescriptor,
      joinThen("a", "b")(true),
      "x".extJoin("a", "b")(false),
      withDefault("a", "b"),
      withDefault("a")(false),
      new Box("t").memJoin(Array("a", "b"), true)
    ).mkString("\n")
