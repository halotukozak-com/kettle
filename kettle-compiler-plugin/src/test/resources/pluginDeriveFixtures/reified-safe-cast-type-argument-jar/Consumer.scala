package kettle.consumer.safecasttypeargument

import kettle.sample.{Box, boxOrNull, kotlinDirect, listOrNull}

object Consumer {
  private def sizeOf(list: java.util.List[String] | Null): String =
    if (list == null) "null" else list.size.toString

  private def tag(box: Box[String] | Null): String =
    if (box == null) "null" else "box"

  def run: String = {
    val fromScala = List(
      sizeOf(listOrNull[String](java.util.List.of("a"))),
      sizeOf(listOrNull[String](java.util.List.of(Integer.valueOf(1)))),
      sizeOf(listOrNull[String]("a")),
      tag(boxOrNull[String](new Box("a"))),
      tag(boxOrNull[String](new Box(Integer.valueOf(1)))),
      tag(boxOrNull[String]("a"))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
