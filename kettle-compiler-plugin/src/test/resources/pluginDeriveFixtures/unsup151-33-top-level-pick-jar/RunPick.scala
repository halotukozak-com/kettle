package kettle.consumer

object RunPick {
  def run: String = kettle.sample.pickBigger("apple", "pear") + "|" + kettle.sample.pickBigger("zebra", "mango")
}
