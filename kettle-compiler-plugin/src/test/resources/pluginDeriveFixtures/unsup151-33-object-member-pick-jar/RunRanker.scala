package kettle.consumer

object RunRanker {
  def run: String = kettle.sample.Ranker.pickSmaller("apple", "pear") + "|" + kettle.sample.Ranker.pickSmaller("zebra", "mango")
}
