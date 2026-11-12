package kettle.consumer.arrays

import kettle.sample.{first, same, size}

object Consumer {
  def run: String =
    s"${size(Array("a", "b"))},${size(Array(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3)))},${first(Array("x"))},${same(Array(Integer.valueOf(5)), Array("q"))}"
}
