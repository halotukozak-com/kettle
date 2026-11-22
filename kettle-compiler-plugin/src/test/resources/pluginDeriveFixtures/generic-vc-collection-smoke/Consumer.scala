package kettle.consumer.vccollectionsmoke

import kettle.sample.{Nel, Nes, nelOf, toNonEmptyListOrNull}
import scala.jdk.CollectionConverters.*

object Consumer {
  private def showNel[A](n: Nel[A]): String = n.all.asScala.mkString(",")
  private def showNes[A](n: Nes[A]): String = n.all.asScala.toList.sortBy(_.toString).mkString(",")

  def run: String = {
    val n = nelOf("a", "b", "a")
    List(
      showNel(n.distinct()),
      showNel(n.flatMap((x: String) => nelOf(x, x + x))),
      showNes(n.toNonEmptySet()),
      toNonEmptyListOrNull(java.util.List.of("p", "q"))().all.size,
      toNonEmptyListOrNull(java.util.List.of[String]())() == null
    ).mkString("|")
  }
}
