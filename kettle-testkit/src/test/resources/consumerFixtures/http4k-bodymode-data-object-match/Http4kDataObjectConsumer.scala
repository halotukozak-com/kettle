package kettle.consumer.http4k

import org.http4k.core.BodyMode

object Http4kDataObjectConsumer {
  private def describe(m: BodyMode): String = m match {
    case BodyMode.Memory => "memory"
    case BodyMode.Stream => "stream"
  }
  def run(): String = describe(BodyMode.Memory) + "|" + describe(BodyMode.Stream)
}
