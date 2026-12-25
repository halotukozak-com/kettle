package kettle.consumer.receivers

import kettle.sample.receivers.{countOf, expectedMixed, fromArray, fromList}

object Consumer {
  def run: String = {
    val items = java.util.List.of[Object]("a", Integer.valueOf(1), "b", Integer.valueOf(2))
    val ours =
      s"${fromList[String](items)}/${fromArray[Integer](items.toArray)}/${countOf[Integer](items)}/${countOf[Integer](items, 5)}"
    s"$ours|${expectedMixed()}"
  }
}
