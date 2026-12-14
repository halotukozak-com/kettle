package kettle.consumer.objvararg

import kettle.sample.*

object ObjectVarargConsumer {
  def run: String = List(
    Variadic.pick("a", 1, 2),
    Variadic.pick("b", true, false, true),
    Variadic.cut("c", 2),
    Variadic.cut(3, 4),
    Variadic.cut(true),
    join("d", true),
    join(5),
    join(true, true),
  ).mkString("|")
}
