package kettle.consumer.nullablereference

import kettle.sample.{Holder, nelOfIntsOrNull, toNelOrNull, toUniqOrNull, wrapOrNull, wrapUniqOrNull}

object Consumer {
  def run: String =
    List(
      toNelOrNull(List("a", "b")).size(),
      toNelOrNull(List.empty[String]) == null,
      wrapOrNull(List(1, 2, 3)).all.head,
      wrapOrNull(List.empty[Int]) == null,
      toUniqOrNull(List("x", "x", "y")).all.size,
      toUniqOrNull(List.empty[String]) == null,
      wrapUniqOrNull(Set(7)).all.head,
      wrapUniqOrNull(Set.empty[Int]) == null,
      nelOfIntsOrNull(3).size(),
      nelOfIntsOrNull(0) == null,
      new Holder().wrapOrNull(List("h")).all.head,
      new Holder().wrapOrNull(List.empty[String]) == null
    ).mkString("|")
}
