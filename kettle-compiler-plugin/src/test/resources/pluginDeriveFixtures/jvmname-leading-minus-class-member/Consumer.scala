package kettle.consumer.leadingminus

import kettle.sample.Source

object Consumer:
  def run: String =
    val source = new Source(java.util.List.of(4, 5, 6))
    val total = source.read(items => items.size)
    s"total:$total|at:${source(1)}"
