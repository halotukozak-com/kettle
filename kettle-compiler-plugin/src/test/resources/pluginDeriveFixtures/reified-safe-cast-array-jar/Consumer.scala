package kettle.consumer.safecastarray

import kettle.sample.{arrayClassName, arrayOrNull, arrayOrThrow, arrayOutOrNull, kotlinDirect}

object Consumer {
  private def sizeOf(array: Array[? <: AnyRef] | Null): String =
    if (array == null) "null" else array.length.toString

  def run: String = {
    val fromScala = List(
      sizeOf(arrayOrNull[String](Array("a", "b"))),
      sizeOf(arrayOrNull[AnyRef](Array[AnyRef](Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3)))),
      sizeOf(arrayOrNull[String]("a")),
      sizeOf(arrayOrNull[String](java.util.List.of("a"))),
      sizeOf(arrayOutOrNull[String](Array("a"))),
      sizeOf(arrayOutOrNull[String]("a")),
      arrayOrThrow[String](Array("a", "b")).length.toString,
      arrayClassName[String]()
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
