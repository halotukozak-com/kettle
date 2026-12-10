package kettle.consumer.wire

import com.squareup.wire.ProtoAdapter

object StringProbe:
  def run: String =
    val bytes = ProtoAdapter.STRING.encode("kettle")
    s"${bytes.length}|${ProtoAdapter.STRING.decode(bytes)}"
