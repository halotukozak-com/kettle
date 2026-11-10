package kettle.consumer

object Run3 {
  def run: Int = kettle.sample.MaxOf.maxOf[java.lang.Integer](3, 7)
}
