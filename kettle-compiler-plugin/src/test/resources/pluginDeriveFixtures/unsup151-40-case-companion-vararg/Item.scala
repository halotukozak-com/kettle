package kettle.consumer.varargs

import kettle.sample.*

object Members:
  def run: String =
    List(
      Item.of(1, 2, 3).get(2).id.toString + "/" + Item.of(1, 2, 3).size(),
      Item.of().size().toString,
      Item.tag("a", "b"),
      Item.tag(),
      Item.single(7).id.toString
    ).mkString("\n")
