package kettle.consumer

object Run {
  def run: String = {
    val p = new kettle.sample.Picker[String]()
    p.pick("x") + p.pick(new java.io.Serializable {})
  }
}
