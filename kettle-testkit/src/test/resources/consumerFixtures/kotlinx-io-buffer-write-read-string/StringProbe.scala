package kettle.consumer.kotlinxio

import kotlinx.io.*

object StringProbe:
  def run: String =
    val buffer = new Buffer()
    buffer.writeString("hello io", 0, 8)
    val text = buffer.readString()
    s"text=$text left=${buffer.size}"
