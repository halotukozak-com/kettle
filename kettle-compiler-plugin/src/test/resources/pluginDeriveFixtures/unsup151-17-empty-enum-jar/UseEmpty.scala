package kettle.consumer

import kettle.sample.Empty

object UseEmpty {
  def count(e: Empty): Int = e.ordinal

  def run: String = Empty.values.length.toString + "|" + Empty.values.map(count).sum.toString
}
