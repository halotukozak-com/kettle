package kettle.consumer.safecastdirect

import kettle.sample.{asOrNull, numberOrDefault}

object Consumer {
  def run: String =
    List(
      String.valueOf(asOrNull[String]("text")),
      String.valueOf(asOrNull[String](Integer.valueOf(7))),
      String.valueOf(asOrNull[Integer](Integer.valueOf(7))),
      String.valueOf(asOrNull[String](null)),
      String.valueOf(numberOrDefault[Integer](Integer.valueOf(7))),
      String.valueOf(numberOrDefault[Integer]("text"))
    ).mkString(",")
}
