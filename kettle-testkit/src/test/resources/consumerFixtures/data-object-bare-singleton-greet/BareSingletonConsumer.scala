package kettle.consumer.dataobj

object BareSingletonConsumer {
  def run(): String = kettle.dataobj.BareSingleton.greet()
}
