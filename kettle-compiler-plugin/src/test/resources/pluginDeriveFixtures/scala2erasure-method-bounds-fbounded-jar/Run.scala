package kettle.consumer

import kettle.sample.*

object Run {
  def run: String =
    val sorter: Sorter = new AscendingSorter()
    sorter.sorted(java.util.List.of("b", "a")).toString
}
