package kettle.consumer.functiontype

import kettle.sample.mapAll
import scala.jdk.CollectionConverters.*

object MapAllConsumer {
  def run: String = {
    val doubled = mapAll(java.util.List.of(1, 2, 3), (x: Int) => x * 2)
    doubled.asScala.mkString(",")
  }
}
