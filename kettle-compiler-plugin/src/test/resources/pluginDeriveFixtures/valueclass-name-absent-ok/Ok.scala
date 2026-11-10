package kettle.consumer.vc17erased

object Ok:
  val f: Double => Double = kettle.sample.stretch
  def run: Double = f(2.0)
