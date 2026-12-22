package kettle.consumer.anyvalprivate

import kettle.anyval.*

object Consumer:
  def run: String =
    val s = Secret(41L)
    val all = java.util.List.of(s, hide(7L))
    val last: Secret = all.get(1)
    List(s.peek(), peekOf(s), peekOf(last), peekOf(swap(s, hide(9L)))).mkString("|")
