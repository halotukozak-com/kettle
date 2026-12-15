package kettle.consumer

object RunRanked {
  def run: String = {
    val r = new kettle.sample.Ranked[kettle.sample.Item](new kettle.sample.Item(5))
    s"${r.beats(new kettle.sample.Item(3))}|${r.beats(new kettle.sample.Item(9))}|${r.held().age}"
  }
}
