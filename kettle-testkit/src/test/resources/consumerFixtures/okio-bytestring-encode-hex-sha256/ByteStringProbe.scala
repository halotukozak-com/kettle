package kettle.consumer.okio

import okio.ByteString

object ByteStringProbe:
  def run: String =
    val bytes = ByteString.encodeUtf8("abc")
    s"hex=${bytes.hex()} size=${bytes.size()} sha256=${bytes.sha256().hex().take(8)}"
