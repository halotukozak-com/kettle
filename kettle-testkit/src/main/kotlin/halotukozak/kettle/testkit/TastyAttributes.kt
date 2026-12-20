package halotukozak.kettle.testkit

/** Reads the boolean attributes of the "Attributes" section of a `.tasty` file. */
internal object TastyAttributes {
    private const val SCALA2_STANDARD_LIBRARY = 1
    private const val MAX_BOOLEAN_ATTRIBUTE = 32
    private const val MIN_STRING_ATTRIBUTE = 129
    private const val MAX_STRING_ATTRIBUTE = 160

    /** True when [tasty] carries `SCALA2STANDARDLIBRARYattr`, which makes dotc erase its classes as Scala 2 does. */
    fun marksScala2Erasure(tasty: ByteArray): Boolean {
        val reader = Reader(tasty)
        reader.skip(MAGIC_SIZE)
        repeat(VERSION_FIELDS) { reader.nat() }
        reader.skip(reader.nat())
        reader.skip(UUID_SIZE)
        val sectionNames = Reader(reader.take(reader.nat())).names()
        while (!reader.atEnd) {
            val name = sectionNames[reader.nat()]
            val body = reader.take(reader.nat())
            if (name == "Attributes") return containsScala2Attribute(body)
        }
        return false
    }

    private fun containsScala2Attribute(body: ByteArray): Boolean {
        val reader = Reader(body)
        while (!reader.atEnd) {
            val tag = reader.byte()
            if (tag == SCALA2_STANDARD_LIBRARY) return true
            if (tag in MIN_STRING_ATTRIBUTE..MAX_STRING_ATTRIBUTE) reader.nat()
            check(tag <= MAX_BOOLEAN_ATTRIBUTE || tag in MIN_STRING_ATTRIBUTE..MAX_STRING_ATTRIBUTE) {
                "unknown TASTy attribute tag $tag"
            }
        }
        return false
    }

    private const val MAGIC_SIZE = 4
    private const val VERSION_FIELDS = 3
    private const val UUID_SIZE = 16
    private const val UTF8_TAG = 1

    private class Reader(private val bytes: ByteArray) {
        private var position = 0

        val atEnd: Boolean get() = position >= bytes.size

        fun byte(): Int = bytes[position++].toInt() and 0xFF

        fun skip(count: Int) {
            position += count
        }

        fun take(count: Int): ByteArray = bytes.copyOfRange(position, position + count).also { position += count }

        fun names(): List<String> {
            val names = mutableListOf<String>()
            while (!atEnd) {
                val tag = byte()
                val bytes = take(nat())
                names += if (tag == UTF8_TAG) String(bytes, Charsets.UTF_8) else ""
            }
            return names
        }

        @IgnorableReturnValue
        fun nat(): Int {
            var result = 0
            while (true) {
                val b = byte()
                result = (result shl 7) or (b and 0x7F)
                if (b and 0x80 != 0) return result
            }
        }
    }
}
