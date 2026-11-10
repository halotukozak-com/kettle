package kettle.consumer

object SafeRun {
  def run: String = {
    val p = kettle.sample.PickFactory.make()
    s"${p.total()},${p.label()}"
  }
}
