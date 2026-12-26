package kettle.consumer.ubytearrayparam

import kettle.sample.{ByteArrayDeserializable, Num, NumDeserializer, Sign, TagReader, NumTagReader, sampleBytes, sampleTag}

object Consumer {
  def run: String = {
    val deserializer: ByteArrayDeserializable[Num] = NumDeserializer
    val reader: TagReader[Num] = NumTagReader
    deserializer.fromUByteArray(sampleBytes(), Sign.POSITIVE).describe() + "|" + reader.read(sampleTag()).describe()
  }
}
