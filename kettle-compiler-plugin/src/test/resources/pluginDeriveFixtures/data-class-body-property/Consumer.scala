package kettle.consumer.databodyproperty

import kettle.sample.{Cache, Counter, Memo, Node, Slot, StringCell}

object Consumer {
  def run: String = {
    val memo = Memo("ab")
    memo.result = "r"
    memo.hits = memo.hits + 2
    val slot: Slot[String] = memo
    slot.result = slot.result + "!"
    val counter = Counter(1)
    counter.n = 5
    counter.total = 7L
    val leaf = Node.Leaf(4)
    leaf.seen = 3
    val cell: Cache.Cell = new StringCell()
    cell.held = "x"
    List(memo.result, memo.label, memo.hits, slot.result, counter.n, counter.total, leaf.seen, leaf.doubled, cell.held).mkString("|")
  }
}
