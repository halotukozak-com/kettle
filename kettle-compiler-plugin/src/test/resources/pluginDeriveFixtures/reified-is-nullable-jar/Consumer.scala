package kettle.consumer.isnullable

import kettle.sample.{isNullable, isNotNullable, describe, kotlinDirect, nullablePredicate}

object Consumer {
  def run: String = {
    val fromScala = List(
      String.valueOf(isNullable[String](null)),
      String.valueOf(isNullable[String]("s")),
      String.valueOf(isNullable[String](Integer.valueOf(7))),
      String.valueOf(isNullable[Int](null)),
      String.valueOf(isNullable[Int](Integer.valueOf(7))),
      String.valueOf(isNullable[Int]("7")),
      String.valueOf(isNullable[String | Null](null)),
      String.valueOf(isNullable[String | Null]("s")),
      String.valueOf(isNullable[String | Null](Integer.valueOf(7))),
      String.valueOf(isNotNullable[String](null)),
      String.valueOf(isNotNullable[String]("s")),
      String.valueOf(isNotNullable[String](Integer.valueOf(7))),
      String.valueOf(describe[String](null)),
      String.valueOf(describe[String]("s")),
      String.valueOf(describe[String](Integer.valueOf(7))),
      String.valueOf(nullablePredicate[String]().test(null)),
      String.valueOf(nullablePredicate[String]().test("s")),
      String.valueOf(nullablePredicate[String]().test(Integer.valueOf(7)))
    ).mkString(",")
    fromScala + "|" + kotlinDirect()
  }
}
