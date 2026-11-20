package kettle.consumer.vcmembercross

import kettle.sample.{Nel, Nes, nelOf}
import scala.jdk.CollectionConverters.*

object Consumer {
  private def showNel[A](n: Nel[A]): String = n.all.asScala.mkString(",")
  private def showNes[A](n: Nes[A]): String = n.all.asScala.mkString(",")

  def run: String = {
    val s = nelOf("a", java.util.List.of("b", "a")).toNes()
    List(
      showNel(s.distinct()),
      showNes(s.flatMap((x: String) => nelOf(x, java.util.List.of(x + x)).toNes())),
      showNes(s.plus(nelOf("z", java.util.List.of[String]()).toNes()))
    ).mkString("|")
  }
}
