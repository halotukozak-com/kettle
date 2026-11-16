package kettle.consumer.g66nullable

import kettle.sample.{Box, Holder, label, maybe, maybeInt, topMaybe, topNone}

object Consumer {
  def run: String = {
    val h = new Holder()
    List(
      maybe("a").v,
      maybe("") == null,
      maybeInt(4).v + 1,
      maybeInt(-1) == null,
      label(Box("r"))(),
      label(null)(),
      topMaybe.v,
      topNone == null,
      h.prop.v,
      h.none == null,
      h.give("g").v,
      h.give("") == null
    ).mkString("|")
  }
}
