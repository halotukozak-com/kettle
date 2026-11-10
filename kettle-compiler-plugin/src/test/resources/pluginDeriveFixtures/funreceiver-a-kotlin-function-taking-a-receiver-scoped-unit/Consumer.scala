package kettle.consumer.receiverfn

import kettle.sample.{Builder, build}

object BuildConsumer {
  def run: String = build((b: Builder) => b.append("hi"))
}
