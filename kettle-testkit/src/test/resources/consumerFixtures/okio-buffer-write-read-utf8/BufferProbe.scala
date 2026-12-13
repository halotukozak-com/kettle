package kettle.consumer.okio

object BufferProbe:
  def run: String =
    val buffer = new okio.Buffer()
    buffer.writeUtf8("hello okio")
    val size = buffer.size()
    val text = buffer.readUtf8()
    s"size=$size text=$text left=${buffer.size()}"
