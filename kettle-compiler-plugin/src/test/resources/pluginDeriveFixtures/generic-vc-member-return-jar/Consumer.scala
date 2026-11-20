package kettle.consumer.vcmemberreturn

import kettle.sample.{Nel, nelOf}
import scala.jdk.CollectionConverters.*

object Consumer {
  private def show[A](n: Nel[A]): String = n.all.asScala.mkString(",")

  def run: String = {
    val n = nelOf("a", java.util.List.of("b", "a", "c"))
    List(
      show(n.distinct()),
      show(n.map((s: String) => s.toUpperCase)),
      show(n.distinctBy((s: String) => s.length)),
      show(n.mapIndexed((i: Int, s: String) => s + i)),
      show(n.flatMap((s: String) => nelOf(s, java.util.List.of(s + s))))
    ).mkString("|")
  }
}
