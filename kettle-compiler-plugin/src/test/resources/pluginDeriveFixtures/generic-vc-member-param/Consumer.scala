package kettle.consumer.vcmemberparam

import kettle.sample.{Nel, nelOf}
import scala.jdk.CollectionConverters.*

object Consumer {
  private def show[A](n: Nel[A]): String = n.all.asScala.mkString(",")

  def run: String = {
    val a = nelOf("a", java.util.List.of("b"))
    val b = nelOf("c", java.util.List.of[String]())
    val nums = nelOf(1, java.util.List.of(2))
    List(
      show(a.plus(b)),
      show(a.plus(java.util.List.of("x", "y"))),
      show(a.plus("z")),
      show(a.zip(nums, (s: String, i: Int) => s + i)),
      show(a.coflatMap((n: Nel[String]) => n.all.size.toString))
    ).mkString("|")
  }
}
