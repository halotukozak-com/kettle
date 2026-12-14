package kettle.consumer.ctx

import kettle.sample.*

object ContextDefaultsConsumer {
  def run: String = {
    given Base = new Base(100)
    given Suffix = new Suffix("!")
    List(
      plusDefault(1, 2),
      join("a", "B", "C"),
      "s".tagged(1, 2),
      new Host().member(3),
      Registry.lookup("k", "v"),
    ).mkString("|")
  }
}
