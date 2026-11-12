package kettle.consumer.varargs

object PrimitiveControl:
  def run: String = kettle.sample.joinNamed(Array("a", "b"), true)
