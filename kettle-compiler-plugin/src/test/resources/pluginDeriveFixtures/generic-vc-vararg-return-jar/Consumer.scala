package kettle.consumer.vcvarargreturn

import kettle.sample.{Nel, nelOf}
import scala.jdk.CollectionConverters.*

object Consumer {
  private def show[A](n: Nel[A]): String = n.all.asScala.mkString(",")

  def run: String = {
    val rest = Seq("x", "y", "z")
    List(
      show(nelOf("a")),
      show(nelOf("a", "b")),
      show(nelOf("a", "b", "c")),
      show(nelOf("a", rest*))
    ).mkString("|")
  }
}
