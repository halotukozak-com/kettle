package kettle.consumer.cbor

import kotlinx.serialization.builtins.BuiltinSerializersKt
import kotlinx.serialization.cbor.Cbor

object CborProbe:
  def run: String =
    val ser = BuiltinSerializersKt.ListSerializer(BuiltinSerializersKt.serializer(kotlin.jvm.internal.IntCompanionObject.INSTANCE))
    val value = java.util.List.of(Integer.valueOf(1), Integer.valueOf(2), Integer.valueOf(3))
    val bytes = Cbor.Default.encodeToByteArray(ser, value)
    s"${Cbor.Default.decodeFromByteArray(ser, bytes)}|${bytes.length}"
