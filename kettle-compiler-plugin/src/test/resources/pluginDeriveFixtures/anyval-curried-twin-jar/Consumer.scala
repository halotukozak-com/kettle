package kettle.consumer.curriedvc

import kettle.sample.{Id, Tools, label, maybe, plusBlock, wrap}

object Consumer {
  def run: String = List(
    wrap(Id(7), 5) { i => i }.value,
    wrap(Id(7)) { i => i }.value,
    wrap(Id(1), 2, (i: Int) => i * 3).value,
    label("ab") { s => Id(s.length) }.value,
    maybe(Id(3), "t") { s => s + "!" },
    maybe(null, "n") { s => s + "?" },
    Id(4).plusBlock(1) { i => i * 2 }.value,
    Tools.twice(Id(2), "z") { i => Id(i.value + 1) }.value
  ).mkString("|")
}
