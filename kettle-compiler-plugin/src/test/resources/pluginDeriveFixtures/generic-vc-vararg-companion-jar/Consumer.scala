package kettle.consumer.vcvarargcompanion

import kettle.sample.Nel
import scala.jdk.CollectionConverters.*

object Consumer {
  private def show[A](n: Nel[A]): String = n.all.asScala.mkString(",")

  def run: String = {
    val rest = Seq("x", "y", "z")
    List(
      show(Nel.of("a")),
      show(Nel.of("a", "b")),
      show(Nel.of("a", "b", "c")),
      show(Nel.of("a", rest*)),
      show(Nel.of(java.util.List.of("p", "q")))
    ).mkString("|")
  }
}
