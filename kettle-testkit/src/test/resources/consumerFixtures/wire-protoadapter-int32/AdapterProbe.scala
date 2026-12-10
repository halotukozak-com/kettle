package kettle.consumer.wire

import com.squareup.wire.ProtoAdapter

object AdapterProbe:
  def run: String =
    val bytes = ProtoAdapter.INT32.encode(300)
    s"${bytes.length}|${ProtoAdapter.INT32.decode(bytes)}"
