package kettle.consumer.memberctx

import kettle.sample.*

object Consumer:
  def run: String =
    given Ctx = new Ctx(100)
    val sink = new java.util.ArrayList[Any]()
    val src = new java.util.ArrayList[Number]()
    src.add(Integer.valueOf(4))
    val r = new Host().pick(Id(7), 5, Array[Int](1, 2), sink, src)
    s"${r.nn.raw}|$sink"
