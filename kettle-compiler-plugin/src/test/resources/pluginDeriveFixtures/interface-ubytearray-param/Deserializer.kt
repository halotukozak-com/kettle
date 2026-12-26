package kettle.sample

enum class Sign { POSITIVE, NEGATIVE }

interface BigNumber<T> {
    fun describe(): String
}

class Num(private val text: String) : BigNumber<Num> {
    override fun describe(): String = text
}

interface ByteArrayDeserializable<BigType : BigNumber<BigType>> {
    fun fromUByteArray(source: UByteArray, sign: Sign): BigType
}

object NumDeserializer : ByteArrayDeserializable<Num> {
    override fun fromUByteArray(source: UByteArray, sign: Sign): Num =
        Num(sign.name + ":" + source.joinToString(",") { it.toString() })
}

fun sampleBytes(): UByteArray = ubyteArrayOf(1u, 2u)

@JvmInline
value class Tag(val raw: Long)

interface TagReader<R : BigNumber<R>> {
    fun read(tag: Tag): R
}

object NumTagReader : TagReader<Num> {
    override fun read(tag: Tag): Num = Num("tag" + tag.raw)
}

fun sampleTag(): Tag = Tag(7L)
