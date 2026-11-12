package kettle.consumer

object RunPaired {
  def run: String = {
    val p = new kettle.sample.Paired[String, String]("a", "b")
    s"${p.cmp()}|${p.first}|${p.second}"
  }
}
