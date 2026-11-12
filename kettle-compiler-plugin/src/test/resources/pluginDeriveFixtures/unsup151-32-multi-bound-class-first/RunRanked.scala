package kettle.consumer

object RunRanked {
  def run: String = {
    val r = new kettle.sample.Ranked[kettle.sample.Item](new kettle.sample.Item(5))
    s"${r.wins(new kettle.sample.Item(3))}|${r.wins(new kettle.sample.Item(9))}|${r.rankOf()}"
  }
}
