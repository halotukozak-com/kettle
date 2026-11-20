package kettle.consumer.nullablereference

import kettle.sample.{Holder, nelOfIntsOrNull, toNelOrNull, toUniqOrNull, wrapOrNull, wrapUniqOrNull}
import scala.jdk.CollectionConverters.*

object Consumer {
  def run: String =
    List(
      toNelOrNull(List("a", "b").asJava)().size(),
      toNelOrNull(List.empty[String].asJava)() == null,
      wrapOrNull(List(1, 2, 3).asJava)().all.get(0),
      wrapOrNull(List.empty[Int].asJava)() == null,
      toUniqOrNull(List("x", "x", "y").asJava)().all.size,
      toUniqOrNull(List.empty[String].asJava)() == null,
      wrapUniqOrNull(Set(7).asJava)().all.iterator.next,
      wrapUniqOrNull(Set.empty[Int].asJava)() == null,
      nelOfIntsOrNull(3).size(),
      nelOfIntsOrNull(0) == null,
      new Holder().wrapOrNull(List("h").asJava).all.get(0),
      new Holder().wrapOrNull(List.empty[String].asJava) == null
    ).mkString("|")
}
