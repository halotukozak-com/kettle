package kettle.consumer

object RunMultiLevel {
  def run: Int = new kettle.sample.IntLeaf(6).of()
}
