package kettle.consumer.collectors

import arrow.collectors.*

object CollectorsConsumer {
  def run(): String = {
    val set: Any = Collectors.concurrentSet[Int]()
    val map: Any = Collectors.concurrentMap[String, Int]()
    val entries: Any = Collectors.concurrentMapFromEntries[String, Int]()
    val jvm: Any = Collectors.jvm(java.util.stream.Collectors.toList[String]())
    List(set, map, entries, jvm).map(_.getClass.getName.startsWith("arrow.collectors.")).mkString("|")
  }
}
