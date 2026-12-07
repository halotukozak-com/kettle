package kettle.consumer

object RunRanker {
  def run: String = {
    val plain = new kettle.sample.Ranker
    val reverse: kettle.sample.Ranker = new kettle.sample.ReverseRanker
    plain.pickSmaller("apple", "pear") + "|" + reverse.pickSmaller("apple", "pear")
  }
}
