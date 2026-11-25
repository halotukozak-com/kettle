package kettle.consumer.safecastnestedtypeargument

import kettle.sample.{Box, boxOfList, kotlinDirect, listOfArrays, listOrThrow, nestedMap, nullableElements}

object Consumer {
  private def sizeOf(value: java.util.List[?] | java.util.Map[?, ?] | Null): String =
    value match {
      case null                     => "null"
      case list: java.util.List[?]  => list.size.toString
      case map: java.util.Map[?, ?] => map.size.toString
    }

  private def tag(box: Box[?] | Null): String =
    if (box == null) "null" else "box"

  def run: String = {
    val fromScala = List(
      sizeOf(nullableElements[String](java.util.Arrays.asList("a", null))),
      sizeOf(nullableElements[String]("a")),
      sizeOf(nestedMap[String](java.util.Map.of("k", java.util.List.of("v")))),
      sizeOf(nestedMap[String](java.util.List.of("a"))),
      sizeOf(listOfArrays[String](java.util.List.of(Array("a")))),
      sizeOf(listOfArrays[String]("a")),
      tag(boxOfList[String](new Box(java.util.List.of("a")))),
      tag(boxOfList[String]("a")),
      listOrThrow[String](java.util.List.of("a", "b")).size.toString
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
