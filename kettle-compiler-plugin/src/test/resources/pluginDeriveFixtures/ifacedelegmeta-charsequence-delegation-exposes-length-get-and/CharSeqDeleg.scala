package kettle.consumer.deleg

import kettle.deleg.*

object CharSeqDeleg {
  def run: String = { val t = new Text("hello"); "" + t.length + "|" + t.get(1) + "|" + t.subSequence(1, 3) }
}
