package kettle.consumer.boxedoverride

import kettle.sample.*

object Consumer:
  def run: String =
    val columnType = new RankColumnType[Integer]
    val exact = new ExactRankColumnType[Integer]
    s"${columnType.valueToDB(Integer.valueOf(1234))}|${columnType.notNullValueToDB(Integer.valueOf(56))}|${exact.notNullValueToDB(Integer.valueOf(56))}"
