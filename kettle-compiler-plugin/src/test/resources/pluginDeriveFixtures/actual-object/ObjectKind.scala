package kettle.consumer.kmpkinds
import kettle.kmpkinds.Registry

object ObjectKind:
  def run: String = Registry.lookup("k")
