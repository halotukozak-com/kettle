package kettle.consumer.arrays

import kettle.sample.Holder

object Consumer {
  def run: String = {
    val strings = new Holder(Array("a", "b"))
    val boxed = new Holder(Array(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3)))
    s"${strings.count()},${boxed.count()},${strings.items.length}"
  }
}
