package kettle.consumer.collectors

import arrow.collectors.*

object CollectorsConsumer {
  def run(): String = {
    val set: NonSuspendCollectorI[? <: AnyRef, Int, java.util.Set[Int]] = Collectors.concurrentSet()
    val map: NonSuspendCollectorI[? <: AnyRef, kotlin.Pair[String, Int], java.util.concurrent.ConcurrentMap[String, Int]] =
      Collectors.concurrentMap()
    val entries: NonSuspendCollectorI[? <: AnyRef, java.util.Map.Entry[String, Int], java.util.concurrent.ConcurrentMap[String, Int]] =
      Collectors.concurrentMapFromEntries()
    val jvm: Any = Collectors.jvm(java.util.stream.Collectors.toList[String]())
    List(set, map, entries, jvm).map(_.getClass.getName.startsWith("arrow.collectors.")).mkString("|")
  }
}
