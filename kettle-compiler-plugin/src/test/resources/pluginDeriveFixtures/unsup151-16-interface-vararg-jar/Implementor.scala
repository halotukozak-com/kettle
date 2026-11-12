package kettle.consumer.varargs

import kettle.sample.*

object Implementor:
  def run: String =
    val listener = new Listener:
      def listen(tags: Array[String]): String = "listen:" + tags.mkString(",")
      def lead(tags: Array[String], level: Int): String = "lead:" + tags.mkString(",") + level
    List(
      fire(listener),
      listener.listen(Array("x")),
      listener.lead(Array("y", "z"), 3)
    ).mkString("|")
