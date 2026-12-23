package kettle.consumer.anonprop

import kettle.sample.*

object HolderConsumer:
  def run(): Unit =
    println(Holder().describe())
    println(Holder.sharedLabel())
