package kettle.consumer

import kettle.sample.sortedK

object ExtRun {
  def run: String = java.util.List.of[java.lang.Integer](3, 1, 2).sortedK().toString
}
