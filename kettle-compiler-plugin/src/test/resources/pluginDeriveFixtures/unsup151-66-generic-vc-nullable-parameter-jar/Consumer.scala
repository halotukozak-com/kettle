package kettle.consumer.g66nullparam

import kettle.sample.{Box, Holder, show, showInt}

object Consumer {
  def run: String =
    List(
      show(Box("a")),
      show(null),
      showInt(Box(4), 3),
      showInt(null, 3),
      new Holder().take(Box("m")),
      new Holder().take(null)
    ).mkString("|")
}
