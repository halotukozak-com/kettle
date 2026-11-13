package halotukozak.kettle.consumer.support

/** Class-file bytes that contain the ASCII sequence `kotlin/Metadata`, as a real kotlinc-compiled
 *  class's constant pool would. */
internal fun metadataCarryingClassBytes(): ByteArray =
    byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte()) +
        "fake constant pool ... Lkotlin/Metadata; ... rest".toByteArray(Charsets.UTF_8)
